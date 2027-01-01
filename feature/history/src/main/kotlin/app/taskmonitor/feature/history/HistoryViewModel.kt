package app.taskmonitor.feature.history

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.taskmonitor.core.privileged.AccessState
import app.taskmonitor.core.privileged.PrivilegedAccess
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal enum class HistorySort { ScreenTime, Traffic }

/** @property apps null until they are read */
@Immutable
internal data class HistoryUi(
    val isAllowed: Boolean = true,
    val canAllowSilently: Boolean = false,
    val range: HistoryRange = HistoryRange.Today,
    val sort: HistorySort = HistorySort.ScreenTime,
    val since: Long = 0,
    val apps: List<AppHistory>? = null,
) {
    val sorted: List<AppHistory>
        get() = apps.orEmpty().filter { it.amount > 0 }.sortedByDescending { it.amount }

    private val AppHistory.amount: Long get() = if (sort == HistorySort.ScreenTime) screenMillis else traffic ?: 0
}

@HiltViewModel
internal class HistoryViewModel @Inject constructor(private val reader: HistoryReader, private val access: PrivilegedAccess) : ViewModel() {

    private val mutableUi = MutableStateFlow(HistoryUi())
    val ui: StateFlow<HistoryUi> = mutableUi.asStateFlow()
    private var reading: Job? = null

    fun settings() = reader.settings()

    /** The user may come back from the settings, and time goes on anyway. */
    fun refresh() {
        reading?.cancel()
        reading = viewModelScope.launch {
            val hasPrivileges = access.states.first().values.any { it is AccessState.Granted }
            mutableUi.update { it.copy(isAllowed = reader.isAllowed(), canAllowSilently = hasPrivileges) }
            if (!mutableUi.value.isAllowed) return@launch
            val look = reader.read(mutableUi.value.range)
            mutableUi.update { it.copy(since = look.since, apps = look.apps) }
        }
    }

    fun choose(range: HistoryRange) {
        mutableUi.update { it.copy(range = range, apps = null) }
        refresh()
    }

    fun sortBy(sort: HistorySort) = mutableUi.update { it.copy(sort = sort) }

    /** @param onFailure opens the settings: some phones do not let anybody give this right */
    fun allow(onFailure: () -> Unit) {
        viewModelScope.launch { if (reader.allowSilently()) refresh() else onFailure() }
    }
}
