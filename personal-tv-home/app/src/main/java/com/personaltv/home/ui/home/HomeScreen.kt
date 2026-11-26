package com.personaltv.home.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.personaltv.home.WeatherUi
import com.personaltv.home.data.TvApp
import com.personaltv.home.media.NowPlaying
import com.personaltv.home.ui.components.AppTile
import com.personaltv.home.ui.components.HeaderEnd
import com.personaltv.home.ui.components.TextOnPhoto
import com.personaltv.home.ui.components.TileSize
import com.personaltv.home.ui.components.WeatherView
import com.personaltv.home.ui.components.focusLift
import com.personaltv.home.ui.components.rememberFocusProgress
import com.personaltv.home.ui.components.rememberPressProgress
import com.personaltv.home.ui.components.transparentSurfaceColors
import com.personaltv.home.ui.glass.GlassPanel
import com.personaltv.home.ui.glass.glass
import com.personaltv.home.ui.icons.TvIcons
import com.personaltv.home.ui.theme.LocalAppearance
import com.personaltv.home.ui.theme.Motion
import com.personaltv.home.ui.theme.Palette
import com.personaltv.home.ui.theme.Shapes
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.roundToInt

private val DockPadding = 18.dp
private val DockGap = 16.dp
private val AllAppsSize = 84.dp
private val DockHeight = TileSize.height + DockPadding * 2
private val MinDockWidth = 420.dp
private val MaxDockWidth = 880.dp
private const val ALL_APPS_KEY = "__all_apps__"

fun dockWidthFor(count: Int): Dp =
    (TileSize.width * count + DockGap * count + AllAppsSize + DockPadding * 2).coerceIn(MinDockWidth, MaxDockWidth)

@Immutable
data class HomeState(
    val dock: List<TvApp>,
    val dockReady: Boolean,
    val weather: WeatherUi?,
    val nowPlaying: NowPlaying?,
    val use24Hour: Boolean,
    val movingKey: String?,
)

@Immutable
class HomeActions(
    val onOpenApp: (TvApp) -> Unit,
    val onAppOptions: (TvApp) -> Unit,
    val onAllApps: () -> Unit,
    val onMove: (Int) -> Unit,
    val onMoveDone: () -> Unit,
    val onOpenSettings: () -> Unit,
    val onOpenPlayer: () -> Unit,
    val onPlayPause: () -> Unit,
)

/** Dock state that outlives Home's composition, so coming back lands on the same tile. */
@Stable
class DockMemory {
    val listState = LazyListState()
    var lastFocusedKey: String? = null
}

/** Where the focused dock item is, for the name that glides beneath it. */
@Stable
private class DockFocusTracker {
    var key by mutableStateOf<String?>(null)
    var label by mutableStateOf("")
    var centerX by mutableFloatStateOf(0f)
    var active by mutableStateOf(false)

    /** Last known horizontal centre of every item, in root coordinates. */
    val centers = mutableMapOf<String, Float>()
}

@Composable
fun HomeScreen(
    state: HomeState,
    actions: HomeActions,
    memory: DockMemory,
    homePressed: Flow<Unit>,
    modifier: Modifier = Modifier,
) {
    val tracker = remember { DockFocusTracker() }
    val requesters = remember { mutableMapOf<String, FocusRequester>() }
    fun requesterFor(key: String) = requesters.getOrPut(key) { FocusRequester() }
    val dockGroup = remember { FocusRequester() }
    val dockWidth = dockWidthFor(state.dock.size)

    suspend fun focusDock(key: String) {
        val index = if (key == ALL_APPS_KEY) state.dock.size else state.dock.indexOfFirst { it.key == key }.coerceAtLeast(0)
        val visible = memory.listState.layoutInfo.visibleItemsInfo.any { it.index == index }
        if (!visible) memory.listState.scrollToItem((index - 1).coerceAtLeast(0))
        val target = if (index < state.dock.size) state.dock[index].key else ALL_APPS_KEY
        repeat(30) {
            if (requesterFor(target).requestFocus()) return
            delay(16)
        }
    }

    LaunchedEffect(state.dockReady) {
        if (state.dockReady) focusDock(memory.lastFocusedKey ?: state.dock.firstOrNull()?.key ?: ALL_APPS_KEY)
    }
    LaunchedEffect(homePressed) {
        homePressed.collectLatest {
            memory.listState.animateScrollToItem(0)
            focusDock(state.dock.firstOrNull()?.key ?: ALL_APPS_KEY)
        }
    }
    // While an app is being moved, keep it in view as it travels along the dock.
    LaunchedEffect(state.dock, state.movingKey) {
        val key = state.movingKey ?: return@LaunchedEffect
        val index = state.dock.indexOfFirst { it.key == key }
        if (index < 0) return@LaunchedEffect
        val info = memory.listState.layoutInfo
        val item = info.visibleItemsInfo.firstOrNull { it.index == index }
        if (item == null || item.offset < 24 || item.offset + item.size > info.viewportEndOffset - 24) {
            memory.listState.animateScrollToItem((index - 1).coerceAtLeast(0))
        }
    }

    Box(modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 48.dp, end = 48.dp, top = 34.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(Modifier.weight(1f)) {
                AnimatedVisibility(visible = state.weather != null, enter = fadeIn(tween(600)), exit = fadeOut(tween(300))) {
                    state.weather?.let { WeatherView(it) }
                }
            }
            HeaderEnd(
                use24Hour = state.use24Hour,
                onOpenSettings = actions.onOpenSettings,
                settingsModifier = Modifier.focusProperties { down = dockGroup },
            )
        }

        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AnimatedVisibility(
                visible = state.nowPlaying != null,
                enter = fadeIn(tween(400)) + expandVertically(),
                exit = fadeOut(tween(250)) + shrinkVertically(),
            ) {
                Box(Modifier.width(dockWidth).padding(bottom = 16.dp)) {
                    state.nowPlaying?.let { playing ->
                        MiniPlayer(
                            playing = playing,
                            onOpen = actions.onOpenPlayer,
                            onPlayPause = actions.onPlayPause,
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .focusProperties { down = dockGroup },
                        )
                    }
                }
            }
            Dock(
                apps = state.dock,
                width = dockWidth,
                movingKey = state.movingKey,
                memory = memory,
                groupRequester = dockGroup,
                requesterFor = ::requesterFor,
                tracker = tracker,
                actions = actions,
            )
            Spacer(Modifier.height(8.dp))
            DockCaption(tracker, moving = state.movingKey != null)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Dock(
    apps: List<TvApp>,
    width: Dp,
    movingKey: String?,
    memory: DockMemory,
    groupRequester: FocusRequester,
    requesterFor: (String) -> FocusRequester,
    tracker: DockFocusTracker,
    actions: HomeActions,
) {
    val density = LocalDensity.current
    // Keep a sliver of the neighbouring tile in view so it is always clear the dock scrolls.
    val spec = remember(density) { EdgeMarginSpec(with(density) { 60.dp.toPx() }) }
    val firstKey = apps.firstOrNull()?.key ?: ALL_APPS_KEY

    GlassPanel(modifier = Modifier.width(width).height(DockHeight), shape = Shapes.Dock) {
        CompositionLocalProvider(LocalBringIntoViewSpec provides spec) {
            LazyRow(
                state = memory.listState,
                contentPadding = PaddingValues(DockPadding),
                horizontalArrangement = Arrangement.spacedBy(DockGap),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(Shapes.Dock)
                    .focusRequester(groupRequester)
                    .focusRestorer(requesterFor(firstKey))
                    .onPreviewKeyEvent { event ->
                        if (movingKey == null) return@onPreviewKeyEvent false
                        val isMoveKey = event.key == Key.DirectionLeft || event.key == Key.DirectionRight ||
                            event.key == Key.DirectionUp || event.key == Key.DirectionDown
                        if (!isMoveKey) return@onPreviewKeyEvent false
                        if (event.type == KeyEventType.KeyDown) {
                            when (event.key) {
                                Key.DirectionLeft -> actions.onMove(-1)
                                Key.DirectionRight -> actions.onMove(1)
                                else -> Unit
                            }
                        }
                        true
                    },
            ) {
                itemsIndexed(apps, key = { _, app -> app.key }) { _, app ->
                    AppTile(
                        app = app,
                        onClick = { if (movingKey == app.key) actions.onMoveDone() else actions.onOpenApp(app) },
                        onLongClick = { if (movingKey == null) actions.onAppOptions(app) },
                        moving = movingKey == app.key,
                        onFocusChange = { focused -> if (focused) memory.lastFocusedKey = app.key },
                        modifier = Modifier
                            .animateItem()
                            .focusRequester(requesterFor(app.key))
                            .trackFocus(tracker, app.key, app.label),
                    )
                }
                item(key = ALL_APPS_KEY) {
                    AllAppsControl(
                        onClick = actions.onAllApps,
                        modifier = Modifier
                            .animateItem()
                            .focusRequester(requesterFor(ALL_APPS_KEY))
                            .trackFocus(tracker, ALL_APPS_KEY, "All Apps")
                            .onFocusChanged { if (it.hasFocus) memory.lastFocusedKey = ALL_APPS_KEY },
                    )
                }
                if (apps.isEmpty()) {
                    item(key = "hint") {
                        Text(
                            "Press and hold an app in All Apps to keep it here",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Palette.TextSecondary,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

/** Remembers where this item sits so the caption can follow focus to it. */
private fun Modifier.trackFocus(tracker: DockFocusTracker, key: String, label: String): Modifier = this
    .onGloballyPositioned { coords ->
        val center = coords.positionInRoot().x + coords.size.width / 2f
        tracker.centers[key] = center
        if (tracker.key == key && tracker.active) tracker.centerX = center
    }
    .onFocusChanged { state ->
        if (state.hasFocus) {
            tracker.key = key
            tracker.label = label
            tracker.centerX = tracker.centers[key] ?: tracker.centerX
            tracker.active = true
        } else if (tracker.key == key) {
            tracker.active = false
        }
    }

/**
 * The focused app's name, beneath the dock rather than inside it, gliding from tile to tile.
 * While an app is being moved it explains how instead.
 */
@Composable
private fun DockCaption(tracker: DockFocusTracker, moving: Boolean) {
    val show = LocalAppearance.current.showFocusedName
    val glide = Motion.glide()
    val x = remember { Animatable(tracker.centerX) }
    LaunchedEffect(Unit) {
        var wasActive = false
        snapshotFlow { tracker.centerX to tracker.active }.collectLatest { (target, active) ->
            if (active && !wasActive) x.snapTo(target) else if (active) x.animateTo(target, glide)
            wasActive = active
        }
    }
    val alpha by animateFloatAsState(if ((show && tracker.active) || moving) 1f else 0f, tween(220), label = "caption")
    val text = if (moving) "Move with left and right  ·  Select to place it" else tracker.label
    Box(Modifier.fillMaxWidth().height(28.dp)) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge.copy(shadow = TextOnPhoto),
            color = Palette.Text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints.copy(minWidth = 0))
                    layout(constraints.maxWidth, placeable.height) {
                        val centre = if (moving) constraints.maxWidth / 2f else x.value
                        val left = (centre - placeable.width / 2f).roundToInt()
                            .coerceIn(0, (constraints.maxWidth - placeable.width).coerceAtLeast(0))
                        placeable.place(left, 0)
                    }
                }
                .graphicsLayer { this.alpha = alpha },
        )
    }
}

@Composable
private fun AllAppsControl(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val focus by rememberFocusProgress(interaction)
    val press by rememberPressProgress(interaction)
    Surface(
        onClick = onClick,
        modifier = modifier
            .size(AllAppsSize)
            .focusLift({ focus }, { press }, Shapes.Tile, scale = 1.08f, edge = false)
            .glass(Shapes.Tile, lift = { 0.3f + 0.7f * focus }),
        shape = ClickableSurfaceDefaults.shape(shape = Shapes.Tile),
        colors = transparentSurfaceColors(),
        scale = ClickableSurfaceDefaults.scale(scale = 1f, focusedScale = 1f, pressedScale = 1f),
        interactionSource = interaction,
    ) {
        Icon(TvIcons.AllApps, contentDescription = "All apps", modifier = Modifier.size(24.dp).align(Alignment.Center), tint = Palette.Text)
    }
}

/** A glass pill above the dock while music plays. Select opens the player; hold to pause. */
@Composable
private fun MiniPlayer(playing: NowPlaying, onOpen: () -> Unit, onPlayPause: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val focus by rememberFocusProgress(interaction)
    val press by rememberPressProgress(interaction)
    Surface(
        onClick = onOpen,
        onLongClick = onPlayPause,
        modifier = modifier
            .height(60.dp)
            .widthIn(min = 240.dp, max = 400.dp)
            .focusLift({ focus }, { press }, Shapes.Pill, scale = 1.04f, edge = false)
            .glass(Shapes.Pill, lift = { focus }),
        shape = ClickableSurfaceDefaults.shape(shape = Shapes.Pill),
        colors = transparentSurfaceColors(),
        scale = ClickableSurfaceDefaults.scale(scale = 1f, focusedScale = 1f, pressedScale = 1f),
        interactionSource = interaction,
    ) {
        Row(
            Modifier.fillMaxHeight().padding(start = 10.dp, end = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(playing.accent),
            ) {
                playing.artwork?.let { Image(it, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f, fill = false)) {
                Text(playing.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    playing.artist.ifBlank { playing.appLabel },
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(16.dp))
            Icon(
                if (playing.isPlaying) TvIcons.Pause else TvIcons.Play,
                contentDescription = if (playing.isPlaying) "Playing" else "Paused",
                modifier = Modifier.size(18.dp),
                tint = Palette.Text.copy(alpha = 0.9f),
            )
        }
    }
}

/** Scrolls just enough to keep [margin] pixels clear on either side of the focused item. */
@OptIn(ExperimentalFoundationApi::class)
class EdgeMarginSpec(private val margin: Float) : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
        val leading = offset - margin
        val trailing = offset + size + margin - containerSize
        return when {
            size + 2 * margin >= containerSize -> offset - (containerSize - size) / 2f
            leading < 0f -> leading
            trailing > 0f -> trailing
            else -> 0f
        }
    }
}
