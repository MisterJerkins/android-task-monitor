package app.taskmonitor.feature.processes.task

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.base.common.UiText
import app.base.designsystem.component.AdaptiveSheet
import app.base.designsystem.component.ConfirmDialog
import app.base.designsystem.component.SegmentedGroup
import app.base.designsystem.component.choice
import app.taskmonitor.core.monitor.control.Danger
import app.taskmonitor.core.monitor.control.Outcome
import app.taskmonitor.core.monitor.control.Priority
import app.taskmonitor.core.monitor.control.RunningService
import app.taskmonitor.feature.processes.R

private val stopping = setOf(TaskAction.StopApp, TaskAction.EndProcess, TaskAction.EndTree)

/** Before parts of the system always, before ordinary apps when the user wants it. */
internal fun TaskUi.asksBefore(action: TaskAction): Boolean {
    val task = task ?: return false
    return when (action) {
        in stopping -> confirmsApps || task.dangerOf(action) != Danger.None
        TaskAction.Pause -> task.danger != Danger.None
        else -> false
    }
}

/** A tree may hold something more important than its root. */
internal fun Task.dangerOf(action: TaskAction): Danger = if (action == TaskAction.EndTree) maxOf(danger, treeDanger) else danger

/** The dialog for [action], or the list of priorities. Null shows nothing. */
@Composable
internal fun TaskQuestion(
    action: TaskAction?,
    task: Task,
    onConfirm: () -> Unit,
    onPriority: (Priority) -> Unit,
    onDismiss: () -> Unit,
) {
    if (action == null) return
    if (action == TaskAction.Priority) return PrioritySheet(task, onPriority, onDismiss)
    val danger = task.dangerOf(action)
    val name = task.name
    val title = when (action) {
        TaskAction.EndTree -> stringResource(R.string.processes_ask_tree, name, task.tree.size)
        TaskAction.Pause -> stringResource(R.string.processes_ask_pause, name)
        else -> stringResource(R.string.processes_ask_stop, name)
    }
    val text = if (action == TaskAction.Pause) R.string.processes_danger_pause else danger.consequence
    val isRestart = danger >= Danger.Restart
    val confirm = when {
        isRestart -> R.string.processes_confirm_restart
        action == TaskAction.Pause -> R.string.processes_action_pause
        else -> R.string.processes_confirm_stop
    }
    ConfirmDialog(
        title = title,
        text = stringResource(text),
        confirmLabel = stringResource(confirm),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        isDestructive = danger != Danger.None,
        // Nobody restarts a phone by a careless second tap.
        consent = if (isRestart) stringResource(R.string.processes_consent) else null,
    )
}

/** The dialog before [service] stops. Null shows nothing. */
@Composable
internal fun ServiceQuestion(service: RunningService?, danger: Danger, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    if (service == null) return
    ConfirmDialog(
        title = stringResource(R.string.processes_ask_stop, service.name),
        text = stringResource(minOf(danger, Danger.Shell).consequence), // The process goes on, so the phone does not restart.
        confirmLabel = stringResource(R.string.processes_confirm_stop),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        isDestructive = danger != Danger.None,
    )
}

private val Danger.consequence: Int
    get() = when (this) {
        Danger.None -> R.string.processes_danger_none
        Danger.System -> R.string.processes_danger_system
        Danger.Shell -> R.string.processes_danger_shell
        Danger.Restart, Danger.Forbidden -> R.string.processes_danger_restart
    }

@Composable
private fun PrioritySheet(task: Task, onChoose: (Priority) -> Unit, onDismiss: () -> Unit) {
    val present = Priority.of(task.main.sample.nice)
    AdaptiveSheet(
        onDismiss,
        title = stringResource(R.string.processes_action_priority),
        supporting = stringResource(R.string.processes_priority_details),
    ) {
        val choices = Priority.entries.map { it to stringResource(it.title) }
        SegmentedGroup { choices.forEach { (priority, title) -> choice(title, priority == present) { onChoose(priority) } } }
    }
}

internal val Priority.title: Int
    get() = when (this) {
        Priority.High -> R.string.processes_priority_high
        Priority.AboveNormal -> R.string.processes_priority_above
        Priority.Normal -> R.string.processes_priority_normal
        Priority.BelowNormal -> R.string.processes_priority_below
        Priority.Low -> R.string.processes_priority_low
    }

/**
 * What has come of an action on something with this [name].
 * @param action null for a service that was stopped
 */
internal fun wordsFor(action: TaskAction?, name: String, outcome: Outcome): UiText = when (outcome) {
    Outcome.NoAccess -> UiText(R.string.processes_no_access)
    Outcome.Protected -> UiText(R.string.processes_protected, name)
    is Outcome.Refused -> UiText(R.string.processes_refused, name, outcome.reason)
    Outcome.Done -> UiText(
        when (action) {
            TaskAction.Pause -> R.string.processes_done_paused
            TaskAction.Resume -> R.string.processes_done_resumed
            TaskAction.Priority -> R.string.processes_done_priority
            TaskAction.LimitBackground -> R.string.processes_done_limited
            TaskAction.AllowBackground -> R.string.processes_done_allowed
            else -> R.string.processes_done_stopped
        },
        name,
    )
}
