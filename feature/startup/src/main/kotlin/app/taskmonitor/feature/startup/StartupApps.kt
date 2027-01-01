package app.taskmonitor.feature.startup

import android.content.Context
import androidx.compose.runtime.Immutable
import app.base.common.IoDispatcher
import app.taskmonitor.core.monitor.apps.AppCatalog
import app.taskmonitor.core.monitor.apps.AppInfo
import app.taskmonitor.core.monitor.apps.ownUserId
import app.taskmonitor.core.monitor.control.BackgroundLimits
import app.taskmonitor.core.monitor.control.OtherUsers
import app.taskmonitor.core.monitor.control.Outcome
import app.taskmonitor.core.monitor.control.SystemCommands
import app.taskmonitor.core.privileged.BootReceiver
import app.taskmonitor.core.privileged.readBootReceivers
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

/**
 * A class that Android calls after a start.
 * @property isChosen something has turned it on against the wish of its author, so its usual state would not be the same
 */
@Serializable
internal data class StartReceiver(val name: String, val isOn: Boolean = true, val isChosen: Boolean = false)

/**
 * An app that Android wakes up after a start of the phone.
 * @property isLimited the app may do nothing without a window, which stops this start too. Null when it is not known
 */
@Immutable
internal data class StartupApp(val app: AppInfo, val receivers: List<StartReceiver>, val isLimited: Boolean? = null) {
    val id: StartupId get() = StartupId(app.packageName, app.userId)
    val isOn: Boolean get() = receivers.any(StartReceiver::isOn)
}

internal class StartupApps @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val catalog: AppCatalog,
    private val commands: SystemCommands,
    private val limits: BackgroundLimits,
    private val others: OtherUsers,
    @param:IoDispatcher private val io: CoroutineDispatcher,
) {
    suspend fun read(): List<StartupApp> = withContext(io) { toApps(context.packageManager.readBootReceivers(), ownUserId()) }

    /** Apps of other people and profiles. Only root and Shizuku can see them. */
    suspend fun readOthers(): List<StartupApp> = withContext(io) {
        others.ids().flatMap { user -> toApps(others.bootReceiversOf(user), user) }
    }

    /** How the app is right now, null when it is not to be found. */
    suspend fun readOne(app: StartupId): StartupApp? = withContext(io) {
        val receivers = if (app.userId == ownUserId()) context.packageManager.readBootReceivers() else others.bootReceiversOf(app.userId)
        toApps(receivers.filter { it.packageName == app.packageName }, app.userId).firstOrNull()?.let { withLimits(listOf(it)).single() }
    }

    internal fun toApps(receivers: List<BootReceiver>, userId: Int): List<StartupApp> =
        receivers.filter { it.packageName != context.packageName }.groupBy(BootReceiver::packageName).map { (name, own) ->
            val app = catalog.find(name, userId) ?: AppInfo.unknown(name, userId)
            StartupApp(app, own.map { StartReceiver(it.name, it.isOn, it.isChosen) })
        }

    /** One question for each app, so only for the ones the user may care about. */
    suspend fun withLimits(apps: List<StartupApp>): List<StartupApp> =
        apps.map { app ->
            if (app.app.isPartOfSystem) app else app.copy(isLimited = limits.mayWork(app.app.packageName, app.app.userId)?.not())
        }

    /** Only root may turn off a part of another app. What is off already stays as it is. */
    suspend fun turnOff(app: StartupId, receivers: List<StartReceiver>): List<Outcome> = setEach(app, receivers) { "disable" }

    /** For an app that somebody else has turned off. */
    suspend fun turnOn(app: StartupId, receivers: List<StartReceiver>): List<Outcome> = setEach(app, receivers) { "enable" }

    /** Brings back exactly what was there before. A class that an update of the app has dropped needs nothing any more. */
    suspend fun restore(app: StartupId, former: List<StartReceiver>): List<Outcome> =
        setEach(app, former) { if (it.isChosen) "enable" else "default-state" }
            .map { if (it is Outcome.Refused && MISSING_CLASS in it.reason) Outcome.Done else it }

    suspend fun limit(app: StartupId, isLimited: Boolean): Outcome =
        limits.setMayWork(app.packageName, app.userId, isAllowed = !isLimited)

    /**
     * Only the usual answer about a missing app counts: a silent one with the code 1.
     * Anything else may be a closed profile or a phone that hangs.
     */
    suspend fun isRemoved(app: StartupId): Boolean =
        commands.run("pm", "path", "--user", "${app.userId}", app.packageName)?.let { it.exitCode == 1 && it.output.isBlank() } == true

    fun nameOf(app: StartupId): String = catalog.find(app.packageName, app.userId)?.label ?: app.packageName

    private suspend fun setEach(app: StartupId, receivers: List<StartReceiver>, stateOf: (StartReceiver) -> String): List<Outcome> =
        receivers.map { commands.perform("pm", stateOf(it), "--user", "${app.userId}", "${app.packageName}/${it.name}") }

    private companion object {
        /** `Component class com.example.Boot does not exist in com.example`. */
        const val MISSING_CLASS = "does not exist"
    }
}
