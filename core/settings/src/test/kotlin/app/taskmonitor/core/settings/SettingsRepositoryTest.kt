package app.taskmonitor.core.settings

import android.app.Application
import androidx.datastore.dataStoreFile
import app.base.common.JsonStores
import app.base.settings.ContrastLevel
import app.base.settings.SchemeStyle
import app.base.settings.SeedColors
import app.base.settings.ThemeMode
import app.base.settings.ThemeSettings
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SettingsRepositoryTest {

    private val application: Application = RuntimeEnvironment.getApplication()

    private fun TestScope.repository() = SettingsRepository(JsonStores(application, backgroundScope))

    private fun store(json: String) = application.dataStoreFile("settings.json").run {
        checkNotNull(parentFile).mkdirs()
        writeText(json)
    }

    @Test
    fun `settings of the first version keep their values and get the new fields`() = runTest {
        store(
            """
            {"theme":{"mode":"Dark","dynamicColor":false,"seedColor":-10260578,"style":"Vibrant","contrast":"High","pureBlack":true},
             "monitor":{"speed":"Low"},
             "processes":{"sort":{"by":"Memory","descending":false},"isGrouped":false}}
            """.trimIndent(),
        )
        val expected = AppSettings(
            theme = ThemeSettings(
                mode = ThemeMode.Dark,
                dynamicColor = false,
                seedColor = -10260578,
                style = SchemeStyle.Vibrant,
                contrast = ContrastLevel.High,
                pureBlack = true,
                ownColor = SeedColors.own,
                lessMotion = false,
            ),
            monitor = MonitorSettings(UpdateSpeed.Low),
            processes = ProcessListSettings(
                ProcessSort(ProcessSortKey.Memory, descending = false),
                isGrouped = false,
                confirmsApps = false,
            ),
        )
        assertThat(repository().settings.first()).isEqualTo(expected)
    }

    @Test
    fun `values and fields of a newer version do no harm`() = runTest {
        store("""{"theme":{"mode":"Sepia","contrast":"High","glow":3},"sounds":{"on":true}}""")
        assertThat(repository().settings.first()).isEqualTo(AppSettings(theme = ThemeSettings(contrast = ContrastLevel.High)))
    }

    @Test
    fun `a damaged file gives the defaults`() = runTest {
        store("""{"theme":{"mode":""")
        assertThat(repository().settings.first()).isEqualTo(AppSettings())
    }

    @Test
    fun `every field survives being stored`() = runTest {
        val repository = repository()
        assertThat(repository.latest).isNull()
        val changed = AppSettings(
            theme = ThemeSettings(ownColor = 0xFF123456.toInt(), seedColor = 0xFF123456.toInt(), lessMotion = true),
            processes = ProcessListSettings(confirmsApps = true),
        )
        repository.update { changed }
        assertThat(repository.settings.first()).isEqualTo(changed)
        assertThat(repository.latest).isEqualTo(changed)
        assertThat(application.dataStoreFile("settings.json").readText()).contains("lessMotion")
    }
}
