package com.goryavrumyan.mediaplayer

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import android.widget.ImageView
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/** Лёгкий загрузчик обложек с кэшем и уменьшением размера. */
object ImageLoader {
    private val cache = object : LruCache<String, Bitmap>(
        (Runtime.getRuntime().maxMemory() / 8).toInt().coerceAtMost(64 * 1024 * 1024)
    ) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }
    private val executor = Executors.newFixedThreadPool(4)
    private val main = Handler(Looper.getMainLooper())

    /** [onResult] вызывается в UI-потоке: true — картинка показана, false — не удалось. */
    fun load(url: String?, target: ImageView, reqWidth: Int = 480, onResult: (Boolean) -> Unit = {}) {
        target.tag = url
        target.setImageDrawable(null)
        if (url.isNullOrBlank()) {
            onResult(false)
            return
        }
        val cached = cache.get(url)
        if (cached != null) {
            target.setImageBitmap(cached)
            onResult(true)
            return
        }
        executor.execute {
            val bmp = download(url, reqWidth)
            if (bmp != null) cache.put(url, bmp)
            main.post {
                if (target.tag != url) return@post
                if (bmp != null) target.setImageBitmap(bmp)
                onResult(bmp != null)
            }
        }
    }

    private fun download(url: String, reqWidth: Int): Bitmap? {
        return try {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 4000
                readTimeout = 6000
            }
            val bytes = conn.inputStream.use { it.readBytes() }
            conn.disconnect()

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= reqWidth) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        } catch (_: Exception) {
            null
        }
    }
}
