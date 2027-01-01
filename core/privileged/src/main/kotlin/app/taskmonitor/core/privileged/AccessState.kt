package app.taskmonitor.core.privileged

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

/** In the order of preference: root can do everything that Shizuku can. */
enum class PrivilegedWay { Root, Shizuku }

/** What stands between the app and one [PrivilegedWay]. */
sealed interface AccessState {

    data object NotInstalled : AccessState

    /** Shizuku is installed, but its service has to be started after every reboot. */
    data object NotRunning : AccessState

    /** The Shizuku service is older than this app supports. */
    data class TooOld(val version: Int) : AccessState

    /** This version of Shizuku cannot start services on this version of Android. Trying anyway is allowed. */
    data class Incompatible(val version: String) : AccessState

    data object PermissionNeeded : AccessState

    data object Connecting : AccessState

    /** [manager] is the package where the user can change it: a root manager or Shizuku, null when it is unknown. */
    data class Denied(val manager: String?) : AccessState

    /** The service starts when it is needed, [service] is null until then. */
    data class Granted(val service: ServiceInfo? = null) : AccessState

    data class Failed(val reason: AccessFailure) : AccessState
}

enum class AccessFailure {
    /** Nobody answered the question of the root manager or Shizuku. */
    NoAnswer,

    /** The permission was given, but the service did not start. */
    NotStarted,

    /** The service has started, but does not answer. */
    Broken,

    /** The service has stopped right after the start. */
    Unstable,
}

@Parcelize
data class ServiceInfo(val userId: Int, val processId: Int) : Parcelable {
    /** Shizuku started by root, or its module Sui, can do as much as root. */
    val isRoot: Boolean get() = userId == 0
}

/** Remembers which ways the user has turned on. The app keeps it with its settings. */
interface AccessChoice {
    suspend fun isAllowed(way: PrivilegedWay): Boolean
    suspend fun setAllowed(way: PrivilegedWay, isAllowed: Boolean)
}
