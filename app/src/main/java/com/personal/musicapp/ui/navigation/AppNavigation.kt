package com.personal.musicapp.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personal.musicapp.ui.MainViewModel
import com.personal.musicapp.ui.games.GamesScreen
import com.personal.musicapp.ui.lab.LabScreen
import com.personal.musicapp.ui.library.LibraryScreen
import com.personal.musicapp.ui.mood.MoodScreen
import com.personal.musicapp.ui.player.PlayerScreen
import com.personal.musicapp.ui.settings.SettingsScreen
import com.personal.musicapp.ui.stats.StatsScreen

private enum class AppDestination(
    val label: String,
    val icon: ImageVector
) {
    LIBRARY("Biblioteca", Icons.Rounded.LibraryMusic),
    LAB("Lab", Icons.Rounded.GraphicEq),
    MOOD("Humor", Icons.Rounded.Mood),
    GAMES("Jogos", Icons.Rounded.SportsEsports),
    STATS("Stats", Icons.Rounded.BarChart),
    SETTINGS("Ajustes", Icons.Rounded.Settings)
}

@Composable
fun AppNavigation(
    viewModel: MainViewModel,
    hasAudioPermission: Boolean,
    onRequestPermission: () -> Unit,
    onPickLyricsFolder: () -> Unit
) {
    val libraryState by viewModel.libraryState.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val preferences by viewModel.userPreferences.collectAsStateWithLifecycle()
    val extractedPalette by viewModel.extractedPalette.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(AppDestination.LIBRARY) }
    var isPlayerExpanded by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = isPlayerExpanded) {
        isPlayerExpanded = false
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                Column {
                    if (playbackState.currentTrack != null) {
                        MiniPlayer(
                            playbackState = playbackState,
                            onExpand = { isPlayerExpanded = true },
                            onTogglePlayPause = { viewModel.playerController.togglePlayPause() },
                            onSkipNext = { viewModel.playerController.skipNext() }
                        )
                    }

                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        AppDestination.entries.forEach { dest ->
                            NavigationBarItem(
                                selected = currentTab == dest,
                                onClick = { currentTab = dest },
                                icon = {
                                    Icon(
                                        imageVector = dest.icon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = dest.label,
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                alwaysShowLabel = true
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            val contentModifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)

            when (currentTab) {
                AppDestination.LIBRARY -> LibraryScreen(
                    libraryState = libraryState,
                    currentTrackId = playbackState.currentTrack?.id,
                    hasAudioPermission = hasAudioPermission,
                    onRequestPermission = onRequestPermission,
                    onRescan = viewModel::scanLibrary,
                    onSearchChange = viewModel::updateSearchQuery,
                    onPlayQueue = viewModel::playTracks,
                    onToggleFavorite = viewModel::toggleFavorite,
                    onCreatePlaylist = viewModel::createPlaylist,
                    onRenamePlaylist = viewModel::renamePlaylist,
                    onDeletePlaylist = viewModel::deletePlaylist,
                    onAddTrackToPlaylist = viewModel::addTrackToPlaylist,
                    onRemoveTrackFromPlaylist = viewModel::removeTrackFromPlaylist,
                    modifier = contentModifier
                )

                AppDestination.LAB -> LabScreen(modifier = contentModifier)

                AppDestination.MOOD -> MoodScreen(modifier = contentModifier)

                AppDestination.GAMES -> GamesScreen(
                    targetFps = preferences.gameTargetFps,
                    modifier = contentModifier
                )

                AppDestination.STATS -> StatsScreen(
                    totalPlays = libraryState.totalPlays,
                    recentHistory = libraryState.recentHistory,
                    modifier = contentModifier
                )

                AppDestination.SETTINGS -> SettingsScreen(
                    preferences = preferences,
                    onSelectThemeMode = viewModel::setThemeMode,
                    onToggleDynamicColors = viewModel::setUseDynamicAlbumColors,
                    onSelectAccentColor = viewModel::setAccentColor,
                    onToggleDailyCheckIn = viewModel::setDailyCheckInEnabled,
                    onSelectGameFps = viewModel::setGameTargetFps,
                    onPickLyricsFolder = onPickLyricsFolder,
                    modifier = contentModifier
                )
            }
        }

        AnimatedVisibility(
            visible = isPlayerExpanded && playbackState.currentTrack != null,
            enter = slideInVertically(initialOffsetY = { it }),
            exit = slideOutVertically(targetOffsetY = { it })
        ) {
            val currentId = playbackState.currentTrack?.id
            PlayerScreen(
                playbackState = playbackState,
                paletteTintColor = extractedPalette?.backgroundTint,
                isFavorite = currentId != null && currentId in libraryState.favoriteIds,
                hasLyricsFolderPermission = !preferences.lyricsTreeUri.isNullOrBlank(),
                onCollapse = { isPlayerExpanded = false },
                onTogglePlayPause = { viewModel.playerController.togglePlayPause() },
                onSkipNext = { viewModel.playerController.skipNext() },
                onSkipPrevious = { viewModel.playerController.skipPrevious() },
                onSeekTo = { viewModel.playerController.seekTo(it) },
                onToggleShuffle = { viewModel.playerController.toggleShuffle() },
                onCycleRepeat = { viewModel.playerController.cycleRepeatMode() },
                onToggleFavorite = viewModel::toggleFavorite,
                onSetLoopA = { viewModel.playerController.setLoopPointA() },
                onSetLoopB = { viewModel.playerController.setLoopPointB() },
                onClearLoopAB = { viewModel.playerController.clearLoopAB() },
                onStartSleepTimer = { viewModel.playerController.startSleepTimer(it) },
                onStartSleepTimerEndOfTrack = { viewModel.playerController.startSleepTimerEndOfTrack() },
                onCancelSleepTimer = { viewModel.playerController.cancelSleepTimer() },
                onPlayQueueIndex = { viewModel.playerController.playTrackAtQueueIndex(it) },
                onMoveQueueItem = { from, to -> viewModel.playerController.moveQueueItem(from, to) },
                onRemoveFromQueue = { viewModel.playerController.removeFromQueue(it) },
                onPickLyricsFolder = onPickLyricsFolder
            )
        }
    }
}
