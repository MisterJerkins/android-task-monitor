package app.taskmonitor.core.monitor.device

import app.taskmonitor.core.metrics.CoreSample
import app.taskmonitor.core.metrics.DeviceSample
import app.taskmonitor.core.metrics.DiskSample
import app.taskmonitor.core.metrics.GpuSample
import app.taskmonitor.core.metrics.Temperatures
import app.taskmonitor.core.monitor.process.Reach
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class DeviceRatesTest {

    private val rates = DeviceRates()

    private fun look(
        second: Int,
        cores: List<CoreSample> = emptyList(),
        disk: DiskSample? = null,
        gpu: GpuSample? = null,
        network: NetworkSample? = null,
        reach: Reach = Reach.Root,
    ) = rates.next(
        DeviceLook(
            second * 1000L,
            DeviceSample(second * 1_000_000_000L, cores, null, disk, gpu, Temperatures()),
            reach,
            network,
            battery = null,
        ),
    )

    private fun core(index: Int, busy: Long?, total: Long?) = CoreSample(index, busy, total, frequency = 1000, maxFrequency = 2000)

    @Test
    fun `the load is the part of the time that was busy`() {
        look(1, listOf(core(0, 100, 1000), core(1, 0, 1000)))
        val cpu = look(2, listOf(core(0, 180, 1100), core(1, 20, 1100))).cpu
        assertThat(cpu.cores.map { it.load }).containsExactly(0.8f, 0.2f).inOrder()
        assertThat(cpu.load).isEqualTo(0.5f)
    }

    @Test
    fun `a core that is off does nothing and still counts`() {
        look(1, listOf(core(0, 100, 1000), core(1, null, null)))
        val cpu = look(2, listOf(core(0, 200, 1100), core(1, null, null))).cpu
        assertThat(cpu.load).isEqualTo(0.5f)
        assertThat(cpu.cores[1].load).isNull()
    }

    @Test
    fun `without rights there is a speed and no load`() {
        look(1, listOf(core(0, null, null)))
        val cpu = look(2, listOf(core(0, null, null))).cpu
        assertThat(cpu.load).isNull()
        assertThat(cpu.speedShare).isEqualTo(0.5f)
    }

    @Test
    fun `bytes become speeds`() {
        look(1, disk = DiskSample(1000, 0, mapOf("sda" to 100)), network = NetworkSample(50, 10))
        val reading = look(3, disk = DiskSample(5000, 600, mapOf("sda" to 1100)), network = NetworkSample(250, 10))
        assertThat(reading.disk).isEqualTo(DiskReading(readSpeed = 2000, writeSpeed = 300, activeShare = 0.5f))
        assertThat(reading.network).isEqualTo(NetworkReading(downSpeed = 100, upSpeed = 0))
    }

    @Test
    fun `a counter that starts again gives no negative speed`() {
        look(1, network = NetworkSample(5000, 5000))
        assertThat(look(2, network = NetworkSample(10, 5100)).network).isEqualTo(NetworkReading(0, 100))
    }

    @Test
    fun `the work of the apps stands in for a hidden load of the graphics`() {
        fun gpu(nanos: Long) = GpuSample(load = null, workNanos = nanos, frequency = null, maxFrequency = null, memory = null)
        look(1, gpu = gpu(0))
        val reading = checkNotNull(look(3, gpu = gpu(500_000_000)).gpu)
        assertThat(reading.load).isEqualTo(0.25f)
        assertThat(reading.isRoughLoad).isTrue()
        assertThat(look(4, gpu = gpu(5)).gpu?.load).isNull()
    }

    @Test
    fun `a long pause leaves a gap`() {
        look(1, listOf(core(0, 100, 1000)))
        assertThat(look(60, listOf(core(0, 900, 9000))).cpu.load).isNull()
    }

    @Test
    fun `a busy card counts although the storage has worked longer`() {
        look(1, disk = DiskSample(0, 0, mapOf("sda" to 900_000, "mmcblk1" to 100)))
        val disk = look(2, disk = DiskSample(0, 0, mapOf("sda" to 900_000, "mmcblk1" to 1100))).disk
        assertThat(disk?.activeShare).isEqualTo(1f)
    }

    @Test
    fun `counters of other rights are not compared`() {
        look(1, disk = DiskSample(100, 0, null), reach = Reach.Shell)
        val first = look(2, disk = DiskSample(3_000_000_000, 0, mapOf("sda" to 100)))
        assertThat(first.disk).isNull()
        assertThat(first.isCompared).isFalse()
    }

    @Test
    fun `what a VPN carries is counted once`() {
        assertThat(listOf("lo", "tun0", "wg0", "v4-rmnet_data0").all(::isCopy)).isTrue()
        assertThat(listOf("wlan0", "rmnet_data0", "eth0", "ccmni0").none(::isCopy)).isTrue()
    }
}
