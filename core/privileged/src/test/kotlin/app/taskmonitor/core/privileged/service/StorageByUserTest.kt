package app.taskmonitor.core.privileged.service

import android.os.Binder
import android.os.Parcel
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The answers have the form that was seen on Android 13. */
@RunWith(RobolectricTestRunner::class)
class StorageByUserTest {

    private var questions = 0

    private fun storageThat(answer: Parcel.() -> Unit) = StorageByUser {
        object : Binder() {
            override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
                questions++
                checkNotNull(reply).writeNoException()
                reply.answer()
                return true
            }
        }
    }

    private fun Parcel.writeUser(user: Int, name: String, read: Long, written: Long, tasks: Int = 0) {
        writeInt(1)
        writeInt(user)
        writeName(name)
        writeBlock(read, written)
        writeBlock(1, 2)
        writeInt(tasks)
        repeat(tasks) {
            writeInt(500 + it)
            writeName("task")
            writeBlock(9, 9)
            writeBlock(9, 9)
        }
    }

    /** A text of C in whole words, `1076` takes two of them because of the zero at its end. */
    private fun Parcel.writeName(name: String) {
        val bytes = name.toByteArray().copyOf((name.length / 4 + 1) * 4)
        for (word in bytes.indices step 4) writeInt((3 downTo 0).fold(0) { sum, part -> sum shl 8 or bytes[word + part].toInt() })
    }

    private fun Parcel.writeBlock(read: Long, written: Long) = listOf(777L, 777L, read, written, 5L).forEach(::writeLong)

    @Test
    fun `bytes of every app, before the eyes and in the background`() {
        val storage = storageThat {
            writeInt(3)
            writeUser(1076, "1076", read = 1000, written = 200)
            writeUser(10_053, "com.example.app", read = 5, written = 6, tasks = 2)
            writeUser(0, "0", read = 0, written = 0)
        }
        assertThat(storage.read()).containsExactly(1076, 1203L, 10_053, 14L, 0, 3L)
    }

    @Test
    fun `an answer of another form is not trusted, and nobody asks again`() {
        val storage = storageThat {
            writeInt(1)
            writeUser(1076, "1076", read = 1000, written = 200)
            writeInt(12345)
        }
        repeat(3) { assertThat(storage.read()).isNull() }
        assertThat(questions).isEqualTo(1)
    }

    @Test
    fun `a refusal is no crash`() {
        assertThat(storageThat { throw SecurityException("no") }.read()).isNull()
        assertThat(StorageByUser { null }.read()).isNull()
    }
}
