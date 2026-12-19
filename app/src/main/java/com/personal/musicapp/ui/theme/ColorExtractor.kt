package com.personal.musicapp.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import androidx.compose.ui.graphics.Color
import androidx.palette.graphics.Palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Extracts accent colors from album artwork strictly on a background thread
 * with aggressive downsampling (128px max) and bounded LRU caching for 4 GB RAM devices.
 */
object ColorExtractor {

    private val cache = LruCache<String, Int>(32)

    suspend fun extractAccentColor(context: Context, artworkUri: Uri?): Color? {
        if (artworkUri == null) return null
        val key = artworkUri.toString()
        cache.get(key)?.let { return Color(it) }

        return withContext(Dispatchers.IO) {
            val bitmap = decodeSampledBitmap(context, artworkUri, maxDim = 128)
                ?: return@withContext null

            try {
                val palette = Palette.from(bitmap)
                    .maximumColorCount(12)
                    .generate()

                val swatch = palette.vibrantSwatch
                    ?: palette.lightVibrantSwatch
                    ?: palette.dominantSwatch
                    ?: palette.mutedSwatch

                val rgb = swatch?.rgb ?: return@withContext null
                cache.put(key, rgb)
                Color(rgb)
            } finally {
                bitmap.recycle()
            }
        }
    }

    private fun decodeSampledBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap? {
        return runCatching {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null

            var sampleSize = 1
            while (boundsOpts.outWidth / sampleSize > maxDim * 2 ||
                boundsOpts.outHeight / sampleSize > maxDim * 2
            ) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            }
        }.getOrNull()
    }
}
