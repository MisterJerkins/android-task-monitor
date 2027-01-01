package app.taskmonitor.core.monitor.control

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class RunningServiceTest {

    private fun servicesIn(dump: String, userId: Int = 0) = parseServices(dump, "com.example", userId)

    @Test
    fun `services of Android 13`() {
        val dump = """
            |ACTIVITY MANAGER SERVICES (dumpsys activity services)
            |  User 0 active services:
            |  * ServiceRecord{d8d48a2 u0 com.example/com.example.sync.SyncService}
            |    intent={cmp=com.example/.sync.SyncService}
            |    processName=com.example:sync
            |    app=ProcessRecord{2425592 978:com.example:sync/u0a99}
            |    createTime=-7m11s651ms startingBgTimeout=--
            |
            |  * ServiceRecord{ae8e4cc u0 com.example/.Player}
            |    processName=com.example
            |    app=ProcessRecord{2425592 1200:com.example/u0a99}
            |    isForeground=true foregroundId=7 foregroundNoti=Notification(channel=x)
            |
            |  * ServiceRecord{ae8e4cd u0 com.example/.Stopped}
            |    processName=com.example
            |    app=null
            |
            |  Connection bindings to services:
            |  * ConnectionRecord{1 u0 CR com.example/.Player:@2}
        """.trimMargin()
        assertThat(servicesIn(dump)).containsExactly(
            RunningService("com.example/com.example.sync.SyncService", isInFront = false),
            RunningService("com.example/.Player", isInFront = true),
        ).inOrder()
    }

    @Test
    fun `services of an app with a longer name belong to somebody else`() {
        val dump = listOf("com.example", "com.example.plugin", "org.com.example").joinToString("") { name ->
            "\n  * ServiceRecord{1a2b3c u0 $name/.Sync}\n    app=ProcessRecord{1 5:$name/u0a1}\n"
        }
        assertThat(servicesIn(dump).map { it.component }).containsExactly("com.example/.Sync")
    }

    @Test
    fun `since Android 15 the caller stands behind the name, and a service may have several instances`() {
        val head = "\n  * ServiceRecord{1a2b3c u0 com.example/.Sync${'$'}Inner:two c:com.caller}\n"
        val dump = "$head    app=ProcessRecord{1 5:com.example/u0a1}\n"
        val service = servicesIn(dump).single()
        assertThat(service.component).isEqualTo("com.example/.Sync${'$'}Inner")
        assertThat(service.name).isEqualTo("Sync${'$'}Inner")
    }

    @Test
    fun `a clone has services of its own`() {
        val dump = listOf(0, 999).joinToString("") { user ->
            "\n  * ServiceRecord{1a2b3c u$user com.example/.Sync$user}\n    app=ProcessRecord{1 5:com.example/u${user}a1}\n"
        }
        assertThat(servicesIn(dump).map { it.name }).containsExactly("Sync0")
        assertThat(servicesIn(dump, userId = 999).map { it.name }).containsExactly("Sync999")
    }

    @Test
    fun `the reason of a refusal is the error and not the place in the code`() {
        val output = "\nException occurred while executing 'disable':\n" +
            "java.lang.IllegalArgumentException: Component class a.B does not exist in a\n\tat com.android.server.pm.Settings"
        assertThat(reasonIn(output)).isEqualTo("Component class a.B does not exist in a")
        assertThat(reasonIn("Warning\nError: unknown command")).isEqualTo("Error: unknown command")
        assertThat(reasonIn("")).isEmpty()
    }

    @Test
    fun `no services`() {
        assertThat(servicesIn("ACTIVITY MANAGER SERVICES (dumpsys activity services)\n  (nothing)\n")).isEmpty()
        assertThat(servicesIn("")).isEmpty()
    }

    @Test
    fun `priorities by their nearest name`() {
        assertThat(Priority.of(0)).isEqualTo(Priority.Normal)
        assertThat(Priority.of(-20)).isEqualTo(Priority.High)
        assertThat(Priority.of(12)).isEqualTo(Priority.BelowNormal)
        assertThat(Priority.of(19)).isEqualTo(Priority.Low)
    }
}
