package com.hanan_bhatti.cobalt.media

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.os.Build
import android.view.Surface
import androidx.annotation.RequiresApi
import java.io.File
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

/**
 * Muxes H.264 screen video with internal playback audio (and optional microphone mix)
 * into an MP4 file on Android 10+ (API 29+).
 */
@RequiresApi(Build.VERSION_CODES.Q)
internal class ScreenAudioMuxerRecorder(
    private val mediaProjection: MediaProjection,
    private val width: Int,
    private val height: Int,
    private val outputFile: File,
    private val includeMic: Boolean
) {
    private val running = AtomicBoolean(false)
    private var videoEncoder: MediaCodec? = null
    private var audioEncoder: MediaCodec? = null
    private var muxer: MediaMuxer? = null
    private var playbackRecord: AudioRecord? = null
    private var micRecord: AudioRecord? = null
    private var inputSurface: Surface? = null
    private var videoThread: Thread? = null
    private var audioPumpThread: Thread? = null
    private var audioDrainThread: Thread? = null

    private val muxerLock = Any()
    private var videoTrackIndex = -1
    private var audioTrackIndex = -1
    private var muxerStarted = false
    private var hasWrittenSample = false
    private var videoEncoderStarted = false
    private var audioEncoderStarted = false

    @SuppressLint("MissingPermission")
    fun prepare(): Surface {
        val vFormat = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, 4_000_000)
            setInteger(MediaFormat.KEY_FRAME_RATE, 30)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }
        val vCodec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        vCodec.configure(vFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        val surface = vCodec.createInputSurface()
        videoEncoder = vCodec
        inputSurface = surface

        val sampleRate = 44_100
        val aFormat = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, sampleRate, 1).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, 128_000)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16_384)
        }
        val aCodec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        aCodec.configure(aFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        audioEncoder = aCodec

        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        val captureConfig = AudioPlaybackCaptureConfiguration.Builder(mediaProjection)
            .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
            .addMatchingUsage(AudioAttributes.USAGE_GAME)
            .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
            .build()

        val playback = AudioRecord.Builder()
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBuf * 2)
            .setAudioPlaybackCaptureConfig(captureConfig)
            .build()
        if (playback.state != AudioRecord.STATE_INITIALIZED) {
            playback.release()
            throw IllegalStateException("AudioPlaybackCapture AudioRecord failed to initialize")
        }
        playbackRecord = playback

        if (includeMic) {
            micRecord = runCatching {
                AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf * 2
                ).takeIf { it.state == AudioRecord.STATE_INITIALIZED }
            }.getOrNull()
        }

        muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        return surface
    }

    fun start() {
        running.set(true)
        videoEncoder?.start()
        videoEncoderStarted = true
        audioEncoder?.start()
        audioEncoderStarted = true
        playbackRecord?.startRecording()
        micRecord?.startRecording()

        videoThread = thread(name = "ScreenMuxVideo") { drainVideo() }
        audioPumpThread = thread(name = "ScreenMuxAudioPump") { pumpAudio() }
        audioDrainThread = thread(name = "ScreenMuxAudioDrain") { drainAudio() }
    }

    fun stop() {
        running.set(false)
        if (videoEncoderStarted) {
            runCatching { videoEncoder?.signalEndOfInputStream() }
        }
        runCatching { playbackRecord?.stop() }
        runCatching { micRecord?.stop() }
        runCatching { videoThread?.join(1500) }
        runCatching { audioPumpThread?.join(1500) }
        runCatching { audioDrainThread?.join(1500) }

        synchronized(muxerLock) {
            if (muxerStarted && hasWrittenSample) {
                runCatching { muxer?.stop() }
            }
            muxerStarted = false
            runCatching { muxer?.release() }
            muxer = null
        }
        runCatching { playbackRecord?.release() }
        runCatching { micRecord?.release() }
        if (videoEncoderStarted) {
            runCatching { videoEncoder?.stop() }
        }
        runCatching { videoEncoder?.release() }
        if (audioEncoderStarted) {
            runCatching { audioEncoder?.stop() }
        }
        runCatching { audioEncoder?.release() }
        runCatching { inputSurface?.release() }
        playbackRecord = null
        micRecord = null
        videoEncoder = null
        audioEncoder = null
        inputSurface = null
        videoEncoderStarted = false
        audioEncoderStarted = false
    }

    private fun tryStartMuxer() {
        synchronized(muxerLock) {
            if (!muxerStarted && videoTrackIndex >= 0 && audioTrackIndex >= 0) {
                muxer?.start()
                muxerStarted = true
            }
        }
    }

    private fun drainVideo() {
        val codec = videoEncoder ?: return
        val info = MediaCodec.BufferInfo()
        while (running.get()) {
            val outIdx = runCatching { codec.dequeueOutputBuffer(info, 10_000) }.getOrDefault(-1)
            when {
                outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    synchronized(muxerLock) {
                        if (videoTrackIndex < 0) {
                            videoTrackIndex = muxer?.addTrack(codec.outputFormat) ?: -1
                            tryStartMuxer()
                        }
                    }
                }
                outIdx >= 0 -> {
                    val buf = codec.getOutputBuffer(outIdx)
                    if (buf != null && (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && info.size > 0) {
                        synchronized(muxerLock) {
                            if (muxerStarted) {
                                buf.position(info.offset)
                                buf.limit(info.offset + info.size)
                                muxer?.writeSampleData(videoTrackIndex, buf, info)
                                hasWrittenSample = true
                            }
                        }
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                }
            }
        }
    }

    private fun pumpAudio() {
        val codec = audioEncoder ?: return
        val playback = playbackRecord ?: return
        val mic = micRecord
        val sysBuf = ByteArray(2048)
        val micBuf = ByteArray(2048)
        val silence = ByteArray(2048)
        var totalSamples = 0L

        while (running.get()) {
            val readSys = runCatching { playback.read(sysBuf, 0, sysBuf.size) }.getOrDefault(0)
            val readMic = if (mic != null) runCatching { mic.read(micBuf, 0, micBuf.size) }.getOrDefault(0) else 0
            val bytesRead = when {
                readSys > 0 || readMic > 0 -> maxOf(readSys, readMic)
                else -> {
                    // Pace silent frames (~23ms for 1024 samples @ 44.1kHz) so AAC format & muxer never stall
                    // when apps opt out of AudioPlaybackCapture or nothing is playing.
                    Thread.sleep(20)
                    silence.size
                }
            }
            val inIdx = runCatching { codec.dequeueInputBuffer(10_000) }.getOrDefault(-1)
            if (inIdx >= 0) {
                val inBuf = codec.getInputBuffer(inIdx)
                if (inBuf != null) {
                    inBuf.clear()
                    when {
                        mic != null && readMic > 0 && readSys > 0 ->
                            mixPcm16(sysBuf, readSys, micBuf, readMic, inBuf, bytesRead)
                        readSys > 0 -> inBuf.put(sysBuf, 0, readSys)
                        readMic > 0 -> inBuf.put(micBuf, 0, readMic)
                        else -> inBuf.put(silence, 0, bytesRead)
                    }
                    val ptsUs = (totalSamples * 1_000_000L) / 44_100L
                    totalSamples += (bytesRead / 2)
                    runCatching { codec.queueInputBuffer(inIdx, 0, bytesRead, ptsUs, 0) }
                }
            }
        }
        val eosIdx = runCatching { codec.dequeueInputBuffer(10_000) }.getOrDefault(-1)
        if (eosIdx >= 0) {
            runCatching {
                codec.queueInputBuffer(
                    eosIdx,
                    0,
                    0,
                    (totalSamples * 1_000_000L) / 44_100L,
                    MediaCodec.BUFFER_FLAG_END_OF_STREAM
                )
            }
        }
    }

    private fun drainAudio() {
        val codec = audioEncoder ?: return
        val info = MediaCodec.BufferInfo()
        while (running.get() || audioEncoderStarted) {
            val outIdx = runCatching { codec.dequeueOutputBuffer(info, 10_000) }.getOrDefault(-1)
            when {
                outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    synchronized(muxerLock) {
                        if (audioTrackIndex < 0) {
                            audioTrackIndex = muxer?.addTrack(codec.outputFormat) ?: -1
                            tryStartMuxer()
                        }
                    }
                }
                outIdx >= 0 -> {
                    val buf = codec.getOutputBuffer(outIdx)
                    if (buf != null && (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && info.size > 0) {
                        synchronized(muxerLock) {
                            if (muxerStarted) {
                                buf.position(info.offset)
                                buf.limit(info.offset + info.size)
                                muxer?.writeSampleData(audioTrackIndex, buf, info)
                                hasWrittenSample = true
                            }
                        }
                    }
                    runCatching { codec.releaseOutputBuffer(outIdx, false) }
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) return
                }
                else -> if (!running.get()) return
            }
        }
    }

    private fun mixPcm16(
        a: ByteArray, aLen: Int,
        b: ByteArray, bLen: Int,
        out: ByteBuffer, outLen: Int
    ) {
        var i = 0
        while (i + 1 < outLen) {
            val sa = if (i + 1 < aLen) ((a[i + 1].toInt() shl 8) or (a[i].toInt() and 0xFF)).toShort().toInt() else 0
            val sb = if (i + 1 < bLen) ((b[i + 1].toInt() shl 8) or (b[i].toInt() and 0xFF)).toShort().toInt() else 0
            val mixed = (sa + sb).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            out.put((mixed and 0xFF).toByte())
            out.put(((mixed shr 8) and 0xFF).toByte())
            i += 2
        }
    }
}
