package com.personal.musicapp.data.scanner

import android.content.Context
import android.media.AudioFormat
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.os.Build
import android.util.LruCache
import androidx.compose.runtime.Immutable
import com.personal.musicapp.data.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Immutable
data class TrackTechnicalDetails(
    val fileName: String,
    val locationBreadcrumb: String,
    val albumArtist: String = "",
    val composer: String = "",
    val genre: String = "",
    val lyricist: String = "",
    val trackNumber: String = "",
    val discNumber: String = "",
    val year: String = "",
    val comment: String = "",
    val bitrateLabel: String = "[desconhecido]",
    val sampleRateLabel: String = "[desconhecido]",
    val bitsPerSampleLabel: String = "[desconhecido]",
    val formatName: String = "[desconhecido]",
    val codecName: String = "[desconhecido]",
    val channelsLabel: String = "[desconhecido]"
)

/**
 * Extracts deep technical audio info and embedded tags on Dispatchers.IO
 * using MediaMetadataRetriever and MediaExtractor with guaranteed release() in finally blocks
 * and a bounded LRU cache (48 entries) for 4 GB RAM devices.
 */
object TrackMetadataExtractor {

    private val cache = LruCache<Long, TrackTechnicalDetails>(48)

    suspend fun extract(context: Context, track: Track): TrackTechnicalDetails {
        cache.get(track.id)?.let { return it }

        return withContext(Dispatchers.IO) {
            var albumArtist = ""
            var composer = ""
            var genre = ""
            var lyricist = ""
            var trackNumber = ""
            var discNumber = ""
            var year = ""
            var bitrateBps: Long? = null
            var sampleRateHz: Int? = null
            var bitsPerSample: Int? = null
            var channelCount: Int? = null
            var extractorMime: String? = null

            // 1. MediaMetadataRetriever with guaranteed release() in finally
            val retriever = MediaMetadataRetriever()
            try {
                runCatching {
                    retriever.setDataSource(context, track.uri)
                }.onFailure {
                    if (track.filePath.isNotBlank()) {
                        runCatching { retriever.setDataSource(track.filePath) }
                    }
                }

                albumArtist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST).orEmpty().trim()
                composer = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_COMPOSER).orEmpty().trim()
                genre = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE).orEmpty().trim()
                lyricist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_WRITER).orEmpty().trim()
                trackNumber = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER).orEmpty().trim()
                discNumber = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DISC_NUMBER).orEmpty().trim()
                year = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_YEAR).orEmpty().trim()
                bitrateBps = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull()

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    sampleRateHz = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)?.toIntOrNull()
                    bitsPerSample = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITS_PER_SAMPLE)?.toIntOrNull()
                }
            } catch (_: Throwable) {
                // Ignore corrupted metadata gracefully
            } finally {
                runCatching { retriever.release() }
            }

            // 2. MediaExtractor with guaranteed release() in finally
            val extractor = MediaExtractor()
            try {
                val opened = runCatching {
                    extractor.setDataSource(context, track.uri, null)
                    true
                }.getOrElse {
                    if (track.filePath.isNotBlank()) {
                        runCatching {
                            extractor.setDataSource(track.filePath)
                            true
                        }.getOrDefault(false)
                    } else {
                        false
                    }
                }

                if (opened) {
                    for (i in 0 until extractor.trackCount) {
                        val format = extractor.getTrackFormat(i)
                        val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                        if (mime.startsWith("audio/", ignoreCase = true)) {
                            extractorMime = mime
                            if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                                val sr = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                                if (sr > 0) sampleRateHz = sr
                            }
                            if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                                val ch = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                                if (ch > 0) channelCount = ch
                            }
                            if (bitrateBps == null && format.containsKey(MediaFormat.KEY_BIT_RATE)) {
                                val br = format.getInteger(MediaFormat.KEY_BIT_RATE).toLong()
                                if (br > 0L) bitrateBps = br
                            }
                            if (bitsPerSample == null && format.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                                bitsPerSample = pcmEncodingToBits(format.getInteger(MediaFormat.KEY_PCM_ENCODING))
                            }
                            break
                        }
                    }
                }
            } catch (_: Throwable) {
                // Fallback gracefully if container cannot be parsed by MediaExtractor
            } finally {
                runCatching { extractor.release() }
            }

            val resolvedBitrateLabel = when {
                bitrateBps != null && bitrateBps > 0L -> "~${(bitrateBps / 1_000L)} kbps"
                track.durationMs > 1_000L && track.sizeBytes > 0L ->
                    "~${(track.sizeBytes * 8L) / track.durationMs} kbps"
                else -> "[desconhecido]"
            }

            val resolvedSampleRateLabel = if (sampleRateHz != null && sampleRateHz > 0) {
                "$sampleRateHz Hz"
            } else {
                "[desconhecido]"
            }

            val resolvedBitsLabel = if (bitsPerSample != null && bitsPerSample > 0) {
                "$bitsPerSample bits"
            } else {
                "[desconhecido]"
            }

            val resolvedCodec = formatCodecLabel(extractorMime ?: track.mimeType, track.formatLabel)
            val resolvedFormat = formatContainerLabel(track.filePath, resolvedCodec)
            val file = File(track.filePath)

            val details = TrackTechnicalDetails(
                fileName = file.name.ifBlank { "${track.title}.${track.formatLabel.lowercase()}" },
                locationBreadcrumb = formatLocationBreadcrumb(track.filePath),
                albumArtist = albumArtist,
                composer = composer,
                genre = genre,
                lyricist = lyricist,
                trackNumber = trackNumber,
                discNumber = discNumber,
                year = year,
                comment = "",
                bitrateLabel = resolvedBitrateLabel,
                sampleRateLabel = resolvedSampleRateLabel,
                bitsPerSampleLabel = resolvedBitsLabel,
                formatName = resolvedFormat,
                codecName = resolvedCodec,
                channelsLabel = formatChannelCount(channelCount)
            )
            cache.put(track.id, details)
            details
        }
    }

    fun formatChannelCount(channelCount: Int?): String {
        val ch = channelCount ?: return "[desconhecido]"
        return when {
            ch <= 0 -> "[desconhecido]"
            ch == 1 -> "Mono (1)"
            ch == 2 -> "Estéreo (2)"
            ch == 6 -> "5.1 Surround (6)"
            ch == 8 -> "7.1 Surround (8)"
            else -> "$ch canais"
        }
    }

    fun formatLocationBreadcrumb(filePath: String): String {
        if (filePath.isBlank()) return "Armazenamento interno"
        val parentPath = File(filePath).parent ?: filePath
        val normalized = when {
            parentPath.startsWith("/storage/emulated/0") ->
                "Armazenamento interno" + parentPath.removePrefix("/storage/emulated/0")
            parentPath.startsWith("/sdcard") ->
                "Armazenamento interno" + parentPath.removePrefix("/sdcard")
            else -> parentPath
        }
        return normalized
            .split("/")
            .filter { it.isNotBlank() }
            .joinToString(" › ")
    }

    private fun pcmEncodingToBits(encoding: Int): Int? = when (encoding) {
        AudioFormat.ENCODING_PCM_8BIT -> 8
        AudioFormat.ENCODING_PCM_16BIT -> 16
        AudioFormat.ENCODING_PCM_FLOAT -> 32
        21 -> 24 // ENCODING_PCM_24BIT_PACKED (API 31+)
        22 -> 32 // ENCODING_PCM_32BIT (API 31+)
        else -> null
    }

    private fun formatCodecLabel(mime: String, fallbackBadge: String): String {
        val m = mime.lowercase()
        return when {
            m.contains("mp4a") || m.contains("aac") -> "AAC"
            m.contains("mpeg") || m.contains("mp3") -> "MP3"
            m.contains("flac") -> "FLAC"
            m.contains("opus") -> "Opus"
            m.contains("vorbis") -> "Vorbis"
            m.contains("raw") || m.contains("wav") -> "PCM"
            else -> fallbackBadge
        }
    }

    private fun formatContainerLabel(filePath: String, codecFallback: String): String {
        val ext = filePath.substringAfterLast('.', "").uppercase()
        return when (ext) {
            "M4A" -> "M4A / $codecFallback"
            "MP3" -> "MP3"
            "FLAC" -> "FLAC"
            "WAV" -> "WAV"
            "OGG" -> "OGG"
            "OPUS" -> "OPUS"
            "AAC" -> "AAC"
            else -> codecFallback
        }
    }
}
