package com.richardluo.globalIconPack.xposed

import com.richardluo.globalIconPack.AppPref
import com.richardluo.globalIconPack.Pref
import com.richardluo.globalIconPack.get
import com.richardluo.globalIconPack.utils.AppPreference
import com.richardluo.globalIconPack.utils.WorldPreference
import com.richardluo.globalIconPack.utils.allMethods
import com.richardluo.globalIconPack.utils.classOf
import com.richardluo.globalIconPack.utils.hookCompat
import io.github.libxposed.api.XposedInterface
import io.github.libxposed.api.XposedModuleInterface

object BypassQueryPackage {
  context(xposed: XposedInterface)
  fun onHookSystem(param: XposedModuleInterface.SystemServerStartingParam) {
    val getPackageNameM =
      classOf("com.android.server.pm.pkg.PackageState", param.classLoader)
        ?.getMethod("getPackageName") ?: return
    classOf("com.android.server.pm.AppsFilterBase", param.classLoader)
      ?.allMethods("shouldFilterApplication")
      ?.hookCompat {
        after {
          if (result == false) return@after
          val targetPkgSetting = args[3] ?: return@after
          val target = getPackageNameM.invoke(targetPkgSetting)
          if (
            target == WorldPreference.get().get(Pref.ICON_PACK) ||
              // Icons can be picked from other packs for single apps
              target in AppPreference.get().get(AppPref.OVERRIDE_PACKS)
          )
            result = false
        }
      }
  }
}
