package app.taskmonitor.feature.history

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

/** What apps have done during the last days. */
@Serializable
internal data object HistoryKey : NavKey

@Module
@InstallIn(SingletonComponent::class)
internal object HistoryModule {

    @Provides
    @IntoSet
    fun place() = MainScreen(
        key = HistoryKey,
        title = R.string.history_title,
        icon = DesignR.drawable.ic_history,
        openIcon = DesignR.drawable.ic_history_fill,
        order = 2,
    )

    @Provides
    @IntoSet
    fun screens(): EntryInstaller = {
        entry<HistoryKey> { HistoryScreen() }
    }
}
