package com.richardluo.globalIconPack.ui.components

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
import com.richardluo.globalIconPack.iconPack.model.APP_SCALE_RANGE
import com.richardluo.globalIconPack.iconPack.model.SCALE_STEP
import com.richardluo.globalIconPack.iconPack.model.roundScale
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay

fun scaleToText(scale: Float) = "%.2f".format(scale)

/** Some languages write 0,85 */
fun textToScale(text: String) = text.trim().replace(',', '.').toFloat()

/**
 * A slider for scales in steps of [SCALE_STEP], with buttons for single steps. Holding a button repeats
 * it.
 *
 * @param onValueChange called for every step while the user is moving
 * @param onValueChangeFinished called once at the end, the time to save the value
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScaleSlider(
  state: SliderState,
  range: ClosedFloatingPointRange<Float>,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  onValueChange: (Float) -> Unit = {},
  onValueChangeFinished: (Float) -> Unit,
) {
  fun change(value: Float) {
    val rounded = roundScale(value).coerceIn(range)
    if (rounded == state.value) return
    state.value = rounded
    onValueChange(rounded)
  }

  Row(modifier, verticalAlignment = Alignment.CenterVertically) {
    StepButton(
      Icons.Outlined.Remove,
      stringResource(R.string.scale_decrease),
      enabled && state.value > range.start,
      { change(state.value - SCALE_STEP) },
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
          label = { PlainTooltip(content = { Text(scaleToText(state.value)) }) },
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
      stringResource(R.string.scale_increase),
      enabled && state.value < range.endInclusive,
      { change(state.value + SCALE_STEP) },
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

/** The scale of a single app, below its icon and name. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppScaleRow(scale: Float, modifier: Modifier = Modifier, onChange: (Float, Boolean) -> Unit) {
  val dialogState = remember { mutableStateOf(false) }
  val state = rememberSliderState(value = scale, trackRange = APP_SCALE_RANGE)
  // Reset from the menu
  LaunchedEffect(scale) { if (state.value != scale) state.value = scale }

  Column(modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
    Row(
      Modifier.fillMaxWidth()
        .clickable { dialogState.value = true }
        .padding(horizontal = 12.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        stringResource(R.string.appIconList_scale),
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.weight(1f),
      )
      Text(scaleToText(scale), style = MaterialTheme.typography.bodyLarge)
    }
    ScaleSlider(state, APP_SCALE_RANGE, onValueChange = { onChange(it, false) }) {
      onChange(it, true)
    }
  }

  TextFieldDialog(
    dialogState,
    title = { Text(stringResource(R.string.appIconList_scale)) },
    initValue = scaleToText(scale),
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
  ) {
    runCatching { textToScale(it.toString()) }
      .getOrNull()
      ?.takeIf { value -> value.isFinite() }
      ?.let { value -> onChange(roundScale(value).coerceIn(APP_SCALE_RANGE), true) }
  }
}
