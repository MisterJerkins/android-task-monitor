package app.taskmonitor.core.privileged.access

import java.io.Closeable
import java.io.IOException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

internal fun Closeable.closeQuietly() = try {
    close()
} catch (_: IOException) {
    // A pipe may be broken already, and it is not needed any more.
}

/** Closes the resource when [block] fails and leaves it open for the result otherwise. */
internal inline fun <C : Closeable, T> C.closeOnFailure(block: (C) -> T): T {
    var isDone = false
    try {
        return block(this).also { isDone = true }
    } finally {
        if (!isDone) close()
    }
}

/** Runs [block] with blocking reads of [stream]. Only closing it wakes them, so cancelling the coroutine does that. */
internal suspend fun <T> closingOnCancel(stream: Closeable, block: suspend () -> T): T = coroutineScope {
    var isDone = false
    // Undispatched, or it would not start in a coroutine that is cancelled already, and [block] would wait forever.
    val guard = launch(Dispatchers.Unconfined, CoroutineStart.UNDISPATCHED) {
        try {
            awaitCancellation()
        } finally {
            if (!isDone) stream.close()
        }
    }
    try {
        block()
    } catch (e: IOException) {
        currentCoroutineContext().ensureActive()
        throw e
    } finally {
        isDone = true
        guard.cancel()
    }
}
