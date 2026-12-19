package com.personal.musicapp.ui.lab

import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personal.musicapp.audio.AmbientLayer
import com.personal.musicapp.audio.DspUiState
import com.personal.musicapp.audio.ReverbLevel
import com.personal.musicapp.audio.export.AudioExportEngine
import com.personal.musicapp.audio.export.ExportFormat
import com.personal.musicapp.audio.export.ExportResult
import com.personal.musicapp.audio.export.ExportTrackConfig
import com.personal.musicapp.data.local.CustomDspPresetEntity
import com.personal.musicapp.data.model.Track
import com.personal.musicapp.data.model.TrackSpeedAutomation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

data class ExportPresetSeed(
    val label: String?,
    val speed: Float,
    val pitch: Float,
    val reverbLevel: ReverbLevel,
    val audio8DEnabled: Boolean,
    val audio8DRotationHz: Float,
    val ambientVolumes: Map<AmbientLayer, Float>,
    val ambientMasterVolume: Float
) {
    companion object {
        fun fromDspState(dsp: DspUiState) = ExportPresetSeed(
            label = dsp.activeCustomPresetName,
            speed = dsp.speed,
            pitch = dsp.pitch,
            reverbLevel = dsp.reverbLevel,
            audio8DEnabled = dsp.audio8DEnabled,
            audio8DRotationHz = dsp.audio8DRotationHz,
            ambientVolumes = dsp.ambientVolumes,
            ambientMasterVolume = dsp.ambientMasterVolume
        )

        fun fromCustomPreset(entity: CustomDspPresetEntity) = ExportPresetSeed(
            label = entity.name,
            speed = entity.speed,
            pitch = entity.pitch,
            reverbLevel = runCatching { ReverbLevel.valueOf(entity.reverbPreset) }.getOrDefault(ReverbLevel.OFF),
            audio8DEnabled = entity.audio8DEnabled,
            audio8DRotationHz = entity.audio8DRotationHz,
            ambientVolumes = mapOf(
                AmbientLayer.RAIN to entity.rainVolume,
                AmbientLayer.WIND to entity.windVolume,
                AmbientLayer.FIREPLACE to entity.fireplaceVolume,
                AmbientLayer.VINYL to entity.vinylVolume
            ),
            ambientMasterVolume = entity.ambientMasterVolume
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExportTrackDialog(
    track: Track,
    seed: ExportPresetSeed,
    speedAutomation: TrackSpeedAutomation?,
    onExportFinished: (Uri) -> Unit,
    onPlayExportedUri: (Uri, String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val hasActiveAutomation = speedAutomation != null &&
        speedAutomation.enabled &&
        speedAutomation.segments.isNotEmpty()

    val defaultSuggestedName = remember(track.id, seed, hasActiveAutomation) {
        when {
            !seed.label.isNullOrBlank() -> "${track.title} - ${seed.label}"
            hasActiveAutomation -> "${track.title} (Timeline)"
            seed.speed < 0.96f -> "${track.title} (Slowed %.2fx)".format(seed.speed)
            seed.speed > 1.04f -> "${track.title} (Speed Up %.2fx)".format(seed.speed)
            seed.audio8DEnabled -> "${track.title} (8D)"
            else -> "${track.title} (Lab Edit)"
        }
    }

    var outputName by remember(defaultSuggestedName) { mutableStateOf(defaultSuggestedName) }
    var includeSpeedPitch by remember { mutableStateOf(true) }
    var includeAudio8D by remember { mutableStateOf(seed.audio8DEnabled) }
    var includeReverb by remember { mutableStateOf(seed.reverbLevel != ReverbLevel.OFF) }
    val hasAmbientActive = seed.ambientVolumes.values.any { it > 0.01f } && seed.ambientMasterVolume > 0.01f
    var includeAmbient by remember { mutableStateOf(hasAmbientActive) }
    var format by remember { mutableStateOf(ExportFormat.M4A_AAC) }
    var aacBitrateKbps by remember { mutableIntStateOf(192) }

    var isExporting by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var exportJob by remember { mutableStateOf<Job?>(null) }
    var completedResult by remember { mutableStateOf<ExportResult?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        onDispose { exportJob?.cancel() }
    }

    AlertDialog(
        onDismissRequest = {
            if (!isExporting) onDismiss()
        },
        title = {
            Column {
                Text("Exportar versão modificada")
                Text(
                    text = "${track.title} · ${track.artist}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (completedResult != null) {
                    val res = completedResult!!
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Exportação concluída!",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Salvo em Music/PulseMusic Exports/${res.displayName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                    Button(
                        onClick = {
                            onPlayExportedUri(res.mediaStoreUri, res.displayName.substringBeforeLast('.'))
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Tocar agora")
                    }
                } else {
                    OutlinedTextField(
                        value = outputName,
                        onValueChange = { outputName = it },
                        label = { Text("Nome do arquivo de saída") },
                        singleLine = true,
                        enabled = !isExporting,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(
                        text = "Efeitos incluídos",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )

                    ExportToggleRow(
                        title = if (hasActiveAutomation) {
                            "Velocidade por Trechos (${speedAutomation!!.segments.size} blocos)"
                        } else {
                            "Velocidade & Tom (%.2fx / %.2fx)".format(seed.speed, seed.pitch)
                        },
                        checked = includeSpeedPitch,
                        enabled = !isExporting,
                        onCheckedChange = { includeSpeedPitch = it }
                    )

                    ExportToggleRow(
                        title = "Áudio 8D Espacial",
                        checked = includeAudio8D,
                        enabled = !isExporting,
                        onCheckedChange = { includeAudio8D = it }
                    )

                    ExportToggleRow(
                        title = "Reverb PCM (${if (seed.reverbLevel == ReverbLevel.OFF) "Médio" else seed.reverbLevel.label})",
                        checked = includeReverb,
                        enabled = !isExporting,
                        onCheckedChange = { includeReverb = it }
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = includeAmbient,
                            onCheckedChange = { includeAmbient = it },
                            enabled = !isExporting && hasAmbientActive
                        )
                        Text(
                            text = if (hasAmbientActive) {
                                "Misturar camadas de som ambiente ativas"
                            } else {
                                "Camadas de som ambiente (nenhuma ativa)"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (hasAmbientActive) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }

                    Text(
                        text = "Formato de saída",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExportFormat.entries.forEach { fmt ->
                            FilterChip(
                                selected = format == fmt,
                                onClick = { if (!isExporting) format = fmt },
                                label = { Text(fmt.label) }
                            )
                        }
                    }

                    if (format == ExportFormat.M4A_AAC) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(128, 192, 256).forEach { kbps ->
                                FilterChip(
                                    selected = aacBitrateKbps == kbps,
                                    onClick = { if (!isExporting) aacBitrateKbps = kbps },
                                    label = { Text("$kbps kbps") }
                                )
                            }
                        }
                    }

                    if (isExporting) {
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = "Processando offline… ${(progress * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    errorMessage?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (completedResult != null) {
                TextButton(onClick = onDismiss) { Text("Fechar") }
            } else if (isExporting) {
                OutlinedButton(
                    onClick = {
                        exportJob?.cancel()
                        exportJob = null
                        isExporting = false
                        progress = 0f
                        Toast.makeText(context, "Exportação cancelada.", Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text("Cancelar")
                }
            } else {
                Button(
                    onClick = {
                        errorMessage = null
                        isExporting = true
                        progress = 0f
                        val resolvedReverb = if (includeReverb) {
                            if (seed.reverbLevel == ReverbLevel.OFF) ReverbLevel.MEDIUM_HALL else seed.reverbLevel
                        } else {
                            ReverbLevel.OFF
                        }
                        val config = ExportTrackConfig(
                            track = track,
                            outputName = outputName,
                            format = format,
                            aacBitrateKbps = aacBitrateKbps,
                            applySpeedPitch = includeSpeedPitch,
                            speed = seed.speed,
                            pitch = seed.pitch,
                            applyAudio8D = includeAudio8D,
                            audio8DRotationHz = seed.audio8DRotationHz,
                            applyReverb = includeReverb,
                            reverbLevel = resolvedReverb,
                            mixAmbient = includeAmbient && hasAmbientActive,
                            ambientVolumes = seed.ambientVolumes,
                            ambientMasterVolume = seed.ambientMasterVolume,
                            speedAutomationSegments = if (hasActiveAutomation) speedAutomation!!.segments else emptyList()
                        )
                        exportJob = scope.launch {
                            try {
                                val res = AudioExportEngine.exportSingleTrack(context, config) { p ->
                                    progress = p
                                }
                                isExporting = false
                                res.onSuccess { exported ->
                                    completedResult = exported
                                    onExportFinished(exported.mediaStoreUri)
                                }.onFailure { t ->
                                    if (t !is CancellationException) {
                                        errorMessage = "Falha ao exportar: ${t.localizedMessage ?: "erro desconhecido"}"
                                    }
                                }
                            } catch (_: CancellationException) {
                                isExporting = false
                            }
                        }
                    },
                    enabled = outputName.isNotBlank()
                ) {
                    Text("Exportar")
                }
            }
        },
        dismissButton = {
            if (!isExporting && completedResult == null) {
                TextButton(onClick = onDismiss) { Text("Fechar") }
            }
        }
    )
}

@Composable
private fun ExportToggleRow(
    title: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled
        )
    }
}
