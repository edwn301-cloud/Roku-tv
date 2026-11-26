package com.personaltv.home.ui

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import com.github.takahirom.roborazzi.captureRoboImage
import com.personaltv.home.WeatherUi
import com.personaltv.home.core.WeatherKind
import com.personaltv.home.data.AppArtwork
import com.personaltv.home.data.ArtworkKind
import com.personaltv.home.data.ArtworkSource
import com.personaltv.home.data.GlassStyle
import com.personaltv.home.data.LauncherSettings
import com.personaltv.home.data.Library
import com.personaltv.home.data.LoadedWallpaper
import com.personaltv.home.data.ProgramsState
import com.personaltv.home.data.TitleCollection
import com.personaltv.home.data.TitleItem
import com.personaltv.home.data.TvApp
import com.personaltv.home.data.WallpaperRepository
import com.personaltv.home.media.NowPlaying
import com.personaltv.home.ui.components.LocalArtworkSource
import com.personaltv.home.ui.components.LocalNow
import com.personaltv.home.ui.components.WallpaperLayer
import com.personaltv.home.ui.glass.Backdrop
import com.personaltv.home.ui.glass.LocalBackdrop
import com.personaltv.home.ui.glass.LocalRootSize
import com.personaltv.home.ui.home.DockMemory
import com.personaltv.home.ui.home.EdgeMarginSpec
import com.personaltv.home.ui.home.HomeActions
import com.personaltv.home.ui.home.HomeScreen
import com.personaltv.home.ui.home.HomeState
import com.personaltv.home.ui.overlays.AppOptionsSheet
import com.personaltv.home.ui.overlays.SettingsPanel
import com.personaltv.home.ui.player.NowPlayingScreen
import com.personaltv.home.ui.screens.AppearanceScreen
import com.personaltv.home.ui.screens.AppsScreen
import com.personaltv.home.ui.screens.DiscoverScreen
import com.personaltv.home.ui.screens.MySpaceScreen
import com.personaltv.home.ui.screens.ScreenChrome
import com.personaltv.home.ui.screens.WallpapersScreen
import com.personaltv.home.ui.theme.Appearance
import com.personaltv.home.ui.theme.LauncherTheme
import com.personaltv.home.data.Shading
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalTime

/**
 * Renders the main screens at TV size (1920 x 1080) with sample apps, real wallpapers and
 * generated album art, into app/build/screenshots. Run: ./gradlew :app:testDebugUnitTest
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi-land-television", application = Application::class)
class ScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = RuntimeEnvironment.getApplication()

    private val banners = mutableMapOf<String, Pair<Long, Long>>()

    private val apps = listOf(
        sampleApp("tv.stream.one", "Streamline", 0xFF0B0B0F, 0xFFE50914),
        sampleApp("tv.video.two", "VideoTube", 0xFF181818, 0xFFFF2E2E),
        sampleApp("tv.prime.three", "Riverflix", 0xFF0F1B2D, 0xFF35A7FF),
        sampleApp("tv.disco.four", "Starlight+", 0xFF0A1446, 0xFFB9C7FF),
        sampleApp("tv.music.five", "Soundwave", 0xFF101010, 0xFF1ED760),
        sampleApp("tv.max.six", "Maxima", 0xFF2A0FA8, 0xFFFFFFFF),
        sampleApp("tv.plex.seven", "Homeplex", 0xFF1F1F1F, 0xFFE5A00D),
        sampleApp("tv.news.eight", "Newsroom", 0xFFF2F2F2, 0xFF1A1A1A),
    )

    private val weather = WeatherUi("18°", "Partly cloudy", "Lake Geneva  ·  H 21°  L 12°", WeatherKind.PartlyCloudy, isDay = true)

    private val wallpaper: LoadedWallpaper by lazy {
        val repo = WallpaperRepository(context)
        runBlocking { repo.load(repo.scenes.first(), GlassStyle.Balanced) }
    }

    @Test
    fun home() = snap("01_home") {
        HomeScreen(homeState(), noHomeActions(), DockMemory(), emptyFlow())
    }

    @Test
    fun homeWithMusic() = snap("02_home_music") {
        HomeScreen(homeState(playing = nowPlaying()), noHomeActions(), DockMemory(), emptyFlow())
    }

    @Test
    fun settingsPanel() = snap("03_settings_panel") {
        HomeScreen(homeState(), noHomeActions(), DockMemory(), emptyFlow())
        SettingsPanel(visible = true, current = Route.Home, systemLabel = "Chromecast settings", onSystemSettings = {}, onNavigate = {})
    }

    @Test
    fun allApps() = snap("04_apps", depth = 1f) {
        AppsScreen(apps + apps.map { it.copy(packageName = it.packageName + ".b", label = it.label + " Kids") }, setOf(apps[0].key), chrome(), {}, {})
    }

    @Test
    fun nowPlayingScreen() = snap("05_now_playing") {
        NowPlayingScreen(nowPlaying(), hasAccess = true, saved = false, {}, {}, {}, {}, {}, {}, {})
    }

    @Test
    fun discover() = snap("06_discover", depth = 1f) {
        DiscoverScreen(
            programs = ProgramsState(permissionGranted = false, loaded = true),
            listingsDenied = false,
            recentApps = apps.take(3),
            moreApps = apps.drop(3),
            dockKeys = apps.map { it.key }.toSet(),
            chrome = chrome(),
            onAllowListings = {},
            onOpenTitle = {},
            onTitleOptions = {},
            onOpenApp = {},
            onAppOptions = {},
        )
    }

    @Test
    fun mySpaceEmpty() = snap("07_my_space_empty", depth = 1f) {
        MySpaceScreen(Library(loaded = true), chrome(), {}, {}, {}, {}, {}, {})
    }

    @Test
    fun mySpace() = snap("08_my_space", depth = 1f) {
        val saved = listOf(
            TitleItem("a", "The Long Coast", "Season 2", packageName = "x"),
            TitleItem("b", "Night Trains", "Documentary", packageName = "x"),
            TitleItem("c", "Northern Lights", "Live concert", packageName = "x"),
        )
        MySpaceScreen(
            Library(saved, listOf(TitleCollection("w", "Weekend", listOf("a", "b"))), loaded = true),
            chrome(), {}, {}, {}, {}, {}, {},
        )
    }

    @Test
    fun appearance() = snap("09_appearance", depth = 1f) {
        AppearanceScreen(LauncherSettings(), mediaAccess = false, chrome(), {}, {}, {}, {}, {})
    }

    @Test
    fun wallpapers() = snap("10_wallpapers", depth = 1f) {
        val repo = WallpaperRepository(context)
        WallpapersScreen(repo.scenes, emptyList(), photosAllowed = false, repo.scenes.first().id, rotateDaily = false, chrome(), {}, {}, {})
    }

    @Test
    fun appOptions() = snap("11_app_options") {
        HomeScreen(homeState(), noHomeActions(), DockMemory(), emptyFlow())
        AppOptionsSheet(apps[1], inDock = true, {}, {}, {}, {}, {})
    }

    // ---- harness ------------------------------------------------------------------------------

    private fun snap(name: String, depth: Float = 0f, content: @Composable () -> Unit) {
        compose.setContent { Stage(depth, content) }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(1_500)
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screenshots/$name.png")
    }

    @Composable
    private fun Stage(depth: Float, content: @Composable () -> Unit) {
        LauncherTheme(Appearance()) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val root = IntSize(constraints.maxWidth, constraints.maxHeight)
                val density = Density(root.width / 960f, 1f)
                CompositionLocalProvider(
                    LocalDensity provides density,
                    LocalRootSize provides root,
                    LocalArtworkSource provides FakeArtwork,
                    LocalNow provides { LocalTime.of(9, 41) },
                    LocalBringIntoViewSpec provides EdgeMarginSpec(72f * density.density),
                ) {
                    WallpaperLayer(wallpaper, Shading.Balanced, depth = { depth })
                    CompositionLocalProvider(LocalBackdrop provides Backdrop(wallpaper.backdrop, dim = { 0.30f * depth })) {
                        Box(Modifier.fillMaxSize()) { content() }
                    }
                }
            }
        }
    }

    private fun chrome() = ScreenChrome(use24Hour = false) {}

    private fun homeState(playing: NowPlaying? = null) = HomeState(
        dock = apps.take(7),
        dockReady = true,
        weather = weather,
        nowPlaying = playing,
        use24Hour = false,
        movingKey = null,
    )

    private fun noHomeActions() = HomeActions({}, {}, {}, {}, {}, {}, {}, {})

    private fun nowPlaying(): NowPlaying {
        val art = albumArt()
        val tiny = Bitmap.createScaledBitmap(art, 56, 56, true)
        val pixels = IntArray(56 * 56).also { tiny.getPixels(it, 0, 56, 0, 0, 56, 56) }
        val blurred = com.personaltv.home.core.Blur.gaussian(pixels, 56, 56, 5.5f)
        return NowPlaying(
            packageName = "tv.music.five",
            appLabel = "Soundwave",
            title = "Glass Harbour",
            artist = "The Quiet Hours",
            album = "Low Tide Sessions",
            artwork = art.asImageBitmap(),
            backdrop = Bitmap.createBitmap(blurred, 56, 56, Bitmap.Config.ARGB_8888).asImageBitmap(),
            accent = Color(0xFF7A4B9C),
            isPlaying = true,
            positionMs = 83_000,
            positionUpdatedAt = 0,
            speed = 0f,
            durationMs = 241_000,
            canSkipNext = true,
            canSkipPrevious = true,
        )
    }

    private fun albumArt(): Bitmap {
        val size = 600
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(0f, 0f, size.toFloat(), size.toFloat(), 0xFFFF7A59.toInt(), 0xFF5B2A86.toInt(), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), paint)
        paint.shader = null
        paint.color = 0xCCFFE3A8.toInt()
        canvas.drawCircle(size * 0.62f, size * 0.38f, size * 0.18f, paint)
        paint.color = 0x99201030.toInt()
        canvas.drawRect(0f, size * 0.7f, size.toFloat(), size.toFloat(), paint)
        return bmp
    }

    private fun sampleApp(pkg: String, label: String, background: Long, foreground: Long) =
        TvApp(pkg, "$pkg.Main", label, isLeanback = true).also { banners[pkg] = background to foreground }

    /** Banner-like artwork: the app's colour edge to edge with its name as a wordmark. */
    private val FakeArtwork = object : ArtworkSource {
        private val cache = mutableMapOf<String, AppArtwork>()
        override fun cached(app: TvApp): AppArtwork = cache.getOrPut(app.key) { render(app) }
        override suspend fun load(app: TvApp): AppArtwork = cached(app)

        private fun render(app: TvApp): AppArtwork {
            val (bg, fg) = banners[app.packageName.removeSuffix(".b")] ?: (0xFF333333 to 0xFFFFFFFF)
            val w = 320
            val h = 180
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            canvas.drawColor(bg.toInt())
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fg.toInt()
                textSize = 44f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(app.label.substringBefore(' ').uppercase(), w / 2f, h / 2f + 16f, paint)
            return AppArtwork(bmp.asImageBitmap(), Color(bg.toInt()), ArtworkKind.Banner, w / h.toFloat())
        }
    }
}
