package app.taskmonitor.core.privileged.service

import android.os.IBinder
import android.os.Parcel
import android.os.RemoteException

/**
 * Bytes that every app has read and written since the start of the phone, from the service `storaged`. The shell user may not look
 * at the numbers of single processes, but this service answers it.
 *
 * Android has no public class for the answer. When it looks different from what is expected, the service is not asked again:
 * no number is better than a wrong one.
 */
internal class StorageByUser(find: () -> IBinder? = { systemService("storaged_pri") }) {

    private var isUsable = true
    private val service: IBinder? by lazy(find)

    /** Numbers of apps and their bytes. */
    fun read(): Map<Int, Long>? {
        val storaged = service.takeIf { isUsable } ?: return null
        val question = Parcel.obtain()
        val answer = Parcel.obtain()
        return try {
            question.writeInterfaceToken(INTERFACE)
            val isAnswered = storaged.transact(DUMP_USERS, question, answer, 0)
            if (isAnswered) parse(answer) else null
        } catch (_: RemoteException) {
            null
        } catch (_: RuntimeException) {
            null // It has refused, or this version of Android answers in another way.
        } finally {
            question.recycle()
            answer.recycle()
        }.also { isUsable = it != null }
    }

    private fun parse(answer: Parcel): Map<Int, Long>? {
        answer.readException()
        val count = answer.readInt()
        if (count !in 1..MOST_USERS) return null
        val bytes = HashMap<Int, Long>(count * 2)
        repeat(count) {
            if (answer.readInt() != 1) return null
            val user = answer.readInt()
            skipName(answer)
            bytes[user] = readBlock(answer) + readBlock(answer) // Work before the eyes of the user and in the background.
            val tasks = answer.readInt()
            repeat(tasks) {
                answer.readInt()
                skipName(answer)
                readBlock(answer)
                readBlock(answer)
            }
        }
        return bytes.takeIf { answer.dataAvail() == 0 && it.values.all { sum -> sum >= 0 } }
    }

    /** Characters read and written, bytes read and written, calls of `fsync`. Only the bytes have reached the storage. */
    private fun readBlock(answer: Parcel): Long {
        repeat(2) { answer.readLong() }
        val bytes = answer.readLong() + answer.readLong()
        answer.readLong()
        return bytes
    }

    /** A C string, padded to whole words of four bytes. */
    private fun skipName(answer: Parcel) {
        do {
            val word = answer.readInt()
            val hasEnd = (0..24 step 8).any { word ushr it and 0xFF == 0 }
        } while (!hasEnd && answer.dataAvail() > 0)
    }

    private companion object {
        const val INTERFACE = "android.os.storaged.IStoragedPrivate"
        const val DUMP_USERS = IBinder.FIRST_CALL_TRANSACTION
        const val MOST_USERS = 10_000
    }
}
