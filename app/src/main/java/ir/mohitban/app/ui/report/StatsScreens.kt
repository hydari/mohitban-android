package ir.mohitban.app.ui.report

import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Image as ImageIcon
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ir.mohitban.app.container
import ir.mohitban.app.core.jalali.Jalali
import ir.mohitban.app.core.jalali.JalaliDate
import ir.mohitban.app.core.jalali.Season
import ir.mohitban.app.core.text.fa
import ir.mohitban.app.stats.PeriodStats
import ir.mohitban.app.stats.PeriodStatsLoader
import ir.mohitban.app.stats.StatsPeriod
import ir.mohitban.app.stats.StatsRange
import ir.mohitban.app.ui.common.Share
import ir.mohitban.app.ui.components.AppCard
import ir.mohitban.app.ui.components.OutlinePill
import ir.mohitban.app.ui.components.PillButton
import ir.mohitban.app.ui.components.SectionTitle
import ir.mohitban.app.ui.components.TopBar
import ir.mohitban.app.ui.components.safeBottomPadding
import ir.mohitban.app.ui.theme.MColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

private fun choiceLabel(period: StatsPeriod, i: Int): String = when (period) {
    StatsPeriod.MONTH -> Jalali.MONTH_NAMES[i - 1]
    StatsPeriod.QUARTER -> Season.entries[i - 1].title
    StatsPeriod.HALF -> if (i == 1) "نیمه‌ی اول" else "نیمه‌ی دوم"
    StatsPeriod.YEAR -> "کل سال"
}

private fun currentIndex(period: StatsPeriod): Int {
    val m = JalaliDate.today().month
    return when (period) { StatsPeriod.MONTH -> m; StatsPeriod.QUARTER -> (m - 1) / 3 + 1; StatsPeriod.HALF -> if (m <= 6) 1 else 2; StatsPeriod.YEAR -> 1 }
}

/** «آمار» tab of the reports page: pick the period, see the figures, open the official report. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StatsTab(onOpen: (period: Int, year: Int, index: Int) -> Unit) {
    val context = LocalContext.current
    var period by remember { mutableStateOf(StatsPeriod.MONTH) }
    var year by remember { mutableIntStateOf(JalaliDate.today().year) }
    var index by remember { mutableIntStateOf(currentIndex(StatsPeriod.MONTH)) }
    val range = StatsRange(period, year, index.coerceIn(1, StatsRange(period, year, 1).choices))
    var stats by remember { mutableStateOf<PeriodStats?>(null) }
    LaunchedEffect(range) { stats = null; stats = runCatching { PeriodStatsLoader.load(context, range) }.getOrNull() }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        SectionTitle("نوع گزارش")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatsPeriod.entries.forEach { p ->
                Chip(p.title, p == period, Modifier.weight(1f)) { period = p; index = currentIndex(p) }
            }
        }
        SectionTitle("سال")
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
            // right to left: the past is on the right, the next year on the left
            Box(Modifier.size(40.dp).clip(CircleShape).clickable { year-- }, contentAlignment = Alignment.Center) { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, "سال قبل", tint = MColors.Green) }
            Text(year.fa(), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Black), color = MColors.Ink, modifier = Modifier.padding(horizontal = 24.dp))
            Box(Modifier.size(40.dp).clip(CircleShape).clickable { year++ }, contentAlignment = Alignment.Center) { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, "سال بعد", tint = MColors.Green) }
        }
        if (range.choices > 1) {
            SectionTitle(when (period) { StatsPeriod.MONTH -> "ماه"; StatsPeriod.QUARTER -> "فصل"; else -> "نیمسال" })
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (i in 1..range.choices) Chip(choiceLabel(period, i), i == range.index, Modifier.width3()) { index = i }
            }
        }

        SectionTitle("خلاصه‌ی آمار دوره")
        AppCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp)) {
                Text(range.title.fa(), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MColors.Green)
                val s = stats
                if (s == null) Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = MColors.Green, strokeWidth = 2.dp, modifier = Modifier.size(24.dp)) }
                else {
                    Fig("گزارش روزانه", s.reports.fa()); Fig("روز گشت", s.days.fa())
                    Fig("مسافت گشت ضبط‌شده", "${String.format(Locale.US, "%.1f", s.trackKm).fa()} کیلومتر")
                    Fig("مشاهده‌ی حیات وحش", "${s.wildlife.fa()} فرد، ${s.species.size.fa()} گونه")
                    Fig("تخلف (روزانه، اراضی، نقاط)", s.violationsTotal.fa(), danger = s.violationsTotal > 0)
                    Fig("آتش‌سوزی علامت‌گذاری‌شده", s.fires.fa(), danger = s.fires > 0)
                    s.mostPatrolled?.let { Fig("بیشترین پایش", "${it.area} (${it.patrols.fa()} گشت)") }
                    s.leastPatrolled?.let { Fig("کمترین پایش", "${it.area} (${it.patrols.fa()} گشت)") }
                    if (s.isEmpty) Text("برای این دوره هنوز داده‌ای ثبت نشده است.", style = MaterialTheme.typography.labelMedium, color = MColors.Muted, modifier = Modifier.padding(top = 8.dp))
                }
            }
        }
        PillButton("نمایش و ارسال گزارش رسمی", { onOpen(period.ordinal, year, range.index) }, Modifier.padding(top = 14.dp), icon = Icons.Outlined.Visibility)
        Text(
            "گزارش شامل فرم رسمی اداری، جدول پوشش گشت مناطق، وضعیت حیات وحش، تخلفات و در صفحه‌ی دوم نقشه‌ی تراکم تخلف و آتش‌سوزی و پرتردد‌ترین مسیرهای گشت است.",
            style = MaterialTheme.typography.labelSmall, color = MColors.Muted, modifier = Modifier.padding(top = 8.dp),
        )
        Spacer(Modifier.height(120.dp))
    }
}

private fun Modifier.width3(): Modifier = this.then(Modifier.size(width = 98.dp, height = 44.dp))

@Composable
private fun Fig(label: String, value: String, danger: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MColors.Muted, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = if (danger) MColors.Error else MColors.Ink)
    }
}

@Composable
private fun Chip(text: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.height(44.dp).clip(RoundedCornerShape(12.dp))
            .background(if (selected) MColors.Green.copy(alpha = 0.12f) else Color.White)
            .border(if (selected) 1.5.dp else 1.dp, if (selected) MColors.Green else MColors.Line, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = MaterialTheme.typography.labelLarge.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal), color = if (selected) MColors.Green else MColors.Ink, maxLines = 1) }
}

/** The finished statistics report: its pages, and send as PDF or picture, or print. */
@Composable
fun StatsViewScreen(period: Int, year: Int, index: Int, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pdf by remember { mutableStateOf<File?>(null) }
    var pages by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var failed by remember { mutableStateOf(false) }
    val range = StatsRange(StatsPeriod.entries.getOrElse(period) { StatsPeriod.MONTH }, year, index)
    LaunchedEffect(period, year, index) {
        val c = context.container
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val s = PeriodStatsLoader.load(context, range)
                val profile = c.profileRepository.getProfile()
                val f = c.statsReport.createPdf(s, profile)
                f to c.quarterReport.renderPages(f, 1240)
            }
        }
        result.onSuccess { (f, p) -> pdf = f; pages = p }.onFailure { failed = true }
    }

    fun shareImage() {
        val ps = pages
        if (ps.isEmpty()) return
        scope.launch {
            val f = withContext(Dispatchers.IO) {
                runCatching {
                    // the first two pages (the figures and the maps) one under the other
                    val shown = ps.take(2)
                    val w = shown.maxOf { it.width }
                    val out = Bitmap.createBitmap(w, shown.sumOf { it.height }, Bitmap.Config.ARGB_8888)
                    val cv = android.graphics.Canvas(out)
                    cv.drawColor(android.graphics.Color.WHITE)
                    var y = 0f
                    shown.forEach { cv.drawBitmap(it, 0f, y, null); y += it.height }
                    File(context.container.files.cacheDir, "stats-${year}-${index}.png").also { file -> FileOutputStream(file).use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }; out.recycle() }
                }.getOrNull()
            }
            if (f != null) Share.file(context, f, "image/png") else Toast.makeText(context, "ساخت تصویر ناموفق بود", Toast.LENGTH_SHORT).show()
        }
    }

    Column(Modifier.fillMaxSize().background(MColors.Bg)) {
        TopBar("گزارش آماری ${range.period.title}", onBack = onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 12.dp)) {
            when {
                failed -> Text("ساخت گزارش ناموفق بود.", style = MaterialTheme.typography.bodyMedium, color = MColors.Error, modifier = Modifier.padding(24.dp))
                pages.isEmpty() -> Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = MColors.Green) }
                else -> pages.forEach { b ->
                    Image(
                        b.asImageBitmap(), "صفحه‌ی گزارش", contentScale = ContentScale.FillWidth,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(6.dp)).border(1.dp, MColors.Line, RoundedCornerShape(6.dp)),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
        }
        if (pdf != null) {
            Column(Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 12.dp, vertical = 10.dp).safeBottomPadding(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("ارسال PDF", { pdf?.let { Share.file(context, it, "application/pdf") } }, Modifier.weight(1f), icon = Icons.Outlined.PictureAsPdf)
                    PillButton("ارسال تصویر", { shareImage() }, Modifier.weight(1f), icon = Icons.Outlined.ImageIcon)
                }
                OutlinePill("چاپ", { pdf?.let { Share.print(context, it, "گزارش آماری ${range.period.title}") } }, Modifier.fillMaxWidth().padding(top = 8.dp), icon = Icons.Outlined.Print)
            }
        }
    }
}
