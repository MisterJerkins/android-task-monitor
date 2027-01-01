package app.taskmonitor.feature.settings

import app.base.testing.Device
import app.base.testing.ScreenshotTest
import app.taskmonitor.core.settings.AppSettings
import app.taskmonitor.feature.settings.about.LibrariesPage
import app.taskmonitor.feature.settings.about.License
import app.taskmonitor.feature.settings.about.LicensePage
import app.taskmonitor.feature.settings.about.toParagraphs
import app.taskmonitor.feature.settings.page.OwnPage
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.ParameterizedRobolectricTestRunner.Parameters
import org.robolectric.RuntimeEnvironment

@RunWith(ParameterizedRobolectricTestRunner::class)
class PagesScreenshotTest(private val device: Device) : ScreenshotTest() {

    @Test
    fun language() = page("language", OwnPage.Language)

    @Test
    fun monitoring() = page("monitoring", OwnPage.Monitoring)

    @Test
    fun access() = page("access", OwnPage.Access)

    @Test
    fun about() = page("about", OwnPage.About)

    @Test
    fun libraries() = capture("libraries", device) { LibrariesPage(onOpenLicense = {}, onBack = {}) }

    @Test
    fun license() {
        val text = License.Apache.readText(RuntimeEnvironment.getApplication().resources)
        capture("license", device) { LicensePage(License.Apache, text.toParagraphs(), onBack = {}) }
    }

    private fun page(name: String, page: OwnPage) =
        capture(name, device) { SettingsSamples.Page(page, AppSettings(theme = device.theme)) }

    companion object {
        @JvmStatic
        @Parameters(name = "{0}")
        fun devices() = Device.basic
    }
}
