package com.personaltv.home.ui.overlays

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.ExperimentalLayoutApi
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.personaltv.home.Toast
import com.personaltv.home.data.Place
import com.personaltv.home.data.TitleCollection
import com.personaltv.home.data.TitleItem
import com.personaltv.home.data.TvApp
import com.personaltv.home.ui.Route
import com.personaltv.home.ui.components.AppArtworkView
import com.personaltv.home.ui.components.GlassButton
import com.personaltv.home.ui.components.GlassRow
import com.personaltv.home.ui.components.RequestFocusOnEnter
import com.personaltv.home.ui.components.TitleArtwork
import com.personaltv.home.ui.glass.GlassPanel
import com.personaltv.home.ui.icons.TvIcons
import com.personaltv.home.ui.screens.SearchField
import com.personaltv.home.ui.theme.LocalAppearance
import com.personaltv.home.ui.theme.Motion
import com.personaltv.home.ui.theme.Palette
import com.personaltv.home.ui.theme.Shapes
import kotlinx.coroutines.delay

/** Keeps D-pad focus inside an overlay until it closes. */
private fun Modifier.trapFocus(): Modifier = this
    .focusProperties { onExit = { cancelFocusChange() } }
    .focusGroup()

// ---- Settings panel -------------------------------------------------------------------------------

private data class Destination(val route: Route, val title: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)

private val destinations = listOf(
    Destination(Route.Home, "Home", TvIcons.Home),
    Destination(Route.Discover, "Discover", TvIcons.Discover),
    Destination(Route.MySpace, "My Space", TvIcons.MySpace),
    Destination(Route.Apps, "Apps", TvIcons.Apps),
    Destination(Route.Search, "Search", TvIcons.Search),
    Destination(Route.Wallpapers, "Wallpapers", TvIcons.Wallpaper),
    Destination(Route.Appearance, "Appearance", TvIcons.Appearance),
)

/**
 * A rounded glass panel that slides in from the right. The TV's own settings come first; below
 * them, every place in the launcher. This is the launcher's navigation, so the header stays calm.
 */
@Composable
fun SettingsPanel(
    visible: Boolean,
    current: Route,
    systemLabel: String,
    onSystemSettings: () -> Unit,
    onNavigate: (Route) -> Unit,
) {
    val reduced = LocalAppearance.current.reduceMotion
    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(visible, enter = fadeIn(Motion.fade(reduced)), exit = fadeOut(Motion.fade(reduced, 200))) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.28f)))
        }
        AnimatedVisibility(
            visible = visible,
            modifier = Modifier.align(Alignment.CenterEnd),
            enter = slideInHorizontally(Motion.panel()) { it / 3 } + fadeIn(Motion.fade(reduced, 220)),
            exit = slideOutHorizontally(Motion.panel()) { it / 3 } + fadeOut(Motion.fade(reduced, 160)),
        ) {
            val first = remember { FocusRequester() }
            GlassPanel(
                shape = Shapes.Panel,
                modifier = Modifier
                    .padding(18.dp)
                    .width(356.dp)
                    .fillMaxHeight()
                    .trapFocus(),
            ) {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    item {
                        Text("Settings", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 16.dp, bottom = 14.dp))
                    }
                    item {
                        GlassRow(
                            title = systemLabel,
                            subtitle = "Network, display & sound, remotes, apps",
                            icon = TvIcons.Tv,
                            onClick = onSystemSettings,
                            modifier = Modifier.focusRequester(first),
                            trailing = { Icon(TvIcons.Open, null, Modifier.size(16.dp), tint = Palette.TextTertiary) },
                        )
                    }
                    item {
                        Box(
                            Modifier
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(Palette.Hairline),
                        )
                    }
                    destinations.forEach { d ->
                        item(key = d.title) {
                            val here: (@Composable RowScope.(Float) -> Unit)? = if (d.route == current) {
                                { _ -> Box(Modifier.size(7.dp).background(Palette.Text.copy(alpha = 0.85f), CircleShape)) }
                            } else {
                                null
                            }
                            GlassRow(title = d.title, icon = d.icon, onClick = { onNavigate(d.route) }, trailing = here)
                        }
                    }
                }
            }
            RequestFocusOnEnter(first)
        }
    }
}

// ---- Sheets ---------------------------------------------------------------------------------------

/** A centred glass sheet with a short header and a column of actions. */
@Composable
fun GlassSheet(
    title: String,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    width: androidx.compose.ui.unit.Dp = 452.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.34f)), contentAlignment = Alignment.Center) {
        GlassPanel(shape = Shapes.Panel, modifier = Modifier.width(width).trapFocus()) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 20.dp)) {
                Row(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (leading != null) {
                        leading()
                        Spacer(Modifier.width(16.dp))
                    }
                    Column {
                        Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (subtitle != null) {
                            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary, maxLines = 2)
                        }
                    }
                }
                content()
            }
        }
    }
}

@Composable
fun SheetTransition(visible: Boolean, content: @Composable () -> Unit) {
    val reduced = LocalAppearance.current.reduceMotion
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(Motion.fade(reduced, 200)) + scaleIn(Motion.fade(reduced, 260), initialScale = if (reduced) 1f else 0.96f),
        exit = fadeOut(Motion.fade(reduced, 150)) + scaleOut(Motion.fade(reduced, 150), targetScale = if (reduced) 1f else 0.98f),
    ) { content() }
}

@Composable
fun AppOptionsSheet(
    app: TvApp,
    inDock: Boolean,
    onOpen: () -> Unit,
    onToggleDock: () -> Unit,
    onMove: () -> Unit,
    onInfo: () -> Unit,
    onUninstall: () -> Unit,
) {
    val first = remember { FocusRequester() }
    GlassSheet(
        title = app.label,
        subtitle = if (inDock) "In your dock" else null,
        leading = { AppArtworkView(app, Modifier.width(88.dp).height(52.dp).clip(Shapes.Tile)) },
    ) {
        GlassRow("Open", onOpen, Modifier.focusRequester(first), icon = TvIcons.Open)
        GlassRow(if (inDock) "Remove from the dock" else "Add to the dock", onToggleDock, icon = if (inDock) TvIcons.Close else TvIcons.Plus)
        if (inDock) GlassRow("Move in the dock", onMove, icon = TvIcons.Move)
        GlassRow("App info", onInfo, icon = TvIcons.Info)
        GlassRow("Uninstall", onUninstall, icon = TvIcons.Trash, destructive = true)
    }
    RequestFocusOnEnter(first)
}

@Composable
fun TitleOptionsSheet(
    title: TitleItem,
    saved: Boolean,
    inCollection: Boolean,
    onOpen: () -> Unit,
    onToggleSaved: () -> Unit,
    onAddToCollection: () -> Unit,
    onRemoveFromCollection: () -> Unit,
) {
    val first = remember { FocusRequester() }
    GlassSheet(
        title = title.title,
        subtitle = title.subtitle,
        leading = { TitleArtwork(title, Modifier.width(88.dp).height(52.dp).clip(Shapes.Tile)) },
    ) {
        GlassRow("Open", onOpen, Modifier.focusRequester(first), icon = TvIcons.Open)
        GlassRow(if (saved) "Remove from My Space" else "Save to My Space", onToggleSaved, icon = if (saved) TvIcons.Close else TvIcons.MySpace)
        GlassRow("Add to a collection", onAddToCollection, icon = TvIcons.Collection)
        if (inCollection) GlassRow("Remove from this collection", onRemoveFromCollection, icon = TvIcons.Close)
    }
    RequestFocusOnEnter(first)
}

@Composable
fun AddToCollectionSheet(
    title: TitleItem,
    collections: List<TitleCollection>,
    onChoose: (TitleCollection) -> Unit,
    onNew: () -> Unit,
) {
    val first = remember { FocusRequester() }
    GlassSheet(title = "Add to a collection", subtitle = title.title) {
        LazyColumn(Modifier.heightIn(max = 300.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            item {
                GlassRow("New collection", onNew, Modifier.focusRequester(first), icon = TvIcons.Plus)
            }
            collections.forEach { c ->
                item(key = c.id) {
                    GlassRow(
                        c.name,
                        { onChoose(c) },
                        icon = TvIcons.Collection,
                        subtitle = if (title.id in c.titleIds) "Already here" else null,
                    )
                }
            }
        }
    }
    RequestFocusOnEnter(first)
}

private val collectionSuggestions = listOf("Watch later", "Weekend", "Family night", "Favourites", "Music")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NewCollectionSheet(onCreate: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    val field = remember { FocusRequester() }
    GlassSheet(title = "New collection", subtitle = "Name it, or pick a suggestion", width = 520.dp) {
        Box(Modifier.padding(horizontal = 8.dp)) {
            SearchField(
                value = name,
                onValueChange = { name = it.take(40) },
                onSearch = { if (name.isNotBlank()) onCreate(name) },
                placeholder = "Collection name",
                modifier = Modifier.fillMaxWidth().focusRequester(field),
            )
        }
        Spacer(Modifier.height(16.dp))
        FlowRow(
            Modifier.padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            collectionSuggestions.forEach { suggestion -> GlassButton(suggestion, { onCreate(suggestion) }) }
        }
        Spacer(Modifier.height(16.dp))
        Box(Modifier.padding(horizontal = 8.dp)) {
            GlassButton("Create", { if (name.isNotBlank()) onCreate(name) }, icon = TvIcons.Check)
        }
    }
    RequestFocusOnEnter(field)
}

@Composable
fun CollectionOptionsSheet(collection: TitleCollection, onOpen: () -> Unit, onDelete: () -> Unit) {
    val first = remember { FocusRequester() }
    GlassSheet(title = collection.name, subtitle = if (collection.titleIds.size == 1) "1 title" else "${collection.titleIds.size} titles") {
        GlassRow("Open", onOpen, Modifier.focusRequester(first), icon = TvIcons.Open)
        GlassRow("Delete collection", onDelete, icon = TvIcons.Trash, destructive = true, subtitle = "The titles stay saved in My Space")
    }
    RequestFocusOnEnter(first)
}

@Composable
fun LocationSheet(
    results: List<Place>,
    onQuery: (String) -> Unit,
    onChoose: (Place) -> Unit,
    onUseTimeZone: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val field = remember { FocusRequester() }
    GlassSheet(title = "Weather location", subtitle = "Search for your town or city", width = 520.dp) {
        Box(Modifier.padding(horizontal = 8.dp)) {
            SearchField(
                value = query,
                onValueChange = {
                    query = it
                    onQuery(it)
                },
                onSearch = { onQuery(query) },
                placeholder = "City",
                modifier = Modifier.fillMaxWidth().focusRequester(field),
            )
        }
        Spacer(Modifier.height(12.dp))
        LazyColumn(Modifier.heightIn(max = 260.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            results.forEach { place ->
                item(key = "${place.latitude},${place.longitude}") {
                    GlassRow(place.name, { onChoose(place) }, subtitle = place.detail.ifBlank { null })
                }
            }
            item(key = "tz") {
                GlassRow("Use the TV's time zone", onUseTimeZone, icon = TvIcons.Discover, subtitle = "A close guess, no location access needed")
            }
        }
    }
    RequestFocusOnEnter(field)
}

@Composable
fun MediaAccessSheet(packageName: String, onDone: () -> Unit) {
    val first = remember { FocusRequester() }
    GlassSheet(title = "Allow now playing", subtitle = "This TV hides the setting, so it takes one command", width = 600.dp) {
        Column(Modifier.padding(horizontal = 12.dp)) {
            Text(
                "From a computer on the same network, with ADB debugging switched on in Developer options, run:",
                style = MaterialTheme.typography.bodyMedium,
                color = Palette.TextSecondary,
            )
            Spacer(Modifier.height(12.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(Shapes.Row)
                    .background(Color.Black.copy(alpha = 0.32f))
                    .padding(14.dp),
            ) {
                Text(
                    "adb shell cmd notification allow_listener $packageName/$packageName.media.MediaListenerService",
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.Text,
                )
            }
            Spacer(Modifier.height(18.dp))
            GlassButton("Done", onDone, Modifier.focusRequester(first))
        }
    }
    RequestFocusOnEnter(first)
}

// ---- Toast ----------------------------------------------------------------------------------------

/** A quiet confirmation near the top of the screen, gone after a couple of seconds. */
@Composable
fun ToastHost(toast: Toast?, onDone: (Long) -> Unit) {
    val reduced = LocalAppearance.current.reduceMotion
    // Keeps the last message while the toast animates away.
    val held = remember { arrayOf("") }
    val text = toast?.text?.also { held[0] = it } ?: held[0]
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        AnimatedVisibility(
            visible = toast != null,
            modifier = Modifier.padding(top = 36.dp),
            enter = fadeIn(Motion.fade(reduced, 220)) + slideInVertically(tween(if (reduced) 0 else 320)) { -it / 2 },
            exit = fadeOut(Motion.fade(reduced, 200)) + slideOutVertically(tween(if (reduced) 0 else 260)) { -it / 2 },
        ) {
            GlassPanel(shape = Shapes.Pill) {
                Text(text, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 24.dp, vertical = 13.dp))
            }
        }
    }
    if (toast != null) {
        LaunchedEffect(toast.id) {
            delay(2_400)
            onDone(toast.id)
        }
    }
}
