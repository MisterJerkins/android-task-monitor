package app.taskmonitor.feature.settings.access

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.base.designsystem.system.openFirst
import app.base.designsystem.system.settingsOf
import app.taskmonitor.core.privileged.AccessState
import app.taskmonitor.core.privileged.PrivilegedAccess
import app.taskmonitor.core.privileged.PrivilegedWay
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

@HiltViewModel
internal class AccessViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val access: PrivilegedAccess,
) : ViewModel() {

    val states: StateFlow<Map<PrivilegedWay, AccessState>> = access.states

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch { access.refresh() }
    }

    fun turn(way: PrivilegedWay, isOn: Boolean) {
        viewModelScope.launch { if (isOn) access.request(way) else access.release(way) }
    }

    /** Some managers of root have no screen of their own, and then their page in the settings of Android is the nearest place. */
    fun openManager(packageName: String) {
        context.openFirst(listOfNotNull(context.packageManager.getLaunchIntentForPackage(packageName), settingsOf(packageName)))
    }
}
