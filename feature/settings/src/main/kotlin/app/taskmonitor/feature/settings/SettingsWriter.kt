package app.taskmonitor.feature.settings

import app.base.common.ApplicationScope
import app.taskmonitor.core.settings.AppSettings
import app.taskmonitor.core.settings.SettingsRepository
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch

/** Stores changes in the scope of the app, because a page may be closed right after a tap. */
internal class SettingsWriter @Inject constructor(
    private val repository: SettingsRepository,
    @param:ApplicationScope private val scope: CoroutineScope,
) {
    /** Starts at once on the calling thread, so quick changes are stored in the order they were made. */
    fun change(change: (AppSettings) -> AppSettings) {
        scope.launch(start = CoroutineStart.UNDISPATCHED) { repository.update(change) }
    }
}
