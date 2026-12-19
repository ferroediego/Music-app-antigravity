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
import com.personal.musicapp.data.local.MoodCheckInEntity
import com.personal.musicapp.data.local.PlayHistoryEntity
import com.personal.musicapp.data.local.PlaylistEntity
import com.personal.musicapp.data.local.PlaylistTrackCrossRef
import com.personal.musicapp.data.model.AlbumGroup
import com.personal.musicapp.data.model.ArtistGroup
import com.personal.musicapp.data.model.FolderGroup
import com.personal.musicapp.data.model.MoodCategory
import com.personal.musicapp.data.model.Track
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
    val trackMoods: Map<Long, Set<MoodCategory>> = emptyMap(),
    val moodCheckIns: List<MoodCheckInEntity> = emptyList(),
    val searchQuery: String = "",
    val isScanning: Boolean = false,
    val totalPlays: Int = 0,
    val recentHistory: List<PlayHistoryEntity> = emptyList()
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

    private val baseLibraryFlow = combine(
        _scannedTracks,
        _searchQuery,
        _isScanning,
        dao.observeFavoriteTrackIds().map { it.toSet() }
    ) { tracks, query, scanning, favorites ->
        val trimmed = query.trim()
        val filtered = if (trimmed.isEmpty()) {
            tracks
        } else {
            tracks.filter {
                it.title.contains(trimmed, ignoreCase = true) ||
                    it.artist.contains(trimmed, ignoreCase = true) ||
                    it.album.contains(trimmed, ignoreCase = true) ||
                    it.folderName.contains(trimmed, ignoreCase = true)
            }
        }

        val albums = filtered.groupBy { it.albumId }.map { (albumId, list) ->
            val first = list.first()
            AlbumGroup(
                albumId = albumId,
                name = first.album,
                artist = first.artist,
                albumArtUri = first.albumArtUri,
                tracks = list
            )
        }.sortedBy { it.name.lowercase() }

        val artists = filtered.groupBy { it.artist }.map { (artistName, list) ->
            ArtistGroup(
                name = artistName,
                albumArtUri = list.firstOrNull()?.albumArtUri,
                tracks = list
            )
        }.sortedBy { it.name.lowercase() }

        val folders = filtered.groupBy { it.folderPath }.map { (path, list) ->
            FolderGroup(
                folderPath = path,
                folderName = list.first().folderName,
                tracks = list
            )
        }.sortedBy { it.folderName.lowercase() }

        LibraryUiState(
            allTracks = tracks,
            filteredTracks = filtered,
            albums = albums,
            artists = artists,
            folders = folders,
            favoriteIds = favorites,
            searchQuery = query,
            isScanning = scanning
        )
    }

    private val playlistsFlow = combine(
        dao.observePlaylists(),
        dao.observeAllPlaylistTracks(),
        _scannedTracks
    ) { playlists, crossRefs, tracks ->
        val trackMap = tracks.associateBy { it.id }
        val refsByPlaylist = crossRefs.groupBy { it.playlistId }
        playlists.map { pl ->
            val plTracks = refsByPlaylist[pl.id]
                .orEmpty()
                .mapNotNull { trackMap[it.trackId] }
            PlaylistWithTracks(playlist = pl, tracks = plTracks)
        }
    }

    private val moodsFlow = combine(
        dao.observeAllTrackMoods(),
        dao.observeMoodCheckIns(30)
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
        dao.observeTotalPlays(),
        dao.observeRecentHistory(30)
    ) { base, playlists, (trackMoods, checkIns), totalPlays, history ->
        base.copy(
            playlists = playlists,
            trackMoods = trackMoods,
            moodCheckIns = checkIns,
            totalPlays = totalPlays,
            recentHistory = history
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

        // Propagate optional SAF lyrics folder URI & Crossfade seconds from DataStore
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
                .map { it.crossfadeSeconds }
                .distinctUntilChanged()
                .collect { seconds ->
                    audioLabEngine.setCrossfadeSeconds(seconds)
                }
        }
    }

    fun scanLibrary() {
        if (_isScanning.value) return
        viewModelScope.launch {
            _isScanning.value = true
            val found = scanner.scanAudioFiles()
            _scannedTracks.value = found
            playerController.updateTrackCatalog(found)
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

    // --- DSP Lab Controls ---
    fun applyDspPreset(preset: DspPreset) = audioLabEngine.applyPreset(preset)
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

    fun setCrossfadeSeconds(seconds: Int) {
        audioLabEngine.setCrossfadeSeconds(seconds)
        viewModelScope.launch { prefsRepo.setCrossfadeSeconds(seconds) }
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

    fun setLyricsTreeUri(uriString: String?) {
        viewModelScope.launch { prefsRepo.setLyricsTreeUri(uriString) }
    }

    private fun todayIsoDate(): String = LocalDate.now().toString()
}
