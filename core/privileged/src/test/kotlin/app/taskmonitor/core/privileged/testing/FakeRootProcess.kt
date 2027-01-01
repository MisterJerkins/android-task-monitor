package app.taskmonitor.core.privileged.testing

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.IBinder
import com.topjohnwu.superuser.internal.IRootServiceManager

/** The process that libsu starts through `su`, seen from the real client part of libsu. */
internal class FakeRootProcess(private val service: IBinder?) : IRootServiceManager.Stub() {

    val bound = mutableListOf<ComponentName?>()
    val unbound = mutableListOf<ComponentName>()

    /** The first thing the real process does after its start. */
    fun reportTo(context: Context) {
        val binder = Bundle().also { it.putBinder("binder", this) }
        context.sendBroadcast(
            Intent("com.topjohnwu.superuser.RECEIVER_BROADCAST")
                .setPackage(context.packageName)
                .putExtra("extra.daemon", false)
                .putExtra("extra.bundle", binder),
        )
    }

    override fun bind(intent: Intent): IBinder? {
        bound += intent.component
        return service
    }

    override fun unbind(name: ComponentName) {
        unbound += name
    }

    override fun connect(binder: IBinder) = Unit
    override fun broadcast(uid: Int) = Unit
    override fun stop(name: ComponentName, uid: Int) = Unit
}
