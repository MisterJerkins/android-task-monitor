package app.taskmonitor.feature.performance.detail

import android.os.SystemClock
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.base.designsystem.chart.Fact
import app.taskmonitor.core.monitor.device.BatteryHealth
import app.taskmonitor.core.monitor.device.BatteryState
import app.taskmonitor.core.monitor.device.CoreReading
import app.taskmonitor.core.monitor.device.DeviceReading
import app.taskmonitor.core.monitor.device.Throttling
import app.taskmonitor.core.monitor.device.used
import app.taskmonitor.core.ui.Amounts
import app.taskmonitor.feature.performance.PerformanceUi
import app.taskmonitor.feature.performance.R
import app.taskmonitor.feature.performance.Resource

/** The numbers below the chart. What this phone does not tell is left out. */
@Composable
internal fun factsOf(resource: Resource, ui: PerformanceUi, amounts: Amounts): List<Fact> {
    val latest = ui.latest ?: return emptyList()
    return when (resource) {
        Resource.Cpu -> cpuFacts(latest, ui, amounts)
        Resource.Memory -> memoryFacts(latest, amounts)
        Resource.Disk -> diskFacts(latest, ui, amounts)
        Resource.Network -> networkFacts(latest, amounts)
        Resource.Gpu -> gpuFacts(latest, ui, amounts)
        Resource.Battery -> batteryFacts(latest, amounts)
    }
}

@Composable
private fun fact(@StringRes label: Int, value: String?) = Fact(stringResource(label), value)

@Composable
private fun cpuFacts(latest: DeviceReading, ui: PerformanceUi, amounts: Amounts) = listOf(
    fact(R.string.performance_temperature, latest.temperatures.cpu?.let(amounts::temperature)),
    fact(R.string.performance_throttling, latest.throttling?.let { stringResource(it.title) }),
    fact(R.string.performance_uptime, amounts.duration(SystemClock.elapsedRealtime())),
    fact(R.string.performance_cores, coresInWords(latest.cpu.cores, amounts)),
    fact(R.string.performance_architecture, ui.facts?.architecture),
)

/** `4 × 1.80 GHz` and `4 × 2.84 GHz` in lines of their own: phones join cores of several kinds. */
internal fun coresInWords(cores: List<CoreReading>, amounts: Amounts): String {
    val kinds = cores.groupBy { it.maxFrequency }.toList()
    if (kinds.any { (limit) -> limit == null }) return amounts.count(cores.size)
    return kinds.joinToString("\n") { (limit, same) -> "${same.size} × ${amounts.frequency(limit ?: 0)}" }
}

@Composable
private fun memoryFacts(latest: DeviceReading, amounts: Amounts): List<Fact> {
    val memory = latest.memory ?: return emptyList()
    val swapped = memory.swapTotal - memory.swapFree
    return listOf(
        fact(R.string.performance_memory_used, amounts.memory(memory.used)),
        fact(R.string.performance_memory_available, amounts.memory(memory.available)),
        fact(R.string.performance_memory_total, amounts.memory(memory.total)),
        fact(
            R.string.performance_memory_swapped,
            if (memory.swapTotal == 0L) null
            else stringResource(R.string.performance_part_of, amounts.memory(swapped), amounts.memory(memory.swapTotal)),
        ),
    )
}

@Composable
private fun diskFacts(latest: DeviceReading, ui: PerformanceUi, amounts: Amounts) = listOf(
    fact(R.string.performance_reading, latest.disk?.let { amounts.speed(it.readSpeed) }),
    fact(R.string.performance_writing, latest.disk?.let { amounts.speed(it.writeSpeed) }),
    fact(R.string.performance_active_time, latest.disk?.activeShare?.let(amounts::percent)),
    fact(R.string.performance_storage_free, ui.facts?.storageFree?.let(amounts::data)),
    fact(R.string.performance_storage_total, ui.facts?.storageTotal?.let(amounts::data)),
)

@Composable
private fun networkFacts(latest: DeviceReading, amounts: Amounts) = listOf(
    fact(R.string.performance_down, latest.network?.let { amounts.speed(it.downSpeed) }),
    fact(R.string.performance_up, latest.network?.let { amounts.speed(it.upSpeed) }),
)

@Composable
private fun gpuFacts(latest: DeviceReading, ui: PerformanceUi, amounts: Amounts) = listOf(
    fact(R.string.performance_speed, latest.gpu?.frequency?.let(amounts::frequency)),
    fact(R.string.performance_speed_limit, latest.gpu?.maxFrequency?.let(amounts::frequency)),
    fact(R.string.performance_temperature, latest.temperatures.gpu?.let(amounts::temperature)),
    fact(R.string.performance_memory, latest.gpu?.memory?.let(amounts::memory)),
    fact(R.string.performance_driver, ui.facts?.graphics?.version),
)

@Composable
private fun batteryFacts(latest: DeviceReading, amounts: Amounts): List<Fact> {
    val battery = latest.battery ?: return emptyList()
    return listOf(
        fact(R.string.performance_battery_state, battery.state?.let { stringResource(it.title) }),
        fact(R.string.performance_battery_full_in, battery.fullInMillis?.let(amounts::duration)),
        fact(R.string.performance_power, battery.watts?.let(amounts::power)),
        fact(R.string.performance_battery_current, battery.amperes?.let(amounts::current)),
        fact(R.string.performance_battery_voltage, battery.volts?.let(amounts::voltage)),
        fact(R.string.performance_temperature, battery.temperature?.let(amounts::temperature)),
        fact(R.string.performance_battery_health, battery.health?.let { stringResource(it.title) }),
        fact(R.string.performance_battery_cycles, battery.cycles?.let(amounts::count)),
    )
}

@get:StringRes
private val Throttling.title: Int
    get() = when (this) {
        Throttling.None -> R.string.performance_throttling_none
        Throttling.Light -> R.string.performance_throttling_light
        Throttling.Strong -> R.string.performance_throttling_strong
    }

@get:StringRes
internal val BatteryState.title: Int
    get() = when (this) {
        BatteryState.Charging -> R.string.performance_battery_charging
        BatteryState.Discharging -> R.string.performance_battery_discharging
        BatteryState.Full -> R.string.performance_battery_full
        BatteryState.NotCharging -> R.string.performance_battery_not_charging
    }

@get:StringRes
private val BatteryHealth.title: Int
    get() = when (this) {
        BatteryHealth.Good -> R.string.performance_health_good
        BatteryHealth.Overheated -> R.string.performance_health_hot
        BatteryHealth.Cold -> R.string.performance_health_cold
        BatteryHealth.Dead -> R.string.performance_health_dead
        BatteryHealth.Overvoltage -> R.string.performance_health_overvoltage
        BatteryHealth.Failed -> R.string.performance_health_failed
    }
