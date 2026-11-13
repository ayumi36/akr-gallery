package com.akirou.akrgallery

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Tab { PHOTOS, ALBUMS, VIDEOS }

private fun matches(m: Media, s: String, days: DayLabeler): Boolean {
    if (m.name.contains(s, ignoreCase = true) || m.bucket.contains(s, ignoreCase = true)) return true
    if ((if (m.isVideo) "video" else "photo").contains(s)) return true
    return days.label(m.dateMs).contains(s, ignoreCase = true)
}

class GalleryVm(app: Application) : AndroidViewModel(app) {
    var items by mutableStateOf<List<Media>>(emptyList()); private set
    var loaded by mutableStateOf(false); private set
    var tab by mutableStateOf(Tab.PHOTOS)
    /** Open album (bucket id) while on the Albums tab. */
    var album by mutableStateOf<Long?>(null)
    /** Index into visible() of the photo open in the full-screen viewer. */
    var viewer by mutableStateOf<Int?>(null)
    var selected by mutableStateOf<Set<Long>>(emptySet())
    var query by mutableStateOf("")

    private var job: Job? = null

    fun visible(): List<Media> {
        val a = album
        val base = when {
            tab == Tab.VIDEOS -> items.filter { it.isVideo }
            tab == Tab.ALBUMS && a != null -> items.filter { it.bucketId == a }
            else -> items
        }
        if (query.isBlank()) return base
        val s = query.trim().lowercase()
        val days = DayLabeler()
        return base.filter { matches(it, s, days) }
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
            val ids = r.mapTo(HashSet()) { it.id }
            selected = selected.filter { it in ids }.toSet()
            val a = album
            if (a != null && r.none { it.bucketId == a }) album = null
            if (visible().isEmpty()) viewer = null
        }
    }
}
