package com.personal.musicapp.ui.games

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LocalFlorist
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personal.musicapp.data.model.GameExperience
import com.personal.musicapp.data.model.GameExperienceType
import com.personal.musicapp.data.model.GamesCatalog
import com.personal.musicapp.data.model.MoodCategory
import com.personal.musicapp.data.prefs.GameQualityMode

/**
 * Native Compose Hub for the "Jogos" tab.
 * Never instantiates a WebView here — WebView is created strictly on-demand when launching a game.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GamesScreen(
    currentMood: MoodCategory?,
    targetFps: Int,
    qualityMode: GameQualityMode,
    highScores: Map<String, Int>,
    onLaunchExperience: (GameExperience) -> Unit,
    onOpenPerformanceSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedFilterKey by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedMoodFilter = selectedFilterKey?.let { MoodCategory.fromKey(it) }

    val recommended = remember(currentMood) { GamesCatalog.recommendedForMood(currentMood) }
    val filtered3D = remember(selectedMoodFilter) {
        GamesCatalog.filterByMood(selectedMoodFilter).filter { it.type == GameExperienceType.SCENE_3D }
    }
    val filtered2D = remember(selectedMoodFilter) {
        GamesCatalog.filterByMood(selectedMoodFilter).filter { it.type == GameExperienceType.MINI_GAME_2D }
    }

    LazyColumn(
        contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier.fillMaxSize()
    ) {
        // Header + Circular Settings shortcut
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Experiências & Jogos",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "100% offline · ${targetFps} FPS · ${qualityMode.label}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                com.personal.musicapp.ui.components.BentoCircleIconButton(
                    icon = Icons.Rounded.Tune,
                    contentDescription = "Ajustes de desempenho",
                    tint = MaterialTheme.colorScheme.primary,
                    onClick = onOpenPerformanceSettings
                )
            }
        }

        // Bento Hero Banner for Games & Current Mood
        item {
            val heroAccent = currentMood?.color ?: MaterialTheme.colorScheme.primary
            com.personal.musicapp.ui.components.BentoHeroCard(
                badgeText = if (currentMood != null) "✦ Humor atual · ${currentMood.label}" else "✦ 100% Offline",
                title = "Relaxe ouvindo música",
                subtitle = if (currentMood != null) {
                    "Experiências 3D e mini-jogos selecionados para combinar com ${currentMood.label.lowercase()}."
                } else {
                    "${GamesCatalog.scenes3D.size} cenários 3D contemplativos e ${GamesCatalog.miniGames2D.size} mini-jogos leves sem interromper seu player."
                },
                accentColor = heroAccent,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        // High-Contrast Bento Pill Mood Filter Chips (Todos + 6 Moods)
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    com.personal.musicapp.ui.components.BentoPillChip(
                        label = "Todos",
                        selected = selectedMoodFilter == null,
                        onClick = { selectedFilterKey = null }
                    )
                }
                items(MoodCategory.entries, key = { it.key }) { mood ->
                    com.personal.musicapp.ui.components.BentoPillChip(
                        label = mood.label,
                        selected = selectedMoodFilter == mood,
                        onClick = {
                            selectedFilterKey = if (selectedMoodFilter == mood) null else mood.key
                        }
                    )
                }
            }
        }

        // "Recomendados para hoje" based on current user mood
        if (selectedMoodFilter == null) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Recomendados para hoje",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (currentMood != null) {
                                    "Com base no seu humor atual: ${currentMood.label}"
                                } else {
                                    "Seleção equilibrada para apreciar ouvindo música"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(recommended, key = { "rec_${it.id}" }) { exp ->
                            RecommendedExperienceCard(
                                experience = exp,
                                highScore = highScores[exp.id] ?: 0,
                                onClick = { onLaunchExperience(exp) }
                            )
                        }
                    }
                }
            }
        }

        // Section: 3D Experiences (Modo Apreciar / Modo Viagem)
        if (filtered3D.isNotEmpty()) {
            item {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Cenários 3D · Apreciar & Viagem",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    filtered3D.forEach { exp ->
                        ExperienceListCard(
                            experience = exp,
                            highScore = highScores[exp.id] ?: 0,
                            onClick = { onLaunchExperience(exp) }
                        )
                    }
                }
            }
        }

        // Section: 2D Casual Mini-Games
        if (filtered2D.isNotEmpty()) {
            item {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Mini-Jogos Casuais por Humor",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    filtered2D.forEach { exp ->
                        ExperienceListCard(
                            experience = exp,
                            highScore = highScores[exp.id] ?: 0,
                            onClick = { onLaunchExperience(exp) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RecommendedExperienceCard(
    experience: GameExperience,
    highScore: Int,
    onClick: () -> Unit
) {
    val accent = Color(experience.accentArgb)
    val bgBrush = Brush.linearGradient(
        colors = listOf(
            accent.copy(alpha = 0.24f),
            MaterialTheme.colorScheme.surfaceContainerHigh
        )
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .width(230.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .background(bgBrush)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = iconForExperience(experience.id),
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.75f)
                ) {
                    Text(
                        text = experience.type.badge,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Text(
                text = experience.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = experience.subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (experience.supportsHighScore && highScore > 0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "${experience.highScoreLabel}: $highScore",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                } else {
                    Text(
                        text = experience.recommendedMoods.take(2).joinToString(" · ") { it.label },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Abrir",
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExperienceListCard(
    experience: GameExperience,
    highScore: Int,
    onClick: () -> Unit
) {
    val accent = Color(experience.accentArgb)
    com.personal.musicapp.ui.components.BentoCard(
        cornerRadius = 22.dp,
        contentPadding = 14.dp,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = iconForExperience(experience.id),
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(26.dp)
                )
            }

            Spacer(Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = experience.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = accent.copy(alpha = 0.18f)
                    ) {
                        Text(
                            text = experience.type.badge,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                Spacer(Modifier.height(3.dp))

                Text(
                    text = experience.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(Modifier.height(8.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    experience.recommendedMoods.take(3).forEach { mood ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Text(
                                text = mood.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }

                    if (experience.supportsHighScore && highScore > 0) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = accent.copy(alpha = 0.18f)
                        ) {
                            Text(
                                text = "${experience.highScoreLabel}: $highScore",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = accent,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.width(8.dp))

            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Jogar",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

private fun iconForExperience(id: String): ImageVector = when (id) {
    "flower_field" -> Icons.Rounded.LocalFlorist
    "endless_road" -> Icons.Rounded.DirectionsCar
    "flappy" -> Icons.Rounded.SportsEsports
    "zen_bubbles" -> Icons.Rounded.WaterDrop
    "constellations" -> Icons.Rounded.AutoAwesome
    "focus_orbit" -> Icons.Rounded.Radar
    "light_sequence" -> Icons.Rounded.Lightbulb
    "schulte_grid" -> Icons.Rounded.GridView
    "stroop_focus" -> Icons.Rounded.Palette
    else -> Icons.Rounded.SportsEsports
}
