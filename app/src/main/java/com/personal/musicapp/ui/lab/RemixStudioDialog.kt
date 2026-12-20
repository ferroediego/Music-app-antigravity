package com.personal.musicapp.ui.lab

import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.personal.musicapp.audio.export.AudioExportEngine
import com.personal.musicapp.audio.export.ExportFormat
import com.personal.musicapp.audio.export.ExportResult
import com.personal.musicapp.audio.export.RemixClipSpec
import com.personal.musicapp.audio.export.RemixExportConfig
import com.personal.musicapp.data.model.Track
import com.personal.musicapp.ui.components.ArtworkImage
import com.personal.musicapp.ui.components.ThinSlider
import com.personal.musicapp.ui.components.formatDuration
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RemixStudioDialog(
    allTracks: List<Track>,
    onPauseMainPlayer: () -> Unit,
    onExportFinished: (Uri) -> Unit,
    onPlayExportedUri: (Uri, String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var nextClipId by remember { mutableLongStateOf(1L) }
    val clips = remember { mutableStateListOf<RemixClipSpec>() }
    var showTrackPicker by remember { mutableStateOf(false) }

    var outputName by remember { mutableStateOf("Pulse Remix") }
    var format by remember { mutableStateOf(ExportFormat.M4A_AAC) }
    var aacBitrateKbps by remember { mutableIntStateOf(192) }

    var isPreviewing by remember { mutableStateOf(false) }
    var previewJob by remember { mutableStateOf<Job?>(null) }
    var previewPlayer by remember { mutableStateOf<ExoPlayer?>(null) }

    var isExporting by remember { mutableStateOf(false) }
    var exportProgress by remember { mutableFloatStateOf(0f) }
    var exportJob by remember { mutableStateOf<Job?>(null) }
    var exportResult by remember { mutableStateOf<ExportResult?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun stopPreview() {
        previewJob?.cancel()
        previewJob = null
        runCatching {
            previewPlayer?.stop()
            previewPlayer?.release()
        }
        previewPlayer = null
        isPreviewing = false
    }

    DisposableEffect(Unit) {
        onDispose {
            stopPreview()
            exportJob?.cancel()
        }
    }

    Dialog(
        onDismissRequest = {
            if (!isExporting) {
                stopPreview()
                onDismiss()
            }
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                // Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            if (!isExporting) {
                                stopPreview()
                                onDismiss()
                            }
                        }
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Fechar")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Estúdio de Remix", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "Junte 2+ músicas em 44.1 kHz estéreo 100% offline",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FilledTonalButton(
                        onClick = { showTrackPicker = true },
                        enabled = !isExporting,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Música")
                    }
                }

                // Output config bar
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = outputName,
                            onValueChange = { outputName = it },
                            label = { Text("Nome do Remix") },
                            singleLine = true,
                            enabled = !isExporting,
                            modifier = Modifier.fillMaxWidth()
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ExportFormat.entries.forEach { fmt ->
                                FilterChip(
                                    selected = format == fmt,
                                    onClick = { if (!isExporting) format = fmt },
                                    label = { Text(fmt.label, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                            if (format == ExportFormat.M4A_AAC) {
                                listOf(128, 192, 256).forEach { kbps ->
                                    FilterChip(
                                        selected = aacBitrateKbps == kbps,
                                        onClick = { if (!isExporting) aacBitrateKbps = kbps },
                                        label = { Text("${kbps}k", style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Clips list
                if (clips.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "Adicione 2 ou mais músicas da sua biblioteca para montar um Remix com recorte, velocidade/tom e crossfade de junção.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(14.dp))
                        FilledTonalButton(onClick = { showTrackPicker = true }) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Escolher primeira música")
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        itemsIndexed(clips, key = { _, c -> c.id }) { index, clip ->
                            val maxDur = clip.track.durationMs.coerceAtLeast(2_000L)
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        ArtworkImage(
                                            uri = clip.track.albumArtUri,
                                            trackUri = clip.track.uri,
                                            contentDescription = clip.track.title,
                                            cornerRadius = 8.dp,
                                            modifier = Modifier.size(42.dp)
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${index + 1}. ${clip.track.title}",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${formatDuration(clip.startMs)} → ${formatDuration(clip.endMs)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                if (index > 0) {
                                                    val moved = clips.removeAt(index)
                                                    clips.add(index - 1, moved)
                                                }
                                            },
                                            enabled = !isExporting && index > 0,
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Subir")
                                        }
                                        IconButton(
                                            onClick = {
                                                if (index < clips.lastIndex) {
                                                    val moved = clips.removeAt(index)
                                                    clips.add(index + 1, moved)
                                                }
                                            },
                                            enabled = !isExporting && index < clips.lastIndex,
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Descer")
                                        }
                                        IconButton(
                                            onClick = { clips.removeAt(index) },
                                            enabled = !isExporting,
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remover")
                                        }
                                    }

                                    Spacer(Modifier.height(6.dp))

                                    // Trim Start / End with -0.5s / +0.5s fine controls
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Início: ${formatDuration(clip.startMs)}",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            TextButton(
                                                onClick = {
                                                    val next = (clip.startMs - 500L).coerceAtLeast(0L)
                                                    clips[index] = clip.copy(startMs = next)
                                                },
                                                enabled = !isExporting && clip.startMs > 0L,
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                            ) {
                                                Text("-0.5s", style = MaterialTheme.typography.labelSmall)
                                            }
                                            TextButton(
                                                onClick = {
                                                    val next = (clip.startMs + 500L).coerceAtMost(clip.endMs - 1_000L)
                                                    clips[index] = clip.copy(startMs = next)
                                                },
                                                enabled = !isExporting && clip.startMs < clip.endMs - 1_000L,
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                            ) {
                                                Text("+0.5s", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                    ThinSlider(
                                        value = clip.startMs.toFloat(),
                                        valueRange = 0f..(maxDur - 1_000L).toFloat(),
                                        enabled = !isExporting,
                                        onValueChange = { v ->
                                            val newStart = v.toLong().coerceAtMost(clip.endMs - 1_000L).coerceAtLeast(0L)
                                            clips[index] = clip.copy(startMs = newStart)
                                        }
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Fim: ${formatDuration(clip.endMs)}",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            TextButton(
                                                onClick = {
                                                    val next = (clip.endMs - 500L).coerceAtLeast(clip.startMs + 1_000L)
                                                    clips[index] = clip.copy(endMs = next)
                                                },
                                                enabled = !isExporting && clip.endMs > clip.startMs + 1_000L,
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                            ) {
                                                Text("-0.5s", style = MaterialTheme.typography.labelSmall)
                                            }
                                            TextButton(
                                                onClick = {
                                                    val next = (clip.endMs + 500L).coerceAtMost(maxDur)
                                                    clips[index] = clip.copy(endMs = next)
                                                },
                                                enabled = !isExporting && clip.endMs < maxDur,
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                            ) {
                                                Text("+0.5s", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                    ThinSlider(
                                        value = clip.endMs.toFloat(),
                                        valueRange = 1_000f..maxDur.toFloat(),
                                        enabled = !isExporting,
                                        onValueChange = { v ->
                                            val newEnd = v.toLong().coerceAtLeast(clip.startMs + 1_000L).coerceAtMost(maxDur)
                                            clips[index] = clip.copy(endMs = newEnd)
                                        }
                                    )

                                    // Per-clip Link Speed + Pitch toggle
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Vincular Velocidade + Tom",
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                        androidx.compose.material3.Switch(
                                            checked = clip.linkSpeedPitch,
                                            enabled = !isExporting,
                                            onCheckedChange = { linked ->
                                                clips[index] = if (linked) {
                                                    clip.copy(linkSpeedPitch = true, pitch = clip.speed)
                                                } else {
                                                    clip.copy(linkSpeedPitch = false)
                                                }
                                            }
                                        )
                                    }

                                    // Individual Speed/Pitch & Volume
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Velocidade: %.2fx".format(clip.speed), style = MaterialTheme.typography.labelSmall)
                                        Text("Tom: %.2fx".format(clip.pitch), style = MaterialTheme.typography.labelSmall)
                                    }
                                    ThinSlider(
                                        value = clip.speed,
                                        valueRange = 0.50f..2.00f,
                                        enabled = !isExporting,
                                        onValueChange = { v ->
                                            clips[index] = if (clip.linkSpeedPitch) {
                                                clip.copy(speed = v, pitch = v)
                                            } else {
                                                clip.copy(speed = v)
                                            }
                                        }
                                    )
                                    ThinSlider(
                                        value = clip.pitch,
                                        valueRange = 0.50f..2.00f,
                                        enabled = !isExporting,
                                        onValueChange = { v ->
                                            clips[index] = if (clip.linkSpeedPitch) {
                                                clip.copy(speed = v, pitch = v)
                                            } else {
                                                clip.copy(pitch = v)
                                            }
                                        }
                                    )

                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Volume do clipe", style = MaterialTheme.typography.labelSmall)
                                        Text("${(clip.volume * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                    ThinSlider(
                                        value = clip.volume,
                                        valueRange = 0.20f..1.40f,
                                        enabled = !isExporting,
                                        onValueChange = { clips[index] = clip.copy(volume = it) }
                                    )

                                    // Crossfade to next clip (0..8s)
                                    if (index < clips.lastIndex) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("Crossfade para o próximo clipe", style = MaterialTheme.typography.labelSmall)
                                            Text(
                                                if (clip.crossfadeOutSeconds == 0) "Corte seco" else "${clip.crossfadeOutSeconds}s",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        ThinSlider(
                                            value = clip.crossfadeOutSeconds.toFloat(),
                                            valueRange = 0f..8f,
                                            steps = 7,
                                            enabled = !isExporting,
                                            onValueChange = { clips[index] = clip.copy(crossfadeOutSeconds = it.roundToInt()) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Export progress / result banner
                if (isExporting) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                        LinearProgressIndicator(progress = { exportProgress }, modifier = Modifier.fillMaxWidth())
                        Text(
                            text = "Renderizando Remix em streaming… ${(exportProgress * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                errorMessage?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                }

                exportResult?.let { res ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Remix salvo!", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                Text(
                                    "Music/PulseMusic Exports/${res.displayName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Button(
                                onClick = {
                                    stopPreview()
                                    onPlayExportedUri(res.mediaStoreUri, res.displayName.substringBeforeLast('.'))
                                    onDismiss()
                                }
                            ) {
                                Text("Tocar")
                            }
                        }
                    }
                }

                // Bottom Controls: Ouvir prévia + Exportar Remix
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilledTonalButton(
                        onClick = {
                            if (isPreviewing) {
                                stopPreview()
                            } else if (clips.isNotEmpty()) {
                                onPauseMainPlayer()
                                isPreviewing = true
                                val snapshotClips = clips.toList()
                                previewJob = scope.launch {
                                    val exo = ExoPlayer.Builder(context).build()
                                    previewPlayer = exo
                                    try {
                                        for (clip in snapshotClips) {
                                            if (!isActive) break
                                            val item = MediaItem.Builder()
                                                .setUri(clip.track.uri)
                                                .setClippingConfiguration(
                                                    MediaItem.ClippingConfiguration.Builder()
                                                        .setStartPositionMs(clip.startMs)
                                                        .setEndPositionMs(clip.endMs)
                                                        .build()
                                                )
                                                .build()
                                            exo.setMediaItem(item)
                                            exo.playbackParameters = PlaybackParameters(clip.speed, clip.pitch)
                                            exo.volume = clip.volume.coerceIn(0f, 1f)
                                            exo.prepare()
                                            exo.play()
                                            while (isActive && exo.playbackState != Player.STATE_ENDED) {
                                                delay(120L)
                                            }
                                        }
                                    } finally {
                                        stopPreview()
                                    }
                                }
                            }
                        },
                        enabled = !isExporting && clips.isNotEmpty(),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = if (isPreviewing) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (isPreviewing) "Parar prévia" else "Ouvir prévia")
                    }

                    if (isExporting) {
                        OutlinedButton(
                            onClick = {
                                exportJob?.cancel()
                                exportJob = null
                                isExporting = false
                                exportProgress = 0f
                                Toast.makeText(context, "Exportação do remix cancelada.", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Cancelar")
                        }
                    } else {
                        Button(
                            onClick = {
                                stopPreview()
                                errorMessage = null
                                exportResult = null
                                isExporting = true
                                exportProgress = 0f
                                val cfg = RemixExportConfig(
                                    clips = clips.toList(),
                                    outputName = outputName,
                                    format = format,
                                    aacBitrateKbps = aacBitrateKbps
                                )
                                exportJob = scope.launch {
                                    try {
                                        val res = AudioExportEngine.exportRemix(context, cfg) { p ->
                                            exportProgress = p
                                        }
                                        isExporting = false
                                        res.onSuccess { exported ->
                                            exportResult = exported
                                            onExportFinished(exported.mediaStoreUri)
                                        }.onFailure { t ->
                                            if (t !is CancellationException) {
                                                errorMessage = "Falha no remix: ${t.localizedMessage ?: "erro desconhecido"}"
                                            }
                                        }
                                    } catch (_: CancellationException) {
                                        isExporting = false
                                    }
                                }
                            },
                            enabled = clips.size >= 2 && outputName.isNotBlank(),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Exportar Remix")
                        }
                    }
                }
            }
        }
    }

    if (showTrackPicker) {
        RemixTrackPickerDialog(
            tracks = allTracks,
            onPick = { track ->
                val dur = track.durationMs.coerceAtLeast(2_000L)
                clips.add(
                    RemixClipSpec(
                        id = nextClipId++,
                        track = track,
                        startMs = 0L,
                        endMs = dur,
                        speed = 1.0f,
                        pitch = 1.0f,
                        volume = 1.0f,
                        crossfadeOutSeconds = 2
                    )
                )
                showTrackPicker = false
            },
            onDismiss = { showTrackPicker = false }
        )
    }
}

@Composable
private fun RemixTrackPickerDialog(
    tracks: List<Track>,
    onPick: (Track) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(tracks, query) {
        val q = query.trim()
        if (q.isEmpty()) tracks
        else tracks.filter {
            it.title.contains(q, ignoreCase = true) || it.artist.contains(q, ignoreCase = true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Escolher música para o Remix") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Buscar faixa…") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(filtered, key = { it.id }) { track ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPick(track) }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ArtworkImage(
                                uri = track.albumArtUri,
                                trackUri = track.uri,
                                contentDescription = track.title,
                                cornerRadius = 6.dp,
                                modifier = Modifier.size(38.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "${track.artist} · ${formatDuration(track.durationMs)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Fechar") }
        }
    )
}
