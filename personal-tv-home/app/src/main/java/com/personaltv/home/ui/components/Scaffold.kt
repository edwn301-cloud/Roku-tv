package com.personaltv.home.ui.components

import androidx.compose.animation.core.tween
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.personaltv.home.data.LoadedWallpaper
import com.personaltv.home.data.Shading
import com.personaltv.home.ui.theme.LocalAppearance
import com.personaltv.home.ui.theme.Palette

/**
 * The photograph, kept clear. Shading is a light gradient at the top (for the header) and an
 * even lighter one at the bottom, scaled to how bright those parts of the picture actually are.
 * Screens other than Home ([depth] 1) dim it further so content reads first.
 */
@Composable
fun WallpaperLayer(wallpaper: LoadedWallpaper?, shading: Shading, depth: () -> Float, modifier: Modifier = Modifier) {
    val reduced = LocalAppearance.current.reduceMotion
    Box(modifier.fillMaxSize()) {
        updateTransition(wallpaper, label = "wallpaper").Crossfade(
            animationSpec = tween(if (reduced) 200 else 900),
            contentKey = { it?.id },
        ) { current ->
            if (current != null) {
                Image(current.image, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                Box(Modifier.fillMaxSize().background(Palette.Ink))
            }
        }
        val top = wallpaper?.topLuminance ?: 0.3f
        val bottom = wallpaper?.bottomLuminance ?: 0.3f
        val strength = when (shading) {
            Shading.Light -> 0.65f
            Shading.Balanced -> 1f
            Shading.Deep -> 1.4f
        }
        Box(
            Modifier
                .fillMaxSize()
                .drawBehind {
                    val d = depth()
                    val topAlpha = ((0.14f + 0.36f * top) * strength + 0.12f * d).coerceAtMost(0.66f)
                    val bottomAlpha = ((0.06f + 0.20f * bottom) * strength).coerceAtMost(0.4f)
                    drawRect(Brush.verticalGradient(0f to Color.Black.copy(alpha = topAlpha), 0.34f to Color.Transparent))
                    drawRect(Brush.verticalGradient(0.66f to Color.Transparent, 1f to Color.Black.copy(alpha = bottomAlpha)))
                    if (d > 0.001f) drawRect(Color.Black.copy(alpha = 0.30f * d))
                },
        )
    }
}

/** The frame shared by every screen but Home: a title on the left, the clock and Settings on the right. */
@Composable
fun ScreenScaffold(
    title: String,
    subtitle: String?,
    use24Hour: Boolean,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = ScreenPadding, end = ScreenPadding, top = 32.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.headlineMedium.copy(shadow = TextOnPhoto))
                if (subtitle != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(subtitle, style = MaterialTheme.typography.bodyMedium.copy(shadow = TextOnPhoto), color = Palette.TextSecondary)
                }
            }
            HeaderEnd(use24Hour, onOpenSettings)
        }
        Spacer(Modifier.height(24.dp))
        content()
    }
}
