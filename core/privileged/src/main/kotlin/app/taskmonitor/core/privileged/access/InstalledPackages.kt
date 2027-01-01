package app.taskmonitor.core.privileged.access

import android.content.pm.PackageInfo
import android.content.pm.PackageManager

/** Finds only this app and the packages listed in the manifest, Android hides all others. */
internal fun PackageManager.findPackage(name: String): PackageInfo? = try {
    getPackageInfo(name, 0)
} catch (_: PackageManager.NameNotFoundException) {
    null
}

@Suppress("DEPRECATION") // The long version exists only since Android 9.
internal val PackageInfo.shortVersion: Int get() = versionCode

/** KernelSU and APatch hide `su` from an app until the user allows it in the manager. */
internal fun PackageManager.findRootManager(): String? = ROOT_MANAGERS.firstOrNull { findPackage(it) != null }

private val ROOT_MANAGERS = listOf(
    "com.topjohnwu.magisk",
    "io.github.vvb2060.magisk",
    "io.github.huskydg.magisk",
    "me.weishu.kernelsu",
    "com.rifsxd.ksunext",
    "com.sukisu.ultra",
    "me.bmax.apatch",
)
