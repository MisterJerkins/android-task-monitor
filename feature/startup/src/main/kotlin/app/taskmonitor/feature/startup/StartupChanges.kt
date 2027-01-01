package app.taskmonitor.feature.startup

import app.base.common.JsonStores
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable

/** An app of one user. In the journal the apps of user 0 have the plain name of their package. */
internal data class StartupId(val packageName: String, val userId: Int) {

    override fun toString() = if (userId == 0) packageName else "$userId:$packageName"

    companion object {
        fun of(text: String) = StartupId(text.substringAfter(':'), text.substringBefore(':', "0").toInt())
    }
}

/**
 * What was done to one app here.
 * @property receivers the ones that root has turned off, as they were before
 * @property isLimited Shizuku has forbidden all work without a window
 */
internal data class StartupChange(val receivers: List<StartReceiver> = emptyList(), val isLimited: Boolean = false)

/** Remembers what was turned off here. It outlives this app on the phone, so there has to be a way to take it back. */
@Singleton
internal class StartupChanges @Inject constructor(stores: JsonStores) {

    @Serializable
    private data class Changes(val former: Map<String, List<StartReceiver>> = emptyMap(), val limited: Set<String> = emptySet())

    private val store = stores.create("startup-changes", Changes.serializer(), Changes())
    private val oneAtATime = Mutex()

    /** Between a look at the present state and the end of a change nothing else may happen, or one of them would be forgotten. */
    suspend fun <T> alone(change: suspend () -> T): T = oneAtATime.withLock { change() }

    suspend fun read(): Map<StartupId, StartupChange> = with(store.data.first()) {
        (former.keys + limited).associate { StartupId.of(it) to StartupChange(former[it].orEmpty(), isLimited = it in limited) }
    }

    /** The state before the first change is the one to come back to. */
    suspend fun remember(app: StartupId, change: StartupChange) {
        val known = read()[app] ?: StartupChange()
        val receivers = (known.receivers + change.receivers).distinctBy(StartReceiver::name)
        write(app, StartupChange(receivers, known.isLimited || change.isLimited))
    }

    /** @param change null forgets everything about the app */
    suspend fun write(app: StartupId, change: StartupChange?) {
        val name = app.toString()
        val receivers = change?.receivers.orEmpty()
        store.updateData { changes ->
            Changes(
                former = if (receivers.isEmpty()) changes.former - name else changes.former + (name to receivers),
                limited = if (change?.isLimited == true) changes.limited + name else changes.limited - name,
            )
        }
    }
}
