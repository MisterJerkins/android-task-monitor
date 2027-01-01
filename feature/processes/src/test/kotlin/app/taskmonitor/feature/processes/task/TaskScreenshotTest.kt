package app.taskmonitor.feature.processes.task

import androidx.compose.material3.SnackbarHostState
import androidx.navigation3.runtime.NavKey
import app.base.common.UiText
import app.base.testing.Device
import app.base.testing.ScreenshotTest
import app.taskmonitor.core.metrics.ProcessDetails
import app.taskmonitor.core.monitor.control.Danger
import app.taskmonitor.core.monitor.control.RunningService
import app.taskmonitor.core.monitor.process.Reach
import app.taskmonitor.core.navigation.AppKey
import app.taskmonitor.core.navigation.ProcessKey
import app.taskmonitor.feature.processes.ProcessSamples
import java.time.Duration
import kotlin.math.sin
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.ParameterizedRobolectricTestRunner.Parameters
import org.robolectric.shadows.ShadowSystemClock

@RunWith(ParameterizedRobolectricTestRunner::class)
class TaskScreenshotTest(private val device: Device) : ScreenshotTest() {

    /** Nobody looks at a phone that was started a moment ago. */
    @Before
    fun startEarlier() = ShadowSystemClock.advanceBy(Duration.ofMinutes(134))

    private val history = List(31) { UsagePoint(it * 2000L, 0.3f + 0.15f * sin(it / 2f), (1100L + it * 3) shl 20) }

    private fun task(key: NavKey, reach: Reach = Reach.Root) =
        checkNotNull(ProcessSamples.table(reach).taskOf(key, ProcessSamples.OWN))

    private fun uiOf(task: Task, facts: TaskFacts = TaskFacts()) =
        TaskUi(task, history = history, facts = facts, actions = actionsFor(task, canOpen = task.app != null, facts.mayWorkInBackground))

    private fun show(name: String, ui: TaskUi) = capture(name, device) { TaskContent(ui, SnackbarHostState(), TaskCallbacks()) }

    @Test
    fun app() {
        val services = listOf(
            RunningService("com.example.browser/.DownloadService", isInFront = true),
            RunningService("com.example.browser/.sync.SyncService", isInFront = false),
        )
        show("app", uiOf(task(AppKey("com.example.browser", 0)), TaskFacts(services = services, mayWorkInBackground = true)))
    }

    @Test
    fun appWithShizuku() = show(
        "app-shizuku",
        uiOf(task(AppKey("com.example.music", 0), Reach.Shell), TaskFacts(mayWorkInBackground = false)),
    )

    @Test
    fun partOfSystem() {
        val details = ProcessDetails(
            command = "system_server",
            program = "/system/bin/app_process64",
            fairMemory = 312L shl 20,
            residentMemory = 540L shl 20,
            swappedMemory = 64L shl 20,
            openFiles = 812,
            securityContext = "u:r:system_server:s0",
            isFrozen = false,
        )
        val ui = uiOf(task(ProcessKey(489, 4890)), TaskFacts(details))
        show("process", ui.copy(parent = ProcessSamples.processes.first { it.id.pid == 300 }))
    }

    @Test
    fun gone() = show("task-gone", TaskUi(absence = Absence(UiText("Music"), Absence.Reason.Ended)))

    @Test
    fun hidden() = show("task-hidden", TaskUi(absence = Absence(UiText("Maps and navigation"), Absence.Reason.Hidden)))

    @Test
    fun shared() {
        val sharing = listOf(ProcessSamples.services, ProcessSamples.maps)
        val process = ProcessSamples.process(5, "com.example.process.common").copy(sharing = sharing)
        val table = ProcessSamples.table(processes = listOf(process))
        show("task-shared", uiOf(checkNotNull(table.taskOf(ProcessKey(5, 50), ProcessSamples.OWN))))
    }

    @Test
    fun questionBeforeRestart() = ask("question-restart", TaskAction.EndProcess, ProcessKey(489, 4890))

    @Test
    fun questionBeforeHome() = ask("question-home", TaskAction.StopApp, AppKey("com.example.home", 0))

    @Test
    fun priority() = ask("priority", TaskAction.Priority, AppKey("com.example.music", 0))

    @Test
    fun questionBeforeService() = capture("question-service", device) {
        ServiceQuestion(RunningService("com.android.systemui/.Recorder", isInFront = true), Danger.Shell, onConfirm = {}, onDismiss = {})
    }

    private fun ask(name: String, action: TaskAction, key: NavKey) =
        capture(name, device) { TaskQuestion(action, task(key), onConfirm = {}, onPriority = {}, onDismiss = {}) }

    companion object {
        @JvmStatic
        @Parameters(name = "{0}")
        fun devices() = Device.basic + Device.Landscape
    }
}
