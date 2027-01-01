package app.taskmonitor.feature.startup

import android.content.ComponentName
import android.content.Intent
import app.base.common.PhoneMaker

/**
 * Many makers keep a list of their own beside the one of Android. Apps cannot read it, so the user is only led there.
 * The screens have moved between versions of the firmware, the first one that opens is the right one.
 */
internal fun autostartScreens(maker: PhoneMaker): List<Intent> = when (maker) {
    PhoneMaker.Xiaomi -> listOf("com.miui.securitycenter" to "com.miui.permcenter.autostart.AutoStartManagementActivity")
    PhoneMaker.Huawei -> listOf(
        "com.huawei.systemmanager" to "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
        "com.huawei.systemmanager" to "com.huawei.systemmanager.optimize.process.ProtectActivity",
    )
    PhoneMaker.Honor -> listOf(
        "com.hihonor.systemmanager" to "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
        "com.huawei.systemmanager" to "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
    )
    PhoneMaker.Oppo -> listOf(
        "com.coloros.safecenter" to "com.coloros.safecenter.startupapp.StartupAppListActivity",
        "com.coloros.safecenter" to "com.coloros.safecenter.permission.startup.StartupAppListActivity",
        "com.oneplus.security" to "com.oneplus.security.chainlaunch.view.ChainLaunchAppListActivity",
    )
    PhoneMaker.Vivo -> listOf(
        "com.vivo.permissionmanager" to "com.vivo.permissionmanager.activity.BgStartUpManagerActivity",
        "com.iqoo.secure" to "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager",
    )
    PhoneMaker.Samsung -> listOf("com.samsung.android.lool" to "com.samsung.android.sm.battery.ui.BatteryActivity")
    PhoneMaker.Meizu, PhoneMaker.Other -> emptyList()
}.map { (packageName, screen) -> Intent().setComponent(ComponentName(packageName, screen)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
