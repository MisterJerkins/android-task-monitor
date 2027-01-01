package app.taskmonitor.core.monitor.apps

import android.os.Process
import androidx.compose.runtime.Immutable
import app.taskmonitor.core.metrics.IDS_PER_USER

/**
 * An installed app behind some processes.
 * @property userId the user of the phone or the work profile the app is installed for, not its UID
 * @property isEssential the home screen, the keyboard, the bars of the system or the calls: without it the phone is hard to use
 * @property isPartOfSystem came with the phone and has no icon among the apps, so people do not know it
 * @property isKnown false when only the package is known, because the phone hides its apps or only another user has this one
 */
@Immutable
data class AppInfo(
    val packageName: String,
    val label: String,
    val userId: Int,
    val isPartOfSystem: Boolean,
    val isEssential: Boolean,
    val updatedAt: Long,
    val isKnown: Boolean = true,
) {
    companion object {
        fun unknown(packageName: String, userId: Int, isPartOfSystem: Boolean = false, isEssential: Boolean = false) =
            AppInfo(packageName, packageName, userId, isPartOfSystem, isEssential, updatedAt = 0, isKnown = false)
    }
}

/**
 * Whose a process is. Apps of one author may share a UID, and then nothing may tell which of them has started it.
 * @property app null for a program of Android itself, and when nobody can tell
 * @property sharing all the apps it may belong to, when nobody can tell
 */
@Immutable
data class ProcessOwner(val app: AppInfo? = null, val sharing: List<AppInfo> = emptyList())

/** The package of Android itself. */
const val ANDROID_PACKAGE = "android"

/** The user of the phone this app runs for. */
fun ownUserId(): Int = Process.myUid() / IDS_PER_USER

/** Smaller UIDs belong to parts of Android. */
internal const val FIRST_APP_ID = 10_000

fun isPartOfAndroid(uid: Int): Boolean = uid % IDS_PER_USER < FIRST_APP_ID

/** Larger UIDs are given to processes that may do nothing by themselves, such as pages of a browser. */
internal const val FIRST_ISOLATED_ID = 90_000
