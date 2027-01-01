package app.taskmonitor.core.privileged.service

import app.taskmonitor.core.privileged.CommandResult
import java.io.IOException
import java.io.Reader
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/**
 * Runs a program of the system to its end. One that hangs is ended after a while. A child that stays behind may keep the output
 * open forever, so only the end of the program itself counts.
 */
internal fun runProgram(command: List<String>): CommandResult {
    val process = ProcessBuilder(command).redirectErrorStream(true).start()
    process.outputStream.close()
    val output = StringBuffer()
    val reading = thread(name = "output") {
        try {
            process.inputStream.reader().forEachBlock { block -> output.append(block) }
        } catch (_: IOException) {
            // The program was ended.
        }
    }
    val hasEnded = process.waitFor(PATIENCE_SECONDS, TimeUnit.SECONDS)
    if (!hasEnded) process.destroyForcibly()
    reading.join(REST_MILLIS)
    return CommandResult(if (hasEnded) process.exitValue() else TIMEOUT, output.toString().trim().take(MOST_OUTPUT))
}

private inline fun Reader.forEachBlock(action: (String) -> Unit) {
    val buffer = CharArray(8192)
    while (true) {
        val count = read(buffer)
        if (count < 0) return
        action(String(buffer, 0, count))
    }
}

private const val PATIENCE_SECONDS = 20L

/** The end of the output may still be on its way. */
private const val REST_MILLIS = 1000L

/** Binder does not carry much more than this. */
private const val MOST_OUTPUT = 200_000

/** The same number as the program `timeout` returns. */
private const val TIMEOUT = 124
