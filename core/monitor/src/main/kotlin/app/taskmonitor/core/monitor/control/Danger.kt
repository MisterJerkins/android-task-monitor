package app.taskmonitor.core.monitor.control

import app.taskmonitor.core.metrics.ProcessSample
import app.taskmonitor.core.monitor.apps.AppInfo
import app.taskmonitor.core.monitor.apps.isPartOfAndroid
import app.taskmonitor.core.monitor.process.RunningProcess

/** What may happen when a process ends, from the mildest to the worst. */
enum class Danger {
    /** An app of the user: it loses what it has not saved. */
    None,

    /** A part of the system. Android starts it again, but something stops working for a moment or until a restart. */
    System,

    /** The screen, the calls or the keyboard go away for a moment. */
    Shell,

    /** The phone restarts at once, everything unsaved is lost. */
    Restart,

    /** It cannot be ended at all, or nothing would be left that could be used. */
    Forbidden,
}

/** @param ownPackage this app itself: its end only closes the window */
fun RunningProcess.danger(ownPackage: String): Danger {
    // Any app may give its process a famous name, but not the number of a part of Android.
    val isPartOfAndroid = isPartOfAndroid(sample.userId)
    val name = sample.programName
    return when {
        sample.isKernel || id.pid == 1 || isPartOfAndroid && name in untouchable -> Danger.Forbidden
        app?.packageName == ownPackage -> Danger.None
        isPartOfAndroid && (name in restarting || drivers.containsMatchIn(name)) -> Danger.Restart
        possibleApps.any(AppInfo::isEssential) -> Danger.Shell
        isPartOfAndroid || possibleApps.any(AppInfo::isPartOfSystem) -> Danger.System
        // It may be anything, also a part of the system.
        possibleApps.any { !it.isKnown } -> Danger.System
        // Android marks what it keeps alive at any price, for example the home screen of the maker.
        (sample.oomScore ?: 0) < 0 -> Danger.System
        else -> Danger.None
    }
}

fun List<RunningProcess>.danger(ownPackage: String): Danger = maxOfOrNull { it.danger(ownPackage) } ?: Danger.None

/** `/system/bin/surfaceflinger` → `surfaceflinger`. */
val ProcessSample.programName: String get() = name.substringBefore(' ').substringAfterLast('/')

/** Without them the phone restarts completely, stops in the middle or does not start its services again. */
private val untouchable = setOf("init", "ueventd", "vold", "apexd", "servicemanager", "hwservicemanager", "vndservicemanager")

/** The whole of Android starts anew together with any of these. The end of `netd` takes `zygote` along. */
private val restarting = setOf("system_server", "zygote", "zygote64", "zygote_secondary", "surfaceflinger", "netd")

/** The drivers of the screen take `surfaceflinger` along. Makers have their own names for them, but these words stay. */
private val drivers = Regex("""(graphics|display)\.(composer|allocator)|composer\.hwc3""")
