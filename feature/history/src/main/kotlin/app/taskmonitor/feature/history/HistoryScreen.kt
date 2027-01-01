package app.taskmonitor.feature.history

import android.text.format.DateUtils
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.base.designsystem.component.AppScaffold
import app.base.designsystem.component.Choice
import app.base.designsystem.component.ChoiceGroup
import app.base.designsystem.component.EmptyState
import app.base.designsystem.component.GroupRow
import app.base.designsystem.component.IconAction
import app.base.designsystem.component.LoadingState
import app.base.designsystem.component.MessageAction
import app.base.designsystem.component.SegmentedList
import app.base.designsystem.layout.clearOfSides
import app.base.designsystem.layout.listPadding
import app.base.designsystem.layout.movingIn
import app.base.designsystem.system.rememberSettingsOpener
import app.base.designsystem.theme.tabular
import app.taskmonitor.core.monitor.apps.AppInfo
import app.taskmonitor.core.monitor.apps.ownUserId
import app.taskmonitor.core.navigation.AppKey
import app.taskmonitor.core.navigation.LocalNavigator
import app.taskmonitor.core.ui.Amounts
import app.taskmonitor.core.ui.AppPicture
import app.taskmonitor.core.ui.SettingsButton
import app.taskmonitor.core.ui.rememberAmounts
import app.base.designsystem.R as DesignR

@Composable
internal fun HistoryScreen(viewModel: HistoryViewModel = hiltViewModel()) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val navigator = LocalNavigator.current
    val snackbar = remember { SnackbarHostState() }
    val openSettings = rememberSettingsOpener(snackbar)
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose { }
    }
    HistoryContent(
        ui = ui,
        snackbar = snackbar,
        onRange = viewModel::choose,
        onSort = viewModel::sortBy,
        onAllow = { viewModel.allow { openSettings(viewModel.settings()) } },
        onOpen = { navigator.open(AppKey(it, ownUserId())) },
    )
}

/** The whole screen without a view model, so that tests can draw any state. */
@Composable
internal fun HistoryContent(
    ui: HistoryUi,
    snackbar: SnackbarHostState,
    onRange: (HistoryRange) -> Unit,
    onSort: (HistorySort) -> Unit,
    onAllow: () -> Unit,
    onOpen: (packageName: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val since = ui.since.takeIf { it > 0 }?.let { time ->
        DateUtils.formatDateTime(LocalContext.current, time, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH)
    }
    AppScaffold(
        title = stringResource(R.string.history_title),
        onBack = null,
        modifier = modifier,
        subtitle = since?.let { stringResource(if (countsMobileTraffic) R.string.history_since else R.string.history_since_wifi, it) },
        snackbar = snackbar,
        actions = {
            if (ui.isAllowed) {
                val isByTime = ui.sort == HistorySort.ScreenTime
                IconAction(
                    icon = if (isByTime) DesignR.drawable.ic_swap_vert else DesignR.drawable.ic_schedule,
                    label = stringResource(if (isByTime) R.string.history_by_traffic else R.string.history_by_time),
                    onClick = { onSort(if (isByTime) HistorySort.Traffic else HistorySort.ScreenTime) },
                )
            }
            SettingsButton()
        },
    ) { padding ->
        if (!ui.isAllowed) return@AppScaffold AccessNeeded(ui.canAllowSilently, onAllow, Modifier.padding(padding))
        val amounts = rememberAmounts()
        val apps = ui.sorted
        SegmentedList(Modifier.clearOfSides(), contentPadding = listPadding(padding)) {
            item("range") { RangeChoice(ui.range, onRange, Modifier.padding(top = 4.dp, bottom = 12.dp)) }
            if (ui.apps == null) {
                item("loading") { LoadingState(stringResource(R.string.history_loading), Modifier.fillParentMaxHeight(0.6f)) }
            } else if (apps.isEmpty()) {
                item("empty") {
                    EmptyState(DesignR.drawable.ic_history, stringResource(R.string.history_empty), Modifier.fillParentMaxHeight(0.6f))
                }
            }
            itemsIndexed(apps, key = { _, app -> app.owner.toString() }) { index, app ->
                GroupRow(
                    shapes = ListItemDefaults.segmentedShapes(index, apps.size),
                    onClick = (app.owner as? Owner.Package)?.let { { onOpen(it.name) } },
                    modifier = Modifier.movingIn(this),
                    leading = { AppPicture(app.app) },
                    supporting = app.secondFact(ui.sort, amounts)?.let { fact ->
                        { Text(fact, style = MaterialTheme.typography.bodyMedium.tabular) }
                    },
                    trailing = { Text(app.mainFact(ui.sort, amounts), style = MaterialTheme.typography.titleMediumEmphasized.tabular) },
                ) { Text(nameOf(app), maxLines = 2, overflow = TextOverflow.Ellipsis) }
            }
        }
    }
}

@Composable
private fun RangeChoice(range: HistoryRange, onRange: (HistoryRange) -> Unit, modifier: Modifier) = ChoiceGroup(
    choices = HistoryRange.entries.map { Choice(it, stringResource(it.title)) },
    selected = range,
    onSelect = onRange,
    modifier = modifier,
)

@Composable
private fun AccessNeeded(canAllowSilently: Boolean, onAllow: () -> Unit, modifier: Modifier) = EmptyState(
    icon = DesignR.drawable.ic_history,
    title = stringResource(R.string.history_access),
    modifier = modifier,
    text = stringResource(if (canAllowSilently) R.string.history_access_easy else R.string.history_access_details),
    action = MessageAction(stringResource(if (canAllowSilently) R.string.history_allow else R.string.history_open_settings), onAllow),
)

private fun AppHistory.mainFact(sort: HistorySort, amounts: Amounts): String =
    if (sort == HistorySort.ScreenTime) amounts.duration(screenMillis) else amounts.data(traffic ?: 0)

@Composable
private fun AppHistory.secondFact(sort: HistorySort, amounts: Amounts): String? = when {
    sort == HistorySort.ScreenTime -> traffic?.let { stringResource(R.string.history_traffic, amounts.data(it)) }
    screenMillis > 0 -> stringResource(R.string.history_time, amounts.duration(screenMillis))
    else -> null
}

@Composable
private fun nameOf(app: AppHistory): String = app.app?.label ?: when (val owner = app.owner) {
    is Owner.Package -> owner.name
    is Owner.Shared -> owner.apps.joinToString(transform = AppInfo::label)
    Owner.Removed -> stringResource(R.string.history_removed)
    Owner.Tethering -> stringResource(R.string.history_tethering)
    Owner.System -> stringResource(R.string.history_system)
    Owner.Unknown -> stringResource(R.string.history_unknown)
}

@get:StringRes
private val HistoryRange.title: Int
    get() = when (this) {
        HistoryRange.Today -> R.string.history_today
        HistoryRange.Week -> R.string.history_week
        HistoryRange.Month -> R.string.history_month
    }
