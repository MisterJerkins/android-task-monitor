package app.taskmonitor.core.privileged.access

import android.os.IBinder
import android.os.RemoteException
import app.taskmonitor.core.privileged.IPrivilegedService
import kotlinx.coroutines.Job

/** [ended] completes when the process of the service is gone. */
internal class StartedService(val service: IPrivilegedService, val ended: Job, val stop: suspend () -> Unit) {

    companion object {
        fun behind(binder: IBinder, stop: suspend () -> Unit): StartedService {
            val ended = Job()
            try {
                binder.linkToDeath({ ended.complete() }, 0)
            } catch (_: RemoteException) {
                ended.complete()
            }
            return StartedService(IPrivilegedService.Stub.asInterface(binder), ended, stop)
        }
    }
}
