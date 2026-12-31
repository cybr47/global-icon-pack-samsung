package com.richardluo.globalIconPack

import android.content.SharedPreferences
import android.graphics.Color
import me.zhanghai.compose.preference.Preferences

data class PrefEntry<out V>(val key: String, val def: V)

infix fun <V> String.defaultTo(def: V): PrefEntry<V> = PrefEntry(this, def)

const val MODE_SHARE = "share"
const val MODE_PROVIDER = "provider"
const val MODE_LOCAL = "local"

// Also runs Recents, the search and the edge panels
const val ONE_UI_HOME_PACKAGE = "com.sec.android.app.launcher"

object Pref {
  val MODE = "mode" defaultTo MODE_LOCAL
  val ICON_PACK = "iconPack" defaultTo ""
  val ICON_PACK_AS_FALLBACK = "iconPackAsFallback" defaultTo true
  // Samsung fork: no icon pack, only cut the stock icons to a shape
  val SHAPE_ONLY = "shapeOnly" defaultTo false
  val SHORTCUT = "shortcut" defaultTo true
  val FORCE_MONOCHROME = "forceMonochrome" defaultTo false

  val ICON_FALLBACK = "iconFallback" defaultTo true
  val SCALE_ONLY_FOREGROUND = "scaleOnlyForeground" defaultTo false
  val BACK_AS_ADAPTIVE_BACK = "backAsAdaptiveBack" defaultTo false
  val NON_ADAPTIVE_SCALE = "nonAdaptiveScale" defaultTo 1f
  val CONVERT_TO_ADAPTIVE = "convertToAdaptive" defaultTo true
  val OVERRIDE_ICON_FALLBACK = "overrideIconFallback" defaultTo false
  val ICON_PACK_SCALE = "iconPackScale" defaultTo 1f
  val ICON_PACK_SHAPE = "iconPackShapeMask" defaultTo ""
  val ICON_PACK_SHAPE_COLOR = "iconPackShapeColor" defaultTo Color.WHITE
  // Samsung fork: also cut the icons of the pack to the chosen shape
  val SHAPE_PACK_ICONS = "shapePackIcons" defaultTo true
  val ICON_PACK_ENABLE_UPON = "iconPackEnableUpon" defaultTo true

  val NO_SHADOW = "noShadow" defaultTo false

  // Samsung fork
  val SAMSUNG_NO_ICON_TRAY = "samsungNoIconTray" defaultTo true
  val SAMSUNG_HOME = "samsungHome" defaultTo true
  val SAMSUNG_LIVE_ICONS = "samsungLiveIcons" defaultTo true
  // Path of the folder shape, empty for the one of One UI
  val SAMSUNG_FOLDER_SHAPE = "samsungFolderShape" defaultTo ""
  val SAMSUNG_FOLDER_FOUR_ICONS = "samsungFolderFourIcons" defaultTo false
  val SAMSUNG_NOTIFICATION_ICON = "samsungNotificationIcon" defaultTo true
  val SAMSUNG_NOTIFICATION_FALLBACK = "samsungNotificationFallback" defaultTo true
}

object AppPref {
  val NEED_SETUP = "needSetup" defaultTo true
  val PATH = "PATH" defaultTo "iconPack.db"
  val LOCK_SETTINGS = "lockSettings" defaultTo false
  // Other icon packs that icons were picked from, see IconPackDB.syncOverridePacks()
  val OVERRIDE_PACKS = "overridePacks" defaultTo emptySet<String>()
  // Samsung fork: scale and rotation of single apps, see getAppTransforms(). Not in Pref, the settings screen writes
  // that file as a whole and would undo it
  val APP_TRANSFORMS = "appScales" defaultTo emptySet<String>()
}

fun SharedPreferences.get(pair: PrefEntry<String>) = getString(pair.key, pair.def) as String

fun SharedPreferences.get(pair: PrefEntry<Boolean>) = getBoolean(pair.key, pair.def)

fun SharedPreferences.get(pair: PrefEntry<Float>) = getFloat(pair.key, pair.def)

@JvmName("getStringSetPref")
fun SharedPreferences.get(pair: PrefEntry<Set<String>>): Set<String> =
  getStringSet(pair.key, pair.def) ?: pair.def

fun <T> Preferences.get(pair: PrefEntry<T>) = this[pair.key] ?: pair.def

/**
 * Stands in for the icon pack in shape only mode. This app has no icons to offer, so its table in the
 * database only holds the icons picked for single apps and everything else is up to the fallback.
 */
const val SHAPE_ONLY_PACK = BuildConfig.APPLICATION_ID

/** The icon pack in use, [SHAPE_ONLY_PACK] in shape only mode, empty if there is none. */
fun SharedPreferences.activePack() = if (get(Pref.SHAPE_ONLY)) SHAPE_ONLY_PACK else get(Pref.ICON_PACK)

fun Preferences.activePack() = if (get(Pref.SHAPE_ONLY)) SHAPE_ONLY_PACK else get(Pref.ICON_PACK)
