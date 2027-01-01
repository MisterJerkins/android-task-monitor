package app.taskmonitor.core.metrics

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ThermalReaderTest {

    @Test
    fun `only the present values of the sensors count`() {
        val dump = """
            |IsStatusOverride: false
            |Thermal Status: 0
            |Cached temperatures:
            |	Temperature{mValue=99.0, mType=0, mName=CPU0, mStatus=0}
            |HAL Ready: true
            |HAL connection:
            |	ThermalHAL 2.0 connected: yes
            |Current temperatures from HAL:
            |	Temperature{mValue=41.5, mType=0, mName=CPU0, mStatus=0}
            |	Temperature{mValue=47.25, mType=0, mName=CPU7, mStatus=0}
            |	Temperature{mValue=39.0, mType=1, mName=GPU, mStatus=0}
            |	Temperature{mValue=33.1, mType=3, mName=skin, mStatus=0}
            |	Temperature{mValue=3800.0, mType=6, mName=vbat, mStatus=0}
            |Current cooling devices from HAL:
            |	CoolingDevice{mValue=0, mType=2, mName=thermal-cpufreq-0}
            |Temperature static thresholds from HAL:
            |	Temperature{mValue=120.0, mType=0, mName=limit, mStatus=0}
        """.trimMargin()
        assertThat(parseThermalService(dump)).isEqualTo(Temperatures(cpu = 47.25f, gpu = 39f))
    }

    @Test
    fun `an emulator has no sensors`() {
        assertThat(parseThermalService("Thermal Status: 0\nCached temperatures:\nHAL Ready: false\n")).isEqualTo(Temperatures())
        assertThat(ThermalReader(MemoryFiles(), ServiceDumps.Closed).read()).isEqualTo(Temperatures())
    }

    @Test
    fun `zones speak different units, and broken ones are left out`() {
        val files = MemoryFiles(
            "/sys/class/thermal/thermal_zone0/type" to "cpu-1-0-usr",
            "/sys/class/thermal/thermal_zone0/temp" to "45200",
            "/sys/class/thermal/thermal_zone1/type" to "cpu-1-1-usr",
            "/sys/class/thermal/thermal_zone1/temp" to "-274000",
            "/sys/class/thermal/thermal_zone2/type" to "gpuss-0-usr",
            "/sys/class/thermal/thermal_zone2/temp" to "41",
            "/sys/class/thermal/thermal_zone3/type" to "pm8350_tz",
            "/sys/class/thermal/thermal_zone3/temp" to "77000",
            "/sys/class/thermal/cooling_device0/type" to "cpu-fan",
        )
        assertThat(ThermalReader(files, ServiceDumps.Closed).read()).isEqualTo(Temperatures(cpu = 45.2f, gpu = 41f))
    }

    @Test
    fun `zero and impossible heat are no temperatures`() {
        assertThat(toCelsius(0)).isNull()
        assertThat(toCelsius(150)).isNull()
        assertThat(toCelsius(-40_001)).isNull()
        assertThat(toCelsius(36_600)).isEqualTo(36.6f)
        assertThat(toCelsius(36)).isEqualTo(36f)
    }

    @Test
    fun `what the service does not see the app may see`() {
        assertThat(Temperatures(cpu = 40f).orElse(Temperatures(cpu = 50f, gpu = 45f))).isEqualTo(Temperatures(cpu = 40f, gpu = 45f))
    }
}
