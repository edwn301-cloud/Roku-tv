package com.personaltv.home.media

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.app.NotificationManagerCompat
import androidx.core.graphics.scale
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.personaltv.home.PersonalTvApp
import com.personaltv.home.core.Blur
import com.personaltv.home.core.ColorMath
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.min

/**
 * Exists only so the viewer can allow the launcher to see other apps' media sessions
 * (Settings > Apps > Special app access > Notification access). It reads no notifications.
 */
class MediaListenerService : NotificationListenerService() {
    override fun onListenerConnected() {
        super.onListenerConnected()
        (applicationContext as PersonalTvApp).container.media.refresh()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        (applicationContext as PersonalTvApp).container.media.refresh()
    }
}

@Immutable
data class NowPlaying(
    val packageName: String,
    val appLabel: String,
    val title: String,
    val artist: String,
    val album: String,
    /** Album artwork, sharp. */
    val artwork: ImageBitmap?,
    /** The same artwork, tiny and heavily blurred: the player's full-screen background. */
    val backdrop: ImageBitmap?,
    val accent: Color,
    val isPlaying: Boolean,
    val positionMs: Long,
    /** [SystemClock.elapsedRealtime] when [positionMs] was reported. */
    val positionUpdatedAt: Long,
    val speed: Float,
    val durationMs: Long,
    val canSkipNext: Boolean,
    val canSkipPrevious: Boolean,
) {
    val key: String get() = "$packageName|$title|$artist|$album"

    fun positionAt(elapsedRealtime: Long): Long {
        val p = if (isPlaying) positionMs + ((elapsedRealtime - positionUpdatedAt) * speed).toLong() else positionMs
        return if (durationMs > 0) p.coerceIn(0, durationMs) else p.coerceAtLeast(0)
    }
}

/** Follows whichever app is playing, once the viewer has allowed access. */
class MediaRepository(private val context: Context, private val scope: CoroutineScope) {

    private val sessions = context.getSystemService(MediaSessionManager::class.java)
    private val listener = ComponentName(context, MediaListenerService::class.java)
    private val main = Handler(Looper.getMainLooper())

    private val _hasAccess = MutableStateFlow(false)
    val hasAccess: StateFlow<Boolean> = _hasAccess.asStateFlow()

    private val _nowPlaying = MutableStateFlow<NowPlaying?>(null)
    val nowPlaying: StateFlow<NowPlaying?> = _nowPlaying.asStateFlow()

    private var controller: MediaController? = null
    private var listening = false
    private var artKey: String? = null
    private var art: ProcessedArt? = null
    private var rawArtwork: Bitmap? = null

    private val sessionsChanged = MediaSessionManager.OnActiveSessionsChangedListener { list ->
        choose(list.orEmpty())
    }

    private val callback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) = publish()
        override fun onPlaybackStateChanged(state: PlaybackState?) = refreshSessions()
        override fun onSessionDestroyed() = refreshSessions()
    }

    /** Re-checks access and the active sessions. Safe to call often (on resume, on connect). */
    fun refresh() {
        main.post {
            val granted = NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
            _hasAccess.value = granted
            if (!granted) {
                stop()
                return@post
            }
            if (!listening) {
                listening = runCatching {
                    sessions.addOnActiveSessionsChangedListener(sessionsChanged, listener, main)
                }.isSuccess
            }
            refreshSessions()
        }
    }

    fun playPause() {
        val c = controller ?: return
        if (c.playbackState?.state == PlaybackState.STATE_PLAYING) c.transportControls.pause() else c.transportControls.play()
    }

    fun next() {
        controller?.transportControls?.skipToNext()
    }

    fun previous() {
        controller?.transportControls?.skipToPrevious()
    }

    /** Opens the playing app at its player, if it says where that is. */
    fun openSessionActivity(): Boolean {
        val intent = controller?.sessionActivity ?: return false
        return runCatching { intent.send() }.isSuccess
    }

    /** The current artwork as a bitmap, for saving the album to My Space. */
    fun currentArtwork(): Bitmap? = rawArtwork

    private fun stop() {
        if (listening) runCatching { sessions.removeOnActiveSessionsChangedListener(sessionsChanged) }
        listening = false
        controller?.unregisterCallback(callback)
        controller = null
        _nowPlaying.value = null
    }

    private fun refreshSessions() {
        val active = runCatching { sessions.getActiveSessions(listener) }.getOrDefault(emptyList())
        choose(active)
    }

    private fun choose(active: List<MediaController>) {
        val chosen = active.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: active.firstOrNull {
                it.metadata != null && it.playbackState?.state in setOf(PlaybackState.STATE_PAUSED, PlaybackState.STATE_BUFFERING)
            }
        if (chosen?.sessionToken != controller?.sessionToken) {
            controller?.unregisterCallback(callback)
            controller = chosen
            chosen?.registerCallback(callback, main)
        }
        publish()
    }

    private fun publish() {
        val c = controller
        val metadata = c?.metadata
        val state = c?.playbackState
        val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
        if (c == null || metadata == null || state == null || title.isNullOrBlank() ||
            state.state in setOf(PlaybackState.STATE_NONE, PlaybackState.STATE_STOPPED, PlaybackState.STATE_ERROR)
        ) {
            _nowPlaying.value = null
            return
        }
        val artist = metadata.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: metadata.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: metadata.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
            ?: ""
        val album = metadata.getString(MediaMetadata.METADATA_KEY_ALBUM) ?: ""
        val actions = state.actions
        val item = NowPlaying(
            packageName = c.packageName,
            appLabel = appLabel(c.packageName),
            title = title,
            artist = artist,
            album = album,
            artwork = null,
            backdrop = null,
            accent = DEFAULT_ACCENT,
            isPlaying = state.state == PlaybackState.STATE_PLAYING || state.state == PlaybackState.STATE_BUFFERING,
            positionMs = state.position,
            positionUpdatedAt = if (state.lastPositionUpdateTime > 0) state.lastPositionUpdateTime else SystemClock.elapsedRealtime(),
            speed = if (state.playbackSpeed > 0f) state.playbackSpeed else 1f,
            durationMs = metadata.getLong(MediaMetadata.METADATA_KEY_DURATION),
            canSkipNext = (actions and PlaybackState.ACTION_SKIP_TO_NEXT) != 0L,
            canSkipPrevious = (actions and PlaybackState.ACTION_SKIP_TO_PREVIOUS) != 0L,
        )
        if (item.key != artKey) {
            artKey = item.key
            art = null
            rawArtwork = null
            val key = item.key
            scope.launch { loadArt(key, metadata) }
        }
        val processed = art
        _nowPlaying.value = if (processed == null) item else item.copy(
            artwork = processed.artwork,
            backdrop = processed.backdrop,
            accent = processed.accent,
        )
    }

    private class ProcessedArt(val artwork: ImageBitmap, val backdrop: ImageBitmap, val accent: Color)

    private suspend fun loadArt(key: String, metadata: MediaMetadata) {
        val bitmap = withContext(Dispatchers.IO) {
            metadata.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                ?: metadata.getBitmap(MediaMetadata.METADATA_KEY_ART)
                ?: metadata.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
                ?: listOf(
                    MediaMetadata.METADATA_KEY_ALBUM_ART_URI,
                    MediaMetadata.METADATA_KEY_ART_URI,
                    MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI,
                ).firstNotNullOfOrNull { metadata.getString(it)?.takeIf(String::isNotBlank) }?.let { loadUri(it) }
        } ?: return
        val processed = withContext(Dispatchers.Default) { runCatching { process(bitmap) }.getOrNull() } ?: return
        withContext(Dispatchers.Main) {
            if (artKey == key) {
                art = processed.first
                rawArtwork = processed.second
                publish()
            }
        }
    }

    private suspend fun loadUri(uri: String): Bitmap? = runCatching {
        val request = ImageRequest.Builder(context).data(uri).size(720).allowHardware(false).build()
        (SingletonImageLoader.get(context).execute(request) as? SuccessResult)?.image?.toBitmap()
    }.getOrNull()

    private fun process(source: Bitmap): Pair<ProcessedArt, Bitmap> {
        val soft = if (source.config == Bitmap.Config.ARGB_8888) source else source.copy(Bitmap.Config.ARGB_8888, false)
        val maxSide = 720
        val longest = maxOf(soft.width, soft.height)
        val display = if (longest > maxSide) {
            val f = maxSide.toFloat() / longest
            soft.scale((soft.width * f).toInt().coerceAtLeast(1), (soft.height * f).toInt().coerceAtLeast(1), filter = true)
        } else {
            soft
        }
        // Backdrop: the square centre, shrunk to a few dozen pixels, saturated and blurred. Scaled
        // back up with bilinear filtering it becomes a soft field of the album's own colours.
        val side = min(display.width, display.height)
        val square = Bitmap.createBitmap(display, (display.width - side) / 2, (display.height - side) / 2, side, side)
        val n = 56
        val tiny = square.scale(n, n, filter = true)
        val pixels = IntArray(n * n).also { tiny.getPixels(it, 0, n, 0, 0, n, n) }
        val blurred = Blur.gaussian(ColorMath.scale(ColorMath.saturate(pixels, 1.3f), 0.86f), n, n, 5.5f)
        val backdrop = Bitmap.createBitmap(blurred, n, n, Bitmap.Config.ARGB_8888)
        val accent = ColorMath.averageColor(pixels)?.let { Color(it) } ?: DEFAULT_ACCENT
        return ProcessedArt(display.asImageBitmap(), backdrop.asImageBitmap(), accent) to display
    }

    private fun appLabel(packageName: String): String = runCatching {
        val pm = context.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(packageName, PackageManager.GET_META_DATA)).toString()
    }.getOrDefault(packageName)

    private companion object {
        val DEFAULT_ACCENT = Color(0xFF3A4A5E)
    }
}
