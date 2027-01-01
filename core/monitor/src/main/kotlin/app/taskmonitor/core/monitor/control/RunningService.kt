package app.taskmonitor.core.monitor.control

import androidx.compose.runtime.Immutable

/**
 * A part of an app that works without a window.
 * @property component `package/.Name`
 * @property isInFront keeps a notification, so that the user knows about it
 */
@Immutable
data class RunningService(val component: String, val isInFront: Boolean) {
    val name: String get() = component.substringAfterLast('/').substringAfterLast('.')
}

/**
 * The answer of `dumpsys activity services` holds the services of all people on the phone and of every app whose name contains
 * [packageName]. Only those of this app of [userId] are wanted.
 * Its fields come and go between versions of Android, so each one is found by its name.
 * Only a line with this very beginning is a running service, connections and restarts look alike.
 */
internal fun parseServices(dump: String, packageName: String, userId: Int) = dump.split(RECORD).drop(1).mapNotNull { block ->
    val head = block.lineSequence().first()
    val component = componentInHead.find(head)?.value?.takeIf { " u$userId " in head && it.startsWith("$packageName/") }
        ?: return@mapNotNull null
    val fields = block.lineSequence().map(String::trim)
    if (fields.none { it.startsWith("app=ProcessRecord") }) return@mapNotNull null
    RunningService(component, isInFront = fields.any { it.startsWith("isForeground=true") })
}

private const val RECORD = "\n  * ServiceRecord{"

/** `1a2b3c u0 com.example/.SyncService:instance c:com.caller}`. */
private val componentInHead = Regex("""[\w.]+/[\w.$]+""")
