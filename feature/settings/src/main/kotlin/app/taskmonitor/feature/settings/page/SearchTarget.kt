package app.taskmonitor.feature.settings.page

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** The option the user came for from the search. */
internal val LocalSearchTarget = compositionLocalOf<Option?> { null }

/** Scrolls to the part of the page that holds the wanted option and outlines it for a moment. */
@Composable
internal fun Modifier.searchTarget(options: List<Option>): Modifier {
    val target = LocalSearchTarget.current
    if (target == null || target !in options) return this
    val requester = remember { BringIntoViewRequester() }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val margin = with(LocalDensity.current) { MARGIN.toPx() }
    val visibility = remember { Animatable(0f) }
    val spec = MaterialTheme.motionScheme.slowEffectsSpec<Float>()
    val color = MaterialTheme.colorScheme.primary
    LaunchedEffect(target) {
        requester.bringIntoView(Rect(0f, 0f, size.width.toFloat(), size.height + margin * 2))
        visibility.animateTo(1f, spec)
        delay(SHOWN_MILLIS)
        visibility.animateTo(0f, spec)
    }
    return bringIntoViewRequester(requester).onSizeChanged { size = it }.drawWithContent {
        drawContent()
        if (visibility.value > 0f) drawOutline(color, visibility.value)
    }
}

/** The title of a section keeps a distance above itself, so the line fits there and does not touch the section before. */
private fun DrawScope.drawOutline(color: Color, visibility: Float) {
    val margin = MARGIN.toPx()
    drawRoundRect(
        color = color,
        topLeft = Offset(-margin, margin),
        size = Size(size.width + margin * 2, size.height),
        cornerRadius = CornerRadius(22.dp.toPx()),
        alpha = visibility,
        style = Stroke(3.dp.toPx()),
    )
}

private val MARGIN = 6.dp
private const val SHOWN_MILLIS = 1200L
