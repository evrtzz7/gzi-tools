package com.gzitools.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.util.SortedMap

/**
 * Loads custom crosshair images from APK assets/crosshair and app external storage.
 */
object XhAssets {
    private var cache: Map<Int, Bitmap>? = null

    fun all(ctx: Context, forceReload: Boolean = false): Map<Int, Bitmap> {
        if (!forceReload) {
            cache?.let { return it }
        }
        val out: SortedMap<Int, Bitmap> = sortedMapOf()
        val okRegex = Regex(".*\\.(png|webp|jpg|jpeg)$", RegexOption.IGNORE_CASE)

        fun idOf(name: String, fallback: Int): Int {
            val num = Regex("(\\d+)").find(name)?.value?.toIntOrNull()
            return if (num != null) num + 100 else fallback + 1000
        }

        try {
            ctx.assets.list("crosshair")
                ?.filter { okRegex.matches(it) }
                ?.forEachIndexed { idx, name ->
                    ctx.assets.open("crosshair/$name").use { ins ->
                        decode(ins.readBytes())?.let { out[idOf(name, idx)] = it }
                    }
                }
        } catch (_: Throwable) {
        }

        try {
            ctx.getExternalFilesDir("crosshair")
                ?.listFiles()
                ?.filter { okRegex.matches(it.name) }
                ?.forEachIndexed { idx, file ->
                    decode(file.readBytes())?.let { out[idOf(file.name, idx + 500)] = it }
                }
        } catch (_: Throwable) {
        }

        cache = out
        return out
    }

    private fun decode(bytes: ByteArray): Bitmap? {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        var sample = 1
        while (maxOf(opts.outWidth, opts.outHeight) / sample > 512) {
            sample *= 2
        }
        val finalOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, finalOpts)
    }
}
