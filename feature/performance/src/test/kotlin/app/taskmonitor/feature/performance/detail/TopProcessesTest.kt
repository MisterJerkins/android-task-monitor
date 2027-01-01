package app.taskmonitor.feature.performance.detail

import androidx.lifecycle.viewModelScope
import app.base.common.JsonStores
import app.taskmonitor.core.metrics.ProcessId
import app.taskmonitor.core.metrics.ProcessSample
import app.taskmonitor.core.monitor.Monitor
import app.taskmonitor.core.settings.SettingsRepository
import app.taskmonitor.core.testing.FakeMetrics
import app.taskmonitor.core.testing.NewPhone
import app.taskmonitor.feature.performance.Resource
import com.google.common.truth.Truth.assertThat
import java.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TopProcessesTest {

    private val main = StandardTestDispatcher()
    private val phone = FakeMetrics(listOf(sampleOf("early")))

    private fun sampleOf(name: String) =
        ProcessSample(ProcessId(500, name.length.toLong()), 1, 10_100, name, 'S', 0, 1, 0, ownMemory = 1000, null, null, 0)

    @Before
    fun setUp() = Dispatchers.setMain(main)

    @After
    fun tearDown() = Dispatchers.resetMain()

    /** The clock of the phone and the one of the coroutines go together. */
    private fun TestScope.pass(seconds: Int) = repeat(seconds) {
        ShadowSystemClock.advanceBy(Duration.ofSeconds(1))
        advanceTimeBy(1.seconds)
    }

    private fun withPage(look: suspend TestScope.(TopProcessesViewModel, Monitor) -> Unit) = runTest(main) {
        val context = RuntimeEnvironment.getApplication()
        val monitor = with(NewPhone(context, backgroundScope, main)) {
            Monitor(phone, catalog, access, SettingsRepository(JsonStores(context, backgroundScope)), main, backgroundScope)
        }
        val page = TopProcessesViewModel(monitor, main)
        page.ui.launchIn(backgroundScope)
        try {
            look(page, monitor)
        } finally {
            page.viewModelScope.cancel()
        }
    }

    private val TopProcessesViewModel.names get() = ui.value.groups.map { it.main.sample.name }

    @Test
    fun `the answer for a chosen moment stays when the monitor has forgotten it`() = withPage { page, monitor ->
        pass(4)
        val moment = monitor.processes.value.last().timeMillis
        phone.processes = listOf(sampleOf("later on"))
        pass(4)
        page.ask(Resource.Memory, moment)
        pass(1)
        assertThat(page.names).containsExactly("early")
        pass(120)
        assertThat(page.names).containsExactly("early")
        page.ask(Resource.Memory, null)
        pass(1)
        assertThat(page.names).containsExactly("later on")
    }

    @Test
    fun `nobody is named for a moment when nobody has looked`() = withPage { page, monitor ->
        pass(4)
        page.ask(Resource.Memory, monitor.processes.value.first().timeMillis - 60_000)
        pass(1)
        assertThat(page.names).isEmpty()
    }
}
