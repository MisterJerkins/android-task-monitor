package app.taskmonitor.core.privileged.access

import app.taskmonitor.core.privileged.AccessState
import app.taskmonitor.core.privileged.PrivilegedWay
import kotlinx.coroutines.flow.Flow

/** Knows how one [way] is checked, asked for and used to start the service. */
internal interface ServiceStarter {

    val way: PrivilegedWay

    /** Emits when something outside the app may have changed the answer of [check]. */
    val changes: Flow<Unit>

    /** Shows nothing to the user. [isAllowed] tells whether the user has turned this way on in the app. */
    suspend fun check(isAllowed: Boolean): AccessState

    /** The question to the user appears only when [mayAsk]. Throws [AccessRefused] when there is no service. */
    suspend fun start(mayAsk: Boolean): StartedService
}

internal class AccessRefused(val state: AccessState) : Exception("$state")
