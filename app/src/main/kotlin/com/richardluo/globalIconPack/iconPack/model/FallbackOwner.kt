package com.richardluo.globalIconPack.iconPack.model

import android.graphics.drawable.Drawable

class FallbackOwner(
  val config: IconPackConfig,
  fallbackSettings: FallbackSettings?,
  val getIcon: (String) -> Drawable?,
) {
  // The shape doesn't depend on what the pack offers
  private val fallbackSettings =
    fallbackSettings ?: if (config.shapeOnly) FallbackSettings.EMPTY else null
  var iconFallback: IconFallback? = null

  /** See [IconPackConfig.packIconShape] */
  val packIconShape = config.packIconShape()

  init {
    rebuild()
  }

  fun rebuild() {
    if (!config.iconFallback) return
    iconFallback = fallbackSettings?.let {
      IconFallback(it, getIcon, config).orNullIfEmpty()
    }
  }
}
