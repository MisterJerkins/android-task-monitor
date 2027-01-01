package app.taskmonitor.feature.history

import android.Manifest
import android.app.AppOpsManager
import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.os.Build
import android.os.Process
import android.os.RemoteException
import android.provider.Settings
import androidx.core.net.toUri
import app.base.common.IoDispatcher
import app.taskmonitor.core.monitor.apps.ANDROID_PACKAGE
import app.taskmonitor.core.monitor.apps.AppCatalog
import app.taskmonitor.core.monitor.apps.AppInfo
import app.taskmonitor.core.monitor.apps.isPartOfAndroid
import app.taskmonitor.core.monitor.apps.ownUserId
import app.taskmonitor.core.monitor.control.Outcome
import app.taskmonitor.core.monitor.control.SystemCommands
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

internal enum class HistoryRange { Today, Week, Month }

/**
 * @property app null for traffic that belongs to no app that is still here
 * @property traffic null when the app shares its UID with others: Android counts them together
 */
internal data class AppHistory(val owner: Owner, val app: AppInfo?, val screenMillis: Long, val traffic: Long?)

internal sealed interface Owner {
    data class Package(val name: String) : Owner

    /** Several apps with one UID. */
    data class Shared(val apps: List<AppInfo>) : Owner
    data object Removed : Owner
    data object Tethering : Owner
    data object System : Owner

    /** Apps that this phone does not show, for example those of another user. */
    data object Unknown : Owner
}

/** Before Android 9 traffic of mobile networks is given out only for the number of a SIM card, which this app does not ask for. */
internal val countsMobileTraffic: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P

/** @property since the first moment the numbers cover: Android keeps old days only in larger pieces */
internal class HistoryLook(val since: Long, val apps: List<AppHistory>)

/** Reads what Android itself has written down. It needs the permission "Usage access". */
internal class HistoryReader @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val catalog: AppCatalog,
    private val commands: SystemCommands,
    @param:IoDispatcher private val io: CoroutineDispatcher,
) {
    private val usage = context.getSystemService(UsageStatsManager::class.java)
    private val network = context.getSystemService(NetworkStatsManager::class.java)

    fun isAllowed(): Boolean {
        val mode = context.getSystemService(AppOpsManager::class.java)
            .checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        val isGranted = context.checkSelfPermission(Manifest.permission.PACKAGE_USAGE_STATS) == PackageManager.PERMISSION_GRANTED
        return mode == AppOpsManager.MODE_ALLOWED || mode == AppOpsManager.MODE_DEFAULT && isGranted
    }

    /** With root or Shizuku nobody has to look for the switch in the settings. */
    suspend fun allowSilently(): Boolean =
        commands.perform("cmd", "appops", "set", context.packageName, "GET_USAGE_STATS", "allow") == Outcome.Done && isAllowed()

    /** The page of this app exists since Android 10, and not everywhere. Before that there is only the list of all apps. */
    fun settings(): List<Intent> = listOf(
        Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, "package:${context.packageName}".toUri()),
        Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS),
    )

    suspend fun read(range: HistoryRange): HistoryLook = withContext(io) {
        val end = System.currentTimeMillis()
        val today = LocalDate.now()
        val firstDay = when (range) {
            HistoryRange.Today -> today
            HistoryRange.Week -> today.minusDays(6)
            HistoryRange.Month -> today.minusDays(29)
        }
        val start = firstDay.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val (since, times) = if (range == HistoryRange.Today) start to timesFromEvents(start, end) else timesFromSums(range, start, end)
        HistoryLook(since, join(times, trafficByUser(since, end)))
    }

    private fun timesFromEvents(start: Long, end: Long): Map<String, Long> {
        val events = usage.queryEvents(start, end) ?: return emptyMap()
        val screen = mutableListOf<ScreenEvent>()
        val event = UsageEvents.Event()
        while (events.getNextEvent(event)) {
            when (event.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> screen += ScreenEvent.Shown(event.timeStamp, event.packageName)
                UsageEvents.Event.ACTIVITY_PAUSED -> screen += ScreenEvent.Hidden(event.timeStamp, event.packageName)
                UsageEvents.Event.SCREEN_NON_INTERACTIVE, UsageEvents.Event.DEVICE_SHUTDOWN -> screen += ScreenEvent.Dark(event.timeStamp)
                UsageEvents.Event.DEVICE_STARTUP -> screen += ScreenEvent.Started(event.timeStamp)
            }
        }
        return screenTimes(screen, start, end)
    }

    /** Android widens the range to whole pieces of its own, so the answer tells where it really begins. */
    private fun timesFromSums(range: HistoryRange, start: Long, end: Long): Pair<Long, Map<String, Long>> {
        val pieces = if (range == HistoryRange.Week) UsageStatsManager.INTERVAL_DAILY else UsageStatsManager.INTERVAL_WEEKLY
        val sums = usage.queryUsageStats(pieces, start, end).orEmpty().filter { it.totalTimeInForeground > 0 }
        val since = sums.minOfOrNull { it.firstTimeStamp } ?: start
        return since to sums.groupBy { it.packageName }.mapValues { (_, parts) -> parts.sumOf { it.totalTimeInForeground } }
    }

    @Suppress("DEPRECATION") // The replacement, NetworkTemplate, is closed to ordinary apps.
    private fun trafficByUser(start: Long, end: Long): Map<Int, Long> {
        val sums = HashMap<Int, Long>()
        listOf(ConnectivityManager.TYPE_WIFI, ConnectivityManager.TYPE_MOBILE).forEach { type ->
            try {
                network.querySummary(type, null, start, end)?.use { stats ->
                    val bucket = NetworkStats.Bucket()
                    while (stats.hasNextBucket()) {
                        stats.getNextBucket(bucket)
                        sums.merge(bucket.uid, bucket.rxBytes + bucket.txBytes, Long::plus)
                    }
                }
            } catch (_: SecurityException) {
                // The maker of this phone wants more than the permission of Android.
            } catch (_: RemoteException) {
                // This phone has no such network.
            }
        }
        return sums
    }

    /**
     * @param times by packages
     * @param traffic by UIDs
     */
    internal fun join(times: Map<String, Long>, traffic: Map<Int, Long>): List<AppHistory> {
        val trafficByOwner = HashMap<Owner, Long>()
        traffic.forEach { (user, bytes) -> trafficByOwner.merge(ownerOf(user), bytes, Long::plus) }
        val sharing = trafficByOwner.keys.filterIsInstance<Owner.Shared>().flatMap(Owner.Shared::apps).map(AppInfo::packageName).toSet()
        // Android shows some questions itself, for example which app should open a file.
        val timesByOwner = times.mapKeys { (name, _) -> if (name == ANDROID_PACKAGE) Owner.System else Owner.Package(name) }
        return (timesByOwner.keys + trafficByOwner.keys).map { owner ->
            val name = (owner as? Owner.Package)?.name
            val bytes = if (name in sharing) null else trafficByOwner[owner] ?: 0
            AppHistory(owner, name?.let { catalog.find(it, ownUserId()) }, timesByOwner[owner] ?: 0, bytes)
        }
    }

    private fun ownerOf(user: Int): Owner {
        if (user == NetworkStats.Bucket.UID_REMOVED) return Owner.Removed
        if (user == NetworkStats.Bucket.UID_TETHERING) return Owner.Tethering
        val apps = catalog.appsOfUser(user)
        return when (apps.size) {
            0 -> if (isPartOfAndroid(user)) Owner.System else Owner.Unknown
            1 -> Owner.Package(apps.single().packageName)
            else -> Owner.Shared(apps)
        }
    }
}
