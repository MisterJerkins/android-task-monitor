package app.taskmonitor.feature.performance

import app.base.testing.Device
import app.base.testing.ScreenshotTest
import app.taskmonitor.core.ui.InMainScreen
import app.taskmonitor.feature.performance.detail.ResourcePage
import app.taskmonitor.feature.performance.detail.TopUi
import app.taskmonitor.feature.performance.overview.PerformancePanes
import java.time.Duration
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.ParameterizedRobolectricTestRunner.Parameters
import org.robolectric.shadows.ShadowSystemClock

/** The overview, on wide windows with a page beside it. */
@RunWith(ParameterizedRobolectricTestRunner::class)
class PerformanceScreenshotTest(private val device: Device) : ScreenshotTest() {

    private fun show(name: String, ui: PerformanceUi) = capture(name, device) {
        InMainScreen {
            PerformancePanes(ui, onTogglePause = {}, onOpen = {}) { resource ->
                ResourcePage(resource, ui, PerformanceSamples.top, moment = null, {}, {}, {}, {})
            }
        }
    }

    @Test
    fun overview() = show("overview", PerformanceSamples.whole)

    @Test
    fun overviewWithoutAccess() = show("overview-closed", PerformanceSamples.closed)

    companion object {
        @JvmStatic
        @Parameters(name = "{0}")
        fun devices() = Device.all
    }
}

/** Every page of its own. */
@RunWith(ParameterizedRobolectricTestRunner::class)
class ResourceScreenshotTest(private val device: Device) : ScreenshotTest() {

    /** Nobody looks at a phone that was started a moment ago. */
    @Before
    fun startEarlier() = ShadowSystemClock.advanceBy(Duration.ofMinutes(134))

    private fun show(
        name: String,
        resource: Resource,
        ui: PerformanceUi = PerformanceSamples.whole,
        top: TopUi = PerformanceSamples.top,
        moment: Long? = null,
    ) =
        capture(name, device) { ResourcePage(resource, ui, top, moment, {}, {}, {}, {}) }

    @Test
    fun processor() = show("cpu", Resource.Cpu, moment = 36_000)

    @Test
    fun processorWithoutAccess() = show("cpu-closed", Resource.Cpu, PerformanceSamples.closed, TopUi())

    @Test
    fun memory() = show("memory", Resource.Memory)

    @Test
    fun disk() = show("disk", Resource.Disk)

    @Test
    fun network() = show("network", Resource.Network, top = TopUi())

    @Test
    fun graphics() = show("gpu", Resource.Gpu, top = TopUi())

    @Test
    fun battery() = show("battery", Resource.Battery, top = TopUi())

    companion object {
        @JvmStatic
        @Parameters(name = "{0}")
        fun devices() = Device.basic
    }
}
