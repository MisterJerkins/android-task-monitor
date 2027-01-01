package app.taskmonitor.feature.processes.task

import androidx.compose.runtime.Immutable
import androidx.navigation3.runtime.NavKey
import app.taskmonitor.core.metrics.ProcessId
import app.taskmonitor.core.monitor.apps.AppInfo
import app.taskmonitor.core.monitor.control.Danger
import app.taskmonitor.core.monitor.control.danger
import app.taskmonitor.core.monitor.process.ProcessTable
import app.taskmonitor.core.monitor.process.Reach
import app.taskmonitor.core.monitor.process.RunningProcess
import app.taskmonitor.core.monitor.process.toGroups
import app.taskmonitor.core.navigation.AppKey
import app.taskmonitor.core.navigation.ProcessKey

/**
 * What the user acts on: an app with all of its processes, or one process.
 * @property app null for a program of Android itself, and when several apps may have started the process
 * @property isWholeApp false when only one process was chosen
 * @property tree the processes together with everything they have started
 * @property isOwn this very app
 */
@Immutable
internal data class Task(
    val app: AppInfo?,
    val processes: List<RunningProcess>,
    val isWholeApp: Boolean,
    val tree: List<RunningProcess>,
    val reach: Reach,
    val danger: Danger,
    val treeDanger: Danger,
    val isOwn: Boolean,
    val diskSpeed: Long?,
) {
    /** The process that gave the app its name, or the only one. */
    val main: RunningProcess get() = processes.find { it.sample.name == app?.packageName } ?: processes.first()

    val name: String get() = app?.label ?: main.sample.name
    val children: List<RunningProcess> get() = tree - processes.toSet()
    val isPaused: Boolean get() = processes.all { it.sample.state == PAUSED }
}

/** The kernel shows a process stopped by a signal with this letter. */
internal const val PAUSED = 'T'

internal fun AppKey.isKeyOf(app: AppInfo): Boolean = app.packageName == packageName && app.userId == userId

/** Processes behind the [key] of a page, none when they have ended. */
internal fun ProcessTable.membersOf(key: NavKey): List<RunningProcess> = when (key) {
    is AppKey -> processes.filter { it.app?.let(key::isKeyOf) == true }
    is ProcessKey -> listOfNotNull(find(ProcessId(key.pid, key.startTicks)))
    else -> emptyList()
}

internal fun ProcessTable.taskOf(key: NavKey, ownPackage: String): Task? =
    membersOf(key).ifEmpty { null }?.let { toTask(it, isWholeApp = key is AppKey, ownPackage) }

private fun ProcessTable.toTask(members: List<RunningProcess>, isWholeApp: Boolean, ownPackage: String): Task {
    val app = members.first().app
    val group = toGroups().find { members.first() in it.processes }
    val diskSpeed = if (isWholeApp) group?.diskSpeed else members.first().diskSpeed
    val tree = members.flatMap(::treeOf).distinctBy(RunningProcess::id)
    return Task(
        app,
        members,
        isWholeApp,
        tree,
        reach,
        members.danger(ownPackage),
        tree.danger(ownPackage),
        app?.packageName == ownPackage,
        diskSpeed,
    )
}

internal enum class TaskAction {
    Open, StopApp, EndProcess, EndTree, Pause, Resume, Priority, LimitBackground, AllowBackground, AppSettings,
}

/**
 * What can be done with [task] now. An action that cannot work is not offered.
 * @param isForeign the app belongs to another person or profile. Android would open the one of the same name that belongs to this person
 * @param mayWorkInBackground null while it is not known
 */
internal fun actionsFor(
    task: Task,
    canOpen: Boolean,
    mayWorkInBackground: Boolean?,
    isForeign: Boolean = false,
): List<TaskAction> = buildList {
    val isRoot = task.reach == Reach.Root
    val canEnd = task.danger != Danger.Forbidden
    val app = task.app
    if (app != null && canOpen && !isForeign) add(TaskAction.Open)
    if (app != null && canEnd && task.reach != Reach.OwnOnly && (task.isWholeApp || !isRoot)) add(TaskAction.StopApp)
    if (isRoot && canEnd) {
        if (!task.isWholeApp || app == null) add(TaskAction.EndProcess)
        if (task.children.isNotEmpty() && task.treeDanger != Danger.Forbidden) add(TaskAction.EndTree)
        // When the screen, the system or this app is paused, nobody can press "Resume" any more.
        if (task.danger < Danger.Shell && !task.isOwn) add(if (task.isPaused) TaskAction.Resume else TaskAction.Pause)
        // A phone whose heart is slowed down hardly answers any more, and only a restart helps then.
        if (task.danger < Danger.Restart) add(TaskAction.Priority)
    }
    if (app != null && task.isWholeApp && mayWorkInBackground != null && task.danger == Danger.None) {
        add(if (mayWorkInBackground) TaskAction.LimitBackground else TaskAction.AllowBackground)
    }
    if (app != null && !isForeign) add(TaskAction.AppSettings)
}
