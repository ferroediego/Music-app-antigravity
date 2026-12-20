package com.personal.musicapp.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MusicDao {
    // --- Track Metadata & Favorites ---
    @Query("SELECT * FROM track_meta")
    fun observeAllTrackMeta(): Flow<List<TrackMetaEntity>>

    @Query("SELECT trackId FROM track_meta WHERE isFavorite = 1")
    fun observeFavoriteTrackIds(): Flow<List<Long>>

    @Query("SELECT * FROM track_meta WHERE trackId = :trackId LIMIT 1")
    suspend fun getTrackMeta(trackId: Long): TrackMetaEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTrackMeta(meta: TrackMetaEntity)

    @Transaction
    suspend fun toggleFavorite(trackId: Long) {
        val current = getTrackMeta(trackId)
        if (current == null) {
            upsertTrackMeta(TrackMetaEntity(trackId = trackId, isFavorite = true))
        } else {
            upsertTrackMeta(current.copy(isFavorite = !current.isFavorite))
        }
    }

    @Transaction
    suspend fun markFavoritesBatch(trackIds: List<Long>) {
        trackIds.forEach { id ->
            val current = getTrackMeta(id)
            if (current == null) {
                upsertTrackMeta(TrackMetaEntity(trackId = id, isFavorite = true))
            } else if (!current.isFavorite) {
                upsertTrackMeta(current.copy(isFavorite = true))
            }
        }
    }

    @Transaction
    suspend fun recordValidPlay(
        trackId: Long,
        trackTitle: String,
        trackArtist: String,
        durationListenedMs: Long,
        playedAt: Long = System.currentTimeMillis()
    ) {
        val current = getTrackMeta(trackId)
        val updated = if (current == null) {
            TrackMetaEntity(
                trackId = trackId,
                isFavorite = false,
                playCount = 1,
                lastPlayedAt = playedAt
            )
        } else {
            current.copy(
                playCount = current.playCount + 1,
                lastPlayedAt = playedAt
            )
        }
        upsertTrackMeta(updated)
        insertPlayHistory(
            PlayHistoryEntity(
                trackId = trackId,
                trackTitle = trackTitle,
                trackArtist = trackArtist,
                playedAt = playedAt,
                durationListenedMs = durationListenedMs
            )
        )
    }

    @Query("DELETE FROM play_history WHERE trackId = :trackId")
    suspend fun deletePlayHistoryForTrack(trackId: Long)

    @Transaction
    suspend fun clearTrackPlayHistory(trackId: Long) {
        deletePlayHistoryForTrack(trackId)
        val current = getTrackMeta(trackId)
        if (current != null) {
            upsertTrackMeta(current.copy(playCount = 0, lastPlayedAt = null))
        }
    }

    // --- Playlists ---
    @Query("SELECT * FROM playlists ORDER BY createdAt DESC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlist_tracks ORDER BY position ASC")
    fun observeAllPlaylistTracks(): Flow<List<PlaylistTrackCrossRef>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :newName WHERE id = :playlistId")
    suspend fun renamePlaylist(playlistId: Long, newName: String)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Query("SELECT COALESCE(MAX(position), -1) FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun getMaxPlaylistPosition(playlistId: Long): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addTrackToPlaylist(ref: PlaylistTrackCrossRef)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addTracksToPlaylist(refs: List<PlaylistTrackCrossRef>)

    @Transaction
    suspend fun addTracksToPlaylistBatch(playlistId: Long, trackIds: List<Long>) {
        if (trackIds.isEmpty()) return
        val startPos = getMaxPlaylistPosition(playlistId) + 1
        val refs = trackIds.distinct().mapIndexed { offset, trackId ->
            PlaylistTrackCrossRef(
                playlistId = playlistId,
                trackId = trackId,
                position = startPos + offset
            )
        }
        addTracksToPlaylist(refs)
    }

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: Long)

    // --- Play History (50% rule) ---
    @Insert
    suspend fun insertPlayHistory(entry: PlayHistoryEntity)

    @Query("SELECT * FROM play_history ORDER BY playedAt DESC")
    fun observeAllPlayHistory(): Flow<List<PlayHistoryEntity>>

    @Query("SELECT * FROM play_history ORDER BY playedAt DESC LIMIT :limit")
    fun observeRecentHistory(limit: Int = 50): Flow<List<PlayHistoryEntity>>

    @Query("SELECT COUNT(*) FROM play_history")
    fun observeTotalPlays(): Flow<Int>

    // --- Moods & Daily Check-ins (Phase 2) ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMoodCheckIn(checkIn: MoodCheckInEntity)

    @Query("SELECT * FROM mood_checkins ORDER BY timestamp DESC LIMIT :limit")
    fun observeMoodCheckIns(limit: Int = 120): Flow<List<MoodCheckInEntity>>

    @Query("SELECT * FROM track_moods")
    fun observeAllTrackMoods(): Flow<List<TrackMoodCrossRef>>

    @Query("SELECT moodKey FROM track_moods WHERE trackId = :trackId")
    suspend fun getMoodKeysForTrack(trackId: Long): List<String>

    @Query("SELECT * FROM track_moods WHERE trackId = :trackId AND moodKey = :moodKey LIMIT 1")
    suspend fun getTrackMood(trackId: Long, moodKey: String): TrackMoodCrossRef?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTrackMood(ref: TrackMoodCrossRef)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTrackMoodsBatch(refs: List<TrackMoodCrossRef>)

    @Query("DELETE FROM track_moods WHERE trackId = :trackId AND moodKey = :moodKey")
    suspend fun deleteTrackMood(trackId: Long, moodKey: String)

    @Transaction
    suspend fun toggleTrackMood(
        trackId: Long,
        moodKey: String,
        valence: Float,
        arousal: Float
    ) {
        val existing = getTrackMood(trackId, moodKey)
        if (existing != null) {
            deleteTrackMood(trackId, moodKey)
        } else {
            upsertTrackMood(
                TrackMoodCrossRef(
                    trackId = trackId,
                    moodKey = moodKey,
                    valence = valence,
                    arousal = arousal
                )
            )
        }
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMoodTag(tag: MoodTagEntity)

    @Query("SELECT * FROM mood_tags")
    fun observeAllMoodTags(): Flow<List<MoodTagEntity>>

    // --- Custom DSP Presets (Phase 3) ---
    @Query("SELECT * FROM custom_dsp_presets ORDER BY createdAt ASC")
    fun observeCustomDspPresets(): Flow<List<CustomDspPresetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomDspPreset(preset: CustomDspPresetEntity): Long

    @Update
    suspend fun updateCustomDspPreset(preset: CustomDspPresetEntity)

    @Query("UPDATE custom_dsp_presets SET name = :newName WHERE id = :presetId")
    suspend fun renameCustomDspPreset(presetId: Long, newName: String)

    @Query("DELETE FROM custom_dsp_presets WHERE id = :presetId")
    suspend fun deleteCustomDspPreset(presetId: Long)

    // --- Local Track Metadata Overrides (Phase 3) ---
    @Query("SELECT * FROM track_metadata_overrides")
    fun observeAllTrackOverrides(): Flow<List<TrackMetadataOverrideEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTrackOverride(overrideEntity: TrackMetadataOverrideEntity)

    @Query("DELETE FROM track_metadata_overrides WHERE trackId = :trackId")
    suspend fun deleteTrackOverride(trackId: Long)

    // --- Track Speed Automation Timelines (Phase 3.5) ---
    @Query("SELECT * FROM track_speed_automations")
    fun observeAllSpeedAutomations(): Flow<List<TrackSpeedAutomationEntity>>

    @Query("SELECT * FROM track_speed_automations WHERE trackId = :trackId LIMIT 1")
    suspend fun getSpeedAutomation(trackId: Long): TrackSpeedAutomationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSpeedAutomation(entity: TrackSpeedAutomationEntity)

    @Query("DELETE FROM track_speed_automations WHERE trackId = :trackId")
    suspend fun deleteSpeedAutomation(trackId: Long)

    // --- Backup & Restore Snapshot / Batch / Clear Helpers (no schema change) ---
    @Query("SELECT * FROM track_meta")
    suspend fun getAllTrackMetaOnce(): List<TrackMetaEntity>

    @Query("SELECT * FROM playlists ORDER BY createdAt ASC")
    suspend fun getAllPlaylistsOnce(): List<PlaylistEntity>

    @Query("SELECT * FROM playlist_tracks ORDER BY playlistId ASC, position ASC")
    suspend fun getAllPlaylistTracksOnce(): List<PlaylistTrackCrossRef>

    @Query("SELECT * FROM track_moods")
    suspend fun getAllTrackMoodsOnce(): List<TrackMoodCrossRef>

    @Query("SELECT * FROM mood_checkins ORDER BY timestamp ASC")
    suspend fun getAllMoodCheckInsOnce(): List<MoodCheckInEntity>

    @Query("SELECT * FROM play_history ORDER BY playedAt ASC")
    suspend fun getAllPlayHistoryOnce(): List<PlayHistoryEntity>

    @Query("SELECT * FROM custom_dsp_presets ORDER BY createdAt ASC")
    suspend fun getAllCustomDspPresetsOnce(): List<CustomDspPresetEntity>

    @Query("SELECT * FROM track_metadata_overrides")
    suspend fun getAllTrackOverridesOnce(): List<TrackMetadataOverrideEntity>

    @Query("SELECT * FROM track_speed_automations")
    suspend fun getAllSpeedAutomationsOnce(): List<TrackSpeedAutomationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTrackMetaBatch(items: List<TrackMetaEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlayHistoryBatch(items: List<PlayHistoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMoodCheckInsBatch(items: List<MoodCheckInEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomDspPresetsBatch(items: List<CustomDspPresetEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTrackOverridesBatch(items: List<TrackMetadataOverrideEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSpeedAutomationsBatch(items: List<TrackSpeedAutomationEntity>)

    @Query("DELETE FROM playlist_tracks")
    suspend fun deleteAllPlaylistTracks()

    @Query("DELETE FROM playlists")
    suspend fun deleteAllPlaylists()

    @Query("DELETE FROM track_meta")
    suspend fun deleteAllTrackMeta()

    @Query("DELETE FROM track_moods")
    suspend fun deleteAllTrackMoods()

    @Query("DELETE FROM mood_checkins")
    suspend fun deleteAllMoodCheckIns()

    @Query("DELETE FROM play_history")
    suspend fun deleteAllPlayHistory()

    @Query("DELETE FROM custom_dsp_presets")
    suspend fun deleteAllCustomDspPresets()

    @Query("DELETE FROM track_metadata_overrides")
    suspend fun deleteAllTrackOverrides()

    @Query("DELETE FROM track_speed_automations")
    suspend fun deleteAllSpeedAutomations()
}
