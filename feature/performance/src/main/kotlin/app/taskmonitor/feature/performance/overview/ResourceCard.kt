package app.taskmonitor.feature.performance.overview

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.base.designsystem.chart.MetricCard
import app.taskmonitor.core.ui.rememberAmounts
import app.taskmonitor.feature.performance.PerformanceUi
import app.taskmonitor.feature.performance.R
import app.taskmonitor.feature.performance.Resource
import app.taskmonitor.feature.performance.chartOf
import app.taskmonitor.feature.performance.color

/**
 * The present number of one resource and its last minute.
 * @param isOpen null where the card opens a screen of its own
 */
@Composable
internal fun ResourceCard(resource: Resource, ui: PerformanceUi, isOpen: Boolean?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val summary = summaryOf(resource, ui.latest, rememberAmounts())
    MetricCard(
        title = stringResource(resource.title),
        icon = resource.icon,
        color = resource.color,
        value = summary.value ?: stringResource(R.string.performance_unknown),
        details = summary.details,
        chart = ui.chartOf(resource, resource.color),
        onClick = onClick,
        modifier = modifier,
        isOpen = isOpen,
    )
}
