package app.taskmonitor.feature.processes.task

import androidx.lifecycle.viewModelScope
import androidx.navigation3.runtime.NavKey
import app.base.common.JsonStores
import app.base.common.UiText
import app.taskmonitor.core.monitor.Monitor
import app.taskmonitor.core.monitor.control.BackgroundLimits
import app.taskmonitor.core.monitor.control.ProcessControl
import app.taskmonitor.core.monitor.process.Reach
import app.taskmonitor.core.navigation.AppKey
import app.taskmonitor.core.navigation.ProcessKey
import app.taskmonitor.core.settings.SettingsRepository
import app.taskmonitor.core.testing.FakeMetrics
import app.taskmonitor.core.testing.NewPhone
import app.taskmonitor.feature.processes.ProcessSamples
import app.taskmonitor.feature.processes.R
import com.google.common.truth.Truth.assertThat
import java.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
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
class TaskViewModelTest {

    private val main = StandardTestDispatcher()
    private val application = RuntimeEnvironment.getApplication()
    private val samples = ProcessSamples.processes.map { it.sample }
    private val music = ProcessKey(950, 9500)
    private val radio = AppKey("com.example.radio", 0)

    @Before
    fun setUp() = Dispatchers.setMain(main)

    @After
    fun tearDown() = Dispatchers.resetMain()

    /**
     * The page is closed at the end: one that goes on by itself would never let the clock of the test stop.
     * @param before what the user has done before the page was opened
     */
    private fun withPage(
        key: NavKey,
        phone: FakeMetrics,
        before: suspend TestScope.(Monitor) -> Unit = {},
        look: suspend TestScope.(TaskViewModel) -> Unit,
    ) = runTest(main) {
        val settings = SettingsRepository(JsonStores(application, backgroundScope))
        val page = with(NewPhone(application, backgroundScope, main)) {
            val monitor = Monitor(phone, catalog, access, settings, main, backgroundScope)
            this@runTest.before(monitor)
            TaskViewModel(key, application, ProcessControl(commands), BackgroundLimits(commands), catalog, monitor, settings, main)
        }
        try {
            look(page)
        } finally {
            page.viewModelScope.cancel()
        }
    }

    @Test
    fun `nothing is read while nobody looks at an open page`() {
        val phone = FakeMetrics(samples)
        withPage(music, phone) { page ->
            val watching = page.ui.launchIn(backgroundScope)
            advanceTimeBy(10.seconds)
            assertThat(page.ui.value.task?.main?.id?.pid).isEqualTo(950)
            assertThat(phone.looks).isAtLeast(3)

            watching.cancel()
            advanceTimeBy(5.seconds)
            val before = phone.looks
            advanceTimeBy(1.minutes)
            assertThat(phone.looks).isEqualTo(before)
        }
    }

    @Test
    fun `an app that has never been here has a name and has not ended`() = withPage(radio, FakeMetrics(samples)) { page ->
        page.ui.launchIn(backgroundScope)
        advanceTimeBy(5.seconds)
        assertThat(page.ui.value.absence).isEqualTo(Absence(UiText("com.example.radio"), Absence.Reason.NotRunning))
    }

    @Test
    fun `without rights nobody says that an app does not run`() {
        val phone = FakeMetrics(samples.filter { it.name == ProcessSamples.OWN }, Reach.OwnOnly)
        withPage(radio, phone) { page ->
            page.ui.launchIn(backgroundScope)
            advanceTimeBy(5.seconds)
            assertThat(page.ui.value.absence?.reason).isEqualTo(Absence.Reason.Hidden)
        }
    }

    @Test
    fun `a process that ends keeps its name`() {
        val phone = FakeMetrics(samples)
        withPage(music, phone) { page ->
            page.ui.launchIn(backgroundScope)
            advanceTimeBy(5.seconds)
            phone.processes = samples.filter { it.id.pid != 950 }
            advanceTimeBy(5.seconds)
            assertThat(page.ui.value.absence).isEqualTo(Absence(UiText("com.example.music"), Absence.Reason.Ended))
        }
    }

    @Test
    fun `a process nobody has seen is called by its number`() = withPage(ProcessKey(4000, 1), FakeMetrics(samples)) { page ->
        page.ui.launchIn(backgroundScope)
        advanceTimeBy(5.seconds)
        assertThat(page.ui.value.absence?.name).isEqualTo(UiText(R.string.processes_pid, 4000))
    }

    @Test
    fun `held numbers from before do not speak about an app that was opened since`() {
        val phone = FakeMetrics(samples.filter { it.name != "com.example.chat" })
        val before: suspend TestScope.(Monitor) -> Unit = { monitor ->
            monitor.isPaused.value = true
            val list = monitor.processes.launchIn(backgroundScope)
            advanceTimeBy(5.seconds)
            list.cancel()
            phone.processes = samples
            ShadowSystemClock.advanceBy(Duration.ofMinutes(5))
        }
        withPage(ProcessKey(990, 9900), phone, before) { page ->
            page.ui.launchIn(backgroundScope)
            advanceTimeBy(100.milliseconds)
            assertThat(page.ui.value).isEqualTo(TaskUi())
            advanceTimeBy(5.seconds)
            assertThat(page.ui.value.task?.name).isEqualTo("com.example.chat")
        }
    }

    @Test
    fun `every visit asks anew for what was not there, although the numbers are held`() {
        val phone = FakeMetrics(samples.filter { it.name != "com.example.chat" })
        withPage(ProcessKey(990, 9900), phone, before = { it.isPaused.value = true }) { page ->
            val visit = page.ui.launchIn(backgroundScope)
            advanceTimeBy(5.seconds)
            assertThat(page.ui.value.absence?.reason).isEqualTo(Absence.Reason.Ended)
            visit.cancel()
            advanceTimeBy(5.seconds)

            phone.processes = samples
            ShadowSystemClock.advanceBy(Duration.ofMinutes(5))
            page.ui.launchIn(backgroundScope)
            advanceTimeBy(5.seconds)
            assertThat(page.ui.value.absence).isNull()
        }
    }
}
