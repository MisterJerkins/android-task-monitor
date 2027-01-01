package app.taskmonitor.feature.processes.task

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation3.runtime.NavKey
import app.base.common.DefaultDispatcher
import app.base.common.UiText
import app.base.designsystem.system.openScreen
import app.base.designsystem.system.settingsOf
import app.taskmonitor.core.metrics.ProcessId
import app.taskmonitor.core.monitor.Monitor
import app.taskmonitor.core.monitor.apps.AppCatalog
import app.taskmonitor.core.monitor.apps.ownUserId
import app.taskmonitor.core.monitor.control.BackgroundLimits
import app.taskmonitor.core.monitor.control.Outcome
import app.taskmonitor.core.monitor.control.Priority
import app.taskmonitor.core.monitor.control.ProcessControl
import app.taskmonitor.core.monitor.control.RunningService
import app.taskmonitor.core.monitor.process.ProcessTable
import app.taskmonitor.core.monitor.process.RunningProcess
import app.taskmonitor.core.monitor.step
import app.taskmonitor.core.navigation.AppKey
import app.taskmonitor.core.navigation.ProcessKey
import app.taskmonitor.core.settings.AppSettings
import app.taskmonitor.core.settings.SettingsRepository
import app.taskmonitor.core.settings.UpdateSpeed
import app.taskmonitor.feature.processes.R
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@HiltViewModel(assistedFactory = TaskViewModel.Factory::class)
internal class TaskViewModel @AssistedInject constructor(
    @Assisted private val key: NavKey,
    @param:ApplicationContext private val context: Context,
    private val control: ProcessControl,
    private val limits: BackgroundLimits,
    private val catalog: AppCatalog,
    private val monitor: Monitor,
    settings: SettingsRepository,
    @DefaultDispatcher worker: CoroutineDispatcher,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(key: NavKey): TaskViewModel
    }

    private val facts = MutableStateFlow(TaskFacts())
    private val messages = Channel<UiText>(Channel.BUFFERED)

    /** What the user should hear about. */
    val news: Flow<UiText> = messages.receiveAsFlow()

    private var last = TaskUi()
    private var visitedAt = 0L
    private var hasAskedAgain = false

    /** Everything here runs only while somebody looks at the page: one left open behind another app asks for nothing. */
    val ui: StateFlow<TaskUi> = merge(combine(monitor.processes, monitor.speed, facts, settings.settings, ::describe), readingOfFacts())
        .onStart { beginVisit() }.flowOn(worker).stateIn(viewModelScope, SharingStarted.WhileSubscribed(2000), TaskUi())

    private fun beginVisit() {
        visitedAt = SystemClock.elapsedRealtime()
        hasAskedAgain = false
    }

    private fun describe(tables: List<ProcessTable>, speed: UpdateSpeed, facts: TaskFacts, settings: AppSettings): TaskUi {
        val table = tables.lastOrNull() ?: return last
        val task = table.find()
        last = if (task == null) absent(tables) else TaskUi(
            task = task,
            history = tables.historyOf(key),
            parent = if (task.isWholeApp) null else table.parentOf(task.main),
            facts = facts,
            actions = actionsFor(task, canOpen(task), facts.mayWorkInBackground, isForeign = task.app?.userId != ownUserId()),
            speed = speed,
            confirmsApps = settings.processes.confirmsApps,
        )
        return last
    }

    /** The page may be opened from the history or from a past moment of a chart, so the task may have ended long before. */
    private fun absent(tables: List<ProcessTable>): TaskUi {
        val seen = last.task ?: tables.asReversed().firstNotNullOfOrNull { it.find() }
        if (tables.last().timeMillis < visitedAt - monitor.speed.value.step.inWholeMilliseconds) {
            // This table is from before the visit, and with held numbers no newer one would come by itself.
            if (monitor.isPaused.value && !hasAskedAgain) monitor.lookAgain()
            hasAskedAgain = true
            return last
        }
        val name = when {
            seen != null -> UiText(seen.name)
            key is ProcessKey -> UiText(R.string.processes_pid, key.pid)
            else -> with(key as AppKey) { UiText(catalog.find(packageName, userId)?.label ?: packageName) }
        }
        return last.copy(task = seen, absence = Absence(name, tables.last().absenceOf(key, seen, hasNames = !catalog.isClosed)))
    }

    private fun ProcessTable.find(): Task? = taskOf(key, context.packageName)

    /** Asks again when the processes or the rights have changed. The answers go to [facts], nothing comes out here. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun readingOfFacts(): Flow<Nothing> = monitor.processes.mapNotNull { it.lastOrNull() }
        .distinctUntilChangedBy { table -> table.reach to table.membersOf(key).map(RunningProcess::id) }
        .transformLatest { table -> table.find()?.let { readFacts(it) } }

    private suspend fun readFacts(task: Task) {
        val app = task.app
        if (task.isWholeApp && app != null) {
            // Android writes this list anew for every question, so it is asked for once.
            facts.value = TaskFacts(services = control.servicesOf(app), mayWorkInBackground = limits.mayWork(app.packageName, app.userId))
        } else while (true) {
            facts.value = TaskFacts(details = control.detailsOf(task.main.id))
            delay(DETAILS_PAUSE)
            monitor.isPaused.first { !it }
        }
    }

    private fun canOpen(task: Task): Boolean = launchIntent(task) != null && task.app?.packageName != context.packageName

    private fun launchIntent(task: Task): Intent? = task.app?.let { context.packageManager.getLaunchIntentForPackage(it.packageName) }

    fun perform(action: TaskAction) {
        val task = ui.value.task ?: return
        when (action) {
            TaskAction.Open -> if (launchIntent(task)?.let(context::openScreen) != true) {
                messages.trySend(UiText(R.string.processes_not_opened, task.name))
            }
            TaskAction.StopApp -> tell(action, task) { control.stop(checkNotNull(task.app)).confirmed(task) }
            TaskAction.EndProcess -> tell(action, task) { control.end(task.main.id, withChildren = false) }
            TaskAction.EndTree -> tell(action, task) { onEach(task) { control.end(it, withChildren = true) } }
            TaskAction.Pause -> tell(action, task) { onEach(task, control::pause) }
            TaskAction.Resume -> tell(action, task) { onEach(task, control::resume) }
            TaskAction.LimitBackground, TaskAction.AllowBackground -> tell(action, task) {
                val isAllowed = action == TaskAction.AllowBackground
                val app = checkNotNull(task.app)
                limits.setMayWork(app.packageName, app.userId, isAllowed).also { outcome ->
                    if (outcome == Outcome.Done) facts.update { it.copy(mayWorkInBackground = isAllowed) }
                }
            }
            TaskAction.Priority, TaskAction.AppSettings -> Unit // They only open something, see [TaskScreen].
        }
    }

    fun setPriority(priority: Priority) {
        val task = ui.value.task ?: return
        tell(TaskAction.Priority, task) { onEach(task) { control.setPriority(it, priority) } }
    }

    fun stop(service: RunningService) {
        val task = ui.value.task ?: return
        viewModelScope.launch {
            val outcome = control.stop(service, task.app?.userId ?: 0)
            if (outcome == Outcome.Done) facts.update { it.copy(services = it.services - service) }
            messages.send(wordsFor(action = null, service.name, outcome))
        }
    }

    fun settingsOfApp(): Intent? = ui.value.task?.app?.let { settingsOf(it.packageName) }

    /** Android says "done" even when it protects an app and leaves it alone. */
    private suspend fun Outcome.confirmed(task: Task): Outcome {
        if (this != Outcome.Done) return this
        delay(PROOF_PAUSE)
        return if (task.processes.any { control.isAlive(it.id) }) Outcome.Protected else this
    }

    /** The first failure says enough. */
    private suspend fun onEach(task: Task, act: suspend (ProcessId) -> Outcome): Outcome =
        task.processes.map { act(it.id) }.firstOrNull { it != Outcome.Done } ?: Outcome.Done

    private fun tell(action: TaskAction, task: Task, act: suspend () -> Outcome) {
        viewModelScope.launch {
            // Half of an app paused would be worse than all of it, so leaving the page does not stop the action.
            val outcome = withContext(NonCancellable) { act() }
            monitor.lookAgain()
            messages.send(wordsFor(action, task.name, outcome))
        }
    }

    private companion object {
        val DETAILS_PAUSE = 6.seconds
        val PROOF_PAUSE = 1.seconds
    }
}
