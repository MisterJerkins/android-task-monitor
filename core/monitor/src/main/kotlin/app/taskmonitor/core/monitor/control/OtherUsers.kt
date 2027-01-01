package app.taskmonitor.core.monitor.control

import app.taskmonitor.core.monitor.apps.ownUserId
import app.taskmonitor.core.privileged.BootReceiver
import javax.inject.Inject

/** Other people and profiles on this phone: a second user, a work profile, clones of apps. Android hides their apps from this one. */
class OtherUsers @Inject constructor(private val commands: SystemCommands) {

    /** None without access. */
    suspend fun ids(): List<Int> = commands.run("pm", "list", "users")?.output?.let(::parseUsers).orEmpty() - ownUserId()

    /** None when the firmware keeps this profile closed, as Samsung does with the secure folder. */
    suspend fun bootReceiversOf(userId: Int): List<BootReceiver> = commands.ask { it.readBootReceivers(userId) }.orEmpty()
}

/** `UserInfo{10:Work profile:1030} running`. */
fun parseUsers(output: String): List<Int> =
    Regex("""UserInfo\{(\d+):""").findAll(output).map { it.groupValues[1].toInt() }.toList()
