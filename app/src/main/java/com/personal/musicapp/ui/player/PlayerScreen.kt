package com.personal.musicapp.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.Loop
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import com.personal.musicapp.audio.LoopABState
import com.personal.musicapp.audio.PlaybackUiState
import com.personal.musicapp.audio.SleepTimerState
import com.personal.musicapp.data.model.LrcLine
import com.personal.musicapp.data.model.MoodCategory
import com.personal.musicapp.data.model.Track
import com.personal.musicapp.data.prefs.VisualizerStyle
import com.personal.musicapp.data.scanner.LrcParser
import com.personal.musicapp.ui.components.ArtworkImage
import com.personal.musicapp.ui.components.formatDuration
import com.personal.musicapp.ui.theme.MotionTokens
import com.personal.musicapp.ui.theme.iosPressScale
import kotlin.math.roundToInt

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
    trackMoods: Set<MoodCategory>,
    hasActiveDsp: Boolean,
    hasSpeedAutomation: Boolean,
    hasLyricsFolderPermission: Boolean,
    visualizerStyle: VisualizerStyle = VisualizerStyle.BARS,
    visualizerReactiveAudio: Boolean = false,
    hasRecordAudioPermission: Boolean = false,
    audioSessionId: Int = -1,
    playbackSpeed: Float = 1f,
    targetFps: Int = 60,
    onSelectVisualizerStyle: (VisualizerStyle) -> Unit = {},
    onToggleVisualizerReactiveAudio: (Boolean) -> Unit = {},
    onRequestRecordAudioPermission: () -> Unit = {},
    onCollapse: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onOpenTrackInfo: (Track) -> Unit,
    onOpenMoodTagger: (Track) -> Unit,
    onOpenAddToPlaylist: (Track) -> Unit,
    onOpenSpeedAutomation: (Track) -> Unit,
    onOpenExportTrack: (Track) -> Unit,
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
    onNavigateToLab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val track = playbackState.currentTrack ?: return
    var centerMode by rememberSaveable { mutableStateOf(PlayerCenterMode.ARTWORK) }
    var showSleepTimerSheet by remember { mutableStateOf(false) }
    var showAudioOutputSheet by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showLoopBar by rememberSaveable { mutableStateOf(false) }
    var showVisualizerSheet by remember { mutableStateOf(false) }
    var showFullScreenVisualizer by remember { mutableStateOf(false) }
    var showMicPermissionRationale by remember { mutableStateOf(false) }

    val effectiveVisualizerStyle = if (showFullScreenVisualizer && visualizerStyle == VisualizerStyle.OFF) {
        VisualizerStyle.BARS
    } else {
        visualizerStyle
    }
    val visualizerBands = rememberVisualizerBands(
        style = effectiveVisualizerStyle,
        reactiveAudioEnabled = visualizerReactiveAudio,
        hasRecordAudioPermission = hasRecordAudioPermission,
        audioSessionId = audioSessionId,
        isPlaying = playbackState.isPlaying,
        playbackSpeed = playbackSpeed,
        targetFps = targetFps
    )

    var isSeeking by remember { mutableStateOf(false) }
    var sliderPosition by remember { mutableFloatStateOf(0f) }

    val durationMs = playbackState.durationMs.coerceAtLeast(1L)
    val effectivePosMs = if (isSeeking) {
        (sliderPosition * durationMs).toLong()
    } else {
        playbackState.positionMs
    }

    val baseBg = MaterialTheme.colorScheme.background
    val onBg = MaterialTheme.colorScheme.onBackground
    val targetTint = paletteTintColor ?: MaterialTheme.colorScheme.primary
    val animatedTint by animateColorAsState(
        targetValue = targetTint,
        animationSpec = tween(durationMillis = 450),
        label = "playerBackgroundTint"
    )

    // Swipe-down to collapse gesture state (always reset to 0f when Player opens)
    val density = LocalDensity.current
    val dismissThresholdPx = with(density) { 110.dp.toPx() }
    var rawDragOffsetY by remember { mutableFloatStateOf(0f) }
    var isDraggingDown by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        rawDragOffsetY = 0f
        isDraggingDown = false
    }

    val animatedDragOffsetY by animateFloatAsState(
        targetValue = if (isDraggingDown) rawDragOffsetY else 0f,
        animationSpec = MotionTokens.FloatSheetSpring,
        label = "playerSwipeDownOffset"
    )
    val effectiveOffsetY = if (isDraggingDown) rawDragOffsetY else animatedDragOffsetY

    val swipeDownModifier = Modifier.pointerInput(Unit) {
        detectVerticalDragGestures(
            onDragStart = { isDraggingDown = true },
            onVerticalDrag = { _, dragAmount ->
                rawDragOffsetY = (rawDragOffsetY + dragAmount).coerceAtLeast(0f)
            },
            onDragEnd = {
                val shouldDismiss = rawDragOffsetY >= dismissThresholdPx
                isDraggingDown = false
                rawDragOffsetY = 0f
                if (shouldDismiss) {
                    onCollapse()
                }
            },
            onDragCancel = {
                isDraggingDown = false
                rawDragOffsetY = 0f
            }
        )
    }

    // 100% OPAQUE gradient derived via lerp() so nothing behind the Player can ever bleed through
    val opaqueBackgroundBrush = Brush.verticalGradient(
        colors = listOf(
            lerp(baseBg, animatedTint, 0.28f),
            lerp(baseBg, animatedTint, 0.14f),
            lerp(baseBg, animatedTint, 0.05f),
            baseBg
        )
    )

    Surface(
        color = baseBg,
        contentColor = onBg,
        modifier = modifier
            .fillMaxSize()
            .offset { IntOffset(0, effectiveOffsetY.roundToInt()) }
            .pointerInput(Unit) {
                // Consume all background touch events so clicks never reach the Library underneath
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(opaqueBackgroundBrush)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 6.dp)
        ) {
            // Subtle iOS pill drag handle + Top Bar supporting swipe-down
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(swipeDownModifier)
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 2.dp, bottom = 4.dp)
                        .size(width = 38.dp, height = 4.dp)
                        .clip(CircleShape)
                        .background(onBg.copy(alpha = 0.22f))
                )

                // 1. Clean Top Bar (Back/Collapse | TOCANDO AGORA + format | Sleep, Lyrics, Queue)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onCollapse) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Voltar à Biblioteca",
                            tint = onBg,
                            modifier = Modifier.size(30.dp)
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 6.dp)
                    ) {
                        Text(
                            text = "TOCANDO AGORA",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                        Text(
                            text = "${track.formatLabel} · ${track.folderName}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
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
                        },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lyrics,
                            contentDescription = "Letras (.lrc)",
                            tint = if (centerMode == PlayerCenterMode.LYRICS) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                onBg.copy(alpha = 0.85f)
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
                        },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                            contentDescription = "Fila de reprodução",
                            tint = if (centerMode == PlayerCenterMode.QUEUE) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                onBg.copy(alpha = 0.85f)
                            }
                        )
                    }
                }
                }
            }

            // 2. Center Area: Square Artwork + Centered Metadata, OR Synced Lyrics, OR Reorderable Queue
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Crossfade(targetState = centerMode, label = "playerCenter") { mode ->
                    when (mode) {
                        PlayerCenterMode.ARTWORK -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(swipeDownModifier),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                if (visualizerStyle == VisualizerStyle.RING) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(0.92f)
                                            .aspectRatio(1f),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        AudioVisualizerCanvas(
                                            style = VisualizerStyle.RING,
                                            bands = visualizerBands,
                                            accentColor = animatedTint,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        ArtworkImage(
                                            uri = track.albumArtUri,
                                            trackUri = track.uri,
                                            thumbnailSizePx = 512,
                                            contentDescription = track.album,
                                            cornerRadius = 18.dp,
                                            iconSize = 60.dp,
                                            modifier = Modifier
                                                .fillMaxWidth(0.74f)
                                                .aspectRatio(1f)
                                        )
                                    }
                                } else {
                                    ArtworkImage(
                                        uri = track.albumArtUri,
                                        trackUri = track.uri,
                                        thumbnailSizePx = 512,
                                        contentDescription = track.album,
                                        cornerRadius = 16.dp,
                                        iconSize = 68.dp,
                                        modifier = Modifier
                                            .fillMaxWidth(0.84f)
                                            .aspectRatio(1f)
                                    )
                                }

                                Spacer(Modifier.height(22.dp))

                                Text(
                                    text = track.title,
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                    color = onBg,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp)
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = track.artist,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = track.album,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )

                                if (trackMoods.isNotEmpty()) {
                                    Spacer(Modifier.height(8.dp))
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        trackMoods.take(3).forEach { mood ->
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = mood.color.copy(alpha = 0.22f)
                                            ) {
                                                Text(
                                                    text = mood.label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = onBg,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                if (visualizerStyle == VisualizerStyle.BARS || visualizerStyle == VisualizerStyle.WAVE) {
                                    Spacer(Modifier.height(10.dp))
                                    AudioVisualizerCanvas(
                                        style = visualizerStyle,
                                        bands = visualizerBands,
                                        accentColor = animatedTint,
                                        modifier = Modifier
                                            .fillMaxWidth(0.86f)
                                            .height(34.dp)
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null
                                            ) { showFullScreenVisualizer = true }
                                    )
                                }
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

            // 3. Quick Actions Row (Left: Fav, Mood Tag, Add Playlist, Info, More | Right: Repeat, Shuffle)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = { onToggleFavorite(track.id) },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "Favoritar",
                            tint = if (isFavorite) MaterialTheme.colorScheme.primary else onBg.copy(alpha = 0.82f)
                        )
                    }

                    IconButton(
                        onClick = { onOpenMoodTagger(track) },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalOffer,
                            contentDescription = "Etiquetar humor",
                            tint = if (trackMoods.isNotEmpty()) MaterialTheme.colorScheme.primary else onBg.copy(alpha = 0.82f)
                        )
                    }

                    IconButton(
                        onClick = { onOpenAddToPlaylist(track) },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                            contentDescription = "Adicionar à playlist",
                            tint = onBg.copy(alpha = 0.82f)
                        )
                    }

                    IconButton(
                        onClick = { onOpenTrackInfo(track) },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = "Informações da faixa",
                            tint = onBg.copy(alpha = 0.82f)
                        )
                    }

                    Box {
                        IconButton(
                            onClick = { showMoreMenu = true },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreHoriz,
                                contentDescription = "Mais opções",
                                tint = if (showLoopBar || playbackState.loopAB.isActive) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    onBg.copy(alpha = 0.82f)
                                }
                            )
                        }
                        DropdownMenu(
                            expanded = showMoreMenu,
                            onDismissRequest = { showMoreMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (showLoopBar) "Ocultar Loop de Trecho (A–B)"
                                        else "Loop de Trecho (A–B)"
                                    )
                                },
                                leadingIcon = { Icon(Icons.Rounded.Loop, contentDescription = null) },
                                onClick = {
                                    showMoreMenu = false
                                    showLoopBar = !showLoopBar
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (hasSpeedAutomation) "Velocidade por Trechos (Ativa)"
                                        else "Velocidade por Trechos (Timeline)"
                                    )
                                },
                                leadingIcon = { Icon(Icons.Rounded.Timeline, contentDescription = null) },
                                onClick = {
                                    showMoreMenu = false
                                    onOpenSpeedAutomation(track)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Exportar versão modificada") },
                                leadingIcon = { Icon(Icons.Rounded.Download, contentDescription = null) },
                                onClick = {
                                    showMoreMenu = false
                                    onOpenExportTrack(track)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Visualizador: ${visualizerStyle.label}") },
                                leadingIcon = { Icon(Icons.Rounded.Equalizer, contentDescription = null) },
                                onClick = {
                                    showMoreMenu = false
                                    showVisualizerSheet = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Visualizador em Tela Cheia") },
                                leadingIcon = { Icon(Icons.Rounded.Fullscreen, contentDescription = null) },
                                onClick = {
                                    showMoreMenu = false
                                    if (visualizerStyle == VisualizerStyle.OFF) {
                                        onSelectVisualizerStyle(VisualizerStyle.BARS)
                                    }
                                    showFullScreenVisualizer = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Abrir Laboratório DSP") },
                                leadingIcon = { Icon(Icons.Rounded.GraphicEq, contentDescription = null) },
                                onClick = {
                                    showMoreMenu = false
                                    onNavigateToLab()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Pasta de letras (.lrc)") },
                                leadingIcon = { Icon(Icons.Rounded.FolderOpen, contentDescription = null) },
                                onClick = {
                                    showMoreMenu = false
                                    onPickLyricsFolder()
                                }
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = onCycleRepeat,
                        modifier = Modifier.size(40.dp)
                    ) {
                        val icon = if (playbackState.repeatMode == Player.REPEAT_MODE_ONE) {
                            Icons.Rounded.RepeatOne
                        } else {
                            Icons.Rounded.Repeat
                        }
                        val tint = if (playbackState.repeatMode != Player.REPEAT_MODE_OFF) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            onBg.copy(alpha = 0.82f)
                        }
                        Icon(
                            imageVector = icon,
                            contentDescription = "Repetir",
                            tint = tint
                        )
                    }

                    IconButton(
                        onClick = onToggleShuffle,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = "Aleatório",
                            tint = if (playbackState.shuffleEnabled) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                onBg.copy(alpha = 0.82f)
                            }
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            // 4. Clean Thin Progress Slider + Timestamps (with integrated A-B segment highlight)
            val displayFraction = if (isSeeking) {
                sliderPosition
            } else {
                (playbackState.positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
            }

            ThinProgressSlider(
                value = displayFraction,
                loopAB = playbackState.loopAB,
                durationMs = durationMs,
                onValueChange = { value ->
                    isSeeking = true
                    sliderPosition = value
                },
                onValueChangeFinished = {
                    onSeekTo((sliderPosition * durationMs).toLong())
                    isSeeking = false
                }
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatDuration(effectivePosMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (playbackState.loopAB.pointAMs != null) {
                    val aLabel = formatDuration(playbackState.loopAB.pointAMs)
                    val bLabel = playbackState.loopAB.pointBMs?.let { formatDuration(it) } ?: "…"
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showLoopBar = !showLoopBar }
                    ) {
                        Text(
                            text = "Loop $aLabel – $bLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }

                Text(
                    text = formatDuration(playbackState.durationMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Collapsible Loop A-B strip (only shown when toggled or active)
            val loop = playbackState.loopAB
            AnimatedVisibility(visible = showLoopBar || loop.pointAMs != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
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
                            onClick = {
                                onClearLoopAB()
                                showLoopBar = false
                            },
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
            }

            Spacer(Modifier.height(14.dp))

            // 5. Bottom 5 Main Transport Controls:
            // [Volume/Output]  [SkipPrev]  [Play/Pause]  [SkipNext]  [Lab/EQ]
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { showAudioOutputSheet = true },
                    modifier = Modifier.size(46.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = "Volume e Saída de Áudio",
                        tint = onBg.copy(alpha = 0.85f),
                        modifier = Modifier.size(24.dp)
                    )
                }

                val prevInteraction = remember { MutableInteractionSource() }
                IconButton(
                    onClick = onSkipPrevious,
                    interactionSource = prevInteraction,
                    modifier = Modifier
                        .size(52.dp)
                        .iosPressScale(prevInteraction, pressedScale = 0.90f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = "Faixa anterior",
                        tint = onBg,
                        modifier = Modifier.size(36.dp)
                    )
                }

                val playInteraction = remember { MutableInteractionSource() }
                FilledIconButton(
                    onClick = onTogglePlayPause,
                    interactionSource = playInteraction,
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .size(66.dp)
                        .iosPressScale(playInteraction, pressedScale = 0.92f)
                ) {
                    Icon(
                        imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (playbackState.isPlaying) "Pausar" else "Tocar",
                        modifier = Modifier.size(36.dp)
                    )
                }

                val nextInteraction = remember { MutableInteractionSource() }
                IconButton(
                    onClick = onSkipNext,
                    interactionSource = nextInteraction,
                    modifier = Modifier
                        .size(52.dp)
                        .iosPressScale(nextInteraction, pressedScale = 0.90f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Próxima faixa",
                        tint = onBg,
                        modifier = Modifier.size(36.dp)
                    )
                }

                IconButton(
                    onClick = onNavigateToLab,
                    modifier = Modifier.size(46.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Equalizer,
                        contentDescription = "Laboratório de Áudio DSP",
                        tint = if (hasActiveDsp) MaterialTheme.colorScheme.primary else onBg.copy(alpha = 0.85f),
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
        }
    }

    if (showSleepTimerSheet) {
        ModalBottomSheet(onDismissRequest = { showSleepTimerSheet = false }) {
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

    if (showAudioOutputSheet) {
        AudioOutputBottomSheet(onDismiss = { showAudioOutputSheet = false })
    }

    if (showVisualizerSheet) {
        ModalBottomSheet(onDismissRequest = { showVisualizerSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Visualizador de Áudio",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = "Escolha o estilo exibido no Player (leve em 30/60 FPS).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VisualizerStyle.entries.forEach { option ->
                        FilterChip(
                            selected = visualizerStyle == option,
                            onClick = { onSelectVisualizerStyle(option) },
                            label = { Text(option.label, maxLines = 1) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = "Espectro reativo real",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = if (visualizerReactiveAudio && hasRecordAudioPermission) {
                                "Lendo FFT local do player (fallback automático se o dispositivo/Bluetooth bloquear)."
                            } else {
                                "Usa animação procedural rítmica por padrão. Ative para reagir ao áudio real."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = visualizerReactiveAudio && hasRecordAudioPermission,
                        onCheckedChange = { enable ->
                            if (!enable) {
                                onToggleVisualizerReactiveAudio(false)
                            } else if (hasRecordAudioPermission) {
                                onToggleVisualizerReactiveAudio(true)
                            } else {
                                showMicPermissionRationale = true
                            }
                        }
                    )
                }

                FilledTonalButton(
                    onClick = {
                        showVisualizerSheet = false
                        if (visualizerStyle == VisualizerStyle.OFF) {
                            onSelectVisualizerStyle(VisualizerStyle.BARS)
                        }
                        showFullScreenVisualizer = true
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Fullscreen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Abrir em Tela Cheia")
                }

                Spacer(Modifier.height(6.dp))
            }
        }
    }

    if (showMicPermissionRationale) {
        AlertDialog(
            onDismissRequest = { showMicPermissionRationale = false },
            title = { Text("Permissão para espectro real") },
            text = {
                Text(
                    "O Android exige a permissão de áudio (RECORD_AUDIO) apenas para ler o espectro " +
                        "de frequências da própria música tocando neste player. Nada é gravado, " +
                        "armazenado ou enviado pela internet. Se preferir negar, o visualizador " +
                        "continuará funcionando no modo rítmico suave."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showMicPermissionRationale = false
                        onRequestRecordAudioPermission()
                    }
                ) {
                    Text("Permitir")
                }
            },
            dismissButton = {
                TextButton(onClick = { showMicPermissionRationale = false }) {
                    Text("Agora não")
                }
            }
        )
    }

    if (showFullScreenVisualizer) {
        FullScreenVisualizerOverlay(
            track = track,
            isPlaying = playbackState.isPlaying,
            style = effectiveVisualizerStyle,
            bands = visualizerBands,
            tintColor = animatedTint,
            onSelectStyle = onSelectVisualizerStyle,
            onTogglePlayPause = onTogglePlayPause,
            onSkipPrevious = onSkipPrevious,
            onSkipNext = onSkipNext,
            onClose = { showFullScreenVisualizer = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ThinProgressSlider(
    value: Float,
    loopAB: LoopABState,
    durationMs: Long,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit
) {
    val activeColor = MaterialTheme.colorScheme.onBackground
    val inactiveColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.30f)
    val loopColor = MaterialTheme.colorScheme.primary
    val safeDuration = durationMs.coerceAtLeast(1L).toFloat()
    val interactionSource = remember { MutableInteractionSource() }

    Slider(
        value = value.coerceIn(0f, 1f),
        onValueChange = onValueChange,
        onValueChangeFinished = onValueChangeFinished,
        interactionSource = interactionSource,
        modifier = Modifier
            .fillMaxWidth()
            .height(28.dp),
        thumb = {
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(activeColor)
            )
        },
        track = { sliderState ->
            val fraction = sliderState.value.coerceIn(0f, 1f)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
            ) {
                val trackH = size.height
                val radius = CornerRadius(trackH / 2f, trackH / 2f)

                // Background rail
                drawRoundRect(
                    color = inactiveColor,
                    topLeft = Offset.Zero,
                    size = Size(size.width, trackH),
                    cornerRadius = radius
                )

                // Active elapsed fill
                if (fraction > 0f) {
                    drawRoundRect(
                        color = activeColor,
                        topLeft = Offset.Zero,
                        size = Size(size.width * fraction, trackH),
                        cornerRadius = radius
                    )
                }

                // Loop A-B range highlight overlay
                if (loopAB.pointAMs != null) {
                    val aFrac = (loopAB.pointAMs / safeDuration).coerceIn(0f, 1f)
                    val aX = aFrac * size.width
                    if (loopAB.pointBMs != null) {
                        val bFrac = (loopAB.pointBMs / safeDuration).coerceIn(aFrac, 1f)
                        val bX = bFrac * size.width
                        drawRoundRect(
                            color = loopColor,
                            topLeft = Offset(aX, 0f),
                            size = Size((bX - aX).coerceAtLeast(6f), trackH),
                            cornerRadius = radius
                        )
                    } else {
                        drawCircle(
                            color = loopColor,
                            radius = trackH,
                            center = Offset(aX, trackH / 2f)
                        )
                    }
                }
            }
        }
    )
}

@Composable
private fun TrackInfoDialog(
    track: Track,
    onDismiss: () -> Unit
) {
    val sizeMb = "%.2f MB".format(track.sizeBytes / (1024f * 1024f))
    val approxKbps = if (track.durationMs > 1_000L && track.sizeBytes > 0L) {
        "${((track.sizeBytes * 8L) / track.durationMs)} kbps (aprox.)"
    } else {
        "—"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Informações da faixa") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                InfoRow("Título", track.title)
                InfoRow("Artista", track.artist)
                InfoRow("Álbum", track.album)
                InfoRow("Formato", "${track.formatLabel} (${track.mimeType.ifBlank { "local" }})")
                InfoRow("Duração", formatDuration(track.durationMs))
                InfoRow("Taxa de bits", approxKbps)
                InfoRow("Tamanho", sizeMb)
                InfoRow("Pasta", track.folderName)
                InfoRow("Caminho", track.filePath)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Fechar") }
        }
    )
}

@Composable
private fun InfoRow(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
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
        IconButton(
            onClick = onClick,
            modifier = Modifier.size(38.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Bedtime,
                contentDescription = "Sleep Timer",
                tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f)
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
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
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
