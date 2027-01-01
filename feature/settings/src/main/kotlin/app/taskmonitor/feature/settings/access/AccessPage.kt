package app.taskmonitor.feature.settings.access

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.base.designsystem.component.AppScaffold
import app.base.designsystem.component.MessageAction
import app.base.designsystem.component.MessageCard
import app.base.designsystem.component.MessageKind
import app.base.designsystem.component.SegmentedGroup
import app.base.designsystem.component.switch
import app.taskmonitor.core.privileged.AccessFailure
import app.taskmonitor.core.privileged.AccessState
import app.taskmonitor.core.privileged.PrivilegedWay
import app.taskmonitor.feature.settings.R
import app.taskmonitor.feature.settings.page.Option
import app.taskmonitor.feature.settings.page.PageColumn
import app.taskmonitor.feature.settings.page.PageNote
import app.taskmonitor.feature.settings.page.PageSection

/** Turns on root and Shizuku and explains what is missing. */
@Composable
internal fun AccessPage(
    states: Map<PrivilegedWay, AccessState>,
    onTurn: (PrivilegedWay, Boolean) -> Unit,
    onOpenManager: (packageName: String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AppScaffold(stringResource(R.string.settings_access), onBack, modifier) { padding ->
        PageColumn(padding) {
            PageNote(stringResource(R.string.settings_access_details))
            PrivilegedWay.entries.forEach { way ->
                val state = states[way] ?: AccessState.NotInstalled
                PageSection(way.title, way.option) {
                    val title = stringResource(way.switchTitle)
                    val purpose = stringResource(way.purpose)
                    SegmentedGroup {
                        switch(title, state.isOn, purpose, enabled = state != AccessState.NotInstalled) { onTurn(way, it) }
                    }
                    Obstacle(way, state, onOpenManager)
                }
            }
        }
    }
}

/** What stands in the way and what to do about it. */
@Composable
private fun Obstacle(way: PrivilegedWay, state: AccessState, onOpenManager: (String) -> Unit) {
    val text = when (state) {
        AccessState.NotInstalled -> return PageNote(stringResource(way.missing))
        AccessState.PermissionNeeded, AccessState.Connecting, is AccessState.Granted -> return
        AccessState.NotRunning -> stringResource(R.string.settings_shizuku_not_running)
        is AccessState.TooOld -> stringResource(R.string.settings_shizuku_too_old)
        is AccessState.Incompatible -> stringResource(R.string.settings_shizuku_incompatible, state.version)
        is AccessState.Denied -> stringResource(R.string.settings_access_denied_details)
        is AccessState.Failed -> stringResource(state.reason.text)
    }
    val manager = (state as? AccessState.Denied)?.manager ?: SHIZUKU.takeIf { way == PrivilegedWay.Shizuku }
    MessageCard(
        kind = MessageKind.Warning,
        title = stringResource(if (state is AccessState.Denied) R.string.settings_access_denied else R.string.settings_access_not_working),
        text = text,
        modifier = Modifier.padding(top = 8.dp),
        action = manager?.let { MessageAction(stringResource(R.string.settings_open_manager)) { onOpenManager(it) } },
    )
}

private val AccessState.isOn: Boolean get() = this is AccessState.Granted || this == AccessState.Connecting

@get:StringRes
private val PrivilegedWay.title: Int
    get() = if (this == PrivilegedWay.Root) R.string.settings_root else R.string.settings_shizuku

private val PrivilegedWay.option: Option get() = if (this == PrivilegedWay.Root) Option.Root else Option.Shizuku

@get:StringRes
private val PrivilegedWay.switchTitle: Int
    get() = if (this == PrivilegedWay.Root) R.string.settings_use_root else R.string.settings_use_shizuku

@get:StringRes
private val PrivilegedWay.purpose: Int
    get() = if (this == PrivilegedWay.Root) R.string.settings_root_details else R.string.settings_shizuku_details

@get:StringRes
private val PrivilegedWay.missing: Int
    get() = if (this == PrivilegedWay.Root) R.string.settings_root_missing else R.string.settings_shizuku_missing

@get:StringRes
private val AccessFailure.text: Int
    get() = when (this) {
        AccessFailure.NoAnswer -> R.string.settings_access_no_answer
        AccessFailure.NotStarted -> R.string.settings_access_not_started
        AccessFailure.Broken -> R.string.settings_access_broken
        AccessFailure.Unstable -> R.string.settings_access_unstable
    }

private const val SHIZUKU = "moe.shizuku.privileged.api"
