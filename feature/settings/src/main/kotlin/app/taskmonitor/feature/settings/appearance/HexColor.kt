package app.taskmonitor.feature.settings.appearance

import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

/** Reads `6750A4`, `#6750a4`, the short `#64A` and `FF6750A4` copied from Android code. Null when it is not a color. */
internal fun parseHexColor(text: String): Color? {
    val digits = text.trim().removePrefix("#")
    val full = when (digits.length) {
        SHORT_LENGTH -> digits.map { "$it$it" }.joinToString("")
        FULL_LENGTH -> digits
        LENGTH_WITH_ALPHA -> digits.takeLast(FULL_LENGTH)
        else -> return null
    }
    if (!digits.all(Char::isHexDigit)) return null
    return Color(full.toInt(radix = 16) or OPAQUE)
}

/** Six digits without `#`. */
internal fun Color.toHex(): String = (toArgb() and OPAQUE.inv()).toString(radix = 16).uppercase().padStart(FULL_LENGTH, '0')

/** Keeps only what can be a part of a color, so a pasted `#6750a4` becomes `6750A4`. */
internal object HexInput : InputTransformation {

    override fun TextFieldBuffer.transformInput() {
        val digits = asCharSequence().filter(Char::isHexDigit).toString().uppercase()
        val kept = if (digits.length == LENGTH_WITH_ALPHA) digits.takeLast(FULL_LENGTH) else digits.take(FULL_LENGTH)
        if (!kept.contentEquals(asCharSequence())) replace(0, length, kept)
    }
}

private fun Char.isHexDigit() = this in '0'..'9' || this in 'a'..'f' || this in 'A'..'F'

private const val SHORT_LENGTH = 3
internal const val FULL_LENGTH = 6
private const val LENGTH_WITH_ALPHA = 8
private const val OPAQUE = 0xFF shl 24
