package app.taskmonitor.feature.processes.list

import androidx.compose.runtime.Immutable
import androidx.navigation3.runtime.NavKey
import app.taskmonitor.core.monitor.control.programName
import app.taskmonitor.core.monitor.process.GroupKey
import app.taskmonitor.core.monitor.process.ProcessCategory
import app.taskmonitor.core.monitor.process.ProcessGroup
import app.taskmonitor.core.monitor.process.ProcessTable
import app.taskmonitor.core.monitor.process.RunningProcess
import app.taskmonitor.core.monitor.process.toGroups
import app.taskmonitor.core.navigation.ProcessKey
import app.taskmonitor.core.settings.ProcessSort
import app.taskmonitor.core.settings.ProcessSortKey
import app.taskmonitor.core.ui.page

/** Lines of the list from top to bottom. [key] stays the same while the numbers change, so a line can move to its new place. */
@Immutable
internal sealed interface ProcessRow {

    val key: Any

    /** Where a touch leads, null when there is nothing more to see. */
    val page: NavKey? get() = null

    data class Title(val category: ProcessCategory, val count: Int) : ProcessRow {
        override val key get() = category
    }

    /** @property isUnfolded null when there is nothing to unfold: one process or a search that shows them anyway */
    data class Group(val group: ProcessGroup, val isUnfolded: Boolean?) : ProcessRow {
        override val key get() = group.key
        override val page get() = group.key.page
    }

    /** @property isInside stands below the app it belongs to */
    data class Single(val process: RunningProcess, val isInside: Boolean) : ProcessRow {
        override val key get() = process.id
        override val page get() = ProcessKey(process.id.pid, process.id.startTicks)
    }
}

/**
 * What the user wants to see.
 * @property query a part of a name, of a package or the number of a process
 */
@Immutable
internal data class ListOptions(
    val sort: ProcessSort = ProcessSort(),
    val isGrouped: Boolean = true,
    val query: String = "",
    val unfolded: Set<GroupKey> = emptySet(),
)

internal fun ProcessTable.toRows(view: ListOptions): List<ProcessRow> {
    val query = view.query.trim()
    val found = if (query.isEmpty()) toGroups() else toGroups().mapNotNull { it.narrowedTo(query) }
    if (!view.isGrouped) {
        return found.flatMap(ProcessGroup::processes).sortedWith(view.sort.ofProcesses()).map { ProcessRow.Single(it, isInside = false) }
    }
    val byCategory = found.sortedWith(view.sort.ofGroups()).groupBy(ProcessGroup::category)
    return ProcessCategory.entries.flatMap { category ->
        val members = byCategory[category] ?: return@flatMap emptyList()
        listOf(ProcessRow.Title(category, members.size)) + members.flatMap { it.toRows(view) }
    }
}

private fun ProcessGroup.toRows(view: ListOptions): List<ProcessRow> {
    val isUnfolded = (key in view.unfolded).takeIf { processes.size > 1 }
    val inside = if (isUnfolded != true) emptyList() else processes.sortedWith(view.sort.ofProcesses()).map {
        ProcessRow.Single(it, isInside = true)
    }
    return listOf(ProcessRow.Group(this, isUnfolded)) + inside
}

/** An app found by its own name keeps all of its processes. */
private fun ProcessGroup.narrowedTo(query: String): ProcessGroup? {
    if (isFoundBy(query)) return this
    return processes.filter { it.isFoundBy(query) }.ifEmpty { null }?.let { copy(processes = it) }
}

private fun ProcessGroup.isFoundBy(query: String): Boolean =
    main.possibleApps.any { it.label.contains(query, ignoreCase = true) || it.packageName.contains(query, ignoreCase = true) }

/** Every program of Android lies in `/system`, so the folder counts only for those who type one. */
private fun RunningProcess.isFoundBy(query: String): Boolean {
    val name = if ('/' in query) sample.name else sample.programName
    return name.contains(query, ignoreCase = true) || id.pid.toString() == query
}

/** Equal values keep the order of the names, or idle processes would change places all the time. */
private fun ProcessSort.ofProcesses(): Comparator<RunningProcess> =
    order({ it.load?.toDouble() }, { it.memory.toDouble() }, { it.diskSpeed?.toDouble() }, { it.app?.label ?: it.sample.programName })

private fun ProcessSort.ofGroups(): Comparator<ProcessGroup> =
    order({ it.load?.toDouble() }, { it.memory.toDouble() }, { it.diskSpeed?.toDouble() }, { it.app?.label ?: it.main.sample.programName })

private fun <T> ProcessSort.order(
    load: (T) -> Double?,
    memory: (T) -> Double?,
    disk: (T) -> Double?,
    name: (T) -> String,
): Comparator<T> {
    val byName = compareBy(String.CASE_INSENSITIVE_ORDER, name)
    val value = when (by) {
        ProcessSortKey.Name -> return if (descending) byName.reversed() else byName
        ProcessSortKey.Cpu -> load
        ProcessSortKey.Memory -> memory
        ProcessSortKey.Disk -> disk
    }
    val byValue = compareBy<T> { value(it) ?: 0.0 }
    return (if (descending) byValue.reversed() else byValue).then(byName)
}
