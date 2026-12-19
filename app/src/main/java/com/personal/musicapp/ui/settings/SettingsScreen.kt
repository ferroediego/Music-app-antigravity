package com.personal.musicapp.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.personal.musicapp.data.prefs.ThemeMode
import com.personal.musicapp.data.prefs.UserPreferences
import com.personal.musicapp.ui.theme.PresetAccents

@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onToggleDynamicColors: (Boolean) -> Unit,
    onSelectAccentColor: (Long) -> Unit,
    onToggleDailyCheckIn: (Boolean) -> Unit,
    onSelectGameFps: (Int) -> Unit,
    onPickLyricsFolder: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier.fillMaxSize()
    ) {
        item {
            Column {
                Text(
                    text = "Ajustes",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = "Personalização visual e otimização Galaxy A23",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Theme Mode section
        item {
            SettingsCard(title = "Aparência") {
                Text(
                    text = "Tema da interface",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val modes = listOf(
                        ThemeMode.AMOLED to "AMOLED",
                        ThemeMode.DARK to "Escuro",
                        ThemeMode.LIGHT to "Claro",
                        ThemeMode.SYSTEM to "Sistema"
                    )
                    modes.forEach { (mode, label) ->
                        FilterChip(
                            selected = preferences.themeMode == mode,
                            onClick = { onSelectThemeMode(mode) },
                            label = { Text(label, style = MaterialTheme.typography.labelMedium) }
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Cores dinâmicas da capa",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Extrai o tom dominante da capa em Dispatchers.Default (Palette API)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = preferences.useDynamicAlbumColors,
                        onCheckedChange = onToggleDynamicColors
                    )
                }

                Spacer(Modifier.height(14.dp))

                Text(
                    text = "Cor de destaque padrão",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PresetAccents.forEach { argb ->
                        val selected = preferences.accentColorArgb == argb
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color(argb))
                                .then(
                                    if (selected) {
                                        Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable { onSelectAccentColor(argb) },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selecionado",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Lyrics folder (Android 14 Scoped Storage helper)
        item {
            SettingsCard(title = "Letras Offline (.lrc)") {
                Text(
                    text = if (preferences.lyricsTreeUri.isNullOrBlank()) {
                        "O app busca automaticamente arquivos .lrc na mesma pasta da música. No Android 14, você também pode autorizar sua pasta de músicas abaixo para garantir leitura sob Scoped Storage."
                    } else {
                        "Pasta de letras autorizada via SAF ativa. Arquivos .lrc serão lidos normalmente no Android 14."
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                FilledTonalButton(onClick = onPickLyricsFolder) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (preferences.lyricsTreeUri.isNullOrBlank()) "Selecionar pasta de músicas (.lrc)"
                        else "Alterar pasta autorizada"
                    )
                }
            }
        }

        // Performance & Phase 2 preferences
        item {
            SettingsCard(title = "Desempenho e Módulos") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Check-in emocional diário",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Ativa lembrete discreto na aba Humor (Fase 2)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = preferences.dailyCheckInEnabled,
                        onCheckedChange = onToggleDailyCheckIn
                    )
                }

                Spacer(Modifier.height(14.dp))

                Text(
                    text = "Limite de FPS dos jogos 3D (Snapdragon 680 / 4 GB RAM)",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "Use 30 FPS para economizar bateria e manter o áudio DSP sem cortes.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(30, 60).forEach { fps ->
                        FilterChip(
                            selected = preferences.gameTargetFps == fps,
                            onClick = { onSelectGameFps(fps) },
                            label = { Text("$fps FPS") }
                        )
                    }
                }
            }
        }

        item {
            SettingsCard(title = "Sobre a Build") {
                Text(
                    text = "Pulse Music · Fase 1 (Completa)",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "Motor Media3 ExoPlayer + MediaSessionService · Coil cache leve (4 GB RAM) · 100% offline · Android 14 (API 34).",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}
