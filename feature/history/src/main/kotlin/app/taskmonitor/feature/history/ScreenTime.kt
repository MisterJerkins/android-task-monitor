package app.taskmonitor.feature.history

/** Something that changes who is on the screen. */
internal sealed interface ScreenEvent {

    val timeMillis: Long

    data class Shown(override val timeMillis: Long, val app: String) : ScreenEvent
    data class Hidden(override val timeMillis: Long, val app: String) : ScreenEvent

    /** The screen went dark or the phone was turned off. */
    data class Dark(override val timeMillis: Long) : ScreenEvent

    /** The phone was turned on. It may have lost its power before, and then nobody has written down the end of anything. */
    data class Started(override val timeMillis: Long) : ScreenEvent
}

/**
 * Time on the screen from single events. Android's own sums cover whole days and cannot say what was "today".
 * An app that was open before [start] counts from there, and one that is still open counts until [end].
 */
internal fun screenTimes(events: List<ScreenEvent>, start: Long, end: Long): Map<String, Long> {
    val shownSince = HashMap<String, Long>()
    val seen = HashSet<String>()
    val times = HashMap<String, Long>()
    var mayBeOpenSinceStart = true
    var last = start

    fun hide(app: String, time: Long) {
        val since = shownSince.remove(app) ?: if (app in seen || !mayBeOpenSinceStart) return else start
        times[app] = (times[app] ?: 0) + (time - since).coerceAtLeast(0)
    }

    fun hideAll(time: Long) = shownSince.keys.toList().forEach { hide(it, time) }

    for (event in events) {
        when (event) {
            is ScreenEvent.Shown -> {
                shownSince.putIfAbsent(event.app, event.timeMillis)
                seen += event.app
            }
            is ScreenEvent.Hidden -> {
                hide(event.app, event.timeMillis)
                seen += event.app
            }
            is ScreenEvent.Dark -> hideAll(event.timeMillis)
            is ScreenEvent.Started -> {
                hideAll(last)
                mayBeOpenSinceStart = false
            }
        }
        last = event.timeMillis
    }
    hideAll(end)
    return times.filterValues { it >= SHORTEST_USE }
}

/** A window that has only flashed by was not used. */
private const val SHORTEST_USE = 1000L
