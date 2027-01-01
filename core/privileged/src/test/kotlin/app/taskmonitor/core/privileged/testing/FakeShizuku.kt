package app.taskmonitor.core.privileged.testing

import android.content.Intent
import android.os.Bundle
import android.os.IBinder
import app.taskmonitor.core.testing.FakeService
import moe.shizuku.server.IRemoteProcess
import moe.shizuku.server.IShizukuApplication
import moe.shizuku.server.IShizukuService
import moe.shizuku.server.IShizukuServiceConnection
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuApiConstants

/** The Shizuku service, seen from the real client library. */
internal class FakeShizuku(private val serverVersion: Int = 13) : IShizukuService.Stub() {

    var isPermitted = false
    var isRefusedForever = false

    /** What the user presses, null when no question appears. */
    var answer: Boolean? = true
    var service: IBinder? = FakeService()

    val questions = mutableListOf<Int>()
    val startedServices = mutableListOf<Bundle>()
    val removedServices = mutableListOf<Bundle>()
    private lateinit var application: IShizukuApplication

    fun start(packageName: String) = Shizuku.onBinderReceived(this, packageName)

    fun die() = Shizuku.onBinderReceived(null, null)

    override fun attachApplication(application: IShizukuApplication, args: Bundle) {
        this.application = application
        application.bindApplication(
            Bundle().apply {
                putInt(ShizukuApiConstants.BIND_APPLICATION_SERVER_UID, 2000)
                putInt(ShizukuApiConstants.BIND_APPLICATION_SERVER_VERSION, serverVersion)
                putInt(ShizukuApiConstants.BIND_APPLICATION_SERVER_PATCH_VERSION, 6)
                putBoolean(ShizukuApiConstants.BIND_APPLICATION_PERMISSION_GRANTED, isPermitted)
            },
        )
    }

    override fun requestPermission(requestCode: Int) {
        questions += requestCode
        val isAllowed = answer ?: return
        isPermitted = isAllowed
        val reply = Bundle().apply { putBoolean(ShizukuApiConstants.REQUEST_PERMISSION_REPLY_ALLOWED, isAllowed) }
        application.dispatchRequestPermissionResult(requestCode, reply)
    }

    override fun addUserService(connection: IShizukuServiceConnection, options: Bundle): Int {
        if (!isPermitted) throw SecurityException("addUserService requires permission")
        startedServices += options
        service?.let(connection::connected)
        return 0
    }

    override fun removeUserService(connection: IShizukuServiceConnection?, options: Bundle): Int {
        if (options.getBoolean(ShizukuApiConstants.USER_SERVICE_ARG_REMOVE)) {
            removedServices += options
            (service as? FakeService)?.destroy()
        }
        return 0
    }

    override fun checkSelfPermission() = isPermitted
    override fun shouldShowRequestPermissionRationale() = isRefusedForever
    override fun getVersion() = serverVersion
    override fun getUid() = 2000

    override fun checkPermission(permission: String): Int = unused()
    override fun newProcess(cmd: Array<String>, env: Array<String>?, dir: String?): IRemoteProcess = unused()
    override fun getSELinuxContext(): String = unused()
    override fun getSystemProperty(name: String, defaultValue: String): String = unused()
    override fun setSystemProperty(name: String, value: String) = unused()
    override fun exit() = unused()
    override fun attachUserService(binder: IBinder, options: Bundle) = unused()
    override fun dispatchPackageChanged(intent: Intent) = unused()
    override fun isHidden(uid: Int): Boolean = unused()
    override fun dispatchPermissionConfirmationResult(uid: Int, pid: Int, requestCode: Int, data: Bundle) = unused()
    override fun getFlagsForUid(uid: Int, mask: Int): Int = unused()
    override fun updateFlagsForUid(uid: Int, mask: Int, value: Int) = unused()

    private fun unused(): Nothing = error("The app does not use this")
}
