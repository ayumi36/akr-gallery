package com.akirou.akrgallery

import android.content.Context
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.util.Size
import coil.ImageLoader
import coil.decode.DataSource
import coil.fetch.DrawableResult
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.key.Keyer
import coil.request.Options
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Grid thumbnail request. Served by Android's own persistent thumbnail cache
 * (ContentResolver.loadThumbnail) instead of decoding the full photo / video every time.
 */
data class ThumbKey(val uri: Uri, val px: Int)

class ThumbKeyer : Keyer<ThumbKey> {
    override fun key(data: ThumbKey, options: Options): String = "thumb:${data.uri}:${data.px}"
}

class ThumbFetcher(private val ctx: Context, private val key: ThumbKey) : Fetcher {
    override suspend fun fetch(): FetchResult {
        val bmp = withContext(Dispatchers.IO) {
            ctx.contentResolver.loadThumbnail(key.uri, Size(key.px, key.px), null)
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
