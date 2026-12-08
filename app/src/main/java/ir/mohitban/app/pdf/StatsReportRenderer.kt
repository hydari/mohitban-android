package ir.mohitban.app.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.pdf.PdfDocument
import ir.mohitban.app.R
import ir.mohitban.app.core.jalali.JalaliDate
import ir.mohitban.app.core.text.fa
import ir.mohitban.app.data.files.FileStore
import ir.mohitban.app.domain.model.RangerProfile
import ir.mohitban.app.gasht.GeoPoint
import ir.mohitban.app.pdf.PdfKit.Align
import ir.mohitban.app.stats.Incident
import ir.mohitban.app.gasht.Geo
import ir.mohitban.app.gasht.MapRender
import ir.mohitban.app.gasht.MapSet
import ir.mohitban.app.gasht.MapStore
import ir.mohitban.app.gasht.OfflineMap
import ir.mohitban.app.gasht.TileSource
import ir.mohitban.app.stats.PeriodStats
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** The projection of the map on the page (see [MapRender.Frame]). */
private typealias View = MapRender.Frame

/**
 * The official periodic statistics report (monthly, quarterly, six-monthly or yearly) for the department.
 * Page 1: letterhead, introduction, key figures, patrol coverage by area, wildlife and violations.
 * Page 2: the maps: violation and fire points with their density, and the most used patrol routes.
 * Further pages: full tables, month by month chart, conclusion and signatures.
 */
class StatsReportRenderer(private val context: Context, private val files: FileStore) {

    companion object {
        private const val W = 595f
        private const val H = 842f
        private const val M = 36f
        private const val BOTTOM = H - 48f
        private const val CONT_TOP = 64f
        private const val ROW_H = 18f
        private val RED = Color.rgb(198, 40, 40)
        private val ORANGE = Color.rgb(230, 120, 0)
        private val PURPLE = Color.rgb(123, 31, 162)
        private val BOX = Color.rgb(200, 209, 195)
    }

    private val emblem: Bitmap? by lazy { BitmapFactory.decodeResource(context.resources, R.drawable.doe_emblem) }

    private inner class Writer(val doc: PdfDocument, val s: PeriodStats, val p: RangerProfile?, val total: Int, val tiles: TileSource?) {
        var number = 0
        var page: PdfDocument.Page? = null
        lateinit var c: Canvas
        var y = 0f

        fun newPage() {
            finish()
            number++
            val pg = doc.startPage(PdfDocument.PageInfo.Builder(W.toInt(), H.toInt(), number).create())
            page = pg
            c = pg.canvas
            emblem?.let { PdfKit.bitmapFit(c, it, RectF(W / 2 - 150f, H / 2 - 150f, W / 2 + 150f, H / 2 + 150f), alpha = 10) }
            if (number == 1) y = header(c, s, p) else {
                PdfKit.line(c, "گزارش آماری ${s.range.period.title} | ${s.range.title.fa()}", W - M, 44f, PdfKit.text(9.5f, true, PdfKit.GREEN))
                c.drawLine(M, 52f, W - M, 52f, PdfKit.stroke(0.8f, PdfKit.GREEN))
                y = CONT_TOP
            }
        }

        fun need(h: Float) { if (page == null || y + h > BOTTOM) newPage() }

        fun finish() {
            val pg = page ?: return
            footer(pg.canvas, number, total)
            doc.finishPage(pg)
            page = null
        }
    }

    fun createPdf(s: PeriodStats, p: RangerProfile?): File {
        // the downloaded county maps of گشت‌یار (the same ones as on the patrol screen); none → plain background
        val maps = MapStore.list(context).mapNotNull { runCatching { OfflineMap(it) }.getOrNull() }
        val tiles: TileSource? = if (maps.isEmpty()) null else MapSet(maps)
        try {
            val probe = PdfDocument()
            val pages = runCatching { layout(Writer(probe, s, p, 0, tiles)) }.getOrDefault(3)
            probe.close()
            val doc = PdfDocument()
            layout(Writer(doc, s, p, pages, tiles))
            val out = File(files.cacheDir, "stats-${s.range.period.name.lowercase()}-${s.range.year}-${s.range.index}.pdf")
            FileOutputStream(out).use { doc.writeTo(it) }
            doc.close()
            return out
        } finally {
            maps.forEach { runCatching { it.close() } }
        }
    }

    private fun layout(w: Writer): Int {
        val s = w.s
        w.newPage()
        intro(w, s)
        figures(w, s)
        coverage(w, s, cap = 7)
        wildlifeByArea(w, s, cap = 4)
        violations(w, s, cap = 4)
        // page 2: the maps
        w.newPage()
        mapsPage(w, s)
        // the rest
        w.newPage()
        monthChart(w, s)
        if (s.areas.size > 7) coverage(w, s, cap = Int.MAX_VALUE, title = "جدول کامل پوشش گشت مناطق")
        speciesTable(w, s)
        landTable(w, s)
        conclusion(w, s)
        signatures(w, s)
        w.finish()
        return w.number
    }

    // ------------------------------------------------------------------ header

    private fun header(c: Canvas, s: PeriodStats, p: RangerProfile?): Float {
        emblem?.let { PdfKit.bitmapFit(c, it, RectF(W / 2 - 28f, 24f, W / 2 + 28f, 80f)) }
        PdfKit.line(c, "سازمان حفاظت محیط زیست", W / 2, 96f, PdfKit.text(11.5f, true), Align.CENTER)
        val province = p?.province.orEmpty().trim().removePrefix("استان").trim()
        PdfKit.fitLine(c, "اداره کل حفاظت محیط زیست استان $province", W / 2, 112f, PdfKit.text(10f, true, PdfKit.GREEN), 230f, Align.CENTER)

        val lab = PdfKit.text(8.5f, false, PdfKit.MUTED)
        val v = PdfKit.text(9.5f, true)
        fun leftRtl(y: Float, l: String, t: String) {
            val lw = lab.measureText("$l: ")
            PdfKit.line(c, "$l:", M + 150f, y, lab, Align.RIGHT)
            PdfKit.fitLine(c, t, M + 150f - lw, y, v, 150f - lw, Align.RIGHT)
        }
        leftRtl(44f, "تاریخ تنظیم", JalaliDate.today().format().fa())
        leftRtl(60f, "شماره", "....................")
        leftRtl(76f, "پیوست", "ندارد")

        fun right(y: Float, l: String, t: String) {
            val lw = lab.measureText("$l: ")
            PdfKit.line(c, "$l:", W - M, y, lab, Align.RIGHT)
            PdfKit.fitLine(c, t.ifBlank { "—" }, W - M - lw, y, v, 170f - lw, Align.RIGHT)
        }
        right(40f, "تنظیم‌کننده", p?.fullName.orEmpty())
        right(55f, "درجه / سمت", listOf(p?.grade.orEmpty(), p?.rank.orEmpty()).filter { it.isNotBlank() }.distinct().joinToString(" | "))
        right(70f, "پاسگاه", p?.station.orEmpty())
        right(85f, "شهرستان", p?.city.orEmpty())

        c.drawLine(M, 126f, W - M, 126f, PdfKit.stroke(1.4f, PdfKit.GREEN))
        c.drawLine(M, 129f, W - M, 129f, PdfKit.stroke(0.5f, PdfKit.GREEN))
        PdfKit.line(c, "گزارش آماری ${s.range.period.title} پایش و گشت محیط‌بانی", W / 2, 150f, PdfKit.text(14f, true, PdfKit.GREEN), Align.CENTER)
        PdfKit.line(c, "دوره‌ی گزارش: ${s.range.title.fa()}", W / 2, 166f, PdfKit.text(9f, false, PdfKit.MUTED), Align.CENTER)
        return 178f
    }

    private fun footer(c: Canvas, page: Int, total: Int) {
        c.drawLine(M, H - 34f, W - M, H - 34f, PdfKit.stroke(0.5f, Color.rgb(213, 220, 209)))
        val of = if (total > 0) " از ${total.fa()}" else ""
        PdfKit.line(
            c, "صفحه ${page.fa()}$of  |  تهیه‌شده با اپلیکیشن محیط‌یار نسخه ${ir.mohitban.app.BuildConfigCompat.versionName(context).fa()}",
            W / 2, H - 22f, PdfKit.text(7.5f, false, Color.rgb(122, 134, 118)), Align.CENTER,
        )
    }

    // ------------------------------------------------------------------ blocks

    private fun section(w: Writer, title: String) {
        w.need(22f + ROW_H * 2)
        val c = w.c
        c.drawRoundRect(RectF(M, w.y, W - M, w.y + 18f), 4f, 4f, PdfKit.fill(PdfKit.GREEN_LIGHT))
        c.drawRect(W - M - 4f, w.y, W - M, w.y + 18f, PdfKit.fill(PdfKit.GREEN))
        PdfKit.line(c, title, W - M - 10f, w.y + 12.8f, PdfKit.text(9.5f, true, PdfKit.GREEN))
        w.y += 22f
    }

    private fun paragraph(w: Writer, text: String, size: Float = 9.5f) {
        val p = PdfKit.text(size)
        val width = W - 2 * M
        val h = PdfKit.measure(text, width, p)
        w.need(h + 8f)
        w.y += PdfKit.paragraph(w.c, text, W - M, w.y, width, p) + 8f
    }

    private fun intro(w: Writer, s: PeriodStats) {
        val office = w.p?.city.orEmpty().ifBlank { "..........." }
        paragraph(
            w,
            "ریاست محترم اداره حفاظت محیط زیست شهرستان $office\nسلام علیکم\n" +
                "احتراماً، آمار پایش و گشت محیط‌بانی در دوره‌ی ${s.range.title.fa()} (از ${s.range.start.formatLong(false).fa()} تا ${s.range.end.formatLong(false).fa()}) " +
                "بر پایه‌ی گزارش‌های روزانه‌ی ثبت‌شده، مسیرهای گشت، نقاط تخلف و آتش‌سوزی و گزارش‌های تخلف اراضی ملی به شرح زیر تقدیم می‌شود. " +
                "نقشه‌ی تراکم تخلفات و مسیرهای پرتردد در صفحه‌ی دوم آمده است.",
        )
    }

    /** Six key figures in a row. */
    private fun figures(w: Writer, s: PeriodStats) {
        w.need(54f)
        val items = listOf(
            "گزارش روزانه" to s.reports.fa(),
            "روز گشت" to s.days.fa(),
            "مسافت گشت (کیلومتر)" to String.format(Locale.US, "%.1f", s.trackKm).fa(),
            "مشاهده‌ی حیات وحش" to s.wildlife.fa(),
            "تخلف" to s.violationsTotal.fa(),
            "آتش‌سوزی" to s.fires.fa(),
        )
        val gap = 6f
        val bw = (W - 2 * M - gap * 5) / 6
        var x = W - M
        items.forEachIndexed { i, (label, value) ->
            val r = RectF(x - bw, w.y, x, w.y + 44f)
            val hot = (i == 4 || i == 5) && value != "۰"
            w.c.drawRoundRect(r, 6f, 6f, PdfKit.fill(if (hot) Color.rgb(253, 236, 234) else PdfKit.GREEN_LIGHT))
            PdfKit.fitLine(w.c, value, r.centerX(), r.top + 21f, PdfKit.text(15f, true, if (hot) RED else PdfKit.GREEN), bw - 6f, Align.CENTER)
            PdfKit.fitLine(w.c, label, r.centerX(), r.top + 36f, PdfKit.text(7.5f, false, PdfKit.MUTED), bw - 4f, Align.CENTER)
            x -= bw + gap
        }
        w.y += 54f
    }

    /** A table whose columns are given right to left. */
    private fun table(w: Writer, heads: List<String>, widths: List<Float>, rows: List<List<String>>, textAlignFirstRight: Boolean = false) {
        fun row(top: Float, cells: List<String>, bold: Boolean, fill: Int?) {
            if (fill != null) w.c.drawRect(M, top, W - M, top + ROW_H, PdfKit.fill(fill))
            val line = PdfKit.stroke(0.6f, Color.rgb(170, 180, 166))
            w.c.drawRect(M, top, W - M, top + ROW_H, line)
            var x = W - M
            cells.forEachIndexed { i, t ->
                val paint = PdfKit.text(8.5f, bold, if (bold) PdfKit.GREEN else PdfKit.INK)
                if (i == 1 && textAlignFirstRight) PdfKit.fitLine(w.c, t, x - 4f, top + 12.5f, paint, widths[i] - 8f, Align.RIGHT)
                else PdfKit.fitLine(w.c, t, x - widths[i] / 2, top + 12.5f, paint, widths[i] - 6f, Align.CENTER)
                x -= widths[i]
                if (i < cells.size - 1) w.c.drawLine(x, top, x, top + ROW_H, line)
            }
        }
        w.need(ROW_H * 2)
        row(w.y, heads, true, PdfKit.GREEN_LIGHT); w.y += ROW_H
        rows.forEachIndexed { i, r ->
            if (w.y + ROW_H > BOTTOM) { w.newPage(); row(w.y, heads, true, PdfKit.GREEN_LIGHT); w.y += ROW_H }
            row(w.y, r, false, if (i % 2 == 1) Color.rgb(248, 250, 247) else null)
            w.y += ROW_H
        }
        w.y += 8f
    }

    private fun coverage(w: Writer, s: PeriodStats, cap: Int, title: String = "پوشش گشت به تفکیک منطقه (بیشترین تا کمترین پایش)") {
        section(w, title)
        if (s.areas.isEmpty()) { paragraph(w, "در این دوره گزارش روزانه‌ای ثبت نشده است."); return }
        val widths = listOf(30f, W - 2 * M - 30f - 5 * 48f, 48f, 48f, 48f, 48f, 48f)
        val rows = s.areas.take(cap).mapIndexed { i, a ->
            listOf((i + 1).fa(), a.area, a.patrols.fa(), a.days.fa(), "${a.foot.fa()} / ${a.vehicle.fa()}", a.wildlife.fa(), a.violations.fa())
        }
        table(w, listOf("ردیف", "منطقه", "تعداد گشت", "روز گشت", "پیاده / خودرو", "حیات وحش", "تخلف"), widths, rows, textAlignFirstRight = true)
        if (cap != Int.MAX_VALUE && s.areas.size > cap) paragraph(w, "(${(s.areas.size - cap).fa()} منطقه‌ی دیگر در جدول کامل صفحه‌ی بعد آمده است.)", 8.5f)
        val most = s.mostPatrolled
        val least = s.leastPatrolled
        if (cap != Int.MAX_VALUE && most != null) {
            paragraph(
                w,
                "بیشترین پایش: ${most.area} با ${most.patrols.fa()} گشت در ${most.days.fa()} روز." +
                    (if (least != null) " کمترین پایش: ${least.area} با ${least.patrols.fa()} گشت؛ پیشنهاد می‌شود برنامه‌ی گشت این منطقه تقویت شود." else ""),
                9f,
            )
        }
    }

    private fun wildlifeByArea(w: Writer, s: PeriodStats, cap: Int) {
        section(w, "وضعیت مشاهده‌ی حیات وحش به تفکیک منطقه")
        val list = s.areas.filter { it.wildlife > 0 }.sortedByDescending { it.wildlife }.take(cap)
        if (list.isEmpty()) { paragraph(w, "مشاهده‌ی حیات وحش ثبت نشده است."); return }
        val widths = listOf(30f, 150f, 52f, 46f, W - 2 * M - 30f - 150f - 52f - 46f)
        table(
            w, listOf("ردیف", "منطقه", "تعداد مشاهده", "گونه", "گونه‌های بیشتر دیده‌شده"), widths,
            list.mapIndexed { i, a -> listOf((i + 1).fa(), a.area, a.wildlife.fa(), a.species.fa(), a.topSpecies.joinToString("، ") { "${it.first} (${it.second.fa()})" }) },
            textAlignFirstRight = true,
        )
        val top = list.first()
        paragraph(w, "بیشترین فراوانی حیات وحش در منطقه‌ی ${top.area} با ${top.wildlife.fa()} مشاهده ثبت شده است.", 9f)
    }

    private fun violations(w: Writer, s: PeriodStats, cap: Int) {
        section(w, "تخلفات و آتش‌سوزی‌ها")
        val rows = ArrayList<List<String>>()
        s.areas.filter { it.violations > 0 }.sortedByDescending { it.violations }.take(cap).forEach {
            rows += listOf("منطقه: ${it.area}", it.destruction.fa(), it.poaching.fa(), "—")
        }
        if (s.landCount > 0) rows += listOf("تخلف اراضی ملی (${s.landByCounty.take(3).joinToString("، ") { "${it.first}: ${it.second.fa()}" }})", "—", "—", s.landCount.fa())
        if (s.violationPoints > 0) rows += listOf("نقاط تخلف علامت‌گذاری‌شده در گشت‌یار", "—", "—", s.violationPoints.fa())
        if (s.fires > 0) rows += listOf("نقاط آتش‌سوزی علامت‌گذاری‌شده در گشت‌یار", "—", "—", s.fires.fa())
        if (rows.isEmpty()) { paragraph(w, "تخلف یا آتش‌سوزی در این دوره ثبت نشده است."); return }
        table(w, listOf("ردیف", "مورد / محل", "تخریب", "شکار", "سایر"), listOf(30f, W - 2 * M - 30f - 3 * 56f, 56f, 56f, 56f),
            rows.mapIndexed { i, r -> listOf((i + 1).fa()) + r }, textAlignFirstRight = true)
        if (s.landAreaSqm > 0) paragraph(w, "مجموع مساحت اندازه‌گیری‌شده‌ی تخلفات اراضی ملی: ${String.format(Locale.US, "%.0f", s.landAreaSqm).fa()} متر مربع (${String.format(Locale.US, "%.2f", s.landAreaSqm / 10_000).fa()} هکتار).", 9f)
    }

    // ------------------------------------------------------------------ maps (page 2)

    private fun mapsPage(w: Writer, s: PeriodStats) {
        val pts = s.incidents.map { it.point } + s.tracks.flatten()
        val mapH = 314f
        section(w, "نقشه‌ی تراکم تخلفات و آتش‌سوزی‌ها")
        drawMap(w, pts, mapH) { c, v -> incidentLayer(c, v, s.incidents) }
        w.y += mapH + 4f
        legendIncidents(w, s)
        section(w, "نقشه‌ی پرتردد‌ترین مسیرهای گشت")
        drawMap(w, pts, mapH) { c, v -> trackLayer(c, v, s.tracks) }
        w.y += mapH + 4f
        legendTracks(w, s)
    }

    private fun drawMap(w: Writer, pts: List<GeoPoint>, h: Float, layer: (Canvas, View) -> Unit) {
        val c = w.c
        val box = RectF(M, w.y, W - M, w.y + h)
        c.drawRect(box, PdfKit.fill(Color.rgb(250, 252, 249)))
        c.drawRect(box, PdfKit.stroke(0.8f, PdfKit.GREEN))
        if (pts.isEmpty()) {
            PdfKit.line(c, "داده‌ای با مختصات در این دوره ثبت نشده است.", box.centerX(), box.centerY(), PdfKit.text(10f, false, PdfKit.MUTED), Align.CENTER)
            PdfKit.line(c, "(مسیر گشت، نقطه‌ی تخلف و آتش‌سوزی را در گشت‌یار ثبت کنید.)", box.centerX(), box.centerY() + 16f, PdfKit.text(8.5f, false, PdfKit.MUTED), Align.CENTER)
            return
        }
        // the map of the downloaded county maps of گشت‌یار, drawn the same way as on the screen; without a map, a grid
        val inner = RectF(box.left + 30f, box.top + 14f, box.right - 14f, box.bottom - 24f)
        val v = MapRender.frame(pts, inner.left, inner.top, inner.width(), inner.height())
        c.save()
        c.clipRect(box)
        val drawn = w.tiles?.let { MapRender.drawTiles(c, it, v) } ?: false
        if (!drawn) grid(c, v, box)
        layer(c, v)
        c.restore()
        scaleBar(c, v, box)
        // north arrow
        PdfKit.line(c, "N", box.right - 14f, box.top + 22f, PdfKit.text(9f, true, PdfKit.GREEN), Align.CENTER)
        c.drawLine(box.right - 14f, box.top + 38f, box.right - 14f, box.top + 26f, PdfKit.stroke(1.2f, PdfKit.GREEN))
        c.drawLine(box.right - 14f, box.top + 26f, box.right - 17f, box.top + 31f, PdfKit.stroke(1.2f, PdfKit.GREEN))
        c.drawLine(box.right - 14f, box.top + 26f, box.right - 11f, box.top + 31f, PdfKit.stroke(1.2f, PdfKit.GREEN))
    }

    private fun niceStep(span: Double): Double {
        val raw = span / 4
        return listOf(0.0005, 0.001, 0.002, 0.005, 0.01, 0.02, 0.05, 0.1, 0.2, 0.5, 1.0, 2.0, 5.0).firstOrNull { it >= raw } ?: 5.0
    }

    /** Plain background with the latitude and longitude lines, used when no map is downloaded. */
    private fun grid(c: Canvas, v: View, box: RectF) {
        val line = PdfKit.stroke(0.4f, Color.rgb(222, 229, 218))
        val lab = PdfKit.text(6.5f, false, PdfKit.MUTED)
        c.drawRect(box, PdfKit.fill(Color.rgb(244, 247, 242)))
        val west = Geo.fromMercator(v.cx - v.width / 2 * v.mpp, v.cy).lon
        val east = Geo.fromMercator(v.cx + v.width / 2 * v.mpp, v.cy).lon
        val south = Geo.fromMercator(v.cx, v.cy - v.height / 2 * v.mpp).lat
        val north = Geo.fromMercator(v.cx, v.cy + v.height / 2 * v.mpp).lat
        val sLat = niceStep(north - south)
        var lat = Math.ceil(south / sLat) * sLat
        while (lat <= north) {
            val yy = v.y(GeoPoint(lat, west))
            if (yy > box.top + 6f && yy < box.bottom - 6f) {
                c.drawLine(box.left + 28f, yy, box.right, yy, line)
                PdfKit.line(c, String.format(Locale.US, "%.3f", lat), box.left + 26f, yy + 2.5f, lab, Align.RIGHT)
            }
            lat += sLat
        }
        val sLon = niceStep(east - west)
        var lon = Math.ceil(west / sLon) * sLon
        while (lon <= east) {
            val xx = v.x(GeoPoint(south, lon))
            if (xx > box.left + 34f && xx < box.right - 6f) {
                c.drawLine(xx, box.top, xx, box.bottom - 16f, line)
                PdfKit.line(c, String.format(Locale.US, "%.3f", lon), xx, box.bottom - 6f, lab, Align.CENTER)
            }
            lon += sLon
        }
    }

    private fun scaleBar(c: Canvas, v: View, box: RectF) {
        val target = box.width() * 0.2 * v.metresPerPt
        val metres = listOf(10, 20, 50, 100, 200, 500, 1000, 2000, 5000, 10_000, 20_000, 50_000, 100_000).lastOrNull { it <= target } ?: 10
        val len = (metres / v.metresPerPt).toFloat()
        val x0 = box.left + 40f; val y0 = box.bottom - 24f
        val p = PdfKit.stroke(1.6f, PdfKit.INK)
        c.drawLine(x0, y0, x0 + len, y0, p)
        c.drawLine(x0, y0 - 3f, x0, y0 + 3f, p)
        c.drawLine(x0 + len, y0 - 3f, x0 + len, y0 + 3f, p)
        PdfKit.line(c, if (metres >= 1000) "${(metres / 1000).fa()} کیلومتر" else "${metres.fa()} متر", x0 + len / 2, y0 - 5f, PdfKit.text(7f, true), Align.CENTER)
    }

    private fun kindColor(k: Char) = when (k) { 'F' -> ORANGE; 'L' -> PURPLE; else -> RED }

    /** Soft halos that add up where points are many, then a marker per point and a count where they overlap. */
    private fun incidentLayer(c: Canvas, v: View, incidents: List<Incident>) {
        incidents.forEach { i ->
            val x = v.x(i.point); val y = v.y(i.point)
            val col = kindColor(i.kind)
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(x, y, 34f, Color.argb(95, Color.red(col), Color.green(col), Color.blue(col)), Color.argb(0, Color.red(col), Color.green(col), Color.blue(col)), Shader.TileMode.CLAMP)
            }
            c.drawCircle(x, y, 34f, paint)
        }
        // clusters: points that fall in the same ~14 pt cell
        val cells = HashMap<Long, MutableList<Incident>>()
        incidents.forEach { i -> cells.getOrPut((v.x(i.point) / 14f).toLong() * 100000L + (v.y(i.point) / 14f).toLong()) { mutableListOf() }.add(i) }
        cells.values.forEach { list ->
            val x = list.map { v.x(it.point) }.average().toFloat(); val y = list.map { v.y(it.point) }.average().toFloat()
            val first = list.first()
            marker(c, first.kind, x, y)
            if (list.size > 1) {
                c.drawCircle(x + 7f, y - 7f, 5.5f, PdfKit.fill(Color.WHITE))
                c.drawCircle(x + 7f, y - 7f, 5.5f, PdfKit.stroke(0.8f, PdfKit.INK))
                PdfKit.line(c, list.size.fa(), x + 7f, y - 4.5f, PdfKit.text(7f, true), Align.CENTER)
            }
        }
    }

    private fun marker(c: Canvas, kind: Char, x: Float, y: Float) {
        val col = kindColor(kind)
        val fill = PdfKit.fill(col)
        val edge = PdfKit.stroke(1f, Color.WHITE)
        when (kind) {
            'F' -> { // fire: a triangle
                val p = Path().apply { moveTo(x, y - 6f); lineTo(x + 5.5f, y + 4f); lineTo(x - 5.5f, y + 4f); close() }
                c.drawPath(p, fill); c.drawPath(p, edge)
            }
            'L' -> { c.drawRect(x - 4.5f, y - 4.5f, x + 4.5f, y + 4.5f, fill); c.drawRect(x - 4.5f, y - 4.5f, x + 4.5f, y + 4.5f, edge) }
            else -> { c.drawCircle(x, y, 4.5f, fill); c.drawCircle(x, y, 4.5f, edge) }
        }
    }

    private fun legendIncidents(w: Writer, s: PeriodStats) {
        val c = w.c
        val t = PdfKit.text(8f, false, PdfKit.INK)
        var x = W - M - 4f
        val y = w.y + 8f
        listOf(
            Triple('V', "نقطه‌ی تخلف", s.incidents.count { it.kind == 'V' }),
            Triple('F', "آتش‌سوزی", s.incidents.count { it.kind == 'F' }),
            Triple('L', "تخلف اراضی ملی", s.incidents.count { it.kind == 'L' }),
        ).forEach { (k, label, n) ->
            marker(c, k, x - 6f, y - 3f)
            val text = "$label (${n.fa()})"
            PdfKit.line(c, text, x - 16f, y, t)
            x -= 16f + t.measureText(text) + 24f
        }
        val dense = s.incidents.groupBy { "${(it.point.lat * 200).roundToInt()}:${(it.point.lon * 200).roundToInt()}" }.values.maxByOrNull { it.size }
        val note = if (dense != null && dense.size >= 2) "پرتراکم‌ترین نقطه: ${dense.size.fa()} مورد در شعاع حدود ۳۰۰ متر" else "رنگ پررنگ‌تر یعنی تراکم بیشتر"
        PdfKit.line(c, note, M + 4f, y, PdfKit.text(8f, true, RED), Align.LEFT)
        w.y += 18f
    }

    /** Cells that the routes cross, coloured by how many different patrols crossed them, with the routes on top. */
    private fun trackLayer(c: Canvas, v: View, tracks: List<List<GeoPoint>>) {
        val cell = 7f
        val counts = HashMap<Long, Int>()
        tracks.forEach { tr ->
            val seen = HashSet<Long>()
            for (i in 0 until tr.size - 1) {
                val x0 = v.x(tr[i]); val y0 = v.y(tr[i]); val x1 = v.x(tr[i + 1]); val y1 = v.y(tr[i + 1])
                val n = max(1, (max(abs(x1 - x0), abs(y1 - y0)) / (cell / 2)).toInt())
                for (k in 0..n) {
                    val xx = x0 + (x1 - x0) * k / n; val yy = y0 + (y1 - y0) * k / n
                    seen += (xx / cell).toLong() * 100000L + (yy / cell).toLong()
                }
            }
            seen.forEach { counts[it] = (counts[it] ?: 0) + 1 }
        }
        val maxC = counts.values.maxOrNull() ?: 1
        counts.forEach { (key, n) ->
            val cx = (key / 100000L) * cell; val cy = (key % 100000L) * cell
            c.drawRect(cx, cy, cx + cell, cy + cell, PdfKit.fill(heat(n, maxC)))
        }
        val line = PdfKit.stroke(0.7f, Color.argb(190, 20, 70, 40))
        tracks.forEach { tr ->
            val path = Path()
            tr.forEachIndexed { i, p -> if (i == 0) path.moveTo(v.x(p), v.y(p)) else path.lineTo(v.x(p), v.y(p)) }
            c.drawPath(path, line)
        }
    }

    private fun heat(n: Int, max: Int): Int {
        val t = if (max <= 1) 0.6f else ((n - 1f) / (max - 1f)).coerceIn(0f, 1f)
        // light yellow, orange, red, dark red
        val r = (255 - 60 * t).toInt()
        val g = (225 - 190 * t).toInt()
        val b = (120 - 100 * t).toInt().coerceAtLeast(10)
        return Color.argb(215, r, g, b)
    }

    private fun legendTracks(w: Writer, s: PeriodStats) {
        val c = w.c
        val y = w.y + 8f
        val t = PdfKit.text(8f, false, PdfKit.INK)
        PdfKit.line(c, "پرتردد", W - M - 4f, y, t)
        val x0 = W - M - 4f - t.measureText("پرتردد") - 6f
        for (i in 0 until 6) c.drawRect(x0 - (i + 1) * 14f, y - 8f, x0 - i * 14f, y, PdfKit.fill(heat(i + 1, 6)))
        PdfKit.line(c, "کم‌تردد", x0 - 6 * 14f - 4f, y, t)
        PdfKit.line(
            c, "${s.tracks.size.fa()} مسیر گشت | مجموع ${String.format(Locale.US, "%.1f", s.trackKm).fa()} کیلومتر | خط سبز تیره: مسیر پیموده‌شده",
            M + 4f, y, PdfKit.text(8f, true, PdfKit.GREEN), Align.LEFT,
        )
        w.y += 18f
    }

    // ------------------------------------------------------------------ page 3+

    private fun monthChart(w: Writer, s: PeriodStats) {
        if (s.months.size < 2) return
        section(w, "روند ماهانه‌ی گشت و تخلف")
        val h = 120f
        w.need(h + 30f)
        val c = w.c
        val top = w.y
        val box = RectF(M, top, W - M, top + h)
        c.drawRoundRect(box, 5f, 5f, PdfKit.stroke(0.7f, BOX))
        val maxV = max(1, s.months.maxOf { max(it.patrols, it.violations) })
        val slot = (box.width() - 20f) / s.months.size
        s.months.forEachIndexed { i, m ->
            val right = box.right - 10f - i * slot
            val bw = min(14f, slot / 3)
            val base = box.bottom - 18f
            val full = h - 36f
            val ph = full * m.patrols / maxV
            val vh = full * m.violations / maxV
            c.drawRect(right - slot / 2 - bw, base - ph, right - slot / 2, base, PdfKit.fill(PdfKit.GREEN))
            c.drawRect(right - slot / 2, base - vh, right - slot / 2 + bw, base, PdfKit.fill(RED))
            PdfKit.line(c, m.patrols.fa(), right - slot / 2 - bw / 2, base - ph - 2f, PdfKit.text(7f, true, PdfKit.GREEN), Align.CENTER)
            if (m.violations > 0) PdfKit.line(c, m.violations.fa(), right - slot / 2 + bw / 2, base - vh - 2f, PdfKit.text(7f, true, RED), Align.CENTER)
            PdfKit.line(c, ir.mohitban.app.core.jalali.Jalali.MONTH_NAMES[m.month - 1], right - slot / 2, box.bottom - 6f, PdfKit.text(7.5f, false, PdfKit.INK), Align.CENTER)
        }
        PdfKit.line(c, "■ گشت", box.left + 50f, box.top + 12f, PdfKit.text(7.5f, true, PdfKit.GREEN), Align.LEFT)
        PdfKit.line(c, "■ تخلف", box.left + 8f, box.top + 12f, PdfKit.text(7.5f, true, RED), Align.LEFT)
        w.y = box.bottom + 10f
    }

    private fun speciesTable(w: Writer, s: PeriodStats) {
        if (s.species.isEmpty()) return
        section(w, "گونه‌های حیات وحش مشاهده‌شده در دوره (جمع همه‌ی مناطق)")
        val rows = s.species.take(30).mapIndexed { i, (name, n) -> listOf((i + 1).fa(), name, n.fa()) }
        table(w, listOf("ردیف", "نام گونه", "تعداد"), listOf(34f, W - 2 * M - 34f - 70f, 70f), rows, textAlignFirstRight = true)
    }

    private fun landTable(w: Writer, s: PeriodStats) {
        if (s.landByCounty.isEmpty()) return
        section(w, "تخلفات اراضی ملی به تفکیک شهرستان")
        table(w, listOf("ردیف", "شهرستان", "تعداد"), listOf(34f, W - 2 * M - 34f - 70f, 70f), s.landByCounty.mapIndexed { i, (n, c) -> listOf((i + 1).fa(), n, c.fa()) }, textAlignFirstRight = true)
    }

    private fun conclusion(w: Writer, s: PeriodStats) {
        section(w, "جمع‌بندی")
        val parts = ArrayList<String>()
        parts += "در دوره‌ی ${s.range.title.fa()} تعداد ${s.reports.fa()} گزارش روزانه در ${s.days.fa()} روز ثبت و ${String.format(Locale.US, "%.1f", s.trackKm).fa()} کیلومتر مسیر گشت ضبط شده است."
        s.mostPatrolled?.let { parts += "منطقه‌ی ${it.area} بیشترین پایش را داشته است." }
        s.leastPatrolled?.let { parts += "منطقه‌ی ${it.area} کمترین پایش را داشته و نیازمند توجه بیشتر است." }
        s.areas.maxByOrNull { it.wildlife }?.takeIf { it.wildlife > 0 }?.let { parts += "بیشترین مشاهده‌ی حیات وحش در منطقه‌ی ${it.area} (${it.wildlife.fa()} مشاهده) بوده است." }
        s.areas.maxByOrNull { it.violations }?.takeIf { it.violations > 0 }?.let { parts += "بیشترین گزارش تخلف روزانه مربوط به منطقه‌ی ${it.area} است." }
        if (s.fires > 0) parts += "${s.fires.fa()} نقطه‌ی آتش‌سوزی علامت‌گذاری شده است." else parts += "آتش‌سوزی علامت‌گذاری‌شده‌ای در دوره‌ی گزارش وجود ندارد."
        if (s.weather.isNotEmpty()) parts += "شرایط جوی ثبت‌شده در گشت‌ها: " + s.weather.joinToString("، ") { "${it.first.title} (${it.second.fa()} روز)" } + "."
        parts += "یادآوری: آمار هر منطقه بر پایه‌ی اولین منطقه‌ای است که محیط‌بان در گزارش روزانه نوشته است؛ مختصات تخلف و آتش‌سوزی از نقاط ثبت‌شده در گشت‌یار و گزارش‌های تخلف اراضی ملی گرفته شده است."
        paragraph(w, parts.joinToString("\n"), 9f)
    }

    private fun signatures(w: Writer, s: PeriodStats) {
        val bh = 96f
        w.need(bh + 18f)
        w.y += 6f
        val gap = 14f
        val bw = (W - 2 * M - gap) / 2
        val titles = listOf("تنظیم‌کننده: ${w.p?.fullName.orEmpty()}", "نظر و امضای رئیس اداره")
        var x = W - M
        titles.forEachIndexed { i, t ->
            val rr = RectF(x - bw, w.y, x, w.y + bh)
            if (i == 0) w.c.drawRoundRect(rr, 6f, 6f, PdfKit.stroke(0.7f, BOX)) else w.c.drawRoundRect(rr, 6f, 6f, PdfKit.dashed(0.9f, Color.rgb(140, 155, 138)))
            PdfKit.fitLine(w.c, if (i == 0) t else t, rr.centerX(), rr.top + 16f, PdfKit.text(9f, true), bw - 10f, Align.CENTER)
            if (i == 0) PdfKit.line(w.c, "امضا", rr.centerX(), rr.bottom - 10f, PdfKit.text(8.5f, false, PdfKit.MUTED), Align.CENTER)
            x -= bw + gap
        }
        w.y += bh + 8f
    }
}
