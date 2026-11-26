package com.personaltv.home.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import com.personaltv.home.ui.theme.Motion
import com.personaltv.home.ui.theme.Palette
import kotlinx.coroutines.delay

/** 0 when resting, 1 when focused, sprung in between. */
@Composable
fun rememberFocusProgress(interaction: InteractionSource): State<Float> {
    val focused by interaction.collectIsFocusedAsState()
    return animateFloatAsState(if (focused) 1f else 0f, Motion.focus(), label = "focus")
}

@Composable
fun rememberPressProgress(interaction: InteractionSource): State<Float> {
    val pressed by interaction.collectIsPressedAsState()
    return animateFloatAsState(if (pressed) 1f else 0f, Motion.focus(), label = "press")
}

/**
 * The shared focus treatment: the element lifts (scale and a deeper, softer shadow), gains a
 * fine bright edge and a faint specular sheen, and gives slightly under the press.
 * All values are read at draw time, so focus changes never recompose the content.
 */
fun Modifier.focusLift(
    focus: () -> Float,
    press: () -> Float,
    shape: Shape,
    scale: Float = 1.08f,
    edge: Boolean = true,
    shadow: Boolean = true,
): Modifier = this
    .graphicsLayer {
        val s = 1f + (scale - 1f) * focus() - 0.035f * press()
        scaleX = s
        scaleY = s
    }
    .then(
        if (shadow) {
            Modifier.dropShadow(shape) {
                val f = focus()
                radius = (8.dp + 22.dp * f).toPx()
                offset = Offset(0f, (3.dp + 11.dp * f).toPx())
                color = Color.Black
                alpha = 0.16f + 0.26f * f
            }
        } else {
            Modifier
        },
    )
    .drawWithContent {
        drawContent()
        val f = focus()
        if (f > 0.01f) {
            val outline = shape.createOutline(size, layoutDirection, this)
            drawOutline(
                outline,
                Brush.linearGradient(
                    0f to Color.White.copy(alpha = 0.16f * f),
                    0.42f to Color.Transparent,
                    start = Offset.Zero,
                    end = Offset(size.width * 0.8f, size.height),
                ),
            )
            if (edge) drawOutline(outline, Color.White.copy(alpha = 0.9f * f), style = Stroke(1.5.dp.toPx()))
        }
    }

/**
 * A focusable, clickable TV surface (D-pad select and long-press via Compose for TV) that wears
 * the shared focus treatment instead of the default one. It paints nothing itself.
 */
@Composable
fun TvSurface(
    onClick: () -> Unit,
    shape: Shape,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    focusScale: Float = 1.08f,
    focusEdge: Boolean = true,
    shadow: Boolean = true,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    content: @Composable BoxScope.() -> Unit,
) {
    val focus by rememberFocusProgress(interactionSource)
    val press by rememberPressProgress(interactionSource)
    Surface(
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier.focusLift({ focus }, { press }, shape, focusScale, focusEdge, shadow),
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color.Transparent,
            contentColor = Palette.Text,
            focusedContainerColor = Color.Transparent,
            focusedContentColor = Palette.Text,
            pressedContainerColor = Color.Transparent,
            pressedContentColor = Palette.Text,
        ),
        scale = ClickableSurfaceDefaults.scale(scale = 1f, focusedScale = 1f, pressedScale = 1f),
        interactionSource = interactionSource,
        content = content,
    )
}

/** Moves focus to [requester] once it is attached (screens call this as they appear). */
@Composable
fun RequestFocusOnEnter(requester: FocusRequester, key: Any? = Unit) {
    LaunchedEffect(key) {
        repeat(30) {
            if (requester.requestFocus()) return@LaunchedEffect
            delay(16)
        }
    }
}
