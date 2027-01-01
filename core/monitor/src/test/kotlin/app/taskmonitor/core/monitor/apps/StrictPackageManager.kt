package app.taskmonitor.core.monitor.apps

import app.taskmonitor.core.metrics.IDS_PER_USER
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowApplicationPackageManager

/** Since Android 12 nobody may ask about the apps of another person. */
@Implements(className = "android.app.ApplicationPackageManager", isInAndroidSdk = false)
class StrictPackageManager : ShadowApplicationPackageManager() {

    @Implementation
    override fun getPackagesForUid(uid: Int): Array<String>? {
        if (uid >= IDS_PER_USER) throw SecurityException("User 0 may not ask about $uid")
        return super.getPackagesForUid(uid)
    }
}
