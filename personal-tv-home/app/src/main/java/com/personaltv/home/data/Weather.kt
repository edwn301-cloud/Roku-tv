package com.personaltv.home.data

import com.personaltv.home.core.TimeZoneCity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

data class WeatherNow(
    val temperatureC: Double,
    val highC: Double?,
    val lowC: Double?,
    val code: Int,
    val isDay: Boolean,
    val place: String,
)

data class Place(val name: String, val detail: String, val latitude: Double, val longitude: Double)

/** Current conditions from Open-Meteo (free, no account or key), cached for a quarter of an hour. */
class WeatherRepository {

    private var cached: Pair<SavedLocation, WeatherNow>? = null
    private var cachedAt = 0L

    suspend fun current(location: SavedLocation): WeatherNow? = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        cached?.let { (loc, weather) ->
            if (loc == location && now - cachedAt < CACHE_MILLIS) return@withContext weather
        }
        val url = "https://api.open-meteo.com/v1/forecast" +
            "?latitude=${coordinate(location.latitude)}&longitude=${coordinate(location.longitude)}" +
            "&current=temperature_2m,weather_code,is_day" +
            "&daily=temperature_2m_max,temperature_2m_min&forecast_days=1&timezone=auto"
        val body = get(url) ?: return@withContext cached?.takeIf { it.first == location }?.second
        val weather = runCatching {
            val json = JSONObject(body)
            val current = json.getJSONObject("current")
            val daily = json.optJSONObject("daily")
            WeatherNow(
                temperatureC = current.getDouble("temperature_2m"),
                highC = daily?.optJSONArray("temperature_2m_max")?.optDouble(0)?.takeUnless { it.isNaN() },
                lowC = daily?.optJSONArray("temperature_2m_min")?.optDouble(0)?.takeUnless { it.isNaN() },
                code = current.optInt("weather_code", 3),
                isDay = current.optInt("is_day", 1) == 1,
                place = location.name,
            )
        }.getOrNull()
        if (weather != null) {
            cached = location to weather
            cachedAt = now
        }
        weather
    }

    suspend fun search(query: String): List<Place> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        val url = "https://geocoding-api.open-meteo.com/v1/search?name=${URLEncoder.encode(query.trim(), "UTF-8")}" +
            "&count=8&format=json&language=${Locale.getDefault().language.ifEmpty { "en" }}"
        val body = get(url) ?: return@withContext emptyList()
        runCatching {
            val results = JSONObject(body).optJSONArray("results") ?: return@runCatching emptyList<Place>()
            (0 until results.length()).map { i ->
                val r = results.getJSONObject(i)
                val detail = listOf(r.optString("admin1"), r.optString("country"))
                    .filter { it.isNotBlank() }
                    .joinToString(", ")
                Place(r.getString("name"), detail, r.getDouble("latitude"), r.getDouble("longitude"))
            }
        }.getOrDefault(emptyList())
    }

    /** A first guess at where the TV is, from its time zone (no location access needed). */
    suspend fun locationFromTimeZone(zoneId: String): SavedLocation? {
        val city = TimeZoneCity.cityFor(zoneId) ?: return null
        val place = search(city).firstOrNull() ?: return null
        return SavedLocation(place.name, place.latitude, place.longitude, fromTimeZone = true)
    }

    private fun coordinate(value: Double) = String.format(Locale.US, "%.4f", value)

    private fun get(url: String): String? = runCatching {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 8_000
            connection.readTimeout = 8_000
            connection.setRequestProperty("Accept", "application/json")
            if (connection.responseCode in 200..299) {
                connection.inputStream.bufferedReader().use { it.readText() }
            } else {
                null
            }
        } finally {
            connection.disconnect()
        }
    }.getOrNull()

    private companion object {
        const val CACHE_MILLIS = 15 * 60 * 1000L
    }
}
