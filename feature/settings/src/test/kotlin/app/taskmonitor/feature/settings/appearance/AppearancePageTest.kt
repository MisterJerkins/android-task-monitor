package app.taskmonitor.feature.settings.appearance

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import app.base.designsystem.theme.AppTheme
import app.base.designsystem.theme.SeedTint
import app.base.settings.SchemeStyle
import app.base.settings.SeedColors
import app.base.settings.ThemeMode
import app.base.settings.ThemeSettings
import com.google.common.truth.Truth.assertThat
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp")
class AppearancePageTest {

    @get:Rule
    val compose = createComposeRule()

    private var theme by mutableStateOf(ThemeSettings(mode = ThemeMode.Light, dynamicColor = false))

    @Before
    fun show() = compose.setContent { AppTheme(theme) { AppearancePage(theme, onChange = { theme = it }, onBack = {}) } }

    private val ownColor: Color
        get() {
            compose.waitForIdle()
            return Color(theme.ownColor)
        }

    private val hue get() = compose.onNodeWithContentDescription("Hue")
    private val saturation get() = compose.onNodeWithContentDescription("Saturation")
    private val hexField get() = compose.onNode(hasSetTextAction())

    private fun chooseOwnColor() = compose.onNodeWithText("Your color").performScrollTo().performClick()

    @Test
    fun `a tap on a card changes the scheme`() {
        compose.onNodeWithText("Honey").performClick()
        assertThat(theme.seedColor).isEqualTo(SeedColors.all[3])
        compose.onNodeWithText("Honey").assertIsSelected()
    }

    @Test
    fun `own color is remembered while a ready scheme is in use`() {
        chooseOwnColor()
        hexField.performScrollTo().performTextReplacement("#1b5e20")
        assertThat(ownColor).isEqualTo(Color(0xFF1B5E20))
        assertThat(theme.seedColor).isEqualTo(theme.ownColor)

        compose.onNodeWithText("Ocean").performScrollTo().performClick()
        assertThat(theme.seedColor).isEqualTo(SeedColors.default)
        assertThat(ownColor).isEqualTo(Color(0xFF1B5E20))
        hexField.assertDoesNotExist()

        chooseOwnColor()
        assertThat(theme.seedColor).isEqualTo(theme.ownColor)
    }

    @Test
    fun `TalkBack moves the sliders and hears the name of the color`() {
        chooseOwnColor()
        hue.performScrollTo().performSemanticsAction(SemanticsActions.SetProgress) { it(140f) }
        hue.assert(hasStateDescription("Green"))
        assertThat(SeedTint.of(ownColor).hue).isWithin(3f).of(140f)

        saturation.performSemanticsAction(SemanticsActions.SetProgress) { it(0f) }
        saturation.assert(hasStateDescription("0%"))
        assertThat(SeedTint.of(ownColor).saturation).isLessThan(0.1f)
        hue.assert(hasStateDescription("Green"))
    }

    @Test
    fun `the keyboard moves the sliders`() {
        chooseOwnColor()
        val before = SeedTint.of(ownColor).hue
        hue.performScrollTo().requestFocus()
        repeat(5) { hue.performKeyInput { pressKey(Key.DirectionRight) } }
        assertThat(SeedTint.of(ownColor).hue).isGreaterThan(before + 5)
        hue.performKeyInput { pressKey(Key.MoveHome) }
        hue.assert(hasStateDescription("Pink"))
    }

    @Test
    fun `an unfinished code changes nothing and is explained`() {
        chooseOwnColor()
        val before = ownColor
        hexField.performScrollTo().performTextReplacement("12345")
        assertThat(ownColor).isEqualTo(before)
        compose.onNodeWithText("Enter 6 characters", substring = true).assertDoesNotExist()
        saturation.requestFocus()
        compose.onNodeWithText("Enter 6 characters", substring = true).assertIsDisplayed()
    }

    @Test
    fun `a short code becomes a full one`() {
        chooseOwnColor()
        hexField.performScrollTo().performTextReplacement("1af")
        hexField.performImeAction()
        hexField.assert(SemanticsMatcher("shows 11AAFF") { it.config[SemanticsProperties.InputText].text == "11AAFF" })
        assertThat(ownColor).isEqualTo(Color(0xFF11AAFF))
    }

    @Test
    @Config(sdk = [31, 35])
    fun `wallpaper colors hide the choice of a scheme`() {
        compose.onNodeWithText("Dynamic color").performClick()
        assertThat(theme.dynamicColor).isTrue()
        compose.onNodeWithText("Ocean").assertDoesNotExist()
        compose.onNodeWithText("Contrast").assertIsDisplayed()
    }

    @Test
    fun `pure black belongs to the dark theme`() {
        compose.onNodeWithText("Pure black").assertDoesNotExist()
        compose.onNodeWithText("Dark").performClick()
        compose.onNodeWithText("Pure black").performClick()
        assertThat(theme.pureBlack).isTrue()
    }

    @Test
    fun `style changes colors but not the seed`() {
        compose.onNodeWithText("Vibrant").performScrollTo().performClick()
        assertThat(theme).isEqualTo(ThemeSettings(ThemeMode.Light, dynamicColor = false, style = SchemeStyle.Vibrant))
    }

    @Test
    fun `everything is large enough for a finger`() {
        chooseOwnColor()
        val choices = compose.onAllNodes(isSelectable())
        repeat(choices.fetchSemanticsNodes().size) { choices[it].assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(40.dp) }
        listOf(hue, saturation).forEach { it.performScrollTo().assertHeightIsAtLeast(48.dp) }
    }
}
