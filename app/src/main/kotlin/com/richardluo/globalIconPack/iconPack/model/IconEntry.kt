package com.richardluo.globalIconPack.iconPack.model

import android.content.pm.PackageItemInfo
import android.content.res.Resources
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.DrawableWrapper
import android.graphics.drawable.LayerDrawable
import android.os.Parcel
import androidx.core.graphics.drawable.toDrawable
import com.richardluo.globalIconPack.iconPack.model.IconEntry.Type
import com.richardluo.globalIconPack.utils.IconHelper
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.security.MessageDigest
import java.util.Calendar
import java.util.Objects
import kotlinx.parcelize.Parceler

interface IconEntry {
  enum class Type {
    Normal,
    Calendar,
    Clock,
    // Samsung fork
    Image,
  }

  val name: String
  val type: Type

  /** Chosen for the app of this entry */
  val transform: IconTransform
    get() = IconTransform.NONE

  fun getIcon(getIcon: (String) -> Drawable?): Drawable?

  fun addExtraTo(info: PackageItemInfo, id: Int) {}

  /** Move the hands of a clock icon returned by [getIcon] to the current time. */
  fun setTimeToNow(icon: Drawable) {}

  fun copyTo(
    component: String,
    newName: String,
    addAppfilter: (String) -> Unit,
    copyRes: (String, String) -> Unit,
  ) {}

  fun toByteArray(): ByteArray

  companion object {
    fun from(data: ByteArray): IconEntry =
      when (data[0]) {
        Type.Normal.ordinal.toByte() -> NormalIconEntry.from(data)
        Type.Calendar.ordinal.toByte() -> CalendarIconEntry.from(data)
        Type.Clock.ordinal.toByte() -> ClockIconEntry.from(data)
        Type.Image.ordinal.toByte() -> ImageIconEntry.from(data)
        else -> throw Exception("Broken data")
      }
  }
}

abstract class BasicIconEntry : IconEntry {
  override fun equals(other: Any?): Boolean =
    other is IconEntry && type == other.type && name == other.name

  override fun hashCode(): Int = Objects.hash(type, name)
}

class NormalIconEntry(override val name: String) : BasicIconEntry() {
  override val type = Type.Normal

  override fun getIcon(getIcon: (String) -> Drawable?) = getIcon(name)

  override fun copyTo(
    component: String,
    newName: String,
    addAppfilter: (String) -> Unit,
    copyRes: (String, String) -> Unit,
  ) {
    addAppfilter("<item component=\"${component}\" drawable=\"${newName}\"/>")
    copyRes(name, newName)
  }

  override fun toByteArray(): ByteArray =
    ByteArrayOutputStream()
      .also {
        DataOutputStream(it).use {
          it.writeByte(type.ordinal)
          it.writeUTF(name)
        }
      }
      .toByteArray()

  companion object {
    fun from(data: ByteArray) =
      DataInputStream(ByteArrayInputStream(data)).use {
        it.readByte()
        NormalIconEntry(it.readUTF())
      }
  }
}

class CalendarIconEntry(override val name: String) : BasicIconEntry() {
  override val type = Type.Calendar

  override fun getIcon(getIcon: (String) -> Drawable?) =
    getIcon("$name${Calendar.getInstance().get(Calendar.DAY_OF_MONTH)}")

  override fun copyTo(
    component: String,
    newName: String,
    addAppfilter: (String) -> Unit,
    copyRes: (String, String) -> Unit,
  ) {
    addAppfilter("<calendar component=\"${component}\" prefix=\"${newName}_\"/>")
    (1..31).forEach { copyRes("$name${it}", "${newName}_$it") }
  }

  override fun toByteArray(): ByteArray =
    ByteArrayOutputStream()
      .also {
        DataOutputStream(it).use {
          it.writeByte(type.ordinal)
          it.writeUTF(name)
        }
      }
      .toByteArray()

  companion object {
    fun from(data: ByteArray) =
      DataInputStream(ByteArrayInputStream(data)).use {
        it.readByte()
        CalendarIconEntry(it.readUTF())
      }
  }
}

data class ClockMetadata(
  val hourLayerIndex: Int,
  val minuteLayerIndex: Int,
  val secondLayerIndex: Int,
  val defaultHour: Int,
  val defaultMinute: Int,
  val defaultSecond: Int,
)

class ClockIconEntry(override val name: String, private val metadata: ClockMetadata) :
  BasicIconEntry() {
  override val type = Type.Clock

  override fun getIcon(getIcon: (String) -> Drawable?) = getIcon(name)

  override fun addExtraTo(info: PackageItemInfo, id: Int) {
    info.metaData?.apply {
      putInt(ROUND_ICON_METADATA_KEY, id)

      putInt(HOUR_INDEX_METADATA_KEY, metadata.hourLayerIndex)
      putInt(MINUTE_INDEX_METADATA_KEY, metadata.minuteLayerIndex)
      putInt(SECOND_INDEX_METADATA_KEY, metadata.secondLayerIndex)

      putInt(DEFAULT_HOUR_METADATA_KEY, metadata.defaultHour)
      putInt(DEFAULT_MINUTE_METADATA_KEY, metadata.defaultMinute)
      putInt(DEFAULT_SECOND_METADATA_KEY, metadata.defaultSecond)
    }
  }

  // Same levels as ClockDrawableWrapper in AOSP
  override fun setTimeToNow(icon: Drawable) {
    var drawable: Drawable? = icon
    // Shaped icons are nested: adaptive > scale > shape > adaptive > layers
    while (true)
      drawable =
        when (drawable) {
          is AdaptiveIconDrawable -> drawable.foreground
          is DrawableWrapper -> drawable.drawable
          else -> break
        }
    val layers = (drawable as? LayerDrawable)?.mutate() as? LayerDrawable ?: return
    fun layer(index: Int) =
      if (index in 0 until layers.numberOfLayers) layers.getDrawable(index) else null

    val now = Calendar.getInstance()
    val hour = now.get(Calendar.HOUR)
    val minute = now.get(Calendar.MINUTE)
    layer(metadata.hourLayerIndex)?.level = (12 - metadata.defaultHour + hour) % 12 * 60 + minute
    layer(metadata.minuteLayerIndex)?.level = hour * 60 + (60 - metadata.defaultMinute + minute) % 60
    // The icon is redrawn once a minute, a second hand would only stand still
    if (layer(metadata.secondLayerIndex) != null) layers.setDrawable(metadata.secondLayerIndex, null)
  }

  override fun copyTo(
    component: String,
    newName: String,
    addAppfilter: (String) -> Unit,
    copyRes: (String, String) -> Unit,
  ) {
    addAppfilter(
      "<dynamic-clock drawable=\"${newName}\" " +
        "hourLayerIndex=\"${metadata.hourLayerIndex}\" " +
        "minuteLayerIndex=\"${metadata.minuteLayerIndex}\" " +
        "secondLayerIndex=\"${metadata.secondLayerIndex}\" " +
        "defaultHour=\"${metadata.defaultHour}\" " +
        "defaultMinute=\"${metadata.defaultMinute}\" " +
        "defaultSecond=\"${metadata.defaultSecond}\" />"
    )
    addAppfilter("<item component=\"${component}\" drawable=\"${newName}\"/>")
    copyRes(name, newName)
  }

  override fun toByteArray(): ByteArray =
    ByteArrayOutputStream()
      .also {
        DataOutputStream(it).use {
          it.writeByte(type.ordinal)
          it.writeUTF(name)
          it.writeInt(metadata.hourLayerIndex)
          it.writeInt(metadata.minuteLayerIndex)
          it.writeInt(metadata.secondLayerIndex)
          it.writeInt(metadata.defaultHour)
          it.writeInt(metadata.defaultMinute)
          it.writeInt(metadata.defaultSecond)
        }
      }
      .toByteArray()

  companion object {
    private const val LAUNCHER_PACKAGE = "com.android.launcher3"
    private const val ROUND_ICON_METADATA_KEY = "$LAUNCHER_PACKAGE.LEVEL_PER_TICK_ICON_ROUND"
    private const val HOUR_INDEX_METADATA_KEY = "$LAUNCHER_PACKAGE.HOUR_LAYER_INDEX"
    private const val MINUTE_INDEX_METADATA_KEY = "$LAUNCHER_PACKAGE.MINUTE_LAYER_INDEX"
    private const val SECOND_INDEX_METADATA_KEY = "$LAUNCHER_PACKAGE.SECOND_LAYER_INDEX"
    private const val DEFAULT_HOUR_METADATA_KEY = "$LAUNCHER_PACKAGE.DEFAULT_HOUR"
    private const val DEFAULT_MINUTE_METADATA_KEY = "$LAUNCHER_PACKAGE.DEFAULT_MINUTE"
    private const val DEFAULT_SECOND_METADATA_KEY = "$LAUNCHER_PACKAGE.DEFAULT_SECOND"

    fun from(data: ByteArray) =
      DataInputStream(ByteArrayInputStream(data)).use {
        it.readByte()
        ClockIconEntry(
          it.readUTF(),
          ClockMetadata(
            it.readInt(),
            it.readInt(),
            it.readInt(),
            it.readInt(),
            it.readInt(),
            it.readInt(),
          ),
        )
      }
  }
}

/**
 * An image of the user instead of an icon of a pack. Hooked apps can't read the user's files, so the
 * entry holds the image itself.
 *
 * @param opaque it fills the whole square, so it has to be cut to a shape like an adaptive icon
 */
class ImageIconEntry(val image: ByteArray, val opaque: Boolean) : BasicIconEntry() {
  override val type = Type.Image

  // Tells images apart, in caches as well
  override val name =
    "image_" +
      MessageDigest.getInstance("SHA-1").digest(image).take(8).joinToString("") { "%02x".format(it) }

  override fun getIcon(getIcon: (String) -> Drawable?): Drawable? {
    val bitmap = BitmapFactory.decodeByteArray(image, 0, image.size) ?: return null
    val drawable = bitmap.toDrawable(Resources.getSystem()).apply { setAntiAlias(true) }
    return if (opaque)
      AdaptiveIconDrawable(Color.TRANSPARENT.toDrawable(), IconHelper.scale(drawable))
    else drawable
  }

  // Starts like the other entries, IconPackDB.updateIconId() reads type and name
  override fun toByteArray(): ByteArray =
    ByteArrayOutputStream()
      .also {
        DataOutputStream(it).use {
          it.writeByte(type.ordinal)
          it.writeUTF(name)
          it.writeBoolean(opaque)
          it.writeInt(image.size)
          it.write(image)
        }
      }
      .toByteArray()

  companion object {
    fun from(data: ByteArray) =
      DataInputStream(ByteArrayInputStream(data)).use {
        it.readByte()
        it.readUTF()
        val opaque = it.readBoolean()
        ImageIconEntry(ByteArray(it.readInt()).also { image -> it.readFully(image) }, opaque)
      }
  }
}

object IconEntryParceler : Parceler<IconEntry> {
  override fun IconEntry.write(parcel: Parcel, flags: Int) =
    toByteArray().let {
      parcel.writeInt(it.size)
      parcel.writeByteArray(it)
    }

  override fun create(parcel: Parcel) =
    ByteArray(parcel.readInt()).let {
      parcel.readByteArray(it)
      IconEntry.from(it)
    }
}
