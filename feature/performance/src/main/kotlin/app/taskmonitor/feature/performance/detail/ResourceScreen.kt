package app.taskmonitor.feature.performance.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import app.base.designsystem.chart.FactGrid
import app.base.designsystem.component.AppScaffold
import app.base.designsystem.component.MessageAction
import app.base.designsystem.component.MessageCard
import app.base.designsystem.component.MessageKind
import app.base.designsystem.layout.clearOfSides
import app.taskmonitor.core.monitor.device.speedShare
import app.taskmonitor.core.monitor.process.Reach
import app.taskmonitor.core.navigation.AccessKey
import app.taskmonitor.core.navigation.LocalNavigator
import app.taskmonitor.core.ui.rememberAmounts
import app.taskmonitor.feature.performance.PerformanceUi
import app.taskmonitor.feature.performance.PerformanceViewModel
import app.taskmonitor.feature.performance.R
import app.taskmonitor.feature.performance.Resource

@Composable
internal fun ResourceScreen(resource: Resource, viewModel: PerformanceViewModel = hiltViewModel()) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val navigator = LocalNavigator.current
    var moment by remember(resource) { mutableStateOf<Long?>(null) }
    val top = if (resource.hasTop) topProcesses(resource, moment) else TopUi()
    ResourcePage(
        resource = resource,
        ui = ui,
        top = top,
        moment = moment,
        onMoment = { moment = it },
        onOpen = navigator::open,
        onConnect = { navigator.open(AccessKey) },
        onBack = navigator::back,
    )
}

/** Processes are watched only where they are shown: they cost more than all the charts together. */
@Composable
private fun topProcesses(resource: Resource, moment: Long?, viewModel: TopProcessesViewModel = hiltViewModel()): TopUi {
    LaunchedEffect(resource, moment) { viewModel.ask(resource, moment) }
    return viewModel.ui.collectAsStateWithLifecycle().value
}

private val Resource.hasTop: Boolean get() = this == Resource.Cpu || this == Resource.Memory || this == Resource.Disk

/** The whole page without view models, so that tests can draw any state. */
@Composable
internal fun ResourcePage(
    resource: Resource,
    ui: PerformanceUi,
    top: TopUi,
    moment: Long?,
    onMoment: (Long?) -> Unit,
    onOpen: (NavKey) -> Unit,
    onConnect: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val amounts = rememberAmounts()
    val subtitle = when (resource) {
        Resource.Cpu -> ui.facts?.processor
        Resource.Gpu -> ui.facts?.graphics?.name
        else -> null
    }
    AppScaffold(stringResource(resource.title), onBack, modifier, subtitle) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().clearOfSides().verticalScroll(rememberScrollState()).padding(padding)
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val tellsWho = top.groups.isNotEmpty() && top.reach != Reach.OwnOnly
            ResourceChart(resource, ui, moment, onMoment.takeIf { resource.hasTop }, tellsWho)
            hiddenPart(resource, ui)?.let { ClosedCard(it, ui.latest?.reach, onConnect) }
            when (resource) {
                Resource.Cpu -> ui.latest?.let { CoreGrid(it.cpu.cores, amounts) }
                Resource.Memory -> ui.latest?.memory?.let { MemoryBar(it, amounts) }
                else -> Unit
            }
            FactGrid(factsOf(resource, ui, amounts))
            if (tellsWho) TopProcesses(resource, top.groups, amounts, onOpen)
        }
    }
}

/** Says which number is missing, null when everything is there or still on its way. */
private fun hiddenPart(resource: Resource, ui: PerformanceUi): Int? {
    val latest = ui.latest?.takeIf { it.isCompared } ?: return null
    return when (resource) {
        Resource.Cpu -> R.string.performance_cpu_closed.takeIf { latest.cpu.load == null }
        Resource.Disk -> R.string.performance_disk_closed.takeIf { latest.disk == null }
        Resource.Gpu -> when {
            latest.gpu?.load != null -> null
            latest.gpu?.speedShare != null -> R.string.performance_gpu_speed_only
            else -> R.string.performance_gpu_closed
        }
        else -> null
    }
}

/** With root there is nothing left to connect: this phone simply does not have the number. */
@Composable
private fun ClosedCard(text: Int, reach: Reach?, onConnect: () -> Unit) = MessageCard(
    kind = MessageKind.Info,
    title = stringResource(R.string.performance_closed),
    text = stringResource(text),
    action = if (reach == Reach.Root) null else MessageAction(stringResource(R.string.performance_connect), onConnect),
)
