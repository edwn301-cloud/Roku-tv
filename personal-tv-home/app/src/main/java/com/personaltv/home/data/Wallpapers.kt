package com.personaltv.home.data

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.ContextCompat
import androidx.core.graphics.scale
import com.personaltv.home.core.Blur
import com.personaltv.home.core.ColorMath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

sealed interface WallpaperSource {
    data class Asset(val path: String) : WallpaperSource
    data class Photo(val uri: Uri) : WallpaperSource
}

@Immutable
data class WallpaperOption(
    val id: String,
    val title: String,
    val detail: String,
    val source: WallpaperSource,
) {
    /** Something Coil can load for a thumbnail. */
    val thumbnailModel: Any
        get() = when (source) {
            is WallpaperSource.Asset -> "file:///android_asset/${source.path}"
            is WallpaperSource.Photo -> source.uri
        }
}

/**
 * A decoded wallpaper: the photograph framed to the screen, and a small, softly blurred copy
 * with identical framing that glass surfaces sample from.
 */
@Immutable
class LoadedWallpaper(
    val id: String,
    val image: ImageBitmap,
    val backdrop: ImageBitmap,
    /** Mean luminance of the top and bottom bands, used to tune the readability shading. */
    val topLuminance: Float,
    val bottomLuminance: Float,
)

class WallpaperRepository(private val context: Context) {

    val scenes = listOf(
        WallpaperOption("scene:alpine-lake", "Alpine Lake", "Still water, morning light", WallpaperSource.Asset("wallpapers/alpine_lake.jpg")),
        WallpaperOption("scene:desert-dunes", "Desert Dunes", "Late afternoon", WallpaperSource.Asset("wallpapers/desert_dunes.jpg")),
        WallpaperOption("scene:coastal-dusk", "Coastal Dusk", "Sunset over open water", WallpaperSource.Asset("wallpapers/coastal_dusk.jpg")),
        WallpaperOption("scene:blue-ridges", "Blue Ridges", "Layers of haze", WallpaperSource.Asset("wallpapers/blue_ridges.jpg")),
    )

    fun option(id: String): WallpaperOption? =
        scenes.firstOrNull { it.id == id }
            ?: if (id.startsWith(PHOTO_PREFIX)) {
                WallpaperOption(id, "Your photo", "", WallpaperSource.Photo(Uri.parse(id.removePrefix(PHOTO_PREFIX))))
            } else {
                null
            }

    fun sceneForDay(epochDay: Long): WallpaperOption = scenes[Math.floorMod(epochDay, scenes.size.toLong()).toInt()]

    fun hasPhotoPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, photoPermission()) == PackageManager.PERMISSION_GRANTED

    fun photoPermission(): String =
        if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_IMAGES else Manifest.permission.READ_EXTERNAL_STORAGE

    /** Landscape photos on this TV (including USB storage the system has indexed), newest first. */
    suspend fun devicePhotos(limit: Int = 60): List<WallpaperOption> = withContext(Dispatchers.IO) {
        if (!hasPhotoPermission()) return@withContext emptyList()
        val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.WIDTH,
            MediaStore.Images.Media.HEIGHT,
        )
        val photos = mutableListOf<WallpaperOption>()
        runCatching {
            context.contentResolver.query(collection, projection, null, null, "${MediaStore.Images.Media.DATE_ADDED} DESC")?.use { c ->
                val idCol = c.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val nameCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
                val wCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.WIDTH)
                val hCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.HEIGHT)
                while (c.moveToNext() && photos.size < limit) {
                    val w = c.getInt(wCol)
                    val h = c.getInt(hCol)
                    if (w in 1 until h) continue
                    val uri = ContentUris.withAppendedId(collection, c.getLong(idCol))
                    photos += WallpaperOption("$PHOTO_PREFIX$uri", c.getString(nameCol) ?: "Photo", "", WallpaperSource.Photo(uri))
                }
            }
        }
        photos
    }

    suspend fun load(option: WallpaperOption, glass: GlassStyle): LoadedWallpaper = withContext(Dispatchers.Default) {
        val metrics = context.resources.displayMetrics
        // Large enough for the screen, capped at 1080p; the GPU scales it up on 4K panels.
        val screenW = max(metrics.widthPixels, metrics.heightPixels)
        val screenH = min(metrics.widthPixels, metrics.heightPixels)
        val fit = min(1f, 1920f / screenW)
        val targetW = (screenW * fit).roundToInt().coerceAtLeast(320)
        val targetH = (screenH * fit).roundToInt().coerceAtLeast(180)

        val framed = decodeFramed(option, targetW, targetH)
        val smallW = (targetW / 8).coerceAtLeast(16)
        val smallH = (targetH / 8).coerceAtLeast(9)
        val small = framed.scale(smallW, smallH, filter = true)
        val pixels = IntArray(smallW * smallH).also { small.getPixels(it, 0, smallW, 0, 0, smallW, smallH) }
        val sigma = when (glass) {
            GlassStyle.Clear -> 3.2f
            GlassStyle.Balanced -> 4.6f
            GlassStyle.Frosted -> 6.4f
        }
        val blurred = Blur.gaussian(ColorMath.saturate(pixels, 1.18f), smallW, smallH, sigma)
        val backdrop = Bitmap.createBitmap(blurred, smallW, smallH, Bitmap.Config.ARGB_8888)
        LoadedWallpaper(
            id = option.id,
            image = framed.asImageBitmap(),
            backdrop = backdrop.asImageBitmap(),
            topLuminance = ColorMath.bandLuminance(pixels, smallW, smallH, 0f, 0.24f),
            bottomLuminance = ColorMath.bandLuminance(pixels, smallW, smallH, 0.68f, 1f),
        )
    }

    /** Decodes with sub-sampling, then centre-crops and scales to exactly [w] x [h]. */
    private fun decodeFramed(option: WallpaperOption, w: Int, h: Int): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open(option)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        if (bounds.outWidth > 0 && bounds.outHeight > 0) {
            while (bounds.outWidth / (sample * 2) >= w && bounds.outHeight / (sample * 2) >= h) sample *= 2
        }
        val decoded = open(option)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return fallback(w, h)
        val scale = max(w / decoded.width.toFloat(), h / decoded.height.toFloat())
        val cropW = (w / scale).roundToInt().coerceIn(1, decoded.width)
        val cropH = (h / scale).roundToInt().coerceIn(1, decoded.height)
        val cropped = Bitmap.createBitmap(decoded, (decoded.width - cropW) / 2, (decoded.height - cropH) / 2, cropW, cropH)
        return if (cropped.width == w && cropped.height == h) cropped else cropped.scale(w, h, filter = true)
    }

    private fun open(option: WallpaperOption): InputStream? = runCatching {
        when (val source = option.source) {
            is WallpaperSource.Asset -> context.assets.open(source.path)
            is WallpaperSource.Photo -> context.contentResolver.openInputStream(source.uri)
        }
    }.getOrNull()

    private fun fallback(w: Int, h: Int): Bitmap =
        Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { eraseColor(0xFF1D2733.toInt()) }

    companion object {
        const val DEFAULT_ID = "scene:alpine-lake"
        private const val PHOTO_PREFIX = "photo:"
    }
}
