package app.taskmonitor.core.testing

import app.taskmonitor.core.metrics.ProcessSample
import app.taskmonitor.core.metrics.ProcessSnapshot
import app.taskmonitor.core.monitor.MetricsSource
import app.taskmonitor.core.monitor.ProcessLook
import app.taskmonitor.core.monitor.device.DeviceLook
import app.taskmonitor.core.monitor.process.Reach

/** Processes as a test wants them. @property looks how often somebody has asked */
class FakeMetrics(var processes: List<ProcessSample>, val reach: Reach = Reach.Root) : MetricsSource {

    var looks = 0
        private set

    override suspend fun readProcesses(): ProcessLook {
        looks++
        return ProcessLook(ProcessSnapshot(looks * 1_000_000_000L, processes), reach)
    }

    override suspend fun readDevice(): DeviceLook = error("Nobody has asked for it")
}
