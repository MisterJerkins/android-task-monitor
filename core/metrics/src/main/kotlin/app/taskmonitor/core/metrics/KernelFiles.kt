package app.taskmonitor.core.metrics

import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import java.io.File
import java.io.FileDescriptor
import java.io.InterruptedIOException

/** Small files where the kernel publishes its numbers. Each kind of phone has some of them, and Android closes a part to apps. */
interface KernelFiles {

    /** Fills [buffer] from its start. Returns the number of bytes or -1 when the file is missing or closed. */
    fun read(path: String, buffer: ByteArray): Int

    /** Names inside of a folder, empty when it is missing or closed. */
    fun list(path: String): List<String>
}

/** The first line usually says everything. Null when there is nothing to read. */
fun KernelFiles.readText(path: String, limit: Int = TEXT_LIMIT): String? {
    val buffer = ByteArray(limit)
    val length = read(path, buffer)
    return if (length <= 0) null else String(buffer, 0, length).trim().ifEmpty { null }
}

fun KernelFiles.readLong(path: String): Long? = readText(path, limit = 64)?.substringBefore(' ')?.toLongOrNull()

private const val TEXT_LIMIT = 16 * 1024

/** Calls the system directly: the streams of Java do several times more work for each of a thousand files. */
class SystemFiles : KernelFiles {

    override fun read(path: String, buffer: ByteArray): Int {
        var file: FileDescriptor? = null
        try {
            file = Os.open(path, OsConstants.O_RDONLY, 0)
            var length = 0
            while (length < buffer.size) {
                val count = Os.read(file, buffer, length, buffer.size - length)
                if (count <= 0) break
                length += count
            }
            return length
        } catch (_: ErrnoException) {
            return -1 // Closed by Android, or the process has just ended.
        } catch (_: InterruptedIOException) {
            return -1
        } finally {
            if (file != null) close(file)
        }
    }

    override fun list(path: String): List<String> = File(path).list()?.asList().orEmpty()

    private fun close(file: FileDescriptor) {
        try {
            Os.close(file)
        } catch (_: ErrnoException) {
            // Nothing depends on it any more.
        }
    }
}
