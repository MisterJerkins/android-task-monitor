package app.taskmonitor.feature.processes.list

import androidx.compose.runtime.Immutable
import app.taskmonitor.core.monitor.process.Reach

/**
 * The whole list as it is drawn. [rows] is null until the first look is over.
 * @property hidesNames the phone waits for a permission
 */
@Immutable
internal data class ProcessesUi(
    val rows: List<ProcessRow>? = null,
    val totals: Totals = Totals(),
    val view: ListOptions = ListOptions(),
    val reach: Reach = Reach.OwnOnly,
    val seesOthers: Boolean = true,
    val isPaused: Boolean = false,
    val hidesNames: Boolean = false,
    val processCount: Int = 0,
    val threadCount: Int = 0,
)

/** The whole phone, over the columns of the list. */
@Immutable
internal data class Totals(
    val load: Float? = null,
    val usedMemory: Long? = null,
    val totalMemory: Long = 0,
    val diskSpeed: Long? = null,
)
