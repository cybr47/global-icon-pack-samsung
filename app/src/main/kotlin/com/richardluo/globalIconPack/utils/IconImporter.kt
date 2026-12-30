package com.richardluo.globalIconPack.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import android.os.Build
import androidx.core.graphics.createBitmap
import com.caverock.androidsvg.SVG
import com.richardluo.globalIconPack.iconPack.model.ImageIconEntry
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.util.zip.GZIPInputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Turns an image, SVG or vector drawable of the user into an icon. Hooked apps can't read the file, so
 * a small copy goes into the database.
 */
object IconImporter {
  // Large enough for the splash screen, and still small for every app that loads the database
  private const val SIZE = 320
  private const val MAX_SOURCE_SIZE = 1024
  private const val MAX_FILE_SIZE = 20 * 1024 * 1024

  fun import(context: Context, uri: Uri): ImageIconEntry =
    context.contentResolver.openInputStream(uri).use {
      import(it?.readLimited() ?: throw Exception("Can not open $uri"))
    }

  fun import(data: ByteArray): ImageIconEntry {
    val source = decode(data)
    val opaque = source.isOpaque()
    val icon = createBitmap(SIZE, SIZE)
    // Photos fill the icon, artwork with a transparent background is never cut
    val scale =
      SIZE.toFloat().let {
        if (opaque) max(it / source.width, it / source.height)
        else min(it / source.width, it / source.height)
      }
    val width = source.width * scale
    val height = source.height * scale
    val left = (SIZE - width) / 2
    val top = (SIZE - height) / 2
    Canvas(icon)
      .drawBitmap(
        source.shrinkTo(width.roundToInt(), height.roundToInt()),
        null,
        RectF(left, top, left + width, top + height),
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG or Paint.FILTER_BITMAP_FLAG),
      )
    // An SVG made of things the library does not know, for example. The app would have no icon
    if (!icon.anyRow { row -> row.any { it != 0 } }) throw Exception("Empty image")
    val bytes = ByteArrayOutputStream()
    @Suppress("DEPRECATION")
    if (!icon.compress(Bitmap.CompressFormat.WEBP, 95, bytes)) throw Exception("Can not save icon")
    return ImageIconEntry(bytes.toByteArray(), opaque)
  }

  private fun decode(data: ByteArray): Bitmap {
    if (data.size > 2 && data[0] == 0x1f.toByte() && data[1] == 0x8b.toByte())
      return decode(GZIPInputStream(ByteArrayInputStream(data)).use { it.readLimited() })
    // The type a file manager reports for these is not reliable
    val head = String(data, 0, min(data.size, 64), Charsets.UTF_8).trimStart('\uFEFF', ' ', '\n', '\r', '\t')
    if (!head.startsWith("<")) return decodeBitmap(data)
    val text = String(data, Charsets.UTF_8)
    val rootTag = ROOT_TAG.find(text.replace(COMMENT, ""))?.groupValues?.get(1)
    return renderSvg(if (rootTag == "vector") VectorToSvg.convert(data) else text)
  }

  private val COMMENT = Regex("<!--.*?-->", RegexOption.DOT_MATCHES_ALL)
  // The first tag, declarations start with ? or !
  private val ROOT_TAG = Regex("<([A-Za-z][\\w:.-]*)")

  private fun decodeBitmap(data: ByteArray): Bitmap =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P)
      ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(data))) { decoder, info, _ ->
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        val size = info.size
        val scale = MAX_SOURCE_SIZE.toFloat() / max(size.width, size.height)
        if (scale < 1f)
          decoder.setTargetSize(
            (size.width * scale).roundToInt().coerceAtLeast(1),
            (size.height * scale).roundToInt().coerceAtLeast(1),
          )
      }
    else {
      val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeByteArray(data, 0, data.size, options)
      options.inJustDecodeBounds = false
      options.inSampleSize = (max(options.outWidth, options.outHeight) / MAX_SOURCE_SIZE).coerceAtLeast(1)
      BitmapFactory.decodeByteArray(data, 0, data.size, options) ?: throw Exception("Not an image")
    }

  private fun renderSvg(text: String): Bitmap {
    val svg = SVG.getFromString(text)
    if (svg.documentViewBox == null) {
      val width = svg.documentWidth.takeIf { it > 0 } ?: 512f
      val height = svg.documentHeight.takeIf { it > 0 } ?: width
      svg.setDocumentViewBox(0f, 0f, width, height)
    }
    val box = svg.documentViewBox
    if (box.width() <= 0 || box.height() <= 0) throw Exception("Empty image")
    // Twice the size for smooth edges
    val scale = SIZE * 2 / max(box.width(), box.height())
    val width = (box.width() * scale).roundToInt().coerceAtLeast(1)
    val height = (box.height() * scale).roundToInt().coerceAtLeast(1)
    svg.setDocumentWidth(width.toFloat())
    svg.setDocumentHeight(height.toFloat())
    return createBitmap(width, height).also { svg.renderToCanvas(Canvas(it)) }
  }

  // Filtering only looks at the nearest pixels, so go down in halves
  private fun Bitmap.shrinkTo(width: Int, height: Int): Bitmap {
    var bitmap = this
    while (bitmap.width >= width * 2 && bitmap.height >= height * 2 && min(width, height) > 0)
      bitmap = Bitmap.createScaledBitmap(bitmap, bitmap.width / 2, bitmap.height / 2, true)
    return bitmap
  }

  private fun Bitmap.isOpaque() = !hasAlpha() || !anyRow { row -> row.any { it ushr 24 < 0xf0 } }

  private inline fun Bitmap.anyRow(test: (IntArray) -> Boolean): Boolean {
    val row = IntArray(width)
    for (y in 0 until height) {
      getPixels(row, 0, width, 0, y, width, 1)
      if (test(row)) return true
    }
    return false
  }

  private fun InputStream.readLimited(): ByteArray {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(64 * 1024)
    while (true) {
      val read = read(buffer)
      if (read < 0) return out.toByteArray()
      out.write(buffer, 0, read)
      if (out.size() > MAX_FILE_SIZE) throw Exception("The file is too large")
    }
  }
}
