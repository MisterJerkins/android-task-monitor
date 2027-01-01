package app.taskmonitor.feature.settings.monitoring

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import app.base.designsystem.component.AppScaffold
import app.base.designsystem.component.Choice
import app.base.designsystem.component.ChoiceGroup
import app.base.designsystem.component.SegmentedGroup
import app.base.designsystem.component.switch
import app.taskmonitor.core.settings.AppSettings
import app.taskmonitor.core.settings.UpdateSpeed
import app.taskmonitor.feature.settings.R
import app.taskmonitor.feature.settings.page.Option
import app.taskmonitor.feature.settings.page.PageColumn
import app.taskmonitor.feature.settings.page.PageNote
import app.taskmonitor.feature.settings.page.PageSection

/** How often the numbers change and when the app asks before it stops something. */
@Composable
internal fun MonitoringPage(
    settings: AppSettings,
    onChange: ((AppSettings) -> AppSettings) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val speed = settings.monitor.speed
    val processes = settings.processes
    AppScaffold(stringResource(R.string.settings_monitoring), onBack, modifier) { padding ->
        PageColumn(padding) {
            PageSection(R.string.settings_speed, Option.Speed) {
                ChoiceGroup(
                    choices = UpdateSpeed.entries.map { Choice(it, stringResource(it.title)) },
                    selected = speed,
                    onSelect = { speed -> onChange { it.copy(monitor = it.monitor.copy(speed = speed)) } },
                )
                val details = if (speed.seconds == 1) {
                    stringResource(R.string.settings_speed_every_second)
                } else {
                    pluralStringResource(R.plurals.settings_speed_details, speed.seconds, speed.seconds)
                }
                PageNote(details)
            }
            PageSection(R.string.settings_list, Option.Groups) {
                val title = stringResource(R.string.settings_groups)
                val details = stringResource(R.string.settings_groups_details)
                SegmentedGroup {
                    switch(title, processes.isGrouped, details) { isOn ->
                        onChange { it.copy(processes = it.processes.copy(isGrouped = isOn)) }
                    }
                }
            }
            PageSection(R.string.settings_ending, Option.ConfirmApps) {
                val title = stringResource(R.string.settings_confirm_apps)
                val details = stringResource(R.string.settings_confirm_apps_details)
                SegmentedGroup {
                    switch(title, processes.confirmsApps, details) { isOn ->
                        onChange { it.copy(processes = it.processes.copy(confirmsApps = isOn)) }
                    }
                }
            }
        }
    }
}

@get:StringRes
internal val UpdateSpeed.title: Int
    get() = when (this) {
        UpdateSpeed.High -> R.string.settings_speed_high
        UpdateSpeed.Normal -> R.string.settings_speed_normal
        UpdateSpeed.Low -> R.string.settings_speed_low
    }
