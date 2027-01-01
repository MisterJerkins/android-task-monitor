package app.taskmonitor.core.monitor.device

import android.net.TrafficStats
import android.os.Build
import java.net.NetworkInterface
import java.net.SocketException
import javax.inject.Inject

/** Every app may see the sum for the whole phone, but not what the others do. */
internal class NetworkReader @Inject constructor() {

    /** Also those that are gone: their bytes stay in the sum. */
    private val copies = HashSet<String>()

    fun read(): NetworkSample? {
        val received = TrafficStats.getTotalRxBytes()
        val sent = TrafficStats.getTotalTxBytes()
        if (received < 0 || sent < 0) return null
        // Older versions of Android do not tell about single networks, so there a VPN counts twice.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return NetworkSample(received, sent)
        copies += networkNames().filter(::isCopy)
        return NetworkSample(
            received = received - copies.sumOf { TrafficStats.getRxBytes(it).coerceAtLeast(0) },
            sent = sent - copies.sumOf { TrafficStats.getTxBytes(it).coerceAtLeast(0) },
        )
    }

    private fun networkNames(): List<String> = try {
        NetworkInterface.getNetworkInterfaces()?.asSequence()?.map { it.name }?.toList().orEmpty()
    } catch (_: SocketException) {
        emptyList()
    }
}

/**
 * What goes through a VPN goes through a real network once more.
 * `v4-` carries the old protocol over the new one, `lo` the phone's talk with itself.
 */
internal fun isCopy(network: String): Boolean = network == "lo" || copyPrefixes.any(network::startsWith)

private val copyPrefixes = listOf("tun", "ppp", "ipsec", "wg", "v4-")
