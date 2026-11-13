package com.akirou.akrgallery

import android.content.Context
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.os.CancellationSignal
import android.os.OperationCanceledException
import android.util.Size
import coil.ImageLoader
import coil.decode.DataSource
import coil.fetch.DrawableResult
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.key.Keyer
import coil.request.Options
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext

/**
 * Grid thumbnail request. Served by Android's own persistent thumbnail cache
 * (ContentResolver.loadThumbnail) instead of decoding the full photo / video every time.
 */
data class ThumbKey(val uri: Uri, val px: Int)

/** Memory-cache key of a [ThumbKey], so other requests can borrow the thumbnail as a placeholder. */
fun thumbKeyString(uri: Uri, px: Int): String = "thumb:$uri:$px"

/**
 * Edge of a grid thumbnail: one of the 4 grid columns, rounded up to a multiple of 64 so the cache
 * key stays stable. 1080p phones get 320, QHD phones get 384 instead of a soft upscale.
 */
fun thumbPx(ctx: Context): Int {
    val col = ctx.resources.displayMetrics.widthPixels / 4
    return ((col + 63) / 64 * 64).coerceIn(256, 512)
}

class ThumbKeyer : Keyer<ThumbKey> {
    override fun key(data: ThumbKey, options: Options): String = thumbKeyString(data.uri, data.px)
}

class ThumbFetcher(private val ctx: Context, private val key: ThumbKey) : Fetcher {
    override suspend fun fetch(): FetchResult {
        val bmp = withContext(Dispatchers.IO) {
            // A tile that scrolled away cancels its request; pass that on so the blocking
            // thumbnail load stops too instead of eating IO during a fast fling.
            val signal = CancellationSignal()
            val reg = coroutineContext[Job]?.invokeOnCompletion { if (it != null) signal.cancel() }
            try {
                ctx.contentResolver.loadThumbnail(key.uri, Size(key.px, key.px), signal)
            } catch (e: OperationCanceledException) {
                throw CancellationException("thumbnail cancelled")
            } finally {
                reg?.dispose()
            }
        }
        return DrawableResult(
            drawable = BitmapDrawable(ctx.resources, bmp),
            isSampled = true,
            dataSource = DataSource.DISK,
        )
    }

    class Factory(private val ctx: Context) : Fetcher.Factory<ThumbKey> {
        override fun create(data: ThumbKey, options: Options, imageLoader: ImageLoader): Fetcher =
            ThumbFetcher(ctx, data)
    }
}
