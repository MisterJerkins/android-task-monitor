package app.taskmonitor.core.monitor.process

import app.taskmonitor.core.monitor.appOf
import app.taskmonitor.core.monitor.running
import app.taskmonitor.core.monitor.sampleOf
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ProcessTableTest {

    private val music = appOf("music")
    private val service = appOf("service", isPartOfSystem = true)
    private val chat = appOf("chat")

    private fun table(vararg processes: RunningProcess, open: Set<String> = emptySet(), disk: Map<Int, Long> = emptyMap()) =
        ProcessTable(0, processes.toList(), Reach.Root, open, disk)

    @Test
    fun `processes of one app stand together and add up`() {
        val group = table(
            running(sampleOf(10, "com.example.music:sync", memory = 10), music, load = 0.1f, diskSpeed = 5),
            running(sampleOf(11, "com.example.music", memory = 20), music, load = 0.2f),
        ).toGroups().single()
        assertThat(group.key).isEqualTo(GroupKey.App("com.example.music", 0))
        assertThat(group.main.id.pid).isEqualTo(11)
        assertThat(group.memory).isEqualTo(30)
        assertThat(group.load).isWithin(0.001f).of(0.3f)
        assertThat(group.diskSpeed).isEqualTo(5)
    }

    @Test
    fun `an unknown sum is not zero`() {
        val group = table(running(sampleOf(10), music, load = null)).toGroups().single()
        assertThat(group.load).isNull()
        assertThat(group.diskSpeed).isNull()
    }

    @Test
    fun `apps have a window, the others work in the background or belong to the system`() {
        val groups = table(
            running(sampleOf(10, user = 10_001), music),
            running(sampleOf(11, user = 10_002), chat),
            running(sampleOf(12, user = 10_003), service),
            running(sampleOf(13, user = 1000, name = "surfaceflinger")),
            open = setOf(music.packageName, service.packageName),
        ).toGroups().associate { (it.app?.label ?: "program") to it.category }
        assertThat(groups).containsExactly(
            "music", ProcessCategory.Apps,
            "chat", ProcessCategory.Background,
            "service", ProcessCategory.System,
            "program", ProcessCategory.System,
        )
    }

    @Test
    fun `an app on the screen is open even when Android does not list its window`() {
        assertThat(table(running(sampleOf(10, oomScore = 0), chat)).toGroups().single().category).isEqualTo(ProcessCategory.Apps)
    }

    @Test
    fun `a process of several apps stands alone, but not among the programs of Android`() {
        val process = running(sampleOf(10, "com.example.common")).copy(sharing = listOf(music, chat))
        val group = table(process, running(sampleOf(11), music)).toGroups().first()
        assertThat(group.key).isEqualTo(GroupKey.Program(10, 7))
        assertThat(group.category).isEqualTo(ProcessCategory.Background)
    }

    @Test
    fun `the kernel is one line`() {
        val groups = table(
            running(sampleOf(2, "kthreadd", parent = 0, user = 0)),
            running(sampleOf(9, "kworker", parent = 2, user = 0)),
        ).toGroups()
        assertThat(groups.single().key).isEqualTo(GroupKey.Kernel)
        assertThat(groups.single().processes).hasSize(2)
    }

    @Test
    fun `a tree goes down to the last child`() {
        val table = table(
            running(sampleOf(1, parent = 0)), running(sampleOf(10)), running(sampleOf(11, parent = 10)),
            running(sampleOf(12, parent = 11)), running(sampleOf(13)),
        )
        val tree = table.treeOf(table.processes[1]).map { it.id.pid }
        assertThat(tree).containsExactly(10, 11, 12).inOrder()
        assertThat(table.parentOf(table.processes[2])?.id?.pid).isEqualTo(10)
    }

    @Test
    fun `the disk of an app is told only when nobody shares its number`() {
        val disk = mapOf(10_001 to 500L)
        val alone = table(running(sampleOf(10, user = 10_001), music), disk = disk)
        assertThat(alone.toGroups().single().diskSpeed).isEqualTo(500)
        val shared = table(running(sampleOf(10, user = 10_001), music), running(sampleOf(11, user = 10_001), chat), disk = disk)
        assertThat(shared.toGroups().map { it.diskSpeed }).containsExactly(null, null)
    }

    @Test
    fun `a firmware that hides processes is noticed`() {
        assertThat(table(running(sampleOf(500))).seesOthers).isFalse()
        assertThat(table(running(sampleOf(1, parent = 0))).seesOthers).isTrue()
    }
}
