package app.taskmonitor.core.monitor.device

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class CurrentScaleTest {

    private val scale = CurrentScale()

    @Test
    fun `most phones count in microamperes, with any sign`() {
        assertThat(scale.toAmperes(-352_000, isDischarging = true)).isEqualTo(0.352f)
        assertThat(scale.toAmperes(1_200_000, isDischarging = false)).isEqualTo(1.2f)
    }

    @Test
    fun `some phones count in milliamperes, and it takes a moment to be sure`() {
        repeat(2) { assertThat(scale.toAmperes(-800, isDischarging = true)).isNull() }
        assertThat(scale.toAmperes(-800, isDischarging = true)).isEqualTo(0.8f)
        assertThat(scale.toAmperes(2500, isDischarging = false)).isEqualTo(2.5f)
    }

    @Test
    fun `a full battery that takes almost nothing does not spoil the unit`() {
        repeat(10) { assertThat(scale.toAmperes(3000, isDischarging = false)).isNull() }
        assertThat(scale.toAmperes(-400_000, isDischarging = true)).isEqualTo(0.4f)
        assertThat(scale.toAmperes(3000, isDischarging = false)).isEqualTo(0.003f)
    }

    @Test
    fun `no answer is no number`() {
        listOf(0L, Long.MIN_VALUE, Int.MIN_VALUE.toLong()).forEach { assertThat(scale.toAmperes(it, isDischarging = true)).isNull() }
    }
}
