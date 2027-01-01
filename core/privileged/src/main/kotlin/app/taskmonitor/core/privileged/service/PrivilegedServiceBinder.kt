package app.taskmonitor.core.privileged.service

import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Parcel
import android.os.Process
import android.os.UserHandle
import app.taskmonitor.core.metrics.DeviceReader
import app.taskmonitor.core.metrics.DeviceSample
import app.taskmonitor.core.metrics.IDS_PER_USER
import app.taskmonitor.core.metrics.ProcessDetails
import app.taskmonitor.core.metrics.ProcessDetailsReader
import app.taskmonitor.core.metrics.ProcessId
import app.taskmonitor.core.metrics.ProcessReader
import app.taskmonitor.core.metrics.ProcessSnapshot
import app.taskmonitor.core.metrics.SystemFiles
import app.taskmonitor.core.privileged.BootReceiver
import app.taskmonitor.core.privileged.CommandResult
import app.taskmonitor.core.privileged.IPrivilegedService
import app.taskmonitor.core.privileged.ServiceInfo
import app.taskmonitor.core.privileged.readBootReceivers
import kotlin.system.exitProcess

/** The service itself, it runs as root or as the shell user. */
internal class PrivilegedServiceBinder(private val context: Context, private val trustedUsers: Set<Int>) : IPrivilegedService.Stub() {

    private val files = SystemFiles()
    private val processes = ProcessReader(files)
    private val device = DeviceReader(files, BinderDumps())
    private val details = ProcessDetailsReader(files)
    private val storage = StorageByUser()
    private val activities by lazy { context.getSystemService(ActivityManager::class.java) }
    private val signals = ProcessSignals(files, ProcessReader(files))

    /**
     * Shizuku creates the service by reflection, [RootMonitorService] by hand.
     * Shizuku also stops it from its own process, which has the same user as this one.
     */
    constructor(context: Context) : this(context, setOf(context.applicationInfo.uid, Process.myUid()))

    override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
        val caller = getCallingUid()
        if (caller !in trustedUsers) throw SecurityException("User $caller may not use this service")
        return super.onTransact(code, data, reply, flags)
    }

    override fun describe() = ServiceInfo(Process.myUid(), Process.myPid())

    override fun readProcesses(): ProcessSnapshot = synchronized(processes) {
        val snapshot = processes.read()
        snapshot.copy(packages = readPackages(), diskByUser = if (Process.myUid() == 0) null else storage.read())
    }

    /** An ordinary app would get only its own processes here. */
    private fun readPackages(): Map<Int, List<String>> =
        activities.runningAppProcesses.orEmpty().associate { it.pid to it.pkgList.orEmpty().asList() }

    override fun readDevice(): DeviceSample = synchronized(device) { device.read() }

    override fun readDetails(process: ProcessId): ProcessDetails? = details.read(process)

    /** Android tells it only to apps of the system and to root, so the old call has no replacement. */
    @Suppress("DEPRECATION")
    override fun readOpenPackages(): List<String> = activities.getRunningTasks(MOST_TASKS)
        .filter { it.numActivities > 0 }.mapNotNull { (it.baseActivity ?: it.topActivity)?.packageName }.distinct()

    override fun sendSignal(process: ProcessId, signal: Int, withChildren: Boolean): Int =
        synchronized(signals) { signals.send(process, signal, withChildren) }

    override fun setPriority(process: ProcessId, nice: Int): Int = synchronized(signals) { signals.setPriority(process, nice) }

    override fun run(command: Array<String>): CommandResult = runProgram(command.asList())

    override fun readBootReceivers(userId: Int): List<BootReceiver> = try {
        packagesOf(userId).readBootReceivers()
    } catch (_: SecurityException) {
        emptyList()
    } catch (_: ReflectiveOperationException) {
        emptyList()
    }

    /** Only the context of a user leads to their apps. Outside of an app Android does not hide this call. */
    private fun packagesOf(userId: Int): PackageManager {
        val user = UserHandle.getUserHandleForUid(userId * IDS_PER_USER)
        val create = Context::class.java.getMethod(
            "createPackageContextAsUser",
            String::class.java,
            Int::class.javaPrimitiveType,
            UserHandle::class.java,
        )
        return (create(context, "android", 0, user) as Context).packageManager
    }

    override fun destroy() = exitProcess(0)

    private companion object {
        const val MOST_TASKS = 100
    }
}
