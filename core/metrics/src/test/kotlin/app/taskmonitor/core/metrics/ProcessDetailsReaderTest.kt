package app.taskmonitor.core.metrics

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ProcessDetailsReaderTest {

    private val files = MemoryFiles(
        "/proc/673/stat" to "673 (a (b) c) S 1 0 0 0 -1 0 0 0 0 0 0 0 0 0 20 0 85 0 1 0 0",
        "/proc/673/status" to "Name:\tndroid.systemui\nVmRSS:\t  134596 kB\nRssAnon:\t   81680 kB\nVmSwap:\t     12 kB\nThreads:\t85\n",
        "/proc/673/smaps_rollup" to "12c00000-7fdc5fb000 ---p 00000000 00:00 0    [rollup]\n" +
            "Rss:  137824 kB\nPss:   59011 kB\nPss_Anon: 46601 kB\n",
        "/proc/673/cmdline" to "sh\u0000-c\u0000sleep 5\u0000",
        "/proc/673/cgroup" to "4:memory:/\n3:cpuset:/foreground\n0::/uid_10040/pid_673\n",
        "/proc/673/fd/0" to "",
        "/proc/673/fd/1" to "",
        "/sys/fs/cgroup/uid_10040/pid_673/cgroup.events" to "populated 1\nfrozen 1\n",
    )

    private fun read() = checkNotNull(ProcessDetailsReader(files).read(ProcessId(673, 1)))

    @Test
    fun `root sees everything`() {
        val details = read()
        assertThat(details.command).isEqualTo("sh -c sleep 5")
        assertThat(details.fairMemory).isEqualTo(59011L * 1024)
        assertThat(details.residentMemory).isEqualTo(134596L * 1024)
        assertThat(details.swappedMemory).isEqualTo(12L * 1024)
        assertThat(details.openFiles).isEqualTo(2)
        assertThat(details.isFrozen).isTrue()
    }

    @Test
    fun `the new folders of Android 17 are found too`() {
        files.content["/proc/673/cgroup"] = "0::/apps/uid_10040/pid_673\n"
        files.content["/sys/fs/cgroup/apps/uid_10040/pid_673/cgroup.events"] = "populated 1\nfrozen 0\n"
        assertThat(read().isFrozen).isFalse()
    }

    @Test
    fun `what Shizuku may not read stays unknown`() {
        listOf("/proc/673/smaps_rollup", "/proc/673/fd/0", "/proc/673/fd/1", "/proc/673/cgroup").forEach(files.content::remove)
        val details = read()
        assertThat(details.fairMemory).isNull()
        assertThat(details.openFiles).isNull()
        assertThat(details.isFrozen).isNull()
    }

    @Test
    fun `a process that has ended has no details`() {
        assertThat(ProcessDetailsReader(files).read(ProcessId(5, 1))).isNull()
    }

    @Test
    fun `another process with the same number is not mixed up with it`() {
        assertThat(ProcessDetailsReader(files).read(ProcessId(673, startTicks = 2))).isNull()
    }
}
