package app.taskmonitor.feature.settings.appearance

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.base.designsystem.component.BadgeShape
import app.base.designsystem.component.ChoiceChip
import app.base.designsystem.component.ShapeBadge
import app.base.designsystem.theme.PreviewTheme
import app.base.designsystem.theme.animated
import app.base.designsystem.theme.rememberPreviewScheme
import app.base.designsystem.theme.rowContainer
import app.base.designsystem.theme.screenContainer
import app.base.designsystem.theme.tabular
import app.base.settings.ThemeSettings
import app.taskmonitor.feature.settings.R
import app.base.designsystem.R as DesignR

/** A small sample screen in the colors of [theme]. */
@Composable
internal fun ThemePreview(theme: ThemeSettings, modifier: Modifier = Modifier) {
    val scheme = rememberPreviewScheme(theme).animated()
    val description = stringResource(R.string.settings_preview)
    PreviewTheme(scheme) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.extraLarge)
                .background(Brush.linearGradient(listOf(scheme.primaryContainer, scheme.tertiaryContainer)))
                .focusProperties { canFocus = false }
                .clearAndSetSemantics { contentDescription = description },
        ) { Miniature { Screen() } }
    }
}

/** Real sizes drawn smaller, so proportions are those of the screen. The font of the system would break them. */
@Composable
private fun Miniature(content: @Composable () -> Unit) {
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density * SCALE, fontScale = 1f), content = content)
}

@Composable
private fun Screen() = Column(
    modifier = Modifier.padding(16.dp).fillMaxWidth().clip(RoundedCornerShape(23.dp))
        .background(MaterialTheme.colorScheme.screenContainer).padding(12.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ChoiceChip("42%", selected = true, onClick = {}, icon = DesignR.drawable.ic_memory)
        ChoiceChip("3.1 GB", selected = false, onClick = {}, icon = DesignR.drawable.ic_memory_alt)
    }
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        ProcessLine(R.string.settings_preview_name, R.string.settings_preview_state, "18%", isSelected = true)
        ProcessLine(R.string.settings_preview_other_name, R.string.settings_preview_other_state, "6%", isSelected = false)
    }
}

@Composable
private fun ProcessLine(@StringRes name: Int, @StringRes state: Int, load: String, isSelected: Boolean) {
    val colors = MaterialTheme.colorScheme
    val container = if (isSelected) colors.secondaryContainer else colors.rowContainer
    val content = if (isSelected) colors.onSecondaryContainer else colors.onSurface
    Surface(shape = RoundedCornerShape(16.dp), color = container, contentColor = content) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isSelected) {
                ShapeBadge(DesignR.drawable.ic_check, BadgeShape.Check, colors.primary, colors.onPrimary)
            } else {
                ShapeBadge(DesignR.drawable.ic_photo_camera, BadgeShape.Check, colors.tertiaryContainer, colors.onTertiaryContainer)
            }
            Column(Modifier.weight(1f)) {
                Text(stringResource(name), style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                Text(stringResource(state), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, maxLines = 1)
            }
            Text(load, style = MaterialTheme.typography.titleMediumEmphasized.tabular)
        }
    }
}

private const val SCALE = 0.72f
