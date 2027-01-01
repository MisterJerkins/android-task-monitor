package app.taskmonitor.feature.settings.home

import androidx.annotation.DrawableRes
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.navigation3.runtime.NavKey
import app.base.designsystem.component.BadgeShape
import app.base.designsystem.component.ShapeBadge
import app.base.designsystem.theme.supportsWallpaperColors
import app.base.settings.AppLanguage
import app.base.settings.ThemeMode
import app.base.settings.ThemeSettings
import app.taskmonitor.core.settings.AppSettings
import app.taskmonitor.core.settings.MonitorSettings
import app.taskmonitor.feature.settings.OwnPageKey
import app.taskmonitor.feature.settings.R
import app.taskmonitor.feature.settings.appearance.schemeName
import app.taskmonitor.feature.settings.language.title
import app.taskmonitor.feature.settings.monitoring.title
import app.taskmonitor.feature.settings.page.OwnPage

/** Color of the icon. Neighbours differ, so the list can be read at a glance. */
internal enum class BadgeTint { Primary, Tertiary }

/** Line of the settings list. */
@Immutable
internal data class PageLink(
    val key: NavKey,
    val title: String,
    val supporting: String,
    @param:DrawableRes val icon: Int,
    val tint: BadgeTint,
)

@Immutable
internal data class LinkGroup(val links: List<PageLink>)

@Composable
internal fun linkGroups(settings: AppSettings, language: AppLanguage, version: String): List<LinkGroup> {
    @Composable
    fun link(page: OwnPage, supporting: String, tint: BadgeTint) =
        PageLink(OwnPageKey(page), stringResource(page.title), supporting, page.icon, tint)
    return listOf(
        LinkGroup(
            listOf(
                link(OwnPage.Appearance, settings.theme.summary(), BadgeTint.Primary),
                link(OwnPage.Language, stringResource(language.title), BadgeTint.Tertiary),
            ),
        ),
        LinkGroup(
            listOf(
                link(OwnPage.Monitoring, settings.monitor.summary(), BadgeTint.Primary),
                link(OwnPage.Access, stringResource(R.string.settings_access_summary), BadgeTint.Tertiary),
            ),
        ),
        LinkGroup(listOf(link(OwnPage.About, stringResource(R.string.settings_version, version), BadgeTint.Primary))),
    )
}

@Composable
private fun ThemeSettings.summary(): String {
    val brightness = when (mode) {
        ThemeMode.System -> R.string.settings_theme_system_summary
        ThemeMode.Light -> R.string.settings_theme_light_summary
        ThemeMode.Dark -> R.string.settings_theme_dark_summary
    }
    val colors = if (dynamicColor && supportsWallpaperColors) R.string.settings_dynamic_color_summary else schemeName(seedColor)
    return stringResource(R.string.settings_summary_of_two, stringResource(brightness), stringResource(colors))
}

@Composable
private fun MonitorSettings.summary(): String = stringResource(R.string.settings_speed_summary, stringResource(speed.title).lowercase())

/** A selected row has a container color of its own, so the icon on it takes the main color. */
@Composable
internal fun LinkBadge(link: PageLink, modifier: Modifier = Modifier, isSelected: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    val (container, content) = when {
        isSelected -> scheme.primary to scheme.onPrimary
        link.tint == BadgeTint.Primary -> scheme.primaryContainer to scheme.onPrimaryContainer
        else -> scheme.tertiaryContainer to scheme.onTertiaryContainer
    }
    ShapeBadge(link.icon, BadgeShape.Check, container, content, modifier)
}
