package com.akirou.akrgallery

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import java.io.File
import java.nio.FloatBuffer
import java.nio.LongBuffer
import kotlin.math.min
import kotlin.math.sqrt
import org.json.JSONObject

/** CLIP ViT-B/32 on the phone: photos and sentences become vectors that can be compared. */
class Clip(private val ctx: Context) {
    private val env = OrtEnvironment.getEnvironment()
    private val vision by lazy { session("vision.onnx") }
    private val text by lazy { session("text.onnx") }

    private fun session(name: String): OrtSession {
        val f = File(ctx.noBackupFilesDir, name)
        val size = ctx.assets.openFd("clip/$name").use { it.length }
        if (f.length() != size) {
            ctx.assets.open("clip/$name").use { i -> f.outputStream().use { o -> i.copyTo(o) } }
        }
        return env.createSession(f.path, OrtSession.SessionOptions())
    }

    fun image(bmp: Bitmap): FloatArray {
        val side = min(bmp.width, bmp.height)
        val crop = Bitmap.createBitmap(bmp, (bmp.width - side) / 2, (bmp.height - side) / 2, side, side)
        val small = Bitmap.createScaledBitmap(crop, 224, 224, true)
        val px = IntArray(224 * 224)
        small.getPixels(px, 0, 224, 0, 0, 224, 224)
        val mean = floatArrayOf(0.48145466f, 0.4578275f, 0.40821073f)
        val std = floatArrayOf(0.26862954f, 0.26130258f, 0.27577711f)
        val data = FloatArray(3 * px.size)
        for (c in 0..2) for (i in px.indices) {
            val v = (px[i] shr (16 - 8 * c)) and 255
            data[c * px.size + i] = (v / 255f - mean[c]) / std[c]
        }
        OnnxTensor.createTensor(env, FloatBuffer.wrap(data), longArrayOf(1, 3, 224, 224)).use { t ->
            return run(vision, mapOf("pixel_values" to t), "image_embeds")
        }
    }

    fun sentence(s: String): FloatArray {
        val ids = tokens(s)
        val shape = longArrayOf(1, ids.size.toLong())
        val mask = LongArray(ids.size) { 1L }
        OnnxTensor.createTensor(env, LongBuffer.wrap(ids), shape).use { t ->
            OnnxTensor.createTensor(env, LongBuffer.wrap(mask), shape).use { m ->
                val inputs = mapOf("input_ids" to t, "attention_mask" to m)
                    .filterKeys { it in text.inputNames }
                return run(text, inputs, "text_embeds")
            }
        }
    }

    private fun run(s: OrtSession, inputs: Map<String, OnnxTensor>, out: String): FloatArray =
        s.run(inputs, setOf(out)).use { r ->
            val b = (r.get(0) as OnnxTensor).floatBuffer
            val v = FloatArray(b.remaining()).also { b.get(it) }
            var sum = 0f
            for (x in v) sum += x * x
            val n = sqrt(sum)
            for (i in v.indices) v[i] /= n
            v
        }

    private val vocab: Map<String, Int> by lazy {
        val j = JSONObject(ctx.assets.open("clip/vocab.json").bufferedReader().use { it.readText() })
        j.keys().asSequence().associateWith { j.getInt(it) }
    }
    private val ranks: Map<String, Int> by lazy {
        ctx.assets.open("clip/merges.txt").bufferedReader().useLines { l ->
            l.drop(1).filter { it.isNotBlank() }.withIndex().associate { it.value to it.index }
        }
    }

    /** GPT-2 style byte to printable character table. */
    private val byteChars: CharArray by lazy {
        var extra = 0
        CharArray(256) { b ->
            if (b in 33..126 || b in 161..172 || b in 174..255) b.toChar() else (256 + extra++).toChar()
        }
    }

    private fun tokens(s: String): LongArray {
        val out = arrayListOf(49406L)
        val words = Regex("'s|'t|'re|'ve|'m|'ll|'d|\\p{L}+|\\p{N}|[^\\s\\p{L}\\p{N}]+")
        for (w in words.findAll(s.lowercase())) {
            var parts = w.value.toByteArray().map { byteChars[it.toInt() and 255].toString() }
            parts = parts.dropLast(1) + (parts.last() + "</w>")
            while (parts.size > 1) {
                val pairs = (0 until parts.size - 1).map { "${parts[it]} ${parts[it + 1]}" }
                val best = pairs.minByOrNull { ranks[it] ?: Int.MAX_VALUE }!!
                if (best !in ranks) break
                val merged = ArrayList<String>()
                var i = 0
                while (i < parts.size) {
                    if (i < pairs.size && pairs[i] == best) {
                        merged.add(parts[i] + parts[i + 1])
                        i += 2
                    } else {
                        merged.add(parts[i])
                        i++
                    }
                }
                parts = merged
            }
            parts.forEach { p -> vocab[p]?.let { out.add(it.toLong()) } }
        }
        return (out.take(76) + 49407L).toLongArray()
    }
}
