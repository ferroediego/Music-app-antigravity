package com.personal.musicapp.ui.lab

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.personal.musicapp.data.model.SpeedSegment
import com.personal.musicapp.data.model.Track
import com.personal.musicapp.data.model.TrackSpeedAutomation
import com.personal.musicapp.ui.components.ThinSlider
import com.personal.musicapp.ui.components.formatDuration

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpeedAutomationDialog(
    track: Track,
    existing: TrackSpeedAutomation?,
    onSave: (TrackSpeedAutomation) -> Unit,
    onExportWithAutomation: (TrackSpeedAutomation) -> Unit,
    onDismiss: () -> Unit
) {
    val totalMs = track.durationMs.coerceAtLeast(10_000L)
    var enabled by remember(existing) { mutableStateOf(existing?.enabled ?: true) }
    val segments = remember(existing, totalMs) {
        mutableStateListOf<SpeedSegment>().apply {
            if (existing != null && existing.segments.isNotEmpty()) {
                addAll(existing.segments)
            } else {
                // Sensible starter template: Slowed intro -> Normal middle -> Speed Up drop
                val t1 = totalMs / 3L
                val t2 = (totalMs * 2L) / 3L
                add(SpeedSegment(0L, t1, speed = 0.85f, pitch = 0.85f, transitionMs = 0L))
                add(SpeedSegment(t1, t2, speed = 1.00f, pitch = 1.00f, transitionMs = 1_000L))
                add(SpeedSegment(t2, totalMs, speed = 1.20f, pitch = 1.15f, transitionMs = 1_000L))
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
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
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Fechar")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Velocidade por Trechos", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "${track.title} (${formatDuration(totalMs)})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }

                // Visual Timeline Preview Bar
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Linha do tempo visual",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(8.dp))
                        SpeedTimelineBar(
                            segments = segments,
                            totalMs = totalMs,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(30.dp)
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("0:00", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = "Azul: Slowed · Cinza: Normal · Laranja/Rosa: Speed Up",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(formatDuration(totalMs), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Quick add segment bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Trechos (${segments.size})", style = MaterialTheme.typography.titleMedium)
                    FilledTonalButton(
                        onClick = {
                            val lastEnd = segments.maxOfOrNull { it.endMs } ?: 0L
                            val start = if (lastEnd < totalMs - 2_000L) lastEnd else (totalMs / 2L)
                            val end = (start + (totalMs / 4L)).coerceAtMost(totalMs)
                            segments.add(
                                SpeedSegment(
                                    startMs = start.coerceAtMost(totalMs - 1_000L),
                                    endMs = end.coerceAtLeast(start + 1_000L).coerceAtMost(totalMs),
                                    speed = 1.0f,
                                    pitch = 1.0f,
                                    transitionMs = 500L
                                )
                            )
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Adicionar trecho")
                    }
                }

                Spacer(Modifier.height(6.dp))

                // Editable Segment List
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    itemsIndexed(segments) { index, seg ->
                        val color = speedColor(seg.speed)
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(RoundedCornerShape(5.dp))
                                                .background(color)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "Trecho ${index + 1} · ${formatDuration(seg.startMs)} → ${formatDuration(seg.endMs)}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    IconButton(
                                        onClick = { if (segments.size > 1) segments.removeAt(index) },
                                        enabled = segments.size > 1,
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remover trecho")
                                    }
                                }

                                Spacer(Modifier.height(6.dp))

                                // Quick preset pills for this segment
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(
                                        Triple("Normal", 1.00f, 1.00f),
                                        Triple("Slowed", 0.85f, 0.85f),
                                        Triple("Speed Up", 1.20f, 1.15f),
                                        Triple("Nightcore", 1.25f, 1.25f)
                                    ).forEach { (label, s, p) ->
                                        FilterChip(
                                            selected = seg.speed == s && seg.pitch == p,
                                            onClick = { segments[index] = seg.copy(speed = s, pitch = p) },
                                            label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }

                                // Start & End sliders
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Início: ${formatDuration(seg.startMs)}", style = MaterialTheme.typography.labelSmall)
                                    Text("Fim: ${formatDuration(seg.endMs)}", style = MaterialTheme.typography.labelSmall)
                                }
                                ThinSlider(
                                    value = seg.startMs.toFloat(),
                                    valueRange = 0f..(totalMs - 1_000L).toFloat(),
                                    onValueChange = { v ->
                                        val newStart = v.toLong().coerceAtMost(seg.endMs - 1_000L).coerceAtLeast(0L)
                                        segments[index] = seg.copy(startMs = newStart)
                                    }
                                )
                                ThinSlider(
                                    value = seg.endMs.toFloat(),
                                    valueRange = 1_000f..totalMs.toFloat(),
                                    onValueChange = { v ->
                                        val newEnd = v.toLong().coerceAtLeast(seg.startMs + 1_000L).coerceAtMost(totalMs)
                                        segments[index] = seg.copy(endMs = newEnd)
                                    }
                                )

                                // Speed & Pitch sliders
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Velocidade: %.2fx".format(seg.speed), style = MaterialTheme.typography.labelSmall)
                                    Text("Tom: %.2fx".format(seg.pitch), style = MaterialTheme.typography.labelSmall)
                                }
                                ThinSlider(
                                    value = seg.speed,
                                    valueRange = 0.50f..2.00f,
                                    onValueChange = { segments[index] = seg.copy(speed = it) }
                                )
                                ThinSlider(
                                    value = seg.pitch,
                                    valueRange = 0.50f..2.00f,
                                    onValueChange = { segments[index] = seg.copy(pitch = it) }
                                )

                                // Transition duration chips
                                Text("Transição de entrada", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(
                                        0L to "Instantânea",
                                        500L to "Suave 0.5s",
                                        1_000L to "Suave 1s",
                                        2_000L to "Suave 2s"
                                    ).forEach { (ms, label) ->
                                        FilterChip(
                                            selected = seg.transitionMs == ms,
                                            onClick = { segments[index] = seg.copy(transitionMs = ms) },
                                            label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Bottom Save + Export buttons
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilledTonalButton(
                        onClick = {
                            val automation = TrackSpeedAutomation(
                                trackId = track.id,
                                enabled = enabled,
                                segments = segments.sortedBy { it.startMs }
                            )
                            onSave(automation)
                            onExportWithAutomation(automation)
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Exportar")
                    }

                    Button(
                        onClick = {
                            onSave(
                                TrackSpeedAutomation(
                                    trackId = track.id,
                                    enabled = enabled,
                                    segments = segments.sortedBy { it.startMs }
                                )
                            )
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Salvar Timeline")
                    }
                }
            }
        }
    }
}

@Composable
private fun SpeedTimelineBar(
    segments: List<SpeedSegment>,
    totalMs: Long,
    modifier: Modifier = Modifier
) {
    val railColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val safeTotal = totalMs.coerceAtLeast(1L).toFloat()

    Canvas(modifier = modifier.clip(RoundedCornerShape(8.dp))) {
        drawRoundRect(
            color = railColor,
            topLeft = Offset.Zero,
            size = size,
            cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
        )
        segments.forEach { seg ->
            val left = ((seg.startMs / safeTotal).coerceIn(0f, 1f)) * size.width
            val right = ((seg.endMs / safeTotal).coerceIn(0f, 1f)) * size.width
            val w = (right - left).coerceAtLeast(4f)
            drawRoundRect(
                color = speedColor(seg.speed),
                topLeft = Offset(left, 2f),
                size = Size(w - 2f, size.height - 4f),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
            )
        }
    }
}

private fun speedColor(speed: Float): Color = when {
    speed < 0.94f -> Color(0xFF3B82F6)
    speed > 1.22f -> Color(0xFFEC4899)
    speed > 1.06f -> Color(0xFFF59E0B)
    else -> Color(0xFF64748B)
}
