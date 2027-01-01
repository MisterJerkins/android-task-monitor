package app.taskmonitor.feature.processes.list

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.base.designsystem.component.GroupRow
import app.base.designsystem.component.IconAction
import app.base.designsystem.component.groupRowColors
import app.base.designsystem.component.upsideDown
import app.base.designsystem.theme.rowContainer
import app.base.designsystem.theme.tabular
import app.taskmonitor.core.monitor.control.programName
import app.taskmonitor.core.monitor.process.ProcessGroup
import app.taskmonitor.core.monitor.process.RunningProcess
import app.taskmonitor.core.settings.ProcessSortKey
import app.taskmonitor.core.ui.Amounts
import app.taskmonitor.core.ui.AppPicture
import app.taskmonitor.core.ui.nameOf
import app.taskmonitor.core.ui.otherUserOf
import app.taskmonitor.core.ui.purposeOf
import app.taskmonitor.core.ui.signOf
import app.taskmonitor.feature.processes.R
import app.base.designsystem.R as DesignR

/** What an app or a process uses now. The kernel has memory too, but it belongs to none of its threads. */
internal class Usage(val load: Float?, val memory: Long?, val diskSpeed: Long?)

internal val ProcessGroup.usage get() = Usage(load, memory.takeUnless { main.sample.isKernel }, diskSpeed)
internal val RunningProcess.usage get() = Usage(load, memory.takeUnless { sample.isKernel }, diskSpeed)

/**
 * Everything the lines have in common.
 * @property columns numbers that have room beside each other
 */
internal class LineStyle(val isWide: Boolean, val totalMemory: Long, val amounts: Amounts, val columns: List<ProcessSortKey>)

@Composable
internal fun GroupLine(
    row: ProcessRow.Group,
    shapes: ListItemShapes,
    style: LineStyle,
    isOpened: Boolean,
    onOpen: () -> Unit,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val group = row.group
    Line(
        name = nameOf(group),
        detail = detailOf(group),
        usage = group.usage,
        shapes = shapes,
        style = style,
        isOpened = isOpened,
        picture = { AppPicture(group.app, sign = signOf(group.app)) },
        onOpen = onOpen,
        modifier = modifier,
    ) { if (row.isUnfolded != null) UnfoldButton(nameOf(group), row.isUnfolded, onToggle) }
}

@Composable
internal fun SingleLine(
    row: ProcessRow.Single,
    shapes: ListItemShapes,
    style: LineStyle,
    isOpened: Boolean,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val process = row.process
    Line(
        name = if (row.isInside) process.ownName else process.sample.programName,
        detail = Detail(process.id.pid.toString()),
        usage = process.usage,
        shapes = shapes,
        style = style,
        isOpened = isOpened,
        picture = {
            if (row.isInside) Box(Modifier.size(40.dp)) else AppPicture(process.app, sign = signOf(process.app))
        },
        onOpen = onOpen,
        modifier = modifier,
    )
}

/** A phone shows the numbers below the name, a wide window beside it, under the heads of their columns. */
@Composable
private fun Line(
    name: String,
    detail: Detail?,
    usage: Usage,
    shapes: ListItemShapes,
    style: LineStyle,
    isOpened: Boolean,
    picture: @Composable () -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    button: @Composable () -> Unit = {},
) = GroupRow(
    shapes = shapes,
    onClick = onOpen,
    modifier = if (isOpened) modifier.semantics { selected = true } else modifier,
    leading = picture,
    trailing = {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // The place stays without a button too, so the numbers of all lines stand one below another.
            Box(Modifier.width(BUTTON_WIDTH), Alignment.Center) { button() }
            if (style.isWide) UsageCells(usage, style) { Modifier.width(columnWidth).padding(horizontal = 4.dp) }
        }
    },
    supporting = if (style.isWide) null else (
        {
            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp),
                Arrangement.spacedBy(4.dp),
            ) { UsageCells(usage, style) { Modifier.weight(1f) } }
        }
        ),
    colors = with(MaterialTheme.colorScheme) { groupRowColors(container = if (isOpened) secondaryContainer else rowContainer) },
    contentPadding = PaddingValues(start = 12.dp, end = 0.dp, top = 8.dp, bottom = 8.dp),
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        // The one with a weight is measured last and takes what the other one leaves.
        val leftover = Modifier.weight(1f, fill = false)
        val canCutDetail = detail?.isWords == true
        Text(name, if (canCutDetail) Modifier else leftover, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
        if (detail != null) Text(
            text = detail.text,
            modifier = if (canCutDetail) leftover else Modifier,
            style = MaterialTheme.typography.labelMedium.tabular,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Stands beside the name.
 * @property isWords may be cut, a number may not
 */
private class Detail(val text: String, val isWords: Boolean = false)

/** How many processes the app has and whose they are, what a program of Android is for, or the apps that may have started it. */
@Composable
private fun detailOf(group: ProcessGroup): Detail? {
    val purpose = if (group.app == null) purposeOf(group.main.sample.programName) else null
    val words = purpose?.let { stringResource(it) } ?: group.main.sharing.joinToString { it.label }.ifEmpty { null }
    val user = otherUserOf(group.main.possibleApps.firstOrNull())
    return listOfNotNull(words, user, group.count).ifEmpty { null }?.let { Detail(it.joinToString(" · "), isWords = words != null) }
}

private val ProcessGroup.count: String? get() = processes.size.takeIf { it > 1 }?.toString()

@Composable
private fun UsageCells(usage: Usage, style: LineStyle, widthOf: @Composable () -> Modifier) {
    val amounts = style.amounts
    val unknown = stringResource(R.string.processes_unknown)
    style.columns.forEach { column ->
        when (column) {
            ProcessSortKey.Cpu ->
                Cell(R.string.processes_cpu, usage.load?.let(amounts::finePercent) ?: unknown, Heat.ofLoad(usage.load), widthOf())
            ProcessSortKey.Memory ->
                Cell(
                    R.string.processes_memory,
                    usage.memory?.let(amounts::memory) ?: unknown,
                    Heat.ofMemory(usage.memory, style.totalMemory),
                    widthOf(),
                )
            ProcessSortKey.Disk ->
                Cell(R.string.processes_disk, usage.diskSpeed?.let(amounts::speed) ?: unknown, Heat.ofDisk(usage.diskSpeed), widthOf())
            ProcessSortKey.Name -> Unit
        }
    }
}

@Composable
private fun Cell(label: Int, value: String, heat: Heat, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val description = "${stringResource(label)} $value"
    Text(
        text = value,
        modifier = modifier.clip(cellShape).background(scheme.containerOf(heat)).padding(horizontal = 6.dp, vertical = 3.dp)
            .clearAndSetSemantics { contentDescription = description },
        style = MaterialTheme.typography.labelLarge.tabular,
        color = scheme.contentOf(heat),
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun UnfoldButton(name: String, isUnfolded: Boolean, onToggle: () -> Unit) {
    val label = stringResource(if (isUnfolded) R.string.processes_fold else R.string.processes_unfold, name)
    IconAction(DesignR.drawable.ic_expand_more, label, onToggle, Modifier.upsideDown(isUnfolded))
}

/** `com.example.app:sync` → `:sync`: the app stands right above. */
private val RunningProcess.ownName: String get() = app?.let { sample.name.removePrefix(it.packageName) }?.ifEmpty { null } ?: sample.name

private val cellShape = RoundedCornerShape(8.dp)
private val BUTTON_WIDTH = 48.dp
