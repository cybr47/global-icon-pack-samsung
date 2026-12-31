package com.richardluo.globalIconPack.ui.viewModel

import android.app.Application
import android.content.ComponentCallbacks2
import android.content.ComponentName
import android.content.res.Configuration
import android.graphics.drawable.Drawable
import androidx.collection.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import com.richardluo.globalIconPack.MyApplication
import com.richardluo.globalIconPack.R
import com.richardluo.globalIconPack.iconPack.model.IconEntry
import com.richardluo.globalIconPack.iconPack.model.IconFallback
import com.richardluo.globalIconPack.iconPack.model.IconPackConfig
import com.richardluo.globalIconPack.iconPack.model.IconTransform
import com.richardluo.globalIconPack.iconPack.model.packIconShape
import com.richardluo.globalIconPack.iconPack.source.shapePackIcon
import com.richardluo.globalIconPack.ui.components.StaticImageHolder
import com.richardluo.globalIconPack.ui.model.ActivityCompInfo
import com.richardluo.globalIconPack.ui.model.AppCompInfo
import com.richardluo.globalIconPack.ui.model.CompInfo
import com.richardluo.globalIconPack.ui.model.IconEntryWithPack
import com.richardluo.globalIconPack.ui.model.IconPack
import com.richardluo.globalIconPack.utils.ThemeSig
import com.richardluo.globalIconPack.utils.currentThemeSig
import com.richardluo.globalIconPack.utils.getOrPut
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext

private class BitmapLruCache<K : Any>(bytes: Long) :
  LruCache<K, ImageBitmap>((bytes / 1024).toInt()) {
  override fun sizeOf(key: K, value: ImageBitmap): Int =
    value.asAndroidBitmap().allocationByteCount / 1024
}

private const val PREVIEW_SIZE = 512

class IconCache(private val context: Application, factor: Int = 4) : ComponentCallbacks2 {
  private val bitmapCache = BitmapLruCache<String>(Runtime.getRuntime().maxMemory() / factor)
  private val taskMap = mutableMapOf<String, Deferred<ImageBitmap>>()

  fun getIcon(info: CompInfo, entry: IconEntryWithPack?, basePack: IconPack) =
    if (entry != null) getPackIcon(entry) else getFallbackIcon(info, basePack)

  // Scale, rotation and offset of a single app
  private fun suffix(transform: IconTransform) =
    if (transform == IconTransform.NONE) "" else "@$transform"

  fun getFallbackIcon(info: CompInfo, basePack: IconPack, transform: IconTransform = IconTransform.NONE) =
    if (info is ActivityCompInfo && info.info.icon == 0)
      bitmapCache["${basePack.pack}/fallback/${ComponentName(info.componentName.packageName, "")}${suffix(transform)}"]
    else bitmapCache["${basePack.pack}/fallback/${info.componentName}${suffix(transform)}"]

  fun getPackIcon(entry: IconEntryWithPack) = getPackIcon(entry.entry, entry.pack)

  fun getPackIcon(entry: IconEntry, iconPack: IconPack, transform: IconTransform = IconTransform.NONE) =
    bitmapCache["${iconPack.pack}/icon/${entry.name}${suffix(transform)}"]

  suspend fun loadIcon(
    info: CompInfo,
    entry: IconEntryWithPack?,
    basePack: IconPack,
    config: IconPackConfig,
  ) =
    if (entry != null) loadPackIcon(entry)
    else loadFallbackIcon(info, basePack.iconFallback, basePack, config)

  suspend fun loadFallbackIcon(
    info: CompInfo,
    iconFallback: IconFallback?,
    basePack: IconPack,
    config: IconPackConfig,
    transform: IconTransform = IconTransform.NONE,
  ): ImageBitmap =
    // If ActivityIconInfo does not have an icon, return application icon directly
    if (info is ActivityCompInfo && info.info.icon == 0)
      loadFallbackIcon(
        AppCompInfo(
          ComponentName(info.componentName.packageName, ""),
          "",
          info.info.applicationInfo,
        ),
        iconFallback,
        basePack,
        config,
        transform,
      )
    else
      bitmapCache.getOrPut(
        "${basePack.pack}/fallback/${info.componentName}${suffix(transform)}",
        taskMap,
      ) {
        CoroutineScope(Dispatchers.IO).async {
          drawFallbackIcon(info, iconFallback, basePack, config, transform)
            ?.toSafeBitmap()
            ?.asImageBitmap() ?: emptyImageBitmap
        }
      }

  suspend fun loadPackIcon(entry: IconEntryWithPack) = loadPackIcon(entry.entry, entry.pack)

  suspend fun loadPackIcon(entry: IconEntry, iconPack: IconPack, transform: IconTransform = IconTransform.NONE) =
    bitmapCache.getOrPut("${iconPack.pack}/icon/${entry.name}${suffix(transform)}", taskMap) {
      CoroutineScope(Dispatchers.IO).async {
        drawPackIcon(entry, iconPack, transform)?.toSafeBitmap()?.asImageBitmap()
          ?: emptyImageBitmap
      }
    }

  fun getShapedPackIcon(entry: IconEntryWithPack, transform: IconTransform = IconTransform.NONE) =
    bitmapCache["${entry.pack.pack}/shaped/${entry.entry.name}${suffix(transform)}"]

  /** The pack icon as it looks in shape only mode, or with "Apply shape to icon pack icons". */
  suspend fun loadShapedPackIcon(
    entry: IconEntryWithPack,
    config: IconPackConfig,
    transform: IconTransform = IconTransform.NONE,
  ) =
    bitmapCache.getOrPut("${entry.pack.pack}/shaped/${entry.entry.name}${suffix(transform)}", taskMap) {
      CoroutineScope(Dispatchers.IO).async {
        drawShapedPackIcon(entry, config, transform)?.toSafeBitmap()?.asImageBitmap()
          ?: emptyImageBitmap
      }
    }

  private fun drawFallbackIcon(
    info: CompInfo,
    iconFallback: IconFallback?,
    basePack: IconPack,
    config: IconPackConfig,
    transform: IconTransform,
  ) =
    info.getIcon(context)?.let {
      IconPack.genIconFrom(basePack.res, it, iconFallback, config, transform)
    }

  private fun drawPackIcon(entry: IconEntry, iconPack: IconPack, transform: IconTransform) =
    iconPack.getIconNotAdaptive(entry, 0)?.let { shapePackIcon(it, null, transform) }

  private fun drawShapedPackIcon(
    entry: IconEntryWithPack,
    config: IconPackConfig,
    transform: IconTransform,
  ) =
    entry.pack.getIconNotAdaptive(entry.entry, 0)?.let {
      if (config.shapeOnly) IconPack.genIconFrom(entry.pack.res, it, null, config, transform)
      else shapePackIcon(it, config.packIconShape(), transform)
    }

  /** A large picture for the transform sheet. Not cached, there is a new one for every step. */
  suspend fun renderPreview(
    info: CompInfo,
    entry: IconEntryWithPack?,
    iconFallback: IconFallback?,
    basePack: IconPack,
    config: IconPackConfig,
    transform: IconTransform,
  ): ImageBitmap =
    withContext(Dispatchers.IO) {
      when {
        entry == null -> drawFallbackIcon(info, iconFallback, basePack, config, transform)
        config.shapeOnly || config.shapesPackIcons -> drawShapedPackIcon(entry, config, transform)
        else -> drawPackIcon(entry.entry, entry.pack, transform)
      }?.toBitmap(PREVIEW_SIZE, PREVIEW_SIZE)?.asImageBitmap() ?: emptyImageBitmap
    }

  private var themeSig: ThemeSig? = currentThemeSig(context)

  override fun onConfigurationChanged(newConfig: Configuration) {
    val newSig = currentThemeSig(context)
    if (themeSig == newSig) return
    themeSig = newSig
    clear()
  }

  override fun onTrimMemory(level: Int) {
    if (level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) clear()
  }

  @Deprecated("Deprecated in Java") override fun onLowMemory() {}

  fun registerClearOnThemeChange() {
    context.registerComponentCallbacks(this)
  }

  fun unregisterClearOnThemeChange() {
    context.unregisterComponentCallbacks(this)
  }

  fun clear() {
    bitmapCache.evictAll()
  }
}

private fun Drawable.toSafeBitmap(maxWidth: Int = 192, maxHeight: Int = 192) =
  if (intrinsicWidth !in 1..maxWidth || intrinsicHeight !in 1..maxHeight) {
    toBitmap(maxWidth, maxHeight)
  } else toBitmap()

val emptyImageBitmap by lazy {
  MyApplication.context.getDrawable(R.drawable.broken_image)?.toSafeBitmap()?.asImageBitmap()
    ?: ImageBitmap(1, 1)
}

val emptyImageHolder by lazy { StaticImageHolder(emptyImageBitmap) }

fun createIconCacheWithThemeAware(context: Application, factor: Int = 4) =
  IconCache(context, factor).apply {
    registerClearOnThemeChange()
  }
