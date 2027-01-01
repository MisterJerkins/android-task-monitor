package app.taskmonitor.feature.history

import app.taskmonitor.feature.history.ScreenEvent.Dark
import app.taskmonitor.feature.history.ScreenEvent.Hidden
import app.taskmonitor.feature.history.ScreenEvent.Shown
import app.taskmonitor.feature.history.ScreenEvent.Started
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ScreenTimeTest {

    private fun times(vararg events: ScreenEvent) = screenTimes(events.toList(), start = 10_000, end = 100_000)

    @Test
    fun `an app counts while it is shown`() {
        assertThat(times(Shown(20_000, "a"), Hidden(25_000, "a"), Shown(30_000, "a"), Hidden(33_000, "a"))).containsExactly("a", 8000L)
    }

    @Test
    fun `an app that was open before midnight counts from there, one that is still open counts until now`() {
        assertThat(times(Hidden(15_000, "old"), Shown(90_000, "new"))).containsExactly("old", 5000L, "new", 10_000L)
    }

    @Test
    fun `a dark screen ends everything, and the late end of a window changes nothing`() {
        assertThat(times(Shown(20_000, "a"), Dark(30_000), Hidden(60_000, "a"))).containsExactly("a", 10_000L)
    }

    @Test
    fun `nothing was open while the phone was off`() {
        assertThat(times(Started(80_000), Hidden(82_000, "launcher"), Shown(83_000, "a"))).containsExactly("a", 17_000L)
    }

    @Test
    fun `after a lost battery an app ends with the last thing that was written down`() {
        val events = arrayOf(Shown(20_000, "a"), Shown(25_000, "b"), Started(90_000))
        assertThat(times(*events)).containsExactly("a", 5000L)
    }

    @Test
    fun `two windows of one app follow each other without a gap`() {
        assertThat(times(Shown(20_000, "a"), Shown(22_000, "a"), Hidden(22_100, "a"))).containsExactly("a", 2100L)
    }

    @Test
    fun `a window that only flashed by was not used`() {
        assertThat(times(Shown(20_000, "a"), Hidden(20_500, "a"))).isEmpty()
    }
}
