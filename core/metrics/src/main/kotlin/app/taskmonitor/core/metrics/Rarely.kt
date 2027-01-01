package app.taskmonitor.core.metrics

/** Reads something slow only in every [rounds]-th round and repeats the last answer in between. */
internal class Rarely<T>(private val rounds: Int, private val read: () -> T) {

    private var round = 0
    private var last: T? = null

    fun read(): T? {
        if (round++ % rounds == 0) last = read.invoke()
        return last
    }
}
