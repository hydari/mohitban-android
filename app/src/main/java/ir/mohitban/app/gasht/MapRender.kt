package ir.mohitban.app.gasht

import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max

/**
 * Draws the offline map of گشت‌یار (the downloaded county maps) onto a printed page, with the same Web Mercator
 * projection and zoom rule as the map on the screen. Everything drawn over it (areas, points, tracks, density) is
 * placed with the same [Frame], so the picture and the markers always agree.
 */
object MapRender {

    private const val HALF = 20_037_508.342_789
    private const val MAX_TILES = 150

    /**
     * A rectangle of the page ([left], [top], [width], [height] in points) showing the Mercator area with centre
     * ([cx], [cy]) at [mpp] metres per point.
     */
    class Frame(
        val left: Float, val top: Float, val width: Float, val height: Float,
        val cx: Double, val cy: Double, val mpp: Double,
    ) {
        fun x(p: GeoPoint): Float = (left + width / 2 + (Geo.mercatorX(p.lon) - cx) / mpp).toFloat()
        fun y(p: GeoPoint): Float = (top + height / 2 - (Geo.mercatorY(p.lat) - cy) / mpp).toFloat()
        /** Metres on the ground per point, as the scale bar needs (Mercator stretches with latitude). */
        val metresPerPt: Double get() = mpp * kotlin.math.cos(Math.toRadians(Geo.fromMercator(cx, cy).lat))
        val rect: RectF get() = RectF(left, top, left + width, top + height)
    }

    /**
     * The frame that shows all [points] (at least a 300 m square, with [margin] of the box free on each side).
     */
    fun frame(points: List<GeoPoint>, left: Float, top: Float, width: Float, height: Float, margin: Double = 0.11): Frame {
        val xs = points.map { Geo.mercatorX(it.lon) }
        val ys = points.map { Geo.mercatorY(it.lat) }
        val cx = if (xs.isEmpty()) 0.0 else (xs.min() + xs.max()) / 2
        val cy = if (ys.isEmpty()) 0.0 else (ys.min() + ys.max()) / 2
        val spanX = if (xs.isEmpty()) 300.0 else max(xs.max() - xs.min(), 300.0)
        val spanY = if (ys.isEmpty()) 300.0 else max(ys.max() - ys.min(), 300.0)
        val usable = 1 - 2 * margin
        val mpp = max(spanX / (width * usable), spanY / (height * usable))
        return Frame(left, top, width, height, cx, cy, mpp)
    }

    /**
     * Draws the map tiles that cover [f] onto [canvas] (inside the frame only). Returns false when [src] has no tile
     * there, so the caller can draw a plain background instead.
     */
    fun drawTiles(canvas: Canvas, src: TileSource, f: Frame): Boolean {
        val view = f.rect
        // the zoom that gives about one map pixel per point; the tile count is kept small (a far zoom is coarser)
        var z = floor(ln(156_543.033_928 / f.mpp) / ln(2.0) + 0.35).toInt().coerceIn(src.minZoom, src.maxZoom)
        val left = f.cx - f.width / 2 * f.mpp; val right = f.cx + f.width / 2 * f.mpp
        val top = f.cy + f.height / 2 * f.mpp; val bottom = f.cy - f.height / 2 * f.mpp
        fun ranges(zz: Int): IntArray {
            val n = 1 shl zz
            val tileM = 40_075_016.685_578 / n
            val x0 = floor((left + HALF) / tileM).toInt().coerceAtLeast(0)
            val x1 = floor((right + HALF) / tileM).toInt().coerceAtMost(n - 1)
            val y0 = floor((HALF - top) / tileM).toInt().coerceAtLeast(0)
            val y1 = floor((HALF - bottom) / tileM).toInt().coerceAtMost(n - 1)
            return intArrayOf(x0, x1, y0, y1)
        }
        var r = ranges(z)
        while (z > src.minZoom && (r[1] - r[0] + 1) * (r[3] - r[2] + 1) > MAX_TILES) { z--; r = ranges(z) }
        val n = 1 shl z
        val tileM = 40_075_016.685_578 / n
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        var any = false
        canvas.save()
        canvas.clipRect(view)
        for (x in r[0]..r[1]) for (y in r[2]..r[3]) {
            val bytes = src.tile(z, x, y) ?: continue
            val tile = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: continue
            any = true
            // the tile's corners in page points (Mercator to the frame)
            val l = f.left + f.width / 2 + ((-HALF + x * tileM) - f.cx) / f.mpp
            val t = f.top + f.height / 2 - ((HALF - y * tileM) - f.cy) / f.mpp
            val rr = f.left + f.width / 2 + ((-HALF + (x + 1) * tileM) - f.cx) / f.mpp
            val b = f.top + f.height / 2 - ((HALF - (y + 1) * tileM) - f.cy) / f.mpp
            canvas.drawBitmap(tile, null, RectF(l.toFloat(), t.toFloat(), rr.toFloat(), b.toFloat()), paint)
            tile.recycle()
        }
        canvas.restore()
        return any
    }
}
