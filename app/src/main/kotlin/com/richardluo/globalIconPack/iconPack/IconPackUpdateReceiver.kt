package com.richardluo.globalIconPack.iconPack

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.richardluo.globalIconPack.MyApplication
import com.richardluo.globalIconPack.Pref
import com.richardluo.globalIconPack.activePack
import com.richardluo.globalIconPack.get
import com.richardluo.globalIconPack.ui.viewModel.createIconPackCacheWithThemeAware
import com.richardluo.globalIconPack.utils.SingletonManager.get
import com.richardluo.globalIconPack.utils.Logger.TAG
import com.richardluo.globalIconPack.utils.WorldPreference
import com.richardluo.globalIconPack.utils.getOrNull
import com.richardluo.globalIconPack.utils.runCatchingToastOnMain
import kotlin.getValue

class IconPackUpdateReceiver : BroadcastReceiver() {
  private val iconPackDB by get { IconPackDB(MyApplication.context) }
  private val iconPackCache by get { createIconPackCacheWithThemeAware(MyApplication.context) }

  private fun getActivePack() = runCatching {
    // Not available while the Xposed service isn't connected. The app checks everything when opened
    WorldPreference.getInApp().activePack()
  }
    .getOrNull { Log.e(TAG, "", it) }

  /** [changedPack] isn't the active icon pack, but icons may have been picked from it. */
  private fun refreshOverrides(changedPack: String) {
    val activePack = getActivePack()?.takeIf { it.isNotEmpty() } ?: return
    runCatching {
      if (changedPack !in iconPackDB.getOverridePacks(activePack)) return
      iconPackCache.delete(changedPack)
      iconPackDB.refreshOverrides(iconPackCache[activePack])
      iconPackDB.syncOverridePacks(activePack)
    }
      .getOrNull { Log.e(TAG, "", it) }
  }

  override fun onReceive(context: Context, intent: Intent) {
    val action = intent.action ?: return
    val pack = intent.data?.schemeSpecificPart ?: return

    when (action) {
      Intent.ACTION_PACKAGE_REPLACED -> {
        if (pack == getActivePack())
          runCatchingToastOnMain(context) { iconPackDB.onIconPackChange(iconPackCache[pack]) }
        else refreshOverrides(pack)
      }
      // Its icons can't be loaded anymore, go back to the ones the apps would have without them
      Intent.ACTION_PACKAGE_FULLY_REMOVED -> refreshOverrides(pack)
    }
  }
}
