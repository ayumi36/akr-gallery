package com.akirou.akrgallery

import android.net.Uri
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PhotoAlbum
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage

@Composable
fun Shell(vm: GalleryVm, list: List<Media>, onDelete: (List<Media>) -> Unit) {
    val ctx = LocalContext.current
    val albums = remember(vm.items) { albumsOf(vm.items) }
    val selecting = vm.selected.isNotEmpty()
    val openAlbum = if (vm.tab == Tab.ALBUMS) albums.firstOrNull { it.id == vm.album } else null

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopHeader(
                title = when {
                    selecting -> "${vm.selected.size} selected"
                    openAlbum != null -> openAlbum.name
                    vm.tab == Tab.ALBUMS -> "Albums"
                    else -> "Photos"
                },
                subtitle = when {
                    selecting -> null
                    vm.tab == Tab.ALBUMS && openAlbum == null -> "${albums.size} albums"
                    else -> "${list.size} items"
                },
                big = !selecting && openAlbum == null,
                showBack = !selecting && openAlbum != null,
                selecting = selecting,
                onBack = { vm.album = null },
                onClear = { vm.selected = emptySet() },
                onShare = { shareMedia(ctx, vm.selectedMedia()) },
                onDelete = { onDelete(vm.selectedMedia()) },
            )
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                NavigationBarItem(
                    selected = vm.tab == Tab.PHOTOS,
                    onClick = { vm.tab = Tab.PHOTOS; vm.album = null; vm.selected = emptySet() },
                    icon = { Icon(Icons.Rounded.PhotoLibrary, null) },
                    label = { Text("Photos") },
                )
                NavigationBarItem(
                    selected = vm.tab == Tab.ALBUMS,
                    onClick = { vm.tab = Tab.ALBUMS; vm.album = null; vm.selected = emptySet() },
                    icon = { Icon(Icons.Rounded.PhotoAlbum, null) },
                    label = { Text("Albums") },
                )
            }
        },
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad)) {
            when {
                !vm.loaded -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                vm.items.isEmpty() -> EmptyState()
                vm.tab == Tab.ALBUMS && openAlbum == null ->
                    AlbumGrid(albums) { vm.album = it.id }
                else -> MediaGrid(
                    list = list,
                    selected = vm.selected,
                    onOpen = { vm.viewer = it },
                    onToggle = { vm.toggle(it) },
                )
            }
        }
    }
}

@Composable
private fun TopHeader(
    title: String,
    subtitle: String?,
    big: Boolean,
    showBack: Boolean,
    selecting: Boolean,
    onBack: () -> Unit,
    onClear: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .height(68.dp)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when {
            selecting -> IconButton(onClear) { Icon(Icons.Rounded.Close, "Clear selection") }
            showBack -> IconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
        }
        Column(
            Modifier
                .weight(1f)
                .padding(start = if (selecting || showBack) 4.dp else 12.dp)
        ) {
            Text(
                title,
                style = if (big) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onBackground,
            )
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (selecting) {
            IconButton(onShare) { Icon(Icons.Rounded.Share, "Share") }
            IconButton(onDelete) { Icon(Icons.Rounded.Delete, "Delete") }
        }
    }
}

@Composable
private fun EmptyState() {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            Icons.Rounded.PhotoLibrary, null,
            Modifier.size(56.dp),
            tint = MaterialTheme.colorScheme.outline,
        )
        Text(
            "No photos or videos yet",
            Modifier.padding(top = 12.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private sealed interface Cell {
    data class Header(val label: String) : Cell
    data class Item(val m: Media, val index: Int) : Cell
}

private fun cellsOf(list: List<Media>): List<Cell> {
    val out = ArrayList<Cell>(list.size + 32)
    var last = ""
    list.forEachIndexed { i, m ->
        val label = dayLabel(m.dateMs)
        if (label != last) {
            out.add(Cell.Header(label))
            last = label
        }
        out.add(Cell.Item(m, i))
    }
    return out
}

@Composable
fun MediaGrid(
    list: List<Media>,
    selected: Set<Long>,
    onOpen: (Int) -> Unit,
    onToggle: (Long) -> Unit,
) {
    val cells = remember(list) { cellsOf(list) }
    val selecting = selected.isNotEmpty()
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        items(
            cells,
            key = {
                when (it) {
                    is Cell.Header -> "h:${it.label}"
                    is Cell.Item -> "m:${it.m.id}"
                }
            },
            span = { c -> if (c is Cell.Header) GridItemSpan(maxLineSpan) else GridItemSpan(1) },
            contentType = { it::class },
        ) { c ->
            when (c) {
                is Cell.Header -> Text(
                    c.label,
                    Modifier.padding(start = 14.dp, top = 16.dp, bottom = 6.dp),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                is Cell.Item -> Thumb(
                    m = c.m,
                    selected = c.m.id in selected,
                    selecting = selecting,
                    onClick = { if (selecting) onToggle(c.m.id) else onOpen(c.index) },
                    onLong = { onToggle(c.m.id) },
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Thumb(
    m: Media,
    selected: Boolean,
    selecting: Boolean,
    onClick: () -> Unit,
    onLong: () -> Unit,
) {
    val inset by animateDpAsState(if (selected) 10.dp else 0.dp, label = "inset")
    Box(
        Modifier
            .aspectRatio(1f)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .combinedClickable(onClick = onClick, onLongClick = onLong)
    ) {
        AsyncImage(
            model = m.uri,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .padding(inset)
                .clip(RoundedCornerShape(if (selected) 8.dp else 0.dp)),
        )
        if (m.isVideo) {
            Row(
                Modifier
                    .align(Alignment.BottomStart)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.PlayArrow, null, Modifier.size(14.dp), tint = Color.White)
                Text(fmtDuration(m.durationMs), color = Color.White, fontSize = 11.sp)
            }
        }
        if (selecting) {
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(if (selected) Color.White else Color.Black.copy(alpha = 0.25f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    null,
                    Modifier.size(22.dp),
                    tint = if (selected) MaterialTheme.colorScheme.primary else Color.White,
                )
            }
        }
    }
}

@Composable
private fun AlbumGrid(albums: List<Album>, onOpen: (Album) -> Unit) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        items(albums, key = { it.id }) { a ->
            Column(Modifier.clip(RoundedCornerShape(18.dp)).clickable { onOpen(a) }) {
                AsyncImage(
                    model = a.cover.uri,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                )
                Text(
                    a.name,
                    Modifier.padding(start = 4.dp, top = 8.dp),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    "${a.count}",
                    Modifier.padding(start = 4.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
