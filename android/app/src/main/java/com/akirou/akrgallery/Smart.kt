package com.akirou.akrgallery

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.util.Size
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext

/** On-device photo index: object labels, visible text and main colours. Stays in app storage. */
class SmartIndex(private val ctx: Context) {
    private val file = File(ctx.filesDir, "smart_index.tsv")
    private val tags = ConcurrentHashMap<String, String>()

    init {
        runCatching {
            file.forEachLine { l ->
                val tab = l.indexOf('\t')
                if (tab > 0) tags[l.substring(0, tab)] = l.substring(tab + 1)
            }
        }
    }

    private fun key(m: Media) = "${m.id}:${m.size}"

    fun tagsOf(m: Media): String = tags[key(m)].orEmpty()

    /** Indexes whatever is new. Call off the main thread. */
    suspend fun index(items: List<Media>, onProgress: () -> Unit) {
        val todo = items.filter { key(it) !in tags }
        if (todo.isEmpty()) return
        val labeler = ImageLabeling.getClient(ImageLabelerOptions.Builder().setConfidenceThreshold(0.6f).build())
        val ocr = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            todo.forEachIndexed { i, m ->
                coroutineContext.ensureActive()
                runCatching {
                    val bmp = ctx.contentResolver.loadThumbnail(m.uri, Size(1024, 1024), null)
                        .copy(Bitmap.Config.ARGB_8888, false)
                    val image = InputImage.fromBitmap(bmp, 0)
                    val labels = Tasks.await(labeler.process(image)).joinToString(" ") { it.text }
                    val text = Tasks.await(ocr.process(image)).text
                    val line = "$labels ${colours(bmp)} $text".lowercase()
                        .replace(Regex("\\s+"), " ").take(2000)
                    tags[key(m)] = line
                    file.appendText("${key(m)}\t$line\n")
                }
                if (i % 20 == 19 || i == todo.lastIndex) onProgress()
            }
        } finally {
            labeler.close()
            ocr.close()
        }
    }

    /** Colour names covering at least 15% of the picture. */
    private fun colours(bmp: Bitmap): String {
        val small = Bitmap.createScaledBitmap(bmp, 32, 32, true)
        val counts = HashMap<String, Int>()
        val hsv = FloatArray(3)
        for (y in 0 until 32) for (x in 0 until 32) {
            Color.colorToHSV(small.getPixel(x, y), hsv)
            val (h, s, v) = hsv
            val name = when {
                v < 0.2f -> "black"
                s < 0.15f -> if (v > 0.8f) "white" else "grey gray"
                h < 15 || h >= 345 -> "red"
                h < 45 -> if (v < 0.6f) "brown" else "orange"
                h < 70 -> "yellow"
                h < 165 -> "green"
                h < 250 -> "blue"
                h < 310 -> "purple lavender"
                else -> "pink"
            }
            counts[name] = (counts[name] ?: 0) + 1
        }
        return counts.filterValues { it >= 154 }.keys.joinToString(" ")
    }
}
