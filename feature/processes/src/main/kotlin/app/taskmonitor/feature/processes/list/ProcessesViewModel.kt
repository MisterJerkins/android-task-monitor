package app.taskmonitor.feature.processes.list

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.base.common.DefaultDispatcher
import app.taskmonitor.core.monitor.Monitor
import app.taskmonitor.core.monitor.apps.AppListPermission
import app.taskmonitor.core.monitor.device.DeviceReading
import app.taskmonitor.core.monitor.device.used
import app.taskmonitor.core.monitor.process.GroupKey
import app.taskmonitor.core.monitor.process.ProcessTable
import app.taskmonitor.core.monitor.process.Reach
import app.taskmonitor.core.settings.ProcessListSettings
import app.taskmonitor.core.settings.ProcessSort
import app.taskmonitor.core.settings.ProcessSortKey
import app.taskmonitor.core.settings.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
internal class ProcessesViewModel @Inject constructor(
    private val monitor: Monitor,
    private val settings: SettingsRepository,
    private val appList: AppListPermission,
    @DefaultDispatcher worker: CoroutineDispatcher,
) : ViewModel() {

    val query = TextFieldState()
    private val unfolded = MutableStateFlow(emptySet<GroupKey>())

    /** The order must not change under a finger, or it would hit another row. */
    private val isTouched = MutableStateFlow(false)
    private val order = HeldOrder()

    private val view = combine(
        settings.settings.map { it.processes }.distinctUntilChanged(),
        unfolded,
        snapshotFlow { query.text.toString() },
    ) { list, unfolded, query -> ListOptions(list.sort, list.isGrouped, query, unfolded) }.distinctUntilChanged()

    val ui: StateFlow<ProcessesUi> = combine(
        monitor.processes.map { it.lastOrNull() },
        monitor.device.map { it.lastOrNull() },
        view,
        monitor.isPaused,
        isTouched,
        ::describe,
    ).flowOn(worker).stateIn(viewModelScope, SharingStarted.WhileSubscribed(2000), ProcessesUi())

    private fun describe(
        table: ProcessTable?,
        device: DeviceReading?,
        view: ListOptions,
        isPaused: Boolean,
        isTouched: Boolean,
    ): ProcessesUi {
        val rows = table?.toRows(view)
        return ProcessesUi(
            rows = rows?.let { order.arrange(it, view, isHeld = isTouched) },
            totals = device.toTotals(),
            view = view,
            reach = table?.reach ?: Reach.OwnOnly,
            seesOthers = table?.seesOthers ?: true,
            isPaused = isPaused,
            hidesNames = appList.isMissing(),
            processCount = table?.processes?.size ?: 0,
            threadCount = table?.processes?.sumOf { it.sample.threads } ?: 0,
        )
    }

    private fun DeviceReading?.toTotals() = Totals(
        load = this?.cpu?.load,
        usedMemory = this?.memory?.used,
        totalMemory = this?.memory?.total ?: 0,
        diskSpeed = this?.disk?.run { readSpeed + writeSpeed },
    )

    fun touch(isTouched: Boolean) {
        this.isTouched.value = isTouched
    }

    /** The same column again turns the order around. Names begin with A, everything else with the largest. */
    fun sortBy(key: ProcessSortKey) = change { list ->
        val isSame = list.sort.by == key
        list.copy(sort = ProcessSort(key, descending = if (isSame) !list.sort.descending else key != ProcessSortKey.Name))
    }

    /** Names may have appeared, also for held numbers. */
    fun lookAgain() = monitor.lookAgain()

    fun togglePause() = monitor.isPaused.update { !it }

    fun toggle(group: GroupKey) = unfolded.update { if (group in it) it - group else it + group }

    private fun change(change: (ProcessListSettings) -> ProcessListSettings) {
        viewModelScope.launch { settings.update { it.copy(processes = change(it.processes)) } }
    }
}
