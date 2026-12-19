package com.personal.musicapp.data.model

import android.net.Uri
import androidx.compose.runtime.Immutable
import com.personal.musicapp.data.local.MoodCheckInEntity
import com.personal.musicapp.data.local.PlayHistoryEntity
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt

enum class StatsPeriodType {
    WEEK,
    MONTH,
    YEAR,
    ALL_TIME
}

@Immutable
data class StatsPeriodRange(
    val type: StatsPeriodType,
    val offset: Int,
    val startMs: Long,
    val endMs: Long,
    val navLabel: String,
    val cardTitleLabel: String
)

@Immutable
data class TrackStatItem(
    val trackId: Long,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val albumArtUri: Uri?,
    val trackUri: Uri?,
    val track: Track?,
    val playCount: Int,
    val totalListenedMs: Long
)

@Immutable
data class ArtistStatItem(
    val artistName: String,
    val albumArtUri: Uri?,
    val sampleTrackUri: Uri?,
    val playCount: Int,
    val percentage: Int,
    val totalListenedMs: Long,
    val tracks: List<Track>
)

@Immutable
data class StatsSnapshot(
    val range: StatsPeriodRange,
    val distinctTrackCount: Int,
    val totalPlayCount: Int,
    val totalListenedMs: Long,
    val dominantMood: MoodCategory?,
    val rankedTracks: List<TrackStatItem>,
    val rankedArtists: List<ArtistStatItem>,
    val historyEntries: List<PlayHistoryEntity>
)

object StatsAggregator {

    private val MONTH_NAMES_PT = listOf(
        "janeiro", "fevereiro", "março", "abril", "maio", "junho",
        "julho", "agosto", "setembro", "outubro", "novembro", "dezembro"
    )

    private val MONTH_SHORT_PT = listOf(
        "jan", "fev", "mar", "abr", "mai", "jun",
        "jul", "ago", "set", "out", "nov", "dez"
    )

    fun currentMonthLabel(nowDate: LocalDate = LocalDate.now()): String {
        return MONTH_NAMES_PT[(nowDate.monthValue - 1).coerceIn(0, 11)]
    }

    fun currentYearLabel(nowDate: LocalDate = LocalDate.now()): String {
        return nowDate.year.toString()
    }

    fun resolvePeriodRange(
        type: StatsPeriodType,
        offset: Int = 0,
        nowDate: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): StatsPeriodRange {
        val safeOffset = offset.coerceAtMost(0)
        return when (type) {
            StatsPeriodType.WEEK -> {
                val baseMonday = nowDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                val startDate = baseMonday.plusWeeks(safeOffset.toLong())
                val endDateExclusive = startDate.plusWeeks(1)
                val endDisplayDate = endDateExclusive.minusDays(1)
                val startMs = startDate.atStartOfDay(zoneId).toInstant().toEpochMilli()
                val endMs = endDateExclusive.atStartOfDay(zoneId).toInstant().toEpochMilli()
                val navLabel = if (safeOffset == 0) {
                    "Esta semana (${startDate.dayOfMonth} ${MONTH_SHORT_PT[startDate.monthValue - 1]} – ${endDisplayDate.dayOfMonth} ${MONTH_SHORT_PT[endDisplayDate.monthValue - 1]})"
                } else {
                    "${startDate.dayOfMonth} ${MONTH_SHORT_PT[startDate.monthValue - 1]} – ${endDisplayDate.dayOfMonth} ${MONTH_SHORT_PT[endDisplayDate.monthValue - 1]} ${endDisplayDate.year}"
                }
                StatsPeriodRange(
                    type = type,
                    offset = safeOffset,
                    startMs = startMs,
                    endMs = endMs,
                    navLabel = navLabel,
                    cardTitleLabel = if (safeOffset == 0) "Esta semana" else navLabel
                )
            }

            StatsPeriodType.MONTH -> {
                val ym = YearMonth.from(nowDate).plusMonths(safeOffset.toLong())
                val startMs = ym.atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
                val endMs = ym.plusMonths(1).atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
                val monthName = MONTH_NAMES_PT[ym.monthValue - 1]
                val capitalized = monthName.replaceFirstChar { it.uppercase() }
                StatsPeriodRange(
                    type = type,
                    offset = safeOffset,
                    startMs = startMs,
                    endMs = endMs,
                    navLabel = "$monthName ${ym.year}",
                    cardTitleLabel = "$capitalized ${ym.year}"
                )
            }

            StatsPeriodType.YEAR -> {
                val year = nowDate.year + safeOffset
                val startMs = LocalDate.of(year, 1, 1).atStartOfDay(zoneId).toInstant().toEpochMilli()
                val endMs = LocalDate.of(year + 1, 1, 1).atStartOfDay(zoneId).toInstant().toEpochMilli()
                StatsPeriodRange(
                    type = type,
                    offset = safeOffset,
                    startMs = startMs,
                    endMs = endMs,
                    navLabel = year.toString(),
                    cardTitleLabel = year.toString()
                )
            }

            StatsPeriodType.ALL_TIME -> {
                StatsPeriodRange(
                    type = type,
                    offset = 0,
                    startMs = 0L,
                    endMs = Long.MAX_VALUE,
                    navLabel = "Tempo todo",
                    cardTitleLabel = "Tempo todo"
                )
            }
        }
    }

    fun aggregate(
        allHistory: List<PlayHistoryEntity>,
        tracksById: Map<Long, Track>,
        trackMoods: Map<Long, Set<MoodCategory>>,
        checkIns: List<MoodCheckInEntity>,
        periodType: StatsPeriodType,
        periodOffset: Int = 0,
        nowDate: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        trackDurationsById: Map<Long, Long> = emptyMap()
    ): StatsSnapshot {
        val range = resolvePeriodRange(periodType, periodOffset, nowDate, zoneId)
        val filteredHistory = allHistory.filter { entry ->
            entry.playedAt >= range.startMs && entry.playedAt < range.endMs
        }

        val totalPlays = filteredHistory.size
        val effectiveDurationOf: (PlayHistoryEntity) -> Long = { entry ->
            val trackDur = tracksById[entry.trackId]?.durationMs
                ?: trackDurationsById[entry.trackId]
                ?: 0L
            if (trackDur > 0L) trackDur else entry.durationListenedMs.coerceAtLeast(0L)
        }
        val totalListenedMs = filteredHistory.sumOf(effectiveDurationOf)

        // Group by trackId
        val groupedTracks = filteredHistory.groupBy { it.trackId }
        val rankedTracks = groupedTracks.map { (trackId, entries) ->
            val track = tracksById[trackId]
            val latest = entries.first()
            val fullDurationMs = (track?.durationMs ?: trackDurationsById[trackId])
                ?.takeIf { it > 0L }
                ?: latest.durationListenedMs
            TrackStatItem(
                trackId = trackId,
                title = track?.title ?: latest.trackTitle,
                artist = track?.artist ?: latest.trackArtist,
                album = track?.album ?: "",
                durationMs = fullDurationMs,
                albumArtUri = track?.albumArtUri,
                trackUri = track?.uri,
                track = track,
                playCount = entries.size,
                totalListenedMs = entries.sumOf(effectiveDurationOf)
            )
        }.sortedWith(
            compareByDescending<TrackStatItem> { it.playCount }
                .thenByDescending { it.totalListenedMs }
                .thenBy { it.title.lowercase() }
        )

        // Group by resolved artist name
        val artistCounts = mutableMapOf<String, MutableList<PlayHistoryEntity>>()
        filteredHistory.forEach { entry ->
            val resolvedArtist = tracksById[entry.trackId]?.artist ?: entry.trackArtist
            artistCounts.getOrPut(resolvedArtist) { mutableListOf() }.add(entry)
        }

        val rankedArtists = artistCounts.map { (artistName, entries) ->
            val distinctTrackIds = entries.map { it.trackId }.distinct()
            val artistTracks = distinctTrackIds.mapNotNull { tracksById[it] }
            val firstTrack = artistTracks.firstOrNull()
            val pct = if (totalPlays > 0) {
                ((entries.size.toFloat() / totalPlays.toFloat()) * 100f).roundToInt().coerceAtLeast(1)
            } else {
                0
            }
            ArtistStatItem(
                artistName = artistName,
                albumArtUri = firstTrack?.albumArtUri,
                sampleTrackUri = firstTrack?.uri,
                playCount = entries.size,
                percentage = pct,
                totalListenedMs = entries.sumOf(effectiveDurationOf),
                tracks = artistTracks
            )
        }.sortedWith(
            compareByDescending<ArtistStatItem> { it.playCount }
                .thenByDescending { it.totalListenedMs }
                .thenBy { it.artistName.lowercase() }
        )

        // Dominant mood in period: check-ins in period first, fallback to played tracks' mood tags
        val moodFrequency = mutableMapOf<MoodCategory, Int>()
        checkIns.filter { it.timestamp >= range.startMs && it.timestamp < range.endMs }
            .forEach { ci ->
                MoodCategory.entries.firstOrNull { it.label.equals(ci.label, ignoreCase = true) }
                    ?.let { mood -> moodFrequency[mood] = (moodFrequency[mood] ?: 0) + 2 }
            }
        filteredHistory.forEach { entry ->
            trackMoods[entry.trackId].orEmpty().forEach { mood ->
                moodFrequency[mood] = (moodFrequency[mood] ?: 0) + 1
            }
        }
        val dominantMood = moodFrequency.maxByOrNull { it.value }?.key

        return StatsSnapshot(
            range = range,
            distinctTrackCount = groupedTracks.size,
            totalPlayCount = totalPlays,
            totalListenedMs = totalListenedMs,
            dominantMood = dominantMood,
            rankedTracks = rankedTracks,
            rankedArtists = rankedArtists,
            historyEntries = filteredHistory
        )
    }

    fun formatTotalTimeHms(ms: Long): String {
        val totalSeconds = (ms.coerceAtLeast(0L) / 1_000L)
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return "%d:%02d:%02d".format(hours, minutes, seconds)
    }

    fun formatCardDurationPill(ms: Long): String {
        val totalMinutes = (ms.coerceAtLeast(0L) / 60_000L)
        val hours = totalMinutes / 60L
        return when {
            hours >= 2 -> "$hours horas+"
            hours == 1L -> "1 hora+"
            totalMinutes >= 1 -> "$totalMinutes min"
            else -> "< 1 min"
        }
    }
}
