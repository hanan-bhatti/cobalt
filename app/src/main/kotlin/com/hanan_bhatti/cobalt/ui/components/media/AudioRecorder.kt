/*
 * Cobalt - A universal capture and personal knowledge archive
 * Copyright (C) 2026 Hanan Bhatti
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package com.hanan_bhatti.cobalt.ui.components.media

import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.util.AudioWaveformExtractor
import android.os.SystemClock

import android.media.MediaRecorder
import android.Manifest
import android.app.Activity
import android.content.ContextWrapper
import android.content.pm.PackageManager
import com.hanan_bhatti.cobalt.util.SafeLogger as Log
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.animation.core.*
import com.hanan_bhatti.cobalt.ui.components.common.CobaltBlurSurfaceRole
import com.hanan_bhatti.cobalt.ui.components.common.LocalCobaltBlurSettings
import com.hanan_bhatti.cobalt.ui.components.common.LocalPerformanceProfile
import com.hanan_bhatti.cobalt.ui.components.common.bounceClick
import com.hanan_bhatti.cobalt.ui.components.common.cobaltBlurSurface
import com.hanan_bhatti.cobalt.ui.components.common.cobaltBlurSurfaceColor
import com.hanan_bhatti.cobalt.ui.components.common.rememberCobaltBlurEnabled
import com.hanan_bhatti.cobalt.ui.theme.LocalCobaltTypography
import dev.chrisbanes.haze.HazeState

@Composable
fun AudioRecorder(
    onRecordComplete: (File) -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    hazeState: HazeState? = null,
    useBlur: Boolean = false
) {
    var isRecording by remember { mutableStateOf(false) }
    var mediaRecorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var outputFile by remember { mutableStateOf<File?>(null) }
    val context = LocalContext.current

    val activity = remember(context) {
        var ctx = context
        while (ctx is ContextWrapper) {
            if (ctx is Activity) break
            ctx = ctx.baseContext
        }
        ctx as? Activity
    }

    // Keep the screen on while recording so the device does not sleep or shut the screen off
    DisposableEffect(isRecording) {
        if (isRecording) {
            activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            Log.d("AudioRecorder", "FLAG_KEEP_SCREEN_ON added")
        }
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            Log.d("AudioRecorder", "FLAG_KEEP_SCREEN_ON cleared")
        }
    }

    // Safety cleanup when leaving screen
    DisposableEffect(Unit) {
        onDispose {
            if (isRecording) {
                try {
                    mediaRecorder?.stop()
                } catch (e: Exception) {
                    Log.w("AudioRecorder", "Error stopping recorder in onDispose: ${e.message}")
                }
                try {
                    mediaRecorder?.release()
                } catch (_: Exception) {}
                mediaRecorder = null
                isRecording = false
                activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }

    val amplitudes = remember { mutableStateListOf<Float>() }
    val fullRecordingAmplitudes = remember { mutableListOf<Float>() }
    var recordingDurationSeconds by remember { mutableStateOf(0) }

    val startRecording = {
        val file = File(context.cacheDir, "memo_${System.currentTimeMillis()}.mp4")
        outputFile = file
        val recorder = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        try {
            recorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(128000)
                setAudioSamplingRate(44100)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
            mediaRecorder = recorder
            isRecording = true
            recordingDurationSeconds = 0
            amplitudes.clear()
            fullRecordingAmplitudes.clear()
            Log.d("AudioRecorder", "Recording started successfully to ${file.absolutePath}")
        } catch (e: Exception) {
            Log.e("AudioRecorder", "startRecording failed: ${e.message}", e)
            Toast.makeText(context, com.hanan_bhatti.cobalt.R.string.toast_audio_recorder_component_microphone_initialization_failed_please_check_a, Toast.LENGTH_LONG).show()
            try {
                recorder.release()
            } catch (_: Exception) {}
            mediaRecorder = null
            isRecording = false
        }
    }

    // Real decibel microphone amplitudes and accurate timer loop
    LaunchedEffect(isRecording) {
        if (isRecording) {
            val startTime = SystemClock.elapsedRealtime()
            while (isRecording) {
                kotlinx.coroutines.delay(75)
                val elapsedSecs = ((SystemClock.elapsedRealtime() - startTime) / 1000).toInt()
                recordingDurationSeconds = elapsedSecs

                val maxAmp = try {
                    mediaRecorder?.maxAmplitude ?: 0
                } catch (_: Exception) {
                    0
                }
                // Convert raw 0..32767 linear microphone amplitude to decibels for real-world voice dynamic range
                val normalized = if (maxAmp > 0) {
                    val db = 20.0 * kotlin.math.log10(maxAmp.toDouble() / 32767.0)
                    val minDb = -45.0 // Voice/ambient noise threshold in dB
                    val factor = ((db - minDb) / (-minDb)).toFloat().coerceIn(0.1f, 1.0f)
                    factor
                } else {
                    0.1f
                }
                amplitudes.add(normalized)
                fullRecordingAmplitudes.add(normalized)
                if (amplitudes.size > 100) {
                    amplitudes.removeAt(0)
                }
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            startRecording()
        } else {
            Toast.makeText(context, com.hanan_bhatti.cobalt.R.string.toast_audio_recorder_component_audio_recording_permission_is_required_to_recor, Toast.LENGTH_SHORT).show()
        }
    }

    val pulseAlpha = if (isRecording && LocalPerformanceProfile.current.allowInfiniteAnimations) {
        val infiniteTransition = rememberInfiniteTransition(label = "pulse")
        infiniteTransition.animateFloat(
            initialValue = 0.4f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(800, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "alpha"
        ).value
    } else {
        1f
    }

    val onAccent = if (accentColor.luminance() > 0.35f) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onPrimary
    val mins = recordingDurationSeconds / 60
    val secs = recordingDurationSeconds % 60
    val timeStr = "${mins}:${if (secs < 10) "0" else ""}$secs"

    val cancelRecording = {
        if (isRecording) {
            try { mediaRecorder?.stop() } catch (_: Exception) {}
            try { mediaRecorder?.release() } catch (_: Exception) {}
            mediaRecorder = null
            isRecording = false
            outputFile?.let { if (it.exists()) it.delete() }
            outputFile = null
            amplitudes.clear()
            fullRecordingAmplitudes.clear()
            recordingDurationSeconds = 0
        }
    }

    val onActionClick: () -> Unit = {
        if (isRecording) {
            var stopSuccess = false
            try {
                mediaRecorder?.stop()
                stopSuccess = true
                Log.d("AudioRecorder", "MediaRecorder stopped cleanly. Duration: $recordingDurationSeconds s")
            } catch (e: Exception) {
                Log.e("AudioRecorder", "MediaRecorder.stop() failed: ${e.message}", e)
            }
            try {
                mediaRecorder?.release()
            } catch (e: Exception) {
                Log.e("AudioRecorder", "MediaRecorder.release() failed: ${e.message}", e)
            }
            mediaRecorder = null
            isRecording = false

            val file = outputFile
            if (stopSuccess && file != null && file.exists() && file.length() >= 1024) {
                Log.d("AudioRecorder", "Recording complete: ${file.absolutePath}, size: ${file.length()} bytes")
                AudioWaveformExtractor.cacheRecordedAmplitudes(file.absolutePath, fullRecordingAmplitudes)
                onRecordComplete(file)
            } else {
                Log.w("AudioRecorder", "Recording too short or invalid. File size: ${file?.length() ?: 0} bytes")
                if (file?.exists() == true) {
                    file.delete()
                }
                Toast.makeText(context, com.hanan_bhatti.cobalt.R.string.toast_audio_recorder_component_recording_was_too_short_or_empty_please_speak_f, Toast.LENGTH_SHORT).show()
            }
        } else {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                startRecording()
            } else {
                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    val blurSettings = LocalCobaltBlurSettings.current
    val blurActive = useBlur && hazeState != null && rememberCobaltBlurEnabled(blurSettings)
    val surfaceColor = cobaltBlurSurfaceColor(CobaltBlurSurfaceRole.FLOATING_PILL)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (blurActive) {
                    Modifier.cobaltBlurSurface(
                        hazeState = hazeState,
                        shape = CircleShape,
                        role = CobaltBlurSurfaceRole.FLOATING_PILL,
                        surfaceColor = surfaceColor,
                        settings = blurSettings,
                        enabled = true
                    )
                } else {
                    Modifier
                }
            ),
        shape = CircleShape,
        color = if (blurActive) Color.Transparent else MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            if (isRecording) 1.5.dp else if (blurActive) 0.5.dp else 1.dp,
            if (isRecording) MaterialTheme.colorScheme.error.copy(alpha = pulseAlpha) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
        ),
        shadowElevation = if (blurActive) 0.dp else 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Action button (Record / Stop)
            Surface(
                onClick = onActionClick,
                shape = CircleShape,
                color = if (isRecording) MaterialTheme.colorScheme.error else accentColor,
                contentColor = if (isRecording) MaterialTheme.colorScheme.onError else onAccent,
                modifier = Modifier
                    .size(40.dp)
                    .bounceClick()
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(id = if (isRecording) R.drawable.ic_custom_stop else R.drawable.ic_custom_voice),
                        contentDescription = if (isRecording) stringResource(R.string.audio_record_stop) else stringResource(R.string.audio_record_start),
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            // Waveform in the center
            val inactiveWaveformColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.22f)
            val recordingWaveformColor = MaterialTheme.colorScheme.error
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(28.dp)
                    .padding(horizontal = 2.dp)
            ) {
                val barWidth = 3.dp.toPx()
                val gap = 2.5.dp.toPx()
                val slot = barWidth + gap
                val maxBars = (size.width / slot).toInt().coerceAtLeast(1)

                if (isRecording) {
                    val count = amplitudes.size
                    for (i in 0 until minOf(count, maxBars)) {
                        val amp = amplitudes[count - 1 - i]
                        val x = size.width - (i * slot) - barWidth
                        if (x < 0) break

                        val barHeight = (size.height * amp).coerceIn(3.dp.toPx(), size.height)
                        val y = (size.height - barHeight) / 2f

                        drawRoundRect(
                            color = recordingWaveformColor,
                            topLeft = Offset(x, y),
                            size = Size(barWidth, barHeight),
                            cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                        )
                    }
                } else {
                    val restingHeight = 3.dp.toPx()
                    val y = (size.height - restingHeight) / 2f
                    for (i in 0 until maxBars) {
                        val x = i * slot
                        if (x + barWidth > size.width) break

                        drawRoundRect(
                            color = inactiveWaveformColor,
                            topLeft = Offset(x, y),
                            size = Size(barWidth, restingHeight),
                            cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Duration clock or REC indicator
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(end = if (isRecording) 4.dp else 10.dp)
            ) {
                if (isRecording) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.error.copy(alpha = pulseAlpha))
                    )
                }
                Text(
                    text = if (isRecording) timeStr else "00:00",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = com.hanan_bhatti.cobalt.ui.theme.LocalCobaltTypography.current.codeFontFamily,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = if (isRecording) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Cancel button when actively recording
            if (isRecording) {
                Surface(
                    onClick = cancelRecording,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.6f),
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(end = 4.dp)
                        .size(28.dp)
                        .bounceClick()
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_custom_close),
                            contentDescription = stringResource(R.string.audio_recorder_component_a11y_cancel_recording),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}
