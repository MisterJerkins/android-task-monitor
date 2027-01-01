package app.taskmonitor.feature.settings

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performTextInput
import app.base.testing.Device
import app.base.testing.ScreenshotTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.ParameterizedRobolectricTestRunner.Parameters

@RunWith(ParameterizedRobolectricTestRunner::class)
class SettingsHomeScreenshotTest(private val device: Device) : ScreenshotTest() {

    @Before
    fun prepare() = SettingsSamples.prepareSchemes(device.theme)

    @Test
    fun home() = capture("home", device) { SettingsSamples.Home(device.theme) }

    @Test
    fun search() = search("search", if (device.language == "ru") "цвет" else "color")

    @Test
    fun nothingFound() = search("search-empty", if (device.language == "ru") "погода" else "weather")

    private fun search(name: String, query: String) = capture(name, device, prepare = {
        onNode(hasSetTextAction()).performTextInput(query)
    }) { SettingsSamples.Home(device.theme) }

    companion object {
        @JvmStatic
        @Parameters(name = "{0}")
        fun devices() = Device.all
    }
}
