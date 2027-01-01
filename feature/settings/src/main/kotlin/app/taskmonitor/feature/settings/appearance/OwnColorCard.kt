package app.taskmonitor.feature.settings.appearance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.base.designsystem.component.Unfolding
import app.base.designsystem.component.groupRowColors
import app.base.designsystem.theme.code
import app.base.designsystem.theme.rememberPreviewScheme
import app.base.settings.ThemeSettings
import app.taskmonitor.feature.settings.R

/** The user's own color as one more scheme. Once it is chosen the picker opens under it. */
@Composable
internal fun OwnColorCard(
    theme: ThemeSettings,
    onDraft: (ThemeSettings) -> Unit,
    onChange: (ThemeSettings) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isChosen = theme.usesOwnColor
    Column(modifier, Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        SegmentedListItem(
            selected = isChosen,
            onClick = { onChange(theme.withOwnColor(Color(theme.ownColor))) },
            shapes = ListItemDefaults.segmentedShapes(index = 0, count = if (isChosen) 3 else 1),
            modifier = Modifier.semantics { role = Role.RadioButton },
            leadingContent = {
                val scheme = rememberPreviewScheme(theme.withOwnColor(Color(theme.ownColor)).copy(dynamicColor = false))
                SchemePicture(scheme, isChosen, Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)))
            },
            supportingContent = { Text("#" + Color(theme.ownColor).toHex(), style = MaterialTheme.typography.bodyMedium.code) },
            colors = groupRowColors(),
        ) { Text(stringResource(R.string.settings_own_color)) }
        Unfolding(isChosen) {
            ColorPicker(
                color = Color(theme.ownColor),
                onPick = { onDraft(theme.withOwnColor(it)) },
                onPicked = { onChange(theme.withOwnColor(it)) },
            )
        }
    }
}

private fun ThemeSettings.withOwnColor(color: Color) = copy(seedColor = color.toArgb(), ownColor = color.toArgb())
