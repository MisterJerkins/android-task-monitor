package app.taskmonitor.core.metrics

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

/** In degrees Celsius, null where the phone has no such sensor or does not tell. */
@Parcelize
data class Temperatures(val cpu: Float? = null, val gpu: Float? = null) : Parcelable {

    /** One process may see sensors that another one does not. */
    fun orElse(other: Temperatures) = Temperatures(cpu ?: other.cpu, gpu ?: other.gpu)
}

internal class ThermalReader(private val files: KernelFiles, dumps: ServiceDumps) {

    private enum class Place { Cpu, Gpu }

    /** Sensors change slowly. */
    private val temperatures = Rarely(ROUNDS) {
        (dumps.ask("thermalservice")?.let(::parseThermalService) ?: Temperatures()).orElse(readZones())
    }

    fun read(): Temperatures = temperatures.read() ?: Temperatures()

    /** Every maker names the zones in its own way, so only those count whose name says where they are. */
    private val zones: Map<Place, List<String>> by lazy {
        files.list(ZONES).filter { it.startsWith("thermal_zone") }
            .mapNotNull { zone -> files.readText("$ZONES/$zone/type")?.let(::placeOf)?.let { it to "$ZONES/$zone/temp" } }
            .groupBy({ it.first }, { it.second })
    }

    private fun placeOf(name: String): Place? = name.lowercase().let { zone ->
        when {
            "gpu" in zone || "g3d" in zone -> Place.Gpu
            "cpu" in zone || name in setOf("BIG", "MID", "LITTLE") -> Place.Cpu
            else -> null
        }
    }

    private fun readZones() = Temperatures(hottest(Place.Cpu), hottest(Place.Gpu))

    private fun hottest(place: Place): Float? =
        zones[place]?.mapNotNull { files.readLong(it)?.let(::toCelsius) }?.maxOrNull()

    private companion object {
        const val ZONES = "/sys/class/thermal"
        const val ROUNDS = 2
    }
}

/** Zones give degrees or thousandths of them. Sensors that do not work show zero or something impossible. */
internal fun toCelsius(raw: Long): Float? {
    val degrees = if (raw in -200..200) raw.toFloat() else raw / 1000f
    return degrees.takeIf { it.isPossible }
}

/**
 * The part "Current temperatures from HAL" of `dumpsys thermalservice`. The part above it holds old events, the parts below it are limits.
 * Lines look like `Temperature{mValue=34.2, mType=3, mName=skin, mStatus=0}`.
 */
internal fun parseThermalService(dump: String): Temperatures {
    val lines = dump.lineSequence().dropWhile { !it.startsWith("Current temperatures from HAL") }.drop(1).takeWhile { "Temperature{" in it }
    val byType = lines.mapNotNull(temperatureLine::find)
        .mapNotNull { match -> match.groupValues[1].toFloatOrNull()?.takeIf { it.isPossible }?.let { match.groupValues[2].toInt() to it } }
        .groupBy({ it.first }, { it.second })
    fun hottest(type: Int) = byType[type]?.max()
    return Temperatures(cpu = hottest(0), gpu = hottest(1))
}

private val temperatureLine = Regex("""mValue=(-?[\d.]+), mType=(-?\d+)""")

private val Float.isPossible: Boolean get() = this != 0f && this in -40f..125f
