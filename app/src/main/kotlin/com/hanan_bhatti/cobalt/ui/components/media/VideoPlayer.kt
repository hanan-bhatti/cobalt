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

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.view.TextureView
import android.view.Window
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import coil3.compose.AsyncImage
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.media.extractYouTubeVideoId
import com.hanan_bhatti.cobalt.ui.components.common.CobaltBlurSettings
import com.hanan_bhatti.cobalt.ui.components.common.CobaltBlurSurfaceRole
import com.hanan_bhatti.cobalt.ui.components.common.LocalCobaltBlurSettings
import com.hanan_bhatti.cobalt.ui.components.common.bounceClick
import com.hanan_bhatti.cobalt.ui.components.common.cobaltBlurSurface
import com.hanan_bhatti.cobalt.ui.components.common.cobaltBlurSurfaceColor
import com.hanan_bhatti.cobalt.ui.components.common.cobaltHazeSource
import com.hanan_bhatti.cobalt.ui.components.common.rememberCobaltBlurEnabled
import com.hanan_bhatti.cobalt.ui.theme.LocalCobaltTypography
import com.hanan_bhatti.cobalt.ui.theme.LocalIsDarkTheme
import com.hanan_bhatti.cobalt.util.SafeLogger as Log
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private const val TAG = "VideoPlayer"
private const val STEP_SEEK_MS = 10_000L
private val PLAYBACK_SPEEDS = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

@Stable
@OptIn(UnstableApi::class)
private class CobaltVideoController(
    val exoPlayer: ExoPlayer,
    private val scope: CoroutineScope,
    initialAspectRatio: Float
) {
    var exactAspectRatio by mutableFloatStateOf(initialAspectRatio)
    var isPlaying by mutableStateOf(false)
    var isBuffering by mutableStateOf(true)
    var isEnded by mutableStateOf(false)
    var isMuted by mutableStateOf(false)
    var playbackSpeed by mutableFloatStateOf(1.0f)
    var playbackError by mutableStateOf<PlaybackException?>(null)
    var hasRenderedFirstFrame by mutableStateOf(false)
    var isFullscreenControlsVisible by mutableStateOf(false)

    var currentPositionMs by mutableLongStateOf(0L)
    var durationMs by mutableLongStateOf(0L)
    var bufferedPositionMs by mutableLongStateOf(0L)

    var isScrubbing by mutableStateOf(false)
    var scrubPositionMs by mutableLongStateOf(0L)
    var pendingStepSeekMs by mutableStateOf<Long?>(null)
    var seekBurstDeltaSec by mutableIntStateOf(0)
    var ignoreTickerUntilElapsedMs by mutableLongStateOf(0L)

    val scrubSeekChannel = Channel<Long>(Channel.CONFLATED)
    private var stepSnapJob: Job? = null
    private var burstClearJob: Job? = null

    val displayPositionMs: Long
        get() = when {
            isScrubbing -> scrubPositionMs
            pendingStepSeekMs != null -> pendingStepSeekMs!!
            else -> currentPositionMs
        }

    fun syncPositionSnapshot() {
        val player = exoPlayer
        if (!isScrubbing && pendingStepSeekMs == null) {
            currentPositionMs = player.currentPosition.coerceAtLeast(0L)
        }
        bufferedPositionMs = player.bufferedPosition.coerceAtLeast(0L)
        val d = player.duration
        if (d > 0L) durationMs = d
    }

    fun togglePlayPause() {
        if (isEnded) {
            isEnded = false
            exoPlayer.setSeekParameters(SeekParameters.EXACT)
            exoPlayer.seekTo(0L)
            currentPositionMs = 0L
            exoPlayer.play()
        } else if (exoPlayer.isPlaying) {
            exoPlayer.pause()
        } else {
            exoPlayer.play()
        }
    }

    fun toggleMute() {
        isMuted = !isMuted
        exoPlayer.volume = if (isMuted) 0f else 1f
    }

    fun cycleSpeed() {
        val currentIdx = PLAYBACK_SPEEDS.indexOfFirst { abs(it - playbackSpeed) < 0.05f }
        val next = PLAYBACK_SPEEDS[(currentIdx + 1) % PLAYBACK_SPEEDS.size]
        playbackSpeed = next
        exoPlayer.setPlaybackSpeed(next)
    }

    fun beginScrub(initialTargetMs: Long) {
        val safeDuration = durationMs.coerceAtLeast(0L)
        val clamped = initialTargetMs.coerceIn(0L, safeDuration)
        stepSnapJob?.cancel()
        pendingStepSeekMs = null
        isScrubbing = true
        scrubPositionMs = clamped
        if (isEnded && clamped < safeDuration) {
            isEnded = false
        }
        exoPlayer.setScrubbingModeEnabled(true)
        exoPlayer.setSeekParameters(SeekParameters.PREVIOUS_SYNC)
        scrubSeekChannel.trySend(clamped)
    }

    fun updateScrub(targetMs: Long) {
        if (!isScrubbing) {
            beginScrub(targetMs)
            return
        }
        val clamped = targetMs.coerceIn(0L, durationMs.coerceAtLeast(0L))
        scrubPositionMs = clamped
        if (isEnded && clamped < durationMs) {
            isEnded = false
        }
        scrubSeekChannel.trySend(clamped)
    }

    fun endScrub() {
        if (!isScrubbing) return
        val finalTarget = scrubPositionMs.coerceIn(0L, durationMs.coerceAtLeast(0L))
        // Drain any stale queued scrub target before snapping to exact frame
        while (scrubSeekChannel.tryReceive().isSuccess) {
            // drain
        }
        isScrubbing = false
        currentPositionMs = finalTarget
        if (isEnded && finalTarget < durationMs) {
            isEnded = false
        }
        ignoreTickerUntilElapsedMs = SystemClock.elapsedRealtime() + 280L
        exoPlayer.setSeekParameters(SeekParameters.EXACT)
        exoPlayer.seekTo(finalTarget)
        exoPlayer.setScrubbingModeEnabled(false)
    }

    fun stepSeek(deltaMs: Long) {
        val safeDuration = durationMs.coerceAtLeast(0L)
        if (safeDuration <= 0L) return

        val basePos = pendingStepSeekMs ?: if (isScrubbing) scrubPositionMs else currentPositionMs
        val target = (basePos + deltaMs).coerceIn(0L, safeDuration)
        pendingStepSeekMs = target
        currentPositionMs = target
        isEnded = target >= safeDuration && isEnded

        val deltaSec = (deltaMs / 1000L).toInt()
        val sameSign = (seekBurstDeltaSec >= 0 && deltaSec >= 0) || (seekBurstDeltaSec <= 0 && deltaSec <= 0)
        seekBurstDeltaSec = if (sameSign) seekBurstDeltaSec + deltaSec else deltaSec

        exoPlayer.setSeekParameters(SeekParameters.CLOSEST_SYNC)
        exoPlayer.seekTo(target)

        stepSnapJob?.cancel()
        stepSnapJob = scope.launch {
            delay(220L)
            exoPlayer.setSeekParameters(SeekParameters.EXACT)
            exoPlayer.seekTo(target)
            ignoreTickerUntilElapsedMs = SystemClock.elapsedRealtime() + 260L
            pendingStepSeekMs = null
        }

        burstClearJob?.cancel()
        burstClearJob = scope.launch {
            delay(750L)
            seekBurstDeltaSec = 0
        }
    }
}

@OptIn(UnstableApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun VideoPlayer(
    videoUri: String,
    modifier: Modifier = Modifier,
    isUnavailable: Boolean = false,
    itemId: String? = null,
    thumbnailUrl: String? = null
) {
    if (isUnavailable || videoUri.isBlank()) {
        UnavailableMediaPlaceholder(modifier = modifier)
        return
    }

    val isYouTube = remember(videoUri) {
        extractYouTubeVideoId(videoUri) != null
    }
    if (isYouTube) {
        YouTubeTrailerPlayer(
            trailerUrl = videoUri,
            modifier = modifier
        )
        return
    }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()

    val resolvedPlayableUri = remember(videoUri, itemId) {
        resolveLocalOrRemotePath(context, videoUri, itemId)
    }

    val precomputedAspect = remember(resolvedPlayableUri) {
        extractExactAspectRatio(context, resolvedPlayableUri)
    }

    var retryTrigger by remember { mutableIntStateOf(0) }
    var hasRecoveredFromRangeError by remember(resolvedPlayableUri, retryTrigger) { mutableStateOf(false) }

    val controller = remember(resolvedPlayableUri, retryTrigger) {
        val parsedUri = if (resolvedPlayableUri.startsWith("/")) {
            Uri.fromFile(File(resolvedPlayableUri))
        } else {
            Uri.parse(resolvedPlayableUri)
        }

        val httpDataSourceFactory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(25_000)
            .setUserAgent("Cobalt-Android-Media/1.0")

        val universalDataSourceFactory = DefaultDataSource.Factory(context, httpDataSourceFactory)
        val extractorsFactory = DefaultExtractorsFactory().setConstantBitrateSeekingEnabled(true)
        val mediaSourceFactory = DefaultMediaSourceFactory(universalDataSourceFactory, extractorsFactory)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        val exoPlayer = ExoPlayer.Builder(context)
            .setMediaSourceFactory(mediaSourceFactory)
            .setAudioAttributes(audioAttributes, true)
            .build().apply {
                setMediaItem(MediaItem.fromUri(parsedUri))
                prepare()
            }

        CobaltVideoController(
            exoPlayer = exoPlayer,
            scope = coroutineScope,
            initialAspectRatio = precomputedAspect ?: (16f / 9f)
        )
    }

    var isFullscreen by remember(controller) { mutableStateOf(false) }
    var areControlsVisible by remember { mutableStateOf(true) }
    var lastInteractionMs by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }

    fun markInteraction() {
        lastInteractionMs = SystemClock.elapsedRealtime()
    }

    // Coalesced scrubbing seek dispatcher: latest-wins with minimal 40ms frame pacing so rapid
    // back-and-forth scrubbing stays fluid whether playing or paused without choking codecs.
    LaunchedEffect(controller) {
        var lastDispatchedMs = -1L
        var lastDispatchedAt = 0L
        for (targetMs in controller.scrubSeekChannel) {
            val now = SystemClock.elapsedRealtime()
            val elapsed = now - lastDispatchedAt
            if (elapsed < 40L && lastDispatchedMs >= 0L && abs(targetMs - lastDispatchedMs) < 350L) {
                delay(40L - elapsed)
            }
            var latest = targetMs
            while (true) {
                val newer = controller.scrubSeekChannel.tryReceive().getOrNull() ?: break
                latest = newer
            }
            if (!controller.isScrubbing) continue
            controller.exoPlayer.seekTo(latest)
            lastDispatchedMs = latest
            lastDispatchedAt = SystemClock.elapsedRealtime()
        }
    }

    // ExoPlayer listener + release
    DisposableEffect(controller) {
        val player = controller.exoPlayer
        val listener = object : Player.Listener {
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    val pixelRatio = if (videoSize.pixelWidthHeightRatio > 0f) videoSize.pixelWidthHeightRatio else 1f
                    val aspect = (videoSize.width.toFloat() * pixelRatio) / videoSize.height.toFloat()
                    if (aspect > 0.1f) {
                        controller.exactAspectRatio = aspect
                    }
                }
            }

            override fun onRenderedFirstFrame() {
                controller.hasRenderedFirstFrame = true
                controller.isBuffering = false
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                controller.isBuffering = playbackState == Player.STATE_BUFFERING
                controller.isEnded = playbackState == Player.STATE_ENDED
                controller.isPlaying = player.isPlaying
                val d = player.duration
                if (d > 0) controller.durationMs = d
                if (playbackState == Player.STATE_READY || playbackState == Player.STATE_ENDED) {
                    controller.playbackError = null
                    if (!controller.isScrubbing && controller.pendingStepSeekMs == null &&
                        SystemClock.elapsedRealtime() >= controller.ignoreTickerUntilElapsedMs
                    ) {
                        controller.currentPositionMs = player.currentPosition.coerceAtLeast(0L)
                    }
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                controller.isPlaying = playing
            }

            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int
            ) {
                if (!controller.isScrubbing && controller.pendingStepSeekMs == null &&
                    SystemClock.elapsedRealtime() >= controller.ignoreTickerUntilElapsedMs
                ) {
                    controller.currentPositionMs = newPosition.positionMs.coerceAtLeast(0L)
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                Log.e(TAG, "ExoPlayer error [${error.errorCodeName}]: ${error.message}", error)
                if (error.errorCode == PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE && !hasRecoveredFromRangeError) {
                    hasRecoveredFromRangeError = true
                    player.seekTo(0L)
                    player.prepare()
                    player.play()
                    return
                }
                controller.playbackError = error
                controller.isBuffering = false
                controller.isPlaying = false
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    // Idle-zero ticker: only reads player position while controls or scrub HUD are actually visible.
    val shouldTickProgress = controller.isPlaying &&
        (areControlsVisible || controller.isFullscreenControlsVisible || controller.isScrubbing)
    LaunchedEffect(controller, shouldTickProgress) {
        if (!shouldTickProgress) return@LaunchedEffect
        val player = controller.exoPlayer
        while (true) {
            if (!controller.isScrubbing &&
                controller.pendingStepSeekMs == null &&
                SystemClock.elapsedRealtime() >= controller.ignoreTickerUntilElapsedMs
            ) {
                controller.currentPositionMs = player.currentPosition.coerceAtLeast(0L)
            }
            controller.bufferedPositionMs = player.bufferedPosition.coerceAtLeast(0L)
            val d = player.duration
            if (d > 0) controller.durationMs = d
            delay(100L)
        }
    }

    LaunchedEffect(areControlsVisible, controller.isFullscreenControlsVisible) {
        if (areControlsVisible || controller.isFullscreenControlsVisible) {
            controller.syncPositionSnapshot()
        }
    }

    // Auto-hide controls after 3.2s while playing and not scrubbing
    LaunchedEffect(areControlsVisible, controller.isPlaying, lastInteractionMs, controller.isScrubbing) {
        if (areControlsVisible && controller.isPlaying && !controller.isScrubbing) {
            delay(3200L)
            areControlsVisible = false
        }
    }

    // Pause when backgrounded
    DisposableEffect(lifecycleOwner, controller) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                if (controller.exoPlayer.isPlaying) {
                    controller.exoPlayer.pause()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val safeAspect = controller.exactAspectRatio.coerceIn(0.5625f, 2.4f)
    val blurSettings = LocalCobaltBlurSettings.current
    val useBlur = rememberCobaltBlurEnabled(blurSettings)
    val inlineHazeState = remember { HazeState() }
    val showInlineOverlayPills = !isFullscreen && (
        areControlsVisible ||
            controller.isScrubbing ||
            controller.seekBurstDeltaSec != 0 ||
            (controller.isBuffering && controller.pendingStepSeekMs == null)
        )
    val hostView = LocalView.current
    val winLoc = remember { IntArray(2) }
    val scrLoc = remember { IntArray(2) }
    var originRectOnScreen by remember { mutableStateOf<Rect?>(null) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(safeAspect)
            .onGloballyPositioned { coords ->
                hostView.getLocationInWindow(winLoc)
                hostView.getLocationOnScreen(scrLoc)
                val offsetX = (scrLoc[0] - winLoc[0]).toFloat()
                val offsetY = (scrLoc[1] - winLoc[1]).toFloat()
                originRectOnScreen = coords.boundsInWindow().translate(offsetX, offsetY)
            }
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        // Real-time Haze source only captures while controls/HUD pills are visible
        Box(
            modifier = Modifier
                .fillMaxSize()
                .cobaltHazeSource(
                    state = inlineHazeState,
                    enabled = useBlur && showInlineOverlayPills
                )
                .background(Color.Black)
        ) {
            VideoTextureSurface(
                exoPlayer = controller.exoPlayer,
                videoAspect = controller.exactAspectRatio,
                fillContainer = false,
                isActiveSurface = !isFullscreen,
                modifier = Modifier.fillMaxSize()
            )

            if (!controller.hasRenderedFirstFrame && !thumbnailUrl.isNullOrBlank() && controller.playbackError == null) {
                AsyncImage(
                    model = thumbnailUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        if (controller.playbackError != null) {
            VideoErrorOverlay(
                error = controller.playbackError!!,
                onRetry = {
                    controller.playbackError = null
                    controller.isBuffering = true
                    controller.hasRenderedFirstFrame = false
                    retryTrigger++
                }
            )
        } else {
            VideoControlsOverlay(
                controller = controller,
                hazeState = inlineHazeState,
                blurSettings = blurSettings,
                useBlur = useBlur,
                isFullscreen = false,
                fillViewport = false,
                isPortraitFullscreen = false,
                areControlsVisible = areControlsVisible,
                onToggleControls = {
                    areControlsVisible = !areControlsVisible
                    markInteraction()
                },
                onInteraction = ::markInteraction,
                onToggleFullscreen = {
                    markInteraction()
                    isFullscreen = true
                },
                onToggleFitFill = {},
                onToggleOrientation = {},
                onExitFullscreen = {}
            )
        }
    }

    if (isFullscreen && controller.playbackError == null) {
        FullscreenVideoDialog(
            controller = controller,
            originRectOnScreen = originRectOnScreen,
            originCornerDp = 20f,
            onDismiss = {
                isFullscreen = false
                markInteraction()
            }
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun FullscreenVideoDialog(
    controller: CobaltVideoController,
    originRectOnScreen: Rect?,
    originCornerDp: Float,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val coroutineScope = rememberCoroutineScope()

    val isVideoPortrait = controller.exactAspectRatio < 0.96f
    var manualPortraitOverride by remember { mutableStateOf<Boolean?>(null) }
    val wantsPortrait = manualPortraitOverride ?: isVideoPortrait

    var fillViewport by remember { mutableStateOf(false) }
    var areControlsVisible by remember { mutableStateOf(true) }
    var lastInteractionMs by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var isClosing by remember { mutableStateOf(false) }

    fun markInteraction() {
        lastInteractionMs = SystemClock.elapsedRealtime()
    }

    LaunchedEffect(areControlsVisible) {
        controller.isFullscreenControlsVisible = areControlsVisible
        if (areControlsVisible) controller.syncPositionSnapshot()
    }

    DisposableEffect(Unit) {
        onDispose {
            controller.isFullscreenControlsVisible = false
        }
    }

    LaunchedEffect(areControlsVisible, controller.isPlaying, lastInteractionMs, controller.isScrubbing, isClosing) {
        if (!isClosing && areControlsVisible && controller.isPlaying && !controller.isScrubbing) {
            delay(3200L)
            areControlsVisible = false
        }
    }

    val openCloseAnim = remember { Animatable(0f) }

    fun requestDismiss() {
        if (isClosing) return
        isClosing = true
        areControlsVisible = false
        coroutineScope.launch {
            openCloseAnim.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 0.90f, stiffness = 430f)
            )
            onDismiss()
        }
    }

    Dialog(
        onDismissRequest = ::requestDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val dialogView = LocalView.current
        val dialogWindow = remember(dialogView) { (dialogView.parent as? DialogWindowProvider)?.window }

        FullscreenSystemUiEffect(
            activity = activity,
            dialogWindow = dialogWindow,
            dialogView = dialogView
        )

        BackHandler(enabled = true) {
            requestDismiss()
        }

        val dlgWinLoc = remember { IntArray(2) }
        val dlgScrLoc = remember { IntArray(2) }
        var overlayOriginOnScreen by remember { mutableStateOf(Offset.Zero) }
        val rawCutoutInsets = WindowInsets.displayCutout.asPaddingValues()
        val blurSettings = LocalCobaltBlurSettings.current
        val useBlur = rememberCobaltBlurEnabled(blurSettings)
        val fullscreenHazeState = remember { HazeState() }
        val showFullscreenOverlayPills = !isClosing && (
            areControlsVisible ||
                controller.isScrubbing ||
                controller.seekBurstDeltaSec != 0 ||
                (controller.isBuffering && controller.pendingStepSeekMs == null)
            )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
                .onGloballyPositioned { coords ->
                    dialogView.getLocationInWindow(dlgWinLoc)
                    dialogView.getLocationOnScreen(dlgScrLoc)
                    val winX = (dlgScrLoc[0] - dlgWinLoc[0]).toFloat()
                    val winY = (dlgScrLoc[1] - dlgWinLoc[1]).toFloat()
                    val pos = coords.positionInWindow()
                    overlayOriginOnScreen = Offset(winX + pos.x, winY + pos.y)
                },
            contentAlignment = Alignment.Center
        ) {
            val containerW = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
            val containerH = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
            val isPhysicalLandscape = containerW > containerH

            val targetRotationDeg = when {
                !isPhysicalLandscape && !wantsPortrait -> 90f
                isPhysicalLandscape && wantsPortrait -> -90f
                else -> 0f
            }
            val isQuarterTurn = abs(targetRotationDeg) > 45f

            val videoAspect = controller.exactAspectRatio.coerceIn(0.2f, 4f)
            val portFit = computeFittedSize(containerW, containerH, videoAspect)
            val landFit = computeFittedSize(containerH, containerW, videoAspect)
            val baseW = maxOf(portFit.width, landFit.width).coerceAtLeast(1f)
            val baseH = maxOf(portFit.height, landFit.height).coerceAtLeast(1f)

            val stageW = if (isQuarterTurn) containerH else containerW
            val stageH = if (isQuarterTurn) containerW else containerH
            val fitScale = minOf(stageW / baseW, stageH / baseH).coerceAtLeast(0.01f)
            val fillScale = maxOf(stageW / baseW, stageH / baseH).coerceAtLeast(0.01f)
            val targetDestScale = if (fillViewport) fillScale else fitScale

            val rotationAnim = remember { Animatable(targetRotationDeg) }
            val scaleAnim = remember { Animatable(targetDestScale) }
            val controlsRotateAlpha = remember { Animatable(1f) }
            var displayedQuarterTurn by remember { mutableStateOf(isQuarterTurn) }
            var displayedRotDeg by remember { mutableFloatStateOf(targetRotationDeg) }
            var hasInitializedStage by remember { mutableStateOf(false) }

            LaunchedEffect(Unit) {
                openCloseAnim.snapTo(0f)
                openCloseAnim.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(dampingRatio = 0.88f, stiffness = 400f)
                )
            }

            LaunchedEffect(targetRotationDeg) {
                if (!isClosing) {
                    rotationAnim.animateTo(
                        targetValue = targetRotationDeg,
                        animationSpec = spring(dampingRatio = 0.86f, stiffness = 380f)
                    )
                }
            }

            LaunchedEffect(targetDestScale) {
                if (!isClosing) {
                    scaleAnim.animateTo(
                        targetValue = targetDestScale,
                        animationSpec = spring(dampingRatio = 0.86f, stiffness = 420f)
                    )
                }
            }

            LaunchedEffect(isQuarterTurn, targetRotationDeg) {
                if (!hasInitializedStage) {
                    hasInitializedStage = true
                    displayedQuarterTurn = isQuarterTurn
                    displayedRotDeg = targetRotationDeg
                    controlsRotateAlpha.snapTo(1f)
                } else if (displayedQuarterTurn != isQuarterTurn || displayedRotDeg != targetRotationDeg) {
                    controlsRotateAlpha.animateTo(0f, tween(90))
                    displayedQuarterTurn = isQuarterTurn
                    displayedRotDeg = targetRotationDeg
                    controlsRotateAlpha.animateTo(1f, tween(150))
                }
            }

            val visibleOrigin = originRectOnScreen
                ?.translate(-overlayOriginOnScreen.x, -overlayOriginOnScreen.y)
                ?.takeIf { rect ->
                    rect.width > 8f &&
                        rect.height > 8f &&
                        rect.bottom > 0f &&
                        rect.top < containerH &&
                        rect.right > 0f &&
                        rect.left < containerW
                }
            val originCornerPx = with(density) { originCornerDp.dp.toPx() }

            // Haze source wraps backdrop + GPU-transformed TextureView stage (constant TextureView size = 0 reallocations)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind {
                        drawRect(Color.Black.copy(alpha = openCloseAnim.value.coerceIn(0f, 1f)))
                    }
                    .cobaltHazeSource(
                        state = fullscreenHazeState,
                        enabled = useBlur && showFullscreenOverlayPills
                    ),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .requiredSize(with(density) { baseW.toDp() }, with(density) { baseH.toDp() })
                        .graphicsLayer {
                            val t = openCloseAnim.value.coerceIn(0f, 1f)
                            val destScale = scaleAnim.value
                            val destRot = rotationAnim.value
                            if (visibleOrigin != null) {
                                translationX = lerp(visibleOrigin.center.x - containerW * 0.5f, 0f, t)
                                translationY = lerp(visibleOrigin.center.y - containerH * 0.5f, 0f, t)
                                val sx = lerp((visibleOrigin.width / baseW).coerceAtLeast(0.05f), destScale, t)
                                val sy = lerp((visibleOrigin.height / baseH).coerceAtLeast(0.05f), destScale, t)
                                scaleX = sx
                                scaleY = sy
                                rotationZ = lerp(0f, destRot, t)
                                val cornerPx = lerp(originCornerPx, 0f, t) / maxOf(sx, sy, 0.01f)
                                if (cornerPx > 0.5f) {
                                    shape = RoundedCornerShape((cornerPx / density.density).dp)
                                    clip = true
                                } else {
                                    shape = RectangleShape
                                    clip = false
                                }
                                alpha = 1f
                            } else {
                                val s = lerp(0.86f, 1f, t) * destScale
                                scaleX = s
                                scaleY = s
                                rotationZ = destRot
                                val cornerPx = lerp(originCornerPx, 0f, t) / maxOf(s, 0.01f)
                                if (cornerPx > 0.5f) {
                                    shape = RoundedCornerShape((cornerPx / density.density).dp)
                                    clip = true
                                } else {
                                    shape = RectangleShape
                                    clip = false
                                }
                                alpha = t
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    FixedFullscreenTextureView(
                        exoPlayer = controller.exoPlayer,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Logical HUD overlay in matching portrait or rotated landscape coordinates
            val hudW = if (displayedQuarterTurn) maxHeight else maxWidth
            val hudH = if (displayedQuarterTurn) maxWidth else maxHeight
            val cutoutStartRaw = rawCutoutInsets.calculateStartPadding(layoutDirection)
            val cutoutEndRaw = rawCutoutInsets.calculateEndPadding(layoutDirection)
            val cutoutTopRaw = rawCutoutInsets.calculateTopPadding()
            val cutoutBottomRaw = rawCutoutInsets.calculateBottomPadding()
            val hudSafePadding = when {
                displayedRotDeg > 45f -> PaddingValues(
                    start = maxOf(cutoutTopRaw, 8.dp),
                    end = maxOf(cutoutBottomRaw, 8.dp),
                    top = maxOf(cutoutEndRaw, 8.dp),
                    bottom = maxOf(cutoutStartRaw, 8.dp)
                )
                displayedRotDeg < -45f -> PaddingValues(
                    start = maxOf(cutoutBottomRaw, 8.dp),
                    end = maxOf(cutoutTopRaw, 8.dp),
                    top = maxOf(cutoutStartRaw, 8.dp),
                    bottom = maxOf(cutoutEndRaw, 8.dp)
                )
                else -> PaddingValues(
                    start = cutoutStartRaw,
                    end = cutoutEndRaw,
                    top = maxOf(cutoutTopRaw, 10.dp),
                    bottom = maxOf(cutoutBottomRaw, 10.dp)
                )
            }

            Box(
                modifier = Modifier
                    .requiredSize(hudW, hudH)
                    .graphicsLayer {
                        val t = openCloseAnim.value.coerceIn(0f, 1f)
                        val openGate = if (isClosing) {
                            ((t - 0.65f) / 0.35f).coerceIn(0f, 1f)
                        } else {
                            ((t - 0.45f) / 0.55f).coerceIn(0f, 1f)
                        }
                        rotationZ = displayedRotDeg
                        alpha = openGate * controlsRotateAlpha.value
                    }
            ) {
                VideoControlsOverlay(
                    controller = controller,
                    hazeState = fullscreenHazeState,
                    blurSettings = blurSettings,
                    useBlur = useBlur,
                    isFullscreen = true,
                    fillViewport = fillViewport,
                    isPortraitFullscreen = wantsPortrait,
                    areControlsVisible = areControlsVisible,
                    contentSafePadding = hudSafePadding,
                    onToggleControls = {
                        areControlsVisible = !areControlsVisible
                        markInteraction()
                    },
                    onInteraction = ::markInteraction,
                    onToggleFullscreen = ::requestDismiss,
                    onToggleFitFill = {
                        fillViewport = !fillViewport
                        markInteraction()
                    },
                    onToggleOrientation = {
                        manualPortraitOverride = !wantsPortrait
                        markInteraction()
                    },
                    onExitFullscreen = ::requestDismiss
                )
            }
        }
    }
}

@Composable
private fun FullscreenSystemUiEffect(
    activity: Activity?,
    dialogWindow: Window?,
    dialogView: android.view.View
) {
    DisposableEffect(activity, dialogWindow, dialogView) {
        val prevOrientation = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        val actController = activity?.window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        val dlgController = dialogWindow?.let { WindowCompat.getInsetsController(it, dialogView) }
        val prevBehavior = actController?.systemBarsBehavior
        val prevModeId = dialogWindow?.attributes?.preferredDisplayModeId ?: 0
        val prevRefreshRate = dialogWindow?.attributes?.preferredRefreshRate ?: 0f

        // Lock physical Activity orientation while Dialog rotates purely on GPU (zero Activity relayout).
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LOCKED

        listOfNotNull(actController, dlgController).forEach { ctrl ->
            ctrl.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            ctrl.hide(WindowInsetsCompat.Type.systemBars())
        }
        dialogWindow?.let { win ->
            WindowCompat.setDecorFitsSystemWindows(win, false)
            win.setWindowAnimations(0)
            win.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            win.setDimAmount(0f)
            win.setBackgroundDrawableResource(android.R.color.transparent)
            val lp = win.attributes
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            val display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                activity?.display ?: dialogView.display
            } else {
                @Suppress("DEPRECATION")
                activity?.windowManager?.defaultDisplay
            }
            val currentMode = display?.mode
            val bestMode = if (currentMode != null) {
                display.supportedModes
                    .filter { it.physicalWidth == currentMode.physicalWidth && it.physicalHeight == currentMode.physicalHeight }
                    .maxByOrNull { it.refreshRate }
            } else null
            if (bestMode != null) {
                lp.preferredDisplayModeId = bestMode.modeId
                lp.preferredRefreshRate = bestMode.refreshRate
            }
            win.attributes = lp
        }

        onDispose {
            listOfNotNull(actController, dlgController).forEach { ctrl ->
                ctrl.show(WindowInsetsCompat.Type.systemBars())
                if (prevBehavior != null) {
                    ctrl.systemBarsBehavior = prevBehavior
                }
            }
            dialogWindow?.let { win ->
                val lp = win.attributes
                lp.preferredDisplayModeId = prevModeId
                lp.preferredRefreshRate = prevRefreshRate
                win.attributes = lp
            }
            activity?.requestedOrientation = prevOrientation
        }
    }
}

private fun computeFittedSize(containerW: Float, containerH: Float, aspect: Float): Size {
    val safeAspect = aspect.coerceIn(0.2f, 4f)
    val containerAspect = (containerW / containerH.coerceAtLeast(1f)).coerceAtLeast(0.1f)
    return if (safeAspect > containerAspect) {
        Size(containerW, containerW / safeAspect)
    } else {
        Size(containerH * safeAspect, containerH)
    }
}

@OptIn(UnstableApi::class)
private fun attachTextureSurface(exoPlayer: ExoPlayer, tv: TextureView) {
    exoPlayer.setVideoTextureView(tv)
    if (!exoPlayer.isPlaying && exoPlayer.playbackState == Player.STATE_READY) {
        exoPlayer.setSeekParameters(SeekParameters.EXACT)
        exoPlayer.seekTo(exoPlayer.currentPosition)
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun FixedFullscreenTextureView(
    exoPlayer: ExoPlayer,
    modifier: Modifier = Modifier
) {
    val viewHolder = remember { arrayOfNulls<TextureView>(1) }
    var attachedForPlayer by remember { mutableStateOf<ExoPlayer?>(null) }

    DisposableEffect(exoPlayer) {
        val tv = viewHolder[0]
        if (tv != null && attachedForPlayer !== exoPlayer) {
            attachTextureSurface(exoPlayer, tv)
            attachedForPlayer = exoPlayer
        }
        onDispose {
            viewHolder[0]?.let { exoPlayer.clearVideoTextureView(it) }
            if (attachedForPlayer === exoPlayer) attachedForPlayer = null
        }
    }

    AndroidView(
        factory = { ctx ->
            TextureView(ctx).also { tv ->
                viewHolder[0] = tv
                attachTextureSurface(exoPlayer, tv)
                attachedForPlayer = exoPlayer
            }
        },
        update = { tv ->
            if (viewHolder[0] !== tv || attachedForPlayer !== exoPlayer) {
                viewHolder[0] = tv
                attachTextureSurface(exoPlayer, tv)
                attachedForPlayer = exoPlayer
            }
        },
        modifier = modifier
    )
}

@OptIn(UnstableApi::class)
@Composable
private fun VideoTextureSurface(
    exoPlayer: ExoPlayer,
    videoAspect: Float,
    fillContainer: Boolean,
    isActiveSurface: Boolean,
    modifier: Modifier = Modifier
) {
    val safeVideoAspect = videoAspect.coerceIn(0.2f, 4f)
    val viewHolder = remember { arrayOfNulls<TextureView>(1) }
    var attachedActive by remember { mutableStateOf(false) }

    DisposableEffect(exoPlayer, isActiveSurface) {
        val tv = viewHolder[0]
        if (tv != null && isActiveSurface && !attachedActive) {
            attachTextureSurface(exoPlayer, tv)
            attachedActive = true
        }
        onDispose {
            viewHolder[0]?.let { bound -> exoPlayer.clearVideoTextureView(bound) }
            attachedActive = false
        }
    }

    BoxWithConstraints(
        modifier = modifier.clipToBounds(),
        contentAlignment = Alignment.Center
    ) {
        val containerAspect = (maxWidth.value / maxHeight.value.coerceAtLeast(1f)).coerceAtLeast(0.1f)
        val (targetW, targetH) = if (fillContainer) {
            if (safeVideoAspect > containerAspect) {
                (maxHeight * safeVideoAspect) to maxHeight
            } else {
                maxWidth to (maxWidth / safeVideoAspect)
            }
        } else {
            if (safeVideoAspect > containerAspect) {
                maxWidth to (maxWidth / safeVideoAspect)
            } else {
                (maxHeight * safeVideoAspect) to maxHeight
            }
        }

        AndroidView(
            factory = { ctx ->
                TextureView(ctx).also { tv ->
                    viewHolder[0] = tv
                    if (isActiveSurface) {
                        attachTextureSurface(exoPlayer, tv)
                        attachedActive = true
                    }
                }
            },
            update = { tv ->
                if (viewHolder[0] !== tv) {
                    viewHolder[0] = tv
                    if (isActiveSurface) {
                        attachTextureSurface(exoPlayer, tv)
                        attachedActive = true
                    }
                }
            },
            modifier = Modifier.size(width = targetW, height = targetH)
        )
    }
}

@Composable
private fun Modifier.playerHazeSurface(
    hazeState: HazeState,
    shape: Shape,
    surfaceColor: Color,
    borderColor: Color,
    blurSettings: CobaltBlurSettings,
    useBlur: Boolean
): Modifier = cobaltBlurSurface(
    hazeState = hazeState,
    shape = shape,
    role = CobaltBlurSurfaceRole.FLOATING_PILL,
    surfaceColor = surfaceColor,
    settings = blurSettings,
    enabled = useBlur
).border(0.5.dp, borderColor, shape)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun VideoControlsOverlay(
    controller: CobaltVideoController,
    hazeState: HazeState,
    blurSettings: CobaltBlurSettings,
    useBlur: Boolean,
    isFullscreen: Boolean,
    fillViewport: Boolean,
    isPortraitFullscreen: Boolean,
    areControlsVisible: Boolean,
    contentSafePadding: PaddingValues = PaddingValues(0.dp),
    onToggleControls: () -> Unit,
    onInteraction: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onToggleFitFill: () -> Unit,
    onToggleOrientation: () -> Unit,
    onExitFullscreen: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val isDark = LocalIsDarkTheme.current
    val pillBg = cobaltBlurSurfaceColor(CobaltBlurSurfaceRole.FLOATING_PILL)
    val pillBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(
        alpha = if (isDark) 0.30f else 0.42f
    )
    val edgeGuardPx = with(density) { 28.dp.toPx() }
    var stageSize by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    var horizontalScrubStartMs by remember { mutableLongStateOf(0L) }
    var horizontalDragAccumPx by remember { mutableFloatStateOf(0f) }

    val latestController by rememberUpdatedState(controller)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { stageSize = it }
            .pointerInput(controller, isFullscreen) {
                detectTapGestures(
                    onTap = { onToggleControls() },
                    onDoubleTap = { offset ->
                        val width = stageSize.width.toFloat().coerceAtLeast(1f)
                        when {
                            offset.x < width * 0.40f -> {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                controller.stepSeek(-STEP_SEEK_MS)
                                onInteraction()
                            }
                            offset.x > width * 0.60f -> {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                controller.stepSeek(STEP_SEEK_MS)
                                onInteraction()
                            }
                            else -> {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                controller.togglePlayPause()
                                onInteraction()
                            }
                        }
                    }
                )
            }
            .then(
                if (isFullscreen) {
                    Modifier.pointerInput(controller) {
                        var activeScrub = false
                        detectHorizontalDragGestures(
                            onDragStart = { startOffset ->
                                val w = stageSize.width.toFloat()
                                if (startOffset.x > edgeGuardPx && startOffset.x < w - edgeGuardPx && latestController.durationMs > 0L) {
                                    activeScrub = true
                                    horizontalDragAccumPx = 0f
                                    horizontalScrubStartMs = latestController.displayPositionMs
                                    latestController.beginScrub(horizontalScrubStartMs)
                                    onInteraction()
                                }
                            },
                            onDragEnd = {
                                if (activeScrub) {
                                    activeScrub = false
                                    latestController.endScrub()
                                    onInteraction()
                                }
                            },
                            onDragCancel = {
                                if (activeScrub) {
                                    activeScrub = false
                                    latestController.endScrub()
                                }
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                if (activeScrub) {
                                    change.consume()
                                    horizontalDragAccumPx += dragAmount
                                    val w = stageSize.width.toFloat().coerceAtLeast(1f)
                                    val totalDur = latestController.durationMs.coerceAtLeast(1L)
                                    val fullWidthSpanMs = totalDur.coerceAtMost(90_000L).coerceAtLeast(12_000L)
                                    val deltaMs = ((horizontalDragAccumPx / w) * fullWidthSpanMs).toLong()
                                    latestController.updateScrub(horizontalScrubStartMs + deltaMs)
                                    onInteraction()
                                }
                            }
                        )
                    }
                } else {
                    Modifier
                }
            )
    ) {
        // Seek burst HUD (-10s / +10s) styled as frosted Haze capsule
        val burstSec = controller.seekBurstDeltaSec
        if (burstSec != 0 && !controller.isScrubbing) {
            val isBack = burstSec < 0
            Box(
                modifier = Modifier
                    .align(if (isBack) Alignment.CenterStart else Alignment.CenterEnd)
                    .padding(horizontal = if (isFullscreen) 42.dp else 18.dp)
                    .playerHazeSurface(hazeState, CircleShape, pillBg, pillBorderColor, blurSettings, useBlur)
                    .padding(horizontal = 16.dp, vertical = 9.dp)
            ) {
                Text(
                    text = if (isBack) "${burstSec}s" else "+${burstSec}s",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        // Fullscreen active scrubbing time preview pill
        if (controller.isScrubbing && isFullscreen) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .playerHazeSurface(hazeState, CircleShape, pillBg, pillBorderColor, blurSettings, useBlur)
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${formatTimeMs(controller.scrubPositionMs)} / ${formatTimeMs(controller.durationMs)}",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = LocalCobaltTypography.current.codeFontFamily,
                        fontFeatureSettings = "tnum"
                    ),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        // Buffering spinner inside Haze pill (hidden during rapid scrub/step so preview frame stays clear)
        if (controller.isBuffering && !controller.isScrubbing && controller.pendingStepSeekMs == null) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .align(Alignment.Center)
                    .playerHazeSurface(hazeState, CircleShape, pillBg, pillBorderColor, blurSettings, useBlur),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(28.dp),
                    color = MaterialTheme.colorScheme.primary,
                    strokeWidth = 2.8.dp
                )
            }
        }

        // Frosted Glass Chrome Overlay
        AnimatedVisibility(
            visible = areControlsVisible || controller.isScrubbing,
            enter = fadeIn(tween(160)),
            exit = fadeOut(tween(160)),
            modifier = Modifier.fillMaxSize()
        ) {
            val chromeMod = if (isFullscreen) {
                Modifier
                    .fillMaxSize()
                    .padding(contentSafePadding)
            } else {
                Modifier.fillMaxSize()
            }

            Box(modifier = chromeMod) {
                // Top Floating Pills (Back + Unified Control Capsule) — hidden while dragging scrub bar
                AnimatedVisibility(
                    visible = !controller.isScrubbing,
                    enter = fadeIn(tween(120)),
                    exit = fadeOut(tween(120)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = if (isFullscreen) 18.dp else 10.dp,
                                vertical = if (isFullscreen) 12.dp else 8.dp
                            ),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isFullscreen) {
                            CobaltFloatingIconPill(
                                iconRes = R.drawable.ic_custom_back,
                                contentDescription = stringResource(R.string.video_player_fullscreen_exit),
                                hazeState = hazeState,
                                surfaceColor = pillBg,
                                borderColor = pillBorderColor,
                                useBlur = useBlur,
                                onClick = onExitFullscreen
                            )
                        } else {
                            Spacer(modifier = Modifier.width(1.dp))
                        }

                        PlayerTopUtilityPill(
                            isFullscreen = isFullscreen,
                            fillViewport = fillViewport,
                            isPortraitFullscreen = isPortraitFullscreen,
                            playbackSpeed = controller.playbackSpeed,
                            isMuted = controller.isMuted,
                            hazeState = hazeState,
                            blurSettings = blurSettings,
                            surfaceColor = pillBg,
                            borderColor = pillBorderColor,
                            useBlur = useBlur,
                            onToggleFitFill = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleFitFill()
                            },
                            onToggleOrientation = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleOrientation()
                            },
                            onCycleSpeed = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                controller.cycleSpeed()
                                onInteraction()
                            },
                            onToggleMute = {
                                controller.toggleMute()
                                onInteraction()
                            }
                        )
                    }
                }

                // Center Transport Controls (-10s | Play/Pause | +10s)
                if (!controller.isScrubbing && !controller.isBuffering) {
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalArrangement = Arrangement.spacedBy(if (isFullscreen) 28.dp else 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SkipTenSecondsButton(
                            isForward = false,
                            size = if (isFullscreen) 50.dp else 40.dp,
                            hazeState = hazeState,
                            blurSettings = blurSettings,
                            surfaceColor = pillBg,
                            borderColor = pillBorderColor,
                            useBlur = useBlur,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                controller.stepSeek(-STEP_SEEK_MS)
                                onInteraction()
                            }
                        )

                        Box(
                            modifier = Modifier
                                .size(if (isFullscreen) 64.dp else 50.dp)
                                .playerHazeSurface(hazeState, CircleShape, pillBg, pillBorderColor, blurSettings, useBlur)
                                .bounceClick()
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    controller.togglePlayPause()
                                    onInteraction()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            val iconRes = when {
                                controller.isEnded -> R.drawable.ic_custom_sync
                                controller.isPlaying -> R.drawable.ic_custom_pause
                                else -> R.drawable.ic_custom_play
                            }
                            Icon(
                                painter = painterResource(id = iconRes),
                                contentDescription = stringResource(
                                    if (controller.isPlaying) R.string.playback_pause else R.string.playback_play
                                ),
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(if (isFullscreen) 28.dp else 22.dp)
                            )
                        }

                        SkipTenSecondsButton(
                            isForward = true,
                            size = if (isFullscreen) 50.dp else 40.dp,
                            hazeState = hazeState,
                            blurSettings = blurSettings,
                            surfaceColor = pillBg,
                            borderColor = pillBorderColor,
                            useBlur = useBlur,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                controller.stepSeek(STEP_SEEK_MS)
                                onInteraction()
                            }
                        )
                    }
                }

                // Bottom Frosted Control Capsule (isolated leaf scope so 100ms progress ticks don't recompose HUD chrome)
                VideoBottomControlDock(
                    controller = controller,
                    hazeState = hazeState,
                    blurSettings = blurSettings,
                    useBlur = useBlur,
                    isFullscreen = isFullscreen,
                    pillBg = pillBg,
                    pillBorderColor = pillBorderColor,
                    onInteraction = onInteraction,
                    onToggleFullscreen = onToggleFullscreen,
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }
    }
}

@Composable
private fun VideoBottomControlDock(
    controller: CobaltVideoController,
    hazeState: HazeState,
    blurSettings: CobaltBlurSettings,
    useBlur: Boolean,
    isFullscreen: Boolean,
    pillBg: Color,
    pillBorderColor: Color,
    onInteraction: () -> Unit,
    onToggleFullscreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dockShape = RoundedCornerShape(if (isFullscreen) 24.dp else 20.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                horizontal = if (isFullscreen) 18.dp else 10.dp,
                vertical = if (isFullscreen) 14.dp else 8.dp
            )
            .playerHazeSurface(hazeState, dockShape, pillBg, pillBorderColor, blurSettings, useBlur)
            .padding(
                horizontal = if (isFullscreen) 16.dp else 12.dp,
                vertical = if (isFullscreen) 10.dp else 5.dp
            )
    ) {
        val totalDuration = controller.durationMs.coerceAtLeast(1L)
        val activePos = controller.displayPositionMs.coerceIn(0L, totalDuration)
        val bufferedFraction = (controller.bufferedPositionMs.toFloat() / totalDuration.toFloat()).coerceIn(0f, 1f)
        val progressFraction = (activePos.toFloat() / totalDuration.toFloat()).coerceIn(0f, 1f)

        VideoScrubBar(
            progress = progressFraction,
            bufferedProgress = bufferedFraction,
            isScrubbing = controller.isScrubbing,
            accentColor = MaterialTheme.colorScheme.primary,
            trackBaseColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f),
            bufferedColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.30f),
            thumbColor = MaterialTheme.colorScheme.primary,
            tooltipBg = pillBg,
            tooltipBorder = pillBorderColor,
            tooltipTextColor = MaterialTheme.colorScheme.onSurface,
            activeTimeText = formatTimeMs(activePos),
            showTooltip = !isFullscreen,
            barHeight = if (isFullscreen) 32.dp else 26.dp,
            onScrubStart = { frac ->
                controller.beginScrub((frac * totalDuration).toLong())
                onInteraction()
            },
            onScrubMove = { frac ->
                controller.updateScrub((frac * totalDuration).toLong())
                onInteraction()
            },
            onScrubEnd = {
                controller.endScrub()
                onInteraction()
            },
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = formatTimeMs(activePos),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = LocalCobaltTypography.current.codeFontFamily,
                        fontFeatureSettings = "tnum"
                    ),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "/",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                )
                Text(
                    text = formatTimeMs(controller.durationMs),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = LocalCobaltTypography.current.codeFontFamily,
                        fontFeatureSettings = "tnum"
                    ),
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(
                onClick = onToggleFullscreen,
                modifier = Modifier.size(if (isFullscreen) 32.dp else 28.dp)
            ) {
                Icon(
                    painter = painterResource(
                        id = if (isFullscreen) R.drawable.ic_custom_fullscreen_exit else R.drawable.ic_custom_fullscreen
                    ),
                    contentDescription = stringResource(
                        if (isFullscreen) R.string.video_player_fullscreen_exit else R.string.video_player_fullscreen_enter
                    ),
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(if (isFullscreen) 19.dp else 17.dp)
                )
            }
        }
    }
}

@Composable
private fun VideoScrubBar(
    progress: Float,
    bufferedProgress: Float,
    isScrubbing: Boolean,
    accentColor: Color,
    trackBaseColor: Color,
    bufferedColor: Color,
    thumbColor: Color,
    tooltipBg: Color,
    tooltipBorder: Color,
    tooltipTextColor: Color,
    activeTimeText: String,
    showTooltip: Boolean,
    barHeight: Dp,
    onScrubStart: (Float) -> Unit,
    onScrubMove: (Float) -> Unit,
    onScrubEnd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val thumbRadiusDp by animateDpAsState(
        targetValue = if (isScrubbing) 8.dp else 5.5.dp,
        animationSpec = tween(110),
        label = "scrub_thumb_radius"
    )
    val trackHeightDp by animateDpAsState(
        targetValue = if (isScrubbing) 5.dp else 3.4.dp,
        animationSpec = tween(110),
        label = "scrub_track_height"
    )
    val tooltipAlpha by animateFloatAsState(
        targetValue = if (showTooltip && isScrubbing) 1f else 0f,
        animationSpec = tween(110),
        label = "scrub_tooltip_alpha"
    )

    val latestStart by rememberUpdatedState(onScrubStart)
    val latestMove by rememberUpdatedState(onScrubMove)
    val latestEnd by rememberUpdatedState(onScrubEnd)

    var barWidthPx by remember { mutableIntStateOf(1) }

    Box(
        modifier = modifier
            .height(barHeight)
            .onSizeChanged { barWidthPx = it.width.coerceAtLeast(1) }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    val startFrac = (down.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    latestStart(startFrac)

                    while (true) {
                        val event = awaitPointerEvent()
                        val pointer = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                        if (pointer == null || !pointer.pressed) {
                            latestEnd()
                            break
                        }
                        pointer.consume()
                        val nextFrac = (pointer.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        latestMove(nextFrac)
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        if (tooltipAlpha > 0.02f) {
            val xPx = (progress * barWidthPx).roundToInt()
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset {
                        IntOffset(
                            x = (xPx - 28.dp.roundToPx()).coerceIn(0, (barWidthPx - 56.dp.roundToPx()).coerceAtLeast(0)),
                            y = (-30).dp.roundToPx()
                        )
                    }
                    .clip(CircleShape)
                    .background(tooltipBg.copy(alpha = tooltipBg.alpha * tooltipAlpha))
                    .border(0.5.dp, tooltipBorder.copy(alpha = tooltipBorder.alpha * tooltipAlpha), CircleShape)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = activeTimeText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = LocalCobaltTypography.current.codeFontFamily,
                        fontFeatureSettings = "tnum"
                    ),
                    fontWeight = FontWeight.Bold,
                    color = tooltipTextColor.copy(alpha = tooltipAlpha)
                )
            }
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            val trackH = trackHeightDp.toPx()
            val cy = size.height / 2f
            val corner = CornerRadius(trackH / 2f, trackH / 2f)

            drawRoundRect(
                color = trackBaseColor,
                topLeft = Offset(0f, cy - trackH / 2f),
                size = Size(size.width, trackH),
                cornerRadius = corner
            )

            if (bufferedProgress > 0f) {
                drawRoundRect(
                    color = bufferedColor,
                    topLeft = Offset(0f, cy - trackH / 2f),
                    size = Size((size.width * bufferedProgress).coerceIn(0f, size.width), trackH),
                    cornerRadius = corner
                )
            }

            val activeW = (size.width * progress).coerceIn(0f, size.width)
            if (activeW > 0f) {
                drawRoundRect(
                    color = accentColor,
                    topLeft = Offset(0f, cy - trackH / 2f),
                    size = Size(activeW, trackH),
                    cornerRadius = corner
                )
            }

            val radiusPx = thumbRadiusDp.toPx()
            drawCircle(
                color = thumbColor,
                radius = radiusPx,
                center = Offset(activeW.coerceIn(radiusPx, (size.width - radiusPx).coerceAtLeast(0f)), cy)
            )
        }
    }
}

/**
 * Circular frosted skip button with optical alignment so "10" sits dead-center inside the arrow ring.
 */
@Composable
private fun SkipTenSecondsButton(
    isForward: Boolean,
    size: Dp,
    hazeState: HazeState,
    blurSettings: CobaltBlurSettings,
    surfaceColor: Color,
    borderColor: Color,
    useBlur: Boolean,
    onClick: () -> Unit
) {
    val labelSize = if (size >= 48.dp) 9.sp else 7.5.sp
    // The circular arrow in ic_custom_rotate_left/right is centered at y = 13.32/24 (+5.5% of icon size);
    // shifting the icon up by 3.1% of button size (5.5% * 0.56) puts the ring center at 0.dp.
    val iconOpticalOffsetY = -(size * 0.031f)

    Box(
        modifier = Modifier
            .size(size)
            .playerHazeSurface(hazeState, CircleShape, surfaceColor, borderColor, blurSettings, useBlur)
            .bounceClick()
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(
                id = if (isForward) R.drawable.ic_custom_rotate_right else R.drawable.ic_custom_rotate_left
            ),
            contentDescription = stringResource(
                if (isForward) R.string.video_player_seek_forward else R.string.video_player_seek_back
            ),
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .size(size * 0.56f)
                .offset(y = iconOpticalOffsetY)
        )
        @Suppress("DEPRECATION")
        Text(
            text = "10",
            style = TextStyle(
                fontSize = labelSize,
                fontWeight = FontWeight.ExtraBold,
                lineHeight = labelSize,
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun PlayerPillDivider(
    isFullscreen: Boolean,
    color: Color
) {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(if (isFullscreen) 18.dp else 14.dp)
            .background(color)
    )
}

/**
 * Unified top-right frosted utility pill containing all quick playback actions in a single capsule.
 */
@Composable
private fun PlayerTopUtilityPill(
    isFullscreen: Boolean,
    fillViewport: Boolean,
    isPortraitFullscreen: Boolean,
    playbackSpeed: Float,
    isMuted: Boolean,
    hazeState: HazeState,
    blurSettings: CobaltBlurSettings,
    surfaceColor: Color,
    borderColor: Color,
    useBlur: Boolean,
    onToggleFitFill: () -> Unit,
    onToggleOrientation: () -> Unit,
    onCycleSpeed: () -> Unit,
    onToggleMute: () -> Unit
) {
    val pillHeight = if (isFullscreen) 44.dp else 36.dp
    val dividerColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
    val onSurface = MaterialTheme.colorScheme.onSurface
    val primary = MaterialTheme.colorScheme.primary

    Row(
        modifier = Modifier
            .height(pillHeight)
            .playerHazeSurface(hazeState, CircleShape, surfaceColor, borderColor, blurSettings, useBlur)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isFullscreen) {
            Box(
                modifier = Modifier
                    .height(pillHeight - 8.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onToggleFitFill)
                    .padding(horizontal = 11.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(if (fillViewport) R.string.video_player_fill else R.string.video_player_fit),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = if (fillViewport) primary else onSurface
                )
            }
            PlayerPillDivider(isFullscreen = true, color = dividerColor)
            IconButton(
                onClick = onToggleOrientation,
                modifier = Modifier.size(pillHeight - 6.dp)
            ) {
                Icon(
                    painter = painterResource(
                        id = if (isPortraitFullscreen) R.drawable.ic_custom_rotate_right else R.drawable.ic_custom_rotate_left
                    ),
                    contentDescription = stringResource(R.string.video_player_rotate),
                    tint = onSurface,
                    modifier = Modifier.size(18.dp)
                )
            }
            PlayerPillDivider(isFullscreen = true, color = dividerColor)
        }

        val speedChanged = abs(playbackSpeed - 1.0f) >= 0.05f
        val formattedSpeed = if (playbackSpeed % 1.0f == 0f) {
            "${playbackSpeed.toInt()}x"
        } else {
            "${playbackSpeed}x"
        }
        Box(
            modifier = Modifier
                .height(pillHeight - 8.dp)
                .clip(CircleShape)
                .clickable(onClick = onCycleSpeed)
                .padding(horizontal = if (isFullscreen) 11.dp else 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = formattedSpeed,
                style = if (isFullscreen) MaterialTheme.typography.labelLarge else MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (speedChanged) primary else onSurface
            )
        }
        PlayerPillDivider(isFullscreen = isFullscreen, color = dividerColor)
        IconButton(
            onClick = onToggleMute,
            modifier = Modifier.size(pillHeight - 6.dp)
        ) {
            Icon(
                painter = painterResource(
                    id = if (isMuted) R.drawable.ic_custom_volume_muted else R.drawable.ic_custom_volume_on
                ),
                contentDescription = stringResource(
                    if (isMuted) R.string.playback_unmute else R.string.playback_mute
                ),
                tint = if (isMuted) primary else onSurface,
                modifier = Modifier.size(if (isFullscreen) 19.dp else 17.dp)
            )
        }
    }
}

@Composable
private fun VideoErrorOverlay(
    error: PlaybackException,
    onRetry: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.85f))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_custom_media_unavailable),
                contentDescription = stringResource(R.string.video_player_a11y_playback_error),
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(44.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.video_player_unable_to_play_video),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(4.dp))
            val errorMessage = when (error.errorCode) {
                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
                    stringResource(R.string.video_network_failed)
                PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ->
                    stringResource(R.string.video_link_expired)
                PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND ->
                    stringResource(R.string.video_file_missing)
                else ->
                    stringResource(
                        R.string.video_playback_retry_detail,
                        error.errorCodeName
                    )
            }
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.7f),
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onRetry,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                shape = RoundedCornerShape(20.dp),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_custom_sync),
                    contentDescription = stringResource(R.string.video_player_a11y_retry),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.video_player_retry), fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Resolves local file cache or persistent media directories before falling back to remote streaming.
 */
private fun resolveLocalOrRemotePath(context: Context, videoUri: String, itemId: String?): String {
    if (!itemId.isNullOrBlank()) {
        val persistentFile = File(context.filesDir, "media/videos/$itemId.mp4")
        if (persistentFile.exists() && persistentFile.length() > 0) {
            return persistentFile.absolutePath
        }
    }

    val filePath = if (videoUri.startsWith("file://")) videoUri.removePrefix("file://") else videoUri
    if (filePath.startsWith("/")) {
        val file = File(filePath)
        if (file.exists() && file.length() > 0) {
            return file.absolutePath
        }
    }

    if (!itemId.isNullOrBlank()) {
        val cacheFiles = context.cacheDir.listFiles { _, name ->
            name.contains(itemId) && name.endsWith(".mp4")
        }
        if (!cacheFiles.isNullOrEmpty() && cacheFiles[0].length() > 0) {
            return cacheFiles[0].absolutePath
        }
    }

    return videoUri
}

/**
 * Extracts exact video aspect ratio via MediaMetadataRetriever before video playback starts.
 */
private fun extractExactAspectRatio(context: Context, uriString: String): Float? {
    val isLocal = uriString.startsWith("/") ||
        uriString.startsWith("file://") ||
        uriString.startsWith("content://")
    if (!isLocal) return null

    val retriever = MediaMetadataRetriever()
    return try {
        if (uriString.startsWith("/")) {
            retriever.setDataSource(uriString)
        } else {
            retriever.setDataSource(context, Uri.parse(uriString))
        }
        val widthStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
        val heightStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
        val rotationStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)

        val w = widthStr?.toFloatOrNull() ?: return null
        val h = heightStr?.toFloatOrNull() ?: return null
        val rot = rotationStr?.toIntOrNull() ?: 0

        if (w <= 0f || h <= 0f) return null

        if (rot == 90 || rot == 270) h / w else w / h
    } catch (_: Exception) {
        null
    } finally {
        try {
            retriever.release()
        } catch (_: Exception) {}
    }
}

/**
 * Formats milliseconds into standard mm:ss or hh:mm:ss.
 */
private fun formatTimeMs(totalMs: Long): String {
    if (totalMs <= 0L) return "00:00"
    val totalSeconds = totalMs / 1000
    val seconds = totalSeconds % 60
    val minutes = (totalSeconds / 60) % 60
    val hours = totalSeconds / 3600

    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}
