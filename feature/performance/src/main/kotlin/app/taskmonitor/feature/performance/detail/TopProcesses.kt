package app.taskmonitor.feature.performance.detail

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation3.runtime.NavKey
import app.base.common.DefaultDispatcher
import app.base.designsystem.component.GroupRow
import app.base.designsystem.component.SegmentedGroup
import app.base.designsystem.theme.tabular
import app.taskmonitor.core.monitor.Monitor
import app.taskmonitor.core.monitor.at
import app.taskmonitor.core.monitor.process.ProcessGroup
import app.taskmonitor.core.monitor.process.ProcessTable
import app.taskmonitor.core.monitor.process.Reach
import app.taskmonitor.core.monitor.process.toGroups
import app.taskmonitor.core.monitor.step
import app.taskmonitor.core.ui.Amounts
import app.taskmonitor.core.ui.AppPicture
import app.taskmonitor.core.ui.nameOf
import app.taskmonitor.core.ui.page
import app.taskmonitor.core.ui.signOf
import app.taskmonitor.feature.performance.R
import app.taskmonitor.feature.performance.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

/** Who uses a resource most. */
@Immutable
internal data class TopUi(val groups: List<ProcessGroup> = emptyList(), val reach: Reach = Reach.OwnOnly)

/** Answers "who was it?" for the present and for any moment of the chart. */
@HiltViewModel
internal class TopProcessesViewModel @Inject constructor(
    private val monitor: Monitor,
    @DefaultDispatcher worker: CoroutineDispatcher,
) : ViewModel() {

    /** @property chosen the table of the chosen [moment], kept here because the monitor forgets it after a while */
    private data class Question(val resource: Resource = Resource.Cpu, val moment: Long? = null, val chosen: ProcessTable? = null)

    private val question = MutableStateFlow(Question())

    val ui: StateFlow<TopUi> = combine(monitor.processes, question) { tables, question ->
        val table = (if (question.moment == null) tables.lastOrNull() else question.chosen) ?: return@combine TopUi()
        TopUi(table.toGroups().largest(question.resource), table.reach)
    }.flowOn(worker).stateIn(viewModelScope, SharingStarted.WhileSubscribed(2000), TopUi())

    /** @param moment null follows the present. Nobody is named for a moment when nobody has looked */
    fun ask(resource: Resource, moment: Long?) {
        question.value = Question(resource, moment, chosen = moment?.let { monitor.processes.value.at(it, monitor.speed.value.step) })
    }

    private fun List<ProcessGroup>.largest(resource: Resource): List<ProcessGroup> =
        filter { it.amountOf(resource) > 0 }.sortedByDescending { it.amountOf(resource) }.take(SHOWN)

    private companion object {
        const val SHOWN = 5
    }
}

private fun ProcessGroup.amountOf(resource: Resource): Double = when (resource) {
    Resource.Cpu -> load?.toDouble()
    Resource.Memory -> memory.toDouble()
    Resource.Disk -> diskSpeed?.toDouble()
    else -> null
} ?: 0.0

@Composable
internal fun TopProcesses(
    resource: Resource,
    groups: List<ProcessGroup>,
    amounts: Amounts,
    onOpen: (NavKey) -> Unit,
    modifier: Modifier = Modifier,
) =
    SegmentedGroup(modifier, stringResource(R.string.performance_top)) {
        groups.forEach { group ->
            row { shapes ->
                GroupRow(
                    shapes = shapes,
                    onClick = group.key.page?.let { page -> { onOpen(page) } },
                    leading = { AppPicture(group.app, sign = signOf(group.app)) },
                    trailing = {
                        Text(group.wordsOf(resource, amounts), style = MaterialTheme.typography.titleMediumEmphasized.tabular)
                    },
                ) { Text(nameOf(group), maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
        }
    }

private fun ProcessGroup.wordsOf(resource: Resource, amounts: Amounts): String = when (resource) {
    Resource.Cpu -> amounts.finePercent(load ?: 0f)
    Resource.Memory -> amounts.memory(memory)
    else -> amounts.speed(diskSpeed ?: 0)
}
