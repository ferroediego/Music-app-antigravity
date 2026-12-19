package com.personal.musicapp.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "track_meta")
data class TrackMetaEntity(
    @PrimaryKey val trackId: Long,
    val isFavorite: Boolean = false,
    val playCount: Int = 0,
    val lastPlayedAt: Long? = null
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "playlist_tracks",
    primaryKeys = ["playlistId", "trackId"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("playlistId"), Index("trackId")]
)
data class PlaylistTrackCrossRef(
    val playlistId: Long,
    val trackId: Long,
    val position: Int = 0
)

@Entity(
    tableName = "mood_tags",
    indices = [Index("trackId")]
)
data class MoodTagEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val trackId: Long,
    val tag: String,
    val valence: Float = 0f,
    val arousal: Float = 0f
)

@Entity(
    tableName = "track_moods",
    primaryKeys = ["trackId", "moodKey"],
    indices = [Index("trackId"), Index("moodKey")]
)
data class TrackMoodCrossRef(
    val trackId: Long,
    val moodKey: String,
    val valence: Float,
    val arousal: Float,
    val taggedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "mood_checkins")
data class MoodCheckInEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val timestamp: Long = System.currentTimeMillis(),
    val valence: Float,
    val arousal: Float,
    val label: String,
    val note: String = ""
)

@Entity(
    tableName = "play_history",
    indices = [Index("trackId"), Index("playedAt")]
)
data class PlayHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val trackId: Long,
    val trackTitle: String,
    val trackArtist: String,
    val playedAt: Long = System.currentTimeMillis(),
    val durationListenedMs: Long
)
