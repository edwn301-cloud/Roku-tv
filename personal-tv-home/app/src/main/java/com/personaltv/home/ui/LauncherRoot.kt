package com.personaltv.home.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personaltv.home.LauncherViewModel
import com.personaltv.home.data.Library
import com.personaltv.home.data.MotionLevel
import com.personaltv.home.data.Place
import com.personaltv.home.ui.components.LocalArtworkSource
import com.personaltv.home.ui.components.WallpaperLayer
import com.personaltv.home.ui.glass.Backdrop
import com.personaltv.home.ui.glass.LocalBackdrop
import com.personaltv.home.ui.glass.LocalRootSize
import com.personaltv.home.ui.home.DockMemory
import com.personaltv.home.ui.home.EdgeMarginSpec
import com.personaltv.home.ui.home.HomeActions
import com.personaltv.home.ui.home.HomeScreen
import com.personaltv.home.ui.home.HomeState
import com.personaltv.home.ui.overlays.AddToCollectionSheet
import com.personaltv.home.ui.overlays.AppOptionsSheet
import com.personaltv.home.ui.overlays.CollectionOptionsSheet
import com.personaltv.home.ui.overlays.LocationSheet
import com.personaltv.home.ui.overlays.MediaAccessSheet
import com.personaltv.home.ui.overlays.NewCollectionSheet
import com.personaltv.home.ui.overlays.SettingsPanel
import com.personaltv.home.ui.overlays.SheetTransition
import com.personaltv.home.ui.overlays.TitleOptionsSheet
import com.personaltv.home.ui.overlays.ToastHost
import com.personaltv.home.ui.player.NowPlayingScreen
import com.personaltv.home.ui.screens.AppearanceScreen
import com.personaltv.home.ui.screens.AppsScreen
import com.personaltv.home.ui.screens.CollectionScreen
import com.personaltv.home.ui.screens.DiscoverScreen
import com.personaltv.home.ui.screens.MySpaceScreen
import com.personaltv.home.ui.screens.ScreenChrome
import com.personaltv.home.ui.screens.SearchScreen
import com.personaltv.home.ui.screens.WallpapersScreen
import com.personaltv.home.ui.theme.Appearance
import com.personaltv.home.ui.theme.LauncherTheme
import com.personaltv.home.ui.theme.Motion
import com.personaltv.home.ui.theme.Palette
import kotlinx.coroutines.delay

/** The UI is laid out on a 960 x 540 dp canvas and scaled to whatever the TV renders at. */
private const val CANVAS_WIDTH_DP = 960f

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LauncherRoot(vm: LauncherViewModel) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val wallpaper by vm.wallpaper.collectAsStateWithLifecycle()
    val backStack by vm.backStack.collectAsStateWithLifecycle()
    val panelOpen by vm.panelOpen.collectAsStateWithLifecycle()
    val sheet by vm.sheet.collectAsStateWithLifecycle()
    val toast by vm.toast.collectAsStateWithLifecycle()
    val apps by vm.apps.collectAsStateWithLifecycle()
    val dock by vm.dock.collectAsStateWithLifecycle()
    val dockReady by vm.dockReady.collectAsStateWithLifecycle()
    val movingKey by vm.movingKey.collectAsStateWithLifecycle()
    val weather by vm.weather.collectAsStateWithLifecycle()
    val use24Hour by vm.use24Hour.collectAsStateWithLifecycle()
    val nowPlaying by vm.nowPlaying.collectAsStateWithLifecycle()
    val mediaAccess by vm.mediaAccess.collectAsStateWithLifecycle()
    val library by vm.library.collectAsStateWithLifecycle()
    val programs by vm.programs.collectAsStateWithLifecycle()
    val listingsDenied by vm.listingsDenied.collectAsStateWithLifecycle()
    val photos by vm.photos.collectAsStateWithLifecycle()
    val photosAllowed by vm.photosAllowed.collectAsStateWithLifecycle()
    val places by vm.placeResults.collectAsStateWithLifecycle()

    val route = backStack.last()
    val appearance = Appearance(
        glass = settings.glass,
        reduceMotion = settings.motion == MotionLevel.Reduced,
        showFocusedName = settings.showFocusedName,
    )
    val dockMemory = remember { DockMemory() }
    val dockKeys = remember(dock) { dock.map { it.key }.toSet() }
    val screenFocus = remember { mutableMapOf<Route, FocusRequester>() }

    val listingsPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        vm.onListingsPermission(granted)
    }
    val photosPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        vm.refreshPhotos()
    }

    // Back always lands somewhere inside the launcher; at Home it does nothing.
    BackHandler { vm.onBack() }

    // When a panel or sheet closes, focus goes back to where it was on the screen beneath.
    val overlayOpen = panelOpen || sheet != null
    var openedOn by remember { mutableStateOf<Route?>(null) }
    LaunchedEffect(overlayOpen, route) {
        if (overlayOpen) {
            if (openedOn == null) openedOn = route
        } else {
            val origin = openedOn
            openedOn = null
            if (origin == route) {
                delay(40)
                screenFocus[route]?.requestFocus()
            }
        }
    }

    val appOptions: (com.personaltv.home.data.TvApp) -> Unit = { app -> vm.showSheet(Sheet.AppOptions(app, app.key in dockKeys)) }
    val titleOptions: (com.personaltv.home.data.TitleItem) -> Unit = { title -> vm.showSheet(Sheet.TitleOptions(title)) }
    val homeActions = remember(vm, dockKeys) {
        HomeActions(
            onOpenApp = vm::launch,
            onAppOptions = appOptions,
            onAllApps = { vm.navigate(Route.Apps) },
            onMove = vm::moveInDock,
            onMoveDone = vm::stopMoving,
            onOpenSettings = vm::openPanel,
            onOpenPlayer = { vm.navigate(Route.NowPlaying) },
            onPlayPause = vm::playPause,
        )
    }

    LauncherTheme(appearance) {
        BoxWithConstraints(Modifier.fillMaxSize().background(Palette.Ink)) {
            val rootSize = IntSize(constraints.maxWidth, constraints.maxHeight)
            val outer = LocalDensity.current
            val density = remember(rootSize.width, outer.fontScale) {
                Density(density = rootSize.width / CANVAS_WIDTH_DP, fontScale = outer.fontScale.coerceAtMost(1.3f))
            }
            val scrollSpec = remember(density) { EdgeMarginSpec(with(density) { 72.dp.toPx() }) }
            CompositionLocalProvider(
                LocalDensity provides density,
                LocalRootSize provides rootSize,
                LocalArtworkSource provides vm.artwork,
                LocalBringIntoViewSpec provides scrollSpec,
            ) {
                val depth by animateFloatAsState(
                    targetValue = if (route == Route.Home) 0f else 1f,
                    animationSpec = Motion.fade(appearance.reduceMotion, 420),
                    label = "depth",
                )
                WallpaperLayer(wallpaper, settings.shading, depth = { depth })
                val backdrop = remember(wallpaper) { Backdrop(wallpaper?.backdrop, dim = { 0.30f * depth }) }
                CompositionLocalProvider(LocalBackdrop provides backdrop) {
                    val chrome = ScreenChrome(use24Hour) { vm.openPanel() }
                    AnimatedContent(
                        targetState = route,
                        transitionSpec = { screenTransition(appearance.reduceMotion) },
                        label = "screen",
                    ) { r ->
                        val requester = screenFocus.getOrPut(r) { FocusRequester() }
                        Box(
                            Modifier
                                .fillMaxSize()
                                .focusRequester(requester)
                                .focusRestorer()
                                .focusGroup(),
                        ) {
                            Screen(
                                route = r,
                                vm = vm,
                                chrome = chrome,
                                home = HomeState(
                                    dock = dock,
                                    dockReady = dockReady,
                                    weather = if (settings.showWeather) weather else null,
                                    nowPlaying = nowPlaying,
                                    use24Hour = use24Hour,
                                    movingKey = movingKey,
                                ),
                                homeActions = homeActions,
                                dockMemory = dockMemory,
                                dockKeys = dockKeys,
                                library = library,
                                onAllowListings = { listingsPermission.launch(vm.programsPermission) },
                                onAllowPhotos = { photosPermission.launch(vm.photoPermission) },
                                appOptions = appOptions,
                                titleOptions = titleOptions,
                                listingsDenied = listingsDenied,
                                programs = programs,
                                photos = photos,
                                photosAllowed = photosAllowed,
                                mediaAccess = mediaAccess,
                            )
                        }
                    }
                    SettingsPanel(
                        visible = panelOpen,
                        current = route,
                        systemLabel = vm.systemSettingsLabel,
                        onSystemSettings = vm::openSystemSettings,
                        onNavigate = vm::navigate,
                    )
                    SheetHost(sheet, vm, library, places)
                    ToastHost(toast, vm::clearToast)
                }
            }
        }
    }
}

@Composable
private fun Screen(
    route: Route,
    vm: LauncherViewModel,
    chrome: ScreenChrome,
    home: HomeState,
    homeActions: HomeActions,
    dockMemory: DockMemory,
    dockKeys: Set<String>,
    library: Library,
    onAllowListings: () -> Unit,
    onAllowPhotos: () -> Unit,
    appOptions: (com.personaltv.home.data.TvApp) -> Unit,
    titleOptions: (com.personaltv.home.data.TitleItem) -> Unit,
    listingsDenied: Boolean,
    programs: com.personaltv.home.data.ProgramsState,
    photos: List<com.personaltv.home.data.WallpaperOption>,
    photosAllowed: Boolean,
    mediaAccess: Boolean,
) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val apps by vm.apps.collectAsStateWithLifecycle()
    when (route) {
        Route.Home -> HomeScreen(home, homeActions, dockMemory, vm.homePressed)
        Route.Apps -> AppsScreen(apps, dockKeys, chrome, vm::launch, appOptions)
        Route.Discover -> {
            val recent = remember(settings.recentApps, apps) {
                val byKey = apps.associateBy { it.key }
                settings.recentApps.mapNotNull { byKey[it] }.take(10)
            }
            val more = remember(apps, dockKeys, recent) {
                val recentKeys = recent.map { it.key }.toSet()
                apps.filter { it.key !in dockKeys && it.key !in recentKeys }.take(12)
            }
            DiscoverScreen(
                programs = programs,
                listingsDenied = listingsDenied,
                recentApps = recent,
                moreApps = more,
                dockKeys = dockKeys,
                chrome = chrome,
                onAllowListings = onAllowListings,
                onOpenTitle = vm::openTitle,
                onTitleOptions = titleOptions,
                onOpenApp = vm::launch,
                onAppOptions = appOptions,
            )
        }
        Route.MySpace -> MySpaceScreen(
            library = library,
            chrome = chrome,
            onOpenTitle = vm::openTitle,
            onTitleOptions = titleOptions,
            onOpenCollection = { vm.navigate(Route.Collection(it.id)) },
            onCollectionOptions = { vm.showSheet(Sheet.CollectionOptions(it)) },
            onNewCollection = { vm.showSheet(Sheet.NewCollection(null)) },
            onGoDiscover = { vm.navigate(Route.Discover) },
        )
        is Route.Collection -> {
            val collection = library.collections.firstOrNull { it.id == route.id }
            CollectionScreen(
                collection = collection,
                titles = collection?.let(library::titles).orEmpty(),
                chrome = chrome,
                onOpenTitle = vm::openTitle,
                onTitleOptions = { vm.showSheet(Sheet.TitleOptions(it, route.id)) },
            )
        }
        Route.Search -> SearchScreen(
            apps = apps,
            dockKeys = dockKeys,
            library = library,
            canVoiceSearch = vm.canVoiceSearch,
            canSearchEverywhere = vm.canSearchEverywhere,
            chrome = chrome,
            onOpenApp = vm::launch,
            onAppOptions = appOptions,
            onOpenTitle = vm::openTitle,
            onTitleOptions = titleOptions,
            onNavigate = vm::navigate,
            onVoiceSearch = vm::voiceSearch,
            onSearchEverywhere = vm::searchEverywhere,
        )
        Route.Wallpapers -> WallpapersScreen(
            scenes = vm.scenes,
            photos = photos,
            photosAllowed = photosAllowed,
            currentId = settings.wallpaperId,
            rotateDaily = settings.rotateDaily,
            chrome = chrome,
            onChoose = vm::chooseWallpaper,
            onRotateDaily = { on -> vm.updateSettings { it.copy(rotateDaily = on) } },
            onAllowPhotos = onAllowPhotos,
        )
        Route.Appearance -> AppearanceScreen(
            settings = settings,
            mediaAccess = mediaAccess,
            chrome = chrome,
            onUpdate = vm::updateSettings,
            onChooseLocation = { vm.showSheet(Sheet.Location) },
            onMediaAccess = vm::requestMediaAccess,
            onResetDock = vm::resetDock,
            onOpenWallpapers = { vm.navigate(Route.Wallpapers) },
        )
        Route.NowPlaying -> {
            val playing = home.nowPlaying
            NowPlayingScreen(
                playing = playing,
                hasAccess = mediaAccess,
                saved = playing != null && library.isSaved(vm.titleIdFor(playing)),
                onPlayPause = vm::playPause,
                onNext = vm::next,
                onPrevious = vm::previous,
                onSave = vm::saveNowPlaying,
                onOpenApp = vm::openPlayingApp,
                onAllowAccess = vm::requestMediaAccess,
                onBack = vm::onBack,
            )
        }
    }
}

@Composable
private fun SheetHost(sheet: Sheet?, vm: LauncherViewModel, library: Library, places: List<Place>) {
    // Holds the last sheet so it can animate away after it is dismissed.
    val held = remember { arrayOfNulls<Sheet>(1) }
    val shown = sheet?.also { held[0] = it } ?: held[0]
    SheetTransition(visible = sheet != null) {
        when (val s = shown) {
            is Sheet.AppOptions -> AppOptionsSheet(
                app = s.app,
                inDock = s.inDock,
                onOpen = {
                    vm.dismissSheet()
                    vm.launch(s.app)
                },
                onToggleDock = { vm.toggleDock(s.app) },
                onMove = { vm.startMoving(s.app) },
                onInfo = { vm.openAppInfo(s.app) },
                onUninstall = { vm.uninstall(s.app) },
            )
            is Sheet.TitleOptions -> {
                val saved = library.isSaved(s.title.id)
                TitleOptionsSheet(
                    title = s.title,
                    saved = saved,
                    inCollection = s.collectionId != null,
                    onOpen = {
                        vm.dismissSheet()
                        vm.openTitle(s.title)
                    },
                    onToggleSaved = { if (saved) vm.removeSaved(s.title) else vm.save(s.title) },
                    onAddToCollection = { vm.showSheet(Sheet.AddToCollection(s.title)) },
                    onRemoveFromCollection = { s.collectionId?.let { vm.removeFromCollection(it, s.title) } },
                )
            }
            is Sheet.AddToCollection -> AddToCollectionSheet(
                title = s.title,
                collections = library.collections,
                onChoose = { vm.addToCollection(it, s.title) },
                onNew = { vm.showSheet(Sheet.NewCollection(s.title)) },
            )
            is Sheet.NewCollection -> NewCollectionSheet(onCreate = { name -> vm.createCollection(name, s.firstTitle) })
            is Sheet.CollectionOptions -> CollectionOptionsSheet(
                collection = s.collection,
                onOpen = { vm.navigate(Route.Collection(s.collection.id)) },
                onDelete = { vm.deleteCollection(s.collection) },
            )
            Sheet.Location -> LocationSheet(places, vm::searchPlaces, vm::choosePlace, vm::useTimeZoneLocation)
            Sheet.MediaAccess -> MediaAccessSheet(vm.packageName, vm::dismissSheet)
            null -> Unit
        }
    }
}

/** Going deeper zooms gently in; coming back eases out. Reduced motion is a plain, quick fade. */
private fun AnimatedContentTransitionScope<Route>.screenTransition(reduced: Boolean): ContentTransform {
    if (reduced) return fadeIn(tween(160)) togetherWith fadeOut(tween(120))
    val deeper = targetState != Route.Home &&
        (initialState == Route.Home || targetState is Route.Collection || targetState == Route.NowPlaying)
    return (
        fadeIn(tween(340, delayMillis = 60, easing = Motion.Standard)) +
            scaleIn(spring(dampingRatio = 0.9f, stiffness = 260f), initialScale = if (deeper) 0.965f else 1.03f)
        ) togetherWith (
        fadeOut(tween(200, easing = Motion.Standard)) +
            scaleOut(tween(260, easing = Motion.Standard), targetScale = if (deeper) 1.02f else 0.97f)
        )
}
