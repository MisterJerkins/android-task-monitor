package app.taskmonitor.feature.settings

import app.base.settings.SchemeStyle
import app.base.settings.SeedColors
import app.base.settings.ThemeSettings
import app.base.testing.Device
import app.base.testing.ScreenshotTest
import app.taskmonitor.feature.settings.appearance.AppearancePage
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.ParameterizedRobolectricTestRunner.Parameters

/** Every ready scheme on a phone, light and dark. The style changes from scheme to scheme, so all of them are seen. */
@RunWith(ParameterizedRobolectricTestRunner::class)
class SchemesScreenshotTest(private val device: Device) : ScreenshotTest() {

    @Test
    fun scheme() {
        SettingsSamples.prepareSchemes(device.theme)
        capture("scheme", device) { AppearancePage(device.theme, onChange = {}, onBack = {}) }
    }

    companion object {
        private val names = listOf("ocean", "lagoon", "forest", "honey", "clay", "rose", "plum", "iris")

        private fun variant(brightness: ThemeSettings, suffix: String) = names.mapIndexed { index, name ->
            val style = SchemeStyle.entries[index % SchemeStyle.entries.size]
            Device.Phone.copy(name = "$name-$suffix", theme = brightness.copy(seedColor = SeedColors.all[index], style = style))
        }

        @JvmStatic
        @Parameters(name = "{0}")
        fun devices() = variant(Device.lightTheme, "light") + variant(Device.darkTheme, "dark")
    }
}
