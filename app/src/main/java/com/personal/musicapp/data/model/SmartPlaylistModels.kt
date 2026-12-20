package com.personal.musicapp.data.model

import androidx.compose.runtime.Immutable

enum class SmartPlaylistSortOrder(val label: String) {
    MOST_PLAYED("Mais tocadas"),
    RECENTLY_ADDED("Mais recentes"),
    NAME_ASC("Nome (A–Z)"),
    DURATION_DESC("Maior duração")
}

@Immutable
data class SmartPlaylistRule(
    val moodKey: String? = null,
    val matchCurrentMood: Boolean = false,
    val favoritesOnly: Boolean = false,
    val onlyPlayedInCurrentMonth: Boolean = false,
    val addedWithinDays: Int? = null,
    val minDurationMs: Long? = null,
    val maxDurationMs: Long? = null,
    val minPlays: Int? = null,
    val maxPlays: Int? = null,
    val sortBy: SmartPlaylistSortOrder = SmartPlaylistSortOrder.MOST_PLAYED,
    val limit: Int? = null
) {
    fun summarize(currentMoodLabel: String? = null): String {
        val parts = mutableListOf<String>()
        if (onlyPlayedInCurrentMonth) parts.add("No mês atual")
        if (favoritesOnly) parts.add("Favoritas")
        if (matchCurrentMood) {
            parts.add(currentMoodLabel?.let { "Humor: $it" } ?: "Humor do check-in")
        } else if (!moodKey.isNullOrBlank()) {
            val mood = MoodCategory.fromKey(moodKey)
            parts.add("Humor: ${mood?.label ?: moodKey}")
        }
        if (addedWithinDays != null && addedWithinDays > 0) {
            parts.add("Últimos ${addedWithinDays}d")
        }
        when {
            maxPlays == 0 -> parts.add("0 reproduções")
            minPlays != null && maxPlays != null -> parts.add("$minPlays–$maxPlays plays")
            minPlays != null && minPlays > 0 -> parts.add("≥ $minPlays plays")
            maxPlays != null -> parts.add("≤ $maxPlays plays")
        }
        if (minDurationMs != null && minDurationMs > 0L) {
            parts.add("≥ ${minDurationMs / 60_000L}m")
        }
        if (maxDurationMs != null && maxDurationMs > 0L) {
            parts.add("≤ ${maxDurationMs / 60_000L}m")
        }
        if (limit != null && limit > 0) {
            parts.add("Top $limit")
        }
        return if (parts.isEmpty()) "Todas as músicas · ${sortBy.label}" else parts.joinToString(" · ")
    }
}

@Immutable
data class SmartPlaylistDefinition(
    val id: String,
    val name: String,
    val rule: SmartPlaylistRule,
    val isBuiltIn: Boolean = false,
    val isHidden: Boolean = false,
    val accentArgb: Long = 0xFF7C5CFFL
)

@Immutable
data class SmartPlaylistWithTracks(
    val definition: SmartPlaylistDefinition,
    val tracks: List<Track>
)

object DefaultSmartPlaylists {
    const val ID_TOP_MONTH = "smart_top_month"
    const val ID_FAVORITES = "smart_favorites"
    const val ID_RECENT_30D = "smart_recent_30d"
    const val ID_NEVER_PLAYED = "smart_never_played"
    const val ID_CURRENT_MOOD = "smart_current_mood"

    fun all(): List<SmartPlaylistDefinition> = listOf(
        SmartPlaylistDefinition(
            id = ID_TOP_MONTH,
            name = "Mais tocadas do mês",
            rule = SmartPlaylistRule(
                onlyPlayedInCurrentMonth = true,
                minPlays = 1,
                sortBy = SmartPlaylistSortOrder.MOST_PLAYED
            ),
            isBuiltIn = true,
            accentArgb = 0xFF7C5CFFL
        ),
        SmartPlaylistDefinition(
            id = ID_FAVORITES,
            name = "Favoritas",
            rule = SmartPlaylistRule(
                favoritesOnly = true,
                sortBy = SmartPlaylistSortOrder.RECENTLY_ADDED
            ),
            isBuiltIn = true,
            accentArgb = 0xFFEC4899L
        ),
        SmartPlaylistDefinition(
            id = ID_RECENT_30D,
            name = "Adicionadas recentemente",
            rule = SmartPlaylistRule(
                addedWithinDays = 30,
                sortBy = SmartPlaylistSortOrder.RECENTLY_ADDED
            ),
            isBuiltIn = true,
            accentArgb = 0xFF10B981L
        ),
        SmartPlaylistDefinition(
            id = ID_NEVER_PLAYED,
            name = "Nunca ouvidas",
            rule = SmartPlaylistRule(
                maxPlays = 0,
                sortBy = SmartPlaylistSortOrder.NAME_ASC
            ),
            isBuiltIn = true,
            accentArgb = 0xFF38BDF8L
        ),
        SmartPlaylistDefinition(
            id = ID_CURRENT_MOOD,
            name = "Vibe do Humor Atual",
            rule = SmartPlaylistRule(
                matchCurrentMood = true,
                sortBy = SmartPlaylistSortOrder.MOST_PLAYED
            ),
            isBuiltIn = true,
            accentArgb = 0xFFF59E0BL
        )
    )
}
