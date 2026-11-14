package com.akirou.akrgallery

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Gif
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PhotoAlbum
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

private val HEADER_H = 68.dp
private val NAV_H = 60.dp
private val NAV_W = 300.dp
private val NAV_GAP = 20.dp
private val PlaceholderGray = Color(0xFF8E8E93)

/** 52dp white circle with the header's soft lavender shadow (used by the 3-dots menu and the back button). */
@Composable
private fun Modifier.headerCircle(): Modifier {
    val cs = MaterialTheme.colorScheme
    return this
        .size(52.dp)
        .shadow(12.dp, CircleShape, ambientColor = cs.primary.copy(alpha = 0.25f), spotColor = cs.primary.copy(alpha = 0.35f))
        .clip(CircleShape)
        .background(cs.surface.copy(alpha = 0.97f))
}

@Composable
fun Shell(
    vm: GalleryVm,
    list: List<Media>,
    gridState: LazyGridState,
    onOpen: (Int) -> Unit,
    onDelete: (List<Media>) -> Unit,
) {
    val ctx = LocalContext.current
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val swipeStart = with(density) { 72.dp.toPx() }
    val swipeEnter = with(density) { 56.dp.toPx() }
    var dragX by remember { mutableFloatStateOf(0f) }
    val switchTab: (Tab) -> Unit = { t ->
        vm.tab = t
        vm.album = null
        vm.selected = emptySet()
    }
    val albums = remember(vm.items) { albumsOf(vm.items) }
    val layout = remember(vm.items, albums) { albumsLayout(vm.items, albums) }
    val q = vm.query.trim()
    val shownAlbums = remember(albums, q) {
        if (q.isEmpty()) albums else albums.filter { it.name.contains(q, ignoreCase = true) }
    }
    val selecting = vm.selected.isNotEmpty()
    val openName: String? = if (vm.tab != Tab.ALBUMS) null else when (val id = vm.album) {
        null -> null
        ALBUM_ALL -> "All"
        ALBUM_VIDEOS -> "Videos"
        ALBUM_GIFS -> "GIF"
        ALBUM_OTHERS -> "Others"
        else -> albums.firstOrNull { it.id == id }?.name
    }
    val inOthers = vm.tab == Tab.ALBUMS && vm.album == ALBUM_OTHERS

    LaunchedEffect(vm.tab, vm.album) { gridState.scrollToItem(0) }

    BackHandler(enabled = vm.query.isNotEmpty() && !selecting && vm.viewer == null) {
        vm.query = ""
        focus.clearFocus()
    }

    val topPad = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + HEADER_H
    val bottomPad = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() +
        NAV_GAP + NAV_H + NAV_GAP

    val albumPad = PaddingValues(start = 16.dp, end = 16.dp, top = topPad + 8.dp, bottom = bottomPad)

    val placeholder = when {
        openName != null -> "Search in $openName"
        vm.tab == Tab.ALBUMS -> "Search albums"
        vm.tab == Tab.FAVORITES -> "Search favorites"
        else -> "Search photos"
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(selecting, vm.tab) {
                    if (selecting) return@pointerInput
                    var total = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { total = 0f },
                        onDragCancel = { scope.launch { animate(dragX, 0f) { v, _ -> dragX = v } } },
                        onDragEnd = {
                            val dir = if (total <= -swipeStart) 1 else if (total >= swipeStart) -1 else 0
                            val target = Tab.entries.getOrNull(vm.tab.ordinal + dir)
                            scope.launch {
                                if (dir != 0 && target != null) {
                                    switchTab(target)
                                    dragX = dir * swipeEnter
                                }
                                animate(dragX, 0f, animationSpec = spring(stiffness = 500f)) { v, _ -> dragX = v }
                            }
                        },
                        onHorizontalDrag = { change, dx ->
                            change.consume()
                            total += dx
                            dragX = total * 0.3f
                        },
                    )
                }
                .graphicsLayer { translationX = dragX },
        ) {
            when {
                !vm.loaded -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                vm.items.isEmpty() -> EmptyState("No photos or videos yet")
                inOthers -> AlbumGrid(
                    albums = layout.others,
                    state = gridState,
                    padding = albumPad,
                    onOpen = { vm.openAlbum(it, fromOthers = true) },
                )
                vm.tab == Tab.ALBUMS && openName == null ->
                    if (q.isNotEmpty()) {
                        if (shownAlbums.isEmpty()) EmptyState("No albums match")
                        else AlbumGrid(
                            albums = shownAlbums,
                            state = gridState,
                            padding = albumPad,
                            onOpen = { vm.openAlbum(it) },
                        )
                    } else AlbumsHome(
                        layout = layout,
                        state = gridState,
                        padding = albumPad,
                        onOpen = { vm.openAlbum(it) },
                    )
                list.isEmpty() -> EmptyState(
                    when {
                        q.isNotEmpty() -> "No results for “$q”"
                        vm.tab == Tab.FAVORITES -> "No favorites yet"
                        else -> "Nothing here yet"
                    }
                )
                else -> MediaGrid(
                    list = list,
                    selected = vm.selected,
                    state = gridState,
                    padding = PaddingValues(top = topPad, bottom = bottomPad),
                    onOpen = onOpen,
                    onToggle = { vm.toggle(it) },
                )
            }
        }

        Box(Modifier.align(Alignment.TopCenter)) {
            if (selecting) {
                SelectionHeader(
                    count = vm.selected.size,
                    onClear = { vm.selected = emptySet() },
                    onShare = { shareMedia(ctx, vm.selectedMedia()) },
                    onDelete = { onDelete(vm.selectedMedia()) },
                )
            } else {
                SearchHeader(
                    query = vm.query,
                    onQuery = { vm.query = it },
                    placeholder = placeholder,
                    showBack = openName != null,
                    focus = focus,
                    onBack = { vm.closeAlbum() },
                    onSelectAll = { vm.selected = list.map { it.id }.toSet() },
                    onRefresh = { vm.refresh() },
                    onSettings = { openAppSettings(ctx) },
                )
            }
        }

        FloatingNav(
            tab = vm.tab,
            onTab = switchTab,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = NAV_GAP),
        )
    }
}

/** Screen-space bounds of media item [mediaIndex]'s tile, or null if it is not on screen. */
fun tileBounds(state: LazyGridState, list: List<Media>, mediaIndex: Int): Rect? {
    val id = list.getOrNull(mediaIndex)?.id ?: return null
    val key = "m:$id"
    val info = state.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key } ?: return null
    val o = info.offset
    // Item offsets are measured from the start of the content area, i.e. below the top content padding.
    val top = (o.y + state.layoutInfo.beforeContentPadding).toFloat()
    return Rect(o.x.toFloat(), top, (o.x + info.size.width).toFloat(), top + info.size.height)
}

/** Scrolls the grid (no animation) so the tile of [mediaIndex] is on screen. */
suspend fun revealTile(state: LazyGridState, list: List<Media>, mediaIndex: Int) {
    if (tileBounds(state, list, mediaIndex) != null) return
    val cell = cellsOf(list).indexOfFirst { it is Cell.Item && it.index == mediaIndex }
    if (cell >= 0) state.scrollToItem(cell)
}

@Composable
private fun SearchHeader(
    query: String,
    onQuery: (String) -> Unit,
    placeholder: String,
    showBack: Boolean,
    focus: FocusManager,
    onBack: () -> Unit,
    onSelectAll: () -> Unit,
    onRefresh: () -> Unit,
    onSettings: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val pill = RoundedCornerShape(28.dp)
    var menu by remember { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color.Black.copy(alpha = 0.04f), Color.Black.copy(alpha = 0f))
                )
            )
            .statusBarsPadding()
            .height(HEADER_H)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showBack) {
            Box(Modifier.padding(end = 10.dp).headerCircle(), contentAlignment = Alignment.Center) {
                IconButton(onBack, Modifier.size(52.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = cs.onSurfaceVariant)
                }
            }
        }
        Row(
            Modifier
                .weight(1f)
                .height(52.dp)
                .shadow(12.dp, pill, ambientColor = cs.primary.copy(alpha = 0.25f), spotColor = cs.primary.copy(alpha = 0.35f))
                .clip(pill)
                .background(cs.surface.copy(alpha = 0.97f))
                .padding(start = 18.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Search, null, Modifier.size(22.dp), tint = cs.onSurfaceVariant)
            Box(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                BasicTextField(
                    value = query,
                    onValueChange = onQuery,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = cs.onSurface),
                    cursorBrush = SolidColor(cs.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (query.isEmpty()) {
                    Text(
                        placeholder,
                        style = MaterialTheme.typography.bodyLarge,
                        color = PlaceholderGray,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (query.isNotEmpty()) {
                IconButton({ onQuery("") }, Modifier.size(36.dp)) {
                    Icon(Icons.Rounded.Close, "Clear", Modifier.size(18.dp), tint = cs.onSurfaceVariant)
                }
            }
        }
        Box(Modifier.padding(start = 10.dp).headerCircle(), contentAlignment = Alignment.Center) {
            IconButton({ menu = true }, Modifier.size(52.dp)) {
                Icon(Icons.Rounded.MoreVert, "More", tint = cs.onSurfaceVariant)
            }
            DropdownMenu(
                expanded = menu,
                onDismissRequest = { menu = false },
                offset = DpOffset(0.dp, 8.dp),
                shape = RoundedCornerShape(22.dp),
                containerColor = cs.surface,
                tonalElevation = 0.dp,
                shadowElevation = 12.dp,
                border = BorderStroke(1.dp, cs.outlineVariant),
            ) {
                MenuRow(Icons.Rounded.SelectAll, "Select all") { menu = false; onSelectAll() }
                MenuRow(Icons.Rounded.Refresh, "Refresh") { menu = false; onRefresh() }
                MenuRow(Icons.Rounded.Settings, "App settings") { menu = false; onSettings() }
            }
        }
    }
}

@Composable
private fun MenuRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label, fontWeight = FontWeight.Medium) },
        leadingIcon = { Icon(icon, null, tint = MaterialTheme.colorScheme.primary) },
        onClick = onClick,
        modifier = Modifier.padding(horizontal = 6.dp).clip(RoundedCornerShape(14.dp)),
    )
}

@Composable
private fun SelectionHeader(count: Int, onClear: () -> Unit, onShare: () -> Unit, onDelete: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .height(HEADER_H)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClear) { Icon(Icons.Rounded.Close, "Clear selection") }
        Text(
            "$count selected",
            Modifier.weight(1f).padding(start = 4.dp),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
        )
        IconButton(onShare) { Icon(Icons.Rounded.Share, "Share") }
        IconButton(onDelete) { Icon(Icons.Rounded.Delete, "Delete") }
    }
}

/** 300 x 60 floating pill, 3 items. */
@Composable
private fun FloatingNav(tab: Tab, onTab: (Tab) -> Unit, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(NAV_H / 2)
    val itemW = (NAV_W - 12.dp) / 3
    val slide by animateDpAsState(itemW * tab.ordinal, spring(dampingRatio = 0.8f, stiffness = 380f), label = "navslide")
    Box(
        modifier
            .width(NAV_W)
            .height(NAV_H)
            .shadow(14.dp, shape, ambientColor = cs.primary.copy(alpha = 0.3f), spotColor = cs.primary.copy(alpha = 0.4f))
            .clip(shape)
            .background(cs.surface)
            .padding(6.dp),
    ) {
        // Soft accent pill that slides to the active tab.
        Box(
            Modifier
                .offset(x = slide)
                .width(itemW)
                .fillMaxHeight()
                .clip(RoundedCornerShape(24.dp))
                .background(cs.primary)
        )
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            NavItem(Icons.Rounded.PhotoLibrary, "Photos", tab == Tab.PHOTOS, Modifier.weight(1f)) { onTab(Tab.PHOTOS) }
            NavItem(Icons.Rounded.PhotoAlbum, "Albums", tab == Tab.ALBUMS, Modifier.weight(1f)) { onTab(Tab.ALBUMS) }
            NavItem(Icons.Rounded.Favorite, "Favorites", tab == Tab.FAVORITES, Modifier.weight(1f)) { onTab(Tab.FAVORITES) }
        }
    }
}

@Composable
private fun NavItem(icon: ImageVector, label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val fg = if (selected) Color.White else cs.onSurfaceVariant
    Column(
        modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(24.dp))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, label, Modifier.size(26.dp), tint = fg)
    }
}

@Composable
private fun EmptyState(message: String) {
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
            message,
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
    val days = DayLabeler()
    var last = ""
    list.forEachIndexed { i, m ->
        val label = days.label(m.dateMs)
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
    state: LazyGridState,
    padding: PaddingValues,
    onOpen: (Int) -> Unit,
    onToggle: (Long) -> Unit,
) {
    val ctx = LocalContext.current
    val cells = remember(list) { cellsOf(list) }
    val px = remember { thumbPx(ctx) }
    val selecting = selected.isNotEmpty()
    LazyVerticalGrid(
        columns = GridCells.Fixed(4),
        state = state,
        modifier = Modifier.fillMaxSize(),
        contentPadding = padding,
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
                    px = px,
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
    px: Int,
    selected: Boolean,
    selecting: Boolean,
    onClick: () -> Unit,
    onLong: () -> Unit,
) {
    val inset by animateDpAsState(if (selected) 8.dp else 0.dp, label = "inset")
    Box(
        Modifier
            .aspectRatio(1f)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .combinedClickable(onClick = onClick, onLongClick = onLong)
    ) {
        AsyncImage(
            model = remember(m.id, px) { ThumbKey(m.uri, px) },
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
                    .padding(4.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 4.dp, vertical = 1.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.PlayArrow, null, Modifier.size(12.dp), tint = Color.White)
                Text(fmtDuration(m.durationMs), color = Color.White, fontSize = 10.sp)
            }
        }
        if (selecting) {
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .padding(4.dp)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(if (selected) Color.White else Color.Black.copy(alpha = 0.25f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    null,
                    Modifier.size(20.dp),
                    tint = if (selected) MaterialTheme.colorScheme.primary else Color.White,
                )
            }
        }
    }
}

/** Oppo-style Albums page: pinned albums, "More albums", an Others bucket, then media types. */
private class AlbumsLayout(
    val pinned: List<Album>,
    val more: List<Album>,
    val others: List<Album>,
    val gifs: Int,
)

private const val MORE_MAX = 6

private fun albumsLayout(items: List<Media>, albums: List<Album>): AlbumsLayout {
    val pinned = ArrayList<Album>()
    items.firstOrNull()?.let { pinned += Album(ALBUM_ALL, "All", it, items.size) }
    albums.firstOrNull { it.name.equals("Camera", ignoreCase = true) }?.let { pinned += it }
    val vids = items.filter { it.isVideo }
    vids.firstOrNull()?.let { pinned += Album(ALBUM_VIDEOS, "Videos", it, vids.size) }
    albums.firstOrNull { it.name.equals("Screenshots", ignoreCase = true) }?.let { pinned += it }
    val rest = albums.filter { a -> pinned.none { it.id == a.id } }
    var more = rest.take(MORE_MAX)
    val others = rest.drop(MORE_MAX)
    // A lone leftover album is shown directly instead of an Others bucket.
    if (others.size == 1) return AlbumsLayout(pinned, more + others, emptyList(), items.count { it.mime == "image/gif" })
    return AlbumsLayout(pinned, more, others, items.count { it.mime == "image/gif" })
}

@Composable
private fun AlbumsHome(
    layout: AlbumsLayout,
    state: LazyGridState,
    padding: PaddingValues,
    onOpen: (Long) -> Unit,
) {
    val full = { _: Any -> GridItemSpan(3) }
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        state = state,
        modifier = Modifier.fillMaxSize(),
        contentPadding = padding,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        items(layout.pinned, key = { "p:${it.id}" }) { a -> AlbumTile(a, onOpen) }
        if (layout.more.isNotEmpty() || layout.others.isNotEmpty()) {
            item(key = "more-h", span = { GridItemSpan(maxLineSpan) }) { SectionTitle("More albums") }
        }
        items(layout.more, key = { "a:${it.id}" }) { a -> AlbumTile(a, onOpen) }
        if (layout.others.isNotEmpty()) {
            item(key = "others") { OthersTile(layout.others) { onOpen(ALBUM_OTHERS) } }
        }
        if (layout.gifs > 0) {
            item(key = "types-h", span = { GridItemSpan(maxLineSpan) }) { SectionTitle("Media types") }
            item(key = "type-gif", span = { GridItemSpan(maxLineSpan) }) {
                TypeRow(Icons.Rounded.Gif, "GIF", layout.gifs) { onOpen(ALBUM_GIFS) }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        Modifier.padding(start = 4.dp, top = 12.dp),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onBackground,
    )
}

@Composable
private fun AlbumTile(a: Album, onOpen: (Long) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(22.dp)
    Column(Modifier.clip(RoundedCornerShape(10.dp)).clickable { onOpen(a.id) }) {
        AsyncImage(
            model = remember(a.cover.id) { ThumbKey(a.cover.uri, 512) },
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(shape)
                .background(cs.surfaceVariant)
                .border(1.dp, cs.outlineVariant, shape),
        )
        Text(
            a.name,
            Modifier.padding(start = 6.dp, top = 8.dp),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = cs.onBackground,
        )
        Text(
            "${a.count}",
            Modifier.padding(start = 6.dp, bottom = 2.dp),
            style = MaterialTheme.typography.bodySmall,
            color = cs.onSurfaceVariant,
        )
    }
}

/** 2x2 collage of the small albums, "+N" on the last cell, names listed underneath. */
@Composable
private fun OthersTile(others: List<Album>, onOpen: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(22.dp)
    val extra = others.size - 3
    Column(Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = onOpen)) {
        Column(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(shape)
                .background(cs.surfaceContainerHigh)
                .border(1.dp, cs.outlineVariant, shape)
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            for (r in 0..1) {
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (c in 0..1) {
                        val a = others.getOrNull(r * 2 + c)
                        Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(12.dp))) {
                            if (a != null) {
                                AsyncImage(
                                    model = remember(a.cover.id) { ThumbKey(a.cover.uri, 256) },
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                if (r == 1 && c == 1 && others.size > 4) {
                                    Box(
                                        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text("+$extra", color = Color.White, fontWeight = FontWeight.Medium, fontSize = 13.sp, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        Text(
            "Others",
            Modifier.padding(start = 6.dp, top = 8.dp),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Medium,
            color = cs.onBackground,
        )
        Text(
            others.joinToString(", ") { it.name },
            Modifier.padding(start = 6.dp, bottom = 2.dp),
            style = MaterialTheme.typography.bodySmall,
            color = cs.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun TypeRow(icon: ImageVector, label: String, count: Int, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(cs.surface)
            .clickable(onClick = onClick)
            .height(64.dp)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(28.dp), tint = cs.onSurface)
        Text(
            label,
            Modifier.weight(1f).padding(start = 20.dp),
            style = MaterialTheme.typography.titleMedium,
            color = cs.onSurface,
        )
        Text("$count", color = cs.onSurfaceVariant)
        Icon(Icons.Rounded.ChevronRight, null, Modifier.padding(start = 6.dp), tint = cs.outline)
    }
}

@Composable
private fun AlbumGrid(
    albums: List<Album>,
    state: LazyGridState,
    padding: PaddingValues,
    onOpen: (Long) -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        state = state,
        modifier = Modifier.fillMaxSize(),
        contentPadding = padding,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        items(albums, key = { it.id }) { a -> AlbumTile(a, onOpen) }
    }
}
