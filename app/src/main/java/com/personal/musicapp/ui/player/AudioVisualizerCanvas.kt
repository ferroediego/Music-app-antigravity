package com.personal.musicapp.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personal.musicapp.data.model.Track
import com.personal.musicapp.data.prefs.VisualizerStyle
import com.personal.musicapp.ui.components.ArtworkImage
import com.personal.musicapp.ui.components.BentoPillChip
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Lightweight Compose Canvas audio visualizer with 3 minimal styles (zero per-frame Path allocation).
 */
@Composable
fun AudioVisualizerCanvas(
    style: VisualizerStyle,
    bands: FloatArray,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    if (style == VisualizerStyle.OFF || bands.isEmpty()) return

    val primaryWavePath = remember { Path() }
    val secondaryWavePath = remember { Path() }

    Canvas(modifier = modifier) {
        when (style) {
            VisualizerStyle.OFF -> Unit

            VisualizerStyle.BARS -> {
                val count = bands.size
                val gap = size.width * 0.015f
                val totalGap = gap * (count - 1)
                val barW = ((size.width - totalGap) / count).coerceAtLeast(3f)
                val barBrush = Brush.verticalGradient(
                    colors = listOf(accentColor, accentColor.copy(alpha = 0.42f))
                )
                for (i in 0 until count) {
                    val v = bands[i].coerceIn(0.04f, 1f)
                    val barH = (size.height * v).coerceAtLeast(4f)
                    val x = i * (barW + gap)
                    val y = (size.height - barH) / 2f
                    drawRoundRect(
                        brush = barBrush,
                        topLeft = Offset(x, y),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                    )
                }
            }

            VisualizerStyle.RING -> {
                val center = Offset(size.width / 2f, size.height / 2f)
                val baseRadius = (minOf(size.width, size.height) * 0.415f)
                val avgEnergy = bands.average().toFloat().coerceIn(0f, 1f)

                // Two soft concentric pulsing halo rings
                drawCircle(
                    color = accentColor.copy(alpha = 0.14f + avgEnergy * 0.22f),
                    radius = baseRadius * (1.03f + avgEnergy * 0.10f),
                    center = center,
                    style = Stroke(width = 3.5f + avgEnergy * 4f)
                )
                drawCircle(
                    color = accentColor.copy(alpha = 0.09f + avgEnergy * 0.16f),
                    radius = baseRadius * (1.09f + avgEnergy * 0.16f),
                    center = center,
                    style = Stroke(width = 2.5f)
                )

                // Crisp radial bars radiating evenly around the cover
                val maxSpike = minOf(size.width, size.height) * 0.095f
                val count = bands.size
                for (i in 0 until count) {
                    val angle = (i.toDouble() / count) * (PI * 2.0) - PI / 2.0
                    val amp = bands[i].coerceIn(0.05f, 1f)
                    val rStart = baseRadius * 1.01f
                    val rEnd = rStart + maxSpike * amp
                    val sx = center.x + (cos(angle) * rStart).toFloat()
                    val sy = center.y + (sin(angle) * rStart).toFloat()
                    val ex = center.x + (cos(angle) * rEnd).toFloat()
                    val ey = center.y + (sin(angle) * rEnd).toFloat()
                    drawLine(
                        color = accentColor.copy(alpha = 0.45f + amp * 0.5f),
                        start = Offset(sx, sy),
                        end = Offset(ex, ey),
                        strokeWidth = 5f,
                        cap = StrokeCap.Round
                    )
                }
            }

            VisualizerStyle.WAVE -> {
                primaryWavePath.reset()
                secondaryWavePath.reset()
                val midY = size.height / 2f
                val maxAmp = size.height * 0.42f
                val count = bands.size
                val stepX = size.width / (count - 1).coerceAtLeast(1)

                for (i in 0 until count) {
                    val x = i * stepX
                    val sign = if (i % 2 == 0) 1f else -1f
                    val v = bands[i].coerceIn(0.05f, 1f)
                    val y1 = midY + sign * v * maxAmp
                    val y2 = midY - sign * v * maxAmp * 0.65f
                    if (i == 0) {
                        primaryWavePath.moveTo(x, y1)
                        secondaryWavePath.moveTo(x, y2)
                    } else {
                        val prevX = (i - 1) * stepX
                        val prevSign = if ((i - 1) % 2 == 0) 1f else -1f
                        val prevV = bands[i - 1].coerceIn(0.05f, 1f)
                        val prevY1 = midY + prevSign * prevV * maxAmp
                        val prevY2 = midY - prevSign * prevV * maxAmp * 0.65f
                        val ctrlX = (prevX + x) / 2f
                        primaryWavePath.cubicTo(ctrlX, prevY1, ctrlX, y1, x, y1)
                        secondaryWavePath.cubicTo(ctrlX, prevY2, ctrlX, y2, x, y2)
                    }
                }

                drawPath(
                    path = secondaryWavePath,
                    color = accentColor.copy(alpha = 0.36f),
                    style = Stroke(width = 4f, cap = StrokeCap.Round)
                )
                drawPath(
                    path = primaryWavePath,
                    color = accentColor,
                    style = Stroke(width = 5f, cap = StrokeCap.Round)
                )
            }
        }
    }
}

/**
 * Full-screen 100% opaque visualizer overlay launched from the Player.
 */
@Composable
fun FullScreenVisualizerOverlay(
    track: Track,
    isPlaying: Boolean,
    style: VisualizerStyle,
    bands: FloatArray,
    tintColor: Color,
    onSelectStyle: (VisualizerStyle) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onClose: () -> Unit
) {
    var chromeVisible by remember { mutableStateOf(true) }
    val baseBg = MaterialTheme.colorScheme.background
    val onBg = MaterialTheme.colorScheme.onBackground
    val bgBrush = Brush.verticalGradient(
        colors = listOf(
            lerp(baseBg, tintColor, 0.30f),
            lerp(baseBg, tintColor, 0.12f),
            baseBg
        )
    )

    Surface(
        color = baseBg,
        contentColor = onBg,
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { chromeVisible = !chromeVisible }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(bgBrush)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            // Large center visualizer
            val activeStyle = if (style == VisualizerStyle.OFF) VisualizerStyle.BARS else style
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                if (activeStyle == VisualizerStyle.RING) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.92f)
                            .aspectRatio(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        AudioVisualizerCanvas(
                            style = VisualizerStyle.RING,
                            bands = bands,
                            accentColor = tintColor,
                            modifier = Modifier.fillMaxSize()
                        )
                        ArtworkImage(
                            uri = track.albumArtUri,
                            trackUri = track.uri,
                            thumbnailSizePx = 512,
                            contentDescription = track.album,
                            cornerRadius = 24.dp,
                            modifier = Modifier
                                .fillMaxWidth(0.58f)
                                .aspectRatio(1f)
                        )
                    }
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        ArtworkImage(
                            uri = track.albumArtUri,
                            trackUri = track.uri,
                            thumbnailSizePx = 512,
                            contentDescription = track.album,
                            cornerRadius = 22.dp,
                            modifier = Modifier.size(164.dp)
                        )
                        Spacer(Modifier.height(34.dp))
                        AudioVisualizerCanvas(
                            style = activeStyle,
                            bands = bands,
                            accentColor = tintColor,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                        )
                    }
                }
            }

            // Collapsible Chrome (Header, Track info, Style selector, Transport)
            AnimatedVisibility(
                visible = chromeVisible,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.TopCenter)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = track.artist,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f)
                    ) {
                        IconButton(onClick = onClose, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Fechar visualizador")
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = chromeVisible,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            VisualizerStyle.BARS,
                            VisualizerStyle.RING,
                            VisualizerStyle.WAVE
                        ).forEach { candidate ->
                            BentoPillChip(
                                label = candidate.label,
                                selected = activeStyle == candidate,
                                onClick = { onSelectStyle(candidate) }
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(22.dp)
                    ) {
                        IconButton(onClick = onSkipPrevious, modifier = Modifier.size(46.dp)) {
                            Icon(
                                Icons.Rounded.SkipPrevious,
                                contentDescription = "Anterior",
                                modifier = Modifier.size(32.dp)
                            )
                        }
                        FilledIconButton(
                            onClick = onTogglePlayPause,
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = tintColor,
                                contentColor = Color.White
                            ),
                            modifier = Modifier.size(62.dp)
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Pausar" else "Tocar",
                                modifier = Modifier.size(34.dp)
                            )
                        }
                        IconButton(onClick = onSkipNext, modifier = Modifier.size(46.dp)) {
                            Icon(
                                Icons.Rounded.SkipNext,
                                contentDescription = "Próxima",
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }

                    Text(
                        text = "Toque na tela para ocultar ou exibir controles",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}
