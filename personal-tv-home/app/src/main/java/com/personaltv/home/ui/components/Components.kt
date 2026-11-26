package com.personaltv.home.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.personaltv.home.WeatherUi
import com.personaltv.home.core.ClockFormat
import com.personaltv.home.core.WeatherKind
import com.personaltv.home.data.ArtworkKind
import com.personaltv.home.data.ArtworkSource
import com.personaltv.home.data.TitleItem
import com.personaltv.home.data.TvApp
import com.personaltv.home.ui.glass.GlassPanel
import com.personaltv.home.ui.glass.glass
import com.personaltv.home.ui.icons.TvIcons
import com.personaltv.home.ui.theme.Palette
import com.personaltv.home.ui.theme.Shapes
import kotlinx.coroutines.delay
import java.time.LocalTime
import kotlin.math.abs

val TileSize = DpSize(144.dp, 84.dp)
private const val TileAspect = 144f / 84f
val ScreenPadding = 48.dp

/** A soft shadow under text that sits directly on photography. */
val TextOnPhoto = Shadow(color = Color.Black.copy(alpha = 0.32f), offset = Offset(0f, 1.5f), blurRadius = 10f)

val LocalArtworkSource = staticCompositionLocalOf<ArtworkSource> { error("No ArtworkSource provided") }

/** The clock's time source, replaceable so screenshots are stable. */
val LocalNow = staticCompositionLocalOf<() -> LocalTime> { { LocalTime.now() } }

// ---- App artwork --------------------------------------------------------------------------------

/** An app's TV artwork filling its frame edge to edge, on the artwork's own edge colour. */
@Composable
fun AppArtworkView(app: TvApp, modifier: Modifier = Modifier) {
    val source = LocalArtworkSource.current
    val artwork by produceState(source.cached(app), app.key) { value = source.load(app) }
    Box(modifier.background(artwork?.background ?: Color.White.copy(alpha = 0.08f))) {
        artwork?.let { art ->
            val fitWhole = art.kind == ArtworkKind.Banner && abs(art.aspect - TileAspect) > 0.32f
            Image(
                bitmap = art.image,
                contentDescription = app.label,
                modifier = Modifier.fillMaxSize(),
                contentScale = if (fitWhole) ContentScale.Fit else ContentScale.Crop,
                filterQuality = FilterQuality.Medium,
            )
        }
    }
}

@Composable
fun AppTile(
    app: TvApp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    onFocusChange: ((Boolean) -> Unit)? = null,
    moving: Boolean = false,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
) {
    if (onFocusChange != null) {
        val focused by interactionSource.collectIsFocusedAsState()
        val callback by rememberUpdatedState(onFocusChange)
        LaunchedEffect(focused) { callback(focused) }
    }
    TvSurface(
        onClick = onClick,
        shape = Shapes.Tile,
        modifier = modifier.size(TileSize),
        onLongClick = onLongClick,
        focusScale = if (moving) 1.13f else 1.08f,
        interactionSource = interactionSource,
    ) {
        AppArtworkView(app, Modifier.fillMaxSize())
        if (moving) {
            Row(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.32f))
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(TvIcons.ChevronLeft, contentDescription = null, modifier = Modifier.size(22.dp), tint = Palette.Text)
                Spacer(Modifier.weight(1f))
                Icon(TvIcons.ChevronRight, contentDescription = null, modifier = Modifier.size(22.dp), tint = Palette.Text)
            }
        }
    }
}

/** A tile with its name beneath, for grids. Apps kept in the dock carry a small dot. */
@Composable
fun NamedAppTile(
    app: TvApp,
    inDock: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val focus by rememberFocusProgress(interaction)
    Column(modifier.width(TileSize.width), horizontalAlignment = Alignment.CenterHorizontally) {
        AppTile(app, onClick, onLongClick = onLongClick, interactionSource = interaction)
        Spacer(Modifier.height(12.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.graphicsLayer { translationY = 4.dp.toPx() * focus },
        ) {
            if (inDock) {
                Box(Modifier.size(5.dp).background(Palette.TextSecondary, CircleShape))
                Spacer(Modifier.width(6.dp))
            }
            Text(
                app.label,
                style = MaterialTheme.typography.labelMedium,
                color = lerp(Palette.TextSecondary, Palette.Text, focus),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun AppRow(
    title: String,
    apps: List<TvApp>,
    dockKeys: Set<String>,
    onOpen: (TvApp) -> Unit,
    onOptions: (TvApp) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        SectionHeader(title)
        LazyRow(
            contentPadding = PaddingValues(horizontal = ScreenPadding, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(26.dp),
        ) {
            items(apps, key = { it.key }) { app ->
                NamedAppTile(app, app.key in dockKeys, { onOpen(app) }, { onOptions(app) })
            }
        }
    }
}

// ---- Titles -------------------------------------------------------------------------------------

@Composable
fun TitleArtwork(item: TitleItem, modifier: Modifier = Modifier) {
    Box(
        modifier.background(
            Brush.linearGradient(listOf(Color(0xFF34455A), Color(0xFF1A2129)), start = Offset.Zero, end = Offset.Infinite),
        ),
    ) {
        if (item.imageUri != null) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current).data(item.imageUri).crossfade(true).build(),
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(
                item.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.BottomStart).padding(14.dp),
            )
        }
    }
}

@Composable
fun TitleCard(
    item: TitleItem,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val size = when {
        item.imageAspect < 0.9f -> DpSize(128.dp, 190.dp)
        item.imageAspect < 1.15f -> DpSize(150.dp, 150.dp)
        else -> DpSize(224.dp, 126.dp)
    }
    val interaction = remember { MutableInteractionSource() }
    val focus by rememberFocusProgress(interaction)
    Column(modifier.width(size.width)) {
        TvSurface(onClick, Shapes.Card, Modifier.size(size), onLongClick, focusScale = 1.06f, interactionSource = interaction) {
            TitleArtwork(item, Modifier.fillMaxSize())
            item.progress?.let { progress ->
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(Shapes.Pill)
                        .background(Color.White.copy(alpha = 0.28f)),
                ) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(progress).background(Palette.Text))
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Column(Modifier.graphicsLayer { translationY = 3.dp.toPx() * focus }) {
            Text(
                item.title,
                style = MaterialTheme.typography.titleSmall,
                color = lerp(Palette.TextSecondary, Palette.Text, focus),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            item.subtitle?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = Palette.TextTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
fun TitleRow(
    title: String?,
    items: List<TitleItem>,
    onOpen: (TitleItem) -> Unit,
    onOptions: (TitleItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        if (title != null) SectionHeader(title)
        LazyRow(
            contentPadding = PaddingValues(horizontal = ScreenPadding, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.Top,
        ) {
            items(items, key = { it.id }) { item -> TitleCard(item, { onOpen(item) }, { onOptions(item) }) }
        }
    }
}

// ---- Glass controls -------------------------------------------------------------------------------

@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 46.dp,
    iconSize: Dp = 22.dp,
    emphasized: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    val focus by rememberFocusProgress(interaction)
    val press by rememberPressProgress(interaction)
    Surface(
        onClick = onClick,
        modifier = modifier
            .size(size)
            .focusLift({ focus }, { press }, CircleShape, scale = 1.1f, edge = false)
            .glass(CircleShape, lift = { if (emphasized) 0.45f + 0.55f * focus else focus }),
        shape = ClickableSurfaceDefaults.shape(shape = CircleShape),
        colors = transparentSurfaceColors(),
        scale = ClickableSurfaceDefaults.scale(scale = 1f, focusedScale = 1f, pressedScale = 1f),
        interactionSource = interaction,
    ) {
        Icon(icon, contentDescription, Modifier.size(iconSize).align(Alignment.Center), tint = Palette.Text)
    }
}

@Composable
fun GlassButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val focus by rememberFocusProgress(interaction)
    val press by rememberPressProgress(interaction)
    Surface(
        onClick = onClick,
        modifier = modifier
            .height(46.dp)
            .focusLift({ focus }, { press }, Shapes.Pill, scale = 1.05f, edge = false)
            .glass(Shapes.Pill, lift = { 0.25f + 0.75f * focus }),
        shape = ClickableSurfaceDefaults.shape(shape = Shapes.Pill),
        colors = transparentSurfaceColors(),
        scale = ClickableSurfaceDefaults.scale(scale = 1f, focusedScale = 1f, pressedScale = 1f),
        interactionSource = interaction,
    ) {
        Row(
            Modifier.fillMaxHeight().padding(horizontal = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = Palette.Text)
                Spacer(Modifier.width(10.dp))
            }
            Text(text, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/**
 * A list row for glass panels and sheets. Focus fills it with brighter glass and a fine edge,
 * the same language as everything else, just quieter.
 */
@Composable
fun GlassRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    subtitle: String? = null,
    destructive: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    trailing: (@Composable RowScope.(focus: Float) -> Unit)? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val focus by rememberFocusProgress(interaction)
    val press by rememberPressProgress(interaction)
    val tint = if (destructive) Palette.Danger else Palette.Text
    Surface(
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .focusLift({ focus }, { press }, Shapes.Row, scale = 1.02f, edge = false, shadow = false)
            .drawBehind {
                val f = focus
                if (f > 0.01f) {
                    val outline = Shapes.Row.createOutline(size, layoutDirection, this)
                    drawOutline(outline, Color.White.copy(alpha = 0.15f * f))
                    drawOutline(outline, Color.White.copy(alpha = 0.6f * f), style = Stroke(1.dp.toPx()))
                }
            },
        shape = ClickableSurfaceDefaults.shape(shape = Shapes.Row),
        colors = transparentSurfaceColors(),
        scale = ClickableSurfaceDefaults.scale(scale = 1f, focusedScale = 1f, pressedScale = 1f),
        interactionSource = interaction,
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp), tint = tint.copy(alpha = 0.78f + 0.22f * focus))
                Spacer(Modifier.width(16.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge, color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (subtitle != null) {
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            if (trailing != null) {
                Spacer(Modifier.width(12.dp))
                trailing(focus)
            }
        }
    }
}

/**
 * A row whose value changes in place: Left and Right step through [options], Select moves on to
 * the next one. The value slides in the direction of travel.
 */
@Composable
fun <T> ChoiceRow(
    title: String,
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
) {
    val index = options.indexOf(selected).coerceAtLeast(0)
    GlassRow(
        title = title,
        subtitle = subtitle,
        onClick = { onSelect(options[(index + 1) % options.size]) },
        modifier = modifier.onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            when (event.key) {
                Key.DirectionLeft -> {
                    if (index > 0) onSelect(options[index - 1])
                    true
                }
                Key.DirectionRight -> {
                    if (index < options.lastIndex) onSelect(options[index + 1])
                    true
                }
                else -> false
            }
        },
        trailing = { focus ->
            Icon(
                TvIcons.ChevronLeft,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = Palette.Text.copy(alpha = focus * if (index > 0) 0.9f else 0.25f),
            )
            AnimatedContent(
                targetState = index,
                transitionSpec = {
                    val dir = if (targetState > initialState) 1 else -1
                    (slideInHorizontally(tween(220)) { dir * it / 3 } + fadeIn(tween(220))) togetherWith
                        (slideOutHorizontally(tween(180)) { -dir * it / 3 } + fadeOut(tween(160)))
                },
                label = "choice",
            ) { i ->
                Text(
                    label(options[i]),
                    style = MaterialTheme.typography.titleSmall,
                    color = Palette.Text,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(min = 104.dp),
                )
            }
            Icon(
                TvIcons.ChevronRight,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = Palette.Text.copy(alpha = focus * if (index < options.lastIndex) 0.9f else 0.25f),
            )
        },
    )
}

@Composable
fun transparentSurfaceColors() = ClickableSurfaceDefaults.colors(
    containerColor = Color.Transparent,
    contentColor = Palette.Text,
    focusedContainerColor = Color.Transparent,
    focusedContentColor = Palette.Text,
    pressedContainerColor = Color.Transparent,
    pressedContentColor = Palette.Text,
)

// ---- Quiet text ---------------------------------------------------------------------------------

@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier) {
    Text(
        title,
        style = MaterialTheme.typography.titleMedium.copy(shadow = TextOnPhoto),
        color = Palette.Text.copy(alpha = 0.9f),
        modifier = modifier.padding(start = ScreenPadding, bottom = 10.dp),
    )
}

/** What an empty section says: what belongs here and how to put it there. Never a dead end. */
@Composable
fun QuietNote(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    GlassPanel(shape = Shapes.Panel, modifier = modifier.widthIn(max = 600.dp), shadow = false) {
        Row(Modifier.padding(horizontal = 26.dp, vertical = 24.dp), verticalAlignment = Alignment.Top) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(26.dp), tint = Palette.TextSecondary)
            Spacer(Modifier.width(18.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text(message, style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
                if (action != null) {
                    Spacer(Modifier.height(18.dp))
                    action()
                }
            }
        }
    }
}

// ---- Header pieces ------------------------------------------------------------------------------

@Composable
fun ClockText(use24Hour: Boolean, modifier: Modifier = Modifier) {
    val now = LocalNow.current
    val time by produceState(now(), now) {
        while (true) {
            value = now()
            delay(ClockFormat.millisToNextMinute(System.currentTimeMillis()) + 40)
        }
    }
    Text(
        ClockFormat.format(time.hour, time.minute, use24Hour),
        style = MaterialTheme.typography.displaySmall.copy(shadow = TextOnPhoto),
        modifier = modifier,
    )
}

/** The top-right corner of every screen: a quiet clock and the one way into Settings. */
@Composable
fun HeaderEnd(use24Hour: Boolean, onOpenSettings: () -> Unit, modifier: Modifier = Modifier, settingsModifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        ClockText(use24Hour)
        Spacer(Modifier.width(20.dp))
        GlassIconButton(TvIcons.Settings, "Settings", onOpenSettings, settingsModifier, size = 46.dp, iconSize = 22.dp)
    }
}

fun weatherIcon(kind: WeatherKind, isDay: Boolean): ImageVector = when (kind) {
    WeatherKind.Clear -> if (isDay) TvIcons.Sun else TvIcons.Moon
    WeatherKind.PartlyCloudy -> if (isDay) TvIcons.PartlyCloudy else TvIcons.PartlyCloudyNight
    WeatherKind.Cloudy -> TvIcons.Cloud
    WeatherKind.Fog -> TvIcons.Fog
    WeatherKind.Drizzle, WeatherKind.Rain -> TvIcons.Rain
    WeatherKind.Snow -> TvIcons.Snow
    WeatherKind.Thunder -> TvIcons.Thunder
}

/** Weather without a frame: an icon, the temperature, and two quiet lines. */
@Composable
fun WeatherView(weather: WeatherUi, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(weatherIcon(weather.kind, weather.isDay), contentDescription = null, modifier = Modifier.size(30.dp), tint = Palette.Text)
        Spacer(Modifier.width(12.dp))
        Text(weather.temperature, style = MaterialTheme.typography.displaySmall.copy(shadow = TextOnPhoto))
        Spacer(Modifier.width(14.dp))
        Column {
            Text(weather.condition, style = MaterialTheme.typography.bodyMedium.copy(shadow = TextOnPhoto), color = Palette.Text.copy(alpha = 0.88f))
            Text(weather.detail, style = MaterialTheme.typography.bodySmall.copy(shadow = TextOnPhoto), color = Palette.TextSecondary)
        }
    }
}

@Composable
fun SmallArtwork(modifier: Modifier = Modifier, shape: RoundedCornerShape = RoundedCornerShape(10.dp), content: @Composable () -> Unit) {
    Box(modifier.clip(shape)) { content() }
}
