package com.akirou.akrgallery

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlin.math.roundToInt

/**
 * One photo flying between its grid tile ([from], screen px) and the full-screen viewer.
 * Every flight owns its own [progress] (0 = on the tile, 1 = fitted full screen), so a closing
 * flight and a new opening flight can run at the same time.
 */
@Stable
class HeroAnim(val m: Media, from: Rect?) {
    val progress = Animatable(0f)
    var from by mutableStateOf(from)

    /** True while flying open. Only an opening flight blocks touches, a closing one never does. */
    var opening by mutableStateOf(true)
}

private fun fitSize(aspect: Float, sw: Float, sh: Float): Rect {
    if (aspect <= 0f) return Rect(0f, 0f, sw, sh)
    val w: Float
    val h: Float
    if (sw / sh > aspect) {
        h = sh
        w = sh * aspect
    } else {
        w = sw
        h = sw / aspect
    }
    return Rect((sw - w) / 2f, (sh - h) / 2f, (sw + w) / 2f, (sh + h) / 2f)
}

@Composable
fun HeroOverlay(h: HeroAnim) {
    val ctx = LocalContext.current
    // XXL corners at the tile, easing to square as the photo fills the screen.
    val radius = with(LocalDensity.current) { 32.dp.toPx() }
    var aspect by remember(h.m.id) {
        mutableFloatStateOf(
            if (h.m.width > 0 && h.m.height > 0) h.m.width.toFloat() / h.m.height else 0f
        )
    }
    val thumb = remember(h.m.id) { ThumbKey(h.m.uri, thumbPx(ctx)) }
    val full = remember(h.m.id) { ImageRequest.Builder(ctx).data(h.m.uri).size(2400).build() }
    val src = remember { MutableInteractionSource() }

    Box(
        Modifier
            .fillMaxSize()
            // Swallow touches only while opening.
            .then(if (h.opening) Modifier.clickable(interactionSource = src, indication = null) {} else Modifier)
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = h.progress.value }
                .background(Color.Black)
        )
        Box(
            Modifier.layout { measurable, c ->
                val sw = c.maxWidth.toFloat()
                val sh = c.maxHeight.toFloat()
                val from = h.from ?: Rect(sw * 0.4f, sh * 0.4f, sw * 0.6f, sh * 0.6f)
                val to = fitSize(aspect, sw, sh)
                val t = h.progress.value
                val w = lerp(from.width, to.width, t).roundToInt().coerceAtLeast(1)
                val hh = lerp(from.height, to.height, t).roundToInt().coerceAtLeast(1)
                val x = lerp(from.left, to.left, t).roundToInt()
                val y = lerp(from.top, to.top, t).roundToInt()
                val p = measurable.measure(Constraints.fixed(w, hh))
                layout(c.maxWidth, c.maxHeight) { p.place(x, y) }
            }.graphicsLayer {
                shape = RoundedCornerShape(lerp(radius, 0f, h.progress.value))
                clip = true
            }
        ) {
            AsyncImage(
                model = thumb,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                onSuccess = { s ->
                    val d = s.painter.intrinsicSize
                    if (d.width > 0f && d.height > 0f) aspect = d.width / d.height
                },
            )
            AsyncImage(
                model = full,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
