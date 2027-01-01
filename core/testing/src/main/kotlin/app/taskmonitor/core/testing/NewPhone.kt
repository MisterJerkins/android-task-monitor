package app.taskmonitor.core.testing

import android.app.Application
import app.taskmonitor.core.monitor.apps.AppCatalog
import app.taskmonitor.core.monitor.apps.AppListPermission
import app.taskmonitor.core.monitor.apps.PackageChanges
import app.taskmonitor.core.monitor.control.SystemCommands
import app.taskmonitor.core.privileged.AccessChoice
import app.taskmonitor.core.privileged.IPrivilegedService
import app.taskmonitor.core.privileged.PrivilegedAccess
import app.taskmonitor.core.privileged.PrivilegedConnection
import app.taskmonitor.core.privileged.PrivilegedDoor
import app.taskmonitor.core.privileged.PrivilegedWay
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import org.robolectric.Shadows.shadowOf

/** The parts of the app on a phone. @param service null while neither root nor Shizuku is turned on */
class NewPhone(context: Application, scope: CoroutineScope, io: CoroutineDispatcher, service: IPrivilegedService? = null) {

    init {
        // An installed app has this right from its manifest.
        shadowOf(context).grantPermissions("${context.packageName}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION")
    }

    val access = PrivilegedAccess(context, NothingAllowed, scope, io)
    val door = object : PrivilegedDoor {
        override suspend fun connect(way: PrivilegedWay?) = service?.let { PrivilegedConnection(it.describe(), it) }
    }
    val commands = SystemCommands(door, io)
    val catalog = AppCatalog(context, PackageChanges(context), AppListPermission(context))

    private object NothingAllowed : AccessChoice {
        override suspend fun isAllowed(way: PrivilegedWay) = false
        override suspend fun setAllowed(way: PrivilegedWay, isAllowed: Boolean) = Unit
    }
}
