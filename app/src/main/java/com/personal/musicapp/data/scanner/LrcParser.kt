package com.personal.musicapp.data.scanner

import com.personal.musicapp.data.model.LrcLine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object LrcParser {

    private val TIME_TAG_REGEX = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val OFFSET_REGEX = Regex("""\[offset:\s*(-?\d+)\s*]""", RegexOption.IGNORE_CASE)

    fun parse(rawText: String): List<LrcLine> {
        if (rawText.isBlank()) return emptyList()

        val offsetMs = OFFSET_REGEX.find(rawText)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
        val result = mutableListOf<LrcLine>()

        rawText.lineSequence().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty()) return@forEach

            val matches = TIME_TAG_REGEX.findAll(trimmed).toList()
            if (matches.isEmpty()) return@forEach

            val lyricText = trimmed.replace(TIME_TAG_REGEX, "").trim()
            if (lyricText.isEmpty()) return@forEach

            matches.forEach { match ->
                val minutes = match.groupValues[1].toLongOrNull() ?: 0L
                val seconds = match.groupValues[2].toLongOrNull() ?: 0L
                val fracRaw = match.groupValues[3]
                val millis = when (fracRaw.length) {
                    0 -> 0L
                    1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
                    2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
                    else -> fracRaw.take(3).toLongOrNull() ?: 0L
                }
                val ts = (minutes * 60_000L + seconds * 1_000L + millis + offsetMs).coerceAtLeast(0L)
                result.add(LrcLine(timestampMs = ts, text = lyricText))
            }
        }

        return result.sortedBy { it.timestampMs }
    }

    fun findActiveLineIndex(lines: List<LrcLine>, positionMs: Long): Int {
        if (lines.isEmpty()) return -1
        var low = 0
        var high = lines.lastIndex
        var active = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (lines[mid].timestampMs <= positionMs) {
                active = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return active
    }

    suspend fun loadLyricsForTrack(audioFilePath: String): List<LrcLine> = withContext(Dispatchers.IO) {
        if (audioFilePath.isBlank()) return@withContext emptyList()
        val audioFile = File(audioFilePath)
        val parent = audioFile.parentFile ?: return@withContext emptyList()
        val baseName = audioFile.nameWithoutExtension

        val candidates = listOf(
            File(parent, "$baseName.lrc"),
            File(parent, "$baseName.LRC")
        )
        val lrcFile = candidates.firstOrNull { it.exists() && it.canRead() }
            ?: return@withContext emptyList()

        runCatching {
            parse(lrcFile.readText(Charsets.UTF_8))
        }.getOrDefault(emptyList())
    }
}
