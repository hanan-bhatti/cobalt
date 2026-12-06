package com.hanan_bhatti.cobalt.media

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.log10

data class AudioCaptureState(
    val isRecording: Boolean = false,
    val isPaused: Boolean = false,
    val elapsedMs: Long = 0L,
    val amplitudes: List<Float> = emptyList(),
    val outputFile: File? = null
)

class AudioCaptureManager(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow(AudioCaptureState())
    val state: StateFlow<AudioCaptureState> = _state.asStateFlow()

    private var recorder: MediaRecorder? = null
    private var tickerJob: Job? = null
    private var currentFile: File? = null
    private var lastTickMs: Long = 0L

    fun start(): Boolean {
        if (_state.value.isRecording) return false
        val dir = File(context.filesDir, "captured_audio").apply { mkdirs() }
        val file = File(dir, "audio_${System.currentTimeMillis()}.m4a")
        currentFile = file

        return try {
            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mr.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioSamplingRate(44100)
                setAudioEncodingBitRate(128000)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
            recorder = mr
            lastTickMs = System.currentTimeMillis()
            _state.value = AudioCaptureState(
                isRecording = true,
                isPaused = false,
                elapsedMs = 0L,
                amplitudes = List(32) { 0.08f },
                outputFile = file
            )
            startTicker()
            true
        } catch (e: Exception) {
            releaseRecorder()
            file.delete()
            currentFile = null
            false
        }
    }

    fun pause() {
        val mr = recorder ?: return
        if (!_state.value.isRecording || _state.value.isPaused) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            try {
                mr.pause()
                _state.update { it.copy(isPaused = true) }
            } catch (_: Exception) {
            }
        }
    }

    fun resume() {
        val mr = recorder ?: return
        if (!_state.value.isRecording || !_state.value.isPaused) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            try {
                mr.resume()
                lastTickMs = System.currentTimeMillis()
                _state.update { it.copy(isPaused = false) }
            } catch (_: Exception) {
            }
        }
    }

    fun stopAndSave(): File? {
        tickerJob?.cancel()
        tickerJob = null
        var stopFailed = false
        try {
            recorder?.stop()
        } catch (_: Exception) {
            stopFailed = true
        }
        releaseRecorder()
        val candidate = currentFile
        currentFile = null
        _state.value = AudioCaptureState()
        if (stopFailed || candidate == null || !candidate.exists() || candidate.length() < 512L) {
            candidate?.delete()
            return null
        }
        return candidate
    }

    fun discard() {
        tickerJob?.cancel()
        tickerJob = null
        try {
            recorder?.stop()
        } catch (_: Exception) {
        }
        releaseRecorder()
        currentFile?.delete()
        currentFile = null
        _state.value = AudioCaptureState()
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (_state.value.isRecording) {
                delay(80L)
                val now = System.currentTimeMillis()
                val current = _state.value
                if (!current.isPaused) {
                    val delta = (now - lastTickMs).coerceAtLeast(0L)
                    lastTickMs = now
                    val rawAmp = try {
                        recorder?.maxAmplitude ?: 0
                    } catch (_: Exception) {
                        0
                    }
                    val norm = if (rawAmp <= 1) {
                        0.06f
                    } else {
                        ((log10(rawAmp.toDouble()) / 4.5).toFloat()).coerceIn(0.08f, 1f)
                    }
                    val updatedBars = (current.amplitudes.drop(1) + norm)
                    _state.update {
                        it.copy(
                            elapsedMs = it.elapsedMs + delta,
                            amplitudes = updatedBars
                        )
                    }
                } else {
                    lastTickMs = now
                }
            }
        }
    }

    private fun releaseRecorder() {
        try {
            recorder?.reset()
            recorder?.release()
        } catch (_: Exception) {
        }
        recorder = null
    }
}
