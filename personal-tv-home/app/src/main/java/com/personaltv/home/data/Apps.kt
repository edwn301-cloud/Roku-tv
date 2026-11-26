package com.personaltv.home.data

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.LruCache
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.ContextCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.toBitmap
import com.personaltv.home.core.ColorMath
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.Collator
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** A launchable app. The dock and recents refer to apps by [key], which is the package name. */
@Immutable
data class TvApp(
    val packageName: String,
    val activityName: String,
    val label: String,
    /** True when the app has a TV (leanback) entry point, which every proper TV app does. */
    val isLeanback: Boolean,
) {
    val key: String get() = packageName
}

class AppsRepository(private val context: Context, private val scope: CoroutineScope) {

    private val pm = context.packageManager

    private val _apps = MutableStateFlow<List<TvApp>?>(null)

    /** Installed apps sorted by name; null until the first scan finishes. */
    val apps: StateFlow<List<TvApp>?> = _apps.asStateFlow()

    /** Called with a package name whenever an app is installed, updated or removed. */
    var onPackageChanged: ((String) -> Unit)? = null

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            intent.data?.schemeSpecificPart?.let { onPackageChanged?.invoke(it) }
            refresh()
        }
    }

    init {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        refresh()
    }

    fun refresh() {
        scope.launch(Dispatchers.IO) { _apps.value = scan() }
    }

    fun launchIntent(app: TvApp): Intent =
        Intent(Intent.ACTION_MAIN)
            .addCategory(if (app.isLeanback) Intent.CATEGORY_LEANBACK_LAUNCHER else Intent.CATEGORY_LAUNCHER)
            .setClassName(app.packageName, app.activityName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)

    private fun scan(): List<TvApp> {
        val own = context.packageName
        val byPackage = LinkedHashMap<String, TvApp>()
        fun collect(category: String, leanback: Boolean) {
            for (info in resolve(Intent(Intent.ACTION_MAIN).addCategory(category))) {
                val activity = info.activityInfo ?: continue
                val pkg = activity.packageName
                if (pkg == own || pkg in byPackage) continue
                if (!activity.enabled || activity.applicationInfo?.enabled == false) continue
                val label = info.loadLabel(pm)?.toString()?.trim().orEmpty().ifEmpty { pkg }
                byPackage[pkg] = TvApp(pkg, activity.name, label, leanback)
            }
        }
        collect(Intent.CATEGORY_LEANBACK_LAUNCHER, leanback = true)
        collect(Intent.CATEGORY_LAUNCHER, leanback = false)
        val collator = Collator.getInstance()
        return byPackage.values.sortedWith { a, b -> collator.compare(a.label, b.label) }
    }

    @Suppress("DEPRECATION")
    private fun resolve(intent: Intent): List<ResolveInfo> =
        if (Build.VERSION.SDK_INT >= 33) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            pm.queryIntentActivities(intent, 0)
        }
}

enum class ArtworkKind {
    /** The app's own TV banner, its landscape artwork. */
    Banner,

    /** Built from the app's icon on its own colours, for apps without a banner. */
    Composed,
}

@Immutable
class AppArtwork(
    val image: ImageBitmap,
    /** The colour the artwork bleeds into, painted behind it so edges never show a foreign colour. */
    val background: Color,
    val kind: ArtworkKind,
    val aspect: Float,
)

/** Where tiles get their artwork; tests supply their own. */
interface ArtworkSource {
    fun cached(app: TvApp): AppArtwork?
    suspend fun load(app: TvApp): AppArtwork
}

/**
 * Renders each app's TV artwork once and keeps it in memory. Banners are used as they are
 * (edge to edge, original colours). Apps without a banner get a tile made from their adaptive
 * icon layers, or their icon on its dominant colour, never a small logo in a black box.
 */
class AppArtworkLoader(context: Context) : ArtworkSource {

    private val pm = context.packageManager

    /** Device pixels per launcher dp (the UI is laid out on a 960dp-wide canvas). */
    private val pxPerDp = max(context.resources.displayMetrics.widthPixels, 960) / 960f
    private val tileWidth = (144 * pxPerDp * 1.12f).roundToInt()
    private val tileHeight = (84 * pxPerDp * 1.12f).roundToInt()

    private val cache = LruCache<String, AppArtwork>(96)

    override fun cached(app: TvApp): AppArtwork? = cache.get(app.key)

    override suspend fun load(app: TvApp): AppArtwork =
        cache.get(app.key) ?: withContext(Dispatchers.IO) {
            render(app).also { cache.put(app.key, it) }
        }

    fun invalidate(packageName: String) {
        cache.remove(packageName)
    }

    private fun render(app: TvApp): AppArtwork {
        val component = ComponentName(app.packageName, app.activityName)
        val banner = runCatching { pm.getActivityBanner(component) }.getOrNull()
            ?: runCatching { pm.getApplicationBanner(app.packageName) }.getOrNull()
        if (banner != null) bannerArtwork(banner)?.let { return it }
        val icon = runCatching { pm.getActivityIcon(component) }.getOrNull() ?: pm.defaultActivityIcon
        return composedArtwork(icon)
    }

    private fun bannerArtwork(drawable: Drawable): AppArtwork? {
        val iw = drawable.intrinsicWidth
        val ih = drawable.intrinsicHeight
        val width: Int
        val height: Int
        if (iw > 0 && ih > 0) {
            width = max(tileWidth, min(iw, tileWidth * 2))
            height = max(1, (width * ih.toFloat() / iw).roundToInt())
        } else {
            width = tileWidth
            height = tileHeight
        }
        val bitmap = runCatching { drawable.toBitmap(width, height, Bitmap.Config.ARGB_8888) }.getOrNull() ?: return null
        val pixels = bitmap.pixels()
        val background = ColorMath.edgeColor(pixels, bitmap.width, bitmap.height)
            ?: ColorMath.averageColor(pixels)?.let(ColorMath::tileBackgroundFor)
            ?: NEUTRAL_TILE
        return AppArtwork(bitmap.asImageBitmap(), Color(background), ArtworkKind.Banner, bitmap.width.toFloat() / bitmap.height)
    }

    private fun composedArtwork(icon: Drawable): AppArtwork {
        val bitmap = createBitmap(tileWidth, tileHeight)
        val canvas = Canvas(bitmap)
        val background: Int
        if (icon is AdaptiveIconDrawable && (icon.background != null || icon.foreground != null)) {
            val side = max(tileWidth, tileHeight)
            val backLayer = icon.background
            if (backLayer != null) {
                backLayer.setBounds((tileWidth - side) / 2, (tileHeight - side) / 2, (tileWidth + side) / 2, (tileHeight + side) / 2)
                backLayer.draw(canvas)
                background = ColorMath.averageColor(bitmap.pixels()) ?: NEUTRAL_TILE
            } else {
                val fgColor = icon.foreground?.let { ColorMath.averageColor(it.toBitmap(48, 48).pixels()) }
                background = fgColor?.let(ColorMath::tileBackgroundFor) ?: NEUTRAL_TILE
                canvas.drawColor(background)
            }
            icon.foreground?.let { front ->
                // The visible part of an adaptive layer is its middle 72 of 108 units.
                val layer = (tileHeight * 1.22f).roundToInt()
                front.setBounds((tileWidth - layer) / 2, (tileHeight - layer) / 2, (tileWidth + layer) / 2, (tileHeight + layer) / 2)
                front.draw(canvas)
            }
        } else {
            val size = (tileHeight * 0.6f).roundToInt()
            val iconBitmap = icon.toBitmap(size, size, Bitmap.Config.ARGB_8888)
            background = ColorMath.averageColor(iconBitmap.pixels())?.let(ColorMath::tileBackgroundFor) ?: NEUTRAL_TILE
            canvas.drawColor(background)
            canvas.drawBitmap(iconBitmap, (tileWidth - size) / 2f, (tileHeight - size) / 2f, Paint(Paint.FILTER_BITMAP_FLAG))
        }
        return AppArtwork(bitmap.asImageBitmap(), Color(background), ArtworkKind.Composed, tileWidth.toFloat() / tileHeight)
    }

    private fun Bitmap.pixels(): IntArray {
        val out = IntArray(width * height)
        getPixels(out, 0, width, 0, 0, width, height)
        return out
    }

    private companion object {
        const val NEUTRAL_TILE = 0xFF2B3138.toInt()
    }
}
