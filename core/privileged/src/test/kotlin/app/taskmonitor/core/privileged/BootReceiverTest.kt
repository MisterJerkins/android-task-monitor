package app.taskmonitor.core.privileged

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 35])
class BootReceiverTest {

    private val packages = RuntimeEnvironment.getApplication().packageManager

    private fun install(name: String, mayStart: Boolean, vararg receivers: String, isEnabled: Boolean = true) {
        val info = PackageInfo().apply {
            packageName = name
            applicationInfo = ApplicationInfo().also {
                it.packageName = name
                it.enabled = isEnabled
            }
            if (mayStart) {
                requestedPermissions = arrayOf(Manifest.permission.RECEIVE_BOOT_COMPLETED)
                requestedPermissionsFlags = intArrayOf(PackageInfo.REQUESTED_PERMISSION_GRANTED)
            }
        }
        shadowOf(packages).installPackage(info)
        receivers.map { ComponentName(name, it) }.forEach { receiver ->
            shadowOf(packages).addReceiverIfNotPresent(receiver)
            shadowOf(packages).addIntentFilterForReceiver(receiver, IntentFilter(Intent.ACTION_BOOT_COMPLETED))
        }
    }

    private fun set(name: String, receiver: String, state: Int) =
        packages.setComponentEnabledSetting(ComponentName(name, receiver), state, PackageManager.DONT_KILL_APP)

    @Test
    fun `receivers with their present state, only of apps that Android really calls`() {
        install("com.example.chat", mayStart = true, "Usual", "Chosen", "Off")
        install("com.example.sly", mayStart = false, "Never")
        install("com.example.frozen", mayStart = true, "Idle", isEnabled = false)
        set("com.example.chat", "Chosen", PackageManager.COMPONENT_ENABLED_STATE_ENABLED)
        set("com.example.chat", "Off", PackageManager.COMPONENT_ENABLED_STATE_DISABLED)
        assertThat(packages.readBootReceivers()).containsExactly(
            BootReceiver("com.example.chat", "Usual", isOn = true, isChosen = false),
            BootReceiver("com.example.chat", "Chosen", isOn = true, isChosen = true),
            BootReceiver("com.example.chat", "Off", isOn = false, isChosen = false),
        )
    }
}
