package app.taskmonitor.feature.settings

import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import app.base.designsystem.component.AppScaffold
import app.base.designsystem.layout.LocalWindowLayout
import app.base.designsystem.layout.WindowLayout
import app.base.designsystem.theme.AppTheme
import app.taskmonitor.core.navigation.EntryInstaller
import app.taskmonitor.feature.settings.home.BadgeTint
import app.taskmonitor.feature.settings.home.LinkGroup
import app.taskmonitor.feature.settings.home.PageLink
import app.taskmonitor.feature.settings.page.Option
import app.taskmonitor.feature.settings.page.OwnPage
import com.google.common.truth.Truth.assertThat
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp")
class SettingsPanesTest {

    @get:Rule
    val compose = createComposeRule()

    private val opened = mutableListOf<NavKey>()
    private var width by mutableStateOf(1280.dp)

    private val groups = listOf(
        LinkGroup(
            OwnPage.entries.map { PageLink(OwnPageKey(it), it.name, "", it.icon, BadgeTint.Primary) },
        ),
    )

    private val screens: Set<EntryInstaller> = setOf(
        {
            entry<OwnPageKey>(clazzContentKey = { it.page }) { key ->
                AppScaffold("Page ${key.page}", onBack = {}) { Text("Target ${key.target}") }
            }
        },
    )

    @Before
    fun show() = compose.setContent {
        AppTheme {
            CompositionLocalProvider(LocalWindowLayout provides WindowLayout(width, 800.dp)) {
                SettingsPanes(groups, screens, onOpen = opened::add, onBack = {})
            }
        }
    }

    @Test
    fun `a wide window shows pages beside the list`() {
        compose.onNodeWithText("Page Appearance").assertIsDisplayed()
        compose.onNodeWithText("Appearance").assertIsSelected()

        compose.onNodeWithText("Monitoring").performClick()
        compose.onNodeWithText("Page Monitoring").assertIsDisplayed()
        compose.onNodeWithText("Monitoring").assertIsSelected()
        assertThat(opened).isEmpty()
    }

    @Test
    fun `the search leads to the option`() {
        compose.onNode(hasSetTextAction()).performTextInput("ask first")
        compose.onNodeWithText("Always ask first").performClick()
        compose.onNodeWithText("Page Monitoring").assertIsDisplayed()
        compose.onNodeWithText("Target ConfirmApps").assertIsDisplayed()

        compose.onNodeWithContentDescription("Clear the search").performClick()
        compose.onNodeWithText("Monitoring").assertIsSelected()
    }

    @Test
    fun `a phone opens pages as screens`() {
        width = 411.dp
        compose.onNodeWithText("Page Appearance").assertDoesNotExist()
        compose.onNodeWithText("Access").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("hex")
        compose.onNodeWithText("Your color").performClick()
        assertThat(opened).containsExactly(OwnPageKey(OwnPage.Access), OwnPageKey(OwnPage.Appearance, Option.OwnColor)).inOrder()
    }

    @Test
    fun `rows are tabs beside a page and plain buttons on a phone`() {
        compose.onNodeWithText("Monitoring").assertIsNotSelected()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
        width = 411.dp
        compose.onNodeWithText("Monitoring").assertHasClickAction()
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Selected))
    }

    @Test
    fun `a page being read stays open when the window becomes narrow`() {
        compose.onNodeWithText("Monitoring").performClick()
        width = 411.dp
        compose.waitForIdle()
        assertThat(opened).containsExactly(OwnPageKey(OwnPage.Monitoring))
    }

    @Test
    fun `a page nobody chose does not open by itself`() {
        width = 411.dp
        compose.waitForIdle()
        assertThat(opened).isEmpty()
    }
}
