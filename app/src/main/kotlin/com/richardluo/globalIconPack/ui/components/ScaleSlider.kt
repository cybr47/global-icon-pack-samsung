package com.richardluo.globalIconPack.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Label
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.richardluo.globalIconPack.R
import com.richardluo.globalIconPack.iconPack.model.IconTransform
import com.richardluo.globalIconPack.iconPack.model.IconTransform.Companion.SCALE_STEP
import com.richardluo.globalIconPack.iconPack.model.IconTransform.Companion.roundScale
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay

fun scaleToText(scale: Float) = "%.2f".format(scale)

/** Some languages write 0,85 */
fun textToScale(text: String) = text.trim().replace(',', '.').toFloat()

fun rotationToText(degrees: Float) =
  (if (degrees % 1 == 0f) "%.0f" else "%.1f").format(degrees) + "°"

fun textToRotation(text: String) = textToScale(text.replace("°", ""))

/** A slider for scales in steps of [SCALE_STEP]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScaleSlider(
  state: SliderState,
  range: ClosedFloatingPointRange<Float>,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  onValueChange: (Float) -> Unit = {},
  onValueChangeFinished: (Float) -> Unit,
) =
  StepSlider(
    state,
    range,
    SCALE_STEP,
    ::roundScale,
    ::scaleToText,
    stringResource(R.string.scale_decrease),
    stringResource(R.string.scale_increase),
    modifier,
    enabled,
    onValueChange,
    onValueChangeFinished,
  )

/**
 * A slider in steps of [step], with buttons for single steps. Holding a button repeats it.
 *
 * @param onValueChange called for every step while the user is moving
 * @param onValueChangeFinished called once at the end, the time to save the value
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StepSlider(
  state: SliderState,
  range: ClosedFloatingPointRange<Float>,
  step: Float,
  round: (Float) -> Float,
  valueToText: (Float) -> String,
  decreaseLabel: String,
  increaseLabel: String,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  onValueChange: (Float) -> Unit = {},
  onValueChangeFinished: (Float) -> Unit,
) {
  fun change(value: Float) {
    val rounded = round(value).coerceIn(range)
    if (rounded == state.value) return
    state.value = rounded
    onValueChange(rounded)
  }

  Row(modifier, verticalAlignment = Alignment.CenterVertically) {
    StepButton(
      Icons.Outlined.Remove,
      decreaseLabel,
      enabled && state.value > range.start,
      { change(state.value - step) },
    ) {
      onValueChangeFinished(state.value)
    }
    val interactionSource = remember { MutableInteractionSource() }
    Slider(
      state = state,
      modifier = Modifier.weight(1f),
      onValueChange = ::change,
      enabled = enabled,
      onValueChangeFinished = { onValueChangeFinished(state.value) },
      interactionSource = interactionSource,
      thumb = {
        Label(
          label = { PlainTooltip(content = { Text(valueToText(state.value)) }) },
          interactionSource = interactionSource,
          content =
            @Composable {
              SliderDefaults.Thumb(
                interactionSource = interactionSource,
                colors = SliderDefaults.colors(),
                enabled = enabled,
              )
            },
        )
      },
    )
    StepButton(
      Icons.Outlined.Add,
      increaseLabel,
      enabled && state.value < range.endInclusive,
      { change(state.value + step) },
    ) {
      onValueChangeFinished(state.value)
    }
  }
}

@Composable
private fun StepButton(
  icon: ImageVector,
  description: String,
  enabled: Boolean,
  onStep: () -> Unit,
  onFinished: () -> Unit,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val pressed by interactionSource.collectIsPressedAsState()
  val currentOnStep by rememberUpdatedState(onStep)
  val currentOnFinished by rememberUpdatedState(onFinished)
  var repeated by remember { mutableStateOf(false) }

  LaunchedEffect(pressed) {
    if (pressed) {
      delay(400.milliseconds)
      repeated = true
      while (true) {
        currentOnStep()
        delay(60.milliseconds)
      }
    } else if (repeated) {
      repeated = false
      currentOnFinished()
    }
  }

  IconButton(
    onClick = {
      // Also called when a held button is released
      if (!repeated) {
        onStep()
        onFinished()
      }
    },
    enabled = enabled,
    interactionSource = interactionSource,
  ) {
    Icon(icon, description)
  }
}

/** Scale and rotation of a single app, below its icon and name. */
@Composable
fun AppTransformRows(
  transform: IconTransform,
  visible: Boolean = true,
  onChange: (IconTransform, Boolean) -> Unit,
) {
  AnimatedVisibility(visible) {
    Column {
      TransformRow(
        stringResource(R.string.appIconList_scale),
        transform.scale,
        IconTransform.SCALE_RANGE,
        SCALE_STEP,
        ::roundScale,
        ::scaleToText,
        { roundScale(textToScale(it)).coerceIn(IconTransform.SCALE_RANGE) },
        stringResource(R.string.scale_decrease),
        stringResource(R.string.scale_increase),
      ) { value, save ->
        onChange(transform.copy(scale = value), save)
      }
      TransformRow(
        stringResource(R.string.appIconList_rotation),
        transform.rotation,
        IconTransform.ROTATION_RANGE,
        IconTransform.ROTATION_STEP,
        { it.roundToInt().toFloat() },
        ::rotationToText,
        { IconTransform.normalizeRotation(textToRotation(it)) },
        stringResource(R.string.rotation_decrease),
        stringResource(R.string.rotation_increase),
      ) { value, save ->
        onChange(transform.copy(rotation = value), save)
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TransformRow(
  title: String,
  value: Float,
  range: ClosedFloatingPointRange<Float>,
  step: Float,
  round: (Float) -> Float,
  valueToText: (Float) -> String,
  textToValue: (String) -> Float,
  decreaseLabel: String,
  increaseLabel: String,
  onChange: (Float, Boolean) -> Unit,
) {
  val dialogState = remember { mutableStateOf(false) }
  val state = rememberSliderState(value = value, trackRange = range)
  // Typed, or reset from the menu
  LaunchedEffect(value) { if (state.value != value) state.value = value }

  Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
    Row(
      Modifier.fillMaxWidth()
        .clickable { dialogState.value = true }
        .padding(horizontal = 12.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
      Text(valueToText(value), style = MaterialTheme.typography.bodyLarge)
    }
    StepSlider(
      state,
      range,
      step,
      round,
      valueToText,
      decreaseLabel,
      increaseLabel,
      onValueChange = { onChange(it, false) },
    ) {
      onChange(it, true)
    }
  }

  TextFieldDialog(
    dialogState,
    title = { Text(title) },
    initValue = valueToText(value),
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
  ) {
    // Rounding fails if it is not a number
    runCatching { textToValue(it.toString()) }.getOrNull()?.let { value -> onChange(value, true) }
  }
}
