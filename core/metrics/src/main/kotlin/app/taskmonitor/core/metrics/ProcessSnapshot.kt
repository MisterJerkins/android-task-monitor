package app.taskmonitor.core.metrics

import android.os.Parcelable
import android.system.Os
import android.system.OsConstants
import kotlinx.parcelize.Parcelize

/** Linux uses a PID again after a while, so the moment of the start belongs to the identity of a process. */
@Parcelize
data class ProcessId(val pid: Int, val startTicks: Long) : Parcelable

/**
 * One process at one moment. Null stands for what the kernel or Android keeps to itself.
 * @property name the command line for a program, the short name for a thread of the kernel
 * @property ownMemory bytes in RAM that belong to this process alone, without files and memory shared with others
 * @property readBytes from the storage since the start, only root may know it
 * @property oomScore how soon Android would end it: negative for the system, 0 on the screen, 900 and more for a cached app
 */
@Parcelize
data class ProcessSample(
    val id: ProcessId,
    val parentPid: Int,
    val userId: Int,
    val name: String,
    val state: Char,
    val cpuTicks: Long,
    val threads: Int,
    val nice: Int,
    val ownMemory: Long,
    val readBytes: Long?,
    val writtenBytes: Long?,
    val oomScore: Int?,
) : Parcelable {
    val isKernel: Boolean get() = id.pid == KERNEL_PID || parentPid == KERNEL_PID

    private companion object {
        const val KERNEL_PID = 2
    }
}

/**
 * @property takenAt nanoseconds of the clock that stands still while the phone sleeps
 * @property diskByUser bytes read and written by every app, where the numbers of single processes are closed
 * @property packages the apps that Android has loaded into a process, by its number. Programs that Android did not start are not here
 */
@Parcelize
data class ProcessSnapshot(
    val takenAt: Long,
    val processes: List<ProcessSample>,
    val diskByUser: Map<Int, Long>? = null,
    val packages: Map<Int, List<String>> = emptyMap(),
) : Parcelable

/** Android gives every user a range of UIDs for the same apps. */
const val IDS_PER_USER = 100_000

/** The unit in which the kernel counts the time of processes. It is a hundredth of a second on every Android so far. */
val TICKS_PER_SECOND: Long by lazy { Os.sysconf(OsConstants._SC_CLK_TCK).takeIf { it > 0 } ?: 100 }
