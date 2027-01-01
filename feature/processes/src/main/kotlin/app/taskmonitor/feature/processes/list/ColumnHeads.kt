package app.taskmonitor.feature.processes.list

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.base.designsystem.component.AppIcon
import app.base.designsystem.component.upsideDown
import app.base.designsystem.theme.rowContainer
import app.base.designsystem.theme.tabular
import app.taskmonitor.core.settings.ProcessSort
import app.taskmonitor.core.settings.ProcessSortKey
import app.taskmonitor.core.ui.rememberAmounts
import app.taskmonitor.feature.processes.R
import app.base.designsystem.R as DesignR

/** What the whole phone uses. A touch sorts the list by it, the next one turns the order around. */
@Composable
internal fun ColumnHeads(
    totals: Totals,
    sort: ProcessSort,
    isWide: Boolean,
    onSort: (ProcessSortKey) -> Unit,
    modifier: Modifier = Modifier,
) {
    val amounts = rememberAmounts()
    val unknown = stringResource(R.string.processes_unknown)
    val gap = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)

    @Composable
    fun Head(key: ProcessSortKey, modifier: Modifier) {
        val (label, value) = when (key) {
            ProcessSortKey.Name -> R.string.processes_name to null
            ProcessSortKey.Cpu -> R.string.processes_cpu to (totals.load?.let(amounts::percent) ?: unknown)
            ProcessSortKey.Memory -> R.string.processes_memory to (totals.usedMemory?.let(amounts::memory) ?: unknown)
            ProcessSortKey.Disk -> R.string.processes_disk to (totals.diskSpeed?.let(amounts::speed) ?: unknown)
        }
        ColumnHead(stringResource(label), value, sort.takeIf { it.by == key }, modifier) { onSort(key) }
    }

    // With a large font four words do not fit beside each other.
    val perRow = if (!isWide && LocalDensity.current.fontScale > LARGE_FONT) 2 else ProcessSortKey.entries.size
    Column(modifier, gap) {
        ProcessSortKey.entries.chunked(perRow).forEach { keys ->
            Row(Modifier.height(IntrinsicSize.Min), gap) {
                keys.forEach { key ->
                    val isName = key == ProcessSortKey.Name
                    val share = if (isName && perRow > 2) NAME_SHARE else 1f
                    Head(key, if (isWide && !isName) Modifier.width(columnWidth) else Modifier.weight(share))
                }
            }
        }
    }
}

/** @param sort null while the list is sorted by something else */
@Composable
private fun ColumnHead(label: String, value: String?, sort: ProcessSort?, modifier: Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val interactions = remember { MutableInteractionSource() }
    val isPressed by interactions.collectIsPressedAsState()
    val container by animateColorAsState(
        if (sort != null) scheme.primary else scheme.rowContainer,
        motion.defaultEffectsSpec(),
        label = "head",
    )
    val corner by animateDpAsState(if (sort != null || isPressed) 24.dp else 12.dp, motion.fastSpatialSpec(), label = "corner")
    val order = sort?.let { stringResource(if (it.descending) R.string.processes_descending else R.string.processes_ascending) }
    val description = listOfNotNull(label, value).joinToString(" ")
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxHeight().semantics {
            contentDescription = description
            selected = sort != null
            if (order != null) stateDescription = order
        },
        shape = RoundedCornerShape(corner.coerceAtLeast(0.dp)),
        color = container,
        contentColor = if (sort != null) scheme.onPrimary else scheme.onSurface,
        interactionSource = interactions,
    ) {
        Column(
            modifier = Modifier.heightIn(min = 56.dp).padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            if (value != null) {
                Text(
                    text = value,
                    autoSize = TextAutoSize.StepBased(
                        minFontSize = 10.sp,
                        maxFontSize = MaterialTheme.typography.titleMediumEmphasized.fontSize,
                    ),
                    style = MaterialTheme.typography.titleMediumEmphasized.tabular,
                    maxLines = 1,
                )
            } else {
                AppIcon(DesignR.drawable.ic_sort_by_alpha, contentDescription = null, Modifier.size(24.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    label,
                    Modifier.weight(1f, fill = false),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (sort != null) OrderArrow(DesignR.drawable.ic_arrow_downward, sort.descending)
            }
        }
    }
}

@Composable
private fun OrderArrow(@DrawableRes icon: Int, isDescending: Boolean) =
    AppIcon(icon, contentDescription = null, Modifier.padding(start = 2.dp).size(14.dp).upsideDown(!isDescending))

private const val LARGE_FONT = 1.3f

/** Its sign needs less room than the numbers. In a wide window it takes what is left. */
private const val NAME_SHARE = 0.7f

/** Wide enough for `102.4 MB/s`. */
internal val columnWidth: Dp
    @Composable get() = 104.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
