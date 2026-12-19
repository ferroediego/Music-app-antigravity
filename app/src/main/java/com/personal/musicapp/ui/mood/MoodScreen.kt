package com.personal.musicapp.ui.mood

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personal.musicapp.data.local.MoodCheckInEntity
import com.personal.musicapp.data.model.EmotionalMapCalculator
import com.personal.musicapp.data.model.MoodCategory
import com.personal.musicapp.data.model.Track
import com.personal.musicapp.data.model.TrackEmotionalPoint
import com.personal.musicapp.ui.components.ArtworkImage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MoodScreen(
    allTracks: List<Track>,
    trackMoods: Map<Long, Set<MoodCategory>>,
    recentCheckIns: List<MoodCheckInEntity>,
    onOpenDailyCheckIn: () -> Unit,
    onPlayMoodQueue: (MoodCategory) -> Unit,
    onPlayTracks: (List<Track>, Int) -> Unit,
    onOpenMoodTagger: (Track) -> Unit,
    modifier: Modifier = Modifier
) {
    var cursorValence by rememberSaveable { mutableFloatStateOf(0.25f) }
    var cursorArousal by rememberSaveable { mutableFloatStateOf(0.15f) }
    var selectedMoodFilter by rememberSaveable { mutableStateOf<MoodCategory?>(null) }

    val trackPoints = remember(allTracks, trackMoods) {
        EmotionalMapCalculator.buildTrackPoints(allTracks, trackMoods)
    }

    val nearestTracks = remember(trackPoints, cursorValence, cursorArousal, selectedMoodFilter) {
        if (selectedMoodFilter != null) {
            val mood = selectedMoodFilter!!
            trackPoints
                .filter { mood in it.moods }
                .map { EmotionalMapCalculator.findNearestTracks(listOf(it), mood.valence, mood.arousal, 1).first() }
        } else {
            EmotionalMapCalculator.findNearestTracks(
                points = trackPoints,
                targetValence = cursorValence,
                targetArousal = cursorArousal,
                limit = 20
            )
        }
    }

    val nearestCategory = remember(cursorValence, cursorArousal) {
        EmotionalMapCalculator.nearestMoodCategory(cursorValence, cursorArousal)
    }
    val dateFormatter = remember { SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier.fillMaxSize()
    ) {
        // Header + Manual Check-in button
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Humor & Mapa 2D", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        text = "${trackPoints.size} músicas etiquetadas offline",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilledTonalButton(onClick = onOpenDailyCheckIn) {
                    Icon(Icons.Rounded.Mood, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Check-in")
                }
            }
        }

        // Latest Check-in summary banner
        recentCheckIns.firstOrNull()?.let { latest ->
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Último check-in · ${dateFormatter.format(Date(latest.timestamp))}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                            Text(
                                text = latest.label,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        MoodCategory.entries.firstOrNull { it.label == latest.label }?.let { mood ->
                            FilledTonalButton(onClick = { onPlayMoodQueue(mood) }) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Tocar")
                            }
                        }
                    }
                }
            }
        }

        // Quick Mood Chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedMoodFilter == null,
                        onClick = { selectedMoodFilter = null },
                        label = { Text("Mapa 2D") }
                    )
                }
                items(MoodCategory.entries) { mood ->
                    val count = trackPoints.count { mood in it.moods }
                    FilterChip(
                        selected = selectedMoodFilter == mood,
                        onClick = {
                            selectedMoodFilter = if (selectedMoodFilter == mood) null else mood
                            cursorValence = mood.valence
                            cursorArousal = mood.arousal
                        },
                        label = { Text("${mood.label} ($count)") },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(mood.color)
                            )
                        }
                    )
                }
            }
        }

        // Interactive 2D Emotional Map Canvas
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Mapa Emocional 2D",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Região atual: ${nearestCategory.label} (${nearestCategory.subtitle})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (nearestTracks.isNotEmpty()) {
                            FilledTonalButton(
                                onClick = {
                                    onPlayTracks(nearestTracks.map { it.point.track }, 0)
                                },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Tocar")
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // Top axis label: Intenso / Hype
                    Text(
                        text = "▲ Intenso / Hype",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    )

                    Spacer(Modifier.height(4.dp))

                    EmotionalMapCanvas(
                        points = trackPoints,
                        cursorValence = cursorValence,
                        cursorArousal = cursorArousal,
                        onMoveCursor = { v, a ->
                            selectedMoodFilter = null
                            cursorValence = v
                            cursorArousal = a
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(250.dp)
                    )

                    Spacer(Modifier.height(4.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "◀ Triste / Melancólico",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "▼ Calmo",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Feliz / Eufórico ▶",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Nearest tracks list
        item {
            Text(
                text = if (selectedMoodFilter != null) {
                    "Músicas em ${selectedMoodFilter!!.label} (${nearestTracks.size})"
                } else {
                    "Faixas mais próximas desta região (${nearestTracks.size})"
                },
                style = MaterialTheme.typography.titleMedium
            )
        }

        if (nearestTracks.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Nenhuma música etiquetada ainda. Use o ícone de etiqueta no Player ou o menu ⋮ na Biblioteca para classificar suas faixas por humor!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            val queueTracks = nearestTracks.map { it.point.track }
            itemsIndexed(nearestTracks, key = { _, item -> item.point.track.id }) { index, ranked ->
                val track = ranked.point.track
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPlayTracks(queueTracks, index) }
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ArtworkImage(
                            uri = track.albumArtUri,
                            trackUri = track.uri,
                            contentDescription = track.album,
                            cornerRadius = 8.dp,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${track.artist} · ${ranked.point.moods.joinToString(", ") { it.label }}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = { onOpenMoodTagger(track) }) {
                            Icon(
                                imageVector = Icons.Rounded.LocalOffer,
                                contentDescription = "Editar humores",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmotionalMapCanvas(
    points: List<TrackEmotionalPoint>,
    cursorValence: Float,
    cursorArousal: Float,
    onMoveCursor: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    val cursorColor = MaterialTheme.colorScheme.primary
    val surfaceBg = MaterialTheme.colorScheme.surfaceContainerHigh

    fun offsetToCoords(offset: Offset, width: Float, height: Float): Pair<Float, Float> {
        val v = ((offset.x / width.coerceAtLeast(1f)) * 2f - 1f).coerceIn(-1f, 1f)
        val a = (1f - (offset.y / height.coerceAtLeast(1f)) * 2f).coerceIn(-1f, 1f)
        return v to a
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(surfaceBg)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val (v, a) = offsetToCoords(offset, size.width.toFloat(), size.height.toFloat())
                    onMoveCursor(v, a)
                }
            }
            .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                    change.consume()
                    val (v, a) = offsetToCoords(change.position, size.width.toFloat(), size.height.toFloat())
                    onMoveCursor(v, a)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val cy = h / 2f

            // Subtle quadrant atmospheric glows
            MoodCategory.entries.forEach { mood ->
                val mx = ((mood.valence + 1f) / 2f) * w
                val my = ((1f - mood.arousal) / 2f) * h
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(mood.color.copy(alpha = 0.22f), Color.Transparent),
                        center = Offset(mx, my),
                        radius = w * 0.28f
                    ),
                    radius = w * 0.28f,
                    center = Offset(mx, my)
                )
            }

            // Axes
            drawLine(gridColor, Offset(0f, cy), Offset(w, cy), strokeWidth = 2f)
            drawLine(gridColor, Offset(cx, 0f), Offset(cx, h), strokeWidth = 2f)
            drawCircle(gridColor, radius = minOf(w, h) * 0.35f, center = Offset(cx, cy), style = Stroke(width = 1.5f))

            // Mood anchor points
            MoodCategory.entries.forEach { mood ->
                val mx = ((mood.valence + 1f) / 2f) * w
                val my = ((1f - mood.arousal) / 2f) * h
                drawCircle(
                    color = mood.color.copy(alpha = 0.85f),
                    radius = 7.dp.toPx(),
                    center = Offset(mx, my),
                    style = Stroke(width = 2.dp.toPx())
                )
            }

            // Tagged track dots
            points.forEach { pt ->
                val px = ((pt.valence + 1f) / 2f) * w
                val py = ((1f - pt.arousal) / 2f) * h
                val dotColor = pt.moods.firstOrNull()?.color ?: cursorColor
                drawCircle(
                    color = dotColor,
                    radius = 4.5.dp.toPx(),
                    center = Offset(px, py)
                )
            }

            // Draggable interactive cursor
            val curX = ((cursorValence + 1f) / 2f) * w
            val curY = ((1f - cursorArousal) / 2f) * h
            drawCircle(
                color = cursorColor.copy(alpha = 0.25f),
                radius = 22.dp.toPx(),
                center = Offset(curX, curY)
            )
            drawCircle(
                color = cursorColor,
                radius = 10.dp.toPx(),
                center = Offset(curX, curY)
            )
            drawCircle(
                color = Color.White,
                radius = 4.dp.toPx(),
                center = Offset(curX, curY)
            )
        }
    }
}
