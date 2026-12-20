package com.personal.musicapp.data.backup

import androidx.room.withTransaction
import com.personal.musicapp.data.local.AppDatabase
import com.personal.musicapp.data.local.CustomDspPresetEntity
import com.personal.musicapp.data.local.MoodCheckInEntity
import com.personal.musicapp.data.local.PlayHistoryEntity
import com.personal.musicapp.data.local.PlaylistEntity
import com.personal.musicapp.data.local.TrackMetaEntity
import com.personal.musicapp.data.local.TrackMetadataOverrideEntity
import com.personal.musicapp.data.local.TrackMoodCrossRef
import com.personal.musicapp.data.local.TrackSpeedAutomationEntity
import com.personal.musicapp.data.model.Track
import com.personal.musicapp.data.prefs.UserPreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * Coordinates transactional Room + DataStore backup export and restore with cross-device track relinking.
 */
class BackupManager(
    private val database: AppDatabase,
    private val preferencesRepository: UserPreferencesRepository
) {
    private val dao = database.musicDao()

    suspend fun exportBackupJson(currentTracks: List<Track>): String = withContext(Dispatchers.IO) {
        val prefs = preferencesRepository.preferencesFlow.first()
        val trackMeta = dao.getAllTrackMetaOnce()
        val playlists = dao.getAllPlaylistsOnce()
        val playlistTracks = dao.getAllPlaylistTracksOnce()
        val trackMoods = dao.getAllTrackMoodsOnce()
        val checkIns = dao.getAllMoodCheckInsOnce()
        val history = dao.getAllPlayHistoryOnce()
        val presets = dao.getAllCustomDspPresetsOnce()
        val overrides = dao.getAllTrackOverridesOnce()
        val automations = dao.getAllSpeedAutomationsOnce()

        val refsByPlaylist = playlistTracks.groupBy { it.playlistId }
        val backupPlaylists = playlists.map { pl ->
            BackupPlaylist(
                name = pl.name,
                createdAt = pl.createdAt,
                trackIds = refsByPlaylist[pl.id].orEmpty().sortedBy { it.position }.map { it.trackId }
            )
        }

        val referencedIds = buildSet {
            trackMeta.forEach { add(it.trackId) }
            playlistTracks.forEach { add(it.trackId) }
            trackMoods.forEach { add(it.trackId) }
            history.forEach { add(it.trackId) }
            overrides.forEach { add(it.trackId) }
            automations.forEach { add(it.trackId) }
        }

        val trackById = currentTracks.associateBy { it.id }
        val historyByTrackId = history.groupBy { it.trackId }
        val fingerprints = referencedIds.sorted().mapNotNull { id ->
            val t = trackById[id]
            if (t != null) {
                TrackFingerprint(
                    trackId = id,
                    fileName = t.filePath.substringAfterLast('/'),
                    durationMs = t.durationMs,
                    title = t.title,
                    artist = t.artist
                )
            } else {
                val h = historyByTrackId[id]?.lastOrNull() ?: return@mapNotNull null
                TrackFingerprint(
                    trackId = id,
                    fileName = "",
                    durationMs = h.durationListenedMs,
                    title = h.trackTitle,
                    artist = h.trackArtist
                )
            }
        }

        val payload = PulseBackupPayload(
            schemaVersion = BACKUP_SCHEMA_VERSION,
            appVersion = BACKUP_APP_VERSION,
            exportedAt = System.currentTimeMillis(),
            trackFingerprints = fingerprints,
            playlists = backupPlaylists,
            trackMeta = trackMeta.map {
                BackupTrackMeta(
                    trackId = it.trackId,
                    isFavorite = it.isFavorite,
                    playCount = it.playCount,
                    lastPlayedAt = it.lastPlayedAt
                )
            },
            playHistory = history.map {
                BackupPlayHistory(
                    trackId = it.trackId,
                    trackTitle = it.trackTitle,
                    trackArtist = it.trackArtist,
                    playedAt = it.playedAt,
                    durationListenedMs = it.durationListenedMs
                )
            },
            trackMoods = trackMoods.map {
                BackupTrackMood(
                    trackId = it.trackId,
                    moodKey = it.moodKey,
                    valence = it.valence,
                    arousal = it.arousal,
                    taggedAt = it.taggedAt
                )
            },
            moodCheckIns = checkIns.map {
                BackupMoodCheckIn(
                    timestamp = it.timestamp,
                    valence = it.valence,
                    arousal = it.arousal,
                    label = it.label,
                    note = it.note
                )
            },
            customDspPresets = presets.map {
                BackupCustomDspPreset(
                    name = it.name,
                    speed = it.speed,
                    pitch = it.pitch,
                    linkSpeedPitch = it.linkSpeedPitch,
                    reverbPreset = it.reverbPreset,
                    eqEnabled = it.eqEnabled,
                    eqBandsSerialized = it.eqBandsSerialized,
                    audio8DEnabled = it.audio8DEnabled,
                    audio8DRotationHz = it.audio8DRotationHz,
                    rainVolume = it.rainVolume,
                    windVolume = it.windVolume,
                    fireplaceVolume = it.fireplaceVolume,
                    vinylVolume = it.vinylVolume,
                    ambientMasterVolume = it.ambientMasterVolume,
                    createdAt = it.createdAt
                )
            },
            trackMetadataOverrides = overrides.map {
                BackupTrackOverride(
                    trackId = it.trackId,
                    title = it.title,
                    artist = it.artist,
                    album = it.album,
                    albumArtist = it.albumArtist,
                    composer = it.composer,
                    genre = it.genre,
                    lyricist = it.lyricist,
                    trackNumber = it.trackNumber,
                    discNumber = it.discNumber,
                    year = it.year,
                    comment = it.comment,
                    updatedAt = it.updatedAt
                )
            },
            trackSpeedAutomations = automations.map {
                BackupSpeedAutomation(
                    trackId = it.trackId,
                    enabled = it.enabled,
                    segmentsSerialized = it.segmentsSerialized,
                    updatedAt = it.updatedAt
                )
            },
            smartPlaylists = prefs.smartPlaylists,
            gameHighScores = prefs.gameHighScores,
            preferences = BackupPreferences.fromUserPreferences(prefs)
        )

        BackupSerializer.encode(payload)
    }

    fun parseAndPreview(rawJson: String): Result<Pair<PulseBackupPayload, BackupPreviewSummary>> {
        return BackupSerializer.decode(rawJson).map { payload ->
            payload to BackupSerializer.summarize(payload)
        }
    }

    suspend fun restoreBackup(
        payload: PulseBackupPayload,
        mode: RestoreMode,
        currentTracks: List<Track>
    ): Result<RestoreResult> = withContext(Dispatchers.IO) {
        runCatching {
            val deviceCandidates = currentTracks.map { t ->
                DeviceTrackCandidate(
                    id = t.id,
                    fileName = t.filePath.substringAfterLast('/'),
                    durationMs = t.durationMs,
                    title = t.title,
                    artist = t.artist
                )
            }
            val relinkMap = TrackRelinker.buildRelinkMap(payload.trackFingerprints, deviceCandidates)
            fun relinkOrSelf(oldId: Long): Long = relinkMap[oldId] ?: oldId

            var restoredPlaylists = 0
            var restoredHistory = 0
            var restoredPresets = 0

            database.withTransaction {
                if (mode == RestoreMode.REPLACE) {
                    dao.deleteAllPlaylistTracks()
                    dao.deleteAllPlaylists()
                    dao.deleteAllTrackMeta()
                    dao.deleteAllTrackMoods()
                    dao.deleteAllMoodCheckIns()
                    dao.deleteAllPlayHistory()
                    dao.deleteAllCustomDspPresets()
                    dao.deleteAllTrackOverrides()
                    dao.deleteAllSpeedAutomations()

                    val metaRows = payload.trackMeta.map {
                        TrackMetaEntity(
                            trackId = relinkOrSelf(it.trackId),
                            isFavorite = it.isFavorite,
                            playCount = it.playCount,
                            lastPlayedAt = it.lastPlayedAt
                        )
                    }.distinctBy { it.trackId }
                    if (metaRows.isNotEmpty()) dao.upsertTrackMetaBatch(metaRows)

                    payload.playlists.forEach { pl ->
                        val newId = dao.insertPlaylist(PlaylistEntity(name = pl.name, createdAt = pl.createdAt))
                        val linkedTrackIds = pl.trackIds.mapNotNull { relinkMap[it] }
                        if (linkedTrackIds.isNotEmpty()) {
                            dao.addTracksToPlaylistBatch(newId, linkedTrackIds)
                        }
                        restoredPlaylists++
                    }

                    val histRows = payload.playHistory.map {
                        PlayHistoryEntity(
                            trackId = relinkOrSelf(it.trackId),
                            trackTitle = it.trackTitle,
                            trackArtist = it.trackArtist,
                            playedAt = it.playedAt,
                            durationListenedMs = it.durationListenedMs
                        )
                    }
                    if (histRows.isNotEmpty()) dao.insertPlayHistoryBatch(histRows)
                    restoredHistory = histRows.size

                    val moodRows = payload.trackMoods.map {
                        TrackMoodCrossRef(
                            trackId = relinkOrSelf(it.trackId),
                            moodKey = it.moodKey,
                            valence = it.valence,
                            arousal = it.arousal,
                            taggedAt = it.taggedAt
                        )
                    }.distinctBy { it.trackId to it.moodKey }
                    if (moodRows.isNotEmpty()) dao.upsertTrackMoodsBatch(moodRows)

                    val checkInRows = payload.moodCheckIns.map {
                        MoodCheckInEntity(
                            timestamp = it.timestamp,
                            valence = it.valence,
                            arousal = it.arousal,
                            label = it.label,
                            note = it.note
                        )
                    }
                    if (checkInRows.isNotEmpty()) dao.insertMoodCheckInsBatch(checkInRows)

                    val presetRows = payload.customDspPresets.map { it.toEntity() }
                    if (presetRows.isNotEmpty()) dao.insertCustomDspPresetsBatch(presetRows)
                    restoredPresets = presetRows.size

                    val overrideRows = payload.trackMetadataOverrides.map {
                        it.toEntity(relinkOrSelf(it.trackId))
                    }.distinctBy { it.trackId }
                    if (overrideRows.isNotEmpty()) dao.upsertTrackOverridesBatch(overrideRows)

                    val autoRows = payload.trackSpeedAutomations.map {
                        TrackSpeedAutomationEntity(
                            trackId = relinkOrSelf(it.trackId),
                            enabled = it.enabled,
                            segmentsSerialized = it.segmentsSerialized,
                            updatedAt = it.updatedAt
                        )
                    }.distinctBy { it.trackId }
                    if (autoRows.isNotEmpty()) dao.upsertSpeedAutomationsBatch(autoRows)
                } else {
                    // Safe MERGE mode
                    val existingMeta = dao.getAllTrackMetaOnce().associate { it.trackId to it.toBackup() }
                    val mergedMeta = payload.trackMeta.map { incoming ->
                        val targetId = relinkOrSelf(incoming.trackId)
                        val merged = TrackRelinker.mergeTrackMeta(
                            existing = existingMeta[targetId],
                            incoming = incoming.copy(trackId = targetId)
                        )
                        TrackMetaEntity(
                            trackId = merged.trackId,
                            isFavorite = merged.isFavorite,
                            playCount = merged.playCount,
                            lastPlayedAt = merged.lastPlayedAt
                        )
                    }
                    if (mergedMeta.isNotEmpty()) dao.upsertTrackMetaBatch(mergedMeta)

                    val existingPlaylistsByName = dao.getAllPlaylistsOnce()
                        .associateBy { it.name.trim().lowercase() }
                    payload.playlists.forEach { pl ->
                        val key = pl.name.trim().lowercase()
                        val existing = existingPlaylistsByName[key]
                        val targetPlaylistId = existing?.id
                            ?: dao.insertPlaylist(PlaylistEntity(name = pl.name, createdAt = pl.createdAt))
                        val linkedIds = pl.trackIds.mapNotNull { relinkMap[it] }
                        if (linkedIds.isNotEmpty()) {
                            dao.addTracksToPlaylistBatch(targetPlaylistId, linkedIds)
                        }
                        if (existing == null || linkedIds.isNotEmpty()) {
                            restoredPlaylists++
                        }
                    }

                    val existingHistoryKeys = dao.getAllPlayHistoryOnce()
                        .map { it.trackId to it.playedAt }
                        .toHashSet()
                    val newHistory = payload.playHistory.mapNotNull { h ->
                        val targetId = relinkOrSelf(h.trackId)
                        val dedupeKey = targetId to h.playedAt
                        if (!existingHistoryKeys.add(dedupeKey)) return@mapNotNull null
                        PlayHistoryEntity(
                            trackId = targetId,
                            trackTitle = h.trackTitle,
                            trackArtist = h.trackArtist,
                            playedAt = h.playedAt,
                            durationListenedMs = h.durationListenedMs
                        )
                    }
                    if (newHistory.isNotEmpty()) dao.insertPlayHistoryBatch(newHistory)
                    restoredHistory = newHistory.size

                    val moodRows = payload.trackMoods.map {
                        TrackMoodCrossRef(
                            trackId = relinkOrSelf(it.trackId),
                            moodKey = it.moodKey,
                            valence = it.valence,
                            arousal = it.arousal,
                            taggedAt = it.taggedAt
                        )
                    }.distinctBy { it.trackId to it.moodKey }
                    if (moodRows.isNotEmpty()) dao.upsertTrackMoodsBatch(moodRows)

                    val existingCheckInKeys = dao.getAllMoodCheckInsOnce()
                        .map { it.timestamp to it.label }
                        .toHashSet()
                    val newCheckIns = payload.moodCheckIns.mapNotNull { ci ->
                        val key = ci.timestamp to ci.label
                        if (!existingCheckInKeys.add(key)) return@mapNotNull null
                        MoodCheckInEntity(
                            timestamp = ci.timestamp,
                            valence = ci.valence,
                            arousal = ci.arousal,
                            label = ci.label,
                            note = ci.note
                        )
                    }
                    if (newCheckIns.isNotEmpty()) dao.insertMoodCheckInsBatch(newCheckIns)

                    val existingPresetNames = dao.getAllCustomDspPresetsOnce()
                        .map { it.name.trim().lowercase() }
                        .toHashSet()
                    val newPresets = payload.customDspPresets
                        .filter { existingPresetNames.add(it.name.trim().lowercase()) }
                        .map { it.toEntity() }
                    if (newPresets.isNotEmpty()) dao.insertCustomDspPresetsBatch(newPresets)
                    restoredPresets = newPresets.size

                    val overrideRows = payload.trackMetadataOverrides.map {
                        it.toEntity(relinkOrSelf(it.trackId))
                    }.distinctBy { it.trackId }
                    if (overrideRows.isNotEmpty()) dao.upsertTrackOverridesBatch(overrideRows)

                    val autoRows = payload.trackSpeedAutomations.map {
                        TrackSpeedAutomationEntity(
                            trackId = relinkOrSelf(it.trackId),
                            enabled = it.enabled,
                            segmentsSerialized = it.segmentsSerialized,
                            updatedAt = it.updatedAt
                        )
                    }.distinctBy { it.trackId }
                    if (autoRows.isNotEmpty()) dao.upsertSpeedAutomationsBatch(autoRows)
                }
            }

            preferencesRepository.applyRestoredPreferences(
                restored = payload.preferences.toUserPreferences(),
                incomingSmartPlaylists = payload.smartPlaylists,
                incomingHighScores = payload.gameHighScores,
                replace = (mode == RestoreMode.REPLACE)
            )

            RestoreResult(
                relinkedTracks = relinkMap.size,
                restoredPlaylists = restoredPlaylists,
                restoredHistory = restoredHistory,
                restoredPresets = restoredPresets
            )
        }
    }

    private fun TrackMetaEntity.toBackup() = BackupTrackMeta(
        trackId = trackId,
        isFavorite = isFavorite,
        playCount = playCount,
        lastPlayedAt = lastPlayedAt
    )

    private fun BackupCustomDspPreset.toEntity() = CustomDspPresetEntity(
        name = name,
        speed = speed,
        pitch = pitch,
        linkSpeedPitch = linkSpeedPitch,
        reverbPreset = reverbPreset,
        eqEnabled = eqEnabled,
        eqBandsSerialized = eqBandsSerialized,
        audio8DEnabled = audio8DEnabled,
        audio8DRotationHz = audio8DRotationHz,
        rainVolume = rainVolume,
        windVolume = windVolume,
        fireplaceVolume = fireplaceVolume,
        vinylVolume = vinylVolume,
        ambientMasterVolume = ambientMasterVolume,
        createdAt = createdAt
    )

    private fun BackupTrackOverride.toEntity(targetTrackId: Long) = TrackMetadataOverrideEntity(
        trackId = targetTrackId,
        title = title,
        artist = artist,
        album = album,
        albumArtist = albumArtist,
        composer = composer,
        genre = genre,
        lyricist = lyricist,
        trackNumber = trackNumber,
        discNumber = discNumber,
        year = year,
        comment = comment,
        updatedAt = updatedAt
    )
}
