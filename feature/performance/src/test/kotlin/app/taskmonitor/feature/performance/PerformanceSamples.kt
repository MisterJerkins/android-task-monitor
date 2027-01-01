package app.taskmonitor.feature.performance

import app.taskmonitor.core.metrics.MemorySample
import app.taskmonitor.core.metrics.ProcessId
import app.taskmonitor.core.metrics.ProcessSample
import app.taskmonitor.core.metrics.Temperatures
import app.taskmonitor.core.monitor.apps.AppInfo
import app.taskmonitor.core.monitor.device.BatteryHealth
import app.taskmonitor.core.monitor.device.BatteryReading
import app.taskmonitor.core.monitor.device.BatteryState
import app.taskmonitor.core.monitor.device.CoreReading
import app.taskmonitor.core.monitor.device.CpuReading
import app.taskmonitor.core.monitor.device.DeviceReading
import app.taskmonitor.core.monitor.device.DiskReading
import app.taskmonitor.core.monitor.device.GpuReading
import app.taskmonitor.core.monitor.device.NetworkReading
import app.taskmonitor.core.monitor.device.Throttling
import app.taskmonitor.core.monitor.process.GroupKey
import app.taskmonitor.core.monitor.process.ProcessCategory
import app.taskmonitor.core.monitor.process.ProcessGroup
import app.taskmonitor.core.monitor.process.Reach
import app.taskmonitor.core.monitor.process.RunningProcess
import app.taskmonitor.feature.performance.detail.TopUi
import app.taskmonitor.feature.performance.facts.GraphicsFacts
import app.taskmonitor.feature.performance.facts.PhoneFacts
import kotlin.math.sin

/** A minute of a believable phone with eight cores. */
internal object PerformanceSamples {

    private const val MB = 1L shl 20

    private fun wave(step: Int, speed: Float, middle: Float, height: Float) = middle + height * sin(step / speed)

    private fun reading(step: Int) = DeviceReading(
        timeMillis = step * 2000L,
        reach = Reach.Root,
        cpu = CpuReading(
            load = wave(step, 3f, 0.42f, 0.2f),
            cores = List(8) { core ->
                val limit = if (core < 4) 1_804_800L else if (core < 7) 2_419_200L else 2_841_600L
                CoreReading(core, wave(step + core * 5, 3f, 0.45f, 0.4f), limit * (4 + core % 4) / 8, limit)
            },
        ),
        memory = MemorySample(7_600 * MB, 420 * MB, (2_400 + step * 6) * MB, 2_300 * MB, 4_096 * MB, 2_700 * MB, compressed = 520 * MB),
        disk = DiskReading((wave(step, 2f, 1.6f, 1.5f) * 1e6).toLong(), (wave(step, 5f, 0.6f, 0.5f) * 1e6).toLong(), activeShare = 0.12f),
        gpu = GpuReading(wave(step, 4f, 0.3f, 0.25f), isRoughLoad = false, frequency = 490_000, maxFrequency = 680_000, memory = 340 * MB),
        temperatures = Temperatures(cpu = 47.2f, gpu = 43f),
        network = NetworkReading((wave(step, 2.5f, 700f, 600f) * 1000).toLong(), 42_000),
        battery = BatteryReading(0.68f, BatteryState.Discharging, BatteryHealth.Good, 31.5f, 3.92f, wave(step, 3f, 0.6f, 0.3f), 214, null),
        throttling = Throttling.Light,
    )

    val whole = PerformanceUi(
        readings = List(31, ::reading),
        facts = PhoneFacts(
            processor = "Qualcomm SM8550", architecture = "arm64-v8a", storageTotal = 256_000_000_000, storageFree = 91_300_000_000,
            graphics = GraphicsFacts("Adreno (TM) 740", "OpenGL ES 3.2 V@0676.42"),
        ),
    )

    /** What an app sees by itself. */
    val closed = whole.copy(
        readings = whole.readings.map { reading ->
            val cores = reading.cpu.cores.map { it.copy(load = null) }
            val cpu = CpuReading(load = null, cores)
            reading.copy(reach = Reach.OwnOnly, cpu = cpu, disk = null, gpu = null, temperatures = Temperatures())
        },
    )

    val top = TopUi(
        reach = Reach.Root,
        groups = listOf("Browser" to 0.21f, "Music" to 0.064f, "System services" to 0.018f).mapIndexed { index, (name, load) ->
            val sample = ProcessSample(ProcessId(900 + index, 1), 1, 10_100, name, 'S', 0, 9, 0, (412L shr index) * MB, null, null, 0)
            val app = AppInfo("com.example.$index", name, 0, isPartOfSystem = false, isEssential = false, updatedAt = 0)
            ProcessGroup(
                GroupKey.App(app.packageName, 0),
                app,
                ProcessCategory.Apps,
                listOf(RunningProcess(sample, app, load, 2_400_000L shr index * 4)),
            )
        },
    )
}
