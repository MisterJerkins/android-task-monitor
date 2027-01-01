package app.taskmonitor.core.monitor.apps

import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PermissionInfo
import android.os.LocaleList
import android.provider.Settings
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 35])
class AppCatalogTest {

    // An installed app has this right from its manifest.
    private val context = RuntimeEnvironment.getApplication().also {
        shadowOf(it).grantPermissions("${it.packageName}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION")
    }
    private val packages = shadowOf(context.packageManager)
    private val catalog by lazy { AppCatalog(context, PackageChanges(context), AppListPermission(context)) }

    private fun install(name: String, user: Int, isSystem: Boolean = false, hasIcon: Boolean = false) {
        packages.installPackage(
            PackageInfo().apply {
                packageName = name
                applicationInfo = ApplicationInfo().apply {
                    packageName = name
                    processName = name
                    uid = user
                    nonLocalizedLabel = name.substringAfterLast('.')
                    flags = if (isSystem) ApplicationInfo.FLAG_SYSTEM else 0
                }
            },
        )
        packages.setPackagesForUid(user, *(context.packageManager.getPackagesForUid(user).orEmpty().toSet() + name).toTypedArray())
        if (hasIcon) {
            val activity = ComponentName(name, "$name.Main")
            packages.addActivityIfNotPresent(activity)
            packages.addIntentFilterForActivity(activity, IntentFilter(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) })
        }
    }

    @Test
    fun `a process belongs to the app that has its number`() {
        install("com.example.chat", 10_100)
        assertThat(catalog.appBehind(10_100, "com.example.chat:push")?.label).isEqualTo("chat")
        assertThat(catalog.appBehind(10_100, "/data/app/lib/helper")?.packageName).isEqualTo("com.example.chat")
    }

    @Test
    fun `the name decides between apps with one number`() {
        install("com.example.one", 10_100)
        install("com.example.two", 10_100)
        assertThat(catalog.appBehind(10_100, "com.example.two:x")?.packageName).isEqualTo("com.example.two")
    }

    @Test
    fun `programs of Android belong to no app`() {
        install("com.android.settings", 1000, isSystem = true)
        assertThat(catalog.appBehind(1000, "/system/bin/surfaceflinger")).isNull()
        assertThat(catalog.appBehind(1000, "system_server")).isNull()
        assertThat(catalog.appBehind(1000, "com.android.settings")?.label).isEqualTo("settings")
    }

    @Test
    fun `helpers with root and isolated pages are found by their name`() {
        install("com.example.browser", 10_100)
        assertThat(catalog.appBehind(0, "com.example.browser:root:0")?.label).isEqualTo("browser")
        assertThat(catalog.appBehind(99_001, "com.example.browser:sandboxed_process0:x")?.label).isEqualTo("browser")
    }

    @Test
    fun `only an app without an icon is a part of the system`() {
        install("com.example.hidden", 10_100, isSystem = true)
        install("com.example.gallery", 10_101, isSystem = true, hasIcon = true)
        install("com.example.mine", 10_102)
        assertThat(catalog.find("com.example.hidden", 0)?.isPartOfSystem).isTrue()
        assertThat(catalog.find("com.example.gallery", 0)?.isPartOfSystem).isFalse()
        assertThat(catalog.find("com.example.mine", 0)?.isPartOfSystem).isFalse()
    }

    @Test
    fun `an app that is not here has no face`() {
        assertThat(catalog.appBehind(10_555, "com.example.gone")).isNull()
        assertThat(catalog.appsOfUser(1000)).isEmpty()
    }

    @Test
    fun `nobody guesses between apps with one number`() {
        install("com.example.one", 10_100)
        install("com.example.two", 10_100)
        val owner = catalog.ownerOf(10_100, "/data/local/helper")
        assertThat(owner.app).isNull()
        assertThat(owner.sharing.map(AppInfo::label)).containsExactly("one", "two")
        assertThat(catalog.appsOfUser(10_100).map(AppInfo::label)).containsExactly("one", "two")
    }

    @Test
    fun `Android tells whose a process is, unless it holds several apps`() {
        install("com.example.one", 10_100)
        install("com.example.two", 10_100)
        install("com.example.three", 10_100)
        fun ownerWith(vararg loaded: String) = catalog.ownerOf(10_100, "com.example.common", loaded.asList())
        assertThat(ownerWith("com.example.two").app?.label).isEqualTo("two")
        assertThat(ownerWith("com.example.one", "com.example.two").app).isNull()
        assertThat(ownerWith("com.example.one", "com.example.two").sharing.map(AppInfo::label)).containsExactly("one", "two")
    }

    @Test
    fun `a name borrowed from another app does not deceive`() {
        install("com.example.one", 10_100)
        install("com.example.two", 10_100)
        assertThat(catalog.ownerOf(10_100, "com.example.one", listOf("com.example.two")).app?.label).isEqualTo("two")
    }

    @Test
    fun `an isolated process is what Android says and not what it calls itself`() {
        install("com.example.bank", 10_100)
        install("com.example.sly", 10_200)
        assertThat(catalog.ownerOf(99_001, "com.example.bank", listOf("com.example.sly")).app?.label).isEqualTo("sly")
        assertThat(catalog.ownerOf(99_001, "com.example.bank:page", listOf("com.example.bank")).app?.label).isEqualTo("bank")
    }

    @Test
    fun `Android itself is never an app that could be stopped`() {
        install("android", 1000, isSystem = true)
        assertThat(catalog.ownerOf(1000, "android:ui", listOf("android")).app).isNull()
        assertThat(catalog.appBehind(1000, "android:ui")).isNull()
        assertThat(catalog.ownerOf(1000, "system_server", listOf("android")).app).isNull()
    }

    @Test
    @Config(shadows = [StrictPackageManager::class])
    fun `an app has the same number for everybody`() {
        install("com.example.one", 10_100)
        install("com.example.two", 10_100)
        val owner = catalog.ownerOf(1_010_100, "/data/local/helper")
        assertThat(owner.sharing.map { it.label to it.userId }).containsExactly("one" to 10, "two" to 10)
    }

    @Test
    fun `a name alone does not make a process part of an app with another number`() {
        install("com.example.bank", 10_100)
        assertThat(catalog.appBehind(10_200, "com.example.bank")).isNull()
    }

    @Test
    fun `names appear as soon as the list of apps is open`() {
        val name = AppListPermission.NAME
        packages.addPermissionInfo(
            PermissionInfo().also {
                it.name = name
                it.protectionLevel = PermissionInfo.PROTECTION_DANGEROUS
            },
        )
        assertThat(catalog.appBehind(10_100, "com.example.chat")).isNull()
        install("com.example.chat", 10_100)
        shadowOf(context).grantPermissions(name)
        catalog.renew()
        assertThat(catalog.appBehind(10_100, "com.example.chat")?.label).isEqualTo("chat")
    }

    private fun AppCatalog.appBehind(user: Int, processName: String) = ownerOf(user, processName).app

    @Test
    fun `an app that the phone hides is called as Android calls it`() {
        val app = catalog.ownerOf(10_300, "com.example.hidden:push", listOf("com.example.hidden")).app
        assertThat(app).isEqualTo(AppInfo.unknown("com.example.hidden", userId = 0))
        val part = catalog.ownerOf(1000, "com.example.driver", listOf("com.example.driver")).app
        assertThat(part?.isPartOfSystem).isTrue()
    }

    @Test
    fun `what Android says about a clone is not overruled by its sibling here`() {
        install("com.example.one", 10_100)
        val clone = catalog.ownerOf(1_010_100, "com.example.two", listOf("com.example.two")).app
        assertThat(clone).isEqualTo(AppInfo.unknown("com.example.two", userId = 10))
        val both = catalog.ownerOf(1_010_300, "common", listOf("com.example.three", "com.example.four"))
        assertThat(both.sharing).hasSize(2)
    }

    @Test
    fun `a hidden keyboard is still the keyboard`() {
        Settings.Secure.putString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD, "com.example.hidden/.Keyboard")
        assertThat(catalog.ownerOf(10_300, "com.example.hidden", listOf("com.example.hidden")).app?.isEssential).isTrue()
    }

    @Test
    fun `a helper with root belongs to the person at the end of its name`() {
        install("com.example.browser", 10_100)
        assertThat(catalog.appBehind(0, "com.example.browser:root:10")?.userId).isEqualTo(10)
        assertThat(catalog.appBehind(0, "com.example.browser:root:0")?.userId).isEqualTo(0)
    }

    @Test
    fun `another language and another keyboard make old answers worthless`() {
        install("com.example.keys", 10_100)
        assertThat(catalog.appBehind(10_100, "com.example.keys")?.isEssential).isFalse()
        Settings.Secure.putString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD, "com.example.keys/.Keyboard")
        catalog.renew()
        assertThat(catalog.appBehind(10_100, "com.example.keys")?.isEssential).isTrue()

        val before = LocaleList.getDefault()
        try {
            checkNotNull(packages.getInternalMutablePackageInfo("com.example.keys").applicationInfo).nonLocalizedLabel = "Клавиши"
            LocaleList.setDefault(LocaleList.forLanguageTags("ru"))
            catalog.renew()
            assertThat(catalog.appBehind(10_100, "com.example.keys")?.label).isEqualTo("Клавиши")
        } finally {
            LocaleList.setDefault(before)
        }
    }
}
