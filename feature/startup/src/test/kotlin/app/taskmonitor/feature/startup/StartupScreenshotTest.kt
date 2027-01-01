package app.taskmonitor.feature.startup

import androidx.compose.material3.SnackbarHostState
import app.base.testing.Device
import app.base.testing.ScreenshotTest
import app.taskmonitor.core.monitor.apps.AppInfo
import app.taskmonitor.core.monitor.process.Reach
import app.taskmonitor.core.ui.InMainScreen
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.ParameterizedRobolectricTestRunner.Parameters

@RunWith(ParameterizedRobolectricTestRunner::class)
class StartupScreenshotTest(private val device: Device) : ScreenshotTest() {

    private fun app(name: String, isOn: Boolean = true, isLimited: Boolean? = false) =
        StartupApp(
            AppInfo("com.example.$name", name, 0, isPartOfSystem = false, isEssential = false, updatedAt = 0),
            listOf(StartReceiver("Boot", isOn)),
            isLimited,
        )

    private val apps = listOf(
        app("Calendar"),
        app("Chat", isOn = false),
        app("Maps and navigation for long trips"),
        app("Music", isLimited = true),
    )

    private fun show(name: String, ui: StartupUi, callbacks: StartupCallbacks = StartupCallbacks()) = capture(name, device) {
        InMainScreen { StartupContent(ui, SnackbarHostState(), callbacks) }
    }

    @Test
    fun withRoot() = show("startup", StartupUi(apps, Reach.Root, canRestore = true), StartupCallbacks(onMaker = {}))

    @Test
    fun withShizuku() = show("startup-shizuku", StartupUi(apps, Reach.Shell))

    @Test
    fun withoutAccess() = show("startup-closed", StartupUi(apps.map { it.copy(isLimited = null) }))

    @Test
    fun empty() = show("startup-empty", StartupUi(emptyList(), Reach.Root))

    companion object {
        @JvmStatic
        @Parameters(name = "{0}")
        fun devices() = Device.basic
    }
}
