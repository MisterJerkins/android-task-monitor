package app.taskmonitor.core.monitor.device

import androidx.compose.runtime.Immutable
import app.taskmonitor.core.metrics.MemorySample
import app.taskmonitor.core.metrics.Temperatures
import app.taskmonitor.core.monitor.Look
import app.taskmonitor.core.monitor.process.Reach

/**
 * What the phone was doing at one moment. Shares go from 0 to 1, null is what this phone does not tell.
 * @property reach who has read it: with more rights a missing number may still appear
 */
@Immutable
data class DeviceReading(
    override val timeMillis: Long,
    val reach: Reach,
    val cpu: CpuReading,
    val memory: MemorySample?,
    val disk: DiskReading?,
    val gpu: GpuReading?,
    val temperatures: Temperatures,
    val network: NetworkReading?,
    val battery: BatteryReading?,
    val throttling: Throttling? = null,
    override val isCompared: Boolean = true,
) : Look

@Immutable
data class CpuReading(val load: Float?, val cores: List<CoreReading>)

/** @property frequency in kilohertz, null for a core that is switched off or a phone that does not tell */
@Immutable
data class CoreReading(val index: Int, val load: Float?, val frequency: Long?, val maxFrequency: Long?)

/**
 * Speeds in bytes per second.
 * @property activeShare part of the time with work for the storage
 */
@Immutable
data class DiskReading(val readSpeed: Long, val writeSpeed: Long, val activeShare: Float?)

@Immutable
data class NetworkReading(val downSpeed: Long, val upSpeed: Long)

/**
 * @property isRoughLoad the driver hides its load, so it comes from the times of the apps, which may overlap
 * @property frequency in kilohertz
 */
@Immutable
data class GpuReading(val load: Float?, val isRoughLoad: Boolean, val frequency: Long?, val maxFrequency: Long?, val memory: Long?)

/** What cannot be freed at once. Files in the memory do not count: Android throws them out when an app needs the place. */
val MemorySample.used: Long get() = total - available

/** How fast the cores run compared with what they can, null when the phone does not tell. */
val CpuReading.speedShare: Float?
    get() {
        val limits = cores.sumOf { it.maxFrequency ?: 0 }
        return if (limits == 0L || cores.all { it.frequency == null }) null else cores.sumOf { it.frequency ?: 0 }.toFloat() / limits
    }

val GpuReading.speedShare: Float?
    get() {
        val limit = maxFrequency ?: return null
        return frequency?.let { it.toFloat() / limit }
    }
