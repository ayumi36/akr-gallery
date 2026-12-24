package com.akirou.akrgallery

import android.app.Application
import android.content.Context
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Tab { PHOTOS, ALBUMS, FAVORITES }

/** Virtual albums on the Albums tab. Real MediaStore bucket ids are small hashes, so these never clash. */
const val ALBUM_ALL = Long.MIN_VALUE
const val ALBUM_VIDEOS = Long.MIN_VALUE + 1
const val ALBUM_OTHERS = Long.MIN_VALUE + 2
const val ALBUM_GIFS = Long.MIN_VALUE + 3
private val SPECIAL_ALBUMS = setOf(ALBUM_ALL, ALBUM_VIDEOS, ALBUM_OTHERS, ALBUM_GIFS)

private fun matches(m: Media, s: String, days: DayLabeler, tags: String): Boolean {
    val kind = if (m.isVideo) "video" else "photo"
    val all = "${m.name} ${m.bucket} $kind ${days.label(m.dateMs)} $tags".lowercase()
    // Every word must appear somewhere, in any order: "purple dress".
    return s.split(' ').all { it.isEmpty() || it in all }
}

class GalleryVm(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("gallery", Context.MODE_PRIVATE)
    /** Favorite ids. Kept inside this app, not in the system Favorites. */
    var favs by mutableStateOf(
        prefs.getStringSet("favs", emptySet()).orEmpty().mapNotNull { it.toLongOrNull() }.toSet()
    ); private set
    var items by mutableStateOf<List<Media>>(emptyList()); private set
    var loaded by mutableStateOf(false); private set
    var tab by mutableStateOf(Tab.PHOTOS)
    /** Open album (bucket id) while on the Albums tab. */
    var album by mutableStateOf<Long?>(null)
    /** True while an album opened from the Others page is showing, so Back returns there. */
    private var fromOthers = false
    /** Index into visible() of the photo open in the full-screen viewer. */
    var viewer by mutableStateOf<Int?>(null)
    var selected by mutableStateOf<Set<Long>>(emptySet())
    var query by mutableStateOf("")
    /** Bumped as indexing progresses so search results refresh. */
    var indexed by mutableIntStateOf(0); private set

    private val smart by lazy { SmartIndex(getApplication<Application>()) }
    private var indexJob: Job? = null
    private var job: Job? = null

    /** CLIP vector of the current query, tagged with the query it belongs to. */
    private var queryVec by mutableStateOf<Pair<String, FloatArray>?>(null)

    init {
        viewModelScope.launch {
            snapshotFlow { query.trim().lowercase() }.collectLatest { s ->
                if (s.length < 3) return@collectLatest
                delay(400)
                val v = withContext(Dispatchers.Default) {
                    runCatching { smart.clip.sentence("a photo of $s") }.getOrNull()
                } ?: return@collectLatest
                queryVec = s to v
                indexed++
            }
        }
    }

    fun openAlbum(id: Long, fromOthers: Boolean = false) {
        this.fromOthers = fromOthers
        album = id
    }

    fun closeAlbum() {
        if (fromOthers) {
            fromOthers = false
            album = ALBUM_OTHERS
        } else {
            album = null
        }
    }

    fun visible(): List<Media> {
        val a = album
        val base = when {
            tab == Tab.FAVORITES -> items.filter { isFav(it) }
            tab == Tab.ALBUMS && a == ALBUM_ALL -> items
            tab == Tab.ALBUMS && a == ALBUM_VIDEOS -> items.filter { it.isVideo }
            tab == Tab.ALBUMS && a == ALBUM_GIFS -> items.filter { it.mime == "image/gif" }
            tab == Tab.ALBUMS && a == ALBUM_OTHERS -> emptyList()
            tab == Tab.ALBUMS && a != null -> items.filter { it.bucketId == a }
            else -> items
        }
        if (query.isBlank()) return base
        val s = query.trim().lowercase()
        val days = DayLabeler()
        val q = queryVec?.takeIf { it.first == s }?.second
        val scores = if (q != null) base.associate { it.id to smart.score(it, q) } else emptyMap()
        // Keep what is close to the best match; the floor drops unrelated photos.
        val best = scores.values.maxOrNull() ?: 0f
        val mean = if (scores.isEmpty()) 0f else scores.values.sum() / scores.size
        var spread = 0f
        for (v in scores.values) spread += (v - mean) * (v - mean)
        spread = if (scores.isEmpty()) 0f else kotlin.math.sqrt(spread / scores.size)
        // CLIP scores sit close together: ask for near the best AND clearly above this library's average.
        val cut = maxOf(0.23f, best - 0.03f, minOf(mean + 1.2f * spread, best))
        return base.filter { matches(it, s, days, smart.tagsOf(it)) || (scores[it.id] ?: 0f) >= cut }
    }

    private fun startIndexing(list: List<Media>) {
        val old = indexJob
        indexJob = viewModelScope.launch {
            old?.cancelAndJoin()
            withContext(Dispatchers.Default) {
                smart.index(list) { viewModelScope.launch { indexed++ } }
            }
        }
    }

    /** System Favorites on Android 11+, an in-app list on older versions. */
    fun isFav(m: Media): Boolean = if (Build.VERSION.SDK_INT >= 30) m.favorite else m.id in favs

    fun toggleFav(id: Long) {
        favs = if (id in favs) favs - id else favs + id
        prefs.edit().putStringSet("favs", favs.mapTo(HashSet()) { it.toString() }).apply()
    }

    fun selectedMedia(): List<Media> = items.filter { it.id in selected }

    fun toggle(id: Long) {
        selected = if (id in selected) selected - id else selected + id
    }

    fun refresh() {
        job?.cancel()
        job = viewModelScope.launch {
            val r = withContext(Dispatchers.IO) {
                runCatching { MediaRepo.load(getApplication()) }.getOrNull()
            }
            if (r == null) {
                loaded = true
                return@launch
            }
            loaded = true
            // Every resume re-queries; an unchanged library must not rebuild the whole grid.
            if (r == items) return@launch
            items = r
            startIndexing(r)
            val ids = r.mapTo(HashSet()) { it.id }
            selected = selected.filter { it in ids }.toSet()
            val a = album
            if (a != null && a !in SPECIAL_ALBUMS && r.none { it.bucketId == a }) album = null
            if (visible().isEmpty()) viewer = null
        }
    }
}
