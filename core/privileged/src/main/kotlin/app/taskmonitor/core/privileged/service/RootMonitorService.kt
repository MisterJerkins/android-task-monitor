package app.taskmonitor.core.privileged.service

import android.content.Intent
import android.os.IBinder
import com.topjohnwu.superuser.ipc.RootService

/** Started by libsu in a root process, ends together with the app. */
internal class RootMonitorService : RootService() {
    override fun onBind(intent: Intent): IBinder = PrivilegedServiceBinder(this)
}
