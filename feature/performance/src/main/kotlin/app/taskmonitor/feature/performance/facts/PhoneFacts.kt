package app.taskmonitor.feature.performance.facts

import android.app.usage.StorageStatsManager
import android.content.Context
import android.os.Build
import android.os.storage.StorageManager
import androidx.compose.runtime.Immutable
import app.base.common.IoDispatcher
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/** What does not change while the app runs. Null is what this phone does not tell. */
@Immutable
internal data class PhoneFacts(
    val processor: String?,
    val architecture: String,
    val storageTotal: Long?,
    val storageFree: Long?,
    val graphics: GraphicsFacts?,
)

/** @property name as the driver calls the chip, for example `Adreno (TM) 740` */
@Immutable
internal data class GraphicsFacts(val name: String, val version: String)

internal class PhoneFactsReader @Inject constructor(
    @param:ApplicationContext private val context: Context,
    @param:IoDispatcher private val io: CoroutineDispatcher,
) {
    suspend fun read(): PhoneFacts = withContext(io) {
        val storage = context.getSystemService(StorageStatsManager::class.java)
        PhoneFacts(
            processor = processorName(),
            architecture = Build.SUPPORTED_ABIS.first(),
            storageTotal = bytesOrNull { storage.getTotalBytes(StorageManager.UUID_DEFAULT) },
            storageFree = bytesOrNull { storage.getFreeBytes(StorageManager.UUID_DEFAULT) },
            graphics = readGraphics(),
        )
    }

    /** Before Android 12 there is only the name of the board. */
    private fun processorName(): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return Build.HARDWARE
        val parts = listOf(Build.SOC_MANUFACTURER, Build.SOC_MODEL).filter { it != Build.UNKNOWN }
        return parts.joinToString(" ").ifEmpty { Build.HARDWARE }
    }

    private fun bytesOrNull(read: () -> Long): Long? = try {
        read()
    } catch (_: IOException) {
        null
    }
}
