package com.richardluo.globalIconPack.iconPack.model

import android.content.SharedPreferences
import androidx.core.content.edit
import com.richardluo.globalIconPack.AppPref
import com.richardluo.globalIconPack.get
import com.richardluo.globalIconPack.utils.AppPreference
import com.richardluo.globalIconPack.utils.Logger.logE
import com.richardluo.globalIconPack.utils.getOrNull
import io.github.libxposed.api.XposedInterface
import kotlin.math.roundToInt

/**
 * Scale of single apps, on top of the general one. The key is the package name, 1 is never stored.
 *
 * It belongs to the icon pack, since it is chosen to suit the icons of that pack. It is kept in the
 * preferences and not in the database, so it also works for apps without a picked icon and in local
 * mode.
 */
typealias AppScales = Map<String, Float>

val APP_SCALE_RANGE = 0.1f..1.5f

/** Finer steps can't be seen: icons are placed on whole pixels, 0.01 is about one at each side. */
const val SCALE_STEP = 0.01f

fun roundScale(scale: Float) = (scale / SCALE_STEP).roundToInt() / 100f

private fun prefix(pack: String) = "$pack/"

// Entries look like "icon.pack/some.app=0.85"
fun SharedPreferences.getAppScales(pack: String): AppScales = buildMap {
  val prefix = prefix(pack)
  this@getAppScales.get(AppPref.APP_SCALES).forEach {
    if (!it.startsWith(prefix)) return@forEach
    val scale = it.substringAfterLast('=').toFloatOrNull() ?: return@forEach
    if (scale in APP_SCALE_RANGE && scale != 1f)
      put(it.substring(prefix.length).substringBeforeLast('='), scale)
  }
}

/** For hooked apps. Without the preferences all icons have the general scale. */
context(xposed: XposedInterface)
fun loadAppScales(pack: String): AppScales =
  runCatching { AppPreference.get().getAppScales(pack) }.getOrNull { logE(it) }.orEmpty()

fun SharedPreferences.setAppScales(pack: String, scales: AppScales) {
  val others = get(AppPref.APP_SCALES).filterNot { it.startsWith(prefix(pack)) }
  val own = scales.filterValues { it != 1f }.map { (app, scale) -> "${prefix(pack)}$app=$scale" }
  edit { putStringSet(AppPref.APP_SCALES.key, (others + own).toSet()) }
}
