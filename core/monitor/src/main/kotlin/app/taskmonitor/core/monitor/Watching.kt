package app.taskmonitor.core.monitor

import kotlin.math.abs
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow

/** The phone at one moment. */
interface Look {
    val timeMillis: Long

    /** Loads and speeds are the difference between two looks, so the first one after a break has none. */
    val isCompared: Boolean
}

/**
 * The look at one [moment] of the past, null when nobody has looked then.
 * @param step the usual pause between two looks
 */
fun <T : Look> List<T>.at(moment: Long, step: Duration): T? =
    minByOrNull { abs(it.timeMillis - moment) }?.takeIf { abs(it.timeMillis - moment) <= step.inWholeMilliseconds }

/**
 * What is expected of the watching.
 * @property pause between two looks, null while the user holds the numbers still
 * @property memory older looks are forgotten
 * @property request a new number asks for a look even while the numbers are held
 * @property rights other ones may open more, so they ask for a look too
 */
internal data class WatchOrder(val pause: Duration?, val memory: Duration, val request: Int = 0, val rights: Any? = null)

/** Repeats the [look] and gives out everything that is still remembered, the newest at the end. */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun <T : Look> Flow<WatchOrder>.watched(look: suspend () -> T): Flow<List<T>> {
    var kept = emptyList<T>()
    var answered = 0
    var rights: Any? = null

    fun isEnough(order: WatchOrder) =
        order.pause == null && order.request == answered && order.rights == rights && kept.lastOrNull()?.isCompared == true
    return flatMapLatest { order ->
        if (isEnough(order)) return@flatMapLatest emptyFlow()
        flow {
            // The system needs a moment to do what it was asked for.
            if (order.request != answered) delay(SHORT_PAUSE)
            var pause = SHORT_PAUSE
            while (true) {
                val latest = look()
                kept = kept.dropWhile { latest.timeMillis - it.timeMillis > order.memory.inWholeMilliseconds } + latest
                // Not before: a look that was broken off has answered nothing.
                answered = order.request
                rights = order.rights
                emit(kept)
                if (isEnough(order)) break
                delay(pause)
                pause = order.pause ?: SHORT_PAUSE
            }
        }
    }
}

private val SHORT_PAUSE = 700.milliseconds
