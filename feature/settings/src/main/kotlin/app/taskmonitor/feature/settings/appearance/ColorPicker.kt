package app.taskmonitor.feature.settings.appearance

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.base.designsystem.component.InputField
import app.base.designsystem.component.LocalFieldShape
import app.base.designsystem.theme.SeedTint
import app.base.designsystem.theme.code
import app.base.designsystem.theme.rowContainer
import app.taskmonitor.feature.settings.R
import kotlin.math.roundToInt

/** Where the sliders stand. Turning a color into a tint and back is not exact, so they move only when someone else changed it. */
private class PickedTint(color: Color) {
    var color by mutableStateOf(color)
        private set
    var tint by mutableStateOf(SeedTint.of(color))
        private set

    fun follow(other: Color) {
        if (other == color) return
        color = other
        tint = SeedTint.of(other)
    }

    fun move(other: SeedTint) {
        tint = other
        color = other.toColor()
    }
}

/**
 * Goes from edge to edge of its card, because the sliders need the whole width.
 * @param onPick called while the finger moves, [onPicked] after it
 */
@Composable
internal fun ColorPicker(color: Color, onPick: (Color) -> Unit, onPicked: (Color) -> Unit, modifier: Modifier = Modifier) {
    val picked = remember { PickedTint(color) }
    LaunchedEffect(color) { picked.follow(color) }
    val tint = picked.tint
    val move = { other: SeedTint ->
        picked.move(other)
        onPick(picked.color)
    }
    Column(modifier, Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        Surface(shape = partOfCard(1), color = MaterialTheme.colorScheme.rowContainer) {
            Column(Modifier.padding(vertical = 16.dp), Arrangement.spacedBy(12.dp)) {
                ColorSlider(
                    label = stringResource(R.string.settings_hue),
                    valueText = stringResource(hueName(tint.hue)),
                    value = tint.hue,
                    range = 0f..360f,
                    colors = rainbow,
                    handleColor = picked.color,
                    onValueChange = { move(tint.copy(hue = it)) },
                    onValueChangeFinished = { onPicked(picked.color) },
                )
                ColorSlider(
                    label = stringResource(R.string.settings_saturation),
                    valueText = stringResource(R.string.settings_percent, (tint.saturation * 100).roundToInt()),
                    value = tint.saturation,
                    range = 0f..1f,
                    colors = remember(tint.hue) { List(SATURATION_STOPS) { SeedTint(tint.hue, it / (SATURATION_STOPS - 1f)).toColor() } },
                    handleColor = picked.color,
                    onValueChange = { move(tint.copy(saturation = it)) },
                    onValueChangeFinished = { onPicked(picked.color) },
                )
            }
        }
        CompositionLocalProvider(LocalFieldShape provides partOfCard(2)) { HexField(picked.color, onPicked) }
    }
}

/** The card with the name of the scheme is the first part. */
@Composable
private fun partOfCard(index: Int) = ListItemDefaults.segmentedShapes(index, count = 3).shape

/** Applies a color as soon as it is complete. An unfinished one is explained when the user leaves the field. */
@Composable
private fun HexField(color: Color, onEnter: (Color) -> Unit, modifier: Modifier = Modifier) {
    val field = rememberTextFieldState(color.toHex())
    val focus = LocalFocusManager.current
    var isFocused by remember { mutableStateOf(false) }
    val current by rememberUpdatedState(color)
    val enter by rememberUpdatedState(onEnter)
    val isWrong = !isFocused && field.text.length != FULL_LENGTH
    LaunchedEffect(color) {
        if (parseHexColor(field.text.toString()) != color) field.setTextAndPlaceCursorAtEnd(color.toHex())
    }
    LaunchedEffect(field) {
        snapshotFlow { field.text.toString() }.collect { text ->
            val entered = text.takeIf { it.length == FULL_LENGTH }?.let(::parseHexColor)
            if (entered != null && entered != current) enter(entered)
        }
    }
    InputField(
        state = field,
        modifier = modifier.onFocusChanged { isFocused = it.isFocused },
        textStyle = LocalTextStyle.current.code,
        label = stringResource(R.string.settings_color_code),
        prefix = "#",
        error = if (isWrong) stringResource(R.string.settings_color_code_error) else null,
        hint = stringResource(R.string.settings_color_code_hint),
        inputTransformation = HexInput,
        keyboardOptions = hexKeyboard,
        onDone = {
            parseHexColor(field.text.toString())?.let { short -> field.setTextAndPlaceCursorAtEnd(short.toHex()) }
            focus.clearFocus()
        },
    )
}

private val hexKeyboard = KeyboardOptions(
    capitalization = KeyboardCapitalization.Characters,
    autoCorrectEnabled = false,
    keyboardType = KeyboardType.Ascii,
    imeAction = ImeAction.Done,
)

/** Lets TalkBack name the color instead of reading degrees. */
@StringRes
private fun hueName(hue: Float): Int = hueNames.last { (from, _) -> hue >= from }.second

private val hueNames = listOf(
    0f to R.string.settings_hue_pink,
    12f to R.string.settings_hue_red,
    40f to R.string.settings_hue_orange,
    75f to R.string.settings_hue_yellow,
    115f to R.string.settings_hue_green,
    165f to R.string.settings_hue_teal,
    215f to R.string.settings_hue_blue,
    285f to R.string.settings_hue_purple,
    335f to R.string.settings_hue_pink,
)

private const val SATURATION_STOPS = 5
private val rainbow = List(37) { SeedTint(hue = it * 10f, saturation = 1f).toColor() }
