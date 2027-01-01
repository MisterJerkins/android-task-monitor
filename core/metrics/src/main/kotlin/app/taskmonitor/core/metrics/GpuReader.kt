package app.taskmonitor.core.metrics

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

/**
 * The graphics chip.
 * @property load from 0 to 1, as the driver counts it
 * @property workNanos time that all apps together have kept the chip busy, for phones whose driver hides the load
 * @property frequency in kilohertz
 * @property memory bytes it uses now, they are a part of the usual memory
 */
@Parcelize
data class GpuSample(
    val load: Float?,
    val workNanos: Long?,
    val frequency: Long?,
    val maxFrequency: Long?,
    val memory: Long?,
) : Parcelable

/** Every maker of chips has files of its own. The ones that answer first are used from then on. */
internal class GpuReader(private val files: KernelFiles, private val dumps: ServiceDumps) {

    private class Source<T>(val path: String, val parse: (String) -> T?)

    private val loadSource by lazy { loadSources().firstReadable() }
    private val frequencySource by lazy { frequencySources().firstReadable() }
    private val maxFrequency by lazy { maxFrequencySources().firstNotNullOfOrNull { it.read() } }
    private val memory = Rarely(MEMORY_ROUNDS) { dumps.ask("gpu", "--gpumem")?.let(::parseGpuMemory) }

    fun read(): GpuSample? {
        val load = loadSource?.read()
        val sample = GpuSample(
            load = load,
            workNanos = if (loadSource == null) dumps.ask("gpu", "--gpuwork")?.let(::parseGpuWork) else null,
            frequency = frequencySource?.read(),
            maxFrequency = maxFrequency,
            memory = memory.read(),
        )
        return sample.takeIf { it.run { load ?: workNanos ?: frequency ?: memory } != null }
    }

    private fun loadSources() = listOf<Source<Float>>(
        Source("$ADRENO/gpubusy", ::parseBusyOfTotal),
        Source("$ADRENO/gpu_busy_percentage", ::parsePercent),
        Source("/sys/kernel/gpu/gpu_busy", ::parsePercent), // Exynos and Xclipse
        Source("/sys/kernel/ged/hal/gpu_utilization", ::parsePercent), // MediaTek, the first of three numbers
        Source("/sys/kernel/debug/ged/hal/gpu_utilization", ::parsePercent),
        Source("/proc/mtk_mali/utilization") { text -> parsePercent(text.substringAfter("ACTIVE=", "")) },
        Source("/proc/pvr/status", ::parsePowerVr),
        Source("/sys/kernel/debug/pvr/status", ::parsePowerVr),
        Source("/sys/class/devfreq/gpufreq/mali_ondemand/utilisation", ::parsePercent), // Kirin
        Source("/sys/class/drm/card0/device/gpu_busy_percent", ::parsePercent), // AMD
    ) + platformFolders().map { Source("$it/utilization", ::parsePercent) }

    private fun frequencySources() = listOf<Source<Long>>(
        Source("$ADRENO/gpuclk", ::parseFrequency),
        Source("$ADRENO/clock_mhz", ::parseFrequency),
        // The driver itself spells it this way.
        Source("/sys/kernel/ged/hal/current_freqency") { text -> text.split(spaces).getOrNull(1)?.let(::parseFrequency) },
        Source("/sys/kernel/gpu/gpu_clock", ::parseFrequency),
        Source("/sys/class/drm/card0/gt_cur_freq_mhz", ::parseFrequency),
    ) + (platformFolders() + scalingFolders()).map { Source("$it/cur_freq", ::parseFrequency) }

    private fun maxFrequencySources() = listOf<Source<Long>>(
        Source("$ADRENO/max_gpuclk", ::parseFrequency),
        Source("/sys/kernel/gpu/gpu_max_clock", ::parseFrequency),
        Source("/sys/class/drm/card0/gt_max_freq_mhz", ::parseFrequency),
    ) + scalingFolders().map { Source("$it/max_freq", ::parseFrequency) }

    /** The address of the chip is a part of the name, as in `1f000000.mali`. */
    private fun platformFolders() = files.list("/sys/devices/platform").filter { it.endsWith(".mali") }.map { "/sys/devices/platform/$it" }

    private fun scalingFolders() = files.list("/sys/class/devfreq")
        .filter { name -> graphicsNames.any { it in name.lowercase() } }.map { "/sys/class/devfreq/$it" }

    /** A chip at rest may have nothing to say at the first look, so being readable is enough. */
    private fun <T> List<Source<T>>.firstReadable(): Source<T>? = firstOrNull { files.readText(it.path) != null }

    private fun <T> Source<T>.read(): T? = files.readText(path)?.let(parse)

    private companion object {
        const val ADRENO = "/sys/class/kgsl/kgsl-3d0"
        const val MEMORY_ROUNDS = 3
        val graphicsNames = listOf("gpu", "mali", "kgsl", "g3d")
    }
}

/** `34`, `34 %` or `34 12 66`. */
internal fun parsePercent(text: String): Float? =
    text.trim().takeWhile(Char::isDigit).toFloatOrNull()?.takeIf { it <= 100 }?.div(100)

/** `busy total` of the last second. Two zeros mean that the chip has slept. */
internal fun parseBusyOfTotal(text: String): Float? {
    val (busy, total) = text.trim().split(spaces).mapNotNull(String::toFloatOrNull).takeIf { it.size == 2 } ?: return null
    return if (total <= 0) 0f else (busy / total).coerceIn(0f, 1f)
}

/** A line `GPU Utilisation: 23%`, or `-` when nothing is known. */
internal fun parsePowerVr(text: String): Float? =
    text.lineSequence().firstOrNull { "Utilisation" in it }?.substringAfter(':')?.let(::parsePercent)

/** Drivers count in hertz, kilohertz or megahertz. No graphics chip is so slow or so fast that these could be mixed up. */
internal fun parseFrequency(text: String): Long? = when (val value = text.trim().takeWhile(Char::isDigit).toLongOrNull()) {
    null, 0L -> null
    in 1..9_999 -> value * 1000
    in 10_000..9_999_999 -> value
    else -> value / 1000
}

/** `Global total: 123456`, in bytes. */
internal fun parseGpuMemory(dump: String): Long? =
    dump.lineSequence().firstOrNull { it.trim().startsWith("Global total:") }?.substringAfter(':')?.trim()?.toLongOrNull()

/**
 * Lines `gpu uid active inactive`, in nanoseconds. A line may begin with a note in brackets.
 * Before Android 13 the service answers with everything it knows, and other lines there hold four numbers too, but never alone.
 */
internal fun parseGpuWork(dump: String): Long? = dump.lineSequence()
    .map { line -> line.substringAfter(']').trim().split(spaces).map(String::toLongOrNull) }
    .filter { it.size == 4 && null !in it }
    .mapNotNull { it[2] }.toList().takeIf { it.isNotEmpty() }?.sum()
