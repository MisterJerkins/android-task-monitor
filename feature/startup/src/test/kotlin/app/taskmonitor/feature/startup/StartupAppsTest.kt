package app.taskmonitor.feature.startup

import app.base.common.PhoneMaker
import app.taskmonitor.core.monitor.apps.AppInfo
import app.taskmonitor.core.monitor.process.Reach
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StartupAppsTest {

    private val app = StartupApp(
        AppInfo(
            "com.example.chat",
            "Chat",
            0,
            isPartOfSystem = false,
            isEssential = false,
            updatedAt = 0,
        ),
        listOf(StartReceiver("com.example.chat.Boot")),
    )

    @Test
    fun `the switch means the start with root and all work in the background with Shizuku`() {
        assertThat(app.startsWith(Reach.Root)).isTrue()
        assertThat(app.copy(isLimited = true).startsWith(Reach.Root)).isTrue()
        assertThat(app.copy(isLimited = true).startsWith(Reach.Shell)).isFalse()
        assertThat(app.copy(receivers = listOf(StartReceiver("com.example.chat.Boot", isOn = false))).startsWith(Reach.Shell)).isFalse()
    }

    @Test
    fun `makers with a list of their own are known`() {
        assertThat(autostartScreens(PhoneMaker.Xiaomi)).isNotEmpty()
        assertThat(autostartScreens(PhoneMaker.Honor)).isNotEmpty()
        assertThat(autostartScreens(PhoneMaker.Other)).isEmpty()
    }

    @Test
    fun `apps and parts of the system stand apart`() {
        val system = app.copy(app = app.app.copy(packageName = "com.example.core", isPartOfSystem = true))
        assertThat(StartupUi(listOf(app, system)).shown).containsExactly(app)
        assertThat(StartupUi(listOf(app, system), showsSystem = true).shown).containsExactly(system)
    }
}
