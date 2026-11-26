package com.personaltv.home.ui.player

import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.personaltv.home.core.Durations
import com.personaltv.home.media.NowPlaying
import com.personaltv.home.ui.components.GlassButton
import com.personaltv.home.ui.components.GlassIconButton
import com.personaltv.home.ui.components.QuietNote
import com.personaltv.home.ui.components.RequestFocusOnEnter
import com.personaltv.home.ui.components.TextOnPhoto
import com.personaltv.home.ui.glass.Backdrop
import com.personaltv.home.ui.glass.LocalBackdrop
import com.personaltv.home.ui.glass.groundShadow
import com.personaltv.home.ui.icons.TvIcons
import com.personaltv.home.ui.theme.LocalAppearance
import com.personaltv.home.ui.theme.Palette
import com.personaltv.home.ui.theme.Shapes
import com.personaltv.home.ui.theme.TabularFigures
import kotlinx.coroutines.delay

private val ArtShape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp)

@Composable
fun NowPlayingScreen(
    playing: NowPlaying?,
    hasAccess: Boolean,
    saved: Boolean,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSave: () -> Unit,
    onOpenApp: () -> Unit,
    onAllowAccess: () -> Unit,
    onBack: () -> Unit,
) {
    val reduced = LocalAppearance.current.reduceMotion
    Box(Modifier.fillMaxSize().background(Palette.Ink)) {
        // The album itself, blurred to a field of its colours, fills the screen.
        updateTransition(playing?.backdrop, label = "backdrop").Crossfade(animationSpec = tween(if (reduced) 200 else 1100)) { backdrop ->
            if (backdrop != null) {
                Image(
                    backdrop,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    filterQuality = FilterQuality.Low,
                )
            } else {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Brush.linearGradient(listOf(playing?.accent ?: Color(0xFF2C3846), Palette.Ink))),
                )
            }
        }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.10f), 1f to Color.Black.copy(alpha = 0.36f))))

        CompositionLocalProvider(LocalBackdrop provides Backdrop(playing?.backdrop, dim = { 0.06f })) {
            when {
                !hasAccess -> Message(
                    title = "Show what's playing",
                    message = "Allow Personal TV Home to see which app is playing music. It reads nothing else.",
                    action = "Allow access",
                    onAction = onAllowAccess,
                    onBack = onBack,
                )
                playing == null -> Message(
                    title = "Nothing is playing",
                    message = "Start music in Spotify, YouTube Music or any player, and it appears here with its artwork.",
                    action = "Back to Home",
                    onAction = onBack,
                    onBack = null,
                )
                else -> Player(playing, saved, onPlayPause, onNext, onPrevious, onSave, onOpenApp)
            }
        }
    }
}

@Composable
private fun Player(
    playing: NowPlaying,
    saved: Boolean,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSave: () -> Unit,
    onOpenApp: () -> Unit,
) {
    val playPause = remember { FocusRequester() }
    Row(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 92.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(300.dp)
                .groundShadow(ArtShape, strength = 1.4f)
                .clip(ArtShape)
                .background(playing.accent),
        ) {
            AnimatedContent(
                targetState = playing.artwork,
                transitionSpec = { fadeIn(tween(500)) togetherWith fadeOut(tween(400)) },
                label = "artwork",
            ) { art ->
                if (art != null) {
                    Image(art, contentDescription = "Album artwork", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop, filterQuality = FilterQuality.High)
                } else {
                    Box(Modifier.fillMaxSize()) {
                        Icon(TvIcons.Music, contentDescription = null, modifier = Modifier.size(64.dp).align(Alignment.Center), tint = Palette.TextSecondary)
                    }
                }
            }
        }
        Spacer(Modifier.width(60.dp))
        Column(Modifier.weight(1f).widthIn(max = 520.dp)) {
            Text(
                "NOW PLAYING  ·  ${playing.appLabel.uppercase()}",
                style = MaterialTheme.typography.labelSmall,
                color = Palette.TextTertiary,
                maxLines = 1,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                playing.title,
                style = MaterialTheme.typography.headlineSmall.copy(shadow = TextOnPhoto),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(6.dp))
            if (playing.artist.isNotBlank()) {
                Text(playing.artist, style = MaterialTheme.typography.titleLarge, color = Palette.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (playing.album.isNotBlank()) {
                Text(playing.album, style = MaterialTheme.typography.bodyMedium, color = Palette.TextTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(30.dp))
            Progress(playing)
            Spacer(Modifier.height(30.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                GlassIconButton(TvIcons.Previous, "Previous", onPrevious, size = 58.dp, iconSize = 24.dp)
                GlassIconButton(
                    if (playing.isPlaying) TvIcons.Pause else TvIcons.Play,
                    if (playing.isPlaying) "Pause" else "Play",
                    onPlayPause,
                    modifier = Modifier.focusRequester(playPause),
                    size = 76.dp,
                    iconSize = 30.dp,
                    emphasized = true,
                )
                GlassIconButton(TvIcons.Next, "Next", onNext, size = 58.dp, iconSize = 24.dp)
                Spacer(Modifier.width(14.dp))
                GlassIconButton(
                    if (saved) TvIcons.BookmarkFilled else TvIcons.MySpace,
                    if (saved) "Saved to My Space" else "Save to My Space",
                    onSave,
                    size = 50.dp,
                    iconSize = 20.dp,
                )
                GlassIconButton(TvIcons.Open, "Open ${playing.appLabel}", onOpenApp, size = 50.dp, iconSize = 20.dp)
            }
        }
    }
    RequestFocusOnEnter(playPause)
}

@Composable
private fun Progress(playing: NowPlaying) {
    val now by produceState(SystemClock.elapsedRealtime(), playing) {
        while (true) {
            value = SystemClock.elapsedRealtime()
            delay(if (playing.isPlaying) 500 else 2_000)
        }
    }
    val position = playing.positionAt(now)
    val duration = playing.durationMs
    val fraction = if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f
    Column(Modifier.fillMaxWidth()) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(Shapes.Pill)
                .background(Color.White.copy(alpha = 0.2f)),
        ) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(fraction).clip(Shapes.Pill).background(Palette.Text.copy(alpha = 0.92f)))
        }
        if (duration > 0) {
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth()) {
                val style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = TabularFigures)
                Text(Durations.format(position), style = style, color = Palette.TextSecondary)
                Spacer(Modifier.weight(1f))
                Text("-" + Durations.format(duration - position), style = style, color = Palette.TextSecondary)
            }
        }
    }
}

@Composable
private fun Message(title: String, message: String, action: String, onAction: () -> Unit, onBack: (() -> Unit)?) {
    val first = remember { FocusRequester() }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        QuietNote(
            icon = TvIcons.Music,
            title = title,
            message = message,
            action = {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    GlassButton(action, onAction, Modifier.focusRequester(first))
                    if (onBack != null) GlassButton("Not now", onBack)
                }
            },
        )
    }
    RequestFocusOnEnter(first)
}
