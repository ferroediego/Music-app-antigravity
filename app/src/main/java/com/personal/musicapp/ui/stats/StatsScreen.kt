package com.personal.musicapp.ui.stats

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personal.musicapp.data.local.MoodCheckInEntity
import com.personal.musicapp.data.local.PlayHistoryEntity
import com.personal.musicapp.data.model.MoodCategory
import com.personal.musicapp.data.model.StatsAggregator
import com.personal.musicapp.data.model.StatsPeriodType
import com.personal.musicapp.data.model.StatsSnapshot
import com.personal.musicapp.data.model.Track
import com.personal.musicapp.data.prefs.TrackTitleDisplayMode
import com.personal.musicapp.ui.components.ArtworkImage
import com.personal.musicapp.ui.components.MultiSelectActionBar
import com.personal.musicapp.ui.components.TrackTitleText
import com.personal.musicapp.ui.components.formatDuration
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class StatsViewMode(val label: String) {
    TRACKS("Músicas"),
    ARTISTS("Artistas"),
    HISTORY("Histórico")
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StatsScreen(
    allHistory: List<PlayHistoryEntity>,
    allTracks: List<Track>,
    trackMoods: Map<Long, Set<MoodCategory>>,
    moodCheckIns: List<MoodCheckInEntity>,
    titleDisplayMode: TrackTitleDisplayMode = TrackTitleDisplayMode.EXPANDED,
    onPlayTracks: (List<Track>, Int) -> Unit,
    onOpenTrackInfo: (Track) -> Unit,
    onOpenMoodTagger: (Track) -> Unit,
    onOpenAddToPlaylist: (Track) -> Unit,
    onBatchAddToPlaylist: (List<Track>) -> Unit,
    onBatchTagMood: (List<Track>) -> Unit,
    onBatchAddToQueue: (List<Track>) -> Unit,
    onBatchMarkFavorites: (List<Track>) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedPeriod by rememberSaveable { mutableStateOf(StatsPeriodType.MONTH) }
    var periodOffset by rememberSaveable { mutableIntStateOf(0) }
    var viewMode by rememberSaveable { mutableStateOf(StatsViewMode.TRACKS) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var topMenuOpen by remember { mutableStateOf(false) }

    // Multi-select state for Stats ranked tracks
    var selectionMode by remember { mutableStateOf(false) }
    var selectedTrackIds by remember { mutableStateOf<Set<Long>>(emptySet()) }

    // Card generator modal state
    var cardModalSnapshot by remember { mutableStateOf<StatsSnapshot?>(null) }

    val tracksById = remember(allTracks) { allTracks.associateBy { it.id } }

    val snapshot = remember(allHistory, tracksById, trackMoods, moodCheckIns, selectedPeriod, periodOffset) {
        StatsAggregator.aggregate(
            allHistory = allHistory,
            tracksById = tracksById,
            trackMoods = trackMoods,
            checkIns = moodCheckIns,
            periodType = selectedPeriod,
            periodOffset = periodOffset
        )
    }

    val filteredTracks = remember(snapshot.rankedTracks, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) snapshot.rankedTracks
        else snapshot.rankedTracks.filter {
            it.title.contains(q, ignoreCase = true) ||
                it.artist.contains(q, ignoreCase = true) ||
                it.album.contains(q, ignoreCase = true)
        }
    }

    val filteredArtists = remember(snapshot.rankedArtists, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) snapshot.rankedArtists
        else snapshot.rankedArtists.filter { it.artistName.contains(q, ignoreCase = true) }
    }

    val filteredHistory = remember(snapshot.historyEntries, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) snapshot.historyEntries
        else snapshot.historyEntries.filter {
            it.trackTitle.contains(q, ignoreCase = true) ||
                it.trackArtist.contains(q, ignoreCase = true)
        }
    }

    val historyFormatter = remember { SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()) }

    Column(modifier = modifier.fillMaxSize()) {
        // Header: Mais tocadas + Circular Bento Share Card & Overflow buttons
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Mais tocadas",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Regra dos 50% · ${snapshot.totalPlayCount} reproduções · ${StatsAggregator.formatTotalTimeHms(snapshot.totalListenedMs)}",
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
                com.personal.musicapp.ui.components.BentoCircleIconButton(
                    icon = Icons.Rounded.Share,
                    contentDescription = "Gerar Card Compartilhável",
                    tint = MaterialTheme.colorScheme.primary,
                    onClick = { cardModalSnapshot = snapshot }
                )
                Box {
                    com.personal.musicapp.ui.components.BentoCircleIconButton(
                        icon = Icons.Rounded.MoreHoriz,
                        contentDescription = "Opções de filtro",
                        onClick = { topMenuOpen = true }
                    )
                    DropdownMenu(
                        expanded = topMenuOpen,
                        onDismissRequest = { topMenuOpen = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Limpar filtros") },
                            onClick = {
                                topMenuOpen = false
                                searchQuery = ""
                                periodOffset = 0
                                viewMode = StatsViewMode.TRACKS
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Gerar Card deste período") },
                            leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
                            onClick = {
                                topMenuOpen = false
                                cardModalSnapshot = snapshot
                            }
                        )
                    }
                }
            }
        }

        // 4 Period Selector Cards at top (matching reference layout)
        val monthLabel = remember { StatsAggregator.currentMonthLabel() }
        val yearLabel = remember { StatsAggregator.currentYearLabel() }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                StatsPeriodType.WEEK to "Esta semana",
                StatsPeriodType.MONTH to monthLabel,
                StatsPeriodType.YEAR to yearLabel,
                StatsPeriodType.ALL_TIME to "Tempo todo"
            ).forEach { (periodType, label) ->
                val selected = selectedPeriod == periodType
                PeriodSelectorCard(
                    label = label,
                    selected = selected,
                    onClick = {
                        selectedPeriod = periodType
                        periodOffset = 0
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Past Period Navigation (< dezembro 2026 > / < 2026 >)
        if (selectedPeriod != StatsPeriodType.ALL_TIME) {
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = { periodOffset -= 1 },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(Icons.Rounded.ChevronLeft, contentDescription = "Período anterior")
                }

                Text(
                    text = snapshot.range.navLabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                IconButton(
                    onClick = { if (periodOffset < 0) periodOffset += 1 },
                    enabled = periodOffset < 0,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(Icons.Rounded.ChevronRight, contentDescription = "Próximo período")
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        // Summary Row: distinct tracks, total listened HH:MM:SS, dominant mood + Tracks/Artists/History switcher
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "${snapshot.distinctTrackCount} músicas",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = StatsAggregator.formatTotalTimeHms(snapshot.totalListenedMs),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                snapshot.dominantMood?.let { mood ->
                    Text(
                        text = "Humor predominante: ${mood.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            OutlinedButton(
                onClick = {
                    viewMode = when (viewMode) {
                        StatsViewMode.TRACKS -> StatsViewMode.ARTISTS
                        StatsViewMode.ARTISTS -> StatsViewMode.HISTORY
                        StatsViewMode.HISTORY -> StatsViewMode.TRACKS
                    }
                },
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                val icon = when (viewMode) {
                    StatsViewMode.TRACKS -> Icons.Rounded.Person
                    StatsViewMode.ARTISTS -> Icons.Rounded.History
                    StatsViewMode.HISTORY -> Icons.Rounded.Schedule
                }
                val nextLabel = when (viewMode) {
                    StatsViewMode.TRACKS -> "Artistas"
                    StatsViewMode.ARTISTS -> "Histórico"
                    StatsViewMode.HISTORY -> "Músicas"
                }
                Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(nextLabel, style = MaterialTheme.typography.labelLarge)
            }
        }

        Spacer(Modifier.height(8.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // List Controls: Shuffle ranking + Select + quick Search bar
        if (selectionMode && viewMode == StatsViewMode.TRACKS) {
            val playableFiltered = filteredTracks.mapNotNull { it.track }
            val visibleIds = remember(playableFiltered) { playableFiltered.map { it.id }.toSet() }
            val effectiveSelected = playableFiltered.filter { it.id in selectedTrackIds }
            MultiSelectActionBar(
                selectedCount = effectiveSelected.size,
                allVisibleSelected = visibleIds.isNotEmpty() && visibleIds.all { it in selectedTrackIds },
                onClose = {
                    selectionMode = false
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
                    selectionMode = false
                    selectedTrackIds = emptySet()
                },
                onTagMood = {
                    onBatchTagMood(effectiveSelected)
                    selectionMode = false
                    selectedTrackIds = emptySet()
                },
                onAddToQueue = {
                    onBatchAddToQueue(effectiveSelected)
                    selectionMode = false
                    selectedTrackIds = emptySet()
                },
                onPlaySelection = {
                    if (effectiveSelected.isNotEmpty()) {
                        onPlayTracks(effectiveSelected, 0)
                    }
                    selectionMode = false
                    selectedTrackIds = emptySet()
                },
                onMarkFavorites = {
                    onBatchMarkFavorites(effectiveSelected)
                    selectionMode = false
                    selectedTrackIds = emptySet()
                }
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Pesquise nesta lista…", style = MaterialTheme.typography.bodyMedium) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Clear, contentDescription = "Limpar")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )

                if (viewMode == StatsViewMode.TRACKS && filteredTracks.any { it.track != null }) {
                    IconButton(
                        onClick = {
                            selectionMode = true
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

                FilledTonalButton(
                    onClick = {
                        val playable = filteredTracks.mapNotNull { it.track }
                        if (playable.isNotEmpty()) {
                            onPlayTracks(playable.shuffled(), 0)
                        }
                    },
                    enabled = filteredTracks.any { it.track != null },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp)
                ) {
                    Icon(Icons.Rounded.Shuffle, contentDescription = "Aleatório")
                }
            }
        }

        // Main Ranking / Artists / History List
        Box(modifier = Modifier.weight(1f)) {
            when (viewMode) {
                StatsViewMode.TRACKS -> {
                    if (filteredTracks.isEmpty()) {
                        EmptyStatsMessage()
                    } else {
                        val playableQueue = filteredTracks.mapNotNull { it.track }
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 66.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            itemsIndexed(filteredTracks, key = { _, item -> item.trackId }) { _, item ->
                                var menuOpen by remember(item.trackId) { mutableStateOf(false) }
                                val isSelected = selectionMode && item.trackId in selectedTrackIds
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                            else androidx.compose.ui.graphics.Color.Transparent
                                        )
                                        .combinedClickable(
                                            enabled = item.track != null,
                                            onClick = {
                                                val target = item.track ?: return@combinedClickable
                                                if (selectionMode) {
                                                    selectedTrackIds = if (target.id in selectedTrackIds) {
                                                        selectedTrackIds - target.id
                                                    } else {
                                                        selectedTrackIds + target.id
                                                    }
                                                } else {
                                                    val idx = playableQueue.indexOfFirst { it.id == target.id }.coerceAtLeast(0)
                                                    onPlayTracks(playableQueue, idx)
                                                }
                                            },
                                            onLongClick = {
                                                val target = item.track ?: return@combinedClickable
                                                selectionMode = true
                                                selectedTrackIds = selectedTrackIds + target.id
                                            }
                                        )
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (selectionMode && item.track != null) {
                                        Checkbox(
                                            checked = isSelected,
                                            onCheckedChange = {
                                                selectedTrackIds = if (item.track.id in selectedTrackIds) {
                                                    selectedTrackIds - item.track.id
                                                } else {
                                                    selectedTrackIds + item.track.id
                                                }
                                            }
                                        )
                                    }
                                    ArtworkImage(
                                        uri = item.albumArtUri,
                                        trackUri = item.trackUri,
                                        contentDescription = item.title,
                                        cornerRadius = 8.dp,
                                        modifier = Modifier.size(50.dp)
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        TrackTitleText(
                                            text = item.title,
                                            mode = titleDisplayMode,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onBackground
                                        )
                                        Text(
                                            text = item.artist,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (item.album.isNotBlank()) {
                                            Text(
                                                text = item.album,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    Spacer(Modifier.width(8.dp))

                                    Column(horizontalAlignment = Alignment.End) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(MaterialTheme.colorScheme.primary)
                                                .padding(horizontal = 9.dp, vertical = 3.dp)
                                        ) {
                                            Text(
                                                text = "${item.playCount}",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimary
                                            )
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = formatDuration(item.durationMs),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    if (item.track != null) {
                                        Box {
                                            IconButton(
                                                onClick = { menuOpen = true },
                                                modifier = Modifier.size(34.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.MoreVert,
                                                    contentDescription = "Mais opções",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            DropdownMenu(
                                                expanded = menuOpen,
                                                onDismissRequest = { menuOpen = false }
                                            ) {
                                                DropdownMenuItem(
                                                    text = { Text("Informações da música") },
                                                    leadingIcon = { Icon(Icons.Outlined.Info, contentDescription = null) },
                                                    onClick = {
                                                        menuOpen = false
                                                        onOpenTrackInfo(item.track)
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text("Etiquetar humor") },
                                                    leadingIcon = { Icon(Icons.Rounded.LocalOffer, contentDescription = null) },
                                                    onClick = {
                                                        menuOpen = false
                                                        onOpenMoodTagger(item.track)
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text("Adicionar à playlist") },
                                                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null) },
                                                    onClick = {
                                                        menuOpen = false
                                                        onOpenAddToPlaylist(item.track)
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                StatsViewMode.ARTISTS -> {
                    if (filteredArtists.isEmpty()) {
                        EmptyStatsMessage()
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(filteredArtists, key = { it.artistName }) { artist ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = artist.tracks.isNotEmpty()) {
                                            onPlayTracks(artist.tracks, 0)
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        ArtworkImage(
                                            uri = artist.albumArtUri,
                                            trackUri = artist.sampleTrackUri,
                                            contentDescription = artist.artistName,
                                            cornerRadius = 24.dp,
                                            modifier = Modifier.size(48.dp)
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = artist.artistName,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onBackground,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${artist.percentage}% do período · ${StatsAggregator.formatTotalTimeHms(artist.totalListenedMs)}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(MaterialTheme.colorScheme.primary)
                                                .padding(horizontal = 9.dp, vertical = 3.dp)
                                        ) {
                                            Text(
                                                text = "${artist.playCount}",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimary
                                            )
                                        }
                                    }
                                }
                            }
                            item { Spacer(Modifier.height(60.dp)) }
                        }
                    }
                }

                StatsViewMode.HISTORY -> {
                    if (filteredHistory.isEmpty()) {
                        EmptyStatsMessage()
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(filteredHistory, key = { it.id }) { entry ->
                                val track = tracksById[entry.trackId]
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = track != null) {
                                            track?.let { onPlayTracks(listOf(it), 0) }
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        ArtworkImage(
                                            uri = track?.albumArtUri,
                                            trackUri = track?.uri,
                                            contentDescription = entry.trackTitle,
                                            cornerRadius = 8.dp,
                                            modifier = Modifier.size(42.dp)
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            TrackTitleText(
                                                text = track?.title ?: entry.trackTitle,
                                                mode = titleDisplayMode,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onBackground
                                            )
                                            Text(
                                                text = track?.artist ?: entry.trackArtist,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = historyFormatter.format(Date(entry.playedAt)),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            item { Spacer(Modifier.height(60.dp)) }
                        }
                    }
                }
            }

            // Quick Share Card Floating Chips (matching reference bottom share buttons!)
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            cardModalSnapshot = StatsAggregator.aggregate(
                                allHistory = allHistory,
                                tracksById = tracksById,
                                trackMoods = trackMoods,
                                checkIns = moodCheckIns,
                                periodType = StatsPeriodType.MONTH,
                                periodOffset = if (selectedPeriod == StatsPeriodType.MONTH) periodOffset else 0
                            )
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (selectedPeriod == StatsPeriodType.MONTH) snapshot.range.navLabel
                            else "$monthLabel $yearLabel",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            cardModalSnapshot = StatsAggregator.aggregate(
                                allHistory = allHistory,
                                tracksById = tracksById,
                                trackMoods = trackMoods,
                                checkIns = moodCheckIns,
                                periodType = StatsPeriodType.YEAR,
                                periodOffset = if (selectedPeriod == StatsPeriodType.YEAR) periodOffset else 0
                            )
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (selectedPeriod == StatsPeriodType.YEAR) snapshot.range.navLabel
                            else yearLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }

    cardModalSnapshot?.let { targetSnapshot ->
        StatsCardGeneratorDialog(
            snapshot = targetSnapshot,
            dynamicAccent = MaterialTheme.colorScheme.primary,
            onDismiss = { cardModalSnapshot = null }
        )
    }
}

@Composable
private fun PeriodSelectorCard(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .height(68.dp)
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 6.dp)
            )
            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 14.dp, vertical = 5.dp)
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
        }
    }
}

@Composable
private fun EmptyStatsMessage() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "Nenhuma reprodução válida neste período ainda.\nOuça pelo menos 50% de uma faixa para contabilizar.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}
