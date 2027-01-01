package app.taskmonitor.feature.processes.task

import app.taskmonitor.core.monitor.control.Danger
import app.taskmonitor.core.monitor.process.Reach
import app.taskmonitor.core.navigation.AppKey
import app.taskmonitor.core.navigation.ProcessKey
import app.taskmonitor.feature.processes.ProcessSamples
import app.taskmonitor.feature.processes.ProcessSamples.OWN
import app.taskmonitor.feature.processes.ProcessSamples.process
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class TaskTest {

    private fun app(name: String, reach: Reach = Reach.Root) = checkNotNull(ProcessSamples.table(reach).taskOf(AppKey(name, 0), OWN))

    private fun process(pid: Int, reach: Reach = Reach.Root) =
        checkNotNull(ProcessSamples.table(reach).taskOf(ProcessKey(pid, pid * 10L), OWN))

    private fun Task.actions(canOpen: Boolean = true, mayWork: Boolean? = true) = actionsFor(this, canOpen, mayWork)

    @Test
    fun `root can do everything with an app`() {
        assertThat(app("com.example.browser").actions()).containsExactly(
            TaskAction.Open, TaskAction.StopApp, TaskAction.Pause, TaskAction.Priority, TaskAction.LimitBackground, TaskAction.AppSettings,
        ).inOrder()
    }

    @Test
    fun `Shizuku stops whole apps and offers nothing it cannot do`() {
        assertThat(app("com.example.browser", Reach.Shell).actions()).containsExactly(
            TaskAction.Open, TaskAction.StopApp, TaskAction.LimitBackground, TaskAction.AppSettings,
        ).inOrder()
        assertThat(process(901, Reach.Shell).actions()).containsExactly(
            TaskAction.Open,
            TaskAction.StopApp,
            TaskAction.AppSettings,
        ).inOrder()
        assertThat(process(310, Reach.Shell).actions()).isEmpty()
    }

    @Test
    fun `without rights only the settings of Android are left`() {
        assertThat(app(OWN, Reach.OwnOnly).actions(canOpen = false, mayWork = null)).containsExactly(TaskAction.AppSettings)
    }

    @Test
    fun `one process of an app is ended alone, with its tree when it has one`() {
        assertThat(process(901).actions()).containsExactly(
            TaskAction.Open, TaskAction.EndProcess, TaskAction.Pause, TaskAction.Priority, TaskAction.AppSettings,
        ).inOrder()
        assertThat(process(300).actions()).contains(TaskAction.EndTree)
    }

    @Test
    fun `what the phone needs to live has no buttons`() {
        assertThat(process(1).danger).isEqualTo(Danger.Forbidden)
        assertThat(process(1).actions()).isEmpty()
        assertThat(process(2).actions()).isEmpty()
    }

    @Test
    fun `the screen, the system and this app are never paused`() {
        listOf(process(310), process(489), app("com.example.home"), app(OWN)).forEach {
            assertThat(it.actions()).doesNotContain(TaskAction.Pause)
        }
    }

    @Test
    fun `nobody slows down what the phone cannot live without`() {
        assertThat(process(489).actions()).doesNotContain(TaskAction.Priority)
        assertThat(process(721).actions()).contains(TaskAction.Priority)
    }

    @Test
    fun `a paused app can go on`() {
        val table = ProcessSamples.table(processes = listOf(process(980, "com.example.maps", ProcessSamples.maps, state = PAUSED)))
        val task = checkNotNull(table.taskOf(AppKey("com.example.maps", 0), OWN))
        assertThat(task.actions()).contains(TaskAction.Resume)
        assertThat(stateOf(task)).isEqualTo(TaskState.Paused)
    }

    @Test
    fun `parts of the system are asked about, ordinary apps only on request`() {
        fun asks(task: Task, action: TaskAction, always: Boolean = false) = TaskUi(task, confirmsApps = always).asksBefore(action)
        assertThat(asks(app("com.example.browser"), TaskAction.StopApp)).isFalse()
        assertThat(asks(app("com.example.browser"), TaskAction.StopApp, always = true)).isTrue()
        assertThat(asks(app("com.example.home"), TaskAction.StopApp)).isTrue()
        assertThat(asks(process(489), TaskAction.EndProcess)).isTrue()
        assertThat(asks(app("com.example.services"), TaskAction.Pause)).isTrue()
        assertThat(asks(app("com.example.browser"), TaskAction.Priority, always = true)).isFalse()
    }

    @Test
    fun `a tree is as dangerous as the worst process in it`() {
        val shell = process(5000, "sh", parent = 1, user = 10_300)
        val inside = process(5001, "system_server", parent = 5000, user = 1000)
        val task = checkNotNull(ProcessSamples.table(processes = listOf(shell, inside)).taskOf(ProcessKey(5000, 50_000), OWN))
        assertThat(task.dangerOf(TaskAction.EndProcess)).isEqualTo(Danger.None)
        assertThat(task.dangerOf(TaskAction.EndTree)).isEqualTo(Danger.Restart)

        val vital = process(5002, "/system/bin/vold", parent = 5000, user = 0)
        val holder = checkNotNull(ProcessSamples.table(processes = listOf(shell, vital)).taskOf(ProcessKey(5000, 50_000), OWN))
        assertThat(holder.actions()).contains(TaskAction.EndProcess)
        assertThat(holder.actions()).doesNotContain(TaskAction.EndTree)
    }

    @Test
    fun `states in plain words`() {
        assertThat(stateOf(app("com.example.browser"))).isEqualTo(TaskState.OnScreen)
        assertThat(stateOf(app("com.example.music"))).isEqualTo(TaskState.Noticeable)
        assertThat(stateOf(app("com.example.maps"))).isEqualTo(TaskState.Waiting)
        assertThat(stateOf(process(721))).isEqualTo(TaskState.Working)
        assertThat(stateOf(process(489))).isEqualTo(TaskState.System)
    }

    @Test
    fun `the history follows the app and not its processes`() {
        val key = AppKey("com.example.music", 0)
        val before = ProcessSamples.table().copy(
            timeMillis = 1,
            processes = listOf(process(5, "com.example.music", ProcessSamples.music, megabytes = 2)),
        )
        val without = ProcessSamples.table().copy(timeMillis = 2, processes = emptyList())
        val history = listOf(before, without, ProcessSamples.table()).historyOf(key)
        assertThat(history.map { it.timeMillis }).containsExactly(1L, 100_000L).inOrder()
        assertThat(history.last().load).isEqualTo(0.018f)
    }

    @Test
    fun `no app is stopped for a process that may belong to several`() {
        val shared = process(5, "com.example.common").copy(sharing = listOf(ProcessSamples.music, ProcessSamples.chat))
        listOf(Reach.Root to listOf(TaskAction.EndProcess, TaskAction.Pause, TaskAction.Priority), Reach.Shell to emptyList()).forEach {
                (reach, expected) ->
            val task = checkNotNull(ProcessSamples.table(reach, listOf(shared)).taskOf(ProcessKey(5, 50), OWN))
            assertThat(task.actions()).containsExactlyElementsIn(expected)
            assertThat(stateOf(task)).isEqualTo(TaskState.Waiting)
        }
    }

    @Test
    fun `an app of another person is stopped, but the one of the same name is not opened for it`() {
        val actions = actionsFor(app("com.example.browser"), canOpen = true, mayWorkInBackground = true, isForeign = true)
        assertThat(actions).contains(TaskAction.StopApp)
        assertThat(actions).containsNoneOf(TaskAction.Open, TaskAction.AppSettings)
    }

    @Test
    fun `only who sees all processes says that something does not run`() {
        val chat = AppKey("com.example.chat", 0)
        val others = ProcessSamples.table(processes = ProcessSamples.processes.filter { it.app != ProcessSamples.chat })
        val alone = ProcessSamples.table(Reach.OwnOnly, ProcessSamples.processes.filter { it.app == ProcessSamples.own })
        val unclear = others.copy(processes = others.processes + process(5, "common").copy(sharing = listOf(ProcessSamples.chat)))
        assertThat(others.absenceOf(chat, seen = null)).isEqualTo(Absence.Reason.NotRunning)
        assertThat(others.absenceOf(chat, seen = app("com.example.chat"))).isEqualTo(Absence.Reason.Ended)
        assertThat(alone.absenceOf(chat, seen = app("com.example.chat"))).isEqualTo(Absence.Reason.Hidden)
        assertThat(unclear.absenceOf(chat, seen = null)).isEqualTo(Absence.Reason.Unclear)
        assertThat(unclear.absenceOf(chat, seen = app("com.example.chat"))).isEqualTo(Absence.Reason.Unclear)
        assertThat(alone.copy(reach = Reach.Shell).absenceOf(chat, seen = null)).isEqualTo(Absence.Reason.HiddenFromShizuku)
        assertThat(others.absenceOf(chat, seen = null, hasNames = false)).isEqualTo(Absence.Reason.Nameless)
        assertThat(others.absenceOf(ProcessKey(4000, 1), seen = null)).isEqualTo(Absence.Reason.Ended)
    }

    @Test
    fun `a task that is not there`() {
        assertThat(ProcessSamples.table().taskOf(AppKey("com.example.gone", 0), OWN)).isNull()
        assertThat(ProcessSamples.table().taskOf(ProcessKey(900, 1), OWN)).isNull()
    }
}
