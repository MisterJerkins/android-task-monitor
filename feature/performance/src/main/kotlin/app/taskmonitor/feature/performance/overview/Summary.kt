package app.taskmonitor.feature.performance.overview

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.taskmonitor.core.monitor.device.DeviceReading
import app.taskmonitor.core.monitor.device.used
import app.taskmonitor.core.ui.Amounts
import app.taskmonitor.feature.performance.R
import app.taskmonitor.feature.performance.Resource
import app.taskmonitor.feature.performance.detail.title

/**
 * The number of a chart in words.
 * @property value null when the phone keeps it to itself
 */
internal class Summary(val value: String?, val details: String?)

@Composable
internal fun summaryOf(resource: Resource, reading: DeviceReading?, amounts: Amounts): Summary = when (resource) {
    Resource.Cpu -> loadOrSpeed(
        load = reading?.cpu?.load?.let(amounts::percent),
        speed = reading?.cpu?.cores?.mapNotNull { it.frequency }?.maxOrNull()?.let(amounts::frequency),
        isKnown = reading?.isCompared == true,
    )
    Resource.Memory -> Summary(
        value = reading?.memory?.let { amounts.percent(it.used.toFloat() / it.total) },
        details = reading?.memory?.let { stringResource(R.string.performance_part_of, amounts.memory(it.used), amounts.memory(it.total)) },
    )
    Resource.Disk -> Summary(
        value = reading?.disk?.let { amounts.speed(it.readSpeed + it.writeSpeed) },
        details = if (reading?.isCompared == true && reading.disk == null) stringResource(R.string.performance_hidden)
        else reading?.disk?.activeShare?.let { stringResource(R.string.performance_active, amounts.percent(it)) },
    )
    Resource.Network -> Summary(
        value = reading?.network?.let { amounts.speed(it.downSpeed) },
        details = reading?.network?.let { stringResource(R.string.performance_sent, amounts.speed(it.upSpeed)) },
    )
    Resource.Gpu -> loadOrSpeed(
        load = reading?.gpu?.let { gpu ->
            val load = gpu.load?.let(amounts::percent)
            if (load != null && gpu.isRoughLoad) stringResource(R.string.performance_roughly, load) else load
        },
        speed = reading?.gpu?.frequency?.let(amounts::frequency),
        isKnown = reading?.isCompared == true,
    )
    Resource.Battery -> Summary(
        value = reading?.battery?.let { amounts.percent(it.level) },
        details = reading?.battery?.let { battery ->
            listOfNotNull(battery.state?.let { stringResource(it.title) }, battery.watts?.let(amounts::power)).joinToString(" · ")
        },
    )
}

/**
 * Without the load the speed is the next best thing, and the words say what is missing.
 * @param isKnown false for the first look, which cannot tell a load anywhere
 */
@Composable
private fun loadOrSpeed(load: String?, speed: String?, isKnown: Boolean): Summary =
    if (load != null) Summary(load, speed) else Summary(speed, if (isKnown) stringResource(R.string.performance_load_hidden) else null)
