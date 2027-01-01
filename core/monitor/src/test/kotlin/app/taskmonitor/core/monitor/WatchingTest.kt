package app.taskmonitor.core.monitor

import com.google.common.truth.Truth.assertThat
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class WatchingTest {

    private class Moment(override val timeMillis: Long, override val isCompared: Boolean) : Look

    private val orders = MutableStateFlow(orderOf(pause = 2.seconds))
    private var seen = emptyList<Long>()
    private var last = -100_000L
    private var duration = Duration.ZERO

    private fun orderOf(pause: Duration? = null, request: Int = 0, rights: Any? = null) =
        WatchOrder(pause, memory = MEMORY, request, rights)

    /** After half a minute there is nothing to compare with. */
    private fun TestScope.looks() = orders.watched {
        delay(duration)
        Moment(currentTime, isCompared = currentTime - last <= 30_000).also { last = currentTime }
    }.onEach { looks -> seen = looks.map(Look::timeMillis) }

    private fun TestScope.watch() = looks().launchIn(backgroundScope)

    @Test
    fun `the second look comes sooner than the others`() = runTest {
        watch()
        advanceTimeBy(5.seconds)
        assertThat(seen).containsExactly(0L, 700L, 2700L, 4700L).inOrder()
    }

    @Test
    fun `old looks are forgotten`() = runTest {
        watch()
        advanceTimeBy(200.seconds)
        assertThat(seen.last() - seen.first()).isAtMost(MEMORY.inWholeMilliseconds)
    }

    @Test
    fun `held numbers stay as they are`() = runTest {
        watch()
        advanceTimeBy(1.seconds)
        orders.value = orderOf()
        advanceTimeBy(10.seconds)
        assertThat(seen).containsExactly(0L, 700L).inOrder()
    }

    @Test
    fun `a screen that is opened while the numbers are held shows them too`() = runTest {
        orders.value = orderOf()
        watch()
        advanceTimeBy(10.seconds)
        assertThat(seen).containsExactly(0L, 700L).inOrder()
    }

    @Test
    fun `an action shows its result although the numbers are held`() = runTest {
        watch()
        advanceTimeBy(1.seconds)
        orders.value = orderOf()
        advanceTimeBy(3.seconds)
        orders.value = orderOf(request = 1)
        advanceTimeBy(10.seconds)
        assertThat(seen).containsExactly(0L, 700L, 4700L).inOrder()
    }

    @Test
    fun `new rights are used at once although the numbers are held`() = runTest {
        orders.value = orderOf()
        watch()
        advanceTimeBy(5.seconds)
        orders.value = orderOf(rights = "root")
        advanceTimeBy(5.seconds)
        assertThat(seen).containsExactly(0L, 700L, 5000L).inOrder()
    }

    @Test
    fun `an action after a long pause takes the two looks that a speed needs`() = runTest {
        orders.value = orderOf()
        watch()
        advanceTimeBy(40.seconds)
        orders.value = orderOf(request = 1)
        advanceTimeBy(10.seconds)
        assertThat(seen).containsExactly(0L, 700L, 40_700L, 41_400L).inOrder()
    }

    @Test
    fun `a look that was broken off is taken again`() = runTest {
        orders.value = orderOf()
        val looks = looks()
        val visit = looks.launchIn(backgroundScope)
        advanceTimeBy(5.seconds)
        duration = 9.seconds
        orders.value = orderOf(request = 1)
        advanceTimeBy(5.seconds)
        visit.cancel()

        looks.launchIn(backgroundScope)
        advanceTimeBy(20.seconds)
        assertThat(seen).containsAtLeast(0L, 700L)
        assertThat(seen.last()).isGreaterThan(10_000)
    }

    @Test
    fun `a moment of the past has a look only when somebody has looked`() {
        val looks = listOf(1000L, 3000L, 60_000L).map { Moment(it, isCompared = true) }
        assertThat(looks.at(2200, 2.seconds)?.timeMillis).isEqualTo(3000)
        assertThat(looks.at(30_000, 2.seconds)).isNull()
        assertThat(emptyList<Moment>().at(0, 2.seconds)).isNull()
    }

    private companion object {
        val MEMORY = 60.seconds
    }
}
