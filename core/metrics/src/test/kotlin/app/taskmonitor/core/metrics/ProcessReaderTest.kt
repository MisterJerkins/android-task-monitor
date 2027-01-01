package app.taskmonitor.core.metrics

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ProcessReaderTest {

    private val files = MemoryFiles(
        "/proc/1/stat" to stat(1, "init", parent = 0, ticks = 5 to 7),
        "/proc/1/statm" to "2700 800 300 1 0 900 0",
        "/proc/1/cmdline" to "/system/bin/init\u0000second_stage\u0000",
        "/proc/1/io" to IO,
        "/proc/1/oom_score_adj" to "-1000\n",
        "/proc/2/stat" to stat(2, "kthreadd", parent = 0),
        "/proc/9/stat" to stat(9, "kworker/0:0H", parent = 2, nice = -20),
        "/proc/673/stat" to stat(673, "ndroid.systemui", parent = 319, ticks = 187 to 141, threads = 85, start = 527),
        "/proc/673/statm" to "3978328 33649 13229 1 0 305908 0",
        "/proc/673/cmdline" to "com.android.systemui\u0000\u0000\u0000",
        "/proc/673/io" to IO,
        "/proc/673/oom_score_adj" to "-800",
        "/proc/meminfo" to "MemTotal: 1 kB",
    )
    private val owners = mutableMapOf("/proc/1" to 0, "/proc/2" to 0, "/proc/9" to 0, "/proc/673" to 10040)
    private val reader = ProcessReader(files, pageSize = 4096, ownerOf = owners::get, now = { 42 })

    private fun find(pid: Int) = reader.read().processes.first { it.id.pid == pid }

    @Test
    fun `an app is read from the files of the kernel`() {
        val process = find(673)
        assertThat(process).isEqualTo(
            ProcessSample(
                id = ProcessId(673, startTicks = 527),
                parentPid = 319,
                userId = 10040,
                name = "com.android.systemui",
                state = 'S',
                cpuTicks = 328,
                threads = 85,
                nice = 0,
                ownMemory = (33649L - 13229) * 4096,
                readBytes = 202579968,
                writtenBytes = 36864,
                oomScore = -800,
            ),
        )
        assertThat(process.isKernel).isFalse()
    }

    @Test
    fun `threads of the kernel have a priority and no memory`() {
        val worker = find(9)
        assertThat(worker.isKernel).isTrue()
        assertThat(worker.name).isEqualTo("kworker/0:0H")
        assertThat(worker.nice).isEqualTo(-20)
        assertThat(worker.ownMemory).isEqualTo(0)
        assertThat(worker.oomScore).isNull()
    }

    @Test
    fun `brackets and spaces in a name change nothing`() {
        files.content["/proc/673/stat"] = stat(673, "a) R 1 (b", parent = 319, start = 527)
        files.content.remove("/proc/673/cmdline")
        assertThat(find(673).name).isEqualTo("a) R 1 (b")
        assertThat(find(673).parentPid).isEqualTo(319)
    }

    @Test
    fun `a copy of zygote becomes an app with another name and user`() {
        files.content["/proc/700/stat"] = stat(700, "zygote64", parent = 319, start = 900)
        files.content["/proc/700/cmdline"] = "zygote64\u0000"
        owners["/proc/700"] = 0
        assertThat(find(700).name).isEqualTo("zygote64")
        files.content["/proc/700/stat"] = stat(700, "com.example.app", parent = 319, start = 900)
        files.content["/proc/700/cmdline"] = "com.example.app:sync\u0000"
        owners["/proc/700"] = 10100
        assertThat(find(700).name).isEqualTo("com.example.app:sync")
        assertThat(find(700).userId).isEqualTo(10100)
    }

    @Test
    fun `without root nobody asks for the disk again and again`() {
        files.content.remove("/proc/1/io")
        val processes = reader.read().processes
        assertThat(processes.mapNotNull { it.readBytes }).isEmpty()
    }

    @Test
    fun `a process that ends while it is read is left out`() {
        files.content["/proc/800/stat"] = stat(800, "gone", parent = 1)
        assertThat(reader.read().processes.map { it.id.pid }).containsExactly(1, 2, 9, 673)
    }

    @Test
    fun `the priority of a single thread`() {
        files.content["/proc/673/task/680/stat"] = stat(680, "RenderThread", parent = 319, nice = -10)
        assertThat(reader.readNice(673, 680)).isEqualTo(-10)
        assertThat(reader.readNice(673, 681)).isNull()
    }

    private companion object {
        const val IO = "rchar: 38295966\nwchar: 101533\nsyscr: 31985\nsyscw: 1748\n" +
            "read_bytes: 202579968\nwrite_bytes: 36864\ncancelled_write_bytes: 0\n"

        fun stat(pid: Int, name: String, parent: Int, ticks: Pair<Int, Int> = 0 to 0, nice: Int = 0, threads: Int = 1, start: Int = 10) =
            "$pid ($name) S $parent 319 0 0 -1 1077936448 177266 0 3220 0 " +
                "${ticks.first} ${ticks.second} 0 0 20 $nice $threads 0 $start 16295231488 33649"
    }
}
