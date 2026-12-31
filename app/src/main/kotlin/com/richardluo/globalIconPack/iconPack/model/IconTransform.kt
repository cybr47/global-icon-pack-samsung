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
 * How the icon of a single app is changed.
 *
 * @param scale on top of the general one
 * @param rotation around the Z axis, in degrees clockwise. The shape itself is not turned.
 * @param offsetX to the right, in percent of the icon size. Only the foreground of adaptive icons moves.
 * @param offsetY the same, down
 */
data class IconTransform(
  val scale: Float = 1f,
  val rotation: Float = 0f,
  val offsetX: Float = 0f,
  val offsetY: Float = 0f,
) {
  companion object {
    val NONE = IconTransform()

    val SCALE_RANGE = 0.1f..1.5f
    val ROTATION_RANGE = -180f..180f
    val OFFSET_RANGE = -50f..50f

    /** Finer steps can't be seen: icons are placed on whole pixels, 0.01 is about one at each side. */
    const val SCALE_STEP = 0.01f
    const val ROTATION_STEP = 1f
    const val OFFSET_STEP = 1f

    fun roundScale(scale: Float) = (scale / SCALE_STEP).roundToInt() / 100f

    /** To a tenth of a degree and into [ROTATION_RANGE], 270 is the same as -90. */
    fun normalizeRotation(degrees: Float): Float {
      val tenths = (degrees % 360 * 10).roundToInt()
      return when {
        tenths > 1800 -> tenths - 3600
        tenths < -1800 -> tenths + 3600
        else -> tenths
      } / 10f
    }

    /** To a tenth of a percent and into [OFFSET_RANGE] */
    fun roundOffset(percent: Float) = ((percent * 10).roundToInt() / 10f).coerceIn(OFFSET_RANGE)

    /** Null if a value is out of range or not a number. All but the scale may be missing. */
    fun of(
      scale: String?,
      rotation: String? = null,
      offsetX: String? = null,
      offsetY: String? = null,
    ): IconTransform? {
      fun parse(value: String?, range: ClosedFloatingPointRange<Float>) =
        (value ?: "0").toFloatOrNull()?.takeIf { it in range }
      return IconTransform(
        parse(scale, SCALE_RANGE) ?: return null,
        parse(rotation, ROTATION_RANGE) ?: return null,
        parse(offsetX, OFFSET_RANGE) ?: return null,
        parse(offsetY, OFFSET_RANGE) ?: return null,
      )
    }
  }
}

/**
 * The key is the package name, apps without a change are never stored.
 *
 * They belong to the icon pack, since they are chosen to suit the icons of that pack. They are kept in
 * the preferences and not in the database, so they also work for apps without a picked icon and in
 * local mode.
 */
typealias AppTransforms = Map<String, IconTransform>

private fun prefix(pack: String) = "$pack/"

// Entries look like "icon.pack/some.app=0.85,45.0,10.0,-5.0": scale, rotation, offset. Up to 0.9.1 they are
// shorter.
fun SharedPreferences.getAppTransforms(pack: String): AppTransforms = buildMap {
  val prefix = prefix(pack)
  this@getAppTransforms.get(AppPref.APP_TRANSFORMS).forEach {
    if (!it.startsWith(prefix)) return@forEach
    val values = it.substringAfterLast('=').split(',')
    val transform =
      IconTransform.of(values[0], values.getOrNull(1), values.getOrNull(2), values.getOrNull(3))
        ?: return@forEach
    if (transform != IconTransform.NONE)
      put(it.substring(prefix.length).substringBeforeLast('='), transform)
  }
}

/** For hooked apps. Without the preferences no icon is changed. */
context(xposed: XposedInterface)
fun loadAppTransforms(pack: String): AppTransforms =
  runCatching { AppPreference.get().getAppTransforms(pack) }.getOrNull { logE(it) }.orEmpty()

fun SharedPreferences.setAppTransforms(pack: String, transforms: AppTransforms) {
  val others = get(AppPref.APP_TRANSFORMS).filterNot { it.startsWith(prefix(pack)) }
  val own =
    transforms
      .filterValues { it != IconTransform.NONE }
      .map { (app, it) -> "${prefix(pack)}$app=${it.scale},${it.rotation},${it.offsetX},${it.offsetY}" }
  edit { putStringSet(AppPref.APP_TRANSFORMS.key, (others + own).toSet()) }
}
