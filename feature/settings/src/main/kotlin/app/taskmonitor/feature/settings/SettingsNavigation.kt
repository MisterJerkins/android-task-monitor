package app.taskmonitor.feature.settings

import androidx.navigation3.runtime.NavKey
import app.taskmonitor.core.navigation.AccessKey
import app.taskmonitor.core.navigation.EntryInstaller
import app.taskmonitor.core.navigation.SettingsKey
import app.taskmonitor.feature.settings.about.LibrariesScreen
import app.taskmonitor.feature.settings.about.License
import app.taskmonitor.feature.settings.about.LicenseScreen
import app.taskmonitor.feature.settings.page.Option
import app.taskmonitor.feature.settings.page.OwnPage
import app.taskmonitor.feature.settings.page.OwnPageScreen
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import kotlinx.serialization.Serializable

/** One page of the settings. The page scrolls to [target], an option found by the search. */
@Serializable
internal data class OwnPageKey(val page: OwnPage, val target: Option? = null) : NavKey

/** Open source parts of the app. */
@Serializable
internal data object LibrariesKey : NavKey

/** Full text of a license. */
@Serializable
internal data class LicenseKey(val license: License) : NavKey

@Module
@InstallIn(SingletonComponent::class)
internal object SettingsModule {

    @Provides
    @IntoSet
    fun screens(): EntryInstaller = {
        entry<SettingsKey> { SettingsScreen() }
        entry<AccessKey> { OwnPageScreen(OwnPage.Access, target = null) }
        // Another target on the same page must scroll it, not open it again.
        entry<OwnPageKey>(clazzContentKey = { it.page }) { OwnPageScreen(it.page, it.target) }
        entry<LibrariesKey> { LibrariesScreen() }
        entry<LicenseKey> { LicenseScreen(it.license) }
    }
}
