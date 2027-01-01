package app.taskmonitor.core.testing

import app.taskmonitor.core.metrics.DeviceSample
import app.taskmonitor.core.metrics.ProcessDetails
import app.taskmonitor.core.metrics.ProcessId
import app.taskmonitor.core.metrics.ProcessSnapshot
import app.taskmonitor.core.metrics.Temperatures
import app.taskmonitor.core.privileged.BootReceiver
import app.taskmonitor.core.privileged.CommandResult
import app.taskmonitor.core.privileged.IPrivilegedService
import app.taskmonitor.core.privileged.ServiceInfo

/** The service of root in the same process. It does nothing, and every test changes what it needs. */
open class FakeService : IPrivilegedService.Stub() {

    var isDestroyed = false

    override fun describe(): ServiceInfo = INFO
    override fun readProcesses() = ProcessSnapshot(takenAt = 0, emptyList())
    override fun readDevice() = DeviceSample(takenAt = 0, emptyList(), memory = null, disk = null, gpu = null, Temperatures())
    override fun readOpenPackages(): List<String> = emptyList()
    override fun readDetails(process: ProcessId): ProcessDetails? = null
    override fun sendSignal(process: ProcessId, signal: Int, withChildren: Boolean) = 0
    override fun setPriority(process: ProcessId, nice: Int) = 0
    override fun readBootReceivers(userId: Int): List<BootReceiver> = emptyList()
    override fun run(command: Array<String>) = CommandResult(0, command.joinToString(" "))

    override fun destroy() {
        isDestroyed = true
    }

    companion object {
        val INFO = ServiceInfo(userId = 0, processId = 42)
    }
}
