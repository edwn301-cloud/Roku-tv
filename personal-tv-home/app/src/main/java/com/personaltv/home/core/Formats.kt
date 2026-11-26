package com.personaltv.home.core

import java.text.Normalizer
import kotlin.math.roundToInt

/** WMO weather interpretation codes, as returned by Open-Meteo. */
enum class WeatherKind { Clear, PartlyCloudy, Cloudy, Fog, Drizzle, Rain, Snow, Thunder }

object WeatherCodes {
    fun kind(code: Int): WeatherKind = when (code) {
        0, 1 -> WeatherKind.Clear
        2 -> WeatherKind.PartlyCloudy
        3 -> WeatherKind.Cloudy
        45, 48 -> WeatherKind.Fog
        51, 53, 55, 56, 57 -> WeatherKind.Drizzle
        61, 63, 65, 66, 67, 80, 81, 82 -> WeatherKind.Rain
        71, 73, 75, 77, 85, 86 -> WeatherKind.Snow
        95, 96, 99 -> WeatherKind.Thunder
        else -> WeatherKind.Cloudy
    }

    fun describe(code: Int): String = when (code) {
        0 -> "Clear"
        1 -> "Mostly clear"
        2 -> "Partly cloudy"
        3 -> "Overcast"
        45, 48 -> "Fog"
        51, 53, 55 -> "Drizzle"
        56, 57 -> "Freezing drizzle"
        61 -> "Light rain"
        63 -> "Rain"
        65 -> "Heavy rain"
        66, 67 -> "Freezing rain"
        71 -> "Light snow"
        73 -> "Snow"
        75 -> "Heavy snow"
        77 -> "Snow grains"
        80, 81 -> "Showers"
        82 -> "Heavy showers"
        85, 86 -> "Snow showers"
        95 -> "Thunderstorms"
        96, 99 -> "Thunderstorms and hail"
        else -> "Cloudy"
    }
}

object Temperature {
    fun fromCelsius(celsius: Double, fahrenheit: Boolean): Int =
        (if (fahrenheit) celsius * 9.0 / 5.0 + 32.0 else celsius).roundToInt()

    /** Countries that read temperatures in Fahrenheit. */
    fun prefersFahrenheit(countryCode: String): Boolean =
        countryCode.uppercase() in setOf("US", "LR", "MM", "BS", "BZ", "KY", "PW", "FM", "MH", "PR", "GU", "VI", "AS")
}

object ClockFormat {
    /** "9:41" in 12-hour form (the clock stays quiet, without AM/PM), "09:41" in 24-hour form. */
    fun format(hour: Int, minute: Int, use24Hour: Boolean): String {
        val mm = minute.toString().padStart(2, '0')
        return if (use24Hour) {
            "${hour.toString().padStart(2, '0')}:$mm"
        } else {
            val h = when (val x = hour % 12) { 0 -> 12; else -> x }
            "$h:$mm"
        }
    }

    /** Milliseconds from [epochMillis] until the next minute begins. */
    fun millisToNextMinute(epochMillis: Long): Long = 60_000L - (epochMillis % 60_000L)
}

object Durations {
    /** Track times: "0:07", "3:42", "1:02:09". */
    fun format(millis: Long): String {
        val total = (millis.coerceAtLeast(0) / 1000).toInt()
        val h = total / 3600
        val m = (total % 3600) / 60
        val s = total % 60
        val ss = s.toString().padStart(2, '0')
        return if (h > 0) "$h:${m.toString().padStart(2, '0')}:$ss" else "$m:$ss"
    }
}

object TimeZoneCity {
    /** A city to look up for a time zone id such as "America/Los_Angeles"; null for zones like "UTC". */
    fun cityFor(zoneId: String): String? {
        if (!zoneId.contains('/') || zoneId.startsWith("Etc/") || zoneId.startsWith("SystemV/")) return null
        val city = zoneId.substringAfterLast('/').replace('_', ' ').trim()
        return city.ifEmpty { null }
    }
}

object SearchMatcher {
    /** Ranks how well [candidate] answers [query]; 0 means it does not match at all. */
    fun score(query: String, candidate: String): Int {
        val q = normalize(query)
        if (q.isEmpty()) return 0
        val c = normalize(candidate)
        if (c.isEmpty()) return 0
        val qCompact = q.replace(" ", "")
        val cCompact = c.replace(" ", "")
        val words = c.split(' ')
        return when {
            c == q || cCompact == qCompact -> 100
            c.startsWith(q) -> 85
            cCompact.startsWith(qCompact) -> 80
            words.any { it.startsWith(q) } -> 70
            c.contains(q) -> 50
            words.joinToString("") { it.take(1) }.startsWith(qCompact) && qCompact.length > 1 -> 40
            isSubsequence(qCompact, cCompact) && qCompact.length > 1 -> 20
            else -> 0
        }
    }

    fun normalize(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .lowercase()
            .replace(Regex("[^\\p{L}\\p{Nd}]+"), " ")
            .trim()

    private fun isSubsequence(needle: String, haystack: String): Boolean {
        var i = 0
        for (ch in haystack) {
            if (i < needle.length && needle[i] == ch) i++
        }
        return i == needle.length
    }
}
