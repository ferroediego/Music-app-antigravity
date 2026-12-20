package com.personal.musicapp.data.model

import androidx.compose.runtime.Immutable

enum class GameExperienceType(val badge: String) {
    SCENE_3D("3D"),
    MINI_GAME_2D("2D")
}

@Immutable
data class GameExperience(
    val id: String,
    val title: String,
    val subtitle: String,
    val assetPath: String,
    val type: GameExperienceType,
    val recommendedMoods: List<MoodCategory>,
    val keepScreenOn: Boolean,
    val supportsHighScore: Boolean,
    val highScoreLabel: String = "Recorde",
    val accentArgb: Long
)

object GamesCatalog {

    val allExperiences: List<GameExperience> = listOf(
        GameExperience(
            id = "flower_field",
            title = "Campo de Flores",
            subtitle = "Modo Apreciar 3D · Caminhe ou sente entre flores ao vento com horário, clima e céu ajustáveis",
            assetPath = "games/flower_field/index.html",
            type = GameExperienceType.SCENE_3D,
            recommendedMoods = listOf(
                MoodCategory.RELAXADO,
                MoodCategory.FELIZ,
                MoodCategory.NOSTALGICO,
                MoodCategory.TRISTE
            ),
            keepScreenOn = true,
            supportsHighScore = false,
            accentArgb = 0xFF34D399L
        ),
        GameExperience(
            id = "endless_road",
            title = "Estrada Infinita",
            subtitle = "Modo Viagem 3D · 3 câmeras com modo Passageiro (Banco de Trás) em piloto automático e chuva na janela",
            assetPath = "games/endless_road/index.html",
            type = GameExperienceType.SCENE_3D,
            recommendedMoods = listOf(
                MoodCategory.NOSTALGICO,
                MoodCategory.TRISTE,
                MoodCategory.FELIZ,
                MoodCategory.RELAXADO,
                MoodCategory.FOCO
            ),
            keepScreenOn = true,
            supportsHighScore = false,
            accentArgb = 0xFF60A5FAL
        ),
        GameExperience(
            id = "flappy",
            title = "Flappy Minimalista",
            subtitle = "Reflexos rápidos em 1 toque com parallax suave, partículas e recorde local",
            assetPath = "games/flappy/index.html",
            type = GameExperienceType.MINI_GAME_2D,
            recommendedMoods = listOf(MoodCategory.HYPE, MoodCategory.FELIZ),
            keepScreenOn = false,
            supportsHighScore = true,
            highScoreLabel = "Recorde",
            accentArgb = 0xFFF59E0BL
        ),
        GameExperience(
            id = "zen_bubbles",
            title = "Gotas Zen",
            subtitle = "Sem game over e sem pressa · Toque gotas translúcidas criando ondas suaves na água",
            assetPath = "games/zen_bubbles/index.html",
            type = GameExperienceType.MINI_GAME_2D,
            recommendedMoods = listOf(MoodCategory.TRISTE, MoodCategory.RELAXADO),
            keepScreenOn = false,
            supportsHighScore = true,
            highScoreLabel = "Gotas",
            accentArgb = 0xFF38BDF8L
        ),
        GameExperience(
            id = "constellations",
            title = "Constelações",
            subtitle = "Céu noturno calmo · Ligue estrelas guiadas formando constelações minimalistas sem cronômetro",
            assetPath = "games/constellations/index.html",
            type = GameExperienceType.MINI_GAME_2D,
            recommendedMoods = listOf(
                MoodCategory.NOSTALGICO,
                MoodCategory.TRISTE,
                MoodCategory.FOCO
            ),
            keepScreenOn = false,
            supportsHighScore = true,
            highScoreLabel = "Desenhos",
            accentArgb = 0xFFA855F7L
        ),
        GameExperience(
            id = "focus_orbit",
            title = "Órbita de Foco",
            subtitle = "Precisão rítmica no anel minimalista com modo Desafio (recorde) e modo Calmo contínuo",
            assetPath = "games/focus_orbit/index.html",
            type = GameExperienceType.MINI_GAME_2D,
            recommendedMoods = listOf(MoodCategory.FOCO, MoodCategory.HYPE),
            keepScreenOn = false,
            supportsHighScore = true,
            highScoreLabel = "Sequência",
            accentArgb = 0xFF06B6D4L
        ),
        GameExperience(
            id = "light_sequence",
            title = "Sequência de Luz",
            subtitle = "Memória de trabalho · Repita a sequência crescente de 4 blocos luminosos minimalistas",
            assetPath = "games/light_sequence/index.html",
            type = GameExperienceType.MINI_GAME_2D,
            recommendedMoods = listOf(MoodCategory.FOCO, MoodCategory.HYPE, MoodCategory.FELIZ),
            keepScreenOn = false,
            supportsHighScore = true,
            highScoreLabel = "Nível",
            accentArgb = 0xFFFB7185L
        ),
        GameExperience(
            id = "schulte_grid",
            title = "Grade de Foco 1→25",
            subtitle = "Atenção e leitura rápida · Tabela de Schulte 4×4 ou 5×5 com cronômetro e pontuação",
            assetPath = "games/schulte_grid/index.html",
            type = GameExperienceType.MINI_GAME_2D,
            recommendedMoods = listOf(MoodCategory.FOCO, MoodCategory.HYPE),
            keepScreenOn = false,
            supportsHighScore = true,
            highScoreLabel = "Pontos",
            accentArgb = 0xFF3B82F6L
        ),
        GameExperience(
            id = "stroop_focus",
            title = "Cor ou Palavra",
            subtitle = "Efeito Stroop · Toque na cor da tinta em 45s ou no modo Sem Tempo com combo",
            assetPath = "games/stroop_focus/index.html",
            type = GameExperienceType.MINI_GAME_2D,
            recommendedMoods = listOf(MoodCategory.FOCO, MoodCategory.FELIZ, MoodCategory.HYPE),
            keepScreenOn = false,
            supportsHighScore = true,
            highScoreLabel = "Acertos",
            accentArgb = 0xFFEC4899L
        )
    )

    val scenes3D: List<GameExperience> = allExperiences.filter { it.type == GameExperienceType.SCENE_3D }
    val miniGames2D: List<GameExperience> = allExperiences.filter { it.type == GameExperienceType.MINI_GAME_2D }

    fun findById(id: String): GameExperience? = allExperiences.firstOrNull { it.id == id }

    /**
     * Returns curated experiences matching the user's current mood, prioritizing direct matches.
     * When mood is null, returns a balanced highlight (both 3D experiences + 2 calm/focus games).
     */
    fun recommendedForMood(mood: MoodCategory?): List<GameExperience> {
        if (mood == null) {
            return listOfNotNull(
                findById("flower_field"),
                findById("endless_road"),
                findById("zen_bubbles"),
                findById("focus_orbit")
            )
        }
        return allExperiences
            .filter { mood in it.recommendedMoods }
            .sortedBy { it.recommendedMoods.indexOf(mood) }
    }

    fun filterByMood(mood: MoodCategory?): List<GameExperience> {
        if (mood == null) return allExperiences
        return allExperiences.filter { mood in it.recommendedMoods }
    }
}

/**
 * Compact key=score;... codec for storing game high scores inside DataStore without touching Room v4.
 */
object GameHighScoresCodec {

    fun encode(scores: Map<String, Int>): String {
        if (scores.isEmpty()) return ""
        return scores.entries
            .filter { (key, value) -> key.isNotBlank() && value >= 0 }
            .sortedBy { it.key }
            .joinToString(";") { (key, value) -> "${sanitizeKey(key)}=$value" }
    }

    fun decode(raw: String?): Map<String, Int> {
        if (raw.isNullOrBlank()) return emptyMap()
        val result = linkedMapOf<String, Int>()
        raw.split(";").forEach { token ->
            val idx = token.indexOf('=')
            if (idx <= 0 || idx >= token.lastIndex) return@forEach
            val key = token.substring(0, idx).trim()
            val score = token.substring(idx + 1).trim().toIntOrNull() ?: return@forEach
            if (key.isNotEmpty() && score >= 0) {
                result[key] = score
            }
        }
        return result
    }

    private fun sanitizeKey(key: String): String =
        key.replace(";", "").replace("=", "").trim()
}
