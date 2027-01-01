package app.taskmonitor.core.monitor.apps

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.LocaleList
import android.provider.Settings
import app.taskmonitor.core.metrics.IDS_PER_USER
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/** Finds the app behind a process. The answers are kept until something is installed or removed. */
@Singleton
class AppCatalog @Inject constructor(
    @param:ApplicationContext private val context: Context,
    changes: PackageChanges,
    private val permission: AppListPermission,
) {

    private data class Question(val uid: Int, val processName: String, val loaded: List<String>)

    private val packages: PackageManager = context.packageManager
    private val answers = ConcurrentHashMap<Question, ProcessOwner>()
    private val withIcon = ConcurrentHashMap<String, Boolean>()

    /** This phone has not shown the other apps to this one yet: nobody has a name. */
    val isClosed: Boolean get() = permission.isMissing()
    private var surroundings = lookAround()

    init {
        changes.listen(::forget)
    }

    private fun forget() {
        answers.clear()
        withIcon.clear()
    }

    /** Call it before every look at the processes: no message tells when something around the apps has changed. */
    fun renew() {
        val now = lookAround()
        if (now != surroundings) forget()
        surroundings = now
    }

    /** What the answers depend on, besides the apps themselves. */
    private fun lookAround(): List<Any?> = listOf(isClosed, LocaleList.getDefault(), homePackage(), keyboardPackage())

    /** @param loaded the apps that Android itself names inside of the process, none when it says nothing */
    fun ownerOf(uid: Int, processName: String, loaded: List<String> = emptyList()): ProcessOwner {
        val question = Question(uid, processName, loaded)
        return answers.getOrPut(question) { findOwner(question) }
    }

    /** All apps with this UID, none for parts of Android. */
    fun appsOfUser(uid: Int): List<AppInfo> =
        if (isPartOfAndroid(uid)) emptyList() else packagesOf(uid).mapNotNull { find(it, uid / IDS_PER_USER) }

    fun find(packageName: String, userId: Int): AppInfo? = infoOf(packageName)?.toAppInfo(userId)

    private fun findOwner(question: Question): ProcessOwner = with(question) {
        // A helper with root belongs to root itself, and the library that starts most of them writes the user at the end of the name.
        val userId = if (uid == 0) processName.substringAfterLast(ROOT_HELPER, "").toIntOrNull() ?: 0 else uid / IDS_PER_USER
        val appId = uid % IDS_PER_USER
        val named = processName.substringBefore(':')
        val inside = loaded - ANDROID
        fun appWith(packageName: String) = find(packageName, userId) ?: if (packageName !in inside) null
        else AppInfo.unknown(packageName, userId, isPartOfAndroid(uid), isEssential(packageName))
        fun ownerOf(packageName: String?) = ProcessOwner(packageName?.let(::appWith))
        // Parts of Android share one UID, helpers of apps work as root, and pages of browsers have UIDs of their own.
        // There a name counts only as long as Android does not say something else: any app may choose the names of its processes.
        if (appId !in FIRST_APP_ID..<FIRST_ISOLATED_ID) {
            val isTrue = named !in ANDROID && if (loaded.isEmpty()) infoOf(named) != null else named in loaded
            return ownerOf(if (isTrue) named else loaded.singleOrNull()?.takeIf { it in inside })
        }
        val possible = inside.ifEmpty { packagesOf(uid) }
        return when {
            named in possible -> ownerOf(named)
            possible.size > 1 -> ProcessOwner(sharing = possible.mapNotNull(::appWith))
            else -> ownerOf(possible.singleOrNull() ?: named.takeIf { infoOf(it)?.uid?.rem(IDS_PER_USER) == appId })
        }
    }

    /** Apps of another user are hidden, but an app has the same number for everybody. */
    private fun packagesOf(uid: Int): List<String> =
        packagesWith(uid) ?: packagesWith(ownUserId() * IDS_PER_USER + uid % IDS_PER_USER) ?: emptyList()

    /** Since Android 12 a question about another user is an error. */
    private fun packagesWith(uid: Int): List<String>? = try {
        packages.getPackagesForUid(uid)?.asList()
    } catch (_: SecurityException) {
        null
    }

    private fun infoOf(packageName: String): ApplicationInfo? = try {
        packages.getApplicationInfo(packageName, PackageManager.MATCH_UNINSTALLED_PACKAGES)
    } catch (_: PackageManager.NameNotFoundException) {
        null
    }

    private fun ApplicationInfo.toAppInfo(userId: Int) = AppInfo(
        packageName = packageName,
        label = loadLabel(packages).toString().trim().ifEmpty { packageName },
        userId = userId,
        isPartOfSystem = flags and ApplicationInfo.FLAG_SYSTEM != 0 && !hasIcon(packageName),
        isEssential = isEssential(packageName),
        updatedAt = updatedAt(packageName),
    )

    private fun isEssential(packageName: String): Boolean =
        packageName in ESSENTIAL || packageName == homePackage() || packageName == keyboardPackage()

    private fun hasIcon(packageName: String): Boolean = withIcon.getOrPut(packageName) {
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(packageName)
        packages.resolveActivity(launcher, 0) != null
    }

    private fun homePackage(): String? =
        packages.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo?.packageName

    private fun keyboardPackage(): String? =
        Settings.Secure.getString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)?.substringBefore('/')

    private fun updatedAt(packageName: String): Long = try {
        packages.getPackageInfo(packageName, PackageManager.MATCH_UNINSTALLED_PACKAGES).lastUpdateTime
    } catch (_: PackageManager.NameNotFoundException) {
        0
    }

    private companion object {
        /** Android itself counts as an app too, by two names, and its processes must never look like something to be stopped. */
        val ANDROID = setOf(ANDROID_PACKAGE, "system")

        /** libsu: `com.example.app:root:10`. */
        const val ROOT_HELPER = ":root:"
        val ESSENTIAL = setOf("com.android.systemui", "com.android.phone")
    }
}
