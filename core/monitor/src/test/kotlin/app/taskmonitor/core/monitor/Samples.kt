package app.taskmonitor.core.monitor

import app.taskmonitor.core.metrics.ProcessId
import app.taskmonitor.core.metrics.ProcessSample
import app.taskmonitor.core.monitor.apps.AppInfo
import app.taskmonitor.core.monitor.process.RunningProcess

internal fun sampleOf(
    pid: Int,
    name: String = "process$pid",
    parent: Int = 1,
    user: Int = 10_100,
    ticks: Long = 0,
    disk: Long? = null,
    memory: Long = 0,
    oomScore: Int? = 900,
    start: Long = 7,
) = ProcessSample(ProcessId(pid, start), parent, user, name, 'S', ticks, threads = 1, nice = 0, memory, disk, disk?.let { 0 }, oomScore)

internal fun appOf(name: String, isPartOfSystem: Boolean = false, isEssential: Boolean = false) =
    AppInfo("com.example.$name", name, userId = 0, isPartOfSystem, isEssential, updatedAt = 0)

internal fun running(sample: ProcessSample, app: AppInfo? = null, load: Float? = 0f, diskSpeed: Long? = null) =
    RunningProcess(sample, app, load, diskSpeed)
