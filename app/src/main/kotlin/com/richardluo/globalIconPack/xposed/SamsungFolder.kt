package com.richardluo.globalIconPack.xposed

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.RectF
import androidx.core.graphics.PathParser
import com.richardluo.globalIconPack.utils.Logger.logD
import com.richardluo.globalIconPack.utils.Logger.logE
import com.richardluo.globalIconPack.utils.PathDrawable
import com.richardluo.globalIconPack.utils.allConstructors
import com.richardluo.globalIconPack.utils.allMethods
import com.richardluo.globalIconPack.utils.classOf
import com.richardluo.globalIconPack.utils.deoptimize
import com.richardluo.globalIconPack.utils.field
import com.richardluo.globalIconPack.utils.getOrNull
import com.richardluo.globalIconPack.utils.hookCompat
import io.github.libxposed.api.XposedInterface
import io.github.libxposed.api.XposedModuleInterface
import kotlin.math.roundToInt

/**
 * Samsung only: the closed folders of One UI Home. Every size, position and shape comes from its
 * FolderPreviewDrawer. The animations for opening, closing, creating and dropping into a folder ask
 * the same object where to start and end, so they follow without a hook of their own. The approach
 * was learned from Material One (github.com/cybr47/Material-One).
 *
 * @param shape path in a 100x100 viewport, empty for the one of One UI
 * @param fourIcons show four big icons instead of nine small ones
 */
class SamsungFolder(private val shape: String, private val fourIcons: Boolean) : Hook {
  companion object {
    private const val STOCK_GRID = 3
    private const val GRID = 2

    // Parts of the folder size. The corners of four square icons just fit into a circle.
    private const val ICON_RATIO = 0.3f
    private const val GAP_RATIO = 0.04f

    // The mask of One UI is 180px wide with a margin of 3px
    private const val MARGIN_RATIO = 3 / 180f
    // One UI enlarges it, which would blur the edge
    private const val MASK_SCALE = 2
    // One UI leaves folders this transparent to the wallpaper
    private const val MIN_ALPHA = 0x10

    /** The [shape] as a replacement for the mask [stock], null if the path can't be drawn. */
    fun createMask(shape: String, stock: Bitmap): Bitmap? {
      val path = runCatching { PathParser.createPathFromPathData(shape) }.getOrNull { logE(it) }
      if (path == null || path.isEmpty) return null
      if (RectF().also { path.computeBounds(it, true) }.isEmpty) return null
      return createBlank(stock).also {
        val margin = (it.width * MARGIN_RATIO).roundToInt()
        val canvas = Canvas(it)
        // PathDrawable only uses the size of its bounds
        canvas.translate(margin.toFloat(), margin.toFloat())
        PathDrawable(path, Color.BLACK).run {
          setBounds(0, 0, it.width - 2 * margin, it.height - 2 * margin)
          draw(canvas)
        }
      }
    }

    fun createBlank(stock: Bitmap): Bitmap =
      Bitmap.createBitmap(
          stock.width * MASK_SCALE,
          stock.height * MASK_SCALE,
          Bitmap.Config.ARGB_8888,
        )
        .also { it.density = stock.density }
  }

  /** Replaces a bitmap that One UI Home keeps, and is made again only when that one is. */
  private class Replacement(private val create: (Bitmap) -> Bitmap?) {
    private var stock: Bitmap? = null
    private var ours: Bitmap? = null

    @Synchronized
    fun get(stock: Bitmap): Bitmap? {
      if (this.stock !== stock) {
        ours = create(stock)
        this.stock = stock
      }
      return ours
    }
  }

  context(xposed: XposedInterface)
  override fun onHookOneUIHome(param: XposedModuleInterface.PackageReadyParam) {
    if (shape.isEmpty() && !fourIcons) return
    val drawer = classOf("com.honeyspace.ui.common.folder.FolderPreviewDrawerImpl", param) ?: return
    if (fourIcons) hookGrid(drawer)
    if (shape.isNotEmpty()) hookShape(drawer)
  }

  /** A grid that was chosen in Home Up stays. */
  context(xposed: XposedInterface)
  private fun hookGrid(drawer: Class<*>) {
    val gridF = drawer.field("iconPreviewGrid") ?: return
    drawer.allConstructors().hookCompat {
      after { if (gridF.getInt(thisObject) == STOCK_GRID) gridF.setInt(thisObject, GRID) }
    }
    drawer.allMethods("setIconPreviewGrid", Int::class.java).hookCompat {
      before { if (args[0] == STOCK_GRID) args[0] = GRID }
    }

    // Calls the two below
    drawer.allMethods("getChildPosition").deoptimize()
    drawer.allMethods("getSizeRatio").hookCompat {
      before { if (gridF.getInt(thisObject) == GRID) result = ICON_RATIO }
    }
    drawer.allMethods("getGapRatio").hookCompat {
      before { if (gridF.getInt(thisObject) == GRID) result = GAP_RATIO }
    }
  }

  context(xposed: XposedInterface)
  private fun hookShape(drawer: Class<*>) {
    val getBgMask = drawer.allMethods("getBgMask")
    val getShadow = drawer.allMethods("getShadow")
    val createBackground =
      drawer.allMethods(
        "createBackgroundBitmap",
        Context::class.java,
        Int::class.java,
        Bitmap::class.java,
        Boolean::class.java,
        Int::class.java,
        Boolean::class.java,
        Boolean::class.java,
      )
    if (getBgMask.isEmpty() || getShadow.isEmpty() || createBackground.isEmpty()) {
      logD("Unknown One UI Home folders, leave their shape alone")
      return
    }

    val mask = Replacement { createMask(shape, it) }
    // Has the outline of One UI's own shape painted in
    val shadow = Replacement { createBlank(it) }
    // Also cuts the blur behind the folder
    getBgMask.hookCompat {
      after { (result as? Bitmap)?.let { stock -> mask.get(stock)?.let { result = it } } }
    }
    getShadow.hookCompat { after { (result as? Bitmap)?.let { result = shadow.get(it) } } }

    drawer.allMethods("drawShadow").deoptimize()
    createBackground.deoptimize()
    createBackground.hookCompat {
      before {
        // Draw the shape, not the folder picture of a theme. A see-through folder was chosen as such.
        if (Color.alpha(args[4] as Int) > MIN_ALPHA) args[3] = true
      }
    }
  }
}
