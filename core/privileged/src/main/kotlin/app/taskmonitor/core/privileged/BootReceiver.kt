package app.taskmonitor.core.privileged

import android.content.ComponentName
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.os.Parcelable
import kotlinx.parcelize.Parcelize

/**
 * A class of an app that Android calls after a start of the phone.
 * @property isChosen something has turned it on against the wish of its author, so its usual state would not be the same
 */
@Parcelize
data class BootReceiver(val packageName: String, val name: String, val isOn: Boolean, val isChosen: Boolean) : Parcelable

/** Those of one person or profile: every package manager knows only its own. */
fun PackageManager.readBootReceivers(): List<BootReceiver> =
    startActions.flatMap(::receiversOf).distinctBy { it.packageName to it.name }.groupBy(ActivityInfo::packageName)
        .filterKeys { checkPermission(START_PERMISSION, it) == PackageManager.PERMISSION_GRANTED }
        .flatMap { (_, receivers) -> receivers.mapNotNull(::toBootReceiver) }

private fun PackageManager.receiversOf(action: String): List<ActivityInfo> {
    val flags = PackageManager.MATCH_DISABLED_COMPONENTS or
        PackageManager.MATCH_DIRECT_BOOT_AWARE or PackageManager.MATCH_DIRECT_BOOT_UNAWARE
    // An app that is turned off as a whole is not called, whatever its classes say.
    return queryBroadcastReceivers(Intent(action), flags).mapNotNull { it.activityInfo }.filter { it.applicationInfo.enabled }
}

private fun PackageManager.toBootReceiver(info: ActivityInfo): BootReceiver? {
    val state = try {
        getComponentEnabledSetting(ComponentName(info.packageName, info.name))
    } catch (_: IllegalArgumentException) {
        return null // The app has been removed since the question.
    }
    val isChosen = state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
    val isOn = isChosen || state == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT && info.enabled
    return BootReceiver(info.packageName, info.name, isOn, isChosen)
}

private const val START_PERMISSION = "android.permission.RECEIVE_BOOT_COMPLETED"

/** The last one is sent by phones of HTC and by some other firmwares. */
private val startActions = listOf(
    Intent.ACTION_BOOT_COMPLETED,
    Intent.ACTION_LOCKED_BOOT_COMPLETED,
    "android.intent.action.QUICKBOOT_POWERON",
)
