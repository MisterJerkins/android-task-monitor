package app.taskmonitor.core.monitor.device

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import androidx.compose.runtime.Immutable
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlin.math.abs

enum class BatteryState { Charging, Discharging, Full, NotCharging }

enum class BatteryHealth { Good, Overheated, Cold, Dead, Overvoltage, Failed }

/**
 * @property level from 0 to 1
 * @property temperature in degrees Celsius
 * @property volts as the battery reports it: phones with two cells may tell only about one of them
 * @property amperes without a sign, [state] says where the current flows. Null while the unit of this phone is not clear
 * @property cycles full charges so far, since Android 14
 * @property fullInMillis the system's own guess
 */
@Immutable
data class BatteryReading(
    val level: Float,
    val state: BatteryState?,
    val health: BatteryHealth?,
    val temperature: Float?,
    val volts: Float?,
    val amperes: Float?,
    val cycles: Int?,
    val fullInMillis: Long?,
) {
    val watts: Float? get() = volts?.let { voltage -> amperes?.let { it * voltage } }
}

internal class BatteryReader @Inject constructor(@param:ApplicationContext private val context: Context) {

    private val manager = context.getSystemService(BatteryManager::class.java)
    private val scale = CurrentScale()

    fun read(): BatteryReading? {
        // The system keeps the last message about the battery, so nothing has to listen all the time.
        val message = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return null
        val level = message.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val whole = message.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        if (level < 0 || whole <= 0) return null
        val state = stateOf(message.getIntExtra(BatteryManager.EXTRA_STATUS, 0))
        return BatteryReading(
            level = level.toFloat() / whole,
            state = state,
            health = healthOf(message.getIntExtra(BatteryManager.EXTRA_HEALTH, 0)),
            temperature = message.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0).takeIf { it != 0 }?.div(10f),
            volts = message.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0).takeIf { it in POSSIBLE_MILLIVOLTS }?.div(1000f),
            amperes = scale.toAmperes(
                manager.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW),
                state == BatteryState.Discharging,
            ),
            cycles = cyclesOf(message),
            fullInMillis = timeToFull(state),
        )
    }

    private fun cyclesOf(message: Intent): Int? =
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) null
        else message.getIntExtra(BatteryManager.EXTRA_CYCLE_COUNT, 0).takeIf { it > 0 }

    private fun timeToFull(state: BatteryState?): Long? =
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || state != BatteryState.Charging) null
        else manager.computeChargeTimeRemaining().takeIf { it > 0 }

    private fun stateOf(status: Int): BatteryState? = when (status) {
        BatteryManager.BATTERY_STATUS_CHARGING -> BatteryState.Charging
        BatteryManager.BATTERY_STATUS_DISCHARGING -> BatteryState.Discharging
        BatteryManager.BATTERY_STATUS_FULL -> BatteryState.Full
        BatteryManager.BATTERY_STATUS_NOT_CHARGING -> BatteryState.NotCharging
        else -> null
    }

    private fun healthOf(health: Int): BatteryHealth? = when (health) {
        BatteryManager.BATTERY_HEALTH_GOOD -> BatteryHealth.Good
        BatteryManager.BATTERY_HEALTH_OVERHEAT -> BatteryHealth.Overheated
        BatteryManager.BATTERY_HEALTH_COLD -> BatteryHealth.Cold
        BatteryManager.BATTERY_HEALTH_DEAD -> BatteryHealth.Dead
        BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> BatteryHealth.Overvoltage
        BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> BatteryHealth.Failed
        else -> null
    }

    private companion object {
        val POSSIBLE_MILLIVOLTS = 2_000..25_000
    }
}

/**
 * Android asks for microamperes, but some phones give milliamperes. The size of the numbers tells them apart:
 * no phone takes 25 amperes, and one with its screen on needs much more than 10 milliamperes.
 */
internal class CurrentScale {

    private var smallInRow = 0
    private var perAmpere: Float? = null

    /** Null while the unit is not clear, and on phones that do not measure the current. */
    fun toAmperes(raw: Long, isDischarging: Boolean): Float? {
        val size = abs(raw)
        if (raw == Long.MIN_VALUE || size == 0L || size == -Int.MIN_VALUE.toLong()) return null
        if (size > LARGEST_MILLIAMPERES) {
            perAmpere = MICRO
        } else if (perAmpere == null && isDischarging && size < SMALLEST_MICROAMPERES && ++smallInRow >= PROOFS) {
            perAmpere = MILLI
        }
        return perAmpere?.let { size / it }
    }

    private companion object {
        const val LARGEST_MILLIAMPERES = 25_000L
        const val SMALLEST_MICROAMPERES = 10_000L
        const val PROOFS = 3
        const val MICRO = 1_000_000f
        const val MILLI = 1_000f
    }
}
