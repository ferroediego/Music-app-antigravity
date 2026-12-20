package com.personal.musicapp.data.model

import com.personal.musicapp.data.backup.JsonValue
import com.personal.musicapp.data.backup.MinimalJson

/**
 * Pure Kotlin JSON codec for persisting SmartPlaylistDefinition lists inside DataStore
 * and inside offline JSON backups without touching Room v4.
 */
object SmartPlaylistCodec {

    fun toJsonArray(list: List<SmartPlaylistDefinition>): JsonValue.JsonArr {
        val items = list.map { def ->
            val r = def.rule
            MinimalJson.jsonObjOf(
                "id" to MinimalJson.of(def.id),
                "name" to MinimalJson.of(def.name),
                "isBuiltIn" to MinimalJson.of(def.isBuiltIn),
                "isHidden" to MinimalJson.of(def.isHidden),
                "accentArgb" to MinimalJson.of(def.accentArgb),
                "rule" to MinimalJson.jsonObjOf(
                    "moodKey" to MinimalJson.of(r.moodKey),
                    "matchCurrentMood" to MinimalJson.of(r.matchCurrentMood),
                    "favoritesOnly" to MinimalJson.of(r.favoritesOnly),
                    "onlyPlayedInCurrentMonth" to MinimalJson.of(r.onlyPlayedInCurrentMonth),
                    "addedWithinDays" to MinimalJson.of(r.addedWithinDays),
                    "minDurationMs" to MinimalJson.of(r.minDurationMs),
                    "maxDurationMs" to MinimalJson.of(r.maxDurationMs),
                    "minPlays" to MinimalJson.of(r.minPlays),
                    "maxPlays" to MinimalJson.of(r.maxPlays),
                    "sortBy" to MinimalJson.of(r.sortBy.name),
                    "limit" to MinimalJson.of(r.limit)
                )
            )
        }
        return MinimalJson.arr(items)
    }

    fun fromJsonArray(items: List<JsonValue>): List<SmartPlaylistDefinition> {
        return items.mapNotNull { elem ->
            val obj = elem as? JsonValue.JsonObj ?: return@mapNotNull null
            val id = obj.str("id")?.trim().orEmpty()
            val name = obj.str("name")?.trim().orEmpty()
            if (id.isEmpty() || name.isEmpty()) return@mapNotNull null

            val ruleObj = obj.obj("rule") ?: JsonValue.JsonObj(emptyMap())
            val sortName = ruleObj.str("sortBy") ?: SmartPlaylistSortOrder.MOST_PLAYED.name
            val sortOrder = runCatching { SmartPlaylistSortOrder.valueOf(sortName) }
                .getOrDefault(SmartPlaylistSortOrder.MOST_PLAYED)

            val rule = SmartPlaylistRule(
                moodKey = ruleObj.str("moodKey")?.takeIf { it.isNotBlank() },
                matchCurrentMood = ruleObj.bool("matchCurrentMood") ?: false,
                favoritesOnly = ruleObj.bool("favoritesOnly") ?: false,
                onlyPlayedInCurrentMonth = ruleObj.bool("onlyPlayedInCurrentMonth") ?: false,
                addedWithinDays = ruleObj.int("addedWithinDays")?.takeIf { it > 0 },
                minDurationMs = ruleObj.long("minDurationMs")?.takeIf { it >= 0L },
                maxDurationMs = ruleObj.long("maxDurationMs")?.takeIf { it >= 0L },
                minPlays = ruleObj.int("minPlays")?.takeIf { it >= 0 },
                maxPlays = ruleObj.int("maxPlays")?.takeIf { it >= 0 },
                sortBy = sortOrder,
                limit = ruleObj.int("limit")?.takeIf { it > 0 }
            )

            SmartPlaylistDefinition(
                id = id,
                name = name,
                rule = rule,
                isBuiltIn = obj.bool("isBuiltIn") ?: false,
                isHidden = obj.bool("isHidden") ?: false,
                accentArgb = obj.long("accentArgb") ?: 0xFF7C5CFFL
            )
        }
    }

    fun encode(list: List<SmartPlaylistDefinition>): String =
        MinimalJson.stringify(toJsonArray(list), indentStep = 0)

    fun decode(raw: String?): List<SmartPlaylistDefinition> {
        if (raw.isNullOrBlank()) return DefaultSmartPlaylists.all()
        val parsed = MinimalJson.parse(raw).getOrNull() as? JsonValue.JsonArr
            ?: return DefaultSmartPlaylists.all()
        val decoded = fromJsonArray(parsed.items)
        if (decoded.isEmpty()) return DefaultSmartPlaylists.all()

        // Ensure built-in presets are always present while preserving user edits & hidden states
        val existingIds = decoded.map { it.id }.toSet()
        val missingBuiltIns = DefaultSmartPlaylists.all().filter { it.id !in existingIds }
        return decoded + missingBuiltIns
    }
}
