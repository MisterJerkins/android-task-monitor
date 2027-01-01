package app.taskmonitor.core.privileged.access

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import app.taskmonitor.core.privileged.AccessFailure
import app.taskmonitor.core.privileged.AccessState
import app.taskmonitor.core.privileged.PrivilegedWay
import app.taskmonitor.core.privileged.service.RootMonitorService
import com.topjohnwu.superuser.Shell
import com.topjohnwu.superuser.ipc.RootService
import java.io.IOException
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Root through `su`, the process is started by libsu. */
internal class RootStarter(
    private val context: Context,
    private val io: CoroutineDispatcher,
    private val su: SuCaller = SuCaller(io),
) : ServiceStarter {

    override val way = PrivilegedWay.Root
    override val changes = emptyFlow<Unit>()

    /**
     * libsu waits forever for a root process that has failed to start and gives no task for the next try.
     * So the last task is kept until its process answers.
     */
    private var unansweredTask: Shell.Task? = null

    override suspend fun check(isAllowed: Boolean): AccessState = withContext(io) {
        val hasSu = su.isInstalled()
        when {
            hasSu && isAllowed -> AccessState.Granted()
            hasSu || context.packageManager.findRootManager() != null -> AccessState.PermissionNeeded
            else -> AccessState.NotInstalled
        }
    }

    override suspend fun start(mayAsk: Boolean): StartedService {
        val shell = openShell()
        val connection = Connection()
        var isConnected = false
        try {
            bind(shell, connection)
            val binder = withTimeoutOrNull(START_TIMEOUT) { connection.binder.await() }
                ?: throw AccessRefused(AccessState.Failed(AccessFailure.NotStarted))
            unansweredTask = null
            isConnected = true
            return StartedService.behind(binder) { stop(shell, connection) }
        } finally {
            if (!isConnected) {
                connection.binder.cancel()
                withContext(NonCancellable) { stop(shell, connection) }
            }
        }
    }

    private suspend fun openShell(): Process {
        val answer = withTimeoutOrNull(ANSWER_TIMEOUT) { su.ask() }
            ?: throw AccessRefused(AccessState.Failed(AccessFailure.NoAnswer))
        if (answer is SuAnswer.Granted) return answer.shell
        val manager = withContext(io) { context.packageManager.findRootManager() }
        val isMissing = answer is SuAnswer.NotFound && manager == null
        throw AccessRefused(if (isMissing) AccessState.NotInstalled else AccessState.Denied(manager))
    }

    private suspend fun bind(shell: Process, connection: Connection) {
        val task = withContext(Dispatchers.Main.immediate) {
            // Without it libsu looks for the context in hidden parts of Android.
            Shell.Builder.create().setContext(context)
            val intent = Intent(context, RootMonitorService::class.java)
            RootService.bindOrTask(intent, Dispatchers.Main.asExecutor(), connection) ?: unansweredTask
        } ?: return
        unansweredTask = task
        try {
            withContext(io) { task.run(shell.outputStream, shell.inputStream, shell.errorStream) }
        } catch (e: IOException) {
            throw AccessRefused(AccessState.Failed(AccessFailure.NotStarted))
        }
    }

    private suspend fun stop(shell: Process, connection: Connection) {
        withContext(Dispatchers.Main.immediate) { RootService.unbind(connection) }
        withContext(io) { shell.outputStream.closeQuietly() }
    }

    private class Connection : ServiceConnection {
        val binder = CompletableDeferred<IBinder>()

        override fun onServiceConnected(name: ComponentName, service: IBinder) {
            val isLate = !binder.complete(service)
            if (isLate) RootService.unbind(this)
        }

        override fun onNullBinding(name: ComponentName) {
            binder.completeExceptionally(AccessRefused(AccessState.Failed(AccessFailure.Broken)))
        }

        /** [StartedService] notices the end of the process itself. */
        override fun onServiceDisconnected(name: ComponentName) = Unit
    }

    private companion object {
        val ANSWER_TIMEOUT = 60.seconds
        val START_TIMEOUT = 30.seconds
    }
}
