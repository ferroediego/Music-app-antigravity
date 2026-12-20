package com.personal.musicapp.data.backup

import com.personal.musicapp.data.model.SmartPlaylistDefinition
import kotlin.math.abs

/**
 * Pure Kotlin track representation so relinking logic is 100% JVM unit-testable.
 */
data class DeviceTrackCandidate(
    val id: Long,
    val fileName: String,
    val durationMs: Long,
    val title: String,
    val artist: String
)

object TrackRelinker {

    private const val ID_MATCH_DURATION_TOLERANCE_MS = 3_000L
    private const val FILENAME_DURATION_TOLERANCE_MS = 2_000L
    private const val META_DURATION_TOLERANCE_MS = 2_500L

    /**
     * Maps backup track IDs to current device MediaStore track IDs using 3 resilient layers:
     * 1. Direct trackId match (when duration or filename also agrees)
     * 2. Case-insensitive filename + duration (±2s)
     * 3. Case-insensitive title + artist + duration (±2.5s)
     */
    fun buildRelinkMap(
        fingerprints: List<TrackFingerprint>,
        deviceTracks: List<DeviceTrackCandidate>
    ): Map<Long, Long> {
        if (fingerprints.isEmpty() || deviceTracks.isEmpty()) return emptyMap()

        val byId = deviceTracks.associateBy { it.id }
        val byFileName = deviceTracks
            .filter { it.fileName.isNotBlank() }
            .groupBy { it.fileName.trim().lowercase() }
        val byTitleArtist = deviceTracks
            .filter { it.title.isNotBlank() }
            .groupBy { normalizeMetaKey(it.title, it.artist) }

        val result = HashMap<Long, Long>(fingerprints.size)

        for (fp in fingerprints) {
            val direct = byId[fp.trackId]
            if (direct != null && isDirectMatchCompatible(fp, direct)) {
                result[fp.trackId] = direct.id
                continue
            }

            val fileKey = fp.fileName.trim().lowercase()
            if (fileKey.isNotEmpty()) {
                val fileCandidates = byFileName[fileKey].orEmpty()
                val fileMatch = pickClosestByDuration(
                    candidates = fileCandidates,
                    targetDurationMs = fp.durationMs,
                    toleranceMs = FILENAME_DURATION_TOLERANCE_MS
                )
                if (fileMatch != null) {
                    result[fp.trackId] = fileMatch.id
                    continue
                }
            }

            if (fp.title.isNotBlank()) {
                val metaCandidates = byTitleArtist[normalizeMetaKey(fp.title, fp.artist)].orEmpty()
                val metaMatch = pickClosestByDuration(
                    candidates = metaCandidates,
                    targetDurationMs = fp.durationMs,
                    toleranceMs = META_DURATION_TOLERANCE_MS
                )
                if (metaMatch != null) {
                    result[fp.trackId] = metaMatch.id
                }
            }
        }
        return result
    }

    fun mergeTrackMeta(
        existing: BackupTrackMeta?,
        incoming: BackupTrackMeta
    ): BackupTrackMeta {
        if (existing == null) return incoming
        val mergedLastPlayed = when {
            existing.lastPlayedAt == null -> incoming.lastPlayedAt
            incoming.lastPlayedAt == null -> existing.lastPlayedAt
            else -> maxOf(existing.lastPlayedAt, incoming.lastPlayedAt)
        }
        return BackupTrackMeta(
            trackId = existing.trackId,
            isFavorite = existing.isFavorite || incoming.isFavorite,
            playCount = maxOf(existing.playCount, incoming.playCount),
            lastPlayedAt = mergedLastPlayed
        )
    }

    fun mergeHighScores(
        existing: Map<String, Int>,
        incoming: Map<String, Int>
    ): Map<String, Int> {
        val merged = LinkedHashMap<String, Int>(existing)
        incoming.forEach { (gameId, score) ->
            if (gameId.isNotBlank() && score >= 0) {
                val prev = merged[gameId] ?: 0
                if (score > prev) merged[gameId] = score
            }
        }
        return merged
    }

    fun mergeSmartPlaylists(
        existing: List<SmartPlaylistDefinition>,
        incoming: List<SmartPlaylistDefinition>
    ): List<SmartPlaylistDefinition> {
        val byId = LinkedHashMap<String, SmartPlaylistDefinition>()
        existing.forEach { byId[it.id] = it }
        incoming.forEach { def ->
            if (def.id !in byId) {
                byId[def.id] = def
            }
        }
        return byId.values.toList()
    }

    private fun isDirectMatchCompatible(fp: TrackFingerprint, dev: DeviceTrackCandidate): Boolean {
        if (fp.durationMs <= 0L) return true
        if (abs(dev.durationMs - fp.durationMs) <= ID_MATCH_DURATION_TOLERANCE_MS) return true
        return fp.fileName.isNotBlank() && dev.fileName.equals(fp.fileName, ignoreCase = true)
    }

    private fun pickClosestByDuration(
        candidates: List<DeviceTrackCandidate>,
        targetDurationMs: Long,
        toleranceMs: Long
    ): DeviceTrackCandidate? {
        if (candidates.isEmpty()) return null
        if (targetDurationMs <= 0L) return candidates.firstOrNull()
        return candidates
            .filter { abs(it.durationMs - targetDurationMs) <= toleranceMs }
            .minByOrNull { abs(it.durationMs - targetDurationMs) }
    }

    private fun normalizeMetaKey(title: String, artist: String): String =
        "${title.trim().lowercase()}::${artist.trim().lowercase()}"
}
