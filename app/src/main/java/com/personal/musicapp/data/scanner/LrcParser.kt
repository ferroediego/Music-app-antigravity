package com.personal.musicapp.data.scanner

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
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

    suspend fun loadLyricsForTrack(
        context: Context,
        audioFilePath: String,
        lyricsTreeUri: String? = null
    ): List<LrcLine> = withContext(Dispatchers.IO) {
        if (audioFilePath.isBlank()) return@withContext emptyList()
        val audioFile = File(audioFilePath)
        val parent = audioFile.parentFile
        val baseName = audioFile.nameWithoutExtension
        val expectedFileName = "$baseName.lrc"

        // 1. Fast direct file lookup in the same folder
        if (parent != null) {
            val directFile = listOf(
                File(parent, "$baseName.lrc"),
                File(parent, "$baseName.LRC")
            ).firstOrNull { it.exists() && it.canRead() }

            if (directFile != null) {
                val parsed = runCatching {
                    parse(directFile.readText(Charsets.UTF_8))
                }.getOrDefault(emptyList())
                if (parsed.isNotEmpty()) return@withContext parsed
            }
        }

        // 2. Android 14 Scoped Storage fallback via user-selected SAF tree URI
        if (!lyricsTreeUri.isNullOrBlank()) {
            val rootDoc = runCatching {
                DocumentFile.fromTreeUri(context, Uri.parse(lyricsTreeUri))
            }.getOrNull() ?: return@withContext emptyList()

            val targetDoc = findLrcInDocumentTree(
                dir = rootDoc,
                expectedFileName = expectedFileName,
                preferredFolderName = parent?.name,
                depth = 0
            )
            if (targetDoc != null) {
                val text = runCatching {
                    context.contentResolver.openInputStream(targetDoc.uri)
                        ?.bufferedReader(Charsets.UTF_8)
                        ?.use { it.readText() }
                }.getOrNull()
                if (!text.isNullOrBlank()) {
                    return@withContext parse(text)
                }
            }
        }

        emptyList()
    }

    private fun findLrcInDocumentTree(
        dir: DocumentFile,
        expectedFileName: String,
        preferredFolderName: String?,
        depth: Int
    ): DocumentFile? {
        if (depth > 2) return null
        val children = runCatching { dir.listFiles() }.getOrDefault(emptyArray())

        // Direct match in current directory
        children.firstOrNull { child ->
            child.isFile && child.name.equals(expectedFileName, ignoreCase = true)
        }?.let { return it }

        // Check preferred subfolder first (matching audio folder name)
        if (!preferredFolderName.isNullOrBlank()) {
            children.firstOrNull { child ->
                child.isDirectory && child.name.equals(preferredFolderName, ignoreCase = true)
            }?.let { preferredDir ->
                findLrcInDocumentTree(preferredDir, expectedFileName, null, depth + 1)?.let { return it }
            }
        }

        // Shallow search in sibling subdirectories (bounded to depth 2)
        for (child in children) {
            if (child.isDirectory && !child.name.equals(preferredFolderName, ignoreCase = true)) {
                findLrcInDocumentTree(child, expectedFileName, null, depth + 1)?.let { return it }
            }
        }
        return null
    }
}
