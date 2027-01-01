package app.taskmonitor.feature.settings

import app.base.settings.ThemeSettings
import app.base.testing.Device
import app.base.testing.ScreenshotTest
import app.taskmonitor.feature.settings.appearance.AppearancePage
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.ParameterizedRobolectricTestRunner.Parameters

@RunWith(ParameterizedRobolectricTestRunner::class)
class AppearanceScreenshotTest(private val device: Device) : ScreenshotTest() {

    @Test
    fun readyScheme() = capture("appearance", device.theme)

    @Test
    fun ownColor() = capture("appearance-own", with(device.theme) { copy(seedColor = ownColor) })

    private fun capture(name: String, theme: ThemeSettings) {
        SettingsSamples.prepareSchemes(theme)
        capture(name, device.copy(theme = theme)) { AppearancePage(theme, onChange = {}, onBack = {}) }
    }

    companion object {
        @JvmStatic
        @Parameters(name = "{0}")
        fun devices() = Device.all
    }
}
