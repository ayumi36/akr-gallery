package com.akirou.akrgallery

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ContentValues
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.content.ContextCompat

fun Context.findActivity(): Activity? {
    var c: Context = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

fun mediaPermissions(): Array<String> = when {
    Build.VERSION.SDK_INT >= 34 -> arrayOf(
        Manifest.permission.READ_MEDIA_IMAGES,
        Manifest.permission.READ_MEDIA_VIDEO,
        Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
    )
    Build.VERSION.SDK_INT >= 33 -> arrayOf(
        Manifest.permission.READ_MEDIA_IMAGES,
        Manifest.permission.READ_MEDIA_VIDEO,
    )
    else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
}

fun hasMediaAccess(ctx: Context): Boolean {
    fun ok(p: String) = ContextCompat.checkSelfPermission(ctx, p) == PackageManager.PERMISSION_GRANTED
    return when {
        Build.VERSION.SDK_INT >= 34 ->
            (ok(Manifest.permission.READ_MEDIA_IMAGES) && ok(Manifest.permission.READ_MEDIA_VIDEO)) ||
                ok(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
        Build.VERSION.SDK_INT >= 33 ->
            ok(Manifest.permission.READ_MEDIA_IMAGES) || ok(Manifest.permission.READ_MEDIA_VIDEO)
        else -> ok(Manifest.permission.READ_EXTERNAL_STORAGE)
    }
}

fun shareMedia(ctx: Context, list: List<Media>) {
    if (list.isEmpty()) return
    val intent = if (list.size == 1) {
        Intent(Intent.ACTION_SEND).apply {
            type = list[0].mime
            putExtra(Intent.EXTRA_STREAM, list[0].uri)
        }
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = when {
                list.all { it.isVideo } -> "video/*"
                list.none { it.isVideo } -> "image/*"
                else -> "*/*"
            }
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(list.map { it.uri }))
        }
    }
    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    runCatching { ctx.startActivity(Intent.createChooser(intent, null)) }
}

fun playVideo(ctx: Context, m: Media) {
    val i = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(m.uri, m.mime)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    try {
        ctx.startActivity(i)
    } catch (_: ActivityNotFoundException) {
    }
}

/**
 * Copies [m] into an existing album's folder, or into a new folder under Pictures/ (Movies/ for video).
 * Blocking: call off the main thread. Returns false if the folder doesn't accept this media type.
 */
fun copyToAlbum(ctx: Context, m: Media, target: Album?, newName: String?): Boolean {
    return try {
        val cr = ctx.contentResolver
        val rel = (if (target != null) {
            cr.query(target.cover.uri, arrayOf(MediaStore.MediaColumns.RELATIVE_PATH), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        } else {
            val n = newName.orEmpty().trim().replace(Regex("[\\\\/:*?\"<>|]"), "")
            if (n.isEmpty()) null else "${if (m.isVideo) "Movies" else "Pictures"}/$n/"
        }) ?: return false
        val base = if (m.isVideo) MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, m.name)
            put(MediaStore.MediaColumns.MIME_TYPE, m.mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, rel)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val dest = cr.insert(base, values) ?: return false
        try {
            cr.openInputStream(m.uri)!!.use { input ->
                cr.openOutputStream(dest)!!.use { out -> input.copyTo(out) }
            }
            cr.update(dest, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            true
        } catch (e: Exception) {
            runCatching { cr.delete(dest, null, null) }
            false
        }
    } catch (e: Exception) {
        false
    }
}

fun openWith(ctx: Context, m: Media) {
    val i = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(m.uri, m.mime)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching { ctx.startActivity(Intent.createChooser(i, null)) }
}

/** "Set as" (wallpaper, contact photo...) for an image. */
fun setAs(ctx: Context, m: Media) {
    val i = Intent(Intent.ACTION_ATTACH_DATA).apply {
        setDataAndType(m.uri, m.mime)
        putExtra("mimeType", m.mime)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching { ctx.startActivity(Intent.createChooser(i, "Set as")) }
}

fun openAppSettings(ctx: Context) {
    val i = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null))
    runCatching { ctx.startActivity(i) }
}
