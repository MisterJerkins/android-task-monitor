package app.taskmonitor.feature.processes.list

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import app.base.designsystem.component.AppScaffold
import app.base.designsystem.component.IconAction
import app.base.designsystem.component.SearchField
import app.base.designsystem.layout.LocalWindowLayout
import app.base.designsystem.layout.WindowWidth
import app.base.designsystem.system.rememberPermissionRequest
import app.taskmonitor.core.monitor.apps.AppListPermission
import app.taskmonitor.core.monitor.process.GroupKey
import app.taskmonitor.core.navigation.AccessKey
import app.taskmonitor.core.navigation.LocalNavigator
import app.taskmonitor.core.settings.ProcessSortKey
import app.taskmonitor.core.ui.SettingsButton
import app.taskmonitor.feature.processes.R
import app.base.designsystem.R as DesignR

@Composable
internal fun ProcessesScreen(viewModel: ProcessesViewModel = hiltViewModel()) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val navigator = LocalNavigator.current
    val askForNames = rememberPermissionRequest { viewModel.lookAgain() }
    val pane = rememberNavBackStack()
    val focus = LocalFocusManager.current
    val hasPane = LocalWindowLayout.current.isAtLeast(WindowWidth.Large)
    val open: (NavKey) -> Unit = { key ->
        if (hasPane) {
            focus.clearFocus() // The list stays on the screen, but the typing is over.
            pane.clear()
            pane += key
        } else {
            navigator.open(key)
        }
    }
    val actions = ProcessesActions(
        onSort = viewModel::sortBy,
        onToggle = viewModel::toggle,
        onTogglePause = viewModel::togglePause,
        onTouch = viewModel::touch,
        onConnect = { navigator.open(AccessKey) },
        onShowNames = { askForNames(AppListPermission.NAME) },
        onOpen = open,
    )
    Row {
        ProcessesContent(ui, viewModel.query, actions, Modifier.weight(1f), opened = pane.firstOrNull().takeIf { hasPane })
        if (hasPane) TaskPane(pane, onLeave = navigator::open, Modifier.width(PANE_WIDTH))
    }
}

internal class ProcessesActions(
    val onSort: (ProcessSortKey) -> Unit = {},
    val onToggle: (GroupKey) -> Unit = {},
    val onTogglePause: () -> Unit = {},
    val onTouch: (Boolean) -> Unit = {},
    val onConnect: () -> Unit = {},
    val onShowNames: () -> Unit = {},
    val onOpen: (NavKey) -> Unit = {},
)

/**
 * The whole screen without a view model, so that tests can draw any state.
 * @param opened the page that stands beside the list
 */
@Composable
internal fun ProcessesContent(
    ui: ProcessesUi,
    query: TextFieldState,
    actions: ProcessesActions,
    modifier: Modifier = Modifier,
    opened: NavKey? = null,
) {
    var isSearching by rememberSaveable { mutableStateOf(false) }
    // Only the button brings the keyboard. Who comes back from another screen wants to see the list.
    var needsKeyboard by remember { mutableStateOf(false) }
    AppScaffold(
        title = stringResource(R.string.processes_title),
        onBack = null,
        modifier = modifier,
        subtitle = summaryOf(ui),
        actions = {
            IconAction(DesignR.drawable.ic_search, stringResource(R.string.processes_search), {
                isSearching = true
                needsKeyboard = true
            })
            val pause = if (ui.isPaused) R.string.processes_resume else R.string.processes_pause
            IconAction(
                if (ui.isPaused) DesignR.drawable.ic_play_arrow_fill else DesignR.drawable.ic_pause_fill,
                stringResource(pause),
                actions.onTogglePause,
            )
            SettingsButton()
        },
    ) { padding ->
        val direction = LocalLayoutDirection.current
        BoxWithConstraints(
            Modifier.fillMaxSize().padding(
                start = padding.calculateStartPadding(direction),
                top = padding.calculateTopPadding(),
                end = padding.calculateEndPadding(direction),
            ),
        ) {
            val isWide = maxWidth >= WIDE_LIST * LocalDensity.current.fontScale
            Column {
                if (isSearching) Search(query, needsKeyboard, onKeyboard = { needsKeyboard = false }, onClose = { isSearching = false })
                ColumnHeads(ui.totals, ui.view.sort, isWide, actions.onSort, Modifier.padding(horizontal = 16.dp).padding(bottom = 8.dp))
                ProcessList(
                    ui,
                    query,
                    isWide,
                    opened,
                    actions,
                    PaddingValues(start = 16.dp, end = 16.dp, bottom = padding.calculateBottomPadding() + 16.dp),
                )
            }
        }
    }
}

@Composable
private fun Search(query: TextFieldState, needsKeyboard: Boolean, onKeyboard: () -> Unit, onClose: () -> Unit) {
    val focus = remember { FocusRequester() }
    val close = {
        query.clearText()
        onClose()
    }
    BackHandler(onBack = close)
    LaunchedEffect(needsKeyboard) {
        if (needsKeyboard) focus.requestFocus()
        onKeyboard()
    }
    SearchField(
        state = query,
        modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 8.dp).focusRequester(focus),
        placeholder = stringResource(R.string.processes_search_hint),
        onBack = close,
    )
}

@Composable
private fun summaryOf(ui: ProcessesUi): String? {
    if (ui.rows == null) return null
    val processes = pluralStringResource(R.plurals.processes_count, ui.processCount, ui.processCount)
    val threads = pluralStringResource(R.plurals.processes_threads, ui.threadCount, ui.threadCount)
    val paused = if (ui.isPaused) stringResource(R.string.processes_paused) else null
    return listOfNotNull(paused, processes, threads).joinToString(" · ")
}

/** From here the columns have room beside the names. */
private val WIDE_LIST = 600.dp
