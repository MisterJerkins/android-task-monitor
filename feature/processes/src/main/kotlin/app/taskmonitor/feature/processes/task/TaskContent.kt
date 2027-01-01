package app.taskmonitor.feature.processes.task

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.base.designsystem.chart.Chart
import app.base.designsystem.chart.ChartLine
import app.base.designsystem.chart.ChartPoint
import app.base.designsystem.chart.ChartTile
import app.base.designsystem.chart.withGaps
import app.base.designsystem.component.ActionGrid
import app.base.designsystem.component.ActionTile
import app.base.designsystem.component.AppScaffold
import app.base.designsystem.component.ButtonPair
import app.base.designsystem.component.EmptyState
import app.base.designsystem.component.GroupTitle
import app.base.designsystem.component.LoadingState
import app.base.designsystem.component.MainButton
import app.base.designsystem.component.MessageAction
import app.base.designsystem.component.MessageCard
import app.base.designsystem.component.MessageKind
import app.base.designsystem.component.SecondButton
import app.base.designsystem.component.SegmentedGroup
import app.base.designsystem.component.TwoLists
import app.base.designsystem.theme.chartColors
import app.taskmonitor.core.metrics.ProcessId
import app.taskmonitor.core.monitor.apps.AppInfo
import app.taskmonitor.core.monitor.control.Danger
import app.taskmonitor.core.monitor.control.RunningService
import app.taskmonitor.core.monitor.control.programName
import app.taskmonitor.core.monitor.process.Reach
import app.taskmonitor.core.monitor.window
import app.taskmonitor.core.ui.AppPicture
import app.taskmonitor.core.ui.PageTitle
import app.taskmonitor.core.ui.purposeOf
import app.taskmonitor.core.ui.rememberAmounts
import app.taskmonitor.core.ui.signOf
import app.taskmonitor.feature.processes.R
import app.base.designsystem.R as DesignR

/** Where the page leads. */
internal class TaskCallbacks(
    val onAction: (TaskAction) -> Unit = {},
    val onProcess: (ProcessId) -> Unit = {},
    val onStopService: (RunningService) -> Unit = {},
    val onConnect: () -> Unit = {},
    val onBack: () -> Unit = {},
)

/** The whole screen without a view model, so that tests can draw any state. */
@Composable
internal fun TaskContent(
    ui: TaskUi,
    snackbar: SnackbarHostState,
    callbacks: TaskCallbacks,
    modifier: Modifier = Modifier,
    isWholeApp: Boolean = ui.task?.isWholeApp ?: true,
) {
    val task = ui.task
    val title = stringResource(if (isWholeApp) R.string.processes_app else R.string.processes_process)
    AppScaffold(title, callbacks.onBack, modifier, snackbar = snackbar) { padding ->
        when {
            ui.absence != null -> AbsentTask(ui.absence, callbacks, Modifier.padding(padding))
            task == null -> LoadingState(stringResource(R.string.processes_loading))
            else -> TwoLists(
                padding,
                spacing = 0.dp,
                first = { mainPart(ui, task, callbacks) },
                second = { factsPart(ui, task, callbacks) },
            )
        }
    }
}

/** Says only what is known: that something does not run can be told only by who sees all processes. */
@Composable
private fun AbsentTask(absence: Absence, callbacks: TaskCallbacks, modifier: Modifier) {
    val isKnown = absence.reason == Absence.Reason.Ended || absence.reason == Absence.Reason.NotRunning
    val title = if (isKnown) R.string.processes_gone else R.string.processes_maybe_running
    val details = when (absence.reason) {
        Absence.Reason.Ended -> R.string.processes_gone_details
        Absence.Reason.NotRunning -> R.string.processes_not_running_details
        Absence.Reason.Hidden -> R.string.processes_hidden_details
        Absence.Reason.HiddenFromShizuku -> R.string.processes_hidden_from_shizuku
        Absence.Reason.Nameless -> R.string.processes_nameless_details
        Absence.Reason.Unclear -> R.string.processes_unclear_details
    }
    EmptyState(
        icon = if (isKnown) DesignR.drawable.ic_check else DesignR.drawable.ic_info,
        title = stringResource(title, absence.name.resolve(LocalResources.current)),
        modifier = modifier,
        text = stringResource(details),
        action = if (absence.reason == Absence.Reason.Hidden || absence.reason == Absence.Reason.HiddenFromShizuku) {
            MessageAction(stringResource(R.string.processes_connect), callbacks.onConnect)
        } else {
            MessageAction(stringResource(R.string.processes_to_list), callbacks.onBack)
        },
    )
}

private fun LazyListScope.mainPart(ui: TaskUi, task: Task, callbacks: TaskCallbacks) {
    item("title") {
        PageTitle(task.name, titleDetails(task), Modifier.padding(vertical = 16.dp)) {
            AppPicture(task.app, sign = signOf(task.app), size = 64.dp)
        }
    }
    if (task.isPaused) item("paused") {
        MessageCard(
            kind = MessageKind.Info,
            title = stringResource(R.string.processes_is_paused),
            text = stringResource(R.string.processes_is_paused_details),
            modifier = Modifier.padding(bottom = 12.dp),
        )
    }
    val sharing = task.main.sharing
    if (sharing.isNotEmpty()) item("sharing") {
        MessageCard(
            kind = MessageKind.Info,
            title = stringResource(R.string.processes_sharing),
            text = stringResource(R.string.processes_sharing_details, sharing.joinToString(transform = AppInfo::label)),
            modifier = Modifier.padding(bottom = 12.dp),
        )
    }
    item("buttons") { Buttons(ui.actions, task.danger, callbacks.onAction) }
    item("actions") { Actions(ui.actions, callbacks.onAction) }
    item("charts") { Charts(ui, Modifier.padding(top = 12.dp)) }
    if (task.reach != Reach.Root) item("access") { MoreWithRoot(task.reach, callbacks.onConnect) }
}

private fun LazyListScope.factsPart(ui: TaskUi, task: Task, callbacks: TaskCallbacks) {
    item("facts") { TaskFactGrid(ui, task, Modifier.padding(top = 12.dp)) }
    if (task.isWholeApp) item("processes") { ProcessesGroup(task.processes, callbacks.onProcess) }
    ui.parent?.let { parent ->
        item("parent") {
            SegmentedGroup(title = stringResource(R.string.processes_started_by)) {
                row { RelativeRow(parent, it, callbacks.onProcess) }
            }
        }
    }
    // Some programs of Android have hundreds of children.
    val children = task.children
    if (children.isNotEmpty()) item("children") { GroupTitle(stringResource(R.string.processes_has_started)) }
    itemsIndexed(children, key = { _, process -> process.id.toString() }) { index, process ->
        val gap = if (index == 0) 0.dp else ListItemDefaults.SegmentedGap
        RelativeRow(process, ListItemDefaults.segmentedShapes(index, children.size), callbacks.onProcess, Modifier.padding(top = gap))
    }
    if (ui.facts.services.isNotEmpty()) item("services") {
        ServicesGroup(ui.facts.services, canStop = task.reach == Reach.Root, callbacks.onStopService)
    }
    ui.facts.details?.let { details -> item("details") { DetailsGroup(details) } }
}

@Composable
private fun titleDetails(task: Task): List<String> = listOfNotNull(
    if (task.app == null) purposeOf(task.main.sample.programName)?.let { stringResource(it) } else null,
    stringResource(stateOf(task).title),
    if (task.isWholeApp) null else stringResource(R.string.processes_pid, task.main.id.pid),
)

/** The two most wanted actions. The others are in the grid below. */
private val mainActions = listOf(TaskAction.Open, TaskAction.StopApp, TaskAction.EndProcess)

@Composable
private fun Buttons(actions: List<TaskAction>, danger: Danger, onAction: (TaskAction) -> Unit) {
    val shown = mainActions.filter { it in actions }
    if (shown.isNotEmpty()) ButtonPair {
        shown.forEach { action ->
            val label = stringResource(action.title)
            if (action == TaskAction.Open) SecondButton(label, { onAction(action) }, icon = action.icon)
            // Ending a part of the system is possible, but nothing should invite to it.
            else if (danger == Danger.None) MainButton(label, { onAction(action) }, icon = action.icon)
            else SecondButton(label, { onAction(action) }, icon = action.icon)
        }
    }
}

@Composable
private fun Actions(actions: List<TaskAction>, onAction: (TaskAction) -> Unit) {
    val tiles = (actions - mainActions.toSet()).map { action ->
        ActionTile(action.icon, stringResource(action.title), isDestructive = action == TaskAction.EndTree) { onAction(action) }
    }
    if (tiles.isNotEmpty()) ActionGrid(tiles, Modifier.padding(top = 8.dp))
}

@Composable
private fun Charts(ui: TaskUi, modifier: Modifier) {
    val amounts = rememberAmounts()
    val latest = ui.history.lastOrNull() ?: return
    val colors = MaterialTheme.chartColors.parts
    val window = ui.speed.window.inWholeMilliseconds
    Row(modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
        val loads = ui.history.map { ChartPoint(it.timeMillis, it.load) }.withGaps()
        // Most apps need so little that a full scale would show a flat line.
        val topLoad = listOf(0.05f, 0.1f, 0.25f, 0.5f, 1f).first { top -> loads.all { (it.value ?: 0f) <= top } || top == 1f }
        ChartTile(
            title = stringResource(R.string.processes_cpu),
            value = latest.load?.let(amounts::finePercent) ?: stringResource(R.string.processes_unknown),
            chart = Chart(listOf(ChartLine(loads, colors[0])), topLoad, window),
            modifier = Modifier.weight(1f),
        )
        // Threads of the kernel have no memory of their own.
        if (ui.task?.main?.sample?.isKernel == true) return@Row
        val memory = ui.history.map { ChartPoint(it.timeMillis, it.memory.toFloat()) }.withGaps()
        val topMemory = (memory.maxOf { it.value ?: 0f } * 1.25f).coerceAtLeast(1f)
        ChartTile(
            title = stringResource(R.string.processes_memory),
            value = amounts.memory(latest.memory),
            chart = Chart(listOf(ChartLine(memory, colors[1])), topMemory, window),
            modifier = Modifier.weight(1f),
        )
    }
}

/** Says what is possible instead of showing buttons that do not work. */
@Composable
private fun MoreWithRoot(reach: Reach, onConnect: () -> Unit) = MessageCard(
    kind = MessageKind.Info,
    title = stringResource(R.string.processes_more_with_root),
    text = stringResource(if (reach == Reach.Shell) R.string.processes_more_than_shizuku else R.string.processes_own_only_details),
    modifier = Modifier.padding(top = 12.dp),
    action = MessageAction(stringResource(R.string.processes_connect), onConnect),
)
