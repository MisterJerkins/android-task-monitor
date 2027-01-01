package app.taskmonitor.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.base.designsystem.component.IconAction
import app.base.designsystem.layout.LocalWindowLayout
import app.base.designsystem.layout.WindowWidth
import app.taskmonitor.core.navigation.LocalNavigator
import app.taskmonitor.core.navigation.SettingsKey
import app.base.designsystem.R as DesignR

/** The way to the settings from a main screen. In a wide window they have a place in the rail. */
@Composable
fun SettingsButton() {
    if (LocalWindowLayout.current.isAtLeast(WindowWidth.Expanded)) return
    val navigator = LocalNavigator.current
    IconAction(DesignR.drawable.ic_settings, stringResource(R.string.ui_settings), { navigator.open(SettingsKey) })
}
