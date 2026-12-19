package com.personal.musicapp.data.scanner

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.personal.musicapp.data.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class MediaStoreScanner(private val context: Context) {

    private val supportedExtensions = setOf("mp3", "flac", "wav", "ogg", "m4a", "opus", "aac")

    suspend fun scanAudioFiles(): List<Track> = withContext(Dispatchers.IO) {
        val tracks = mutableListOf<Track>()

        val collection: Uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.DATE_MODIFIED,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.IS_MUSIC
        )

        val selection = "${MediaStore.Audio.Media.DURATION} >= ?"
        val selectionArgs = arrayOf("5000") // Ignore tiny notification/UI sounds < 5s
        val sortOrder = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"

        val albumArtBaseUri = Uri.parse("content://media/external/audio/albumart")

        context.contentResolver.query(
            collection,
            projection,
            selection,
            selectionArgs,
            sortOrder
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val dataCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
            val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
            val dateAddedCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
            val dateModifiedCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_MODIFIED)
            val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
            val isMusicCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.IS_MUSIC)

            while (cursor.moveToNext()) {
                val filePath = cursor.getString(dataCol).orEmpty()
                val ext = filePath.substringAfterLast('.', "").lowercase()
                val isMusic = cursor.getInt(isMusicCol) != 0
                val mimeType = cursor.getString(mimeCol).orEmpty()

                if (!isMusic && ext !in supportedExtensions) continue
                // Skip WhatsApp voice notes / Android system sounds unless explicitly music
                if (filePath.contains("/WhatsApp Audio/Sent", ignoreCase = true) ||
                    filePath.contains("/Notifications/", ignoreCase = true) ||
                    filePath.contains("/Ringtones/", ignoreCase = true) ||
                    filePath.contains("/Alarms/", ignoreCase = true)
                ) {
                    continue
                }

                val id = cursor.getLong(idCol)
                val albumId = cursor.getLong(albumIdCol)
                val rawTitle = cursor.getString(titleCol).orEmpty().trim()
                val rawArtist = cursor.getString(artistCol).orEmpty().trim()
                val rawAlbum = cursor.getString(albumCol).orEmpty().trim()
                val durationMs = cursor.getLong(durationCol)
                val dateAdded = cursor.getLong(dateAddedCol)
                val dateModified = cursor.getLong(dateModifiedCol)
                val sizeBytes = cursor.getLong(sizeCol)

                val file = File(filePath)
                val parentFile = file.parentFile
                val folderPath = parentFile?.absolutePath ?: "/"
                val folderName = parentFile?.name?.ifBlank { "Armazenamento" } ?: "Armazenamento"

                val title = rawTitle.ifBlank { file.nameWithoutExtension.ifBlank { "Faixa desconhecida" } }
                val artist = if (rawArtist.isBlank() || rawArtist == "<unknown>") {
                    "Artista desconhecido"
                } else {
                    rawArtist
                }
                val album = if (rawAlbum.isBlank() || rawAlbum == "<unknown>") {
                    folderName
                } else {
                    rawAlbum
                }

                val contentUri = ContentUris.withAppendedId(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    id
                )
                val albumArtUri = ContentUris.withAppendedId(albumArtBaseUri, albumId)

                tracks.add(
                    Track(
                        id = id,
                        uri = contentUri,
                        title = title,
                        artist = artist,
                        album = album,
                        albumId = albumId,
                        albumArtUri = albumArtUri,
                        durationMs = durationMs,
                        filePath = filePath,
                        folderName = folderName,
                        folderPath = folderPath,
                        mimeType = mimeType,
                        dateAddedSec = dateAdded,
                        dateModifiedSec = dateModified,
                        sizeBytes = sizeBytes
                    )
                )
            }
        }

        tracks
    }
}
