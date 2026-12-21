package com.personal.musicapp.ui.library

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personal.musicapp.data.model.MoodCategory
import com.personal.musicapp.data.model.SmartPlaylistDefinition
import com.personal.musicapp.data.model.SmartPlaylistWithTracks
import com.personal.musicapp.data.model.Track
import com.personal.musicapp.data.model.TrackSortOrder
import com.personal.musicapp.data.prefs.TrackTitleDisplayMode
import com.personal.musicapp.ui.LibraryUiState
import com.personal.musicapp.ui.PlaylistWithTracks
import com.personal.musicapp.ui.components.ArtworkImage
import com.personal.musicapp.ui.components.BentoCard
import com.personal.musicapp.ui.components.MultiSelectActionBar
import com.personal.musicapp.ui.components.TrackTitleText
import com.personal.musicapp.ui.components.formatDuration

private enum class LibraryTab(val label: String) {
    TRACKS("Músicas"),
    FOLDERS("Pastas"),
    ALBUMS("Álbuns"),
    ARTISTS("Artistas"),
    PLAYLISTS("Playlists")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    libraryState: LibraryUiState,
    currentTrackId: Long?,
    hasAudioPermission: Boolean,
    onRequestPermission: () -> Unit,
    onRescan: () -> Unit,
    onSearchChange: (String) -> Unit,
    onSelectSortOrder: (TrackSortOrder) -> Unit,
    onPlayQueue: (List<Track>, Int) -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onOpenTrackInfo: (Track) -> Unit,
    onOpenMoodTagger: (Track) -> Unit,
    onOpenAddToPlaylist: (Track) -> Unit,
    onBatchAddToPlaylist: (List<Track>) -> Unit,
    onBatchTagMood: (List<Track>) -> Unit,
    onBatchAddToQueue: (List<Track>) -> Unit,
    onBatchMarkFavorites: (List<Track>) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onRenamePlaylist: (Long, String) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onRemoveTrackFromPlaylist: (Long, Long) -> Unit,
    onSaveSmartPlaylist: (SmartPlaylistDefinition) -> Unit = {},
    onDeleteSmartPlaylist: (String) -> Unit = {},
    onToggleHideSmartPlaylist: (String) -> Unit = {},
    onRestoreDefaultSmartPlaylists: () -> Unit = {},
    currentUserMood: MoodCategory? = null,
    titleDisplayMode: TrackTitleDisplayMode = TrackTitleDisplayMode.EXPANDED,
    onSelectTitleDisplayMode: (TrackTitleDisplayMode) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedTab by rememberSaveable { mutableStateOf(LibraryTab.TRACKS) }
    var onlyFavorites by rememberSaveable { mutableStateOf(false) }

    // Drill-down states for Folders, Albums, Artists, and Playlists
    var selectedFolderPath by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedAlbumId by rememberSaveable { mutableStateOf<Long?>(null) }
    var selectedArtistName by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedPlaylistId by rememberSaveable { mutableStateOf<Long?>(null) }
    var selectedSmartPlaylistId by rememberSaveable { mutableStateOf<String?>(null) }

    // Dialog & Sheet states
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var playlistPendingRename by remember { mutableStateOf<PlaylistWithTracks?>(null) }
    var showSmartEditor by remember { mutableStateOf(false) }
    var editingSmartPlaylist by remember { mutableStateOf<SmartPlaylistDefinition?>(null) }
    var showSortSheet by remember { mutableStateOf(false) }

    // Multi-select state for TRACKS tab
    var tracksSelectionMode by remember { mutableStateOf(false) }
    var selectedTrackIds by remember { mutableStateOf<Set<Long>>(emptySet()) }

    if (!hasAudioPermission) {
        PermissionRequestView(
            onRequestPermission = onRequestPermission,
            modifier = modifier
        )
        return
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Header + Circular Bento Sort & Rescan buttons
        val totalTrackCount = libraryState.allTracks.size
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Biblioteca",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "${if (totalTrackCount == 1) "1 faixa" else "$totalTrackCount faixas"} · ${libraryState.sortOrder.label}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (libraryState.isScanning) {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .size(20.dp)
                            .padding(end = 2.dp),
                        strokeWidth = 2.dp
                    )
                }
                com.personal.musicapp.ui.components.BentoCircleIconButton(
                    icon = Icons.AutoMirrored.Rounded.Sort,
                    contentDescription = "Ordenar faixas",
                    tint = MaterialTheme.colorScheme.primary,
                    onClick = { showSortSheet = true }
                )
                com.personal.musicapp.ui.components.BentoCircleIconButton(
                    icon = Icons.Rounded.Refresh,
                    contentDescription = "Reescanear músicas",
                    onClick = onRescan
                )
            }
        }

        OutlinedTextField(
            value = libraryState.searchQuery,
            onValueChange = onSearchChange,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            placeholder = { Text("Buscar faixas, artistas, álbuns ou pastas…") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (libraryState.searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(Icons.Rounded.Clear, contentDescription = "Limpar busca")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(18.dp)
        )

        Spacer(modifier = Modifier.height(10.dp))

        // 5 Library Sub-tabs (High-Contrast Bento Pill Chips)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(LibraryTab.entries) { tab ->
                com.personal.musicapp.ui.components.BentoPillChip(
                    label = tab.label,
                    selected = selectedTab == tab,
                    onClick = {
                        selectedTab = tab
                        selectedFolderPath = null
                        selectedAlbumId = null
                        selectedArtistName = null
                        selectedPlaylistId = null
                        tracksSelectionMode = false
                        selectedTrackIds = emptySet()
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Content area
        when (selectedTab) {
            LibraryTab.TRACKS -> {
                val displayTracks = remember(libraryState.filteredTracks, libraryState.favoriteIds, onlyFavorites) {
                    if (onlyFavorites) {
                        libraryState.filteredTracks.filter { it.id in libraryState.favoriteIds }
                    } else {
                        libraryState.filteredTracks
                    }
                }

                if (tracksSelectionMode) {
                    val visibleIds = remember(displayTracks) { displayTracks.map { it.id }.toSet() }
                    val effectiveSelected = displayTracks.filter { it.id in selectedTrackIds }
                    MultiSelectActionBar(
                        selectedCount = effectiveSelected.size,
                        allVisibleSelected = visibleIds.isNotEmpty() && visibleIds.all { it in selectedTrackIds },
                        onClose = {
                            tracksSelectionMode = false
                            selectedTrackIds = emptySet()
                        },
                        onToggleSelectAll = {
                            selectedTrackIds = if (visibleIds.all { it in selectedTrackIds }) {
                                selectedTrackIds - visibleIds
                            } else {
                                selectedTrackIds + visibleIds
                            }
                        },
                        onAddToPlaylist = {
                            onBatchAddToPlaylist(effectiveSelected)
                            tracksSelectionMode = false
                            selectedTrackIds = emptySet()
                        },
                        onTagMood = {
                            onBatchTagMood(effectiveSelected)
                            tracksSelectionMode = false
                            selectedTrackIds = emptySet()
                        },
                        onAddToQueue = {
                            onBatchAddToQueue(effectiveSelected)
                            tracksSelectionMode = false
                            selectedTrackIds = emptySet()
                        },
                        onPlaySelection = {
                            if (effectiveSelected.isNotEmpty()) {
                                onPlayQueue(effectiveSelected, 0)
                            }
                            tracksSelectionMode = false
                            selectedTrackIds = emptySet()
                        },
                        onMarkFavorites = {
                            onBatchMarkFavorites(effectiveSelected)
                            tracksSelectionMode = false
                            selectedTrackIds = emptySet()
                        }
                    )
                } else {
                    // Quick action bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilledTonalButton(
                            onClick = {
                                if (displayTracks.isNotEmpty()) {
                                    onPlayQueue(displayTracks.shuffled(), 0)
                                }
                            },
                            enabled = displayTracks.isNotEmpty(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Aleatório")
                        }

                        FilterChip(
                            selected = onlyFavorites,
                            onClick = { onlyFavorites = !onlyFavorites },
                            label = { Text("Favoritas (${libraryState.favoriteIds.size})") },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (onlyFavorites) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )

                        Spacer(Modifier.weight(1f))

                        if (displayTracks.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    tracksSelectionMode = true
                                    selectedTrackIds = emptySet()
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Checklist,
                                    contentDescription = "Selecionar músicas",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                TrackListContent(
                    tracks = displayTracks,
                    currentTrackId = currentTrackId,
                    favoriteIds = libraryState.favoriteIds,
                    titleDisplayMode = titleDisplayMode,
                    trackMoods = libraryState.trackMoods,
                    emptyText = if (onlyFavorites) {
                        "Nenhuma música favorita ainda."
                    } else {
                        "Nenhuma música encontrada no dispositivo."
                    },
                    selectionMode = tracksSelectionMode,
                    selectedTrackIds = selectedTrackIds,
                    onToggleSelect = { id ->
                        selectedTrackIds = if (id in selectedTrackIds) {
                            selectedTrackIds - id
                        } else {
                            selectedTrackIds + id
                        }
                    },
                    onLongPressTrack = { id ->
                        tracksSelectionMode = true
                        selectedTrackIds = selectedTrackIds + id
                    },
                    onPlayAt = { idx -> onPlayQueue(displayTracks, idx) },
                    onToggleFavorite = onToggleFavorite,
                    onOpenTrackInfo = onOpenTrackInfo,
                    onOpenMoodTagger = onOpenMoodTagger,
                    onAddToPlaylist = onOpenAddToPlaylist
                )
            }

            LibraryTab.FOLDERS -> {
                val activeFolder = libraryState.folders.firstOrNull { it.folderPath == selectedFolderPath }
                if (activeFolder != null) {
                    DrillDownTrackList(
                        title = activeFolder.folderName,
                        subtitle = "${activeFolder.tracks.size} faixas · ${activeFolder.folderPath}",
                        tracks = activeFolder.tracks,
                        currentTrackId = currentTrackId,
                        favoriteIds = libraryState.favoriteIds,
                    titleDisplayMode = titleDisplayMode,
                        trackMoods = libraryState.trackMoods,
                        onBack = { selectedFolderPath = null },
                        onOpenSort = { showSortSheet = true },
                        onPlayQueue = onPlayQueue,
                        onToggleFavorite = onToggleFavorite,
                        onOpenTrackInfo = onOpenTrackInfo,
                        onOpenMoodTagger = onOpenMoodTagger,
                        onAddToPlaylist = onOpenAddToPlaylist,
                        onBatchAddToPlaylist = onBatchAddToPlaylist,
                        onBatchTagMood = onBatchTagMood,
                        onBatchAddToQueue = onBatchAddToQueue,
                        onBatchMarkFavorites = onBatchMarkFavorites
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(libraryState.folders, key = { it.folderPath }) { folder ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedFolderPath = folder.folderPath }
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Folder,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(34.dp)
                                    )
                                    Spacer(Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = folder.folderName,
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${folder.tracks.size} músicas · ${folder.folderPath}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(onClick = { onPlayQueue(folder.tracks, 0) }) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Tocar pasta")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            LibraryTab.ALBUMS -> {
                val activeAlbum = libraryState.albums.firstOrNull { it.albumId == selectedAlbumId }
                if (activeAlbum != null) {
                    DrillDownTrackList(
                        title = activeAlbum.name,
                        subtitle = "${activeAlbum.artist} · ${activeAlbum.tracks.size} faixas",
                        tracks = activeAlbum.tracks,
                        currentTrackId = currentTrackId,
                        favoriteIds = libraryState.favoriteIds,
                    titleDisplayMode = titleDisplayMode,
                        trackMoods = libraryState.trackMoods,
                        onBack = { selectedAlbumId = null },
                        onOpenSort = { showSortSheet = true },
                        onPlayQueue = onPlayQueue,
                        onToggleFavorite = onToggleFavorite,
                        onOpenTrackInfo = onOpenTrackInfo,
                        onOpenMoodTagger = onOpenMoodTagger,
                        onAddToPlaylist = onOpenAddToPlaylist,
                        onBatchAddToPlaylist = onBatchAddToPlaylist,
                        onBatchTagMood = onBatchTagMood,
                        onBatchAddToQueue = onBatchAddToQueue,
                        onBatchMarkFavorites = onBatchMarkFavorites
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        contentPadding = PaddingValues(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(libraryState.albums, key = { it.albumId }) { album ->
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedAlbumId = album.albumId }
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    ArtworkImage(
                                        uri = album.albumArtUri,
                                        trackUri = album.tracks.firstOrNull()?.uri,
                                        contentDescription = album.name,
                                        cornerRadius = 12.dp,
                                        iconSize = 36.dp,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(1f)
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = album.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${album.artist} · ${album.tracks.size}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            LibraryTab.ARTISTS -> {
                val activeArtist = libraryState.artists.firstOrNull { it.name == selectedArtistName }
                if (activeArtist != null) {
                    DrillDownTrackList(
                        title = activeArtist.name,
                        subtitle = "${activeArtist.tracks.size} faixas",
                        tracks = activeArtist.tracks,
                        currentTrackId = currentTrackId,
                        favoriteIds = libraryState.favoriteIds,
                    titleDisplayMode = titleDisplayMode,
                        trackMoods = libraryState.trackMoods,
                        onBack = { selectedArtistName = null },
                        onOpenSort = { showSortSheet = true },
                        onPlayQueue = onPlayQueue,
                        onToggleFavorite = onToggleFavorite,
                        onOpenTrackInfo = onOpenTrackInfo,
                        onOpenMoodTagger = onOpenMoodTagger,
                        onAddToPlaylist = onOpenAddToPlaylist,
                        onBatchAddToPlaylist = onBatchAddToPlaylist,
                        onBatchTagMood = onBatchTagMood,
                        onBatchAddToQueue = onBatchAddToQueue,
                        onBatchMarkFavorites = onBatchMarkFavorites
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(libraryState.artists, key = { it.name }) { artist ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedArtistName = artist.name }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ArtworkImage(
                                        uri = artist.albumArtUri,
                                        trackUri = artist.tracks.firstOrNull()?.uri,
                                        contentDescription = artist.name,
                                        cornerRadius = 24.dp,
                                        modifier = Modifier.size(48.dp)
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = artist.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${artist.tracks.size} faixas",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Rounded.Person,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            LibraryTab.PLAYLISTS -> {
                val activeSmart = libraryState.smartPlaylists.firstOrNull { it.definition.id == selectedSmartPlaylistId }
                val activePlaylist = libraryState.playlists.firstOrNull { it.playlist.id == selectedPlaylistId }
                when {
                    activeSmart != null -> {
                        val countLabel = if (activeSmart.tracks.size == 1) "1 música" else "${activeSmart.tracks.size} músicas"
                        DrillDownTrackList(
                            title = activeSmart.definition.name,
                            subtitle = "$countLabel · ${activeSmart.definition.rule.summarize(currentUserMood?.label)}",
                            tracks = activeSmart.tracks,
                            currentTrackId = currentTrackId,
                            favoriteIds = libraryState.favoriteIds,
                    titleDisplayMode = titleDisplayMode,
                            trackMoods = libraryState.trackMoods,
                            onBack = { selectedSmartPlaylistId = null },
                            onOpenSort = { showSortSheet = true },
                            onPlayQueue = onPlayQueue,
                            onToggleFavorite = onToggleFavorite,
                            onOpenTrackInfo = onOpenTrackInfo,
                            onOpenMoodTagger = onOpenMoodTagger,
                            onAddToPlaylist = onOpenAddToPlaylist,
                            onBatchAddToPlaylist = onBatchAddToPlaylist,
                            onBatchTagMood = onBatchTagMood,
                            onBatchAddToQueue = onBatchAddToQueue,
                            onBatchMarkFavorites = onBatchMarkFavorites,
                            onRemoveFromCurrentPlaylist = null
                        )
                    }

                    activePlaylist != null -> {
                        val countLabel = if (activePlaylist.tracks.size == 1) "1 música" else "${activePlaylist.tracks.size} músicas"
                        DrillDownTrackList(
                            title = activePlaylist.playlist.name,
                            subtitle = "$countLabel na playlist",
                            tracks = activePlaylist.tracks,
                            currentTrackId = currentTrackId,
                            favoriteIds = libraryState.favoriteIds,
                    titleDisplayMode = titleDisplayMode,
                            trackMoods = libraryState.trackMoods,
                            onBack = { selectedPlaylistId = null },
                            onOpenSort = { showSortSheet = true },
                            onPlayQueue = onPlayQueue,
                            onToggleFavorite = onToggleFavorite,
                            onOpenTrackInfo = onOpenTrackInfo,
                            onOpenMoodTagger = onOpenMoodTagger,
                            onAddToPlaylist = onOpenAddToPlaylist,
                            onBatchAddToPlaylist = onBatchAddToPlaylist,
                            onBatchTagMood = onBatchTagMood,
                            onBatchAddToQueue = onBatchAddToQueue,
                            onBatchMarkFavorites = onBatchMarkFavorites,
                            onRemoveFromCurrentPlaylist = { track ->
                                onRemoveTrackFromPlaylist(activePlaylist.playlist.id, track.id)
                            }
                        )
                    }

                    else -> {
                        val visibleSmart = libraryState.smartPlaylists.filter { !it.definition.isHidden }
                        val hasHiddenBuiltIn = libraryState.smartPlaylists.any { it.definition.isBuiltIn && it.definition.isHidden }

                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            // 1. Smart Playlists Pastel BentoCard
                            item(key = "smart_playlists_card") {
                                BentoCard(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
                                    contentPadding = 14.dp
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.AutoAwesome,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Text(
                                                text = "Playlists Inteligentes",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        FilledTonalButton(
                                            onClick = {
                                                editingSmartPlaylist = null
                                                showSmartEditor = true
                                            },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                        ) {
                                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Inteligente", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                        }
                                    }

                                    if (hasHiddenBuiltIn) {
                                        Spacer(Modifier.height(6.dp))
                                        TextButton(
                                            onClick = onRestoreDefaultSmartPlaylists,
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                        ) {
                                            Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Restaurar padrões", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }

                                    if (visibleSmart.isEmpty()) {
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            text = "Todas as playlists inteligentes estão ocultas. Toque em \"Restaurar padrões\" ou crie uma nova.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    } else {
                                        Spacer(Modifier.height(8.dp))
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            visibleSmart.forEach { smart ->
                                                SmartPlaylistRowItem(
                                                    item = smart,
                                                    currentMoodLabel = currentUserMood?.label,
                                                    onOpen = { selectedSmartPlaylistId = smart.definition.id },
                                                    onPlay = {
                                                        if (smart.tracks.isNotEmpty()) {
                                                            onPlayQueue(smart.tracks, 0)
                                                        }
                                                    },
                                                    onEdit = {
                                                        editingSmartPlaylist = smart.definition
                                                        showSmartEditor = true
                                                    },
                                                    onHideOrDelete = {
                                                        if (smart.definition.isBuiltIn) {
                                                            onToggleHideSmartPlaylist(smart.definition.id)
                                                        } else {
                                                            onDeleteSmartPlaylist(smart.definition.id)
                                                        }
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // 2. Manual Playlists Header
                            item(key = "manual_playlists_header") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Minhas Playlists",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    FilledTonalButton(
                                        onClick = { showCreatePlaylistDialog = true },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Nova playlist", maxLines = 1)
                                    }
                                }
                            }

                            if (libraryState.playlists.isEmpty()) {
                                item(key = "manual_playlists_empty") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 24.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "Crie sua primeira playlist offline.",
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            } else {
                                items(libraryState.playlists, key = { "manual_${it.playlist.id}" }) { item ->
                                    PlaylistRowItem(
                                        item = item,
                                        onOpen = { selectedPlaylistId = item.playlist.id },
                                        onPlay = {
                                            if (item.tracks.isNotEmpty()) {
                                                onPlayQueue(item.tracks, 0)
                                            }
                                        },
                                        onRename = { playlistPendingRename = item },
                                        onDelete = { onDeletePlaylist(item.playlist.id) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSortSheet) {
        ModalBottomSheet(onDismissRequest = { showSortSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Ordenar faixas automaticamente",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                TrackSortOrder.entries.forEach { order ->
                    val isSelected = libraryState.sortOrder == order
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onSelectSortOrder(order)
                                showSortSheet = false
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = order.label,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selecionado",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                Text(
                    text = "Exibição dos nomes das músicas",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TrackTitleDisplayMode.entries.forEach { mode ->
                        FilterChip(
                            selected = titleDisplayMode == mode,
                            onClick = { onSelectTitleDisplayMode(mode) },
                            label = { Text(mode.label, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }

    if (showSmartEditor) {
        SmartPlaylistEditorDialog(
            initial = editingSmartPlaylist,
            onSave = { updated ->
                onSaveSmartPlaylist(updated)
                showSmartEditor = false
                editingSmartPlaylist = null
            },
            onDismiss = {
                showSmartEditor = false
                editingSmartPlaylist = null
            }
        )
    }

    if (showCreatePlaylistDialog) {
        PlaylistNameDialog(
            dialogTitle = "Nova playlist",
            initialName = "",
            confirmLabel = "Criar",
            onDismiss = { showCreatePlaylistDialog = false },
            onConfirm = { name ->
                onCreatePlaylist(name)
                showCreatePlaylistDialog = false
            }
        )
    }

    playlistPendingRename?.let { targetPlaylist ->
        PlaylistNameDialog(
            dialogTitle = "Editar playlist",
            initialName = targetPlaylist.playlist.name,
            confirmLabel = "Salvar",
            onDismiss = { playlistPendingRename = null },
            onConfirm = { newName ->
                onRenamePlaylist(targetPlaylist.playlist.id, newName)
                playlistPendingRename = null
            }
        )
    }
}

@Composable
private fun DrillDownTrackList(
    title: String,
    subtitle: String,
    tracks: List<Track>,
    currentTrackId: Long?,
    favoriteIds: Set<Long>,
    titleDisplayMode: TrackTitleDisplayMode = TrackTitleDisplayMode.EXPANDED,
    trackMoods: Map<Long, Set<MoodCategory>>,
    onBack: () -> Unit,
    onOpenSort: () -> Unit,
    onPlayQueue: (List<Track>, Int) -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onOpenTrackInfo: (Track) -> Unit,
    onOpenMoodTagger: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onBatchAddToPlaylist: (List<Track>) -> Unit,
    onBatchTagMood: (List<Track>) -> Unit,
    onBatchAddToQueue: (List<Track>) -> Unit,
    onBatchMarkFavorites: (List<Track>) -> Unit,
    onRemoveFromCurrentPlaylist: ((Track) -> Unit)? = null
) {
    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }

    Column(modifier = Modifier.fillMaxSize()) {
        if (selectionMode) {
            val visibleIds = remember(tracks) { tracks.map { it.id }.toSet() }
            val effectiveSelected = tracks.filter { it.id in selectedIds }
            MultiSelectActionBar(
                selectedCount = effectiveSelected.size,
                allVisibleSelected = visibleIds.isNotEmpty() && visibleIds.all { it in selectedIds },
                onClose = {
                    selectionMode = false
                    selectedIds = emptySet()
                },
                onToggleSelectAll = {
                    selectedIds = if (visibleIds.all { it in selectedIds }) {
                        selectedIds - visibleIds
                    } else {
                        selectedIds + visibleIds
                    }
                },
                onAddToPlaylist = {
                    onBatchAddToPlaylist(effectiveSelected)
                    selectionMode = false
                    selectedIds = emptySet()
                },
                onTagMood = {
                    onBatchTagMood(effectiveSelected)
                    selectionMode = false
                    selectedIds = emptySet()
                },
                onAddToQueue = {
                    onBatchAddToQueue(effectiveSelected)
                    selectionMode = false
                    selectedIds = emptySet()
                },
                onPlaySelection = {
                    if (effectiveSelected.isNotEmpty()) {
                        onPlayQueue(effectiveSelected, 0)
                    }
                    selectionMode = false
                    selectedIds = emptySet()
                },
                onMarkFavorites = {
                    onBatchMarkFavorites(effectiveSelected)
                    selectionMode = false
                    selectedIds = emptySet()
                }
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (tracks.isNotEmpty()) {
                    IconButton(
                        onClick = {
                            selectionMode = true
                            selectedIds = emptySet()
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Checklist,
                            contentDescription = "Selecionar",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                IconButton(onClick = onOpenSort) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Sort,
                        contentDescription = "Ordenar",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                if (tracks.isNotEmpty()) {
                    FilledTonalButton(
                        onClick = { onPlayQueue(tracks, 0) },
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Tocar")
                    }
                }
            }
        }

        TrackListContent(
            tracks = tracks,
            currentTrackId = currentTrackId,
            favoriteIds = favoriteIds,
            titleDisplayMode = titleDisplayMode,
            trackMoods = trackMoods,
            emptyText = "Nenhuma faixa nesta lista.",
            selectionMode = selectionMode,
            selectedTrackIds = selectedIds,
            onToggleSelect = { id ->
                selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
            },
            onLongPressTrack = { id ->
                selectionMode = true
                selectedIds = selectedIds + id
            },
            onPlayAt = { idx -> onPlayQueue(tracks, idx) },
            onToggleFavorite = onToggleFavorite,
            onOpenTrackInfo = onOpenTrackInfo,
            onOpenMoodTagger = onOpenMoodTagger,
            onAddToPlaylist = onAddToPlaylist,
            onRemoveFromPlaylist = onRemoveFromCurrentPlaylist
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TrackListContent(
    tracks: List<Track>,
    currentTrackId: Long?,
    favoriteIds: Set<Long>,
    titleDisplayMode: TrackTitleDisplayMode = TrackTitleDisplayMode.EXPANDED,
    trackMoods: Map<Long, Set<MoodCategory>>,
    emptyText: String,
    selectionMode: Boolean = false,
    selectedTrackIds: Set<Long> = emptySet(),
    onToggleSelect: (Long) -> Unit = {},
    onLongPressTrack: (Long) -> Unit = {},
    onPlayAt: (Int) -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onOpenTrackInfo: (Track) -> Unit,
    onOpenMoodTagger: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onRemoveFromPlaylist: ((Track) -> Unit)? = null
) {
    if (tracks.isEmpty()) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = emptyText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(bottom = 16.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        itemsIndexed(tracks, key = { _, track -> track.id }) { index, track ->
            val isCurrent = track.id == currentTrackId
            val isFavorite = track.id in favoriteIds
            val isSelected = selectionMode && track.id in selectedTrackIds
            val moods = trackMoods[track.id].orEmpty()
            var menuExpanded by remember { mutableStateOf(false) }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                        else androidx.compose.ui.graphics.Color.Transparent
                    )
                    .combinedClickable(
                        onClick = {
                            if (selectionMode) onToggleSelect(track.id) else onPlayAt(index)
                        },
                        onLongClick = { onLongPressTrack(track.id) }
                    )
                    .padding(horizontal = 16.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (selectionMode) {
                    Checkbox(
                        checked = isSelected,
                        onCheckedChange = { onToggleSelect(track.id) }
                    )
                }
                ArtworkImage(
                    uri = track.albumArtUri,
                    trackUri = track.uri,
                    contentDescription = track.album,
                    cornerRadius = 10.dp,
                    modifier = Modifier.size(48.dp)
                )

                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    TrackTitleText(
                        text = track.title,
                        mode = titleDisplayMode,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                        color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Text(
                                text = track.formatLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                        if (moods.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(moods.first().color)
                            )
                        }
                        Text(
                            text = "${track.artist} · ${formatDuration(track.durationMs)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(onClick = { onToggleFavorite(track.id) }) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "Favoritar",
                        tint = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Opções",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Informações da música") },
                            leadingIcon = { Icon(Icons.Outlined.Info, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onOpenTrackInfo(track)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Etiquetar humor") },
                            leadingIcon = { Icon(Icons.Rounded.LocalOffer, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onOpenMoodTagger(track)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Adicionar à playlist") },
                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onAddToPlaylist(track)
                            }
                        )
                        if (onRemoveFromPlaylist != null) {
                            DropdownMenuItem(
                                text = { Text("Remover desta playlist") },
                                leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onRemoveFromPlaylist(track)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaylistRowItem(
    item: PlaylistWithTracks,
    onOpen: () -> Unit,
    onPlay: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    com.personal.musicapp.ui.components.BentoCard(
        cornerRadius = 22.dp,
        contentPadding = 12.dp,
        onClick = onOpen
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ArtworkImage(
                uri = item.tracks.firstOrNull()?.albumArtUri,
                trackUri = item.tracks.firstOrNull()?.uri,
                contentDescription = item.playlist.name,
                cornerRadius = 12.dp,
                modifier = Modifier.size(48.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.playlist.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val count = item.tracks.size
                Text(
                    text = if (count == 1) "1 música" else "$count músicas",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onPlay, enabled = item.tracks.isNotEmpty()) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = "Tocar playlist")
            }
            IconButton(onClick = onRename) {
                Icon(Icons.Rounded.Edit, contentDescription = "Editar playlist")
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Excluir playlist")
            }
        }
    }
}

@Composable
private fun PermissionRequestView(
    onRequestPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.LibraryMusic,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(56.dp)
            )
            Text(
                text = "Acesso às suas músicas locais",
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                text = "Este app funciona 100% offline. Conceda permissão de leitura de áudio (e notificações para controles de mídia) para listar MP3, FLAC, WAV, OGG e letras (.lrc).",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(onClick = onRequestPermission) {
                Text("Permitir leitura de áudio")
            }
            OutlinedButton(
                onClick = {
                    val intent = Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null)
                    )
                    context.startActivity(intent)
                }
            ) {
                Text("Abrir configurações do app")
            }
        }
    }
}

@Composable
fun PlaylistNameDialog(
    dialogTitle: String,
    initialName: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dialogTitle) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nome da playlist") },
                singleLine = true
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(name) },
                enabled = name.isNotBlank()
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddToPlaylistDialog(
    track: Track,
    playlists: List<PlaylistWithTracks>,
    trackMoods: Set<MoodCategory>,
    onToggleMood: (MoodCategory) -> Unit,
    onDismiss: () -> Unit,
    onSelectPlaylist: (Long) -> Unit,
    onCreateNew: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Adicionar à playlist") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (playlists.isEmpty()) {
                    Text("Você ainda não criou nenhuma playlist.")
                } else {
                    playlists.forEach { pl ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectPlaylist(pl.playlist.id) }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = null)
                                Spacer(Modifier.width(10.dp))
                                Text(pl.playlist.name, modifier = Modifier.weight(1f))
                                Text(
                                    "${pl.tracks.size}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                Text(
                    text = "Etiquetas de humor desta faixa",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MoodCategory.entries.forEach { mood ->
                        val selected = mood in trackMoods
                        FilterChip(
                            selected = selected,
                            onClick = { onToggleMood(mood) },
                            label = { Text(mood.label, style = MaterialTheme.typography.labelSmall) },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(mood.color)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = mood.color.copy(alpha = 0.24f)
                            )
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onCreateNew) {
                Text("Nova playlist")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Fechar")
            }
        }
    )
}

@Composable
private fun SmartPlaylistRowItem(
    item: SmartPlaylistWithTracks,
    currentMoodLabel: String?,
    onOpen: () -> Unit,
    onPlay: () -> Unit,
    onEdit: () -> Unit,
    onHideOrDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val countLabel = if (item.tracks.size == 1) "1 música" else "${item.tracks.size} músicas"
    val accentColor = Color(item.definition.accentArgb)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onOpen)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accentColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.definition.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$countLabel · ${item.definition.rule.summarize(currentMoodLabel)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onPlay,
                enabled = item.tracks.isNotEmpty(),
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Tocar ${item.definition.name}",
                    tint = if (item.tracks.isNotEmpty()) accentColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                )
            }
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Opções",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Editar regra") },
                        leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onEdit()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(if (item.definition.isBuiltIn) "Ocultar" else "Excluir") },
                        leadingIcon = {
                            Icon(
                                if (item.definition.isBuiltIn) Icons.Rounded.VisibilityOff else Icons.Rounded.DeleteOutline,
                                contentDescription = null
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onHideOrDelete()
                        }
                    )
                }
            }
        }
    }
}
