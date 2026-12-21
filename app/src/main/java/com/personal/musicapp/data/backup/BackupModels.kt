package com.personal.musicapp.data.backup

import com.personal.musicapp.data.model.SmartPlaylistDefinition
import com.personal.musicapp.data.model.TrackSortOrder
import com.personal.musicapp.data.prefs.GameQualityMode
import com.personal.musicapp.data.prefs.ThemeMode
import com.personal.musicapp.data.prefs.TrackTitleDisplayMode
import com.personal.musicapp.data.prefs.UserPreferences
import com.personal.musicapp.data.prefs.VisualizerStyle

const val BACKUP_SCHEMA_VERSION = 1
const val BACKUP_APP_VERSION = "1.0.0"

enum class RestoreMode {
    MERGE,
    REPLACE
}

data class TrackFingerprint(
    val trackId: Long,
    val fileName: String,
    val durationMs: Long,
    val title: String,
    val artist: String
)

data class BackupPlaylist(
    val name: String,
    val createdAt: Long,
    val trackIds: List<Long>
)

data class BackupTrackMeta(
    val trackId: Long,
    val isFavorite: Boolean,
    val playCount: Int,
    val lastPlayedAt: Long?
)

data class BackupPlayHistory(
    val trackId: Long,
    val trackTitle: String,
    val trackArtist: String,
    val playedAt: Long,
    val durationListenedMs: Long
)

data class BackupTrackMood(
    val trackId: Long,
    val moodKey: String,
    val valence: Float,
    val arousal: Float,
    val taggedAt: Long
)

data class BackupMoodCheckIn(
    val timestamp: Long,
    val valence: Float,
    val arousal: Float,
    val label: String,
    val note: String
)

data class BackupCustomDspPreset(
    val name: String,
    val speed: Float,
    val pitch: Float,
    val linkSpeedPitch: Boolean,
    val reverbPreset: String,
    val eqEnabled: Boolean,
    val eqBandsSerialized: String,
    val audio8DEnabled: Boolean,
    val audio8DRotationHz: Float,
    val rainVolume: Float,
    val windVolume: Float,
    val fireplaceVolume: Float,
    val vinylVolume: Float,
    val ambientMasterVolume: Float,
    val createdAt: Long
)

data class BackupTrackOverride(
    val trackId: Long,
    val title: String?,
    val artist: String?,
    val album: String?,
    val albumArtist: String?,
    val composer: String?,
    val genre: String?,
    val lyricist: String?,
    val trackNumber: String?,
    val discNumber: String?,
    val year: String?,
    val comment: String?,
    val updatedAt: Long
)

data class BackupSpeedAutomation(
    val trackId: Long,
    val enabled: Boolean,
    val segmentsSerialized: String,
    val updatedAt: Long
)

data class BackupPreferences(
    val themeMode: String = ThemeMode.AMOLED.name,
    val useDynamicAlbumColors: Boolean = true,
    val accentColorArgb: Long = 0xFF7C5CFFL,
    val dailyCheckInEnabled: Boolean = true,
    val gameTargetFps: Int = 60,
    val gameQualityMode: String = GameQualityMode.LIGHT.name,
    val fadeOutSeconds: Int = 0,
    val fadeInSeconds: Int = 0,
    val trackSortOrder: String = TrackSortOrder.NAME_ASC.name,
    val ambientMasterVolume: Float = 1.0f,
    val lockScreenPickerEnabled: Boolean = false,
    val lockScreenAutoOpenOnScreenOn: Boolean = false,
    val visualizerStyle: String = VisualizerStyle.BARS.name,
    val visualizerReactiveAudio: Boolean = false,
    val trackTitleDisplayMode: String = TrackTitleDisplayMode.EXPANDED.name
) {
    fun toUserPreferences(): UserPreferences = UserPreferences(
        themeMode = runCatching { ThemeMode.valueOf(themeMode) }.getOrDefault(ThemeMode.AMOLED),
        useDynamicAlbumColors = useDynamicAlbumColors,
        accentColorArgb = accentColorArgb,
        dailyCheckInEnabled = dailyCheckInEnabled,
        gameTargetFps = gameTargetFps.coerceIn(30, 60),
        gameQualityMode = runCatching { GameQualityMode.valueOf(gameQualityMode) }.getOrDefault(GameQualityMode.LIGHT),
        fadeOutSeconds = fadeOutSeconds.coerceIn(0, 10),
        fadeInSeconds = fadeInSeconds.coerceIn(0, 10),
        trackSortOrder = runCatching { TrackSortOrder.valueOf(trackSortOrder) }.getOrDefault(TrackSortOrder.NAME_ASC),
        ambientMasterVolume = ambientMasterVolume.coerceIn(0f, 1.5f),
        lockScreenPickerEnabled = lockScreenPickerEnabled,
        lockScreenAutoOpenOnScreenOn = lockScreenPickerEnabled && lockScreenAutoOpenOnScreenOn,
        visualizerStyle = runCatching { VisualizerStyle.valueOf(visualizerStyle) }.getOrDefault(VisualizerStyle.BARS),
        visualizerReactiveAudio = visualizerReactiveAudio,
        trackTitleDisplayMode = runCatching { TrackTitleDisplayMode.valueOf(trackTitleDisplayMode) }
            .getOrDefault(TrackTitleDisplayMode.EXPANDED)
    )

    companion object {
        fun fromUserPreferences(prefs: UserPreferences): BackupPreferences = BackupPreferences(
            themeMode = prefs.themeMode.name,
            useDynamicAlbumColors = prefs.useDynamicAlbumColors,
            accentColorArgb = prefs.accentColorArgb,
            dailyCheckInEnabled = prefs.dailyCheckInEnabled,
            gameTargetFps = prefs.gameTargetFps,
            gameQualityMode = prefs.gameQualityMode.name,
            fadeOutSeconds = prefs.fadeOutSeconds,
            fadeInSeconds = prefs.fadeInSeconds,
            trackSortOrder = prefs.trackSortOrder.name,
            ambientMasterVolume = prefs.ambientMasterVolume,
            lockScreenPickerEnabled = prefs.lockScreenPickerEnabled,
            lockScreenAutoOpenOnScreenOn = prefs.lockScreenAutoOpenOnScreenOn,
            visualizerStyle = prefs.visualizerStyle.name,
            visualizerReactiveAudio = prefs.visualizerReactiveAudio,
            trackTitleDisplayMode = prefs.trackTitleDisplayMode.name
        )
    }
}

data class PulseBackupPayload(
    val schemaVersion: Int = BACKUP_SCHEMA_VERSION,
    val appVersion: String = BACKUP_APP_VERSION,
    val exportedAt: Long = System.currentTimeMillis(),
    val trackFingerprints: List<TrackFingerprint> = emptyList(),
    val playlists: List<BackupPlaylist> = emptyList(),
    val trackMeta: List<BackupTrackMeta> = emptyList(),
    val playHistory: List<BackupPlayHistory> = emptyList(),
    val trackMoods: List<BackupTrackMood> = emptyList(),
    val moodCheckIns: List<BackupMoodCheckIn> = emptyList(),
    val customDspPresets: List<BackupCustomDspPreset> = emptyList(),
    val trackMetadataOverrides: List<BackupTrackOverride> = emptyList(),
    val trackSpeedAutomations: List<BackupSpeedAutomation> = emptyList(),
    val smartPlaylists: List<SmartPlaylistDefinition> = emptyList(),
    val gameHighScores: Map<String, Int> = emptyMap(),
    val preferences: BackupPreferences = BackupPreferences()
)

data class BackupPreviewSummary(
    val schemaVersion: Int,
    val appVersion: String,
    val exportedAt: Long,
    val playlistCount: Int,
    val favoriteCount: Int,
    val playHistoryCount: Int,
    val moodTagCount: Int,
    val checkInCount: Int,
    val customPresetCount: Int,
    val overrideCount: Int,
    val speedAutomationCount: Int,
    val smartPlaylistCount: Int,
    val gameScoreCount: Int
)

data class RestoreResult(
    val relinkedTracks: Int,
    val restoredPlaylists: Int,
    val restoredHistory: Int,
    val restoredPresets: Int
)
