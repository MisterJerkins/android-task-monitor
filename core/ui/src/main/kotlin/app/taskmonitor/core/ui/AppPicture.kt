package app.taskmonitor.core.ui

import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.util.LruCache
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import app.base.common.IoDispatcher
import app.base.designsystem.component.BadgeShape
import app.base.designsystem.component.ShapeBadge
import app.taskmonitor.core.monitor.apps.AppInfo
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import app.base.designsystem.R as DesignR

/** Icons are drawn when a row needs them, a few at a time. The last ones stay in the memory. */
@Singleton
class AppPictures @Inject constructor(@ApplicationContext context: Context, @IoDispatcher io: CoroutineDispatcher) {

    /** An update may bring another icon. */
    private data class Key(val packageName: String, val updatedAt: Long, val side: Int)

    private val packages: PackageManager = context.packageManager
    private val drawing = io.limitedParallelism(PARALLEL)

    private val icons = object : LruCache<Key, ImageBitmap>(memoryFor(context)) {
        override fun sizeOf(key: Key, value: ImageBitmap): Int = value.width * value.height * BYTES_PER_PIXEL
    }

    /** The icon when it is at hand, so a row that comes back does not blink. */
    internal fun known(app: AppInfo, side: Int): ImageBitmap? = icons[keyOf(app, side)]

    internal suspend fun load(app: AppInfo, side: Int): ImageBitmap? = known(app, side) ?: withContext(drawing) {
        try {
            val icon = packages.getApplicationInfo(app.packageName, PackageManager.MATCH_UNINSTALLED_PACKAGES).loadIcon(packages)
            icon.toBitmap(side, side).asImageBitmap().also { icons.put(keyOf(app, side), it) }
        } catch (_: PackageManager.NameNotFoundException) {
            null
        }
    }

    private fun keyOf(app: AppInfo, side: Int) = Key(app.packageName, app.updatedAt, side)

    private companion object {
        const val PARALLEL = 2
        const val BYTES_PER_PIXEL = 4

        /** A sixteenth of what the app may have: enough for more than a hundred icons. */
        fun memoryFor(context: Context): Int = context.getSystemService(ActivityManager::class.java).memoryClass * 1024 * 1024 / 16
    }
}

/** Null in tests, where no apps are installed. */
val LocalAppPictures = staticCompositionLocalOf<AppPictures?> { null }

/** The icon of [app]. Programs without one get the [sign] of what they are. */
@Composable
fun AppPicture(app: AppInfo?, modifier: Modifier = Modifier, @DrawableRes sign: Int = DesignR.drawable.ic_android_fill, size: Dp = 40.dp) {
    val pictures = LocalAppPictures.current
    if (app == null || pictures == null) return Sign(sign, size, modifier)
    val side = with(LocalDensity.current) { size.roundToPx() }
    var icon by remember(app.packageName, app.updatedAt, side) { mutableStateOf(pictures.known(app, side)) }
    var isMissing by remember(app.packageName, app.updatedAt, side) { mutableStateOf(false) }
    if (icon == null) {
        LaunchedEffect(app.packageName, app.updatedAt, side) {
            icon = pictures.load(app, side)
            isMissing = icon == null
        }
    }
    val shown = icon
    when {
        shown != null -> Image(shown, contentDescription = null, modifier.size(size))
        isMissing -> Sign(sign, size, modifier)
        else -> Box(modifier.size(size))
    }
}

@Composable
private fun Sign(@DrawableRes icon: Int, size: Dp, modifier: Modifier) = ShapeBadge(
    icon = icon,
    shape = BadgeShape.Neutral,
    containerColor = MaterialTheme.colorScheme.secondaryContainer,
    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    modifier = modifier,
    size = size,
)
