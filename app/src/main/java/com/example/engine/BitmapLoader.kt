package com.example.engine

import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Movie
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import com.example.R
import java.io.InputStream

/**
 * Low-RAM optimized media decoder and bounded cache (safe for 1GB-2GB RAM phones).
 */
class BitmapLoader(private val context: Context) {

    private val maxCacheBytes: Int by lazy {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memClassMb = am?.memoryClass ?: 64
        val budgetMb = (memClassMb / 6).coerceIn(8, 28)
        budgetMb * 1024 * 1024
    }

    private val bitmapCache = object : LruCache<String, Bitmap>(maxCacheBytes) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    private val blurCache = object : LruCache<String, Bitmap>(10) {}
    private val gifMovieCache = object : LruCache<String, Movie>(4) {}
    private val videoUriCache = HashMap<String, Boolean>(32)

    private var cachedRetrieverUri: String? = null
    private var cachedRetriever: MediaMetadataRetriever? = null

    @Synchronized
    fun clearCache() {
        bitmapCache.evictAll()
        blurCache.evictAll()
        gifMovieCache.evictAll()
        videoUriCache.clear()
        runCatching { cachedRetriever?.release() }
        cachedRetriever = null
        cachedRetrieverUri = null
    }

    fun loadLogoMovieIfGif(uriStr: String?): Movie? {
        if (uriStr.isNullOrBlank()) return null
        gifMovieCache.get(uriStr)?.let { return it }
        return runCatching {
            val mime = context.contentResolver.getType(Uri.parse(uriStr)) ?: ""
            if (!mime.contains("gif", ignoreCase = true) && !uriStr.endsWith(".gif", ignoreCase = true)) {
                return null
            }
            @Suppress("DEPRECATION")
            context.contentResolver.openInputStream(Uri.parse(uriStr))?.use { stream ->
                val bytes = stream.readBytes()
                val movie = Movie.decodeByteArray(bytes, 0, bytes.size)
                if (movie != null && movie.duration() > 0) {
                    gifMovieCache.put(uriStr, movie)
                    movie
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    fun loadBitmap(
        uriStr: String,
        targetMaxDim: Int = 720,
        videoTimeMs: Long = 0L
    ): Bitmap? {
        val cacheKey = "$uriStr@$targetMaxDim@${videoTimeMs / 66L}"
        bitmapCache.get(cacheKey)?.let { if (!it.isRecycled) return it }

        val bmp = when {
            uriStr.startsWith("drawable://") -> decodeDrawable(uriStr, targetMaxDim)
            isVideoUri(uriStr) -> decodeVideoFrame(uriStr, targetMaxDim, videoTimeMs)
            else -> decodeImageUri(uriStr, targetMaxDim)
        }

        if (bmp != null) {
            bitmapCache.put(cacheKey, bmp)
        }
        return bmp
    }

    fun loadBlurredBackdrop(uriStr: String, sourceBitmap: Bitmap): Bitmap {
        blurCache.get(uriStr)?.let { if (!it.isRecycled) return it }
        val tinyW = 28
        val tinyH = ((28f * sourceBitmap.height) / sourceBitmap.width.coerceAtLeast(1)).toInt().coerceIn(16, 48)
        val tiny = Bitmap.createScaledBitmap(sourceBitmap, tinyW, tinyH, true)
        blurCache.put(uriStr, tiny)
        return tiny
    }

    fun loadDefaultLogoBitmap(customUri: String?, targetSize: Int = 256): Bitmap? {
        return if (!customUri.isNullOrBlank()) {
            loadBitmap(customUri, targetSize)
        } else {
            loadBitmap("drawable://img_default_news_logo", targetSize)
        }
    }

    fun drawGifFrame(
        canvas: Canvas,
        movie: Movie,
        timeMs: Long,
        left: Float,
        top: Float,
        size: Float,
        alpha: Int
    ) {
        val dur = movie.duration().coerceAtLeast(1)
        movie.setTime((timeMs % dur).toInt())
        val scaleX = size / movie.width().coerceAtLeast(1)
        val scaleY = size / movie.height().coerceAtLeast(1)
        val scale = minOf(scaleX, scaleY)
        canvas.save()
        canvas.translate(left, top)
        canvas.scale(scale, scale)
        @Suppress("DEPRECATION")
        movie.draw(canvas, 0f, 0f)
        canvas.restore()
    }

    private fun decodeDrawable(uriStr: String, targetMaxDim: Int): Bitmap? {
        val resId = when (uriStr.removePrefix("drawable://")) {
            "img_sample_news_city" -> R.drawable.img_sample_news_city
            "img_sample_news_tech" -> R.drawable.img_sample_news_tech
            "img_studio_hero" -> R.drawable.img_studio_hero
            "img_default_news_logo" -> R.drawable.img_default_news_logo
            else -> R.drawable.img_sample_news_city
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeResource(context.resources, resId, bounds)
        val sample = calculateInSampleSize(bounds.outWidth, bounds.outHeight, targetMaxDim)
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeResource(context.resources, resId, opts)
    }

    private fun decodeImageUri(uriStr: String, targetMaxDim: Int): Bitmap? {
        return runCatching {
            val uri = Uri.parse(uriStr)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            openStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            val sample = calculateInSampleSize(bounds.outWidth, bounds.outHeight, targetMaxDim)
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            openStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        }.getOrNull()
    }

    @Synchronized
    private fun decodeVideoFrame(uriStr: String, targetMaxDim: Int, timeMs: Long): Bitmap? {
        return try {
            if (cachedRetrieverUri != uriStr || cachedRetriever == null) {
                runCatching { cachedRetriever?.release() }
                cachedRetriever = MediaMetadataRetriever().apply {
                    setDataSource(context, Uri.parse(uriStr))
                }
                cachedRetrieverUri = uriStr
            }
            val retriever = cachedRetriever ?: return null
            val raw = retriever.getFrameAtTime(
                timeMs.coerceAtLeast(0L) * 1000L,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC
            ) ?: retriever.frameAtTime
            raw?.let { scaleDownIfNeeded(it, targetMaxDim) }
        } catch (_: Throwable) {
            null
        }
    }

    private fun isVideoUri(uriStr: String): Boolean {
        if (uriStr.startsWith("drawable://") || uriStr.startsWith("scene://")) return false
        videoUriCache[uriStr]?.let { return it }
        val result = uriStr.endsWith(".mp4", ignoreCase = true) ||
            uriStr.endsWith(".mov", ignoreCase = true) ||
            uriStr.endsWith(".mkv", ignoreCase = true) ||
            (runCatching { context.contentResolver.getType(Uri.parse(uriStr)) }.getOrNull()?.startsWith("video/") == true)
        if (videoUriCache.size < 64) {
            videoUriCache[uriStr] = result
        }
        return result
    }

    private fun openStream(uri: Uri): InputStream? =
        context.contentResolver.openInputStream(uri)

    private fun calculateInSampleSize(rawW: Int, rawH: Int, targetMaxDim: Int): Int {
        var inSampleSize = 1
        if (rawH > targetMaxDim || rawW > targetMaxDim) {
            val halfH = rawH / 2
            val halfW = rawW / 2
            while ((halfH / inSampleSize) >= targetMaxDim && (halfW / inSampleSize) >= targetMaxDim) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, targetMaxDim: Int): Bitmap {
        val maxSide = maxOf(bitmap.width, bitmap.height)
        if (maxSide <= targetMaxDim) return bitmap
        val ratio = targetMaxDim.toFloat() / maxSide.toFloat()
        val newW = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val newH = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(bitmap, newW, newH, true)
        if (scaled !== bitmap) bitmap.recycle()
        return scaled
    }

    fun probeVideoDurationMs(uri: Uri): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val dur = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 5000L
            dur.coerceAtLeast(1000L)
        } catch (_: Throwable) {
            5000L
        } finally {
            runCatching { retriever.release() }
        }
    }

    fun probeAudioDurationMs(uri: Uri): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val dur = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            dur
        } catch (_: Throwable) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }
}
