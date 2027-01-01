package app.taskmonitor.feature.startup

import android.Manifest
import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import org.robolectric.Shadows.shadowOf

/** An app with one class that Android calls after a start. */
internal fun Application.installChat() {
    val name = "com.example.chat"
    val info = PackageInfo().apply {
        packageName = name
        applicationInfo = ApplicationInfo().also {
            it.packageName = name
            it.nonLocalizedLabel = "Chat"
        }
        requestedPermissions = arrayOf(Manifest.permission.RECEIVE_BOOT_COMPLETED)
        requestedPermissionsFlags = intArrayOf(PackageInfo.REQUESTED_PERMISSION_GRANTED)
    }
    val boot = ComponentName(name, "Boot")
    with(shadowOf(packageManager)) {
        installPackage(info)
        addReceiverIfNotPresent(boot)
        addIntentFilterForReceiver(boot, IntentFilter(Intent.ACTION_BOOT_COMPLETED))
    }
}
