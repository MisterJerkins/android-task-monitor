package app.taskmonitor.core.metrics

/** Goes through the numbers of a kernel file without making strings: a monitor reads thousands of them every minute. */
internal class NumberScanner(private val bytes: ByteArray, private val length: Int, private var position: Int = 0) {

    /** The next number, 0 at the end of the text. Whatever stands before it is skipped. */
    fun next(): Long {
        while (position < length && !isDigit(bytes[position])) position++
        val isNegative = position > 0 && bytes[position - 1] == MINUS
        var value = 0L
        while (position < length && isDigit(bytes[position])) value = value * 10 + (bytes[position++] - ZERO)
        return if (isNegative) -value else value
    }

    fun skip(count: Int) = repeat(count) { next() }

    private fun isDigit(byte: Byte) = byte in ZERO..NINE

    private companion object {
        const val ZERO = '0'.code.toByte()
        const val NINE = '9'.code.toByte()
        const val MINUS = '-'.code.toByte()
    }
}
