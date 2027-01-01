package app.taskmonitor.feature.processes.list

import app.taskmonitor.core.monitor.process.GroupKey
import app.taskmonitor.core.monitor.process.ProcessCategory
import app.taskmonitor.core.settings.ProcessSort
import app.taskmonitor.core.settings.ProcessSortKey
import app.taskmonitor.feature.processes.ProcessSamples
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ProcessRowsTest {

    private fun rows(
        by: ProcessSortKey = ProcessSortKey.Cpu,
        descending: Boolean = true,
        isGrouped: Boolean = true,
        query: String = "",
        unfolded: Set<GroupKey> = emptySet(),
    ) = ProcessSamples.table().toRows(ListOptions(ProcessSort(by, descending), isGrouped, query, unfolded))

    private fun List<ProcessRow>.words(): List<String> = map { row ->
        when (row) {
            is ProcessRow.Title -> "${row.category} ${row.count}"
            is ProcessRow.Group -> row.group.app?.label ?: row.group.main.sample.name
            is ProcessRow.Single -> "${if (row.isInside) "- " else ""}${row.process.id.pid}"
        }
    }

    @Test
    fun `three parts, and in each of them the busiest first`() {
        assertThat(rows().words()).containsExactly(
            "Apps 3", "Browser", "Music", "Task Monitor",
            "Background 2", "Chat", "Maps and navigation",
            "System 7", "system_server", "/system/bin/surfaceflinger", "System services",
            "kthreadd", "Home", "/system/bin/init", "zygote64",
        ).inOrder()
    }

    @Test
    fun `an app unfolds into its processes in the same order`() {
        val key = GroupKey.App(ProcessSamples.browser.packageName, 0)
        assertThat(rows(unfolded = setOf(key)).words().take(5)).containsExactly("Apps 3", "Browser", "- 901", "- 900", "- 902").inOrder()
    }

    @Test
    fun `only several processes can be unfolded`() {
        val unfolding = rows().filterIsInstance<ProcessRow.Group>().associate { it.group.app?.label to it.isUnfolded }
        assertThat(unfolding["Browser"]).isFalse()
        assertThat(unfolding["Music"]).isNull()
    }

    @Test
    fun `sorting by memory and by name`() {
        assertThat(rows(ProcessSortKey.Memory).words().take(4)).containsExactly("Apps 3", "Browser", "Music", "Task Monitor").inOrder()
        assertThat(rows(ProcessSortKey.Name, descending = false).words().drop(4).take(3))
            .containsExactly("Background 2", "Chat", "Maps and navigation").inOrder()
        assertThat(rows(ProcessSortKey.Name, descending = true).words().drop(4).take(3))
            .containsExactly("Background 2", "Maps and navigation", "Chat").inOrder()
    }

    @Test
    fun `equal numbers stand by their names, so idle rows do not dance`() {
        val names = rows(ProcessSortKey.Disk).filterIsInstance<ProcessRow.Group>()
            .filter { it.group.category == ProcessCategory.Background }
        assertThat(names.map { it.group.app?.label }).containsExactly("Chat", "Maps and navigation").inOrder()
    }

    @Test
    fun `the search knows names, packages and numbers`() {
        assertThat(rows(query = "naviga").words()).containsExactly("Background 1", "Maps and navigation").inOrder()
        assertThat(rows(query = "COM.EXAMPLE.MUSIC").words()).containsExactly("Apps 1", "Music").inOrder()
        assertThat(rows(query = "489").words()).containsExactly("System 1", "system_server").inOrder()
        assertThat(rows(query = "/system/bin").words()).hasSize(3)
        assertThat(rows(query = "bin")).isEmpty()
        assertThat(rows(query = " ").words()).hasSize(rows().size)
        assertThat(rows(query = "nothing like this")).isEmpty()
    }

    @Test
    fun `a search for one process of an app shows only that one`() {
        val group = rows(query = "sandboxed").filterIsInstance<ProcessRow.Group>().single().group
        assertThat(group.processes.map { it.id.pid }).containsExactly(901)
    }

    @Test
    fun `without groups every process has a line of its own`() {
        val rows = rows(ProcessSortKey.Memory, isGrouped = false)
        assertThat(rows).hasSize(ProcessSamples.processes.size)
        assertThat(rows.words().take(3)).containsExactly("901", "900", "489").inOrder()
    }

    @Test
    fun `keys are unique, or the list would crash`() {
        val all = rows(unfolded = setOf(GroupKey.App(ProcessSamples.browser.packageName, 0))).map { it.key.toString() }
        assertThat(all).containsNoDuplicates()
    }

    @Test
    fun `rows stay in their places under a finger, a new one waits at the end`() {
        val order = HeldOrder()
        val view = ListOptions()
        val (first, second, third) = rows().filterIsInstance<ProcessRow.Group>()
        assertThat(order.arrange(listOf(first, second), view, isHeld = false)).containsExactly(first, second).inOrder()
        assertThat(order.arrange(listOf(third, second, first), view, isHeld = true)).containsExactly(first, second, third).inOrder()
        assertThat(order.arrange(listOf(second, first), view.copy(query = "x"), isHeld = true)).containsExactly(second, first).inOrder()
    }

    @Test
    fun `a new row waits in its own part and below its own app`() {
        val open = setOf(GroupKey.App(ProcessSamples.browser.packageName, 0))
        val view = ListOptions(unfolded = open)
        val early = ProcessSamples.processes.filter { it.id.pid !in setOf(901, 950, 980) }
        val order = HeldOrder()
        order.arrange(ProcessSamples.table(processes = early).toRows(view), view, isHeld = false)
        val held = order.arrange(ProcessSamples.table().toRows(view), view, isHeld = true)

        val lastTitle = held.runningFold(null as ProcessRow.Title?) { title, row -> row as? ProcessRow.Title ?: title }.drop(1)
        held.zip(lastTitle).forEach { (row, title) ->
            if (row is ProcessRow.Group) assertThat(title?.category).isEqualTo(row.group.category)
        }
        val browser = held.indexOfFirst { it.key == open.single() }
        assertThat(held.subList(browser + 1, browser + 4).map { (it as ProcessRow.Single).process.id.pid }).containsExactly(900, 902, 901)
    }

    @Test
    fun `heat has fixed steps`() {
        assertThat(Heat.ofLoad(null)).isEqualTo(Heat.None)
        assertThat(Heat.ofLoad(0.009f)).isEqualTo(Heat.None)
        assertThat(Heat.ofLoad(0.05f)).isEqualTo(Heat.Medium)
        assertThat(Heat.ofLoad(1f)).isEqualTo(Heat.Extreme)
        assertThat(Heat.ofMemory(100, total = 1000)).isEqualTo(Heat.High)
        assertThat(Heat.ofMemory(100, total = 0)).isEqualTo(Heat.None)
        assertThat(Heat.ofDisk(2_000_000)).isEqualTo(Heat.Medium)
    }
}
