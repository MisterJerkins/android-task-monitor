package app.taskmonitor.feature.performance

import androidx.navigation3.runtime.NavKey
import app.taskmonitor.core.navigation.EntryInstaller
import app.taskmonitor.core.navigation.MainScreen
import app.taskmonitor.feature.performance.detail.ResourceScreen
import app.taskmonitor.feature.performance.overview.PerformanceScreen
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import kotlinx.serialization.Serializable
import app.base.designsystem.R as DesignR

/** Charts of the whole phone. */
@Serializable
internal data object PerformanceKey : NavKey

/** One of them with everything there is to know. */
@Serializable
internal data class ResourceKey(val resource: Resource) : NavKey

@Module
@InstallIn(SingletonComponent::class)
internal object PerformanceModule {

    @Provides
    @IntoSet
    fun place() = MainScreen(
        key = PerformanceKey,
        title = R.string.performance_title,
        icon = DesignR.drawable.ic_monitoring,
        openIcon = DesignR.drawable.ic_monitoring_fill,
        order = 1,
    )

    @Provides
    @IntoSet
    fun screens(): EntryInstaller = {
        entry<PerformanceKey> { PerformanceScreen() }
        entry<ResourceKey> { ResourceScreen(it.resource) }
    }
}
