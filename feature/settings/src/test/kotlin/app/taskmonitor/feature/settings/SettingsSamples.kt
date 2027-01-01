package app.taskmonitor.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import app.base.designsystem.theme.seedScheme
import app.base.settings.AppLanguage
import app.base.settings.SeedColors
import app.base.settings.ThemeMode
import app.base.settings.ThemeSettings
import app.taskmonitor.core.navigation.EntryInstaller
import app.taskmonitor.core.privileged.AccessState
import app.taskmonitor.core.privileged.PrivilegedWay
import app.taskmonitor.core.settings.AppSettings
import app.taskmonitor.feature.settings.about.AboutPage
import app.taskmonitor.feature.settings.about.AppVersion
import app.taskmonitor.feature.settings.access.AccessPage
import app.taskmonitor.feature.settings.appearance.AppearancePage
import app.taskmonitor.feature.settings.home.linkGroups
import app.taskmonitor.feature.settings.language.LanguagePage
import app.taskmonitor.feature.settings.monitoring.MonitoringPage
import app.taskmonitor.feature.settings.page.LocalSearchTarget
import app.taskmonitor.feature.settings.page.OwnPage

/** Pages with believable content, without view models. */
internal object SettingsSamples {

    /** A phone with root, where Shizuku has not been started after a reboot. */
    private val access = mapOf(PrivilegedWay.Root to AccessState.Granted(), PrivilegedWay.Shizuku to AccessState.NotRunning)

    fun screens(settings: AppSettings): Set<EntryInstaller> = setOf {
        entry<OwnPageKey>(clazzContentKey = { it.page }) { key ->
            CompositionLocalProvider(LocalSearchTarget provides key.target) { Page(key.page, settings) }
        }
    }

    @Composable
    fun Home(theme: ThemeSettings) {
        val settings = AppSettings(theme = theme)
        SettingsPanes(linkGroups(settings, AppLanguage.System, "0.1.0"), screens(settings), onOpen = {}, onBack = {})
    }

    @Composable
    fun Page(page: OwnPage, settings: AppSettings) = when (page) {
        OwnPage.Appearance -> AppearancePage(settings.theme, onChange = {}, onBack = {})
        OwnPage.Language -> LanguagePage(AppLanguage.System, onChoose = {}, onBack = {})
        OwnPage.Monitoring -> MonitoringPage(settings, onChange = {}, onBack = {})
        OwnPage.Access -> AccessPage(access, { _, _ -> }, {}, {})
        OwnPage.About -> AboutPage(AppVersion("Task Monitor", "0.1.0"), onOpenLicense = {}, onOpenLibraries = {}, onBack = {})
    }

    /** Cards calculate their colors in the background. A picture needs them at once. */
    fun prepareSchemes(theme: ThemeSettings) = (SeedColors.all + theme.ownColor).forEach { seed ->
        seedScheme(theme.copy(dynamicColor = false, seedColor = seed), isDark = theme.mode == ThemeMode.Dark)
    }
}
