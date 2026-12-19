package com.personal.musicapp.ui

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.personal.musicapp.MusicApplication
import com.personal.musicapp.audio.AmbientLayer
import com.personal.musicapp.audio.DspPreset
import com.personal.musicapp.audio.DspUiState
import com.personal.musicapp.audio.PlaybackUiState
import com.personal.musicapp.audio.ReverbLevel
import com.personal.musicapp.data.local.CustomDspPresetEntity
import com.personal.musicapp.data.local.MoodCheckInEntity
import com.personal.musicapp.data.local.PlayHistoryEntity
import com.personal.musicapp.data.local.PlaylistEntity
import com.personal.musicapp.data.local.PlaylistTrackCrossRef
import com.personal.musicapp.data.local.TrackMetaEntity
import com.personal.musicapp.data.local.TrackMetadataOverrideEntity
import com.personal.musicapp.data.model.AlbumGroup
import com.personal.musicapp.data.model.ArtistGroup
import com.personal.musicapp.data.model.FolderGroup
import com.personal.musicapp.data.model.MoodCategory
import com.personal.musicapp.data.model.Track
import com.personal.musicapp.data.model.TrackSortOrder
import com.personal.musicapp.data.model.TrackSorter
import com.personal.musicapp.data.prefs.GameQualityMode
import com.personal.musicapp.data.prefs.ThemeMode
import com.personal.musicapp.data.prefs.UserPreferences
import com.personal.musicapp.ui.theme.ColorExtractor
import com.personal.musicapp.ui.theme.ExtractedPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

@Immutable
data class PlaylistWithTracks(
    val playlist: PlaylistEntity,
    val tracks: List<Track>
)

@Immutable
data class LibraryUiState(
    val allTracks: List<Track> = emptyList(),
    val filteredTracks: List<Track> = emptyList(),
    val albums: List<AlbumGroup> = emptyList(),
    val artists: List<ArtistGroup> = emptyList(),
    val folders: List<FolderGroup> = emptyList(),
    val playlists: List<PlaylistWithTracks> = emptyList(),
    val favoriteIds: Set<Long> = emptySet(),
    val trackMetaMap: Map<Long, TrackMetaEntity> = emptyMap(),
    val trackOverrides: Map<Long, TrackMetadataOverrideEntity> = emptyMap(),
    val trackMoods: Map<Long, Set<MoodCategory>> = emptyMap(),
    val moodCheckIns: List<MoodCheckInEntity> = emptyList(),
    val searchQuery: String = "",
    val sortOrder: TrackSortOrder = TrackSortOrder.NAME_ASC,
    val isScanning: Boolean = false,
    val allPlayHistory: List<PlayHistoryEntity> = emptyList()
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as MusicApplication
    private val dao = app.database.musicDao()
    private val scanner = app.mediaStoreScanner
    private val prefsRepo = app.preferencesRepository
    val audioLabEngine = app.audioLabEngine
    val playerController = app.playerController

    private val _scannedTracks = MutableStateFlow<List<Track>>(emptyList())
    private val _searchQuery = MutableStateFlow("")
    private val _isScanning = MutableStateFlow(false)

    val playbackState: StateFlow<PlaybackUiState> = playerController.state
    val dspState: StateFlow<DspUiState> = audioLabEngine.state

    val customDspPresets: StateFlow<List<CustomDspPresetEntity>> = dao.observeCustomDspPresets()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val userPreferences: StateFlow<UserPreferences> = prefsRepo.preferencesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UserPreferences()
    )

    private val _extractedPalette = MutableStateFlow<ExtractedPalette?>(null)
    val extractedPalette: StateFlow<ExtractedPalette?> = _extractedPalette.asStateFlow()

    val shouldPromptDailyCheckIn: StateFlow<Boolean> = userPreferences
        .map { prefs ->
            prefs.dailyCheckInEnabled && prefs.lastCheckInDate != todayIsoDate()
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = false
        )

    // Merge local Room tag overrides onto scanned MediaStore tracks immediately
    private val overridesMapFlow = dao.observeAllTrackOverrides()
        .map { list -> list.associateBy { it.trackId } }

    private val effectiveTracksFlow = combine(
        _scannedTracks,
        overridesMapFlow
    ) { scanned, overrides ->
        val merged = scanned.map { track ->
            val ov = overrides[track.id]
            if (ov == null) {
                track
            } else {
                track.copy(
                    title = ov.title?.takeIf { it.isNotBlank() } ?: track.title,
                    artist = ov.artist?.takeIf { it.isNotBlank() } ?: track.artist,
                    album = ov.album?.takeIf { it.isNotBlank() } ?: track.album
                )
            }
        }
        playerController.updateTrackCatalog(merged)
        merged to overrides
    }

    private val trackMetaMapFlow = dao.observeAllTrackMeta()
        .map { list -> list.associateBy { it.trackId } }

    private val sortOrderFlow = userPreferences
        .map { it.trackSortOrder }
        .distinctUntilChanged()

    private val baseLibraryFlow = combine(
        effectiveTracksFlow,
        _searchQuery,
        _isScanning,
        trackMetaMapFlow,
        sortOrderFlow
    ) { (tracks, overrides), query, scanning, metaMap, sortOrder ->
        val playCounts = metaMap.mapValues { it.value.playCount }
        val favorites = metaMap.filterValues { it.isFavorite }.keys
        val trimmed = query.trim()

        val searched = if (trimmed.isEmpty()) {
            tracks
        } else {
            tracks.filter {
                it.title.contains(trimmed, ignoreCase = true) ||
                    it.artist.contains(trimmed, ignoreCase = true) ||
                    it.album.contains(trimmed, ignoreCase = true) ||
                    it.folderName.contains(trimmed, ignoreCase = true)
            }
        }

        val sortedFiltered = TrackSorter.sortTracks(searched, sortOrder, playCounts)

        val albums = sortedFiltered.groupBy { it.albumId }.map { (albumId, list) ->
            val first = list.first()
            AlbumGroup(
                albumId = albumId,
                name = first.album,
                artist = first.artist,
                albumArtUri = first.albumArtUri,
                tracks = TrackSorter.sortTracks(list, sortOrder, playCounts)
            )
        }.sortedBy { it.name.lowercase() }

        val artists = sortedFiltered.groupBy { it.artist }.map { (artistName, list) ->
            ArtistGroup(
                name = artistName,
                albumArtUri = list.firstOrNull()?.albumArtUri,
                tracks = TrackSorter.sortTracks(list, sortOrder, playCounts)
            )
        }.sortedBy { it.name.lowercase() }

        val folders = sortedFiltered.groupBy { it.folderPath }.map { (path, list) ->
            FolderGroup(
                folderPath = path,
                folderName = list.first().folderName,
                tracks = TrackSorter.sortTracks(list, sortOrder, playCounts)
            )
        }.sortedBy { it.folderName.lowercase() }

        LibraryUiState(
            allTracks = tracks,
            filteredTracks = sortedFiltered,
            albums = albums,
            artists = artists,
            folders = folders,
            favoriteIds = favorites,
            trackMetaMap = metaMap,
            trackOverrides = overrides,
            searchQuery = query,
            sortOrder = sortOrder,
            isScanning = scanning
        )
    }

    private val playlistsFlow = combine(
        dao.observePlaylists(),
        dao.observeAllPlaylistTracks(),
        effectiveTracksFlow,
        trackMetaMapFlow,
        sortOrderFlow
    ) { playlists, crossRefs, (tracks, _), metaMap, sortOrder ->
        val trackMap = tracks.associateBy { it.id }
        val playCounts = metaMap.mapValues { it.value.playCount }
        val refsByPlaylist = crossRefs.groupBy { it.playlistId }
        playlists.map { pl ->
            val plTracks = refsByPlaylist[pl.id]
                .orEmpty()
                .mapNotNull { trackMap[it.trackId] }
            PlaylistWithTracks(
                playlist = pl,
                tracks = TrackSorter.sortTracks(plTracks, sortOrder, playCounts)
            )
        }
    }

    private val moodsFlow = combine(
        dao.observeAllTrackMoods(),
        dao.observeMoodCheckIns(120)
    ) { refs, checkIns ->
        val mapped = refs
            .groupBy { it.trackId }
            .mapValues { (_, items) ->
                items.mapNotNull { MoodCategory.fromKey(it.moodKey) }.toSet()
            }
        mapped to checkIns
    }

    val libraryState: StateFlow<LibraryUiState> = combine(
        baseLibraryFlow,
        playlistsFlow,
        moodsFlow,
        dao.observeAllPlayHistory()
    ) { base, playlists, (trackMoods, checkIns), allHistory ->
        base.copy(
            playlists = playlists,
            trackMoods = trackMoods,
            moodCheckIns = checkIns,
            allPlayHistory = allHistory
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LibraryUiState()
    )

    init {
        // Extract dynamic Palette colors in background (IO decode + Default quantization)
        viewModelScope.launch {
            playbackState
                .map { it.currentTrack?.let { t -> t.albumArtUri to t.uri } }
                .distinctUntilChanged()
                .collect { uris ->
                    _extractedPalette.value = if (uris == null) {
                        null
                    } else {
                        ColorExtractor.extractPalette(
                            context = app,
                            artworkUri = uris.first,
                            trackUri = uris.second
                        )
                    }
                }
        }

        // Propagate optional SAF lyrics folder URI & Fade-out/Fade-in from DataStore
        viewModelScope.launch {
            userPreferences
                .map { it.lyricsTreeUri }
                .distinctUntilChanged()
                .collect { treeUri ->
                    playerController.updateLyricsTreeUri(treeUri)
                }
        }

        viewModelScope.launch {
            userPreferences
                .map { it.fadeOutSeconds to it.fadeInSeconds }
                .distinctUntilChanged()
                .collect { (fadeOut, fadeIn) ->
                    audioLabEngine.setFadeOutSeconds(fadeOut)
                    audioLabEngine.setFadeInSeconds(fadeIn)
                    playerController.onFadeSettingsChanged()
                }
        }
    }

    fun scanLibrary() {
        if (_isScanning.value) return
        viewModelScope.launch {
            _isScanning.value = true
            val found = scanner.scanAudioFiles()
            _scannedTracks.value = found
            _isScanning.value = false
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun playTracks(tracks: List<Track>, startIndex: Int = 0) {
        playerController.playQueue(tracks, startIndex)
    }

    fun toggleFavorite(trackId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.toggleFavorite(trackId)
        }
    }

    // --- Local Tag Overrides & Track Play History Clear ---
    fun saveTrackMetadataOverride(overrideEntity: TrackMetadataOverrideEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertTrackOverride(overrideEntity)
        }
    }

    fun clearTrackPlayHistory(trackId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.clearTrackPlayHistory(trackId)
        }
    }

    // --- Playlists ---
    fun createPlaylist(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            dao.insertPlaylist(PlaylistEntity(name = clean))
        }
    }

    fun renamePlaylist(playlistId: Long, newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            dao.renamePlaylist(playlistId, clean)
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.deletePlaylist(playlistId)
        }
    }

    fun addTrackToPlaylist(playlistId: Long, trackId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val nextPos = dao.getMaxPlaylistPosition(playlistId) + 1
            dao.addTrackToPlaylist(
                PlaylistTrackCrossRef(
                    playlistId = playlistId,
                    trackId = trackId,
                    position = nextPos
                )
            )
        }
    }

    fun removeTrackFromPlaylist(playlistId: Long, trackId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.removeTrackFromPlaylist(playlistId, trackId)
        }
    }

    // --- Moods & Daily Check-in ---
    fun toggleTrackMood(trackId: Long, mood: MoodCategory) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.toggleTrackMood(
                trackId = trackId,
                moodKey = mood.key,
                valence = mood.valence,
                arousal = mood.arousal
            )
        }
    }

    fun recordDailyCheckIn(mood: MoodCategory): List<Track> {
        viewModelScope.launch(Dispatchers.IO) {
            dao.insertMoodCheckIn(
                MoodCheckInEntity(
                    valence = mood.valence,
                    arousal = mood.arousal,
                    label = mood.label
                )
            )
            prefsRepo.setLastCheckInDate(todayIsoDate())
        }
        return buildQueueForMood(mood)
    }

    fun dismissDailyCheckInForToday() {
        viewModelScope.launch {
            prefsRepo.setLastCheckInDate(todayIsoDate())
        }
    }

    fun buildQueueForMood(mood: MoodCategory): List<Track> {
        val state = libraryState.value
        val tagged = state.allTracks.filter { mood in state.trackMoods[it.id].orEmpty() }
        return if (tagged.isNotEmpty()) tagged.shuffled() else state.allTracks.shuffled().take(25)
    }

    fun buildBalancedMixQueue(): List<Track> {
        val state = libraryState.value
        val byMood = MoodCategory.entries.flatMap { mood ->
            state.allTracks
                .filter { mood in state.trackMoods[it.id].orEmpty() }
                .shuffled()
                .take(4)
        }.distinctBy { it.id }

        return if (byMood.isNotEmpty()) {
            byMood.shuffled()
        } else {
            state.allTracks.shuffled().take(25)
        }
    }

    // --- DSP Lab Controls & Custom Presets ---
    fun applyDspPreset(preset: DspPreset) = audioLabEngine.applyPreset(preset)
    fun applyCustomDspPreset(preset: CustomDspPresetEntity) = audioLabEngine.applyCustomPreset(preset)

    fun saveCurrentAsCustomPreset(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        val entity = audioLabEngine.captureCurrentAsPresetEntity(clean)
        viewModelScope.launch(Dispatchers.IO) {
            val newId = dao.insertCustomDspPreset(entity)
            audioLabEngine.applyCustomPreset(entity.copy(id = newId))
        }
    }

    fun renameCustomDspPreset(presetId: Long, newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            dao.renameCustomDspPreset(presetId, clean)
        }
    }

    fun overwriteCustomDspPreset(existing: CustomDspPresetEntity) {
        val updated = audioLabEngine.captureCurrentAsPresetEntity(existing.name, existingId = existing.id)
            .copy(createdAt = existing.createdAt)
        viewModelScope.launch(Dispatchers.IO) {
            dao.updateCustomDspPreset(updated)
            audioLabEngine.applyCustomPreset(updated)
        }
    }

    fun deleteCustomDspPreset(presetId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.deleteCustomDspPreset(presetId)
        }
    }

    fun setDspSpeed(speed: Float) = audioLabEngine.setSpeed(speed)
    fun setDspPitch(pitch: Float) = audioLabEngine.setPitch(pitch)
    fun setDspLinkSpeedPitch(linked: Boolean) = audioLabEngine.setLinkSpeedPitch(linked)
    fun setDspReverb(level: ReverbLevel) = audioLabEngine.setReverbLevel(level)
    fun setDspEqEnabled(enabled: Boolean) = audioLabEngine.setEqEnabled(enabled)
    fun setDspEqBand(index: Short, levelMb: Short) = audioLabEngine.setEqBandLevel(index, levelMb)
    fun resetDspEq() = audioLabEngine.resetEqFlat()
    fun setAudio8DEnabled(enabled: Boolean) = audioLabEngine.setAudio8DEnabled(enabled)
    fun setAudio8DRotationHz(hz: Float) = audioLabEngine.setAudio8DRotationHz(hz)
    fun setAmbientVolume(layer: AmbientLayer, volume: Float) = audioLabEngine.setAmbientVolume(layer, volume)

    fun setFadeOutSeconds(seconds: Int) {
        audioLabEngine.setFadeOutSeconds(seconds)
        playerController.onFadeSettingsChanged()
        viewModelScope.launch { prefsRepo.setFadeOutSeconds(seconds) }
    }

    fun setFadeInSeconds(seconds: Int) {
        audioLabEngine.setFadeInSeconds(seconds)
        playerController.onFadeSettingsChanged()
        viewModelScope.launch { prefsRepo.setFadeInSeconds(seconds) }
    }

    // --- User Preferences ---
    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefsRepo.setThemeMode(mode) }
    }

    fun setUseDynamicAlbumColors(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setUseDynamicAlbumColors(enabled) }
    }

    fun setAccentColor(argb: Long) {
        viewModelScope.launch { prefsRepo.setAccentColor(argb) }
    }

    fun setDailyCheckInEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setDailyCheckInEnabled(enabled) }
    }

    fun setGameTargetFps(fps: Int) {
        viewModelScope.launch { prefsRepo.setGameTargetFps(fps) }
    }

    fun setGameQualityMode(mode: GameQualityMode) {
        viewModelScope.launch { prefsRepo.setGameQualityMode(mode) }
    }

    fun setTrackSortOrder(order: TrackSortOrder) {
        viewModelScope.launch { prefsRepo.setTrackSortOrder(order) }
    }

    fun setLyricsTreeUri(uriString: String?) {
        viewModelScope.launch { prefsRepo.setLyricsTreeUri(uriString) }
    }

    private fun todayIsoDate(): String = LocalDate.now().toString()
}
