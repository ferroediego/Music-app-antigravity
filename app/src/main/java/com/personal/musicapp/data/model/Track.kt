package com.personal.musicapp.data.model

import android.net.Uri
import androidx.compose.runtime.Immutable

@Immutable
data class Track(
    val id: Long,
    val uri: Uri,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val albumArtUri: Uri,
    val durationMs: Long,
    val filePath: String,
    val folderName: String,
    val folderPath: String,
    val mimeType: String,
    val dateAddedSec: Long,
    val dateModifiedSec: Long = 0L,
    val sizeBytes: Long
) {
    val formatLabel: String
        get() {
            val ext = filePath.substringAfterLast('.', "").uppercase()
            return when {
                ext in listOf("FLAC", "WAV", "OGG", "MP3", "M4A", "OPUS", "AAC") -> ext
                mimeType.contains("flac", ignoreCase = true) -> "FLAC"
                mimeType.contains("wav", ignoreCase = true) -> "WAV"
                mimeType.contains("ogg", ignoreCase = true) -> "OGG"
                mimeType.contains("mpeg", ignoreCase = true) -> "MP3"
                else -> "AUDIO"
            }
        }
}

@Immutable
data class LrcLine(
    val timestampMs: Long,
    val text: String
)

@Immutable
data class AlbumGroup(
    val albumId: Long,
    val name: String,
    val artist: String,
    val albumArtUri: Uri,
    val tracks: List<Track>
)

@Immutable
data class ArtistGroup(
    val name: String,
    val albumArtUri: Uri?,
    val tracks: List<Track>
)

@Immutable
data class FolderGroup(
    val folderPath: String,
    val folderName: String,
    val tracks: List<Track>
)
