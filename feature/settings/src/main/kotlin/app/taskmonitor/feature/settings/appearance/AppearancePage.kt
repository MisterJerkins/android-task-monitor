package app.taskmonitor.feature.settings.appearance

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.base.common.PhoneMaker
import app.base.designsystem.component.AppScaffold
import app.base.designsystem.component.Choice
import app.base.designsystem.component.ChoiceGroup
import app.base.designsystem.component.GroupTitle
import app.base.designsystem.component.SegmentedGroup
import app.base.designsystem.component.Unfolding
import app.base.designsystem.component.switch
import app.base.designsystem.theme.PrepareSchemes
import app.base.designsystem.theme.hidesWallpaperColors
import app.base.designsystem.theme.supportsWallpaperColors
import app.base.settings.ContrastLevel
import app.base.settings.SchemeStyle
import app.base.settings.SeedColors
import app.base.settings.ThemeMode
import app.base.settings.ThemeSettings
import app.taskmonitor.feature.settings.R
import app.taskmonitor.feature.settings.page.Option
import app.taskmonitor.feature.settings.page.PageColumn
import app.taskmonitor.feature.settings.page.PageNote
import app.taskmonitor.feature.settings.page.PageSection
import app.taskmonitor.feature.settings.page.onlyBottom
import app.taskmonitor.feature.settings.page.paddingExceptBottom
import app.taskmonitor.feature.settings.page.pageWidth
import app.base.designsystem.R as DesignR

/** Theme, colors and motion. The preview stays in sight wherever there is room for it. */
@Composable
internal fun AppearancePage(
    theme: ThemeSettings,
    onChange: (ThemeSettings) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    hasWallpaperColors: Boolean = supportsWallpaperColors,
) {
    // Runs ahead of the stored theme: while a color is being dragged only the preview follows it.
    var draft by remember(theme) { mutableStateOf(theme) }
    val options: @Composable ColumnScope.() -> Unit = {
        ThemeOptions(draft, hasWallpaperColors, onDraft = { draft = it }) { changed ->
            draft = changed
            onChange(changed)
        }
    }
    AppScaffold(stringResource(R.string.settings_appearance), onBack, modifier) { padding ->
        BoxWithConstraints(Modifier.fillMaxSize().paddingExceptBottom(padding)) {
            when (previewPlaceFor(maxWidth, maxHeight, LocalDensity.current.fontScale)) {
                PreviewPlace.Beside -> Row(Modifier.widthIn(max = 1180.dp)) {
                    PageColumn(padding.onlyBottom, Modifier.weight(1f), options)
                    ThemePreview(draft, Modifier.weight(1f).padding(end = 24.dp, top = 16.dp))
                }
                PreviewPlace.Pinned -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    ThemePreview(draft, Modifier.pageWidth().padding(horizontal = 16.dp))
                    PageColumn(padding.onlyBottom, content = options)
                }
                PreviewPlace.Scrolled -> PageColumn(padding.onlyBottom) {
                    ThemePreview(draft)
                    options()
                }
            }
        }
    }
}

private enum class PreviewPlace { Beside, Pinned, Scrolled }

private fun previewPlaceFor(width: Dp, height: Dp, fontScale: Float) = when {
    width >= 840.dp -> PreviewPlace.Beside
    height >= 640.dp && fontScale <= 1.3f -> PreviewPlace.Pinned
    else -> PreviewPlace.Scrolled
}

@Composable
private fun ColumnScope.ThemeOptions(
    theme: ThemeSettings,
    hasWallpaperColors: Boolean,
    onDraft: (ThemeSettings) -> Unit,
    onChange: (ThemeSettings) -> Unit,
) {
    PageSection(R.string.settings_theme, Option.Theme, Option.PureBlack) {
        ChoiceGroup(
            choices = listOf(
                Choice(ThemeMode.System, stringResource(R.string.settings_theme_system), DesignR.drawable.ic_brightness_auto),
                Choice(ThemeMode.Light, stringResource(R.string.settings_theme_light), DesignR.drawable.ic_light_mode),
                Choice(ThemeMode.Dark, stringResource(R.string.settings_theme_dark), DesignR.drawable.ic_dark_mode),
            ),
            selected = theme.mode,
            onSelect = { onChange(theme.copy(mode = it)) },
        )
        Unfolding(theme.mode != ThemeMode.Light) {
            val title = stringResource(R.string.settings_pure_black)
            val details = stringResource(R.string.settings_pure_black_details)
            SegmentedGroup(Modifier.padding(top = 12.dp)) {
                switch(title, theme.pureBlack, details) { onChange(theme.copy(pureBlack = it)) }
            }
        }
    }
    ColorOptions(theme, hasWallpaperColors, onDraft, onChange)
    PageSection(R.string.settings_contrast, Option.Contrast) {
        ChoiceGroup(
            choices = listOf(
                Choice(ContrastLevel.Standard, stringResource(R.string.settings_contrast_standard)),
                Choice(ContrastLevel.Medium, stringResource(R.string.settings_contrast_medium)),
                Choice(ContrastLevel.High, stringResource(R.string.settings_contrast_high)),
            ),
            selected = theme.contrast,
            onSelect = { onChange(theme.copy(contrast = it)) },
        )
    }
    PageSection(R.string.settings_motion, Option.LessMotion) {
        val title = stringResource(R.string.settings_less_motion)
        val details = stringResource(R.string.settings_less_motion_details)
        SegmentedGroup { switch(title, theme.lessMotion, details) { onChange(theme.copy(lessMotion = it)) } }
    }
}

@Composable
private fun ColorOptions(
    theme: ThemeSettings,
    hasWallpaperColors: Boolean,
    onDraft: (ThemeSettings) -> Unit,
    onChange: (ThemeSettings) -> Unit,
) {
    val needsScheme = !hasWallpaperColors || !theme.dynamicColor
    PageSection(R.string.settings_colors, Option.DynamicColor, Option.ReadySchemes, Option.OwnColor, Option.Style) {
        if (hasWallpaperColors) {
            val title = stringResource(R.string.settings_dynamic_color)
            val details = stringResource(R.string.settings_dynamic_color_details)
            SegmentedGroup { switch(title, theme.dynamicColor, details) { onChange(theme.copy(dynamicColor = it)) } }
        } else {
            val isHidden = PhoneMaker.current.hidesWallpaperColors
            PageNote(stringResource(if (isHidden) R.string.settings_dynamic_color_hidden else R.string.settings_dynamic_color_unavailable))
        }
        if (!needsScheme) PrepareSchemes(theme, SeedColors.all + theme.ownColor)
        Unfolding(needsScheme) {
            SchemeCards(theme, { onChange(theme.copy(seedColor = it)) }, Modifier.padding(top = if (hasWallpaperColors) 16.dp else 8.dp))
            OwnColorCard(theme, onDraft, onChange, Modifier.padding(top = 12.dp))
            GroupTitle(stringResource(R.string.settings_scheme_style))
            StyleChoice(theme.style) { onChange(theme.copy(style = it)) }
        }
    }
}

@Composable
private fun StyleChoice(style: SchemeStyle, onSelect: (SchemeStyle) -> Unit) = ChoiceGroup(
    choices = listOf(
        Choice(SchemeStyle.TonalSpot, stringResource(R.string.settings_style_calm)),
        Choice(SchemeStyle.Vibrant, stringResource(R.string.settings_style_vibrant)),
        Choice(SchemeStyle.Expressive, stringResource(R.string.settings_style_playful)),
    ),
    selected = style,
    onSelect = onSelect,
)
