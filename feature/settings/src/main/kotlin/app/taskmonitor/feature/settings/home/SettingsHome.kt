package app.taskmonitor.feature.settings.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import app.base.designsystem.component.AppScaffold
import app.base.designsystem.component.NothingFound
import app.base.designsystem.component.SearchField
import app.base.designsystem.component.SegmentedGroup
import app.base.designsystem.component.groupRowColors
import app.taskmonitor.feature.settings.OwnPageKey
import app.taskmonitor.feature.settings.R
import app.taskmonitor.feature.settings.page.PageColumn
import app.taskmonitor.feature.settings.page.onlyBottom
import app.taskmonitor.feature.settings.page.paddingExceptBottom
import app.taskmonitor.feature.settings.page.pageWidth

/**
 * The list of pages with a search over every option.
 * @param opened the page shown beside the list
 */
@Composable
internal fun SettingsHome(
    groups: List<LinkGroup>,
    query: TextFieldState,
    opened: NavKey?,
    onOpen: (NavKey) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isSearching = query.text.isNotBlank()
    BackHandler(enabled = isSearching, onBack = query::clearText)
    AppScaffold(stringResource(R.string.settings_settings), onBack, modifier) { padding ->
        Column(Modifier.paddingExceptBottom(padding), horizontalAlignment = Alignment.CenterHorizontally) {
            SearchField(
                state = query,
                modifier = Modifier.pageWidth().padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
                placeholder = stringResource(R.string.settings_search_settings),
            )
            if (isSearching) {
                SearchResults(rememberSearchEntries(groups).find(query.text.toString()), query, padding.onlyBottom, onOpen)
            } else {
                PageColumn(padding.onlyBottom) {
                    groups.forEachIndexed { index, group ->
                        val gap = if (index == 0) 0.dp else 16.dp
                        Links(group, opened, onOpen, Modifier.padding(top = gap))
                    }
                }
            }
        }
    }
}

@Composable
private fun Links(group: LinkGroup, opened: NavKey?, onOpen: (NavKey) -> Unit, modifier: Modifier = Modifier) {
    SegmentedGroup(modifier) {
        group.links.forEach { link ->
            row { shapes -> LinkRow(link, shapes, isOpened = opened?.let { it.page == link.key.page }) { onOpen(link.key) } }
        }
    }
}

/** @param isOpened null where pages open over the list, so there is nothing to select */
@Composable
private fun LinkRow(link: PageLink, shapes: ListItemShapes, isOpened: Boolean?, onClick: () -> Unit) {
    val badge: @Composable () -> Unit = { LinkBadge(link, isSelected = isOpened == true) }
    val supporting: @Composable () -> Unit = { Text(link.supporting) }
    val colors = groupRowColors()
    if (isOpened == null) {
        SegmentedListItem(onClick, shapes, leadingContent = badge, supportingContent = supporting, colors = colors) { Text(link.title) }
    } else {
        SegmentedListItem(
            selected = isOpened,
            onClick = onClick,
            shapes = shapes,
            modifier = Modifier.semantics { role = Role.Tab },
            leadingContent = badge,
            supportingContent = supporting,
            colors = colors,
        ) { Text(link.title) }
    }
}

/** A page stays the same when another option on it is wanted. */
private val NavKey.page: Any get() = (this as? OwnPageKey)?.page ?: this

@Composable
private fun SearchResults(results: List<SearchEntry>, query: TextFieldState, padding: PaddingValues, onOpen: (NavKey) -> Unit) {
    if (results.isEmpty()) {
        NothingFound(
            title = stringResource(R.string.settings_nothing_found),
            query = query,
            modifier = Modifier.imePadding().padding(padding),
            text = stringResource(R.string.settings_nothing_found_advice),
        )
        return
    }
    PageColumn(padding) {
        SegmentedGroup {
            results.forEach { result ->
                row { shapes ->
                    SegmentedListItem(
                        onClick = { onOpen(result.key) },
                        shapes = shapes,
                        leadingContent = { LinkBadge(result.link) },
                        supportingContent = { Text(if (result.key == result.link.key) result.link.supporting else result.link.title) },
                        colors = groupRowColors(),
                    ) { Text(result.title) }
                }
            }
        }
    }
}
