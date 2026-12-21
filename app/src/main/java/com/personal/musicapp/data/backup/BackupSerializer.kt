package com.personal.musicapp.data.backup

import com.personal.musicapp.data.model.SmartPlaylistCodec

/**
 * Versioned JSON serializer/validator for Pulse Music offline backups (schemaVersion = 1).
 */
object BackupSerializer {

    fun encode(payload: PulseBackupPayload): String {
        val scoresObj = JsonValue.JsonObj(
            payload.gameHighScores.entries
                .sortedBy { it.key }
                .associate { (k, v) -> k to MinimalJson.of(v) }
        )

        val p = payload.preferences
        val prefsObj = MinimalJson.jsonObjOf(
            "themeMode" to MinimalJson.of(p.themeMode),
            "useDynamicAlbumColors" to MinimalJson.of(p.useDynamicAlbumColors),
            "accentColorArgb" to MinimalJson.of(p.accentColorArgb),
            "dailyCheckInEnabled" to MinimalJson.of(p.dailyCheckInEnabled),
            "gameTargetFps" to MinimalJson.of(p.gameTargetFps),
            "gameQualityMode" to MinimalJson.of(p.gameQualityMode),
            "fadeOutSeconds" to MinimalJson.of(p.fadeOutSeconds),
            "fadeInSeconds" to MinimalJson.of(p.fadeInSeconds),
            "trackSortOrder" to MinimalJson.of(p.trackSortOrder),
            "ambientMasterVolume" to MinimalJson.of(p.ambientMasterVolume),
            "lockScreenPickerEnabled" to MinimalJson.of(p.lockScreenPickerEnabled),
            "lockScreenAutoOpenOnScreenOn" to MinimalJson.of(p.lockScreenAutoOpenOnScreenOn),
            "visualizerStyle" to MinimalJson.of(p.visualizerStyle),
            "visualizerReactiveAudio" to MinimalJson.of(p.visualizerReactiveAudio),
            "trackTitleDisplayMode" to MinimalJson.of(p.trackTitleDisplayMode)
        )

        val root = MinimalJson.jsonObjOf(
            "schemaVersion" to MinimalJson.of(payload.schemaVersion),
            "appVersion" to MinimalJson.of(payload.appVersion),
            "exportedAt" to MinimalJson.of(payload.exportedAt),
            "trackFingerprints" to MinimalJson.arr(
                payload.trackFingerprints.map { fp ->
                    MinimalJson.jsonObjOf(
                        "trackId" to MinimalJson.of(fp.trackId),
                        "fileName" to MinimalJson.of(fp.fileName),
                        "durationMs" to MinimalJson.of(fp.durationMs),
                        "title" to MinimalJson.of(fp.title),
                        "artist" to MinimalJson.of(fp.artist)
                    )
                }
            ),
            "playlists" to MinimalJson.arr(
                payload.playlists.map { pl ->
                    MinimalJson.jsonObjOf(
                        "name" to MinimalJson.of(pl.name),
                        "createdAt" to MinimalJson.of(pl.createdAt),
                        "trackIds" to MinimalJson.arr(pl.trackIds.map { MinimalJson.of(it) })
                    )
                }
            ),
            "trackMeta" to MinimalJson.arr(
                payload.trackMeta.map { m ->
                    MinimalJson.jsonObjOf(
                        "trackId" to MinimalJson.of(m.trackId),
                        "isFavorite" to MinimalJson.of(m.isFavorite),
                        "playCount" to MinimalJson.of(m.playCount),
                        "lastPlayedAt" to MinimalJson.of(m.lastPlayedAt)
                    )
                }
            ),
            "playHistory" to MinimalJson.arr(
                payload.playHistory.map { h ->
                    MinimalJson.jsonObjOf(
                        "trackId" to MinimalJson.of(h.trackId),
                        "trackTitle" to MinimalJson.of(h.trackTitle),
                        "trackArtist" to MinimalJson.of(h.trackArtist),
                        "playedAt" to MinimalJson.of(h.playedAt),
                        "durationListenedMs" to MinimalJson.of(h.durationListenedMs)
                    )
                }
            ),
            "trackMoods" to MinimalJson.arr(
                payload.trackMoods.map { tm ->
                    MinimalJson.jsonObjOf(
                        "trackId" to MinimalJson.of(tm.trackId),
                        "moodKey" to MinimalJson.of(tm.moodKey),
                        "valence" to MinimalJson.of(tm.valence),
                        "arousal" to MinimalJson.of(tm.arousal),
                        "taggedAt" to MinimalJson.of(tm.taggedAt)
                    )
                }
            ),
            "moodCheckIns" to MinimalJson.arr(
                payload.moodCheckIns.map { ci ->
                    MinimalJson.jsonObjOf(
                        "timestamp" to MinimalJson.of(ci.timestamp),
                        "valence" to MinimalJson.of(ci.valence),
                        "arousal" to MinimalJson.of(ci.arousal),
                        "label" to MinimalJson.of(ci.label),
                        "note" to MinimalJson.of(ci.note)
                    )
                }
            ),
            "customDspPresets" to MinimalJson.arr(
                payload.customDspPresets.map { pr ->
                    MinimalJson.jsonObjOf(
                        "name" to MinimalJson.of(pr.name),
                        "speed" to MinimalJson.of(pr.speed),
                        "pitch" to MinimalJson.of(pr.pitch),
                        "linkSpeedPitch" to MinimalJson.of(pr.linkSpeedPitch),
                        "reverbPreset" to MinimalJson.of(pr.reverbPreset),
                        "eqEnabled" to MinimalJson.of(pr.eqEnabled),
                        "eqBandsSerialized" to MinimalJson.of(pr.eqBandsSerialized),
                        "audio8DEnabled" to MinimalJson.of(pr.audio8DEnabled),
                        "audio8DRotationHz" to MinimalJson.of(pr.audio8DRotationHz),
                        "rainVolume" to MinimalJson.of(pr.rainVolume),
                        "windVolume" to MinimalJson.of(pr.windVolume),
                        "fireplaceVolume" to MinimalJson.of(pr.fireplaceVolume),
                        "vinylVolume" to MinimalJson.of(pr.vinylVolume),
                        "ambientMasterVolume" to MinimalJson.of(pr.ambientMasterVolume),
                        "createdAt" to MinimalJson.of(pr.createdAt)
                    )
                }
            ),
            "trackMetadataOverrides" to MinimalJson.arr(
                payload.trackMetadataOverrides.map { ov ->
                    MinimalJson.jsonObjOf(
                        "trackId" to MinimalJson.of(ov.trackId),
                        "title" to MinimalJson.of(ov.title),
                        "artist" to MinimalJson.of(ov.artist),
                        "album" to MinimalJson.of(ov.album),
                        "albumArtist" to MinimalJson.of(ov.albumArtist),
                        "composer" to MinimalJson.of(ov.composer),
                        "genre" to MinimalJson.of(ov.genre),
                        "lyricist" to MinimalJson.of(ov.lyricist),
                        "trackNumber" to MinimalJson.of(ov.trackNumber),
                        "discNumber" to MinimalJson.of(ov.discNumber),
                        "year" to MinimalJson.of(ov.year),
                        "comment" to MinimalJson.of(ov.comment),
                        "updatedAt" to MinimalJson.of(ov.updatedAt)
                    )
                }
            ),
            "trackSpeedAutomations" to MinimalJson.arr(
                payload.trackSpeedAutomations.map { sa ->
                    MinimalJson.jsonObjOf(
                        "trackId" to MinimalJson.of(sa.trackId),
                        "enabled" to MinimalJson.of(sa.enabled),
                        "segmentsSerialized" to MinimalJson.of(sa.segmentsSerialized),
                        "updatedAt" to MinimalJson.of(sa.updatedAt)
                    )
                }
            ),
            "smartPlaylists" to SmartPlaylistCodec.toJsonArray(payload.smartPlaylists),
            "gameHighScores" to scoresObj,
            "preferences" to prefsObj
        )

        return MinimalJson.stringify(root, indentStep = 2)
    }

    fun decode(rawJson: String): Result<PulseBackupPayload> = runCatching {
        val root = MinimalJson.parse(rawJson).getOrElse { err ->
            throw IllegalArgumentException("Arquivo de backup inválido ou corrompido: ${err.message}")
        } as? JsonValue.JsonObj
            ?: throw IllegalArgumentException("Estrutura inválida: esperado um objeto JSON na raiz.")

        val schemaVersion = root.int("schemaVersion")
            ?: throw IllegalArgumentException("Backup inválido: campo 'schemaVersion' ausente.")
        if (schemaVersion != BACKUP_SCHEMA_VERSION) {
            throw IllegalArgumentException(
                "Versão de backup não suportada (schemaVersion=$schemaVersion). Esperado: $BACKUP_SCHEMA_VERSION."
            )
        }

        val appVersion = root.str("appVersion").orEmpty().ifBlank { "1.0.0" }
        val exportedAt = root.long("exportedAt") ?: 0L

        val fingerprints = root.arr("trackFingerprints").orEmpty().mapNotNull { v ->
            val o = v as? JsonValue.JsonObj ?: return@mapNotNull null
            val id = o.long("trackId") ?: return@mapNotNull null
            TrackFingerprint(
                trackId = id,
                fileName = o.str("fileName").orEmpty(),
                durationMs = o.long("durationMs") ?: 0L,
                title = o.str("title").orEmpty(),
                artist = o.str("artist").orEmpty()
            )
        }

        val playlists = root.arr("playlists").orEmpty().mapNotNull { v ->
            val o = v as? JsonValue.JsonObj ?: return@mapNotNull null
            val name = o.str("name")?.trim().orEmpty()
            if (name.isEmpty()) return@mapNotNull null
            val ids = o.arr("trackIds").orEmpty().mapNotNull { (it as? JsonValue.JsonNum)?.toLongOrNull() }
            BackupPlaylist(
                name = name,
                createdAt = o.long("createdAt") ?: System.currentTimeMillis(),
                trackIds = ids
            )
        }

        val trackMeta = root.arr("trackMeta").orEmpty().mapNotNull { v ->
            val o = v as? JsonValue.JsonObj ?: return@mapNotNull null
            val id = o.long("trackId") ?: return@mapNotNull null
            BackupTrackMeta(
                trackId = id,
                isFavorite = o.bool("isFavorite") ?: false,
                playCount = (o.int("playCount") ?: 0).coerceAtLeast(0),
                lastPlayedAt = o.long("lastPlayedAt")
            )
        }

        val playHistory = root.arr("playHistory").orEmpty().mapNotNull { v ->
            val o = v as? JsonValue.JsonObj ?: return@mapNotNull null
            val id = o.long("trackId") ?: return@mapNotNull null
            val playedAt = o.long("playedAt") ?: return@mapNotNull null
            BackupPlayHistory(
                trackId = id,
                trackTitle = o.str("trackTitle").orEmpty(),
                trackArtist = o.str("trackArtist").orEmpty(),
                playedAt = playedAt,
                durationListenedMs = (o.long("durationListenedMs") ?: 0L).coerceAtLeast(0L)
            )
        }

        val trackMoods = root.arr("trackMoods").orEmpty().mapNotNull { v ->
            val o = v as? JsonValue.JsonObj ?: return@mapNotNull null
            val id = o.long("trackId") ?: return@mapNotNull null
            val moodKey = o.str("moodKey")?.trim().orEmpty()
            if (moodKey.isEmpty()) return@mapNotNull null
            BackupTrackMood(
                trackId = id,
                moodKey = moodKey,
                valence = o.float("valence") ?: 0f,
                arousal = o.float("arousal") ?: 0f,
                taggedAt = o.long("taggedAt") ?: System.currentTimeMillis()
            )
        }

        val moodCheckIns = root.arr("moodCheckIns").orEmpty().mapNotNull { v ->
            val o = v as? JsonValue.JsonObj ?: return@mapNotNull null
            val ts = o.long("timestamp") ?: return@mapNotNull null
            BackupMoodCheckIn(
                timestamp = ts,
                valence = o.float("valence") ?: 0f,
                arousal = o.float("arousal") ?: 0f,
                label = o.str("label").orEmpty(),
                note = o.str("note").orEmpty()
            )
        }

        val customPresets = root.arr("customDspPresets").orEmpty().mapNotNull { v ->
            val o = v as? JsonValue.JsonObj ?: return@mapNotNull null
            val name = o.str("name")?.trim().orEmpty()
            if (name.isEmpty()) return@mapNotNull null
            BackupCustomDspPreset(
                name = name,
                speed = (o.float("speed") ?: 1.0f).coerceIn(0.5f, 2.0f),
                pitch = (o.float("pitch") ?: 1.0f).coerceIn(0.5f, 2.0f),
                linkSpeedPitch = o.bool("linkSpeedPitch") ?: false,
                reverbPreset = o.str("reverbPreset") ?: "OFF",
                eqEnabled = o.bool("eqEnabled") ?: false,
                eqBandsSerialized = o.str("eqBandsSerialized").orEmpty(),
                audio8DEnabled = o.bool("audio8DEnabled") ?: false,
                audio8DRotationHz = (o.float("audio8DRotationHz") ?: 0.14f).coerceIn(0.05f, 0.5f),
                rainVolume = (o.float("rainVolume") ?: 0f).coerceIn(0f, 1f),
                windVolume = (o.float("windVolume") ?: 0f).coerceIn(0f, 1f),
                fireplaceVolume = (o.float("fireplaceVolume") ?: 0f).coerceIn(0f, 1f),
                vinylVolume = (o.float("vinylVolume") ?: 0f).coerceIn(0f, 1f),
                ambientMasterVolume = (o.float("ambientMasterVolume") ?: 1.0f).coerceIn(0f, 1.5f),
                createdAt = o.long("createdAt") ?: System.currentTimeMillis()
            )
        }

        val overrides = root.arr("trackMetadataOverrides").orEmpty().mapNotNull { v ->
            val o = v as? JsonValue.JsonObj ?: return@mapNotNull null
            val id = o.long("trackId") ?: return@mapNotNull null
            BackupTrackOverride(
                trackId = id,
                title = o.str("title"),
                artist = o.str("artist"),
                album = o.str("album"),
                albumArtist = o.str("albumArtist"),
                composer = o.str("composer"),
                genre = o.str("genre"),
                lyricist = o.str("lyricist"),
                trackNumber = o.str("trackNumber"),
                discNumber = o.str("discNumber"),
                year = o.str("year"),
                comment = o.str("comment"),
                updatedAt = o.long("updatedAt") ?: System.currentTimeMillis()
            )
        }

        val automations = root.arr("trackSpeedAutomations").orEmpty().mapNotNull { v ->
            val o = v as? JsonValue.JsonObj ?: return@mapNotNull null
            val id = o.long("trackId") ?: return@mapNotNull null
            BackupSpeedAutomation(
                trackId = id,
                enabled = o.bool("enabled") ?: true,
                segmentsSerialized = o.str("segmentsSerialized").orEmpty(),
                updatedAt = o.long("updatedAt") ?: System.currentTimeMillis()
            )
        }

        val smartPlaylists = root.arr("smartPlaylists")
            ?.let { SmartPlaylistCodec.fromJsonArray(it) }
            .orEmpty()

        val scores = linkedMapOf<String, Int>()
        root.obj("gameHighScores")?.entries?.forEach { (k, v) ->
            val score = (v as? JsonValue.JsonNum)?.toLongOrNull()?.toInt()
            if (k.isNotBlank() && score != null && score >= 0) {
                scores[k] = score
            }
        }

        val pObj = root.obj("preferences")
        val prefs = if (pObj != null) {
            BackupPreferences(
                themeMode = pObj.str("themeMode") ?: BackupPreferences().themeMode,
                useDynamicAlbumColors = pObj.bool("useDynamicAlbumColors") ?: true,
                accentColorArgb = pObj.long("accentColorArgb") ?: 0xFF7C5CFFL,
                dailyCheckInEnabled = pObj.bool("dailyCheckInEnabled") ?: true,
                gameTargetFps = pObj.int("gameTargetFps") ?: 60,
                gameQualityMode = pObj.str("gameQualityMode") ?: BackupPreferences().gameQualityMode,
                fadeOutSeconds = pObj.int("fadeOutSeconds") ?: 0,
                fadeInSeconds = pObj.int("fadeInSeconds") ?: 0,
                trackSortOrder = pObj.str("trackSortOrder") ?: BackupPreferences().trackSortOrder,
                ambientMasterVolume = pObj.float("ambientMasterVolume") ?: 1.0f,
                lockScreenPickerEnabled = pObj.bool("lockScreenPickerEnabled") ?: false,
                lockScreenAutoOpenOnScreenOn = pObj.bool("lockScreenAutoOpenOnScreenOn") ?: false,
                visualizerStyle = pObj.str("visualizerStyle") ?: BackupPreferences().visualizerStyle,
                visualizerReactiveAudio = pObj.bool("visualizerReactiveAudio") ?: false,
                trackTitleDisplayMode = pObj.str("trackTitleDisplayMode") ?: BackupPreferences().trackTitleDisplayMode
            )
        } else {
            BackupPreferences()
        }

        PulseBackupPayload(
            schemaVersion = schemaVersion,
            appVersion = appVersion,
            exportedAt = exportedAt,
            trackFingerprints = fingerprints,
            playlists = playlists,
            trackMeta = trackMeta,
            playHistory = playHistory,
            trackMoods = trackMoods,
            moodCheckIns = moodCheckIns,
            customDspPresets = customPresets,
            trackMetadataOverrides = overrides,
            trackSpeedAutomations = automations,
            smartPlaylists = smartPlaylists,
            gameHighScores = scores,
            preferences = prefs
        )
    }

    fun summarize(payload: PulseBackupPayload): BackupPreviewSummary = BackupPreviewSummary(
        schemaVersion = payload.schemaVersion,
        appVersion = payload.appVersion,
        exportedAt = payload.exportedAt,
        playlistCount = payload.playlists.size,
        favoriteCount = payload.trackMeta.count { it.isFavorite },
        playHistoryCount = payload.playHistory.size,
        moodTagCount = payload.trackMoods.size,
        checkInCount = payload.moodCheckIns.size,
        customPresetCount = payload.customDspPresets.size,
        overrideCount = payload.trackMetadataOverrides.size,
        speedAutomationCount = payload.trackSpeedAutomations.size,
        smartPlaylistCount = payload.smartPlaylists.size,
        gameScoreCount = payload.gameHighScores.size
    )
}
