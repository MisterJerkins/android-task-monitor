package app.taskmonitor.feature.startup

import app.base.common.JsonStores
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StartupChangesTest {

    private val application = RuntimeEnvironment.getApplication()
    private val chat = StartupId("com.example.chat", userId = 0)
    private val clone = StartupId("com.example.chat", userId = 999)

    @Test
    fun `the state before the first change wins`() = runTest {
        val changes = StartupChanges(JsonStores(application, backgroundScope))
        val boot = StartReceiver("Boot", isChosen = true)
        changes.remember(chat, StartupChange(listOf(boot)))
        changes.remember(chat, StartupChange(listOf(boot.copy(isChosen = false), StartReceiver("Update"))))
        changes.remember(clone, StartupChange(isLimited = true))
        assertThat(changes.read()).containsExactly(
            chat, StartupChange(listOf(boot, StartReceiver("Update"))),
            clone, StartupChange(isLimited = true),
        )

        changes.write(chat, null)
        assertThat(changes.read().keys).containsExactly(clone)
    }

    @Test
    fun `a change waits until the one before has come to its end`() = runTest {
        val changes = StartupChanges(JsonStores(application, backgroundScope))
        val steps = mutableListOf<String>()
        val first = launch {
            changes.alone {
                steps += "turn off"
                delay(1000)
                steps += "turned off"
            }
        }
        launch { changes.alone { steps += "take back" } }.join()
        first.join()
        assertThat(steps).containsExactly("turn off", "turned off", "take back").inOrder()
    }
}
