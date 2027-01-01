package app.taskmonitor.feature.processes.list

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import app.base.designsystem.theme.AppTheme
import app.taskmonitor.core.ui.InMainScreen
import app.taskmonitor.feature.processes.ProcessSamples
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SearchKeyboardTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `the keyboard comes with the button and not with the way back`() {
        var isShown by mutableStateOf(true)
        val ui = ProcessesUi(rows = ProcessSamples.table().toRows(ListOptions()), view = ListOptions())
        compose.setContent {
            // The same holder that keeps the state of a screen while another one is above it.
            val screens = rememberSaveableStateHolder()
            AppTheme {
                InMainScreen {
                    if (isShown) screens.SaveableStateProvider("list") { ProcessesContent(ui, TextFieldState("music"), ProcessesActions()) }
                }
            }
        }
        compose.onNodeWithContentDescription("Search").performClick()
        compose.onNode(hasSetTextAction()).assertIsFocused()

        isShown = false
        compose.waitForIdle()
        isShown = true
        compose.onNode(hasSetTextAction()).assertIsNotFocused()
    }
}
