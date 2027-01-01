package app.taskmonitor.core.monitor.apps

import android.content.Context
import android.content.pm.PackageManager
import android.content.pm.PermissionInfo
import androidx.core.content.pm.PermissionInfoCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/**
 * Phones of Chinese makers ask the user before an app may see the others. Android itself does not know this permission.
 * Without it processes have neither names nor icons.
 */
class AppListPermission @Inject constructor(@param:ApplicationContext private val context: Context) {

    private val isKnown: Boolean by lazy {
        try {
            PermissionInfoCompat.getProtection(context.packageManager.getPermissionInfo(NAME, 0)) == PermissionInfo.PROTECTION_DANGEROUS
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    fun isMissing(): Boolean = isKnown && context.checkSelfPermission(NAME) != PackageManager.PERMISSION_GRANTED

    companion object {
        const val NAME = "com.android.permission.GET_INSTALLED_APPS"
    }
}
