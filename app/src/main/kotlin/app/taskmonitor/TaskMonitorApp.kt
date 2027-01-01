package app.taskmonitor

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import app.base.designsystem.component.LocalFloatingBarHeight
import app.base.designsystem.layout.LocalWindowLayout
import app.base.designsystem.layout.WindowWidth
import app.base.navigation.TakeFocusFromLeavingScreens
import app.taskmonitor.core.navigation.EntryInstaller
import app.taskmonitor.core.navigation.LocalNavigator
import app.taskmonitor.core.navigation.MainScreen
import app.taskmonitor.core.navigation.Navigator
import app.taskmonitor.core.navigation.SettingsKey
import app.base.designsystem.R as DesignR
import app.taskmonitor.core.ui.R as UiR

@Composable
fun TaskMonitorApp(mainScreens: List<MainScreen>, screens: Set<EntryInstaller>) {
    val backStack = rememberNavBackStack(mainScreens.first().key)
    val navigator = remember(backStack) { Navigator(backStack) }
    val hasRail = LocalWindowLayout.current.isAtLeast(WindowWidth.Expanded)
    CompositionLocalProvider(LocalNavigator provides navigator) {
        if (hasRail) {
            Row {
                SideRail(mainScreens, settingsScreen, open = backStack.mainKey(mainScreens), navigator::openMain)
                val leftSide = WindowInsets.safeDrawing.only(WindowInsetsSides.Start)
                Box(Modifier.weight(1f).consumeWindowInsets(leftSide)) { Screens(backStack, navigator, screens) }
            }
        } else {
            Box {
                val isMain = mainScreens.any { it.key == backStack.last() }
                CompositionLocalProvider(LocalFloatingBarHeight provides BAR_HEIGHT) { Screens(backStack, navigator, screens) }
                FloatingBar(isMain, Modifier.align(Alignment.BottomCenter)) {
                    MainBar(mainScreens, backStack.mainKey(mainScreens), navigator::openMain)
                }
            }
        }
    }
}

/** The place in the bar for whatever is open: a screen above a main one belongs to it. */
private fun List<NavKey>.mainKey(mainScreens: List<MainScreen>): NavKey =
    last { key -> key == SettingsKey || mainScreens.any { it.key == key } }

private val settingsScreen =
    MainScreen(SettingsKey, UiR.string.ui_settings, DesignR.drawable.ic_settings, DesignR.drawable.ic_settings_fill, order = Int.MAX_VALUE)

@Composable
private fun Screens(backStack: MutableList<NavKey>, navigator: Navigator, screens: Set<EntryInstaller>) {
    val entries = remember(screens) { entryProvider { screens.forEach { install -> install() } } }
    TakeFocusFromLeavingScreens(backStack, entries)
    val slide = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    val fade = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    NavDisplay(
        backStack = backStack,
        onBack = navigator::back,
        entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator(), rememberViewModelStoreNavEntryDecorator()),
        transitionSpec = { openTransition(slide, fade) },
        popTransitionSpec = { closeTransition(slide, fade) },
        predictivePopTransitionSpec = { closeTransition(slide, fade) },
        entryProvider = entries,
    )
}

@Composable
private fun FloatingBar(isShown: Boolean, modifier: Modifier = Modifier, bar: @Composable () -> Unit) {
    val motion = MaterialTheme.motionScheme
    AnimatedVisibility(
        visible = isShown,
        modifier = modifier,
        enter = slideInVertically(motion.defaultSpatialSpec()) { it } + fadeIn(motion.defaultEffectsSpec()),
        exit = slideOutVertically(motion.defaultSpatialSpec()) { it } + fadeOut(motion.defaultEffectsSpec()),
    ) { bar() }
}

private fun openTransition(slide: FiniteAnimationSpec<IntOffset>, fade: FiniteAnimationSpec<Float>): ContentTransform =
    slideInHorizontally(slide) { it / SLIDE_SHARE } + fadeIn(fade) togetherWith
        slideOutHorizontally(slide) { -it / SLIDE_SHARE } + fadeOut(fade)

private fun closeTransition(slide: FiniteAnimationSpec<IntOffset>, fade: FiniteAnimationSpec<Float>): ContentTransform =
    slideInHorizontally(slide) { -it / SLIDE_SHARE } + fadeIn(fade) togetherWith
        slideOutHorizontally(slide) { it / SLIDE_SHARE } + fadeOut(fade)

private const val SLIDE_SHARE = 5

/** The bar with the space above and below it. */
private val BAR_HEIGHT = 88.dp
