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

package com.hanan_bhatti.cobalt

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.WallpaperManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.setViewTreeOnBackPressedDispatcherOwner
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.core.graphics.ColorUtils
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.app.NotificationCompat
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.hanan_bhatti.cobalt.data.local.CustomFolderEntity
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.data.repository.CobaltRepository
import com.hanan_bhatti.cobalt.data.repository.SettingsRepository
import com.hanan_bhatti.cobalt.ui.dock.SideDockContent
import com.hanan_bhatti.cobalt.ui.theme.CobaltTheme
import com.hanan_bhatti.cobalt.ui.theme.Primary
import com.hanan_bhatti.cobalt.ui.theme.PrimaryDark
import com.hanan_bhatti.cobalt.util.OverlayLifecycleOwner
import com.hanan_bhatti.cobalt.core.performance.DevicePerformance
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlin.math.roundToInt
import com.hanan_bhatti.cobalt.ui.components.common.LocalCobaltBlurSettings
import com.hanan_bhatti.cobalt.ui.components.common.LocalPerformanceProfile
import com.hanan_bhatti.cobalt.ui.dock.SideDockGestureRelease
import com.hanan_bhatti.cobalt.ui.dock.sideDockCardGeometry
import com.hanan_bhatti.cobalt.ui.dock.sideDockHandleHeightDp
import com.hanan_bhatti.cobalt.ui.dock.sideDockHandleOffsetYPx
import com.hanan_bhatti.cobalt.util.PermissionUtils

/**
 * FrameLayout wrapper providing key event interception for 3-button navigation
 * and hardware back key handling on WindowManager system overlays.
 */
private class DockRootLayout(
    context: Context,
    private val dispatcher: androidx.activity.OnBackPressedDispatcher
) : FrameLayout(context) {

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_BACK) {
            if (event.action == KeyEvent.ACTION_UP && !event.isCanceled) {
                if (dispatcher.hasEnabledCallbacks()) {
                    dispatcher.onBackPressed()
                    return true
                }
            } else if (event.action == KeyEvent.ACTION_DOWN) {
                return true
            }
        }
        return super.dispatchKeyEvent(event)
    }
}

/**
 * CobaltSideDockService: Ultra-lightweight, 60fps/120fps system overlay service.
 * Employs a decoupled two-window architecture:
 * 1. A featherweight, idle handle overlay consuming zero CPU/GPU at rest.
 * 2. An on-demand MATCH_PARENT Compose window for fluid GPU RenderThread animations.
 */
class CobaltSideDockService : Service() {

    private lateinit var windowManager: WindowManager
    private var captureOverlayController: com.hanan_bhatti.cobalt.ui.dock.CaptureOverlayController? = null

    private fun getOrCreateCaptureController(): com.hanan_bhatti.cobalt.ui.dock.CaptureOverlayController {
        return captureOverlayController ?: com.hanan_bhatti.cobalt.ui.dock.CaptureOverlayController(
            context = this,
            windowManager = windowManager,
            savedItemRepository = repository,
            settingsRepo = settingsRepo,
            prefs = prefs
        ).also { captureOverlayController = it }
    }
    private var handleContainerView: FrameLayout? = null
    private var handlePillView: View? = null

    private var dockRootView: View? = null
    private var dockDialog: android.app.Dialog? = null
    private var dockComposeView: ComposeView? = null
    private var scrimView: View? = null
    private var dismissDockAction: (() -> Unit)? = null
    private var lastBlurRadiusPx = -1
    private var dockLifecycleOwner: OverlayLifecycleOwner? = null
    private var isDockExpanded = false
    private var handleVelocityTracker: android.view.VelocityTracker? = null
    private val gestureProgressFlow = MutableStateFlow<Float?>(null)
    private val gestureReleaseFlow = MutableStateFlow<com.hanan_bhatti.cobalt.ui.dock.SideDockGestureRelease?>(null)

    private val EXTRA_TOUCH_WIDTH_DP = 16
    private val mainHandler = Handler(Looper.getMainLooper())

    private lateinit var repository: CobaltRepository
    private lateinit var settingsRepo: SettingsRepository
    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private lateinit var prefs: SharedPreferences
    private val dockDataReadyFlow = MutableStateFlow(
        CobaltRepository.cachedRecentDockItems != null || CobaltRepository.cachedItems != null
    )
    private lateinit var recentItemsFlow: StateFlow<List<SavedItem>>
    private lateinit var folderEntitiesFlow: StateFlow<List<CustomFolderEntity>>
    private lateinit var allItemsFlow: StateFlow<List<SavedItem>>

    private fun getEdgePanelSide(): String = prefs.getString("edge_panel_side", "Right") ?: "Right"
    private fun getEdgePanelYPercent(): Float = prefs.getFloat("edge_panel_y_percent", 0.4f)
    private fun getEdgePanelThickness(): Int = prefs.getInt("edge_panel_thickness", 6)
    private fun getEdgePanelHeight(): Int = prefs.getInt("edge_panel_height", 100)
    private fun getEffectiveHandleHeightDp(): Int = com.hanan_bhatti.cobalt.ui.dock.sideDockHandleHeightDp(
        getEdgePanelHeight(), resources.configuration.screenHeightDp,
        resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    )
    private fun getEdgePanelOpacity(): Float = prefs.getFloat("edge_panel_opacity", 0.7f)
    private fun getAnimPreset(): String = prefs.getString("edge_panel_anim_preset", "Smooth") ?: "Smooth"
    private fun getAnimStiffness(): Float = prefs.getFloat("edge_panel_anim_stiffness", 340f)
    private fun getAnimDamping(): Float = prefs.getFloat("edge_panel_anim_damping", 0.72f)
    private fun getBlurRadius(): Int = prefs.getInt("blur_radius", 25)
    private fun getBlurOpacity(): Float = prefs.getFloat("blur_opacity", 0.30f)
    private fun canUseBlur(): Boolean {
        if (!DevicePerformance.shouldUseBlur(this)) return false
        val profile = com.hanan_bhatti.cobalt.core.performance.AdaptivePerformanceEngine.get(this).profile.value
        if (!profile.windowBlurAllowed) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            return try {
                windowManager.isCrossWindowBlurEnabled
            } catch (_: Throwable) {
                false
            }
        }
        return false
    }

    private fun isDarkTheme(): Boolean {
        val theme = prefs.getString("theme_mode", "Light") ?: "Light"
        return when (theme) {
            "Dark" -> true
            "Light" -> false
            else -> {
                (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                        android.content.res.Configuration.UI_MODE_NIGHT_YES
            }
        }
    }

    private var wallpaperColorsListener: Any? = null
    private val themeRevision = mutableIntStateOf(0)

    private fun refreshThemeAndColors() {
        mainHandler.post {
            themeRevision.intValue++
            updateHandleLayoutAndStyle()
        }
        mainHandler.postDelayed({
            themeRevision.intValue++
            updateHandleLayoutAndStyle()
        }, 350)
    }

    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key in listOf(
                "edge_panel_height", "edge_panel_thickness", "edge_panel_opacity",
                "edge_panel_side", "edge_panel_y_percent", "floating_ocr_enabled",
                "dynamic_color", "theme_mode", "color_theme", "dynamic_color_variant",
                "app_language",
                "edge_panel_anim_preset",
                "edge_panel_anim_stiffness", "edge_panel_anim_damping",
                "force_disable_blur", "blur_radius", "blur_opacity",
                "blur_noise_factor", "blur_input_scale", "blur_effect_alpha",
                "blur_vibrancy", "blur_edge_fade",
                "blur_surface_style", "blur_glass_refraction", "blur_glass_chromatic",
                "blur_progressive", "blur_performance_mode", "blur_dialog_backdrop"
            ) || (key?.startsWith("pref_") == true)
        ) {
            refreshThemeAndColors()
        }
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(com.hanan_bhatti.cobalt.util.AppLanguageManager.wrapContext(newBase))
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        refreshThemeAndColors()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        repository = CobaltRepository(applicationContext)
        settingsRepo = SettingsRepository(applicationContext)

        recentItemsFlow = repository.getRecentDockItemsFlow()
            .onEach { dockDataReadyFlow.value = true }
            .stateIn(
                scope = serviceScope,
                started = SharingStarted.Eagerly,
                initialValue = CobaltRepository.cachedRecentDockItems
                    ?: CobaltRepository.cachedItems
                        ?.sortedByDescending { it.timestamp }
                        ?.take(com.hanan_bhatti.cobalt.notes.NoteSizePolicy.DOCK_RECENT_ITEMS)
                    ?: emptyList()
            )
        folderEntitiesFlow = repository.getAllFolderEntitiesFlow()
            .stateIn(
                scope = serviceScope,
                started = SharingStarted.Eagerly,
                initialValue = CobaltRepository.cachedFolderEntities ?: emptyList()
            )
        allItemsFlow = repository.getAllItemsFlow()
            .onEach { dockDataReadyFlow.value = true }
            .stateIn(
                scope = serviceScope,
                started = SharingStarted.Eagerly,
                initialValue = CobaltRepository.cachedItems ?: emptyList()
            )

        prefs = applicationContext.getSharedPreferences("cobalt_settings", Context.MODE_PRIVATE)
        prefs.registerOnSharedPreferenceChangeListener(prefsListener)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            try {
                val wallpaperManager = WallpaperManager.getInstance(this)
                val listener = WallpaperManager.OnColorsChangedListener { _, _ ->
                    refreshThemeAndColors()
                }
                wallpaperManager.addOnColorsChangedListener(listener, mainHandler)
                wallpaperColorsListener = listener
            } catch (e: Exception) {
                com.hanan_bhatti.cobalt.util.SafeLogger.w("CobaltSideDock", "Could not register OnColorsChangedListener: ${e.message}")
            }
        }

        ensureForeground()
    }

    private fun ensureForeground() {
        createNotificationChannel()
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIFICATION_ID,
                    buildNotification(),
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(NOTIFICATION_ID, buildNotification())
            }
        } catch (e: Exception) {
            com.hanan_bhatti.cobalt.util.SafeLogger.e("CobaltSideDock", "Failed to start foreground: ${e.message}", e)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (com.hanan_bhatti.cobalt.notes.StartupCrashGuard.isSafeMode || com.hanan_bhatti.cobalt.notes.NoteMigrationManager.shouldPauseBackground(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        ensureForeground()

        if (!com.hanan_bhatti.cobalt.util.PermissionUtils.hasOverlayPermission(this)) {
            Toast.makeText(this, com.hanan_bhatti.cobalt.R.string.toast_cobalt_side_dock_service_enable_draw_over_other_apps_permission_to_use_c, Toast.LENGTH_LONG).show()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(true)
            }
            stopSelf()
            return START_NOT_STICKY
        }

        if (intent?.action == ACTION_REFRESH_THEME) {
            if (handleContainerView == null) createHandleOverlay() else refreshThemeAndColors()
            return START_STICKY
        }

        if (intent?.action == "com.hanan_bhatti.cobalt.ACTION_TOGGLE_PANEL" || intent?.action == ACTION_OPEN_PANEL) {
            // An explicit test can cold-start the service; establish the real handle first.
            if (handleContainerView == null) createHandleOverlay() else updateHandleLayoutAndStyle()
            mainHandler.post {
                if (intent.action == ACTION_OPEN_PANEL) openDock() else toggleDock()
            }
            return START_STICKY
        }

        if (handleContainerView == null) {
            createHandleOverlay()
        } else {
            updateHandleLayoutAndStyle()
        }

        return START_STICKY
    }

    // ══════════════════════════════════════════════════════════
    // WINDOW 1: FEATHERWEIGHT EDGE HANDLE
    // ══════════════════════════════════════════════════════════

    private fun createHandleOverlay() {
        val side = getEdgePanelSide()
        val yPercent = getEdgePanelYPercent()
        val thickness = getEdgePanelThickness()
        val height = getEffectiveHandleHeightDp()
        val opacity = getEdgePanelOpacity()

        val params = WindowManager.LayoutParams(
            dpToPx(thickness + EXTRA_TOUCH_WIDTH_DP),
            dpToPx(height),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER_VERTICAL or (if (side == "Right") Gravity.END else Gravity.START)
            x = 0
            y = calculateYPosition(yPercent, height)
        }

        val root = FrameLayout(this).apply {
            clipChildren = false
            clipToPadding = false
        }

        val pill = View(this).apply {
            background = createHandleDrawable(side)
            alpha = opacity
        }

        val pillParams = FrameLayout.LayoutParams(
            dpToPx(thickness),
            dpToPx(height)
        ).apply {
            gravity = (if (side == "Right") Gravity.END else Gravity.START) or Gravity.CENTER_VERTICAL
        }
        root.addView(pill, pillParams)

        // Gesture handling on the handle
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var isDraggingY = false
        var isSwipingX = false
        var isLongPressDetected = false
        var touchActive = false
        var downTime = 0L

        val longPressRunnable = Runnable {
            if (touchActive && !isSwipingX) {
                isLongPressDetected = true
                try {
                    root.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
                } catch (_: Exception) {}
            }
        }

        root.setOnTouchListener { _, event ->
            val layoutParams = root.layoutParams as WindowManager.LayoutParams
            val currentSide = getEdgePanelSide()
            val touchSlopPx = ViewConfiguration.get(this@CobaltSideDockService).scaledTouchSlop
            val swipeThresholdPx = dpToPx(14)

            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    touchActive = true
                    downTime = System.currentTimeMillis()
                    initialY = layoutParams.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    isDraggingY = false
                    isSwipingX = false
                    isLongPressDetected = false
                    handleVelocityTracker?.recycle()
                    handleVelocityTracker = android.view.VelocityTracker.obtain()?.apply {
                        addMovement(event)
                    }

                    mainHandler.postDelayed(longPressRunnable, 450)
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    if (!touchActive) return@setOnTouchListener false
                    handleVelocityTracker?.addMovement(event)
                    val deltaX = event.rawX - initialTouchX
                    val deltaY = event.rawY - initialTouchY

                    if (isDraggingY) {
                        layoutParams.y = (initialY + deltaY).toInt()
                        val isLandscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
                        val insetDp = if (isLandscape) 80 else 160
                        val usableHeight = (resources.displayMetrics.heightPixels - dpToPx(insetDp)).coerceAtLeast(dpToPx(60))
                        val halfHeight = usableHeight / 2
                        if (layoutParams.y < -halfHeight) layoutParams.y = -halfHeight
                        if (layoutParams.y > halfHeight) layoutParams.y = halfHeight
                        windowManager.updateViewLayout(root, layoutParams)
                        return@setOnTouchListener true
                    }

                    val dragDistancePx = dpToPx(200).toFloat().coerceAtLeast(1f)
                    if (isSwipingX) {
                        val inwardPx = if (currentSide == "Right") -deltaX else deltaX
                        gestureProgressFlow.value = (inwardPx / dragDistancePx).coerceIn(0.01f, 1f)
                        return@setOnTouchListener true
                    }

                    val absDeltaX = Math.abs(deltaX)
                    val absDeltaY = Math.abs(deltaY)

                    if (absDeltaX > touchSlopPx || absDeltaY > touchSlopPx) {
                        if (absDeltaX > absDeltaY * 1.4f) {
                            val isInward = if (currentSide == "Right") deltaX < 0 else deltaX > 0
                            if (isInward) {
                                mainHandler.removeCallbacks(longPressRunnable)
                                isSwipingX = true
                                openDock(fromGesture = true)
                                val inwardPx = if (currentSide == "Right") -deltaX else deltaX
                                gestureProgressFlow.value = (inwardPx / dragDistancePx).coerceIn(0.01f, 1f)
                            }
                        } else if (absDeltaY > touchSlopPx) {
                            if (isLongPressDetected) {
                                isDraggingY = true
                            } else {
                                mainHandler.removeCallbacks(longPressRunnable)
                            }
                        }
                    }
                    true
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    touchActive = false
                    mainHandler.removeCallbacks(longPressRunnable)
                    handleVelocityTracker?.addMovement(event)

                    if (isSwipingX) {
                        handleVelocityTracker?.computeCurrentVelocity(1000)
                        val vx = handleVelocityTracker?.xVelocity ?: 0f
                        val inwardVel = if (currentSide == "Right") -vx else vx
                        val dragDistancePx = dpToPx(200).toFloat().coerceAtLeast(1f)
                        val progressVel = (inwardVel / dragDistancePx).coerceIn(-12f, 12f)
                        val currentProgress = gestureProgressFlow.value ?: 0f
                        val shouldOpen = event.action == MotionEvent.ACTION_UP &&
                            (currentProgress > 0.28f || progressVel > 1.1f)
                        gestureProgressFlow.value = null
                        gestureReleaseFlow.value = com.hanan_bhatti.cobalt.ui.dock.SideDockGestureRelease(
                            id = System.nanoTime(),
                            target = if (shouldOpen) 1f else 0f,
                            velocity = progressVel
                        )
                    } else if (event.action == MotionEvent.ACTION_UP) {
                        val deltaX = event.rawX - initialTouchX
                        val deltaY = event.rawY - initialTouchY
                        val absDeltaX = Math.abs(deltaX)
                        val absDeltaY = Math.abs(deltaY)

                        if (isDraggingY) {
                            val isLandscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
                            val insetDp = if (isLandscape) 80 else 160
                            val usableHeight = (resources.displayMetrics.heightPixels - dpToPx(insetDp)).coerceAtLeast(dpToPx(60))
                            val halfHeight = usableHeight / 2
                            val finalY = layoutParams.y
                            val newPercent = (finalY + halfHeight).toFloat() / usableHeight.toFloat()
                            settingsRepo.setEdgePanelYPercent(newPercent.coerceIn(0.0f, 1.0f))
                        } else if (absDeltaX > swipeThresholdPx && absDeltaX > absDeltaY * 1.4f) {
                            val isInward = if (currentSide == "Right") deltaX < 0 else deltaX > 0
                            if (isInward) {
                                openDock()
                            }
                        } else {
                            val duration = System.currentTimeMillis() - downTime
                            if (absDeltaX < touchSlopPx && absDeltaY < touchSlopPx && duration < 450) {
                                openDock()
                            }
                        }
                    }

                    handleVelocityTracker?.recycle()
                    handleVelocityTracker = null
                    isDraggingY = false
                    isSwipingX = false
                    isLongPressDetected = false
                    true
                }

                else -> false
            }
        }

        handleContainerView = root
        handlePillView = pill

        root.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            updateSystemGestureExclusions()
        }

        windowManager.addView(root, params)
        updateSystemGestureExclusions()
    }

    private fun getHandleColors(): Pair<Int, Int> {
        val useDynamic = prefs.getBoolean("dynamic_color", true)
        val dark = isDarkTheme()
        val colorTheme = com.hanan_bhatti.cobalt.data.repository.SettingsRepository.readColorTheme(prefs)
        val dynamicVariant = com.hanan_bhatti.cobalt.data.repository.SettingsRepository.readDynamicColorVariant(prefs)
        val fallbackPrimary = if (dark) PrimaryDark.toArgb() else Primary.toArgb()
        val fallbackSurface = if (dark) 0xFF382D28.toInt() else 0xFFE4DAD0.toInt()
        val (rawPrimary, surfaceElevated) = try {
            val scheme = com.hanan_bhatti.cobalt.ui.theme.resolveAppColorScheme(
                context = this,
                darkTheme = dark,
                dynamicColor = useDynamic,
                colorTheme = colorTheme,
                dynamicColorVariant = dynamicVariant,
            )
            scheme.primary.toArgb() to scheme.surfaceContainerHighest.toArgb()
        } catch (_: Throwable) {
            fallbackPrimary to fallbackSurface
        }
        // Soften extreme monochrome white/black primary so the pill never vanishes into pure dark/light wallpapers
        val lum = ColorUtils.calculateLuminance(rawPrimary)
        val fill = if (lum > 0.88 || lum < 0.08) {
            ColorUtils.blendARGB(rawPrimary, surfaceElevated, 0.22f)
        } else {
            rawPrimary
        }
        val strokeLum = ColorUtils.calculateLuminance(fill)
        val stroke = ColorUtils.setAlphaComponent(if (strokeLum > 0.45) Color.BLACK else Color.WHITE, 56)
        return fill to stroke
    }

    private fun createHandleDrawable(side: String): GradientDrawable {
        val (fillColor, strokeColor) = getHandleColors()
        val strokeWidthPx = (0.5f * resources.displayMetrics.density).toInt().coerceAtLeast(1)
        return GradientDrawable().apply {
            setColor(fillColor)
            setStroke(strokeWidthPx, strokeColor)
            val radiusPx = dpToPx(8).toFloat()
            cornerRadii = if (side == "Right") {
                floatArrayOf(radiusPx, radiusPx, 0f, 0f, 0f, 0f, radiusPx, radiusPx)
            } else {
                floatArrayOf(0f, 0f, radiusPx, radiusPx, radiusPx, radiusPx, 0f, 0f)
            }
        }
    }

    private fun updateHandleLayoutAndStyle() {
        val root = handleContainerView ?: return
        val side = getEdgePanelSide()
        val yPercent = getEdgePanelYPercent()
        val thickness = getEdgePanelThickness()
        val height = getEffectiveHandleHeightDp()
        val opacity = getEdgePanelOpacity()

        handlePillView?.let { pill ->
            pill.background = createHandleDrawable(side)
            pill.alpha = opacity
            pill.layoutParams = FrameLayout.LayoutParams(
                dpToPx(thickness),
                dpToPx(height)
            ).apply {
                gravity = (if (side == "Right") Gravity.END else Gravity.START) or Gravity.CENTER_VERTICAL
            }
            pill.invalidate()
        }
        root.invalidate()

        val params = root.layoutParams as WindowManager.LayoutParams
        params.gravity = Gravity.CENTER_VERTICAL or (if (side == "Right") Gravity.END else Gravity.START)
        params.y = calculateYPosition(yPercent, height)
        params.width = dpToPx(thickness + EXTRA_TOUCH_WIDTH_DP)
        params.height = dpToPx(height)

        try {
            windowManager.updateViewLayout(root, params)
        } catch (_: Exception) {}

        updateSystemGestureExclusions()
    }

    private fun updateSystemGestureExclusions() {
        val root = handleContainerView ?: return
        val lp = root.layoutParams as? WindowManager.LayoutParams ?: return
        val w = lp.width
        val h = lp.height
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            if (isDockExpanded || handlePillView?.visibility != View.VISIBLE) {
                root.systemGestureExclusionRects = emptyList()
                return
            }
            if (w > 0 && h > 0) {
                val rect = android.graphics.Rect(0, 0, w, h)
                root.systemGestureExclusionRects = listOf(rect)
            }
        }
    }

    // ══════════════════════════════════════════════════════════
    // WINDOW 2: FULL-SCREEN COMPOSE DOCK OVERLAY
    // ══════════════════════════════════════════════════════════

    private fun openDock(fromGesture: Boolean = false) {
        if (isDockExpanded) return
        isDockExpanded = true
        if (fromGesture) {
            gestureProgressFlow.value = 0.01f
            gestureReleaseFlow.value = null
        } else {
            gestureProgressFlow.value = null
            gestureReleaseFlow.value = null
        }

        val location = IntArray(2)
        handlePillView?.getLocationOnScreen(location)
        val density = resources.displayMetrics.density
        val pillHeightPx = handlePillView?.height ?: dpToPx(getEffectiveHandleHeightDp())
        val pillWidthPx = handlePillView?.width ?: dpToPx(getEdgePanelThickness())
        val handleCenterYPx = location[1] + (pillHeightPx / 2f)
        val exactHandleCenterYDp = if (location[1] > 0) handleCenterYPx / density else null

        // Hide handle while dock is open
        handlePillView?.visibility = View.INVISIBLE
        updateSystemGestureExclusions()

        val isBlurSupported = canUseBlur()
        val initialBlurSettings = SettingsRepository.readBlurSettings(prefs)
        val initialUseBlur = isBlurSupported && initialBlurSettings.enabled

        val isRightSide = getEdgePanelSide() == "Right"
        val isLandscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val screenHDp = resources.configuration.screenHeightDp
        val cardGeometry = com.hanan_bhatti.cobalt.ui.dock.sideDockCardGeometry(screenHDp, isLandscape)
        val cardWidthDp = cardGeometry.widthDp
        val cardHeightDp = cardGeometry.heightDp
        val edgeMarginDp = 12
        val cardWidthPx = dpToPx(cardWidthDp)
        val cardHeightPx = dpToPx(cardHeightDp)
        val edgeMarginPx = dpToPx(edgeMarginDp)

        val rawCenterYDp = exactHandleCenterYDp ?: (screenHDp * getEdgePanelYPercent())
        val minTopDp = if (isLandscape) 12f else 36f
        val maxTopDp = (screenHDp - cardHeightDp - (if (isLandscape) 12f else 36f)).coerceAtLeast(minTopDp)
        val baseTopDp = rawCenterYDp - (cardHeightDp / 2f)
        val effectiveTopDp = baseTopDp.coerceIn(minTopDp, maxTopDp)
        val effectiveTopPx = (effectiveTopDp * density).roundToInt()

        val scrimParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            }
            gravity = Gravity.TOP or Gravity.START
        }

        val scrim = View(this).apply {
            setBackgroundColor(Color.BLACK)
            alpha = 0f
            setOnClickListener {
                dismissDockAction?.invoke() ?: closeDock()
            }
        }
        scrimView = scrim

        val dockCardCornerPx = dpToPx(26).toFloat()
        val dialog = android.app.Dialog(this, android.R.style.Theme_Translucent_NoTitleBar).apply {
            setCancelable(false)
            setCanceledOnTouchOutside(false)
            setOnKeyListener { _, keyCode, event ->
                if (keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP && !event.isCanceled) {
                    dismissDockAction?.invoke() ?: closeDock()
                    true
                } else {
                    false
                }
            }
        }
        val dockWindow = dialog.window!!
        dockWindow.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        dockWindow.setType(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            }
        )
        dockWindow.setFlags(
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                    WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                    WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED
        )
        dockWindow.setBackgroundDrawable(
            GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dockCardCornerPx
                setColor(Color.TRANSPARENT)
            }
        )
        dockWindow.attributes = dockWindow.attributes.apply {
            width = cardWidthPx
            height = cardHeightPx
            gravity = Gravity.TOP or (if (isRightSide) Gravity.END else Gravity.START)
            x = edgeMarginPx
            y = effectiveTopPx
            format = PixelFormat.TRANSLUCENT
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            dockWindow.setBackgroundBlurRadius(0)
        }
        dockDialog = dialog

        val lifecycleOwner = OverlayLifecycleOwner(
            fallbackOnBackPressed = Runnable {
                dismissDockAction?.invoke() ?: closeDock()
            }
        ).apply { onStart() }
        dockLifecycleOwner = lifecycleOwner

        val rootLayout = DockRootLayout(this, lifecycleOwner.onBackPressedDispatcher).apply {
            isFocusable = true
            isFocusableInTouchMode = true
            outlineProvider = object : android.view.ViewOutlineProvider() {
                override fun getOutline(view: View, outline: android.graphics.Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, dockCardCornerPx)
                }
            }
            clipToOutline = true
        }
        dockRootView = rootLayout

        val decorView = dockWindow.decorView
        decorView.setViewTreeLifecycleOwner(lifecycleOwner)
        decorView.setViewTreeViewModelStoreOwner(lifecycleOwner)
        decorView.setViewTreeSavedStateRegistryOwner(lifecycleOwner)
        decorView.setViewTreeOnBackPressedDispatcherOwner(lifecycleOwner)

        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(decorView) { _, insets ->
            val imeBottom = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.ime()).bottom
            val screenHeightPx = resources.displayMetrics.heightPixels
            val targetY = if (imeBottom > 0) {
                (screenHeightPx - imeBottom - cardHeightPx - dpToPx(12)).coerceIn(dpToPx(24), effectiveTopPx)
            } else {
                effectiveTopPx
            }
            if (dockWindow.attributes.y != targetY && decorView.isAttachedToWindow) {
                dockWindow.attributes = dockWindow.attributes.apply { y = targetY }
            }
            insets
        }

        val composeView = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindowOrReleasedFromPool)
            setViewTreeLifecycleOwner(lifecycleOwner)
            setViewTreeViewModelStoreOwner(lifecycleOwner)
            setViewTreeSavedStateRegistryOwner(lifecycleOwner)
            setViewTreeOnBackPressedDispatcherOwner(lifecycleOwner)

            setContent {
                key(themeRevision.intValue) {
                    val isDark = isDarkTheme()
                    val useDynamic = prefs.getBoolean("dynamic_color", true)
                    val flowColorTheme by settingsRepo.colorTheme.collectAsState()
                    val flowDynamicVariant by settingsRepo.dynamicColorVariant.collectAsState()
                    val flowTypography by settingsRepo.typographyPrefs.collectAsState()
                    val colorTheme = remember(themeRevision.intValue, flowColorTheme) {
                        SettingsRepository.readColorTheme(prefs)
                    }
                    val dynamicColorVariant = remember(themeRevision.intValue, flowDynamicVariant) {
                        SettingsRepository.readDynamicColorVariant(prefs)
                    }
                    val typographyPrefs = remember(themeRevision.intValue, flowTypography) {
                        SettingsRepository.readTypography(prefs)
                    }
                    val flowBlurSettings by settingsRepo.blurSettings.collectAsState()
                    val blurSettings = remember(themeRevision.intValue, flowBlurSettings) {
                        SettingsRepository.readBlurSettings(prefs)
                    }
                    val perfProfile by com.hanan_bhatti.cobalt.core.performance.AdaptivePerformanceEngine.get(this@CobaltSideDockService).profile.collectAsState()
                    val customTabsUriHandler = androidx.compose.runtime.remember(this@CobaltSideDockService, isDark) {
                        object : androidx.compose.ui.platform.UriHandler {
                            override fun openUri(uri: String) {
                                dismissDockAction?.invoke() ?: closeDock()
                                com.hanan_bhatti.cobalt.util.CobaltCustomTabsLauncher.launch(
                                    context = this@CobaltSideDockService,
                                    url = uri,
                                    isDarkTheme = isDark
                                )
                            }
                        }
                    }
                    val localizedServiceContext = remember(themeRevision.intValue) {
                        com.hanan_bhatti.cobalt.util.AppLanguageManager.wrapContext(this@CobaltSideDockService)
                    }
                    val localizedLayoutDir = if (localizedServiceContext.resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL) {
                        androidx.compose.ui.unit.LayoutDirection.Rtl
                    } else {
                        androidx.compose.ui.unit.LayoutDirection.Ltr
                    }
                    CompositionLocalProvider(
                        androidx.compose.ui.platform.LocalContext provides localizedServiceContext,
                        androidx.compose.ui.platform.LocalConfiguration provides localizedServiceContext.resources.configuration,
                        androidx.compose.ui.platform.LocalLayoutDirection provides localizedLayoutDir,
                        LocalOnBackPressedDispatcherOwner provides lifecycleOwner,
                        androidx.compose.ui.platform.LocalUriHandler provides customTabsUriHandler,
                        com.hanan_bhatti.cobalt.ui.components.common.LocalCobaltBlurSettings provides blurSettings,
                        com.hanan_bhatti.cobalt.ui.components.common.LocalPerformanceProfile provides perfProfile
                    ) {
                        CobaltTheme(
                            darkTheme = isDark,
                            dynamicColor = useDynamic,
                            colorTheme = colorTheme,
                            dynamicColorVariant = dynamicColorVariant,
                            typographyPrefs = typographyPrefs
                        ) {
                            val effectiveDockBlur = isBlurSupported && blurSettings.enabled && perfProfile.windowBlurAllowed
                            SideDockContent(
                                side = getEdgePanelSide(),
                                yPercent = getEdgePanelYPercent(),
                                handleCenterYDp = exactHandleCenterYDp,
                                handleHeightDp = getEffectiveHandleHeightDp(),
                                handleThicknessDp = getEdgePanelThickness(),
                                handleOpacity = getEdgePanelOpacity(),
                                animPreset = getAnimPreset(),
                                animStiffness = getAnimStiffness(),
                                animDamping = getAnimDamping(),
                                useBlur = effectiveDockBlur,
                                blurRadius = blurSettings.blurRadiusDp.coerceAtMost(perfProfile.maxBlurRadiusDp.coerceAtLeast(4)),
                                blurOpacity = blurSettings.tintStrength,
                                standaloneCardWindow = true,
                                repository = repository,
                                recentItemsFlow = recentItemsFlow,
                                allFolderEntitiesFlow = folderEntitiesFlow,
                                allItemsFlow = allItemsFlow,
                                dataReadyFlow = dockDataReadyFlow,
                                onRegisterDismiss = { action ->
                                    dismissDockAction = action
                                },
                                externalGestureProgressFlow = gestureProgressFlow,
                                externalGestureReleaseFlow = gestureReleaseFlow,
                                onProgressChanged = { progress ->
                                    val p = progress.coerceIn(0f, 1f)
                                    val useDockBlur = isBlurSupported && blurSettings.enabled && perfProfile.windowBlurAllowed
                                    scrimView?.alpha = p * if (useDockBlur) 0.14f else 0.45f
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && decorView.isAttachedToWindow) {
                                        val effectiveRadiusDp = blurSettings.blurRadiusDp.coerceAtMost(perfProfile.maxBlurRadiusDp.coerceAtLeast(4))
                                        val alphaScale = (0.4f + 0.6f * blurSettings.effectAlpha).coerceIn(0.35f, 1f)
                                        val targetPx = if (useDockBlur) (dpToPx(effectiveRadiusDp) * alphaScale).roundToInt().coerceIn(8, 120) else 0
                                        val blurFrac = ((p - 0.65f) / 0.35f).coerceIn(0f, 1f)
                                        val quantizedPx = if (blurFrac <= 0f) 0 else ((blurFrac * targetPx) / 6f).roundToInt() * 6
                                        if (quantizedPx != lastBlurRadiusPx) {
                                            lastBlurRadiusPx = quantizedPx
                                            try {
                                                dockWindow.setBackgroundBlurRadius(if (useDockBlur) quantizedPx else 0)
                                            } catch (_: Exception) {}
                                        }
                                    }
                                },
                                onClose = {
                                    // Handled via SideDockContent's dismiss animation
                                },
                                onCloseFinished = {
                                    closeDock()
                                },
                                onLaunchOcr = {
                                    dismissDockAction?.invoke() ?: closeDock()
                                    launchOcrCapture()
                                },
                                onCaptureScreenshot = {
                                    dismissDockAction?.invoke() ?: closeDock()
                                    getOrCreateCaptureController().captureScreenshot()
                                },
                                onCaptureScreenRecord = {
                                    dismissDockAction?.invoke() ?: closeDock()
                                    getOrCreateCaptureController().startScreenRecording()
                                },
                                onCaptureAudio = {
                                    dismissDockAction?.invoke() ?: closeDock()
                                    getOrCreateCaptureController().startAudioRecording()
                                },
                                onLaunchLink = {
                                    dismissDockAction?.invoke() ?: closeDock()
                                    launchLinkCapture()
                                },
                                onOpenMainApp = { itemId, destination ->
                                    dismissDockAction?.invoke() ?: closeDock()
                                    openMainApp(itemId, destination)
                                }
                            )
                        }
                    }
                }
            }
        }
        dockComposeView = composeView

        rootLayout.addView(
            composeView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        dialog.setContentView(
            rootLayout,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        dockWindow.setLayout(cardWidthPx, cardHeightPx)
        dockWindow.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        dockWindow.attributes = dockWindow.attributes.apply {
            width = cardWidthPx
            height = cardHeightPx
            gravity = Gravity.TOP or (if (isRightSide) Gravity.END else Gravity.START)
            x = edgeMarginPx
            y = effectiveTopPx
            format = PixelFormat.TRANSLUCENT
        }

        rootLayout.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val dispatcher = v.findOnBackInvokedDispatcher()
                    if (dispatcher != null) {
                        lifecycleOwner.onBackPressedDispatcher.setOnBackInvokedDispatcher(dispatcher)
                    }
                }
                v.requestFocus()
            }
            override fun onViewDetachedFromWindow(v: View) {}
        })

        try {
            windowManager.addView(scrim, scrimParams)
            dialog.show()
            if (BuildConfig.APPLICATION_ID == "com.hanan_bhatti.cobalt.bench") {
                onDockWindowShown?.invoke(dockWindow)
            }
        } catch (e: Exception) {
            com.hanan_bhatti.cobalt.util.SafeLogger.e("CobaltSideDock", "Failed to add dock window: ${e.message}", e)
            closeDock()
        }
    }

    private fun closeDock() {
        isDockExpanded = false
        dockDialog?.let { dialog ->
            try {
                if (dialog.isShowing) dialog.dismiss()
            } catch (_: Exception) {}
            dockDialog = null
        }
        dockRootView = null
        scrimView?.let { view ->
            try {
                windowManager.removeView(view)
            } catch (_: Exception) {}
            scrimView = null
        }
        dockComposeView = null
        dismissDockAction = null
        lastBlurRadiusPx = -1
        dockLifecycleOwner?.onDestroy()
        dockLifecycleOwner = null

        // Restore handle view visibility
        handlePillView?.visibility = View.VISIBLE
        updateSystemGestureExclusions()
    }

    private fun toggleDock() {
        if (isDockExpanded) {
            closeDock()
        } else {
            openDock()
        }
    }

    // ══════════════════════════════════════════════════════════
    // ACTION HANDLERS
    // ══════════════════════════════════════════════════════════

    private fun launchOcrCapture() {
        val intent = Intent(this, OcrCaptureActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        startActivity(intent)
    }

    private fun launchLinkCapture() {
        val intent = Intent(applicationContext, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra("NAVIGATE_TO", "capture")
            putExtra("CAPTURE_TYPE", "link")
        }
        startActivity(intent)
    }

    private fun openMainApp(itemId: String?, destination: String? = null) {
        val intent = Intent(applicationContext, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            if (itemId != null) {
                putExtra("OPEN_ITEM_ID", itemId)
            }
            if (destination != null) {
                putExtra("NAVIGATE_TO", destination)
            }
        }
        startActivity(intent)
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        if (settingsRepo.isFloatingOcrEnabled.value) {
            val restartIntent = Intent(applicationContext, CobaltSideDockService::class.java)
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    startForegroundService(restartIntent)
                } else {
                    startService(restartIntent)
                }
            } catch (e: Exception) {
                com.hanan_bhatti.cobalt.util.SafeLogger.e("CobaltSideDock", "Failed to restart service: ${e.message}", e)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        captureOverlayController?.destroy()
        captureOverlayController = null
        prefs.unregisterOnSharedPreferenceChangeListener(prefsListener)
        serviceScope.cancel()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            try {
                wallpaperColorsListener?.let {
                    (getSystemService(Context.WALLPAPER_SERVICE) as? WallpaperManager)
                        ?.removeOnColorsChangedListener(it as WallpaperManager.OnColorsChangedListener)
                }
            } catch (_: Exception) {}
            wallpaperColorsListener = null
        }

        closeDock()

        handleContainerView?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {}
            handleContainerView = null
            handlePillView = null
        }
    }

    private fun dpToPx(dp: Int): Int {
        return (dp * resources.displayMetrics.density).toInt()
    }

    private fun calculateYPosition(yPercent: Float, heightDp: Int = 100): Int =
        com.hanan_bhatti.cobalt.ui.dock.sideDockHandleOffsetYPx(
            yPercent, resources.displayMetrics.heightPixels, resources.displayMetrics.density,
            resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        )

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_dock_channel),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_dock_channel_description)
            }
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val appIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, appIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.notification_dock_active))
            .setContentText(getString(R.string.notification_dock_body))
            .setSmallIcon(R.drawable.ic_custom_school)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    companion object {
        internal var onDockWindowShown: ((android.view.Window) -> Unit)? = null

        const val ACTION_OPEN_PANEL = "com.hanan_bhatti.cobalt.ACTION_OPEN_PANEL"
        const val ACTION_REFRESH_THEME = "com.hanan_bhatti.cobalt.ACTION_REFRESH_THEME"
        private const val NOTIFICATION_ID = 9283
        private const val CHANNEL_ID = "cobalt_sidedock_service_channel"
    }
}
