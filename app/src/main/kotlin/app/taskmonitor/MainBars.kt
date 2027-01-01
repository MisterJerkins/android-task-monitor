package app.taskmonitor

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.material3.WideNavigationRail
import androidx.compose.material3.WideNavigationRailDefaults
import androidx.compose.material3.WideNavigationRailItem
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import app.base.designsystem.component.AppIcon
import app.base.designsystem.component.BottomActionBar
import app.base.designsystem.component.WithTooltip
import app.base.designsystem.layout.LocalWindowLayout
import app.base.designsystem.theme.screenContainer
import app.taskmonitor.core.navigation.MainScreen

/** The main screens under the thumb. The open one tells its name, the others keep to their icons. */
@Composable
internal fun MainBar(screens: List<MainScreen>, open: NavKey, onOpen: (NavKey) -> Unit, modifier: Modifier = Modifier) =
    BottomActionBar(modifier.selectableGroup()) {
        val hasNames = hasRoomForNames(screens)
        screens.forEach { screen -> BarItem(screen, isOpen = screen.key == open, hasNames) { onOpen(screen.key) } }
    }

/** On a small screen or with a large font a name would push the last screens out of the bar. The title above says it anyway. */
@Composable
private fun hasRoomForNames(screens: List<MainScreen>): Boolean {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelLarge
    val longest = screens.maxOf { measurer.measure(stringResource(it.title), style).size.width }
    val name = with(LocalDensity.current) { longest.toDp() } + NAME_GAPS
    return BAR_EDGES + BUTTON_WIDTH * screens.size + name <= LocalWindowLayout.current.width
}

@Composable
private fun BarItem(screen: MainScreen, isOpen: Boolean, hasName: Boolean, onClick: () -> Unit) {
    val title = stringResource(screen.title)
    val motion = MaterialTheme.motionScheme
    WithTooltip(title) {
        ToggleButton(
            checked = isOpen,
            onCheckedChange = { onClick() },
            modifier = Modifier.padding(horizontal = 2.dp).semantics {
                role = Role.Tab
                contentDescription = title
            },
            shapes = ToggleButtonShapes(CircleShape, ToggleButtonDefaults.pressedShape, checkedShape = CircleShape),
            colors = ToggleButtonDefaults.colors(containerColor = Color.Transparent),
            contentPadding = PaddingValues(horizontal = 12.dp),
        ) {
            AppIcon(if (isOpen) screen.openIcon else screen.icon, contentDescription = null)
            AnimatedVisibility(
                visible = isOpen && hasName,
                enter = expandHorizontally(motion.fastSpatialSpec()) + fadeIn(motion.fastEffectsSpec()),
                exit = shrinkHorizontally(motion.fastSpatialSpec()) + fadeOut(motion.fastEffectsSpec()),
            ) { Text(title, Modifier.padding(start = 8.dp, end = 4.dp), maxLines = 1) }
        }
    }
}

/** The same places beside the content of a wide window, with the settings at the end. */
@Composable
internal fun SideRail(
    screens: List<MainScreen>,
    settings: MainScreen,
    open: NavKey,
    onOpen: (NavKey) -> Unit,
    modifier: Modifier = Modifier,
) = WideNavigationRail(
    modifier = modifier,
    colors = WideNavigationRailDefaults.colors(containerColor = MaterialTheme.colorScheme.screenContainer),
) {
    Column(Modifier.fillMaxHeight().verticalScroll(rememberScrollState()).padding(bottom = 16.dp), Arrangement.spacedBy(8.dp)) {
        screens.forEach { RailItem(it, it.key == open) { onOpen(it.key) } }
        Spacer(Modifier.weight(1f))
        RailItem(settings, settings.key == open) { onOpen(settings.key) }
    }
}

@Composable
private fun RailItem(screen: MainScreen, isOpen: Boolean, onClick: () -> Unit) = WideNavigationRailItem(
    selected = isOpen,
    onClick = onClick,
    icon = { AppIcon(if (isOpen) screen.openIcon else screen.icon, contentDescription = null) },
    label = { Text(stringResource(screen.title), textAlign = TextAlign.Center, maxLines = 2) },
    railExpanded = false,
)

/** An icon with its edges and the gap to the next one. */
private val BUTTON_WIDTH = 52.dp
private val NAME_GAPS = 12.dp

/** The margins of the bar in the window and the ones inside of it. */
private val BAR_EDGES = 48.dp
