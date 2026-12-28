package com.richardluo.globalIconPack.xposed

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.provider.Settings
import android.service.notification.StatusBarNotification
import android.util.LruCache
import android.view.View
import android.widget.ImageView
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.toDrawable
import com.richardluo.globalIconPack.iconPack.getSC
import com.richardluo.globalIconPack.iconPack.model.IconEntry
import com.richardluo.globalIconPack.iconPack.source.Source
import com.richardluo.globalIconPack.iconPack.source.getComponentName
import com.richardluo.globalIconPack.utils.Logger.logD
import com.richardluo.globalIconPack.utils.Logger.logE
import com.richardluo.globalIconPack.utils.call
import com.richardluo.globalIconPack.utils.classOf
import com.richardluo.globalIconPack.utils.field
import com.richardluo.globalIconPack.utils.getOrNull
import com.richardluo.globalIconPack.utils.hookCompat
import com.richardluo.globalIconPack.utils.method
import io.github.libxposed.api.XposedInterface
import io.github.libxposed.api.XposedModuleInterface
import java.lang.reflect.Method

/**
 * Samsung only: use pack icons for the notifications One UI gives a small icon.
 *
 * With "Show app icon in notifications" on, `NotificationIconManager` still falls back to the
 * monochrome small icon for "android", SystemUI and system packages without a launcher activity
 * (USB, Shell, LSPosed...). All of those end up in `updateSmallIcon()`, so when the pack or the
 * user has an icon for the package, do what `updateIconTag()` does for a normal app instead.
 *
 * @param systemFallback use the icon of "android" for system packages that have none of their own
 */
class SamsungNotificationIcon(private val systemFallback: Boolean) : Hook {
  private companion object {
    const val SYSTEM_UI = "com.android.systemui"
    const val ANDROID = "android"
    const val SHOW_APP_ICON = "show_notification_app_icon"
    const val EXTRA_SHOW_SMALL_ICON = "android.showSmallIcon"
    const val CACHE_SIZE = 24
  }

  private class ViewResources(val useAppIconTag: Int, val iconSize: Int)

  private val bitmapCache = LruCache<String, Bitmap>(CACHE_SIZE)
  private var cacheConfig: Configuration? = null

  private var applyShadowM: Method? = null
  private var maxWidthM: Method? = null
  private var maxHeightM: Method? = null
  private var conversationLayoutC: Class<*>? = null

  context(xposed: XposedInterface)
  override fun onHookSystemUI(param: XposedModuleInterface.PackageReadyParam) {
    val manager =
      classOf("com.android.systemui.notification.NotificationIconManager", param) ?: return
    val updateSmallIconM = manager.method("updateSmallIcon", View::class.java) ?: return
    val rowC =
      classOf("com.android.systemui.statusbar.notification.row.ExpandableNotificationRow", param)
        ?: return
    val entryAdapterF = rowC.field("mEntryAdapter") ?: return
    val getSbnM = entryAdapterF.type.method("getSbn") ?: return

    // Optional, the icon is only a little less polished without them
    applyShadowM = manager.method("applyShadow", View::class.java)
    conversationLayoutC = classOf("com.android.internal.widget.ConversationLayout")
    classOf("com.android.internal.widget.CachingIconView")?.let {
      maxWidthM = it.method("getMaxDrawableWidth")
      maxHeightM = it.method("getMaxDrawableHeight")
    }

    updateSmallIconM.hookCompat {
      before {
        // Anything unexpected must leave the notification to SystemUI
        runCatching {
          val root = args[0] as? View ?: return@before
          val row = args[1] ?: return@before
          val iconView = args[2] as? ImageView ?: return@before
          val sbn =
            entryAdapterF.get(row)?.let { getSbnM.call<StatusBarNotification>(it) }
              ?: return@before
          if (!setPackIcon(iconView, sbn)) return@before
          if (conversationLayoutC?.isInstance(root) == true)
            applyShadowM?.invoke(thisObject, root)
          result = null
        }
          .getOrNull { logE(it) }
      }
    }
  }

  context(xposed: XposedInterface)
  private fun setPackIcon(iconView: ImageView, sbn: StatusBarNotification): Boolean {
    val context = iconView.context
    if (Settings.System.getInt(context.contentResolver, SHOW_APP_ICON, 1) != 1) return false
    val sc = getSC() ?: return false
    val [packageName, entry] = findEntry(context, sc, sbn) ?: return false
    val res = getViewResources(context) ?: return false

    val width = maxWidthM?.call<Int>(iconView)?.takeIf { it > 0 } ?: res.iconSize
    val height = maxHeightM?.call<Int>(iconView)?.takeIf { it > 0 } ?: res.iconSize
    val bitmap = getBitmap(context, sc, packageName, entry, width, height) ?: return false

    iconView.colorFilter = null
    iconView.background = null
    iconView.setPadding(0, 0, 0, 0)
    iconView.setImageDrawable(bitmap.toDrawable(context.resources))
    // Keeps SystemUI from tinting the icon later
    iconView.setTag(res.useAppIconTag, true)
    logD("Notification icon replaced: ${sbn.packageName}")
    return true
  }

  private fun findEntry(
    context: Context,
    sc: Source,
    sbn: StatusBarNotification,
  ): Pair<String, IconEntry>? {
    val packageName = sbn.packageName
    val wantsSmallIcon = sbn.notification.extras.getBoolean(EXTRA_SHOW_SMALL_ICON)
    // SystemUI asks for it to show what the notification is about, e.g. the flashlight
    if (wantsSmallIcon && packageName == SYSTEM_UI) return null
    sc.getIconEntry(getComponentName(packageName))?.let {
      return packageName to it
    }
    if (!systemFallback || wantsSmallIcon || !isSystemPackage(context, packageName)) return null
    return sc.getIconEntry(getComponentName(ANDROID))?.let { ANDROID to it }
  }

  // An ordinary app must never be able to show the system's icon
  private fun isSystemPackage(context: Context, packageName: String) = runCatching {
    val flags = context.packageManager.getApplicationInfo(packageName, 0).flags
    flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
  }
    .getOrDefault(false)

  context(xposed: XposedInterface)
  private fun getBitmap(
    context: Context,
    sc: Source,
    packageName: String,
    entry: IconEntry,
    width: Int,
    height: Int,
  ): Bitmap? {
    // Pack icons can depend on night mode, density and the system colours
    val config = context.resources.configuration
    if (config != cacheConfig) {
      bitmapCache.evictAll()
      cacheConfig = Configuration(config)
    }
    // Calendar and clock icons change over time
    val cacheable = entry.type == IconEntry.Type.Normal
    val key = "$packageName|$width|$height"
    if (cacheable)
      bitmapCache.get(key)?.let {
        return it
      }
    val drawable = sc.getIcon(entry) ?: return null
    return createBitmap(width, height).also {
      drawable.setBounds(0, 0, width, height)
      drawable.draw(Canvas(it))
      if (cacheable) bitmapCache.put(key, it)
    }
  }

  private var viewResources: ViewResources? = null
  private var viewResourcesDensity = 0

  @SuppressLint("DiscouragedApi")
  private fun getViewResources(context: Context): ViewResources? {
    val res = context.resources
    val density = res.configuration.densityDpi
    if (viewResourcesDensity == density) return viewResources
    viewResourcesDensity = density
    val tag = res.getIdentifier("use_app_icon", "id", SYSTEM_UI)
    val size =
      res.getIdentifier("notification_application_icon_size_squircle", "dimen", SYSTEM_UI)
    viewResources =
      if (tag != 0 && size != 0) ViewResources(tag, res.getDimensionPixelSize(size))
      else {
        logE("Notification icon resources are not found, leave the icons to SystemUI")
        null
      }
    return viewResources
  }
}
