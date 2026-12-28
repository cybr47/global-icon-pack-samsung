package com.richardluo.globalIconPack.iconPack.model

import android.annotation.SuppressLint
import android.app.Application
import android.graphics.drawable.Drawable
import com.richardluo.globalIconPack.SHAPE_ONLY_PACK
import com.richardluo.globalIconPack.reflect.Resources
import io.github.libxposed.api.XposedInterface

open class ResourceOwner(val context: Application, protected val pack: String) {
  protected var res = loadResources()
  private val idCache = mutableMapOf<String, Int>()

  // Nothing is ever read from SHAPE_ONLY_PACK, and most apps are not allowed to see it
  protected fun loadResources(): android.content.res.Resources =
    if (pack == SHAPE_ONLY_PACK) context.resources
    else context.packageManager.getResourcesForApplication(pack)

  @SuppressLint("DiscouragedApi")
  fun getIdByName(name: String): Int =
    idCache.getOrPut("$pack/$name") { res.getIdentifier(name, "drawable", pack) }

  context(xposed: XposedInterface)
  fun getIconById(id: Int, iconDpi: Int): Drawable? =
    if (id == 0) null else Resources.getDrawableForDensity(res, id, iconDpi, null)

  context(xposed: XposedInterface)
  fun getIconByName(name: String, iconDpi: Int): Drawable? = getIconById(getIdByName(name), iconDpi)
}
