package app.taskmonitor.core.privileged.testing

import android.os.Looper
import java.time.Duration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import org.robolectric.Shadows.shadowOf

/** Runs [action] on the main thread of Robolectric and lets its messages through until it ends. */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun <T> onMainThread(action: suspend () -> T): T {
    val result = startOnMainThread(action)
    idleUntil { result.isCompleted }
    return result.getCompleted()
}

internal fun <T> startOnMainThread(action: suspend () -> T): Deferred<T> =
    CoroutineScope(Dispatchers.Main).async { action() }

internal fun idleUntil(condition: () -> Boolean) {
    val deadline = System.nanoTime() + Duration.ofSeconds(20).toNanos()
    while (!condition()) {
        check(System.nanoTime() < deadline) { "Nothing has happened for too long" }
        shadowOf(Looper.getMainLooper()).idle()
        Thread.sleep(1)
    }
}

/** Moves the clock of Android, not the real one. */
internal fun skip(seconds: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(seconds))
