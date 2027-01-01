package app.taskmonitor.feature.processes.list

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import app.base.designsystem.component.GroupTitle
import app.base.designsystem.component.LoadingState
import app.base.designsystem.component.MessageAction
import app.base.designsystem.component.MessageCard
import app.base.designsystem.component.MessageKind
import app.base.designsystem.component.NothingFound
import app.base.designsystem.component.SegmentedList
import app.base.designsystem.layout.LocalWindowLayout
import app.base.designsystem.layout.isReadAloud
import app.base.designsystem.layout.movingIn
import app.taskmonitor.core.monitor.process.ProcessCategory
import app.taskmonitor.core.monitor.process.Reach
import app.taskmonitor.core.settings.ProcessSortKey
import app.taskmonitor.core.ui.rememberAmounts
import app.taskmonitor.feature.processes.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

@Composable
internal fun ProcessList(
    ui: ProcessesUi,
    query: TextFieldState,
    isWide: Boolean,
    opened: NavKey?,
    actions: ProcessesActions,
    padding: PaddingValues,
) {
    val rows = ui.rows ?: return LoadingState(stringResource(R.string.processes_loading))
    if (rows.isEmpty()) return NothingFound(stringResource(R.string.processes_nothing_found), query)
    val list = rememberLazyListState()
    KeepPlace(list, rows)
    val amounts = rememberAmounts()
    val columns = columnsFor(ui.view.sort.by)
    val style = remember(isWide, ui.totals.totalMemory, amounts, columns) { LineStyle(isWide, ui.totals.totalMemory, amounts, columns) }
    SegmentedList(Modifier.fillMaxSize().noticeTouch(list, actions.onTouch), list, padding) {
        if (!ui.seesOthers) item(key = "access", contentType = "access") { AccessCard(ui.reach, actions.onConnect) }
        if (ui.hidesNames) item(key = "names", contentType = "access") { NamesCard(actions.onShowNames) }
        itemsIndexed(rows, key = { _, row -> row.key.toString() }, contentType = { _, row -> row::class }) { index, row ->
            RowOf(row, shapesAt(rows, index), style, isOpened = opened != null && row.page == opened, actions)
        }
    }
}

/** A narrow screen or a large font leaves room for two numbers. One of them is what the list is sorted by. */
@Composable
private fun columnsFor(sort: ProcessSortKey): List<ProcessSortKey> {
    val all = listOf(ProcessSortKey.Cpu, ProcessSortKey.Memory, ProcessSortKey.Disk)
    val hasRoom = LocalWindowLayout.current.width >= THREE_NUMBERS * LocalDensity.current.fontScale
    return if (hasRoom) all else all.filter { it != if (sort == ProcessSortKey.Disk) ProcessSortKey.Cpu else ProcessSortKey.Disk }
}

@Composable
private fun LazyItemScope.RowOf(row: ProcessRow, shapes: ListItemShapes, style: LineStyle, isOpened: Boolean, actions: ProcessesActions) {
    val modifier = Modifier.movingIn(this)
    when (row) {
        is ProcessRow.Title -> GroupTitle(stringResource(row.category.title, row.count), modifier)
        is ProcessRow.Group -> {
            val toggle = { actions.onToggle(row.group.key) }
            GroupLine(row, shapes, style, isOpened, onOpen = { row.page?.let(actions.onOpen) ?: toggle() }, toggle, modifier)
        }
        is ProcessRow.Single -> SingleLine(row, shapes, style, isOpened, onOpen = { actions.onOpen(row.page) }, modifier)
    }
}

/** Rows between two titles make one block with round outer corners. */
@Composable
private fun shapesAt(rows: List<ProcessRow>, index: Int): ListItemShapes {
    val isFirst = rows.getOrNull(index - 1).let { it == null || it is ProcessRow.Title }
    val isLast = rows.getOrNull(index + 1).let { it == null || it is ProcessRow.Title }
    return when {
        isFirst && isLast -> ListItemDefaults.segmentedShapes(0, 1)
        isFirst -> ListItemDefaults.segmentedShapes(0, 3)
        isLast -> ListItemDefaults.segmentedShapes(2, 3)
        else -> ListItemDefaults.segmentedShapes(1, 3)
    }
}

@Composable
private fun AccessCard(reach: Reach, onConnect: () -> Unit) = MessageCard(
    kind = if (reach == Reach.OwnOnly) MessageKind.Info else MessageKind.Warning,
    title = stringResource(R.string.processes_own_only),
    text = stringResource(if (reach == Reach.OwnOnly) R.string.processes_own_only_details else R.string.processes_hidden_from_shizuku),
    action = MessageAction(stringResource(R.string.processes_connect), onConnect),
)

@Composable
private fun NamesCard(onShow: () -> Unit) = MessageCard(
    kind = MessageKind.Info,
    title = stringResource(R.string.processes_names_hidden),
    text = stringResource(R.string.processes_names_hidden_details),
    modifier = Modifier.padding(top = 8.dp),
    action = MessageAction(stringResource(R.string.processes_names_allow), onShow),
)

/** The list follows its first row by itself. Here the rows run past the eye, and the place on the screen stays. */
@Composable
private fun KeepPlace(list: LazyListState, rows: List<ProcessRow>) {
    val last = remember { arrayOf(rows) }
    SideEffect {
        if (last[0] !== rows && !list.isScrollInProgress) {
            list.requestScrollToItem(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset)
        }
        last[0] = rows
    }
}

/** Tells while a finger is on the list or the list still moves. With a screen reader the rows never change places by themselves. */
@Composable
private fun Modifier.noticeTouch(list: LazyListState, onTouch: (Boolean) -> Unit): Modifier {
    var isPressed by remember { mutableStateOf(false) }
    val isRead = isReadAloud()
    LaunchedEffect(list, isRead) {
        snapshotFlow { isRead || isPressed || list.isScrollInProgress }.collectLatest { isTouched ->
            if (!isTouched) delay(CALM_DOWN_MILLIS)
            onTouch(isTouched)
        }
    }
    return pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            isPressed = true
            do { val event = awaitPointerEvent(PointerEventPass.Final) } while (event.changes.any { it.pressed })
            isPressed = false
        }
    }
}

private val ProcessCategory.title: Int
    get() = when (this) {
        ProcessCategory.Apps -> R.string.processes_category_apps
        ProcessCategory.Background -> R.string.processes_category_background
        ProcessCategory.System -> R.string.processes_category_system
    }

private val THREE_NUMBERS = 360.dp
private const val CALM_DOWN_MILLIS = 1200L
