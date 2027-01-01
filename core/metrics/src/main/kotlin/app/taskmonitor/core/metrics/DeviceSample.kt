package app.taskmonitor.core.metrics

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

/**
 * Counters of the whole phone at one moment. Null stands for what this phone does not have or keeps closed.
 * @property takenAt nanoseconds of the clock that stands still while the phone sleeps
 */
@Parcelize
data class DeviceSample(
    val takenAt: Long,
    val cores: List<CoreSample>,
    val memory: MemorySample?,
    val disk: DiskSample?,
    val gpu: GpuSample?,
    val temperatures: Temperatures,
) : Parcelable

/** One instance remembers which files this phone has, so it belongs to one thread. */
class DeviceReader(
    files: KernelFiles = SystemFiles(),
    dumps: ServiceDumps = ServiceDumps.Closed,
    private val now: () -> Long = System::nanoTime,
) {

    private val cpu = CpuReader(files)
    private val memory = MemoryReader(files)
    private val disk = DiskReader(files)
    private val gpu = GpuReader(files, dumps)
    private val thermal = ThermalReader(files, dumps)

    fun readTemperatures(): Temperatures = thermal.read()

    fun read() = DeviceSample(now(), cpu.read(), memory.read(), disk.read(), gpu.read(), thermal.read())
}
