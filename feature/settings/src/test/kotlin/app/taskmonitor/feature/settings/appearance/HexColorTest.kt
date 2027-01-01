package app.taskmonitor.feature.settings.appearance

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.ui.graphics.Color
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlin.random.Random
import org.junit.Test

class HexColorTest {

    private val purple = Color(0xFF6750A4)

    @Test
    fun `reads every usual way to write a color`() {
        listOf("6750A4", "#6750A4", "6750a4", " #6750a4 ", "FF6750A4", "#ff6750a4", "006750A4").forEach {
            assertWithMessage(it).that(parseHexColor(it)).isEqualTo(purple)
        }
        assertThat(parseHexColor("#1af")).isEqualTo(Color(0xFF11AAFF))
    }

    @Test
    fun `a color is always opaque`() {
        assertThat(checkNotNull(parseHexColor("00000000")).alpha).isEqualTo(1f)
    }

    @Test
    fun `anything else is not a color`() {
        listOf("", "#", "6", "67", "6750", "6750A", "6750A45", "6750A4FF0", "GGGGGG", "6750 A", "-750A4", "٦٧٥٠١٢", "ＡＢＣＤＥＦ").forEach {
            assertWithMessage(it).that(parseHexColor(it)).isNull()
        }
    }

    @Test
    fun `written and read again it stays the same`() {
        assertThat(Color.Black.toHex()).isEqualTo("000000")
        assertThat(Color(0xFF00658E).toHex()).isEqualTo("00658E")
        repeat(200) {
            val color = Color(Random.nextInt(0x1000000) or (0xFF shl 24))
            assertThat(parseHexColor(color.toHex())).isEqualTo(color)
        }
    }

    @Test
    fun `the field keeps only digits of a color`() {
        fun typed(text: String) = TextFieldState().apply { edit { append(text); with(HexInput) { transformInput() } } }.text.toString()
        assertThat(typed("#6750a4")).isEqualTo("6750A4")
        assertThat(typed("0xFF6750A4")).isEqualTo("0FF675")
        assertThat(typed("FF6750A4")).isEqualTo("6750A4")
        assertThat(typed("6750A4B")).isEqualTo("6750A4")
        assertThat(typed("color")).isEqualTo("C")
        assertThat(typed("")).isEmpty()
    }
}
