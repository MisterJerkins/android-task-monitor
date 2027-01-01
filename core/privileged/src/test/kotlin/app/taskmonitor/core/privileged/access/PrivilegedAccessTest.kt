package app.taskmonitor.core.privileged.access

import android.os.RemoteException
import app.taskmonitor.core.privileged.AccessChoice
import app.taskmonitor.core.privileged.AccessFailure
import app.taskmonitor.core.privileged.AccessState
import app.taskmonitor.core.privileged.IPrivilegedService
import app.taskmonitor.core.privileged.PrivilegedAccess
import app.taskmonitor.core.privileged.PrivilegedWay
import app.taskmonitor.core.privileged.ServiceInfo
import app.taskmonitor.core.testing.FakeService
import com.google.common.truth.Truth.assertThat
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private val Root = PrivilegedWay.Root
private val Shizuku = PrivilegedWay.Shizuku

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@OptIn(ExperimentalCoroutinesApi::class)
class PrivilegedAccessTest {

    private val choice = Choice()
    private val root = FakeStarter(Root)
    private val shizuku = FakeStarter(Shizuku)

    @Test
    fun `nothing is started or asked without the user`() = runTest {
        val access = access()
        assertThat(access.states.value).containsExactly(
            Root, AccessState.PermissionNeeded,
            Shizuku, AccessState.PermissionNeeded,
        )
        assertThat(access.canConnect()).isFalse()
        assertThat(root.starts + shizuku.starts).isEmpty()
    }

    @Test
    fun `a request asks, starts the service and is remembered`() = runTest {
        val access = access()
        assertThat(access.request(Root)).isEqualTo(AccessState.Granted(FakeService.INFO))
        assertThat(access.states.value[Root]).isEqualTo(AccessState.Granted(FakeService.INFO))
        assertThat(root.starts).containsExactly("may ask")
        assertThat(choice.allowed).containsExactly(Root)
        assertThat(access.canConnect()).isTrue()
        assertThat(root.starts).hasSize(1)
    }

    @Test
    fun `after a restart of the app the service starts by itself when it is needed`() = runTest {
        choice.allowed += Root
        val access = access()
        assertThat(access.states.value[Root]).isEqualTo(AccessState.Granted(service = null))
        assertThat(root.starts).isEmpty()
        assertThat(access.canConnect()).isTrue()
        assertThat(root.starts).containsExactly("silently")
    }

    @Test
    fun `a refusal is shown and nothing is tried again`() = runTest {
        root.answer = { throw AccessRefused(AccessState.Denied("com.topjohnwu.magisk")) }
        choice.allowed += Root
        val access = access()
        repeat(3) { assertThat(access.canConnect()).isFalse() }
        assertThat(root.starts).hasSize(1)
        assertThat(choice.allowed).isEmpty()
        access.refresh()
        assertThat(access.states.value[Root]).isEqualTo(AccessState.Denied("com.topjohnwu.magisk"))
    }

    @Test
    fun `the user can try again after a failure`() = runTest {
        val working = root.answer
        root.answer = { throw AccessRefused(AccessState.Failed(AccessFailure.NotStarted)) }
        val access = access()
        assertThat(access.request(Root)).isEqualTo(AccessState.Failed(AccessFailure.NotStarted))
        assertThat(choice.allowed).isEmpty()
        root.answer = working
        assertThat(access.request(Root)).isEqualTo(AccessState.Granted(FakeService.INFO))
    }

    @Test
    fun `a failed silent start is not repeated, but the choice stays`() = runTest {
        root.answer = { throw AccessRefused(AccessState.Failed(AccessFailure.NotStarted)) }
        choice.allowed += Root
        val access = access()
        repeat(3) { access.canConnect() }
        assertThat(root.starts).hasSize(1)
        assertThat(choice.allowed).containsExactly(Root)
    }

    @Test
    fun `the state is Connecting until the user answers`() = runTest {
        val answer = CompletableDeferred<Unit>()
        val working = root.answer
        root.answer = { answer.await(); working() }
        val access = access()
        val request = async { access.request(Root) }
        runCurrent()
        assertThat(access.states.value[Root]).isEqualTo(AccessState.Connecting)
        access.refresh()
        assertThat(access.states.value[Root]).isEqualTo(AccessState.Connecting)
        answer.complete(Unit)
        assertThat(request.await()).isInstanceOf(AccessState.Granted::class.java)
    }

    @Test
    fun `a silent start does not look like a new question`() = runTest {
        val answer = CompletableDeferred<Unit>()
        val working = root.answer
        root.answer = { answer.await(); working() }
        choice.allowed += Root
        val access = access()
        val start = async { access.canConnect() }
        runCurrent()
        assertThat(access.states.value[Root]).isEqualTo(AccessState.Granted(service = null))
        answer.complete(Unit)
        assertThat(start.await()).isTrue()
    }

    @Test
    fun `a cancelled request returns to the state before it`() = runTest {
        root.answer = { awaitCancellation() }
        val access = access()
        val request = launch { access.request(Root) }
        runCurrent()
        request.cancelAndJoin()
        assertThat(access.states.value[Root]).isEqualTo(AccessState.PermissionNeeded)
        assertThat(choice.allowed).isEmpty()
    }

    @Test
    fun `a service that dies is started again when it is needed`() = runTest {
        val access = access()
        access.request(Root)
        delay(1.minutes)
        root.kill()
        runCurrent()
        assertThat(access.states.value[Root]).isEqualTo(AccessState.Granted(service = null))
        assertThat(root.stops).isEqualTo(1)
        assertThat(access.canConnect()).isTrue()
        assertThat(root.starts).containsExactly("may ask", "silently").inOrder()
    }

    @Test
    fun `a service that dies at once is not started in a loop`() = runTest {
        val access = access()
        access.request(Root)
        root.kill()
        runCurrent()
        assertThat(access.states.value[Root]).isEqualTo(AccessState.Failed(AccessFailure.Unstable))
        assertThat(access.canConnect()).isFalse()
        assertThat(root.starts).hasSize(1)
    }

    @Test
    fun `a service that does not answer is stopped`() = runTest {
        root.service = object : FakeService() {
            override fun describe(): ServiceInfo = throw RemoteException("Gone")
        }
        val state = access().request(Root)
        assertThat(state).isEqualTo(AccessState.Failed(AccessFailure.Broken))
        assertThat(root.stops).isEqualTo(1)
    }

    @Test
    fun `release stops the service and forgets the choice`() = runTest {
        val access = access()
        access.request(Root)
        access.release(Root)
        assertThat(root.stops).isEqualTo(1)
        assertThat(choice.allowed).isEmpty()
        assertThat(access.states.value[Root]).isEqualTo(AccessState.PermissionNeeded)
        assertThat(access.canConnect()).isFalse()
    }

    @Test
    fun `Shizuku that was stopped and started again is used again`() = runTest {
        val access = access()
        access.request(Shizuku)
        delay(1.minutes)
        shizuku.outside = AccessState.NotRunning
        shizuku.kill()
        shizuku.changes.emit(Unit)
        runCurrent()
        assertThat(access.states.value[Shizuku]).isEqualTo(AccessState.NotRunning)
        assertThat(access.canConnect()).isFalse()
        shizuku.outside = null
        shizuku.changes.emit(Unit)
        runCurrent()
        assertThat(access.states.value[Shizuku]).isEqualTo(AccessState.Granted(service = null))
        assertThat(access.canConnect()).isTrue()
    }

    @Test
    fun `a change outside gives a failed way another chance`() = runTest {
        val working = shizuku.answer
        shizuku.answer = { throw AccessRefused(AccessState.Failed(AccessFailure.NotStarted)) }
        choice.allowed += Shizuku
        val access = access()
        assertThat(access.canConnect()).isFalse()
        shizuku.answer = working
        shizuku.changes.emit(Unit)
        assertThat(access.canConnect()).isTrue()
    }

    @Test
    fun `root is preferred and Shizuku helps when root fails`() = runTest {
        choice.allowed += listOf(Root, Shizuku)
        val access = access()
        assertThat(access.connect()?.service).isSameInstanceAs(root.service)
        assertThat(access.connect(Shizuku)?.service).isSameInstanceAs(shizuku.service)
        root.answer = { throw AccessRefused(AccessState.Denied(null)) }
        delay(1.minutes)
        root.kill()
        runCurrent()
        assertThat(access.connect()?.service).isSameInstanceAs(shizuku.service)
        assertThat(access.connect(Root)).isNull()
    }

    @Test
    fun `many questions at the same time start the service once`() = runTest {
        choice.allowed += Root
        val access = access()
        val services = List(20) { async { access.connect()?.service } }.map { it.await() }
        assertThat(services.toSet()).containsExactly(root.service)
        assertThat(root.starts).hasSize(1)
    }

    private suspend fun PrivilegedAccess.canConnect() = connect() != null

    private fun TestScope.access(): PrivilegedAccess {
        val io = UnconfinedTestDispatcher(testScheduler)
        return PrivilegedAccess(listOf(root, shizuku), choice, backgroundScope, io).also { runCurrent() }
    }
}

private class Choice : AccessChoice {
    val allowed = mutableSetOf<PrivilegedWay>()
    override suspend fun isAllowed(way: PrivilegedWay) = way in allowed
    override suspend fun setAllowed(way: PrivilegedWay, isAllowed: Boolean) {
        if (isAllowed) allowed += way else allowed -= way
    }
}

private class FakeStarter(override val way: PrivilegedWay) : ServiceStarter {
    override val changes = MutableSharedFlow<Unit>()
    val starts = mutableListOf<String>()
    var stops = 0
    var service: IPrivilegedService = FakeService()

    /** What is wrong on the device, null when nothing is. */
    var outside: AccessState? = null
    var answer: suspend () -> StartedService = { StartedService(service, process) { stops++ } }
    private var process = Job()

    fun kill() {
        process.complete()
        process = Job()
    }

    override suspend fun check(isAllowed: Boolean) =
        outside ?: if (isAllowed) AccessState.Granted() else AccessState.PermissionNeeded

    override suspend fun start(mayAsk: Boolean): StartedService {
        starts += if (mayAsk) "may ask" else "silently"
        return answer()
    }
}
