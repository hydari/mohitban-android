package ir.mohitban.app.stats

import android.content.Context
import ir.mohitban.app.container
import ir.mohitban.app.core.jalali.Jalali
import ir.mohitban.app.core.jalali.JalaliDate
import ir.mohitban.app.core.jalali.Season
import ir.mohitban.app.daily.DailyReport
import ir.mohitban.app.daily.DailyReportStore
import ir.mohitban.app.daily.Transport
import ir.mohitban.app.daily.Weather
import ir.mohitban.app.gasht.Geo
import ir.mohitban.app.gasht.GeoPoint
import ir.mohitban.app.land.LandViolation
import ir.mohitban.app.land.LandViolationStore
import ir.mohitban.app.land.PointMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar

/** The lengths of report the department asks for. */
enum class StatsPeriod(val title: String) {
    MONTH("ماهانه"), QUARTER("سه‌ماهه"), HALF("شش‌ماهه"), YEAR("سالانه")
}

/** One reporting period in the Jalali calendar: month 1..12, quarter 1..4 (seasons), half 1..2, or the whole year. */
data class StatsRange(val period: StatsPeriod, val year: Int, val index: Int) {
    private val months: Pair<Int, Int>
        get() = when (period) {
            StatsPeriod.MONTH -> index to index
            StatsPeriod.QUARTER -> ((index - 1) * 3 + 1) to ((index - 1) * 3 + 3)
            StatsPeriod.HALF -> if (index == 1) 1 to 6 else 7 to 12
            StatsPeriod.YEAR -> 1 to 12
        }
    val firstMonth: Int get() = months.first
    val lastMonth: Int get() = months.second
    val startJdn: Int get() = Jalali.toJdn(year, firstMonth, 1)
    val endJdn: Int get() = Jalali.toJdn(year, lastMonth, Jalali.monthLength(year, lastMonth))
    val start: JalaliDate get() = JalaliDate.fromJdn(startJdn)
    val end: JalaliDate get() = JalaliDate.fromJdn(endJdn)

    val title: String
        get() = when (period) {
            StatsPeriod.MONTH -> "${Jalali.MONTH_NAMES[index - 1]} ماه $year"
            StatsPeriod.QUARTER -> "${Season.entries[index - 1].title} $year (${Season.entries[index - 1].months})"
            StatsPeriod.HALF -> if (index == 1) "نیمه‌ی اول سال $year (فروردین تا شهریور)" else "نیمه‌ی دوم سال $year (مهر تا اسفند)"
            StatsPeriod.YEAR -> "سال $year"
        }

    /** How many choices the period has (months, seasons, halves; the year has one). */
    val choices: Int get() = when (period) { StatsPeriod.MONTH -> 12; StatsPeriod.QUARTER -> 4; StatsPeriod.HALF -> 2; StatsPeriod.YEAR -> 1 }

    fun contains(jdn: Int) = jdn in startJdn..endJdn
}

data class AreaRow(
    val area: String,
    val patrols: Int,
    val days: Int,
    val foot: Int,
    val vehicle: Int,
    val wildlife: Int,
    val species: Int,
    val destruction: Int,
    val poaching: Int,
    val topSpecies: List<Pair<String, Int>>,
) {
    val violations: Int get() = destruction + poaching
}

/** A place on the map: V = violation point, F = fire, L = violation on national land. */
data class Incident(val kind: Char, val point: GeoPoint, val label: String)

data class MonthBar(val month: Int, val patrols: Int, val violations: Int)

data class PeriodStats(
    val range: StatsRange,
    val areas: List<AreaRow>,
    val reports: Int,
    val days: Int,
    val wildlife: Int,
    val species: List<Pair<String, Int>>,
    val destruction: Int,
    val poaching: Int,
    val landCount: Int,
    val landAreaSqm: Double,
    val landByCounty: List<Pair<String, Int>>,
    val fires: Int,
    val violationPoints: Int,
    val tracks: List<List<GeoPoint>>,
    val trackKm: Double,
    val incidents: List<Incident>,
    val months: List<MonthBar>,
    val weather: List<Pair<Weather, Int>>,
) {
    val isEmpty: Boolean get() = reports == 0 && landCount == 0 && fires == 0 && violationPoints == 0 && tracks.isEmpty()
    val mostPatrolled: AreaRow? get() = areas.firstOrNull()
    val leastPatrolled: AreaRow? get() = if (areas.size >= 2) areas.last() else null
    /** Violations of every kind: daily reports with destruction / poaching, land cases, marked violation points. */
    val violationsTotal: Int get() = destruction + poaching + landCount + violationPoints
}

object PeriodStatsLoader {

    /** The first area the ranger wrote in a daily report stands for the report (the others are only listed in its form). */
    fun primaryArea(text: String): String =
        text.split('\n', '،', ',', '؛', ';').map { it.trim().replace(Regex("\\s+"), " ") }.firstOrNull { it.isNotEmpty() } ?: "نامشخص"

    private fun jdnOf(millis: Long): Int {
        val c = Calendar.getInstance().apply { timeInMillis = millis }
        return Jalali.gregorianToJdn(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
    }

    suspend fun load(context: Context, range: StatsRange): PeriodStats = withContext(Dispatchers.IO) {
        val daily = DailyReportStore.all(context).filter { range.contains(it.jdn) }
        val land = LandViolationStore.all(context).filter { range.contains(it.jdn) }
        val dao = context.container.db.gashtDao()
        val waypoints = dao.getWaypoints().filter { range.contains(jdnOf(it.createdAt)) && (it.kind == "VIOLATION" || it.kind == "FIRE") }
        val trackRows = dao.getTracks().filter { range.contains(jdnOf(it.createdAt)) }

        // ---- areas
        val rows = daily.groupBy { primaryArea(it.areas) }.map { (area, list) ->
            val sp = HashMap<String, Int>()
            list.forEach { r -> r.wildlife.forEach { w -> sp[w.species] = (sp[w.species] ?: 0) + w.count } }
            AreaRow(
                area = area, patrols = list.size, days = list.map { it.jdn }.distinct().size,
                foot = list.count { it.transport == Transport.FOOT }, vehicle = list.count { it.transport == Transport.VEHICLE },
                wildlife = list.sumOf { it.wildlifeTotal }, species = sp.size,
                destruction = list.count { it.destruction }, poaching = list.count { it.poaching },
                topSpecies = sp.entries.sortedByDescending { it.value }.take(4).map { it.key to it.value },
            )
        }.sortedWith(compareByDescending<AreaRow> { it.patrols }.thenByDescending { it.wildlife })

        val speciesAll = HashMap<String, Int>()
        daily.forEach { r -> r.wildlife.forEach { w -> speciesAll[w.species] = (speciesAll[w.species] ?: 0) + w.count } }

        // ---- map data
        val incidents = ArrayList<Incident>()
        waypoints.forEach { w -> incidents += Incident(if (w.kind == "FIRE") 'F' else 'V', GeoPoint(w.lat, w.lon), w.name) }
        land.forEach { v ->
            val p = if (v.mode == PointMode.AREA && v.points.size >= 3) GeoPoint(v.points.map { it.lat }.average(), v.points.map { it.lon }.average()) else v.points.firstOrNull()
            if (p != null) incidents += Incident('L', p, v.offenderName)
        }
        val tracks = ArrayList<List<GeoPoint>>()
        var km = 0.0
        trackRows.forEach { t ->
            val pts = dao.points(t.id).map { GeoPoint(it.lat, it.lon) }
            if (pts.size >= 2) {
                km += Geo.pathLength(pts) / 1000.0
                // a long track does not need every fix to be drawn
                val step = (pts.size / 500).coerceAtLeast(1)
                tracks += pts.filterIndexed { i, _ -> i % step == 0 || i == pts.size - 1 }
            }
        }

        // ---- months
        val months = (range.firstMonth..range.lastMonth).map { m ->
            val inMonth = { jdn: Int -> JalaliDate.fromJdn(jdn).month == m }
            MonthBar(
                m, daily.count { inMonth(it.jdn) },
                daily.count { inMonth(it.jdn) && it.hasViolation } + land.count { inMonth(it.jdn) } +
                    waypoints.count { inMonth(jdnOf(it.createdAt)) },
            )
        }

        PeriodStats(
            range = range, areas = rows, reports = daily.size, days = daily.map { it.jdn }.distinct().size,
            wildlife = daily.sumOf { it.wildlifeTotal }, species = speciesAll.entries.sortedByDescending { it.value }.map { it.key to it.value },
            destruction = daily.count { it.destruction }, poaching = daily.count { it.poaching },
            landCount = land.size, landAreaSqm = land.sumOf { it.areaSqm },
            landByCounty = land.groupBy { it.county.ifBlank { "نامشخص" } }.map { it.key to it.value.size }.sortedByDescending { it.second },
            fires = waypoints.count { it.kind == "FIRE" }, violationPoints = waypoints.count { it.kind == "VIOLATION" },
            tracks = tracks, trackKm = km, incidents = incidents, months = months,
            weather = Weather.entries.map { w -> w to daily.count { w in it.weather } }.filter { it.second > 0 },
        )
    }
}
