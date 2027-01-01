package app.taskmonitor.core.monitor.process

import app.taskmonitor.core.metrics.ProcessId
import app.taskmonitor.core.metrics.ProcessSample
import app.taskmonitor.core.metrics.ProcessSnapshot
import app.taskmonitor.core.monitor.apps.ProcessOwner

/**
 * The kernel counts from the start of a process. What is going on now is the difference between two looks.
 * @param cores all of them together are the whole processor, as in Windows
 */
internal class ProcessRates(
    private val cores: Int,
    private val ticksPerSecond: Long,
    private val ownerOf: (uid: Int, name: String, loaded: List<String>) -> ProcessOwner,
) {
    private var previous: Map<ProcessId, ProcessSample> = emptyMap()
    private var previousDisk: Map<Int, Long>? = null
    private var previousTime = 0L
    private var previousReach: Reach? = null

    fun next(snapshot: ProcessSnapshot, reach: Reach, openPackages: Set<String>, timeMillis: Long): ProcessTable {
        val seconds = (snapshot.takenAt - previousTime) / NANOS_PER_SECOND
        // Who has seen only itself a moment ago has nothing to compare the others with.
        val before = if (seconds in SHORTEST_PAUSE..LONGEST_PAUSE && reach == previousReach) previous else emptyMap()
        val processes = snapshot.processes.map { now ->
            val then = before[now.id]
            val owner = if (now.isKernel) ProcessOwner() else ownerOf(now.userId, now.name, snapshot.packages[now.id.pid].orEmpty())
            RunningProcess(
                sample = now,
                app = owner.app,
                load = then?.let { loadBetween(it, now, seconds) },
                diskSpeed = then?.let { diskSpeedBetween(it, now, seconds) },
                sharing = owner.sharing,
            )
        }
        val diskByUser = if (before.isEmpty()) emptyMap() else diskSpeedByUser(snapshot.diskByUser, seconds)
        previous = snapshot.processes.associateBy(ProcessSample::id)
        previousDisk = snapshot.diskByUser
        previousTime = snapshot.takenAt
        previousReach = reach
        return ProcessTable(timeMillis, processes, reach, openPackages, diskByUser, isCompared = before.isNotEmpty())
    }

    private fun loadBetween(then: ProcessSample, now: ProcessSample, seconds: Double): Float =
        ((now.cpuTicks - then.cpuTicks) / (seconds * ticksPerSecond * cores)).toFloat().coerceIn(0f, 1f)

    private fun diskSpeedBetween(then: ProcessSample, now: ProcessSample, seconds: Double): Long? {
        fun moved(sample: ProcessSample) = sample.readBytes?.let { it + (sample.writtenBytes ?: 0) }
        return ((moved(now) ?: return null) - (moved(then) ?: return null)).coerceAtLeast(0).let { (it / seconds).toLong() }
    }

    private fun diskSpeedByUser(now: Map<Int, Long>?, seconds: Double): Map<Int, Long> {
        val then = previousDisk ?: return emptyMap()
        return now.orEmpty().mapValues { (user, bytes) -> ((bytes - (then[user] ?: 0)).coerceAtLeast(0) / seconds).toLong() }
    }

    private companion object {
        const val NANOS_PER_SECOND = 1e9

        /** After a longer pause the difference says nothing about the present. */
        const val LONGEST_PAUSE = 30.0
        const val SHORTEST_PAUSE = 0.2
    }
}
