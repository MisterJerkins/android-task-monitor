package app.taskmonitor.feature.processes.task

import androidx.compose.runtime.Immutable
import androidx.navigation3.runtime.NavKey
import app.base.common.UiText
import app.taskmonitor.core.metrics.ProcessDetails
import app.taskmonitor.core.monitor.control.RunningService
import app.taskmonitor.core.monitor.process.ProcessTable
import app.taskmonitor.core.monitor.process.Reach
import app.taskmonitor.core.monitor.process.RunningProcess
import app.taskmonitor.core.navigation.AppKey
import app.taskmonitor.core.navigation.ProcessKey
import app.taskmonitor.core.settings.UpdateSpeed

/** What the task used at one moment. */
@Immutable
internal data class UsagePoint(val timeMillis: Long, val load: Float?, val memory: Long)

/**
 * Why there is nothing to show.
 * @property name what people call the task, even when it has never been here
 */
@Immutable
internal data class Absence(val name: UiText, val reason: Reason) {

    enum class Reason {
        /** It was here a moment ago. */
        Ended,
        NotRunning,

        /** Android hides the processes of others, so it may run or not. */
        Hidden,

        /** The same, but this firmware hides them from Shizuku too. */
        HiddenFromShizuku,

        /** This phone hides the names of apps, so none of the processes can be recognized. */
        Nameless,

        /** Something runs under its number, but other apps have the same one. */
        Unclear,
    }
}

/**
 * @param seen the last state of the task, null when this page has never found it
 * @param hasNames false while the phone hides the apps
 */
internal fun ProcessTable.absenceOf(key: NavKey, seen: Task?, hasNames: Boolean = true): Absence.Reason = when {
    !seesOthers && seen?.isOwn != true -> if (reach == Reach.OwnOnly) Absence.Reason.Hidden else Absence.Reason.HiddenFromShizuku
    key is AppKey && processes.any { process -> process.sharing.any(key::isKeyOf) } -> Absence.Reason.Unclear
    // Its number and the moment of its start were known, so it has been here.
    seen != null || key is ProcessKey -> Absence.Reason.Ended
    !hasNames -> Absence.Reason.Nameless
    else -> Absence.Reason.NotRunning
}

/**
 * @property task the last known state, also after its end
 * @property absence null while the task is here or is still looked for
 * @property parent the process that has started it
 */
@Immutable
internal data class TaskUi(
    val task: Task? = null,
    val absence: Absence? = null,
    val history: List<UsagePoint> = emptyList(),
    val parent: RunningProcess? = null,
    val facts: TaskFacts = TaskFacts(),
    val actions: List<TaskAction> = emptyList(),
    val speed: UpdateSpeed = UpdateSpeed.Normal,
    val confirmsApps: Boolean = false,
)

/**
 * What has to be asked for separately, because it takes longer.
 * @property details only for a single process
 */
@Immutable
internal data class TaskFacts(
    val details: ProcessDetails? = null,
    val services: List<RunningService> = emptyList(),
    val mayWorkInBackground: Boolean? = null,
)

/** What the processes behind [key] used in every table where they were alive. */
internal fun List<ProcessTable>.historyOf(key: NavKey): List<UsagePoint> = mapNotNull { table ->
    table.membersOf(key).ifEmpty { null }?.let { members ->
        val loads = members.mapNotNull(RunningProcess::load)
        UsagePoint(table.timeMillis, if (loads.isEmpty()) null else loads.sum(), members.sumOf(RunningProcess::memory))
    }
}
