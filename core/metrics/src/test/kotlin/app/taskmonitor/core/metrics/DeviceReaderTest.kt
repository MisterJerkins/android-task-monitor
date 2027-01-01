package app.taskmonitor.core.metrics

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class DeviceReaderTest {

    @Test
    fun `the load of every core, and a core that is off`() {
        val files = MemoryFiles(
            "/sys/devices/system/cpu/possible" to "0-2",
            "/proc/stat" to "cpu  10 0 10 80 0 0 0 0 0 0\ncpu0 2694 1213 2357 79888 374 195 48 0 0 0\n" +
                "cpu2 1 2 3 4 5 6 7 8 0 0\nintr 5 cpu9",
            "/sys/devices/system/cpu/cpu0/cpufreq/scaling_cur_freq" to "1804800\n",
            "/sys/devices/system/cpu/cpu0/cpufreq/cpuinfo_max_freq" to "2841600\n",
        )
        val (first, off, last) = CpuReader(files).read()
        assertThat(first).isEqualTo(CoreSample(0, busyTicks = 6507, totalTicks = 86769, frequency = 1804800, maxFrequency = 2841600))
        assertThat(off).isEqualTo(CoreSample(1, busyTicks = null, totalTicks = null, frequency = null, maxFrequency = null))
        assertThat(last.busyTicks).isEqualTo(27)
        assertThat(last.totalTicks).isEqualTo(36)
    }

    @Test
    fun `an app without rights knows only the speed of the cores`() {
        val files = MemoryFiles(
            "/sys/devices/system/cpu/possible" to "0",
            "/sys/devices/system/cpu/cpu0/cpufreq/scaling_cur_freq" to "300000",
        )
        assertThat(CpuReader(files).read().single()).isEqualTo(CoreSample(0, null, null, 300000, null))
    }

    @Test
    fun `ranges of cores`() {
        assertThat(parseRange("0-3,6")).containsExactly(0, 1, 2, 3, 6).inOrder()
        assertThat(parseRange("0")).containsExactly(0)
        assertThat(parseRange("what")).isNull()
    }

    @Test
    fun `memory with a compressed part`() {
        val files = MemoryFiles(
            "/proc/meminfo" to "MemTotal:        4000 kB\nMemFree:         1000 kB\nMemAvailable:    2000 kB\nBuffers: 10 kB\n" +
                "Cached:           800 kB\nSwapTotal:       3000 kB\nSwapFree:        1000 kB\nShmem:            50 kB\n" +
                "SReclaimable:    40 kB\n",
            "/sys/block/zram0/mm_stat" to "  2097152   524288   614400        0   700000       12        3        0        0",
        )
        assertThat(MemoryReader(files).read()).isEqualTo(
            MemorySample(
                total = 4000 * 1024,
                free = 1000 * 1024,
                available = 2000 * 1024,
                cached = 800 * 1024,
                swapTotal = 3000 * 1024,
                swapFree = 1000 * 1024,
                compressed = 614400,
            ),
        )
        files.content.remove("/sys/block/zram0/mm_stat")
        assertThat(MemoryReader(files).read()?.compressed).isNull()
    }

    @Test
    fun `disks count once, without their partitions and without memory that looks like a disk`() {
        val files = MemoryFiles(
            "/proc/diskstats" to """
                |   1       0 ram0 9 9 9 9 9 9 9 9 9 9 9 9 9 9 9 9 9
                |   7       0 loop0 9 9 9 9 9 9 9 9 9 9 9 9 9 9 9 9 9
                |   8       0 sda 54698 759 1000 16662 10 0 200 0 0 20740 16662 0 0 0 0 0 0
                |   8       1 sda1 54697 759 1000 16662 10 0 200 0 0 20736 16662 0 0 0 0 0 0
                |   8      16 sdb 1 0 24 0 0 0 0 0 0 30000 5
                | 179       0 mmcblk1 1 0 8 0 0 0 16 0 0 40 5
                | 179       1 mmcblk1p1 1 0 8 0 0 0 16 0 0 40 5
                | 253       0 dm-0 5 0 500 0 0 0 16 0 0 40 5
                | 254       0 zram0 5 0 500 0 0 0 16 0 0 40 5
            """.trimMargin(),
        )
        val busy = mapOf("sda" to 20740L, "sdb" to 30000L, "mmcblk1" to 40L)
        assertThat(DiskReader(files).read()).isEqualTo(DiskSample(readBytes = 1032 * 512, writtenBytes = 216 * 512, busy))
    }

    @Test
    fun `Shizuku knows only how much was moved`() {
        val files = MemoryFiles("/proc/vmstat" to "nr_free_pages 5\npgpgin 4935432\npgpgout 292272\n")
        assertThat(DiskReader(files).read()).isEqualTo(DiskSample(4935432L * 1024, 292272L * 1024, busyMillis = null))
        assertThat(DiskReader(MemoryFiles()).read()).isNull()
    }
}
