package app.taskmonitor.core.ui

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.lifecycle.lifecycleScope
import app.base.designsystem.theme.StoredTheme
import app.base.settings.AppLanguages
import app.base.settings.applyAppLanguage
import app.taskmonitor.core.privileged.PrivilegedAccess
import app.taskmonitor.core.settings.SettingsRepository
import javax.inject.Inject
import kotlinx.coroutines.launch

/** Window of the app: it speaks the chosen language and wears the chosen colors. Mark the real one with `@AndroidEntryPoint`. */
abstract class AppActivity : ComponentActivity() {

    @Inject lateinit var settings: SettingsRepository
    @Inject lateinit var languages: AppLanguages
    @Inject lateinit var privileged: PrivilegedAccess
    @Inject lateinit var pictures: AppPictures

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase)
        applyAppLanguage()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        lifecycleScope.launch { languages.changes.collect { recreate() } }
    }

    /** Root or Shizuku may have been turned off while the user was away. */
    override fun onStart() {
        super.onStart()
        lifecycleScope.launch { privileged.refresh() }
    }

    protected fun show(content: @Composable () -> Unit) = setContent {
        StoredTheme(settings) { CompositionLocalProvider(LocalAppPictures provides pictures, content = content) }
    }
}
