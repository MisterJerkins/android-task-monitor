package app.taskmonitor.feature.processes.list

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import app.base.designsystem.component.EmptyState
import app.base.designsystem.component.LocalIsPane
import app.base.designsystem.layout.LocalWindowLayout
import app.taskmonitor.core.navigation.AppKey
import app.taskmonitor.core.navigation.ProcessKey
import app.taskmonitor.feature.processes.R
import app.taskmonitor.feature.processes.task.TaskScreen
import app.base.designsystem.R as DesignR

/**
 * The page of a task beside the list in a large window.
 * @param opened the pages that were opened one from another, none before the first choice
 * @param onLeave opens something that takes the whole window
 */
@Composable
internal fun TaskPane(opened: MutableList<NavKey>, onLeave: (NavKey) -> Unit, modifier: Modifier = Modifier) {
    if (opened.isEmpty()) {
        EmptyState(
            DesignR.drawable.ic_widgets,
            stringResource(R.string.processes_choose),
            modifier,
            stringResource(R.string.processes_choose_details),
        )
        return
    }
    val open: (NavKey) -> Unit = { key -> if (key is ProcessKey || key is AppKey) opened += key else onLeave(key) }
    val back: () -> Unit = { opened.removeAt(opened.lastIndex) }
    val motion = MaterialTheme.motionScheme
    val change = fadeIn(motion.defaultEffectsSpec()) togetherWith fadeOut(motion.fastEffectsSpec())
    CompositionLocalProvider(
        LocalIsPane provides (opened.size == 1),
        // The parts of the page look at the width they have, and here it is not the one of the window.
        LocalWindowLayout provides LocalWindowLayout.current.copy(width = PANE_WIDTH),
    ) {
        NavDisplay(
            backStack = opened,
            modifier = modifier,
            onBack = back,
            entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator(), rememberViewModelStoreNavEntryDecorator()),
            transitionSpec = { change },
            popTransitionSpec = { change },
            entryProvider = entryProvider {
                entry<AppKey> { TaskScreen(it, open, back) }
                entry<ProcessKey> { TaskScreen(it, open, back) }
            },
        )
    }
}

internal val PANE_WIDTH = 440.dp
