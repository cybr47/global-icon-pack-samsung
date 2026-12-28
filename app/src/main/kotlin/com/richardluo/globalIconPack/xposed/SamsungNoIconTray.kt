package com.richardluo.globalIconPack.xposed

import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherActivityInfo
import android.content.pm.PackageItemInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Build
import com.richardluo.globalIconPack.ONE_UI_HOME_PACKAGE
import com.richardluo.globalIconPack.iconPack.getSC
import com.richardluo.globalIconPack.iconPack.model.IconEntry
import com.richardluo.globalIconPack.reflect.ActivityThread
import com.richardluo.globalIconPack.reflect.ApplicationPackageManager
import com.richardluo.globalIconPack.utils.Logger.logD
import com.richardluo.globalIconPack.utils.Logger.logE
import com.richardluo.globalIconPack.utils.UnClipAdaptiveIconDrawable
import com.richardluo.globalIconPack.utils.allMethods
import com.richardluo.globalIconPack.utils.call
import com.richardluo.globalIconPack.utils.classOf
import com.richardluo.globalIconPack.utils.getOrNull
import com.richardluo.globalIconPack.utils.hookCompat
import com.richardluo.globalIconPack.utils.isHighByte
import com.richardluo.globalIconPack.utils.method
import com.richardluo.globalIconPack.utils.withHighByte
import io.github.libxposed.api.XposedInterface
import io.github.libxposed.api.XposedModuleInterface

/**
 * Samsung only: hand out pack icons as they are, without the One UI icon tray.
 *
 * On One UI every item icon goes through `ApplicationPackageManager.loadUnbadgedItemIcon(info,
 * appInfo, packIntoTray, mode)`. Before and after it loads the drawable, that method may replace it
 * with a Theme Park icon or a live clock/calendar icon, tint it for the colour palette, put it on
 * the squircle tray and darken it in night mode. For an icon the pack covers none of that is
 * wanted, so load the marked resource directly. Every other icon takes the original path.
 *
 * All of this is framework code, so it works the same in every app the module is enabled for.
 *
 * @param liveIcons keep the clock and calendar icons of the pack up to date
 */
class SamsungNoIconTray(private val liveIcons: Boolean) : Hook {
  private companion object {
    const val CLOCK_PACKAGE = "com.sec.android.app.clockpackage"
  }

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
        loadPackIcon(thisObject as PackageManager, info, args[1] as? ApplicationInfo, 0, liveClock)
          ?.let { result = it }
      }
    }

    hookLauncherActivityInfo(liveClock)
    hookProcessedIcons(packageManager)
  }

  /** The icon of [info] if the pack has one, null to let One UI do its own thing. */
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
          sc.getIcon(entry, density)?.also { entry.setTimeToNow(it) }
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
          if (info.isArchivedApp()) return@before
          val icon =
            loadPackIcon(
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

  private fun ActivityInfo.isArchivedApp() =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM && isArchived

  /** Icons which are already ours, including the ones generated from the pack's fallback. */
  context(xposed: XposedInterface)
  private fun hookProcessedIcons(packageManager: Class<*>) {
    // Reached with an already loaded drawable, e.g. for shortcuts
    packageManager
      .allMethods("semGetDrawableForIconTray", Drawable::class.java)
      .filter { it.parameterCount == 4 }
      .hookCompat {
        before { (args[0] as? UnClipAdaptiveIconDrawable)?.let { result = it } }
      }

    // Called by loadUnbadgedItemIcon() for apps the pack has no icon for. Leave these alone unless
    // the pack already gave them its own shape.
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
