package com.richardluo.globalIconPack.ui.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Label
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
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
import com.richardluo.globalIconPack.R
import com.richardluo.globalIconPack.iconPack.model.IconTransform.Companion.SCALE_STEP
import com.richardluo.globalIconPack.iconPack.model.IconTransform.Companion.roundScale
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay

fun scaleToText(scale: Float) = "%.2f".format(scale)

/** Some languages write 0,85 */
fun textToScale(text: String) = text.trim().replace(',', '.').toFloat()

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

/** A button for a single step. Holding it repeats the step, [onFinished] is called once at the end. */
@Composable
fun StepButton(
  icon: ImageVector,
  description: String,
  enabled: Boolean,
  onStep: () -> Unit,
  modifier: Modifier = Modifier,
  colors: IconButtonColors = IconButtonDefaults.iconButtonColors(),
  onFinished: () -> Unit = {},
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
    modifier = modifier,
    enabled = enabled,
    colors = colors,
    interactionSource = interactionSource,
  ) {
    Icon(icon, description)
  }
}
