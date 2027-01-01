package app.taskmonitor.core.privileged.service

import android.annotation.SuppressLint
import android.os.IBinder

/** A service of Android by its name, null when this phone has none. Outside of an app Android does not hide this call. */
@SuppressLint("PrivateApi")
internal fun systemService(name: String): IBinder? =
    Class.forName("android.os.ServiceManager").getMethod("getService", String::class.java).invoke(null, name) as IBinder?
