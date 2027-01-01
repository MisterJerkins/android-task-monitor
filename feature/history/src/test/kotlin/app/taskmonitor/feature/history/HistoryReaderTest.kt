package app.taskmonitor.feature.history

import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import app.taskmonitor.core.testing.NewPhone
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class HistoryReaderTest {

    private val context = RuntimeEnvironment.getApplication()
    private val io = Dispatchers.Unconfined
    private val reader = with(NewPhone(context, CoroutineScope(io), io)) { HistoryReader(context, catalog, commands, io) }

    private fun install(user: Int, vararg names: String) {
        names.forEach { name ->
            val info = ApplicationInfo().apply {
                packageName = name
                uid = user
                nonLocalizedLabel = name.substringAfterLast('.')
            }
            shadowOf(context.packageManager).installPackage(
                PackageInfo().apply {
                    packageName = name
                    applicationInfo = info
                },
            )
        }
        shadowOf(context.packageManager).setPackagesForUid(user, *names)
    }

    @Test
    fun `apps with one number share their traffic and keep their own time`() {
        install(10_100, "com.example.one", "com.example.two")
        install(10_200, "com.example.chat")
        val times = mapOf("com.example.two" to 60_000L, "com.example.chat" to 5_000L)
        val traffic = mapOf(10_100 to 700L, 10_200 to 90L, 1000 to 8L, 10_999 to 60L)
        val apps = reader.join(times + ("android" to 3_000L), traffic).associateBy { it.owner }

        val shared = apps.values.single { it.owner is Owner.Shared }
        assertThat((shared.owner as Owner.Shared).apps.map { it.label }).containsExactly("one", "two")
        assertThat(shared.traffic).isEqualTo(700)
        assertThat(apps.getValue(Owner.Package("com.example.two")).traffic).isNull()
        assertThat(apps).doesNotContainKey(Owner.Package("com.example.one"))
        assertThat(apps.getValue(Owner.Package("com.example.chat")).traffic).isEqualTo(90)
        assertThat(apps.getValue(Owner.System)).isEqualTo(AppHistory(Owner.System, null, screenMillis = 3_000, traffic = 8))
        assertThat(apps.getValue(Owner.Unknown).traffic).isEqualTo(60)
    }
}
