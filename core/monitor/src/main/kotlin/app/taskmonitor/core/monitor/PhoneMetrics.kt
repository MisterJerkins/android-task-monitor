package app.taskmonitor.core.monitor

import android.os.SystemClock
import app.base.common.IoDispatcher
import app.taskmonitor.core.metrics.DeviceReader
import app.taskmonitor.core.metrics.ProcessReader
import app.taskmonitor.core.monitor.device.BatteryReader
import app.taskmonitor.core.monitor.device.DeviceLook
import app.taskmonitor.core.monitor.device.HeatReader
import app.taskmonitor.core.monitor.device.NetworkReader
import app.taskmonitor.core.monitor.process.Reach
import app.taskmonitor.core.privileged.PrivilegedConnection
import app.taskmonitor.core.privileged.PrivilegedDoor
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/** Reads through root or Shizuku when the user has allowed it, and what Android leaves to every app otherwise. */
internal class PhoneMetrics @Inject constructor(
    private val door: PrivilegedDoor,
    private val network: NetworkReader,
    private val battery: BatteryReader,
    private val heat: HeatReader,
    @param:IoDispatcher private val io: CoroutineDispatcher,
) : MetricsSource {

    private val ownProcesses by lazy { ProcessReader() }
    private val ownDevice by lazy { DeviceReader() }

    override suspend fun readProcesses(): ProcessLook = door.ask(io) { connection ->
        ProcessLook(connection.service.readProcesses(), connection.reach, connection.service.readOpenPackages().toSet())
    } ?: withContext(io) { ProcessLook(ownProcesses.read(), Reach.OwnOnly) }

    override suspend fun readDevice(): DeviceLook {
        val time = SystemClock.elapsedRealtime()
        val privileged = door.ask(io) { it.service.readDevice() to it.reach }
        return withContext(io) {
            val (sample, reach) = privileged ?: (ownDevice.read() to Reach.OwnOnly)
            // On some phones the app itself may read sensors that are closed for Shizuku.
            val temperatures = if (privileged == null) sample.temperatures else sample.temperatures.orElse(ownDevice.readTemperatures())
            DeviceLook(time, sample.copy(temperatures = temperatures), reach, network.read(), battery.read(), heat.read())
        }
    }

    private val PrivilegedConnection.reach: Reach get() = if (info.isRoot) Reach.Root else Reach.Shell
}

@Module
@InstallIn(SingletonComponent::class)
internal interface MetricsModule {

    @Binds
    fun source(metrics: PhoneMetrics): MetricsSource
}
