package app.taskmonitor.core.monitor.control

import app.base.common.IoDispatcher
import app.taskmonitor.core.monitor.ask
import app.taskmonitor.core.privileged.CommandResult
import app.taskmonitor.core.privileged.IPrivilegedService
import app.taskmonitor.core.privileged.PrivilegedDoor
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher

/** Programs of Android that run as root or as the shell user of Shizuku. */
class SystemCommands @Inject constructor(
    private val door: PrivilegedDoor,
    @param:IoDispatcher private val io: CoroutineDispatcher,
) {
    /** Null without access. */
    suspend fun run(vararg words: String): CommandResult? = ask { it.run(words) }

    /** For programs that tell the truth with their exit code. */
    suspend fun perform(vararg words: String): Outcome {
        val result = run(*words) ?: return Outcome.NoAccess
        return if (result.exitCode == 0) Outcome.Done else Outcome.Refused(reasonIn(result.output))
    }

    internal suspend fun <T : Any> ask(question: (IPrivilegedService) -> T?): T? = door.ask(io) { question(it.service) }
}

/** The words of an error stand above a long list of places in the code. Without such a list the last line says what is wrong. */
internal fun reasonIn(output: String): String =
    output.lines().run { firstOrNull { EXCEPTION in it }?.substringAfter(EXCEPTION) ?: last() }

private const val EXCEPTION = "Exception: "
