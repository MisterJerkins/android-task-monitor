package app.taskmonitor.core.privileged

import android.content.Context
import app.taskmonitor.core.privileged.access.AccessSession
import app.taskmonitor.core.privileged.access.RootStarter
import app.taskmonitor.core.privileged.access.ServiceStarter
import app.taskmonitor.core.privileged.access.ShizukuStarter
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** A running service and what it may do. Its calls block, and they fail with a `RemoteException` when it has ended. */
class PrivilegedConnection(val info: ServiceInfo, val service: IPrivilegedService)

/** The way to the service. Tests open their own. */
interface PrivilegedDoor {

    /** The service of [way], or the best one. Starts it when the user has allowed it, but never asks. */
    suspend fun connect(way: PrivilegedWay? = null): PrivilegedConnection?
}

/**
 * Root and Shizuku, both off until the user turns them on with [request].
 * After that the service starts by itself when it is needed, also after a restart of the app.
 */
class PrivilegedAccess internal constructor(
    starters: List<ServiceStarter>,
    choice: AccessChoice,
    scope: CoroutineScope,
    io: CoroutineDispatcher,
) : PrivilegedDoor {
    /** One instance for the whole app, [scope] lives as long as its process. */
    constructor(context: Context, choice: AccessChoice, scope: CoroutineScope, io: CoroutineDispatcher) :
        this(listOf(RootStarter(context, io), ShizukuStarter(context, io)), choice, scope, io)

    private val mutableStates = MutableStateFlow<Map<PrivilegedWay, AccessState>>(
        PrivilegedWay.entries.associateWith { AccessState.NotInstalled },
    )

    val states: StateFlow<Map<PrivilegedWay, AccessState>> = mutableStates.asStateFlow()

    private val sessions = starters.associate { starter ->
        starter.way to AccessSession(starter, choice, scope, io) { state ->
            mutableStates.update { it + (starter.way to state) }
        }
    }

    /** Call it only after an action of the user: the root manager or Shizuku shows its question. */
    suspend fun request(way: PrivilegedWay): AccessState = sessions.getValue(way).request()

    /** Turns [way] off and stops its service. */
    suspend fun release(way: PrivilegedWay) {
        sessions.getValue(way).release()
    }

    /** Call it when the user returns to the app. */
    suspend fun refresh() = sessions.values.forEach { it.refresh() }

    override suspend fun connect(way: PrivilegedWay?): PrivilegedConnection? =
        PrivilegedWay.entries.filter { way == null || it == way }
            .firstNotNullOfOrNull { sessions[it]?.connect() }
}
