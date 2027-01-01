package app.taskmonitor.core.monitor

import app.taskmonitor.core.metrics.ProcessSnapshot
import app.taskmonitor.core.monitor.device.DeviceLook
import app.taskmonitor.core.monitor.process.Reach

/** Raw processes with everything that depends on who has read them. */
class ProcessLook(val snapshot: ProcessSnapshot, val reach: Reach, val openPackages: Set<String> = emptySet())

/** Where the raw numbers come from. Tests bring their own. */
interface MetricsSource {

    suspend fun readProcesses(): ProcessLook

    suspend fun readDevice(): DeviceLook
}
