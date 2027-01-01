package app.taskmonitor.core.settings

import app.base.settings.ThemeSettings
import kotlinx.serialization.Serializable

/** Every field has a default, so settings stored by an older version still load. */
@Serializable
data class AppSettings(
    val theme: ThemeSettings = ThemeSettings(),
    val monitor: MonitorSettings = MonitorSettings(),
    val processes: ProcessListSettings = ProcessListSettings(),
)

/** How the phone is watched. */
@Serializable
data class MonitorSettings(val speed: UpdateSpeed = UpdateSpeed.Normal)

/** Every step costs the phone some work, so the usual one is not the fastest. */
enum class UpdateSpeed(val seconds: Int) { High(1), Normal(2), Low(5) }

/**
 * @property isGrouped processes of one app share a row that unfolds
 * @property confirmsApps asks before an ordinary app is stopped too, not only before parts of the system
 */
@Serializable
data class ProcessListSettings(
    val sort: ProcessSort = ProcessSort(),
    val isGrouped: Boolean = true,
    val confirmsApps: Boolean = false,
)

@Serializable
data class ProcessSort(val by: ProcessSortKey = ProcessSortKey.Cpu, val descending: Boolean = true)

enum class ProcessSortKey { Name, Cpu, Memory, Disk }
