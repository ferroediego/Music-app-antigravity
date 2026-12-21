package com.personal.musicapp.ui.settings

import android.content.Intent
import android.net.Uri
import android.provider.Settings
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
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.personal.musicapp.data.prefs.GameQualityMode
import com.personal.musicapp.data.prefs.ThemeMode
import com.personal.musicapp.data.prefs.TrackTitleDisplayMode
import com.personal.musicapp.data.prefs.UserPreferences
import com.personal.musicapp.data.prefs.VisualizerStyle
import com.personal.musicapp.ui.theme.PresetAccents

@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    hasRecordAudioPermission: Boolean = false,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onToggleDynamicColors: (Boolean) -> Unit,
    onSelectAccentColor: (Long) -> Unit,
    onToggleDailyCheckIn: (Boolean) -> Unit,
    onToggleLockScreenPicker: (Boolean) -> Unit,
    onToggleLockScreenAutoOpen: (Boolean) -> Unit,
    onSelectGameFps: (Int) -> Unit,
    onSelectGameQuality: (GameQualityMode) -> Unit,
    onSelectVisualizerStyle: (VisualizerStyle) -> Unit = {},
    onToggleVisualizerReactiveAudio: (Boolean) -> Unit = {},
    onSelectTrackTitleDisplayMode: (TrackTitleDisplayMode) -> Unit = {},
    onRequestRecordAudioPermission: () -> Unit = {},
    onExportBackup: () -> Unit = {},
    onImportBackup: () -> Unit = {},
    onPickLyricsFolder: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showMicRationale by remember { mutableStateOf(false) }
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
                    text = "Personalização visual, humor e desempenho Galaxy A23 4G",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 1. Visual Theme & Colors
        item {
            SettingsCard(title = "Tema Visual & Cores do App") {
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
                        ThemeMode.LIGHT to "Claro",
                        ThemeMode.DARK to "Escuro",
                        ThemeMode.AMOLED to "AMOLED"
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

                Text(
                    text = "Nomes longos das músicas",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Escolha entre cortar com reticências, rolar horizontalmente ou expandir em várias linhas.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TrackTitleDisplayMode.entries.forEach { mode ->
                        FilterChip(
                            selected = preferences.trackTitleDisplayMode == mode,
                            onClick = { onSelectTrackTitleDisplayMode(mode) },
                            label = { Text(mode.label, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                            modifier = Modifier.weight(1f)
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
                            text = "Usar cor dinâmica da capa do álbum",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Extrai o tom da capa em Dispatchers.Default (Palette API)",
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
                    text = "Cores de destaque minimalistas (8 opções)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))

                // 4x2 grid of 8 minimalist accent swatches
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    PresetAccents.chunked(4).forEach { rowColors ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            rowColors.forEach { argb ->
                                val selected = preferences.accentColorArgb == argb
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(Color(argb))
                                        .then(
                                            if (selected) {
                                                Modifier.border(
                                                    2.5.dp,
                                                    MaterialTheme.colorScheme.onSurface,
                                                    CircleShape
                                                )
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
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Mood & Daily Check-in
        item {
            SettingsCard(title = "Humor") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Check-in Diário automático",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Exibe o modal \"Como está seu humor hoje?\" na primeira abertura do dia",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = preferences.dailyCheckInEnabled,
                        onCheckedChange = onToggleDailyCheckIn
                    )
                }
            }
        }

        // 3. Lock Screen Optimization (Android 14 / Samsung One UI)
        item {
            SettingsCard(title = "Tela de Bloqueio") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            text = "Permitir escolher músicas com a tela bloqueada",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Privacidade: exibe sua fila, busca, playlists e humores sobre a tela bloqueada sem desbloquear o celular.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = preferences.lockScreenPickerEnabled,
                        onCheckedChange = onToggleLockScreenPicker
                    )
                }

                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            text = "Abrir painel ao ligar a tela tocando música",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (preferences.lockScreenPickerEnabled) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                        Text(
                            text = "Na One UI / Android 14, você também pode sempre abrir pelo botão \"Trocar música\" ou tocando na notificação de mídia.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = preferences.lockScreenAutoOpenOnScreenOn && preferences.lockScreenPickerEnabled,
                        enabled = preferences.lockScreenPickerEnabled,
                        onCheckedChange = onToggleLockScreenAutoOpen
                    )
                }

                Spacer(Modifier.height(12.dp))

                FilledTonalButton(
                    onClick = {
                        val batteryIntent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                        val fallbackIntent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", context.packageName, null)
                        }
                        runCatching { context.startActivity(batteryIntent) }
                            .onFailure { runCatching { context.startActivity(fallbackIntent) } }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BatteryChargingFull,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Otimização de bateria do app")
                }
            }
        }

        // 4. Performance (Galaxy A23 4G / Snapdragon 680 / 4 GB RAM)
        item {
            SettingsCard(title = "Desempenho (Snapdragon 680 · 4 GB RAM)") {
                Text(
                    text = "Limite de FPS para a aba de Jogos",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "30 FPS reduz uso de bateria e prioriza o áudio DSP sem cortes.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterChip(
                        selected = preferences.gameTargetFps == 30,
                        onClick = { onSelectGameFps(30) },
                        label = { Text("30 FPS (Economia)") }
                    )
                    FilterChip(
                        selected = preferences.gameTargetFps == 60,
                        onClick = { onSelectGameFps(60) },
                        label = { Text("60 FPS (Fluido)") }
                    )
                }

                Spacer(Modifier.height(14.dp))

                Text(
                    text = "Qualidade dos cenários 3D",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "Define resolução e densidade de partículas nos cenários WebGL offline.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GameQualityMode.entries.forEach { quality ->
                        FilterChip(
                            selected = preferences.gameQualityMode == quality,
                            onClick = { onSelectGameQuality(quality) },
                            label = { Text(quality.label) }
                        )
                    }
                }
            }
        }

        // 5. Audio Visualizer
        item {
            SettingsCard(title = "Visualizador de Áudio") {
                Text(
                    text = "Estilo no Player",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "Canvas leve com 30/60 FPS e pausa automática em segundo plano.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VisualizerStyle.entries.forEach { style ->
                        FilterChip(
                            selected = preferences.visualizerStyle == style,
                            onClick = { onSelectVisualizerStyle(style) },
                            label = { Text(style.label, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            text = "Espectro reativo real (FFT)",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = if (preferences.visualizerReactiveAudio && hasRecordAudioPermission) {
                                "Ativo via AudioFX Visualizer local. Cai para animação rítmica suave se o dispositivo/Bluetooth bloquear."
                            } else {
                                "Por padrão usa animação rítmica suave sem pedir permissão. Ative para reagir ao áudio real (nada é gravado)."
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = preferences.visualizerReactiveAudio && hasRecordAudioPermission,
                        onCheckedChange = { enable ->
                            if (!enable) {
                                onToggleVisualizerReactiveAudio(false)
                            } else if (hasRecordAudioPermission) {
                                onToggleVisualizerReactiveAudio(true)
                            } else {
                                showMicRationale = true
                            }
                        }
                    )
                }
            }
        }

        // 6. Data & Offline JSON Backup
        item {
            SettingsCard(title = "Dados e Backup") {
                Text(
                    text = "Exporte ou restaure um arquivo .json 100% offline com suas playlists manuais e inteligentes, favoritas, histórico, humores, presets DSP, timelines de velocidade, tags locais, recordes dos jogos e ajustes.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilledTonalButton(
                        onClick = onExportBackup,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Exportar", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onImportBackup,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Restaurar", maxLines = 1)
                    }
                }
            }
        }

        // 7. Offline Lyrics SAF Helper
        item {
            SettingsCard(title = "Letras Offline (.lrc)") {
                Text(
                    text = if (preferences.lyricsTreeUri.isNullOrBlank()) {
                        "O app busca automaticamente arquivos .lrc na mesma pasta da música. No Android 14, você pode autorizar sua pasta de músicas abaixo para leitura sob Scoped Storage."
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

        item {
            SettingsCard(title = "Sobre a Build") {
                Text(
                    text = "Pulse Music · v1.0.0 (Versão Final)",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "Media3 ExoPlayer + DSP/8D + Visualizador Reativo + Playlists Inteligentes + Backup Offline (.json) + Exportação Offline + Timeline + Estúdio de Remix + Widgets + Tela de Bloqueio + 9 Experiências & Jogos Offline · Android 14 (API 34).",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (showMicRationale) {
        AlertDialog(
            onDismissRequest = { showMicRationale = false },
            title = { Text("Permissão para espectro real") },
            text = {
                Text(
                    "O Android exige a permissão RECORD_AUDIO apenas para ler o espectro de frequências " +
                        "da música tocando neste player via AudioFX Visualizer. Nada é gravado, salvo ou enviado. " +
                        "Se preferir negar, o modo rítmico suave continuará funcionando normalmente."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showMicRationale = false
                        onRequestRecordAudioPermission()
                    }
                ) {
                    Text("Permitir")
                }
            },
            dismissButton = {
                TextButton(onClick = { showMicRationale = false }) {
                    Text("Agora não")
                }
            }
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    com.personal.musicapp.ui.components.BentoCard(contentPadding = 16.dp) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(10.dp))
        content()
    }
}
