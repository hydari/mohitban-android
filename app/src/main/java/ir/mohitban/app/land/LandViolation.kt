package ir.mohitban.app.land

import android.content.Context
import ir.mohitban.app.gasht.Geo
import ir.mohitban.app.gasht.GeoPoint
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** One point is recorded for a small spot; four points enclose a piece of land whose area is then measured. */
enum class PointMode(val title: String, val count: Int) {
    SINGLE("یک نقطه", 1), AREA("چهار نقطه (محاسبه‌ی مساحت)", 4)
}

/**
 * A violation on national land (گزارش تخلف اراضی ملی). The ranger's own details are copied in when the report is
 * saved, like the daily report, so an old report keeps what was true that day.
 */
data class LandViolation(
    val id: Long = 0,
    val jdn: Int,
    // the offender
    val firstName: String,
    val lastName: String,
    val fatherName: String,
    val nationalId: String,
    val mobile: String,
    // where
    val county: String,
    val district: String,
    val village: String,
    val localName: String,
    val mode: PointMode,
    val points: List<GeoPoint>,
    /** Online address of each point (same order as [points]); empty when the phone had no internet. */
    val addresses: List<String> = emptyList(),
    // what
    val description: String,
    val colleague: String,
    // the ranger, as on the day
    val rangerName: String,
    val rangerGrade: String,
    val rangerRank: String,
    val rangerNationalId: String,
    val station: String,
    val province: String,
    val signaturePath: String?,
    val createdAt: Long,
    val editedAt: Long? = null,
) {
    val offenderName: String get() = "$firstName $lastName".trim()

    /** Enclosed area in square metres (four-point mode), else 0. */
    val areaSqm: Double get() = if (mode == PointMode.AREA && points.size >= 3) Geo.area(points) else 0.0

    /** Length of the boundary in metres, closing the ring (four-point mode), else 0. */
    val perimeter: Double get() = if (mode == PointMode.AREA && points.size >= 3) Geo.pathLength(points + points.first()) else 0.0

    val location: String get() = listOf(
        county.takeIf { it.isNotBlank() }?.let { "شهرستان $it" },
        district.takeIf { it.isNotBlank() }?.let { "بخش $it" },
        village.takeIf { it.isNotBlank() }?.let { "روستای $it" },
        localName.takeIf { it.isNotBlank() }?.let { "محل $it" },
    ).filterNotNull().joinToString("، ")
}

/** The land violation reports kept on the phone, in one JSON file (signatures live in the media folder). */
object LandViolationStore {
    private const val FILE = "land_violations.json"

    /** Bumped on every change, so screens reload. */
    val version = MutableStateFlow(0)

    private fun file(context: Context) = File(context.applicationContext.filesDir, FILE)

    @Synchronized
    fun all(context: Context): List<LandViolation> = runCatching {
        val f = file(context)
        if (!f.exists()) return@runCatching emptyList()
        fromJsonArray(JSONArray(f.readText(Charsets.UTF_8)))
    }.getOrDefault(emptyList()).sortedWith(compareByDescending<LandViolation> { it.jdn }.thenByDescending { it.createdAt })

    fun get(context: Context, id: Long): LandViolation? = all(context).firstOrNull { it.id == id }

    @Synchronized
    fun save(context: Context, v: LandViolation): Long {
        val list = all(context).toMutableList()
        val id = if (v.id != 0L) v.id else (list.maxOfOrNull { it.id } ?: 0L).coerceAtLeast(System.currentTimeMillis()) + 1
        val r = v.copy(id = id)
        val i = list.indexOfFirst { it.id == id }
        if (i >= 0) list[i] = r else list += r
        write(context, list)
        return id
    }

    @Synchronized
    fun delete(context: Context, id: Long): LandViolation? {
        val list = all(context)
        val gone = list.firstOrNull { it.id == id } ?: return null
        write(context, list.filter { it.id != id })
        return gone
    }

    @Synchronized
    fun replaceAll(context: Context, list: List<LandViolation>) = write(context, list)

    private fun write(context: Context, list: List<LandViolation>) {
        val f = file(context)
        val tmp = File(f.parentFile, "$FILE.tmp")
        tmp.writeText(toJsonArray(list).toString(), Charsets.UTF_8)
        if (!tmp.renameTo(f)) { f.delete(); tmp.renameTo(f) }
        version.value++
    }

    fun toJsonArray(list: List<LandViolation>): JSONArray = JSONArray().apply { list.forEach { put(toJson(it)) } }

    fun fromJsonArray(arr: JSONArray): List<LandViolation> =
        (0 until arr.length()).mapNotNull { runCatching { fromJson(arr.getJSONObject(it)) }.getOrNull() }

    private fun toJson(v: LandViolation) = JSONObject().apply {
        put("id", v.id); put("jdn", v.jdn)
        put("firstName", v.firstName); put("lastName", v.lastName); put("fatherName", v.fatherName)
        put("nationalId", v.nationalId); put("mobile", v.mobile)
        put("county", v.county); put("district", v.district); put("village", v.village); put("localName", v.localName)
        put("mode", v.mode.name)
        put("points", JSONArray().apply { v.points.forEach { put(JSONArray().put(it.lat).put(it.lon)) } })
        put("addresses", JSONArray().apply { v.addresses.forEach { put(it) } })
        put("description", v.description); put("colleague", v.colleague)
        put("rangerName", v.rangerName); put("rangerGrade", v.rangerGrade); put("rangerRank", v.rangerRank)
        put("rangerNationalId", v.rangerNationalId); put("station", v.station); put("province", v.province)
        put("signaturePath", v.signaturePath ?: JSONObject.NULL)
        put("createdAt", v.createdAt); put("editedAt", v.editedAt ?: JSONObject.NULL)
    }

    private fun fromJson(o: JSONObject): LandViolation {
        val pts = o.optJSONArray("points")
        return LandViolation(
            id = o.getLong("id"), jdn = o.getInt("jdn"),
            firstName = o.optString("firstName"), lastName = o.optString("lastName"), fatherName = o.optString("fatherName"),
            nationalId = o.optString("nationalId"), mobile = o.optString("mobile"),
            county = o.optString("county"), district = o.optString("district"), village = o.optString("village"), localName = o.optString("localName"),
            mode = runCatching { PointMode.valueOf(o.optString("mode")) }.getOrDefault(PointMode.SINGLE),
            points = if (pts == null) emptyList() else (0 until pts.length()).mapNotNull { i ->
                pts.optJSONArray(i)?.let { a -> GeoPoint(a.optDouble(0), a.optDouble(1)) }
            },
            addresses = o.optJSONArray("addresses")?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList(),
            description = o.optString("description"), colleague = o.optString("colleague"),
            rangerName = o.optString("rangerName"), rangerGrade = o.optString("rangerGrade"), rangerRank = o.optString("rangerRank"),
            rangerNationalId = o.optString("rangerNationalId"), station = o.optString("station"), province = o.optString("province"),
            signaturePath = if (!o.has("signaturePath") || o.isNull("signaturePath")) null else o.optString("signaturePath"),
            createdAt = o.optLong("createdAt"),
            editedAt = if (!o.has("editedAt") || o.isNull("editedAt")) null else o.optLong("editedAt"),
        )
    }
}
