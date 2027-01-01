package app.taskmonitor.core.monitor.device

import app.taskmonitor.core.metrics.CoreSample
import app.taskmonitor.core.metrics.DeviceSample
import app.taskmonitor.core.metrics.DiskSample
import app.taskmonitor.core.metrics.GpuSample
import app.taskmonitor.core.monitor.process.Reach

/** Bytes that all networks have moved since the start of the phone. */
data class NetworkSample(val received: Long, val sent: Long)

/** Everything that was read at one moment. */
class DeviceLook(
    val timeMillis: Long,
    val sample: DeviceSample,
    val reach: Reach,
    val network: NetworkSample?,
    val battery: BatteryReading?,
    val throttling: Throttling? = null,
)

/** Turns counters into what is going on now. The first look has nothing to compare with. */
internal class DeviceRates {

    private var previous: DeviceLook? = null

    fun next(look: DeviceLook): DeviceReading {
        // Other rights open other counters, and those cannot be compared.
        val before = previous?.takeIf { it.reach == look.reach && look.secondsSince(it) in SHORTEST_PAUSE..LONGEST_PAUSE }
        val seconds = before?.let { look.secondsSince(it) } ?: 0.0
        previous = look
        val sample = look.sample
        return DeviceReading(
            timeMillis = look.timeMillis,
            reach = look.reach,
            cpu = cpuBetween(before?.sample, sample),
            memory = sample.memory,
            disk = before?.sample?.disk?.let { then -> sample.disk?.let { diskBetween(then, it, seconds) } },
            gpu = sample.gpu?.let { gpuBetween(before?.sample?.gpu, it, seconds) },
            temperatures = sample.temperatures,
            network = before?.network?.let { then -> look.network?.let { networkBetween(then, it, seconds) } },
            battery = look.battery,
            throttling = look.throttling,
            isCompared = before != null,
        )
    }

    private fun cpuBetween(then: DeviceSample?, now: DeviceSample): CpuReading {
        val before = then?.cores.orEmpty().associateBy(CoreSample::index)
        val cores = now.cores.map { core ->
            CoreReading(core.index, before[core.index]?.let { loadBetween(it, core) }, core.frequency, core.maxFrequency)
        }
        val known = cores.mapNotNull(CoreReading::load)
        // A core that is switched off does nothing, and it still belongs to the whole.
        return CpuReading(load = if (known.isEmpty()) null else known.sum() / cores.size, cores)
    }

    private fun loadBetween(then: CoreSample, now: CoreSample): Float? {
        val total = (now.totalTicks ?: return null) - (then.totalTicks ?: return null)
        val busy = (now.busyTicks ?: return null) - (then.busyTicks ?: return null)
        return if (total <= 0) null else (busy.toFloat() / total).coerceIn(0f, 1f)
    }

    private fun diskBetween(then: DiskSample, now: DiskSample, seconds: Double) = DiskReading(
        readSpeed = speed(then.readBytes, now.readBytes, seconds),
        writeSpeed = speed(then.writtenBytes, now.writtenBytes, seconds),
        // One chip often looks like several disks that work at the same time, so the busiest one speaks for all.
        activeShare = now.busyMillis?.mapNotNull { (disk, busy) -> then.busyMillis?.get(disk)?.let { busy - it } }?.maxOrNull()
            ?.let { (it / (seconds * 1000)).toFloat().coerceIn(0f, 1f) },
    )

    private fun gpuBetween(then: GpuSample?, now: GpuSample, seconds: Double): GpuReading {
        val worked = now.workNanos?.let { work -> then?.workNanos?.let { work - it } }
        // Android sometimes empties its table and counts anew.
        val rough = worked?.takeIf { it >= 0 }?.let { (it / (seconds * 1e9)).toFloat().coerceAtMost(1f) }
        return GpuReading(now.load ?: rough, isRoughLoad = now.load == null, now.frequency, now.maxFrequency, now.memory)
    }

    private fun networkBetween(then: NetworkSample, now: NetworkSample, seconds: Double) =
        NetworkReading(speed(then.received, now.received, seconds), speed(then.sent, now.sent, seconds))

    /** Counters start again when a card is taken out or a network goes away. */
    private fun speed(then: Long, now: Long, seconds: Double): Long = ((now - then).coerceAtLeast(0) / seconds).toLong()

    private fun DeviceLook.secondsSince(before: DeviceLook): Double = (sample.takenAt - before.sample.takenAt) / 1e9

    private companion object {
        const val SHORTEST_PAUSE = 0.2

        /** After a longer pause the difference says nothing about the present. */
        const val LONGEST_PAUSE = 30.0
    }
}
