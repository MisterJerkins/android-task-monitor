package app.taskmonitor.feature.processes.task

import android.os.SystemClock
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import app.base.designsystem.chart.Fact
import app.base.designsystem.chart.FactGrid
import app.base.designsystem.component.CopyRow
import app.base.designsystem.component.GroupRow
import app.base.designsystem.component.IconAction
import app.base.designsystem.component.SegmentedGroup
import app.base.designsystem.theme.code
import app.base.designsystem.theme.tabular
import app.taskmonitor.core.metrics.ProcessDetails
import app.taskmonitor.core.metrics.ProcessId
import app.taskmonitor.core.metrics.TICKS_PER_SECOND
import app.taskmonitor.core.monitor.control.Priority
import app.taskmonitor.core.monitor.control.RunningService
import app.taskmonitor.core.monitor.process.Reach
import app.taskmonitor.core.monitor.process.RunningProcess
import app.taskmonitor.core.ui.rememberAmounts
import app.taskmonitor.feature.processes.R
import app.base.designsystem.R as DesignR

@get:StringRes
internal val TaskAction.title: Int
    get() = when (this) {
        TaskAction.Open -> R.string.processes_action_open
        TaskAction.StopApp -> R.string.processes_action_stop
        TaskAction.EndProcess -> R.string.processes_action_end
        TaskAction.EndTree -> R.string.processes_action_end_tree
        TaskAction.Pause -> R.string.processes_action_pause
        TaskAction.Resume -> R.string.processes_action_resume
        TaskAction.Priority -> R.string.processes_action_priority
        TaskAction.LimitBackground -> R.string.processes_action_limit
        TaskAction.AllowBackground -> R.string.processes_action_allow
        TaskAction.AppSettings -> R.string.processes_action_settings
    }

@get:DrawableRes
internal val TaskAction.icon: Int
    get() = when (this) {
        TaskAction.Open -> DesignR.drawable.ic_open_in_new
        TaskAction.StopApp, TaskAction.EndProcess -> DesignR.drawable.ic_stop_circle
        TaskAction.EndTree -> DesignR.drawable.ic_account_tree
        TaskAction.Pause -> DesignR.drawable.ic_pause
        TaskAction.Resume -> DesignR.drawable.ic_play_arrow
        TaskAction.Priority -> DesignR.drawable.ic_speed
        TaskAction.LimitBackground -> DesignR.drawable.ic_eco
        TaskAction.AllowBackground -> DesignR.drawable.ic_bolt
        TaskAction.AppSettings -> DesignR.drawable.ic_settings
    }

/** What Android thinks of the task now, in plain words. */
internal enum class TaskState(@param:StringRes val title: Int) {
    Paused(R.string.processes_state_paused),
    OnScreen(R.string.processes_state_on_screen),
    Noticeable(R.string.processes_state_noticeable),
    Working(R.string.processes_state_working),
    Waiting(R.string.processes_state_waiting),
    System(R.string.processes_state_system),
}

/** The numbers are those of Android: the more important a process is, the smaller is its number. */
internal fun stateOf(task: Task): TaskState {
    val score = task.processes.mapNotNull { it.sample.oomScore }.minOrNull()
    return when {
        task.isPaused -> TaskState.Paused
        task.main.possibleApps.isEmpty() || score == null || score < 0 -> TaskState.System
        score <= 100 -> TaskState.OnScreen
        score <= 250 -> TaskState.Noticeable
        score < 700 || score == 800 -> TaskState.Working
        else -> TaskState.Waiting
    }
}

@Composable
internal fun TaskFactGrid(ui: TaskUi, task: Task, modifier: Modifier = Modifier) {
    val amounts = rememberAmounts()
    val details = ui.facts.details
    val cpuTime = task.processes.sumOf { it.sample.cpuTicks } * 1000 / TICKS_PER_SECOND
    val age = SystemClock.elapsedRealtime() - task.processes.minOf { it.id.startTicks } * 1000 / TICKS_PER_SECOND
    val facts = listOf(
        Fact(stringResource(R.string.processes_fact_disk), task.diskSpeed?.let(amounts::speed)),
        Fact(stringResource(R.string.processes_fact_age), amounts.duration(age.coerceAtLeast(0))),
        Fact(stringResource(R.string.processes_fact_cpu_time), amounts.duration(cpuTime)),
        Fact(stringResource(R.string.processes_fact_threads), amounts.count(task.processes.sumOf { it.sample.threads })),
        Fact(stringResource(R.string.processes_action_priority), stringResource(Priority.of(task.main.sample.nice).title)),
        Fact(stringResource(R.string.processes_fact_fair_memory), details?.fairMemory?.let(amounts::memory)),
        Fact(stringResource(R.string.processes_fact_resident_memory), details?.residentMemory?.let(amounts::memory)),
        Fact(stringResource(R.string.processes_fact_swapped), details?.swappedMemory?.takeIf { it > 0 }?.let(amounts::memory)),
        Fact(
            stringResource(R.string.processes_fact_read),
            task.main.sample.readBytes.takeIf { task.reach == Reach.Root }?.let { _ ->
                amounts.data(task.processes.sumOf { it.sample.readBytes ?: 0 })
            },
        ),
        Fact(
            stringResource(R.string.processes_fact_written),
            task.main.sample.writtenBytes.takeIf { task.reach == Reach.Root }?.let { _ ->
                amounts.data(task.processes.sumOf { it.sample.writtenBytes ?: 0 })
            },
        ),
        Fact(stringResource(R.string.processes_fact_files), details?.openFiles?.let(amounts::count)),
        Fact(
            stringResource(R.string.processes_fact_frozen),
            details?.isFrozen?.let {
                stringResource(if (it) R.string.processes_yes else R.string.processes_no)
            },
        ),
    )
    FactGrid(facts, modifier)
}

/** The processes of one app with their numbers. */
@Composable
internal fun ProcessesGroup(processes: List<RunningProcess>, onOpen: (ProcessId) -> Unit) {
    val amounts = rememberAmounts()
    SegmentedGroup(title = stringResource(R.string.processes_title)) {
        processes.sortedByDescending(RunningProcess::memory).forEach { process ->
            row { shapes ->
                val load = process.load?.let(amounts::finePercent)
                GroupRow(
                    shapes = shapes,
                    onClick = { onOpen(process.id) },
                    supporting = {
                        Text(
                            stringResource(R.string.processes_pid, process.id.pid),
                            style = MaterialTheme.typography.bodyMedium.tabular,
                        )
                    },
                    trailing = {
                        Text(
                            listOfNotNull(load, amounts.memory(process.memory)).joinToString(" · "),
                            style = MaterialTheme.typography.labelLarge.tabular,
                        )
                    },
                ) { Text(process.sample.name, maxLines = 2, overflow = TextOverflow.MiddleEllipsis) }
            }
        }
    }
}

/** The process that has started this one, or one that it has started. */
@Composable
internal fun RelativeRow(process: RunningProcess, shapes: ListItemShapes, onOpen: (ProcessId) -> Unit, modifier: Modifier = Modifier) =
    GroupRow(
        shapes = shapes,
        onClick = { onOpen(process.id) },
        modifier = modifier,
        supporting = {
            Text(stringResource(R.string.processes_pid, process.id.pid), style = MaterialTheme.typography.bodyMedium.tabular)
        },
    ) { Text(process.sample.name, maxLines = 2, overflow = TextOverflow.MiddleEllipsis) }

@Composable
internal fun ServicesGroup(services: List<RunningService>, canStop: Boolean, onStop: (RunningService) -> Unit) =
    SegmentedGroup(title = stringResource(R.string.processes_services)) {
        services.forEach { service ->
            row { shapes ->
                GroupRow(
                    shapes = shapes,
                    onClick = null,
                    supporting = {
                        Text(
                            stringResource(if (service.isInFront) R.string.processes_service_front else R.string.processes_service_back),
                        )
                    },
                    trailing = {
                        if (canStop) {
                            IconAction(
                                DesignR.drawable.ic_stop_circle,
                                stringResource(R.string.processes_service_stop, service.name),
                                { onStop(service) },
                            )
                        }
                    },
                ) { Text(service.name, maxLines = 2, overflow = TextOverflow.MiddleEllipsis) }
            }
        }
    }

/** For those who want to look deeper. A touch copies. */
@Composable
internal fun DetailsGroup(details: ProcessDetails) = SegmentedGroup(title = stringResource(R.string.processes_details)) {
    val style: @Composable () -> TextStyle = { MaterialTheme.typography.bodyMedium.code }
    if (details.command.isNotEmpty()) row { CopyRow(stringResource(R.string.processes_command), details.command, it, valueStyle = style()) }
    details.program?.let { program -> row { CopyRow(stringResource(R.string.processes_program), program, it, valueStyle = style()) } }
    details.securityContext?.let { label -> row { CopyRow(stringResource(R.string.processes_security), label, it, valueStyle = style()) } }
}
