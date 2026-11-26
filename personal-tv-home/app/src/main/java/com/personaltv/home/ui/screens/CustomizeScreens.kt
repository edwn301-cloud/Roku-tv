package com.personaltv.home.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.personaltv.home.data.ClockPreference
import com.personaltv.home.data.GlassStyle
import com.personaltv.home.data.LauncherSettings
import com.personaltv.home.data.MotionLevel
import com.personaltv.home.data.Shading
import com.personaltv.home.data.TemperaturePreference
import com.personaltv.home.data.WallpaperOption
import com.personaltv.home.ui.components.ChoiceRow
import com.personaltv.home.ui.components.GlassButton
import com.personaltv.home.ui.components.GlassRow
import com.personaltv.home.ui.components.QuietNote
import com.personaltv.home.ui.components.RequestFocusOnEnter
import com.personaltv.home.ui.components.ScreenPadding
import com.personaltv.home.ui.components.ScreenScaffold
import com.personaltv.home.ui.components.SectionHeader
import com.personaltv.home.ui.components.TvSurface
import com.personaltv.home.ui.components.rememberFocusProgress
import com.personaltv.home.ui.glass.GlassPanel
import com.personaltv.home.ui.icons.TvIcons
import com.personaltv.home.ui.theme.Palette
import com.personaltv.home.ui.theme.Shapes

// ---- Wallpapers -----------------------------------------------------------------------------------

@Composable
fun WallpapersScreen(
    scenes: List<WallpaperOption>,
    photos: List<WallpaperOption>,
    photosAllowed: Boolean,
    currentId: String,
    rotateDaily: Boolean,
    chrome: ScreenChrome,
    onChoose: (WallpaperOption) -> Unit,
    onRotateDaily: (Boolean) -> Unit,
    onAllowPhotos: () -> Unit,
) {
    val first = remember { FocusRequester() }
    ScreenScaffold("Wallpapers", "Scenic photography for Home and every screen", chrome.use24Hour, chrome.onOpenSettings) {
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(30.dp),
            contentPadding = PaddingValues(top = 6.dp, bottom = 64.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "scenes") {
                Column {
                    SectionHeader("Scenes")
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = ScreenPadding, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                    ) {
                        items(scenes, key = { it.id }) { option ->
                            WallpaperCard(
                                option = option,
                                selected = !rotateDaily && option.id == currentId,
                                onClick = { onChoose(option) },
                                modifier = if (option == scenes.first()) Modifier.focusRequester(first) else Modifier,
                            )
                        }
                    }
                }
            }
            item(key = "daily") {
                Box(Modifier.padding(start = ScreenPadding).width(560.dp)) {
                    GlassPanel(shape = Shapes.Panel, shadow = false) {
                        Box(Modifier.padding(8.dp)) {
                            ChoiceRow(
                                title = "Change daily",
                                subtitle = "A different scene each morning",
                                options = listOf(false, true),
                                selected = rotateDaily,
                                label = { if (it) "On" else "Off" },
                                onSelect = onRotateDaily,
                            )
                        }
                    }
                }
            }
            item(key = "photos") {
                Column {
                    SectionHeader("Your photos")
                    when {
                        !photosAllowed -> QuietNote(
                            icon = TvIcons.Wallpaper,
                            title = "Use your own photos",
                            message = "Allow access to photos on this TV, including those on a connected USB drive.",
                            modifier = Modifier.padding(start = ScreenPadding),
                            action = { GlassButton("Allow", onAllowPhotos) },
                        )
                        photos.isEmpty() -> QuietNote(
                            icon = TvIcons.Wallpaper,
                            title = "No photos on this TV yet",
                            message = "Landscape photos saved to the TV or on a USB drive appear here.",
                            modifier = Modifier.padding(start = ScreenPadding),
                        )
                        else -> LazyRow(
                            contentPadding = PaddingValues(horizontal = ScreenPadding, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(24.dp),
                        ) {
                            items(photos, key = { it.id }) { option ->
                                WallpaperCard(option, selected = !rotateDaily && option.id == currentId, onClick = { onChoose(option) })
                            }
                        }
                    }
                }
            }
        }
    }
    RequestFocusOnEnter(first)
}

@Composable
private fun WallpaperCard(option: WallpaperOption, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val focus by rememberFocusProgress(interaction)
    Column(modifier.width(208.dp)) {
        TvSurface(onClick, Shapes.Card, Modifier.size(208.dp, 117.dp), focusScale = 1.06f, interactionSource = interaction) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current).data(option.thumbnailModel).size(420, 236).crossfade(true).build(),
                contentDescription = option.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().background(Color.White.copy(alpha = 0.06f)),
            )
            if (selected) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .size(28.dp)
                        .background(Palette.Text, CircleShape),
                ) {
                    Icon(TvIcons.Check, contentDescription = "Current wallpaper", modifier = Modifier.size(18.dp).align(Alignment.Center), tint = Palette.Ink)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(option.title, style = MaterialTheme.typography.titleSmall, color = lerp(Palette.TextSecondary, Palette.Text, focus), maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (option.detail.isNotEmpty()) {
            Text(option.detail, style = MaterialTheme.typography.bodySmall, color = Palette.TextTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

// ---- Appearance -----------------------------------------------------------------------------------

@Composable
fun AppearanceScreen(
    settings: LauncherSettings,
    mediaAccess: Boolean,
    chrome: ScreenChrome,
    onUpdate: ((LauncherSettings) -> LauncherSettings) -> Unit,
    onChooseLocation: () -> Unit,
    onMediaAccess: () -> Unit,
    onResetDock: () -> Unit,
    onOpenWallpapers: () -> Unit,
) {
    val list = remember { FocusRequester() }
    ScreenScaffold("Appearance", "Glass, type, weather and motion", chrome.use24Hour, chrome.onOpenSettings) {
        Row(Modifier.padding(horizontal = ScreenPadding)) {
            GlassPanel(shape = Shapes.Panel, modifier = Modifier.width(600.dp)) {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.focusRequester(list).focusGroup(),
                ) {
                    item {
                        ChoiceRow("Glass", GlassStyle.entries, settings.glass, { it.label }, { v -> onUpdate { it.copy(glass = v) } },
                            subtitle = "How much of the scenery shows through")
                    }
                    item {
                        ChoiceRow("Wallpaper shading", Shading.entries, settings.shading, { it.label }, { v -> onUpdate { it.copy(shading = v) } },
                            subtitle = "Behind the clock, weather and dock")
                    }
                    item { ChoiceRow("Clock", ClockPreference.entries, settings.clock, { it.label }, { v -> onUpdate { it.copy(clock = v) } }) }
                    item {
                        ChoiceRow("Temperature", TemperaturePreference.entries, settings.temperature, { it.label }, { v -> onUpdate { it.copy(temperature = v) } })
                    }
                    item {
                        ChoiceRow("Weather", listOf(true, false), settings.showWeather, { if (it) "Shown" else "Hidden" }, { v -> onUpdate { it.copy(showWeather = v) } })
                    }
                    item {
                        val location = settings.location
                        GlassRow(
                            title = "Weather location",
                            subtitle = when {
                                location == null -> "Not set yet"
                                location.fromTimeZone -> "${location.name}, from the time zone"
                                else -> location.name
                            },
                            onClick = onChooseLocation,
                            trailing = { Icon(TvIcons.ChevronRight, null, Modifier.size(18.dp), tint = Palette.TextSecondary) },
                        )
                    }
                    item {
                        ChoiceRow("App names", listOf(true, false), settings.showFocusedName, { if (it) "On focus" else "Hidden" },
                            { v -> onUpdate { it.copy(showFocusedName = v) } }, subtitle = "Beneath the dock, never inside it")
                    }
                    item {
                        ChoiceRow("Motion", MotionLevel.entries, settings.motion, { it.label }, { v -> onUpdate { it.copy(motion = v) } },
                            subtitle = "Reduced keeps transitions short and still")
                    }
                    item {
                        GlassRow(
                            title = "Now playing",
                            subtitle = if (mediaAccess) "Music from any app appears on Home" else "Allow access to show what's playing",
                            onClick = onMediaAccess,
                            trailing = {
                                Text(if (mediaAccess) "On" else "Allow", style = MaterialTheme.typography.titleSmall, color = Palette.TextSecondary)
                            },
                        )
                    }
                    item {
                        GlassRow(
                            title = "Reset the dock",
                            subtitle = "Back to the suggested streaming apps",
                            onClick = onResetDock,
                        )
                    }
                }
            }
            Spacer(Modifier.width(36.dp))
            Column(Modifier.padding(top = 6.dp)) {
                Text("Wallpaper", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Scenes, your own photos, or a new scene every day.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Palette.TextSecondary,
                )
                Spacer(Modifier.height(16.dp))
                GlassButton("Choose wallpaper", onOpenWallpapers, icon = TvIcons.Wallpaper)
            }
        }
    }
    RequestFocusOnEnter(list)
}
