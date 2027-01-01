package app.taskmonitor.feature.processes.list

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import app.base.designsystem.theme.rowContainer

/** How much a value stands out. The steps are fixed, so a quiet phone looks quiet and does not glow because of small things. */
internal enum class Heat {
    None, Low, Medium, High, Extreme;

    companion object {
        fun ofLoad(share: Float?) = of(share?.toDouble(), 0.01, 0.05, 0.15, 0.4)

        /** @param total memory of the phone */
        fun ofMemory(bytes: Long?, total: Long) = of(if (total > 0) bytes?.toDouble()?.div(total) else null, 0.01, 0.025, 0.06, 0.15)

        fun ofDisk(bytesPerSecond: Long?) = of(bytesPerSecond?.toDouble(), 100e3, 1e6, 10e6, 50e6)

        private fun of(value: Double?, vararg steps: Double): Heat = entries[if (value == null) 0 else steps.count { value >= it }]
    }
}

internal fun ColorScheme.containerOf(heat: Heat): Color = when (heat) {
    Heat.None -> Color.Transparent
    Heat.Low -> lerp(rowContainer, primaryContainer, 0.3f)
    Heat.Medium -> lerp(rowContainer, primaryContainer, 0.7f)
    Heat.High -> primaryContainer
    Heat.Extreme -> primary
}

internal fun ColorScheme.contentOf(heat: Heat): Color = when (heat) {
    Heat.None -> onSurfaceVariant
    Heat.Low, Heat.Medium -> onSurface
    Heat.High -> onPrimaryContainer
    Heat.Extreme -> onPrimary
}
