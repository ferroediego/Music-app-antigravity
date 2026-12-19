package com.personal.musicapp.audio

import android.content.ComponentName
import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import com.personal.musicapp.data.local.MusicDao
import com.personal.musicapp.data.model.LrcLine
import com.personal.musicapp.data.model.SpeedAutomationEvaluator
import com.personal.musicapp.data.model.Track
import com.personal.musicapp.data.model.TrackSpeedAutomation
import com.personal.musicapp.data.scanner.LrcParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs

@Immutable
data class PlaybackUiState(
    val currentTrack: Track? = null,
    val queue: List<Track> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val loopAB: LoopABState = LoopABState(),
    val sleepTimer: SleepTimerState = SleepTimerState(),
    val lyrics: List<LrcLine> = emptyList()
)

class PlayerController(
    private val context: Context,
    private val musicDao: MusicDao,
    private val audioLabEngine: AudioLabEngine
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val loopABController = LoopABController()
    private val sleepTimerController = SleepTimerController()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var progressJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var lyricsJob: Job? = null

    private var tracksById: Map<Long, Track> = emptyMap()
    private var activeQueue: List<Track> = emptyList()
    private var speedAutomationsByTrackId: Map<Long, TrackSpeedAutomation> = emptyMap()
    private var lyricsTreeUri: String? = null

    // Speed automation throttling (minimum 90ms between PlaybackParameters updates for Snapdragon 680)
    private var lastAutomationUpdateWallMs: Long = 0L
    private var lastAutomatedSpeed: Float = Float.NaN
    private var lastAutomatedPitch: Float = Float.NaN

    // Combined volume gains: effectiveVolume = transitionVolumeGain * sleepTimerVolumeGain
    private var sleepTimerVolumeGain: Float = 1f
    private var transitionVolumeGain: Float = 1f
    private var fadeInPending: Boolean = false

    // 50% rule tracking state for the current track playback instance
    private var trackedPlayTrackId: Long? = null
    private var accumulatedListenMs: Long = 0L
    private var playRecordedForCurrentSession: Boolean = false

    // Event-driven widget refresh hook (zero polling)
    var onPlaybackEventForWidgets: (() -> Unit)? = null

    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { it.copy(isPlaying = isPlaying) }
            audioLabEngine.onMusicPlayingChanged(isPlaying)
            if (isPlaying) {
                startProgressLoop()
            } else {
                stopProgressLoop()
                if (!fadeInPending) {
                    transitionVolumeGain = 1f
                    applyEffectiveVolume()
                }
            }
            onPlaybackEventForWidgets?.invoke()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (sleepTimerController.state.stopAtEndOfTrack &&
                reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO
            ) {
                mediaController?.pause()
                cancelSleepTimer()
            } else if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                val fadeInSec = audioLabEngine.state.value.fadeInSeconds
                if (fadeInSec > 0) {
                    fadeInPending = true
                    transitionVolumeGain = 0f
                    applyEffectiveVolume()
                } else {
                    fadeInPending = false
                    transitionVolumeGain = 1f
                    applyEffectiveVolume()
                }
            } else {
                restoreVolumeToFull()
            }

            resetAutomationTracking()
            resetLoopAndFiftyPercentTracker()
            syncStateFromPlayer()
            evaluateSpeedAutomationNow(forceApply = true)
            loadLyricsForCurrentTrack()
            onPlaybackEventForWidgets?.invoke()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED && sleepTimerController.state.stopAtEndOfTrack) {
                cancelSleepTimer()
            }
            if (playbackState == Player.STATE_ENDED || playbackState == Player.STATE_IDLE) {
                restoreVolumeToFull()
            }
            syncStateFromPlayer()
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            _state.update { it.copy(shuffleEnabled = shuffleModeEnabled) }
            onPlaybackEventForWidgets?.invoke()
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            _state.update { it.copy(repeatMode = repeatMode) }
        }
    }

    fun connect() {
        if (controllerFuture != null) return
        val token = SessionToken(context, ComponentName(context, MusicPlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                runCatching {
                    val controller = future.get()
                    mediaController = controller
                    controller.addListener(playerListener)
                    syncStateFromPlayer()
                    evaluateSpeedAutomationNow(forceApply = true)
                    if (controller.isPlaying) startProgressLoop()
                    loadLyricsForCurrentTrack()
                    onPlaybackEventForWidgets?.invoke()
                }
            },
            MoreExecutors.directExecutor()
        )
    }

    fun updateTrackCatalog(tracks: List<Track>) {
        tracksById = tracks.associateBy { it.id }
        syncStateFromPlayer()
    }

    fun updateSpeedAutomations(automations: Map<Long, TrackSpeedAutomation>) {
        speedAutomationsByTrackId = automations
        evaluateSpeedAutomationNow(forceApply = true)
    }

    fun updateLyricsTreeUri(uriString: String?) {
        if (lyricsTreeUri != uriString) {
            lyricsTreeUri = uriString
            loadLyricsForCurrentTrack()
        }
    }

    fun playQueue(tracks: List<Track>, startIndex: Int = 0) {
        val controller = mediaController ?: return
        if (tracks.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, tracks.lastIndex)
        activeQueue = tracks
        restoreVolumeToFull()
        resetAutomationTracking()
        resetLoopAndFiftyPercentTracker()

        val mediaItems = tracks.map { it.toMediaItem() }
        controller.setMediaItems(mediaItems, safeIndex, 0L)
        controller.prepare()
        controller.play()
        syncStateFromPlayer()
        evaluateSpeedAutomationNow(forceApply = true)
        loadLyricsForCurrentTrack()
        onPlaybackEventForWidgets?.invoke()
    }

    fun appendTracksToQueue(tracks: List<Track>) {
        val controller = mediaController ?: return
        if (tracks.isEmpty()) return
        if (controller.mediaItemCount == 0) {
            playQueue(tracks, 0)
            return
        }
        activeQueue = activeQueue + tracks
        controller.addMediaItems(tracks.map { it.toMediaItem() })
        syncStateFromPlayer()
    }

    fun playTrackAtQueueIndex(index: Int) {
        val controller = mediaController ?: return
        if (index in 0 until controller.mediaItemCount) {
            restoreVolumeToFull()
            resetAutomationTracking()
            resetLoopAndFiftyPercentTracker()
            controller.seekToDefaultPosition(index)
            controller.play()
            syncStateFromPlayer()
            evaluateSpeedAutomationNow(forceApply = true)
            loadLyricsForCurrentTrack()
            onPlaybackEventForWidgets?.invoke()
        }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val controller = mediaController ?: return
        val count = controller.mediaItemCount
        if (fromIndex !in 0 until count || toIndex !in 0 until count || fromIndex == toIndex) return

        controller.moveMediaItem(fromIndex, toIndex)
        if (fromIndex in activeQueue.indices && toIndex in activeQueue.indices) {
            activeQueue = activeQueue.toMutableList().apply {
                val moved = removeAt(fromIndex)
                add(toIndex, moved)
            }
        }
        syncStateFromPlayer()
    }

    fun removeFromQueue(index: Int) {
        val controller = mediaController ?: return
        if (index in 0 until controller.mediaItemCount) {
            controller.removeMediaItem(index)
            if (index in activeQueue.indices) {
                activeQueue = activeQueue.toMutableList().apply { removeAt(index) }
            }
            syncStateFromPlayer()
        }
    }

    fun togglePlayPause() {
        val controller = mediaController ?: return
        if (controller.isPlaying) {
            controller.pause()
        } else {
            if (controller.playbackState == Player.STATE_ENDED && controller.mediaItemCount > 0) {
                controller.seekToDefaultPosition(0)
            }
            controller.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val controller = mediaController ?: return
        val safePos = positionMs.coerceAtLeast(0L)
        transitionVolumeGain = 1f
        fadeInPending = false
        applyEffectiveVolume()
        controller.seekTo(safePos)
        _state.update { it.copy(positionMs = safePos) }
        evaluateSpeedAutomationNow(forceApply = true, overridePosMs = safePos)
    }

    fun skipNext() {
        val controller = mediaController ?: return
        restoreVolumeToFull()
        if (controller.hasNextMediaItem()) {
            controller.seekToNextMediaItem()
        } else if (controller.mediaItemCount > 0) {
            controller.seekToDefaultPosition(0)
        }
        controller.play()
    }

    fun skipPrevious() {
        val controller = mediaController ?: return
        restoreVolumeToFull()
        if (controller.currentPosition > 3_500L) {
            controller.seekTo(0L)
        } else if (controller.hasPreviousMediaItem()) {
            controller.seekToPreviousMediaItem()
        } else {
            controller.seekTo(0L)
        }
    }

    fun toggleShuffle() {
        val controller = mediaController ?: return
        controller.shuffleModeEnabled = !controller.shuffleModeEnabled
    }

    fun cycleRepeatMode() {
        val controller = mediaController ?: return
        controller.repeatMode = when (controller.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    // --- Loop A-B ---
    fun setLoopPointA() {
        val pos = mediaController?.currentPosition ?: _state.value.positionMs
        val updated = loopABController.setPointA(pos)
        _state.update { it.copy(loopAB = updated) }
    }

    fun setLoopPointB() {
        val pos = mediaController?.currentPosition ?: _state.value.positionMs
        val updated = loopABController.setPointB(pos)
        _state.update { it.copy(loopAB = updated) }
    }

    fun clearLoopAB() {
        val updated = loopABController.clear()
        _state.update { it.copy(loopAB = updated) }
    }

    // --- Sleep Timer ---
    fun startSleepTimer(minutes: Int) {
        sleepTimerVolumeGain = 1f
        applyEffectiveVolume()
        val updated = sleepTimerController.startMinutes(minutes)
        _state.update { it.copy(sleepTimer = updated) }
        startSleepTimerLoop()
    }

    fun startSleepTimerEndOfTrack() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        sleepTimerVolumeGain = 1f
        applyEffectiveVolume()
        val updated = sleepTimerController.startEndOfTrack()
        _state.update { it.copy(sleepTimer = updated) }
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        sleepTimerVolumeGain = 1f
        applyEffectiveVolume()
        val updated = sleepTimerController.cancel()
        _state.update { it.copy(sleepTimer = updated) }
    }

    fun onFadeSettingsChanged() {
        val dsp = audioLabEngine.state.value
        if (dsp.fadeOutSeconds == 0 && dsp.fadeInSeconds == 0) {
            transitionVolumeGain = 1f
            fadeInPending = false
            applyEffectiveVolume()
        }
    }

    private fun resetAutomationTracking() {
        lastAutomationUpdateWallMs = 0L
        lastAutomatedSpeed = Float.NaN
        lastAutomatedPitch = Float.NaN
    }

    private fun evaluateSpeedAutomationNow(
        forceApply: Boolean = false,
        overridePosMs: Long? = null
    ): Boolean {
        val track = _state.value.currentTrack
        val automation = track?.let { speedAutomationsByTrackId[it.id] }
        if (automation == null || !automation.enabled || automation.segments.isEmpty()) {
            audioLabEngine.clearTransientSpeedAutomation()
            resetAutomationTracking()
            return false
        }

        val nowWall = System.currentTimeMillis()
        if (!forceApply && (nowWall - lastAutomationUpdateWallMs) < 90L) {
            return true
        }

        val posMs = overridePosMs ?: mediaController?.currentPosition ?: _state.value.positionMs
        val (targetSpeed, targetPitch) = SpeedAutomationEvaluator.evaluateAt(automation.segments, posMs)

        val changedEnough = forceApply ||
            lastAutomatedSpeed.isNaN() ||
            abs(targetSpeed - lastAutomatedSpeed) >= 0.005f ||
            abs(targetPitch - lastAutomatedPitch) >= 0.005f

        if (changedEnough) {
            lastAutomationUpdateWallMs = nowWall
            lastAutomatedSpeed = targetSpeed
            lastAutomatedPitch = targetPitch
            audioLabEngine.applyTransientSpeedAutomation(targetSpeed, targetPitch)
        }
        return true
    }

    private fun restoreVolumeToFull() {
        sleepTimerVolumeGain = 1f
        transitionVolumeGain = 1f
        fadeInPending = false
        mediaController?.volume = 1f
    }

    private fun applyEffectiveVolume() {
        val effective = (sleepTimerVolumeGain * transitionVolumeGain).coerceIn(0f, 1f)
        mediaController?.volume = effective
    }

    private fun startSleepTimerLoop() {
        sleepTimerJob?.cancel()
        sleepTimerJob = scope.launch {
            while (isActive) {
                val tick = sleepTimerController.tick()
                _state.update { it.copy(sleepTimer = tick.state) }
                if (tick.shouldPauseNow) {
                    mediaController?.pause()
                    sleepTimerVolumeGain = 1f
                    applyEffectiveVolume()
                    break
                } else {
                    sleepTimerVolumeGain = tick.volumeMultiplier
                    applyEffectiveVolume()
                }
                delay(250L)
            }
        }
    }

    private fun resetLoopAndFiftyPercentTracker() {
        val cleared = loopABController.clear()
        _state.update { it.copy(loopAB = cleared) }
        trackedPlayTrackId = null
        accumulatedListenMs = 0L
        playRecordedForCurrentSession = false
    }

    private fun syncStateFromPlayer() {
        val controller = mediaController ?: return
        val count = controller.mediaItemCount
        val resolvedQueue = if (count > 0) {
            List(count) { idx ->
                val item = controller.getMediaItemAt(idx)
                val id = item.mediaId.toLongOrNull()
                (id?.let { tracksById[it] }) ?: activeQueue.getOrNull(idx)
            }.filterNotNull()
        } else {
            emptyList()
        }

        val currentIdx = controller.currentMediaItemIndex.takeIf { it in resolvedQueue.indices } ?: -1
        val currentTrack = resolvedQueue.getOrNull(currentIdx)
        val duration = controller.duration.takeIf { it > 0 } ?: currentTrack?.durationMs ?: 0L

        _state.update {
            it.copy(
                currentTrack = currentTrack,
                queue = resolvedQueue,
                currentIndex = currentIdx,
                isPlaying = controller.isPlaying,
                positionMs = controller.currentPosition.coerceAtLeast(0L),
                durationMs = duration,
                shuffleEnabled = controller.shuffleModeEnabled,
                repeatMode = controller.repeatMode,
                loopAB = loopABController.state,
                sleepTimer = sleepTimerController.state
            )
        }
    }

    private fun loadLyricsForCurrentTrack() {
        val track = _state.value.currentTrack
        lyricsJob?.cancel()
        if (track == null) {
            _state.update { it.copy(lyrics = emptyList()) }
            return
        }
        val treeUri = lyricsTreeUri
        lyricsJob = scope.launch {
            val parsed = LrcParser.loadLyricsForTrack(
                context = context,
                audioFilePath = track.filePath,
                lyricsTreeUri = treeUri
            )
            _state.update { it.copy(lyrics = parsed) }
        }
    }

    private fun startProgressLoop() {
        if (progressJob?.isActive == true) return
        progressJob = scope.launch {
            var lastTickElapsedMs = 250L
            while (isActive) {
                val controller = mediaController
                var nextDelayMs = 250L
                if (controller != null && controller.isPlaying) {
                    val pos = controller.currentPosition.coerceAtLeast(0L)
                    val duration = controller.duration.takeIf { it > 0 }
                        ?: _state.value.currentTrack?.durationMs
                        ?: 0L

                    // Enforce A-B loop jump
                    val ab = loopABController.state
                    if (ab.shouldLoopBack(pos) && ab.pointAMs != null) {
                        controller.seekTo(ab.pointAMs)
                    }

                    // Enforce per-track Speed Automation timeline (throttled >= 90ms)
                    val hasAutomation = evaluateSpeedAutomationNow(forceApply = false, overridePosMs = pos)
                    if (hasAutomation) {
                        nextDelayMs = 95L
                    }

                    // Enforce perceptual quadratic Fade-out / Fade-in with adaptive 50ms / 250ms polling
                    val dsp = audioLabEngine.state.value
                    val fadeEval = FadeTransitionCalculator.evaluate(
                        positionMs = pos,
                        durationMs = duration,
                        fadeOutSeconds = dsp.fadeOutSeconds,
                        fadeInSeconds = dsp.fadeInSeconds,
                        fadeInActive = fadeInPending,
                        hasNextTrack = controller.hasNextMediaItem(),
                        loopABActive = ab.isActive,
                        repeatOneActive = controller.repeatMode == Player.REPEAT_MODE_ONE
                    )
                    fadeInPending = fadeEval.keepFadeInActive
                    if (transitionVolumeGain != fadeEval.gain) {
                        transitionVolumeGain = fadeEval.gain
                        applyEffectiveVolume()
                    }
                    if (fadeEval.inActiveWindow) {
                        nextDelayMs = 50L
                    }

                    // Enforce strict 50% valid play rule (once validated, store full track duration)
                    val track = _state.value.currentTrack
                    if (track != null && duration > 0L) {
                        if (trackedPlayTrackId != track.id) {
                            trackedPlayTrackId = track.id
                            accumulatedListenMs = 0L
                            playRecordedForCurrentSession = false
                        }
                        if (!playRecordedForCurrentSession) {
                            accumulatedListenMs += lastTickElapsedMs
                            val thresholdMs = (duration * 0.50).toLong().coerceAtLeast(10_000L)
                            if (accumulatedListenMs >= thresholdMs) {
                                playRecordedForCurrentSession = true
                                val fullTrackDur = track.durationMs.takeIf { it > 0L } ?: duration
                                scope.launch(Dispatchers.IO) {
                                    musicDao.recordValidPlay(
                                        trackId = track.id,
                                        trackTitle = track.title,
                                        trackArtist = track.artist,
                                        durationListenedMs = fullTrackDur
                                    )
                                }
                            }
                        }
                    }

                    _state.update {
                        it.copy(
                            positionMs = pos,
                            durationMs = duration
                        )
                    }
                }
                lastTickElapsedMs = nextDelayMs
                delay(nextDelayMs)
            }
        }
    }

    private fun stopProgressLoop() {
        progressJob?.cancel()
        progressJob = null
    }

    fun release() {
        stopProgressLoop()
        sleepTimerJob?.cancel()
        lyricsJob?.cancel()
        mediaController?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        mediaController = null
    }

    private fun Track.toMediaItem(): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setArtworkUri(albumArtUri)
            .build()

        return MediaItem.Builder()
            .setMediaId(id.toString())
            .setUri(uri)
            .setMediaMetadata(metadata)
            .build()
    }
}
