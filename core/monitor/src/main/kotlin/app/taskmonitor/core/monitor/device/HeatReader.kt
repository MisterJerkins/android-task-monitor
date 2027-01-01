package app.taskmonitor.core.monitor.device

import android.content.Context
import android.os.Build
import android.os.PowerManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** How much the phone slows itself down to cool off. */
enum class Throttling { None, Light, Strong }

internal class HeatReader @Inject constructor(@ApplicationContext context: Context) {

    private val power = context.getSystemService(PowerManager::class.java)

    /** Null before Android 10, which does not tell. */
    fun read(): Throttling? = when {
        Build.VERSION.SDK_INT < Build.VERSION_CODES.Q -> null
        power.currentThermalStatus <= PowerManager.THERMAL_STATUS_NONE -> Throttling.None
        power.currentThermalStatus <= PowerManager.THERMAL_STATUS_MODERATE -> Throttling.Light
        else -> Throttling.Strong
    }
}
