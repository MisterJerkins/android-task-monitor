package app.taskmonitor.core.privileged.service

import android.os.Process
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import app.taskmonitor.core.metrics.KernelFiles
import app.taskmonitor.core.metrics.ProcessId
import app.taskmonitor.core.metrics.ProcessReader
import app.taskmonitor.core.metrics.ProcessSample
import app.taskmonitor.core.metrics.treeOf

/** Ends processes, pauses them and changes their priority. Before each of them the PID is checked: it may belong to another one by now. */
internal class ProcessSignals(
    private val files: KernelFiles,
    private val reader: ProcessReader,
    private val ownPid: Int = Process.myPid(),
    private val send: (pid: Int, signal: Int) -> Unit = Os::kill,
    private val setNice: (thread: Int, nice: Int) -> Unit = Process::setThreadPriority,
) {
    /** Priorities before the first change. The range has an end, so threads that were pressed together there would not find back. */
    private class Former(val nice: Int, val threads: Map<Int, Int>)

    private val former = HashMap<ProcessId, Former>()

    fun send(process: ProcessId, signal: Int, withChildren: Boolean): Int {
        val root = reader.read(process.pid)?.takeIf { it.id == process } ?: return 0
        // The parents come first: they could start the children again.
        val targets = if (withChildren) treeOf(root, reader.read().processes) { it } else listOf(root)
        if (targets.any(::isUntouchable)) return OsConstants.EPERM
        return targets.map { target -> errorOf { send(target.id.pid, signal) } }.firstOrNull { it != 0 } ?: 0
    }

    fun setPriority(process: ProcessId, nice: Int): Int {
        val now = reader.read(process.pid)?.takeIf { it.id == process } ?: return OsConstants.ESRCH
        if (isUntouchable(now)) return OsConstants.EPERM
        val present = files.list("/proc/${process.pid}/task").mapNotNull(String::toIntOrNull)
            .mapNotNull { thread -> reader.readNice(process.pid, thread)?.let { thread to it } }.toMap()
        former.keys.removeAll { reader.read(it.pid)?.id != it }
        val before = former.getOrPut(process) { Former(now.nice, present) }
        val errors = present.map { (thread, itsNice) ->
            // A new thread has taken its priority over from the others or has chosen one of its own.
            val distance = (before.threads[thread] ?: if (itsNice == now.nice) before.nice else itsNice) - before.nice
            errorOf { setNice(thread, (nice + distance).coerceIn(HIGHEST, LOWEST)) }
        }
        return errors.firstOrNull { it != 0 } ?: 0
    }

    /** The first process, the kernel and this service: without them there is nothing left to serve. */
    private fun isUntouchable(process: ProcessSample) = process.id.pid == 1 || process.isKernel || process.id.pid == ownPid

    private fun errorOf(action: () -> Unit): Int = try {
        action()
        0
    } catch (error: ErrnoException) {
        if (error.errno == OsConstants.ESRCH) 0 else error.errno
    } catch (_: SecurityException) {
        OsConstants.EPERM
    } catch (_: IllegalArgumentException) {
        0 // The thread has just ended.
    }

    private companion object {
        const val HIGHEST = -20
        const val LOWEST = 19
    }
}
