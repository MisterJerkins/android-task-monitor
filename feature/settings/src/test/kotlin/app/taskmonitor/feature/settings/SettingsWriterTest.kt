package app.taskmonitor.feature.settings

import app.base.common.JsonStores
import app.taskmonitor.core.settings.SettingsRepository
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SettingsWriterTest {

    /** Runs on real threads: a slider that is let go several times in a row must not jump back. */
    @Test
    fun `quick changes are stored in the order they were made`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val repository = SettingsRepository(JsonStores(RuntimeEnvironment.getApplication(), scope))
        val writer = SettingsWriter(repository, scope)
        val seen = mutableListOf<Int>()
        (1..CHANGES).forEach { color ->
            writer.change { settings ->
                seen += color
                settings.copy(theme = settings.theme.copy(seedColor = color))
            }
        }
        assertThat(repository.settings.first { it.theme.seedColor == CHANGES }.theme.seedColor).isEqualTo(CHANGES)
        assertThat(seen).isInStrictOrder()
        scope.cancel()
    }

    private companion object {
        const val CHANGES = 100
    }
}
