package app.taskmonitor.core.metrics

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

/**
 * Work of the storage since the start of the phone.
 * @property busyMillis time of every disk with at least one request on its way, null when only the amount of data is known
 */
@Parcelize
data class DiskSample(val readBytes: Long, val writtenBytes: Long, val busyMillis: Map<String, Long>?) : Parcelable

internal class DiskReader(private val files: KernelFiles) {

    fun read(): DiskSample? =
        files.readText("/proc/diskstats", limit = 64 * 1024)?.let(::parseDiskstats) ?: files.readText("/proc/vmstat")?.let(::parseVmstat)

    /**
     * `major minor name reads merged sectors ms writes merged sectors ms running busyMs …`.
     * Partitions repeat the numbers of their disk, and one chip often looks like several disks that work at the same time.
     */
    private fun parseDiskstats(text: String): DiskSample? {
        val disks = text.lineSequence().map { it.trim().split(spaces) }
            .filter { it.size >= 13 && wholeDisk.matches(it[2]) }
            .toList()
        if (disks.isEmpty()) return null
        return DiskSample(
            readBytes = disks.sumOf { it[5].toLong() } * SECTOR,
            writtenBytes = disks.sumOf { it[9].toLong() } * SECTOR,
            busyMillis = disks.associate { it[2] to it[12].toLong() },
        )
    }

    /** `pgpgin 123`, in kilobytes. It counts all disks together. */
    private fun parseVmstat(text: String): DiskSample? {
        val facts = text.lineSequence().map { it.split(' ') }.filter { it.size == 2 }
            .associate { (name, value) -> name to value.toLongOrNull() }
        return DiskSample(
            readBytes = (facts["pgpgin"] ?: return null) * 1024,
            writtenBytes = (facts["pgpgout"] ?: return null) * 1024,
            busyMillis = null,
        )
    }

    private companion object {
        /** The unit of the kernel, whatever the disk uses itself. */
        const val SECTOR = 512L

        /** UFS and USB, eMMC and cards, NVMe, disks of emulators. */
        val wholeDisk = Regex("sd[a-z]+|mmcblk\\d+|nvme\\d+n\\d+|vd[a-z]+|xvd[a-z]+")
    }
}
