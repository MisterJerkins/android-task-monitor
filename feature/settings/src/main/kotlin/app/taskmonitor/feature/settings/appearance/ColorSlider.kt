package app.taskmonitor.feature.settings.appearance

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.base.designsystem.component.ValueSlider

/**
 * A slider over the colors it offers. The large handle shows the chosen one and at the ends it stands out of the track by a half.
 * It is the slider of Material inside, so touch, keyboard and TalkBack work as usual.
 */
@Composable
internal fun ColorSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    colors: List<Color>,
    handleColor: Color,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier,
) = ValueSlider(
    label = label,
    valueText = valueText,
    value = value,
    range = range,
    onValueChange = onValueChange,
    modifier = modifier,
    onValueChangeFinished = onValueChangeFinished,
    textInset = HANDLE_WIDTH / 2,
    thumb = { slider, _ -> Handle(handleColor, isDragging = slider.isDragging) },
    track = { Track(it, colors) },
)

@Composable
private fun Handle(color: Color, isDragging: Boolean) {
    val width by animateDpAsState(
        targetValue = if (isDragging) HANDLE_WIDTH * 0.75f else HANDLE_WIDTH,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "handle",
    )
    Box(
        Modifier.size(width, HANDLE_HEIGHT)
            .border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
            .padding(6.dp)
            .background(color, CircleShape),
    )
}

@Composable
private fun Track(state: SliderState, colors: List<Color>) {
    Spacer(Modifier.fillMaxWidth().height(TRACK_HEIGHT).drawBehind { drawTrack(state.coercedValueAsFraction, colors) })
}

/** Two rounded parts with a gap around the handle, as on other sliders of Material. */
private fun DrawScope.drawTrack(fraction: Float, colors: List<Color>) {
    val isRightToLeft = layoutDirection == LayoutDirection.Rtl
    val center = size.width * (if (isRightToLeft) 1 - fraction else fraction)
    val gap = (HANDLE_WIDTH / 2 + GAP).toPx()
    val outer = CornerRadius(size.height / 2)
    val inner = CornerRadius(INNER_CORNER.toPx())
    val parts = Path().apply {
        if (center - gap > 0) {
            addRoundRect(RoundRect(Rect(0f, 0f, center - gap, size.height), outer, inner, inner, outer))
        }
        if (center + gap < size.width) {
            addRoundRect(RoundRect(Rect(center + gap, 0f, size.width, size.height), inner, outer, outer, inner))
        }
    }
    drawPath(parts, Brush.horizontalGradient(if (isRightToLeft) colors.asReversed() else colors))
}

private val TRACK_HEIGHT = 40.dp
private val HANDLE_HEIGHT = 52.dp
private val HANDLE_WIDTH = 32.dp
private val GAP = 4.dp
private val INNER_CORNER = 4.dp
