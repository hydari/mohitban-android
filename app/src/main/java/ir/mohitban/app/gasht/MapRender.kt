package ir.mohitban.app.gasht

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max

/**
 * Draws the same offline map the patrol screen uses (the downloaded county map) into a picture, with the drawn
 * area and the points on top, for the printed report. Same projection and zoom rule as the on-screen map.
 */
object MapRender {

    private const val HALF = 20_037_508.342_789
    private const val TILE_PX = 256

    /**
     * Returns the picture of [w] x [h] pixels centred on the area and points, or null when no map is available.
     * [polygon] is drawn closed (an area); [points] are numbered in order.
     */
    fun render(src: TileSource, polygon: List<GeoPoint>, points: List<GeoPoint>, w: Int, h: Int): Bitmap? {
        val all = polygon + points
        if (all.isEmpty()) return null
        val xs = all.map { Geo.mercatorX(it.lon) }
        val ys = all.map { Geo.mercatorY(it.lat) }
        val cx = (xs.min() + xs.max()) / 2
        val cy = (ys.min() + ys.max()) / 2
        // a fixed minimum extent (about 150 m) so one point is not magnified endlessly; 22 % margin around the data
        val spanX = max(xs.max() - xs.min(), 300.0)
        val spanY = max(ys.max() - ys.min(), 300.0)
        val mpp = max(spanX / (w * 0.78), spanY / (h * 0.78))
        val zoomF = ln(156_543.033_928 / mpp) / ln(2.0)
        val z = floor(zoomF + 0.35).toInt().coerceIn(src.minZoom, src.maxZoom)
        val n = 1 shl z
        val tileM = 40_075_016.685_578 / n

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawColor(Color.rgb(244, 247, 242))
        fun sx(mx: Double) = (w / 2.0 + (mx - cx) / mpp).toFloat()
        fun sy(my: Double) = (h / 2.0 - (my - cy) / mpp).toFloat()

        // the tiles that cover the picture
        val left = cx - w / 2.0 * mpp; val right = cx + w / 2.0 * mpp
        val top = cy + h / 2.0 * mpp; val bottom = cy - h / 2.0 * mpp
        val x0 = floor((left + HALF) / tileM).toInt().coerceAtLeast(0)
        val x1 = floor((right + HALF) / tileM).toInt().coerceAtMost(n - 1)
        val y0 = floor((HALF - top) / tileM).toInt().coerceAtLeast(0)
        val y1 = floor((HALF - bottom) / tileM).toInt().coerceAtMost(n - 1)
        val drawn = (x1 - x0 + 1) * (y1 - y0 + 1)
        if (drawn > 120) return null
        var any = false
        val bmpPaint = Paint(Paint.FILTER_BITMAP_FLAG)
        for (x in x0..x1) for (y in y0..y1) {
            val bytes = src.tile(z, x, y) ?: continue
            val tile = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: continue
            any = true
            val l = sx(-HALF + x * tileM); val t = sy(HALF - y * tileM)
            val r = sx(-HALF + (x + 1) * tileM); val b = sy(HALF - (y + 1) * tileM)
            c.drawBitmap(tile, null, android.graphics.RectF(l, t, r, b), bmpPaint)
            tile.recycle()
        }
        if (!any) { out.recycle(); return null }

        if (polygon.size >= 3) {
            val path = Path()
            polygon.forEachIndexed { i, p ->
                val px = sx(Geo.mercatorX(p.lon)); val py = sy(Geo.mercatorY(p.lat))
                if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            path.close()
            c.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(70, 198, 40, 40); style = Paint.Style.FILL })
            c.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(198, 40, 40); style = Paint.Style.STROKE; strokeWidth = 4f })
        }
        val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(31, 107, 58) }
        val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.STROKE; strokeWidth = 3f }
        val label = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 26f; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.LEFT }
        points.forEachIndexed { i, p ->
            val px = sx(Geo.mercatorX(p.lon)); val py = sy(Geo.mercatorY(p.lat))
            c.drawCircle(px, py, 12f, dot); c.drawCircle(px, py, 12f, edge)
            c.drawText((i + 1).toString(), px + 14f, py - 10f, label)
        }
        return out
    }
}
