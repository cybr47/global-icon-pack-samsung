package com.richardluo.globalIconPack.xposed

import android.content.pm.ApplicationInfo
import android.content.pm.PackageItemInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import com.richardluo.globalIconPack.reflect.ApplicationPackageManager
import com.richardluo.globalIconPack.utils.Logger.log
import com.richardluo.globalIconPack.utils.Logger.logE
import com.richardluo.globalIconPack.utils.UnClipAdaptiveIconDrawable
import com.richardluo.globalIconPack.utils.allMethods
import com.richardluo.globalIconPack.utils.getOrNull
import com.richardluo.globalIconPack.utils.hookCompat
import com.richardluo.globalIconPack.utils.isHighByte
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
 */
class SamsungNoIconTray : Hook {
  context(xposed: XposedInterface)
  override fun onHookSystemUI(param: XposedModuleInterface.PackageReadyParam) {
    val packageManager = ApplicationPackageManager.clazz ?: return

    val loadIcon = packageManager.allMethods("loadUnbadgedItemIcon").filter {
      it.parameterCount == 4
    }
    if (loadIcon.isEmpty()) {
      log("Not a One UI framework, skip the icon tray hooks")
      return
    }
    loadIcon.hookCompat {
      before {
        val info = args[0] as? PackageItemInfo ?: return@before
        if (!info.icon.isHighByte(ReplaceIcon.IN_SC)) return@before
        val packageName = info.packageName ?: return@before
        // Resolved by the hooks in ReplaceIcon and cached by the package manager
        runCatching {
          (thisObject as PackageManager).getDrawable(
            packageName,
            info.icon,
            args[1] as? ApplicationInfo,
          )
        }
          .getOrNull { logE(it) }
          ?.let { result = it }
      }
    }

    // Reached with an already loaded drawable, e.g. from LauncherActivityInfo
    packageManager
      .allMethods("semGetDrawableForIconTray", Drawable::class.java)
      .filter { it.parameterCount == 4 }
      .hookCompat {
        before { (args[0] as? UnClipAdaptiveIconDrawable)?.let { result = it } }
      }
  }
}
