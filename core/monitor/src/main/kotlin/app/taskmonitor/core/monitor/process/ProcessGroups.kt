package app.taskmonitor.core.monitor.process

import androidx.compose.runtime.Immutable
import app.taskmonitor.core.monitor.apps.AppInfo

/** The same three parts as in Windows. */
enum class ProcessCategory {
    /** Has a window that the user can return to. */
    Apps,

    /** Works or waits without a window. */
    Background,

    /** Android itself. */
    System,
}

/** What several processes have in common: an app of one user, a single program, or the kernel. */
sealed interface GroupKey {
    data class App(val packageName: String, val userId: Int) : GroupKey
    data class Program(val pid: Int, val startTicks: Long) : GroupKey
    data object Kernel : GroupKey
}

/**
 * One line of the list: an app with all of its processes.
 * @property diskSpeedOfApp the sum, when only the sum is known
 */
@Immutable
data class ProcessGroup(
    val key: GroupKey,
    val app: AppInfo?,
    val category: ProcessCategory,
    val processes: List<RunningProcess>,
    private val diskSpeedOfApp: Long? = null,
) {

    /** The process that gave the group its name, or the one that started the others. */
    val main: RunningProcess = processes.find { it.sample.name == app?.packageName } ?: processes.first()

    val load: Float? = processes.sumOfKnown { it.load?.toDouble() }?.toFloat()
    val memory: Long = processes.sumOf(RunningProcess::memory)
    val diskSpeed: Long? = processes.sumOfKnown { it.diskSpeed?.toDouble() }?.toLong() ?: diskSpeedOfApp
}

/** Null when none of the values is known: a sum of nothing would look like a real zero. */
private inline fun <T> Iterable<T>.sumOfKnown(value: (T) -> Double?): Double? {
    var sum: Double? = null
    for (item in this) value(item)?.let { sum = (sum ?: 0.0) + it }
    return sum
}

/** Puts processes of one app together. */
fun ProcessTable.toGroups(): List<ProcessGroup> = processes.groupBy(RunningProcess::groupKey).map { (key, members) ->
    val app = members.first().app
    ProcessGroup(key, app, categoryOf(members), members, diskSpeedOf(app, members))
}

/** Several apps may share one number. Then nobody knows whose work it was. */
private fun ProcessTable.diskSpeedOf(app: AppInfo?, members: List<RunningProcess>): Long? {
    if (diskSpeedByUser.isEmpty()) return null
    val user = members.first().sample.userId
    val isShared = processes.any { it.sample.userId == user && it.app?.packageName != app?.packageName }
    return if (app == null || isShared) null else diskSpeedByUser[user]
}

private fun RunningProcess.groupKey(): GroupKey = when {
    sample.isKernel -> GroupKey.Kernel
    app != null -> GroupKey.App(app.packageName, app.userId)
    else -> GroupKey.Program(id.pid, id.startTicks)
}

private fun ProcessTable.categoryOf(members: List<RunningProcess>): ProcessCategory = when {
    members.first().possibleApps.all(AppInfo::isPartOfSystem) -> ProcessCategory.System
    members.first().app?.packageName in openPackages || members.any { it.sample.isOnScreen } -> ProcessCategory.Apps
    else -> ProcessCategory.Background
}
