package app.taskmonitor.core.monitor.process

import app.taskmonitor.core.metrics.ProcessId
import app.taskmonitor.core.metrics.ProcessSample
import app.taskmonitor.core.metrics.ProcessSnapshot
import app.taskmonitor.core.monitor.apps.ProcessOwner
import app.taskmonitor.core.monitor.sampleOf
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ProcessRatesTest {

    private val rates = ProcessRates(cores = 4, ticksPerSecond = 100) { _, _, _ -> ProcessOwner() }

    private fun look(second: Int, vararg processes: ProcessSample, disk: Map<Int, Long>? = null, reach: Reach = Reach.Root) =
        rates.next(ProcessSnapshot(second * 1_000_000_000L, processes.toList(), disk), reach, emptySet(), second * 1000L)

    @Test
    fun `the first look knows no speed`() {
        val process = look(1, sampleOf(5, ticks = 1000, disk = 5000)).processes.single()
        assertThat(process.load).isNull()
        assertThat(process.diskSpeed).isNull()
    }

    @Test
    fun `all cores together are the whole processor`() {
        look(1, sampleOf(5, ticks = 1000, disk = 5000))
        val process = look(3, sampleOf(5, ticks = 1400, disk = 9000)).processes.single()
        assertThat(process.load).isEqualTo(0.5f)
        assertThat(process.diskSpeed).isEqualTo(2000)
    }

    @Test
    fun `a number that was used again begins anew`() {
        look(1, sampleOf(5, ticks = 1000))
        val table = look(2, sampleOf(5, ticks = 3, start = 99))
        assertThat(table.processes.single().load).isNull()
        assertThat(table.find(ProcessId(5, 7))).isNull()
        assertThat(table.find(ProcessId(5, 99))).isNotNull()
    }

    @Test
    fun `after a long pause nothing is known about the present`() {
        look(1, sampleOf(5, ticks = 1000))
        assertThat(look(100, sampleOf(5, ticks = 9000)).processes.single().load).isNull()
    }

    @Test
    fun `the first look with new rights has nothing to compare with`() {
        assertThat(look(1, sampleOf(5), reach = Reach.OwnOnly).isCompared).isFalse()
        assertThat(look(2, sampleOf(5), reach = Reach.OwnOnly).isCompared).isTrue()
        assertThat(look(3, sampleOf(5), sampleOf(6)).isCompared).isFalse()
        assertThat(look(4, sampleOf(5), sampleOf(6)).isCompared).isTrue()
    }

    @Test
    fun `Shizuku gives the disk of whole apps`() {
        assertThat(look(1, sampleOf(5), disk = mapOf(10_100 to 1000)).diskSpeedByUser).isEmpty()
        val table = look(2, sampleOf(5), disk = mapOf(10_100 to 4000, 10_200 to 50))
        assertThat(table.diskSpeedByUser).containsExactly(10_100, 3000L, 10_200, 50L)
    }
}
