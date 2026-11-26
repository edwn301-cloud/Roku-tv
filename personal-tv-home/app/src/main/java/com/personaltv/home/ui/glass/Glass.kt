package com.personaltv.home.ui.glass

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.personaltv.home.data.GlassStyle
import com.personaltv.home.ui.theme.LocalAppearance
import kotlin.math.max

/**
 * What glass sees through: a small blurred copy of whatever fills the screen behind it (the
 * wallpaper, or album art on the player), framed exactly like that full-screen image, plus the
 * extra dimming that screen applies so glass sits at the same depth as its surroundings.
 */
@Immutable
class Backdrop(val image: ImageBitmap?, val dim: () -> Float = { 0f })

val LocalBackdrop = compositionLocalOf { Backdrop(null) }

/** The size of the root layout in pixels: the frame both the photograph and the backdrop fill. */
val LocalRootSize = compositionLocalOf { IntSize.Zero }

@Immutable
private class GlassTone(val fill: Float, val shade: Float, val sheen: Float, val edge: Float)

private fun GlassStyle.tone() = when (this) {
    GlassStyle.Clear -> GlassTone(fill = 0.05f, shade = 0.07f, sheen = 0.10f, edge = 0.34f)
    GlassStyle.Balanced -> GlassTone(fill = 0.09f, shade = 0.08f, sheen = 0.12f, edge = 0.40f)
    GlassStyle.Frosted -> GlassTone(fill = 0.16f, shade = 0.05f, sheen = 0.13f, edge = 0.44f)
}

/**
 * Translucent glass: the blurred scenery behind the element, a restrained tint, a soft sheen
 * across the top and a fine bright edge. [lift] (0..1, read at draw time so animating it never
 * recomposes) brightens the glass for focus.
 */
@Composable
fun Modifier.glass(shape: Shape, lift: () -> Float = { 0f }): Modifier {
    val backdrop = LocalBackdrop.current
    val rootSize = LocalRootSize.current
    val tone = LocalAppearance.current.glass.tone()
    val origin = remember { mutableStateOf(Offset.Zero) }
    return this
        .onGloballyPositioned { origin.value = it.positionInRoot() }
        .drawWithCache {
            val outline = shape.createOutline(size, layoutDirection, this)
            val hairline = 0.8.dp.toPx()
            val sheen = Brush.verticalGradient(
                0f to Color.White.copy(alpha = tone.sheen),
                0.5f to Color.Transparent,
            )
            val edge = Brush.linearGradient(
                0f to Color.White.copy(alpha = tone.edge + 0.22f),
                0.45f to Color.White.copy(alpha = tone.edge * 0.35f),
                1f to Color.White.copy(alpha = tone.edge * 0.6f),
                start = Offset.Zero,
                end = Offset(size.width, size.height),
            )
            onDrawBehind {
                val image = backdrop.image
                if (image != null && rootSize.width > 0 && rootSize.height > 0) {
                    drawOutline(outline, BackdropBrush(image, rootSize, origin.value))
                } else {
                    drawOutline(outline, Color(0xFF1C232B).copy(alpha = 0.62f))
                }
                val lifted = lift()
                drawOutline(outline, Color.Black.copy(alpha = ((tone.shade + backdrop.dim()) * (1f - lifted * 0.6f)).coerceIn(0f, 1f)))
                drawOutline(outline, Color.White.copy(alpha = tone.fill + lifted * 0.11f))
                drawOutline(outline, sheen)
                drawOutline(outline, edge, alpha = 1f - lifted * 0.2f, style = Stroke(hairline))
                if (lifted > 0.01f) {
                    drawOutline(outline, Color.White.copy(alpha = 0.85f * lifted), style = Stroke(hairline * 1.6f))
                }
            }
        }
}

/** A soft grounding shadow, wider than it is dark. */
fun Modifier.groundShadow(shape: Shape, strength: Float = 1f): Modifier =
    dropShadow(
        shape,
        Shadow(radius = 34.dp, color = Color.Black, offset = DpOffset(0.dp, 16.dp), alpha = (0.30f * strength).coerceIn(0f, 1f)),
    )

/** A non-interactive glass surface: the dock, panels and sheets. */
@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    shape: Shape,
    shadow: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .then(if (shadow) Modifier.groundShadow(shape) else Modifier)
            .glass(shape),
        content = content,
    )
}

/**
 * Paints [image] as if it filled the root (centre-cropped, like the photograph behind it),
 * seen through an element whose top-left corner sits at [origin] in root coordinates.
 */
private class BackdropBrush(
    private val image: ImageBitmap,
    private val root: IntSize,
    private val origin: Offset,
) : ShaderBrush() {
    override fun createShader(size: Size): Shader {
        val shader = ImageShader(image, TileMode.Clamp, TileMode.Clamp)
        val scale = max(root.width / image.width.toFloat(), root.height / image.height.toFloat())
        val dx = (root.width - image.width * scale) / 2f - origin.x
        val dy = (root.height - image.height * scale) / 2f - origin.y
        shader.setLocalMatrix(
            android.graphics.Matrix().apply {
                setScale(scale, scale)
                postTranslate(dx, dy)
            },
        )
        return shader
    }
}
