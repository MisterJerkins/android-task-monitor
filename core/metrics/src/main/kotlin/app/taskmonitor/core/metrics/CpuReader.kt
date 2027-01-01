package app.taskmonitor.core.metrics

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

/**
 * Work of one core since the start of the phone, in ticks of the kernel, and its present speed.
 * @property busyTicks null when Android keeps the load to itself, then only the speed is known
 * @property frequency in kilohertz, null for a core that is switched off
 */
@Parcelize
data class CoreSample(
    val index: Int,
    val busyTicks: Long?,
    val totalTicks: Long?,
    val frequency: Long?,
    val maxFrequency: Long?,
) : Parcelable

/** Phones switch cores on and off, so the number of them comes from the list of possible ones. */
internal class CpuReader(private val files: KernelFiles) {

    private class Ticks(val busy: Long, val total: Long)

    private val cores: List<Int> = files.readText("/sys/devices/system/cpu/possible")?.let(::parseRange)
        ?: List(Runtime.getRuntime().availableProcessors()) { it }

    private val maxFrequencies = arrayOfNulls<Long>(cores.size)

    fun read(): List<CoreSample> {
        val ticks = files.readText("/proc/stat")?.let(::parseTicks).orEmpty()
        return cores.mapIndexed { place, core ->
            val folder = "/sys/devices/system/cpu/cpu$core/cpufreq"
            val frequency = files.readLong("$folder/scaling_cur_freq")
            // A core that is off has no speed limits either, so they are remembered once they are known.
            val limit = maxFrequencies[place] ?: files.readLong("$folder/cpuinfo_max_freq")?.also { maxFrequencies[place] = it }
            CoreSample(core, ticks[core]?.busy, ticks[core]?.total, frequency, limit)
        }
    }

    /** `cpu0 user nice system idle iowait irq softirq steal …`. */
    private fun parseTicks(text: String): Map<Int, Ticks> = text.lineSequence()
        .drop(1).takeWhile { it.startsWith("cpu") }
        .associate { line ->
            val parts = line.split(' ')
            val times = parts.drop(1).take(8).map { it.toLongOrNull() ?: 0 }
            val total = times.sum()
            parts.first().removePrefix("cpu").toInt() to Ticks(busy = total - times.getOrElse(3) { 0 } - times.getOrElse(4) { 0 }, total)
        }
}

/** `0-3,6`. */
internal fun parseRange(text: String): List<Int>? = text.split(',').flatMap { part ->
    val ends = part.split('-').map { it.trim().toIntOrNull() ?: return null }
    (ends.first()..ends.last()).toList()
}.ifEmpty { null }
