package app.taskmonitor.core.settings

import app.base.common.JsonStores
import app.base.settings.ThemeSettings
import app.base.settings.ThemeSource
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach

@Singleton
class SettingsRepository @Inject constructor(stores: JsonStores) : ThemeSource {

    private val store = stores.create("settings", AppSettings.serializer(), AppSettings())

    /** Null until the file is read. A window that is created again starts from it, without an empty frame. */
    @Volatile
    var latest: AppSettings? = null
        private set

    val settings: Flow<AppSettings> = store.data.onEach { latest = it }

    override val themes: Flow<ThemeSettings> = settings.map { it.theme }
    override val latestTheme: ThemeSettings? get() = latest?.theme

    suspend fun update(change: (AppSettings) -> AppSettings) {
        store.updateData(change)
    }
}
