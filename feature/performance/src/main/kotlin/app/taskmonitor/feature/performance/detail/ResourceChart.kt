package app.taskmonitor.feature.performance.detail

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import app.base.designsystem.chart.ChartCard
import app.base.designsystem.chart.ChartNotes
import app.base.designsystem.component.SmallButton
import app.taskmonitor.core.monitor.at
import app.taskmonitor.core.monitor.step
import app.taskmonitor.core.ui.Amounts
import app.taskmonitor.core.ui.rememberAmounts
import app.taskmonitor.feature.performance.PerformanceUi
import app.taskmonitor.feature.performance.R
import app.taskmonitor.feature.performance.Resource
import app.taskmonitor.feature.performance.chartOf
import app.taskmonitor.feature.performance.color
import app.taskmonitor.feature.performance.overview.summaryOf
import app.taskmonitor.feature.performance.showsPower
import app.base.designsystem.R as DesignR

/**
 * The large chart with its present value.
 * @param moment a point of the past the user has touched, null for the present
 * @param onMoment null for a chart that cannot be asked
 * @param tellsWho the page has a list of who was busy at that moment
 */
@Composable
internal fun ResourceChart(
    resource: Resource,
    ui: PerformanceUi,
    moment: Long?,
    onMoment: ((Long?) -> Unit)?,
    tellsWho: Boolean,
    modifier: Modifier = Modifier,
) {
    val amounts = rememberAmounts()
    // The reading of a chosen moment stays even when the monitor has forgotten it.
    val chosen = remember(moment) { moment?.let { ui.readings.at(it, ui.speed.step) } }
    val shown = if (moment == null) ui.latest else chosen
    val summary = summaryOf(resource, shown, amounts)
    val chart = ui.chartOf(resource, resource.color)
    val value = summary.value ?: stringResource(R.string.performance_unknown)
    val seconds = (chart.shownMillis / 1000).toInt().coerceAtLeast(1)
    ChartCard(
        value = value,
        details = summary.details,
        chart = chart,
        notes = ChartNotes(
            start = pluralStringResource(R.plurals.performance_window, seconds, seconds),
            end = stringResource(R.string.performance_up_to, limitOf(resource, chart.top, ui, amounts)),
            lines = lineNames(resource, ui),
            hint = if (tellsWho) stringResource(R.string.performance_touch_hint) else null,
        ),
        description = stringResource(R.string.performance_chart, stringResource(resource.title), value),
        modifier = modifier,
        marker = moment,
        onTouch = onMoment,
        action = if (moment == null || onMoment == null) null else (
            {
                SmallButton(stringResource(R.string.performance_to_present), { onMoment(null) }, icon = DesignR.drawable.ic_play_arrow)
            }
            ),
    )
}

@Composable
private fun lineNames(resource: Resource, ui: PerformanceUi): List<String> = when {
    resource == Resource.Disk -> listOf(R.string.performance_reading, R.string.performance_writing)
    resource == Resource.Network -> listOf(R.string.performance_down, R.string.performance_up)
    resource == Resource.Battery && ui.showsPower -> listOf(R.string.performance_power)
    else -> emptyList()
}.map { stringResource(it) }

private fun limitOf(resource: Resource, top: Float, ui: PerformanceUi, amounts: Amounts): String = when {
    resource == Resource.Disk || resource == Resource.Network -> amounts.speed(top.toLong())
    resource == Resource.Battery && ui.showsPower -> amounts.power(top)
    else -> amounts.percent(top)
}
