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

enum class Tab { PHOTOS, ALBUMS }

class GalleryVm(app: Application) : AndroidViewModel(app) {
    var items by mutableStateOf<List<Media>>(emptyList()); private set
    var loaded by mutableStateOf(false); private set
    var tab by mutableStateOf(Tab.PHOTOS)
    /** Open album (bucket id) while on the Albums tab. */
    var album by mutableStateOf<Long?>(null)
    /** Index into visible() of the photo open in the full-screen viewer. */
    var viewer by mutableStateOf<Int?>(null)
    var selected by mutableStateOf<Set<Long>>(emptySet())

    private var job: Job? = null

    fun visible(): List<Media> {
        val a = album
        return if (tab == Tab.ALBUMS && a != null) items.filter { it.bucketId == a } else items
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
            } ?: return@launch
            items = r
            loaded = true
            val ids = r.mapTo(HashSet()) { it.id }
            selected = selected.filter { it in ids }.toSet()
            if (visible().isEmpty()) {
                viewer = null
                album = null
            }
        }
    }
}
