package app.taskmonitor.core.privileged.service

import android.system.ErrnoException
import android.system.OsConstants
import app.taskmonitor.core.metrics.KernelFiles
import app.taskmonitor.core.metrics.ProcessId
import app.taskmonitor.core.metrics.ProcessReader
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ProcessSignalsTest {

    private val files = object : KernelFiles {
        val content = mutableMapOf(
            "/proc/1/stat" to stat(1, parent = 0),
            "/proc/2/stat" to stat(2, parent = 0),
            "/proc/9/stat" to stat(9, parent = 2),
            "/proc/42/stat" to stat(42, parent = 1),
            "/proc/100/stat" to stat(100, parent = 1, nice = 0),
            "/proc/100/task/100/stat" to stat(100, parent = 1, nice = 0),
            "/proc/100/task/101/stat" to stat(101, parent = 1, nice = -10),
            "/proc/100/task/102/stat" to stat(102, parent = 1, nice = 15),
            "/proc/200/stat" to stat(200, parent = 100),
            "/proc/300/stat" to stat(300, parent = 200),
            "/proc/400/stat" to stat(400, parent = 1),
        )

        override fun read(path: String, buffer: ByteArray): Int {
            val bytes = content[path]?.toByteArray() ?: return -1
            bytes.copyInto(buffer)
            return bytes.size
        }

        override fun list(path: String): List<String> =
            content.keys.filter { it.startsWith("$path/") }.map { it.removePrefix("$path/").substringBefore('/') }.distinct()
    }

    private val sent = mutableListOf<Pair<Int, Int>>()
    private val priorities = mutableListOf<Pair<Int, Int>>()
    private var refusal: Int? = null
    private val signals = ProcessSignals(
        files = files,
        reader = ProcessReader(files, pageSize = 4096, ownerOf = { 10_100 }, now = { 0 }),
        ownPid = 42,
        send = { pid, signal -> refusal?.let { throw ErrnoException("kill", it) } ?: sent.add(pid to signal) },
        setNice = { thread, nice -> priorities += thread to nice },
    )

    private fun send(
        pid: Int,
        start: Long = START,
        withChildren: Boolean = false,
    ) = signals.send(ProcessId(pid, start), SIGNAL, withChildren)

    @Test
    fun `one process gets the signal`() {
        assertThat(send(100)).isEqualTo(0)
        assertThat(sent).containsExactly(100 to SIGNAL)
    }

    @Test
    fun `a tree is ended from its root`() {
        assertThat(send(100, withChildren = true)).isEqualTo(0)
        assertThat(sent.map { it.first }).containsExactly(100, 200, 300).inOrder()
    }

    @Test
    fun `a number that belongs to another process now is left alone`() {
        assertThat(send(100, start = START - 1)).isEqualTo(0)
        assertThat(send(555)).isEqualTo(0)
        assertThat(sent).isEmpty()
    }

    @Test
    fun `the first process, the kernel and the service itself are never touched`() {
        listOf(1, 2, 9, 42).forEach { assertThat(send(it)).isEqualTo(OsConstants.EPERM) }
        assertThat(send(1, withChildren = true)).isEqualTo(OsConstants.EPERM)
        assertThat(sent).isEmpty()
    }

    @Test
    fun `a refusal is reported, the end of a process is not`() {
        refusal = OsConstants.EPERM
        assertThat(send(100)).isEqualTo(OsConstants.EPERM)
        refusal = OsConstants.ESRCH
        assertThat(send(100)).isEqualTo(0)
    }

    @Test
    fun `threads keep their order among each other`() {
        assertThat(signals.setPriority(ProcessId(100, START), nice = 10)).isEqualTo(0)
        assertThat(priorities).containsExactly(100 to 10, 101 to 0, 102 to 19)
    }

    @Test
    fun `the priority of the kernel stays`() {
        assertThat(signals.setPriority(ProcessId(9, START), nice = 10)).isEqualTo(OsConstants.EPERM)
        assertThat(signals.setPriority(ProcessId(555, START), nice = 10)).isEqualTo(OsConstants.ESRCH)
        assertThat(priorities).isEmpty()
    }

    @Test
    fun `threads that met at the end of the range find their way back`() {
        signals.setPriority(ProcessId(100, START), nice = 19)
        listOf(100, 101, 102).forEach {
            files.content["/proc/100/task/$it/stat"] = stat(it, parent = 1, priorities.last { set -> set.first == it }.second)
        }
        files.content["/proc/100/stat"] = stat(100, parent = 1, nice = 19)
        // Two threads were born in the meantime: one like the others, one with a wish of its own.
        files.content["/proc/100/task/103/stat"] = stat(103, parent = 1, nice = 19)
        files.content["/proc/100/task/104/stat"] = stat(104, parent = 1, nice = 10)
        priorities.clear()
        signals.setPriority(ProcessId(100, START), nice = 0)
        assertThat(priorities).containsExactly(100 to 0, 101 to -10, 102 to 15, 103 to 0, 104 to 10)
    }

    private companion object {
        const val SIGNAL = 9
        const val START = 77L

        fun stat(pid: Int, parent: Int, nice: Int = 0) = "$pid (p$pid) S $parent 0 0 0 -1 0 0 0 0 0 0 0 0 0 20 $nice 1 0 $START 0 0"
    }
}
