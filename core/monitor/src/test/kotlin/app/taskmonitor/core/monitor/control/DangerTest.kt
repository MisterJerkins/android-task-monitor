package app.taskmonitor.core.monitor.control

import app.taskmonitor.core.monitor.appOf
import app.taskmonitor.core.monitor.apps.AppInfo
import app.taskmonitor.core.monitor.running
import app.taskmonitor.core.monitor.sampleOf
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class DangerTest {

    private fun dangerOf(name: String, user: Int, app: AppInfo? = null, pid: Int = 500, parent: Int = 1, oomScore: Int? = 900) =
        running(sampleOf(pid, name, parent, user, oomScore = oomScore), app).danger("com.example.monitor")

    @Test
    fun `what the phone needs to live cannot be ended`() {
        assertThat(dangerOf("/system/bin/init", user = 0, pid = 1, parent = 0)).isEqualTo(Danger.Forbidden)
        assertThat(dangerOf("kworker/0:0", user = 0, parent = 2)).isEqualTo(Danger.Forbidden)
        assertThat(dangerOf("/system/bin/vold", user = 0)).isEqualTo(Danger.Forbidden)
        assertThat(dangerOf("/system/bin/servicemanager", user = 1000)).isEqualTo(Danger.Forbidden)
    }

    @Test
    fun `the ones that start Android anew need a clear word`() {
        listOf("system_server" to 1000, "zygote64" to 0, "/system/bin/surfaceflinger" to 1000).forEach { (name, user) ->
            assertThat(dangerOf(name, user)).isEqualTo(Danger.Restart)
        }
    }

    @Test
    fun `what takes these along is as dangerous`() {
        listOf(
            "/system/bin/netd" to 0,
            "/vendor/bin/hw/android.hardware.graphics.composer@2.4-service" to 1000,
            "/vendor/bin/hw/android.hardware.graphics.allocator@2.0-service" to 1000,
            "/vendor/bin/hw/vendor.qti.hardware.display.composer-service" to 1000,
            "/vendor/bin/hw/android.hardware.composer.hwc3-service.pixel" to 1000,
        ).forEach { (name, user) -> assertThat(dangerOf(name, user)).isEqualTo(Danger.Restart) }
        assertThat(dangerOf("/vendor/bin/hw/android.hardware.graphics.mapper", user = 1000)).isEqualTo(Danger.System)
    }

    @Test
    fun `an app that nobody knows may be anything`() {
        assertThat(dangerOf("com.example.hidden", 10_300, AppInfo.unknown("com.example.hidden", userId = 0))).isEqualTo(Danger.System)
    }

    @Test
    fun `a process of several apps is as dangerous as the worst of them`() {
        val sharing = listOf(appOf("chat"), appOf("contacts", isPartOfSystem = true))
        val shared = running(sampleOf(500, "android.process.acore")).copy(sharing = sharing)
        assertThat(shared.danger("com.example.monitor")).isEqualTo(Danger.System)
    }

    @Test
    fun `an app cannot protect itself with a famous name`() {
        assertThat(dangerOf("system_server", user = 10_200, app = appOf("trick"))).isEqualTo(Danger.None)
        assertThat(dangerOf("vold", user = 10_200, app = appOf("trick"))).isEqualTo(Danger.None)
    }

    @Test
    fun `the home screen, other parts of the system and ordinary apps`() {
        assertThat(dangerOf("com.example.home", 10_050, appOf("home", isPartOfSystem = true, isEssential = true))).isEqualTo(Danger.Shell)
        assertThat(dangerOf("com.example.store", 10_051, appOf("store", isPartOfSystem = true))).isEqualTo(Danger.System)
        assertThat(dangerOf("/vendor/bin/hw/audio", user = 1041)).isEqualTo(Danger.System)
        assertThat(dangerOf("com.example.kept", 10_052, appOf("kept"), oomScore = -700)).isEqualTo(Danger.System)
        assertThat(dangerOf("com.example.chat", 10_053, appOf("chat"))).isEqualTo(Danger.None)
    }

    @Test
    fun `this app may be ended without a warning, its helper too`() {
        val own = appOf("monitor")
        assertThat(dangerOf("com.example.monitor", 10_054, own)).isEqualTo(Danger.None)
        assertThat(dangerOf("com.example.monitor:root:0", user = 0, own)).isEqualTo(Danger.None)
    }

    @Test
    fun `apps of a second user count as apps`() {
        assertThat(dangerOf("com.example.chat", user = 1_010_053, appOf("chat"))).isEqualTo(Danger.None)
        assertThat(dangerOf("com.android.settings", user = 1_001_000, appOf("settings", isPartOfSystem = true))).isEqualTo(Danger.System)
    }
}
