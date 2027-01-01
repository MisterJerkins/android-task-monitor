package app.taskmonitor.feature.settings

import app.base.settings.ContrastLevel
import app.base.settings.ThemeSettings
import app.base.testing.Device
import app.base.testing.ScreenshotTest
import app.taskmonitor.feature.settings.appearance.AppearancePage
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.ParameterizedRobolectricTestRunner.Parameters

/** The long page from top to bottom, with the color picker open. */
@RunWith(ParameterizedRobolectricTestRunner::class)
class WholeAppearanceScreenshotTest(private val device: Device) : ScreenshotTest() {

    private val own = with(device.theme) { copy(seedColor = ownColor) }

    @Test
    fun whole() = capture("whole", own, hasWallpaperColors = true)

    @Test
    fun highContrast() = capture("whole-high-contrast", own.copy(contrast = ContrastLevel.High), hasWallpaperColors = true)

    @Test
    fun withoutWallpaperColors() = capture("whole-old-android", own, hasWallpaperColors = false)

    @Test
    fun wallpaperColors() = capture("whole-dynamic", device.theme.copy(dynamicColor = true), hasWallpaperColors = true)

    private fun capture(name: String, theme: ThemeSettings, hasWallpaperColors: Boolean) {
        SettingsSamples.prepareSchemes(theme)
        capture(name, device.copy(theme = theme)) {
            AppearancePage(theme, onChange = {}, onBack = {}, hasWallpaperColors = hasWallpaperColors)
        }
    }

    companion object {
        @JvmStatic
        @Parameters(name = "{0}")
        fun devices() = listOf(
            Device.Phone.copy(height = 1560),
            Device.DarkPhone.copy(height = 1560),
            Device.RussianPhone.copy(height = 1560),
            Device.LargeFontPhone.copy(height = 2300),
        )
    }
}
