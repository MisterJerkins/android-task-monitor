package app.taskmonitor.core.metrics

/** Files of a kernel that exists only in the test. What is not in the map is closed. */
internal class MemoryFiles(vararg files: Pair<String, String>) : KernelFiles {

    val content = files.toMap().toMutableMap()

    override fun read(path: String, buffer: ByteArray): Int {
        val bytes = content[path]?.toByteArray() ?: return -1
        val length = minOf(bytes.size, buffer.size)
        bytes.copyInto(buffer, endIndex = length)
        return length
    }

    override fun list(path: String): List<String> =
        content.keys.filter { it.startsWith("$path/") }.map { it.removePrefix("$path/").substringBefore('/') }.distinct()
}
