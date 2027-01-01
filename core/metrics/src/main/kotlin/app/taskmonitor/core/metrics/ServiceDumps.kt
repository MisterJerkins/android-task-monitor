package app.taskmonitor.core.metrics

/** Asks services of Android what they know. They answer only root and the shell user. */
fun interface ServiceDumps {

    /** Null when there is no such service or it does not answer. */
    fun ask(service: String, vararg arguments: String): String?

    companion object {
        /** For the app itself. */
        val Closed = ServiceDumps { _, _ -> null }
    }
}
