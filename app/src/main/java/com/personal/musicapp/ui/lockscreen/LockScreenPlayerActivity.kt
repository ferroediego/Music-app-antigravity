package com.personal.musicapp.ui.lockscreen

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.personal.musicapp.MusicApplication
import com.personal.musicapp.data.model.MoodCategory
import com.personal.musicapp.data.model.Track
import com.personal.musicapp.data.prefs.ThemeMode
import com.personal.musicapp.ui.theme.PersonalMusicTheme
import com.personal.musicapp.widget.MusicWidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Lightweight Lock Screen Music Picker Activity.
 * Uses setShowWhenLocked(true) WITHOUT calling requestDismissKeyguard so the device remains locked
 * and no other apps or system settings become accessible.
 */
class LockScreenPlayerActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED)
        }
        enableEdgeToEdge()

        val app = application as MusicApplication

        setContent {
            val prefs by app.preferencesRepository.preferencesFlow.collectAsStateWithLifecycle(
                initialValue = com.personal.musicapp.data.prefs.UserPreferences()
            )
            val playback by app.playerController.state.collectAsStateWithLifecycle()
            val favoriteIds by app.database.musicDao().observeFavoriteTrackIds()
                .collectAsStateWithLifecycle(initialValue = emptyList())
            val playlists by app.database.musicDao().observePlaylists()
                .collectAsStateWithLifecycle(initialValue = emptyList())
            val allPlaylistTracks by app.database.musicDao().observeAllPlaylistTracks()
                .collectAsStateWithLifecycle(initialValue = emptyList())
            val allMoodRefs by app.database.musicDao().observeAllTrackMoods()
                .collectAsStateWithLifecycle(initialValue = emptyList())

            val scope = rememberCoroutineScope()
            var libraryTracks by remember { mutableStateOf<List<Track>>(emptyList()) }
            var selectedTab by remember { mutableIntStateOf(0) }
            var searchQuery by remember { mutableStateOf("") }

            // Guard: close immediately if user disabled lock-screen picker in Settings
            LaunchedEffect(Unit) {
                val enabled = app.preferencesRepository.preferencesFlow.first().lockScreenPickerEnabled
                if (!enabled) {
                    finish()
                    return@LaunchedEffect
                }
                libraryTracks = withContext(Dispatchers.IO) {
                    val scanned = app.mediaStoreScanner.scanAudioFiles()
                    val overrides = app.database.musicDao().observeAllTrackOverrides().first()
                        .associateBy { it.trackId }
                    scanned.map { track ->
                        val ov = overrides[track.id]
                        if (ov != null) {
                            track.copy(
                                title = ov.title?.takeIf { it.isNotBlank() } ?: track.title,
                                artist = ov.artist?.takeIf { it.isNotBlank() } ?: track.artist,
                                album = ov.album?.takeIf { it.isNotBlank() } ?: track.album
                            )
                        } else {
                            track
                        }
                    }
                }
            }

            PersonalMusicTheme(
                themeMode = if (prefs.themeMode == ThemeMode.LIGHT) ThemeMode.DARK else prefs.themeMode,
                accentSeed = Color(prefs.accentColorArgb)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.background,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        // Top bar
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Selecionar música · Tela bloqueada",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            IconButton(onClick = { finish() }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Fechar")
                            }
                        }

                        // Compact Now Playing Card
                        val currentTrack = playback.currentTrack
                        val isFav = currentTrack != null && currentTrack.id in favoriteIds.toSet()

                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    AsyncImage(
                                        model = currentTrack?.albumArtUri,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = currentTrack?.title ?: "Nenhuma música tocando",
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = currentTrack?.artist ?: "Escolha abaixo",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (currentTrack != null) {
                                        IconButton(
                                            onClick = {
                                                scope.launch(Dispatchers.IO) {
                                                    app.database.musicDao().toggleFavorite(currentTrack.id)
                                                    MusicWidgetUpdater.updateAllWidgetsNow(this@LockScreenPlayerActivity)
                                                }
                                            }
                                        ) {
                                            Icon(
                                                imageVector = if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                                contentDescription = "Favoritar",
                                                tint = if (isFav) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }

                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(onClick = { app.playerController.skipPrevious() }) {
                                        Icon(Icons.Rounded.SkipPrevious, contentDescription = "Anterior", modifier = Modifier.size(30.dp))
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(50.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary)
                                            .clickable { app.playerController.togglePlayPause() },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                            contentDescription = "Tocar/Pausar",
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(30.dp)
                                        )
                                    }
                                    IconButton(onClick = { app.playerController.skipNext() }) {
                                        Icon(Icons.Rounded.SkipNext, contentDescription = "Próxima", modifier = Modifier.size(30.dp))
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        // Selector Tabs
                        val tabTitles = listOf("Fila atual", "Buscar", "Playlists & Humor")
                        TabRow(selectedTabIndex = selectedTab) {
                            tabTitles.forEachIndexed { idx, label ->
                                Tab(
                                    selected = selectedTab == idx,
                                    onClick = { selectedTab = idx },
                                    text = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                )
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        when (selectedTab) {
                            0 -> {
                                // Current Queue
                                if (playback.queue.isEmpty()) {
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "A fila está vazia. Use Buscar ou Playlists.",
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                } else {
                                    LazyColumn(
                                        modifier = Modifier.fillMaxSize(),
                                        contentPadding = PaddingValues(bottom = 24.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        itemsIndexed(playback.queue) { index, track ->
                                            LockScreenTrackRow(
                                                track = track,
                                                isCurrent = index == playback.currentIndex,
                                                onClick = { app.playerController.playTrackAtQueueIndex(index) }
                                            )
                                        }
                                    }
                                }
                            }
                            1 -> {
                                // Search local library
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    placeholder = { Text("Buscar música, artista ou álbum...") },
                                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(8.dp))
                                val filtered = remember(libraryTracks, searchQuery) {
                                    val q = searchQuery.trim().lowercase()
                                    if (q.isEmpty()) libraryTracks
                                    else libraryTracks.filter {
                                        it.title.lowercase().contains(q) ||
                                            it.artist.lowercase().contains(q) ||
                                            it.album.lowercase().contains(q)
                                    }
                                }
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(bottom = 24.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    itemsIndexed(filtered, key = { _, t -> t.id }) { index, track ->
                                        LockScreenTrackRow(
                                            track = track,
                                            isCurrent = track.id == currentTrack?.id,
                                            onClick = { app.playerController.playQueue(filtered, index) }
                                        )
                                    }
                                }
                            }
                            2 -> {
                                // Playlists & Moods
                                val tracksById = remember(libraryTracks) { libraryTracks.associateBy { it.id } }
                                val moodIdsByKey = remember(allMoodRefs) {
                                    allMoodRefs.groupBy({ it.moodKey }, { it.trackId })
                                }
                                val tracksByPlaylistId = remember(allPlaylistTracks) {
                                    allPlaylistTracks.groupBy({ it.playlistId }, { it.trackId })
                                }
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(bottom = 24.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    item {
                                        Text(
                                            text = "Humores",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            MoodCategory.entries.chunked(3).forEach { row ->
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    row.forEach { mood ->
                                                        val count = moodIdsByKey[mood.key]?.size ?: 0
                                                        FilterChip(
                                                            selected = false,
                                                            onClick = {
                                                                val ids = moodIdsByKey[mood.key].orEmpty()
                                                                val queue = ids.mapNotNull { tracksById[it] }
                                                                if (queue.isNotEmpty()) {
                                                                    app.playerController.playQueue(queue, 0)
                                                                }
                                                            },
                                                            label = {
                                                                Text(
                                                                    "${mood.label} ($count)",
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis
                                                                )
                                                            },
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    item {
                                        Spacer(Modifier.height(6.dp))
                                        HorizontalDivider()
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = "Playlists",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }

                                    if (playlists.isEmpty()) {
                                        item {
                                            Text(
                                                text = "Nenhuma playlist criada ainda.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    } else {
                                        items(playlists, key = { it.id }) { pl ->
                                            val plTrackIds = tracksByPlaylistId[pl.id].orEmpty()
                                            val plTracks = plTrackIds.mapNotNull { tracksById[it] }
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable {
                                                        if (plTracks.isNotEmpty()) {
                                                            app.playerController.playQueue(plTracks, 0)
                                                        }
                                                    }
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(12.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary
                                                    )
                                                    Spacer(Modifier.width(12.dp))
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(pl.name, style = MaterialTheme.typography.titleSmall)
                                                        Text(
                                                            "${plTracks.size} músicas",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LockScreenTrackRow(
    track: Track,
    isCurrent: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isCurrent) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        } else {
            Color.Transparent
        },
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = track.albumArtUri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                    color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${track.artist} · ${track.album}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
