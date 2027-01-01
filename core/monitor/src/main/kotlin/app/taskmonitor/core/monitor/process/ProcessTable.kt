package app.taskmonitor.core.monitor.process

import androidx.compose.runtime.Immutable
import app.taskmonitor.core.metrics.IDS_PER_USER
import app.taskmonitor.core.metrics.ProcessId
import app.taskmonitor.core.metrics.ProcessSample
import app.taskmonitor.core.metrics.treeOf
import app.taskmonitor.core.monitor.Look
import app.taskmonitor.core.monitor.apps.AppInfo
import app.taskmonitor.core.monitor.apps.FIRST_APP_ID

/**
 * A process with what it has done since the last look.
 * @property app null for a program of Android itself, and when nobody can tell which app of [sharing] it is
 * @property load share of the whole processor from 0 to 1, null at the first look
 * @property diskSpeed bytes read and written in a second, null when only root may know it
 * @property sharing the apps with the same number, when nothing tells whose process it is
 */
@Immutable
data class RunningProcess(
    val sample: ProcessSample,
    val app: AppInfo?,
    val load: Float?,
    val diskSpeed: Long?,
    val sharing: List<AppInfo> = emptyList(),
) {
    val id: ProcessId get() = sample.id

    /** The app, or all that it may be. None for a program of Android itself. */
    val possibleApps: List<AppInfo> get() = app?.let(::listOf) ?: sharing
    val memory: Long get() = sample.ownMemory
}

/** Android gives 0 to the app in front and up to 100 to the ones that are still visible beside it. */
val ProcessSample.isOnScreen: Boolean get() = oomScore in 0..LAST_VISIBLE && userId % IDS_PER_USER >= FIRST_APP_ID

private const val LAST_VISIBLE = 100
private const val FIRST_PROCESS = 1

/** What the app may see. */
enum class Reach {
    /** Android shows an app nobody but itself. */
    OwnOnly,

    /** Shizuku: all processes, but not their work with the storage, and only whole apps can be stopped. */
    Shell,

    /** Everything. */
    Root,
}

/**
 * @property openPackages apps that have a window, on the screen or among the recent ones
 * @property diskSpeedByUser bytes per second of whole apps, where the numbers of single processes are closed
 */
@Immutable
data class ProcessTable(
    override val timeMillis: Long,
    val processes: List<RunningProcess>,
    val reach: Reach,
    val openPackages: Set<String> = emptySet(),
    val diskSpeedByUser: Map<Int, Long> = emptyMap(),
    override val isCompared: Boolean = true,
) : Look {

    private val byPid = processes.associateBy { it.id.pid }

    /** False when a firmware hides the processes even from Shizuku. The first process is always there to be seen. */
    val seesOthers: Boolean = FIRST_PROCESS in byPid

    fun find(id: ProcessId): RunningProcess? = byPid[id.pid]?.takeIf { it.id == id }

    fun parentOf(process: RunningProcess): RunningProcess? = byPid[process.sample.parentPid]

    /** [process] and everything it has started, the deepest ones last. */
    fun treeOf(process: RunningProcess): List<RunningProcess> = treeOf(process, processes, RunningProcess::sample)
}
