package com.personal.musicapp.audio.export

import android.content.ContentValues
import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.personal.musicapp.audio.AmbientLayer
import com.personal.musicapp.audio.Audio8DProcessor
import com.personal.musicapp.audio.ReverbLevel
import com.personal.musicapp.data.model.SpeedAutomationEvaluator
import com.personal.musicapp.data.model.SpeedSegment
import com.personal.musicapp.data.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.coroutines.coroutineContext
import kotlin.math.abs
import kotlin.math.roundToInt

enum class ExportFormat(val label: String, val extension: String, val mimeType: String) {
    M4A_AAC("M4A (AAC)", "m4a", "audio/mp4"),
    WAV("WAV (Sem perda)", "wav", "audio/wav")
}

data class ExportTrackConfig(
    val track: Track,
    val outputName: String,
    val format: ExportFormat = ExportFormat.M4A_AAC,
    val aacBitrateKbps: Int = 192,
    val applySpeedPitch: Boolean = true,
    val speed: Float = 1.0f,
    val pitch: Float = 1.0f,
    val applyAudio8D: Boolean = false,
    val audio8DRotationHz: Float = 0.14f,
    val applyReverb: Boolean = false,
    val reverbLevel: ReverbLevel = ReverbLevel.OFF,
    val mixAmbient: Boolean = false,
    val ambientVolumes: Map<AmbientLayer, Float> = emptyMap(),
    val ambientMasterVolume: Float = 1.0f,
    val speedAutomationSegments: List<SpeedSegment> = emptyList()
)

data class RemixClipSpec(
    val id: Long,
    val track: Track,
    val startMs: Long,
    val endMs: Long,
    val speed: Float = 1.0f,
    val pitch: Float = 1.0f,
    val linkSpeedPitch: Boolean = false,
    val volume: Float = 1.0f,
    val crossfadeOutSeconds: Int = 2
)

data class RemixExportConfig(
    val clips: List<RemixClipSpec>,
    val outputName: String,
    val format: ExportFormat = ExportFormat.M4A_AAC,
    val aacBitrateKbps: Int = 192
)

data class ExportResult(
    val mediaStoreUri: Uri,
    val displayName: String
)

/**
 * 100% offline streaming audio export engine using MediaExtractor + MediaCodec + Media3 SonicAudioProcessor
 * + Audio8DProcessor + LightPcmReverb + OfflineAmbientMixer + AAC/MediaMuxer or WAV writer.
 * All audio is normalized to 44.1 kHz stereo PCM 16-bit in small chunks for 4 GB RAM safety.
 */
@OptIn(UnstableApi::class)
object AudioExportEngine {

    suspend fun exportSingleTrack(
        context: Context,
        config: ExportTrackConfig,
        onProgress: (Float) -> Unit
    ): Result<ExportResult> = withContext(Dispatchers.IO) {
        val cleanName = sanitizeFileName(config.outputName).ifBlank { "${config.track.title} (Edit)" }
        val tempOutFile = File(context.cacheDir, "export_${System.currentTimeMillis()}.${config.format.extension}")

        try {
            val encoderSink: StreamingAudioSink = when (config.format) {
                ExportFormat.M4A_AAC -> AacM4aSink(tempOutFile, config.aacBitrateKbps * 1_000)
                ExportFormat.WAV -> WavFileSink(tempOutFile)
            }

            try {
                val sonic = SonicAudioProcessor()
                val audio8D = Audio8DProcessor().apply {
                    enabled = config.applyAudio8D
                    rotationHz = config.audio8DRotationHz
                }
                val reverb = if (config.applyReverb && config.reverbLevel != ReverbLevel.OFF) {
                    LightPcmReverb(config.reverbLevel)
                } else {
                    null
                }
                val ambient = if (config.mixAmbient) {
                    OfflineAmbientMixer(context, config.ambientVolumes, config.ambientMasterVolume)
                } else {
                    null
                }

                val targetFmt = AudioProcessor.AudioFormat(
                    PcmConstants.TARGET_SAMPLE_RATE,
                    PcmConstants.TARGET_CHANNELS,
                    C.ENCODING_PCM_16BIT
                )
                audio8D.configure(targetFmt)
                audio8D.flush()

                val useAutomation = config.applySpeedPitch && config.speedAutomationSegments.isNotEmpty()
                var currentSpeed = if (config.applySpeedPitch) config.speed.coerceIn(0.50f, 2.00f) else 1.0f
                var currentPitch = if (config.applySpeedPitch) config.pitch.coerceIn(0.50f, 2.00f) else 1.0f
                if (useAutomation) {
                    val (s0, p0) = SpeedAutomationEvaluator.evaluateAt(config.speedAutomationSegments, 0L)
                    currentSpeed = s0
                    currentPitch = p0
                }

                sonic.setSpeed(currentSpeed)
                sonic.setPitch(currentPitch)
                sonic.configure(targetFmt)
                sonic.flush()

                fun emitPostProcessedStereo(stereoShorts: ShortArray, count: Int) {
                    if (count <= 0) return
                    var shorts = stereoShorts
                    if (config.applyAudio8D) {
                        val inBb = ByteBuffer.allocate(count * 2).order(ByteOrder.LITTLE_ENDIAN)
                        inBb.asShortBuffer().put(shorts, 0, count)
                        inBb.limit(count * 2)
                        audio8D.queueInput(inBb)
                        val outBb = audio8D.output
                        if (outBb.hasRemaining()) {
                            val outCount = outBb.remaining() / 2
                            val outShorts = ShortArray(outCount)
                            outBb.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(outShorts)
                            outBb.position(outBb.limit())
                            shorts = outShorts
                        }
                    }
                    reverb?.processInPlace(shorts, shorts.size)
                    ambient?.mixInPlace(shorts, shorts.size)
                    encoderSink.writeStereoPcm16(shorts, shorts.size)
                }

                fun drainSonicOutput() {
                    while (true) {
                        val outBuf = sonic.output
                        if (!outBuf.hasRemaining()) break
                        val outSamples = outBuf.remaining() / 2
                        val outShorts = ShortArray(outSamples)
                        outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(outShorts)
                        outBuf.position(outBuf.limit())
                        emitPostProcessedStereo(outShorts, outSamples)
                    }
                }

                val durationUs = (config.track.durationMs.coerceAtLeast(1_000L)) * 1_000L

                decodeTrackToNormalized44100Stereo(
                    context = context,
                    track = config.track,
                    startMs = 0L,
                    endMs = Long.MAX_VALUE
                ) { stereoChunk, sourcePtsUs ->
                    coroutineContext.ensureActive()

                    if (useAutomation) {
                        val posMs = (sourcePtsUs / 1_000L).coerceAtLeast(0L)
                        val (nextS, nextP) = SpeedAutomationEvaluator.evaluateAt(config.speedAutomationSegments, posMs)
                        if (abs(nextS - currentSpeed) >= 0.02f || abs(nextP - currentPitch) >= 0.02f) {
                            // Drain current Sonic buffer cleanly before updating Speed/Pitch for the next segment
                            sonic.queueEndOfStream()
                            drainSonicOutput()
                            currentSpeed = nextS
                            currentPitch = nextP
                            sonic.setSpeed(currentSpeed)
                            sonic.setPitch(currentPitch)
                            sonic.configure(targetFmt)
                            sonic.flush()
                        }
                    }

                    val bb = ByteBuffer.allocate(stereoChunk.size * 2).order(ByteOrder.LITTLE_ENDIAN)
                    bb.asShortBuffer().put(stereoChunk)
                    bb.limit(stereoChunk.size * 2)

                    if (config.applySpeedPitch && (abs(currentSpeed - 1.0f) > 0.005f || abs(currentPitch - 1.0f) > 0.005f || useAutomation)) {
                        sonic.queueInput(bb)
                        drainSonicOutput()
                    } else {
                        emitPostProcessedStereo(stereoChunk, stereoChunk.size)
                    }

                    val prog = (sourcePtsUs.toFloat() / durationUs.toFloat()).coerceIn(0f, 0.94f)
                    onProgress(prog)
                }

                // Drain SonicAudioProcessor EOS completely so no tail audio is clipped!
                if (config.applySpeedPitch) {
                    sonic.queueEndOfStream()
                    var guard = 0
                    while (!sonic.isEnded && guard < 200) {
                        drainSonicOutput()
                        guard++
                    }
                    drainSonicOutput()
                }
                sonic.reset()
                audio8D.reset()

                encoderSink.finish()
                onProgress(0.96f)
            } finally {
                encoderSink.release()
            }

            val savedUri = publishToMediaStoreMusicExports(
                context = context,
                sourceFile = tempOutFile,
                displayName = "$cleanName.${config.format.extension}",
                mimeType = config.format.mimeType,
                title = cleanName,
                artist = config.track.artist,
                album = "Pulse Music Exports"
            )
            onProgress(1.0f)
            Result.success(ExportResult(savedUri, "$cleanName.${config.format.extension}"))
        } catch (t: Throwable) {
            Result.failure(t)
        } finally {
            runCatching { tempOutFile.delete() }
        }
    }

    suspend fun exportRemix(
        context: Context,
        config: RemixExportConfig,
        onProgress: (Float) -> Unit
    ): Result<ExportResult> = withContext(Dispatchers.IO) {
        if (config.clips.size < 2) {
            return@withContext Result.failure(IllegalArgumentException("Selecione pelo menos 2 músicas para criar um remix."))
        }
        val cleanName = sanitizeFileName(config.outputName).ifBlank { "Pulse Remix" }
        val tempOutFile = File(context.cacheDir, "remix_${System.currentTimeMillis()}.${config.format.extension}")

        try {
            val encoderSink: StreamingAudioSink = when (config.format) {
                ExportFormat.M4A_AAC -> AacM4aSink(tempOutFile, config.aacBitrateKbps * 1_000)
                ExportFormat.WAV -> WavFileSink(tempOutFile)
            }

            try {
                val targetFmt = AudioProcessor.AudioFormat(
                    PcmConstants.TARGET_SAMPLE_RATE,
                    PcmConstants.TARGET_CHANNELS,
                    C.ENCODING_PCM_16BIT
                )

                // Bounded tail buffer holding ONLY the crossfade overlap (<= 8s = ~1.4 MB max)
                var pendingTail = ShortArray(0)
                var pendingTailOverlapSamples = 0
                var pendingFadeInPos = 0

                val totalClipCount = config.clips.size

                config.clips.forEachIndexed { clipIdx, clip ->
                    coroutineContext.ensureActive()
                    val isLastClip = clipIdx == config.clips.lastIndex
                    val clipDurationMs = (clip.endMs - clip.startMs).coerceAtLeast(1_000L)
                    val clipHalfSec = ((clipDurationMs / 2_000L).toInt()).coerceAtLeast(0)
                    val nextOverlapSamples = if (isLastClip) {
                        0
                    } else {
                        clip.crossfadeOutSeconds.coerceIn(0, 8).coerceAtMost(clipHalfSec) *
                            PcmConstants.TARGET_SAMPLE_RATE * PcmConstants.TARGET_CHANNELS
                    }

                    // Keep a rolling window of the last `nextOverlapSamples` for crossfade into clipIdx + 1
                    val tailRing = ShortArray(nextOverlapSamples)
                    var tailBuffered = 0

                    val sonic = SonicAudioProcessor()
                    val useSonic = abs(clip.speed - 1.0f) > 0.005f || abs(clip.pitch - 1.0f) > 0.005f
                    if (useSonic) {
                        sonic.setSpeed(clip.speed.coerceIn(0.50f, 2.00f))
                        sonic.setPitch(clip.pitch.coerceIn(0.50f, 2.00f))
                        sonic.configure(targetFmt)
                        sonic.flush()
                    }

                    val clipGain = clip.volume.coerceIn(0f, 1.5f)

                    fun emitClipSamples(rawStereo: ShortArray, count: Int) {
                        if (count <= 0) return

                        // Apply individual clip volume + overlap crossfade with previous clip's tail
                        val processed = ShortArray(count)
                        for (i in 0 until count) {
                            var s = (rawStereo[i] / 32768f) * clipGain
                            if (pendingFadeInPos < pendingTailOverlapSamples) {
                                val t = (pendingFadeInPos.toFloat() / pendingTailOverlapSamples.toFloat()).coerceIn(0f, 1f)
                                val fadeIn = t * t
                                val fadeOut = (1f - t) * (1f - t)
                                val prevSample = pendingTail[pendingFadeInPos] / 32768f
                                s = prevSample * fadeOut + s * fadeIn
                                pendingFadeInPos++
                            }
                            val clamped = s.coerceIn(-1f, 1f)
                            processed[i] = (clamped * 32767f).roundToInt()
                                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                        }

                        if (nextOverlapSamples == 0) {
                            encoderSink.writeStereoPcm16(processed, count)
                            return
                        }

                        // Stream everything that overflows our tail ring directly to encoderSink
                        var offset = 0
                        while (offset < count) {
                            if (tailBuffered < nextOverlapSamples) {
                                val toFill = minOf(nextOverlapSamples - tailBuffered, count - offset)
                                System.arraycopy(processed, offset, tailRing, tailBuffered, toFill)
                                tailBuffered += toFill
                                offset += toFill
                            } else {
                                // Emit oldest samples from tailRing and shift in new ones
                                val step = minOf(nextOverlapSamples, count - offset)
                                encoderSink.writeStereoPcm16(tailRing, step)
                                val keep = nextOverlapSamples - step
                                if (keep > 0) {
                                    System.arraycopy(tailRing, step, tailRing, 0, keep)
                                }
                                System.arraycopy(processed, offset, tailRing, keep, step)
                                offset += step
                            }
                        }
                    }

                    fun drainClipSonic() {
                        while (true) {
                            val outBuf = sonic.output
                            if (!outBuf.hasRemaining()) break
                            val outSamples = outBuf.remaining() / 2
                            val outShorts = ShortArray(outSamples)
                            outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(outShorts)
                            outBuf.position(outBuf.limit())
                            emitClipSamples(outShorts, outSamples)
                        }
                    }

                    decodeTrackToNormalized44100Stereo(
                        context = context,
                        track = clip.track,
                        startMs = clip.startMs,
                        endMs = clip.endMs
                    ) { stereoChunk, sourcePtsUs ->
                        coroutineContext.ensureActive()
                        if (useSonic) {
                            val bb = ByteBuffer.allocate(stereoChunk.size * 2).order(ByteOrder.LITTLE_ENDIAN)
                            bb.asShortBuffer().put(stereoChunk)
                            bb.limit(stereoChunk.size * 2)
                            sonic.queueInput(bb)
                            drainClipSonic()
                        } else {
                            emitClipSamples(stereoChunk, stereoChunk.size)
                        }

                        val clipLocalPosMs = ((sourcePtsUs / 1_000L) - clip.startMs).coerceIn(0L, clipDurationMs)
                        val clipFrac = clipLocalPosMs.toFloat() / clipDurationMs.toFloat()
                        val overall = ((clipIdx + clipFrac) / totalClipCount.toFloat()) * 0.94f
                        onProgress(overall.coerceIn(0f, 0.94f))
                    }

                    if (useSonic) {
                        sonic.queueEndOfStream()
                        var guard = 0
                        while (!sonic.isEnded && guard < 200) {
                            drainClipSonic()
                            guard++
                        }
                        drainClipSonic()
                        sonic.reset()
                    }

                    // Flush any remaining unused previous tail (if clip was shorter than previous crossfade)
                    if (pendingFadeInPos < pendingTailOverlapSamples) {
                        val rem = pendingTailOverlapSamples - pendingFadeInPos
                        val remSlice = pendingTail.copyOfRange(pendingFadeInPos, pendingTailOverlapSamples)
                        encoderSink.writeStereoPcm16(remSlice, rem)
                    }

                    // Hand off current clip's tail to crossfade into next clip
                    if (!isLastClip && tailBuffered > 0) {
                        pendingTail = if (tailBuffered == tailRing.size) tailRing else tailRing.copyOf(tailBuffered)
                        pendingTailOverlapSamples = tailBuffered
                        pendingFadeInPos = 0
                    } else {
                        pendingTail = ShortArray(0)
                        pendingTailOverlapSamples = 0
                        pendingFadeInPos = 0
                    }
                }

                encoderSink.finish()
                onProgress(0.96f)
            } finally {
                encoderSink.release()
            }

            val artistSummary = config.clips.map { it.track.artist }.distinct().take(2).joinToString(" & ")
            val savedUri = publishToMediaStoreMusicExports(
                context = context,
                sourceFile = tempOutFile,
                displayName = "$cleanName.${config.format.extension}",
                mimeType = config.format.mimeType,
                title = cleanName,
                artist = artistSummary.ifBlank { "Pulse Music Remix" },
                album = "Pulse Music Exports"
            )
            onProgress(1.0f)
            Result.success(ExportResult(savedUri, "$cleanName.${config.format.extension}"))
        } catch (t: Throwable) {
            Result.failure(t)
        } finally {
            runCatching { tempOutFile.delete() }
        }
    }

    /**
     * Streaming decoder using MediaExtractor + MediaCodec with guaranteed release() in finally.
     * Emits normalized 44.1 kHz stereo PCM 16-bit chunks within [startMs, endMs].
     */
    private suspend fun decodeTrackToNormalized44100Stereo(
        context: Context,
        track: Track,
        startMs: Long,
        endMs: Long,
        onNormalizedChunk: (ShortArray, Long) -> Unit
    ) {
        val extractor = MediaExtractor()
        var decoder: MediaCodec? = null
        try {
            runCatching {
                extractor.setDataSource(context, track.uri, null)
            }.onFailure {
                extractor.setDataSource(track.filePath)
            }

            var audioTrackIndex = -1
            var inputFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/", ignoreCase = true)) {
                    audioTrackIndex = i
                    inputFormat = fmt
                    break
                }
            }
            require(audioTrackIndex >= 0 && inputFormat != null) { "Nenhuma faixa de áudio válida encontrada." }

            extractor.selectTrack(audioTrackIndex)
            if (startMs > 0L) {
                extractor.seekTo(startMs * 1_000L, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
            }

            val mime = inputFormat.getString(MediaFormat.KEY_MIME)!!
            var srcSampleRate = inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var srcChannels = inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)

            val codec = MediaCodec.createDecoderByType(mime)
            decoder = codec
            codec.configure(inputFormat, null, null, 0)
            codec.start()

            val bufferInfo = MediaCodec.BufferInfo()
            var sawInputEos = false
            var sawOutputEos = false
            val startUs = startMs * 1_000L
            val endUs = if (endMs == Long.MAX_VALUE) Long.MAX_VALUE else endMs * 1_000L

            while (!sawOutputEos) {
                coroutineContext.ensureActive()

                if (!sawInputEos) {
                    val inIdx = codec.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)
                        val sampleSize = if (inBuf != null) extractor.readSampleData(inBuf, 0) else -1
                        val sampleTimeUs = extractor.sampleTime
                        if (sampleSize < 0 || sampleTimeUs > endUs) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            sawInputEos = true
                        } else {
                            codec.queueInputBuffer(inIdx, 0, sampleSize, sampleTimeUs, 0)
                            extractor.advance()
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val outFmt = codec.outputFormat
                        if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            srcSampleRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        }
                        if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            srcChannels = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        }
                    }
                    outIdx >= 0 -> {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && bufferInfo.size > 0 && bufferInfo.presentationTimeUs >= startUs) {
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                            val sampleCount = bufferInfo.size / 2
                            val rawShorts = ShortArray(sampleCount)
                            outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(rawShorts)

                            val normalized = PcmNormalizer.normalizeTo44100Stereo(
                                inputPcm = rawShorts,
                                inputSampleCount = sampleCount,
                                inputSampleRate = srcSampleRate,
                                inputChannels = srcChannels
                            )
                            if (normalized.isNotEmpty()) {
                                onNormalizedChunk(normalized, bufferInfo.presentationTimeUs)
                            }
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            sawOutputEos = true
                        }
                    }
                }
            }
        } finally {
            runCatching { decoder?.stop() }
            runCatching { decoder?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun publishToMediaStoreMusicExports(
        context: Context,
        sourceFile: File,
        displayName: String,
        mimeType: String,
        title: String,
        artist: String,
        album: String
    ): Uri {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Audio.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Audio.Media.MIME_TYPE, mimeType)
            put(MediaStore.Audio.Media.TITLE, title)
            put(MediaStore.Audio.Media.ARTIST, artist)
            put(MediaStore.Audio.Media.ALBUM, album)
            put(MediaStore.Audio.Media.IS_MUSIC, 1)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(
                    MediaStore.Audio.Media.RELATIVE_PATH,
                    "${Environment.DIRECTORY_MUSIC}/PulseMusic Exports"
                )
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
        }

        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val uri = resolver.insert(collection, values)
            ?: throw IllegalStateException("Não foi possível criar o arquivo em Music/PulseMusic Exports/.")

        try {
            val outStream = resolver.openOutputStream(uri)
                ?: throw IllegalStateException("Não foi possível gravar no MediaStore.")
            outStream.use { out ->
                FileInputStream(sourceFile).use { input ->
                    input.copyTo(out, bufferSize = 32_768)
                }
                out.flush()
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val publish = ContentValues().apply {
                    put(MediaStore.Audio.Media.IS_PENDING, 0)
                }
                resolver.update(uri, publish, null, null)
            }
            return uri
        } catch (t: Throwable) {
            runCatching { resolver.delete(uri, null, null) }
            throw t
        }
    }

    private fun sanitizeFileName(raw: String): String {
        return raw.trim()
            .replace(Regex("""[\\/:*?"<>|]"""), "_")
            .take(80)
    }
}

private interface StreamingAudioSink {
    fun writeStereoPcm16(samples: ShortArray, sampleCount: Int)
    fun finish()
    fun release()
}

private class WavFileSink(outFile: File) : StreamingAudioSink {
    private val raf = RandomAccessFile(outFile, "rw")
    private var totalPcmBytes = 0L

    init {
        raf.setLength(0L)
        raf.write(WavHeaderHelper.buildHeader(0L))
    }

    override fun writeStereoPcm16(samples: ShortArray, sampleCount: Int) {
        if (sampleCount <= 0) return
        val byteCount = sampleCount * 2
        val buf = ByteBuffer.allocate(byteCount).order(ByteOrder.LITTLE_ENDIAN)
        buf.asShortBuffer().put(samples, 0, sampleCount)
        raf.write(buf.array())
        totalPcmBytes += byteCount
    }

    override fun finish() {
        WavHeaderHelper.patchWavHeader(raf, totalPcmBytes)
    }

    override fun release() {
        runCatching { raf.close() }
    }
}

/**
 * Streams 44.1 kHz stereo PCM 16-bit into Android's hardware/platform AAC MediaCodec + MediaMuxer (.m4a).
 * Strictly waits for MediaCodec.INFO_OUTPUT_FORMAT_CHANGED before adding track & starting MediaMuxer.
 */
private class AacM4aSink(
    outFile: File,
    bitrateBps: Int
) : StreamingAudioSink {

    private val encoder: MediaCodec
    private val muxer: MediaMuxer
    private var muxerTrackIndex = -1
    private var muxerStarted = false
    private var totalInputFrames = 0L
    private val bufferInfo = MediaCodec.BufferInfo()
    private val pfd: ParcelFileDescriptor? = null

    init {
        val format = MediaFormat.createAudioFormat(
            MediaFormat.MIMETYPE_AUDIO_AAC,
            PcmConstants.TARGET_SAMPLE_RATE,
            PcmConstants.TARGET_CHANNELS
        ).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, bitrateBps.coerceIn(96_000, 320_000))
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 65_536)
        }
        encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        encoder.start()
        muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
    }

    override fun writeStereoPcm16(samples: ShortArray, sampleCount: Int) {
        if (sampleCount <= 0) return
        val totalBytes = sampleCount * 2
        val byteArray = ByteArray(totalBytes)
        ByteBuffer.wrap(byteArray).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().put(samples, 0, sampleCount)

        var offset = 0
        while (offset < totalBytes) {
            drainEncoder(endOfStream = false)
            val inIdx = encoder.dequeueInputBuffer(10_000L)
            if (inIdx >= 0) {
                val inBuf = encoder.getInputBuffer(inIdx) ?: continue
                inBuf.clear()
                val chunkBytes = minOf(inBuf.capacity(), totalBytes - offset)
                // Align to 4-byte stereo 16-bit frame boundary
                val alignedBytes = chunkBytes - (chunkBytes % PcmConstants.BYTES_PER_FRAME)
                if (alignedBytes > 0) {
                    inBuf.put(byteArray, offset, alignedBytes)
                    val ptsUs = (totalInputFrames * 1_000_000L) / PcmConstants.TARGET_SAMPLE_RATE
                    encoder.queueInputBuffer(inIdx, 0, alignedBytes, ptsUs, 0)
                    totalInputFrames += alignedBytes / PcmConstants.BYTES_PER_FRAME
                    offset += alignedBytes
                } else {
                    break
                }
            }
        }
    }

    override fun finish() {
        var queuedEos = false
        while (!queuedEos) {
            drainEncoder(endOfStream = false)
            val inIdx = encoder.dequeueInputBuffer(10_000L)
            if (inIdx >= 0) {
                val ptsUs = (totalInputFrames * 1_000_000L) / PcmConstants.TARGET_SAMPLE_RATE
                encoder.queueInputBuffer(inIdx, 0, 0, ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                queuedEos = true
            }
        }
        drainEncoder(endOfStream = true)
    }

    private fun drainEncoder(endOfStream: Boolean) {
        while (true) {
            val outIdx = encoder.dequeueOutputBuffer(bufferInfo, if (endOfStream) 10_000L else 0L)
            when {
                outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                    if (!endOfStream) break
                }
                outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    if (!muxerStarted) {
                        muxerTrackIndex = muxer.addTrack(encoder.outputFormat)
                        muxer.start()
                        muxerStarted = true
                    }
                }
                outIdx >= 0 -> {
                    val encoded = encoder.getOutputBuffer(outIdx)
                    val isCodecConfig = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0
                    if (encoded != null && bufferInfo.size > 0 && !isCodecConfig && muxerStarted) {
                        encoded.position(bufferInfo.offset)
                        encoded.limit(bufferInfo.offset + bufferInfo.size)
                        muxer.writeSampleData(muxerTrackIndex, encoded, bufferInfo)
                    }
                    encoder.releaseOutputBuffer(outIdx, false)
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        break
                    }
                }
            }
        }
    }

    override fun release() {
        runCatching { encoder.stop() }
        runCatching { encoder.release() }
        if (muxerStarted) {
            runCatching { muxer.stop() }
        }
        runCatching { muxer.release() }
        runCatching { pfd?.close() }
    }
}
