package com.akirou.akrgallery

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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

/** A photo flying between its grid tile ([from], screen px) and the full-screen viewer. */
data class Hero(val m: Media, val from: Rect?)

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

/**
 * progress 0 = sitting on the grid tile, 1 = fitted full screen. The same composable plays
 * both the open (0 -> 1) and the close (1 -> 0) animation.
 */
@Composable
fun HeroOverlay(hero: Hero, progress: Animatable<Float, AnimationVector1D>) {
    val ctx = LocalContext.current
    // XXL corners at the tile, easing to square as the photo fills the screen.
    val radius = with(LocalDensity.current) { 32.dp.toPx() }
    var aspect by remember(hero.m.id) {
        mutableFloatStateOf(
            if (hero.m.width > 0 && hero.m.height > 0) hero.m.width.toFloat() / hero.m.height else 0f
        )
    }
    val thumb = remember(hero.m.id) { ThumbKey(hero.m.uri, 320) }
    val full = remember(hero.m.id) { ImageRequest.Builder(ctx).data(hero.m.uri).size(2400).build() }

    Box(
        Modifier
            .fillMaxSize()
            // Swallow touches while the transition runs.
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = progress.value }
                .background(Color.Black)
        )
        Box(
            Modifier.layout { measurable, c ->
                val sw = c.maxWidth.toFloat()
                val sh = c.maxHeight.toFloat()
                val from = hero.from ?: Rect(sw * 0.4f, sh * 0.4f, sw * 0.6f, sh * 0.6f)
                val to = fitSize(aspect, sw, sh)
                val t = progress.value
                val w = lerp(from.width, to.width, t).roundToInt().coerceAtLeast(1)
                val h = lerp(from.height, to.height, t).roundToInt().coerceAtLeast(1)
                val x = lerp(from.left, to.left, t).roundToInt()
                val y = lerp(from.top, to.top, t).roundToInt()
                val p = measurable.measure(Constraints.fixed(w, h))
                layout(c.maxWidth, c.maxHeight) { p.place(x, y) }
            }.graphicsLayer {
                shape = RoundedCornerShape(lerp(radius, 0f, progress.value))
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
