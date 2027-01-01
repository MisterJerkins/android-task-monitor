package app.taskmonitor.feature.processes

import androidx.navigation3.runtime.NavKey
import app.taskmonitor.core.navigation.AppKey
import app.taskmonitor.core.navigation.EntryInstaller
import app.taskmonitor.core.navigation.LocalNavigator
import app.taskmonitor.core.navigation.MainScreen
import app.taskmonitor.core.navigation.ProcessKey
import app.taskmonitor.feature.processes.list.ProcessesScreen
import app.taskmonitor.feature.processes.task.TaskScreen
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import kotlinx.serialization.Serializable
import app.base.designsystem.R as DesignR

/** All processes of the phone. */
@Serializable
internal data object ProcessesKey : NavKey

@Module
@InstallIn(SingletonComponent::class)
internal object ProcessesModule {

    @Provides
    @IntoSet
    fun place() = MainScreen(
        key = ProcessesKey,
        title = R.string.processes_title,
        icon = DesignR.drawable.ic_widgets,
        openIcon = DesignR.drawable.ic_widgets_fill,
        order = 0,
    )

    @Provides
    @IntoSet
    fun screens(): EntryInstaller = {
        entry<ProcessesKey> { ProcessesScreen() }
        entry<AppKey> { key -> LocalNavigator.current.run { TaskScreen(key, ::open, ::back) } }
        entry<ProcessKey> { key -> LocalNavigator.current.run { TaskScreen(key, ::open, ::back) } }
    }
}
