package app.taskmonitor.core.privileged.access

import android.Manifest
import android.app.Application
import android.content.ComponentName
import android.content.pm.PackageInfo
import android.os.Looper
import app.taskmonitor.core.privileged.AccessFailure
import app.taskmonitor.core.privileged.AccessState
import app.taskmonitor.core.privileged.service.RootMonitorService
import app.taskmonitor.core.privileged.testing.FakeRootProcess
import app.taskmonitor.core.privileged.testing.idleUntil
import app.taskmonitor.core.privileged.testing.onMainThread
import app.taskmonitor.core.privileged.testing.skip
import app.taskmonitor.core.privileged.testing.startOnMainThread
import app.taskmonitor.core.testing.FakeService
import com.google.common.truth.Truth.assertThat
import com.topjohnwu.superuser.internal.RootServiceManager
import com.topjohnwu.superuser.internal.Utils
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.After
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** The real libsu talks to a shell and a root process played by the test. */
@RunWith(RobolectricTestRunner::class)
class RootStarterTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val context: Application = RuntimeEnvironment.getApplication()
    private val commands get() = File(folder.root, "commands")

    /** A shell that believes to be root and writes down its commands. */
    private var su = """
        id() { echo 0; }
        while read -r line; do
            echo "${'$'}line" >> commands
            case "${'$'}line" in echo*|if*) eval "${'$'}line" ;; esac
        done
        echo end >> commands
    """.trimIndent()
    private val starter by lazy { starter() }

    @Before
    fun prepare() {
        folder.newFile("su")
        shadowOf(context).grantPermissions(Manifest.permission.BROADCAST_PACKAGE_REMOVED)
    }

    /** libsu keeps its state in static fields. */
    @After
    fun resetLibrary() {
        RootServiceManager::class.java.getDeclaredField("mInstance").apply { isAccessible = true }.set(null, null)
        Utils.context = null
    }

    @Test
    fun `the root process is started once and its service is used`() {
        val start = start()
        awaitLaunches(1)
        val process = FakeRootProcess(FakeService()).also { it.reportTo(context) }
        val service = onMainThread { start.await() }
        assertThat(service.service.describe()).isNotNull()
        assertThat(process.bound).containsExactly(ComponentName(context, RootMonitorService::class.java))
        assertThat(launches().single()).contains("RootServerMain")
    }

    @Test
    fun `stopping ends the service and the shell`() {
        val start = start()
        awaitLaunches(1)
        val process = FakeRootProcess(FakeService()).also { it.reportTo(context) }
        val service = onMainThread { start.await() }
        onMainThread { service.stop() }
        assertThat(process.unbound).containsExactly(ComponentName(context, RootMonitorService::class.java))
        idleUntil { commands.readLines().last() == "end" }
    }

    @Test
    fun `after a process that never answered the next try starts a new one`() {
        val first = start()
        awaitLaunches(1)
        skip(seconds = 31)
        assertRefused(AccessState.Failed(AccessFailure.NotStarted)) { onMainThread { first.await() } }

        val second = start()
        awaitLaunches(2)
        FakeRootProcess(FakeService()).reportTo(context)
        assertThat(onMainThread { second.await() }.service).isNotNull()
    }

    @Test
    fun `a service that comes too late is let go`() {
        val first = start()
        awaitLaunches(1)
        onMainThread { first.cancelAndJoin() }
        val process = FakeRootProcess(FakeService()).also { it.reportTo(context) }
        idleUntil { process.unbound.isNotEmpty() }
    }

    @Test
    fun `a service that connects at the moment of the cancellation is let go`() {
        val callers = StandardTestDispatcher()
        val start = CoroutineScope(callers).async { starter.start(mayAsk = true) }
        idleUntil { callers.scheduler.runCurrent(); launches().size == 1 }
        val process = FakeRootProcess(FakeService())
        // The caller is told only after the cancellation that the service is there.
        repeat(50) { callers.scheduler.runCurrent(); Thread.sleep(1) }
        process.reportTo(context)
        idleUntil { process.bound.isNotEmpty() }
        shadowOf(Looper.getMainLooper()).idle()
        start.cancel()
        idleUntil { callers.scheduler.runCurrent(); start.isCompleted }
        assertThat(start.isCancelled).isTrue()
        assertThat(process.unbound).hasSize(1)
    }

    @Test
    @Config(sdk = [28, 35])
    fun `a process without the service is reported`() {
        val start = start()
        awaitLaunches(1)
        FakeRootProcess(service = null).reportTo(context)
        assertRefused(AccessState.Failed(AccessFailure.Broken)) { onMainThread { start.await() } }
    }

    @Test
    fun `a shell that dies after the greeting is reported`() {
        su = "read -r line; echo \"\${line#echo }\" | sed 's/ .*/ 0/'; exec <&-; exit"
        val refusal = assertThrows(AccessRefused::class.java) { onMainThread { starter.start(mayAsk = true) } }
        assertThat((refusal.state as AccessState.Failed).reason).isEqualTo(AccessFailure.NotStarted)
    }

    @Test
    fun `a refusal names the app that can change it`() {
        su = "echo 'Permission denied' >&2; exit 13"
        assertRefused(AccessState.Denied(manager = null)) { onMainThread { starter.start(mayAsk = true) } }
        install("com.topjohnwu.magisk")
        assertRefused(AccessState.Denied("com.topjohnwu.magisk")) { onMainThread { starter.start(mayAsk = true) } }
    }

    @Test
    fun `KernelSU hides su until it allows the app`() {
        File(folder.root, "su").delete()
        val starter = starter { throw IOException("error=2") }
        assertThat(onMainThread { starter.check(isAllowed = false) }).isEqualTo(AccessState.NotInstalled)
        assertRefused(AccessState.NotInstalled) { onMainThread { starter.start(mayAsk = true) } }
        install("me.weishu.kernelsu")
        assertThat(onMainThread { starter.check(isAllowed = false) }).isEqualTo(AccessState.PermissionNeeded)
        assertRefused(AccessState.Denied("me.weishu.kernelsu")) { onMainThread { starter.start(mayAsk = true) } }
    }

    @Test
    fun `silence instead of an answer ends`() {
        su = "echo waiting >> commands; exec sleep 100"
        val start = start()
        idleUntil { commands.exists() }
        skip(seconds = 61)
        assertRefused(AccessState.Failed(AccessFailure.NoAnswer)) { onMainThread { start.await() } }
    }

    private fun starter(startProcess: (List<String>) -> Process = ::startShell) =
        RootStarter(context, Dispatchers.IO, SuCaller(Dispatchers.IO, listOf(folder.root.path), startProcess))

    private fun startShell(command: List<String>): Process =
        ProcessBuilder(listOf("sh", "-c", su) + command.drop(1)).directory(folder.root).start()

    private fun start(): Deferred<StartedService> = startOnMainThread { starter.start(mayAsk = true) }

    private fun launches() = if (commands.exists()) commands.readLines().filter { "app_process" in it } else emptyList()

    private fun awaitLaunches(count: Int) = idleUntil { launches().size == count }

    private fun assertRefused(state: AccessState, start: () -> Unit) {
        assertThat(assertThrows(AccessRefused::class.java) { start() }.state).isEqualTo(state)
    }

    private fun install(name: String) =
        shadowOf(context.packageManager).installPackage(PackageInfo().apply { packageName = name })
}
