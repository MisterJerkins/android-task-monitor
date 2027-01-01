package app.taskmonitor.feature.settings.language

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.base.designsystem.component.AppScaffold
import app.base.designsystem.component.SegmentedGroup
import app.base.designsystem.component.choice
import app.base.settings.AppLanguage
import app.taskmonitor.feature.settings.R
import app.taskmonitor.feature.settings.page.Option
import app.taskmonitor.feature.settings.page.PageColumn
import app.taskmonitor.feature.settings.page.searchTarget

@Composable
internal fun LanguagePage(language: AppLanguage, onChoose: (AppLanguage) -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val choices = AppLanguage.entries.map { it to stringResource(it.title) }
    val systemDetails = stringResource(R.string.settings_language_system_details)
    AppScaffold(stringResource(R.string.settings_language), onBack, modifier) { padding ->
        PageColumn(padding) {
            SegmentedGroup(Modifier.searchTarget(listOf(Option.Language)).padding(top = 12.dp)) {
                choices.forEach { (choice, title) ->
                    choice(title, choice == language, systemDetails.takeIf { choice == AppLanguage.System }) { onChoose(choice) }
                }
            }
        }
    }
}

/** Every language calls itself by its own name. */
@get:StringRes
internal val AppLanguage.title: Int
    get() = when (this) {
        AppLanguage.System -> R.string.settings_language_system
        AppLanguage.English -> R.string.settings_language_english
        AppLanguage.Russian -> R.string.settings_language_russian
    }
