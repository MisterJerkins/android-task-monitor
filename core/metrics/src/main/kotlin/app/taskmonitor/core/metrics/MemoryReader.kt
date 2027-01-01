package app.taskmonitor.core.metrics

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

/**
 * Memory of the phone in bytes.
 * @property available what apps may still get: free memory and files that can be thrown out at once
 * @property cached files kept in the memory to open them faster
 * @property swapTotal on phones it is almost always a compressed part of the same memory
 * @property compressed how much memory the swapped data really takes, null when it is not known
 */
@Parcelize
data class MemorySample(
    val total: Long,
    val free: Long,
    val available: Long,
    val cached: Long,
    val swapTotal: Long,
    val swapFree: Long,
    val compressed: Long?,
) : Parcelable

internal class MemoryReader(private val files: KernelFiles) {

    fun read(): MemorySample? {
        val facts = parseMeminfo(files.readText("/proc/meminfo") ?: return null)
        fun fact(name: String) = facts[name] ?: 0
        val cached = fact("Cached") + fact("Buffers") + fact("SReclaimable") - fact("Shmem")
        return MemorySample(
            total = facts["MemTotal"] ?: return null,
            free = fact("MemFree"),
            available = facts["MemAvailable"] ?: (fact("MemFree") + cached),
            cached = cached.coerceAtLeast(0),
            swapTotal = fact("SwapTotal"),
            swapFree = fact("SwapFree"),
            compressed = readCompressed(),
        )
    }

    /** `original compressed used …`: the third number counts the losses of the storage too. */
    private fun readCompressed(): Long? =
        files.readText("/sys/block/zram0/mm_stat")?.trim()?.split(spaces)?.getOrNull(2)?.toLongOrNull()
}

/** `MemTotal:        4086176 kB`. */
internal fun parseMeminfo(text: String): Map<String, Long> = text.lineSequence().mapNotNull { line ->
    val (name, value) = line.split(':', limit = 2).takeIf { it.size == 2 } ?: return@mapNotNull null
    value.trim().substringBefore(' ').toLongOrNull()?.let { name.trim() to it * 1024 }
}.toMap()

internal val spaces = Regex("\\s+")
