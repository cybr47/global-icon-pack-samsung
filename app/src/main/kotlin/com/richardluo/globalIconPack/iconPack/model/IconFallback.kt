package com.richardluo.globalIconPack.iconPack.model

import android.graphics.drawable.Drawable
import com.richardluo.globalIconPack.utils.PathDrawable
import kotlin.collections.orEmpty

class IconFallback(
  val iconBacks: List<Drawable>,
  val iconUpons: List<Drawable>,
  val iconMasks: List<Drawable>,
  val iconScale: Float,
  val scaleOnlyForeground: Boolean,
  val backAsAdaptiveBack: Boolean,
  val nonAdaptiveScale: Float,
  val convertToAdaptive: Boolean,
  /** A shape was chosen, so the system must not cut adaptive icons to its own shape first. */
  val replaceSystemMask: Boolean,
) {
  constructor(
    fs: FallbackSettings,
    getIcon: (String) -> Drawable?,
    config: IconPackConfig,
  ) : this(
    config.shape?.let { listOf(PathDrawable(it, config.shapeColor)) }
      ?: fs.iconBacks.mapNotNull { getIcon(it) },
    if (config.enableUpon) fs.iconUpons.mapNotNull { getIcon(it) } else emptyList(),
    config.shape?.let { listOf(PathDrawable(it, fill = -1)) }
      ?: fs.iconMasks.mapNotNull { getIcon(it) },
    config.scale ?: fs.iconScale,
    config.scaleOnlyForeground,
    config.backAsAdaptiveBack,
    config.nonAdaptiveScale,
    config.convertToAdaptive,
    config.shape != null,
  )

  fun isEmpty() =
    iconBacks.isEmpty() &&
      iconUpons.isEmpty() &&
      iconMasks.isEmpty() &&
      iconScale == 1f &&
      !backAsAdaptiveBack &&
      nonAdaptiveScale == 1f &&
      !convertToAdaptive

  fun orNullIfEmpty() = if (isEmpty()) null else this
}

fun IconFallback?.withConfig(config: IconPackConfig) =
  if (config.iconFallback)
    IconFallback(
      config.shape?.let { listOf(PathDrawable(it, config.shapeColor)) }
        ?: this?.iconBacks.orEmpty(),
      if (config.enableUpon) this?.iconUpons.orEmpty() else emptyList(),
      config.shape?.let { listOf(PathDrawable(it, fill = -1)) } ?: this?.iconMasks.orEmpty(),
      config.scale ?: this?.iconScale ?: 1f,
      config.scaleOnlyForeground,
      config.backAsAdaptiveBack,
      config.nonAdaptiveScale,
      config.convertToAdaptive,
      config.shape != null,
    )
  else null

/**
 * What is applied to adaptive icons of the pack: the chosen shape, its colour and the scale. The
 * pack's own back, mask and upon are left out, they are made for apps the pack doesn't cover.
 */
fun IconPackConfig.packIconShape(): IconFallback? {
  if (!shapesPackIcons) return null
  val config =
    copy(
      enableUpon = false,
      // A smaller background would show its own outline inside the shape
      scaleOnlyForeground = scaleOnlyForeground || (scale ?: 1f) < 1f,
    )
  return IconFallback(FallbackSettings.EMPTY, { null }, config)
}
