package app.taskmonitor.core.monitor

import android.os.SystemClock
import android.system.Os
import android.system.OsConstants
import app.base.common.ApplicationScope
import app.base.common.DefaultDispatcher
import app.taskmonitor.core.metrics.TICKS_PER_SECOND
import app.taskmonitor.core.monitor.apps.AppCatalog
import app.taskmonitor.core.monitor.device.DeviceRates
import app.taskmonitor.core.monitor.device.DeviceReading
import app.taskmonitor.core.monitor.process.ProcessRates
import app.taskmonitor.core.monitor.process.ProcessTable
import app.taskmonitor.core.privileged.PrivilegedAccess
import app.taskmonitor.core.settings.SettingsRepository
import app.taskmonitor.core.settings.UpdateSpeed
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

val UpdateSpeed.step: Duration get() = seconds.seconds

/** How far the charts go back. Slow updates need a longer line, or it would consist of a few corners. */
val UpdateSpeed.window: Duration get() = if (this == UpdateSpeed.Low) 3.minutes else 1.minutes

/**
 * Watches the phone while somebody looks at the numbers. Without a visible screen nothing runs, so in the background the app costs
 * nothing. The last minutes stay in the memory and the lines of the charts go on from there.
 */
@Singleton
class Monitor @Inject constructor(
    private val source: MetricsSource,
    private val catalog: AppCatalog,
    access: PrivilegedAccess,
    settings: SettingsRepository,
    @param:DefaultDispatcher private val worker: CoroutineDispatcher,
    @ApplicationScope scope: CoroutineScope,
) {
    /** Holds the numbers still, so that they can be read and compared. */
    val isPaused = MutableStateFlow(false)

    private val requests = MutableStateFlow(0)

    val speed: StateFlow<UpdateSpeed> =
        settings.settings.map { it.monitor.speed }.stateIn(scope, SharingStarted.Eagerly, UpdateSpeed.Normal)

    private val processRates = ProcessRates(Os.sysconf(OsConstants._SC_NPROCESSORS_CONF).toInt(), TICKS_PER_SECOND, catalog::ownerOf)
    private val deviceRates = DeviceRates()

    /** New rights open more, so everything is read again at once. */
    private val rights = access.states.map { states -> states.mapValues { (_, state) -> state::class } }.distinctUntilChanged()

    /** Tables as far back as the charts go, the newest one at the end. */
    val processes: StateFlow<List<ProcessTable>> = watch(UpdateSpeed::window) {
        val look = source.readProcesses()
        catalog.renew()
        processRates.next(look.snapshot, look.reach, look.openPackages, SystemClock.elapsedRealtime())
    }.stateIn(scope, LINGER, emptyList())

    val device: StateFlow<List<DeviceReading>> = watch({ DEVICE_MEMORY }) {
        deviceRates.next(source.readDevice())
    }.stateIn(scope, LINGER, emptyList())

    /** Something has just been done to a process. Even held numbers have to show what has come of it. */
    fun lookAgain() = requests.update { it + 1 }

    private fun <T : Look> watch(memoryAt: (UpdateSpeed) -> Duration, look: suspend () -> T): Flow<List<T>> =
        combine(speed, isPaused, rights, requests) { speed, isPaused, rights, request ->
            WatchOrder(speed.step.takeUnless { isPaused }, memoryAt(speed), request, rights)
        }.watched(look).flowOn(worker)

    private companion object {
        /** A turned screen or a step to the next page does not stop the watching. */
        val LINGER = SharingStarted.WhileSubscribed(2000)
        val DEVICE_MEMORY = 5.minutes
    }
}
