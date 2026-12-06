package com.hanan_bhatti.cobalt.ui.dock

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.OnBackPressedDispatcherOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.setViewTreeOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.hanan_bhatti.cobalt.CapturePermissionActivity
import com.hanan_bhatti.cobalt.MainActivity
import com.hanan_bhatti.cobalt.ScreenCaptureService
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.data.model.SavedItemType
import com.hanan_bhatti.cobalt.data.repository.CobaltRepository
import com.hanan_bhatti.cobalt.data.repository.SettingsRepository
import com.hanan_bhatti.cobalt.media.AudioCaptureManager
import com.hanan_bhatti.cobalt.ui.theme.CobaltTheme
import com.hanan_bhatti.cobalt.util.CaptureLiveNotificationHelper
import com.hanan_bhatti.cobalt.util.MediaProjectionCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class CaptureOverlayController(
    private val context: Context,
    private val windowManager: WindowManager,
    private val savedItemRepository: CobaltRepository,
    private val settingsRepo: SettingsRepository,
    private val prefs: SharedPreferences
) : LifecycleOwner, SavedStateRegistryOwner, OnBackPressedDispatcherOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    private val _onBackPressedDispatcher = OnBackPressedDispatcher()
    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateRegistryController.savedStateRegistry
    override val onBackPressedDispatcher: OnBackPressedDispatcher get() = _onBackPressedDispatcher

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val audioCaptureManager = AudioCaptureManager(context)
    private val overlayPrefs: SharedPreferences =
        context.getSharedPreferences("cobalt_capture_overlay", Context.MODE_PRIVATE)

    private var audioOverlayView: ComposeView? = null
    private var audioLayoutParams: WindowManager.LayoutParams? = null
    private var isWaveformExpanded by mutableStateOf(false)
    private var audioTickerJob: Job? = null

    private val screenshotBatch = mutableStateListOf<String>()
    private var screenshotOverlayView: ComposeView? = null
    private var screenshotLayoutParams: WindowManager.LayoutParams? = null

    private var recordOptionsOverlayView: ComposeView? = null
    private var countdownOverlayView: ComposeView? = null
    private var countdownJob: Job? = null
    private var recordMicEnabled by mutableStateOf(overlayPrefs.getBoolean(KEY_RECORD_MIC, true))
    private var recordSystemEnabled by mutableStateOf(overlayPrefs.getBoolean(KEY_RECORD_SYSTEM, false))
    private var countdownSeconds by mutableIntStateOf(3)

    private var isScreenRecording = false
    private var screenRecordTickerJob: Job? = null

    private val actionReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                CaptureLiveNotificationHelper.ACTION_TOGGLE_PAUSE -> toggleAudioPause()
                CaptureLiveNotificationHelper.ACTION_STOP_SAVE -> {
                    if (isScreenRecording) stopAndSaveScreenRecording() else stopAndSaveAudio()
                }
                CaptureLiveNotificationHelper.ACTION_EXPAND_WAVEFORM -> {
                    isWaveformExpanded = true
                    ensureAudioOverlay()
                }
                CapturePermissionActivity.ACTION_AUDIO_GRANTED -> startAudioRecordingInternal()
                CapturePermissionActivity.ACTION_PROJECTION_GRANTED -> {
                    when (intent.getStringExtra(CapturePermissionActivity.EXTRA_MODE)) {
                        CapturePermissionActivity.MODE_SCREENSHOT -> performScreenshotCapture()
                        CapturePermissionActivity.MODE_SCREEN_RECORD -> startCountdownAndRecord()
                    }
                }
                ScreenCaptureService.ACTION_SCREENSHOT_READY -> {
                    val path = intent.getStringExtra(ScreenCaptureService.EXTRA_FILE_PATH)
                    if (!path.isNullOrBlank()) {
                        addScreenshotToBatch(path)
                    }
                }
                ScreenCaptureService.ACTION_SCREENSHOT_FAILED -> {
                    Toast.makeText(context, "Could not capture screenshot", Toast.LENGTH_SHORT).show()
                }
                ScreenCaptureService.ACTION_SCREEN_RECORD_STARTED -> {
                    isScreenRecording = true
                    val startMs = System.currentTimeMillis()
                    screenRecordTickerJob?.cancel()
                    screenRecordTickerJob = scope.launch {
                        while (isScreenRecording) {
                            CaptureLiveNotificationHelper.showScreenRecordingNotification(
                                context = context,
                                elapsedMs = System.currentTimeMillis() - startMs
                            )
                            delay(1000L)
                        }
                    }
                }
                ScreenCaptureService.ACTION_SCREEN_RECORD_FINISHED -> {
                    isScreenRecording = false
                    screenRecordTickerJob?.cancel()
                    screenRecordTickerJob = null
                    CaptureLiveNotificationHelper.dismiss(
                        context,
                        CaptureLiveNotificationHelper.SCREEN_RECORD_NOTIFICATION_ID
                    )
                    val path = intent.getStringExtra(ScreenCaptureService.EXTRA_FILE_PATH)
                    if (!path.isNullOrBlank()) {
                        scope.launch(Dispatchers.IO) {
                            savedItemRepository.saveItem(
                                SavedItem(
                                    type = SavedItemType.VIDEO,
                                    title = "Screen Recording",
                                    content = path
                                )
                            )
                        }
                        Toast.makeText(context, "Screen recording saved", Toast.LENGTH_SHORT).show()
                    }
                }
                ScreenCaptureService.ACTION_SCREEN_RECORD_FAILED -> {
                    isScreenRecording = false
                    screenRecordTickerJob?.cancel()
                    screenRecordTickerJob = null
                    CaptureLiveNotificationHelper.dismiss(
                        context,
                        CaptureLiveNotificationHelper.SCREEN_RECORD_NOTIFICATION_ID
                    )
                    Toast.makeText(context, "Could not start screen recording", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    init {
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

        val filter = IntentFilter().apply {
            addAction(CaptureLiveNotificationHelper.ACTION_TOGGLE_PAUSE)
            addAction(CaptureLiveNotificationHelper.ACTION_STOP_SAVE)
            addAction(CaptureLiveNotificationHelper.ACTION_EXPAND_WAVEFORM)
            addAction(CapturePermissionActivity.ACTION_AUDIO_GRANTED)
            addAction(CapturePermissionActivity.ACTION_PROJECTION_GRANTED)
            addAction(ScreenCaptureService.ACTION_SCREENSHOT_READY)
            addAction(ScreenCaptureService.ACTION_SCREENSHOT_FAILED)
            addAction(ScreenCaptureService.ACTION_SCREEN_RECORD_STARTED)
            addAction(ScreenCaptureService.ACTION_SCREEN_RECORD_FINISHED)
            addAction(ScreenCaptureService.ACTION_SCREEN_RECORD_FAILED)
        }
        ContextCompat.registerReceiver(
            context,
            actionReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    private fun isDarkTheme(): Boolean {
        val theme = prefs.getString("theme_mode", "Light") ?: "Light"
        return when (theme) {
            "Dark" -> true
            "Light" -> false
            else -> (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
        }
    }

    private fun isGlassBlurEnabled(): Boolean {
        val prefEnabled = prefs.getBoolean("blur_enabled", true)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            prefEnabled && runCatching { windowManager.isCrossWindowBlurEnabled }.getOrDefault(false)
        } else {
            false
        }
    }

    @Composable
    private fun ThemedOverlayContent(content: @Composable () -> Unit) {
        val isDark = isDarkTheme()
        val useDynamic = prefs.getBoolean("dynamic_color", true)
        val flowColorTheme by settingsRepo.colorTheme.collectAsState()
        val flowDynamicVariant by settingsRepo.dynamicColorVariant.collectAsState()
        val flowTypography by settingsRepo.typographyPrefs.collectAsState()
        val colorTheme = remember(flowColorTheme) { SettingsRepository.readColorTheme(prefs) }
        val dynamicColorVariant = remember(flowDynamicVariant) {
            SettingsRepository.readDynamicColorVariant(prefs)
        }
        val typographyPrefs = remember(flowTypography) { SettingsRepository.readTypography(prefs) }

        CompositionLocalProvider(
            LocalOnBackPressedDispatcherOwner provides this@CaptureOverlayController
        ) {
            CobaltTheme(
                darkTheme = isDark,
                dynamicColor = useDynamic,
                colorTheme = colorTheme,
                dynamicColorVariant = dynamicColorVariant,
                typographyPrefs = typographyPrefs,
                content = content
            )
        }
    }

    fun startAudioRecording() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            val intent = Intent(context, CapturePermissionActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                putExtra(CapturePermissionActivity.EXTRA_MODE, CapturePermissionActivity.MODE_AUDIO)
            }
            context.startActivity(intent)
            return
        }
        startAudioRecordingInternal()
    }

    private fun startAudioRecordingInternal() {
        if (!audioCaptureManager.start()) {
            Toast.makeText(context, "Could not start audio recording", Toast.LENGTH_SHORT).show()
            return
        }
        isWaveformExpanded = false
        ensureAudioOverlay()
        audioTickerJob?.cancel()
        audioTickerJob = scope.launch {
            audioCaptureManager.state.collect { state ->
                if (state.isRecording) {
                    CaptureLiveNotificationHelper.showAudioRecordingNotification(
                        context = context,
                        isPaused = state.isPaused,
                        elapsedMs = state.elapsedMs
                    )
                }
            }
        }
    }

    fun captureScreenshot() {
        if (MediaProjectionCache.resultData == null) {
            val intent = Intent(context, CapturePermissionActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                putExtra(CapturePermissionActivity.EXTRA_MODE, CapturePermissionActivity.MODE_SCREENSHOT)
            }
            context.startActivity(intent)
            return
        }
        performScreenshotCapture()
    }

    fun startScreenRecording() {
        if (isScreenRecording) {
            stopAndSaveScreenRecording()
            return
        }
        showScreenRecordOptionsOverlay()
    }

    private fun launchScreenRecordPermission() {
        if (MediaProjectionCache.resultData == null || recordMicEnabled) {
            val intent = Intent(context, CapturePermissionActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                putExtra(CapturePermissionActivity.EXTRA_MODE, CapturePermissionActivity.MODE_SCREEN_RECORD)
                putExtra(CapturePermissionActivity.EXTRA_REQUIRE_MIC, recordMicEnabled)
            }
            context.startActivity(intent)
            return
        }
        startCountdownAndRecord()
    }

    private fun startCountdownAndRecord() {
        countdownJob?.cancel()
        countdownJob = scope.launch {
            ensureCountdownOverlay()
            for (sec in 3 downTo 1) {
                countdownSeconds = sec
                delay(750L)
            }
            removeCountdownOverlay()
            performScreenRecording()
        }
    }

    private fun performScreenshotCapture() {
        val intent = Intent(context, ScreenCaptureService::class.java).apply {
            action = ScreenCaptureService.ACTION_CAPTURE_SCREENSHOT
            putExtra("result_code", MediaProjectionCache.resultCode)
            putExtra("result_data", MediaProjectionCache.resultData)
        }
        ContextCompat.startForegroundService(context, intent)
    }

    private fun performScreenRecording() {
        val intent = Intent(context, ScreenCaptureService::class.java).apply {
            action = ScreenCaptureService.ACTION_START_SCREEN_RECORD
            putExtra("result_code", MediaProjectionCache.resultCode)
            putExtra("result_data", MediaProjectionCache.resultData)
            putExtra(ScreenCaptureService.EXTRA_RECORD_MIC, recordMicEnabled)
            putExtra(ScreenCaptureService.EXTRA_RECORD_SYSTEM_AUDIO, recordSystemEnabled)
        }
        ContextCompat.startForegroundService(context, intent)
    }

    private fun stopAndSaveScreenRecording() {
        isScreenRecording = false
        screenRecordTickerJob?.cancel()
        screenRecordTickerJob = null
        CaptureLiveNotificationHelper.dismiss(
            context,
            CaptureLiveNotificationHelper.SCREEN_RECORD_NOTIFICATION_ID
        )
        val intent = Intent(context, ScreenCaptureService::class.java).apply {
            action = ScreenCaptureService.ACTION_STOP_SCREEN_RECORD
        }
        context.startService(intent)
    }

    private fun toggleAudioPause() {
        val current = audioCaptureManager.state.value
        if (!current.isRecording) return
        if (current.isPaused) audioCaptureManager.resume() else audioCaptureManager.pause()
    }

    private fun stopAndSaveAudio() {
        audioTickerJob?.cancel()
        audioTickerJob = null
        val file = audioCaptureManager.stopAndSave()
        CaptureLiveNotificationHelper.dismiss(
            context,
            CaptureLiveNotificationHelper.AUDIO_NOTIFICATION_ID
        )
        removeAudioOverlay()
        if (file != null) {
            scope.launch(Dispatchers.IO) {
                savedItemRepository.saveItem(
                    SavedItem(
                        type = SavedItemType.AUDIO,
                        title = "Voice Note",
                        content = file.absolutePath
                    )
                )
            }
            Toast.makeText(context, "Audio saved", Toast.LENGTH_SHORT).show()
        }
    }

    private fun discardAudio() {
        audioTickerJob?.cancel()
        audioTickerJob = null
        audioCaptureManager.discard()
        CaptureLiveNotificationHelper.dismiss(
            context,
            CaptureLiveNotificationHelper.AUDIO_NOTIFICATION_ID
        )
        removeAudioOverlay()
    }

    private fun overlayType(): Int = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
    } else {
        @Suppress("DEPRECATION")
        WindowManager.LayoutParams.TYPE_PHONE
    }

    private fun viewportBounds(): Pair<Int, Int> {
        val dm = context.resources.displayMetrics
        return dm.widthPixels to dm.heightPixels
    }

    private fun clampToViewport(
        lp: WindowManager.LayoutParams,
        viewWidth: Int,
        viewHeight: Int
    ) {
        val (screenW, screenH) = viewportBounds()
        val density = context.resources.displayMetrics.density
        val margin = (8f * density).toInt()
        val topSafe = (36f * density).toInt()
        val bottomSafe = (24f * density).toInt()
        val w = viewWidth.coerceAtLeast((80f * density).toInt())
        val h = viewHeight.coerceAtLeast((44f * density).toInt())
        val maxX = (screenW - w - margin).coerceAtLeast(margin)
        val maxY = (screenH - h - bottomSafe).coerceAtLeast(topSafe)
        lp.x = lp.x.coerceIn(margin, maxX)
        lp.y = lp.y.coerceIn(topSafe, maxY)
    }

    private fun attachViewportClampListener(
        view: View,
        lpProvider: () -> WindowManager.LayoutParams?,
        onClamped: (Int, Int) -> Unit
    ) {
        view.addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
            val lp = lpProvider() ?: return@addOnLayoutChangeListener
            if (v.width <= 0 || v.height <= 0) return@addOnLayoutChangeListener
            val prevX = lp.x
            val prevY = lp.y
            clampToViewport(lp, v.width, v.height)
            if (lp.x != prevX || lp.y != prevY) {
                runCatching { windowManager.updateViewLayout(v, lp) }
                onClamped(lp.x, lp.y)
            }
        }
    }

    private fun ensureAudioOverlay() {
        if (audioOverlayView != null) return
        val (screenW, _) = viewportBounds()
        val density = context.resources.displayMetrics.density
        val defaultX = (screenW / 2) - (72 * density).toInt()
        val defaultY = (56 * density).toInt()
        val savedX = overlayPrefs.getInt(KEY_AUDIO_X, defaultX)
        val savedY = overlayPrefs.getInt(KEY_AUDIO_Y, defaultY)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = savedX
            y = savedY
        }
        clampToViewport(params, (140 * density).toInt(), (48 * density).toInt())
        audioLayoutParams = params

        var dragStartX = params.x.toFloat()
        var dragStartY = params.y.toFloat()
        var accDx = 0f
        var accDy = 0f
        val useBlur = isGlassBlurEnabled()

        val view = ComposeView(context).apply {
            setViewTreeLifecycleOwner(this@CaptureOverlayController)
            setViewTreeSavedStateRegistryOwner(this@CaptureOverlayController)
            setViewTreeOnBackPressedDispatcherOwner(this@CaptureOverlayController)
            attachViewportClampListener(this, { audioLayoutParams }) { x, y ->
                overlayPrefs.edit().putInt(KEY_AUDIO_X, x).putInt(KEY_AUDIO_Y, y).apply()
            }
            setContent {
                ThemedOverlayContent {
                    val state by audioCaptureManager.state.collectAsState()
                    if (state.isRecording) {
                        Box(modifier = Modifier.padding(4.dp)) {
                            AudioFloatingCaptureWidget(
                                state = state,
                                isExpanded = isWaveformExpanded,
                                useBlur = useBlur,
                                onExpand = { isWaveformExpanded = true },
                                onCollapse = { isWaveformExpanded = false },
                                onTogglePause = { toggleAudioPause() },
                                onStopAndSave = { stopAndSaveAudio() },
                                onDiscard = { discardAudio() },
                                onDragStart = {
                                    val lp = audioLayoutParams ?: return@AudioFloatingCaptureWidget
                                    dragStartX = lp.x.toFloat()
                                    dragStartY = lp.y.toFloat()
                                    accDx = 0f
                                    accDy = 0f
                                },
                                onDrag = { dx, dy ->
                                    val lp = audioLayoutParams ?: return@AudioFloatingCaptureWidget
                                    accDx += dx
                                    accDy += dy
                                    lp.x = (dragStartX + accDx).toInt()
                                    lp.y = (dragStartY + accDy).toInt()
                                    clampToViewport(lp, this@apply.width, this@apply.height)
                                    runCatching { windowManager.updateViewLayout(this@apply, lp) }
                                },
                                onDragEnd = {
                                    val lp = audioLayoutParams ?: return@AudioFloatingCaptureWidget
                                    overlayPrefs.edit()
                                        .putInt(KEY_AUDIO_X, lp.x)
                                        .putInt(KEY_AUDIO_Y, lp.y)
                                        .apply()
                                }
                            )
                        }
                    }
                }
            }
        }
        audioOverlayView = view
        try {
            windowManager.addView(view, params)
        } catch (_: Exception) {
            audioOverlayView = null
        }
    }

    private fun removeAudioOverlay() {
        audioOverlayView?.let {
            runCatching { windowManager.removeView(it) }
        }
        audioOverlayView = null
        audioLayoutParams = null
    }

    fun addScreenshotToBatch(path: String) {
        screenshotBatch.add(path)
        ensureScreenshotBatchOverlay()
    }

    private fun ensureScreenshotBatchOverlay() {
        if (screenshotOverlayView != null) return
        val (screenW, screenH) = viewportBounds()
        val density = context.resources.displayMetrics.density
        val defaultX = (screenW / 2) - (130 * density).toInt()
        val defaultY = screenH - (140 * density).toInt()
        val savedX = overlayPrefs.getInt(KEY_SHOT_X, defaultX)
        val savedY = overlayPrefs.getInt(KEY_SHOT_Y, defaultY)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = savedX
            y = savedY
        }
        clampToViewport(params, (240 * density).toInt(), (56 * density).toInt())
        screenshotLayoutParams = params

        var dragStartX = params.x.toFloat()
        var dragStartY = params.y.toFloat()
        var accDx = 0f
        var accDy = 0f
        val useBlur = isGlassBlurEnabled()

        val view = ComposeView(context).apply {
            setViewTreeLifecycleOwner(this@CaptureOverlayController)
            setViewTreeSavedStateRegistryOwner(this@CaptureOverlayController)
            setViewTreeOnBackPressedDispatcherOwner(this@CaptureOverlayController)
            attachViewportClampListener(this, { screenshotLayoutParams }) { x, y ->
                overlayPrefs.edit().putInt(KEY_SHOT_X, x).putInt(KEY_SHOT_Y, y).apply()
            }
            setContent {
                ThemedOverlayContent {
                    if (screenshotBatch.isNotEmpty()) {
                        Box(modifier = Modifier.padding(4.dp)) {
                            ScreenshotBatchPill(
                                paths = screenshotBatch.toList(),
                                useBlur = useBlur,
                                onOpenEditor = {
                                    val paths = ArrayList(screenshotBatch)
                                    screenshotBatch.clear()
                                    removeScreenshotBatchOverlay()
                                    val intent = Intent(context, MainActivity::class.java).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                                        putStringArrayListExtra("capture_screenshot_batch", paths)
                                    }
                                    context.startActivity(intent)
                                },
                                onAddAnother = {
                                    captureScreenshot()
                                },
                                onClear = {
                                    screenshotBatch.clear()
                                    removeScreenshotBatchOverlay()
                                },
                                onDragStart = {
                                    val lp = screenshotLayoutParams ?: return@ScreenshotBatchPill
                                    dragStartX = lp.x.toFloat()
                                    dragStartY = lp.y.toFloat()
                                    accDx = 0f
                                    accDy = 0f
                                },
                                onDrag = { dx, dy ->
                                    val lp = screenshotLayoutParams ?: return@ScreenshotBatchPill
                                    accDx += dx
                                    accDy += dy
                                    lp.x = (dragStartX + accDx).toInt()
                                    lp.y = (dragStartY + accDy).toInt()
                                    clampToViewport(lp, this@apply.width, this@apply.height)
                                    runCatching { windowManager.updateViewLayout(this@apply, lp) }
                                },
                                onDragEnd = {
                                    val lp = screenshotLayoutParams ?: return@ScreenshotBatchPill
                                    overlayPrefs.edit()
                                        .putInt(KEY_SHOT_X, lp.x)
                                        .putInt(KEY_SHOT_Y, lp.y)
                                        .apply()
                                }
                            )
                        }
                    }
                }
            }
        }
        screenshotOverlayView = view
        try {
            windowManager.addView(view, params)
        } catch (_: Exception) {
            screenshotOverlayView = null
        }
    }

    private fun removeScreenshotBatchOverlay() {
        screenshotOverlayView?.let {
            runCatching { windowManager.removeView(it) }
        }
        screenshotOverlayView = null
        screenshotLayoutParams = null
    }

    private fun showScreenRecordOptionsOverlay() {
        if (recordOptionsOverlayView != null) return
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
        }
        val useBlur = isGlassBlurEnabled()
        val view = ComposeView(context).apply {
            setViewTreeLifecycleOwner(this@CaptureOverlayController)
            setViewTreeSavedStateRegistryOwner(this@CaptureOverlayController)
            setViewTreeOnBackPressedDispatcherOwner(this@CaptureOverlayController)
            setContent {
                ThemedOverlayContent {
                    Box(modifier = Modifier.padding(8.dp)) {
                        ScreenRecordOptionsCard(
                            recordMic = recordMicEnabled,
                            recordSystemAudio = recordSystemEnabled,
                            useBlur = useBlur,
                            onToggleMic = { enabled ->
                                recordMicEnabled = enabled
                                overlayPrefs.edit().putBoolean(KEY_RECORD_MIC, enabled).apply()
                            },
                            onToggleSystemAudio = { enabled ->
                                recordSystemEnabled = enabled
                                overlayPrefs.edit().putBoolean(KEY_RECORD_SYSTEM, enabled).apply()
                            },
                            onStart = {
                                removeRecordOptionsOverlay()
                                launchScreenRecordPermission()
                            },
                            onDismiss = {
                                removeRecordOptionsOverlay()
                            }
                        )
                    }
                }
            }
        }
        recordOptionsOverlayView = view
        try {
            windowManager.addView(view, params)
        } catch (_: Exception) {
            recordOptionsOverlayView = null
        }
    }

    private fun removeRecordOptionsOverlay() {
        recordOptionsOverlayView?.let {
            runCatching { windowManager.removeView(it) }
        }
        recordOptionsOverlayView = null
    }

    private fun ensureCountdownOverlay() {
        if (countdownOverlayView != null) return
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
        }
        val useBlur = isGlassBlurEnabled()
        val view = ComposeView(context).apply {
            setViewTreeLifecycleOwner(this@CaptureOverlayController)
            setViewTreeSavedStateRegistryOwner(this@CaptureOverlayController)
            setViewTreeOnBackPressedDispatcherOwner(this@CaptureOverlayController)
            setContent {
                ThemedOverlayContent {
                    ScreenRecordCountdownBadge(
                        secondsLeft = countdownSeconds,
                        useBlur = useBlur
                    )
                }
            }
        }
        countdownOverlayView = view
        try {
            windowManager.addView(view, params)
        } catch (_: Exception) {
            countdownOverlayView = null
        }
    }

    private fun removeCountdownOverlay() {
        countdownOverlayView?.let {
            runCatching { windowManager.removeView(it) }
        }
        countdownOverlayView = null
    }

    fun destroy() {
        runCatching { context.unregisterReceiver(actionReceiver) }
        audioTickerJob?.cancel()
        screenRecordTickerJob?.cancel()
        countdownJob?.cancel()
        audioCaptureManager.discard()
        removeAudioOverlay()
        removeScreenshotBatchOverlay()
        removeRecordOptionsOverlay()
        removeCountdownOverlay()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
    }

    companion object {
        private const val KEY_AUDIO_X = "audio_pill_x"
        private const val KEY_AUDIO_Y = "audio_pill_y"
        private const val KEY_SHOT_X = "shot_pill_x"
        private const val KEY_SHOT_Y = "shot_pill_y"
        private const val KEY_RECORD_MIC = "record_mic_enabled"
        private const val KEY_RECORD_SYSTEM = "record_system_enabled"
    }
}
