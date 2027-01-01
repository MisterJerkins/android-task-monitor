package app.taskmonitor.core.privileged.service

import com.google.common.truth.Truth.assertThat
import kotlin.time.Duration.Companion.seconds
import kotlin.time.measureTimedValue
import org.junit.Test

class ShortProgramTest {

    private fun run(script: String) = runProgram(listOf("sh", "-c", script))

    @Test
    fun `the output and the errors come together with the exit code`() {
        val result = run("echo one; echo two >&2; exit 3")
        assertThat(result.exitCode).isEqualTo(3)
        assertThat(result.output.lines()).containsExactly("one", "two")
    }

    @Test
    fun `a child that stays behind does not hold the answer`() {
        val (result, time) = measureTimedValue { run("sleep 30 & echo done") }
        assertThat(result.output).isEqualTo("done")
        assertThat(time).isLessThan(5.seconds)
    }

    @Test
    fun `a long output arrives whole`() {
        assertThat(run("i=0; while [ \$i -lt 20000 ]; do echo line\$i; i=\$((i+1)); done").output.lines()).hasSize(20_000)
    }
}
