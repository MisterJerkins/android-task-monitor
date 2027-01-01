package app.taskmonitor.core.navigation

import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey

/** Screens of a feature. Provide it `@IntoSet` and the app shows them without knowing the feature. */
typealias EntryInstaller = EntryProviderScope<NavKey>.() -> Unit

@Stable
class Navigator(private val backStack: MutableList<NavKey>) {

    fun open(key: NavKey) {
        if (backStack.lastOrNull() != key) backStack += key
    }

    /** Goes to a place of the bar. The first one stays below the others, so "back" leads there before it leaves the app. */
    fun openMain(key: NavKey) {
        while (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
        open(key)
    }

    fun back() {
        if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
    }
}

val LocalNavigator = staticCompositionLocalOf<Navigator> { error("No navigator") }
