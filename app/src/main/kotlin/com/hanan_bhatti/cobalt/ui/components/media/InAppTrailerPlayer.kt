package com.hanan_bhatti.cobalt.ui.components.media

import androidx.compose.ui.res.stringResource
import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.webkit.*
import androidx.annotation.Keep
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil3.compose.AsyncImage
import com.hanan_bhatti.cobalt.BuildConfig
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.media.YouTubeEmbed
import com.hanan_bhatti.cobalt.media.extractYouTubeVideoId
import kotlinx.coroutines.delay

/** Narrow, event-only bridge. It has no file, account, navigation or credential access. */
@Keep
internal class TrailerEvents(private val onReady: () -> Unit, private val onState: (Int) -> Unit, private val onError: (Int) -> Unit) {
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var active = true
    @JavascriptInterface fun ready() { main.post { if (active) onReady() } }
    @JavascriptInterface fun state(value: Int) { main.post { if (active) onState(value) } }
    @JavascriptInterface fun error(value: Int) { main.post { if (active) onError(value) } }
    fun release() { active = false; main.removeCallbacksAndMessages(null) }
}

private fun WebView.registerTrailerEvents(events: TrailerEvents) {
    addJavascriptInterface(events, "CobaltTrailer")
}

@Composable
fun InAppTrailerPlayer(trailerUrl: String, modifier: Modifier = Modifier) {
    val video = remember(trailerUrl) { extractYouTubeVideoId(trailerUrl) }
    val uri = remember(trailerUrl) { Uri.parse(trailerUrl) }
    if (video == null) {
        if (uri.scheme == "https" && uri.path.orEmpty().substringAfterLast('.').lowercase() in listOf("mp4", "webm", "m4v", "mov")) {
            VideoPlayer(videoUri = trailerUrl, modifier = modifier)
        } else {
            Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.in_app_trailer_player_this_provider_doesn_t_offer_an_in_app_trailer), style = MaterialTheme.typography.bodySmall)
                if (uri.scheme == "https" && !uri.host.isNullOrBlank()) TrailerProviderButton(trailerUrl)
            }
        }
        return
    }
    var started by remember(video) { mutableStateOf(false) }
    var attempt by remember(video) { mutableIntStateOf(0) }
    var showFullscreen by remember(video) { mutableStateOf(false) }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!started) {
            Surface(onClick = { started = true }, shape = RoundedCornerShape(16.dp)) {
                Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
                    AsyncImage("https://img.youtube.com/vi/$video/hqdefault.jpg", null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary) {
                        Icon(painterResource(R.drawable.ic_custom_play), stringResource(R.string.trailer_play), Modifier.padding(16.dp).size(28.dp), tint = MaterialTheme.colorScheme.onPrimary)
                    }
                    Surface(
                        onClick = { showFullscreen = true },
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.55f),
                        contentColor = Color.White,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(12.dp)
                            .size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(R.drawable.ic_custom_fullscreen),
                                contentDescription = "Fullscreen trailer",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        } else key(video, attempt) {
            EmbeddedYouTubePlayer(
                videoId = video,
                onRetry = { attempt++ },
                onFullscreen = { showFullscreen = true }
            )
        }
    }

    if (showFullscreen) {
        FullscreenTrailerDialog(
            trailerUrl = trailerUrl,
            onDismiss = { showFullscreen = false }
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun EmbeddedYouTubePlayer(
    videoId: String,
    onRetry: () -> Unit,
    onFullscreen: (() -> Unit)? = null,
    isFullscreen: Boolean = false
) {
    val context = LocalContext.current
    val hostView = LocalView.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var ready by remember { mutableStateOf(false) }
    var playing by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<String?>(null) }
    var visible by remember { mutableStateOf(false) }
    var initialPlayStarted by remember { mutableStateOf(false) }
    var rendererGone by remember { mutableStateOf(false) }
    val events: TrailerEvents = remember {
        TrailerEvents(onReady = { ready = true }, onState = { playing = it == 1 }, onError = { code ->
            playing = false
            failure = when (code) {
                100 -> context.getString(R.string.trailer_removed)
                101, 150 -> context.getString(R.string.trailer_restricted)
                153 -> context.getString(R.string.trailer_verification)
                else -> context.getString(R.string.trailer_failed)
            }
        })
    }
    val web = remember {
        runCatching { WebView(context).apply {
            setBackgroundColor(android.graphics.Color.BLACK)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, false)
            registerTrailerEvents(events)
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean = !YouTubeEmbed.allowNavigation(request.url, request.isForMainFrame)
                override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                    if (request.isForMainFrame) failure = context.getString(com.hanan_bhatti.cobalt.R.string.trailer_connection_failed)
                }
                override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                    rendererGone = true
                    events.release()
                    view.destroy()
                    failure = context.getString(R.string.trailer_stopped)
                    return true
                }
            }
            webChromeClient = WebChromeClient()
            loadDataWithBaseURL(YouTubeEmbed.origin(BuildConfig.APPLICATION_ID) + "/", YouTubeEmbed.html(videoId, BuildConfig.APPLICATION_ID), "text/html", "UTF-8", null)
        } }.getOrNull()
    }
    if (web == null) {
        Text(stringResource(R.string.in_app_trailer_player_the_android_video_player_is_unavailable), style = MaterialTheme.typography.bodySmall)
        TrailerProviderButton("https://www.youtube.com/watch?v=$videoId")
        DisposableEffect(events) { onDispose { events.release() } }
        return
    }
    LaunchedEffect(ready, failure, visible) {
        if (rendererGone) return@LaunchedEffect
        if (failure != null || !visible) {
            web.evaluateJavascript("if(cobaltPlayer&&cobaltPlayer.pauseVideo)cobaltPlayer.pauseVideo();", null)
            if (failure != null) web.stopLoading()
        } else if (ready && !initialPlayStarted && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            web.evaluateJavascript("cobaltPlayer.playVideo();", null)
            initialPlayStarted = true
        }
    }
    DisposableEffect(web, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (rendererGone) return@LifecycleEventObserver
            if (event == Lifecycle.Event.ON_PAUSE) {
                web.evaluateJavascript("if(cobaltPlayer&&cobaltPlayer.pauseVideo)cobaltPlayer.pauseVideo();", null)
                web.onPause()
                playing = false
            } else if (event == Lifecycle.Event.ON_RESUME) web.onResume()
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            events.release()
            if (!rendererGone) {
                web.stopLoading()
                web.removeJavascriptInterface("CobaltTrailer")
                web.destroy()
            }
        }
    }
    LaunchedEffect(web) {
        delay(20_000)
        if (!ready && failure == null) failure = context.getString(R.string.trailer_timeout)
    }
    if (failure == null) {
        val videoModifier = if (isFullscreen) {
            Modifier.fillMaxSize()
        } else {
            Modifier.fillMaxWidth().aspectRatio(16f / 9f).heightIn(min = 200.dp).clip(RoundedCornerShape(16.dp))
        }
        AndroidView(factory = { web }, modifier = videoModifier
            .onGloballyPositioned { coordinates ->
                val bounds = coordinates.boundsInWindow(clipBounds = false)
                val viewport = androidx.compose.ui.geometry.Rect(0f, 0f, hostView.rootView.width.toFloat(), hostView.rootView.height.toFloat())
                val shown = bounds.intersect(viewport)
                visible = bounds.width > 0 && bounds.height > 0 && shown.width.coerceAtLeast(0f) * shown.height.coerceAtLeast(0f) >= bounds.width * bounds.height / 2f
            })
        if (!isFullscreen) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(onClick = {
                    web.evaluateJavascript(if (playing) "cobaltPlayer.pauseVideo();" else "cobaltPlayer.playVideo();", null)
                }, enabled = ready) {
                    Icon(painterResource(if (playing) R.drawable.ic_custom_pause else R.drawable.ic_custom_play), if (playing) stringResource(R.string.trailer_pause) else stringResource(R.string.trailer_play), Modifier.size(24.dp))
                }
                if (!ready) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Text(stringResource(R.string.in_app_trailer_player_loading_trailer), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                } else {
                    Text(
                        if (playing) stringResource(R.string.trailer_playing) else stringResource(R.string.trailer_paused),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (onFullscreen != null) {
                    IconButton(onClick = onFullscreen) {
                        Icon(
                            painter = painterResource(R.drawable.ic_custom_fullscreen),
                            contentDescription = "Fullscreen trailer",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    } else {
        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(failure!!, style = MaterialTheme.typography.bodyMedium)
                Button(onClick = onRetry) { Text(stringResource(R.string.in_app_trailer_player_retry_trailer)) }
                TrailerProviderButton("https://www.youtube.com/watch?v=$videoId")
            }
        }
    }
}

@Composable
private fun TrailerProviderButton(url: String) {
    val context = LocalContext.current
    TextButton(onClick = {
        try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        catch (_: android.content.ActivityNotFoundException) { android.widget.Toast.makeText(context, com.hanan_bhatti.cobalt.R.string.toast_in_app_trailer_player_no_app_can_open_this_trailer, android.widget.Toast.LENGTH_SHORT).show() }
    }) { Text(stringResource(R.string.in_app_trailer_player_open_on_provider)) }
}

/**
 * Non-interactive ambient trailer background for edge-to-edge hero headers.
 * Starts muted and reports playback/availability so the caller can crossfade over a backdrop image.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun HeroTrailerBackground(
    trailerUrl: String,
    isMuted: Boolean,
    onPlayingChanged: (Boolean) -> Unit,
    onAvailableChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val video = remember(trailerUrl) { extractYouTubeVideoId(trailerUrl) }
    val uri = remember(trailerUrl) { Uri.parse(trailerUrl) }
    val isDirectVideo = remember(video, uri) {
        video == null && uri.scheme == "https" &&
            uri.path.orEmpty().substringAfterLast('.').lowercase() in listOf("mp4", "webm", "m4v", "mov")
    }

    if (video == null && !isDirectVideo) {
        LaunchedEffect(trailerUrl) {
            onAvailableChanged(false)
            onPlayingChanged(false)
        }
        return
    }

    if (isDirectVideo) {
        HeroDirectVideoBackground(
            videoUri = trailerUrl,
            isMuted = isMuted,
            onPlayingChanged = onPlayingChanged,
            onAvailableChanged = onAvailableChanged,
            modifier = modifier
        )
        return
    }

    val videoId = video!!
    val context = LocalContext.current
    val hostView = LocalView.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var ready by remember(videoId) { mutableStateOf(false) }
    var playing by remember(videoId) { mutableStateOf(false) }
    var failed by remember(videoId) { mutableStateOf(false) }
    var visible by remember(videoId) { mutableStateOf(true) }
    var rendererGone by remember(videoId) { mutableStateOf(false) }
    var wasPausedByVisibility by remember(videoId) { mutableStateOf(false) }

    LaunchedEffect(playing, failed, rendererGone) {
        onPlayingChanged(playing && !failed && !rendererGone)
        onAvailableChanged(!failed && !rendererGone)
    }

    val events = remember(videoId) {
        TrailerEvents(
            onReady = { ready = true },
            onState = { state -> playing = state == 1 },
            onError = {
                playing = false
                failed = true
            }
        )
    }

    val web = remember(videoId) {
        runCatching {
            object : WebView(context) {
                override fun onTouchEvent(event: android.view.MotionEvent?) = false
                override fun onInterceptTouchEvent(ev: android.view.MotionEvent?) = false
            }.apply {
                setBackgroundColor(android.graphics.Color.TRANSPARENT)
                setLayerType(android.view.View.LAYER_TYPE_HARDWARE, null)
                isClickable = false
                isFocusable = false
                isFocusableInTouchMode = false
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                CookieManager.getInstance().setAcceptThirdPartyCookies(this, false)
                registerTrailerEvents(events)
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                        !YouTubeEmbed.allowNavigation(request.url, request.isForMainFrame)

                    override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                        if (request.isForMainFrame) failed = true
                    }

                    override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                        rendererGone = true
                        events.release()
                        view.destroy()
                        failed = true
                        return true
                    }
                }
                webChromeClient = WebChromeClient()
                loadDataWithBaseURL(
                    YouTubeEmbed.origin(BuildConfig.APPLICATION_ID) + "/",
                    YouTubeEmbed.html(videoId, BuildConfig.APPLICATION_ID, ambientHero = true),
                    "text/html",
                    "UTF-8",
                    null
                )
            }
        }.getOrNull()
    }

    if (web == null) {
        LaunchedEffect(videoId) {
            failed = true
            onAvailableChanged(false)
            onPlayingChanged(false)
        }
        DisposableEffect(events) { onDispose { events.release() } }
        return
    }

    LaunchedEffect(ready, failed, visible, rendererGone) {
        if (rendererGone) return@LaunchedEffect
        if (failed || !visible) {
            if (ready && !failed) wasPausedByVisibility = true
            web.evaluateJavascript("if(cobaltPlayer&&cobaltPlayer.pauseVideo)cobaltPlayer.pauseVideo();", null)
            if (failed) web.stopLoading()
        } else if (ready && wasPausedByVisibility && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            wasPausedByVisibility = false
            web.evaluateJavascript("if(cobaltPlayer&&cobaltPlayer.playVideo)cobaltPlayer.playVideo();", null)
        }
    }

    LaunchedEffect(ready, isMuted, rendererGone) {
        if (!ready || rendererGone) return@LaunchedEffect
        val cmd = if (isMuted) "cobaltPlayer.mute()" else "cobaltPlayer.unMute()"
        web.evaluateJavascript("if(cobaltPlayer&&cobaltPlayer.mute){$cmd;}", null)
    }

    DisposableEffect(web, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (rendererGone) return@LifecycleEventObserver
            if (event == Lifecycle.Event.ON_PAUSE) {
                web.evaluateJavascript("if(cobaltPlayer&&cobaltPlayer.pauseVideo)cobaltPlayer.pauseVideo();", null)
                web.onPause()
                playing = false
            } else if (event == Lifecycle.Event.ON_RESUME) {
                web.onResume()
                if (ready && visible && !failed) {
                    web.evaluateJavascript("if(cobaltPlayer&&cobaltPlayer.playVideo)cobaltPlayer.playVideo();", null)
                }
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            events.release()
            if (!rendererGone) {
                web.stopLoading()
                web.removeJavascriptInterface("CobaltTrailer")
                web.destroy()
            }
        }
    }

    LaunchedEffect(web) {
        delay(20_000)
        if (!ready && !failed) failed = true
    }

    if (!failed && !rendererGone) {
        AndroidView(
            factory = { web },
            modifier = modifier.onGloballyPositioned { coordinates ->
                val bounds = coordinates.boundsInWindow(clipBounds = false)
                val viewport = androidx.compose.ui.geometry.Rect(
                    0f, 0f, hostView.rootView.width.toFloat(), hostView.rootView.height.toFloat()
                )
                val shown = bounds.intersect(viewport)
                visible = bounds.width > 0 && bounds.height > 0 &&
                    shown.width.coerceAtLeast(0f) * shown.height.coerceAtLeast(0f) >= bounds.width * bounds.height * 0.25f
            }
        )
    }
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
private fun HeroDirectVideoBackground(
    videoUri: String,
    isMuted: Boolean,
    onPlayingChanged: (Boolean) -> Unit,
    onAvailableChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val player = remember(videoUri) {
        androidx.media3.exoplayer.ExoPlayer.Builder(context).build().apply {
            setMediaItem(androidx.media3.common.MediaItem.fromUri(videoUri))
            repeatMode = androidx.media3.common.Player.REPEAT_MODE_ONE
            playWhenReady = true
            volume = if (isMuted) 0f else 1f
            prepare()
        }
    }

    LaunchedEffect(isMuted, player) {
        player.volume = if (isMuted) 0f else 1f
    }

    val textureViewRef = remember(videoUri) { arrayOfNulls<android.view.TextureView>(1) }
    var videoWidth by remember(videoUri) { mutableIntStateOf(0) }
    var videoHeight by remember(videoUri) { mutableIntStateOf(0) }

    fun updateCenterCropMatrix(tv: android.view.TextureView?, vw: Int, vh: Int) {
        if (tv == null || vw <= 0 || vh <= 0 || tv.width <= 0 || tv.height <= 0) return
        val viewW = tv.width.toFloat()
        val viewH = tv.height.toFloat()
        val videoAspect = vw.toFloat() / vh.toFloat()
        val viewAspect = viewW / viewH
        val scaleX = if (videoAspect > viewAspect) videoAspect / viewAspect else 1f
        val scaleY = if (videoAspect < viewAspect) viewAspect / videoAspect else 1f
        val matrix = android.graphics.Matrix().apply {
            setScale(scaleX, scaleY, viewW / 2f, viewH / 2f)
        }
        tv.setTransform(matrix)
    }

    DisposableEffect(player, lifecycle) {
        val listener = object : androidx.media3.common.Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                onPlayingChanged(isPlaying)
            }

            override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
                videoWidth = videoSize.width
                videoHeight = videoSize.height
                updateCenterCropMatrix(textureViewRef[0], videoWidth, videoHeight)
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                onPlayingChanged(false)
                onAvailableChanged(false)
            }
        }
        player.addListener(listener)
        onAvailableChanged(true)
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> player.pause()
                Lifecycle.Event.ON_RESUME -> player.play()
                else -> {}
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            player.removeListener(listener)
            player.clearVideoTextureView(textureViewRef[0])
            player.release()
        }
    }

    AndroidView(
        factory = { ctx ->
            android.view.TextureView(ctx).apply {
                isOpaque = false
                textureViewRef[0] = this
                player.setVideoTextureView(this)
                addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
                    updateCenterCropMatrix(this, videoWidth, videoHeight)
                }
            }
        },
        modifier = modifier
    )
}

/**
 * Fullscreen trailer modal that automatically switches to portrait or landscape
 * based on the trailer's dimensions (or YouTube Shorts URL).
 */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
fun FullscreenTrailerDialog(
    trailerUrl: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val videoId = remember(trailerUrl) { extractYouTubeVideoId(trailerUrl) }
    val uri = remember(trailerUrl) { Uri.parse(trailerUrl) }
    val isShorts = remember(trailerUrl) { trailerUrl.contains("/shorts/", ignoreCase = true) }
    var isPortrait by remember(trailerUrl) { mutableStateOf(isShorts) }
    var attempt by remember(trailerUrl) { mutableIntStateOf(0) }

    val activity = remember(context) {
        var ctx: android.content.Context? = context
        while (ctx is android.content.ContextWrapper) {
            if (ctx is android.app.Activity) break
            ctx = ctx.baseContext
        }
        ctx as? android.app.Activity
    }

    DisposableEffect(activity, isPortrait) {
        val prevOrientation = activity?.requestedOrientation ?: android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        activity?.requestedOrientation = if (isPortrait) {
            android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        } else {
            android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
        val window = activity?.window
        val controller = if (window != null) androidx.core.view.WindowCompat.getInsetsController(window, view) else null
        controller?.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())

        onDispose {
            controller?.show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            activity?.requestedOrientation = prevOrientation
        }
    }

    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            if (videoId != null) {
                key(videoId, attempt) {
                    EmbeddedYouTubePlayer(
                        videoId = videoId,
                        onRetry = { attempt++ },
                        isFullscreen = true
                    )
                }
            } else if (uri.scheme == "https" && uri.path.orEmpty().substringAfterLast('.').lowercase() in listOf("mp4", "webm", "m4v", "mov")) {
                val player = remember(trailerUrl) {
                    androidx.media3.exoplayer.ExoPlayer.Builder(context).build().apply {
                        setMediaItem(androidx.media3.common.MediaItem.fromUri(trailerUrl))
                        playWhenReady = true
                        prepare()
                    }
                }
                DisposableEffect(player) {
                    val listener = object : androidx.media3.common.Player.Listener {
                        override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
                            if (videoSize.width > 0 && videoSize.height > 0) {
                                isPortrait = videoSize.height > videoSize.width
                            }
                        }
                    }
                    player.addListener(listener)
                    onDispose {
                        player.removeListener(listener)
                        player.release()
                    }
                }
                AndroidView(
                    factory = { ctx ->
                        androidx.media3.ui.PlayerView(ctx).apply {
                            useController = true
                            resizeMode = androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT
                            this.player = player
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            Surface(
                onClick = onDismiss,
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.60f),
                contentColor = Color.White,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(16.dp)
                    .size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(R.drawable.ic_custom_close),
                        contentDescription = stringResource(R.string.common_close),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
