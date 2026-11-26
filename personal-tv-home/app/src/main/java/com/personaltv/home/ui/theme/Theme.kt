package com.personaltv.home.ui.theme

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Typography
import androidx.tv.material3.darkColorScheme
import com.personaltv.home.R
import com.personaltv.home.data.GlassStyle

/** Soft whites over photography. Nothing is pure white except focus edges. */
object Palette {
    val Text = Color(0xFFF5F5F7)
    val TextSecondary = Color(0xB8F5F5F7)
    val TextTertiary = Color(0x82F5F5F7)
    val Ink = Color(0xFF0D1115)
    val Hairline = Color(0x2EFFFFFF)
    val Danger = Color(0xFFFF9A8F)
}

/** One family of corner radii, concentric where shapes nest (tile 14 + dock padding 18 = dock 32). */
object Shapes {
    val Tile = RoundedCornerShape(14.dp)
    val Card = RoundedCornerShape(16.dp)
    val Dock = RoundedCornerShape(32.dp)
    val Panel = RoundedCornerShape(30.dp)
    val Row = RoundedCornerShape(16.dp)
    val Pill = RoundedCornerShape(percent = 50)
}

val Inter = FontFamily(
    Font(R.font.inter_light, FontWeight.Light),
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
)

/** Tabular figures keep times and temperatures from shifting as digits change. */
const val TabularFigures = "tnum"

private fun style(weight: FontWeight, size: Int, line: Int, tracking: Float = 0f, features: String? = null) = TextStyle(
    fontFamily = Inter,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = tracking.sp,
    fontFeatureSettings = features,
)

val LauncherTypography = Typography(
    displaySmall = style(FontWeight.Light, 31, 36, -0.6f, TabularFigures),
    headlineMedium = style(FontWeight.Medium, 28, 34, -0.5f),
    headlineSmall = style(FontWeight.SemiBold, 27, 33, -0.4f),
    titleLarge = style(FontWeight.Normal, 20, 26, -0.15f),
    titleMedium = style(FontWeight.SemiBold, 17, 22, -0.1f),
    titleSmall = style(FontWeight.Medium, 15, 20),
    bodyLarge = style(FontWeight.Normal, 17, 24),
    bodyMedium = style(FontWeight.Normal, 15, 21),
    bodySmall = style(FontWeight.Normal, 13, 18),
    labelLarge = style(FontWeight.Medium, 15, 20),
    labelMedium = style(FontWeight.Medium, 13, 17, 0.1f),
    labelSmall = style(FontWeight.Medium, 11, 14, 1.1f),
)

@Immutable
data class Appearance(
    val glass: GlassStyle = GlassStyle.Balanced,
    val reduceMotion: Boolean = false,
    val showFocusedName: Boolean = true,
)

val LocalAppearance = staticCompositionLocalOf { Appearance() }

/** Motion: springs that settle without wobble, and quick, plain fades when motion is reduced. */
object Motion {
    val Standard = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    @Composable
    @ReadOnlyComposable
    fun focus(): AnimationSpec<Float> =
        if (LocalAppearance.current.reduceMotion) tween(110, easing = Standard) else spring(dampingRatio = 0.74f, stiffness = 420f)

    @Composable
    @ReadOnlyComposable
    fun glide(): AnimationSpec<Float> =
        if (LocalAppearance.current.reduceMotion) tween(120, easing = Standard) else spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow)

    @Composable
    @ReadOnlyComposable
    fun panel(): FiniteAnimationSpec<IntOffset> =
        if (LocalAppearance.current.reduceMotion) tween(160, easing = Standard) else spring(dampingRatio = 0.88f, stiffness = 340f)

    fun fade(reduced: Boolean, millis: Int = 260): FiniteAnimationSpec<Float> = tween(if (reduced) 140 else millis, easing = Standard)
}

@Composable
fun LauncherTheme(appearance: Appearance, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Palette.Text,
            onPrimary = Palette.Ink,
            surface = Color.Transparent,
            onSurface = Palette.Text,
            background = Palette.Ink,
            onBackground = Palette.Text,
        ),
        typography = LauncherTypography,
    ) {
        CompositionLocalProvider(
            LocalAppearance provides appearance,
            LocalContentColor provides Palette.Text,
            content = content,
        )
    }
}
