package com.richardluo.globalIconPack.iconPack.source

import android.content.ComponentName
import android.content.pm.ApplicationInfo
import android.content.pm.PackageItemInfo
import android.content.pm.ShortcutInfo
import android.content.res.Resources
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import com.richardluo.globalIconPack.iconPack.model.AppTransforms
import com.richardluo.globalIconPack.iconPack.model.IconEntry
import com.richardluo.globalIconPack.iconPack.model.IconFallback
import com.richardluo.globalIconPack.iconPack.model.IconTransform
import com.richardluo.globalIconPack.utils.IconHelper
import io.github.libxposed.api.XposedInterface

interface Source {
  /** Icons from an icon pack get the shape of the fallback as well, not only the generated ones. */
  val shapeAllIcons: Boolean
    get() = false

  /** The shape for adaptive icons from an icon pack, null to leave them as they are. */
  val packIconShape: IconFallback?
    get() = null

  /** Scale and rotation of single apps. */
  val appTransforms: AppTransforms
    get() = emptyMap()

  fun getTransform(packageName: String?) = appTransforms[packageName] ?: IconTransform.NONE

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
      if (shapeAllIcons) genIconFrom(it, entry.transform)
      else shapePackIcon(it, packIconShape, entry.transform)
    }

  context(xposed: XposedInterface)
  fun getIcon(id: Int, iconDpi: Int) = getIconEntry(id)?.let { getIcon(it, iconDpi) }

  context(xposed: XposedInterface)
  fun getIcon(name: String, iconDpi: Int = 0): Drawable?

  context(xposed: XposedInterface)
  fun genIconFrom(baseIcon: Drawable, transform: IconTransform = IconTransform.NONE): Drawable

  context(xposed: XposedInterface)
  fun maskIconFrom(baseIcon: Drawable): Drawable
}

fun genIconFrom(
  res: Resources,
  baseIcon: Drawable,
  iconFallback: IconFallback?,
  /** Of this app only, the scale is on top of the one in [iconFallback] */
  transform: IconTransform = IconTransform.NONE,
) =
  iconFallback?.run {
    val scale = transform.scale
    val totalScale = iconScale * scale
    IconHelper.processIcon(
      moveIcon(
        baseIcon,
        transform,
        if (baseIcon is AdaptiveIconDrawable) totalScale else totalScale * nonAdaptiveScale,
      ),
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
  } ?: transformIcon(baseIcon, transform)

/** Rotate and offset. The icon is scaled by [scale] afterwards, which must not change the offset. */
private fun moveIcon(icon: Drawable, transform: IconTransform, scale: Float) =
  IconHelper.rotate(icon, transform.rotation).let {
    if (scale <= 0f) it
    else IconHelper.offset(it, transform.offsetX / 100 / scale, transform.offsetY / 100 / scale)
  }

private fun transformIcon(baseIcon: Drawable, transform: IconTransform): Drawable {
  val icon = moveIcon(baseIcon, transform, transform.scale)
  val scale = transform.scale
  return if (scale == 1f) icon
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
}

/**
 * Cut an icon of the pack to [shape]. Only adaptive icons are made to be cut, the artwork of all
 * others already has a shape of its own.
 */
fun shapePackIcon(icon: Drawable, shape: IconFallback?, transform: IconTransform = IconTransform.NONE) =
  if (shape != null && icon is AdaptiveIconDrawable)
  // The resources are only used for bitmaps
  genIconFrom(Resources.getSystem(), icon, shape, transform)
  else IconHelper.makeAdaptive(transformIcon(icon, transform))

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
