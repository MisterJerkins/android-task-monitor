package app.taskmonitor.feature.settings.home

import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalResources
import androidx.navigation3.runtime.NavKey
import app.taskmonitor.feature.settings.OwnPageKey
import app.taskmonitor.feature.settings.page.Option

/**
 * Something the search can find.
 * @property words other names of the same thing
 * @property link the page it lies on, [key] opens that page at the right place
 */
internal data class SearchEntry(val title: String, val words: String, val link: PageLink, val key: NavKey = link.key)

@Composable
internal fun rememberSearchEntries(groups: List<LinkGroup>): List<SearchEntry> {
    val resources = LocalResources.current
    return remember(groups, resources) { groups.flatMap(LinkGroup::links).flatMap { it.entries(resources) } }
}

/** The page and its options. A page named like one of its own options is not repeated. */
private fun PageLink.entries(resources: Resources): List<SearchEntry> {
    val options = Option.entries.filter { key == OwnPageKey(it.page) }.map { option ->
        SearchEntry(resources.getString(option.title), resources.getString(option.words), link = this, OwnPageKey(option.page, option))
    }
    val page = SearchEntry(title, supporting, link = this).takeIf { options.none { option -> option.title == title } }
    return options + listOfNotNull(page)
}

/** Every word of [query] has to be found. Matches in titles go first, then in other names, then in names of pages. */
internal fun List<SearchEntry>.find(query: String): List<SearchEntry> {
    val wanted = query.toWords()
    if (wanted.isEmpty()) return emptyList()
    return mapNotNull { entry -> entry.distanceTo(wanted)?.let { distance -> distance to entry } }
        .sortedBy { (distance, _) -> distance }
        .map { (_, entry) -> entry }
}

private fun SearchEntry.distanceTo(wanted: List<String>): Int? {
    val sources = listOf(title, words, link.title).map(String::toWords)
    val distances = wanted.map { word -> sources.indexOfFirst { source -> source.any { it.isLike(word) } } }
    return if (distances.any { it < 0 }) null else distances.sum()
}

/** Endings of words change in Russian and in English: `секунду` finds `секунды`, `colors` finds `color`. */
private fun String.isLike(wanted: String): Boolean =
    startsWith(wanted) ||
        length >= MIN_STEM && wanted.startsWith(this) ||
        wanted.length - ENDING >= MIN_STEM && startsWith(wanted.dropLast(ENDING))

private fun String.toWords(): List<String> =
    lowercase().replace('ё', 'е').split(notLetters).filter(String::isNotEmpty)

private val notLetters = Regex("[^\\p{L}\\p{N}]+")
private const val MIN_STEM = 4
private const val ENDING = 2
