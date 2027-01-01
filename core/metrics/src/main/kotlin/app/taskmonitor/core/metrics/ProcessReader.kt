package app.taskmonitor.core.metrics

import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants

/**
 * Reads the table of processes. It runs in the app, as the shell user and as root, and each of them sees another part.
 * One instance keeps what does not change between two rounds, so it belongs to one thread.
 */
class ProcessReader(
    private val files: KernelFiles = SystemFiles(),
    private val pageSize: Long = Os.sysconf(OsConstants._SC_PAGESIZE),
    private val ownerOf: (path: String) -> Int? = ::ownerOfFile,
    private val now: () -> Long = System::nanoTime,
) {
    private class Identity(val startTicks: Long, val shortName: String, val userId: Int, val name: String)

    private val buffer = ByteArray(4096)
    private var known = HashMap<Int, Identity>()

    /** False after the first refusal: only root may read it, and asking again for every process would be a waste. */
    private var canReadDisk = true

    fun read(): ProcessSnapshot {
        val alive = HashMap<Int, Identity>(known.size * 2)
        val takenAt = now()
        val processes = files.list("/proc").mapNotNull { name -> name.toIntOrNull()?.let { readOne(it, alive) } }
        known = alive
        return ProcessSnapshot(takenAt, processes)
    }

    fun read(pid: Int): ProcessSample? = readOne(pid, HashMap())

    /** Priority of one thread. */
    fun readNice(pid: Int, thread: Int): Int? {
        val length = files.read("/proc/$pid/task/$thread/stat", buffer)
        val nameEnd = buffer.lastIndexOf(')', length)
        if (nameEnd < 0) return null
        return NumberScanner(buffer, length, nameEnd + 3).run {
            skip(15)
            next().toInt()
        }
    }

    /** `pid (name) state parent group …`, and the name may hold anything, brackets too. */
    private fun readOne(pid: Int, alive: MutableMap<Int, Identity>): ProcessSample? {
        val folder = "/proc/$pid"
        val length = files.read("$folder/stat", buffer)
        val nameStart = buffer.indexOf('(', 0, length) + 1
        val nameEnd = buffer.lastIndexOf(')', length)
        if (nameStart == 0 || nameEnd < nameStart) return null
        val shortName = String(buffer, nameStart, nameEnd - nameStart)
        val state = buffer[nameEnd + 2].toInt().toChar()
        val numbers = NumberScanner(buffer, length, nameEnd + 3)
        val parentPid = numbers.next().toInt()
        numbers.skip(9)
        val cpuTicks = numbers.next() + numbers.next()
        numbers.skip(3)
        val nice = numbers.next().toInt()
        val threads = numbers.next().toInt()
        numbers.skip(1)
        val startTicks = numbers.next()

        val isKernel = pid == 2 || parentPid == 2
        val identity = known[pid]?.takeIf { it.startTicks == startTicks && it.shortName == shortName }
            ?: identify(folder, startTicks, shortName, isKernel) ?: return null
        alive[pid] = identity
        val disk = if (isKernel) null else readDisk(folder)
        return ProcessSample(
            id = ProcessId(pid, startTicks),
            parentPid = parentPid,
            userId = identity.userId,
            name = identity.name,
            state = state,
            cpuTicks = cpuTicks,
            threads = threads,
            nice = nice,
            ownMemory = if (isKernel) 0 else readOwnMemory(folder),
            readBytes = disk?.first,
            writtenBytes = disk?.second,
            oomScore = if (isKernel) null else readNumber("$folder/oom_score_adj")?.toInt(),
        )
    }

    /** An app begins as a copy of zygote and gets its user and names a moment later. Its short name changes then as well. */
    private fun identify(folder: String, startTicks: Long, shortName: String, isKernel: Boolean): Identity? {
        val userId = ownerOf(folder) ?: return null
        val length = if (isKernel) 0 else files.read("$folder/cmdline", buffer)
        val end = buffer.indexOf('\u0000', 0, length).let { if (it < 0) length else it }
        val command = if (end > 0) String(buffer, 0, end).trim() else ""
        return Identity(startTicks, shortName, userId, command.ifEmpty { shortName })
    }

    /** `size resident shared …` in pages. */
    private fun readOwnMemory(folder: String): Long {
        val numbers = NumberScanner(buffer, files.read("$folder/statm", buffer))
        numbers.skip(1)
        val resident = numbers.next()
        val shared = numbers.next()
        return (resident - shared).coerceAtLeast(0) * pageSize
    }

    /** `rchar wchar syscr syscw read_bytes write_bytes …`: the first ones count memory and pipes as well. */
    private fun readDisk(folder: String): Pair<Long, Long>? {
        if (!canReadDisk) return null
        val length = files.read("$folder/io", buffer)
        if (length <= 0) {
            if (files.read("$folder/stat", buffer) > 0) canReadDisk = false
            return null
        }
        val numbers = NumberScanner(buffer, length)
        numbers.skip(4)
        return numbers.next() to numbers.next()
    }

    private fun readNumber(path: String): Long? {
        val length = files.read(path, buffer)
        return if (length > 0) NumberScanner(buffer, length).next() else null
    }

    private fun ByteArray.indexOf(char: Char, from: Int, length: Int): Int {
        for (index in from until length) if (this[index] == char.code.toByte()) return index
        return -1
    }

    private fun ByteArray.lastIndexOf(char: Char, length: Int): Int {
        for (index in length - 1 downTo 0) if (this[index] == char.code.toByte()) return index
        return -1
    }
}

private fun ownerOfFile(path: String): Int? = try {
    Os.stat(path).st_uid
} catch (_: ErrnoException) {
    null
}
