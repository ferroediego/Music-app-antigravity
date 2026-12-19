package com.personal.musicapp.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.util.LruCache
import android.util.Size
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.palette.graphics.Palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Immutable
data class ExtractedPalette(
    val accent: Color,
    val backgroundTint: Color
)

/**
 * Extracts dynamic colors from album artwork with minimal RAM footprint:
 * 1) Decodes downsampled RGB_565 bitmap (128px max) on Dispatchers.IO (with Android 14 embedded thumbnail fallback)
 * 2) Quantizes colors via AndroidX Palette API strictly on Dispatchers.Default
 * 3) Caches results in a bounded LRU cache (32 entries)
 */
object ColorExtractor {

    private val cache = LruCache<String, ExtractedPalette>(32)

    suspend fun extractPalette(
        context: Context,
        artworkUri: Uri?,
        trackUri: Uri? = null
    ): ExtractedPalette? {
        if (artworkUri == null && trackUri == null) return null
        val key = "${artworkUri}_${trackUri}"
        cache.get(key)?.let { return it }

        val bitmap = withContext(Dispatchers.IO) {
            decodeSampledBitmap(context, artworkUri, maxDim = 128)
                ?: loadEmbeddedThumbnail(context, trackUri, sizePx = 128)
        } ?: return null

        return try {
            val extracted = withContext(Dispatchers.Default) {
                val palette = Palette.from(bitmap)
                    .maximumColorCount(12)
                    .generate()

                val accentSwatch = palette.vibrantSwatch
                    ?: palette.lightVibrantSwatch
                    ?: palette.dominantSwatch
                    ?: palette.mutedSwatch

                val bgSwatch = palette.darkMutedSwatch
                    ?: palette.darkVibrantSwatch
                    ?: palette.dominantSwatch
                    ?: accentSwatch

                val accentRgb = accentSwatch?.rgb ?: return@withContext null
                val bgRgb = bgSwatch?.rgb ?: accentRgb
                ExtractedPalette(
                    accent = Color(accentRgb),
                    backgroundTint = Color(bgRgb)
                )
            }
            if (extracted != null) {
                cache.put(key, extracted)
            }
            extracted
        } finally {
            bitmap.recycle()
        }
    }

    private fun decodeSampledBitmap(context: Context, uri: Uri?, maxDim: Int): Bitmap? {
        if (uri == null) return null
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

    private fun loadEmbeddedThumbnail(context: Context, trackUri: Uri?, sizePx: Int): Bitmap? {
        if (trackUri == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return runCatching {
            context.contentResolver.loadThumbnail(trackUri, Size(sizePx, sizePx), null)
        }.getOrNull()
    }
}
