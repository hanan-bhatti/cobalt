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

import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.material3.Scaffold
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsCategory
import com.hanan_bhatti.cobalt.ui.screens.ProfileScreen
import com.hanan_bhatti.cobalt.ui.screens.CaptureScreen
import com.hanan_bhatti.cobalt.ui.screens.DetailScreen
import com.hanan_bhatti.cobalt.ui.screens.HomeScreen
import com.hanan_bhatti.cobalt.ui.screens.FoldersScreen
import com.hanan_bhatti.cobalt.ui.theme.CobaltTheme
import com.hanan_bhatti.cobalt.ui.viewmodel.CobaltViewModel
import com.hanan_bhatti.cobalt.ui.components.navigation.CobaltBottomBar
import com.hanan_bhatti.cobalt.ui.components.navigation.CobaltBottomBarItem
import com.hanan_bhatti.cobalt.ui.components.common.ScreenContainer
import com.hanan_bhatti.cobalt.ui.navigation.sharedAxisEnterTransition
import com.hanan_bhatti.cobalt.ui.navigation.sharedAxisExitTransition
import com.hanan_bhatti.cobalt.ui.navigation.sharedAxisPopEnterTransition
import com.hanan_bhatti.cobalt.ui.navigation.sharedAxisPopExitTransition
import com.hanan_bhatti.cobalt.ui.navigation.mainRootEnterTransition
import com.hanan_bhatti.cobalt.ui.navigation.mainRootExitTransition
import com.hanan_bhatti.cobalt.ui.components.common.BlurEffectCache
import com.hanan_bhatti.cobalt.ui.navigation.M3EmphasizedEasing
import com.hanan_bhatti.cobalt.ui.navigation.EmphasizedDecelerateEasing
import com.hanan_bhatti.cobalt.ui.navigation.EmphasizedAccelerateEasing
import com.hanan_bhatti.cobalt.core.performance.DevicePerformance
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import kotlin.math.roundToInt
import com.hanan_bhatti.cobalt.ui.components.common.cobaltHazeSource
import com.hanan_bhatti.cobalt.ui.components.common.rememberCobaltBlurEnabled
import com.hanan_bhatti.cobalt.ui.components.common.LocalPerformanceProfile
import com.hanan_bhatti.cobalt.ui.components.common.adaptiveTween
import dev.chrisbanes.haze.HazeState
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import com.hanan_bhatti.cobalt.ui.components.common.AppFeedbackBanner
import com.hanan_bhatti.cobalt.ui.components.common.DeleteUndoHost
import com.hanan_bhatti.cobalt.ui.components.common.ExpressiveAlertDialog
import com.hanan_bhatti.cobalt.ui.components.common.ExpressiveCrashReportDialog
import com.hanan_bhatti.cobalt.ui.components.common.LanguageSwitchOverlay
import com.hanan_bhatti.cobalt.ui.components.common.LanguageSwitchTransition
import com.hanan_bhatti.cobalt.ui.components.common.LocalCobaltBlurSettings
import com.hanan_bhatti.cobalt.ui.components.common.LocalCobaltHazeState
import com.hanan_bhatti.cobalt.ui.components.common.LocalLanguageSwitchHandler
import com.hanan_bhatti.cobalt.ui.components.common.SurveyBottomSheet
import com.hanan_bhatti.cobalt.ui.components.common.TransitionCoordinator
import com.hanan_bhatti.cobalt.ui.components.common.DETAIL_MOTION_ROUTE
import com.hanan_bhatti.cobalt.ui.components.common.UpdateAvailableBottomSheet
import com.hanan_bhatti.cobalt.ui.components.media.MediaSearchBottomSheet
import com.hanan_bhatti.cobalt.ui.components.navigation.CobaltExpandingFab
import com.hanan_bhatti.cobalt.ui.components.notes.NoteStorageTheme
import com.hanan_bhatti.cobalt.ui.components.notes.TextDocumentImportSheetHost
import com.hanan_bhatti.cobalt.ui.components.settings.BookmarkTransferHost
import com.hanan_bhatti.cobalt.ui.navigation.enterTransition
import com.hanan_bhatti.cobalt.ui.navigation.exitTransition
import com.hanan_bhatti.cobalt.ui.navigation.popEnterTransition
import com.hanan_bhatti.cobalt.ui.navigation.popExitTransition
import com.hanan_bhatti.cobalt.ui.screens.FolderContentsScreen
import com.hanan_bhatti.cobalt.ui.screens.MediaHubScreen
import com.hanan_bhatti.cobalt.ui.screens.SearchScreen
import com.hanan_bhatti.cobalt.ui.screens.info.AboutScreen
import com.hanan_bhatti.cobalt.ui.screens.info.FaqScreen
import com.hanan_bhatti.cobalt.ui.screens.info.FeedbackScreen
import com.hanan_bhatti.cobalt.ui.screens.info.LegalScreen
import com.hanan_bhatti.cobalt.ui.screens.info.ReleaseUpdatesScreen
import com.hanan_bhatti.cobalt.ui.screens.info.SupportScreen
import com.hanan_bhatti.cobalt.ui.screens.notes.NoteMigrationScreen
import com.hanan_bhatti.cobalt.ui.screens.notes.NoteRecoveryScreen
import com.hanan_bhatti.cobalt.ui.screens.notes.NoteTrashScreen
import com.hanan_bhatti.cobalt.ui.screens.screening.PendingTraktChangesScreen
import com.hanan_bhatti.cobalt.ui.screens.screening.ScreeningQuestionScreen
import com.hanan_bhatti.cobalt.ui.screens.screening.ScreeningRecommendationsScreen
import com.hanan_bhatti.cobalt.ui.screens.screening.ScreeningTasteScreen
import com.hanan_bhatti.cobalt.ui.screens.settings.AdaptiveRemindersSettingsScreen
import com.hanan_bhatti.cobalt.ui.screens.settings.AiUsageSettingsScreen
import com.hanan_bhatti.cobalt.ui.screens.settings.ArchiveOrganizationSettingsScreen
import com.hanan_bhatti.cobalt.ui.screens.settings.BackupSettingsScreen
import com.hanan_bhatti.cobalt.ui.screens.settings.BlurSettingsScreen
import com.hanan_bhatti.cobalt.ui.screens.settings.BookmarkTransferSettingsScreen
import com.hanan_bhatti.cobalt.ui.screens.settings.FolioWidgetSettingsScreen
import com.hanan_bhatti.cobalt.ui.screens.settings.MediaSettingsScreen
import com.hanan_bhatti.cobalt.ui.screens.settings.MovieApiKeyScreen
import com.hanan_bhatti.cobalt.ui.screens.settings.PerformanceSettingsScreen
import com.hanan_bhatti.cobalt.ui.screens.settings.ScreeningMorningSettingsScreen
import com.hanan_bhatti.cobalt.ui.screens.settings.ScreeningWidgetSettingsScreen
import com.hanan_bhatti.cobalt.ui.screens.settings.SettingsCategoryDetailScreen
import com.hanan_bhatti.cobalt.ui.screens.settings.SideDockAnimationSettingsScreen
import com.hanan_bhatti.cobalt.ui.screens.settings.SideDockSettingsScreen
import com.hanan_bhatti.cobalt.ui.screens.settings.TextAndFontsSettingsScreen
import com.hanan_bhatti.cobalt.ui.screens.settings.TraktSyncSettingsScreen
import com.hanan_bhatti.cobalt.ui.screens.settings.WidgetGalleryScreen
import com.hanan_bhatti.cobalt.util.PermissionUtils

class MainActivity : androidx.fragment.app.FragmentActivity() {
    internal var onScreenChanged: ((String) -> Unit)? = null
    internal var experimentalPerformanceSettings: (@androidx.compose.runtime.Composable () -> Unit)? = null

    private val viewModel: CobaltViewModel by viewModels()
    private val pendingNavDestination = androidx.compose.runtime.mutableStateOf<String?>(null)
    private val systemLocaleRevision = androidx.compose.runtime.mutableIntStateOf(0)

    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(com.hanan_bhatti.cobalt.util.AppLanguageManager.wrapContext(newBase))
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        systemLocaleRevision.intValue++
    }

    override fun onResume() {
        super.onResume()
        requestHighRefreshRate()
        viewModel.settingsRepository.syncAppLanguageFromSystem()
        lifecycleScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            if (com.hanan_bhatti.cobalt.notes.StartupCrashGuard.shouldPause(this@MainActivity) || com.hanan_bhatti.cobalt.notes.NoteMigrationManager.shouldPauseBackground(this@MainActivity)) return@launch
            val auth = com.hanan_bhatti.cobalt.data.remote.trakt.TraktAuthManager.getInstance(this@MainActivity)
            val prefs = getSharedPreferences("cobalt_prefs", MODE_PRIVATE)
            val now = System.currentTimeMillis()
            if (auth.hasValidToken() && now - prefs.getLong("trakt_foreground_check", 0L) >= 60_000L) {
                prefs.edit().putLong("trakt_foreground_check", now).apply()
                runCatching { com.hanan_bhatti.cobalt.util.TraktSyncWorker.enqueueOneTimeSync(this@MainActivity, keepExisting = true) }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun requestHighRefreshRate() {
        val currentDisplay = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            display ?: return
        } else {
            windowManager.defaultDisplay
        }
        val currentMode = currentDisplay.mode
        val preferredRate = currentDisplay.supportedModes.asSequence()
            .filter { it.physicalWidth == currentMode.physicalWidth && it.physicalHeight == currentMode.physicalHeight }
            .maxOfOrNull { it.refreshRate } ?: return
        val attributes = window.attributes
        if (preferredRate > 60f && attributes.preferredRefreshRate != preferredRate) {
            attributes.preferredRefreshRate = preferredRate
            window.attributes = attributes
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (getSharedPreferences("cobalt_settings", MODE_PRIVATE).getBoolean("hide_recents", false)) {
            window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        }
        enableEdgeToEdge()
        if (com.hanan_bhatti.cobalt.notes.StartupCrashGuard.isSafeMode) {
            showRecovery()
            return
        }
        startNormalApp()
        lifecycleScope.launch {
            val needed = try {
                com.hanan_bhatti.cobalt.notes.NoteMigrationManager.needsStartupMigration(applicationContext)
            } catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
            catch (_: Exception) {
                false
            }
            if (needed) {
                setContent {
                    com.hanan_bhatti.cobalt.ui.components.notes.NoteStorageTheme {
                        com.hanan_bhatti.cobalt.ui.screens.notes.NoteMigrationScreen(
                            startup = true,
                            onDone = { startAppropriateApp() },
                            onBack = { finish() }
                        )
                    }
                }
            } else {
                try { com.hanan_bhatti.cobalt.notes.NoteReconciliation.run(applicationContext) }
                catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
                catch (_: Exception) { /* Recovery remains available; do not turn a check failure into a crash loop. */ }
            }
        }
    }

    private fun showRecovery() {
        setContent {
            com.hanan_bhatti.cobalt.ui.components.notes.NoteStorageTheme {
                com.hanan_bhatti.cobalt.ui.screens.notes.NoteRecoveryScreen(onExitSafeMode = {
                    com.hanan_bhatti.cobalt.notes.StartupCrashGuard.leaveSafeMode()
                    recreate()
                })
            }
        }
    }

    private fun startAppropriateApp() {
        if (com.hanan_bhatti.cobalt.notes.StartupCrashGuard.isSafeMode) showRecovery() else startNormalApp()
    }

    private fun startNormalApp() {
        lifecycleScope.launch {
            kotlinx.coroutines.flow.combine(
                viewModel.settingsRepository.hideRecents,
                viewModel.lockState
            ) { hidden, lock -> hidden || lock.isAppLocked || lock.fullAppLockEnabled }
                .collect { secure ->
                    if (secure) window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
                    else window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
                }
        }
        pendingNavDestination.value = intent?.getStringExtra("NAVIGATE_TO")?.takeUnless { it == "capture" }

        // Force widget update on app start to overcome OEM background restrictions
        com.hanan_bhatti.cobalt.widget.WidgetUpdater.update(applicationContext)

        // Auto-start Cobalt SideDock service if enabled and allowed
        val settingsRepo = com.hanan_bhatti.cobalt.data.repository.SettingsRepository(applicationContext)
        if (settingsRepo.isFloatingOcrEnabled.value && com.hanan_bhatti.cobalt.util.PermissionUtils.hasOverlayPermission(applicationContext)) {
            val serviceIntent = Intent(applicationContext, CobaltSideDockService::class.java)
            try {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                    startForegroundService(serviceIntent)
                } else {
                    startService(serviceIntent)
                }
            } catch (e: Exception) {
                com.hanan_bhatti.cobalt.util.SafeLogger.e("Cobalt", "Failed to start Cobalt SideDock service: ${e.message}", e)
            }
        }

        // Hold initial frame briefly while Room finishes its cold-start read so Home renders directly with saved notes.
        val rootContentView = findViewById<android.view.View>(android.R.id.content)
        if (rootContentView != null && viewModel.isInitialLoading.value) {
            val gateStartedAt = android.os.SystemClock.elapsedRealtime()
            rootContentView.viewTreeObserver.addOnPreDrawListener(
                object : android.view.ViewTreeObserver.OnPreDrawListener {
                    override fun onPreDraw(): Boolean {
                        val timedOut = android.os.SystemClock.elapsedRealtime() - gateStartedAt >= 550L
                        if (!viewModel.isInitialLoading.value || timedOut) {
                            if (rootContentView.viewTreeObserver.isAlive) {
                                rootContentView.viewTreeObserver.removeOnPreDrawListener(this)
                            }
                            return true
                        }
                        return false
                    }
                }
            )
        }

        // Handle shared intent if starting via share-sheet capture
        handleIntent(intent)

        @OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
        setContent {
            val themeMode by viewModel.settingsRepository.themeMode.collectAsState()
            val dynamicColorEnabled by viewModel.settingsRepository.dynamicColor.collectAsState()
            val colorTheme by viewModel.settingsRepository.colorTheme.collectAsState()
            val dynamicColorVariant by viewModel.settingsRepository.dynamicColorVariant.collectAsState()
            val typographyPrefs by viewModel.typographyPrefs.collectAsState()
            val blurSettings by viewModel.blurSettings.collectAsState()
            val performanceProfile by viewModel.performanceProfile.collectAsState()
            val isDarkTheme = when (themeMode) {
                "Dark" -> true
                "Light" -> false
                else -> isSystemInDarkTheme()
            }

            val view = androidx.compose.ui.platform.LocalView.current
            if (!view.isInEditMode) {
                androidx.compose.runtime.SideEffect {
                    val window = (view.context as android.app.Activity).window
                    androidx.core.view.WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !isDarkTheme
                }
            }
            CobaltTheme(
                darkTheme = isDarkTheme,
                dynamicColor = dynamicColorEnabled,
                colorTheme = colorTheme,
                dynamicColorVariant = dynamicColorVariant,
                typographyPrefs = typographyPrefs
            ) {
                val baseContext = androidx.compose.ui.platform.LocalContext.current
                val appLanguage by viewModel.settingsRepository.appLanguage.collectAsState()
                val localizedContext = remember(appLanguage, systemLocaleRevision.intValue, baseContext) {
                    com.hanan_bhatti.cobalt.util.AppLanguageManager.wrapContextPreservingBase(baseContext, appLanguage)
                }
                val localizedConfiguration = localizedContext.resources.configuration
                val localizedLayoutDirection = if (localizedConfiguration.layoutDirection == android.view.View.LAYOUT_DIRECTION_RTL) {
                    androidx.compose.ui.unit.LayoutDirection.Rtl
                } else {
                    androidx.compose.ui.unit.LayoutDirection.Ltr
                }
                var languageTransition by remember {
                    mutableStateOf<com.hanan_bhatti.cobalt.ui.components.common.LanguageSwitchTransition?>(null)
                }
                var languageVeilTarget by remember { mutableStateOf(0f) }
                val triggerLanguageSwitch: (String) -> Unit = remember(appLanguage, baseContext) {
                    handler@{ targetKey ->
                        if (languageTransition != null || targetKey == appLanguage) return@handler
                        val (fromCode, _) = com.hanan_bhatti.cobalt.util.AppLanguageManager.previewTarget(baseContext, appLanguage)
                        val (toCode, toNativeName) = com.hanan_bhatti.cobalt.util.AppLanguageManager.previewTarget(baseContext, targetKey)
                        languageTransition = com.hanan_bhatti.cobalt.ui.components.common.LanguageSwitchTransition(
                            requestId = android.os.SystemClock.elapsedRealtime(),
                            targetKey = targetKey,
                            fromCode = fromCode,
                            toCode = toCode,
                            toNativeName = toNativeName,
                        )
                    }
                }
                val context = localizedContext
                val customTabsUriHandler = remember(context, isDarkTheme) {
                    object : androidx.compose.ui.platform.UriHandler {
                        override fun openUri(uri: String) {
                            com.hanan_bhatti.cobalt.util.CobaltCustomTabsLauncher.launch(
                                context = context,
                                url = uri,
                                isDarkTheme = isDarkTheme
                            )
                        }
                    }
                }
                val hazeState = remember { HazeState() }
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.ui.platform.LocalContext provides localizedContext,
                    androidx.compose.ui.platform.LocalConfiguration provides localizedConfiguration,
                    androidx.compose.ui.platform.LocalLayoutDirection provides localizedLayoutDirection,
                    com.hanan_bhatti.cobalt.ui.components.common.LocalLanguageSwitchHandler provides triggerLanguageSwitch,
                    androidx.compose.ui.platform.LocalUriHandler provides customTabsUriHandler,
                    com.hanan_bhatti.cobalt.ui.components.common.LocalCobaltBlurSettings provides blurSettings,
                    com.hanan_bhatti.cobalt.ui.components.common.LocalCobaltHazeState provides hazeState,
                    com.hanan_bhatti.cobalt.ui.components.common.LocalPerformanceProfile provides performanceProfile
                ) {
                    val navController = rememberNavController()
                    com.hanan_bhatti.cobalt.ui.components.notes.TextDocumentImportSheetHost(viewModel)
                    com.hanan_bhatti.cobalt.ui.components.settings.BookmarkTransferHost(viewModel)
                    val activeCaptureItem by viewModel.activeCaptureItem.collectAsState()
                    val activeDetailItemId by remember(viewModel) {
                        viewModel.activeDetailItem.map { it?.id }
                    }.collectAsState(initial = viewModel.activeDetailItem.value?.id)
                    val availableUpdate by viewModel.availableUpdate.collectAsState()
                    var pendingCrashReport by remember { mutableStateOf(com.hanan_bhatti.cobalt.util.LocalCrashReporter.getPendingCrashReport(context)) }

                BackHandler(enabled = activeCaptureItem != null) {
                    viewModel.cancelCapture()
                }

                val navDest by pendingNavDestination
                LaunchedEffect(navDest) {
                    val dest = navDest
                    if (!dest.isNullOrBlank()) {
                        // On a cold start the navigation graph is attached by NavHost after
                        // this effect launches. Keep the request until that graph is ready.
                        navController.currentBackStackEntryFlow.first()
                        try {
                            navController.navigate(dest) {
                                launchSingleTop = true
                            }
                        } catch (_: Exception) {}
                        if (pendingNavDestination.value == dest) pendingNavDestination.value = null
                    }
                }

                if (pendingCrashReport != null) {
                    com.hanan_bhatti.cobalt.ui.components.common.ExpressiveCrashReportDialog(
                        crashReportText = pendingCrashReport!!,
                        onDismiss = {
                            com.hanan_bhatti.cobalt.util.LocalCrashReporter.clearCrashReport(context)
                            pendingCrashReport = null
                        },
                        onSendEmail = {
                            com.hanan_bhatti.cobalt.util.LocalCrashReporter.sendCrashReportEmail(context, pendingCrashReport!!)
                            com.hanan_bhatti.cobalt.util.LocalCrashReporter.clearCrashReport(context)
                            pendingCrashReport = null
                        }
                    )
                }

                if (availableUpdate != null) {
                    val update = availableUpdate!!
                    com.hanan_bhatti.cobalt.ui.components.common.UpdateAvailableBottomSheet(
                        versionName = update.latestVersionName,
                        releaseName = update.releaseName,
                        releaseDate = update.releaseDate,
                        releaseNotesMarkdown = update.releaseNotes,
                        apkAssets = update.apkAssets,
                        releaseUrl = update.releaseUrl,
                        apkSizeBytes = update.apkSizeBytes,
                        onDismissRequest = { viewModel.dismissUpdateBanner() },
                        onDownloadOpened = { viewModel.dismissUpdateBanner() },
                        onViewChangelogClick = {
                            viewModel.dismissUpdateBanner()
                            navController.navigate("release_updates")
                        }
                    )
                }

                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = navBackStackEntry?.destination?.route
                if (BuildConfig.APPLICATION_ID == "com.hanan_bhatti.cobalt.bench") {
                    androidx.compose.runtime.SideEffect {
                        onScreenChanged?.invoke(if (activeCaptureItem != null) "editor" else currentRoute ?: "startup")
                    }
                }

                androidx.compose.runtime.DisposableEffect(navController) {
                    val listener = androidx.navigation.NavController.OnDestinationChangedListener { _, destination, arguments ->
                        val route = destination.route ?: return@OnDestinationChangedListener
                        viewModel.dismissUndoForNavigation()
                        if (!route.startsWith("detail") && viewModel.activeDetailItem.value != null) {
                            viewModel.closeDetailItem()
                        }
                        TransitionCoordinator.updateNavigation(route, arguments?.getString("itemId"))
                    }
                    navController.addOnDestinationChangedListener(listener)
                    onDispose {
                        navController.removeOnDestinationChangedListener(listener)
                    }
                }

                LaunchedEffect(activeCaptureItem) {
                    if (activeCaptureItem != null) {
                    }
                }

                LaunchedEffect(activeDetailItemId) {
                    val itemId = activeDetailItemId
                    if (itemId != null) {
                        if (navController.currentDestination?.route?.startsWith("detail") != true) {
                            navController.navigate("detail/$itemId")
                        }
                    }
                }

                val blurEffectCache = remember { BlurEffectCache() }
                val forceDisableBlur by viewModel.forceDisableBlur.collectAsState()
                val useBlur = rememberCobaltBlurEnabled(blurSettings) && !forceDisableBlur
                val density = LocalDensity.current.density
                val isSelectionMode by viewModel.isSelectionMode.collectAsState()
                val configuration = androidx.compose.ui.platform.LocalConfiguration.current
                val compactFabMenu = configuration.screenHeightDp < 340 || configuration.screenWidthDp < 300
                var isFabExpanded by remember(currentRoute, isSelectionMode, activeCaptureItem?.id, activeDetailItemId, compactFabMenu) {
                    mutableStateOf(false)
                }
                val blurForRadialFab = isFabExpanded && !compactFabMenu && blurSettings.dialogBackdropBlurEnabled

                LaunchedEffect(activeCaptureItem?.id) { viewModel.dismissUndoForNavigation() }

                val captureBlurFraction by animateFloatAsState(
                    targetValue = if (activeCaptureItem != null) 1f else 0f,
                    animationSpec = performanceProfile.adaptiveTween(durationMillis = 350, easing = M3EmphasizedEasing),
                    label = "captureBlurFraction"
                )
                val languageVeilFraction by animateFloatAsState(
                    targetValue = languageVeilTarget,
                    animationSpec = performanceProfile.adaptiveTween(durationMillis = 300, easing = M3EmphasizedEasing),
                    label = "languageVeilFraction"
                )

                Scaffold(
                    contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
                    modifier = if (BuildConfig.APPLICATION_ID == "com.hanan_bhatti.cobalt.bench") {
                        Modifier.fillMaxSize().semantics { testTagsAsResourceId = true }
                    } else Modifier.fillMaxSize()
                ) { innerPadding ->
                    Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                        @OptIn(ExperimentalSharedTransitionApi::class)
                        SharedTransitionLayout {
                            Surface(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        val activeFraction = maxOf(captureBlurFraction, languageVeilFraction)
                                        if (activeFraction > 0.001f) {
                                            val scale = 1f - (activeFraction * 0.05f)
                                            scaleX = scale
                                            scaleY = scale
                                            clip = true
                                            shape = RoundedCornerShape((activeFraction * 28f).dp)
                                        }
                                        if (useBlur && (blurForRadialFab || performanceProfile.allowAnimatedScreenBlur)) {
                                            val maxRadiusPx = (performanceProfile.maxBlurRadiusDp * 2).coerceIn(20, 80).toFloat()
                                            val radiusPx = if (blurForRadialFab) {
                                                (blurSettings.blurRadiusDp * 2).coerceIn(20, 80).toFloat().coerceAtMost(maxRadiusPx)
                                            } else {
                                                (activeFraction * 24f * density).coerceAtMost(maxRadiusPx)
                                            }
                                            if (radiusPx > 0.5f) {
                                                renderEffect = blurEffectCache.get(radiusPx)
                                            }
                                        }
                                    }
                            ) {
                                 // Standard Home and Authentication navigation flow
                                     NavHost(
                                     navController = navController,
                                     startDestination = "home",
                                     enterTransition = {
                                         val tier = performanceProfile.motionTier
                                         if (targetState.destination.route?.startsWith("detail") == true) {
                                             val targetId = targetState.arguments?.getString("itemId")
                                             val mentionOrigin = com.hanan_bhatti.cobalt.ui.components.common.TransitionCoordinator
                                                 .resolveOriginForEnter(targetState.id, targetId)
                                             when (tier) {
                                                 com.hanan_bhatti.cobalt.core.performance.MotionTier.MINIMAL -> androidx.compose.animation.EnterTransition.None
                                                 com.hanan_bhatti.cobalt.core.performance.MotionTier.REDUCED -> fadeIn(tween(durationMillis = 140, easing = LinearEasing))
                                                 else -> if (mentionOrigin != null) {
                                                     scaleIn(
                                                         initialScale = 0.86f,
                                                         transformOrigin = mentionOrigin,
                                                         animationSpec = tween(durationMillis = 270, easing = EmphasizedDecelerateEasing)
                                                     ) + fadeIn(tween(durationMillis = 190, easing = FastOutSlowInEasing))
                                                 } else {
                                                     fadeIn(tween(durationMillis = 260, easing = FastOutSlowInEasing))
                                                 }
                                             }
                                         } else {
                                             mainRootEnterTransition(
                                                 fromRoute = initialState.destination.route,
                                                 toRoute = targetState.destination.route,
                                                 fallback = sharedAxisEnterTransition(tier),
                                                 motionTier = tier
                                             )
                                         }
                                     },
                                     exitTransition = {
                                         val tier = performanceProfile.motionTier
                                         if (targetState.destination.route?.startsWith("detail") == true) {
                                             when (tier) {
                                                 com.hanan_bhatti.cobalt.core.performance.MotionTier.MINIMAL -> androidx.compose.animation.ExitTransition.None
                                                 com.hanan_bhatti.cobalt.core.performance.MotionTier.REDUCED -> fadeOut(tween(durationMillis = 100, easing = LinearEasing))
                                                 else -> fadeOut(tween(durationMillis = 240, delayMillis = 50, easing = FastOutSlowInEasing))
                                             }
                                         } else {
                                             mainRootExitTransition(
                                                 fromRoute = initialState.destination.route,
                                                 toRoute = targetState.destination.route,
                                                 fallback = sharedAxisExitTransition(tier),
                                                 motionTier = tier
                                             )
                                         }
                                     },
                                     popEnterTransition = {
                                         val tier = performanceProfile.motionTier
                                         if (initialState.destination.route?.startsWith("detail") == true) {
                                             when (tier) {
                                                 com.hanan_bhatti.cobalt.core.performance.MotionTier.MINIMAL -> androidx.compose.animation.EnterTransition.None
                                                 com.hanan_bhatti.cobalt.core.performance.MotionTier.REDUCED -> fadeIn(tween(durationMillis = 140, easing = LinearEasing))
                                                 else -> fadeIn(tween(durationMillis = 220, easing = FastOutSlowInEasing))
                                             }
                                         } else {
                                             mainRootEnterTransition(
                                                 fromRoute = initialState.destination.route,
                                                 toRoute = targetState.destination.route,
                                                 fallback = sharedAxisPopEnterTransition(tier),
                                                 motionTier = tier
                                             )
                                         }
                                     },
                                     popExitTransition = {
                                         val tier = performanceProfile.motionTier
                                         if (initialState.destination.route?.startsWith("detail") == true) {
                                             val mentionOrigin = com.hanan_bhatti.cobalt.ui.components.common.TransitionCoordinator
                                                 .peekOriginForExit(initialState.id)
                                             when (tier) {
                                                 com.hanan_bhatti.cobalt.core.performance.MotionTier.MINIMAL -> androidx.compose.animation.ExitTransition.None
                                                 com.hanan_bhatti.cobalt.core.performance.MotionTier.REDUCED -> fadeOut(tween(durationMillis = 110, easing = LinearEasing))
                                                 else -> if (mentionOrigin != null) {
                                                     scaleOut(
                                                         targetScale = 0.86f,
                                                         transformOrigin = mentionOrigin,
                                                         animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
                                                     ) + fadeOut(tween(durationMillis = 170, delayMillis = 40, easing = LinearEasing))
                                                 } else {
                                                     fadeOut(tween(durationMillis = 240, easing = FastOutSlowInEasing))
                                                 }
                                             }
                                         } else {
                                             mainRootExitTransition(
                                                 fromRoute = initialState.destination.route,
                                                 toRoute = targetState.destination.route,
                                                 fallback = sharedAxisPopExitTransition(tier),
                                                 motionTier = tier
                                             )
                                         }
                                     }
                                 ) {
                                    composable("home") {
                                        ScreenContainer(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            HomeScreen(
                                                onNavigateToSearch = { navController.navigate("search") },
                                                viewModel = viewModel,
                                                onNavigateToProfile = { navController.navigate("profile") },
                                                onNavigateToMediaHub = { navController.navigate("media_hub") },
                                                onNavigateToBackup = { navController.navigate("backup_restore") },
                                                onNavigateToBookmarkImport = { navController.navigate("import_export") },
                                                hazeState = hazeState,
                                                sharedTransitionScope = this@SharedTransitionLayout,
                                                animatedVisibilityScope = this@composable,
                                                onItemClick = { item ->
                                                    viewModel.showDetailItem(item)
                                                    navController.navigate("detail/${item.id}")
                                                }
                                            )
                                        }
                                    }
                                    composable("search") {
                                        ScreenContainer(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            Box(modifier = Modifier.fillMaxSize().cobaltHazeSource(hazeState, enabled = useBlur).background(MaterialTheme.colorScheme.background)) {
                                                com.hanan_bhatti.cobalt.ui.screens.SearchScreen(
                                                    viewModel = viewModel,
                                                    onNavigateBack = { navController.popBackStack() },
                                                    onItemClick = { item ->
                                                        viewModel.showDetailItem(item)
                                                        navController.navigate("detail/${item.id}")
                                                    }
                                                )
                                            }
                                        }
                                    }
                                    composable("folders") {
                                        ScreenContainer(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            FoldersScreen(
                                                viewModel = viewModel,
                                                hazeState = hazeState,
                                                sharedTransitionScope = this@SharedTransitionLayout,
                                                animatedVisibilityScope = this@composable,
                                                onOpenFolder = { folderName ->
                                                    navController.navigate("folder/${android.net.Uri.encode(folderName)}")
                                                },
                                                onItemClick = { item ->
                                                    viewModel.showDetailItem(item)
                                                    navController.navigate("detail/${item.id}")
                                                }
                                            )
                                        }
                                    }
                                    composable(
                                        route = "folder/{folderName}",
                                        arguments = listOf(navArgument("folderName") { type = NavType.StringType })
                                    ) { backStackEntry ->
                                        val folderName = backStackEntry.arguments?.getString("folderName")?.let { android.net.Uri.decode(it) } ?: ""
                                        ScreenContainer(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.hanan_bhatti.cobalt.ui.screens.FolderContentsScreen(
                                                folderName = folderName,
                                                viewModel = viewModel,
                                                onBack = { navController.popBackStack() },
                                                hazeState = hazeState,
                                                onItemClick = { item ->
                                                    viewModel.showDetailItem(item)
                                                    navController.navigate("detail/${item.id}")
                                                },
                                                sharedTransitionScope = this@SharedTransitionLayout,
                                                animatedVisibilityScope = this@composable
                                            )
                                        }
                                    }
                                    composable("profile") {
                                        ScreenContainer(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            Box(modifier = Modifier.fillMaxSize().cobaltHazeSource(hazeState, enabled = useBlur).background(MaterialTheme.colorScheme.background)) {
                                                ProfileScreen(
                                                    viewModel = viewModel,
                                                    onNavigateBack = { navController.popBackStack() },
                                                    onNavigateToLegal = { navController.navigate(it) },
                                                onNavigateToSettings = { navController.navigate("settings") },
                                                onNavigateToMovieApiKey = { navController.navigate("movie_api_key") },
                                                onNavigateToTraktSync = { navController.navigate("trakt_sync_settings") },
                                                onNavigateToCategory = { category ->
                                                    viewModel.setFolderFilter(category)
                                                    navController.navigate("home") {
                                                        popUpTo("home") { inclusive = false }
                                                    }
                                                },
                                                onNavigateToPreferences = { category ->
                                                    val route = when (category) {
                                                        SettingsCategory.ORGANIZATION -> "archive_organization_settings"
                                                        SettingsCategory.REMINDERS -> "adaptive_reminders_settings"
                                                        SettingsCategory.WIDGETS -> "widget_settings"
                                                        SettingsCategory.FLOATING_DOCK -> "edge_panel_settings"
                                                        else -> "settings_category/${category.name}"
                                                    }
                                                    navController.navigate(route)
                                                },
                                                onNavigateToWidgets = { navController.navigate("widgets") },
                                                onNavigateToSideDock = { navController.navigate("edge_panel_settings") },
                                                showBackButton = false
                                                )
                                            }
                                        }
                                    }
                                    composable("backup_restore") {
                                        ScreenContainer(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.hanan_bhatti.cobalt.ui.screens.settings.BackupSettingsScreen(viewModel) { navController.popBackStack() }
                                        }
                                    }
                                    composable("import_export") {
                                        ScreenContainer(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.hanan_bhatti.cobalt.ui.screens.settings.BookmarkTransferSettingsScreen(viewModel) { navController.popBackStack() }
                                        }
                                    }
                                    composable("trash") {
                                        ScreenContainer(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            val trashContext = androidx.compose.ui.platform.LocalContext.current
                                            val trashManager = androidx.compose.runtime.remember(trashContext) { com.hanan_bhatti.cobalt.notes.TrashManager(trashContext) }
                                            com.hanan_bhatti.cobalt.ui.screens.notes.NoteTrashScreen(trashManager, onBack = { navController.popBackStack() })
                                        }
                                    }
                                    composable("settings") {
                                        ScreenContainer(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            ProfileScreen(
                                                viewModel = viewModel,
                                                onNavigateBack = { navController.popBackStack() },
                                                onNavigateToLegal = { navController.navigate(it) },
                                                onNavigateToSettings = { navController.navigate("settings") },
                                                onNavigateToMovieApiKey = { navController.navigate("movie_api_key") },
                                                onNavigateToTraktSync = { navController.navigate("trakt_sync_settings") },
                                                onNavigateToCategory = { category ->
                                                    viewModel.setFolderFilter(category)
                                                    navController.navigate("home") {
                                                        popUpTo("home") { inclusive = false }
                                                    }
                                                },
                                                onNavigateToPreferences = { category ->
                                                    val route = when (category) {
                                                        SettingsCategory.ORGANIZATION -> "archive_organization_settings"
                                                        SettingsCategory.REMINDERS -> "adaptive_reminders_settings"
                                                        SettingsCategory.WIDGETS -> "widget_settings"
                                                        SettingsCategory.FLOATING_DOCK -> "edge_panel_settings"
                                                        else -> "settings_category/${category.name}"
                                                    }
                                                    navController.navigate(route)
                                                },
                                                onNavigateToWidgets = { navController.navigate("widgets") },
                                                onNavigateToSideDock = { navController.navigate("edge_panel_settings") },
                                                showBackButton = true
                                            )
                                        }
                                    }
                                    composable(
                                        route = "settings_category/{categoryId}",
                                        arguments = listOf(
                                            navArgument("categoryId") { type = NavType.StringType }
                                        )
                                    ) { backStackEntry ->
                                        val categoryId = backStackEntry.arguments?.getString("categoryId")
                                        val category = SettingsCategory.entries.find { it.name == categoryId } ?: SettingsCategory.APPEARANCE
                                        ScreenContainer(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.hanan_bhatti.cobalt.ui.screens.settings.SettingsCategoryDetailScreen(
                                                category = category,
                                                viewModel = viewModel,
                                                onNavigateBack = { navController.popBackStack() },
                                                onNavigateToEdgePanelSettings = { navController.navigate("edge_panel_settings") },
                                                onNavigateToWidgetSettings = { navController.navigate("widget_settings") },
                                                onNavigateToScreeningWidgetSettings = { navController.navigate("screening_widget_settings") },
                                                onNavigateToEdgeAnimSettings = { navController.navigate("edge_anim_settings") },
                                                onNavigateToGeminiUsage = { navController.navigate("gemini_usage") },
                                                onNavigateToArchiveSettings = { navController.navigate("archive_organization_settings") },
                                                onNavigateToRemindersSettings = { navController.navigate("adaptive_reminders_settings") },
                                                onNavigateToTextFontsSettings = { navController.navigate("text_fonts_settings") },
                                                onNavigateToBlurSettings = { navController.navigate("blur_settings") },
                                                onNavigateToPerformanceSettings = { navController.navigate("performance_settings") }
                                            )
                                        }
                                    }
                                    composable("text_fonts_settings") {
                                        ScreenContainer(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.hanan_bhatti.cobalt.ui.screens.settings.TextAndFontsSettingsScreen(
                                                viewModel = viewModel,
                                                onNavigateBack = { navController.popBackStack() }
                                            )
                                        }
                                    }
                                    composable("blur_settings") {
                                        ScreenContainer(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.hanan_bhatti.cobalt.ui.screens.settings.BlurSettingsScreen(
                                                viewModel = viewModel,
                                                onNavigateBack = { navController.popBackStack() },
                                                onNavigateToPerformanceSettings = { navController.navigate("performance_settings") }
                                            )
                                        }
                                    }
                                    composable("performance_settings") {
                                        ScreenContainer(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.hanan_bhatti.cobalt.ui.screens.settings.PerformanceSettingsScreen(
                                                viewModel = viewModel,
                                                onNavigateBack = { navController.popBackStack() },
                                                experimentalSettings = experimentalPerformanceSettings
                                            )
                                        }
                                    }
                                    composable("gemini_usage") {
                                        ScreenContainer(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.hanan_bhatti.cobalt.ui.screens.settings.AiUsageSettingsScreen(
                                                onBack = { navController.popBackStack() }
                                            )
                                        }
                                    }
                                    composable("archive_organization_settings") {
                                        ScreenContainer(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.hanan_bhatti.cobalt.ui.screens.settings.ArchiveOrganizationSettingsScreen(
                                                viewModel = viewModel,
                                                onNavigateBack = { navController.popBackStack() }
                                            )
                                        }
                                    }
                                    composable("screening_recommendations?itemId={itemId}&source={source}", arguments = listOf(
                                        navArgument("itemId") { type = NavType.StringType; nullable = true; defaultValue = null },
                                        navArgument("source") { type = NavType.StringType; defaultValue = "ALL" }
                                    )) { entry ->
                                        ScreenContainer(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.hanan_bhatti.cobalt.ui.screens.screening.ScreeningRecommendationsScreen(
                                                viewModel = viewModel,
                                                onNavigateBack = { navController.popBackStack() },
                                                initialItemId = entry.arguments?.getString("itemId")?.takeIf { it.isNotBlank() },
                                                source = runCatching { com.hanan_bhatti.cobalt.widget.ScreeningSource.valueOf(entry.arguments?.getString("source").orEmpty()) }.getOrDefault(com.hanan_bhatti.cobalt.widget.ScreeningSource.ALL),
                                                onTaste = { itemId, source -> navController.navigate("screening_taste?itemId=${android.net.Uri.encode(itemId.orEmpty())}&source=${source.name}") },
                                                onMorningCheckIn = { navController.navigate("screening_morning_settings") },
                                                onWidgetSetup = { navController.navigate("screening_widget_settings") },
                                                onOpenMedia = {
                                                    navController.navigate("media_hub") {
                                                        popUpTo("home") { saveState = true }
                                                        launchSingleTop = true
                                                        restoreState = true
                                                    }
                                                }
                                            )
                                        }
                                    }
                                    composable("screening_taste?itemId={itemId}&source={source}", arguments = listOf(
                                        navArgument("itemId") { type = NavType.StringType; nullable = true; defaultValue = null },
                                        navArgument("source") { type = NavType.StringType; defaultValue = "ALL" }
                                    )) { entry ->
                                        ScreenContainer(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.hanan_bhatti.cobalt.ui.screens.screening.ScreeningTasteScreen(
                                                viewModel = viewModel,
                                                onNavigateBack = { navController.popBackStack() },
                                                initialItemId = entry.arguments?.getString("itemId")?.takeIf { it.isNotBlank() },
                                                source = runCatching { com.hanan_bhatti.cobalt.widget.ScreeningSource.valueOf(entry.arguments?.getString("source").orEmpty()) }.getOrDefault(com.hanan_bhatti.cobalt.widget.ScreeningSource.ALL),
                                                onBrowsePicks = { itemId, source ->
                                                    navController.navigate("screening_recommendations?itemId=${android.net.Uri.encode(itemId.orEmpty())}&source=${source.name}") {
                                                        launchSingleTop = true
                                                    }
                                                },
                                                onOpenMedia = {
                                                    navController.navigate("media_hub") {
                                                        popUpTo("home") { saveState = true }
                                                        launchSingleTop = true
                                                        restoreState = true
                                                    }
                                                }
                                            )
                                        }
                                    }
                                    composable("screening_morning_settings") {
                                        ScreenContainer(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.hanan_bhatti.cobalt.ui.screens.settings.ScreeningMorningSettingsScreen(
                                                onNavigateBack = { navController.popBackStack() },
                                                onBrowsePicks = {
                                                    navController.navigate("screening_recommendations") { launchSingleTop = true }
                                                },
                                                onTaste = {
                                                    navController.navigate("screening_taste") { launchSingleTop = true }
                                                }
                                            )
                                        }
                                    }
                                    composable("screening_feedback/{token}") { entry ->
                                        ScreenContainer(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.hanan_bhatti.cobalt.ui.screens.screening.ScreeningQuestionScreen(
                                                token = entry.arguments?.getString("token").orEmpty(),
                                                viewModel = viewModel,
                                                onNavigateBack = { navController.popBackStack() },
                                                onBrowsePicks = { itemId ->
                                                    navController.navigate("screening_recommendations?itemId=${android.net.Uri.encode(itemId.orEmpty())}") {
                                                        launchSingleTop = true
                                                    }
                                                },
                                                onMorningCheckIn = { navController.navigate("screening_morning_settings") },
                                                onOpenMedia = {
                                                    navController.navigate("media_hub") {
                                                        popUpTo("home") { saveState = true }
                                                        launchSingleTop = true
                                                        restoreState = true
                                                    }
                                                }
                                            )
                                        }
                                    }
                                    composable("adaptive_reminders_settings") {
                                        ScreenContainer(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.hanan_bhatti.cobalt.ui.screens.settings.AdaptiveRemindersSettingsScreen(
                                                viewModel = viewModel,
                                                onScreening = { navController.navigate("screening_recommendations") },
                                                onMorningCheckIn = { navController.navigate("screening_morning_settings") },
                                                onTaste = { navController.navigate("screening_taste") },
                                                onNavigateBack = { navController.popBackStack() }
                                            )
                                        }
                                    }

                                    composable("movie_api_key") {
                                        ScreenContainer(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.hanan_bhatti.cobalt.ui.screens.settings.MovieApiKeyScreen(viewModel, onNavigateBack = { navController.popBackStack() })
                                        }
                                    }
                                    composable("trakt_sync_settings") {
                                        ScreenContainer(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.hanan_bhatti.cobalt.ui.screens.settings.MediaSettingsScreen(onBack = { navController.popBackStack() },
                                                onTrakt = { navController.navigate("trakt_account_settings") }, onTmdb = { navController.navigate("movie_api_key") },
                                                onPending = { navController.navigate("trakt_pending_changes") })
                                        }
                                    }
                                    composable("trakt_account_settings") {
                                        ScreenContainer(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.hanan_bhatti.cobalt.ui.screens.settings.TraktSyncSettingsScreen(viewModel, onNavigateBack = { navController.popBackStack() })
                                        }
                                    }
                                    composable("trakt_pending_changes") {
                                        ScreenContainer(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.hanan_bhatti.cobalt.ui.screens.screening.PendingTraktChangesScreen(viewModel, onBack = { navController.popBackStack() },
                                                onAccount = { navController.navigate("trakt_account_settings") })
                                        }
                                    }
                                    composable("edge_panel_settings") {
                                        ScreenContainer(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.hanan_bhatti.cobalt.ui.screens.settings.SideDockSettingsScreen(
                                                viewModel = viewModel,
                                                onNavigateBack = { navController.popBackStack() },
                                                onNavigateToAnimation = { navController.navigate("edge_anim_settings") }
                                            )
                                        }
                                    }
                                    composable("widgets") {
                                        ScreenContainer(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.hanan_bhatti.cobalt.ui.screens.settings.WidgetGalleryScreen(viewModel,
                                                onBack = { navController.popBackStack() },
                                                onOpenFolio = { navController.navigate("widget_settings") },
                                                onOpenScreening = { navController.navigate("screening_widget_settings") })
                                        }
                                    }
                                    composable("widget_settings") {
                                        ScreenContainer(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.hanan_bhatti.cobalt.ui.screens.settings.FolioWidgetSettingsScreen(
                                                viewModel = viewModel,
                                                onNavigateBack = { navController.popBackStack() }
                                            )
                                        }
                                    }
                                    composable("screening_widget_settings") {
                                        ScreenContainer(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.hanan_bhatti.cobalt.ui.screens.settings.ScreeningWidgetSettingsScreen(
                                                viewModel = viewModel,
                                                onNavigateBack = { navController.popBackStack() },
                                                onRecommendations = { itemId, source -> navController.navigate("screening_recommendations?itemId=${android.net.Uri.encode(itemId.orEmpty())}&source=${source.name}") },
                                                onTaste = { itemId, source -> navController.navigate("screening_taste?itemId=${android.net.Uri.encode(itemId.orEmpty())}&source=${source.name}") },
                                                onMorningCheckIn = { navController.navigate("screening_morning_settings") },
                                                onOpenMedia = {
                                                    navController.navigate("media_hub") {
                                                        popUpTo("home") { saveState = true }
                                                        launchSingleTop = true
                                                        restoreState = true
                                                    }
                                                }
                                            )
                                        }
                                    }
                                    composable("edge_anim_settings") {
                                        ScreenContainer(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                             com.hanan_bhatti.cobalt.ui.screens.settings.SideDockAnimationSettingsScreen(
                                                 viewModel = viewModel,
                                                 onNavigateBack = { navController.popBackStack() }
                                             )
                                        }
                                    }

                                    composable("privacy") {
                                        ScreenContainer(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.hanan_bhatti.cobalt.ui.screens.info.LegalScreen(
                                                title = stringResource(R.string.settings_privacy),
                                                markdownContent = stringResource(R.string.legal_privacy_markdown),
                                                onBack = { navController.popBackStack() },
                                                iconRes = com.hanan_bhatti.cobalt.R.drawable.ic_custom_lock,
                                                subtitle = stringResource(R.string.legal_privacy_subtitle)
                                            )
                                        }
                                    }
                                    composable("terms") {
                                        ScreenContainer(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.hanan_bhatti.cobalt.ui.screens.info.LegalScreen(
                                                title = stringResource(R.string.settings_terms),
                                                markdownContent = stringResource(R.string.legal_terms_markdown),
                                                onBack = { navController.popBackStack() },
                                                iconRes = com.hanan_bhatti.cobalt.R.drawable.ic_custom_terms,
                                                subtitle = stringResource(R.string.legal_terms_subtitle)
                                            )
                                        }
                                    }
                                    composable("licenses") {
                                        ScreenContainer(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.hanan_bhatti.cobalt.ui.screens.info.LegalScreen(
                                                title = stringResource(R.string.settings_licenses),
                                                markdownContent = stringResource(R.string.legal_licenses_markdown),
                                                onBack = { navController.popBackStack() },
                                                iconRes = com.hanan_bhatti.cobalt.R.drawable.ic_custom_code,
                                                subtitle = stringResource(R.string.legal_licenses_subtitle)
                                            )
                                        }
                                    }
                                    composable("faq") {
                                        ScreenContainer(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.hanan_bhatti.cobalt.ui.screens.info.FaqScreen(
                                                markdownContent = stringResource(R.string.legal_faq_markdown),
                                                onBack = { navController.popBackStack() }
                                            )
                                        }
                                    }

                                    composable("release_updates") {
                                        ScreenContainer(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.hanan_bhatti.cobalt.ui.screens.info.ReleaseUpdatesScreen(
                                                onNavigateBack = { navController.popBackStack() }
                                            )
                                        }
                                    }
                                    composable("support") {
                                        ScreenContainer(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.hanan_bhatti.cobalt.ui.screens.info.SupportScreen(
                                                viewModel = viewModel,
                                                onNavigateBack = { navController.popBackStack() },
                                                onNavigateToFeedback = { tabIndex -> navController.navigate("feedback?tab=$tabIndex") }
                                            )
                                        }
                                    }
                                    composable("feedback") {
                                        ScreenContainer(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.hanan_bhatti.cobalt.ui.screens.info.FeedbackScreen(
                                                viewModel = viewModel,
                                                onNavigateBack = { navController.popBackStack() }
                                            )
                                        }
                                    }
                                    composable(
                                        route = "feedback?tab={tab}",
                                        arguments = listOf(
                                            androidx.navigation.navArgument("tab") {
                                                defaultValue = 0
                                                type = androidx.navigation.NavType.IntType
                                            }
                                        )
                                    ) { backStackEntry ->
                                        val tab = backStackEntry.arguments?.getInt("tab") ?: 0
                                        ScreenContainer(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.hanan_bhatti.cobalt.ui.screens.info.FeedbackScreen(
                                                viewModel = viewModel,
                                                initialTab = tab,
                                                onNavigateBack = { navController.popBackStack() }
                                            )
                                        }
                                    }
                                    composable("about") {
                                        ScreenContainer(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            val isDeveloperModeUnlocked by viewModel.isDeveloperModeUnlocked.collectAsState()
                                            com.hanan_bhatti.cobalt.ui.screens.info.AboutScreen(
                                                onBack = { navController.popBackStack() },
                                                onNavigateToLicenses = { navController.navigate("licenses") },
                                                onNavigateToFeedback = { navController.navigate("feedback/0") },
                                                isDeveloperModeUnlocked = isDeveloperModeUnlocked,
                                                onUnlockDeveloperMode = { viewModel.unlockDeveloperMode() }
                                            )
                                        }
                                    }
                                    composable("developer_settings") {
                                        ScreenContainer(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.hanan_bhatti.cobalt.ui.screens.settings.DeveloperSettingsScreen(
                                                viewModel = viewModel,
                                                onBack = { navController.popBackStack() }
                                            )
                                        }
                                    }
                                    composable("media_hub") {
                                        ScreenContainer(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.hanan_bhatti.cobalt.ui.screens.MediaHubScreen(
                                                viewModel = viewModel,
                                                hazeState = hazeState,
                                                onMediaClick = { item ->
                                                    viewModel.showDetailItem(item)
                                                    navController.navigate("detail/${item.id}")
                                                },
                                                onNavigateToTraktSync = { navController.navigate("trakt_sync_settings") },
                                                sharedTransitionScope = this@SharedTransitionLayout,
                                                animatedVisibilityScope = this@composable
                                            )
                                        }
                                    }
                                    composable(
                                        route = DETAIL_MOTION_ROUTE,
                                        arguments = listOf(navArgument("itemId") { type = NavType.StringType })
                                    ) { backStackEntry ->
                                        val itemId = backStackEntry.arguments?.getString("itemId") ?: ""
                                        ScreenContainer(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            DetailScreen(
                                                viewModel = viewModel,
                                                itemId = itemId,
                                                onClose = {
                                                    if (navController.currentDestination?.route?.startsWith("detail") == true) {
                                                        navController.popBackStack()
                                                    }
                                                    viewModel.closeDetailItem()
                                                },
                                                onEdit = { item ->
                                                    viewModel.startEditItem(item)
                                                },
                                                onOpenItem = { targetId ->
                                                    navController.navigate("detail/$targetId")
                                                },
                                                hazeState = hazeState,
                                                sharedTransitionScope = this@SharedTransitionLayout,
                                                animatedVisibilityScope = this@composable
                                            )
                                        }
                                    }
                                 }
                            }
                        }

                        if (captureBlurFraction > 0.001f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer { alpha = captureBlurFraction * 0.45f }
                                    .background(Color.Black)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        try {
                                            view.findFocus()?.clearFocus()
                                            view.clearFocus()
                                        } catch (_: Exception) {}
                                        viewModel.cancelCapture()
                                    }
                            )
                        }

                        // Sliding overlay for the capture screen - smooth M3 deceleration and fade
                        AnimatedVisibility(
                            visible = activeCaptureItem != null,
                            enter = when (performanceProfile.motionTier) {
                                com.hanan_bhatti.cobalt.core.performance.MotionTier.MINIMAL -> androidx.compose.animation.EnterTransition.None
                                com.hanan_bhatti.cobalt.core.performance.MotionTier.REDUCED -> fadeIn(tween(durationMillis = 140, easing = LinearEasing))
                                else -> slideInVertically(
                                    initialOffsetY = { (it * 0.35f).toInt() },
                                    animationSpec = tween(durationMillis = 350, easing = EmphasizedDecelerateEasing)
                                ) + scaleIn(
                                    initialScale = 0.94f,
                                    animationSpec = tween(durationMillis = 350, easing = EmphasizedDecelerateEasing)
                                ) + fadeIn(
                                    animationSpec = tween(durationMillis = 250, easing = LinearEasing)
                                )
                            },
                            exit = when (performanceProfile.motionTier) {
                                com.hanan_bhatti.cobalt.core.performance.MotionTier.MINIMAL -> androidx.compose.animation.ExitTransition.None
                                com.hanan_bhatti.cobalt.core.performance.MotionTier.REDUCED -> fadeOut(tween(durationMillis = 110, easing = LinearEasing))
                                else -> slideOutVertically(
                                    targetOffsetY = { (it * 0.35f).toInt() },
                                    animationSpec = tween(durationMillis = 280, easing = EmphasizedAccelerateEasing)
                                ) + scaleOut(
                                    targetScale = 0.94f,
                                    animationSpec = tween(durationMillis = 280, easing = EmphasizedAccelerateEasing)
                                ) + fadeOut(
                                    animationSpec = tween(durationMillis = 200, easing = LinearEasing)
                                )
                            }
                        ) {
                            CaptureScreen(viewModel = viewModel)
                        }

                        val pendingExistingDraft by viewModel.pendingExistingDraft.collectAsState()
                        pendingExistingDraft?.let { pending ->
                            com.hanan_bhatti.cobalt.ui.components.common.ExpressiveAlertDialog(
                                onDismissRequest = { viewModel.dismissExistingDraftPrompt() },
                                title = androidx.compose.ui.res.stringResource(R.string.capture_screen_unsaved_edit_title),
                                icon = androidx.compose.ui.res.painterResource(id = R.drawable.ic_custom_history),
                                text = {
                                    androidx.compose.foundation.layout.Column(
                                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (pending.canRestore) {
                                            androidx.compose.material3.Text(
                                                text = androidx.compose.ui.res.stringResource(R.string.capture_screen_unsaved_edit_message),
                                                style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                                                color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            androidx.compose.material3.Text(
                                                text = androidx.compose.ui.res.stringResource(R.string.capture_screen_unsaved_edit_warning),
                                                style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                                                color = androidx.compose.material3.MaterialTheme.colorScheme.error
                                            )
                                        } else {
                                            androidx.compose.material3.Text(
                                                text = androidx.compose.ui.res.stringResource(
                                                    pending.errorMessageRes ?: R.string.capture_screen_unsaved_edit_corrupt
                                                ),
                                                style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                                                color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                },
                                confirmButtonText = if (pending.canRestore) {
                                    androidx.compose.ui.res.stringResource(R.string.capture_screen_restore_draft)
                                } else {
                                    androidx.compose.ui.res.stringResource(R.string.capture_screen_use_saved)
                                },
                                onConfirm = {
                                    if (pending.canRestore) viewModel.confirmRestoreExistingDraft()
                                    else viewModel.confirmDiscardExistingDraftAndOpenSaved()
                                },
                                dismissButtonText = if (pending.canRestore) {
                                    androidx.compose.ui.res.stringResource(R.string.capture_screen_use_saved)
                                } else {
                                    androidx.compose.ui.res.stringResource(R.string.common_cancel)
                                },
                                onDismiss = {
                                    if (pending.canRestore) viewModel.confirmDiscardExistingDraftAndOpenSaved()
                                    else viewModel.dismissExistingDraftPrompt()
                                }
                            )
                        }

                        // Floating CobaltBottomBar / Material 3 NavigationBar Overlay
                        val hideSearchInBottomBar by viewModel.hideSearchInBottomBar.collectAsState()
                        val useMaterialNavBar by viewModel.useMaterialNavBar.collectAsState()
                        val visibleNavEntries by navController.visibleEntries.collectAsState()
                        val isDetailVisibleInBackStack = visibleNavEntries.any {
                            it.destination.route?.startsWith("detail") == true
                        }
                        val routesWithBottomBar = listOf("home", "search", "folders", "profile", "media_hub")
                        val showBottomBarOverlay = currentRoute in routesWithBottomBar &&
                            activeCaptureItem == null &&
                            activeDetailItemId == null &&
                            !isDetailVisibleInBackStack
                        AnimatedVisibility(
                            visible = showBottomBarOverlay,
                            enter = when (performanceProfile.motionTier) {
                                com.hanan_bhatti.cobalt.core.performance.MotionTier.MINIMAL -> androidx.compose.animation.EnterTransition.None
                                com.hanan_bhatti.cobalt.core.performance.MotionTier.REDUCED -> fadeIn(tween(durationMillis = 120, easing = LinearEasing))
                                else -> fadeIn(tween(durationMillis = 180, easing = FastOutSlowInEasing)) +
                                    slideInVertically(tween(durationMillis = 220, easing = FastOutSlowInEasing)) { it / 3 }
                            },
                            exit = when (performanceProfile.motionTier) {
                                com.hanan_bhatti.cobalt.core.performance.MotionTier.MINIMAL -> androidx.compose.animation.ExitTransition.None
                                else -> fadeOut(tween(durationMillis = 90, easing = LinearEasing))
                            }
                        ) {
                            val activeBarRoute = currentRoute ?: "home"
                            val items = listOfNotNull(
                                CobaltBottomBarItem("home", R.drawable.ic_nav_home_outline, stringResource(R.string.nav_tab_home), selectedIconResId = R.drawable.ic_nav_home_bold),
                                if (!hideSearchInBottomBar) CobaltBottomBarItem("search", R.drawable.ic_nav_search_outline, stringResource(R.string.nav_tab_search), selectedIconResId = R.drawable.ic_nav_search_bold) else null,
                                CobaltBottomBarItem("media_hub", R.drawable.ic_nav_media_outline, stringResource(R.string.nav_tab_media), selectedIconResId = R.drawable.ic_nav_media_bold),
                                CobaltBottomBarItem("folders", R.drawable.ic_nav_folders_outline, stringResource(R.string.nav_tab_folders), selectedIconResId = R.drawable.ic_nav_folders_bold),
                                CobaltBottomBarItem("profile", R.drawable.ic_nav_settings_outline, stringResource(R.string.nav_tab_settings), selectedIconResId = R.drawable.ic_nav_settings_bold)
                            )
                            val navInsets = androidx.compose.foundation.layout.WindowInsets.navigationBars
                            val bottomPadding = navInsets.asPaddingValues().calculateBottomPadding()
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                            ) {
                                if (!isFabExpanded && !isSelectionMode) Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .fillMaxWidth()
                                        .then(if (useMaterialNavBar) Modifier else Modifier.padding(bottom = bottomPadding))
                                ) {
                                    CobaltBottomBar(
                                        items = items,
                                        currentRoute = activeBarRoute,
                                        hazeState = hazeState,
                                        viewModel = viewModel,
                                        useMaterialNavBar = useMaterialNavBar,
                                        onNavigate = { route ->
                                            if (activeBarRoute == "home" && route == "media_hub") {
                                                com.hanan_bhatti.cobalt.ui.components.common.TransitionCoordinator.homeVisibleItemIdsProvider?.invoke()?.let {
                                                    com.hanan_bhatti.cobalt.ui.components.common.TransitionCoordinator.homeVisibleItemIds = it
                                                }
                                                com.hanan_bhatti.cobalt.ui.components.common.TransitionCoordinator.requestScrollHalfVisibleHomeItem?.invoke()
                                            }
                                            navController.navigate(route) {
                                                popUpTo("home") {
                                                    saveState = true
                                                }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        }
                                    )
                                }

                                val routesWithExpandingFab = listOf("home", "search", "profile")
                                if (activeBarRoute in routesWithExpandingFab) {
                                    com.hanan_bhatti.cobalt.ui.components.navigation.CobaltExpandingFab(
                                        viewModel = viewModel,
                                        hazeState = hazeState,
                                        compactMenu = compactFabMenu,
                                        isFabExpanded = isFabExpanded,
                                        onFabExpandedChange = { isFabExpanded = it }
                                    )
                                }
                            }
                        }
                        if (currentRoute in routesWithBottomBar && activeCaptureItem == null && activeDetailItemId == null) {
                            com.hanan_bhatti.cobalt.ui.components.media.MediaSearchBottomSheet(viewModel = viewModel)
                        }

                        com.hanan_bhatti.cobalt.ui.components.common.DeleteUndoHost(
                            viewModel, Modifier.align(Alignment.BottomCenter)
                                .padding(horizontal = 20.dp, vertical = if (useMaterialNavBar) 104.dp else 96.dp))

                        val showProactiveSurvey by viewModel.showProactiveSurvey.collectAsState()
                        if (showProactiveSurvey) {
                            com.hanan_bhatti.cobalt.ui.components.common.SurveyBottomSheet(
                                viewModel = viewModel,
                                onDismissRequest = { viewModel.dismissProactiveSurvey() }
                            )
                        }

                        val showMediaSearchBottomSheet by viewModel.showMediaSearchBottomSheet.collectAsState()
                        val userFeedback by viewModel.userFeedback.collectAsState()
                        if (!showMediaSearchBottomSheet) {
                            com.hanan_bhatti.cobalt.ui.components.common.AppFeedbackBanner(
                                feedbackMessage = userFeedback,
                                onDismiss = { viewModel.dismissFeedback() },
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .statusBarsPadding()
                            )
                        }

                        com.hanan_bhatti.cobalt.ui.components.common.LanguageSwitchOverlay(
                            transition = languageTransition,
                            useBlur = useBlur,
                            hazeState = hazeState,
                            onVeilProgressChanged = { languageVeilTarget = it },
                            onCommitLocale = { targetKey ->
                                viewModel.settingsRepository.setAppLanguage(targetKey)
                            },
                            onFinished = {
                                languageTransition = null
                                languageVeilTarget = 0f
                            }
                        )

                        val currentLockState by viewModel.lockState.collectAsState()
                        val bioEnabled by viewModel.biometricUnlockEnabled.collectAsState()
                        val disableBioWithDecoy by viewModel.disableBiometricWhenDecoy.collectAsState()
                        if (currentLockState.isAppLocked) {
                            val allowBio = bioEnabled && !(currentLockState.isDecoyConfigured && disableBioWithDecoy)
                            com.hanan_bhatti.cobalt.ui.components.security.VaultLockScreen(
                                viewModel = viewModel,
                                biometricAllowed = allowBio,
                            )
                        }
                    }
                }
            }
        }
    }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (com.hanan_bhatti.cobalt.notes.StartupCrashGuard.isSafeMode || com.hanan_bhatti.cobalt.notes.NoteMigrationManager.shouldPauseBackground(this)) return
        handleIntent(intent)
        intent.getStringExtra("NAVIGATE_TO")?.takeUnless { it == "capture" }?.let { pendingNavDestination.value = it }
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return

        val screenshotBatch = intent.getStringArrayListExtra("capture_screenshot_batch")
        if (!screenshotBatch.isNullOrEmpty()) {
            intent.removeExtra("capture_screenshot_batch")
            val uris = screenshotBatch.map { Uri.fromFile(java.io.File(it)) }
            viewModel.handleSharedMultipleImages(uris)
            return
        }

        intent.getStringExtra(com.hanan_bhatti.cobalt.media.recommendation.ScreeningNotifications.EXTRA_TOKEN)?.let { token ->
            pendingNavDestination.value = "screening_feedback/${Uri.encode(token)}"
        }

        val reminderItemId = intent.getStringExtra(com.hanan_bhatti.cobalt.util.AdaptiveReminderNotificationHelper.EXTRA_REMINDER_ITEM_ID)
        if (reminderItemId != null) {
            val fromReminder = intent.getBooleanExtra(com.hanan_bhatti.cobalt.util.AdaptiveReminderNotificationHelper.EXTRA_FROM_REMINDER, false)
            if (fromReminder) {
                com.hanan_bhatti.cobalt.util.AdaptiveReminderStore(applicationContext).recordNotificationOpened(reminderItemId)
            }
            viewModel.openItemById(reminderItemId)
            pendingNavDestination.value = "detail/$reminderItemId"
        }

        val openItemId = intent.getStringExtra("OPEN_ITEM_ID")
        if (openItemId != null) {
            viewModel.openItemById(openItemId)
        }

        if (intent.action == "com.hanan_bhatti.cobalt.ACTION_OPEN_FOLIO_FOLDER" || intent.action == "com.hanan_bhatti.cobalt.ACTION_FOLIO_CAPTURE") {
            val name = intent.getStringExtra("FOLIO_FOLDER")
            lifecycleScope.launch {
                val exists = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    com.hanan_bhatti.cobalt.data.repository.CobaltRepository(applicationContext).getAllFolderEntitiesFlow().first().any { it.name == name }
                }
                val isFolderLocked = name != null &&
                    name in viewModel.settingsRepository.lockedFolders.value &&
                    viewModel.requiresVaultUnlockToLock()
                if (!exists) pendingNavDestination.value = "widget_settings"
                else if (isFolderLocked) {
                    viewModel.showToast("Unlock your Cobalt PIN to open this folder")
                    pendingNavDestination.value = "folders"
                }
                else if (intent.action == "com.hanan_bhatti.cobalt.ACTION_OPEN_FOLIO_FOLDER") pendingNavDestination.value = "folder/${Uri.encode(name)}"
                else viewModel.startManualCapture(com.hanan_bhatti.cobalt.data.model.SavedItemType.TEXT, initialFolders = listOfNotNull(name))
            }
            return
        }
        val action = intent.action
        val type = intent.type

        if (intent.getBooleanExtra(QuickShareActivity.REVIEW_AFTER_GATE, false)) {
            val review = Intent(intent).setClass(this, QuickShareActivity::class.java)
            review.removeExtra(QuickShareActivity.REVIEW_AFTER_GATE)
            intent.removeExtra(QuickShareActivity.REVIEW_AFTER_GATE)
            startActivity(review)
            return
        }

        if (action in listOf(Intent.ACTION_SEND, Intent.ACTION_SEND_MULTIPLE, Intent.ACTION_VIEW) &&
            com.hanan_bhatti.cobalt.notes.TextFileIntents.isTextFile(intent, type)) {
            viewModel.importSharedTextFiles(com.hanan_bhatti.cobalt.notes.TextFileIntents.uris(intent))
        } else if (Intent.ACTION_SEND == action && type != null) {
            val textContent = intent.getStringExtra(Intent.EXTRA_TEXT)
            val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT)
            val mediaUri = androidx.core.content.IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
            viewModel.handleSharedIntent(type, textContent, mediaUri, subject)
        } else if (Intent.ACTION_SEND_MULTIPLE == action && type?.startsWith("image/") == true) {
            val uris = androidx.core.content.IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
            val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT)
            viewModel.handleSharedMultipleImages(uris, subject)
        } else if (Intent.ACTION_VIEW == action) {
            val data: Uri? = intent.data
            val linkStr = data?.toString()
            if (linkStr != null) {
                if (linkStr.startsWith("cobalt://item/")) {
                    val itemId = linkStr.substringAfter("cobalt://item/")
                    viewModel.openItemById(itemId)
                } else if (data.scheme == "https" &&
                    data.host == "cobalt.hanan-bhatti.site" &&
                    (data.path == "/callback" || data.path?.startsWith("/callback/") == true)
                ) {
                    com.hanan_bhatti.cobalt.data.remote.trakt.TraktAuthManager.getInstance(applicationContext).handleAuthCallback(data)
                }
            }
        } else if ("com.hanan_bhatti.cobalt.ACTION_QUICK_TEXT" == action) {
            viewModel.startManualCapture(com.hanan_bhatti.cobalt.data.model.SavedItemType.TEXT)
        } else if ("com.hanan_bhatti.cobalt.ACTION_QUICK_LINK" == action) {
            viewModel.startManualCapture(com.hanan_bhatti.cobalt.data.model.SavedItemType.LINK)
        } else if ("com.hanan_bhatti.cobalt.ACTION_QUICK_IMAGE" == action) {
            viewModel.startManualCapture(com.hanan_bhatti.cobalt.data.model.SavedItemType.IMAGE)
        } else if ("com.hanan_bhatti.cobalt.ACTION_QUICK_CODE" == action) {
            viewModel.startManualCapture(com.hanan_bhatti.cobalt.data.model.SavedItemType.CODE)
        } else if ("com.hanan_bhatti.cobalt.ACTION_QUICK_AUDIO" == action) {
            viewModel.startManualCapture(com.hanan_bhatti.cobalt.data.model.SavedItemType.AUDIO)
        } else if ("com.hanan_bhatti.cobalt.ACTION_QUICK_MEDIA" == action) {
            viewModel.openMediaSearchSheet()
        } else if ("com.hanan_bhatti.cobalt.ACTION_QUICK_OCR" == action) {
            val ocrIntent = Intent(this, OcrCaptureActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            startActivity(ocrIntent)
        } else if (intent.getStringExtra("NAVIGATE_TO") == "capture") {
            val captureType = when (intent.getStringExtra("CAPTURE_TYPE")?.lowercase()) {
                "link" -> com.hanan_bhatti.cobalt.data.model.SavedItemType.LINK
                "code" -> com.hanan_bhatti.cobalt.data.model.SavedItemType.CODE
                "image" -> com.hanan_bhatti.cobalt.data.model.SavedItemType.IMAGE
                "video" -> com.hanan_bhatti.cobalt.data.model.SavedItemType.VIDEO
                "audio" -> com.hanan_bhatti.cobalt.data.model.SavedItemType.AUDIO
                "media" -> com.hanan_bhatti.cobalt.data.model.SavedItemType.MEDIA
                else -> com.hanan_bhatti.cobalt.data.model.SavedItemType.TEXT
            }
            viewModel.startManualCapture(captureType)
        }
    }
}
