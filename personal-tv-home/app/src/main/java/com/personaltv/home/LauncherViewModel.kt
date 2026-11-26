package com.personaltv.home

import android.app.SearchManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.speech.RecognizerIntent
import android.text.format.DateFormat
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.personaltv.home.core.AppRef
import com.personaltv.home.core.DockOrder
import com.personaltv.home.core.Temperature
import com.personaltv.home.core.WeatherCodes
import com.personaltv.home.core.WeatherKind
import com.personaltv.home.data.ClockPreference
import com.personaltv.home.data.LauncherSettings
import com.personaltv.home.data.Library
import com.personaltv.home.data.LoadedWallpaper
import com.personaltv.home.data.Place
import com.personaltv.home.data.ProgramsState
import com.personaltv.home.data.SavedLocation
import com.personaltv.home.data.TemperaturePreference
import com.personaltv.home.data.TitleCollection
import com.personaltv.home.data.TitleItem
import com.personaltv.home.data.TvApp
import com.personaltv.home.data.WallpaperOption
import com.personaltv.home.data.WeatherNow
import com.personaltv.home.media.MediaListenerService
import com.personaltv.home.media.NowPlaying
import com.personaltv.home.ui.Route
import com.personaltv.home.ui.Sheet
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale
import java.util.TimeZone

@Immutable
data class WeatherUi(
    val temperature: String,
    val condition: String,
    val detail: String,
    val kind: WeatherKind,
    val isDay: Boolean,
)

@Immutable
data class Toast(val id: Long, val text: String)

@OptIn(ExperimentalCoroutinesApi::class)
class LauncherViewModel(private val c: AppContainer) : ViewModel() {

    // ---- Settings ---------------------------------------------------------------------------

    /** Settings as stored. Unlike [settings], this never starts from defaults before the first read. */
    private val stored = c.settings.settings.shareIn(viewModelScope, SharingStarted.Eagerly, replay = 1)

    val settings: StateFlow<LauncherSettings> =
        stored.stateIn(viewModelScope, SharingStarted.Eagerly, LauncherSettings())

    val use24Hour: StateFlow<Boolean> = stored.map {
        when (it.clock) {
            ClockPreference.System -> DateFormat.is24HourFormat(c.context)
            ClockPreference.TwelveHour -> false
            ClockPreference.TwentyFourHour -> true
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, DateFormat.is24HourFormat(c.context))

    fun updateSettings(transform: (LauncherSettings) -> LauncherSettings) {
        viewModelScope.launch { c.settings.update(transform) }
    }

    // ---- Apps and dock ----------------------------------------------------------------------

    val artwork get() = c.artwork

    val apps: StateFlow<List<TvApp>> =
        c.apps.apps.map { it.orEmpty() }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val dock: StateFlow<List<TvApp>> = combine(c.apps.apps, stored) { installed, s ->
        val byKey = installed.orEmpty().associateBy { it.key }
        s.favorites.orEmpty().mapNotNull { byKey[it] }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** False until both the installed apps and the saved dock are known, so Home never flashes empty. */
    val dockReady: StateFlow<Boolean> = combine(c.apps.apps, stored) { installed, s -> installed != null && s.favorites != null }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val _movingKey = MutableStateFlow<String?>(null)
    val movingKey: StateFlow<String?> = _movingKey.asStateFlow()

    fun launch(app: TvApp) {
        if (start(c.apps.launchIntent(app))) {
            updateSettings { it.copy(recentApps = DockOrder.recordLaunch(it.recentApps, app.key)) }
        } else {
            toast("${app.label} couldn't be opened")
        }
    }

    fun toggleDock(app: TvApp) {
        val inDock = dock.value.any { it.key == app.key }
        updateSettings { s ->
            val current = s.favorites.orEmpty()
            s.copy(favorites = if (inDock) DockOrder.remove(current, app.key) else DockOrder.add(current, app.key))
        }
        dismissSheet()
        toast(if (inDock) "Removed from the dock" else "Added to the dock")
    }

    fun startMoving(app: TvApp) {
        dismissSheet()
        _movingKey.value = app.key
    }

    fun moveInDock(delta: Int) {
        val key = _movingKey.value ?: return
        updateSettings { s -> s.copy(favorites = DockOrder.move(s.favorites.orEmpty(), key, delta)) }
    }

    fun stopMoving() {
        _movingKey.value = null
    }

    fun resetDock() {
        val suggested = DockOrder.suggested(apps.value.map { AppRef(it.key, it.packageName, it.label) })
        updateSettings { it.copy(favorites = suggested) }
        toast("The dock is back to its suggested apps")
    }

    fun openAppInfo(app: TvApp) {
        dismissSheet()
        start(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", app.packageName, null)))
    }

    fun uninstall(app: TvApp) {
        dismissSheet()
        start(Intent(Intent.ACTION_DELETE, Uri.fromParts("package", app.packageName, null)))
    }

    // ---- Wallpaper --------------------------------------------------------------------------

    private val epochDay = flow {
        while (true) {
            emit(LocalDate.now().toEpochDay())
            val now = LocalDateTime.now()
            delay(Duration.between(now, now.toLocalDate().plusDays(1).atStartOfDay()).toMillis() + 1_000)
        }
    }

    val wallpaper: StateFlow<LoadedWallpaper?> = combine(stored, epochDay) { s, day ->
        val option = if (s.rotateDaily) {
            c.wallpapers.sceneForDay(day)
        } else {
            c.wallpapers.option(s.wallpaperId) ?: c.wallpapers.scenes.first()
        }
        option to s.glass
    }
        .distinctUntilChanged()
        .mapLatest { (option, glass) ->
            runCatching { c.wallpapers.load(option, glass) }.getOrNull()
                ?: runCatching { c.wallpapers.load(c.wallpapers.scenes.first(), glass) }.getOrNull()
        }
        .filterNotNull()
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val scenes: List<WallpaperOption> get() = c.wallpapers.scenes

    private val _photos = MutableStateFlow<List<WallpaperOption>>(emptyList())
    val photos: StateFlow<List<WallpaperOption>> = _photos.asStateFlow()

    private val _photosAllowed = MutableStateFlow(false)
    val photosAllowed: StateFlow<Boolean> = _photosAllowed.asStateFlow()

    val photoPermission: String get() = c.wallpapers.photoPermission()

    fun refreshPhotos() {
        _photosAllowed.value = c.wallpapers.hasPhotoPermission()
        viewModelScope.launch { _photos.value = c.wallpapers.devicePhotos() }
    }

    fun chooseWallpaper(option: WallpaperOption) {
        updateSettings { it.copy(wallpaperId = option.id, rotateDaily = false) }
    }

    // ---- Weather ----------------------------------------------------------------------------

    private var guessedLocation = false

    val weather: StateFlow<WeatherUi?> = stored
        .map { Triple(it.showWeather, it.location, it.temperature) }
        .distinctUntilChanged()
        .flatMapLatest { (show, location, unit) ->
            when {
                !show -> flowOf(null)
                location == null -> flow {
                    emit(null)
                    guessLocation()
                }
                else -> flow {
                    while (true) {
                        c.weather.current(location)?.let { emit(it.toUi(unit)) }
                        delay(20 * 60 * 1000L)
                    }
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private suspend fun guessLocation() {
        if (guessedLocation) return
        guessedLocation = true
        val guess = c.weather.locationFromTimeZone(TimeZone.getDefault().id) ?: return
        c.settings.update { s -> if (s.location == null) s.copy(location = guess) else s }
    }

    private fun WeatherNow.toUi(unit: TemperaturePreference): WeatherUi {
        val fahrenheit = when (unit) {
            TemperaturePreference.Fahrenheit -> true
            TemperaturePreference.Celsius -> false
            TemperaturePreference.Auto -> Temperature.prefersFahrenheit(Locale.getDefault().country)
        }
        val high = highC
        val low = lowC
        val range = if (high != null && low != null) {
            "H ${Temperature.fromCelsius(high, fahrenheit)}°  L ${Temperature.fromCelsius(low, fahrenheit)}°"
        } else {
            null
        }
        return WeatherUi(
            temperature = "${Temperature.fromCelsius(temperatureC, fahrenheit)}°",
            condition = WeatherCodes.describe(code),
            detail = listOfNotNull(place, range).joinToString("  ·  "),
            kind = WeatherCodes.kind(code),
            isDay = isDay,
        )
    }

    private val _placeResults = MutableStateFlow<List<Place>>(emptyList())
    val placeResults: StateFlow<List<Place>> = _placeResults.asStateFlow()
    private var placeSearch: Job? = null

    fun searchPlaces(query: String) {
        placeSearch?.cancel()
        placeSearch = viewModelScope.launch {
            delay(350)
            _placeResults.value = c.weather.search(query)
        }
    }

    fun choosePlace(place: Place) {
        updateSettings { it.copy(location = SavedLocation(place.name, place.latitude, place.longitude, fromTimeZone = false), showWeather = true) }
        dismissSheet()
    }

    fun useTimeZoneLocation() {
        viewModelScope.launch {
            val guess = c.weather.locationFromTimeZone(TimeZone.getDefault().id)
            if (guess != null) {
                c.settings.update { it.copy(location = guess, showWeather = true) }
            } else {
                toast("Couldn't place this time zone; search for your city instead")
            }
            dismissSheet()
        }
    }

    // ---- Discover and My Space --------------------------------------------------------------

    private val _programs = MutableStateFlow(ProgramsState())
    val programs: StateFlow<ProgramsState> = _programs.asStateFlow()

    val programsPermission: String get() = com.personaltv.home.data.ProgramsRepository.PERMISSION

    private val _listingsDenied = MutableStateFlow(false)

    /** True once the TV has refused listings access, so Discover stops offering to ask. */
    val listingsDenied: StateFlow<Boolean> = _listingsDenied.asStateFlow()

    fun onListingsPermission(granted: Boolean) {
        _listingsDenied.value = !granted
        refreshPrograms()
    }

    fun refreshPrograms() {
        viewModelScope.launch {
            _programs.value = c.programs.load(apps.value.associate { it.packageName to it.label })
        }
    }

    val library: StateFlow<Library> = c.library.library

    fun openTitle(item: TitleItem) {
        val intent = item.intentUri?.let { runCatching { Intent.parseUri(it, Intent.URI_INTENT_SCHEME) }.getOrNull() }?.apply {
            // Titles come from other apps' data: open them only in their own app, with no URI grants.
            selector = null
            flags = flags and URI_GRANT_FLAGS.inv()
            if (component == null && `package` == null) `package` = item.packageName
        }
        if (intent != null && start(intent)) return
        val app = apps.value.firstOrNull { it.packageName == item.packageName }
        if (app != null) launch(app) else toast("The app for this title isn't installed")
    }

    fun save(item: TitleItem) {
        c.library.save(item)
        dismissSheet()
        toast("Saved to My Space")
    }

    fun removeSaved(item: TitleItem) {
        c.library.remove(item.id)
        dismissSheet()
        toast("Removed from My Space")
    }

    fun createCollection(name: String, first: TitleItem?) {
        if (name.isBlank()) return
        c.library.createCollection(name, first)
        dismissSheet()
        toast("Collection created")
    }

    fun addToCollection(collection: TitleCollection, item: TitleItem) {
        c.library.addToCollection(collection.id, item)
        dismissSheet()
        toast("Added to ${collection.name}")
    }

    fun removeFromCollection(collectionId: String, item: TitleItem) {
        c.library.removeFromCollection(collectionId, item.id)
        dismissSheet()
    }

    fun deleteCollection(collection: TitleCollection) {
        c.library.deleteCollection(collection.id)
        dismissSheet()
        val top = _backStack.value.last()
        if (top is Route.Collection && top.id == collection.id) onBack()
        toast("Collection deleted")
    }

    // ---- Music ------------------------------------------------------------------------------

    val nowPlaying: StateFlow<NowPlaying?> = c.media.nowPlaying
    val mediaAccess: StateFlow<Boolean> = c.media.hasAccess

    fun playPause() = c.media.playPause()
    fun next() = c.media.next()
    fun previous() = c.media.previous()

    fun openPlayingApp() {
        if (c.media.openSessionActivity()) return
        val playing = nowPlaying.value ?: return
        apps.value.firstOrNull { it.packageName == playing.packageName }?.let(::launch)
    }

    /** The My Space id an album gets when saved from the player. */
    fun titleIdFor(playing: NowPlaying): String =
        "music:${playing.packageName}:${(playing.album.ifBlank { playing.title } + "|" + playing.artist).hashCode()}"

    fun saveNowPlaying() {
        val playing = nowPlaying.value ?: return
        viewModelScope.launch {
            val name = playing.album.ifBlank { playing.title }
            val id = titleIdFor(playing)
            val image = c.media.currentArtwork()?.let { c.library.storeArtwork(id, it) }
            c.library.save(
                TitleItem(
                    id = id,
                    title = name,
                    subtitle = playing.artist.ifBlank { playing.appLabel },
                    imageUri = image,
                    imageAspect = 1f,
                    packageName = playing.packageName,
                ),
            )
            toast("Saved to My Space")
        }
    }

    /** Opens the system screen that grants access; explains the alternative if there isn't one. */
    fun requestMediaAccess() {
        val component = ComponentName(c.context, MediaListenerService::class.java).flattenToString()
        val detail = if (Build.VERSION.SDK_INT >= 30) {
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, component)
        } else {
            null
        }
        if ((detail != null && start(detail)) || start(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))) return
        showSheet(Sheet.MediaAccess)
    }

    // ---- System -----------------------------------------------------------------------------

    val packageName: String get() = c.context.packageName

    val systemSettingsLabel: String = when {
        Build.MODEL.contains("Chromecast", ignoreCase = true) -> "Chromecast settings"
        Build.MODEL.contains("Google TV", ignoreCase = true) -> "Google TV settings"
        else -> "System settings"
    }

    val canVoiceSearch: Boolean = Intent(Intent.ACTION_ASSIST).resolveActivity(c.context.packageManager) != null
    val canSearchEverywhere: Boolean = Intent(GLOBAL_SEARCH).resolveActivity(c.context.packageManager) != null

    fun openSystemSettings() {
        closePanel()
        if (!start(Intent(Settings.ACTION_SETTINGS))) toast("System settings aren't available")
    }

    fun voiceSearch() {
        if (!start(Intent(Intent.ACTION_ASSIST))) start(Intent(RecognizerIntent.ACTION_VOICE_SEARCH_HANDS_FREE))
    }

    fun searchEverywhere(query: String) {
        if (!start(Intent(GLOBAL_SEARCH).putExtra(SearchManager.QUERY, query))) {
            start(Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, query))
        }
    }

    private fun start(intent: Intent): Boolean = try {
        c.context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }

    // ---- Navigation and overlays ------------------------------------------------------------

    private val _backStack = MutableStateFlow<List<Route>>(listOf(Route.Home))
    val backStack: StateFlow<List<Route>> = _backStack.asStateFlow()

    private val _panelOpen = MutableStateFlow(false)
    val panelOpen: StateFlow<Boolean> = _panelOpen.asStateFlow()

    private val _sheet = MutableStateFlow<Sheet?>(null)
    val sheet: StateFlow<Sheet?> = _sheet.asStateFlow()

    private val _toast = MutableStateFlow<Toast?>(null)
    val toast: StateFlow<Toast?> = _toast.asStateFlow()

    private val _homePressed = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** Emits when Home is pressed while already home: the dock returns to its first app. */
    val homePressed: SharedFlow<Unit> = _homePressed.asSharedFlow()

    fun navigate(route: Route) {
        _panelOpen.value = false
        _sheet.value = null
        _movingKey.value = null
        val stack = _backStack.value
        _backStack.value = when {
            route == Route.Home -> listOf(Route.Home)
            stack.last() == route -> stack
            // Detail screens stack; top-level screens replace one another above Home.
            route is Route.Collection || route == Route.NowPlaying -> stack + route
            else -> listOf(Route.Home, route)
        }
        when (route) {
            Route.Discover -> refreshPrograms()
            Route.Wallpapers -> refreshPhotos()
            else -> Unit
        }
    }

    /** Back closes the topmost layer. At Home there is nowhere further back, by design. */
    fun onBack() {
        when {
            _sheet.value != null -> _sheet.value = null
            _panelOpen.value -> _panelOpen.value = false
            _movingKey.value != null -> _movingKey.value = null
            _backStack.value.size > 1 -> _backStack.value = _backStack.value.dropLast(1)
        }
    }

    fun goHome() {
        val alreadyHome = _backStack.value.size == 1 && _sheet.value == null && !_panelOpen.value
        _sheet.value = null
        _panelOpen.value = false
        _movingKey.value = null
        _backStack.value = listOf(Route.Home)
        if (alreadyHome) _homePressed.tryEmit(Unit)
    }

    fun openPanel() {
        _sheet.value = null
        _panelOpen.value = true
    }

    fun closePanel() {
        _panelOpen.value = false
    }

    fun showSheet(sheet: Sheet) {
        _panelOpen.value = false
        _sheet.value = sheet
    }

    fun dismissSheet() {
        _sheet.value = null
    }

    fun toast(text: String) {
        _toast.value = Toast(System.nanoTime(), text)
    }

    fun clearToast(id: Long) {
        if (_toast.value?.id == id) _toast.value = null
    }

    fun onResume() {
        c.apps.refresh()
        c.media.refresh()
        if (_backStack.value.last() == Route.Discover) refreshPrograms()
        if (_backStack.value.last() == Route.Wallpapers) refreshPhotos()
    }

    init {
        // First run: fill the dock with the streaming apps people usually keep close.
        viewModelScope.launch {
            val installed = c.apps.apps.filterNotNull().first()
            if (stored.first().favorites == null) {
                val suggested = DockOrder.suggested(installed.map { AppRef(it.key, it.packageName, it.label) })
                c.settings.update { s -> if (s.favorites == null) s.copy(favorites = suggested) else s }
            }
        }
    }

    companion object {
        private const val GLOBAL_SEARCH = "android.search.action.GLOBAL_SEARCH"
        private const val URI_GRANT_FLAGS = Intent.FLAG_GRANT_READ_URI_PERMISSION or
            Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
            Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or
            Intent.FLAG_GRANT_PREFIX_URI_PERMISSION

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as PersonalTvApp
                LauncherViewModel(app.container)
            }
        }
    }
}
