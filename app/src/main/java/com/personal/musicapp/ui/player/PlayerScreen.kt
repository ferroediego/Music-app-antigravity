package com.personal.musicapp.ui.player

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import com.personal.musicapp.audio.LoopABState
import com.personal.musicapp.audio.PlaybackUiState
import com.personal.musicapp.audio.SleepTimerState
import com.personal.musicapp.data.model.LrcLine
import com.personal.musicapp.data.model.Track
import com.personal.musicapp.data.scanner.LrcParser
import com.personal.musicapp.ui.components.ArtworkImage
import com.personal.musicapp.ui.components.formatDuration

private enum class PlayerCenterMode {
    ARTWORK,
    LYRICS,
    QUEUE
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    playbackState: PlaybackUiState,
    paletteTintColor: Color?,
    isFavorite: Boolean,
    hasLyricsFolderPermission: Boolean,
    onCollapse: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onSetLoopA: () -> Unit,
    onSetLoopB: () -> Unit,
    onClearLoopAB: () -> Unit,
    onStartSleepTimer: (Int) -> Unit,
    onStartSleepTimerEndOfTrack: () -> Unit,
    onCancelSleepTimer: () -> Unit,
    onPlayQueueIndex: (Int) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    onRemoveFromQueue: (Int) -> Unit,
    onPickLyricsFolder: () -> Unit,
    modifier: Modifier = Modifier
) {
    val track = playbackState.currentTrack ?: return
    var centerMode by rememberSaveable { mutableStateOf(PlayerCenterMode.ARTWORK) }
    var showSleepTimerSheet by remember { mutableStateOf(false) }

    var isSeeking by remember { mutableStateOf(false) }
    var sliderPosition by remember { mutableFloatStateOf(0f) }

    val durationMs = playbackState.durationMs.coerceAtLeast(1L)
    val effectivePosMs = if (isSeeking) {
        (sliderPosition * durationMs).toLong()
    } else {
        playbackState.positionMs
    }

    val targetTint = paletteTintColor ?: MaterialTheme.colorScheme.primary
    val animatedTint by animateColorAsState(
        targetValue = targetTint,
        animationSpec = tween(durationMillis = 450),
        label = "playerBackgroundTint"
    )

    val backgroundBrush = Brush.verticalGradient(
        colors = listOf(
            animatedTint.copy(alpha = 0.34f),
            animatedTint.copy(alpha = 0.12f),
            MaterialTheme.colorScheme.background,
            MaterialTheme.colorScheme.background
        )
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(backgroundBrush)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp)
    ) {
        // Top bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onCollapse) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Minimizar player",
                    modifier = Modifier.size(30.dp)
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = "TOCANDO AGORA",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${track.formatLabel} · ${track.folderName}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                // Sleep Timer button (with active countdown badge)
                SleepTimerTopButton(
                    sleepTimer = playbackState.sleepTimer,
                    onClick = { showSleepTimerSheet = true }
                )

                IconButton(
                    onClick = {
                        centerMode = if (centerMode == PlayerCenterMode.LYRICS) {
                            PlayerCenterMode.ARTWORK
                        } else {
                            PlayerCenterMode.LYRICS
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lyrics,
                        contentDescription = "Letras (.lrc)",
                        tint = if (centerMode == PlayerCenterMode.LYRICS) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }

                IconButton(
                    onClick = {
                        centerMode = if (centerMode == PlayerCenterMode.QUEUE) {
                            PlayerCenterMode.ARTWORK
                        } else {
                            PlayerCenterMode.QUEUE
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                        contentDescription = "Fila de reprodução",
                        tint = if (centerMode == PlayerCenterMode.QUEUE) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }
        }

        // Center content: Artwork / Synced Lyrics / Reorderable Queue
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Crossfade(targetState = centerMode, label = "playerCenter") { mode ->
                when (mode) {
                    PlayerCenterMode.ARTWORK -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            ArtworkImage(
                                uri = track.albumArtUri,
                                trackUri = track.uri,
                                thumbnailSizePx = 512,
                                contentDescription = track.album,
                                cornerRadius = 24.dp,
                                iconSize = 68.dp,
                                modifier = Modifier
                                    .fillMaxWidth(0.86f)
                                    .aspectRatio(1f)
                            )
                        }
                    }

                    PlayerCenterMode.LYRICS -> {
                        SyncedLyricsView(
                            lyrics = playbackState.lyrics,
                            positionMs = effectivePosMs,
                            hasLyricsFolderPermission = hasLyricsFolderPermission,
                            onSeekTo = onSeekTo,
                            onPickLyricsFolder = onPickLyricsFolder
                        )
                    }

                    PlayerCenterMode.QUEUE -> {
                        PlaybackQueueView(
                            queue = playbackState.queue,
                            currentIndex = playbackState.currentIndex,
                            onSelect = onPlayQueueIndex,
                            onMove = onMoveQueueItem,
                            onRemove = onRemoveFromQueue
                        )
                    }
                }
            }
        }

        // Track title + artist + favorite
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${track.artist} · ${track.album}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = { onToggleFavorite(track.id) }) {
                Icon(
                    imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = "Favoritar",
                    tint = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        // Seekbar + Loop A-B visual range bar + timestamps
        val displayFraction = if (isSeeking) {
            sliderPosition
        } else {
            (playbackState.positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        }

        Slider(
            value = displayFraction,
            onValueChange = { value ->
                isSeeking = true
                sliderPosition = value
            },
            onValueChangeFinished = {
                onSeekTo((sliderPosition * durationMs).toLong())
                isSeeking = false
            },
            modifier = Modifier.fillMaxWidth()
        )

        if (playbackState.loopAB.pointAMs != null) {
            LoopABRangeBar(
                loopAB = playbackState.loopAB,
                durationMs = durationMs,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
                    .height(6.dp)
            )
            Spacer(Modifier.height(4.dp))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = formatDuration(effectivePosMs),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = formatDuration(playbackState.durationMs),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(6.dp))

        // Loop A-B controls
        val loop = playbackState.loopAB
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = loop.pointAMs != null,
                onClick = onSetLoopA,
                label = {
                    val text = loop.pointAMs?.let { "A ${formatDuration(it)}" } ?: "Marcar A"
                    Text(text, style = MaterialTheme.typography.labelMedium)
                }
            )
            FilterChip(
                selected = loop.pointBMs != null,
                onClick = onSetLoopB,
                enabled = loop.pointAMs != null,
                label = {
                    val text = loop.pointBMs?.let { "B ${formatDuration(it)}" } ?: "Marcar B"
                    Text(text, style = MaterialTheme.typography.labelMedium)
                }
            )
            if (loop.pointAMs != null || loop.pointBMs != null) {
                FilterChip(
                    selected = false,
                    onClick = onClearLoopAB,
                    label = { Text("Desativar", style = MaterialTheme.typography.labelMedium) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Transport controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onToggleShuffle) {
                Icon(
                    imageVector = Icons.Rounded.Shuffle,
                    contentDescription = "Aleatório",
                    tint = if (playbackState.shuffleEnabled) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }

            IconButton(onClick = onSkipPrevious, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = "Faixa anterior",
                    modifier = Modifier.size(34.dp)
                )
            }

            FilledIconButton(
                onClick = onTogglePlayPause,
                shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.size(68.dp)
            ) {
                Icon(
                    imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (playbackState.isPlaying) "Pausar" else "Tocar",
                    modifier = Modifier.size(36.dp)
                )
            }

            IconButton(onClick = onSkipNext, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Próxima faixa",
                    modifier = Modifier.size(34.dp)
                )
            }

            IconButton(onClick = onCycleRepeat) {
                val icon = if (playbackState.repeatMode == Player.REPEAT_MODE_ONE) {
                    Icons.Rounded.RepeatOne
                } else {
                    Icons.Rounded.Repeat
                }
                val tint = if (playbackState.repeatMode != Player.REPEAT_MODE_OFF) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
                Icon(
                    imageVector = icon,
                    contentDescription = "Modo de repetição",
                    tint = tint
                )
            }
        }

        Spacer(Modifier.height(10.dp))
    }

    if (showSleepTimerSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSleepTimerSheet = false }
        ) {
            SleepTimerSheetContent(
                sleepTimer = playbackState.sleepTimer,
                onSelectMinutes = { mins ->
                    onStartSleepTimer(mins)
                    showSleepTimerSheet = false
                },
                onSelectEndOfTrack = {
                    onStartSleepTimerEndOfTrack()
                    showSleepTimerSheet = false
                },
                onCancel = {
                    onCancelSleepTimer()
                    showSleepTimerSheet = false
                }
            )
        }
    }
}

@Composable
private fun SleepTimerTopButton(
    sleepTimer: SleepTimerState,
    onClick: () -> Unit
) {
    if (sleepTimer.isActive) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onClick)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bedtime,
                    contentDescription = "Sleep Timer ativo",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                val label = when {
                    sleepTimer.stopAtEndOfTrack -> "Fim"
                    sleepTimer.remainingMs != null -> formatDuration(sleepTimer.remainingMs)
                    else -> ""
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    } else {
        IconButton(onClick = onClick) {
            Icon(
                imageVector = Icons.Rounded.Bedtime,
                contentDescription = "Sleep Timer",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SleepTimerSheetContent(
    sleepTimer: SleepTimerState,
    onSelectMinutes: (Int) -> Unit,
    onSelectEndOfTrack: () -> Unit,
    onCancel: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Sleep Timer",
            style = MaterialTheme.typography.headlineSmall
        )
        Text(
            text = when {
                sleepTimer.stopAtEndOfTrack -> "Ativo: a reprodução pausará ao fim da faixa atual."
                sleepTimer.remainingMs != null -> "Ativo: pausando em ${formatDuration(sleepTimer.remainingMs)} (com fade-out suave nos últimos 5s)."
                else -> "Escolha em quanto tempo pausar a música automaticamente."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(15, 30, 45, 60).forEach { minutes ->
                FilledTonalButton(
                    onClick = { onSelectMinutes(minutes) },
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(vertical = 10.dp)
                ) {
                    Text("${minutes}m")
                }
            }
        }

        OutlinedButton(
            onClick = onSelectEndOfTrack,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Ao fim da faixa atual")
        }

        if (sleepTimer.isActive) {
            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Desativar Sleep Timer", color = MaterialTheme.colorScheme.error)
            }
        }

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun LoopABRangeBar(
    loopAB: LoopABState,
    durationMs: Long,
    modifier: Modifier = Modifier
) {
    val trackColor = MaterialTheme.colorScheme.outlineVariant
    val activeColor = MaterialTheme.colorScheme.primary
    val safeDuration = durationMs.coerceAtLeast(1L).toFloat()

    Canvas(modifier = modifier) {
        val h = size.height
        val r = CornerRadius(h / 2f, h / 2f)
        drawRoundRect(
            color = trackColor,
            topLeft = Offset.Zero,
            size = Size(size.width, h),
            cornerRadius = r
        )

        val aFrac = ((loopAB.pointAMs ?: 0L) / safeDuration).coerceIn(0f, 1f)
        val aX = aFrac * size.width
        if (loopAB.pointBMs != null) {
            val bFrac = (loopAB.pointBMs / safeDuration).coerceIn(aFrac, 1f)
            val bX = bFrac * size.width
            drawRoundRect(
                color = activeColor,
                topLeft = Offset(aX, 0f),
                size = Size((bX - aX).coerceAtLeast(6f), h),
                cornerRadius = r
            )
        } else {
            drawCircle(
                color = activeColor,
                radius = h * 0.7f,
                center = Offset(aX, h / 2f)
            )
        }
    }
}

@Composable
private fun SyncedLyricsView(
    lyrics: List<LrcLine>,
    positionMs: Long,
    hasLyricsFolderPermission: Boolean,
    onSeekTo: (Long) -> Unit,
    onPickLyricsFolder: () -> Unit
) {
    if (lyrics.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Lyrics,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(44.dp)
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Nenhuma letra .lrc encontrada",
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Salve um arquivo .lrc com o mesmo nome da música na mesma pasta para exibir letras sincronizadas offline.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(14.dp))
            FilledTonalButton(onClick = onPickLyricsFolder) {
                Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    if (hasLyricsFolderPermission) "Trocar pasta de letras (Android 14)"
                    else "Autorizar pasta de letras (Android 14)"
                )
            }
        }
        return
    }

    val activeIndex = remember(lyrics, positionMs) {
        LrcParser.findActiveLineIndex(lyrics, positionMs)
    }
    val listState = rememberLazyListState()

    LaunchedEffect(activeIndex) {
        if (activeIndex >= 0) {
            listState.animateScrollToItem((activeIndex - 2).coerceAtLeast(0))
        }
    }

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(vertical = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        itemsIndexed(lyrics, key = { idx, line -> "${idx}_${line.timestampMs}" }) { index, line ->
            val isActive = index == activeIndex
            Text(
                text = line.text,
                style = if (isActive) {
                    MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                } else {
                    MaterialTheme.typography.titleMedium
                },
                color = if (isActive) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                },
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onSeekTo(line.timestampMs) }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun PlaybackQueueView(
    queue: List<Track>,
    currentIndex: Int,
    onSelect: (Int) -> Unit,
    onMove: (Int, Int) -> Unit,
    onRemove: (Int) -> Unit
) {
    if (queue.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = "A fila está vazia.",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = "Fila de reprodução (${queue.size}) · Use as setas para reordenar",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        LazyColumn(
            contentPadding = PaddingValues(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            itemsIndexed(queue, key = { idx, track -> "${track.id}_$idx" }) { index, track ->
                val isCurrent = index == currentIndex
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isCurrent) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(index) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ArtworkImage(
                            uri = track.albumArtUri,
                            trackUri = track.uri,
                            contentDescription = track.album,
                            cornerRadius = 8.dp,
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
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

                        // Reorder controls
                        IconButton(
                            onClick = { onMove(index, index - 1) },
                            enabled = index > 0,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowUp,
                                contentDescription = "Mover para cima",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = { onMove(index, index + 1) },
                            enabled = index < queue.lastIndex,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Mover para baixo",
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        if (!isCurrent) {
                            IconButton(
                                onClick = { onRemove(index) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Remover da fila",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Album,
                                contentDescription = "Tocando",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .padding(horizontal = 6.dp)
                                    .size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
