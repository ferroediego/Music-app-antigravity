package com.personal.musicapp.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import java.util.EnumMap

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

/**
 * Lightweight offline ambient loop mixer using bundled WAV assets in assets/ambient/.
 * Allocates MediaPlayers lazily only when a layer's volume > 0 and releases immediately at 0
 * to conserve RAM on 4 GB devices, while pausing/resuming automatically with music playback.
 */
class AmbientMixer(private val context: Context) {

    private val players = EnumMap<AmbientLayer, MediaPlayer>(AmbientLayer::class.java)
    private val volumes = EnumMap<AmbientLayer, Float>(AmbientLayer::class.java).apply {
        AmbientLayer.entries.forEach { put(it, 0f) }
    }

    @Volatile
    private var musicPlaying: Boolean = false

    @Synchronized
    fun setLayerVolume(layer: AmbientLayer, volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        volumes[layer] = clamped

        if (clamped <= 0.01f) {
            releaseLayer(layer)
            return
        }

        val player = players[layer] ?: createLayerPlayer(layer)?.also { players[layer] = it } ?: return
        runCatching {
            player.setVolume(clamped, clamped)
            if (musicPlaying && !player.isPlaying) {
                player.start()
            }
        }
    }

    @Synchronized
    fun onMusicPlayingChanged(isPlaying: Boolean) {
        musicPlaying = isPlaying
        if (isPlaying) {
            AmbientLayer.entries.forEach { layer ->
                val vol = volumes[layer] ?: 0f
                if (vol > 0.01f) {
                    val player = players[layer] ?: createLayerPlayer(layer)?.also { players[layer] = it }
                    runCatching {
                        player?.setVolume(vol, vol)
                        if (player != null && !player.isPlaying) {
                            player.start()
                        }
                    }
                }
            }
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
        players.remove(layer)?.let { player ->
            runCatching {
                if (player.isPlaying) player.stop()
                player.release()
            }
        }
    }
}
