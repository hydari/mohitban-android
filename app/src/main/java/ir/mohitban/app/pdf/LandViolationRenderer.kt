package ir.mohitban.app.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Path
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import ir.mohitban.app.R
import ir.mohitban.app.core.jalali.Jalali
import ir.mohitban.app.core.jalali.JalaliDate
import ir.mohitban.app.core.text.fa
import ir.mohitban.app.data.files.FileStore
import ir.mohitban.app.gasht.CoordFormat
import ir.mohitban.app.gasht.MapRender
import ir.mohitban.app.gasht.MapSet
import ir.mohitban.app.gasht.MapStore
import ir.mohitban.app.gasht.OfflineMap
import ir.mohitban.app.gasht.TileSource
import ir.mohitban.app.land.LandViolation
import ir.mohitban.app.land.PointMode
import ir.mohitban.app.pdf.PdfKit.Align
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

/**
 * The official A4 report of a violation on national land, addressed to the head of the office: the letterhead, the
 * offender, the place, every recorded point with its coordinates, the measured area, a sketch of the plot, the
 * description and the signatures.
 */
class LandViolationRenderer(private val context: Context, private val files: FileStore) {

    companion object {
        private const val W = 595f
        private const val H = 842f
        private const val M = 36f
        private const val BOTTOM = H - 48f
        private const val CONT_TOP = 64f
        private const val ROW_H = 18f
    }

    private val emblem: Bitmap? by lazy { BitmapFactory.decodeResource(context.resources, R.drawable.doe_emblem) }

    private inner class Writer(val doc: PdfDocument, val v: LandViolation, val total: Int) {
        var number = 0
        var page: PdfDocument.Page? = null
        lateinit var c: Canvas
        var y = 0f

        fun newPage() {
            finish()
            number++
            val p = doc.startPage(PdfDocument.PageInfo.Builder(W.toInt(), H.toInt(), number).create())
            page = p
            c = p.canvas
            emblem?.let { PdfKit.bitmapFit(c, it, RectF(W / 2 - 150f, H / 2 - 150f, W / 2 + 150f, H / 2 + 150f), alpha = 12) }
            if (number == 1) y = header(c, v) else {
                PdfKit.line(c, "ادامه‌ی گزارش تخلف اراضی ملی | ${JalaliDate.fromJdn(v.jdn).format().fa()} | ${v.offenderName}", W - M, 44f, PdfKit.text(9.5f, true, PdfKit.GREEN))
                c.drawLine(M, 52f, W - M, 52f, PdfKit.stroke(0.8f, PdfKit.GREEN))
                y = CONT_TOP
            }
        }

        fun need(h: Float) { if (page == null || y + h > BOTTOM) newPage() }

        fun finish() {
            val p = page ?: return
            footer(p.canvas, number, total)
            doc.finishPage(p)
            page = null
        }
    }

    fun createPdf(v: LandViolation): File {
        val sig = files.loadBitmap(v.signaturePath, 900)
        // the same offline map the patrol screen uses; without a downloaded map the plan is drawn from the points only
        val maps = MapStore.list(context).mapNotNull { runCatching { OfflineMap(it) }.getOrNull() }
        val tiles: TileSource? = if (maps.isEmpty()) null else MapSet(maps)
        try {
            val probe = PdfDocument()
            val pages = runCatching { layout(Writer(probe, v, 0), sig, tiles) }.getOrDefault(1)
            probe.close()
            val doc = PdfDocument()
            layout(Writer(doc, v, pages), sig, tiles)
            return write(doc, v, sig)
        } finally {
            maps.forEach { runCatching { it.close() } }
        }
    }

    private fun write(doc: PdfDocument, v: LandViolation, sig: Bitmap?): File {
        val day = JalaliDate.fromJdn(v.jdn).format().replace('/', '-')
        val out = File(files.cacheDir, "land-violation-$day-${v.id}.pdf")
        FileOutputStream(out).use { doc.writeTo(it) }
        doc.close()
        sig?.recycle()
        return out
    }

    private fun layout(w: Writer, sig: Bitmap?, tiles: TileSource?): Int {
        val v = w.v
        w.newPage()
        letter(w, v)
        section(w, "مشخصات متخلف")
        kvRows(w, listOf(
            "نام و نام خانوادگی" to v.offenderName, "نام پدر" to v.fatherName,
            "کد ملی" to v.nationalId.fa(), "شماره‌ی همراه" to v.mobile.fa(),
        ))
        section(w, "محل تخلف")
        kvRows(w, listOf(
            "شهرستان" to v.county, "بخش" to v.district,
            "روستا" to v.village, "نام محلی" to v.localName,
        ))
        points(w, v)
        if (v.points.isNotEmpty()) sketch(w, v, tiles)
        textBlock(w, "شرح تخلف", v.description.ifBlank { "—" })
        kvRows(w, listOf("همکار محیط زیست" to v.colleague.ifBlank { "—" }, "تاریخ تنظیم" to JalaliDate.fromJdn(v.jdn).formatLong().fa()), title = "همکار حاضر")
        signatures(w, v, sig)
        w.finish()
        return w.number
    }

    // ------------------------------------------------------------------ parts

    private fun header(c: Canvas, v: LandViolation): Float {
        emblem?.let { PdfKit.bitmapFit(c, it, RectF(W / 2 - 28f, 24f, W / 2 + 28f, 80f)) }
        PdfKit.line(c, "سازمان حفاظت محیط زیست", W / 2, 96f, PdfKit.text(11.5f, true), Align.CENTER)
        val province = v.province.trim().removePrefix("استان").trim()
        PdfKit.fitLine(c, "اداره کل حفاظت محیط زیست استان $province", W / 2, 112f, PdfKit.text(10f, true, PdfKit.GREEN), 230f, Align.CENTER)

        val date = JalaliDate.fromJdn(v.jdn)
        val lab = PdfKit.text(8.5f, false, PdfKit.MUTED)
        val value = PdfKit.text(9.5f, true)
        fun leftRtl(y: Float, l: String, t: String) {
            val lw = lab.measureText("$l: ")
            PdfKit.line(c, "$l:", M + 150f, y, lab, Align.RIGHT)
            PdfKit.fitLine(c, t, M + 150f - lw, y, value, 150f - lw, Align.RIGHT)
        }
        leftRtl(44f, "تاریخ", date.format().fa())
        leftRtl(60f, "روز", Jalali.WEEKDAY_NAMES[date.dayOfWeek])
        leftRtl(76f, "شماره", "....................")
        leftRtl(92f, "پیوست", "ندارد")

        val colR = W - M
        fun right(y: Float, l: String, t: String) {
            val lw = lab.measureText("$l: ")
            PdfKit.line(c, "$l:", colR, y, lab, Align.RIGHT)
            PdfKit.fitLine(c, t.ifBlank { "—" }, colR - lw, y, value, 170f - lw, Align.RIGHT)
        }
        right(40f, "تنظیم‌کننده", v.rangerName)
        right(55f, "درجه / سمت", listOf(v.rangerGrade, v.rangerRank).filter { it.isNotBlank() }.distinct().joinToString(" | "))
        right(70f, "کد ملی", v.rangerNationalId.fa())
        right(85f, "پاسگاه", v.station)

        c.drawLine(M, 126f, W - M, 126f, PdfKit.stroke(1.4f, PdfKit.GREEN))
        c.drawLine(M, 129f, W - M, 129f, PdfKit.stroke(0.5f, PdfKit.GREEN))
        PdfKit.line(c, "گزارش تخلف اراضی ملی", W / 2, 152f, PdfKit.text(14f, true, PdfKit.GREEN), Align.CENTER)
        return 168f
    }

    private fun letter(w: Writer, v: LandViolation) {
        val p = PdfKit.text(9.5f)
        val county = v.county.ifBlank { "..........." }
        val text = "ریاست محترم اداره حفاظت محیط زیست شهرستان $county\nسلام علیکم\n" +
            "احتراماً، به استحضار می‌رساند در تاریخ ${JalaliDate.fromJdn(v.jdn).formatLong().fa()} تخلفی در اراضی ملی " +
            "${if (v.location.isNotBlank()) "(" + v.location + ")" else ""} توسط ${v.offenderName.ifBlank { "..........." }} مشاهده و ثبت شد. " +
            "مشخصات متخلف، محل و مختصات تخلف و شرح آن در ادامه آمده است. خواهشمند است دستور مقتضی صادر فرمایید."
        val width = W - 2 * M
        val h = PdfKit.measure(text, width, p)
        w.need(h + 14f)
        w.y += PdfKit.paragraph(w.c, text, W - M, w.y, width, p) + 10f
    }

    private fun section(w: Writer, title: String) {
        w.need(22f + ROW_H * 2)
        val c = w.c
        c.drawRoundRect(RectF(M, w.y, W - M, w.y + 18f), 4f, 4f, PdfKit.fill(PdfKit.GREEN_LIGHT))
        c.drawRect(W - M - 4f, w.y, W - M, w.y + 18f, PdfKit.fill(PdfKit.GREEN))
        PdfKit.line(c, title, W - M - 10f, w.y + 12.8f, PdfKit.text(9.5f, true, PdfKit.GREEN))
        w.y += 22f
    }

    /** Pairs laid out two per row: label and value, right to left. */
    private fun kvRows(w: Writer, pairs: List<Pair<String, String>>, title: String? = null) {
        if (title != null) section(w, title)
        val lab = PdfKit.text(8.5f, false, PdfKit.MUTED)
        val v = PdfKit.text(9.5f, true)
        val half = (W - 2 * M) / 2
        pairs.chunked(2).forEach { row ->
            w.need(26f)
            val top = w.y
            w.c.drawRoundRect(RectF(M, top, W - M, top + 24f), 4f, 4f, PdfKit.stroke(0.6f, Color.rgb(200, 209, 195)))
            w.c.drawLine(M + half, top, M + half, top + 24f, PdfKit.stroke(0.5f, Color.rgb(213, 220, 209)))
            row.forEachIndexed { i, (l, t) ->
                val right = W - M - i * half - 8f
                val lw = lab.measureText("$l: ")
                PdfKit.line(w.c, "$l:", right, top + 15f, lab)
                PdfKit.fitLine(w.c, t.ifBlank { "—" }, right - lw, top + 15f, v, half - lw - 16f)
            }
            w.y += 28f
        }
    }

    private fun textBlock(w: Writer, title: String, text: String) {
        val p = PdfKit.text(9.5f)
        val width = W - 2 * M - 20f
        val th = PdfKit.measure(text, width, p)
        w.need(minOf(22f + th + 16f, 22f + 80f))
        section(w, title)
        val top = w.y
        val used = PdfKit.paragraph(w.c, text, W - M - 10f, top + 8f, width, p)
        w.c.drawRoundRect(RectF(M, top, W - M, top + used + 16f), 5f, 5f, PdfKit.stroke(0.7f, Color.rgb(200, 209, 195)))
        w.y = top + used + 24f
    }

    private fun points(w: Writer, v: LandViolation) {
        section(w, if (v.mode == PointMode.AREA) "نقاط ثبت‌شده‌ی محدوده (چهار نقطه)" else "نقطه‌ی ثبت‌شده‌ی تخلف")
        if (v.points.isEmpty()) { kvRows(w, listOf("نقطه" to "ثبت نشد")); return }
        val cols = listOf(34f, 100f, 100f, W - 2 * M - 34f - 200f)
        val heads = listOf("ردیف", "عرض جغرافیایی", "طول جغرافیایی", "UTM")
        fun row(top: Float, cells: List<String>, bold: Boolean, fillColor: Int?) {
            if (fillColor != null) w.c.drawRect(M, top, W - M, top + ROW_H, PdfKit.fill(fillColor))
            var x = W - M
            val line = PdfKit.stroke(0.6f, Color.rgb(170, 180, 166))
            w.c.drawRect(M, top, W - M, top + ROW_H, line)
            cells.forEachIndexed { i, t ->
                PdfKit.fitLine(w.c, t, x - cols[i] / 2, top + 12.5f, PdfKit.text(8.5f, bold, if (bold) PdfKit.GREEN else PdfKit.INK), cols[i] - 6f, Align.CENTER)
                x -= cols[i]
                if (i < cols.size - 1) w.c.drawLine(x, top, x, top + ROW_H, line)
            }
        }
        w.need(ROW_H * 2)
        row(w.y, heads, true, PdfKit.GREEN_LIGHT); w.y += ROW_H
        v.points.forEachIndexed { i, p ->
            w.need(ROW_H)
            row(w.y, listOf((i + 1).fa(), String.format(Locale.US, "%.6f", p.lat), String.format(Locale.US, "%.6f", p.lon), ir.mohitban.app.gasht.CoordFormat.utm(p)), false, null)
            w.y += ROW_H
        }
        w.y += 8f
        if (v.mode == PointMode.AREA && v.points.size >= 3) {
            val ha = v.areaSqm / 10_000.0
            kvRows(w, listOf(
                "مساحت" to "${String.format(Locale.US, "%.0f", v.areaSqm).fa()} متر مربع",
                "برابر با" to "${String.format(Locale.US, "%.3f", ha).fa()} هکتار",
                "محیط" to "${String.format(Locale.US, "%.0f", v.perimeter).fa()} متر",
                "مختصات (DMS) نقطه‌ی اول" to CoordFormat.dms(v.points.first()),
            ))
        } else {
            kvRows(w, listOf("مختصات (DMS)" to CoordFormat.dms(v.points.first()), "مختصات UTM" to CoordFormat.utm(v.points.first())))
        }
    }

    /**
     * The plan of the plot ("ترسیم محدوده"): the downloaded patrol map (the same as گشت‌یار) under the area and the
     * points, numbered. Without a downloaded map the drawing is made from the points alone.
     */
    private fun sketch(w: Writer, v: LandViolation, tiles: TileSource?) {
        if (tiles == null) { vectorSketch(w, v); return }
        val h = 230f
        w.need(h + 30f)
        section(w, "ترسیم محدوده (نقشه‌ی گشت‌یار)")
        val box = RectF(M, w.y, W - M, w.y + h)
        w.c.drawRoundRect(box, 5f, 5f, PdfKit.stroke(0.7f, Color.rgb(200, 209, 195)))
        val f = MapRender.frame(v.points, box.left + 4f, box.top + 4f, box.width() - 8f, box.height() - 8f)
        w.c.save()
        w.c.clipRect(box)
        val drawn = MapRender.drawTiles(w.c, tiles, f)
        if (!drawn) w.c.drawRect(box, PdfKit.fill(Color.rgb(244, 247, 242)))
        if (v.mode == PointMode.AREA && v.points.size >= 3) {
            val path = android.graphics.Path()
            v.points.forEachIndexed { i, p -> if (i == 0) path.moveTo(f.x(p), f.y(p)) else path.lineTo(f.x(p), f.y(p)) }
            path.close()
            w.c.drawPath(path, PdfKit.fill(Color.argb(70, 198, 40, 40)))
            w.c.drawPath(path, PdfKit.stroke(1.6f, Color.rgb(198, 40, 40)))
        }
        v.points.forEachIndexed { i, p ->
            w.c.drawCircle(f.x(p), f.y(p), 4f, PdfKit.fill(PdfKit.GREEN))
            PdfKit.line(w.c, (i + 1).fa(), f.x(p) + 7f, f.y(p) - 5f, PdfKit.text(9f, true), Align.LEFT)
        }
        w.c.restore()
        w.y = box.bottom + 8f
    }

    /** A small plan of the plot without a map: the ring of points numbered, or the single point. */
    private fun vectorSketch(w: Writer, v: LandViolation) {
        val h = 150f
        w.need(h + 30f)
        section(w, "ترسیم محدوده")
        val box = RectF(M, w.y, W - M, w.y + h)
        w.c.drawRoundRect(box, 5f, 5f, PdfKit.stroke(0.7f, Color.rgb(200, 209, 195)))
        val pts = v.points
        val minLat = pts.minOf { it.lat }; val maxLat = pts.maxOf { it.lat }
        val minLon = pts.minOf { it.lon }; val maxLon = pts.maxOf { it.lon }
        val k = Math.cos(Math.toRadians((minLat + maxLat) / 2))
        val spanX = ((maxLon - minLon) * k).coerceAtLeast(1e-7)
        val spanY = (maxLat - minLat).coerceAtLeast(1e-7)
        val inner = RectF(box.left + 40f, box.top + 22f, box.right - 40f, box.bottom - 22f)
        val s = minOf(inner.width() / spanX.toFloat(), inner.height() / spanY.toFloat()).toFloat().let { if (pts.size == 1) 0f else it }
        val cx = inner.centerX(); val cy = inner.centerY()
        fun sx(p: ir.mohitban.app.gasht.GeoPoint) = cx + (((p.lon - (minLon + maxLon) / 2) * k) * s).toFloat()
        fun sy(p: ir.mohitban.app.gasht.GeoPoint) = cy - (((p.lat - (minLat + maxLat) / 2)) * s).toFloat()
        if (pts.size >= 3) {
            val path = Path()
            pts.forEachIndexed { i, p -> if (i == 0) path.moveTo(sx(p), sy(p)) else path.lineTo(sx(p), sy(p)) }
            path.close()
            w.c.drawPath(path, PdfKit.fill(Color.argb(60, 198, 40, 40)))
            w.c.drawPath(path, PdfKit.stroke(1.4f, Color.rgb(198, 40, 40)))
        }
        pts.forEachIndexed { i, p ->
            w.c.drawCircle(sx(p), sy(p), 4f, PdfKit.fill(PdfKit.GREEN))
            PdfKit.line(w.c, (i + 1).fa(), sx(p) + 7f, sy(p) - 5f, PdfKit.text(9f, true), Align.LEFT)
        }
        // north arrow
        PdfKit.line(w.c, "شمال ↑", box.right - 10f, box.top + 14f, PdfKit.text(8.5f, true, PdfKit.MUTED))
        w.y = box.bottom + 10f
    }

    private fun signatures(w: Writer, v: LandViolation, sig: Bitmap?) {
        val bh = 104f
        w.need(bh + 18f)
        w.y += 6f
        val gap = 14f
        val bw = (W - 2 * M - 2 * gap) / 3
        val titles = listOf("امضای تنظیم‌کننده", "امضای همکار محیط زیست", "نظر و امضای رئیس اداره")
        var x = W - M
        titles.forEachIndexed { i, t ->
            val rr = RectF(x - bw, w.y, x, w.y + bh)
            if (i < 2) w.c.drawRoundRect(rr, 6f, 6f, PdfKit.stroke(0.7f, Color.rgb(200, 209, 195)))
            else w.c.drawRoundRect(rr, 6f, 6f, PdfKit.dashed(0.9f, Color.rgb(140, 155, 138)))
            PdfKit.fitLine(w.c, t, rr.centerX(), rr.top + 16f, PdfKit.text(9f, true), bw - 10f, Align.CENTER)
            if (i == 0) {
                sig?.let { PdfKit.bitmapFit(w.c, it, RectF(rr.left + 16f, rr.top + 22f, rr.right - 16f, rr.bottom - 24f)) }
                PdfKit.fitLine(w.c, v.rangerName, rr.centerX(), rr.bottom - 10f, PdfKit.text(8.5f, false, PdfKit.MUTED), bw - 10f, Align.CENTER)
            } else if (i == 1) {
                PdfKit.fitLine(w.c, v.colleague, rr.centerX(), rr.bottom - 10f, PdfKit.text(8.5f, false, PdfKit.MUTED), bw - 10f, Align.CENTER)
            }
            x -= bw + gap
        }
        w.y += bh + 8f
    }

    private fun footer(c: Canvas, page: Int, total: Int) {
        c.drawLine(M, H - 34f, W - M, H - 34f, PdfKit.stroke(0.5f, Color.rgb(213, 220, 209)))
        val of = if (total > 0) " از ${total.fa()}" else ""
        PdfKit.line(
            c, "صفحه ${page.fa()}$of  |  تهیه‌شده با اپلیکیشن محیط‌یار نسخه ${ir.mohitban.app.BuildConfigCompat.versionName(context).fa()}",
            W / 2, H - 22f, PdfKit.text(7.5f, false, Color.rgb(122, 134, 118)), Align.CENTER,
        )
    }
}
