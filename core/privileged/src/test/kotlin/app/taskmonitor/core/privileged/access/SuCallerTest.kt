package app.taskmonitor.core.privileged.access

import com.google.common.truth.Truth.assertThat
import java.io.File
import java.io.IOException
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Every kind of `su` is played by a script that writes down how it was called. */
class SuCallerTest {

    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `root is granted in the global mount namespace`() = runTest {
        val answer = ask(shellOf(user = 0))
        val shell = (answer as SuAnswer.Granted).shell
        assertThat(calls()).containsExactly("--mount-master")
        shell.outputStream.use { it.write("echo still usable > '${folder.root}/proof'\n".toByteArray()) }
        shell.waitFor()
        assertThat(File(folder.root, "proof").readText()).isEqualTo("still usable\n")
    }

    @Test
    fun `root moves into the namespace of the system when it can`() = runTest {
        val bin = folder.newFolder("bin")
        fun tool(name: String, script: String) = File(bin, name).run {
            writeText("#!/bin/sh\n$script\n")
            setExecutable(true)
        }
        tool("readlink", "case \"\$1\" in *self*) echo app ;; *) echo system ;; esac")
        tool("nsenter", "shift 3; [ \"\$1\" = -- ] && shift; [ \"\$1\" = true ] || echo moved >> '${folder.root}/calls'; exec \"\$@\"")
        val shell = (ask("PATH='$bin':\$PATH\n${shellOf(user = 0)}") as SuAnswer.Granted).shell
        assertThat(calls()).containsExactly("--mount-master", "moved").inOrder()
        shell.outputStream.use { it.write("echo still usable > '${folder.root}/proof'\n".toByteArray()) }
        shell.waitFor()
        assertThat(File(folder.root, "proof").readText()).isEqualTo("still usable\n")
    }

    @Test
    fun `an old su without the option is called again`() = runTest {
        val answer = ask("[ -n \"\$1\" ] && { echo 'su: unrecognized option' >&2; exit 2; }\n" + shellOf(user = 0))
        assertThat(answer).isInstanceOf(SuAnswer.Granted::class.java)
        assertThat(calls()).containsExactly("--mount-master", "").inOrder()
    }

    @Test
    fun `a refusal is final and the user is asked only once`() = runTest {
        listOf(
            "echo 'Permission denied' >&2; exit 13", // Magisk
            "echo 'Permission denied' >&2; exit 1", // SuperSU and others
            "exit 13",
            "echo 'su: not allowed' >&2; exit 1", // Android itself
        ).forEach { script ->
            assertThat(ask(script)).isEqualTo(SuAnswer.Denied)
            assertThat(calls()).containsExactly("--mount-master")
        }
    }

    @Test
    fun `a shell without root is a refusal`() = runTest {
        assertThat(ask(shellOf(user = 10_123))).isEqualTo(SuAnswer.Denied)
    }

    @Test
    fun `su that understands nothing is a refusal`() = runTest {
        assertThat(ask("echo 'Usage: su'; exit 1")).isEqualTo(SuAnswer.Denied)
        assertThat(calls()).hasSize(2)
    }

    @Test
    fun `greetings of su do not disturb`() = runTest {
        assertThat(ask("echo 'Welcome to root'\n" + shellOf(user = 0))).isInstanceOf(SuAnswer.Granted::class.java)
    }

    @Test
    fun `a missing su differs from one that cannot be started`() = runTest {
        val caller = SuCaller(Dispatchers.IO, listOf(folder.root.path)) { throw IOException("error=13") }
        assertThat(caller.isInstalled()).isFalse()
        assertThat(caller.ask()).isEqualTo(SuAnswer.NotFound)
        folder.newFile("su")
        assertThat(caller.isInstalled()).isTrue()
        assertThat(caller.ask()).isEqualTo(SuAnswer.Denied)
    }

    @Test
    fun `an unanswered question can be cancelled`() = runBlocking {
        withTimeout(10.seconds) {
            assertThat(withTimeoutOrNull(1.seconds) { ask("exec sleep 100") }).isNull()
        }
    }

    private suspend fun ask(script: String): SuAnswer {
        File(folder.root, "calls").delete()
        val su = File(folder.root, "script").apply { writeText("echo \"\$*\" >> '${folder.root}/calls'\n$script\n") }
        return SuCaller(Dispatchers.IO, emptyList()) { command ->
            ProcessBuilder(listOf("sh", su.path) + command.drop(1)).start()
        }.ask()
    }

    /** A shell that believes to be [user]. */
    private fun shellOf(user: Int) = "id() { echo $user; }\nwhile read -r line; do eval \"\$line\"; done"

    private fun calls() = File(folder.root, "calls").readLines()
}
