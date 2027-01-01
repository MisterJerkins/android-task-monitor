package app.taskmonitor.core.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.navigation3.runtime.NavKey

/**
 * One of the places the bar at the bottom or at the side leads to. Provide it `@IntoSet`.
 * @property openIcon the filled form of [icon], for the place where the user is
 */
data class MainScreen(
    val key: NavKey,
    @param:StringRes val title: Int,
    @param:DrawableRes val icon: Int,
    @param:DrawableRes val openIcon: Int,
    val order: Int,
)
