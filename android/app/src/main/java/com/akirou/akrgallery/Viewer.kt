package com.akirou.akrgallery

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlin.math.abs
import kotlinx.coroutines.launch

@Composable
fun Viewer(
    list: List<Media>,
    start: Int,
    onClose: () -> Unit,
    onPage: (Int) -> Unit,
    onShare: (Media) -> Unit,
    onDelete: (Media) -> Unit,
    isFav: (Media) -> Boolean,
    albums: List<Album>,
    onFav: (Media) -> Unit,
    onAdd: (Media, Album?, String?) -> Unit,
) {
    val ctx = LocalContext.current
    val pager = rememberPagerState(initialPage = start.coerceIn(0, (list.size - 1).coerceAtLeast(0))) { list.size }
    var chrome by remember { mutableStateOf(true) }
    var info by remember { mutableStateOf(false) }
    var addDialog by remember { mutableStateOf(false) }
    LightSystemBarIcons()
    LaunchedEffect(pager.currentPage) { onPage(pager.currentPage) }

    val cur = list.getOrNull(pager.currentPage)

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        HorizontalPager(
            state = pager,
            modifier = Modifier.fillMaxSize(),
            pageSpacing = 12.dp,
            // Keep the neighbours loaded so a swipe never lands on a black page.
            beyondViewportPageCount = 1,
            key = { list.getOrNull(it)?.id ?: it },
        ) { page ->
            val m = list.getOrNull(page)
            if (m != null) {
                if (m.isVideo) VideoPage(m, onTap = { chrome = !chrome }, onPlay = { playVideo(ctx, m) })
                else ZoomableImage(m, onTap = { chrome = !chrome })
            }
        }

        AnimatedVisibility(
            visible = chrome,
            modifier = Modifier.align(Alignment.TopCenter),
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.6f), Color.Transparent)))
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClose) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color.White) }
                if (cur != null) {
                    Column(Modifier.padding(start = 4.dp, end = 12.dp).weight(1f)) {
                        Text(
                            cur.name,
                            color = Color.White,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "${pager.currentPage + 1} / ${list.size}",
                            color = Color.White.copy(alpha = 0.7f),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = chrome,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Box(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                ToolPill(
                    isFav = cur != null && isFav(cur),
                    canSetAs = cur != null && !cur.isVideo,
                    onShare = { cur?.let(onShare) },
                    onFav = { cur?.let(onFav) },
                    onAdd = { addDialog = true },
                    onDelete = { cur?.let(onDelete) },
                    onInfo = { info = true },
                    onOpenWith = { cur?.let { openWith(ctx, it) } },
                    onSetAs = { cur?.let { setAs(ctx, it) } },
                )
            }
        }
    }

    if (addDialog && cur != null) {
        AddToAlbumDialog(
            albums = albums.filter { it.id != cur.bucketId },
            onDismiss = { addDialog = false },
            onPick = { album, name ->
                addDialog = false
                onAdd(cur, album, name)
            },
        )
    }

    if (info && cur != null) {
        AlertDialog(
            onDismissRequest = { info = false },
            confirmButton = { TextButton({ info = false }) { Text("Close") } },
            title = { Text("Details") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    InfoRow("Name", cur.name)
                    InfoRow("Date", fullDate(cur.dateMs))
                    InfoRow("Size", fmtSize(cur.size))
                    if (cur.width > 0 && cur.height > 0) InfoRow("Resolution", "${cur.width} × ${cur.height}")
                    if (cur.isVideo && cur.durationMs > 0) InfoRow("Duration", fmtDuration(cur.durationMs))
                    InfoRow("Type", cur.mime)
                    InfoRow("Album", cur.bucket)
                }
            },
        )
    }
}

/** Five icon-only tools in the same white pill as the main nav. */
@Composable
private fun ToolPill(
    isFav: Boolean,
    canSetAs: Boolean,
    onShare: () -> Unit,
    onFav: () -> Unit,
    onAdd: () -> Unit,
    onDelete: () -> Unit,
    onInfo: () -> Unit,
    onOpenWith: () -> Unit,
    onSetAs: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(30.dp)
    var menu by remember { mutableStateOf(false) }
    Row(
        Modifier
            .padding(horizontal = 20.dp)
            .widthIn(max = 380.dp)
            .fillMaxWidth()
            .height(60.dp)
            .shadow(14.dp, shape, ambientColor = cs.primary.copy(alpha = 0.3f), spotColor = cs.primary.copy(alpha = 0.4f))
            .clip(shape)
            .background(cs.surface)
            .padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PillIcon(Icons.Rounded.Share, "Share", cs.onSurfaceVariant, onShare)
        PillIcon(
            if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            "Favorite",
            if (isFav) cs.primary else cs.onSurfaceVariant,
            onFav,
        )
        PillIcon(Icons.Rounded.Add, "Add to album", cs.onSurfaceVariant, onAdd)
        PillIcon(Icons.Rounded.Delete, "Delete", cs.onSurfaceVariant, onDelete)
        Box {
            PillIcon(Icons.Rounded.MoreVert, "More", cs.onSurfaceVariant) { menu = true }
            DropdownMenu(
                expanded = menu,
                onDismissRequest = { menu = false },
                shape = RoundedCornerShape(22.dp),
                containerColor = cs.surface,
                tonalElevation = 0.dp,
                shadowElevation = 12.dp,
                border = BorderStroke(1.dp, cs.outlineVariant),
            ) {
                DropdownMenuItem(text = { Text("Details") }, onClick = { menu = false; onInfo() })
                if (canSetAs) DropdownMenuItem(text = { Text("Set as") }, onClick = { menu = false; onSetAs() })
                DropdownMenuItem(text = { Text("Open with") }, onClick = { menu = false; onOpenWith() })
            }
        }
    }
}

@Composable
private fun PillIcon(icon: ImageVector, desc: String, tint: Color, onClick: () -> Unit) {
    Box(
        Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, desc, Modifier.size(26.dp), tint = tint)
    }
}

/** Pick an album to copy the photo into, or start a new one. */
@Composable
private fun AddToAlbumDialog(albums: List<Album>, onDismiss: () -> Unit, onPick: (Album?, String?) -> Unit) {
    var creating by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (creating) "New album" else "Add to album") },
        confirmButton = {
            if (creating) TextButton({ onPick(null, name) }, enabled = name.isNotBlank()) { Text("Create") }
        },
        dismissButton = {
            TextButton({ if (creating) creating = false else onDismiss() }) { Text(if (creating) "Back" else "Cancel") }
        },
        text = {
            if (creating) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Text("Album name") },
                )
            } else {
                LazyColumn {
                    item(key = "new") { AlbumRow("+  New album", null) { creating = true } }
                    items(albums, key = { it.id }) { a -> AlbumRow(a.name, a.count) { onPick(a, null) } }
                }
            }
        },
    )
}

@Composable
private fun AlbumRow(label: String, count: Int?, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
        if (count != null) Text("$count", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun VideoPage(m: Media, onTap: () -> Unit, onPlay: () -> Unit) {
    val ctx = LocalContext.current
    val request = remember(m.id) {
        ImageRequest.Builder(ctx).data(m.uri)
            .placeholderMemoryCacheKey(thumbKeyString(m.uri, thumbPx(ctx)))
            .build()
    }
    Box(
        Modifier
            .fillMaxSize()
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onTap() },
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = request,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            Modifier
                .size(68.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.5f))
                .clickable { onPlay() },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.PlayArrow, "Play", Modifier.size(40.dp), tint = Color.White)
        }
    }
}

/**
 * Pinch to zoom, drag to pan while zoomed, double-tap to toggle. At 1x a single finger is left
 * alone so the pager can swipe.
 */
@Composable
private fun ZoomableImage(m: Media, onTap: () -> Unit) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var box by remember { mutableStateOf(IntSize.Zero) }
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    // The grid thumbnail is already in memory, so it shows instantly while the full image decodes.
    val request = remember(m.id) {
        ImageRequest.Builder(ctx).data(m.uri).size(2400)
            .placeholderMemoryCacheKey(thumbKeyString(m.uri, thumbPx(ctx)))
            .build()
    }

    fun clamp(o: Offset, s: Float): Offset {
        val mx = box.width * (s - 1f) / 2f
        val my = box.height * (s - 1f) / 2f
        return Offset(o.x.coerceIn(-mx, mx), o.y.coerceIn(-my, my))
    }

    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { box = it }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = { p ->
                        val from = scale
                        val fromO = offset
                        val to = if (scale > 1f) 1f else 2.5f
                        val c = Offset(box.width / 2f, box.height / 2f)
                        val toO = if (to == 1f) Offset.Zero else clamp((c - p) * (to - 1f), to)
                        scope.launch {
                            animate(0f, 1f, animationSpec = tween(220)) { f, _ ->
                                scale = from + (to - from) * f
                                offset = fromO + (toO - fromO) * f
                            }
                        }
                    },
                )
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val ev = awaitPointerEvent()
                        if (ev.changes.none { it.isConsumed }) {
                            val zoom = ev.calculateZoom()
                            val pan = ev.calculatePan()
                            if (scale > 1f || ev.changes.size > 1) {
                                val ns = (scale * zoom).coerceIn(1f, 6f)
                                val no = if (ns <= 1f) Offset.Zero else clamp(offset + pan, ns)
                                // At the zoomed edge, leave a sideways drag to the pager.
                                val atEdge = ev.changes.size == 1 &&
                                    abs(no.x - offset.x) < 0.5f && abs(pan.x) > abs(pan.y)
                                scale = ns
                                offset = no
                                if (!atEdge) ev.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                        }
                    } while (ev.changes.any { it.pressed })
                }
            },
    ) {
        AsyncImage(
            model = request,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                },
        )
    }
}

/** The viewer is black, so force light status/navigation bar icons while it is open. */
@Composable
private fun LightSystemBarIcons() {
    val view = LocalView.current
    DisposableEffect(Unit) {
        val window = view.context.findActivity()?.window
        val c = window?.let { WindowCompat.getInsetsController(it, view) }
        val prevS = c?.isAppearanceLightStatusBars ?: true
        val prevN = c?.isAppearanceLightNavigationBars ?: true
        c?.isAppearanceLightStatusBars = false
        c?.isAppearanceLightNavigationBars = false
        onDispose {
            c?.isAppearanceLightStatusBars = prevS
            c?.isAppearanceLightNavigationBars = prevN
        }
    }
}
