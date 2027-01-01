package app.taskmonitor.core.privileged.access

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageInfo
import app.taskmonitor.core.privileged.AccessFailure
import app.taskmonitor.core.privileged.AccessState
import app.taskmonitor.core.privileged.service.PrivilegedServiceBinder
import app.taskmonitor.core.privileged.testing.FakeShizuku
import app.taskmonitor.core.privileged.testing.idleUntil
import app.taskmonitor.core.privileged.testing.onMainThread
import app.taskmonitor.core.privileged.testing.skip
import app.taskmonitor.core.privileged.testing.startOnMainThread
import app.taskmonitor.core.testing.FakeService
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import org.junit.After
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import rikka.shizuku.ShizukuApiConstants

/** The real client library of Shizuku talks to a service played by the test. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28, 35])
class ShizukuStarterTest {

    private val context: Context = RuntimeEnvironment.getApplication()
    private val starter = starterOn(sdk = 36)
    private val shizuku = FakeShizuku()

    @Before
    fun install() = installManager(versionCode = 1086)

    @After
    fun stop() = shizuku.die()

    @Test
    fun `an absent and a stopped Shizuku are different`() {
        assertThat(check()).isEqualTo(AccessState.NotRunning)
        shadowOf(context.packageManager).deletePackage(MANAGER)
        assertThat(check()).isEqualTo(AccessState.NotInstalled)
        assertRefused(AccessState.NotInstalled) { start() }
    }

    @Test
    fun `the answer of the user is awaited and the service starts`() {
        shizuku.start(context.packageName)
        assertThat(check()).isEqualTo(AccessState.PermissionNeeded)
        val service = start()
        assertThat(shizuku.questions).hasSize(1)
        assertThat(service.service.describe()).isNotNull()
        assertThat(check(isAllowed = true)).isEqualTo(AccessState.Granted())
        assertThat(check(isAllowed = false)).isEqualTo(AccessState.PermissionNeeded)
    }

    @Test
    fun `the service is started for this app only and does not outlive it`() {
        shizuku.isPermitted = true
        shizuku.start(context.packageName)
        start(mayAsk = false)
        val options = shizuku.startedServices.single()
        @Suppress("DEPRECATION")
        assertThat(options.getParcelable<ComponentName>(ShizukuApiConstants.USER_SERVICE_ARG_COMPONENT))
            .isEqualTo(ComponentName(context, PrivilegedServiceBinder::class.java))
        assertThat(options.getBoolean(ShizukuApiConstants.USER_SERVICE_ARG_DAEMON)).isFalse()
        assertThat(options.getInt(ShizukuApiConstants.USER_SERVICE_ARG_VERSION_CODE)).isEqualTo(1_700_000_000)
    }

    @Test
    fun `stopping removes the service`() {
        shizuku.start(context.packageName)
        val service = start()
        onMainThread { service.stop() }
        assertThat((shizuku.service as FakeService).isDestroyed).isTrue()
    }

    @Test
    fun `nothing is asked without the user`() {
        shizuku.start(context.packageName)
        assertRefused(AccessState.Denied(MANAGER)) { start(mayAsk = false) }
        assertThat(shizuku.questions).isEmpty()
    }

    @Test
    fun `refusals of both kinds are reported`() {
        shizuku.answer = false
        shizuku.start(context.packageName)
        assertRefused(AccessState.Denied(MANAGER)) { start() }
        assertThat(check()).isEqualTo(AccessState.PermissionNeeded)
        shizuku.isRefusedForever = true
        assertThat(check()).isEqualTo(AccessState.Denied(MANAGER))
    }

    @Test
    fun `a permission taken away unnoticed is a refusal`() {
        shizuku.isPermitted = true
        shizuku.start(context.packageName)
        shizuku.isPermitted = false
        assertThat(check(isAllowed = true)).isEqualTo(AccessState.Granted())
        assertRefused(AccessState.Denied(MANAGER)) { start(mayAsk = false) }
    }

    @Test
    fun `an old service is reported`() {
        val old = FakeShizuku(serverVersion = 12)
        old.start(context.packageName)
        assertThat(check()).isEqualTo(AccessState.TooOld(12))
        assertRefused(AccessState.TooOld(12)) { start() }
        old.die()
    }

    @Test
    fun `silence instead of an answer ends`() {
        shizuku.answer = null
        shizuku.start(context.packageName)
        assertRefused(AccessState.Failed(AccessFailure.NoAnswer)) { start(isSilent = true) }
    }

    @Test
    fun `a service that does not start is reported and removed`() {
        shizuku.service = null
        shizuku.start(context.packageName)
        assertRefused(AccessState.Failed(AccessFailure.NotStarted)) { start(isSilent = true) }
        assertThat(shizuku.removedServices).hasSize(1)
    }

    @Test
    fun `the official app cannot work on Android 17`() {
        val starter = starterOn(sdk = 37)
        shizuku.isPermitted = true
        shizuku.start(context.packageName)
        assertThat(onMainThread { starter.check(isAllowed = true) }).isEqualTo(AccessState.Incompatible("13.6.0"))
        shizuku.service = null
        assertRefused(AccessState.Incompatible("13.6.0")) { start(starter = starter, isSilent = true) }
        installManager(versionCode = 1087)
        assertThat(onMainThread { starter.check(isAllowed = true) }).isEqualTo(AccessState.Granted())
    }

    @Test
    fun `a build that works in spite of its number is used`() {
        shizuku.isPermitted = true
        shizuku.start(context.packageName)
        assertThat(start(starter = starterOn(sdk = 37)).service).isNotNull()
    }

    @Test
    fun `a cancelled start leaves nothing behind`() {
        shizuku.service = null
        shizuku.start(context.packageName)
        val start = startOnMainThread { starter.start(mayAsk = true) }
        idleUntil { shizuku.startedServices.isNotEmpty() }
        onMainThread { start.cancelAndJoin() }
        assertThat(start.getCompletionExceptionOrNull()).isInstanceOf(CancellationException::class.java)
        assertThat(shizuku.removedServices).hasSize(1)
    }

    private fun starterOn(sdk: Int) = ShizukuStarter(context, Dispatchers.IO, sdk)

    private fun check(isAllowed: Boolean = false) = onMainThread { starter.check(isAllowed) }

    private fun start(
        mayAsk: Boolean = true,
        starter: ShizukuStarter = this.starter,
        isSilent: Boolean = false,
    ): StartedService {
        val service = startOnMainThread { starter.start(mayAsk) }
        if (isSilent) {
            idleUntil { shizuku.questions.isNotEmpty() || shizuku.startedServices.isNotEmpty() }
            skip(seconds = 61)
        }
        return onMainThread { service.await() }
    }

    private fun assertRefused(state: AccessState, start: () -> Unit) {
        assertThat(assertThrows(AccessRefused::class.java) { start() }.state).isEqualTo(state)
    }

    private fun installManager(versionCode: Long) {
        shadowOf(context.packageManager).installPackage(
            PackageInfo().apply {
                packageName = MANAGER
                versionName = "13.6.0"
                longVersionCode = versionCode
            },
        )
        val own = context.packageManager.getPackageInfo(context.packageName, 0)
        shadowOf(context.packageManager).installPackage(own.apply { lastUpdateTime = 1_700_000_000_123 })
    }

    private companion object {
        const val MANAGER = "moe.shizuku.privileged.api"
    }
}
