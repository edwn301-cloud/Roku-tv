package com.personaltv.home.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

enum class GlassStyle(val label: String) { Clear("Clear"), Balanced("Balanced"), Frosted("Frosted") }

enum class Shading(val label: String) { Light("Light"), Balanced("Balanced"), Deep("Deep") }

enum class MotionLevel(val label: String) { Full("Full"), Reduced("Reduced") }

enum class ClockPreference(val label: String) {
    System("Automatic"),
    TwelveHour("12-hour"),
    TwentyFourHour("24-hour"),
}

enum class TemperaturePreference(val label: String) {
    Auto("Automatic"),
    Celsius("Celsius"),
    Fahrenheit("Fahrenheit"),
}

data class SavedLocation(
    val name: String,
    val latitude: Double,
    val longitude: Double,
    /** True when it was guessed from the time zone rather than chosen. */
    val fromTimeZone: Boolean,
)

data class LauncherSettings(
    /** Package names in dock order; null until the dock has been set up for the first time. */
    val favorites: List<String>? = null,
    val wallpaperId: String = WallpaperRepository.DEFAULT_ID,
    val rotateDaily: Boolean = false,
    val glass: GlassStyle = GlassStyle.Balanced,
    val shading: Shading = Shading.Balanced,
    val clock: ClockPreference = ClockPreference.System,
    val temperature: TemperaturePreference = TemperaturePreference.Auto,
    val showWeather: Boolean = true,
    val location: SavedLocation? = null,
    val showFocusedName: Boolean = true,
    val motion: MotionLevel = MotionLevel.Full,
    /** Most recently opened first. */
    val recentApps: List<String> = emptyList(),
)

private val Context.launcherStore: DataStore<Preferences> by preferencesDataStore(name = "launcher")

class SettingsRepository(context: Context) {

    private val store = context.applicationContext.launcherStore

    val settings: Flow<LauncherSettings> = store.data
        .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
        .map { it.toSettings() }

    suspend fun update(transform: (LauncherSettings) -> LauncherSettings) {
        store.edit { prefs -> prefs.write(transform(prefs.toSettings())) }
    }

    private object Keys {
        val favorites = stringPreferencesKey("favorites")
        val wallpaper = stringPreferencesKey("wallpaper")
        val rotateDaily = booleanPreferencesKey("rotate_daily")
        val glass = stringPreferencesKey("glass")
        val shading = stringPreferencesKey("shading")
        val clock = stringPreferencesKey("clock")
        val temperature = stringPreferencesKey("temperature")
        val showWeather = booleanPreferencesKey("show_weather")
        val locationName = stringPreferencesKey("location_name")
        val locationLat = doublePreferencesKey("location_lat")
        val locationLon = doublePreferencesKey("location_lon")
        val locationAuto = booleanPreferencesKey("location_auto")
        val showFocusedName = booleanPreferencesKey("show_focused_name")
        val motion = stringPreferencesKey("motion")
        val recent = stringPreferencesKey("recent_apps")
    }

    private fun Preferences.toSettings(): LauncherSettings {
        val defaults = LauncherSettings()
        val name = this[Keys.locationName]
        val lat = this[Keys.locationLat]
        val lon = this[Keys.locationLon]
        return LauncherSettings(
            favorites = this[Keys.favorites]?.let(::splitList),
            wallpaperId = this[Keys.wallpaper] ?: defaults.wallpaperId,
            rotateDaily = this[Keys.rotateDaily] ?: defaults.rotateDaily,
            glass = enumOr(this[Keys.glass], defaults.glass),
            shading = enumOr(this[Keys.shading], defaults.shading),
            clock = enumOr(this[Keys.clock], defaults.clock),
            temperature = enumOr(this[Keys.temperature], defaults.temperature),
            showWeather = this[Keys.showWeather] ?: defaults.showWeather,
            location = if (name != null && lat != null && lon != null) {
                SavedLocation(name, lat, lon, this[Keys.locationAuto] ?: false)
            } else {
                null
            },
            showFocusedName = this[Keys.showFocusedName] ?: defaults.showFocusedName,
            motion = enumOr(this[Keys.motion], defaults.motion),
            recentApps = this[Keys.recent]?.let(::splitList).orEmpty(),
        )
    }

    private fun MutablePreferences.write(s: LauncherSettings) {
        val favorites = s.favorites
        if (favorites == null) remove(Keys.favorites) else this[Keys.favorites] = favorites.joinToString("\n")
        this[Keys.wallpaper] = s.wallpaperId
        this[Keys.rotateDaily] = s.rotateDaily
        this[Keys.glass] = s.glass.name
        this[Keys.shading] = s.shading.name
        this[Keys.clock] = s.clock.name
        this[Keys.temperature] = s.temperature.name
        this[Keys.showWeather] = s.showWeather
        val location = s.location
        if (location == null) {
            remove(Keys.locationName)
            remove(Keys.locationLat)
            remove(Keys.locationLon)
            remove(Keys.locationAuto)
        } else {
            this[Keys.locationName] = location.name
            this[Keys.locationLat] = location.latitude
            this[Keys.locationLon] = location.longitude
            this[Keys.locationAuto] = location.fromTimeZone
        }
        this[Keys.showFocusedName] = s.showFocusedName
        this[Keys.motion] = s.motion.name
        this[Keys.recent] = s.recentApps.joinToString("\n")
    }

    private fun splitList(value: String): List<String> = value.split('\n').filter { it.isNotBlank() }

    private inline fun <reified T : Enum<T>> enumOr(name: String?, default: T): T =
        enumValues<T>().firstOrNull { it.name == name } ?: default
}
