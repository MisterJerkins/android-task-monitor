package app.taskmonitor.feature.performance.detail

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.base.designsystem.chart.BarPart
import app.base.designsystem.chart.PartsBar
import app.base.designsystem.theme.chartColors
import app.base.designsystem.theme.rowContainer
import app.taskmonitor.core.metrics.MemorySample
import app.taskmonitor.core.ui.Amounts
import app.taskmonitor.feature.performance.R
import app.taskmonitor.feature.performance.Resource
import app.taskmonitor.feature.performance.color

/** What the memory is filled with. */
@Composable
internal fun MemoryBar(memory: MemorySample, amounts: Amounts, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.chartColors
    val compressed = memory.compressed ?: 0
    val kept = memory.cached.coerceAtMost(memory.total - memory.free - compressed).coerceAtLeast(0)

    @Composable
    fun part(label: Int, bytes: Long, color: Color) = BarPart(stringResource(label), amounts.memory(bytes), bytes.toFloat(), color)
    val parts = listOf(
        part(R.string.performance_memory_programs, memory.total - memory.free - kept - compressed, Resource.Memory.color),
        part(R.string.performance_memory_compressed, compressed, colors.parts[4]),
        part(R.string.performance_memory_cached, kept, colors.hidden),
        part(R.string.performance_memory_free, memory.free, colors.empty),
    )
    Surface(modifier.fillMaxWidth(), RoundedCornerShape(16.dp), MaterialTheme.colorScheme.rowContainer) {
        PartsBar(parts, Modifier.padding(16.dp))
    }
}
