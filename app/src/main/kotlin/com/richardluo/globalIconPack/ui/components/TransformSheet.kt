package com.richardluo.globalIconPack.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animate
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.FilterCenterFocus
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import com.richardluo.globalIconPack.R
import com.richardluo.globalIconPack.iconPack.model.IconTransform
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.launch

private fun Float.toShortText() = (if (this % 1 == 0f) "%.0f" else "%.1f").format(this)

fun rotationToText(degrees: Float) = degrees.toShortText() + "°"

fun textToRotation(text: String) = textToScale(text.replace("°", ""))

fun offsetToText(percent: Float) = percent.toShortText() + "%"

fun textToOffset(text: String) = textToScale(text.replace("%", ""))

private val ANGLES = listOf(0f, 45f, 90f, 135f, 180f, -135f, -90f, -45f)

private val transformSaver =
  listSaver<IconTransform, Float>(
    save = { listOf(it.scale, it.rotation, it.offsetX, it.offsetY) },
    restore = { IconTransform(it[0], it[1], it[2], it[3]) },
  )

/**
 * Edits the [IconTransform] of a single app. Nothing is saved before the user taps Save.
 *
 * The gestures of [ModalBottomSheet] are off: they work on the whole sheet, and closing can't be
 * refused at the end of a drag only. The handle has its own instead.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransformSheet(
  label: String,
  saved: IconTransform,
  renderPreview: suspend (IconTransform) -> ImageBitmap,
  onSave: (IconTransform) -> Unit,
  onClose: () -> Unit,
) {
  val scope = rememberCoroutineScope()
  val sheetState =
    rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))
  var draft by rememberSaveable(stateSaver = transformSaver) { mutableStateOf(saved) }
  var askDiscard by rememberSaveable { mutableStateOf(false) }
  var dragOffset by remember { mutableFloatStateOf(0f) }

  fun close() {
    scope.launch { sheetState.hide() }.invokeOnCompletion { onClose() }
  }

  fun springBack() {
    scope.launch { animate(dragOffset, 0f) { value, _ -> dragOffset = value } }
  }

  fun requestClose() {
    if (draft == saved) close()
    else {
      springBack()
      askDiscard = true
    }
  }

  ModalBottomSheet(
    onDismissRequest = onClose,
    modifier = Modifier.graphicsLayer { translationY = dragOffset },
    sheetState = sheetState,
    sheetGesturesEnabled = false,
    dragHandle = null,
    properties =
      ModalBottomSheetProperties(
        shouldDismissOnBackPress = false,
        shouldDismissOnClickOutside = false,
      ),
  ) {
    BackHandler { requestClose() }

    Column(Modifier.fillMaxHeight()) {
      val closeDistance = with(LocalDensity.current) { 120.dp.toPx() }
      val closeVelocity = with(LocalDensity.current) { 800.dp.toPx() }
      Box(
        Modifier.fillMaxWidth()
          .draggable(
            rememberDraggableState { dragOffset = (dragOffset + it).coerceAtLeast(0f) },
            Orientation.Vertical,
            onDragStopped = { velocity ->
              if (velocity > closeVelocity || dragOffset > closeDistance && velocity >= 0f)
                requestClose()
              else springBack()
            },
          )
          .clickable(onClickLabel = stringResource(R.string.transform_close)) { requestClose() },
        contentAlignment = Alignment.Center,
      ) {
        BottomSheetDefaults.DragHandle()
      }

      Row(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(stringResource(R.string.transform_title), style = MaterialTheme.typography.titleLarge)
        OneLineText(
          label,
          style = MaterialTheme.typography.bodyLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
        val freeHeight = maxHeight - PANEL_HEIGHT - 48.dp
        // On a low screen the tabs scroll next to the preview, so that it stays in sight
        if (freeHeight < 144.dp && maxWidth >= 480.dp)
          Row(verticalAlignment = Alignment.CenterVertically) {
            Preview(
              draft,
              renderPreview,
              label,
              Modifier.padding(16.dp)
                .size((this@BoxWithConstraints.maxHeight - 32.dp).coerceIn(80.dp, 200.dp)),
            )
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
              TransformTabs(draft) { draft = it }
            }
          }
        else {
          val previewHeight = freeHeight.coerceIn(144.dp, 360.dp)
          Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
            Box(
              Modifier.fillMaxWidth().heightIn(min = previewHeight),
              contentAlignment = Alignment.Center,
            ) {
              Preview(draft, renderPreview, label, Modifier.size(previewHeight - 32.dp))
            }
            TransformTabs(draft) { draft = it }
          }
        }
      }

      Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        TextButton(
          onClick = { draft = IconTransform.NONE },
          enabled = draft != IconTransform.NONE,
        ) {
          Text(stringResource(R.string.transform_reset))
        }
        Spacer(Modifier.weight(1f))
        TextButton(onClick = ::requestClose) { Text(stringResource(android.R.string.cancel)) }
        Button(
          onClick = {
            onSave(draft)
            close()
          },
          enabled = draft != saved,
        ) {
          Text(stringResource(R.string.transform_save))
        }
      }
    }

    if (askDiscard)
      AlertDialog(
        title = { Text(stringResource(R.string.transform_discard_title)) },
        text = { Text(stringResource(R.string.transform_discard_summary)) },
        onDismissRequest = { askDiscard = false },
        confirmButton = {
          TextButton(
            onClick = {
              askDiscard = false
              close()
            }
          ) {
            Text(stringResource(R.string.transform_discard))
          }
        },
        dismissButton = {
          TextButton(onClick = { askDiscard = false }) {
            Text(stringResource(R.string.transform_keepEditing))
          }
        },
      )
  }
}

/** Of the tallest tab, so that the preview has the same size in all of them */
private val PANEL_HEIGHT = 272.dp

@Composable
private fun Preview(
  transform: IconTransform,
  render: suspend (IconTransform) -> ImageBitmap,
  label: String,
  modifier: Modifier,
) {
  val currentTransform by rememberUpdatedState(transform)
  val currentRender by rememberUpdatedState(render)
  var image by remember { mutableStateOf<ImageBitmap?>(null) }
  // Finishes the running picture and then draws the latest value. Starting over with every step would
  // show nothing while a slider is moving.
  LaunchedEffect(Unit) {
    snapshotFlow { currentTransform }.conflate().collect { image = currentRender(it) }
  }
  // The frame shows where the icon ends
  Box(
    modifier
      .background(MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.shapes.extraLarge)
      .padding(16.dp)
  ) {
    image?.let { Image(it, label, Modifier.matchParentSize()) }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TransformTabs(transform: IconTransform, onChange: (IconTransform) -> Unit) {
  var tab by rememberSaveable { mutableIntStateOf(0) }
  val current by rememberUpdatedState(transform)

  SecondaryTabRow(tab, containerColor = Color.Transparent) {
    listOf(R.string.transform_scale, R.string.transform_rotation, R.string.transform_offset)
      .forEachIndexed { index, title ->
        Tab(tab == index, { tab = index }, text = { Text(stringResource(title)) })
      }
  }
  Column(
    Modifier.fillMaxWidth().heightIn(min = PANEL_HEIGHT).padding(8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    when (tab) {
      0 ->
        SliderRow(
          stringResource(R.string.transform_scale_value),
          transform.scale,
          IconTransform.SCALE_RANGE,
          IconTransform.SCALE_STEP,
          IconTransform::roundScale,
          ::scaleToText,
          { IconTransform.roundScale(textToScale(it)).coerceIn(IconTransform.SCALE_RANGE) },
          stringResource(R.string.scale_decrease),
          stringResource(R.string.scale_increase),
        ) {
          onChange(current.copy(scale = it))
        }
      1 -> {
        SliderRow(
          stringResource(R.string.transform_rotation_value),
          transform.rotation,
          IconTransform.ROTATION_RANGE,
          IconTransform.ROTATION_STEP,
          { it.roundToInt().toFloat() },
          ::rotationToText,
          { IconTransform.normalizeRotation(textToRotation(it)) },
          stringResource(R.string.transform_rotation_decrease),
          stringResource(R.string.transform_rotation_increase),
        ) {
          onChange(current.copy(rotation = it))
        }
        FlowRow(
          Modifier.fillMaxWidth().padding(horizontal = 12.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          maxItemsInEachRow = 4,
        ) {
          ANGLES.forEach { angle ->
            FilterChip(
              // The slider can end at both sides of the same angle
              selected = transform.rotation == angle || angle == 180f && transform.rotation == -180f,
              onClick = { onChange(current.copy(rotation = angle)) },
              label = {
                Text(rotationToText(angle), Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
              },
              modifier = Modifier.weight(1f),
            )
          }
        }
      }
      else -> OffsetPanel(transform) { x, y -> onChange(current.copy(offsetX = x, offsetY = y)) }
    }
  }
}

@Composable
private fun OffsetPanel(transform: IconTransform, onChange: (Float, Float) -> Unit) {
  val current by rememberUpdatedState(transform)
  val parse = { text: String -> IconTransform.roundOffset(textToOffset(text)) }

  Row(Modifier.fillMaxWidth()) {
    ValueRow(
      stringResource(R.string.transform_offset_x),
      offsetToText(transform.offsetX),
      parse,
      Modifier.weight(1f),
    ) {
      onChange(it, current.offsetY)
    }
    ValueRow(
      stringResource(R.string.transform_offset_y),
      offsetToText(transform.offsetY),
      parse,
      Modifier.weight(1f),
    ) {
      onChange(current.offsetX, it)
    }
  }

  @Composable
  fun Arrow(
    icon: ImageVector,
    description: Int,
    x: Int,
    y: Int,
  ) {
    fun next(value: Float, direction: Int) =
      IconTransform.roundOffset(value + direction * IconTransform.OFFSET_STEP)
    StepButton(
      icon,
      stringResource(description),
      next(transform.offsetX, x) != transform.offsetX ||
        next(transform.offsetY, y) != transform.offsetY,
      { onChange(next(current.offsetX, x), next(current.offsetY, y)) },
      Modifier.size(56.dp),
      IconButtonDefaults.filledTonalIconButtonColors(),
    )
  }

  // Left is left in every language
  CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
    Column(
      Modifier.fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(4.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Arrow(Icons.Outlined.KeyboardArrowUp, R.string.transform_offset_up, 0, -1)
      Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Arrow(
          Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
          R.string.transform_offset_left,
          -1,
          0,
        )
        IconButton(
          onClick = { onChange(0f, 0f) },
          modifier = Modifier.size(56.dp),
          enabled = transform.offsetX != 0f || transform.offsetY != 0f,
        ) {
          Icon(
            Icons.Outlined.FilterCenterFocus,
            stringResource(R.string.transform_offset_center),
          )
        }
        Arrow(
          Icons.AutoMirrored.Outlined.KeyboardArrowRight,
          R.string.transform_offset_right,
          1,
          0,
        )
      }
      Arrow(Icons.Outlined.KeyboardArrowDown, R.string.transform_offset_down, 0, 1)
    }
  }
}

/** A name and its value, which can be typed after a tap. */
@Composable
private fun ValueRow(
  title: String,
  value: String,
  textToValue: (String) -> Float,
  modifier: Modifier = Modifier,
  onChange: (Float) -> Unit,
) {
  val dialogState = remember { mutableStateOf(false) }
  Row(
    modifier.clickable { dialogState.value = true }.padding(horizontal = 12.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
    Text(value, style = MaterialTheme.typography.bodyLarge)
  }
  TextFieldDialog(
    dialogState,
    title = { Text(title) },
    initValue = value,
    // Number keyboards may have no minus
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
  ) {
    // Rounding fails if it is not a number
    runCatching { textToValue(it.toString()) }.getOrNull()?.let(onChange)
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SliderRow(
  title: String,
  value: Float,
  range: ClosedFloatingPointRange<Float>,
  step: Float,
  round: (Float) -> Float,
  valueToText: (Float) -> String,
  textToValue: (String) -> Float,
  decreaseLabel: String,
  increaseLabel: String,
  onChange: (Float) -> Unit,
) {
  val state = rememberSliderState(value = value, trackRange = range)
  // Typed, reset or picked from the chips
  LaunchedEffect(value) { if (state.value != value) state.value = value }

  ValueRow(title, valueToText(value), textToValue, Modifier.fillMaxWidth(), onChange)
  StepSlider(
    state,
    range,
    step,
    round,
    valueToText,
    decreaseLabel,
    increaseLabel,
    onValueChange = onChange,
  ) {}
}
