package app.taskmonitor.feature.history

import androidx.compose.material3.SnackbarHostState
import app.base.testing.Device
import app.base.testing.ScreenshotTest
import app.taskmonitor.core.monitor.apps.AppInfo
import app.taskmonitor.core.ui.InMainScreen
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.ParameterizedRobolectricTestRunner.Parameters

@RunWith(ParameterizedRobolectricTestRunner::class)
class HistoryScreenshotTest(private val device: Device) : ScreenshotTest() {

    private fun app(name: String, minutes: Int, megabytes: Int): AppHistory {
        val info = AppInfo("com.example.$name", name, 0, isPartOfSystem = false, isEssential = false, updatedAt = 0)
        return AppHistory(Owner.Package(info.packageName), info, minutes * 60_000L, megabytes * 1_000_000L)
    }

    private val apps = listOf(
        app("Browser", 134, 812), app("Maps and navigation for long trips", 48, 96), app("Music", 22, 240), app("Chat", 9, 14),
        app("Services", 3, 0).copy(traffic = null),
        AppHistory(Owner.Shared(listOf(app("Services", 0, 0), app("Contacts", 0, 0)).mapNotNull { it.app }), null, 0, 7_000_000),
        AppHistory(Owner.Removed, null, 0, 5_000_000), AppHistory(Owner.System, null, 0, 31_000_000),
    )

    private fun show(name: String, ui: HistoryUi) = capture(name, device) {
        InMainScreen { HistoryContent(ui, SnackbarHostState(), {}, {}, {}, {}) }
    }

    @Test
    fun byTime() = show("history", HistoryUi(since = DAY, apps = apps))

    @Test
    fun byTraffic() =
        show("history-traffic", HistoryUi(range = HistoryRange.Week, sort = HistorySort.Traffic, since = WEEK_AGO, apps = apps))

    @Test
    fun withoutAccess() = show("history-access", HistoryUi(isAllowed = false))

    @Test
    fun empty() = show("history-empty", HistoryUi(since = DAY, apps = emptyList()))

    companion object {
        /** 31 December 2026. */
        private const val DAY = 1_798_675_200_000
        private const val WEEK_AGO = DAY - 6 * 86_400_000L

        @JvmStatic
        @Parameters(name = "{0}")
        fun devices() = Device.basic
    }
}
