package app.taskmonitor.feature.settings

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import app.base.designsystem.component.LocalIsPane
import app.base.designsystem.layout.LocalWindowLayout
import app.base.designsystem.layout.WindowWidth
import app.taskmonitor.core.navigation.EntryInstaller
import app.taskmonitor.core.navigation.LocalNavigator
import app.taskmonitor.feature.settings.about.versionName
import app.taskmonitor.feature.settings.home.LinkGroup
import app.taskmonitor.feature.settings.home.SettingsHome
import app.taskmonitor.feature.settings.home.linkGroups
import app.taskmonitor.feature.settings.page.OwnPage

@Composable
internal fun SettingsScreen(viewModel: SettingsViewModel = hiltViewModel()) {
    val settings = viewModel.settings.collectAsStateWithLifecycle().value ?: return
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val version = remember(context) { context.versionName }
    val language = remember { viewModel.language }
    val groups = linkGroups(settings, language, version)
    SettingsPanes(groups, viewModel.screens, onOpen = navigator::open, onBack = navigator::back)
}

/** A phone opens pages over the list, a wide window shows them side by side. */
@Composable
internal fun SettingsPanes(
    groups: List<LinkGroup>,
    screens: Set<EntryInstaller>,
    onOpen: (NavKey) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val query = rememberTextFieldState()
    val pane = rememberNavBackStack(OwnPageKey(OwnPage.Appearance))
    var isReading by rememberSaveable { mutableStateOf(false) }
    val isWide = LocalWindowLayout.current.isAtLeast(WindowWidth.Expanded)
    LaunchedEffect(isWide) {
        // The window became narrow: the page chosen by the user stays in front.
        if (!isWide && isReading) {
            isReading = false
            onOpen(pane.last())
        }
    }
    if (!isWide) {
        SettingsHome(groups, query, opened = null, onOpen, onBack, modifier)
        return
    }
    val sides = WindowInsets.safeDrawing
    Row(modifier) {
        SettingsHome(
            groups = groups,
            query = query,
            opened = pane.last(),
            onOpen = {
                pane[pane.lastIndex] = it
                isReading = true
            },
            onBack = onBack,
            modifier = Modifier.width(LIST_WIDTH).consumeWindowInsets(sides.only(WindowInsetsSides.End)),
        )
        PagePane(pane, screens, Modifier.weight(1f).consumeWindowInsets(sides.only(WindowInsetsSides.Start)))
    }
}

/** Shows a page with its own state and view models. */
@Composable
private fun PagePane(pane: List<NavKey>, screens: Set<EntryInstaller>, modifier: Modifier = Modifier) {
    val motion = MaterialTheme.motionScheme
    val change = fadeIn(motion.defaultEffectsSpec()) togetherWith fadeOut(motion.fastEffectsSpec())
    CompositionLocalProvider(LocalIsPane provides true) {
        NavDisplay(
            backStack = pane,
            modifier = modifier,
            entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator(), rememberViewModelStoreNavEntryDecorator()),
            transitionSpec = { change },
            entryProvider = remember(screens) { entryProvider { screens.forEach { install -> install() } } },
        )
    }
}

private val LIST_WIDTH = 360.dp
