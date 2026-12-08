package ir.mohitban.app.gasht

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Online address of a point (reverse geocoding with OpenStreetMap's Nominatim), in Persian. It is asked for each
 * point of a land violation when the phone is online; without internet the caller keeps the offline place name.
 * Only the coordinates of the point are sent, and nothing is stored on any server by the app.
 */
object PlaceLookup {

    data class Place(val address: String, val county: String, val village: String)

    private const val TIMEOUT_MS = 8_000
    private const val AGENT = "Mohityar-app/1.0 (land violation report; contact: muhitban.ir)"

    /** Returns null when there is no answer (no internet, slow line or an unknown place). Call off the main thread. */
    fun reverse(lat: Double, lon: Double): Place? = runCatching {
        val q = "format=jsonv2&zoom=18&addressdetails=1&accept-language=fa" +
            "&lat=${URLEncoder.encode(String.format(java.util.Locale.US, "%.6f", lat), "UTF-8")}" +
            "&lon=${URLEncoder.encode(String.format(java.util.Locale.US, "%.6f", lon), "UTF-8")}"
        val c = URL("https://nominatim.openstreetmap.org/reverse?$q").openConnection() as HttpURLConnection
        try {
            c.connectTimeout = TIMEOUT_MS
            c.readTimeout = TIMEOUT_MS
            c.setRequestProperty("User-Agent", AGENT)
            c.setRequestProperty("Accept", "application/json")
            if (c.responseCode != 200) return@runCatching null
            val o = JSONObject(c.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() })
            val a = o.optJSONObject("address") ?: JSONObject()
            fun pick(vararg keys: String): String = keys.firstNotNullOfOrNull { k -> a.optString(k).takeIf { it.isNotBlank() } }.orEmpty()
            val county = pick("county", "state_district").removePrefix("شهرستان").trim()
            val village = pick("village", "hamlet", "isolated_dwelling", "locality", "suburb", "town", "city")
            Place(o.optString("display_name"), county, village)
        } finally {
            c.disconnect()
        }
    }.getOrNull()
}
