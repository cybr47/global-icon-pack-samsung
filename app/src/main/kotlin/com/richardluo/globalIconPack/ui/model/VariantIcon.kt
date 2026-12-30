package com.richardluo.globalIconPack.ui.model

import com.richardluo.globalIconPack.iconPack.model.IconEntry
import com.richardluo.globalIconPack.iconPack.model.ImageIconEntry

interface VariantIcon

data class VariantPackIcon(val pack: IconPack, val entry: IconEntry) : VariantIcon

/** An image of the user, it belongs to no icon pack. */
data class VariantImageIcon(val entry: ImageIconEntry) : VariantIcon

class OriginalIcon : VariantIcon {
  override fun equals(other: Any?): Boolean = other is OriginalIcon

  override fun hashCode(): Int {
    return javaClass.hashCode()
  }
}
