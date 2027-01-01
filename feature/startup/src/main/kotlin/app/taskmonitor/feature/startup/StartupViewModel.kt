package app.taskmonitor.feature.startup

import android.content.Intent
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.base.common.ApplicationScope
import app.base.designsystem.system.settingsOf
import app.taskmonitor.core.monitor.apps.ownUserId
import app.taskmonitor.core.monitor.control.Outcome
import app.taskmonitor.core.monitor.process.Reach
import app.taskmonitor.core.privileged.PrivilegedDoor
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * @property apps null until they are read
 * @property canRestore something was turned off in this app
 */
@Immutable
internal data class StartupUi(
    val apps: List<StartupApp>? = null,
    val reach: Reach = Reach.OwnOnly,
    val showsSystem: Boolean = false,
    val canRestore: Boolean = false,
) {
    val shown: List<StartupApp>
        get() = apps.orEmpty().filter { it.app.isPartOfSystem == showsSystem }.sortedBy { it.app.label.lowercase() }
}

/** What a switch means depends on the rights: root turns off the start itself, Shizuku all work without a window. */
internal fun StartupApp.startsWith(reach: Reach): Boolean = isOn && (reach == Reach.Root || isLimited != true)

internal class StartupNews(val name: String, val isOn: Boolean, val outcome: Outcome)

@HiltViewModel
internal class StartupViewModel @Inject constructor(
    private val startup: StartupApps,
    private val changes: StartupChanges,
    private val door: PrivilegedDoor,
    @param:ApplicationScope private val changing: CoroutineScope,
) : ViewModel() {

    private val mutableUi = MutableStateFlow(StartupUi())
    val ui: StateFlow<StartupUi> = mutableUi.asStateFlow()

    private val messages = Channel<StartupNews>(Channel.BUFFERED)
    val news: Flow<StartupNews> = messages.receiveAsFlow()
    private var reading: Job? = null

    fun refresh() {
        reading?.cancel()
        reading = viewModelScope.launch {
            val reach = when (door.connect()?.info?.isRoot) {
                null -> Reach.OwnOnly
                true -> Reach.Root
                false -> Reach.Shell
            }
            val apps = startup.read()
            val canRestore = changes.read().isNotEmpty()
            mutableUi.update {
                it.copy(apps = if (reach == Reach.OwnOnly) apps else it.keptBeside(apps), reach = reach, canRestore = canRestore)
            }
            if (reach == Reach.OwnOnly) return@launch
            val known = startup.withLimits(apps + startup.readOthers())
            mutableUi.update { it.copy(apps = known) }
        }
    }

    /** The slow answers come later. What was known a moment ago stays until then, or the switches would jump. */
    private fun StartupUi.keptBeside(own: List<StartupApp>): List<StartupApp> {
        val before = apps.orEmpty().associateBy(StartupApp::id)
        return own.map { it.copy(isLimited = before[it.id]?.isLimited) } + before.values.filter { it.app.userId != ownUserId() }
    }

    fun showSystem(isShown: Boolean) = mutableUi.update { it.copy(showsSystem = isShown) }

    /** A change goes to its end even when the page is closed in the meantime. */
    fun turn(app: StartupApp, isOn: Boolean) {
        changing.launch {
            val outcome = changes.alone {
                val now = startup.readOne(app.id) ?: app
                try {
                    // The second one of two quick taps finds everything done.
                    if (now.startsWith(mutableUi.value.reach) == isOn) Outcome.Done else if (isOn) turnOn(now) else turnOff(now)
                } catch (error: IOException) {
                    Outcome.Refused(error.message.orEmpty()) // What cannot be written down is not done.
                }
            }
            startup.readOne(app.id)?.let { now -> mutableUi.update { it.with(now) } }
            messages.send(StartupNews(app.app.label, isOn, outcome))
            refresh()
        }
    }

    private fun StartupUi.with(app: StartupApp) = copy(apps = apps?.map { if (it.id == app.id) app else it })

    /** It is written down first: whatever happens afterwards, there is a way back. */
    private suspend fun turnOff(app: StartupApp): Outcome {
        val before = changes.read()[app.id]
        val isRoot = mutableUi.value.reach == Reach.Root
        val receivers = if (isRoot) app.receivers.filter(StartReceiver::isOn) else emptyList()
        changes.remember(app.id, StartupChange(receivers, isLimited = !isRoot))
        val outcomes = if (isRoot) startup.turnOff(app.id, receivers) else listOf(startup.limit(app.id, isLimited = true))
        // No answer is not a refusal: the change may have been made all the same.
        if (outcomes.all { it is Outcome.Refused }) changes.write(app.id, before)
        return outcomes.firstFailure()
    }

    private suspend fun turnOn(app: StartupApp): Outcome {
        val change = changes.read()[app.id]
        val restored = change?.let { restore(app.id, it) } ?: Outcome.Done
        return when {
            restored != Outcome.Done || !change?.receivers.isNullOrEmpty() -> restored
            mutableUi.value.reach == Reach.Root -> startup.turnOn(app.id, app.receivers).firstFailure()
            else -> startup.limit(app.id, isLimited = false)
        }
    }

    /** What could not be taken back stays in the journal. */
    private suspend fun restore(app: StartupId, change: StartupChange): Outcome {
        val limit = if (change.isLimited) startup.limit(app, isLimited = false) else Outcome.Done
        val receivers = when {
            change.receivers.isEmpty() -> Outcome.Done
            mutableUi.value.reach == Reach.Root -> startup.restore(app, change.receivers).firstFailure()
            else -> Outcome.NoAccess // Only root can take back what root has done.
        }
        val left = StartupChange(if (receivers == Outcome.Done) emptyList() else change.receivers, isLimited = limit != Outcome.Done)
        changes.write(app, left)
        return listOf(limit, receivers).firstFailure()
    }

    /** Goes by the journal: in the list an app may be missing for many reasons. Only a removed one has nothing to take back. */
    fun restoreAll() {
        changing.launch {
            val failures = changes.alone { changes.read().mapNotNull { (app, change) -> restoreOrForget(app, change) } }
            failures.firstOrNull()?.let { messages.send(it) }
            refresh()
        }
    }

    /** Null when nothing is left to do. */
    private suspend fun restoreOrForget(app: StartupId, change: StartupChange): StartupNews? {
        val outcome = restore(app, change)
        if (outcome == Outcome.Done) return null
        if (!startup.isRemoved(app)) return StartupNews(startup.nameOf(app), isOn = true, outcome)
        changes.write(app, null)
        return null
    }

    private fun List<Outcome>.firstFailure(): Outcome = firstOrNull { it != Outcome.Done } ?: Outcome.Done

    fun settingsOf(app: StartupApp): List<Intent> = listOf(settingsOf(app.app.packageName))
}
