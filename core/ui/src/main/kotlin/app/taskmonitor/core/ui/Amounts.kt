package app.taskmonitor.core.ui

import android.content.Context
import android.text.format.Formatter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

/** Numbers of the monitor in the language of the user. */
class Amounts(private val context: Context) {

    private val locale: Locale = context.resources.configuration.locales[0]
    private val whole = NumberFormat.getPercentInstance(locale)
    private val exact = NumberFormat.getPercentInstance(locale).apply { maximumFractionDigits = 1 }
    private val plain = NumberFormat.getIntegerInstance(locale)
    private val decimal = NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = 1 }

    /** `42%`. */
    fun percent(share: Float): String = whole.format(share)

    /** `2.4%`, but `42%`: most processes use so little that they would all look equal. */
    fun finePercent(share: Float): String = if (share < 0.0995f) exact.format(share) else whole.format(share)

    /** Memory is counted in powers of two, so a phone with 8 GB has 8 GB. Android knows the units only for powers of ten. */
    fun memory(bytes: Long): String {
        var left = bytes.toDouble()
        var unit = 1.0
        while (left >= 1000) {
            left /= 1024
            unit *= 1000
        }
        return Formatter.formatShortFileSize(context, (left * unit).toLong())
    }

    /** Files and traffic, counted as everywhere in Android. */
    fun data(bytes: Long): String = Formatter.formatShortFileSize(context, bytes)

    fun speed(bytesPerSecond: Long): String = context.getString(R.string.ui_per_second, data(bytesPerSecond))

    /** `2.84 GHz` from kilohertz. */
    fun frequency(kilohertz: Long): String =
        if (kilohertz >= 1_000_000) context.getString(R.string.ui_gigahertz, twoDigits.format(kilohertz / 1e6))
        else context.getString(R.string.ui_megahertz, plain.format(kilohertz / 1000))

    fun power(watts: Float): String = context.getString(R.string.ui_watts, decimal.format(watts))

    fun voltage(volts: Float): String = context.getString(R.string.ui_volts, twoDigits.format(volts))

    fun current(amperes: Float): String =
        if (amperes >= 1) context.getString(R.string.ui_amperes, twoDigits.format(amperes))
        else context.getString(R.string.ui_milliamperes, plain.format((amperes * 1000).roundToInt()))

    fun count(number: Number): String = plain.format(number)

    fun temperature(celsius: Float): String = context.getString(R.string.ui_celsius, plain.format(celsius.roundToInt()))

    /** `3 d 4 h`, `5 min`: the two largest parts say enough. */
    fun duration(millis: Long): String {
        val minutes = millis / 60_000
        val parts = listOf(
            R.string.ui_days to minutes / (24 * 60),
            R.string.ui_hours to minutes / 60 % 24,
            R.string.ui_minutes to minutes % 60,
            R.string.ui_seconds to millis / 1000 % 60,
        )
        val first = parts.indexOfFirst { (_, value) -> value > 0 }.takeIf { it >= 0 } ?: parts.lastIndex
        return parts.drop(first).take(2).filterIndexed { index, (_, value) -> index == 0 || value > 0 }
            .joinToString(" ") { (unit, value) -> context.getString(unit, plain.format(value)) }
    }

    private val twoDigits = NumberFormat.getNumberInstance(locale).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }
}

@Composable
fun rememberAmounts(): Amounts {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    return remember(context, configuration) { Amounts(context) }
}
