package app.taskmonitor.feature.settings.page

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.taskmonitor.core.navigation.LocalNavigator
import app.taskmonitor.feature.settings.LibrariesKey
import app.taskmonitor.feature.settings.LicenseKey
import app.taskmonitor.feature.settings.SettingsViewModel
import app.taskmonitor.feature.settings.about.AboutPage
import app.taskmonitor.feature.settings.about.appInfo
import app.taskmonitor.feature.settings.access.AccessPage
import app.taskmonitor.feature.settings.access.AccessViewModel
import app.taskmonitor.feature.settings.appearance.AppearancePage
import app.taskmonitor.feature.settings.language.LanguagePage
import app.taskmonitor.feature.settings.monitoring.MonitoringPage

/** Connects a page with the stored settings. Every change is stored at once. */
@Composable
internal fun OwnPageScreen(page: OwnPage, target: Option?, viewModel: SettingsViewModel = hiltViewModel()) {
    val settings = viewModel.settings.collectAsStateWithLifecycle().value ?: return
    val navigator = LocalNavigator.current
    CompositionLocalProvider(LocalSearchTarget provides target) {
        when (page) {
            OwnPage.Appearance -> AppearancePage(
                theme = settings.theme,
                onChange = { theme -> viewModel.change { it.copy(theme = theme) } },
                onBack = navigator::back,
            )
            OwnPage.Language -> {
                var language by remember { mutableStateOf(viewModel.language) }
                LanguagePage(
                    language = language,
                    onChoose = {
                        language = it
                        viewModel.choose(it)
                    },
                    onBack = navigator::back,
                )
            }
            OwnPage.Monitoring -> MonitoringPage(settings, viewModel::change, navigator::back)
            OwnPage.Access -> AccessScreen(onBack = navigator::back)
            OwnPage.About -> AboutPage(
                app = LocalContext.current.appInfo,
                onOpenLicense = { navigator.open(LicenseKey(it)) },
                onOpenLibraries = { navigator.open(LibrariesKey) },
                onBack = navigator::back,
            )
        }
    }
}

@Composable
private fun AccessScreen(onBack: () -> Unit, viewModel: AccessViewModel = hiltViewModel()) {
    val states by viewModel.states.collectAsStateWithLifecycle()
    // The user may come back from the manager, where something has changed.
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose { }
    }
    AccessPage(states, viewModel::turn, viewModel::openManager, onBack)
}
