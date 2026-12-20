package com.personal.musicapp.data.model

import com.personal.musicapp.data.local.PlayHistoryEntity
import com.personal.musicapp.data.local.TrackMetaEntity
import java.time.Instant
import java.time.ZoneId

/**
 * Pure deterministic evaluator for offline Smart Playlists.
 */
object SmartPlaylistEvaluator {

    private const val MS_PER_DAY = 86_400_000L

    fun evaluate(
        definition: SmartPlaylistDefinition,
        allTracks: List<Track>,
        trackMetaMap: Map<Long, TrackMetaEntity>,
        allPlayHistory: List<PlayHistoryEntity>,
        trackMoods: Map<Long, Set<MoodCategory>>,
        currentUserMood: MoodCategory?,
        nowMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<Track> = evaluateByFields(
        definition = definition,
        items = allTracks,
        idOf = { it.id },
        titleOf = { it.title },
        durationMsOf = { it.durationMs },
        dateAddedSecOf = { it.dateAddedSec },
        dateModifiedSecOf = { it.dateModifiedSec },
        trackMetaMap = trackMetaMap,
        allPlayHistory = allPlayHistory,
        trackMoods = trackMoods,
        currentUserMood = currentUserMood,
        nowMs = nowMs,
        zoneId = zoneId
    )

    fun <T> evaluateByFields(
        definition: SmartPlaylistDefinition,
        items: List<T>,
        idOf: (T) -> Long,
        titleOf: (T) -> String,
        durationMsOf: (T) -> Long,
        dateAddedSecOf: (T) -> Long,
        dateModifiedSecOf: (T) -> Long,
        trackMetaMap: Map<Long, TrackMetaEntity>,
        allPlayHistory: List<PlayHistoryEntity>,
        trackMoods: Map<Long, Set<MoodCategory>>,
        currentUserMood: MoodCategory?,
        nowMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<T> {
        val rule = definition.rule

        // Fail closed cleanly when matching the user's current mood before any check-in exists
        if (rule.matchCurrentMood && currentUserMood == null) {
            return emptyList()
        }

        val targetMood = if (rule.matchCurrentMood) {
            currentUserMood
        } else {
            rule.moodKey?.takeIf { it.isNotBlank() }?.let { MoodCategory.fromKey(it) }
        }

        if (!rule.matchCurrentMood && !rule.moodKey.isNullOrBlank() && targetMood == null) {
            return emptyList()
        }

        val nowZoned = Instant.ofEpochMilli(nowMs).atZone(zoneId)
        val currentMonthPlays: Map<Long, Int> = if (rule.onlyPlayedInCurrentMonth) {
            val counts = HashMap<Long, Int>()
            allPlayHistory.forEach { entry ->
                val zoned = Instant.ofEpochMilli(entry.playedAt).atZone(zoneId)
                if (zoned.year == nowZoned.year && zoned.month == nowZoned.month) {
                    counts[entry.trackId] = (counts[entry.trackId] ?: 0) + 1
                }
            }
            counts
        } else {
            emptyMap()
        }

        val cutoffAddedMs = rule.addedWithinDays
            ?.takeIf { it > 0 }
            ?.let { nowMs - it * MS_PER_DAY }

        val effectivePlaysById = HashMap<Long, Int>(items.size)

        val matched = items.filter { item ->
            val id = idOf(item)
            val meta = trackMetaMap[id]
            val plays = if (rule.onlyPlayedInCurrentMonth) {
                currentMonthPlays[id] ?: 0
            } else {
                meta?.playCount ?: 0
            }
            effectivePlaysById[id] = plays

            if (rule.favoritesOnly && meta?.isFavorite != true) return@filter false
            if (targetMood != null && targetMood !in trackMoods[id].orEmpty()) return@filter false

            if (cutoffAddedMs != null) {
                val trackTimestampMs = maxOf(dateAddedSecOf(item), dateModifiedSecOf(item)) * 1000L
                if (trackTimestampMs < cutoffAddedMs) return@filter false
            }

            val dur = durationMsOf(item)
            if (rule.minDurationMs != null && dur < rule.minDurationMs) return@filter false
            if (rule.maxDurationMs != null && dur > rule.maxDurationMs) return@filter false
            if (rule.minPlays != null && plays < rule.minPlays) return@filter false
            if (rule.maxPlays != null && plays > rule.maxPlays) return@filter false

            true
        }

        val sorted = when (rule.sortBy) {
            SmartPlaylistSortOrder.MOST_PLAYED -> matched.sortedWith(
                compareByDescending<T> { effectivePlaysById[idOf(it)] ?: 0 }
                    .thenBy { titleOf(it).lowercase() }
            )
            SmartPlaylistSortOrder.RECENTLY_ADDED -> matched.sortedWith(
                compareByDescending<T> { maxOf(dateAddedSecOf(it), dateModifiedSecOf(it)) }
                    .thenBy { titleOf(it).lowercase() }
            )
            SmartPlaylistSortOrder.NAME_ASC -> matched.sortedBy { titleOf(it).lowercase() }
            SmartPlaylistSortOrder.DURATION_DESC -> matched.sortedWith(
                compareByDescending<T> { durationMsOf(it) }
                    .thenBy { titleOf(it).lowercase() }
            )
        }

        return rule.limit?.takeIf { it > 0 }?.let { sorted.take(it) } ?: sorted
    }
}
