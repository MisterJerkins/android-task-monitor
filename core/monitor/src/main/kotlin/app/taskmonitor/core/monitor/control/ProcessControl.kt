package app.taskmonitor.core.monitor.control

import android.os.Build
import android.system.OsConstants
import app.taskmonitor.core.metrics.ProcessDetails
import app.taskmonitor.core.metrics.ProcessId
import app.taskmonitor.core.monitor.apps.AppInfo
import javax.inject.Inject
import kotlin.math.abs

/** The end of an action. */
sealed interface Outcome {

    data object Done : Outcome

    /** Root or Shizuku has gone away in the meantime. */
    data object NoAccess : Outcome

    /** Android keeps this app running, for example because it manages the phone. */
    data object Protected : Outcome

    /** The system has refused, [reason] is in its own words. */
    data class Refused(val reason: String) : Outcome
}

/** Priorities by the names of Windows. The numbers are those of Linux: a smaller one gets the processor sooner. */
enum class Priority(val nice: Int) {
    High(-10), AboveNormal(-5), Normal(0), BelowNormal(10), Low(19);

    companion object {
        fun of(nice: Int): Priority = entries.minBy { abs(it.nice - nice) }
    }
}

/** Acts on other processes. Whole apps can be stopped with Shizuku too, single processes obey only root. */
class ProcessControl @Inject constructor(private val commands: SystemCommands) {

    /** The same as "Force stop" in the settings: the app stays still until somebody opens it. */
    suspend fun stop(app: AppInfo): Outcome = commands.perform("am", "force-stop", "--user", "${app.userId}", app.packageName)

    suspend fun end(process: ProcessId, withChildren: Boolean): Outcome = signal(process, OsConstants.SIGKILL, withChildren)

    /** A paused process keeps its memory and does nothing at all. */
    suspend fun pause(process: ProcessId): Outcome = signal(process, OsConstants.SIGSTOP)

    suspend fun resume(process: ProcessId): Outcome = signal(process, OsConstants.SIGCONT)

    suspend fun setPriority(process: ProcessId, priority: Priority): Outcome =
        toOutcome(commands.ask { it.setPriority(process, priority.nice) })

    /** Asks the system itself: the list on the screen may be held still. */
    suspend fun isAlive(process: ProcessId): Boolean = detailsOf(process) != null

    suspend fun detailsOf(process: ProcessId): ProcessDetails? = commands.ask { it.readDetails(process) }

    suspend fun servicesOf(app: AppInfo): List<RunningService> =
        commands.run("dumpsys", "activity", "services", app.packageName)
            ?.let { parseServices(it.output, app.packageName, app.userId) }.orEmpty()

    /** `am` calls it an error in any case, only its words tell the truth. */
    suspend fun stop(service: RunningService, userId: Int): Outcome {
        val answer = commands.run("am", "stopservice", "--user", "$userId", service.component)?.output ?: return Outcome.NoAccess
        return if ("Service stopped" in answer) Outcome.Done else Outcome.Refused(answer.lines().last())
    }

    private suspend fun signal(process: ProcessId, signal: Int, withChildren: Boolean = false): Outcome =
        toOutcome(commands.ask { it.sendSignal(process, signal, withChildren) })

    private fun toOutcome(error: Int?): Outcome = when (error) {
        null -> Outcome.NoAccess
        0 -> Outcome.Done
        else -> Outcome.Refused(OsConstants.errnoName(error) ?: "$error")
    }
}

/** The switch "Restricted" of the battery settings: without a window such an app does nothing, not even after a start of the phone. */
class BackgroundLimits @Inject constructor(private val commands: SystemCommands) {

    /** Null when nobody can tell. */
    suspend fun mayWork(packageName: String, userId: Int): Boolean? =
        commands.run("cmd", "appops", "get", "--user", "$userId", packageName, OPERATION)
            ?.takeIf { it.exitCode == 0 }?.let { "ignore" !in it.output && "deny" !in it.output }

    suspend fun setMayWork(packageName: String, userId: Int, isAllowed: Boolean): Outcome =
        commands.perform("cmd", "appops", "set", "--user", "$userId", packageName, OPERATION, if (isAllowed) "allow" else "ignore")

    private companion object {
        /** Android 8 has only the weaker switch. */
        val OPERATION = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) "RUN_ANY_IN_BACKGROUND" else "RUN_IN_BACKGROUND"
    }
}
