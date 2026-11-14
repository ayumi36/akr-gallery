package com.akirou.akrgallery

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.MediaStore.Files.FileColumns
import android.provider.MediaStore.MediaColumns
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class Media(
    val id: Long,
    val uri: Uri,
    val isVideo: Boolean,
    val dateMs: Long,
    val durationMs: Long,
    val bucketId: Long,
    val bucket: String,
    val mime: String,
    val width: Int,
    val height: Int,
    val size: Long,
    val name: String,
    /** The system's own Favorites flag (Android 11+). */
    val favorite: Boolean = false,
)

data class Album(val id: Long, val name: String, val cover: Media, val count: Int)

object MediaRepo {
    /** All images + videos on the device, newest first. Call off the main thread. */
    fun load(ctx: Context): List<Media> {
        val files = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
        val proj = listOfNotNull(
            FileColumns._ID,
            FileColumns.MEDIA_TYPE,
            FileColumns.DISPLAY_NAME,
            FileColumns.MIME_TYPE,
            FileColumns.SIZE,
            FileColumns.WIDTH,
            FileColumns.HEIGHT,
            FileColumns.DATE_ADDED,
            MediaColumns.DATE_TAKEN,
            MediaColumns.DURATION,
            MediaColumns.BUCKET_ID,
            MediaColumns.BUCKET_DISPLAY_NAME,
            if (Build.VERSION.SDK_INT >= 30) MediaColumns.IS_FAVORITE else null,
        ).toTypedArray()
        val sel = "${FileColumns.MEDIA_TYPE} IN (${FileColumns.MEDIA_TYPE_IMAGE},${FileColumns.MEDIA_TYPE_VIDEO})"
        val out = ArrayList<Media>()
        ctx.contentResolver.query(files, proj, sel, null, null)?.use { c ->
            val iId = c.getColumnIndexOrThrow(FileColumns._ID)
            val iType = c.getColumnIndexOrThrow(FileColumns.MEDIA_TYPE)
            val iName = c.getColumnIndexOrThrow(FileColumns.DISPLAY_NAME)
            val iMime = c.getColumnIndexOrThrow(FileColumns.MIME_TYPE)
            val iSize = c.getColumnIndexOrThrow(FileColumns.SIZE)
            val iW = c.getColumnIndexOrThrow(FileColumns.WIDTH)
            val iH = c.getColumnIndexOrThrow(FileColumns.HEIGHT)
            val iAdded = c.getColumnIndexOrThrow(FileColumns.DATE_ADDED)
            val iTaken = c.getColumnIndexOrThrow(MediaColumns.DATE_TAKEN)
            val iDur = c.getColumnIndexOrThrow(MediaColumns.DURATION)
            val iBid = c.getColumnIndexOrThrow(MediaColumns.BUCKET_ID)
            val iBname = c.getColumnIndexOrThrow(MediaColumns.BUCKET_DISPLAY_NAME)
            val iFav = if (Build.VERSION.SDK_INT >= 30) c.getColumnIndexOrThrow(MediaColumns.IS_FAVORITE) else -1
            while (c.moveToNext()) {
                val id = c.getLong(iId)
                val video = c.getInt(iType) == FileColumns.MEDIA_TYPE_VIDEO
                val taken = c.getLong(iTaken)
                val added = c.getLong(iAdded) * 1000L
                val base = if (video) MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                out.add(
                    Media(
                        id = id,
                        uri = ContentUris.withAppendedId(base, id),
                        isVideo = video,
                        dateMs = if (taken > 0) taken else added,
                        durationMs = c.getLong(iDur),
                        bucketId = c.getLong(iBid),
                        bucket = c.getString(iBname) ?: "Other",
                        mime = c.getString(iMime) ?: if (video) "video/*" else "image/*",
                        width = c.getInt(iW),
                        height = c.getInt(iH),
                        size = c.getLong(iSize),
                        name = c.getString(iName) ?: "",
                        favorite = iFav >= 0 && c.getInt(iFav) == 1,
                    )
                )
            }
        }
        out.sortByDescending { it.dateMs }
        return out
    }
}

/** Camera first, then the rest by most recent item. */
fun albumsOf(items: List<Media>): List<Album> =
    items.groupBy { it.bucketId }
        .map { (id, list) -> Album(id, list.first().bucket, list.first(), list.size) }
        .sortedWith(
            compareByDescending<Album> { it.name.equals("Camera", ignoreCase = true) }
                .thenByDescending { it.cover.dateMs }
        )

private val DAY_FMT = DateTimeFormatter.ofPattern("EEE, d MMM")
private val DAY_YEAR_FMT = DateTimeFormatter.ofPattern("d MMM yyyy")
private val FULL_FMT = DateTimeFormatter.ofPattern("d MMM yyyy · h:mm a")

private fun labelOf(d: LocalDate, today: LocalDate): String = when {
    d == today -> "Today"
    d == today.minusDays(1) -> "Yesterday"
    d.year == today.year -> d.format(DAY_FMT)
    else -> d.format(DAY_YEAR_FMT)
}

fun dayLabel(ms: Long): String {
    val zone = ZoneId.systemDefault()
    return labelOf(Instant.ofEpochMilli(ms).atZone(zone).toLocalDate(), LocalDate.now(zone))
}

/**
 * Day labels for a run of timestamps. Remembers the current day's [lo, hi) range, so the common
 * case (same day as the previous item) is two comparisons, with no date objects or formatting.
 * Used for the grid headers and for search over the whole library.
 */
class DayLabeler {
    private val zone = ZoneId.systemDefault()
    private val today = LocalDate.now(zone)
    private var lo = 0L
    private var hi = 0L
    private var label = ""

    fun label(ms: Long): String {
        if (ms >= lo && ms < hi) return label
        val d = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()
        lo = d.atStartOfDay(zone).toInstant().toEpochMilli()
        hi = d.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        label = labelOf(d, today)
        return label
    }
}

fun fullDate(ms: Long): String =
    Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(FULL_FMT)

fun fmtDuration(ms: Long): String {
    val s = ms / 1000
    val m = s / 60
    val h = m / 60
    return if (h > 0) "%d:%02d:%02d".format(h, m % 60, s % 60) else "%d:%02d".format(m, s % 60)
}

fun fmtSize(b: Long): String = when {
    b >= 1L shl 20 -> "%.1f MB".format(b / 1048576.0)
    b >= 1024 -> "%d KB".format(b / 1024)
    else -> "$b B"
}
