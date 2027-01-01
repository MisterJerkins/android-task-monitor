package app.taskmonitor.feature.startup

import app.base.common.JsonStores
import app.taskmonitor.core.monitor.control.BackgroundLimits
import app.taskmonitor.core.monitor.control.OtherUsers
import app.taskmonitor.core.monitor.process.Reach
import app.taskmonitor.core.privileged.BootReceiver
import app.taskmonitor.core.privileged.CommandResult
import app.taskmonitor.core.privileged.ServiceInfo
import app.taskmonitor.core.testing.FakeService
import app.taskmonitor.core.testing.NewPhone
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Whatever is turned off here must come back exactly as it was. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StartupViewModelTest {

    /**
     * A phone with a clone of the chat. It writes the commands down and keeps the state of every class.
     * A command that holds one of the [refused] words fails with its answer.
     */
    private class Phone : FakeService() {
        var userId = 0
        val commands = mutableListOf<String>()
        val refused = mutableMapOf<String, CommandResult>()
        var clone = listOf(receiver("Boot"), receiver("Update", isChosen = true), receiver("Old", isOn = false))
        var hidesClone = false
        private val limited = mutableSetOf<String>()

        /** Called before a command is carried out, as if something happened while it runs. */
        var during: (String) -> Unit = {}

        private fun receiver(name: String, isOn: Boolean = true, isChosen: Boolean = false) =
            BootReceiver("com.example.chat", name, isOn, isChosen)

        override fun describe() = ServiceInfo(userId, 42)

        override fun readBootReceivers(userId: Int) = if (userId == CLONE && !hidesClone) clone else emptyList()

        override fun run(command: Array<String>): CommandResult {
            val text = command.joinToString(" ")
            commands += text
            during(text)
            refused.entries.firstOrNull { it.key in text }?.let { return it.value }
            return CommandResult(0, answerTo(text, command))
        }

        private fun answerTo(text: String, command: Array<String>): String {
            when {
                "list users" in text -> return "UserInfo{0:Owner:13}" + if (hidesClone) "" else "\nUserInfo{$CLONE:Clone:30}"
                "pm path" in text -> return "package:/data/app/base.apk"
                "appops get" in text -> return if (command[4] in limited) "ignore" else "allow"
                "appops set" in text -> if (text.endsWith("ignore")) limited += command[4] else limited -= command[4]
                else -> turn(command.last().substringAfter('/'), command[1])
            }
            return ""
        }

        private fun turn(name: String, state: String) {
            clone = clone.map { if (it.name == name) it.copy(isOn = state != "disable", isChosen = state == "enable") else it }
        }

        fun changes() = commands.filter { " disable " in it || " enable " in it || "default-state" in it || "appops set" in it }
    }

    private val context = RuntimeEnvironment.getApplication()
    private val main = UnconfinedTestDispatcher()
    private val phone = Phone()
    private val atFirst = phone.clone
    private val id = StartupId("com.example.chat", CLONE)
    private val boot = StartReceiver("Boot")
    private val update = StartReceiver("Update", isChosen = true)

    @Before
    fun setUp() = Dispatchers.setMain(main)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun withPage(look: suspend TestScope.(StartupViewModel, StartupChanges) -> Unit) = runTest(main) {
        val changes = StartupChanges(JsonStores(context, backgroundScope))
        val page = with(NewPhone(context, CoroutineScope(main), main, phone)) {
            val apps = StartupApps(context, catalog, commands, BackgroundLimits(commands), OtherUsers(commands), main)
            StartupViewModel(apps, changes, door, backgroundScope)
        }
        look(page, changes)
    }

    private suspend fun StartupViewModel.readAs(user: Int) {
        phone.userId = user
        refresh()
        ui.first { it.apps != null && it.reach == if (user == ROOT) Reach.Root else Reach.Shell }
    }

    /** The row as the finger finds it. */
    private fun StartupViewModel.turnClone(isOn: Boolean) = turn(ui.value.apps.orEmpty().first { it.id == id }, isOn)

    private fun error(text: String) = CommandResult(255, text)

    @Test
    fun `off and on again leaves everything as it was`() = withPage { page, changes ->
        page.readAs(ROOT)
        page.turnClone(isOn = false)
        assertThat(phone.clone.any { it.isOn }).isFalse()
        assertThat(changes.read()).containsExactly(id, StartupChange(listOf(boot, update)))
        page.turnClone(isOn = true)
        assertThat(phone.clone).isEqualTo(atFirst)
        assertThat(changes.read()).isEmpty()
    }

    @Test
    fun `what somebody else has turned off stays off, however often the switch is used`() = withPage { page, changes ->
        page.readAs(ROOT)
        listOf(false, true, false, true).forEach { page.turnClone(it) }
        assertThat(phone.clone).isEqualTo(atFirst)
        assertThat(changes.read()).isEmpty()
    }

    @Test
    fun `the second one of two quick taps does nothing`() = withPage { page, _ ->
        page.readAs(ROOT)
        page.turnClone(isOn = false)
        val row = page.ui.value.apps.orEmpty().first { it.id == id }
        repeat(2) { page.turn(row, isOn = true) }
        assertThat(phone.clone).isEqualTo(atFirst)
    }

    @Test
    fun `everything comes back, also what the list does not show`() = withPage { page, changes ->
        page.readAs(ROOT)
        page.turnClone(isOn = false)
        phone.hidesClone = true
        page.refresh()
        page.restoreAll()
        phone.hidesClone = false
        assertThat(phone.clone).isEqualTo(atFirst)
        assertThat(changes.read()).isEmpty()
    }

    @Test
    fun `an entry is forgotten only when the app is really gone`() = withPage { page, changes ->
        changes.remember(id, StartupChange(listOf(boot)))
        page.readAs(ROOT)
        phone.refused["default-state"] = error("Error: not now")
        val closed = error("java.lang.SecurityException: Shell does not have permission")
        listOf(closed, CommandResult(20, "cmd: Can't find service: package")).forEach {
            phone.refused["pm path"] = it
            page.restoreAll()
            assertThat(changes.read()).containsExactly(id, StartupChange(listOf(boot)))
        }
        phone.refused["pm path"] = CommandResult(1, "")
        page.restoreAll()
        assertThat(changes.read()).isEmpty()
    }

    @Test
    fun `a class that an update has dropped is no reason to keep the entry`() = withPage { page, changes ->
        changes.remember(id, StartupChange(listOf(boot)))
        page.readAs(ROOT)
        phone.refused["default-state"] = error("java.lang.IllegalArgumentException: Component class Boot does not exist in x\n\tat y")
        page.restoreAll()
        assertThat(changes.read()).isEmpty()
    }

    @Test
    fun `half a change is written down, a refused one is not`() = withPage { page, changes ->
        page.readAs(ROOT)
        phone.refused["disable"] = error("Error: not now")
        page.turnClone(isOn = false)
        assertThat(changes.read()).isEmpty()

        phone.refused.clear()
        phone.refused["/Update"] = error("Error: not now")
        page.turnClone(isOn = false)
        assertThat(changes.read()).containsExactly(id, StartupChange(listOf(boot, update)))
    }

    @Test
    fun `a limit of Shizuku is taken back after root has turned off the start too`() = withPage { page, changes ->
        page.readAs(SHELL)
        page.turnClone(isOn = false)
        page.readAs(ROOT)
        page.turnClone(isOn = false)
        assertThat(changes.read()).containsExactly(id, StartupChange(listOf(boot, update), isLimited = true))

        page.turnClone(isOn = true)
        assertThat(phone.clone).isEqualTo(atFirst)
        assertThat(phone.changes().count { it.endsWith("IN_BACKGROUND allow") }).isEqualTo(1)
        assertThat(changes.read()).isEmpty()
    }

    @Test
    fun `Shizuku leaves alone what only root can take back`() = withPage { page, changes ->
        changes.remember(id, StartupChange(listOf(boot)))
        page.readAs(SHELL)
        page.restoreAll()
        assertThat(phone.changes()).isEmpty()
        assertThat(changes.read()).containsExactly(id, StartupChange(listOf(boot)))
    }

    @Test
    fun `a switch does not jump back while the slow answers are on their way`() = withPage { page, _ ->
        fun starts() = with(page.ui.value) { shown.map { it.startsWith(reach) } }
        context.installChat()
        page.readAs(SHELL)
        assertThat(starts()).containsExactly(true, true)
        page.turn(page.ui.value.apps.orEmpty().first { it.app.userId == 0 }, isOn = false)

        val seen = mutableListOf<List<Boolean>>()
        phone.during = { command -> if ("appops get" in command) seen += starts() }
        page.refresh()
        assertThat(seen.distinct()).containsExactly(listOf(false, true))
    }

    private companion object {
        const val ROOT = 0
        const val SHELL = 2000
        const val CLONE = 10
    }
}
