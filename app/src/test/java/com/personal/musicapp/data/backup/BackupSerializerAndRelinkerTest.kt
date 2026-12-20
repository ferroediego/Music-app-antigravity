package com.personal.musicapp.data.backup

import com.personal.musicapp.data.model.DefaultSmartPlaylists
import com.personal.musicapp.data.model.SmartPlaylistDefinition
import com.personal.musicapp.data.model.SmartPlaylistRule
import com.personal.musicapp.data.model.SmartPlaylistSortOrder
import com.personal.musicapp.data.prefs.GameQualityMode
import com.personal.musicapp.data.prefs.ThemeMode
import com.personal.musicapp.data.prefs.VisualizerStyle
import com.personal.musicapp.data.model.TrackSortOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupSerializerAndRelinkerTest {

    @Test
    fun roundTripEncodeDecode_preservesAllFieldsIncludingAmbientMasterAndSmartPlaylists() {
        val customSmart = SmartPlaylistDefinition(
            id = "custom_focus",
            name = "Foco Noturno",
            rule = SmartPlaylistRule(
                moodKey = "foco",
                favoritesOnly = true,
                minDurationMs = 120_000L,
                minPlays = 2,
                sortBy = SmartPlaylistSortOrder.MOST_PLAYED,
                limit = 15
            ),
            isBuiltIn = false,
            isHidden = false,
            accentArgb = 0xFF3B82F6L
        )
        val payload = PulseBackupPayload(
            schemaVersion = BACKUP_SCHEMA_VERSION,
            appVersion = BACKUP_APP_VERSION,
            exportedAt = 1_766_000_000_000L,
            trackFingerprints = listOf(
                TrackFingerprint(10L, "RELAX.m4a", 92_000L, "RELAX", "Lo-Fi")
            ),
            playlists = listOf(
                BackupPlaylist("Noite", 1000L, listOf(10L, 20L))
            ),
            trackMeta = listOf(
                BackupTrackMeta(10L, isFavorite = true, playCount = 7, lastPlayedAt = 5000L)
            ),
            playHistory = listOf(
                BackupPlayHistory(10L, "RELAX", "Lo-Fi", 5000L, 92_000L)
            ),
            trackMoods = listOf(
                BackupTrackMood(10L, "relaxado", 0.35f, -0.6f, 2000L)
            ),
            moodCheckIns = listOf(
                BackupMoodCheckIn(3000L, 0.2f, -0.5f, "Relaxado", "Paz")
            ),
            customDspPresets = listOf(
                BackupCustomDspPreset(
                    name = "Chuva Slowed",
                    speed = 0.85f,
                    pitch = 0.85f,
                    linkSpeedPitch = true,
                    reverbPreset = "MEDIUM",
                    eqEnabled = true,
                    eqBandsSerialized = "0:150,1:-100",
                    audio8DEnabled = true,
                    audio8DRotationHz = 0.25f,
                    rainVolume = 0.7f,
                    windVolume = 0.2f,
                    fireplaceVolume = 0.0f,
                    vinylVolume = 0.4f,
                    ambientMasterVolume = 1.35f,
                    createdAt = 4000L
                )
            ),
            trackMetadataOverrides = listOf(
                BackupTrackOverride(
                    trackId = 10L,
                    title = "RELAX (Edit)",
                    artist = "Lo-Fi Artist",
                    album = "Chill",
                    albumArtist = null,
                    composer = null,
                    genre = "Lo-Fi",
                    lyricist = null,
                    trackNumber = "1",
                    discNumber = "1",
                    year = "2026",
                    comment = "override",
                    updatedAt = 6000L
                )
            ),
            trackSpeedAutomations = listOf(
                BackupSpeedAutomation(
                    trackId = 10L,
                    enabled = true,
                    segmentsSerialized = "0:45000:0.85:0.85:0.5",
                    updatedAt = 7000L
                )
            ),
            smartPlaylists = DefaultSmartPlaylists.all() + customSmart,
            gameHighScores = mapOf("flappy" to 24, "stroop_focus" to 19, "schulte_grid" to 820),
            preferences = BackupPreferences(
                themeMode = ThemeMode.LIGHT.name,
                useDynamicAlbumColors = false,
                accentColorArgb = 0xFFEC4899L,
                dailyCheckInEnabled = false,
                gameTargetFps = 30,
                gameQualityMode = GameQualityMode.BALANCED.name,
                fadeOutSeconds = 4,
                fadeInSeconds = 3,
                trackSortOrder = TrackSortOrder.MOST_PLAYED.name,
                ambientMasterVolume = 1.25f,
                lockScreenPickerEnabled = true,
                lockScreenAutoOpenOnScreenOn = false,
                visualizerStyle = VisualizerStyle.RING.name,
                visualizerReactiveAudio = true
            )
        )

        val json = BackupSerializer.encode(payload)
        val decodedResult = BackupSerializer.decode(json)
        assertTrue(decodedResult.isSuccess)
        val decoded = decodedResult.getOrThrow()

        assertEquals(BACKUP_SCHEMA_VERSION, decoded.schemaVersion)
        assertEquals(BACKUP_APP_VERSION, decoded.appVersion)
        assertEquals(1, decoded.playlists.size)
        assertEquals("Noite", decoded.playlists[0].name)
        assertEquals(1.35f, decoded.customDspPresets[0].ambientMasterVolume, 0.001f)
        assertEquals(1.25f, decoded.preferences.ambientMasterVolume, 0.001f)
        assertEquals(VisualizerStyle.RING.name, decoded.preferences.visualizerStyle)
        assertTrue(decoded.preferences.visualizerReactiveAudio)
        assertEquals(24, decoded.gameHighScores["flappy"])
        assertEquals(820, decoded.gameHighScores["schulte_grid"])
        assertEquals(DefaultSmartPlaylists.all().size + 1, decoded.smartPlaylists.size)
        assertEquals("Foco Noturno", decoded.smartPlaylists.last().name)
        assertEquals("RELAX (Edit)", decoded.trackMetadataOverrides[0].title)
    }

    @Test
    fun decode_failsGracefullyOnCorruptJsonAndUnsupportedSchema() {
        assertTrue(BackupSerializer.decode("{not-valid-json").isFailure)
        assertTrue(BackupSerializer.decode("[]").isFailure)
        val futureSchema = """{"schemaVersion":99,"appVersion":"9.0.0"}"""
        assertTrue(BackupSerializer.decode(futureSchema).isFailure)
    }

    @Test
    fun trackRelinker_matchesExactId_thenFileNameAndDuration_thenTitleArtistAndDuration() {
        val fingerprints = listOf(
            TrackFingerprint(1L, "songA.mp3", 180_000L, "Song A", "Artist A"),
            TrackFingerprint(2L, "songB.flac", 210_000L, "Song B", "Artist B"),
            TrackFingerprint(3L, "", 150_000L, "Song C", "Artist C"),
            TrackFingerprint(4L, "missing.ogg", 120_000L, "Ghost", "Nobody")
        )
        val deviceTracks = listOf(
            DeviceTrackCandidate(1L, "songA.mp3", 180_500L, "Song A", "Artist A"),
            DeviceTrackCandidate(202L, "SONGB.FLAC", 211_200L, "Song B", "Artist B"),
            DeviceTrackCandidate(303L, "renamed_c.m4a", 149_000L, "song c", "artist c"),
            DeviceTrackCandidate(404L, "other.mp3", 180_000L, "Other", "Someone")
        )

        val map = TrackRelinker.buildRelinkMap(fingerprints, deviceTracks)
        assertEquals(1L, map[1L])
        assertEquals(202L, map[2L])
        assertEquals(303L, map[3L])
        assertNull(map[4L])
    }

    @Test
    fun mergeHelpers_preserveFavoritesHighestCountsAndScoresAndUniqueSmartPlaylists() {
        val mergedMeta = TrackRelinker.mergeTrackMeta(
            existing = BackupTrackMeta(10L, isFavorite = false, playCount = 5, lastPlayedAt = 200L),
            incoming = BackupTrackMeta(10L, isFavorite = true, playCount = 3, lastPlayedAt = 500L)
        )
        assertTrue(mergedMeta.isFavorite)
        assertEquals(5, mergedMeta.playCount)
        assertEquals(500L, mergedMeta.lastPlayedAt)

        val mergedScores = TrackRelinker.mergeHighScores(
            existing = mapOf("flappy" to 12, "zen" to 30),
            incoming = mapOf("flappy" to 8, "stroop_focus" to 21)
        )
        assertEquals(12, mergedScores["flappy"])
        assertEquals(30, mergedScores["zen"])
        assertEquals(21, mergedScores["stroop_focus"])

        val existingSmart = DefaultSmartPlaylists.all()
        val incomingSmart = listOf(
            existingSmart.first().copy(name = "ShouldNotOverwrite"),
            SmartPlaylistDefinition("custom_1", "Custom 1", SmartPlaylistRule())
        )
        val mergedSmart = TrackRelinker.mergeSmartPlaylists(existingSmart, incomingSmart)
        assertEquals(existingSmart.size + 1, mergedSmart.size)
        assertEquals(DefaultSmartPlaylists.all().first().name, mergedSmart.first().name)
    }
}
