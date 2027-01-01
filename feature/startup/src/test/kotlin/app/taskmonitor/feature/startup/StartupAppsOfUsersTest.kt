package app.taskmonitor.feature.startup

import app.taskmonitor.core.monitor.control.BackgroundLimits
import app.taskmonitor.core.monitor.control.OtherUsers
import app.taskmonitor.core.privileged.BootReceiver
import app.taskmonitor.core.testing.NewPhone
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowProcess

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StartupAppsOfUsersTest {

    private val context = RuntimeEnvironment.getApplication()
    private val io = Dispatchers.Unconfined
    private val phone = NewPhone(context, CoroutineScope(io), io)
    private val startup = with(phone) { StartupApps(context, catalog, commands, BackgroundLimits(commands), OtherUsers(commands), io) }

    @Test
    fun `the switches act on the person who holds the phone`() = runTest {
        context.installChat()
        ShadowProcess.setUid(1_010_123)
        val chat = startup.read().single()
        assertThat(chat.app.label).isEqualTo("Chat")
        assertThat(chat.app.userId).isEqualTo(10)
    }

    @Test
    fun `a clone stands beside the app itself`() {
        context.installChat()
        val receivers = listOf(BootReceiver("com.example.chat", "Boot", isOn = true, isChosen = false))
        val own = startup.toApps(receivers, userId = 0).single()
        val clone = startup.toApps(receivers, userId = 999).single()
        assertThat(own.id.toString()).isEqualTo("com.example.chat")
        assertThat(clone.id.toString()).isEqualTo("999:com.example.chat")
        assertThat(StartupId.of("999:com.example.chat")).isEqualTo(clone.id)
        assertThat(clone.app.label).isEqualTo("Chat")
        assertThat(clone.app.userId).isEqualTo(999)
    }

    @Test
    fun `an app that only another person has is not left out`() {
        val app = startup.toApps(listOf(BootReceiver("com.example.work", "Boot", isOn = true, isChosen = false)), userId = 10).single()
        assertThat(app.app.label).isEqualTo("com.example.work")
    }
}
