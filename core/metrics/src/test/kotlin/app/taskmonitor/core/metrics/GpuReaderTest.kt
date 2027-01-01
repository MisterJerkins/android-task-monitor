package app.taskmonitor.core.metrics

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class GpuReaderTest {

    private fun read(
        vararg files: Pair<String, String>,
        dumps: ServiceDumps = ServiceDumps.Closed,
    ) = GpuReader(MemoryFiles(*files), dumps).read()

    @Test
    fun `Adreno prefers the counters that more phones leave open`() {
        val sample = read(
            "/sys/class/kgsl/kgsl-3d0/gpubusy" to " 250000 1000000\n",
            "/sys/class/kgsl/kgsl-3d0/gpu_busy_percentage" to "99 %",
            "/sys/class/kgsl/kgsl-3d0/gpuclk" to "490000000",
            "/sys/class/kgsl/kgsl-3d0/max_gpuclk" to "680000000",
        )
        assertThat(sample).isEqualTo(GpuSample(0.25f, workNanos = null, frequency = 490_000, maxFrequency = 680_000, memory = null))
    }

    @Test
    fun `an Adreno that sleeps has no load, not an unknown one`() {
        assertThat(parseBusyOfTotal("      0       0")).isEqualTo(0f)
        assertThat(parseBusyOfTotal("closed")).isNull()
    }

    @Test
    fun `MediaTek gives the load first and the speed second`() {
        val sample = read(
            "/sys/kernel/ged/hal/gpu_utilization" to "37 12 51",
            "/sys/kernel/ged/hal/current_freqency" to "22 390000",
        )
        assertThat(sample?.load).isEqualTo(0.37f)
        assertThat(sample?.frequency).isEqualTo(390_000)
        assertThat(read("/proc/mtk_mali/utilization" to "ACTIVE=64 3D/TA/COMPUTE=60/3/1 OPP_IDX=4 MFG_PWR=1")?.load).isEqualTo(0.64f)
    }

    @Test
    fun `Tensor has the address of the chip in the name`() {
        val sample = read(
            "/sys/devices/platform/1f000000.mali/utilization" to "18",
            "/sys/devices/platform/1f000000.mali/cur_freq" to "302000",
            "/sys/devices/platform/14700000.ufs/utilization" to "99",
        )
        assertThat(sample?.load).isEqualTo(0.18f)
        assertThat(sample?.frequency).isEqualTo(302_000)
    }

    @Test
    fun `Exynos, Kirin and AMD have places of their own`() {
        val exynos = read("/sys/kernel/gpu/gpu_busy" to "41%\n", "/sys/kernel/gpu/gpu_clock" to "572000")
        assertThat(exynos?.load).isEqualTo(0.41f)
        assertThat(exynos?.frequency).isEqualTo(572_000)

        val kirin = read(
            "/sys/class/devfreq/gpufreq/mali_ondemand/utilisation" to "27",
            "/sys/class/devfreq/gpufreq/cur_freq" to "332000000",
        )
        assertThat(kirin?.load).isEqualTo(0.27f)
        assertThat(kirin?.frequency).isEqualTo(332_000)
        assertThat(read("/sys/class/drm/card0/device/gpu_busy_percent" to "8")?.load).isEqualTo(0.08f)
    }

    @Test
    fun `PowerVR may have nothing to say`() {
        assertThat(parsePowerVr("Driver Status: OK\nGPU Utilisation: 23%\n")).isEqualTo(0.23f)
        assertThat(parsePowerVr("GPU Utilisation: -")).isNull()
        assertThat(read("/proc/pvr/status" to "GPU Utilisation: -")).isNull()
    }

    @Test
    fun `a phone that tells only the speed`() {
        val sample = read(
            "/sys/class/devfreq/60000000.gpu/cur_freq" to "384000000",
            "/sys/class/devfreq/60000000.gpu/max_freq" to "768000000",
            "/sys/class/devfreq/soc:qcom,cpubw/cur_freq" to "1",
        )
        assertThat(sample).isEqualTo(GpuSample(load = null, workNanos = null, frequency = 384_000, maxFrequency = 768_000, memory = null))
    }

    @Test
    fun `the unit of a frequency shows in its size`() {
        assertThat(parseFrequency("585000000")).isEqualTo(585_000)
        assertThat(parseFrequency("585000")).isEqualTo(585_000)
        assertThat(parseFrequency("585")).isEqualTo(585_000)
        assertThat(parseFrequency("0")).isNull()
        assertThat(parseFrequency("off")).isNull()
    }

    @Test
    fun `impossible percents are not shown`() {
        assertThat(parsePercent("-1")).isNull()
        assertThat(parsePercent("250")).isNull()
        assertThat(parsePercent("12 %")).isEqualTo(0.12f)
    }

    @Test
    fun `where the driver is closed, the service of Android helps`() {
        val dumps = ServiceDumps { service, arguments ->
            when {
                service != "gpu" -> null
                "--gpumem" in arguments -> "Memory snapshot for GPU 0:\nGlobal total: 123456789\nProc 1234 total: 4567890\n"
                else ->
                    "GPU work information.\ngpu_id uid total_active_duration_ns total_inactive_duration_ns\n" +
                        "0 1000 500 7\n[errors:3]0 1006 4567 456\n"
            }
        }
        assertThat(read(dumps = dumps)).isEqualTo(
            GpuSample(
                load = null,
                workNanos = 5067,
                frequency = null,
                maxFrequency = null,
                memory = 123456789,
            ),
        )
    }

    @Test
    fun `a service without numbers is no number`() {
        assertThat(parseGpuMemory("GPU memory total usage map is empty")).isNull()
        assertThat(parseGpuMemory("Global total: N/A")).isNull()
        assertThat(parseGpuWork("GPU work information is not available.\n")).isNull()
        assertThat(read()).isNull()
    }

    /** `dumpsys gpu --gpuwork` of Android 12 does not know the word and prints all it has. */
    @Test
    fun `four numbers in another line are not the work of the chip`() {
        val dump = "gpu 3 GL drivers\nglDriverLoadingTime: 12600130 11000320 9800450 10100560\nangleDriverLoadingTime: \nappCount = 4\n"
        assertThat(parseGpuWork(dump)).isNull()
        val work = "gpu_id uid total_active_duration_ns total_inactive_duration_ns\n0 10100 700 5\n[x] 0 10200 300 5\n"
        assertThat(parseGpuWork(work)).isEqualTo(1000)
    }
}
