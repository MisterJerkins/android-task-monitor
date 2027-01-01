package app.taskmonitor.core.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.navigation3.runtime.NavKey
import app.taskmonitor.core.monitor.apps.AppInfo
import app.taskmonitor.core.monitor.apps.ownUserId
import app.taskmonitor.core.monitor.control.programName
import app.taskmonitor.core.monitor.process.GroupKey
import app.taskmonitor.core.monitor.process.ProcessGroup
import app.taskmonitor.core.navigation.AppKey
import app.taskmonitor.core.navigation.ProcessKey
import app.base.designsystem.R as DesignR

/** What people call it: the name of the app, or the plain name of a program of Android. */
@Composable
fun nameOf(group: ProcessGroup): String = when (group.key) {
    GroupKey.Kernel -> stringResource(R.string.ui_kernel)
    is GroupKey.App -> group.app?.label ?: group.main.sample.name
    is GroupKey.Program -> group.main.sample.programName
}

/** The page of a group, null for the kernel: it has nothing more to show. */
val GroupKey.page: NavKey?
    get() = when (this) {
        is GroupKey.App -> AppKey(packageName, userId)
        is GroupKey.Program -> ProcessKey(pid, startTicks)
        GroupKey.Kernel -> null
    }

/** Whose the app is, null when it belongs to the one who holds the phone. */
@Composable
fun otherUserOf(app: AppInfo?): String? =
    app?.userId?.takeIf { it != ownUserId() }?.let { stringResource(R.string.ui_other_user, it) }

/** Stands in for an icon where there is none. */
@DrawableRes
fun signOf(app: AppInfo?): Int = if (app == null) DesignR.drawable.ic_terminal else DesignR.drawable.ic_android_fill

/** What a program of Android is for, null for the ones that few people have to know. */
@StringRes
fun purposeOf(programName: String): Int? = when (programName) {
    "system_server" -> R.string.ui_purpose_system_server
    "surfaceflinger" -> R.string.ui_purpose_surfaceflinger
    "zygote", "zygote64" -> R.string.ui_purpose_zygote
    "init" -> R.string.ui_purpose_init
    "audioserver" -> R.string.ui_purpose_audioserver
    "cameraserver" -> R.string.ui_purpose_cameraserver
    "mediaserver", "media.codec", "media.swcodec", "media.extractor", "media.metrics", "mediadrmserver" -> R.string.ui_purpose_media
    "netd" -> R.string.ui_purpose_netd
    "vold" -> R.string.ui_purpose_vold
    "installd" -> R.string.ui_purpose_installd
    "logd" -> R.string.ui_purpose_logd
    "lmkd" -> R.string.ui_purpose_lmkd
    "servicemanager", "hwservicemanager", "vndservicemanager" -> R.string.ui_purpose_servicemanager
    "adbd" -> R.string.ui_purpose_adbd
    "keystore", "keystore2", "gatekeeperd" -> R.string.ui_purpose_keystore
    "rild" -> R.string.ui_purpose_rild
    "wpa_supplicant", "wificond", "hostapd" -> R.string.ui_purpose_wifi
    "webview_zygote" -> R.string.ui_purpose_webview
    else -> null
}
