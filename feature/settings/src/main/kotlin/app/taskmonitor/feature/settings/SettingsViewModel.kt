package app.taskmonitor.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.base.settings.AppLanguage
import app.base.settings.AppLanguages
import app.taskmonitor.core.navigation.EntryInstaller
import app.taskmonitor.core.settings.AppSettings
import app.taskmonitor.core.settings.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
internal class SettingsViewModel @Inject constructor(
    repository: SettingsRepository,
    private val writer: SettingsWriter,
    private val languages: AppLanguages,
    /** Pages open beside the list in wide windows. */
    val screens: Set<@JvmSuppressWildcards EntryInstaller>,
) : ViewModel() {

    /** Null until the file is read. */
    val settings: StateFlow<AppSettings?> =
        repository.settings.stateIn(viewModelScope, SharingStarted.Eagerly, repository.latest)

    /** May change in the system settings too. */
    val language: AppLanguage get() = languages.current

    fun choose(language: AppLanguage) = languages.choose(language)

    fun change(change: (AppSettings) -> AppSettings) = writer.change(change)
}
