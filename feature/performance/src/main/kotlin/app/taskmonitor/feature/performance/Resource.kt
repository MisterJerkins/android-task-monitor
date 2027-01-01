package app.taskmonitor.feature.performance

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import app.base.designsystem.theme.chartColors
import app.base.designsystem.R as DesignR

/** What a phone can run short of, in the order of the screen. */
internal enum class Resource(@param:StringRes val title: Int, @param:DrawableRes val icon: Int) {
    Cpu(R.string.performance_cpu, DesignR.drawable.ic_memory),
    Memory(R.string.performance_memory, DesignR.drawable.ic_memory_alt),
    Disk(R.string.performance_disk, DesignR.drawable.ic_hard_drive),
    Network(R.string.performance_network, DesignR.drawable.ic_swap_vert),
    Gpu(R.string.performance_gpu, DesignR.drawable.ic_videogame_asset),
    Battery(R.string.performance_battery, DesignR.drawable.ic_battery_full),
}

/** Each chart keeps its color on every screen. */
internal val Resource.color: Color
    @Composable get() = MaterialTheme.chartColors.parts[ordinal]
