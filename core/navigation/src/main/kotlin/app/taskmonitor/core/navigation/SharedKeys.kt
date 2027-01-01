package app.taskmonitor.core.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** Screens that are opened from several features. */
@Serializable
data object SettingsKey : NavKey

/** Turns on root or Shizuku. */
@Serializable
data object AccessKey : NavKey

/** An app with all of its processes. */
@Serializable
data class AppKey(val packageName: String, val userId: Int) : NavKey

/** One process. Its number may be used again later, so the moment of the start belongs to it. */
@Serializable
data class ProcessKey(val pid: Int, val startTicks: Long) : NavKey
