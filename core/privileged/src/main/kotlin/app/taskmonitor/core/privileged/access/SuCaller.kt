package app.taskmonitor.core.privileged.access

import java.io.Closeable
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

internal sealed interface SuAnswer {
    class Granted(val shell: Process) : SuAnswer
    data object Denied : SuAnswer
    data object NotFound : SuAnswer
}

/** Calls `su` and finds out whether it gives root. The user sees one question at most. */
internal class SuCaller(
    private val io: CoroutineDispatcher,
    private val searchPath: List<String> = System.getenv("PATH").orEmpty().split(':'),
    private val startProcess: (List<String>) -> Process = { ProcessBuilder(it).start() },
) {
    fun isInstalled(): Boolean = searchPath.any { it.isNotEmpty() && File(it, "su").exists() }

    /** The global mount namespace shows the real mounts, but old versions of `su` do not know the option. */
    suspend fun ask(): SuAnswer = withContext(io) {
        val answer = ask(listOf("su", "--mount-master")) ?: ask(listOf("su")) ?: SuAnswer.Denied
        if (answer is SuAnswer.Granted) {
            Closeable(answer.shell::destroy).closeOnFailure { running -> closingOnCancel(running) { leaveNamespaceOfTheApp(answer.shell) } }
        }
        answer
    }

    /** Returns null when this `su` does not understand the call. */
    private suspend fun ask(command: List<String>): SuAnswer? {
        val process = try {
            startProcess(command)
        } catch (_: IOException) {
            return if (isInstalled()) SuAnswer.Denied else SuAnswer.NotFound
        }
        return Closeable(process::destroy).closeOnFailure { running ->
            closingOnCancel(running) { greet(process) }
        }
    }

    private fun greet(process: Process): SuAnswer? {
        try {
            process.outputStream.apply { write("echo $GREETING \$(id -u)\n".toByteArray()) }.flush()
        } catch (_: IOException) {
            // It has ended already, the error output tells why.
        }
        val reply = process.readReply()
        if (reply != null) return if (reply == "$GREETING 0") SuAnswer.Granted(process) else SuAnswer.Denied
        val complaint = process.errorStream.bufferedReader().readText()
        return SuAnswer.Denied.takeIf { process.waitFor() == EACCES || REFUSALS.any(complaint::contains) }
    }

    /** Since Android 11 an app sees no data of other apps, and neither does root that comes from the same place. */
    private fun leaveNamespaceOfTheApp(shell: Process) {
        val isInside = "[ \"\$(readlink /proc/self/ns/mnt)\" != \"\$(readlink /proc/1/ns/mnt)\" ]"
        val canLeave = "nsenter -t 1 -m true 2>/dev/null"
        val leave = "exec nsenter -t 1 -m -- sh -c 'echo $GREETING; exec sh'"
        try {
            shell.outputStream.apply { write("if $isInside && $canLeave; then $leave; fi; echo $GREETING\n".toByteArray()) }.flush()
            shell.readReply()
        } catch (_: IOException) {
            // The shell has ended. Whoever uses it next will notice.
        }
    }

    /** Reads byte by byte: what comes after the line belongs to the one who gets the shell. */
    private fun Process.readReply(): String? {
        val line = StringBuilder()
        while (true) {
            val next = inputStream.read()
            when {
                next == -1 -> return line.toString().takeIf { it.startsWith(GREETING) }
                next != '\n'.code -> line.append(next.toChar())
                line.startsWith(GREETING) -> return line.toString()
                else -> line.clear()
            }
        }
    }

    private companion object {
        const val GREETING = "task-monitor"

        /** The exit code of Magisk after a refusal. */
        const val EACCES = 13

        /** Magisk and its predecessors, then `su` of Android itself, which works only for adb. */
        val REFUSALS = listOf("denied", "not allowed")
    }
}
