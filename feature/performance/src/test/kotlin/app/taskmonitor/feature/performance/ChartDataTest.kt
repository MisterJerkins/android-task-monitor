package app.taskmonitor.feature.performance

import androidx.compose.ui.graphics.Color
import app.taskmonitor.core.metrics.Temperatures
import app.taskmonitor.core.monitor.device.CoreReading
import app.taskmonitor.core.monitor.device.CpuReading
import app.taskmonitor.core.monitor.device.DeviceReading
import app.taskmonitor.core.monitor.device.DiskReading
import app.taskmonitor.core.monitor.process.Reach
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ChartDataTest {

    private fun reading(second: Int, load: Float? = 0.5f, disk: DiskReading? = null) = DeviceReading(
        timeMillis = second * 1000L,
        reach = Reach.Root,
        cpu = CpuReading(load, listOf(CoreReading(0, load, frequency = 500, maxFrequency = 2000))),
        memory = null,
        disk = disk,
        gpu = null,
        temperatures = Temperatures(),
        network = null,
        battery = null,
    )

    private fun List<DeviceReading>.valuesOf(resource: Resource) =
        PerformanceUi(this).chartOf(resource, Color.Red).lines.first().points.map {
            it.value
        }

    @Test
    fun `a pause breaks the line`() {
        val readings = listOf(reading(1), reading(3), reading(60), reading(62))
        assertThat(readings.valuesOf(Resource.Cpu)).containsExactly(0.5f, 0.5f, null, 0.5f, 0.5f).inOrder()
    }

    @Test
    fun `without a load the chart shows the speed of the cores`() {
        assertThat(listOf(reading(1, load = null)).valuesOf(Resource.Cpu)).containsExactly(0.25f)
    }

    @Test
    fun `what the phone does not tell is a gap and not a zero`() {
        assertThat(listOf(reading(1)).valuesOf(Resource.Memory)).containsExactly(null)
        assertThat(listOf(reading(1)).valuesOf(Resource.Gpu)).containsExactly(null)
    }

    @Test
    fun `speeds have two lines and a round scale`() {
        val chart = PerformanceUi(listOf(reading(1, disk = DiskReading(3_100_000, 40_000, 0.1f)))).chartOf(Resource.Disk, Color.Red)
        assertThat(chart.lines.map { it.isSecond }).containsExactly(false, true).inOrder()
        assertThat(chart.top).isEqualTo(5_000_000f)
    }

    @Test
    fun `power stays power when the current stops for a moment`() {
        val battery = checkNotNull(PerformanceSamples.whole.latest?.battery)
        val ui = PerformanceUi(listOf(reading(1).copy(battery = battery), reading(3).copy(battery = battery.copy(amperes = null))))
        assertThat(ui.showsPower).isTrue()
        val line = ui.chartOf(Resource.Battery, Color.Red).lines.single()
        assertThat(line.points.map { it.value }).containsExactly(battery.watts, null).inOrder()
    }

    @Test
    fun `the scale grows in steps`() {
        assertThat(roundTop(0)).isEqualTo(100_000)
        assertThat(roundTop(100_001)).isEqualTo(200_000)
        assertThat(roundTop(999_999)).isEqualTo(1_000_000)
        assertThat(roundTop(7_000_000_000)).isEqualTo(10_000_000_000)
    }
}
