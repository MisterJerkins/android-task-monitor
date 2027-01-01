package app.taskmonitor.core.ui

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 35])
class AmountsTest {

    private val amounts by lazy { Amounts(RuntimeEnvironment.getApplication()) }

    @Test
    fun `small shares keep a digit, large ones do not need it`() {
        assertThat(amounts.finePercent(0f)).isEqualTo("0%")
        assertThat(amounts.finePercent(0.0123f)).isEqualTo("1.2%")
        assertThat(amounts.finePercent(0.0996f)).isEqualTo("10%")
        assertThat(amounts.finePercent(1f)).isEqualTo("100%")
    }

    @Test
    fun `memory is counted in powers of two`() {
        assertThat(amounts.memory(8L * 1024 * 1024 * 1024)).isEqualTo("8.0 GB")
        assertThat(amounts.memory(512L * 1024 * 1024)).isEqualTo("512 MB")
        assertThat(amounts.memory(0)).isEqualTo("0 B")
    }

    @Test
    fun `files are counted as everywhere in Android`() {
        assertThat(amounts.data(8_000_000_000)).isEqualTo("8.0 GB")
        assertThat(amounts.speed(1_500_000)).isEqualTo("1.5 MB/s")
    }

    @Test
    fun `the two largest parts of a time`() {
        assertThat(amounts.duration(0)).isEqualTo("0 s")
        assertThat(amounts.duration(61_000)).isEqualTo("1 min 1 s")
        assertThat(amounts.duration(3_600_000)).isEqualTo("1 h")
        assertThat(amounts.duration(90_061_000)).isEqualTo("1 d 1 h")
    }

    @Test
    fun `units of electricity and of speed`() {
        assertThat(amounts.frequency(2_841_600)).isEqualTo("2.84 GHz")
        assertThat(amounts.frequency(300_000)).isEqualTo("300 MHz")
        assertThat(amounts.current(0.352f)).isEqualTo("352 mA")
        assertThat(amounts.current(1.2f)).isEqualTo("1.20 A")
        assertThat(amounts.power(3.456f)).isEqualTo("3.5 W")
        assertThat(amounts.temperature(36.6f)).isEqualTo("37 °C")
    }

    @Test
    @Config(sdk = [35], qualifiers = "ru")
    fun `Russian units`() {
        // Android 14 and older put a space there that cannot break the line, newer ones a narrower one.
        assertThat(amounts.speed(1_500_000).replace(Regex("\\p{Zs}"), " ")).isEqualTo("1,5 МБ/с")
        assertThat(amounts.duration(90_061_000)).isEqualTo("1 д 1 ч")
    }
}
