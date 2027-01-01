package app.taskmonitor.feature.performance.detail

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.base.designsystem.chart.Level
import app.base.designsystem.chart.LevelGrid
import app.taskmonitor.core.monitor.device.CoreReading
import app.taskmonitor.core.ui.Amounts
import app.taskmonitor.feature.performance.R
import app.taskmonitor.feature.performance.Resource
import app.taskmonitor.feature.performance.color

/** Every core with its load, or with its speed where Android keeps the load to itself. */
@Composable
internal fun CoreGrid(cores: List<CoreReading>, amounts: Amounts, modifier: Modifier = Modifier) {
    // A single silent core sleeps. When all of them are silent, it is the phone that does not tell.
    val silent = if (cores.any { it.load != null || it.frequency != null }) R.string.performance_core_off else R.string.performance_unknown
    val levels = cores.map { core ->
        val speed = core.frequency?.let(amounts::frequency)
        val speedShare = core.frequency?.let { now -> core.maxFrequency?.let { now.toFloat() / it } }
        Level(
            label = stringResource(R.string.performance_core, core.index + 1),
            value = core.load?.let(amounts::percent) ?: speed ?: stringResource(silent),
            share = core.load ?: speedShare ?: 0f,
            note = speed.takeIf { core.load != null },
        )
    }
    LevelGrid(levels, Resource.Cpu.color, modifier)
}
