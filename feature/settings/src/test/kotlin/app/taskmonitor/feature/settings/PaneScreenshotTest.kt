package app.taskmonitor.feature.settings

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import app.base.testing.Device
import app.base.testing.ScreenshotTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.ParameterizedRobolectricTestRunner.Parameters

/** Wide windows after a tap in the list. */
@RunWith(ParameterizedRobolectricTestRunner::class)
class PaneScreenshotTest(private val device: Device) : ScreenshotTest() {

    @Before
    fun prepare() = SettingsSamples.prepareSchemes(device.theme)

    @Test
    fun anotherPage() = capture("pane-monitoring", device, prepare = {
        onNodeWithText("Monitoring").performClick()
    }) { SettingsSamples.Home(device.theme) }

    @Test
    fun foundOption() = capture("pane-found", device, prepare = {
        onNode(hasSetTextAction()).performTextInput("ask first")
        mainClock.advanceTimeByFrame()
        onNode(hasText("Always ask first")).performClick()
    }) { SettingsSamples.Home(device.theme) }

    companion object {
        @JvmStatic
        @Parameters(name = "{0}")
        fun devices() = listOf(Device.Landscape, Device.Tablet, Device.Desktop)
    }
}
