package app.taskmonitor.feature.settings.home

import app.taskmonitor.feature.settings.OwnPageKey
import app.taskmonitor.feature.settings.R
import app.taskmonitor.feature.settings.page.Option
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SettingsSearchTest {

    private val resources get() = RuntimeEnvironment.getApplication().resources

    private val entries
        get() = Option.entries.map { option ->
            val page = PageLink(OwnPageKey(option.page), resources.getString(option.page.title), "", option.page.icon, BadgeTint.Primary)
            SearchEntry(resources.getString(option.title), resources.getString(option.words), page, OwnPageKey(option.page, option))
        }

    private fun find(query: String): List<Option> = entries.find(query).map { checkNotNull((it.key as OwnPageKey).target) }

    @Test
    fun `every option is the first answer to its own name`() = Option.entries.forEach { option ->
        assertThat(find(resources.getString(option.title)).first()).isEqualTo(option)
    }

    @Test
    @Config(qualifiers = "ru")
    fun `the same in Russian`() = Option.entries.forEach { option ->
        assertThat(find(resources.getString(option.title)).first()).isEqualTo(option)
    }

    @Test
    fun `other words and unfinished words work`() {
        assertThat(find("night")).containsExactly(Option.Theme)
        assertThat(find("AMOLED")).containsExactly(Option.PureBlack)
        assertThat(find("refresh")).containsExactly(Option.Speed)
        assertThat(find("magisk")).containsExactly(Option.Root)
        assertThat(find("warn")).containsExactly(Option.ConfirmApps)
        assertThat(find("animations")).containsExactly(Option.LessMotion)
        assertThat(find("contrasts")).containsExactly(Option.Contrast)
    }

    @Test
    @Config(qualifiers = "ru")
    fun `endings and the letter yo do not matter in Russian`() {
        assertThat(find("секунду").first()).isEqualTo(Option.Speed)
        assertThat(find("темная").first()).isEqualTo(Option.Theme)
        assertThat(find("тёмную").first()).isEqualTo(Option.Theme)
        assertThat(find("подтверждения").first()).isEqualTo(Option.ConfirmApps)
        assertThat(find("обоев").first()).isEqualTo(Option.DynamicColor)
    }

    @Test
    fun `names go before other words and those before pages`() {
        val found = find("color")
        assertThat(found.take(4)).containsExactly(Option.DynamicColor, Option.ReadySchemes, Option.OwnColor, Option.Style)
        assertThat(find("appearance")).containsExactlyElementsIn(Option.entries.filter { it.page == Option.Theme.page })
    }

    @Test
    fun `all words have to fit`() {
        assertThat(find("dark battery")).containsExactly(Option.PureBlack)
        assertThat(find("dark weather")).isEmpty()
        assertThat(find("  ")).isEmpty()
        assertThat(find("?!")).isEmpty()
    }

    @Test
    fun `a page is found by its name and description`() {
        val battery = PageLink(OwnPageKey(Option.Theme.page), "Battery saver", "schedule", R.string.settings_settings, BadgeTint.Primary)
        val all = entries + SearchEntry(battery.title, battery.supporting, battery)
        assertThat(all.find("saver").map(SearchEntry::title)).containsExactly("Battery saver")
        assertThat(all.find("schedule").map(SearchEntry::title)).containsExactly("Battery saver")
        assertWithMessage("no target").that((all.find("schedule").single().key as OwnPageKey).target).isNull()
    }
}
