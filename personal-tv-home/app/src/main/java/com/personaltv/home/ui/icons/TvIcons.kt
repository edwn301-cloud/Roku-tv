package com.personaltv.home.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * The launcher's icon family: one 24-unit grid, a 1.75 stroke with round caps and joins, and
 * fills only where a glyph needs weight (transport controls, dots). Draw them with a tint.
 */
object TvIcons {
    val Settings: ImageVector by lazy {
        icon(
            "Settings",
            stroke("M10.16 5.35 L10.5 3.02 L13.5 3.02 L13.84 5.35 L15.4 5.99 L17.28 4.59 L19.41 6.72 L18.01 8.6 L18.65 10.16 L20.98 10.5 L20.98 13.5 L18.65 13.84 L18.01 15.4 L19.41 17.28 L17.28 19.41 L15.4 18.01 L13.84 18.65 L13.5 20.98 L10.5 20.98 L10.16 18.65 L8.6 18.01 L6.72 19.41 L4.59 17.28 L5.99 15.4 L5.35 13.84 L3.02 13.5 L3.02 10.5 L5.35 10.16 L5.99 8.6 L4.59 6.72 L6.72 4.59 L8.6 5.99 Z"),
            stroke("M8.9 12 a3.1 3.1 0 1 0 6.2 0 a3.1 3.1 0 1 0 -6.2 0 Z"),
        )
    }

    val Search: ImageVector by lazy {
        icon(
            "Search",
            stroke("M4.2 10.6 a6.4 6.4 0 1 0 12.8 0 a6.4 6.4 0 1 0 -12.8 0 Z"),
            stroke("M15.3 15.3 L20 20"),
        )
    }

    val Home: ImageVector by lazy {
        icon(
            "Home",
            stroke("M4 10.4 L12 4 L20 10.4 V18.8 a1.2 1.2 0 0 1 -1.2 1.2 H14.6 V14.8 a0.8 0.8 0 0 0 -0.8 -0.8 H10.2 a0.8 0.8 0 0 0 -0.8 0.8 V20 H5.2 a1.2 1.2 0 0 1 -1.2 -1.2 Z"),
        )
    }

    val Discover: ImageVector by lazy {
        icon(
            "Discover",
            stroke("M3 12 a9 9 0 1 0 18 0 a9 9 0 1 0 -18 0 Z"),
            stroke("M15.6 8.4 L13.5 13.5 L8.4 15.6 L10.5 10.5 Z"),
        )
    }

    val MySpace: ImageVector by lazy {
        icon(
            "MySpace",
            stroke("M7.2 4 H16.8 a1.2 1.2 0 0 1 1.2 1.2 V20 L12 16 L6 20 V5.2 a1.2 1.2 0 0 1 1.2 -1.2 Z"),
        )
    }

    val BookmarkFilled: ImageVector by lazy {
        icon(
            "BookmarkFilled",
            fillAndStroke("M7.2 4 H16.8 a1.2 1.2 0 0 1 1.2 1.2 V20 L12 16 L6 20 V5.2 a1.2 1.2 0 0 1 1.2 -1.2 Z"),
        )
    }

    val Apps: ImageVector by lazy {
        icon(
            "Apps",
            stroke("M5.8 4 h3.4 a1.8 1.8 0 0 1 1.8 1.8 v3.4 a1.8 1.8 0 0 1 -1.8 1.8 h-3.4 a1.8 1.8 0 0 1 -1.8 -1.8 v-3.4 a1.8 1.8 0 0 1 1.8 -1.8 Z"),
            stroke("M14.8 4 h3.4 a1.8 1.8 0 0 1 1.8 1.8 v3.4 a1.8 1.8 0 0 1 -1.8 1.8 h-3.4 a1.8 1.8 0 0 1 -1.8 -1.8 v-3.4 a1.8 1.8 0 0 1 1.8 -1.8 Z"),
            stroke("M5.8 13 h3.4 a1.8 1.8 0 0 1 1.8 1.8 v3.4 a1.8 1.8 0 0 1 -1.8 1.8 h-3.4 a1.8 1.8 0 0 1 -1.8 -1.8 v-3.4 a1.8 1.8 0 0 1 1.8 -1.8 Z"),
            stroke("M14.8 13 h3.4 a1.8 1.8 0 0 1 1.8 1.8 v3.4 a1.8 1.8 0 0 1 -1.8 1.8 h-3.4 a1.8 1.8 0 0 1 -1.8 -1.8 v-3.4 a1.8 1.8 0 0 1 1.8 -1.8 Z"),
        )
    }

    val AllApps: ImageVector by lazy {
        icon(
            "AllApps",
            fill("M4.45 6 a1.55 1.55 0 1 0 3.1 0 a1.55 1.55 0 1 0 -3.1 0 Z M10.45 6 a1.55 1.55 0 1 0 3.1 0 a1.55 1.55 0 1 0 -3.1 0 Z M16.45 6 a1.55 1.55 0 1 0 3.1 0 a1.55 1.55 0 1 0 -3.1 0 Z M4.45 12 a1.55 1.55 0 1 0 3.1 0 a1.55 1.55 0 1 0 -3.1 0 Z M10.45 12 a1.55 1.55 0 1 0 3.1 0 a1.55 1.55 0 1 0 -3.1 0 Z M16.45 12 a1.55 1.55 0 1 0 3.1 0 a1.55 1.55 0 1 0 -3.1 0 Z M4.45 18 a1.55 1.55 0 1 0 3.1 0 a1.55 1.55 0 1 0 -3.1 0 Z M10.45 18 a1.55 1.55 0 1 0 3.1 0 a1.55 1.55 0 1 0 -3.1 0 Z M16.45 18 a1.55 1.55 0 1 0 3.1 0 a1.55 1.55 0 1 0 -3.1 0 Z"),
        )
    }

    val Wallpaper: ImageVector by lazy {
        icon(
            "Wallpaper",
            stroke("M5.2 5 h13.6 a2.2 2.2 0 0 1 2.2 2.2 v9.6 a2.2 2.2 0 0 1 -2.2 2.2 h-13.6 a2.2 2.2 0 0 1 -2.2 -2.2 v-9.6 a2.2 2.2 0 0 1 2.2 -2.2 Z"),
            stroke("M3.6 16.6 L8.8 11.6 L12.8 15.2 L15.2 13 L20.4 17.6"),
            stroke("M14.3 9 a1.5 1.5 0 1 0 3 0 a1.5 1.5 0 1 0 -3 0 Z"),
        )
    }

    val Appearance: ImageVector by lazy {
        icon(
            "Appearance",
            stroke("M3 12 a9 9 0 1 0 18 0 a9 9 0 1 0 -18 0 Z"),
            fill("M12 3 a9 9 0 0 1 0 18 Z"),
        )
    }

    val Tv: ImageVector by lazy {
        icon(
            "Tv",
            stroke("M4.5 4.5 h15 a2 2 0 0 1 2 2 v9 a2 2 0 0 1 -2 2 h-15 a2 2 0 0 1 -2 -2 v-9 a2 2 0 0 1 2 -2 Z"),
            stroke("M8.5 20.5 H15.5"),
        )
    }

    val Play: ImageVector by lazy {
        icon(
            "Play",
            fillAndStroke("M8.2 5.6 V18.4 L18.4 12 Z"),
        )
    }

    val Pause: ImageVector by lazy {
        icon(
            "Pause",
            fill("M7.7 5.2 h1.4 a1.1 1.1 0 0 1 1.1 1.1 v11.4 a1.1 1.1 0 0 1 -1.1 1.1 h-1.4 a1.1 1.1 0 0 1 -1.1 -1.1 v-11.4 a1.1 1.1 0 0 1 1.1 -1.1 Z"),
            fill("M14.9 5.2 h1.4 a1.1 1.1 0 0 1 1.1 1.1 v11.4 a1.1 1.1 0 0 1 -1.1 1.1 h-1.4 a1.1 1.1 0 0 1 -1.1 -1.1 v-11.4 a1.1 1.1 0 0 1 1.1 -1.1 Z"),
        )
    }

    val Next: ImageVector by lazy {
        icon(
            "Next",
            fillAndStroke("M5.6 6.2 V17.8 L14.6 12 Z"),
            stroke("M18.2 6.2 V17.8"),
        )
    }

    val Previous: ImageVector by lazy {
        icon(
            "Previous",
            fillAndStroke("M18.4 6.2 V17.8 L9.4 12 Z"),
            stroke("M5.8 6.2 V17.8"),
        )
    }

    val Plus: ImageVector by lazy {
        icon(
            "Plus",
            stroke("M12 5 V19 M5 12 H19"),
        )
    }

    val Check: ImageVector by lazy {
        icon(
            "Check",
            stroke("M5 12.6 L9.6 17 L19 7.4"),
        )
    }

    val Close: ImageVector by lazy {
        icon(
            "Close",
            stroke("M6.5 6.5 L17.5 17.5 M17.5 6.5 L6.5 17.5"),
        )
    }

    val ChevronRight: ImageVector by lazy {
        icon(
            "ChevronRight",
            stroke("M9.5 5.5 L16 12 L9.5 18.5"),
        )
    }

    val ChevronLeft: ImageVector by lazy {
        icon(
            "ChevronLeft",
            stroke("M14.5 5.5 L8 12 L14.5 18.5"),
        )
    }

    val Trash: ImageVector by lazy {
        icon(
            "Trash",
            stroke("M4.5 7 H19.5 M9.5 7 V5.2 a1.2 1.2 0 0 1 1.2 -1.2 H13.3 a1.2 1.2 0 0 1 1.2 1.2 V7 M6.6 7 L7.5 19 a1.2 1.2 0 0 0 1.2 1.1 H15.3 a1.2 1.2 0 0 0 1.2 -1.1 L17.4 7"),
        )
    }

    val Info: ImageVector by lazy {
        icon(
            "Info",
            stroke("M3 12 a9 9 0 1 0 18 0 a9 9 0 1 0 -18 0 Z"),
            stroke("M12 11 V16.6"),
            fill("M10.95 7.9 a1.05 1.05 0 1 0 2.1 0 a1.05 1.05 0 1 0 -2.1 0 Z"),
        )
    }

    val Move: ImageVector by lazy {
        icon(
            "Move",
            stroke("M3.8 12 H20.2 M7.6 8.2 L3.8 12 L7.6 15.8 M16.4 8.2 L20.2 12 L16.4 15.8"),
        )
    }

    val Music: ImageVector by lazy {
        icon(
            "Music",
            stroke("M4.6 17.4 a2.6 2.6 0 1 0 5.2 0 a2.6 2.6 0 1 0 -5.2 0 Z"),
            stroke("M14 15.4 a2.6 2.6 0 1 0 5.2 0 a2.6 2.6 0 1 0 -5.2 0 Z"),
            stroke("M9.8 17.4 V6.2 L19.2 4.2 V15.4"),
            stroke("M9.8 9.6 L19.2 7.6"),
        )
    }

    val Mic: ImageVector by lazy {
        icon(
            "Mic",
            stroke("M12 3.5 a3 3 0 0 1 3 3 V11.5 a3 3 0 0 1 -6 0 V6.5 a3 3 0 0 1 3 -3 Z"),
            stroke("M6.2 11.4 a5.8 5.8 0 0 0 11.6 0 M12 17.2 V20.5"),
        )
    }

    val Collection: ImageVector by lazy {
        icon(
            "Collection",
            stroke("M5.5 9 h13 a2 2 0 0 1 2 2 v7 a2 2 0 0 1 -2 2 h-13 a2 2 0 0 1 -2 -2 v-7 a2 2 0 0 1 2 -2 Z"),
            stroke("M5.8 6 H18.2 M8.2 3.2 H15.8"),
        )
    }

    val Open: ImageVector by lazy {
        icon(
            "Open",
            stroke("M14 4.5 H19.5 V10 M19.5 4.5 L11.5 12.5 M18 14 V18.3 a1.2 1.2 0 0 1 -1.2 1.2 H5.7 a1.2 1.2 0 0 1 -1.2 -1.2 V7.2 a1.2 1.2 0 0 1 1.2 -1.2 H10"),
        )
    }

    val Sun: ImageVector by lazy {
        icon(
            "Sun",
            stroke("M7.9 12 a4.1 4.1 0 1 0 8.2 0 a4.1 4.1 0 1 0 -8.2 0 Z"),
            stroke("M18.9 12 L21.1 12 M16.88 16.88 L18.43 18.43 M12 18.9 L12 21.1 M7.12 16.88 L5.57 18.43 M5.1 12 L2.9 12 M7.12 7.12 L5.57 5.57 M12 5.1 L12 2.9 M16.88 7.12 L18.43 5.57"),
        )
    }

    val Moon: ImageVector by lazy {
        icon(
            "Moon",
            stroke("M19.6 14.6 A8 8 0 1 1 9.4 4.4 A6.4 6.4 0 0 0 19.6 14.6 Z"),
        )
    }

    val Cloud: ImageVector by lazy {
        icon(
            "Cloud",
            stroke("M7.4 18.5 H16.9 a3.75 3.75 0 0 0 0.6 -7.45 A5.5 5.5 0 0 0 7.05 10.3 A4.1 4.1 0 0 0 7.4 18.5 Z"),
        )
    }

    val PartlyCloudy: ImageVector by lazy {
        icon(
            "PartlyCloudy",
            stroke("M7.84 11.75 A3.2 3.2 0 1 1 11.57 9.05"),
            stroke("M4.72 12.28 L3.59 13.41 M3.2 8.6 L1.6 8.6 M4.72 4.92 L3.59 3.79 M8.4 3.4 L8.4 1.8 M12.08 4.92 L13.21 3.79"),
            stroke("M9.4 19.5 H17.4 a3.2 3.2 0 0 0 0.5 -6.36 A4.7 4.7 0 0 0 8.95 12.4 A3.5 3.5 0 0 0 9.4 19.5 Z"),
        )
    }

    val PartlyCloudyNight: ImageVector by lazy {
        icon(
            "PartlyCloudyNight",
            stroke("M9.69 7.89 A3.36 3.36 0 1 1 5.41 3.61 A2.69 2.69 0 0 0 9.69 7.89 Z"),
            stroke("M9.4 19.5 H17.4 a3.2 3.2 0 0 0 0.5 -6.36 A4.7 4.7 0 0 0 8.95 12.4 A3.5 3.5 0 0 0 9.4 19.5 Z"),
        )
    }

    val Rain: ImageVector by lazy {
        icon(
            "Rain",
            stroke("M7.4 15.5 H16.9 a3.75 3.75 0 0 0 0.6 -7.45 A5.5 5.5 0 0 0 7.05 7.3 A4.1 4.1 0 0 0 7.4 15.5 Z"),
            stroke("M8.6 18.2 L7.6 20.6 M12.6 18.2 L11.6 20.6 M16.6 18.2 L15.6 20.6"),
        )
    }

    val Snow: ImageVector by lazy {
        icon(
            "Snow",
            stroke("M7.4 15.5 H16.9 a3.75 3.75 0 0 0 0.6 -7.45 A5.5 5.5 0 0 0 7.05 7.3 A4.1 4.1 0 0 0 7.4 15.5 Z"),
            fill("M7.45 19.2 a0.95 0.95 0 1 0 1.9 0 a0.95 0.95 0 1 0 -1.9 0 Z M11.25 20.4 a0.95 0.95 0 1 0 1.9 0 a0.95 0.95 0 1 0 -1.9 0 Z M15.05 19.2 a0.95 0.95 0 1 0 1.9 0 a0.95 0.95 0 1 0 -1.9 0 Z"),
        )
    }

    val Fog: ImageVector by lazy {
        icon(
            "Fog",
            stroke("M4.5 9 H19.5 M3.5 13 H17.5 M6.5 17 H20.5"),
        )
    }

    val Thunder: ImageVector by lazy {
        icon(
            "Thunder",
            stroke("M7.4 15.5 H16.9 a3.75 3.75 0 0 0 0.6 -7.45 A5.5 5.5 0 0 0 7.05 7.3 A4.1 4.1 0 0 0 7.4 15.5 Z"),
            stroke("M12.6 15.6 L10.6 18.6 H13.4 L11.4 21.6"),
        )
    }
}

private class IconPart(val pathData: String, val fill: Boolean, val stroke: Boolean)

private fun stroke(pathData: String) = IconPart(pathData, fill = false, stroke = true)

private fun fill(pathData: String) = IconPart(pathData, fill = true, stroke = false)

private fun fillAndStroke(pathData: String) = IconPart(pathData, fill = true, stroke = true)

private fun icon(name: String, vararg parts: IconPart): ImageVector {
    val builder = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    )
    for (part in parts) {
        builder.addPath(
            pathData = addPathNodes(part.pathData),
            fill = if (part.fill) SolidColor(Color.White) else null,
            stroke = if (part.stroke) SolidColor(Color.White) else null,
            strokeLineWidth = 1.75f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }
    return builder.build()
}
