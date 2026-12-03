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
import android.media.MediaPlayer
import android.net.Uri
import com.hanan_bhatti.cobalt.util.SafeLogger as Log
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.util.AudioWaveformExtractor
import kotlinx.coroutines.delay
import com.hanan_bhatti.cobalt.ui.components.common.CobaltBlurSurfaceRole
import com.hanan_bhatti.cobalt.ui.components.common.LocalCobaltBlurSettings
import com.hanan_bhatti.cobalt.ui.components.common.bounceClick
import com.hanan_bhatti.cobalt.ui.components.common.cobaltBlurSurface
import com.hanan_bhatti.cobalt.ui.components.common.cobaltBlurSurfaceColor
import com.hanan_bhatti.cobalt.ui.components.common.rememberCobaltBlurEnabled
import com.hanan_bhatti.cobalt.ui.theme.LocalCobaltTypography
import dev.chrisbanes.haze.HazeState

@Composable
fun AudioPlayer(
    audioUri: String,
    modifier: Modifier = Modifier,
    isUnavailable: Boolean = false,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    shadowElevation: androidx.compose.ui.unit.Dp = 1.dp,
    onRetryTranscript: (() -> Unit)? = null,
    onReRecord: (() -> Unit)? = null,
    isOcrLoading: Boolean = false,
    hazeState: HazeState? = null,
    useBlur: Boolean = false,
    chipsAbove: Boolean = false
) {
    if (isUnavailable || audioUri.isBlank()) {
        UnavailableMediaPlaceholder(modifier = modifier)
        return
    }

    val context = LocalContext.current
    var isPlaying by remember { mutableStateOf(false) }
    var isPrepared by remember { mutableStateOf(false) }
    var durationMs by remember { mutableStateOf(0) }
    var positionMs by remember { mutableStateOf(0) }
    var mediaPlayerRef by remember { mutableStateOf<MediaPlayer?>(null) }
    var waveformAmplitudes by remember(audioUri) { mutableStateOf<FloatArray?>(null) }

    LaunchedEffect(audioUri) {
        waveformAmplitudes = AudioWaveformExtractor.getWaveform(context, audioUri)
    }

    DisposableEffect(audioUri) {
        val player = MediaPlayer()
        mediaPlayerRef = player
        isPrepared = false
        isPlaying = false
        durationMs = 0
        positionMs = 0

        try {
            if (audioUri.startsWith("content://")) {
                player.setDataSource(context, Uri.parse(audioUri))
            } else {
                player.setDataSource(audioUri)
            }
            player.setOnPreparedListener { mp ->
                isPrepared = true
                durationMs = mp.duration
            }
            player.setOnCompletionListener {
                isPlaying = false
                positionMs = 0
            }
            player.setOnErrorListener { _, what, extra ->
                Log.e("AudioPlayer", "MediaPlayer error: what=$what, extra=$extra")
                isPlaying = false
                isPrepared = false
                true
            }
            player.prepareAsync()
        } catch (e: Exception) {
            Log.e("AudioPlayer", "Failed to setDataSource for $audioUri: ${e.message}", e)
        }

        onDispose {
            mediaPlayerRef = null
            try {
                if (player.isPlaying) {
                    player.stop()
                }
                player.reset()
                player.release()
            } catch (e: Exception) {
                // Ignore cleanup errors
            }
            isPrepared = false
            isPlaying = false
        }
    }

    LaunchedEffect(isPlaying, isPrepared) {
        while (isPlaying && isPrepared) {
            delay(50)
            mediaPlayerRef?.let { player ->
                try {
                    if (isPrepared) {
                        positionMs = player.currentPosition
                    }
                } catch (_: Exception) {
                }
            }
        }
    }

    val onAccent = if (accentColor.luminance() > 0.35f) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onPrimary
    var playbackSpeed by remember { mutableFloatStateOf(1f) }
    val pos = positionMs / 1000
    val dur = durationMs / 1000
    val posStr = "${pos / 60}:${if (pos % 60 < 10) "0" else ""}${pos % 60}"
    val durStr = "${dur / 60}:${if (dur % 60 < 10) "0" else ""}${dur % 60}"

    val blurSettings = LocalCobaltBlurSettings.current
    val blurActive = useBlur && hazeState != null && rememberCobaltBlurEnabled(blurSettings)
    val blurSurfaceColor = cobaltBlurSurfaceColor(CobaltBlurSurfaceRole.FLOATING_PILL)

    val actionChipsRow: @Composable () -> Unit = {
        if (onRetryTranscript != null || onReRecord != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val pillShape = CircleShape
                Surface(
                    shape = pillShape,
                    color = if (blurActive) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(
                        0.5.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                    ),
                    shadowElevation = if (blurActive) 0.dp else 1.dp,
                    modifier = Modifier.then(
                        if (blurActive) {
                            Modifier.cobaltBlurSurface(
                                hazeState = hazeState,
                                shape = pillShape,
                                role = CobaltBlurSurfaceRole.FLOATING_PILL,
                                surfaceColor = blurSurfaceColor,
                                settings = blurSettings,
                                enabled = true,
                                tintAlphaOverride = 0.78f
                            )
                        } else {
                            Modifier
                        }
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (onRetryTranscript != null) {
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .pointerInput(isOcrLoading, onRetryTranscript) {
                                        detectTapGestures {
                                            if (!isOcrLoading) onRetryTranscript()
                                        }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                                    .bounceClick(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                if (isOcrLoading) {
                                    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
                                    LoadingIndicator(modifier = Modifier.size(14.dp), color = accentColor)
                                    Text(
                                        stringResource(R.string.audio_player_component_transcribing),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = accentColor
                                    )
                                } else {
                                    Icon(painterResource(R.drawable.ic_custom_sync), null, tint = accentColor, modifier = Modifier.size(13.dp))
                                    Text(
                                        stringResource(R.string.audio_player_component_retry_transcript),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = accentColor
                                    )
                                }
                            }
                        }
                        if (onRetryTranscript != null && onReRecord != null) {
                            Box(
                                modifier = Modifier
                                    .width(0.75.dp)
                                    .height(14.dp)
                                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                            )
                        }
                        if (onReRecord != null) {
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .pointerInput(onReRecord) {
                                        detectTapGestures { onReRecord() }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                                    .bounceClick(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(painterResource(R.drawable.ic_custom_voice), null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(13.dp))
                                Text(
                                    stringResource(R.string.audio_player_component_re_record),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (chipsAbove) {
            actionChipsRow()
        }

        // Pill Capsule Player
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (blurActive) {
                        Modifier.cobaltBlurSurface(
                            hazeState = hazeState,
                            shape = CircleShape,
                            role = CobaltBlurSurfaceRole.FLOATING_PILL,
                            surfaceColor = blurSurfaceColor,
                            settings = blurSettings,
                            enabled = true
                        )
                    } else {
                        Modifier
                    }
                ),
            shape = CircleShape,
            color = if (blurActive) Color.Transparent else containerColor,
            border = BorderStroke(
                if (blurActive) 0.5.dp else 1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
            ),
            shadowElevation = if (blurActive) 0.dp else shadowElevation
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Play / Pause Circle Button
                Surface(
                    onClick = {
                        val player = mediaPlayerRef ?: return@Surface
                        if (!isPrepared) return@Surface
                        if (isPlaying) {
                            try { player.pause() } catch (e: Exception) { Log.e("AudioPlayer", "Pause error: ${e.message}") }
                            isPlaying = false
                        } else {
                            try {
                                if (positionMs >= durationMs && durationMs > 0) {
                                    player.seekTo(0)
                                    positionMs = 0
                                }
                                player.start()
                                isPlaying = true
                            } catch (e: Exception) { Log.e("AudioPlayer", "Start error: ${e.message}") }
                        }
                    },
                    shape = CircleShape,
                    color = accentColor,
                    contentColor = onAccent,
                    modifier = Modifier
                        .size(40.dp)
                        .bounceClick()
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Crossfade(targetState = isPlaying, label = "PlayPauseCrossfade") { playing ->
                            Icon(
                                painter = painterResource(id = if (playing) R.drawable.ic_custom_pause else R.drawable.ic_custom_play),
                                contentDescription = if (playing) stringResource(R.string.playback_pause) else stringResource(R.string.playback_play),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                // Waveform Scrubber
                val waveformProgress = if (durationMs > 0) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
                val inactiveWaveformColor = accentColor.copy(alpha = if (blurActive) 0.36f else 0.24f)
                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .height(28.dp)
                        .padding(horizontal = 2.dp)
                        .pointerInput(durationMs, isPrepared) {
                            detectTapGestures { offset ->
                                if (durationMs > 0 && isPrepared && size.width > 0) {
                                    val fraction = (offset.x / size.width).coerceIn(0f, 1f)
                                    val newPos = (fraction * durationMs).toInt()
                                    positionMs = newPos
                                    try { mediaPlayerRef?.seekTo(newPos) } catch (_: Exception) {}
                                }
                            }
                        }
                        .pointerInput(durationMs, isPrepared) {
                            detectHorizontalDragGestures { change, _ ->
                                if (durationMs > 0 && isPrepared && size.width > 0) {
                                    val fraction = (change.position.x / size.width).coerceIn(0f, 1f)
                                    val newPos = (fraction * durationMs).toInt()
                                    positionMs = newPos
                                    try { mediaPlayerRef?.seekTo(newPos) } catch (_: Exception) {}
                                }
                            }
                        }
                ) {
                    val barWidth = 3.dp.toPx()
                    val gap = 2.5.dp.toPx()
                    val slot = barWidth + gap
                    val maxBars = (size.width / slot).toInt().coerceAtLeast(1)

                    val amps = waveformAmplitudes
                    for (i in 0 until maxBars) {
                        val x = i * slot
                        if (x + barWidth > size.width) break
                        val amp = if (amps != null && amps.isNotEmpty()) {
                            val sampleIdx = (i * amps.size) / maxBars
                            amps[sampleIdx.coerceIn(0, amps.size - 1)]
                        } else {
                            0.15f
                        }
                        val barHeight = (size.height * amp).coerceIn(3.dp.toPx(), size.height)
                        val y = (size.height - barHeight) / 2f
                        val isPlayed = (x + barWidth / 2f) <= (waveformProgress * size.width)

                        drawRoundRect(
                            color = if (isPlayed) accentColor else inactiveWaveformColor,
                            topLeft = Offset(x, y),
                            size = Size(barWidth, barHeight),
                            cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Time readout
                Text(
                    text = if (isPlaying || positionMs > 0) posStr else durStr,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = com.hanan_bhatti.cobalt.ui.theme.LocalCobaltTypography.current.codeFontFamily,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.width(8.dp))

                // Integrated Speed Micro-Pill
                Surface(
                    onClick = {
                        val nextSpeed = when (playbackSpeed) {
                            1f -> 1.25f
                            1.25f -> 1.5f
                            1.5f -> 2f
                            else -> 1f
                        }
                        playbackSpeed = nextSpeed
                        mediaPlayerRef?.let { mp ->
                            try {
                                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M && isPrepared) {
                                    val wasPlaying = isPlaying
                                    mp.playbackParams = mp.playbackParams.setSpeed(nextSpeed)
                                    // CRITICAL: MediaPlayer.setSpeed unpauses playback if was paused; pause immediately to respect stopped state
                                    if (!wasPlaying) {
                                        mp.pause()
                                    }
                                }
                            } catch (_: Exception) {}
                        }
                    },
                    shape = RoundedCornerShape(8.dp),
                    color = accentColor.copy(alpha = 0.12f),
                    border = BorderStroke(0.5.dp, accentColor.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .padding(end = 4.dp)
                        .bounceClick()
                ) {
                    Text(
                        text = stringResource(R.string.audio_playback_speed, java.text.NumberFormat.getNumberInstance().format(playbackSpeed)),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = accentColor,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }
        }

        if (!chipsAbove) {
            actionChipsRow()
        }
    }
}
