package com.personal.musicapp.ui.lab

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.personal.musicapp.audio.AmbientLayer
import com.personal.musicapp.audio.DspPreset
import com.personal.musicapp.audio.DspUiState
import com.personal.musicapp.audio.ReverbLevel
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LabScreen(
    dspState: DspUiState,
    onApplyPreset: (DspPreset) -> Unit,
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
    onCrossfadeChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier.fillMaxSize()
    ) {
        item {
            Column {
                Text("Laboratório DSP", style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = "Efeitos em tempo real, Áudio 8D e som ambiente 100% offline",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 1. One-Tap Presets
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
                            selected = dspState.activePreset == preset,
                            onClick = { onApplyPreset(preset) },
                            label = { Text(preset.label) }
                        )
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

                LabeledSlider(
                    label = "Velocidade",
                    valueText = "%.2fx".format(dspState.speed),
                    value = dspState.speed,
                    valueRange = 0.50f..2.00f,
                    onValueChange = onSpeedChange
                )

                LabeledSlider(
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
                    Spacer(Modifier.height(8.dp))
                    val secPerRev = (1f / dspState.audio8DRotationHz.coerceAtLeast(0.05f))
                    LabeledSlider(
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
                        LabeledSlider(
                            label = band.freqLabel,
                            valueText = "%+.1f dB".format(db),
                            value = band.levelMb.toFloat(),
                            valueRange = band.minMb.toFloat()..band.maxMb.toFloat(),
                            onValueChange = { onEqBandChange(band.index, it.roundToInt().toShort()) }
                        )
                    }
                }
            }
        }

        // 5. Offline Ambient Layers
        item {
            LabCard(title = "Camadas de Som Ambiente", icon = Icons.Rounded.WaterDrop) {
                Text(
                    text = "Loops offline em assets/ambient/ — pausam automaticamente junto com a música.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))

                AmbientLayer.entries.forEach { layer ->
                    val vol = dspState.ambientVolumes[layer] ?: 0f
                    val icon = when (layer) {
                        AmbientLayer.RAIN -> Icons.Rounded.WaterDrop
                        AmbientLayer.WIND -> Icons.Rounded.Air
                        AmbientLayer.FIREPLACE -> Icons.Rounded.LocalFireDepartment
                        AmbientLayer.VINYL -> Icons.Rounded.Album
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (vol > 0.01f) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(layer.label, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = if (vol <= 0.01f) "Off" else "${(vol * 100).roundToInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (vol > 0.01f) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Slider(
                                value = vol,
                                onValueChange = { onAmbientVolumeChange(layer, it) },
                                valueRange = 0f..1f
                            )
                        }
                    }
                }
            }
        }

        // 6. Smart Crossfade
        item {
            LabCard(title = "Crossfade Inteligente", icon = Icons.Rounded.GraphicEq) {
                LabeledSlider(
                    label = "Transição suave entre faixas",
                    valueText = if (dspState.crossfadeSeconds == 0) "Desativado" else "${dspState.crossfadeSeconds}s",
                    value = dspState.crossfadeSeconds.toFloat(),
                    valueRange = 0f..10f,
                    steps = 9,
                    onValueChange = { onCrossfadeChange(it.roundToInt()) }
                )
            }
        }
    }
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
private fun LabeledSlider(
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
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps
        )
    }
}
