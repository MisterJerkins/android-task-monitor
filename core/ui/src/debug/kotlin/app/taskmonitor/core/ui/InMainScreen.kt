package app.taskmonitor.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import app.taskmonitor.core.navigation.LocalNavigator
import app.taskmonitor.core.navigation.Navigator

/** For pictures of a main screen, which expects the window of the app around it. */
@Composable
fun InMainScreen(content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalNavigator provides Navigator(mutableListOf()), content = content)
