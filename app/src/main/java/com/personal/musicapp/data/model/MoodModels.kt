package com.personal.musicapp.data.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import kotlin.math.hypot

/**
 * Core mood categories positioned on a 2D circumplex emotional map:
 * - valence (X): -1f (Triste / Melancólico) -> +1f (Feliz / Eufórico)
 * - arousal (Y): -1f (Calmo) -> +1f (Intenso / Hype)
 */
enum class MoodCategory(
    val key: String,
    val label: String,
    val subtitle: String,
    val valence: Float,
    val arousal: Float,
    val colorArgb: Long
) {
    FELIZ(
        key = "FELIZ",
        label = "Feliz",
        subtitle = "Leve, positivo e vibrante",
        valence = 0.80f,
        arousal = 0.45f,
        colorArgb = 0xFFF59E0BL
    ),
    TRISTE(
        key = "TRISTE",
        label = "Triste",
        subtitle = "Melancólico e introspectivo",
        valence = -0.80f,
        arousal = -0.50f,
        colorArgb = 0xFF3B82F6L
    ),
    FOCO(
        key = "FOCO",
        label = "Foco",
        subtitle = "Concentração e fluxo contínuo",
        valence = 0.15f,
        arousal = -0.10f,
        colorArgb = 0xFF06B6D4L
    ),
    HYPE(
        key = "HYPE",
        label = "Hype",
        subtitle = "Alta energia e intensidade",
        valence = 0.65f,
        arousal = 0.90f,
        colorArgb = 0xFFEF4444L
    ),
    NOSTALGICO(
        key = "NOSTALGICO",
        label = "Nostálgico",
        subtitle = "Memórias e atmosfera vintage",
        valence = -0.35f,
        arousal = -0.30f,
        colorArgb = 0xFFA855F7L
    ),
    RELAXADO(
        key = "RELAXADO",
        label = "Relaxado",
        subtitle = "Calmo, suave e sereno",
        valence = 0.40f,
        arousal = -0.80f,
        colorArgb = 0xFF10B981L
    );

    val color: Color get() = Color(colorArgb)

    companion object {
        fun fromKey(key: String): MoodCategory? = entries.firstOrNull { it.key == key }
    }
}

@Immutable
data class TrackEmotionalPoint(
    val track: Track,
    val moods: Set<MoodCategory>,
    val valence: Float,
    val arousal: Float
)

@Immutable
data class RankedEmotionalTrack(
    val point: TrackEmotionalPoint,
    val distance: Float
)

object EmotionalMapCalculator {

    fun computeTrackCoordinates(moods: Collection<MoodCategory>): Pair<Float, Float>? {
        if (moods.isEmpty()) return null
        var sumV = 0f
        var sumA = 0f
        moods.forEach { mood ->
            sumV += mood.valence
            sumA += mood.arousal
        }
        val count = moods.size.toFloat()
        return Pair(
            (sumV / count).coerceIn(-1f, 1f),
            (sumA / count).coerceIn(-1f, 1f)
        )
    }

    fun buildTrackPoints(
        tracks: List<Track>,
        trackMoods: Map<Long, Set<MoodCategory>>
    ): List<TrackEmotionalPoint> {
        return tracks.mapNotNull { track ->
            val moods = trackMoods[track.id].orEmpty()
            val coords = computeTrackCoordinates(moods) ?: return@mapNotNull null
            TrackEmotionalPoint(
                track = track,
                moods = moods,
                valence = coords.first,
                arousal = coords.second
            )
        }
    }

    fun <T> rankByDistance(
        items: List<T>,
        valenceOf: (T) -> Float,
        arousalOf: (T) -> Float,
        targetValence: Float,
        targetArousal: Float,
        limit: Int = 25
    ): List<Pair<T, Float>> {
        return items
            .map { item ->
                val dist = hypot(
                    (valenceOf(item) - targetValence).toDouble(),
                    (arousalOf(item) - targetArousal).toDouble()
                ).toFloat()
                item to dist
            }
            .sortedBy { it.second }
            .take(limit)
    }

    fun findNearestTracks(
        points: List<TrackEmotionalPoint>,
        targetValence: Float,
        targetArousal: Float,
        limit: Int = 25
    ): List<RankedEmotionalTrack> {
        return rankByDistance(
            items = points,
            valenceOf = { it.valence },
            arousalOf = { it.arousal },
            targetValence = targetValence,
            targetArousal = targetArousal,
            limit = limit
        ).map { (pt, dist) -> RankedEmotionalTrack(point = pt, distance = dist) }
    }

    fun nearestMoodCategory(valence: Float, arousal: Float): MoodCategory {
        return MoodCategory.entries.minBy { mood ->
            hypot(
                (mood.valence - valence).toDouble(),
                (mood.arousal - arousal).toDouble()
            )
        }
    }
}
