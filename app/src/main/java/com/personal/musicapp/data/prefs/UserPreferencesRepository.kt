package com.personal.musicapp.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "user_preferences")

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
    AMOLED
}

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.AMOLED,
    val useDynamicAlbumColors: Boolean = true,
    val accentColorArgb: Long = 0xFF7C5CFFL,
    val dailyCheckInEnabled: Boolean = true,
    val gameTargetFps: Int = 60,
    val lyricsTreeUri: String? = null,
    val lastCheckInDate: String? = null,
    val crossfadeSeconds: Int = 0
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_ALBUM_COLORS = booleanPreferencesKey("dynamic_album_colors")
        val ACCENT_COLOR_ARGB = longPreferencesKey("accent_color_argb")
        val DAILY_CHECKIN_ENABLED = booleanPreferencesKey("daily_checkin_enabled")
        val GAME_TARGET_FPS = intPreferencesKey("game_target_fps")
        val LYRICS_TREE_URI = stringPreferencesKey("lyrics_tree_uri")
        val LAST_CHECKIN_DATE = stringPreferencesKey("last_checkin_date")
        val CROSSFADE_SECONDS = intPreferencesKey("crossfade_seconds")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val themeName = prefs[Keys.THEME_MODE] ?: ThemeMode.AMOLED.name
        val themeMode = runCatching { ThemeMode.valueOf(themeName) }.getOrDefault(ThemeMode.AMOLED)
        UserPreferences(
            themeMode = themeMode,
            useDynamicAlbumColors = prefs[Keys.DYNAMIC_ALBUM_COLORS] ?: true,
            accentColorArgb = prefs[Keys.ACCENT_COLOR_ARGB] ?: 0xFF7C5CFFL,
            dailyCheckInEnabled = prefs[Keys.DAILY_CHECKIN_ENABLED] ?: true,
            gameTargetFps = prefs[Keys.GAME_TARGET_FPS] ?: 60,
            lyricsTreeUri = prefs[Keys.LYRICS_TREE_URI],
            lastCheckInDate = prefs[Keys.LAST_CHECKIN_DATE],
            crossfadeSeconds = (prefs[Keys.CROSSFADE_SECONDS] ?: 0).coerceIn(0, 10)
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

    suspend fun setCrossfadeSeconds(seconds: Int) {
        context.dataStore.edit { it[Keys.CROSSFADE_SECONDS] = seconds.coerceIn(0, 10) }
    }
}
