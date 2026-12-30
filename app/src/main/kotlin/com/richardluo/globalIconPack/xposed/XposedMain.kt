package com.richardluo.globalIconPack.xposed

import com.richardluo.globalIconPack.BuildConfig
import com.richardluo.globalIconPack.ONE_UI_HOME_PACKAGE
import com.richardluo.globalIconPack.Pref
import com.richardluo.globalIconPack.get
import com.richardluo.globalIconPack.iconPack.InitSourceHook
import com.richardluo.globalIconPack.utils.Logger
import com.richardluo.globalIconPack.utils.WorldPreference
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface

class XposedMain : XposedModule() {
  init {
    Logger.init(this)
  }

  override fun onSystemServerStarting(param: XposedModuleInterface.SystemServerStartingParam) {
    BypassShortcutPermission.onHookSystem(param)
    BypassQueryPackage.onHookSystem(param)
    BypassCrossUserPermission.onHookSystem(param)
  }

  override fun onPackageReady(param: XposedModuleInterface.PackageReadyParam) {
    if (!param.isFirstPackage) return
    if (param.packageName == BuildConfig.APPLICATION_ID) return

    val pref = WorldPreference.get()
    // Leave One UI Home to Theme Park or its own icons
    if (param.packageName == ONE_UI_HOME_PACKAGE && !pref.get(Pref.SAMSUNG_HOME)) return

    val hookList =
      listOfNotNull(
        InitSourceHook(),
        ReplaceIcon(
          pref.get(Pref.SHORTCUT),
          pref.get(Pref.FORCE_MONOCHROME),
        ),
        NoForceShape(true),
        if (pref.get(Pref.NO_SHADOW)) NoShadow() else null,
        if (pref.get(Pref.SAMSUNG_NO_ICON_TRAY) || pref.get(Pref.SHAPE_ONLY))
          SamsungNoIconTray(pref.get(Pref.SAMSUNG_LIVE_ICONS))
        else null,
        SamsungHome(pref.get(Pref.SAMSUNG_LIVE_ICONS)),
        SamsungFolder(
          pref.get(Pref.SAMSUNG_FOLDER_SHAPE),
          pref.get(Pref.SAMSUNG_FOLDER_FOUR_ICONS),
        ),
        if (pref.get(Pref.SAMSUNG_NOTIFICATION_ICON))
          SamsungNotificationIcon(pref.get(Pref.SAMSUNG_NOTIFICATION_FALLBACK))
        else null,
      )
    hookList.forEach { it.onHookApp(param) }
    when (param.packageName) {
      ONE_UI_HOME_PACKAGE -> hookList.forEach { it.onHookOneUIHome(param) }
      "com.android.systemui" -> hookList.forEach { it.onHookSystemUI(param) }
      "com.android.settings" -> hookList.forEach { it.onHookSettings(param) }
    }
  }
}
