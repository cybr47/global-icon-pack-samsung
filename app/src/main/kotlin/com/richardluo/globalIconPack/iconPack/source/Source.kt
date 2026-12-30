package com.richardluo.globalIconPack.iconPack.source

import android.content.ComponentName
import android.content.pm.ApplicationInfo
import android.content.pm.PackageItemInfo
import android.content.pm.ShortcutInfo
import android.content.res.Resources
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import com.richardluo.globalIconPack.iconPack.model.AppScales
import com.richardluo.globalIconPack.iconPack.model.IconEntry
import com.richardluo.globalIconPack.iconPack.model.IconFallback
import com.richardluo.globalIconPack.utils.IconHelper
import io.github.libxposed.api.XposedInterface

interface Source {
  /** Icons from an icon pack get the shape of the fallback as well, not only the generated ones. */
  val shapeAllIcons: Boolean
    get() = false

  /** The shape for adaptive icons from an icon pack, null to leave them as they are. */
  val packIconShape: IconFallback?
    get() = null

  /** Scale of single apps, on top of the general one. */
  val appScales: AppScales
    get() = emptyMap()

  fun getScale(packageName: String?) = appScales[packageName] ?: 1f

  fun updateResources()

  fun getId(cn: ComponentName): Int?

  fun getId(cnList: List<ComponentName>): List<Int?>

  fun getIconEntry(id: Int): IconEntry?

  fun getIconEntry(cn: ComponentName) = getId(cn)?.let { getIconEntry(it) }

  context(xposed: XposedInterface)
  fun getIconNotAdaptive(entry: IconEntry, iconDpi: Int = 0): Drawable?

  /** @param now move the hands of a clock icon to the current time */
  context(xposed: XposedInterface)
  fun getIcon(entry: IconEntry, iconDpi: Int = 0, now: Boolean = false) =
    getIconNotAdaptive(entry, iconDpi)?.let {
      // Before the icon is shaped, or copies of the shaped icon would show the default time
      if (now) entry.setTimeToNow(it)
      if (shapeAllIcons) genIconFrom(it, entry.scale)
      else shapePackIcon(it, packIconShape, entry.scale)
    }

  context(xposed: XposedInterface)
  fun getIcon(id: Int, iconDpi: Int) = getIconEntry(id)?.let { getIcon(it, iconDpi) }

  context(xposed: XposedInterface)
  fun getIcon(name: String, iconDpi: Int = 0): Drawable?

  context(xposed: XposedInterface)
  fun genIconFrom(baseIcon: Drawable, scale: Float = 1f): Drawable

  context(xposed: XposedInterface)
  fun maskIconFrom(baseIcon: Drawable): Drawable
}

fun genIconFrom(
  res: Resources,
  baseIcon: Drawable,
  iconFallback: IconFallback?,
  /** Of this app only, on top of the one in [iconFallback] */
  scale: Float = 1f,
) =
  iconFallback?.run {
    val totalScale = iconScale * scale
    IconHelper.processIcon(
      baseIcon,
      res,
      iconBacks.randomOrNull()?.newDrawable(),
      iconUpons.randomOrNull()?.newDrawable(),
      iconMasks.randomOrNull()?.newDrawable(),
      totalScale,
      scaleOnlyForeground ||
        scale != 1f &&
          // A smaller background would show its own outline inside the chosen shape, a larger one
          // would be cut off at the edges if there is nothing to shape it
          if (replaceSystemMask) totalScale < 1f else iconMasks.isEmpty() && totalScale > 1f,
      backAsAdaptiveBack,
      nonAdaptiveScale,
      convertToAdaptive,
      replaceSystemMask,
    )
  } ?: scaleIcon(baseIcon, scale)

private fun scaleIcon(icon: Drawable, scale: Float) =
  if (scale == 1f) icon
  else if (icon is AdaptiveIconDrawable)
    IconHelper.processIcon(
      icon,
      Resources.getSystem(),
      null,
      null,
      null,
      scale,
      scaleOnlyForeground = scale > 1f,
      backAsAdaptiveBack = false,
      nonAdaptiveScale = 1f,
      convertToAdaptive = false,
    )
  else IconHelper.makeAdaptive(icon, iconScale = scale)

/**
 * Cut an icon of the pack to [shape]. Only adaptive icons are made to be cut, the artwork of all
 * others already has a shape of its own.
 */
fun shapePackIcon(icon: Drawable, shape: IconFallback?, scale: Float = 1f) =
  if (shape != null && icon is AdaptiveIconDrawable)
  // The resources are only used for bitmaps
  genIconFrom(Resources.getSystem(), icon, shape, scale)
  else IconHelper.makeAdaptive(scaleIcon(icon, scale))

fun maskIconFrom(res: Resources, baseIcon: Drawable, iconMasks: List<Drawable>?) =
  iconMasks?.run {
    IconHelper.processIcon(
      baseIcon,
      res,
      null,
      null,
      iconMasks.randomOrNull()?.newDrawable(),
      1f,
      scaleOnlyForeground = true,
      backAsAdaptiveBack = true,
      nonAdaptiveScale = 1f,
      convertToAdaptive = true,
    )
  } ?: baseIcon

private fun Drawable.newDrawable() = this.constantState?.newDrawable() ?: this

fun getComponentName(info: PackageItemInfo) =
  if (info is ApplicationInfo) getComponentName(info.packageName)
  else ComponentName(info.packageName, info.fullClassName)

fun getComponentName(packageName: String) = ComponentName(packageName, "")

fun getComponentName(shortcut: ShortcutInfo) = ComponentName("${shortcut.`package`}@", shortcut.id)

fun ComponentName.isSamePackage(cn: ComponentName) =
  packageName.removeSuffix("@") == cn.packageName.removeSuffix("@")

private val PackageItemInfo.fullClassName: String
  get() = if (name == null) "" else if (name.startsWith(".")) packageName + name else name
