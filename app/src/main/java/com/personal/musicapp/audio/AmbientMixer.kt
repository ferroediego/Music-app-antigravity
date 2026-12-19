package com.personal.musicapp.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.audiofx.LoudnessEnhancer
import java.util.EnumMap
import kotlin.math.log10
import kotlin.math.roundToInt

enum class AmbientLayer(
    val key: String,
    val label: String,
    val assetPath: String
) {
    RAIN("rain", "Chuva", "ambient/rain.wav"),
    WIND("wind", "Vento", "ambient/wind.wav"),
    FIREPLACE("fireplace", "Lareira", "ambient/fireplace.wav"),
    VINYL("vinyl", "Vinil / Lo-Fi", "ambient/vinyl.wav")
}

data class AmbientEffectiveGain(
    val playerVolume: Float,
    val boostMillibels: Int,
    val linearGain: Float
)

object AmbientGainCalculator {

    /**
     * Scales an individual layer (0f..1f) by masterVolume (0f..1.5f).
     * Above 1.0x, caps MediaPlayer volume at 1.0f and computes a safe LoudnessEnhancer
     * boost in millibels (up to +450 mB / +4.5 dB) to keep ambient audible without distortion.
     */
    fun compute(layerVolume: Float, masterVolume: Float): AmbientEffectiveGain {
        val combined = (layerVolume.coerceIn(0f, 1f) * masterVolume.coerceIn(0f, 1.5f))
        if (combined <= 0.01f) {
            return AmbientEffectiveGain(playerVolume = 0f, boostMillibels = 0, linearGain = 0f)
        }
        val playerVol = combined.coerceAtMost(1f)
        val boostMb = if (combined > 1.0f) {
            (2000.0 * log10(combined.toDouble())).roundToInt().coerceIn(0, 450)
        } else {
            0
        }
        return AmbientEffectiveGain(
            playerVolume = playerVol,
            boostMillibels = boostMb,
            linearGain = combined
        )
    }
}

/**
 * Lightweight offline ambient loop mixer using bundled WAV assets in assets/ambient/.
 * Features:
 * - Master volume (0%..150%) with safe LoudnessEnhancer boost above 100%
 * - Per-layer mute memory (remembers previous volume when icon is tapped)
 * - Lazy allocation & immediate playback when raised > 0% while music is playing
 * - Releases both LoudnessEnhancer and MediaPlayer cleanly when lowered to 0%
 */
class AmbientMixer(private val context: Context) {

    private val players = EnumMap<AmbientLayer, MediaPlayer>(AmbientLayer::class.java)
    private val enhancers = EnumMap<AmbientLayer, LoudnessEnhancer>(AmbientLayer::class.java)
    private val volumes = EnumMap<AmbientLayer, Float>(AmbientLayer::class.java).apply {
        AmbientLayer.entries.forEach { put(it, 0f) }
    }
    private val rememberedVolumes = EnumMap<AmbientLayer, Float>(AmbientLayer::class.java).apply {
        AmbientLayer.entries.forEach { put(it, 0.45f) }
    }

    @Volatile
    private var masterVolume: Float = 1.0f

    @Volatile
    private var musicPlaying: Boolean = false

    @Synchronized
    fun setLayerVolume(layer: AmbientLayer, volume: Float): Float {
        val clamped = volume.coerceIn(0f, 1f)
        if (clamped > 0.01f) {
            rememberedVolumes[layer] = clamped
        }
        volumes[layer] = clamped
        applyLayerState(layer)
        return clamped
    }

    @Synchronized
    fun toggleLayerMute(layer: AmbientLayer): Float {
        val current = volumes[layer] ?: 0f
        return if (current > 0.01f) {
            rememberedVolumes[layer] = current
            setLayerVolume(layer, 0f)
        } else {
            val restored = (rememberedVolumes[layer] ?: 0.45f).coerceIn(0.10f, 1f)
            setLayerVolume(layer, restored)
        }
    }

    @Synchronized
    fun setMasterVolume(master: Float): Float {
        val clamped = master.coerceIn(0f, 1.5f)
        masterVolume = clamped
        AmbientLayer.entries.forEach { applyLayerState(it) }
        return clamped
    }

    @Synchronized
    fun resetAll() {
        AmbientLayer.entries.forEach { layer ->
            volumes[layer] = 0f
            releaseLayer(layer)
        }
    }

    @Synchronized
    fun onMusicPlayingChanged(isPlaying: Boolean) {
        musicPlaying = isPlaying
        if (isPlaying) {
            AmbientLayer.entries.forEach { applyLayerState(it) }
        } else {
            players.values.forEach { player ->
                runCatching {
                    if (player.isPlaying) player.pause()
                }
            }
        }
    }

    @Synchronized
    fun release() {
        AmbientLayer.entries.forEach { releaseLayer(it) }
    }

    private fun applyLayerState(layer: AmbientLayer) {
        val rawVol = volumes[layer] ?: 0f
        val effective = AmbientGainCalculator.compute(rawVol, masterVolume)

        if (effective.linearGain <= 0.01f) {
            releaseLayer(layer)
            return
        }

        val player = players[layer] ?: createLayerPlayer(layer)?.also { players[layer] = it } ?: return
        runCatching {
            player.setVolume(effective.playerVolume, effective.playerVolume)
            applyEnhancerBoost(layer, player.audioSessionId, effective.boostMillibels)
            if (musicPlaying && !player.isPlaying) {
                player.start()
            }
        }
    }

    private fun applyEnhancerBoost(layer: AmbientLayer, audioSessionId: Int, boostMb: Int) {
        if (boostMb <= 0 || audioSessionId == 0) {
            enhancers.remove(layer)?.let { enc ->
                runCatching {
                    enc.enabled = false
                    enc.release()
                }
            }
            return
        }

        runCatching {
            val enhancer = enhancers[layer] ?: LoudnessEnhancer(audioSessionId).also {
                enhancers[layer] = it
            }
            enhancer.setTargetGain(boostMb)
            enhancer.enabled = true
        }.onFailure {
            enhancers.remove(layer)?.let { enc -> runCatching { enc.release() } }
        }
    }

    private fun createLayerPlayer(layer: AmbientLayer): MediaPlayer? {
        return runCatching {
            val afd = context.assets.openFd(layer.assetPath)
            MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                afd.close()
                isLooping = true
                prepare()
            }
        }.getOrNull()
    }

    private fun releaseLayer(layer: AmbientLayer) {
        enhancers.remove(layer)?.let { enc ->
            runCatching {
                enc.enabled = false
                enc.release()
            }
        }
        players.remove(layer)?.let { player ->
            runCatching {
                if (player.isPlaying) player.stop()
                player.release()
            }
        }
    }
}
