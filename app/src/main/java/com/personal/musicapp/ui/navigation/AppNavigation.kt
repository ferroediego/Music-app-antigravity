package com.personal.musicapp.ui.navigation

import android.content.Context
import android.media.AudioManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personal.musicapp.audio.ReverbLevel
import com.personal.musicapp.data.model.EmotionalMapCalculator
import com.personal.musicapp.data.model.GameExperience
import com.personal.musicapp.data.model.MoodCategory
import com.personal.musicapp.data.model.Track
import com.personal.musicapp.data.model.TrackSpeedAutomation
import com.personal.musicapp.data.prefs.ThemeMode
import com.personal.musicapp.ui.MainViewModel
import com.personal.musicapp.ui.components.BatchAddToPlaylistDialog
import com.personal.musicapp.ui.components.BatchMoodTagDialog
import com.personal.musicapp.ui.components.FullTrackInfoDialog
import com.personal.musicapp.ui.games.GameBridgeState
import com.personal.musicapp.ui.games.GameWebViewHost
import com.personal.musicapp.ui.games.GamesScreen
import com.personal.musicapp.ui.lab.ExportPresetSeed
import com.personal.musicapp.ui.lab.ExportTrackDialog
import com.personal.musicapp.ui.lab.LabScreen
import com.personal.musicapp.ui.lab.RemixStudioDialog
import com.personal.musicapp.ui.lab.SpeedAutomationDialog
import com.personal.musicapp.ui.library.AddToPlaylistDialog
import com.personal.musicapp.ui.library.LibraryScreen
import com.personal.musicapp.ui.library.PlaylistNameDialog
import com.personal.musicapp.ui.mood.DailyCheckInDialog
import com.personal.musicapp.ui.mood.MoodScreen
import com.personal.musicapp.ui.mood.TrackMoodTagDialog
import com.personal.musicapp.ui.player.PlayerScreen
import com.personal.musicapp.ui.settings.SettingsScreen
import com.personal.musicapp.ui.stats.StatsScreen
import com.personal.musicapp.ui.theme.MotionTokens
import com.personal.musicapp.ui.theme.iosPressScale
import com.personal.musicapp.widget.WidgetContracts
import kotlin.math.roundToInt

private enum class AppDestination(
    val label: String,
    val icon: ImageVector
) {
    LIBRARY("Músicas", Icons.Rounded.LibraryMusic),
    LAB("Lab", Icons.Rounded.GraphicEq),
    MOOD("Humor", Icons.Rounded.Mood),
    GAMES("Jogos", Icons.Rounded.SportsEsports),
    STATS("Stats", Icons.Rounded.BarChart),
    SETTINGS("Ajustes", Icons.Rounded.Settings)
}

private data class ExportDialogRequest(
    val track: Track,
    val seed: ExportPresetSeed,
    val speedAutomation: TrackSpeedAutomation?
)

@Composable
fun AppNavigation(
    viewModel: MainViewModel,
    hasAudioPermission: Boolean,
    hasRecordAudioPermission: Boolean,
    pendingExternalDestination: String?,
    onConsumeExternalDestination: () -> Unit,
    onRequestPermission: () -> Unit,
    onRequestRecordAudioPermission: () -> Unit,
    onPickLyricsFolder: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current

    val libraryState by viewModel.libraryState.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val dspState by viewModel.dspState.collectAsStateWithLifecycle()
    val audioSessionId by viewModel.audioSessionId.collectAsStateWithLifecycle()
    val customPresets by viewModel.customDspPresets.collectAsStateWithLifecycle()
    val speedAutomations by viewModel.speedAutomations.collectAsStateWithLifecycle()
    val preferences by viewModel.userPreferences.collectAsStateWithLifecycle()
    val extractedPalette by viewModel.extractedPalette.collectAsStateWithLifecycle()
    val shouldPromptDailyCheckIn by viewModel.shouldPromptDailyCheckIn.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(AppDestination.LIBRARY) }
    var isPlayerExpanded by rememberSaveable { mutableStateOf(false) }

    // Shared modal states accessible from Player, Library, Lab, Mood, and Stats tabs
    var trackForInfoDialogId by remember { mutableStateOf<Long?>(null) }
    var trackForMoodTagger by remember { mutableStateOf<Track?>(null) }
    var trackForAddToPlaylist by remember { mutableStateOf<Track?>(null) }
    var showCreatePlaylistForTrack by remember { mutableStateOf(false) }
    var showManualCheckIn by remember { mutableStateOf(false) }

    // Phase 3.5 modal states: Export, Speed Timeline, Remix Studio, and Multi-Select Batch dialogs
    var exportRequest by remember { mutableStateOf<ExportDialogRequest?>(null) }
    var trackForSpeedAutomation by remember { mutableStateOf<Track?>(null) }
    var showRemixStudio by remember { mutableStateOf(false) }
    var batchTracksForPlaylist by remember { mutableStateOf<List<Track>?>(null) }
    var batchTracksForMood by remember { mutableStateOf<List<Track>?>(null) }

    // Phase 4 on-demand WebView experience state (destroyed immediately on close or leaving Games tab)
    var activeGameExperience by remember { mutableStateOf<GameExperience?>(null) }

    LaunchedEffect(currentTab) {
        if (currentTab != AppDestination.GAMES && activeGameExperience != null) {
            activeGameExperience = null
        }
    }

    val currentUserMood: MoodCategory? = remember(
        libraryState.moodCheckIns,
        libraryState.trackMoods,
        playbackState.currentTrack?.id
    ) {
        val latestCheckIn = libraryState.moodCheckIns.firstOrNull()
        if (latestCheckIn != null) {
            MoodCategory.entries.firstOrNull { it.label == latestCheckIn.label }
                ?: EmotionalMapCalculator.nearestMoodCategory(latestCheckIn.valence, latestCheckIn.arousal)
        } else {
            playbackState.currentTrack?.id?.let { libraryState.trackMoods[it]?.firstOrNull() }
        }
    }

    // Handle external deep-links from Home Screen widgets or Lock Screen notification
    LaunchedEffect(pendingExternalDestination) {
        when (pendingExternalDestination) {
            WidgetContracts.DEST_PLAYER -> {
                if (playbackState.currentTrack != null) {
                    isPlayerExpanded = true
                }
                onConsumeExternalDestination()
            }
            WidgetContracts.DEST_MOOD -> {
                isPlayerExpanded = false
                activeGameExperience = null
                currentTab = AppDestination.MOOD
                onConsumeExternalDestination()
            }
            WidgetContracts.DEST_LAB -> {
                isPlayerExpanded = false
                activeGameExperience = null
                currentTab = AppDestination.LAB
                onConsumeExternalDestination()
            }
        }
    }

    val playAndOpenPlayer: (List<Track>, Int) -> Unit = { tracks, index ->
        if (tracks.isNotEmpty()) {
            viewModel.playTracks(tracks, index)
            isPlayerExpanded = true
        }
    }

    val onBatchAddToQueueWithToast: (List<Track>) -> Unit = { tracks ->
        if (tracks.isNotEmpty()) {
            viewModel.appendTracksToQueue(tracks)
            Toast.makeText(
                context,
                "${tracks.size} música(s) adicionada(s) à fila",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val onBatchMarkFavoritesWithToast: (List<Track>) -> Unit = { tracks ->
        if (tracks.isNotEmpty()) {
            viewModel.markFavoritesBatch(tracks.map { it.id })
            Toast.makeText(
                context,
                "${tracks.size} música(s) marcada(s) como favorita(s)",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val hasActiveDsp = dspState.audio8DEnabled ||
        dspState.eqEnabled ||
        dspState.reverbLevel != ReverbLevel.OFF ||
        dspState.speed != 1.0f ||
        dspState.pitch != 1.0f ||
        dspState.ambientVolumes.values.any { it > 0.01f } ||
        dspState.fadeOutSeconds > 0 ||
        dspState.fadeInSeconds > 0

    // Dynamically calculate bottom clearance depending on whether MiniPlayer is visible
    val showFloatingMiniPlayer = playbackState.currentTrack != null && !isPlayerExpanded
    val navBarBottomDp = with(density) { WindowInsets.navigationBars.getBottom(density).toDp() }
    val bottomBarOverlayHeight = navBarBottomDp + if (showFloatingMiniPlayer) 152.dp else 82.dp
    val safeTopDp = with(density) {
        (WindowInsets.statusBars.getTop(density) / density.density).roundToInt().coerceAtLeast(24)
    }

    BackHandler(enabled = isPlayerExpanded) {
        isPlayerExpanded = false
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.fillMaxSize()
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
        // Main Tab Area with smooth iOS-style directional slide + fade
        val tabEnterOffsetPx = with(density) { 48.dp.roundToPx() }
        val tabExitOffsetPx = with(density) { 36.dp.roundToPx() }
        AnimatedContent(
            targetState = currentTab,
            transitionSpec = {
                MotionTokens.tabTransition(
                    forward = targetState.ordinal >= initialState.ordinal,
                    enterOffsetPx = tabEnterOffsetPx,
                    exitOffsetPx = tabExitOffsetPx
                )
            },
            label = "mainTabContent",
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(bottom = bottomBarOverlayHeight)
        ) { targetTab ->
            val contentModifier = Modifier.fillMaxSize()
            when (targetTab) {
                AppDestination.LIBRARY -> LibraryScreen(
                    libraryState = libraryState,
                    currentTrackId = playbackState.currentTrack?.id,
                    hasAudioPermission = hasAudioPermission,
                    onRequestPermission = onRequestPermission,
                    onRescan = viewModel::scanLibrary,
                    onSearchChange = viewModel::updateSearchQuery,
                    onSelectSortOrder = viewModel::setTrackSortOrder,
                    onPlayQueue = playAndOpenPlayer,
                    onToggleFavorite = viewModel::toggleFavorite,
                    onOpenTrackInfo = { trackForInfoDialogId = it.id },
                    onOpenMoodTagger = { trackForMoodTagger = it },
                    onOpenAddToPlaylist = { trackForAddToPlaylist = it },
                    onBatchAddToPlaylist = { if (it.isNotEmpty()) batchTracksForPlaylist = it },
                    onBatchTagMood = { if (it.isNotEmpty()) batchTracksForMood = it },
                    onBatchAddToQueue = onBatchAddToQueueWithToast,
                    onBatchMarkFavorites = onBatchMarkFavoritesWithToast,
                    onCreatePlaylist = viewModel::createPlaylist,
                    onRenamePlaylist = viewModel::renamePlaylist,
                    onDeletePlaylist = viewModel::deletePlaylist,
                    onRemoveTrackFromPlaylist = viewModel::removeTrackFromPlaylist,
                    onSaveSmartPlaylist = viewModel::saveSmartPlaylist,
                    onDeleteSmartPlaylist = viewModel::deleteSmartPlaylist,
                    onToggleHideSmartPlaylist = viewModel::toggleHideSmartPlaylist,
                    onRestoreDefaultSmartPlaylists = viewModel::restoreDefaultSmartPlaylists,
                    currentUserMood = currentUserMood,
                    titleDisplayMode = preferences.trackTitleDisplayMode,
                    onSelectTitleDisplayMode = viewModel::setTrackTitleDisplayMode,
                    modifier = contentModifier
                )

                AppDestination.LAB -> {
                    val activeTrack = playbackState.currentTrack
                    val activeAutomation = activeTrack?.let { speedAutomations[it.id] }
                    LabScreen(
                        dspState = dspState,
                        customPresets = customPresets,
                        currentTrack = activeTrack,
                        currentTrackAutomation = activeAutomation,
                        onApplyPreset = viewModel::applyDspPreset,
                        onApplyCustomPreset = viewModel::applyCustomDspPreset,
                        onSaveCustomPreset = viewModel::saveCurrentAsCustomPreset,
                        onRenameCustomPreset = viewModel::renameCustomDspPreset,
                        onOverwriteCustomPreset = viewModel::overwriteCustomDspPreset,
                        onDeleteCustomPreset = viewModel::deleteCustomDspPreset,
                        onExportWithCustomPreset = { preset ->
                            if (activeTrack != null) {
                                exportRequest = ExportDialogRequest(
                                    track = activeTrack,
                                    seed = ExportPresetSeed.fromCustomPreset(preset),
                                    speedAutomation = null
                                )
                            }
                        },
                        onOpenExportCurrentTrack = {
                            if (activeTrack != null) {
                                exportRequest = ExportDialogRequest(
                                    track = activeTrack,
                                    seed = ExportPresetSeed.fromDspState(dspState),
                                    speedAutomation = activeAutomation
                                )
                            }
                        },
                        onOpenSpeedAutomation = {
                            if (activeTrack != null) {
                                trackForSpeedAutomation = activeTrack
                            }
                        },
                        onOpenRemixStudio = { showRemixStudio = true },
                        onSpeedChange = viewModel::setDspSpeed,
                        onPitchChange = viewModel::setDspPitch,
                        onToggleLinkSpeedPitch = viewModel::setDspLinkSpeedPitch,
                        onSelectReverb = viewModel::setDspReverb,
                        onToggleEq = viewModel::setDspEqEnabled,
                        onEqBandChange = viewModel::setDspEqBand,
                        onResetEq = viewModel::resetDspEq,
                        onToggleAudio8D = viewModel::setAudio8DEnabled,
                        onAudio8DRotationChange = viewModel::setAudio8DRotationHz,
                        onAmbientVolumeChange = viewModel::setAmbientVolume,
                        onAmbientMasterVolumeChange = viewModel::setAmbientMasterVolume,
                        onStepAmbientVolume = viewModel::stepAmbientVolume,
                        onToggleAmbientMute = viewModel::toggleAmbientMute,
                        onResetAllAmbient = viewModel::resetAllAmbient,
                        onFadeOutChange = viewModel::setFadeOutSeconds,
                        onFadeInChange = viewModel::setFadeInSeconds,
                        modifier = contentModifier
                    )
                }

                AppDestination.MOOD -> MoodScreen(
                    allTracks = libraryState.allTracks,
                    trackMoods = libraryState.trackMoods,
                    recentCheckIns = libraryState.moodCheckIns,
                    onOpenDailyCheckIn = { showManualCheckIn = true },
                    onPlayMoodQueue = { mood ->
                        val queue = viewModel.buildQueueForMood(mood)
                        playAndOpenPlayer(queue, 0)
                    },
                    onPlayTracks = playAndOpenPlayer,
                    onOpenMoodTagger = { trackForMoodTagger = it },
                    modifier = contentModifier
                )

                AppDestination.GAMES -> GamesScreen(
                    currentMood = currentUserMood,
                    targetFps = preferences.gameTargetFps,
                    qualityMode = preferences.gameQualityMode,
                    highScores = preferences.gameHighScores,
                    onLaunchExperience = { exp -> activeGameExperience = exp },
                    onOpenPerformanceSettings = {
                        activeGameExperience = null
                        currentTab = AppDestination.SETTINGS
                    },
                    modifier = contentModifier
                )

                AppDestination.STATS -> StatsScreen(
                    allHistory = libraryState.allPlayHistory,
                    allTracks = libraryState.allTracks,
                    trackMoods = libraryState.trackMoods,
                    moodCheckIns = libraryState.moodCheckIns,
                    titleDisplayMode = preferences.trackTitleDisplayMode,
                    onPlayTracks = playAndOpenPlayer,
                    onOpenTrackInfo = { trackForInfoDialogId = it.id },
                    onOpenMoodTagger = { trackForMoodTagger = it },
                    onOpenAddToPlaylist = { trackForAddToPlaylist = it },
                    onBatchAddToPlaylist = { if (it.isNotEmpty()) batchTracksForPlaylist = it },
                    onBatchTagMood = { if (it.isNotEmpty()) batchTracksForMood = it },
                    onBatchAddToQueue = onBatchAddToQueueWithToast,
                    onBatchMarkFavorites = onBatchMarkFavoritesWithToast,
                    modifier = contentModifier
                )

                AppDestination.SETTINGS -> SettingsScreen(
                    preferences = preferences,
                    hasRecordAudioPermission = hasRecordAudioPermission,
                    onSelectThemeMode = viewModel::setThemeMode,
                    onToggleDynamicColors = viewModel::setUseDynamicAlbumColors,
                    onSelectAccentColor = viewModel::setAccentColor,
                    onToggleDailyCheckIn = viewModel::setDailyCheckInEnabled,
                    onToggleLockScreenPicker = viewModel::setLockScreenPickerEnabled,
                    onToggleLockScreenAutoOpen = viewModel::setLockScreenAutoOpenOnScreenOn,
                    onSelectGameFps = viewModel::setGameTargetFps,
                    onSelectGameQuality = viewModel::setGameQualityMode,
                    onSelectVisualizerStyle = viewModel::setVisualizerStyle,
                    onToggleVisualizerReactiveAudio = viewModel::setVisualizerReactiveAudio,
                    onSelectTrackTitleDisplayMode = viewModel::setTrackTitleDisplayMode,
                    onRequestRecordAudioPermission = onRequestRecordAudioPermission,
                    onExportBackup = onExportBackup,
                    onImportBackup = onImportBackup,
                    onPickLyricsFolder = onPickLyricsFolder,
                    modifier = contentModifier
                )
            }
        }

        // Floating MiniPlayer + iOS Floating Pill Dock Overlay
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 10.dp)
                .zIndex(10f)
        ) {
            AnimatedVisibility(
                visible = showFloatingMiniPlayer,
                enter = slideInVertically(animationSpec = MotionTokens.SheetSpring) { it / 2 } + fadeIn(tween(180)),
                exit = slideOutVertically(animationSpec = MotionTokens.SheetSpring) { it / 2 } + fadeOut(tween(140))
            ) {
                Column {
                    MiniPlayer(
                        playbackState = playbackState,
                        onExpand = { isPlayerExpanded = true },
                        onTogglePlayPause = { viewModel.playerController.togglePlayPause() },
                        onSkipNext = { viewModel.playerController.skipNext() }
                    )
                    Spacer(Modifier.height(8.dp))
                }
            }

            FloatingPillDock(
                currentTab = currentTab,
                onSelectTab = { currentTab = it }
            )
        }

        // Full-screen on-demand WebView Host (destroyed immediately on close or leaving Games tab)
        val runningGame = activeGameExperience
        if (runningGame != null) {
            val systemDark = isSystemInDarkTheme()
            val isDark = when (preferences.themeMode) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK, ThemeMode.AMOLED -> true
                ThemeMode.SYSTEM -> systemDark
            }
            val effectiveAccentArgb = if (preferences.useDynamicAlbumColors && extractedPalette != null) {
                extractedPalette!!.accent.toArgb().toLong()
            } else {
                preferences.accentColorArgb
            }
            val audioVol = remember(playbackState.currentTrack?.id, playbackState.isPlaying) {
                val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                if (am != null) {
                    val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                    am.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max.toFloat()
                } else {
                    1.0f
                }
            }
            val bridgeState = GameBridgeState(
                fpsLimit = preferences.gameTargetFps,
                graphicsQuality = preferences.gameQualityMode.name,
                currentMood = currentUserMood?.key ?: MoodCategory.RELAXADO.key,
                accentColorHex = GameBridgeState.argbToHex(effectiveAccentArgb),
                isDarkTheme = isDark,
                trackTitle = playbackState.currentTrack?.title.orEmpty(),
                trackArtist = playbackState.currentTrack?.artist.orEmpty(),
                isPlaying = playbackState.isPlaying,
                audioVolume = audioVol,
                highScore = preferences.gameHighScores[runningGame.id] ?: 0,
                safeTopDp = safeTopDp
            )
            GameWebViewHost(
                experience = runningGame,
                bridgeState = bridgeState,
                onTogglePlayPause = { viewModel.playerController.togglePlayPause() },
                onSkipNext = { viewModel.playerController.skipNext() },
                onSkipPrevious = { viewModel.playerController.skipPrevious() },
                onSaveHighScore = viewModel::saveGameHighScore,
                onClose = { activeGameExperience = null },
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(18f)
            )
        }

        // Full-screen 100% opaque Player overlay with iOS spring entrance & swipe-down dismiss
        AnimatedVisibility(
            visible = isPlayerExpanded && playbackState.currentTrack != null,
            enter = slideInVertically(animationSpec = MotionTokens.SheetSpring) { it } +
                fadeIn(animationSpec = tween(190)) +
                scaleIn(initialScale = 0.96f, animationSpec = MotionTokens.FloatSheetSpring),
            exit = slideOutVertically(animationSpec = MotionTokens.SheetSpring) { it } +
                fadeOut(animationSpec = tween(160)),
            modifier = Modifier
                .fillMaxSize()
                .zIndex(20f)
        ) {
            val currentTrack = playbackState.currentTrack
            val currentId = currentTrack?.id
            val currentAuto = currentId?.let { speedAutomations[it] }
            PlayerScreen(
                playbackState = playbackState,
                paletteTintColor = extractedPalette?.backgroundTint,
                isFavorite = currentId != null && currentId in libraryState.favoriteIds,
                trackMoods = currentId?.let { libraryState.trackMoods[it] }.orEmpty(),
                hasActiveDsp = hasActiveDsp,
                hasSpeedAutomation = currentAuto?.enabled == true && currentAuto.segments.isNotEmpty(),
                hasLyricsFolderPermission = !preferences.lyricsTreeUri.isNullOrBlank(),
                visualizerStyle = preferences.visualizerStyle,
                visualizerReactiveAudio = preferences.visualizerReactiveAudio,
                hasRecordAudioPermission = hasRecordAudioPermission,
                audioSessionId = audioSessionId,
                playbackSpeed = dspState.speed,
                targetFps = preferences.gameTargetFps,
                onSelectVisualizerStyle = viewModel::setVisualizerStyle,
                onToggleVisualizerReactiveAudio = viewModel::setVisualizerReactiveAudio,
                onRequestRecordAudioPermission = onRequestRecordAudioPermission,
                onCollapse = { isPlayerExpanded = false },
                onTogglePlayPause = { viewModel.playerController.togglePlayPause() },
                onSkipNext = { viewModel.playerController.skipNext() },
                onSkipPrevious = { viewModel.playerController.skipPrevious() },
                onSeekTo = { viewModel.playerController.seekTo(it) },
                onToggleShuffle = { viewModel.playerController.toggleShuffle() },
                onCycleRepeat = { viewModel.playerController.cycleRepeatMode() },
                onToggleFavorite = viewModel::toggleFavorite,
                onOpenTrackInfo = { trackForInfoDialogId = it.id },
                onOpenMoodTagger = { trackForMoodTagger = it },
                onOpenAddToPlaylist = { trackForAddToPlaylist = it },
                onOpenSpeedAutomation = { trackForSpeedAutomation = it },
                onOpenExportTrack = { target ->
                    exportRequest = ExportDialogRequest(
                        track = target,
                        seed = ExportPresetSeed.fromDspState(dspState),
                        speedAutomation = speedAutomations[target.id]
                    )
                },
                onSetLoopA = { viewModel.playerController.setLoopPointA() },
                onSetLoopB = { viewModel.playerController.setLoopPointB() },
                onClearLoopAB = { viewModel.playerController.clearLoopAB() },
                onStartSleepTimer = { viewModel.playerController.startSleepTimer(it) },
                onStartSleepTimerEndOfTrack = { viewModel.playerController.startSleepTimerEndOfTrack() },
                onCancelSleepTimer = { viewModel.playerController.cancelSleepTimer() },
                onPlayQueueIndex = { viewModel.playerController.playTrackAtQueueIndex(it) },
                onMoveQueueItem = { from, to -> viewModel.playerController.moveQueueItem(from, to) },
                onRemoveFromQueue = { viewModel.playerController.removeFromQueue(it) },
                onPickLyricsFolder = onPickLyricsFolder,
                onNavigateToLab = {
                    isPlayerExpanded = false
                    currentTab = AppDestination.LAB
                }
            )
        }
        }
    }

    // Shared Full Track Info & Local Room Tag Editor Modal
    trackForInfoDialogId?.let { targetId ->
        val resolvedTrack = libraryState.allTracks.firstOrNull { it.id == targetId }
            ?: playbackState.currentTrack?.takeIf { it.id == targetId }
        if (resolvedTrack != null) {
            FullTrackInfoDialog(
                track = resolvedTrack,
                trackMeta = libraryState.trackMetaMap[targetId],
                overrideEntity = libraryState.trackOverrides[targetId],
                onSaveTagOverride = viewModel::saveTrackMetadataOverride,
                onClearTrackHistory = viewModel::clearTrackPlayHistory,
                onDismiss = { trackForInfoDialogId = null }
            )
        }
    }

    // Shared Track Mood Tagger Dialog
    trackForMoodTagger?.let { targetTrack ->
        TrackMoodTagDialog(
            track = targetTrack,
            selectedMoods = libraryState.trackMoods[targetTrack.id].orEmpty(),
            onToggleMood = { mood -> viewModel.toggleTrackMood(targetTrack.id, mood) },
            onDismiss = { trackForMoodTagger = null }
        )
    }

    // Shared Add to Playlist Dialog (also includes quick Mood chips!)
    trackForAddToPlaylist?.let { targetTrack ->
        AddToPlaylistDialog(
            track = targetTrack,
            playlists = libraryState.playlists,
            trackMoods = libraryState.trackMoods[targetTrack.id].orEmpty(),
            onToggleMood = { mood -> viewModel.toggleTrackMood(targetTrack.id, mood) },
            onDismiss = { trackForAddToPlaylist = null },
            onSelectPlaylist = { playlistId ->
                viewModel.addTrackToPlaylist(playlistId, targetTrack.id)
                trackForAddToPlaylist = null
            },
            onCreateNew = {
                showCreatePlaylistForTrack = true
            }
        )
    }

    // Multi-Select Batch Add to Playlist Dialog
    batchTracksForPlaylist?.let { tracks ->
        BatchAddToPlaylistDialog(
            selectedCount = tracks.size,
            playlists = libraryState.playlists,
            onSelectPlaylist = { playlistId ->
                viewModel.addTracksToPlaylistBatch(playlistId, tracks.map { it.id })
                Toast.makeText(
                    context,
                    "${tracks.size} música(s) adicionada(s) à playlist",
                    Toast.LENGTH_SHORT
                ).show()
                batchTracksForPlaylist = null
            },
            onCreateNewPlaylist = {
                showCreatePlaylistForTrack = true
            },
            onDismiss = { batchTracksForPlaylist = null }
        )
    }

    // Multi-Select Batch Mood Tag Dialog
    batchTracksForMood?.let { tracks ->
        BatchMoodTagDialog(
            selectedCount = tracks.size,
            onSelectMood = { mood ->
                viewModel.tagTracksMoodBatch(tracks.map { it.id }, mood)
                Toast.makeText(
                    context,
                    "${tracks.size} música(s) etiquetada(s) como ${mood.label}",
                    Toast.LENGTH_SHORT
                ).show()
                batchTracksForMood = null
            },
            onDismiss = { batchTracksForMood = null }
        )
    }

    if (showCreatePlaylistForTrack) {
        PlaylistNameDialog(
            dialogTitle = "Nova playlist",
            initialName = "",
            confirmLabel = "Criar",
            onDismiss = { showCreatePlaylistForTrack = false },
            onConfirm = { name ->
                viewModel.createPlaylist(name)
                showCreatePlaylistForTrack = false
            }
        )
    }

    // Offline Modified Track Exporter Dialog
    exportRequest?.let { req ->
        ExportTrackDialog(
            track = req.track,
            seed = req.seed,
            speedAutomation = req.speedAutomation,
            onExportFinished = { viewModel.scanLibrary() },
            onPlayExportedUri = { uri, title ->
                exportRequest = null
                viewModel.rescanAndPlayExportedUri(uri, title)
                isPlayerExpanded = true
            },
            onDismiss = { exportRequest = null }
        )
    }

    // Speed & Pitch Automation Timeline Editor Dialog
    trackForSpeedAutomation?.let { targetTrack ->
        SpeedAutomationDialog(
            track = targetTrack,
            existing = speedAutomations[targetTrack.id],
            onSave = { automation ->
                viewModel.saveSpeedAutomation(automation)
                Toast.makeText(context, "Timeline de velocidade salva", Toast.LENGTH_SHORT).show()
                trackForSpeedAutomation = null
            },
            onExportWithAutomation = { automation ->
                viewModel.saveSpeedAutomation(automation)
                trackForSpeedAutomation = null
                exportRequest = ExportDialogRequest(
                    track = targetTrack,
                    seed = ExportPresetSeed.fromDspState(dspState),
                    speedAutomation = automation
                )
            },
            onDismiss = { trackForSpeedAutomation = null }
        )
    }

    // Offline Remix Studio Dialog (Join 2+ Tracks)
    if (showRemixStudio) {
        RemixStudioDialog(
            allTracks = libraryState.allTracks,
            onPauseMainPlayer = {
                if (playbackState.isPlaying) {
                    viewModel.playerController.togglePlayPause()
                }
            },
            onExportFinished = { viewModel.scanLibrary() },
            onPlayExportedUri = { uri, title ->
                showRemixStudio = false
                viewModel.rescanAndPlayExportedUri(uri, title)
                isPlayerExpanded = true
            },
            onDismiss = { showRemixStudio = false }
        )
    }

    // Daily Check-in Modal (first launch of the day or triggered manually from Mood tab)
    val showCheckInModal = showManualCheckIn ||
        (hasAudioPermission && libraryState.allTracks.isNotEmpty() && shouldPromptDailyCheckIn)

    if (showCheckInModal) {
        DailyCheckInDialog(
            onSelectMood = { mood ->
                showManualCheckIn = false
                val queue = viewModel.recordDailyCheckIn(mood)
                playAndOpenPlayer(queue, 0)
            },
            onPlayBalancedMix = {
                showManualCheckIn = false
                viewModel.dismissDailyCheckInForToday()
                val queue = viewModel.buildBalancedMixQueue()
                playAndOpenPlayer(queue, 0)
            },
            onOpenEmotionalMap = {
                showManualCheckIn = false
                viewModel.dismissDailyCheckInForToday()
                isPlayerExpanded = false
                currentTab = AppDestination.MOOD
            },
            onDismissForToday = {
                showManualCheckIn = false
                viewModel.dismissDailyCheckInForToday()
            }
        )
    }
}

/**
 * Centered iOS Floating Pill Navigation Dock with a single spring-sliding pill indicator
 * measured via BoxWithConstraints across the 6 slots.
 */
@Composable
private fun FloatingPillDock(
    currentTab: AppDestination,
    onSelectTab: (AppDestination) -> Unit
) {
    val isLight = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val dockShape = RoundedCornerShape(32.dp)
    val dockBg = if (isLight) {
        Color.White.copy(alpha = 0.93f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.93f)
    }
    val indicatorColor by animateColorAsState(
        targetValue = if (isLight) {
            Color(0xFF14161F)
        } else {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
        },
        animationSpec = tween(200),
        label = "dockIndicatorColor"
    )
    val destinations = AppDestination.entries

    Surface(
        shape = dockShape,
        color = dockBg,
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isLight) 0.85f else 0.72f)
        ),
        shadowElevation = if (isLight) 10.dp else 8.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 7.dp)
        ) {
            val slotWidth = maxWidth / destinations.size
            val pillWidth = (slotWidth - 4.dp).coerceIn(36.dp, 46.dp)
            val indicatorOffset by animateDpAsState(
                targetValue = slotWidth * currentTab.ordinal + (slotWidth - pillWidth) / 2,
                animationSpec = MotionTokens.DockIndicatorSpring,
                label = "dockSlidingPillOffset"
            )

            // Single sliding pill indicator gliding behind the 6 tab icons
            Box(
                modifier = Modifier
                    .padding(top = 2.dp)
                    .offset(x = indicatorOffset)
                    .size(width = pillWidth, height = 30.dp)
                    .clip(CircleShape)
                    .background(indicatorColor)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                destinations.forEach { dest ->
                    val selected = currentTab == dest
                    val interactionSource = remember { MutableInteractionSource() }
                    val iconScale by animateFloatAsState(
                        targetValue = if (selected) 1.08f else 1.0f,
                        animationSpec = MotionTokens.MicroSpring,
                        label = "dockIconScale"
                    )
                    val iconTint by animateColorAsState(
                        targetValue = when {
                            selected && isLight -> Color.White
                            selected && !isLight -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = tween(190),
                        label = "dockIconTint"
                    )
                    val labelColor by animateColorAsState(
                        targetValue = when {
                            selected && isLight -> Color(0xFF14161F)
                            selected && !isLight -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = tween(190),
                        label = "dockLabelColor"
                    )

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .iosPressScale(interactionSource, pressedScale = 0.92f)
                            .clip(RoundedCornerShape(22.dp))
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                                onClick = { onSelectTab(dest) }
                            )
                            .padding(vertical = 2.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(width = pillWidth, height = 30.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = dest.icon,
                                contentDescription = dest.label,
                                tint = iconTint,
                                modifier = Modifier
                                    .size(20.dp)
                                    .graphicsLayer {
                                        scaleX = iconScale
                                        scaleY = iconScale
                                    }
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = dest.label,
                            fontSize = 9.5.sp,
                            lineHeight = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = labelColor,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip
                        )
                    }
                }
            }
        }
    }
}
