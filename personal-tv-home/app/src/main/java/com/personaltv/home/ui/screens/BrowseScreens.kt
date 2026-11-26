package com.personaltv.home.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.personaltv.home.core.SearchMatcher
import com.personaltv.home.data.Library
import com.personaltv.home.data.ProgramsState
import com.personaltv.home.data.TitleCollection
import com.personaltv.home.data.TitleItem
import com.personaltv.home.data.TvApp
import com.personaltv.home.ui.Route
import com.personaltv.home.ui.components.AppRow
import com.personaltv.home.ui.components.GlassButton
import com.personaltv.home.ui.components.GlassIconButton
import com.personaltv.home.ui.components.GlassRow
import com.personaltv.home.ui.components.NamedAppTile
import com.personaltv.home.ui.components.QuietNote
import com.personaltv.home.ui.components.RequestFocusOnEnter
import com.personaltv.home.ui.components.ScreenPadding
import com.personaltv.home.ui.components.ScreenScaffold
import com.personaltv.home.ui.components.SectionHeader
import com.personaltv.home.ui.components.TitleArtwork
import com.personaltv.home.ui.components.TitleCard
import com.personaltv.home.ui.components.TitleRow
import com.personaltv.home.ui.components.TvSurface
import com.personaltv.home.ui.components.focusLift
import com.personaltv.home.ui.components.rememberFocusProgress
import com.personaltv.home.ui.glass.glass
import com.personaltv.home.ui.icons.TvIcons
import com.personaltv.home.ui.theme.Palette
import com.personaltv.home.ui.theme.Shapes

/** Shared by the screens below: how they reach Settings and read the clock. */
class ScreenChrome(val use24Hour: Boolean, val onOpenSettings: () -> Unit)

// ---- Apps -----------------------------------------------------------------------------------------

@Composable
fun AppsScreen(
    apps: List<TvApp>,
    dockKeys: Set<String>,
    chrome: ScreenChrome,
    onOpen: (TvApp) -> Unit,
    onOptions: (TvApp) -> Unit,
) {
    val first = remember { FocusRequester() }
    ScreenScaffold(
        title = "Apps",
        subtitle = if (apps.isEmpty()) null else "${apps.size} apps  ·  Press and hold an app for options",
        use24Hour = chrome.use24Hour,
        onOpenSettings = chrome.onOpenSettings,
    ) {
        if (apps.isEmpty()) {
            QuietNote(
                TvIcons.Apps,
                "Looking for your apps",
                "Installed apps appear here as soon as the TV lists them.",
                Modifier.padding(start = ScreenPadding),
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(5),
                horizontalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(30.dp),
                contentPadding = PaddingValues(start = ScreenPadding, end = ScreenPadding, top = 10.dp, bottom = 64.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .focusRestorer(first),
            ) {
                itemsIndexed(apps, key = { _, app -> app.key }) { index, app ->
                    Box(contentAlignment = Alignment.TopCenter) {
                        NamedAppTile(
                            app = app,
                            inDock = app.key in dockKeys,
                            onClick = { onOpen(app) },
                            onLongClick = { onOptions(app) },
                            modifier = if (index == 0) Modifier.focusRequester(first) else Modifier,
                        )
                    }
                }
            }
        }
    }
    RequestFocusOnEnter(first, apps.isNotEmpty())
}

// ---- Discover -------------------------------------------------------------------------------------

@Composable
fun DiscoverScreen(
    programs: ProgramsState,
    listingsDenied: Boolean,
    recentApps: List<TvApp>,
    moreApps: List<TvApp>,
    dockKeys: Set<String>,
    chrome: ScreenChrome,
    onAllowListings: () -> Unit,
    onOpenTitle: (TitleItem) -> Unit,
    onTitleOptions: (TitleItem) -> Unit,
    onOpenApp: (TvApp) -> Unit,
    onAppOptions: (TvApp) -> Unit,
) {
    val list = remember { FocusRequester() }
    ScreenScaffold("Discover", "From your apps, picked up where you left off", chrome.use24Hour, chrome.onOpenSettings) {
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(34.dp),
            contentPadding = PaddingValues(top = 6.dp, bottom = 64.dp),
            modifier = Modifier
                .fillMaxSize()
                .focusRequester(list)
                .focusGroup(),
        ) {
            val hasTitles = programs.continueWatching.isNotEmpty() || programs.rows.isNotEmpty()
            val allow: (@Composable () -> Unit)? = if (listingsDenied) null else {
                { GlassButton("Allow", onAllowListings) }
            }
            if (programs.loaded && !programs.permissionGranted) {
                item(key = "listings") {
                    QuietNote(
                        icon = TvIcons.Discover,
                        title = if (listingsDenied) "Listings stay with the TV's own home screen" else "See what's next from your apps",
                        message = if (listingsDenied) {
                            "This TV doesn't share app listings with other home screens. Your recent apps and saved titles still appear here."
                        } else {
                            "Allow access to TV listings and Discover will show the shows and films your apps share with the TV."
                        },
                        modifier = Modifier.padding(start = ScreenPadding),
                        action = allow,
                    )
                }
            }
            if (programs.continueWatching.isNotEmpty()) {
                item(key = "continue") { TitleRow("Continue watching", programs.continueWatching, onOpenTitle, onTitleOptions) }
            }
            programs.rows.forEach { row ->
                item(key = row.id) { TitleRow(row.title, row.titles, onOpenTitle, onTitleOptions) }
            }
            if (recentApps.isNotEmpty()) {
                item(key = "recent") { AppRow("Recently opened", recentApps, dockKeys, onOpenApp, onAppOptions) }
            }
            if (moreApps.isNotEmpty()) {
                item(key = "more") { AppRow("More of your apps", moreApps, dockKeys, onOpenApp, onAppOptions) }
            }
            if (programs.loaded && programs.permissionGranted && !hasTitles) {
                item(key = "empty") {
                    QuietNote(
                        TvIcons.Discover,
                        "Nothing new from your apps yet",
                        "When your apps share shows and films with the TV, they gather here.",
                        Modifier.padding(start = ScreenPadding),
                    )
                }
            }
        }
    }
    RequestFocusOnEnter(list, programs.loaded)
}

// ---- My Space -------------------------------------------------------------------------------------

@Composable
fun MySpaceScreen(
    library: Library,
    chrome: ScreenChrome,
    onOpenTitle: (TitleItem) -> Unit,
    onTitleOptions: (TitleItem) -> Unit,
    onOpenCollection: (TitleCollection) -> Unit,
    onCollectionOptions: (TitleCollection) -> Unit,
    onNewCollection: () -> Unit,
    onGoDiscover: () -> Unit,
) {
    val list = remember { FocusRequester() }
    ScreenScaffold("My Space", "Saved titles and your collections", chrome.use24Hour, chrome.onOpenSettings) {
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(34.dp),
            contentPadding = PaddingValues(top = 6.dp, bottom = 64.dp),
            modifier = Modifier
                .fillMaxSize()
                .focusRequester(list)
                .focusGroup(),
        ) {
            item(key = "saved") {
                if (library.saved.isEmpty()) {
                    Column {
                        SectionHeader("Saved")
                        QuietNote(
                            icon = TvIcons.MySpace,
                            title = "Nothing saved yet",
                            message = "Press and hold a title in Discover and choose Save. Albums can be saved from the music player.",
                            modifier = Modifier.padding(start = ScreenPadding),
                            action = { GlassButton("Open Discover", onGoDiscover, icon = TvIcons.Discover) },
                        )
                    }
                } else {
                    TitleRow("Saved", library.saved, onOpenTitle, onTitleOptions)
                }
            }
            item(key = "collections") {
                Column {
                    SectionHeader("Collections")
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = ScreenPadding, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                    ) {
                        items(library.collections, key = { it.id }) { collection ->
                            CollectionCard(
                                collection = collection,
                                titles = library.titles(collection),
                                onClick = { onOpenCollection(collection) },
                                onLongClick = { onCollectionOptions(collection) },
                            )
                        }
                        item(key = "new") { NewCollectionCard(onNewCollection) }
                    }
                }
            }
        }
    }
    RequestFocusOnEnter(list, library.loaded)
}

@Composable
private fun CollectionCard(collection: TitleCollection, titles: List<TitleItem>, onClick: () -> Unit, onLongClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focus by rememberFocusProgress(interaction)
    Column(Modifier.width(224.dp)) {
        TvSurface(onClick, Shapes.Card, Modifier.size(224.dp, 126.dp), onLongClick, focusScale = 1.06f, interactionSource = interaction) {
            Box(Modifier.fillMaxSize().glass(Shapes.Card)) {
                if (titles.isEmpty()) {
                    Icon(TvIcons.Collection, contentDescription = null, modifier = Modifier.size(30.dp).align(Alignment.Center), tint = Palette.TextSecondary)
                } else {
                    // Up to three covers, fanned like a stack of cards.
                    titles.take(3).reversed().forEachIndexed { i, item ->
                        val depth = titles.take(3).size - 1 - i
                        Box(
                            Modifier
                                .align(Alignment.Center)
                                .padding(start = (depth * 26).dp, top = (depth * 4).dp)
                                .size(120.dp, 72.dp)
                                .clip(Shapes.Tile),
                        ) { TitleArtwork(item, Modifier.fillMaxSize()) }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(collection.name, style = MaterialTheme.typography.titleSmall, color = lerp(Palette.TextSecondary, Palette.Text, focus), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            if (titles.size == 1) "1 title" else "${titles.size} titles",
            style = MaterialTheme.typography.bodySmall,
            color = Palette.TextTertiary,
        )
    }
}

@Composable
private fun NewCollectionCard(onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focus by rememberFocusProgress(interaction)
    Column(Modifier.width(224.dp)) {
        TvSurface(onClick, Shapes.Card, Modifier.size(224.dp, 126.dp), focusScale = 1.06f, interactionSource = interaction) {
            Box(Modifier.fillMaxSize().glass(Shapes.Card, lift = { 0.2f + 0.8f * focus })) {
                Icon(TvIcons.Plus, contentDescription = null, modifier = Modifier.size(28.dp).align(Alignment.Center), tint = Palette.Text)
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("New collection", style = MaterialTheme.typography.titleSmall, color = lerp(Palette.TextSecondary, Palette.Text, focus))
        Text("Group titles your way", style = MaterialTheme.typography.bodySmall, color = Palette.TextTertiary)
    }
}

@Composable
fun CollectionScreen(
    collection: TitleCollection?,
    titles: List<TitleItem>,
    chrome: ScreenChrome,
    onOpenTitle: (TitleItem) -> Unit,
    onTitleOptions: (TitleItem) -> Unit,
) {
    val first = remember { FocusRequester() }
    ScreenScaffold(
        title = collection?.name ?: "Collection",
        subtitle = if (titles.size == 1) "1 title" else "${titles.size} titles",
        use24Hour = chrome.use24Hour,
        onOpenSettings = chrome.onOpenSettings,
    ) {
        if (titles.isEmpty()) {
            QuietNote(
                TvIcons.Collection,
                "This collection is empty",
                "In My Space or Discover, press and hold a title and choose Add to collection.",
                Modifier.padding(start = ScreenPadding),
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalArrangement = Arrangement.spacedBy(28.dp),
                contentPadding = PaddingValues(start = ScreenPadding, end = ScreenPadding, top = 8.dp, bottom = 64.dp),
                modifier = Modifier.fillMaxSize().focusRestorer(first),
            ) {
                itemsIndexed(titles, key = { _, t -> t.id }) { index, item ->
                    TitleCard(
                        item,
                        onClick = { onOpenTitle(item) },
                        onLongClick = { onTitleOptions(item) },
                        modifier = if (index == 0) Modifier.focusRequester(first) else Modifier,
                    )
                }
            }
        }
    }
    RequestFocusOnEnter(first, titles.isNotEmpty())
}

// ---- Search ---------------------------------------------------------------------------------------

/** Launcher destinations that search can jump to, with the words people might use for them. */
private val destinations = listOf(
    Triple(Route.Discover, "Discover", "discover shows films movies continue watching"),
    Triple(Route.MySpace, "My Space", "my space saved collections watchlist"),
    Triple(Route.Apps, "Apps", "apps all applications"),
    Triple(Route.Wallpapers, "Wallpapers", "wallpaper background photo scene picture"),
    Triple(Route.Appearance, "Appearance", "appearance glass clock weather motion temperature look"),
)

@Composable
fun SearchScreen(
    apps: List<TvApp>,
    dockKeys: Set<String>,
    library: Library,
    canVoiceSearch: Boolean,
    canSearchEverywhere: Boolean,
    chrome: ScreenChrome,
    onOpenApp: (TvApp) -> Unit,
    onAppOptions: (TvApp) -> Unit,
    onOpenTitle: (TitleItem) -> Unit,
    onTitleOptions: (TitleItem) -> Unit,
    onNavigate: (Route) -> Unit,
    onVoiceSearch: () -> Unit,
    onSearchEverywhere: (String) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val field = remember { FocusRequester() }
    val appResults = remember(query, apps) {
        apps.map { it to SearchMatcher.score(query, it.label) }.filter { it.second > 0 }.sortedByDescending { it.second }.map { it.first }.take(15)
    }
    val titleResults = remember(query, library) {
        library.saved.map { it to maxOf(SearchMatcher.score(query, it.title), SearchMatcher.score(query, it.subtitle.orEmpty()) - 10) }
            .filter { it.second > 0 }.sortedByDescending { it.second }.map { it.first }
    }
    val placeResults = remember(query) {
        destinations.filter { (_, name, words) -> SearchMatcher.score(query, name) > 0 || words.split(' ').any { SearchMatcher.score(query, it) >= 70 } }
    }

    ScreenScaffold("Search", null, chrome.use24Hour, chrome.onOpenSettings) {
        Row(Modifier.padding(horizontal = ScreenPadding), verticalAlignment = Alignment.CenterVertically) {
            SearchField(
                value = query,
                onValueChange = { query = it },
                onSearch = { if (canSearchEverywhere && query.isNotBlank()) onSearchEverywhere(query) },
                modifier = Modifier.width(560.dp).focusRequester(field),
            )
            if (canVoiceSearch) {
                Spacer(Modifier.width(16.dp))
                GlassIconButton(TvIcons.Mic, "Search by voice", onVoiceSearch, size = 54.dp, iconSize = 24.dp)
            }
        }
        Spacer(Modifier.height(30.dp))
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(30.dp),
            contentPadding = PaddingValues(bottom = 64.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            if (query.isBlank()) {
                item(key = "hint") {
                    Text(
                        "Find an app, a title you saved, or a place in the launcher.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = Palette.TextSecondary,
                        modifier = Modifier.padding(start = ScreenPadding),
                    )
                }
            } else {
                if (appResults.isNotEmpty()) item(key = "apps") { AppRow("Apps", appResults, dockKeys, onOpenApp, onAppOptions) }
                if (titleResults.isNotEmpty()) item(key = "titles") { TitleRow("In My Space", titleResults, onOpenTitle, onTitleOptions) }
                if (placeResults.isNotEmpty()) {
                    item(key = "places") {
                        Column {
                            SectionHeader("In the launcher")
                            Row(Modifier.padding(horizontal = ScreenPadding), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                placeResults.forEach { (route, name, _) -> GlassButton(name, { onNavigate(route) }, icon = TvIcons.ChevronRight) }
                            }
                        }
                    }
                }
                if (canSearchEverywhere) {
                    item(key = "everywhere") {
                        Box(Modifier.padding(horizontal = ScreenPadding).width(560.dp)) {
                            GlassRow(
                                title = "Search everywhere for “$query”",
                                subtitle = "Shows, films and apps across Google TV",
                                icon = TvIcons.Search,
                                onClick = { onSearchEverywhere(query) },
                            )
                        }
                    }
                }
                if (appResults.isEmpty() && titleResults.isEmpty() && placeResults.isEmpty()) {
                    item(key = "none") {
                        QuietNote(
                            TvIcons.Search,
                            "No matches for “$query”",
                            if (canSearchEverywhere) "Nothing here by that name. Searching everywhere looks across all your apps." else "Check the spelling, or try part of an app's name.",
                            Modifier.padding(start = ScreenPadding),
                        )
                    }
                }
            }
        }
    }
    RequestFocusOnEnter(field)
}

@Composable
fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Apps, saved titles, settings",
) {
    val interaction = remember { MutableInteractionSource() }
    val focus by rememberFocusProgress(interaction)
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = Palette.Text),
        cursorBrush = SolidColor(Palette.Text),
        interactionSource = interaction,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch() }),
        modifier = modifier
            .height(56.dp)
            .focusLift({ focus }, { 0f }, Shapes.Pill, scale = 1.02f, edge = false)
            .glass(Shapes.Pill, lift = { focus }),
        decorationBox = { inner ->
            Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(TvIcons.Search, contentDescription = null, modifier = Modifier.size(22.dp), tint = Palette.TextSecondary)
                Spacer(Modifier.width(12.dp))
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) {
                        Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = Palette.TextTertiary, maxLines = 1)
                    }
                    inner()
                }
            }
        },
    )
}
