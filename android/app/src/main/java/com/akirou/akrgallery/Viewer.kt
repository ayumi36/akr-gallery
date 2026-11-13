package com.akirou.akrgallery

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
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
) {
    val ctx = LocalContext.current
    val pager = rememberPagerState(initialPage = start.coerceIn(0, (list.size - 1).coerceAtLeast(0))) { list.size }
    var chrome by remember { mutableStateOf(true) }
    var info by remember { mutableStateOf(false) }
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
                    Column(Modifier.padding(start = 4.dp)) {
                        Text(
                            fullDate(cur.dateMs),
                            color = Color.White,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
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
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f))))
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                IconButton({ cur?.let(onShare) }) { Icon(Icons.Rounded.Share, "Share", tint = Color.White) }
                IconButton({ info = true }) { Icon(Icons.Rounded.Info, "Details", tint = Color.White) }
                IconButton({ cur?.let(onDelete) }) { Icon(Icons.Rounded.Delete, "Delete", tint = Color.White) }
            }
        }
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
