package app.taskmonitor.feature.settings.appearance

import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import app.base.designsystem.component.AppIcon
import app.base.designsystem.component.BadgeShape
import app.base.designsystem.component.toShape
import app.base.designsystem.theme.rememberPreviewScheme
import app.base.designsystem.theme.rowContainer
import app.base.settings.SeedColors
import app.base.settings.ThemeSettings
import app.taskmonitor.feature.settings.R
import app.base.designsystem.R as DesignR

/** Ready schemes drawn in the current brightness, style and contrast: what is on the card is what the app gets. */
@Composable
internal fun SchemeCards(theme: ThemeSettings, onSelect: (seed: Int) -> Unit, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxWidth().selectableGroup()) {
        val columns = columnsFor(maxWidth, LocalDensity.current.fontScale)
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SeedColors.all.chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(CARD_GAP)) {
                    row.forEach { seed ->
                        SchemeCard(
                            theme = theme.copy(dynamicColor = false, seedColor = seed),
                            isSelected = seed == theme.seedColor && !theme.usesOwnColor,
                            onClick = { onSelect(seed) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

/** Eight cards make even rows only with these numbers. The longest name decides how narrow a card can be. */
private fun columnsFor(width: Dp, fontScale: Float): Int {
    val minWidth = maxOf(MIN_CARD_WIDTH, LONGEST_NAME * fontScale)
    return listOf(8, 4).firstOrNull { count -> (width - CARD_GAP * (count - 1)) / count >= minWidth } ?: 2
}

@Composable
private fun SchemeCard(theme: ThemeSettings, isSelected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val corner by animateDpAsState(if (isSelected) 28.dp else 20.dp, MaterialTheme.motionScheme.fastSpatialSpec(), label = "corner")
    val shape = RoundedCornerShape(corner.coerceAtLeast(0.dp))
    Column(
        modifier = modifier.clip(shape).selectable(isSelected, role = Role.RadioButton, onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(1f)
                .border(3.dp, if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent, shape)
                .padding(if (isSelected) 6.dp else 0.dp),
        ) {
            SchemePicture(rememberPreviewScheme(theme), isSelected, Modifier.fillMaxSize().clip(RoundedCornerShape(20.dp)))
        }
        Text(
            text = stringResource(schemeName(theme.seedColor)),
            modifier = Modifier.padding(bottom = 4.dp),
            style = with(MaterialTheme.typography) { if (isSelected) labelMediumEmphasized else labelMedium },
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Main roles of a scheme as one picture: the container color, rows, the third accent and the main color with its check mark. */
@Composable
internal fun SchemePicture(scheme: ColorScheme, isSelected: Boolean, modifier: Modifier = Modifier) {
    val main = blended(scheme.primary)
    val onMain = blended(scheme.onPrimary)
    val row = blended(scheme.rowContainer)
    val accent = blended(scheme.tertiaryContainer)
    val check by animateFloatAsState(if (isSelected) 1f else 0f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "check")
    BoxWithConstraints(modifier.background(blended(scheme.primaryContainer)), Alignment.Center) {
        val side = minOf(maxWidth, maxHeight)
        Box(Modifier.offset(side * 0.27f, side * 0.27f).size(side * 0.64f).background(accent, CircleShape))
        Box(Modifier.offset(side * -0.3f, side * -0.3f).size(side * 0.18f).background(row, CircleShape))
        Box(Modifier.size(side * 0.6f).clip(BadgeShape.Check.toShape()).background(main), Alignment.Center) {
            AppIcon(
                icon = DesignR.drawable.ic_check,
                contentDescription = null,
                modifier = Modifier.size(side * 0.3f).graphicsLayer {
                    alpha = check.coerceIn(0f, 1f)
                    scaleX = check
                    scaleY = check
                },
                tint = onMain,
            )
        }
    }
}

/** Another style or contrast changes all cards at once, softly. */
@Composable
private fun blended(color: Color): Color = animateColorAsState(color, MaterialTheme.motionScheme.slowEffectsSpec(), label = "role").value

/** The ready colors have names, any other one is the user's own. */
@StringRes
internal fun schemeName(seed: Int): Int = SchemeNames.getOrElse(SeedColors.all.indexOf(seed)) { R.string.settings_own_color }

/** In the order of [SeedColors.all]. */
private val SchemeNames = listOf(
    R.string.settings_scheme_ocean, R.string.settings_scheme_lagoon, R.string.settings_scheme_forest, R.string.settings_scheme_honey,
    R.string.settings_scheme_clay, R.string.settings_scheme_rose, R.string.settings_scheme_plum, R.string.settings_scheme_iris,
)

internal val ThemeSettings.usesOwnColor: Boolean get() = seedColor == ownColor

private val CARD_GAP = 8.dp
private val MIN_CARD_WIDTH = 64.dp
private val LONGEST_NAME = 42.dp
