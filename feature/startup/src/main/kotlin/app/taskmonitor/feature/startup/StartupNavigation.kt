package app.taskmonitor.feature.startup

import androidx.navigation3.runtime.NavKey
import app.taskmonitor.core.navigation.EntryInstaller
import app.taskmonitor.core.navigation.MainScreen
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import kotlinx.serialization.Serializable
import app.base.designsystem.R as DesignR

/** Apps that start together with the phone. */
@Serializable
internal data object StartupKey : NavKey

@Module
@InstallIn(SingletonComponent::class)
internal object StartupModule {

    @Provides
    @IntoSet
    fun place() = MainScreen(
        key = StartupKey,
        title = R.string.startup_title,
        icon = DesignR.drawable.ic_rocket_launch,
        openIcon = DesignR.drawable.ic_rocket_launch_fill,
        order = 3,
    )

    @Provides
    @IntoSet
    fun screens(): EntryInstaller = {
        entry<StartupKey> { StartupScreen() }
    }
}
