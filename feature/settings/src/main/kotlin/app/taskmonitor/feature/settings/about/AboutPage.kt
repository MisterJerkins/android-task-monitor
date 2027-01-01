package app.taskmonitor.feature.settings.about

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.base.designsystem.component.AppIcon
import app.base.designsystem.component.AppScaffold
import app.base.designsystem.component.BadgeShape
import app.base.designsystem.component.SegmentedGroup
import app.base.designsystem.component.item
import app.base.designsystem.component.toShape
import app.taskmonitor.feature.settings.R
import app.taskmonitor.feature.settings.page.Option
import app.taskmonitor.feature.settings.page.PageColumn
import app.taskmonitor.feature.settings.page.searchTarget
import app.base.designsystem.R as DesignR
import app.taskmonitor.core.ui.R as UiR

internal data class AppVersion(val name: String, val version: String)

@Composable
internal fun AboutPage(
    app: AppVersion,
    onOpenLicense: (License) -> Unit,
    onOpenLibraries: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val licenseTitle = stringResource(R.string.settings_app_license)
    val librariesTitle = stringResource(R.string.settings_libraries)
    val librariesCount = pluralStringResource(R.plurals.settings_libraries_count, libraries.size, libraries.size)
    val arrow = @Composable { AppIcon(DesignR.drawable.ic_chevron_right, contentDescription = null) }
    AppScaffold(stringResource(R.string.settings_about), onBack, modifier) { padding ->
        PageColumn(padding) {
            Header(app)
            SegmentedGroup(Modifier.searchTarget(listOf(Option.Libraries)).padding(top = 12.dp)) {
                item(licenseTitle, License.Gpl.title, DesignR.drawable.ic_license, trailing = arrow) { onOpenLicense(License.Gpl) }
                item(librariesTitle, librariesCount, DesignR.drawable.ic_code, trailing = arrow, onClick = onOpenLibraries)
            }
        }
    }
}

@Composable
private fun Header(app: AppVersion) = Column(
    modifier = Modifier.fillMaxWidth().padding(top = 32.dp, bottom = 20.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
) {
    Logo(Modifier.padding(bottom = 12.dp))
    Text(app.name, style = MaterialTheme.typography.headlineMediumEmphasized, textAlign = TextAlign.Center)
    Text(
        text = stringResource(R.string.settings_version, app.version),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

/** The icon of the app in the colors of the theme. As on the home screen, its edges lie outside of the shape. */
@Composable
private fun Logo(modifier: Modifier = Modifier) = Box(
    modifier = modifier.size(LOGO_SIZE).clip(BadgeShape.Check.toShape()).background(MaterialTheme.colorScheme.primaryContainer),
    contentAlignment = Alignment.Center,
) {
    AppIcon(
        icon = UiR.drawable.ui_logo,
        contentDescription = null,
        modifier = Modifier.requiredSize(LOGO_SIZE * 1.5f),
        tint = MaterialTheme.colorScheme.onPrimaryContainer,
    )
}

private val LOGO_SIZE = 112.dp

internal val Context.appInfo: AppVersion
    get() = AppVersion(applicationInfo.loadLabel(packageManager).toString(), versionName)

internal val Context.versionName: String
    get() = packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
