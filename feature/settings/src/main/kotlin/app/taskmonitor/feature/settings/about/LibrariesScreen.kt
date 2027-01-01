package app.taskmonitor.feature.settings.about

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.base.designsystem.component.AppScaffold
import app.base.designsystem.component.SegmentedGroup
import app.base.designsystem.component.item
import app.base.designsystem.theme.code
import app.taskmonitor.core.navigation.LocalNavigator
import app.taskmonitor.feature.settings.LicenseKey
import app.taskmonitor.feature.settings.R
import app.taskmonitor.feature.settings.page.PageColumn
import app.taskmonitor.feature.settings.page.PageList
import app.taskmonitor.feature.settings.page.paddingExceptBottom
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import app.base.designsystem.R as DesignR

@Composable
internal fun LibrariesScreen() {
    val navigator = LocalNavigator.current
    LibrariesPage(onOpenLicense = { navigator.open(LicenseKey(it)) }, onBack = navigator::back)
}

@Composable
internal fun LibrariesPage(onOpenLicense: (License) -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val licenseText = stringResource(R.string.settings_license_text)
    AppScaffold(stringResource(R.string.settings_libraries), onBack, modifier) { padding ->
        PageColumn(padding) {
            libraries.groupBy(Library::license).toSortedMap().forEach { (license, parts) ->
                SegmentedGroup(title = license.title) {
                    parts.forEach { item(it.name, it.copyright) }
                    item(licenseText, icon = DesignR.drawable.ic_license) { onOpenLicense(license) }
                }
            }
        }
    }
}

@Composable
internal fun LicenseScreen(license: License) {
    val resources = LocalResources.current
    val paragraphs by produceState(emptyList<String>(), license) {
        value = withContext(Dispatchers.IO) { license.readText(resources).toParagraphs() }
    }
    LicensePage(license, paragraphs, onBack = LocalNavigator.current::back)
}

/** The text of a license is always English and reads from left to right. */
@Composable
internal fun LicensePage(license: License, paragraphs: List<String>, onBack: () -> Unit, modifier: Modifier = Modifier) {
    AppScaffold(license.title, onBack, modifier) { padding ->
        val style = MaterialTheme.typography.bodySmall.code.copy(textAlign = TextAlign.Left)
        SelectionContainer(Modifier.paddingExceptBottom(padding)) {
            PageList(spacing = 12.dp, bottom = padding.calculateBottomPadding()) {
                items(paragraphs) { Text(it, Modifier.fillMaxWidth(), style = style) }
            }
        }
    }
}

/** The files are wrapped at a fixed width. Joined into paragraphs they fit any screen. */
internal fun String.toParagraphs(): List<String> =
    split(Regex("\n\\s*\n")).map { it.trim().replace(Regex("\\s*\n\\s*"), " ") }.filter(String::isNotEmpty)
