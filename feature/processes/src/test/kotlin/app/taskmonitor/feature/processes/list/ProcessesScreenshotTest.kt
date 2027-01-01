package app.taskmonitor.feature.processes.list

import androidx.compose.foundation.text.input.TextFieldState
import androidx.navigation3.runtime.NavKey
import app.base.testing.Device
import app.base.testing.ScreenshotTest
import app.taskmonitor.core.monitor.process.GroupKey
import app.taskmonitor.core.monitor.process.Reach
import app.taskmonitor.core.navigation.AppKey
import app.taskmonitor.core.settings.ProcessSort
import app.taskmonitor.core.settings.ProcessSortKey
import app.taskmonitor.core.ui.InMainScreen
import app.taskmonitor.feature.processes.ProcessSamples
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.ParameterizedRobolectricTestRunner.Parameters

@RunWith(ParameterizedRobolectricTestRunner::class)
class ProcessesScreenshotTest(private val device: Device) : ScreenshotTest() {

    private val totals = Totals(load = 0.62f, usedMemory = 5_100L shl 20, totalMemory = 7_600L shl 20, diskSpeed = 2_610_000)

    private fun show(name: String, ui: ProcessesUi, query: String = "", opened: NavKey? = null) =
        capture(name, device) { InMainScreen { ProcessesContent(ui, TextFieldState(query), ProcessesActions(), opened = opened) } }

    private fun uiOf(view: ListOptions, reach: Reach = Reach.Root): ProcessesUi {
        val processes = if (reach == Reach.OwnOnly) ProcessSamples.processes.takeLast(1) else ProcessSamples.processes
        val table = ProcessSamples.table(reach, processes)
        val shownTotals = if (reach == Reach.OwnOnly) totals.copy(load = null, diskSpeed = null) else totals
        return ProcessesUi(
            table.toRows(view),
            shownTotals,
            view,
            reach,
            table.seesOthers,
            processCount = processes.size,
            threadCount = processes.size * 12,
        )
    }

    @Test
    fun list() = show(
        "list",
        uiOf(ListOptions(unfolded = setOf(GroupKey.App(ProcessSamples.browser.packageName, 0)))),
        opened = AppKey(ProcessSamples.music.packageName, 0),
    )

    @Test
    fun byMemory() = show("list-by-memory", uiOf(ListOptions(ProcessSort(ProcessSortKey.Memory), isGrouped = false)).copy(isPaused = true))

    @Test
    fun withoutAccess() = show("list-own-only", uiOf(ListOptions(), Reach.OwnOnly))

    @Test
    fun hiddenByMaker() = show("list-hidden", uiOf(ListOptions(), Reach.Shell).copy(seesOthers = false, hidesNames = true))

    @Test
    fun nothingFound() = show(
        "list-nothing-found",
        ProcessesUi(rows = emptyList(), totals = totals, view = ListOptions(query = "zzz")),
        query = "zzz",
    )

    companion object {
        @JvmStatic
        @Parameters(name = "{0}")
        fun devices() = Device.all
    }
}
