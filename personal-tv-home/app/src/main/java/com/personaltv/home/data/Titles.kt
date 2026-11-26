package com.personaltv.home.data

import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.graphics.Bitmap
import android.media.tv.TvContract
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/** A show, film, album or anything else an app can open: what Discover lists and My Space keeps. */
@Immutable
data class TitleItem(
    val id: String,
    val title: String,
    val subtitle: String? = null,
    val imageUri: String? = null,
    /** Width / height of [imageUri]; below 1 is a portrait poster. */
    val imageAspect: Float = 16f / 9f,
    /** An `intent:` URI that opens the title in its app. */
    val intentUri: String? = null,
    val packageName: String,
    /** Watched fraction for Continue Watching. */
    val progress: Float? = null,
    val savedAt: Long = 0L,
)

@Immutable
data class TitleCollection(val id: String, val name: String, val titleIds: List<String>)

@Immutable
data class Library(
    val saved: List<TitleItem> = emptyList(),
    val collections: List<TitleCollection> = emptyList(),
    val loaded: Boolean = false,
) {
    fun isSaved(id: String) = saved.any { it.id == id }
    fun titles(collection: TitleCollection): List<TitleItem> {
        val byId = saved.associateBy { it.id }
        return collection.titleIds.mapNotNull { byId[it] }
    }
}

/** My Space: saved titles and collections, kept in a small JSON file. */
class LibraryRepository(context: Context, private val scope: CoroutineScope) {

    private val file = File(context.filesDir, "library.json")
    private val artDir = File(context.filesDir, "library_art")
    private val mutex = Mutex()
    private val _library = MutableStateFlow(Library())
    val library: StateFlow<Library> = _library.asStateFlow()

    init {
        scope.launch(Dispatchers.IO) { mutex.withLock { _library.value = read() } }
    }

    fun save(item: TitleItem) = mutate { lib ->
        if (lib.isSaved(item.id)) lib else lib.copy(saved = listOf(item.copy(savedAt = System.currentTimeMillis(), progress = null)) + lib.saved)
    }

    fun remove(id: String) {
        mutate { lib ->
            lib.copy(
                saved = lib.saved.filterNot { it.id == id },
                collections = lib.collections.map { it.copy(titleIds = it.titleIds - id) },
            )
        }
        scope.launch(Dispatchers.IO) { File(artDir, "${safeName(id)}.jpg").delete() }
    }

    /** Creates a collection, optionally saving [first] into it straight away. Returns its id. */
    fun createCollection(name: String, first: TitleItem?): String {
        val id = UUID.randomUUID().toString()
        mutate { lib ->
            val withTitle = if (first != null && !lib.isSaved(first.id)) {
                lib.copy(saved = listOf(first.copy(savedAt = System.currentTimeMillis(), progress = null)) + lib.saved)
            } else {
                lib
            }
            withTitle.copy(collections = withTitle.collections + TitleCollection(id, name.trim(), listOfNotNull(first?.id)))
        }
        return id
    }

    fun deleteCollection(id: String) = mutate { lib -> lib.copy(collections = lib.collections.filterNot { it.id == id }) }

    fun addToCollection(collectionId: String, item: TitleItem) = mutate { lib ->
        val saved = if (lib.isSaved(item.id)) lib.saved else listOf(item.copy(savedAt = System.currentTimeMillis(), progress = null)) + lib.saved
        lib.copy(
            saved = saved,
            collections = lib.collections.map { c ->
                if (c.id == collectionId && item.id !in c.titleIds) c.copy(titleIds = c.titleIds + item.id) else c
            },
        )
    }

    fun removeFromCollection(collectionId: String, titleId: String) = mutate { lib ->
        lib.copy(collections = lib.collections.map { c -> if (c.id == collectionId) c.copy(titleIds = c.titleIds - titleId) else c })
    }

    /** Stores artwork that only exists in memory (album art) so a saved title keeps its picture. */
    suspend fun storeArtwork(id: String, bitmap: Bitmap): String? = withContext(Dispatchers.IO) {
        runCatching {
            artDir.mkdirs()
            val out = File(artDir, "${safeName(id)}.jpg")
            out.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 88, it) }
            Uri.fromFile(out).toString()
        }.getOrNull()
    }

    private fun mutate(block: (Library) -> Library) {
        scope.launch(Dispatchers.IO) {
            mutex.withLock {
                val next = block(_library.value).copy(loaded = true)
                _library.value = next
                runCatching { write(next) }
            }
        }
    }

    private fun safeName(id: String) = id.replace(Regex("[^A-Za-z0-9._-]"), "_").take(80)

    private fun read(): Library = runCatching {
        if (!file.exists()) return@runCatching Library(loaded = true)
        val json = JSONObject(file.readText())
        val saved = json.optJSONArray("saved") ?: JSONArray()
        val collections = json.optJSONArray("collections") ?: JSONArray()
        Library(
            saved = (0 until saved.length()).map { i ->
                val o = saved.getJSONObject(i)
                TitleItem(
                    id = o.getString("id"),
                    title = o.getString("title"),
                    subtitle = o.optString("subtitle").ifEmpty { null },
                    imageUri = o.optString("image").ifEmpty { null },
                    imageAspect = o.optDouble("aspect", 16.0 / 9.0).toFloat(),
                    intentUri = o.optString("intent").ifEmpty { null },
                    packageName = o.getString("package"),
                    savedAt = o.optLong("savedAt"),
                )
            },
            collections = (0 until collections.length()).map { i ->
                val o = collections.getJSONObject(i)
                val ids = o.optJSONArray("titles") ?: JSONArray()
                TitleCollection(o.getString("id"), o.getString("name"), (0 until ids.length()).map { ids.getString(it) })
            },
            loaded = true,
        )
    }.getOrDefault(Library(loaded = true))

    private fun write(library: Library) {
        val json = JSONObject()
        json.put("saved", JSONArray().apply {
            library.saved.forEach { t ->
                put(JSONObject().apply {
                    put("id", t.id)
                    put("title", t.title)
                    put("subtitle", t.subtitle ?: "")
                    put("image", t.imageUri ?: "")
                    put("aspect", t.imageAspect.toDouble())
                    put("intent", t.intentUri ?: "")
                    put("package", t.packageName)
                    put("savedAt", t.savedAt)
                })
            }
        })
        json.put("collections", JSONArray().apply {
            library.collections.forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id)
                    put("name", c.name)
                    put("titles", JSONArray(c.titleIds))
                })
            }
        })
        val tmp = File(file.parentFile, "library.json.tmp")
        tmp.writeText(json.toString())
        tmp.renameTo(file)
    }
}

data class ProgramRow(val id: String, val title: String, val packageName: String, val titles: List<TitleItem>)

data class ProgramsState(
    val permissionGranted: Boolean = false,
    val continueWatching: List<TitleItem> = emptyList(),
    val rows: List<ProgramRow> = emptyList(),
    val loaded: Boolean = false,
)

/**
 * Titles that apps publish to the TV: Watch Next ("Continue watching") and their preview
 * channels. Reading them needs the TV listings permission; if the platform still keeps them
 * private to the home screen app, Discover simply shows its other sections.
 */
class ProgramsRepository(private val context: Context) {

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, PERMISSION) == PackageManager.PERMISSION_GRANTED

    suspend fun load(appLabels: Map<String, String>): ProgramsState = withContext(Dispatchers.IO) {
        if (!hasPermission()) return@withContext ProgramsState(permissionGranted = false, loaded = true)
        ProgramsState(
            permissionGranted = true,
            continueWatching = runCatching { watchNext() }.getOrDefault(emptyList()),
            rows = runCatching { previewRows(appLabels) }.getOrDefault(emptyList()),
            loaded = true,
        )
    }

    private fun watchNext(): List<TitleItem> {
        val out = mutableListOf<TitleItem>()
        context.contentResolver.query(TvContract.WatchNextPrograms.CONTENT_URI, null, null, null, null)?.use { c ->
            while (c.moveToNext()) {
                val item = c.toTitle("wn") ?: continue
                out += item.copy(savedAt = c.long("last_engagement_time_utc_millis") ?: 0L)
            }
        }
        return out.sortedByDescending { it.savedAt }.take(20).map { it.copy(savedAt = 0L) }
    }

    private fun previewRows(appLabels: Map<String, String>): List<ProgramRow> {
        data class Channel(val id: Long, val name: String, val packageName: String)
        val channels = mutableMapOf<Long, Channel>()
        context.contentResolver.query(TvContract.Channels.CONTENT_URI, null, null, null, null)?.use { c ->
            while (c.moveToNext()) {
                val id = c.long("_id") ?: continue
                if (c.string("type") != TvContract.Channels.TYPE_PREVIEW) continue
                if ((c.long("browsable") ?: 1L) == 0L) continue
                val pkg = c.string("package_name") ?: continue
                channels[id] = Channel(id, c.string("display_name") ?: appLabels[pkg] ?: pkg, pkg)
            }
        }
        if (channels.isEmpty()) return emptyList()
        val grouped = linkedMapOf<Long, MutableList<TitleItem>>()
        context.contentResolver.query(TvContract.PreviewPrograms.CONTENT_URI, null, null, null, null)?.use { c ->
            while (c.moveToNext()) {
                val channelId = c.long("channel_id") ?: continue
                if (channelId !in channels) continue
                if ((c.long("browsable") ?: 1L) == 0L) continue
                val list = grouped.getOrPut(channelId) { mutableListOf() }
                if (list.size < 14) c.toTitle("pp")?.let { list += it }
            }
        }
        return grouped.entries
            .filter { it.value.isNotEmpty() }
            .take(6)
            .map { (id, titles) ->
                val channel = channels.getValue(id)
                val app = appLabels[channel.packageName]
                val title = if (app != null && !channel.name.contains(app, ignoreCase = true)) "${channel.name} · $app" else channel.name
                ProgramRow("ch:$id", title, channel.packageName, titles)
            }
    }

    private fun Cursor.toTitle(prefix: String): TitleItem? {
        val id = long("_id") ?: return null
        val pkg = string("package_name") ?: return null
        val title = string("title") ?: return null
        val episode = string("episode_title")
        val season = string("season_display_number")
        val number = string("episode_display_number")
        val subtitle = when {
            season != null && number != null && episode != null -> "S$season E$number · $episode"
            episode != null -> episode
            else -> null
        }
        val duration = long("duration_millis") ?: 0L
        val position = long("last_playback_position_millis") ?: 0L
        return TitleItem(
            id = "$prefix:$pkg:$id",
            title = title,
            subtitle = subtitle,
            imageUri = string("poster_art_uri") ?: string("thumbnail_uri"),
            imageAspect = aspectFor(long("poster_art_aspect_ratio")?.toInt()),
            intentUri = string("intent_uri"),
            packageName = pkg,
            progress = if (duration > 0 && position > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else null,
        )
    }

    private fun aspectFor(code: Int?): Float = when (code) {
        1 -> 3f / 2f
        2 -> 4f / 3f
        3 -> 1f
        4 -> 2f / 3f
        5 -> 1f / 1.441f
        else -> 16f / 9f
    }

    private fun Cursor.string(column: String): String? {
        val i = getColumnIndex(column)
        return if (i < 0 || isNull(i)) null else getString(i)?.takeIf { it.isNotBlank() }
    }

    private fun Cursor.long(column: String): Long? {
        val i = getColumnIndex(column)
        return if (i < 0 || isNull(i)) null else getLong(i)
    }

    companion object {
        const val PERMISSION = "com.android.providers.tv.permission.READ_EPG_DATA"
    }
}
