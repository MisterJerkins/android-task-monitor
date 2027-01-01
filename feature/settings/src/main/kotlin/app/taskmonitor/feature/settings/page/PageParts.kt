package app.taskmonitor.feature.settings.page

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import app.base.designsystem.component.GroupTitle
import app.base.designsystem.component.SettingsColumn

/** The parts of a page keep their distance themselves, see [PageSection]. */
@Composable
internal fun PageColumn(padding: PaddingValues, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) =
    SettingsColumn(padding, modifier, spacing = 0.dp, content)

/** A page with a long list. The space at the sides belongs to the list, so a finger scrolls it there too. */
@Composable
internal fun PageList(
    spacing: Dp,
    modifier: Modifier = Modifier,
    bottom: Dp = 0.dp,
    content: LazyListScope.() -> Unit,
) = BoxWithConstraints(modifier) {
    val sides = 16.dp + (maxWidth - PAGE_WIDTH).coerceAtLeast(0.dp) / 2
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = sides, end = sides, top = 8.dp, bottom = 16.dp + bottom),
        verticalArrangement = Arrangement.spacedBy(spacing),
        content = content,
    )
}

/** Lines longer than this are hard to read. */
internal fun Modifier.pageWidth(): Modifier = widthIn(max = PAGE_WIDTH).fillMaxWidth()

/** Keeps clear of the bars at the top and at the sides. The bottom one belongs to the content that scrolls under it. */
@Composable
internal fun Modifier.paddingExceptBottom(padding: PaddingValues): Modifier {
    val direction = LocalLayoutDirection.current
    return padding(
        start = padding.calculateStartPadding(direction),
        top = padding.calculateTopPadding(),
        end = padding.calculateEndPadding(direction),
    )
}

internal val PaddingValues.onlyBottom: PaddingValues get() = PaddingValues(bottom = calculateBottomPadding())

/** A titled part of a page. The search brings it into view when it holds one of [options]. */
@Composable
internal fun PageSection(
    @StringRes title: Int,
    vararg options: Option,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.searchTarget(options.toList())) {
        GroupTitle(stringResource(title))
        content()
    }
}

/** Explains the controls above it. */
@Composable
internal fun PageNote(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private val PAGE_WIDTH = 640.dp
