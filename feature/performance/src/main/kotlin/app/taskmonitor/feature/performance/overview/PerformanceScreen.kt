package app.taskmonitor.feature.performance.overview

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.base.designsystem.component.AppScaffold
import app.base.designsystem.component.IconAction
import app.base.designsystem.component.LocalIsPane
import app.base.designsystem.layout.LocalWindowLayout
import app.base.designsystem.layout.WindowWidth
import app.base.designsystem.layout.clearOfSides
import app.taskmonitor.core.navigation.LocalNavigator
import app.taskmonitor.core.ui.SettingsButton
import app.taskmonitor.feature.performance.PerformanceUi
import app.taskmonitor.feature.performance.PerformanceViewModel
import app.taskmonitor.feature.performance.R
import app.taskmonitor.feature.performance.Resource
import app.taskmonitor.feature.performance.ResourceKey
import app.taskmonitor.feature.performance.detail.ResourceScreen
import app.base.designsystem.R as DesignR

@Composable
internal fun PerformanceScreen(viewModel: PerformanceViewModel = hiltViewModel()) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val navigator = LocalNavigator.current
    PerformancePanes(
        ui = ui,
        onTogglePause = viewModel::togglePause,
        onOpen = { navigator.open(ResourceKey(it)) },
    ) { ResourceScreen(it) }
}

/** A phone opens a chart over the list, a wide window shows them side by side as Windows does. */
@Composable
internal fun PerformancePanes(
    ui: PerformanceUi,
    onTogglePause: () -> Unit,
    onOpen: (Resource) -> Unit,
    modifier: Modifier = Modifier,
    page: @Composable (Resource) -> Unit,
) {
    var chosen by rememberSaveable { mutableStateOf(Resource.Cpu) }
    if (!LocalWindowLayout.current.isAtLeast(WindowWidth.Expanded)) return Overview(ui, opened = null, onTogglePause, onOpen, modifier)
    Row(modifier) {
        Overview(ui, chosen, onTogglePause, { chosen = it }, Modifier.width(LIST_WIDTH))
        CompositionLocalProvider(LocalIsPane provides true) { page(chosen) }
    }
}

@Composable
private fun Overview(
    ui: PerformanceUi,
    opened: Resource?,
    onTogglePause: () -> Unit,
    onOpen: (Resource) -> Unit,
    modifier: Modifier,
) = AppScaffold(
    title = stringResource(R.string.performance_title),
    onBack = null,
    modifier = modifier,
    subtitle = if (ui.isPaused) stringResource(R.string.performance_paused) else null,
    actions = {
        val label = if (ui.isPaused) R.string.performance_resume else R.string.performance_pause
        IconAction(
            if (ui.isPaused) DesignR.drawable.ic_play_arrow_fill else DesignR.drawable.ic_pause_fill,
            stringResource(label),
            onTogglePause,
        )
        SettingsButton()
    },
) { padding ->
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = CARD_WIDTH),
        modifier = Modifier.fillMaxSize().clearOfSides(),
        contentPadding = PaddingValues(16.dp, padding.calculateTopPadding(), 16.dp, padding.calculateBottomPadding() + 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(Resource.entries, key = { it }) { resource ->
            ResourceCard(resource, ui, isOpen = opened?.let { it == resource }, onClick = { onOpen(resource) })
        }
    }
}

private val LIST_WIDTH = 344.dp
private val CARD_WIDTH = 280.dp
