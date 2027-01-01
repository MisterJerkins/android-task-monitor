package app.taskmonitor.core.metrics

import android.os.Parcelable
import android.system.ErrnoException
import android.system.Os
import kotlinx.parcelize.Parcelize

/**
 * Facts about one process that are too slow to read for all of them. Null stands for what is closed.
 * @property fairMemory its own memory and its share of the memory used together with others, as Android itself counts it (PSS)
 * @property residentMemory everything it uses in RAM, shared parts counted in full (RSS)
 * @property isFrozen Android has stopped it until it is needed again
 */
@Parcelize
data class ProcessDetails(
    val command: String,
    val program: String?,
    val fairMemory: Long?,
    val residentMemory: Long?,
    val swappedMemory: Long?,
    val openFiles: Int?,
    val securityContext: String?,
    val isFrozen: Boolean?,
) : Parcelable

class ProcessDetailsReader(private val files: KernelFiles = SystemFiles()) {

    /** Null when the process has ended. */
    fun read(process: ProcessId): ProcessDetails? {
        val folder = "/proc/${process.pid}"
        val status = files.readText("$folder/status")?.let(::parseMeminfo) ?: return null
        if (startOf(folder) != process.startTicks) return null // The number belongs to another process now.
        val shares = files.readText("$folder/smaps_rollup")?.let(::parseMeminfo).orEmpty()
        return ProcessDetails(
            command = files.readText("$folder/cmdline")?.replace('\u0000', ' ')?.trim().orEmpty(),
            program = linkOf("$folder/exe"),
            fairMemory = shares["Pss"],
            residentMemory = status["VmRSS"],
            swappedMemory = status["VmSwap"],
            openFiles = files.list("$folder/fd").size.takeIf { it > 0 },
            securityContext = files.readText("$folder/attr/current")?.trim('\u0000'),
            isFrozen = isFrozen(folder),
        )
    }

    /** The name may hold spaces and brackets, so the numbers are counted from its last one. */
    private fun startOf(folder: String): Long? =
        files.readText("$folder/stat")?.substringAfterLast(") ")?.split(' ')?.getOrNull(START_PLACE)?.toLongOrNull()

    /** `0::/uid_10040/pid_673`; the folder has moved between versions of Android, so the process itself tells where it is. */
    private fun isFrozen(folder: String): Boolean? {
        val groups = files.readText("$folder/cgroup")?.lineSequence() ?: return null
        val group = groups.firstOrNull { it.startsWith("0::/uid_") || it.startsWith("0::/apps/") } ?: return null
        val events = files.readText("/sys/fs/cgroup${group.removePrefix("0::")}/cgroup.events") ?: return null
        return "frozen 1" in events.lines()
    }

    private fun linkOf(path: String): String? = try {
        Os.readlink(path)
    } catch (_: ErrnoException) {
        null
    }

    private companion object {
        const val START_PLACE = 19
    }
}
