package com.richardluo.globalIconPack.utils

import java.io.ByteArrayInputStream
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

/**
 * Turns the source of an Android vector drawable into SVG. The system only reads compiled vector
 * drawables from the resources of an app.
 */
object VectorToSvg {
  private const val ANDROID_NS = "http://schemas.android.com/apk/res/android"

  fun convert(xml: ByteArray): String {
    val root =
      DocumentBuilderFactory.newInstance()
        .apply { isNamespaceAware = true }
        .newDocumentBuilder()
        .parse(ByteArrayInputStream(xml))
        .documentElement
    require(root.localName == "vector") { "Not a vector drawable" }
    return Converter(root).convert()
  }

  private class Converter(private val root: Element) {
    private val defs = StringBuilder()
    private var defCount = 0
    // Icons made for the action bar are white and get their colour from the tint
    private val tint = root["tint"]?.takeIf { it.startsWith("#") }?.let { parseColor(it) }

    fun convert(): String {
      val width = root.float("viewportWidth", 24f)
      val height = root.float("viewportHeight", 24f)
      val body = StringBuilder().also { it.children(root) }
      return "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"$width\" height=\"$height\" " +
        "viewBox=\"0 0 $width $height\"><defs>$defs</defs>" +
        "<g opacity=\"${root.float("alpha", 1f)}\">$body</g></svg>"
    }

    private fun StringBuilder.children(parent: Element) {
      var clips = 0
      parent.elements().forEach {
        when (it.localName) {
          "group" -> group(it)
          "path" -> path(it)
          // Cuts everything that follows in the same group
          "clip-path" -> {
            val id = "d${defCount++}"
            defs.append("<clipPath id=\"$id\"><path d=\"${it.pathData()}\"/></clipPath>")
            append("<g clip-path=\"url(#$id)\">")
            clips++
          }
        }
      }
      repeat(clips) { append("</g>") }
    }

    private fun StringBuilder.group(e: Element) {
      val pivotX = e.float("pivotX", 0f)
      val pivotY = e.float("pivotY", 0f)
      append(
        "<g transform=\"translate(${e.float("translateX", 0f) + pivotX} " +
          "${e.float("translateY", 0f) + pivotY}) rotate(${e.float("rotation", 0f)}) " +
          "scale(${e.float("scaleX", 1f)} ${e.float("scaleY", 1f)}) translate(${-pivotX} ${-pivotY})\">"
      )
      children(e)
      append("</g>")
    }

    private fun StringBuilder.path(e: Element) {
      append("<path d=\"${e.pathData()}\"")
      paint(e, "fill")
      if (e["fillType"] == "evenOdd") append(" fill-rule=\"evenodd\"")
      paint(e, "stroke")
      append(" stroke-width=\"${e.float("strokeWidth", 0f)}\"")
      append(" stroke-linecap=\"${e["strokeLineCap"] ?: "butt"}\"")
      append(" stroke-linejoin=\"${e["strokeLineJoin"] ?: "miter"}\"")
      append(" stroke-miterlimit=\"${e.float("strokeMiterLimit", 4f)}\"/>")
    }

    private fun StringBuilder.paint(e: Element, name: String) {
      val gradient =
        e.elements()
          .firstOrNull { it.localName == "attr" && it.getAttribute("name") == "android:${name}Color" }
          ?.elements()
          ?.firstOrNull { it.localName == "gradient" }
      val color = e["${name}Color"]?.let { parseColor(it) }
      if (gradient == null && color == null) {
        append(" $name=\"none\"")
        return
      }
      var alpha = e.float("${name}Alpha", 1f)
      if (gradient != null && tint == null) append(" $name=\"url(#${gradient(gradient)})\"")
      else {
        val shown = tint ?: color!!
        alpha *= shown.alpha
        if (tint != null && color != null) alpha *= color.alpha
        append(" $name=\"${shown.rgb}\"")
      }
      append(" $name-opacity=\"$alpha\"")
    }

    private fun gradient(e: Element): String {
      val id = "d${defCount++}"
      val stops = StringBuilder()
      fun stop(offset: Float, color: String?) {
        val color = parseColor(color ?: return) ?: Color("#000000", 0f)
        stops.append(
          "<stop offset=\"$offset\" stop-color=\"${color.rgb}\" stop-opacity=\"${color.alpha}\"/>"
        )
      }
      val items = e.elements().filter { it.localName == "item" }
      if (items.isNotEmpty()) items.forEach { stop(it.float("offset", 0f), it["color"]) }
      else {
        stop(0f, e["startColor"])
        stop(0.5f, e["centerColor"])
        stop(1f, e["endColor"])
      }
      val spread =
        when (e["tileMode"]) {
          "repeat" -> "repeat"
          "mirror" -> "reflect"
          else -> "pad"
        }
      val common = "id=\"$id\" gradientUnits=\"userSpaceOnUse\" spreadMethod=\"$spread\""
      // SVG has no sweep gradient, the radial one is the closest
      if ((e["type"] ?: "linear") == "linear")
        defs.append(
          "<linearGradient $common x1=\"${e.float("startX", 0f)}\" y1=\"${e.float("startY", 0f)}\" " +
            "x2=\"${e.float("endX", 0f)}\" y2=\"${e.float("endY", 0f)}\">$stops</linearGradient>"
        )
      else
        defs.append(
          "<radialGradient $common cx=\"${e.float("centerX", 0f)}\" cy=\"${e.float("centerY", 0f)}\" " +
            "r=\"${e.float("gradientRadius", root.float("viewportWidth", 24f) / 2)}\">$stops</radialGradient>"
        )
      return id
    }
  }

  private class Color(val rgb: String, val alpha: Float)

  /** Null if transparent. Colours of the theme or of other files are not known, take black. */
  private fun parseColor(value: String): Color? {
    if (!value.startsWith("#"))
      return when (value.substringAfterLast('/')) {
        "transparent" -> null
        "white" -> Color("#ffffff", 1f)
        else -> Color("#000000", 1f)
      }
    val hex =
      value.drop(1).let { if (it.length <= 4) it.map { c -> "$c$c" }.joinToString("") else it }
    require(hex.length == 6 || hex.length == 8) { "Unknown color $value" }
    val alpha = if (hex.length == 8) hex.take(2).toInt(16) / 255f else 1f
    return if (alpha == 0f) null else Color("#${hex.takeLast(6)}", alpha)
  }

  private operator fun Element.get(name: String) =
    getAttributeNS(ANDROID_NS, name).takeIf { it.isNotEmpty() }

  private fun Element.float(name: String, def: Float) = this[name]?.toFloatOrNull() ?: def

  private fun Element.pathData() =
    this["pathData"].orEmpty().filter { it.isLetterOrDigit() || it in " .,+-\n\r\t" }

  private fun Element.elements() =
    (0 until childNodes.length).mapNotNull { childNodes.item(it) as? Element }
}
