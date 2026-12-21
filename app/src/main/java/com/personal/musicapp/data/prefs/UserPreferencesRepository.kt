package com.personal.musicapp.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.personal.musicapp.data.backup.TrackRelinker
import com.personal.musicapp.data.model.DefaultSmartPlaylists
import com.personal.musicapp.data.model.GameHighScoresCodec
import com.personal.musicapp.data.model.SmartPlaylistCodec
import com.personal.musicapp.data.model.SmartPlaylistDefinition
import com.personal.musicapp.data.model.TrackSortOrder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "user_preferences")

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
    AMOLED
}

enum class GameQualityMode(val label: String) {
    LIGHT("Leve"),
    BALANCED("Equilibrada")
}

enum class VisualizerStyle(val label: String) {
    OFF("Desligado"),
    BARS("Barras"),
    RING("Anel"),
    WAVE("Onda")
}

enum class TrackTitleDisplayMode(val label: String) {
    COMPACT("Compacto"),
    MARQUEE("Animado"),
    EXPANDED("Expandido")
}

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.AMOLED,
    val useDynamicAlbumColors: Boolean = true,
    val accentColorArgb: Long = 0xFF7C5CFFL,
    val dailyCheckInEnabled: Boolean = true,
    val gameTargetFps: Int = 60,
    val gameQualityMode: GameQualityMode = GameQualityMode.LIGHT,
    val gameHighScores: Map<String, Int> = emptyMap(),
    val lyricsTreeUri: String? = null,
    val lastCheckInDate: String? = null,
    val fadeOutSeconds: Int = 0,
    val fadeInSeconds: Int = 0,
    val trackSortOrder: TrackSortOrder = TrackSortOrder.NAME_ASC,
    val ambientMasterVolume: Float = 1.0f,
    val lockScreenPickerEnabled: Boolean = false,
    val lockScreenAutoOpenOnScreenOn: Boolean = false,
    val visualizerStyle: VisualizerStyle = VisualizerStyle.BARS,
    val visualizerReactiveAudio: Boolean = false,
    val trackTitleDisplayMode: TrackTitleDisplayMode = TrackTitleDisplayMode.EXPANDED,
    val smartPlaylists: List<SmartPlaylistDefinition> = DefaultSmartPlaylists.all()
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_ALBUM_COLORS = booleanPreferencesKey("dynamic_album_colors")
        val ACCENT_COLOR_ARGB = longPreferencesKey("accent_color_argb")
        val DAILY_CHECKIN_ENABLED = booleanPreferencesKey("daily_checkin_enabled")
        val GAME_TARGET_FPS = intPreferencesKey("game_target_fps")
        val GAME_QUALITY_MODE = stringPreferencesKey("game_quality_mode")
        val GAME_HIGH_SCORES = stringPreferencesKey("game_high_scores")
        val LYRICS_TREE_URI = stringPreferencesKey("lyrics_tree_uri")
        val LAST_CHECKIN_DATE = stringPreferencesKey("last_checkin_date")
        val CROSSFADE_SECONDS = intPreferencesKey("crossfade_seconds")
        val FADE_OUT_SECONDS = intPreferencesKey("fade_out_seconds")
        val FADE_IN_SECONDS = intPreferencesKey("fade_in_seconds")
        val TRACK_SORT_ORDER = stringPreferencesKey("track_sort_order")
        val AMBIENT_MASTER_VOLUME = floatPreferencesKey("ambient_master_volume")
        val LOCK_SCREEN_PICKER_ENABLED = booleanPreferencesKey("lock_screen_picker_enabled")
        val LOCK_SCREEN_AUTO_OPEN = booleanPreferencesKey("lock_screen_auto_open")
        val VISUALIZER_STYLE = stringPreferencesKey("visualizer_style")
        val VISUALIZER_REACTIVE_AUDIO = booleanPreferencesKey("visualizer_reactive_audio")
        val TRACK_TITLE_DISPLAY_MODE = stringPreferencesKey("track_title_display_mode")
        val SMART_PLAYLISTS_JSON = stringPreferencesKey("smart_playlists_json")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val themeName = prefs[Keys.THEME_MODE] ?: ThemeMode.AMOLED.name
        val themeMode = runCatching { ThemeMode.valueOf(themeName) }.getOrDefault(ThemeMode.AMOLED)

        val qualityName = prefs[Keys.GAME_QUALITY_MODE] ?: GameQualityMode.LIGHT.name
        val gameQuality = runCatching { GameQualityMode.valueOf(qualityName) }.getOrDefault(GameQualityMode.LIGHT)

        val sortName = prefs[Keys.TRACK_SORT_ORDER] ?: TrackSortOrder.NAME_ASC.name
        val sortOrder = runCatching { TrackSortOrder.valueOf(sortName) }.getOrDefault(TrackSortOrder.NAME_ASC)

        val visName = prefs[Keys.VISUALIZER_STYLE] ?: VisualizerStyle.BARS.name
        val visStyle = runCatching { VisualizerStyle.valueOf(visName) }.getOrDefault(VisualizerStyle.BARS)

        val titleModeName = prefs[Keys.TRACK_TITLE_DISPLAY_MODE] ?: TrackTitleDisplayMode.EXPANDED.name
        val titleMode = runCatching { TrackTitleDisplayMode.valueOf(titleModeName) }
            .getOrDefault(TrackTitleDisplayMode.EXPANDED)

        val legacyCrossfade = (prefs[Keys.CROSSFADE_SECONDS] ?: 0).coerceIn(0, 10)
        val fadeOut = (prefs[Keys.FADE_OUT_SECONDS] ?: legacyCrossfade).coerceIn(0, 10)
        val fadeIn = (prefs[Keys.FADE_IN_SECONDS] ?: legacyCrossfade).coerceIn(0, 10)

        UserPreferences(
            themeMode = themeMode,
            useDynamicAlbumColors = prefs[Keys.DYNAMIC_ALBUM_COLORS] ?: true,
            accentColorArgb = prefs[Keys.ACCENT_COLOR_ARGB] ?: 0xFF7C5CFFL,
            dailyCheckInEnabled = prefs[Keys.DAILY_CHECKIN_ENABLED] ?: true,
            gameTargetFps = prefs[Keys.GAME_TARGET_FPS] ?: 60,
            gameQualityMode = gameQuality,
            gameHighScores = GameHighScoresCodec.decode(prefs[Keys.GAME_HIGH_SCORES]),
            lyricsTreeUri = prefs[Keys.LYRICS_TREE_URI],
            lastCheckInDate = prefs[Keys.LAST_CHECKIN_DATE],
            fadeOutSeconds = fadeOut,
            fadeInSeconds = fadeIn,
            trackSortOrder = sortOrder,
            ambientMasterVolume = (prefs[Keys.AMBIENT_MASTER_VOLUME] ?: 1.0f).coerceIn(0f, 1.5f),
            lockScreenPickerEnabled = prefs[Keys.LOCK_SCREEN_PICKER_ENABLED] ?: false,
            lockScreenAutoOpenOnScreenOn = prefs[Keys.LOCK_SCREEN_AUTO_OPEN] ?: false,
            visualizerStyle = visStyle,
            visualizerReactiveAudio = prefs[Keys.VISUALIZER_REACTIVE_AUDIO] ?: false,
            trackTitleDisplayMode = titleMode,
            smartPlaylists = SmartPlaylistCodec.decode(prefs[Keys.SMART_PLAYLISTS_JSON])
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setUseDynamicAlbumColors(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DYNAMIC_ALBUM_COLORS] = enabled }
    }

    suspend fun setAccentColor(argb: Long) {
        context.dataStore.edit { it[Keys.ACCENT_COLOR_ARGB] = argb }
    }

    suspend fun setDailyCheckInEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DAILY_CHECKIN_ENABLED] = enabled }
    }

    suspend fun setGameTargetFps(fps: Int) {
        context.dataStore.edit { it[Keys.GAME_TARGET_FPS] = fps.coerceIn(30, 60) }
    }

    suspend fun setGameQualityMode(mode: GameQualityMode) {
        context.dataStore.edit { it[Keys.GAME_QUALITY_MODE] = mode.name }
    }

    suspend fun setLyricsTreeUri(uriString: String?) {
        context.dataStore.edit { prefs ->
            if (uriString.isNullOrBlank()) {
                prefs.remove(Keys.LYRICS_TREE_URI)
            } else {
                prefs[Keys.LYRICS_TREE_URI] = uriString
            }
        }
    }

    suspend fun setLastCheckInDate(isoDate: String) {
        context.dataStore.edit { it[Keys.LAST_CHECKIN_DATE] = isoDate }
    }

    suspend fun setFadeOutSeconds(seconds: Int) {
        context.dataStore.edit { it[Keys.FADE_OUT_SECONDS] = seconds.coerceIn(0, 10) }
    }

    suspend fun setFadeInSeconds(seconds: Int) {
        context.dataStore.edit { it[Keys.FADE_IN_SECONDS] = seconds.coerceIn(0, 10) }
    }

    suspend fun setTrackSortOrder(order: TrackSortOrder) {
        context.dataStore.edit { it[Keys.TRACK_SORT_ORDER] = order.name }
    }

    suspend fun setAmbientMasterVolume(master: Float) {
        context.dataStore.edit { it[Keys.AMBIENT_MASTER_VOLUME] = master.coerceIn(0f, 1.5f) }
    }

    suspend fun setLockScreenPickerEnabled(enabled: Boolean) {
        context.dataStore.edit {
            it[Keys.LOCK_SCREEN_PICKER_ENABLED] = enabled
            if (!enabled) {
                it[Keys.LOCK_SCREEN_AUTO_OPEN] = false
            }
        }
    }

    suspend fun setLockScreenAutoOpenOnScreenOn(enabled: Boolean) {
        context.dataStore.edit { it[Keys.LOCK_SCREEN_AUTO_OPEN] = enabled }
    }

    suspend fun setVisualizerStyle(style: VisualizerStyle) {
        context.dataStore.edit { it[Keys.VISUALIZER_STYLE] = style.name }
    }

    suspend fun setVisualizerReactiveAudio(enabled: Boolean) {
        context.dataStore.edit { it[Keys.VISUALIZER_REACTIVE_AUDIO] = enabled }
    }

    suspend fun setTrackTitleDisplayMode(mode: TrackTitleDisplayMode) {
        context.dataStore.edit { it[Keys.TRACK_TITLE_DISPLAY_MODE] = mode.name }
    }

    suspend fun saveSmartPlaylists(list: List<SmartPlaylistDefinition>) {
        context.dataStore.edit {
            it[Keys.SMART_PLAYLISTS_JSON] = SmartPlaylistCodec.encode(list)
        }
    }

    suspend fun saveGameHighScore(gameId: String, score: Int) {
        val cleanId = gameId.trim()
        if (cleanId.isEmpty() || score < 0) return
        context.dataStore.edit { prefs ->
            val currentMap = GameHighScoresCodec.decode(prefs[Keys.GAME_HIGH_SCORES]).toMutableMap()
            val prev = currentMap[cleanId] ?: 0
            if (score > prev) {
                currentMap[cleanId] = score
                prefs[Keys.GAME_HIGH_SCORES] = GameHighScoresCodec.encode(currentMap)
            }
        }
    }

    /**
     * Applies restored backup preferences atomically while always preserving the device-local
     * SAF lyrics folder URI.
     */
    suspend fun applyRestoredPreferences(
        restored: UserPreferences,
        incomingSmartPlaylists: List<SmartPlaylistDefinition>,
        incomingHighScores: Map<String, Int>,
        replace: Boolean
    ) {
        context.dataStore.edit { prefs ->
            if (replace) {
                prefs[Keys.THEME_MODE] = restored.themeMode.name
                prefs[Keys.DYNAMIC_ALBUM_COLORS] = restored.useDynamicAlbumColors
                prefs[Keys.ACCENT_COLOR_ARGB] = restored.accentColorArgb
                prefs[Keys.DAILY_CHECKIN_ENABLED] = restored.dailyCheckInEnabled
                prefs[Keys.GAME_TARGET_FPS] = restored.gameTargetFps.coerceIn(30, 60)
                prefs[Keys.GAME_QUALITY_MODE] = restored.gameQualityMode.name
                prefs[Keys.FADE_OUT_SECONDS] = restored.fadeOutSeconds.coerceIn(0, 10)
                prefs[Keys.FADE_IN_SECONDS] = restored.fadeInSeconds.coerceIn(0, 10)
                prefs[Keys.TRACK_SORT_ORDER] = restored.trackSortOrder.name
                prefs[Keys.AMBIENT_MASTER_VOLUME] = restored.ambientMasterVolume.coerceIn(0f, 1.5f)
                prefs[Keys.LOCK_SCREEN_PICKER_ENABLED] = restored.lockScreenPickerEnabled
                prefs[Keys.LOCK_SCREEN_AUTO_OPEN] =
                    restored.lockScreenPickerEnabled && restored.lockScreenAutoOpenOnScreenOn
                prefs[Keys.VISUALIZER_STYLE] = restored.visualizerStyle.name
                prefs[Keys.VISUALIZER_REACTIVE_AUDIO] = restored.visualizerReactiveAudio
                prefs[Keys.TRACK_TITLE_DISPLAY_MODE] = restored.trackTitleDisplayMode.name
                prefs[Keys.GAME_HIGH_SCORES] = GameHighScoresCodec.encode(incomingHighScores)
                prefs[Keys.SMART_PLAYLISTS_JSON] = SmartPlaylistCodec.encode(incomingSmartPlaylists)
            } else {
                // Safe MERGE mode: keep current device UI/perf settings unless absent, merge scores & smart playlists
                val existingScores = GameHighScoresCodec.decode(prefs[Keys.GAME_HIGH_SCORES])
                val mergedScores = TrackRelinker.mergeHighScores(existingScores, incomingHighScores)
                prefs[Keys.GAME_HIGH_SCORES] = GameHighScoresCodec.encode(mergedScores)

                val existingSmart = SmartPlaylistCodec.decode(prefs[Keys.SMART_PLAYLISTS_JSON])
                val mergedSmart = TrackRelinker.mergeSmartPlaylists(existingSmart, incomingSmartPlaylists)
                prefs[Keys.SMART_PLAYLISTS_JSON] = SmartPlaylistCodec.encode(mergedSmart)
            }
        }
    }
}
