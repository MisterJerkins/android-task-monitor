package app.taskmonitor.feature.performance.detail

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import app.base.designsystem.theme.AppTheme
import app.taskmonitor.core.monitor.process.Reach
import app.taskmonitor.feature.performance.PerformanceSamples
import app.taskmonitor.feature.performance.Resource
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ClosedCardTest {

    @get:Rule
    val compose = createComposeRule()

    /** The page of the graphics chip has no list of processes, so nothing else on it knows about the rights. */
    private fun showSilentChip(reach: Reach, isCompared: Boolean = true) {
        val readings = PerformanceSamples.whole.readings.map { it.copy(reach = reach, gpu = null, isCompared = isCompared) }
        compose.setContent {
            AppTheme { ResourcePage(Resource.Gpu, PerformanceSamples.whole.copy(readings = readings), TopUi(), null, {}, {}, {}, {}) }
        }
    }

    private val explanation get() = compose.onAllNodesWithText("This phone does not tell the load of its graphics chip.")

    @Test
    fun `with root there is nothing left to connect`() {
        showSilentChip(Reach.Root)
        explanation.assertCountEquals(1)
        compose.onAllNodesWithText("Connect").assertCountEquals(0)
    }

    @Test
    fun `without rights more may still be opened`() {
        showSilentChip(Reach.OwnOnly)
        compose.onNodeWithText("Connect").assertExists()
    }

    @Test
    fun `the first look after a break does not call anything hidden`() {
        showSilentChip(Reach.Root, isCompared = false)
        explanation.assertCountEquals(0)
    }
}
