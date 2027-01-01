package app.taskmonitor.core.privileged.access

import android.os.RemoteException
import app.taskmonitor.core.privileged.AccessChoice
import app.taskmonitor.core.privileged.AccessFailure
import app.taskmonitor.core.privileged.AccessState
import app.taskmonitor.core.privileged.PrivilegedConnection
import app.taskmonitor.core.privileged.ServiceInfo
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** One way to the service: asks for it, starts it when it is needed and notices its end. */
internal class AccessSession(
    private val starter: ServiceStarter,
    private val choice: AccessChoice,
    private val scope: CoroutineScope,
    private val io: CoroutineDispatcher,
    private val publish: (AccessState) -> Unit,
) {
    private val changing = Mutex()

    @Volatile
    private var running: RunningService? = null

    /** Why the last start failed. Replaces [AccessState.Granted], so nothing starts again by itself. */
    private var refusal: AccessState? = null

    init {
        scope.launch {
            refresh()
            starter.changes.collect { changing.withLock { refusal = null; publishCurrent() } }
        }
    }

    /** The user has asked for this way, so a question may appear on the screen. */
    suspend fun request(): AccessState = changing.withLock {
        running?.let { AccessState.Granted(it.connection.info) } ?: start(mayAsk = true)
    }

    /** Returns the running service or starts it silently, if the user has allowed this way before. */
    suspend fun connect(): PrivilegedConnection? {
        running?.let { return it.connection }
        if (!choice.isAllowed(starter.way)) return null
        return changing.withLock {
            if (running == null && publishCurrent() is AccessState.Granted) start(mayAsk = false)
            running?.connection
        }
    }

    suspend fun release() = changing.withLock {
        choice.setAllowed(starter.way, false)
        refusal = null
        running?.let { stop(it) }
        publishCurrent()
    }

    /** Looks again after the user was in another app. A start in progress publishes its own result. */
    suspend fun refresh() {
        if (!changing.tryLock()) return
        try {
            publishCurrent()
        } finally {
            changing.unlock()
        }
    }

    private suspend fun start(mayAsk: Boolean): AccessState {
        refusal = null
        // A silent start changes nothing for the user: this way is granted all the time.
        if (mayAsk) publish(AccessState.Connecting)
        val state = try {
            AccessState.Granted(keep(starter.start(mayAsk)).connection.info)
        } catch (e: AccessRefused) {
            e.state
        } catch (e: CancellationException) {
            withContext(NonCancellable) { publishCurrent() }
            throw e
        }
        if (state !is AccessState.Granted) refusal = state
        if (state is AccessState.Denied) choice.setAllowed(starter.way, false)
        if (state is AccessState.Granted && mayAsk) choice.setAllowed(starter.way, true)
        publish(state)
        return state
    }

    private suspend fun keep(service: StartedService): RunningService {
        var isKept = false
        try {
            return RunningService(service, describe(service)).also {
                running = it
                isKept = true
                watchEnd(it)
            }
        } finally {
            if (!isKept) withContext(NonCancellable) { service.stop() }
        }
    }

    /** The first call also shows whether the code of the app works in that process. */
    private suspend fun describe(started: StartedService): ServiceInfo = try {
        withContext(io) { started.service.describe() }
    } catch (e: RemoteException) {
        throw AccessRefused(AccessState.Failed(AccessFailure.Broken))
    }

    private fun watchEnd(service: RunningService) = scope.launch {
        val hasEndedEarly = withTimeoutOrNull(SETTLING_TIME) { service.ended.join() } != null
        service.ended.join()
        changing.withLock {
            if (running !== service) return@withLock
            stop(service)
            if (hasEndedEarly) refusal = AccessState.Failed(AccessFailure.Unstable)
            publishCurrent()
        }
    }

    private suspend fun stop(service: RunningService) {
        running = null
        service.stop()
    }

    private suspend fun publishCurrent(): AccessState {
        val state = running?.let { AccessState.Granted(it.connection.info) } ?: starter.check(choice.isAllowed(starter.way))
        val couldStart = state is AccessState.PermissionNeeded || state is AccessState.Granted
        return (refusal.takeIf { couldStart } ?: state).also(publish)
    }

    private class RunningService(started: StartedService, info: ServiceInfo) {
        val connection = PrivilegedConnection(info, started.service)
        val ended = started.ended
        val stop = started.stop
    }

    private companion object {
        val SETTLING_TIME = 5.seconds
    }
}
