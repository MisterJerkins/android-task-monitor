package app.taskmonitor.feature.performance

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.taskmonitor.core.monitor.Monitor
import app.taskmonitor.core.monitor.device.DeviceReading
import app.taskmonitor.core.settings.UpdateSpeed
import app.taskmonitor.feature.performance.facts.PhoneFacts
import app.taskmonitor.feature.performance.facts.PhoneFactsReader
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

/**
 * @property readings of the last minutes, the newest one at the end
 * @property facts null until they are read
 */
@Immutable
internal data class PerformanceUi(
    val readings: List<DeviceReading> = emptyList(),
    val speed: UpdateSpeed = UpdateSpeed.Normal,
    val isPaused: Boolean = false,
    val facts: PhoneFacts? = null,
) {
    val latest: DeviceReading? get() = readings.lastOrNull()
}

@HiltViewModel
internal class PerformanceViewModel @Inject constructor(private val monitor: Monitor, facts: PhoneFactsReader) : ViewModel() {

    private val facts = flow {
        emit(null)
        emit(facts.read())
    }

    val ui: StateFlow<PerformanceUi> = combine(monitor.device, monitor.speed, monitor.isPaused, this.facts, ::PerformanceUi)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(2000), PerformanceUi())

    fun togglePause() = monitor.isPaused.update { !it }
}
