package app.taskmonitor.core.monitor.control

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class OtherUsersTest {

    @Test
    fun `numbers of people and profiles`() {
        val output = "Users:\n\tUserInfo{0:Owner:4c13} running\n\tUserInfo{10:Work profile:1030} running\n\tUserInfo{999:Clone:4001010}"
        assertThat(parseUsers(output)).containsExactly(0, 10, 999).inOrder()
        assertThat(parseUsers("Error: java.lang.SecurityException")).isEmpty()
    }
}
