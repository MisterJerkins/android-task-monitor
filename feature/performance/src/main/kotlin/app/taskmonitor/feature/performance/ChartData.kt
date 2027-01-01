package app.taskmonitor.feature.performance

import androidx.compose.ui.graphics.Color
import app.base.designsystem.chart.Chart
import app.base.designsystem.chart.ChartLine
import app.base.designsystem.chart.ChartPoint
import app.base.designsystem.chart.withGaps
import app.taskmonitor.core.monitor.device.DeviceReading
import app.taskmonitor.core.monitor.device.speedShare
import app.taskmonitor.core.monitor.device.used
import app.taskmonitor.core.monitor.window

/** The charge hardly moves in a minute, but the power shows at once what costs so much. Not every phone measures it. */
internal val PerformanceUi.showsPower: Boolean get() = readings.showPower

private val List<DeviceReading>.showPower: Boolean get() = any { it.battery?.watts != null }

internal fun PerformanceUi.chartOf(resource: Resource, color: Color): Chart {
    val (lines, top) = readings.linesOf(resource, color)
    return Chart(lines, top, speed.window.inWholeMilliseconds)
}

/** Lines with the value at their upper edge. */
private data class Drawing(val lines: List<ChartLine>, val top: Float)

private fun List<DeviceReading>.linesOf(resource: Resource, color: Color): Drawing = when (resource) {
    // Without the load the speed of the cores still tells whether the phone is busy.
    Resource.Cpu -> shares(color) { it.cpu.load ?: it.cpu.speedShare }
    Resource.Memory -> shares(color) { reading -> reading.memory?.let { it.used.toFloat() / it.total } }
    Resource.Disk -> speeds(color, { it.disk?.readSpeed }, { it.disk?.writeSpeed })
    Resource.Network -> speeds(color, { it.network?.downSpeed }, { it.network?.upSpeed })
    Resource.Gpu -> shares(color) { reading -> reading.gpu?.let { it.load ?: it.speedShare } }
    Resource.Battery -> if (showPower) powers(color) else shares(color) { it.battery?.level }
}

private fun List<DeviceReading>.shares(color: Color, value: (DeviceReading) -> Float?) =
    Drawing(listOf(ChartLine(toPoints(value), color)), top = 1f)

private fun List<DeviceReading>.speeds(color: Color, first: (DeviceReading) -> Long?, second: (DeviceReading) -> Long?): Drawing {
    val largest = maxOfOrNull { maxOf(first(it) ?: 0, second(it) ?: 0) } ?: 0
    val lines = listOf(
        ChartLine(toPoints { first(it)?.toFloat() }, color),
        ChartLine(toPoints { second(it)?.toFloat() }, color, isSecond = true),
    )
    return Drawing(lines, roundTop(largest).toFloat())
}

private fun List<DeviceReading>.powers(color: Color): Drawing {
    val largest = maxOf { it.battery?.watts ?: 0f }
    val top = floatArrayOf(2f, 5f, 10f, 20f, 50f, 100f).firstOrNull { it >= largest } ?: largest
    return Drawing(listOf(ChartLine(toPoints { it.battery?.watts }, color)), top)
}

private fun List<DeviceReading>.toPoints(value: (DeviceReading) -> Float?): List<ChartPoint> =
    map { ChartPoint(it.timeMillis, value(it)) }.withGaps()

/** The next step of 1, 2, 5, 10…, so that the scale does not change with every point. At least 100 kB. */
internal fun roundTop(largest: Long): Long {
    var step = 100_000L
    while (true) {
        for (factor in longArrayOf(1, 2, 5)) if (largest <= step * factor) return step * factor
        step *= 10
    }
}
