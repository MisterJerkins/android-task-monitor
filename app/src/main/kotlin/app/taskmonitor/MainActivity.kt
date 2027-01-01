package app.taskmonitor

import android.os.Bundle
import app.taskmonitor.core.navigation.EntryInstaller
import app.taskmonitor.core.navigation.MainScreen
import app.taskmonitor.core.ui.AppActivity
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : AppActivity() {

    @Inject lateinit var mainScreens: Set<@JvmSuppressWildcards MainScreen>
    @Inject lateinit var screens: Set<@JvmSuppressWildcards EntryInstaller>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val inOrder = mainScreens.sortedBy(MainScreen::order)
        show { TaskMonitorApp(inOrder, screens) }
    }
}
