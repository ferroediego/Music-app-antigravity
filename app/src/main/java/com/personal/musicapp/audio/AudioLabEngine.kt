package com.personal.musicapp.audio

import android.content.Context
import android.media.audiofx.Equalizer
import android.media.audiofx.PresetReverb
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.compose.runtime.Immutable
import androidx.media3.common.AuxEffectInfo
import androidx.media3.common.C
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.personal.musicapp.data.local.CustomDspPresetEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class DspPreset(val label: String) {
    NORMAL("Normal"),
    SPEED_UP("Speed Up"),
    SLOWED_REVERB("Slowed + Reverb"),
    NIGHTCORE("Nightcore"),
    CUSTOM("Personalizado")
}

enum class ReverbLevel(
    val label: String,
    val nativePreset: Short,
    val sendLevel: Float
) {
    OFF("Off", PresetReverb.PRESET_NONE, 0f),
    SMALL_ROOM("Sala", PresetReverb.PRESET_SMALLROOM, 0.45f),
    MEDIUM_HALL("Médio", PresetReverb.PRESET_MEDIUMHALL, 0.72f),
    LARGE_HALL("Hall", PresetReverb.PRESET_LARGEHALL, 0.88f),
    PLATE("Plate", PresetReverb.PRESET_PLATE, 0.65f)
}

@Immutable
data class EqBandState(
    val index: Short,
    val centerFreqHz: Int,
    val levelMb: Short,
    val minMb: Short,
    val maxMb: Short
) {
    val freqLabel: String
        get() = if (centerFreqHz >= 1000) {
            val khz = centerFreqHz / 1000f
            if (khz % 1f == 0f) "${khz.toInt()} kHz" else "%.1f kHz".format(khz)
        } else {
            "$centerFreqHz Hz"
        }
}

@Immutable
data class DspUiState(
    val speed: Float = 1.0f,
    val pitch: Float = 1.0f,
    val linkSpeedPitch: Boolean = false,
    val activePreset: DspPreset = DspPreset.NORMAL,
    val activeCustomPresetId: Long? = null,
    val activeCustomPresetName: String? = null,
    val reverbLevel: ReverbLevel = ReverbLevel.OFF,
    val eqEnabled: Boolean = false,
    val eqBands: List<EqBandState> = emptyList(),
    val eqSupported: Boolean = true,
    val reverbSupported: Boolean = true,
    val audio8DEnabled: Boolean = false,
    val audio8DRotationHz: Float = 0.14f,
    val ambientVolumes: Map<AmbientLayer, Float> = AmbientLayer.entries.associateWith { 0f },
    val ambientMasterVolume: Float = 1.0f,
    val fadeOutSeconds: Int = 0,
    val fadeInSeconds: Int = 0,
    val automationOverrideActive: Boolean = false
)

/**
 * Shared real-time DSP engine coordinating ExoPlayer PlaybackParameters,
 * native Android Equalizer & PresetReverb, custom Audio8DProcessor, AmbientMixer,
 * custom manual presets, transient Speed Automation overrides, and Fade settings.
 */
@OptIn(UnstableApi::class)
class AudioLabEngine(context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    val audio8DProcessor = Audio8DProcessor()
    val ambientMixer = AmbientMixer(context.applicationContext)

    private var attachedPlayer: ExoPlayer? = null
    private var equalizer: Equalizer? = null
    private var presetReverb: PresetReverb? = null
    private var currentAudioSessionId: Int = C.AUDIO_SESSION_ID_UNSET
    private var pendingEqBandLevels: Map<Short, Short> = emptyMap()

    @Volatile
    private var automationOverrideSpeedPitch: Pair<Float, Float>? = null

    private val _state = MutableStateFlow(DspUiState())
    val state: StateFlow<DspUiState> = _state.asStateFlow()

    private val _audioSessionId = MutableStateFlow(C.AUDIO_SESSION_ID_UNSET)
    val audioSessionId: StateFlow<Int> = _audioSessionId.asStateFlow()

    private val playerListener = object : Player.Listener {
        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            if (audioSessionId != C.AUDIO_SESSION_ID_UNSET && audioSessionId != 0) {
                initNativeEffects(audioSessionId)
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            ambientMixer.onMusicPlayingChanged(isPlaying)
        }
    }

    fun attachPlayer(player: ExoPlayer) {
        runOnMain {
            attachedPlayer?.removeListener(playerListener)
            attachedPlayer = player
            player.addListener(playerListener)

            val sessionId = player.audioSessionId
            if (sessionId != C.AUDIO_SESSION_ID_UNSET && sessionId != 0) {
                initNativeEffects(sessionId)
            }

            val override = automationOverrideSpeedPitch
            if (override != null) {
                applyPlaybackParametersToPlayer(override.first, override.second)
            } else {
                applyPlaybackParametersToPlayer(_state.value.speed, _state.value.pitch)
            }
            ambientMixer.onMusicPlayingChanged(player.isPlaying)
        }
    }

    fun detachPlayer() {
        runOnMain {
            attachedPlayer?.removeListener(playerListener)
            attachedPlayer = null
            releaseNativeEffects()
            ambientMixer.onMusicPlayingChanged(false)
        }
    }

    /**
     * Temporarily overrides Speed/Pitch for a track with active Speed Automation
     * without overwriting the user's global Lab Speed/Pitch or affecting Reverb/EQ/8D/Ambient.
     */
    fun applyTransientSpeedAutomation(speed: Float, pitch: Float) {
        val s = speed.coerceIn(0.50f, 2.00f)
        val p = pitch.coerceIn(0.50f, 2.00f)
        automationOverrideSpeedPitch = s to p
        if (!_state.value.automationOverrideActive) {
            _state.update { it.copy(automationOverrideActive = true) }
        }
        applyPlaybackParametersToPlayer(s, p)
    }

    fun clearTransientSpeedAutomation() {
        if (automationOverrideSpeedPitch != null || _state.value.automationOverrideActive) {
            automationOverrideSpeedPitch = null
            _state.update { it.copy(automationOverrideActive = false) }
            val st = _state.value
            applyPlaybackParametersToPlayer(st.speed, st.pitch)
        }
    }

    fun setLinkSpeedPitch(linked: Boolean) {
        _state.update { current ->
            val newPitch = if (linked) current.speed else current.pitch
            current.copy(
                linkSpeedPitch = linked,
                pitch = newPitch,
                activeCustomPresetId = null,
                activeCustomPresetName = null
            )
        }
        if (automationOverrideSpeedPitch == null) {
            val st = _state.value
            applyPlaybackParametersToPlayer(st.speed, st.pitch)
        }
    }

    fun setSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.50f, 2.00f)
        _state.update { current ->
            val newPitch = if (current.linkSpeedPitch) clamped else current.pitch
            current.copy(
                speed = clamped,
                pitch = newPitch,
                activePreset = DspPreset.CUSTOM,
                activeCustomPresetId = null,
                activeCustomPresetName = null
            )
        }
        if (automationOverrideSpeedPitch == null) {
            val st = _state.value
            applyPlaybackParametersToPlayer(st.speed, st.pitch)
        }
    }

    fun setPitch(pitch: Float) {
        val clamped = pitch.coerceIn(0.50f, 2.00f)
        _state.update { current ->
            val newSpeed = if (current.linkSpeedPitch) clamped else current.speed
            current.copy(
                speed = newSpeed,
                pitch = clamped,
                activePreset = DspPreset.CUSTOM,
                activeCustomPresetId = null,
                activeCustomPresetName = null
            )
        }
        if (automationOverrideSpeedPitch == null) {
            val st = _state.value
            applyPlaybackParametersToPlayer(st.speed, st.pitch)
        }
    }

    fun applyPreset(preset: DspPreset) {
        when (preset) {
            DspPreset.NORMAL -> {
                _state.update {
                    it.copy(
                        speed = 1.0f,
                        pitch = 1.0f,
                        reverbLevel = ReverbLevel.OFF,
                        activePreset = DspPreset.NORMAL,
                        activeCustomPresetId = null,
                        activeCustomPresetName = null
                    )
                }
            }
            DspPreset.SPEED_UP -> {
                _state.update {
                    it.copy(
                        speed = 1.20f,
                        pitch = 1.15f,
                        reverbLevel = ReverbLevel.OFF,
                        activePreset = DspPreset.SPEED_UP,
                        activeCustomPresetId = null,
                        activeCustomPresetName = null
                    )
                }
            }
            DspPreset.SLOWED_REVERB -> {
                _state.update {
                    it.copy(
                        speed = 0.85f,
                        pitch = 0.85f,
                        linkSpeedPitch = true,
                        reverbLevel = ReverbLevel.MEDIUM_HALL,
                        activePreset = DspPreset.SLOWED_REVERB,
                        activeCustomPresetId = null,
                        activeCustomPresetName = null
                    )
                }
            }
            DspPreset.NIGHTCORE -> {
                _state.update {
                    it.copy(
                        speed = 1.25f,
                        pitch = 1.25f,
                        linkSpeedPitch = true,
                        reverbLevel = ReverbLevel.OFF,
                        activePreset = DspPreset.NIGHTCORE,
                        activeCustomPresetId = null,
                        activeCustomPresetName = null
                    )
                }
            }
            DspPreset.CUSTOM -> Unit
        }
        val st = _state.value
        if (automationOverrideSpeedPitch == null) {
            applyPlaybackParametersToPlayer(st.speed, st.pitch)
        }
        applyReverbToPlayer(st.reverbLevel)
    }

    fun applyCustomPreset(preset: CustomDspPresetEntity) {
        val reverb = runCatching { ReverbLevel.valueOf(preset.reverbPreset) }
            .getOrDefault(ReverbLevel.OFF)
        val parsedEq = DspPresetSerializer.deserializeEqBands(preset.eqBandsSerialized)
        pendingEqBandLevels = parsedEq

        val master = preset.ambientMasterVolume.coerceIn(0f, 1.5f)
        val ambientMap = mapOf(
            AmbientLayer.RAIN to preset.rainVolume.coerceIn(0f, 1f),
            AmbientLayer.WIND to preset.windVolume.coerceIn(0f, 1f),
            AmbientLayer.FIREPLACE to preset.fireplaceVolume.coerceIn(0f, 1f),
            AmbientLayer.VINYL to preset.vinylVolume.coerceIn(0f, 1f)
        )

        audio8DProcessor.enabled = preset.audio8DEnabled
        audio8DProcessor.rotationHz = preset.audio8DRotationHz.coerceIn(0.05f, 0.50f)

        ambientMixer.setMasterVolume(master)
        ambientMap.forEach { (layer, vol) ->
            ambientMixer.setLayerVolume(layer, vol)
        }

        _state.update { current ->
            val updatedBands = current.eqBands.map { band ->
                val target = parsedEq[band.index] ?: band.levelMb
                band.copy(levelMb = target.coerceIn(band.minMb, band.maxMb))
            }
            current.copy(
                speed = preset.speed.coerceIn(0.50f, 2.00f),
                pitch = preset.pitch.coerceIn(0.50f, 2.00f),
                linkSpeedPitch = preset.linkSpeedPitch,
                activePreset = DspPreset.CUSTOM,
                activeCustomPresetId = preset.id,
                activeCustomPresetName = preset.name,
                reverbLevel = reverb,
                eqEnabled = preset.eqEnabled,
                eqBands = updatedBands,
                audio8DEnabled = preset.audio8DEnabled,
                audio8DRotationHz = preset.audio8DRotationHz.coerceIn(0.05f, 0.50f),
                ambientVolumes = ambientMap,
                ambientMasterVolume = master
            )
        }

        val st = _state.value
        if (automationOverrideSpeedPitch == null) {
            applyPlaybackParametersToPlayer(st.speed, st.pitch)
        }
        applyReverbToPlayer(reverb)
        runOnMain {
            runCatching {
                equalizer?.let { eq ->
                    eq.enabled = preset.eqEnabled
                    parsedEq.forEach { (idx, lvl) ->
                        if (idx in 0 until eq.numberOfBands) {
                            val range = eq.bandLevelRange
                            val minMb = range.getOrElse(0) { (-1500).toShort() }
                            val maxMb = range.getOrElse(1) { (1500).toShort() }
                            eq.setBandLevel(idx, lvl.coerceIn(minMb, maxMb))
                        }
                    }
                }
            }
        }
    }

    fun captureCurrentAsPresetEntity(name: String, existingId: Long = 0L): CustomDspPresetEntity {
        val st = _state.value
        return CustomDspPresetEntity(
            id = existingId,
            name = name.trim(),
            speed = st.speed,
            pitch = st.pitch,
            linkSpeedPitch = st.linkSpeedPitch,
            reverbPreset = st.reverbLevel.name,
            eqEnabled = st.eqEnabled,
            eqBandsSerialized = DspPresetSerializer.serializeEqBands(st.eqBands),
            audio8DEnabled = st.audio8DEnabled,
            audio8DRotationHz = st.audio8DRotationHz,
            rainVolume = st.ambientVolumes[AmbientLayer.RAIN] ?: 0f,
            windVolume = st.ambientVolumes[AmbientLayer.WIND] ?: 0f,
            fireplaceVolume = st.ambientVolumes[AmbientLayer.FIREPLACE] ?: 0f,
            vinylVolume = st.ambientVolumes[AmbientLayer.VINYL] ?: 0f,
            ambientMasterVolume = st.ambientMasterVolume
        )
    }

    fun setReverbLevel(level: ReverbLevel) {
        _state.update {
            it.copy(
                reverbLevel = level,
                activePreset = if (it.activePreset == DspPreset.NORMAL && level == ReverbLevel.OFF) {
                    DspPreset.NORMAL
                } else {
                    DspPreset.CUSTOM
                },
                activeCustomPresetId = null,
                activeCustomPresetName = null
            )
        }
        applyReverbToPlayer(level)
    }

    fun setEqEnabled(enabled: Boolean) {
        _state.update { it.copy(eqEnabled = enabled, activeCustomPresetId = null, activeCustomPresetName = null) }
        runOnMain {
            runCatching { equalizer?.enabled = enabled }
        }
    }

    fun setEqBandLevel(bandIndex: Short, levelMb: Short) {
        _state.update { current ->
            val updated = current.eqBands.map { band ->
                if (band.index == bandIndex) {
                    band.copy(levelMb = levelMb.coerceIn(band.minMb, band.maxMb))
                } else {
                    band
                }
            }
            current.copy(eqBands = updated, activeCustomPresetId = null, activeCustomPresetName = null)
        }
        runOnMain {
            runCatching {
                equalizer?.setBandLevel(bandIndex, levelMb)
            }
        }
    }

    fun resetEqFlat() {
        pendingEqBandLevels = emptyMap()
        _state.update { current ->
            current.copy(
                eqBands = current.eqBands.map { it.copy(levelMb = 0) },
                activeCustomPresetId = null,
                activeCustomPresetName = null
            )
        }
        runOnMain {
            runCatching {
                equalizer?.let { eq ->
                    for (i in 0 until eq.numberOfBands) {
                        eq.setBandLevel(i.toShort(), 0)
                    }
                }
            }
        }
    }

    fun setAudio8DEnabled(enabled: Boolean) {
        audio8DProcessor.enabled = enabled
        _state.update { it.copy(audio8DEnabled = enabled, activeCustomPresetId = null, activeCustomPresetName = null) }
    }

    fun setAudio8DRotationHz(hz: Float) {
        val clamped = hz.coerceIn(0.05f, 0.50f)
        audio8DProcessor.rotationHz = clamped
        _state.update { it.copy(audio8DRotationHz = clamped, activeCustomPresetId = null, activeCustomPresetName = null) }
    }

    fun setAmbientVolume(layer: AmbientLayer, volume: Float) {
        val applied = ambientMixer.setLayerVolume(layer, volume)
        _state.update { current ->
            current.copy(
                ambientVolumes = current.ambientVolumes + (layer to applied),
                activeCustomPresetId = null,
                activeCustomPresetName = null
            )
        }
    }

    fun toggleAmbientMute(layer: AmbientLayer) {
        val applied = ambientMixer.toggleLayerMute(layer)
        _state.update { current ->
            current.copy(
                ambientVolumes = current.ambientVolumes + (layer to applied),
                activeCustomPresetId = null,
                activeCustomPresetName = null
            )
        }
    }

    fun setAmbientMasterVolume(master: Float) {
        val applied = ambientMixer.setMasterVolume(master)
        _state.update { current ->
            current.copy(ambientMasterVolume = applied)
        }
    }

    fun resetAllAmbient() {
        ambientMixer.resetAll()
        _state.update { current ->
            current.copy(
                ambientVolumes = AmbientLayer.entries.associateWith { 0f },
                activeCustomPresetId = null,
                activeCustomPresetName = null
            )
        }
    }

    fun setFadeOutSeconds(seconds: Int) {
        _state.update { it.copy(fadeOutSeconds = seconds.coerceIn(0, 10)) }
    }

    fun setFadeInSeconds(seconds: Int) {
        _state.update { it.copy(fadeInSeconds = seconds.coerceIn(0, 10)) }
    }

    fun onMusicPlayingChanged(isPlaying: Boolean) {
        ambientMixer.onMusicPlayingChanged(isPlaying)
    }

    private fun initNativeEffects(sessionId: Int) {
        if (sessionId == currentAudioSessionId && (equalizer != null || presetReverb != null)) {
            return
        }
        releaseNativeEffects()
        currentAudioSessionId = sessionId
        _audioSessionId.value = sessionId

        var eqOk = false
        val bands = mutableListOf<EqBandState>()
        runCatching {
            val eq = Equalizer(0, sessionId)
            val range = eq.bandLevelRange
            val minMb = range.getOrElse(0) { (-1500).toShort() }
            val maxMb = range.getOrElse(1) { (1500).toShort() }
            val existingBands = _state.value.eqBands.associateBy { it.index }

            for (i in 0 until eq.numberOfBands) {
                val idx = i.toShort()
                val freqHz = (eq.getCenterFreq(idx) / 1000).coerceAtLeast(30)
                val targetLevel = pendingEqBandLevels[idx]
                    ?: existingBands[idx]?.levelMb
                    ?: eq.getBandLevel(idx)
                val clamped = targetLevel.coerceIn(minMb, maxMb)
                eq.setBandLevel(idx, clamped)
                bands.add(
                    EqBandState(
                        index = idx,
                        centerFreqHz = freqHz,
                        levelMb = clamped,
                        minMb = minMb,
                        maxMb = maxMb
                    )
                )
            }
            eq.enabled = _state.value.eqEnabled
            equalizer = eq
            eqOk = true
        }

        var reverbOk = false
        runCatching {
            val rev = PresetReverb(0, sessionId)
            presetReverb = rev
            reverbOk = true
        }

        _state.update {
            it.copy(
                eqSupported = eqOk,
                reverbSupported = reverbOk,
                eqBands = if (bands.isNotEmpty()) bands else it.eqBands
            )
        }
        applyReverbToPlayer(_state.value.reverbLevel)
    }

    private fun applyPlaybackParametersToPlayer(speed: Float, pitch: Float) {
        runOnMain {
            runCatching {
                attachedPlayer?.playbackParameters = PlaybackParameters(speed, pitch)
            }
        }
    }

    private fun applyReverbToPlayer(level: ReverbLevel) {
        runOnMain {
            runCatching {
                val rev = presetReverb ?: return@runCatching
                val player = attachedPlayer ?: return@runCatching
                if (level == ReverbLevel.OFF) {
                    rev.preset = PresetReverb.PRESET_NONE
                    rev.enabled = false
                    player.setAuxEffectInfo(AuxEffectInfo(AuxEffectInfo.NO_AUX_EFFECT_ID, 0f))
                } else {
                    rev.preset = level.nativePreset
                    rev.enabled = true
                    player.setAuxEffectInfo(AuxEffectInfo(rev.id, level.sendLevel))
                }
            }
        }
    }

    private fun releaseNativeEffects() {
        runCatching { equalizer?.release() }
        runCatching { presetReverb?.release() }
        equalizer = null
        presetReverb = null
        currentAudioSessionId = C.AUDIO_SESSION_ID_UNSET
        _audioSessionId.value = C.AUDIO_SESSION_ID_UNSET
    }

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }
}
