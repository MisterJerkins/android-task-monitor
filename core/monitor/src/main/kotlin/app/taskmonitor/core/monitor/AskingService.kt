package app.taskmonitor.core.monitor

import android.os.RemoteException
import app.taskmonitor.core.privileged.PrivilegedConnection
import app.taskmonitor.core.privileged.PrivilegedDoor
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/** Null without a service, and when it has ended in the middle or something went wrong inside of it. */
internal suspend fun <T : Any> PrivilegedDoor.ask(io: CoroutineDispatcher, question: (PrivilegedConnection) -> T?): T? {
    val connection = connect() ?: return null
    return withContext(io) {
        try {
            question(connection)
        } catch (_: RemoteException) {
            null
        } catch (_: RuntimeException) {
            null // Binder hands some errors of the other side over as they are.
        }
    }
}
