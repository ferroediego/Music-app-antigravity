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
    val gameTargetFps: Int = 60
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_ALBUM_COLORS = booleanPreferencesKey("dynamic_album_colors")
        val ACCENT_COLOR_ARGB = longPreferencesKey("accent_color_argb")
        val DAILY_CHECKIN_ENABLED = booleanPreferencesKey("daily_checkin_enabled")
        val GAME_TARGET_FPS = intPreferencesKey("game_target_fps")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val themeName = prefs[Keys.THEME_MODE] ?: ThemeMode.AMOLED.name
        val themeMode = runCatching { ThemeMode.valueOf(themeName) }.getOrDefault(ThemeMode.AMOLED)
        UserPreferences(
            themeMode = themeMode,
            useDynamicAlbumColors = prefs[Keys.DYNAMIC_ALBUM_COLORS] ?: true,
            accentColorArgb = prefs[Keys.ACCENT_COLOR_ARGB] ?: 0xFF7C5CFFL,
            dailyCheckInEnabled = prefs[Keys.DAILY_CHECKIN_ENABLED] ?: true,
            gameTargetFps = prefs[Keys.GAME_TARGET_FPS] ?: 60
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
}
