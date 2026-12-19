package com.personal.musicapp.ui.lab

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personal.musicapp.audio.AmbientLayer
import com.personal.musicapp.audio.DspPreset
import com.personal.musicapp.audio.DspUiState
import com.personal.musicapp.audio.ReverbLevel
import com.personal.musicapp.data.local.CustomDspPresetEntity
import com.personal.musicapp.data.model.Track
import com.personal.musicapp.data.model.TrackSpeedAutomation
import com.personal.musicapp.ui.components.ThinSlider
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun LabScreen(
    dspState: DspUiState,
    customPresets: List<CustomDspPresetEntity>,
    currentTrack: Track?,
    currentTrackAutomation: TrackSpeedAutomation?,
    onApplyPreset: (DspPreset) -> Unit,
    onApplyCustomPreset: (CustomDspPresetEntity) -> Unit,
    onSaveCustomPreset: (String) -> Unit,
    onRenameCustomPreset: (Long, String) -> Unit,
    onOverwriteCustomPreset: (CustomDspPresetEntity) -> Unit,
    onDeleteCustomPreset: (Long) -> Unit,
    onExportWithCustomPreset: (CustomDspPresetEntity) -> Unit,
    onOpenExportCurrentTrack: () -> Unit,
    onOpenSpeedAutomation: () -> Unit,
    onOpenRemixStudio: () -> Unit,
    onSpeedChange: (Float) -> Unit,
    onPitchChange: (Float) -> Unit,
    onToggleLinkSpeedPitch: (Boolean) -> Unit,
    onSelectReverb: (ReverbLevel) -> Unit,
    onToggleEq: (Boolean) -> Unit,
    onEqBandChange: (Short, Short) -> Unit,
    onResetEq: () -> Unit,
    onToggleAudio8D: (Boolean) -> Unit,
    onAudio8DRotationChange: (Float) -> Unit,
    onAmbientVolumeChange: (AmbientLayer, Float) -> Unit,
    onAmbientMasterVolumeChange: (Float) -> Unit,
    onStepAmbientVolume: (AmbientLayer, Float) -> Unit,
    onToggleAmbientMute: (AmbientLayer) -> Unit,
    onResetAllAmbient: () -> Unit,
    onFadeOutChange: (Int) -> Unit,
    onFadeInChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var showSaveDialog by remember { mutableStateOf(false) }
    var presetPendingRename by remember { mutableStateOf<CustomDspPresetEntity?>(null) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier.fillMaxSize()
    ) {
        item {
            Column {
                Text("Laboratório DSP", style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = "Efeitos em tempo real, exportação offline, timeline, remix e som ambiente",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 0. Offline Production Tools (Export Modified Track, Speed Timeline, Remix Studio)
        item {
            LabCard(title = "Estúdio & Exportação Offline", icon = Icons.Rounded.Download) {
                Text(
                    text = if (currentTrack != null) {
                        "Faixa atual: ${currentTrack.title}"
                    } else {
                        "Toque uma música para exportar ou criar Timeline; o Estúdio de Remix funciona com qualquer faixa."
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(10.dp))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = onOpenExportCurrentTrack,
                        enabled = currentTrack != null,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Exportar versão modificada (M4A / WAV)")
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val activeSegCount = if (currentTrackAutomation?.enabled == true) {
                            currentTrackAutomation.segments.size
                        } else {
                            0
                        }
                        OutlinedButton(
                            onClick = onOpenSpeedAutomation,
                            enabled = currentTrack != null,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Icon(Icons.Rounded.Timeline, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (activeSegCount > 0) "Timeline ($activeSegCount)" else "Velocidade/Trechos",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = onOpenRemixStudio,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Estúdio de Remix",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // 1. One-Tap Presets (4 Built-in + Custom Saved Presets)
        item {
            LabCard(title = "Presets de 1 toque", icon = Icons.Rounded.AutoAwesome) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        DspPreset.NORMAL,
                        DspPreset.SPEED_UP,
                        DspPreset.SLOWED_REVERB,
                        DspPreset.NIGHTCORE
                    ).forEach { preset ->
                        FilterChip(
                            selected = dspState.activePreset == preset && dspState.activeCustomPresetId == null,
                            onClick = { onApplyPreset(preset) },
                            label = { Text(preset.label) }
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                FilledTonalButton(
                    onClick = { showSaveDialog = true },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Salvar preset atual")
                }

                if (customPresets.isNotEmpty()) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                    Text(
                        text = "Meus presets salvos (toque para aplicar · segure ou ⋮ para gerenciar)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        customPresets.forEach { custom ->
                            val isSelected = dspState.activeCustomPresetId == custom.id
                            var menuOpen by remember(custom.id) { mutableStateOf(false) }

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .combinedClickable(
                                        onClick = { onApplyCustomPreset(custom) },
                                        onLongClick = { menuOpen = true }
                                    )
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = custom.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = if (isSelected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val tags = buildList {
                                            add("%.2fx/%.2fx".format(custom.speed, custom.pitch))
                                            if (custom.reverbPreset != ReverbLevel.OFF.name) add("Reverb")
                                            if (custom.eqEnabled) add("EQ")
                                            if (custom.audio8DEnabled) add("8D")
                                            if (custom.rainVolume > 0.01f || custom.windVolume > 0.01f ||
                                                custom.fireplaceVolume > 0.01f || custom.vinylVolume > 0.01f
                                            ) {
                                                add("Ambiente ${(custom.ambientMasterVolume * 100).roundToInt()}%")
                                            }
                                        }
                                        Text(
                                            text = tags.joinToString(" · "),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    Box {
                                        IconButton(onClick = { menuOpen = true }) {
                                            Icon(
                                                imageVector = Icons.Rounded.MoreVert,
                                                contentDescription = "Gerenciar preset"
                                            )
                                        }
                                        DropdownMenu(
                                            expanded = menuOpen,
                                            onDismissRequest = { menuOpen = false }
                                        ) {
                                            if (currentTrack != null) {
                                                DropdownMenuItem(
                                                    text = { Text("Exportar música com este preset") },
                                                    leadingIcon = { Icon(Icons.Rounded.Download, contentDescription = null) },
                                                    onClick = {
                                                        menuOpen = false
                                                        onExportWithCustomPreset(custom)
                                                    }
                                                )
                                            }
                                            DropdownMenuItem(
                                                text = { Text("Renomear") },
                                                leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                                                onClick = {
                                                    menuOpen = false
                                                    presetPendingRename = custom
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Sobrescrever com ajustes atuais") },
                                                leadingIcon = { Icon(Icons.Rounded.Save, contentDescription = null) },
                                                onClick = {
                                                    menuOpen = false
                                                    onOverwriteCustomPreset(custom)
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Excluir", color = MaterialTheme.colorScheme.error) },
                                                leadingIcon = {
                                                    Icon(
                                                        Icons.Rounded.DeleteOutline,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.error
                                                    )
                                                },
                                                onClick = {
                                                    menuOpen = false
                                                    onDeleteCustomPreset(custom.id)
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Speed & Pitch
        item {
            LabCard(title = "Velocidade & Tom (Pitch)", icon = Icons.Rounded.Speed) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Rounded.Link,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text("Vincular Velocidade + Tom", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Essencial para Speed Up e Slowed autênticos",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = dspState.linkSpeedPitch,
                        onCheckedChange = onToggleLinkSpeedPitch
                    )
                }

                Spacer(Modifier.height(10.dp))

                LabeledThinSlider(
                    label = "Velocidade",
                    valueText = "%.2fx".format(dspState.speed),
                    value = dspState.speed,
                    valueRange = 0.50f..2.00f,
                    onValueChange = onSpeedChange
                )

                Spacer(Modifier.height(6.dp))

                LabeledThinSlider(
                    label = "Tom (Pitch)",
                    valueText = "%.2fx".format(dspState.pitch),
                    value = dspState.pitch,
                    valueRange = 0.50f..2.00f,
                    onValueChange = onPitchChange
                )
            }
        }

        // 3. Real 8D Audio Processor
        item {
            LabCard(title = "Áudio 8D Espacial", icon = Icons.Rounded.Headphones) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Ativar rotação 8D (fones de ouvido)", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Panning estéreo senoidal em tempo real no AudioProcessor",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = dspState.audio8DEnabled,
                        onCheckedChange = onToggleAudio8D
                    )
                }

                if (dspState.audio8DEnabled) {
                    Spacer(Modifier.height(10.dp))
                    val secPerRev = (1f / dspState.audio8DRotationHz.coerceAtLeast(0.05f))
                    LabeledThinSlider(
                        label = "Velocidade de rotação",
                        valueText = "%.1fs / volta".format(secPerRev),
                        value = dspState.audio8DRotationHz,
                        valueRange = 0.05f..0.50f,
                        onValueChange = onAudio8DRotationChange
                    )
                }
            }
        }

        // 4. Reverb & Native Equalizer
        item {
            LabCard(title = "Reverb & Equalizador", icon = Icons.Rounded.Equalizer) {
                Text(
                    text = "Reverb nativo",
                    style = MaterialTheme.typography.titleMedium
                )
                if (!dspState.reverbSupported) {
                    Text(
                        text = "PresetReverb não suportado neste dispositivo.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ReverbLevel.entries.forEach { level ->
                            FilterChip(
                                selected = dspState.reverbLevel == level,
                                onClick = { onSelectReverb(level) },
                                label = { Text(level.label) }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Equalizador nativo", style = MaterialTheme.typography.titleMedium)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (dspState.eqEnabled && dspState.eqBands.isNotEmpty()) {
                            TextButton(onClick = onResetEq) {
                                Text("Flat")
                            }
                        }
                        Switch(
                            checked = dspState.eqEnabled,
                            onCheckedChange = onToggleEq,
                            enabled = dspState.eqSupported
                        )
                    }
                }

                if (!dspState.eqSupported) {
                    Text(
                        text = "Equalizador nativo indisponível nesta sessão.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else if (dspState.eqBands.isEmpty()) {
                    Text(
                        text = "Inicie a reprodução de uma música para carregar as bandas do equalizador.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else if (dspState.eqEnabled) {
                    Spacer(Modifier.height(6.dp))
                    dspState.eqBands.forEach { band ->
                        val db = band.levelMb / 100f
                        LabeledThinSlider(
                            label = band.freqLabel,
                            valueText = "%+.1f dB".format(db),
                            value = band.levelMb.toFloat(),
                            valueRange = band.minMb.toFloat()..band.maxMb.toFloat(),
                            onValueChange = { onEqBandChange(band.index, it.roundToInt().toShort()) }
                        )
                        Spacer(Modifier.height(4.dp))
                    }
                }
            }
        }

        // 5. Offline Ambient Layers (Master Volume 0-150% + Mute Memory + +/- 5% Steps)
        item {
            LabCard(title = "Camadas de Som Ambiente", icon = Icons.Rounded.WaterDrop) {
                Text(
                    text = "Loops offline em assets/ambient/ — toque no ícone para mutar/desmutar e use o volume geral até 150% com ganho seguro.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))

                // Master volume (0%..150%) + Zerar tudo
                val masterPct = (dspState.ambientMasterVolume * 100f).roundToInt()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Volume geral dos ambientes",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = if (masterPct > 100) {
                                "$masterPct% (Ganho extra ativo)"
                            } else {
                                "$masterPct%"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    TextButton(onClick = onResetAllAmbient) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Zerar tudo")
                    }
                }
                ThinSlider(
                    value = dspState.ambientMasterVolume,
                    onValueChange = onAmbientMasterVolumeChange,
                    valueRange = 0f..1.5f
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

                AmbientLayer.entries.forEach { layer ->
                    val vol = dspState.ambientVolumes[layer] ?: 0f
                    val isActive = vol > 0.01f
                    val icon = when (layer) {
                        AmbientLayer.RAIN -> Icons.Rounded.WaterDrop
                        AmbientLayer.WIND -> Icons.Rounded.Air
                        AmbientLayer.FIREPLACE -> Icons.Rounded.LocalFireDepartment
                        AmbientLayer.VINYL -> Icons.Rounded.Album
                    }
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { onToggleAmbientMute(layer) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = if (isActive) icon else Icons.AutoMirrored.Rounded.VolumeOff,
                                    contentDescription = if (isActive) "Mutar ${layer.label}" else "Ativar ${layer.label}",
                                    tint = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = layer.label,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = if (!isActive) "Off" else "${(vol * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            IconButton(
                                onClick = { onStepAmbientVolume(layer, -0.05f) },
                                enabled = vol > 0.001f,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Rounded.Remove, contentDescription = "-5%", modifier = Modifier.size(16.dp))
                            }
                            IconButton(
                                onClick = { onStepAmbientVolume(layer, 0.05f) },
                                enabled = vol < 0.999f,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "+5%", modifier = Modifier.size(16.dp))
                            }
                        }
                        ThinSlider(
                            value = vol,
                            onValueChange = { onAmbientVolumeChange(layer, it) },
                            valueRange = 0f..1f,
                            modifier = Modifier.padding(start = 34.dp, end = 6.dp)
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                }
            }
        }

        // 6. Smooth Perceptual Fade-out -> Fade-in Transition
        item {
            LabCard(title = "Transição Suave (Fade-out → Fade-in)", icon = Icons.Rounded.GraphicEq) {
                Text(
                    text = "Curva quadrática perceptual: reduz suavemente no fim da faixa atual e sobe gradualmente ao iniciar a próxima faixa automaticamente.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))

                LabeledThinSlider(
                    label = "Fade-out no fim da faixa",
                    valueText = if (dspState.fadeOutSeconds == 0) "Off" else "${dspState.fadeOutSeconds}s",
                    value = dspState.fadeOutSeconds.toFloat(),
                    valueRange = 0f..10f,
                    steps = 9,
                    onValueChange = { onFadeOutChange(it.roundToInt()) }
                )

                Spacer(Modifier.height(6.dp))

                LabeledThinSlider(
                    label = "Fade-in no início da próxima",
                    valueText = if (dspState.fadeInSeconds == 0) "Off" else "${dspState.fadeInSeconds}s",
                    value = dspState.fadeInSeconds.toFloat(),
                    valueRange = 0f..10f,
                    steps = 9,
                    onValueChange = { onFadeInChange(it.roundToInt()) }
                )
            }
        }
    }

    if (showSaveDialog) {
        PresetNameDialog(
            title = "Salvar preset atual",
            initialName = "",
            confirmLabel = "Salvar",
            onDismiss = { showSaveDialog = false },
            onConfirm = { name ->
                onSaveCustomPreset(name)
                showSaveDialog = false
            }
        )
    }

    presetPendingRename?.let { target ->
        PresetNameDialog(
            title = "Renomear preset",
            initialName = target.name,
            confirmLabel = "Salvar",
            onDismiss = { presetPendingRename = null },
            onConfirm = { newName ->
                onRenameCustomPreset(target.id, newName)
                presetPendingRename = null
            }
        )
    }
}

@Composable
private fun PresetNameDialog(
    title: String,
    initialName: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nome do preset") },
                placeholder = { Text("Ex.: Chuva + Slowed, Estudo Lo-Fi…") },
                singleLine = true
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(name) },
                enabled = name.isNotBlank()
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
private fun LabCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun LabeledThinSlider(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }
        ThinSlider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps
        )
    }
}
