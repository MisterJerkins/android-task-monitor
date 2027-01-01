package app.taskmonitor.feature.startup

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.base.common.PhoneMaker
import app.base.designsystem.component.AppScaffold
import app.base.designsystem.component.Choice
import app.base.designsystem.component.ChoiceGroup
import app.base.designsystem.component.ConfirmDialog
import app.base.designsystem.component.EmptyState
import app.base.designsystem.component.GroupRow
import app.base.designsystem.component.IconAction
import app.base.designsystem.component.LoadingState
import app.base.designsystem.component.MessageAction
import app.base.designsystem.component.MessageCard
import app.base.designsystem.component.MessageKind
import app.base.designsystem.component.SegmentedGroup
import app.base.designsystem.component.SegmentedList
import app.base.designsystem.component.item
import app.base.designsystem.layout.clearOfSides
import app.base.designsystem.layout.listPadding
import app.base.designsystem.layout.movingIn
import app.base.designsystem.system.rememberSettingsOpener
import app.taskmonitor.core.monitor.control.Outcome
import app.taskmonitor.core.monitor.process.Reach
import app.taskmonitor.core.navigation.AccessKey
import app.taskmonitor.core.navigation.LocalNavigator
import app.taskmonitor.core.ui.AppPicture
import app.taskmonitor.core.ui.SettingsButton
import app.taskmonitor.core.ui.otherUserOf
import app.base.designsystem.R as DesignR

@Composable
internal fun StartupScreen(viewModel: StartupViewModel = hiltViewModel()) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val navigator = LocalNavigator.current
    val snackbar = remember { SnackbarHostState() }
    val openSettings = rememberSettingsOpener(snackbar)
    var asked by remember { mutableStateOf<StartupApp?>(null) }
    val makerScreens = remember { autostartScreens(PhoneMaker.current) }
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose { }
    }
    StartupContent(
        ui = ui,
        snackbar = snackbar,
        callbacks = StartupCallbacks(
            onTurn = { app, isOn -> if (!isOn && app.app.isPartOfSystem) asked = app else viewModel.turn(app, isOn) },
            onOpen = { openSettings(viewModel.settingsOf(it)) },
            onShowSystem = viewModel::showSystem,
            onRestore = viewModel::restoreAll,
            onConnect = { navigator.open(AccessKey) },
            onMaker = if (makerScreens.isEmpty()) null else ({ openSettings(makerScreens) }),
        ),
    )
    asked?.let { app ->
        ConfirmDialog(
            title = stringResource(R.string.startup_ask_system, app.app.label),
            text = stringResource(R.string.startup_ask_system_details),
            confirmLabel = stringResource(R.string.startup_turn_off),
            onConfirm = {
                asked = null
                viewModel.turn(app, isOn = false)
            },
            onDismiss = { asked = null },
            isDestructive = true,
        )
    }
    val resources = LocalResources.current
    LaunchedEffect(viewModel, resources) {
        viewModel.news.collect { news ->
            val text = when (val outcome = news.outcome) {
                Outcome.Done -> resources.getString(if (news.isOn) R.string.startup_done_on else R.string.startup_done_off, news.name)
                is Outcome.Refused -> resources.getString(R.string.startup_refused, news.name, outcome.reason)
                else -> resources.getString(R.string.startup_no_access)
            }
            snackbar.showSnackbar(text)
        }
    }
}

/** @property onMaker leads to the list of the maker of the phone, null when there is none */
internal class StartupCallbacks(
    val onTurn: (StartupApp, Boolean) -> Unit = { _, _ -> },
    val onOpen: (StartupApp) -> Unit = {},
    val onShowSystem: (Boolean) -> Unit = {},
    val onRestore: () -> Unit = {},
    val onConnect: () -> Unit = {},
    val onMaker: (() -> Unit)? = null,
)

/** The whole screen without a view model, so that tests can draw any state. */
@Composable
internal fun StartupContent(
    ui: StartupUi,
    snackbar: SnackbarHostState,
    callbacks: StartupCallbacks,
    modifier: Modifier = Modifier,
) = AppScaffold(
    title = stringResource(R.string.startup_title),
    onBack = null,
    modifier = modifier,
    snackbar = snackbar,
    actions = {
        if (ui.canRestore) IconAction(DesignR.drawable.ic_restart_alt, stringResource(R.string.startup_restore), callbacks.onRestore)
        SettingsButton()
    },
) { padding ->
    val apps = ui.shown
    if (ui.apps == null) return@AppScaffold LoadingState(stringResource(R.string.startup_loading), Modifier.padding(padding))
    SegmentedList(Modifier.clearOfSides(), contentPadding = listPadding(padding)) {
        if (ui.reach == Reach.OwnOnly) item("access") { AccessCard(callbacks.onConnect) }
        item("kind") { KindChoice(ui.showsSystem, callbacks.onShowSystem, Modifier.padding(top = 4.dp, bottom = 12.dp)) }
        if (apps.isEmpty()) item("empty") {
            EmptyState(DesignR.drawable.ic_rocket_launch, stringResource(R.string.startup_empty), Modifier.fillParentMaxHeight(0.5f))
        }
        itemsIndexed(apps, key = { _, app -> app.id.toString() }) { index, app ->
            AppLine(app, ui.reach, ListItemDefaults.segmentedShapes(index, apps.size), callbacks, Modifier.movingIn(this))
        }
        item("note") { Note(ui.reach) }
        if (callbacks.onMaker != null) item("maker") { MakerLine(callbacks.onMaker) }
    }
}

@Composable
private fun AppLine(app: StartupApp, reach: Reach, shapes: ListItemShapes, callbacks: StartupCallbacks, modifier: Modifier) {
    val isOn = app.startsWith(reach)
    // A limit of Shizuku would stop a part of the system completely, so there it is not offered.
    val canTurn = reach == Reach.Root || reach == Reach.Shell && !app.app.isPartOfSystem && app.isLimited != null
    val otherUser = otherUserOf(app.app)
    // Android would open the settings of the same app of this person.
    val open = { callbacks.onOpen(app) }.takeIf { otherUser == null }
    GroupRow(
        shapes = shapes,
        onClick = if (canTurn) ({ callbacks.onTurn(app, !isOn) }) else open,
        modifier = if (!canTurn) modifier else modifier.semantics {
            role = Role.Switch
            toggleableState = ToggleableState(isOn)
        },
        leading = { AppPicture(app.app) },
        supporting = {
            Text(listOfNotNull(stringResource(if (isOn) R.string.startup_on else R.string.startup_off), otherUser).joinToString(" · "))
        },
        trailing = if (canTurn) ({ Switch(isOn, onCheckedChange = null) }) else null,
    ) { Text(app.app.label, maxLines = 2, overflow = TextOverflow.Ellipsis) }
}

@Composable
private fun AccessCard(onConnect: () -> Unit) = MessageCard(
    kind = MessageKind.Info,
    title = stringResource(R.string.startup_what),
    text = stringResource(R.string.startup_what_closed),
    modifier = Modifier.padding(bottom = 8.dp),
    action = MessageAction(stringResource(R.string.startup_connect), onConnect),
)

/** What the switches really do. */
@Composable
private fun Note(reach: Reach) {
    if (reach == Reach.OwnOnly) return
    Text(
        text = stringResource(if (reach == Reach.Root) R.string.startup_what_root else R.string.startup_what_shizuku),
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun MakerLine(onOpen: () -> Unit) {
    val title = stringResource(R.string.startup_maker)
    val details = stringResource(R.string.startup_maker_details)
    SegmentedGroup { item(title, details, DesignR.drawable.ic_open_in_new, onClick = onOpen) }
}

@Composable
private fun KindChoice(showsSystem: Boolean, onShowSystem: (Boolean) -> Unit, modifier: Modifier) = ChoiceGroup(
    choices = listOf(Choice(false, stringResource(R.string.startup_mine)), Choice(true, stringResource(R.string.startup_system))),
    selected = showsSystem,
    onSelect = onShowSystem,
    modifier = modifier,
)
