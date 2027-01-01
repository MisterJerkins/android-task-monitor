package app.taskmonitor.core.privileged.access

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Build
import android.os.IBinder
import android.os.RemoteException
import app.taskmonitor.core.privileged.AccessFailure
import app.taskmonitor.core.privileged.AccessState
import app.taskmonitor.core.privileged.PrivilegedWay
import app.taskmonitor.core.privileged.service.PrivilegedServiceBinder
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuProvider
import rikka.sui.Sui

/** The shell user, or root, through the Shizuku app or the Sui module. */
internal class ShizukuStarter(
    private val context: Context,
    private val io: CoroutineDispatcher,
    private val sdk: Int = Build.VERSION.SDK_INT,
) : ServiceStarter {

    override val way = PrivilegedWay.Shizuku

    override val changes: Flow<Unit> = callbackFlow {
        val onStart = Shizuku.OnBinderReceivedListener { trySend(Unit) }
        val onStop = Shizuku.OnBinderDeadListener { trySend(Unit) }
        Shizuku.addBinderReceivedListenerSticky(onStart)
        Shizuku.addBinderDeadListener(onStop)
        awaitClose {
            Shizuku.removeBinderReceivedListener(onStart)
            Shizuku.removeBinderDeadListener(onStop)
        }
    }

    private val arguments by lazy {
        // A new number replaces a service that is left from before an update of the app.
        val installedAt = context.packageManager.findPackage(context.packageName)?.lastUpdateTime ?: 0
        Shizuku.UserServiceArgs(ComponentName(context, PrivilegedServiceBinder::class.java))
            .tag("monitor")
            .processNameSuffix("shizuku")
            .daemon(false)
            .version((installedAt / 1000).toInt())
    }

    override suspend fun check(isAllowed: Boolean): AccessState = withContext(io) {
        askShizuku {
            when {
                Shizuku.isPreV11() || Shizuku.getVersion() < OLDEST_SERVICE -> AccessState.TooOld(Shizuku.getVersion())
                isIncompatible() -> incompatible()
                isPermitted() -> if (isAllowed) AccessState.Granted() else AccessState.PermissionNeeded
                Shizuku.shouldShowRequestPermissionRationale() -> denied()
                else -> AccessState.PermissionNeeded
            }
        } ?: if (manager() != null || Sui.isSui()) AccessState.NotRunning else AccessState.NotInstalled
    }

    /** An incompatible version is tried as well: a build made by somebody else may have the same number. */
    override suspend fun start(mayAsk: Boolean): StartedService {
        val state = check(isAllowed = true)
        if (state is AccessState.NotInstalled || state is AccessState.NotRunning || state is AccessState.TooOld) {
            throw AccessRefused(state)
        }
        return try {
            askShizuku {
                if (!isPermitted() && !(mayAsk && askPermission())) throw AccessRefused(denied())
                startService()
            } ?: throw AccessRefused(AccessState.NotRunning)
        } catch (_: SecurityException) {
            // The library remembers a permission that was taken away in the meantime.
            throw AccessRefused(denied())
        }
    }

    private suspend fun askPermission(): Boolean {
        val answer = CompletableDeferred<Boolean>()
        val listener = Shizuku.OnRequestPermissionResultListener { _, result ->
            answer.complete(result == PackageManager.PERMISSION_GRANTED)
        }
        Shizuku.addRequestPermissionResultListener(listener)
        try {
            Shizuku.requestPermission(REQUEST_CODE)
            return withTimeoutOrNull(ANSWER_TIMEOUT) { answer.await() } ?: throw failed(AccessFailure.NoAnswer)
        } finally {
            Shizuku.removeRequestPermissionResultListener(listener)
        }
    }

    private suspend fun startService(): StartedService {
        val connection = Connection()
        var isConnected = false
        try {
            withContext(Dispatchers.Main.immediate) { Shizuku.bindUserService(arguments, connection) }
            val binder = withTimeoutOrNull(START_TIMEOUT) { connection.binder.await() }
                ?: throw failed(AccessFailure.NotStarted)
            isConnected = true
            return StartedService.behind(binder) { stop(connection) }
        } finally {
            if (!isConnected) withContext(NonCancellable) { stop(connection) }
        }
    }

    /** First ends the process of the service, then makes the library forget [connection]. */
    private suspend fun stop(connection: Connection) {
        withContext(Dispatchers.Main.immediate) {
            listOf(true, false).forEach { remove ->
                askShizuku { Shizuku.unbindUserService(arguments, connection, remove) }
            }
        }
    }

    private fun isPermitted() = Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED

    private fun manager() = context.packageManager.findPackage(ShizukuProvider.MANAGER_APPLICATION_ID)

    private fun denied() = AccessState.Denied(manager()?.packageName)

    /** The official app up to 13.6.0 can neither give access nor start a service on Android 17. */
    private fun isIncompatible(): Boolean =
        sdk >= Build.VERSION_CODES.CINNAMON_BUN && manager()?.let { it.shortVersion <= LAST_INCOMPATIBLE } == true

    private fun incompatible() = AccessState.Incompatible(manager()?.versionName.orEmpty())

    private fun failed(reason: AccessFailure) =
        AccessRefused(if (isIncompatible()) incompatible() else AccessState.Failed(reason))

    /** Returns null when Shizuku does not run: it reports that with exceptions of several kinds. */
    private inline fun <T> askShizuku(question: () -> T): T? = try {
        if (Shizuku.pingBinder()) question() else null
    } catch (e: CancellationException) {
        throw e
    } catch (e: RuntimeException) {
        if (e is IllegalStateException || e.cause is RemoteException) null else throw e
    }

    private class Connection : ServiceConnection {
        val binder = CompletableDeferred<IBinder>()

        override fun onServiceConnected(name: ComponentName, service: IBinder) {
            binder.complete(service)
        }

        /** [StartedService] notices the end of the process itself. */
        override fun onServiceDisconnected(name: ComponentName) = Unit
    }

    private companion object {
        const val REQUEST_CODE = 1

        /** Older ones do not tell the service who it works for. */
        const val OLDEST_SERVICE = 13

        /** Version code of 13.6.0. */
        const val LAST_INCOMPATIBLE = 1086

        val ANSWER_TIMEOUT = 60.seconds
        val START_TIMEOUT = 35.seconds
    }
}
