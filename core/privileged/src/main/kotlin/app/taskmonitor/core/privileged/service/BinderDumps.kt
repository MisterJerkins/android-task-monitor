package app.taskmonitor.core.privileged.service

import android.os.IBinder
import android.os.ParcelFileDescriptor
import android.os.RemoteException
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import android.system.StructPollfd
import app.taskmonitor.core.metrics.ServiceDumps
import java.io.ByteArrayOutputStream

/** The same as `dumpsys`, but without starting a program every few seconds. */
internal class BinderDumps : ServiceDumps {

    private val services = HashMap<String, IBinder?>()

    override fun ask(service: String, vararg arguments: String): String? {
        val binder = services.getOrPut(service) { systemService(service) } ?: return null
        val (readEnd, writeEnd) = ParcelFileDescriptor.createPipe()
        return try {
            readEnd.use {
                writeEnd.use { binder.dumpAsync(it.fileDescriptor, arguments) }
                readAll(readEnd)
            }
        } catch (_: RemoteException) {
            services -= service
            null
        } catch (_: ErrnoException) {
            null
        }
    }

    /** A service that hangs must not take this one along. */
    private fun readAll(pipe: ParcelFileDescriptor): String? {
        val text = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        val wait = StructPollfd().apply {
            fd = pipe.fileDescriptor
            events = OsConstants.POLLIN.toShort()
        }
        while (Os.poll(arrayOf(wait), PATIENCE_MILLIS) > 0) {
            val count = Os.read(pipe.fileDescriptor, buffer, 0, buffer.size)
            if (count <= 0) return text.toString()
            text.write(buffer, 0, count)
        }
        return null
    }

    private companion object {
        const val PATIENCE_MILLIS = 1500
    }
}
