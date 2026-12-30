package com.richardluo.globalIconPack.xposed

import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.ComponentInfo
import android.content.pm.LauncherActivityInfo
import android.content.pm.PackageItemInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Build
import com.richardluo.globalIconPack.ONE_UI_HOME_PACKAGE
import com.richardluo.globalIconPack.iconPack.getSC
import com.richardluo.globalIconPack.iconPack.model.IconEntry
import com.richardluo.globalIconPack.iconPack.source.EmptySource
import com.richardluo.globalIconPack.iconPack.source.Source
import com.richardluo.globalIconPack.reflect.ActivityThread
import com.richardluo.globalIconPack.reflect.ApplicationPackageManager
import com.richardluo.globalIconPack.utils.Logger.logD
import com.richardluo.globalIconPack.utils.Logger.logE
import com.richardluo.globalIconPack.utils.UnClipAdaptiveIconDrawable
import com.richardluo.globalIconPack.utils.allMethods
import com.richardluo.globalIconPack.utils.call
import com.richardluo.globalIconPack.utils.classOf
import com.richardluo.globalIconPack.utils.field
import com.richardluo.globalIconPack.utils.getOrNull
import com.richardluo.globalIconPack.utils.hookCompat
import com.richardluo.globalIconPack.utils.isHighByte
import com.richardluo.globalIconPack.utils.method
import com.richardluo.globalIconPack.utils.withHighByte
import io.github.libxposed.api.XposedInterface
import io.github.libxposed.api.XposedModuleInterface

/**
 * Samsung only: hand out our icons as they are, without the One UI icon tray.
 *
 * On One UI every item icon goes through `ApplicationPackageManager.loadUnbadgedItemIcon(info,
 * appInfo, packIntoTray, mode)`. Before and after it loads the drawable, that method may replace it
 * with a Theme Park icon or a live clock/calendar icon, tint it for the colour palette, put it on
 * the squircle tray and darken it in night mode. None of that is wanted, neither for icons from the
 * pack nor for stock icons shaped by the fallback, so load the marked resource directly. Archived
 * apps and icons replaced by Knox still take the original path.
 *
 * All of this is framework code, so it works the same in every app the module is enabled for.
 *
 * @param liveIcons keep the clock and calendar icons of the pack up to date
 */
class SamsungNoIconTray(private val liveIcons: Boolean) : Hook {
  private companion object {
    const val CLOCK_PACKAGE = "com.sec.android.app.clockpackage"
    // PackageManager.semGetDrawableForIconTray: tray and palette
    const val MODE_TRAY_AND_COLOR = 48
    const val NO_USER_ICON = -10000
  }

  // All optional, without them live icons are static and Knox icons are not recognized
  private val getLiveIconM by lazy {
    ApplicationPackageManager.clazz?.method(
      "getLiveIcon",
      PackageItemInfo::class.java,
      Int::class.javaPrimitiveType,
      Boolean::class.javaPrimitiveType,
    )
  }
  private val supportLiveIconM by lazy {
    classOf("android.content.om.appicon.LiveIconUtils")
      ?.method("supportLiveIcon", ApplicationInfo::class.java)
  }
  private val isKnoxIconM by lazy {
    classOf("com.samsung.android.knox.SemPersonaManager")
      ?.method("isKnoxIcon", String::class.java, String::class.java)
  }
  private val showUserIconF by lazy { PackageItemInfo::class.java.field("showUserIcon") }

  context(xposed: XposedInterface)
  override fun onHookApp(param: XposedModuleInterface.PackageReadyParam) {
    val packageManager = ApplicationPackageManager.clazz ?: return

    val loadIcon = packageManager.allMethods("loadUnbadgedItemIcon").filter {
      it.parameterCount == 4
    }
    if (loadIcon.isEmpty()) {
      logD("Not a One UI framework, skip the icon tray hooks")
      return
    }

    // Only One UI Home redraws the clock, every other app would show a wrong time sooner or later
    val liveClock = liveIcons && param.packageName == ONE_UI_HOME_PACKAGE

    loadIcon.hookCompat {
      before {
        val info = args[0] as? PackageItemInfo ?: return@before
        loadIcon(thisObject as PackageManager, info, args[1] as? ApplicationInfo, 0, liveClock)
          ?.let { result = it }
      }
    }

    hookLauncherActivityInfo(liveClock)
    hookProcessedIcons(packageManager)
  }

  /** The finished icon of [info], null to let One UI do its own thing. */
  context(xposed: XposedInterface)
  private fun loadIcon(
    pm: PackageManager,
    info: PackageItemInfo,
    appInfo: ApplicationInfo?,
    density: Int,
    liveClock: Boolean,
  ): Drawable? {
    val sc = getSC() ?: return null
    if (sc is EmptySource) return null
    // Activities without an icon show the one of their app
    val iconInfo =
      if (info.icon == 0 && info is ComponentInfo) info.applicationInfo ?: return null else info
    return if (iconInfo.icon.isHighByte(ReplaceIcon.NOT_IN_SC))
      loadStockIcon(pm, sc, info, iconInfo, appInfo, density)
    else loadPackIcon(pm, iconInfo, appInfo, density, liveClock)
  }

  /** The stock icon of an app the pack has no icon for, after it went through the fallback. */
  context(xposed: XposedInterface)
  private fun loadStockIcon(
    pm: PackageManager,
    sc: Source,
    info: PackageItemInfo,
    iconInfo: PackageItemInfo,
    appInfo: ApplicationInfo?,
    density: Int,
  ): Drawable? = runCatching {
    val packageName = info.packageName ?: return null
    if (info.isArchivedItem() || appInfo?.isArchivedItem() == true) return null
    if (isKnoxIconM?.call<Boolean>(null, packageName, info.name) == true) return null
    if ((showUserIconF?.getInt(info) ?: NO_USER_ICON) != NO_USER_ICON) return null

    // Samsung's clock, calendar and weather draw their current state
    if (appInfo != null && supportLiveIconM?.call<Boolean>(null, appInfo) == true)
      getLiveIconM?.call<Drawable>(pm, info, MODE_TRAY_AND_COLOR, false)?.let {
        return sc.genIconFrom(it, sc.getTransform(packageName))
      }

    // Both are resolved and shaped by the hooks in ReplaceIcon
    if (density != 0 && appInfo != null)
      pm.getResourcesForApplication(appInfo).getDrawableForDensity(iconInfo.icon, density, null)
    else pm.getDrawable(packageName, iconInfo.icon, appInfo)
  }
    .getOrNull { logE(it) }

  private fun PackageItemInfo.isArchivedItem() =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM && isArchived

  /** The icon of [info] if the pack has one. */
  context(xposed: XposedInterface)
  private fun loadPackIcon(
    pm: PackageManager,
    info: PackageItemInfo,
    appInfo: ApplicationInfo?,
    density: Int,
    liveClock: Boolean,
  ): Drawable? {
    if (!info.icon.isHighByte(ReplaceIcon.IN_SC)) return null
    val packageName = info.packageName ?: return null
    return runCatching {
      val sc = getSC() ?: return null
      val entry = sc.getIconEntry(info.icon.withHighByte(ReplaceIcon.SC_DEFAULT)) ?: return null
      when {
        // The package manager would keep yesterday's icon in its cache
        entry.type == IconEntry.Type.Calendar -> sc.getIcon(entry, density)
        entry.type == IconEntry.Type.Clock && liveClock && packageName == CLOCK_PACKAGE ->
          sc.getIcon(entry, density, now = true)
        density != 0 -> sc.getIcon(entry, density)
        // Resolved by the hooks in ReplaceIcon and cached by the package manager
        else -> pm.getDrawable(packageName, info.icon, appInfo)
      }
    }
      .getOrNull { logE(it) }
  }

  /**
   * One UI Home, Recents and the edge panels ask LauncherActivityInfo for a finished icon. It loads
   * the marked resource itself and only then puts it on the tray, where an adaptive icon from the
   * pack can't be told apart from a stock one.
   */
  context(xposed: XposedInterface)
  private fun hookLauncherActivityInfo(liveClock: Boolean) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    // Adds the badges of work profile, Secure Folder and Dual Messenger
    val addBadgesM =
      LauncherActivityInfo::class.java.method("getBadgedIconIfNeed", Drawable::class.java) ?: return
    val pm by lazy {
      ActivityThread.currentApplication()?.packageManager
    }

    LauncherActivityInfo::class
      .java
      .allMethods("semGetBadgedIconForIconTray", Int::class.javaPrimitiveType)
      .hookCompat {
        before {
          val launcherInfo = thisObject as? LauncherActivityInfo ?: return@before
          val info: ActivityInfo = launcherInfo.activityInfo
          if (info.isArchivedItem()) return@before
          val icon =
            loadIcon(
              pm ?: return@before,
              info,
              info.applicationInfo,
              args[0] as? Int ?: 0,
              liveClock,
            ) ?: return@before
          runCatching { addBadgesM.call<Drawable>(launcherInfo, icon) }
            .getOrNull { logE(it) }
            ?.let { result = it }
        }
      }
  }

  /** Icons which are already ours, including the ones generated by the fallback. */
  context(xposed: XposedInterface)
  private fun hookProcessedIcons(packageManager: Class<*>) {
    // Reached with an already loaded drawable, e.g. for shortcuts
    packageManager
      .allMethods("semGetDrawableForIconTray", Drawable::class.java)
      .filter { it.parameterCount == 4 }
      .hookCompat {
        before { (args[0] as? UnClipAdaptiveIconDrawable)?.let { result = it } }
      }

    // Also called with an already loaded drawable, by apps and by loadUnbadgedItemIcon()
    val solution = classOf("android.app.SemAppIconSolution") ?: return
    (solution.allMethods("getThemeIconWithBG") + solution.allMethods("getColorThemeIcon"))
      .hookCompat {
        before {
          args
            .firstOrNull { it is Drawable }
            ?.let { if (it is UnClipAdaptiveIconDrawable) result = it }
        }
      }
  }
}
