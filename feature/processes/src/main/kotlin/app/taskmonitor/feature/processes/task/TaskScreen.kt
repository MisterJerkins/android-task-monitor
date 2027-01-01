package app.taskmonitor.feature.processes.task

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalResources
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import app.base.designsystem.system.rememberSettingsOpener
import app.taskmonitor.core.monitor.control.RunningService
import app.taskmonitor.core.navigation.AccessKey
import app.taskmonitor.core.navigation.AppKey
import app.taskmonitor.core.navigation.ProcessKey

/**
 * The page of an app or of one process.
 * @param onOpen shows a relative of the task or the page where access is given
 */
@Composable
internal fun TaskScreen(key: NavKey, onOpen: (NavKey) -> Unit, onBack: () -> Unit) {
    val viewModel = hiltViewModel<TaskViewModel, TaskViewModel.Factory> { it.create(key) }
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val openSettings = rememberSettingsOpener(snackbar)
    var question by remember { mutableStateOf<TaskAction?>(null) }
    var service by remember { mutableStateOf<RunningService?>(null) }
    fun start(action: TaskAction) = when {
        action == TaskAction.AppSettings -> openSettings(listOfNotNull(viewModel.settingsOfApp()))
        action == TaskAction.Priority || ui.asksBefore(action) -> question = action
        else -> viewModel.perform(action)
    }
    fun stop(chosen: RunningService) {
        if (ui.asksBefore(TaskAction.StopApp)) service = chosen else viewModel.stop(chosen)
    }
    TaskContent(
        ui = ui,
        snackbar = snackbar,
        callbacks = TaskCallbacks(
            onAction = ::start,
            onProcess = { onOpen(ProcessKey(it.pid, it.startTicks)) },
            onStopService = ::stop,
            onConnect = { onOpen(AccessKey) },
            onBack = onBack,
        ),
        isWholeApp = key is AppKey,
    )
    ui.task?.let { task ->
        TaskQuestion(
            action = question,
            task = task,
            onConfirm = {
                question?.let(viewModel::perform)
                question = null
            },
            onPriority = {
                viewModel.setPriority(it)
                question = null
            },
            onDismiss = { question = null },
        )
        ServiceQuestion(
            service = service,
            danger = task.danger,
            onConfirm = {
                service?.let(viewModel::stop)
                service = null
            },
            onDismiss = { service = null },
        )
    }
    val resources = LocalResources.current
    LaunchedEffect(viewModel, resources) { viewModel.news.collect { snackbar.showSnackbar(it.resolve(resources)) } }
}
