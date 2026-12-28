package com.richardluo.globalIconPack.iconPack.model

import android.content.SharedPreferences
import com.richardluo.globalIconPack.Pref
import com.richardluo.globalIconPack.PrefEntry
import me.zhanghai.compose.preference.Preferences

/** The shape of shape only mode until another one is chosen. */
const val SUPERELLIPSE_SHAPE =
  "M100 50l-.005-1.569-.016-1.227-.025-1.123-.036-1.061-.046-1.016-.057-.981-.067-.953-.077-.928-.087-.908-.098-.89-.107-.872-.118-.857-.128-.843-.139-.83-.148-.817-.159-.805-.168-.794-.179-.783-.189-.772-.199-.762-.209-.752-.219-.743-.229-.733-.239-.723-.248-.714-.259-.705-.269-.696-.278-.688-.288-.678-.299-.67-.307-.66-.318-.653-.327-.643-.337-.635-.346-.626-.356-.617-.366-.609-.375-.6-.384-.592-.394-.583-.403-.574-.413-.566-.421-.556-.432-.548-.44-.54-.449-.53-.459-.521-.468-.513-.477-.504-.485-.495-.495-.485-.504-.477-.513-.468-.521-.459-.53-.449-.54-.44-.548-.432-.556-.421-.566-.413-.574-.403-.583-.394-.592-.384-.6-.375-.609-.366-.617-.356-.626-.346-.635-.337-.643-.327-.653-.318-.66-.307-.67-.299-.678-.288-.688-.278-.696-.269-.705-.259-.714-.248-.723-.239-.733-.229-.743-.219-.752-.209-.762-.199-.772-.189-.783-.179-.794-.168-.805-.159-.817-.148-.83-.139-.843-.128-.857-.118-.872-.107-.89-.098-.908-.087L57.93.252 56.977.185 55.996.128 54.98.082 53.919.046 52.796.021 51.569.005 50 0 48.431.005 47.204.021 46.081.046 45.02.082 44.004.128l-.981.057-.953.067-.928.077-.908.087-.89.098-.872.107-.857.118-.843.128-.83.139-.817.148-.805.159-.794.168-.783.179-.772.189-.762.199-.752.209-.743.219-.733.229-.723.239-.714.248-.705.259-.696.269-.688.278-.678.288-.67.299-.66.307-.653.318-.643.327-.635.337-.626.346-.617.356-.609.366-.6.375-.592.384-.583.394-.574.403-.566.413-.556.421-.548.432-.54.44-.53.449-.521.459-.513.468-.504.477-.495.485-.485.495-.477.504-.468.513-.459.521-.449.53-.44.54-.432.548-.421.556-.413.566-.403.574-.394.583-.384.592-.375.6-.366.609-.356.617-.346.626-.337.635-.327.643-.318.653-.307.66-.299.67-.288.678-.278.688-.269.696-.259.705-.248.714-.239.723-.229.733-.219.743-.209.752-.199.762-.189.772-.179.783-.168.794-.159.805-.148.817-.139.83-.128.843-.118.857-.107.872-.098.89-.087.908-.077.928-.067.953-.057.981L.082 45.02.046 46.081.021 47.204.005 48.431 0 50 .005 51.569.021 52.796.046 53.919.082 54.98.128 55.996l.057.981.067.953.077.928.087.908.098.89.107.872.118.857.128.843.139.83.148.817.159.805.168.794.179.783.189.772.199.762.209.752.219.743.229.733.239.723.248.714.259.705.269.696.278.688.288.678.299.67.307.66.318.653.327.643.337.635.346.626.356.617.366.609.375.6.384.592.394.583.403.574.413.566.421.556.432.548.44.54.449.53.459.521.468.513.477.504.485.495.495.485.504.477.513.468.521.459.53.449.54.44.548.432.556.421.566.413.574.403.583.394.592.384.6.375.609.366.617.356.626.346.635.337.643.327.653.318.66.307.67.299.678.288.688.278.696.269.705.259.714.248.723.239.733.229.743.219.752.209.762.199.772.189.783.179.794.168.805.159.817.148.83.139.843.128.857.118.872.107.89.098.908.087.928.077.953.067.981.057 1.016.046 1.061.036 1.123.025 1.227.016L50 100l1.569-.005 1.227-.016 1.123-.025 1.061-.036 1.016-.046.981-.057.953-.067.928-.077.908-.087.89-.098.872-.107.857-.118.843-.128.83-.139.817-.148.805-.159.794-.168.783-.179.772-.189.762-.199.752-.209.743-.219.733-.229.723-.239.714-.248.705-.259.696-.269.688-.278.678-.288.67-.299.66-.307.653-.318.643-.327.635-.337.626-.346.617-.356.609-.366.6-.375.592-.384.583-.394.574-.403.566-.413.556-.421.548-.432.54-.44.53-.449.521-.459.513-.468.504-.477.495-.485.485-.495.477-.504.468-.513.459-.521.449-.53.44-.54.432-.548.421-.556.413-.566.403-.574.394-.583.384-.592.375-.6.366-.609.356-.617.346-.626.337-.635.327-.643.318-.653.307-.66.299-.67.288-.678.278-.688.269-.696.259-.705.248-.714.239-.723.229-.733.219-.743.209-.752.199-.762.189-.772.179-.783.168-.794.159-.805.148-.817.139-.83.128-.843.118-.857.107-.872.098-.89.087-.908.077-.928.067-.953.057-.981.046-1.016.036-1.061.025-1.123.016-1.227L100 50Z"

data class IconPackConfig(
  val iconPackAsFallback: Boolean = Pref.ICON_PACK_AS_FALLBACK.def,
  val iconFallback: Boolean = Pref.ICON_FALLBACK.def,
  val scale: Float? = null,
  val shape: String? = null,
  val shapeColor: Int = Pref.ICON_PACK_SHAPE_COLOR.def,
  val enableUpon: Boolean = true,
  val scaleOnlyForeground: Boolean = Pref.SCALE_ONLY_FOREGROUND.def,
  val backAsAdaptiveBack: Boolean = Pref.BACK_AS_ADAPTIVE_BACK.def,
  val nonAdaptiveScale: Float = Pref.NON_ADAPTIVE_SCALE.def,
  val convertToAdaptive: Boolean = Pref.CONVERT_TO_ADAPTIVE.def,
  /** There is no icon pack. Always use the fallback, with the chosen shape. */
  val shapeOnly: Boolean = Pref.SHAPE_ONLY.def,
  private val shapePackIcons: Boolean = Pref.SHAPE_PACK_ICONS.def,
) {
  /** Adaptive icons of the pack are cut to the chosen shape, not only the generated ones. */
  val shapesPackIcons
    get() = !shapeOnly && shapePackIcons && iconFallback && shape != null

  constructor(
    pref: Map<String, Any>
  ) : this(
    // An icon picked for an app has to reach its activities
    pref.get(Pref.SHAPE_ONLY) || pref.get(Pref.ICON_PACK_AS_FALLBACK),
    pref.get(Pref.SHAPE_ONLY) || pref.get(Pref.ICON_FALLBACK),
    if (pref.get(Pref.SHAPE_ONLY) || pref.get(Pref.OVERRIDE_ICON_FALLBACK))
      pref.get(Pref.ICON_PACK_SCALE)
    else null,
    if (pref.get(Pref.SHAPE_ONLY)) pref.get(Pref.ICON_PACK_SHAPE).ifEmpty { SUPERELLIPSE_SHAPE }
    else if (pref.get(Pref.OVERRIDE_ICON_FALLBACK))
      pref.get(Pref.ICON_PACK_SHAPE).takeIf { it.isNotEmpty() }
    else null,
    pref.get(Pref.ICON_PACK_SHAPE_COLOR),
    if (pref.get(Pref.OVERRIDE_ICON_FALLBACK)) pref.get(Pref.ICON_PACK_ENABLE_UPON) else true,
    pref.get(Pref.SCALE_ONLY_FOREGROUND),
    pref.get(Pref.BACK_AS_ADAPTIVE_BACK),
    pref.get(Pref.NON_ADAPTIVE_SCALE),
    pref.get(Pref.CONVERT_TO_ADAPTIVE),
    pref.get(Pref.SHAPE_ONLY),
    pref.get(Pref.SHAPE_PACK_ICONS),
  )

  @Suppress("UNCHECKED_CAST")
  constructor(pref: SharedPreferences) : this(pref.all as Map<String, Any>)

  constructor(pref: Preferences) : this(pref.asMap())
}

val defaultIconPackConfig = IconPackConfig()

private inline fun <reified T> Map<String, Any>.get(pair: PrefEntry<T>) =
  get(pair.key) as? T ?: pair.def
