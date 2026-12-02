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

package com.example

import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.first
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
import com.example.ui.screens.SettingsCategory
import com.example.ui.screens.ProfileMainContent
import com.example.ui.screens.CaptureScreen
import com.example.ui.screens.DetailScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.FoldersScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.CobaltViewModel
import com.example.ui.components.CustomBottomBar
import com.example.ui.components.BottomBarItem
import com.example.ui.components.ScreenWrapper
import com.example.ui.navigation.aospSharedAxisEnter
import com.example.ui.navigation.aospSharedAxisExit
import com.example.ui.navigation.aospSharedAxisPopEnter
import com.example.ui.navigation.aospSharedAxisPopExit
import com.example.ui.navigation.mainRootEnterTransition
import com.example.ui.navigation.mainRootExitTransition
import com.example.ui.navigation.BlurEffectCache
import com.example.ui.navigation.M3EmphasizedEasing
import com.example.ui.navigation.EmphasizedDecelerateEasing
import com.example.ui.navigation.EmphasizedAccelerateEasing
import com.example.utils.DevicePerformance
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
import com.example.ui.components.cobaltHazeSource
import com.example.ui.components.rememberCobaltBlurEnabled
import com.example.ui.components.LocalPerformanceProfile
import com.example.ui.components.adaptiveTween
import dev.chrisbanes.haze.HazeState
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme

class MainActivity : ComponentActivity() {
    private val viewModel: CobaltViewModel by viewModels()
    private val pendingNavDestination = androidx.compose.runtime.mutableStateOf<String?>(null)
    private val systemLocaleRevision = androidx.compose.runtime.mutableIntStateOf(0)

    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(com.example.util.AppLanguageManager.wrapContext(newBase))
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        systemLocaleRevision.intValue++
    }

    override fun onResume() {
        super.onResume()
        viewModel.settingsRepository.syncAppLanguageFromSystem()
        lifecycleScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            if (com.example.notes.StartupCrashGuard.shouldPause(this@MainActivity) || com.example.notes.NoteMigrationManager.shouldPauseBackground(this@MainActivity)) return@launch
            val auth = com.example.data.remote.trakt.TraktAuthManager.getInstance(this@MainActivity)
            val prefs = getSharedPreferences("cobalt_prefs", MODE_PRIVATE)
            val now = System.currentTimeMillis()
            if (auth.hasValidToken() && now - prefs.getLong("trakt_foreground_check", 0L) >= 60_000L) {
                prefs.edit().putLong("trakt_foreground_check", now).apply()
                runCatching { com.example.util.TraktSyncWorker.enqueueOneTimeSync(this@MainActivity, keepExisting = true) }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (getSharedPreferences("cobalt_settings", MODE_PRIVATE).getBoolean("hide_recents", false)) {
            window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        }
        enableEdgeToEdge()
        if (com.example.notes.StartupCrashGuard.isSafeMode) {
            showRecovery()
            return
        }
        startNormalApp()
        lifecycleScope.launch {
            val needed = try {
                com.example.notes.NoteMigrationManager.needsStartupMigration(applicationContext)
            } catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
            catch (_: Exception) {
                false
            }
            if (needed) {
                setContent {
                    com.example.ui.components.NoteStorageTheme {
                        com.example.ui.screens.NoteMigrationScreen(
                            startup = true,
                            onDone = { startAppropriateApp() },
                            onBack = { finish() }
                        )
                    }
                }
            } else {
                try { com.example.notes.NoteReconciliation.run(applicationContext) }
                catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
                catch (_: Exception) { /* Recovery remains available; do not turn a check failure into a crash loop. */ }
            }
        }
    }

    private fun showRecovery() {
        setContent {
            com.example.ui.components.NoteStorageTheme {
                com.example.ui.screens.NoteRecoveryScreen(onExitSafeMode = {
                    com.example.notes.StartupCrashGuard.leaveSafeMode()
                    recreate()
                })
            }
        }
    }

    private fun startAppropriateApp() {
        if (com.example.notes.StartupCrashGuard.isSafeMode) showRecovery() else startNormalApp()
    }

    private fun startNormalApp() {
        lifecycleScope.launch {
            viewModel.settingsRepository.hideRecents.collect { hidden ->
                if (hidden) window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
                else window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
        pendingNavDestination.value = intent?.getStringExtra("NAVIGATE_TO")?.takeUnless { it == "capture" }

        // Force widget update on app start to overcome OEM background restrictions
        com.example.widget.WidgetUpdater.update(applicationContext)

        // Auto-start Cobalt SideDock service if enabled and allowed
        val settingsRepo = com.example.data.repository.SettingsRepository(applicationContext)
        if (settingsRepo.isFloatingOcrEnabled.value && com.example.utils.PermissionUtils.hasOverlayPermission(applicationContext)) {
            val serviceIntent = Intent(applicationContext, CobaltSideDockService::class.java)
            try {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                    startForegroundService(serviceIntent)
                } else {
                    startService(serviceIntent)
                }
            } catch (e: Exception) {
                com.example.util.SafeLogger.e("Cobalt", "Failed to start Cobalt SideDock service: ${e.message}", e)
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
            MyApplicationTheme(
                darkTheme = isDarkTheme,
                dynamicColor = dynamicColorEnabled,
                colorTheme = colorTheme,
                dynamicColorVariant = dynamicColorVariant,
                typographyPrefs = typographyPrefs
            ) {
                val baseContext = androidx.compose.ui.platform.LocalContext.current
                val appLanguage by viewModel.settingsRepository.appLanguage.collectAsState()
                val localizedContext = remember(appLanguage, systemLocaleRevision.intValue, baseContext) {
                    com.example.util.AppLanguageManager.wrapContextPreservingBase(baseContext, appLanguage)
                }
                val localizedConfiguration = localizedContext.resources.configuration
                val localizedLayoutDirection = if (localizedConfiguration.layoutDirection == android.view.View.LAYOUT_DIRECTION_RTL) {
                    androidx.compose.ui.unit.LayoutDirection.Rtl
                } else {
                    androidx.compose.ui.unit.LayoutDirection.Ltr
                }
                var languageTransition by remember {
                    mutableStateOf<com.example.ui.components.LanguageSwitchTransition?>(null)
                }
                var languageVeilTarget by remember { mutableStateOf(0f) }
                val triggerLanguageSwitch: (String) -> Unit = remember(appLanguage, baseContext) {
                    handler@{ targetKey ->
                        if (languageTransition != null || targetKey == appLanguage) return@handler
                        val (fromCode, _) = com.example.util.AppLanguageManager.previewTarget(baseContext, appLanguage)
                        val (toCode, toNativeName) = com.example.util.AppLanguageManager.previewTarget(baseContext, targetKey)
                        languageTransition = com.example.ui.components.LanguageSwitchTransition(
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
                            com.example.util.CobaltCustomTabsLauncher.launch(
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
                    com.example.ui.components.LocalLanguageSwitchHandler provides triggerLanguageSwitch,
                    androidx.compose.ui.platform.LocalUriHandler provides customTabsUriHandler,
                    com.example.ui.components.LocalCobaltBlurSettings provides blurSettings,
                    com.example.ui.components.LocalCobaltHazeState provides hazeState,
                    com.example.ui.components.LocalPerformanceProfile provides performanceProfile
                ) {
                    val navController = rememberNavController()
                    com.example.ui.components.TextDocumentImportSheetHost(viewModel)
                    com.example.ui.screens.BookmarkTransferHost(viewModel)
                    val activeCaptureItem by viewModel.activeCaptureItem.collectAsState()
                    val activeDetailItem by viewModel.activeDetailItem.collectAsState()
                    val availableUpdate by viewModel.availableUpdate.collectAsState()
                    var pendingCrashReport by remember { mutableStateOf(com.example.util.LocalCrashReporter.getPendingCrashReport(context)) }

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
                    com.example.ui.components.ExpressiveCrashReportDialog(
                        crashReportText = pendingCrashReport!!,
                        onDismiss = {
                            com.example.util.LocalCrashReporter.clearCrashReport(context)
                            pendingCrashReport = null
                        },
                        onSendEmail = {
                            com.example.util.LocalCrashReporter.sendCrashReportEmail(context, pendingCrashReport!!)
                            com.example.util.LocalCrashReporter.clearCrashReport(context)
                            pendingCrashReport = null
                        }
                    )
                }

                if (availableUpdate != null) {
                    val update = availableUpdate!!
                    com.example.ui.components.UpdateAvailableBottomSheet(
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

                androidx.compose.runtime.DisposableEffect(navController) {
                    val listener = androidx.navigation.NavController.OnDestinationChangedListener { _, destination, _ ->
                        val route = destination.route ?: return@OnDestinationChangedListener
                        viewModel.dismissUndoForNavigation()
                        if (!route.startsWith("detail") && viewModel.activeDetailItem.value != null) {
                            viewModel.closeDetailItem()
                        }
                        com.example.ui.screens.TransitionCoordinator.previousNavRoute = com.example.ui.screens.TransitionCoordinator.currentNavRoute
                        com.example.ui.screens.TransitionCoordinator.currentNavRoute = route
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

                LaunchedEffect(activeDetailItem) {
                    val item = activeDetailItem
                    if (item != null) {
                        if (navController.currentDestination?.route?.startsWith("detail") != true) {
                            navController.navigate("detail/${item.id}")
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
                var isFabExpanded by remember(currentRoute, isSelectionMode, activeCaptureItem?.id, activeDetailItem?.id, compactFabMenu) {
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
                    modifier = Modifier.fillMaxSize()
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
                                             when (tier) {
                                                 com.example.core.performance.MotionTier.MINIMAL -> androidx.compose.animation.EnterTransition.None
                                                 com.example.core.performance.MotionTier.REDUCED -> fadeIn(tween(durationMillis = 140, easing = LinearEasing))
                                                 else -> fadeIn(tween(durationMillis = 280, easing = LinearEasing))
                                             }
                                         } else {
                                             mainRootEnterTransition(
                                                 fromRoute = initialState.destination.route,
                                                 toRoute = targetState.destination.route,
                                                 fallback = aospSharedAxisEnter(tier),
                                                 motionTier = tier
                                             )
                                         }
                                     },
                                     exitTransition = {
                                         val tier = performanceProfile.motionTier
                                         if (targetState.destination.route?.startsWith("detail") == true) {
                                             when (tier) {
                                                 com.example.core.performance.MotionTier.MINIMAL -> androidx.compose.animation.ExitTransition.None
                                                 com.example.core.performance.MotionTier.REDUCED -> fadeOut(tween(durationMillis = 100, easing = LinearEasing))
                                                 else -> fadeOut(tween(durationMillis = 200, easing = LinearEasing))
                                             }
                                         } else {
                                             mainRootExitTransition(
                                                 fromRoute = initialState.destination.route,
                                                 toRoute = targetState.destination.route,
                                                 fallback = aospSharedAxisExit(tier),
                                                 motionTier = tier
                                             )
                                         }
                                     },
                                     popEnterTransition = {
                                         val tier = performanceProfile.motionTier
                                         if (initialState.destination.route?.startsWith("detail") == true) {
                                             when (tier) {
                                                 com.example.core.performance.MotionTier.MINIMAL -> androidx.compose.animation.EnterTransition.None
                                                 com.example.core.performance.MotionTier.REDUCED -> fadeIn(tween(durationMillis = 140, easing = LinearEasing))
                                                 else -> fadeIn(tween(durationMillis = 280, easing = LinearEasing))
                                             }
                                         } else {
                                             mainRootEnterTransition(
                                                 fromRoute = initialState.destination.route,
                                                 toRoute = targetState.destination.route,
                                                 fallback = aospSharedAxisPopEnter(tier),
                                                 motionTier = tier
                                             )
                                         }
                                     },
                                     popExitTransition = {
                                         val tier = performanceProfile.motionTier
                                         if (initialState.destination.route?.startsWith("detail") == true) {
                                             when (tier) {
                                                 com.example.core.performance.MotionTier.MINIMAL -> androidx.compose.animation.ExitTransition.None
                                                 com.example.core.performance.MotionTier.REDUCED -> fadeOut(tween(durationMillis = 110, easing = LinearEasing))
                                                 else -> fadeOut(tween(durationMillis = 220, easing = LinearEasing))
                                             }
                                         } else {
                                             mainRootExitTransition(
                                                 fromRoute = initialState.destination.route,
                                                 toRoute = targetState.destination.route,
                                                 fallback = aospSharedAxisPopExit(tier),
                                                 motionTier = tier
                                             )
                                         }
                                     }
                                 ) {
                                    composable("home") {
                                        ScreenWrapper(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            HomeScreen(
                                                onNavigateToSearch = { navController.navigate("search") },
                                                viewModel = viewModel,
                                                onNavigateToProfile = { navController.navigate("profile") },
                                                onNavigateToMediaHub = { navController.navigate("media_hub") },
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
                                        ScreenWrapper(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).cobaltHazeSource(hazeState, enabled = useBlur)) {
                                                com.example.ui.screens.SearchScreen(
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
                                        ScreenWrapper(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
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
                                        ScreenWrapper(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.example.ui.screens.FolderContentsBrowser(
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
                                        ScreenWrapper(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).cobaltHazeSource(hazeState, enabled = useBlur)) {
                                                ProfileMainContent(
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
                                        ScreenWrapper(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.example.ui.screens.BackupSettingsScreen(viewModel) { navController.popBackStack() }
                                        }
                                    }
                                    composable("import_export") {
                                        ScreenWrapper(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.example.ui.screens.BookmarkTransferSettingsScreen(viewModel) { navController.popBackStack() }
                                        }
                                    }
                                    composable("trash") {
                                        ScreenWrapper(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            val trashContext = androidx.compose.ui.platform.LocalContext.current
                                            val trashManager = androidx.compose.runtime.remember(trashContext) { com.example.notes.TrashManager(trashContext) }
                                            com.example.ui.screens.NoteTrashScreen(trashManager, onBack = { navController.popBackStack() })
                                        }
                                    }
                                    composable("settings") {
                                        ScreenWrapper(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            ProfileMainContent(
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
                                        ScreenWrapper(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.example.ui.screens.SettingsCategoryDetailScreen(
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
                                        ScreenWrapper(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.example.ui.screens.TextAndFontsSettingsScreen(
                                                viewModel = viewModel,
                                                onNavigateBack = { navController.popBackStack() }
                                            )
                                        }
                                    }
                                    composable("blur_settings") {
                                        ScreenWrapper(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.example.ui.screens.BlurSettingsScreen(
                                                viewModel = viewModel,
                                                onNavigateBack = { navController.popBackStack() },
                                                onNavigateToPerformanceSettings = { navController.navigate("performance_settings") }
                                            )
                                        }
                                    }
                                    composable("performance_settings") {
                                        ScreenWrapper(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.example.ui.screens.PerformanceSettingsScreen(
                                                viewModel = viewModel,
                                                onNavigateBack = { navController.popBackStack() }
                                            )
                                        }
                                    }
                                    composable("gemini_usage") {
                                        ScreenWrapper(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.example.ui.screens.GeminiUsageScreen(
                                                viewModel = viewModel,
                                                onNavigateBack = { navController.popBackStack() }
                                            )
                                        }
                                    }
                                    composable("archive_organization_settings") {
                                        ScreenWrapper(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.example.ui.screens.ArchiveOrganizationSettingsScreen(
                                                viewModel = viewModel,
                                                onNavigateBack = { navController.popBackStack() }
                                            )
                                        }
                                    }
                                    composable("screening_recommendations?itemId={itemId}&source={source}", arguments = listOf(
                                        navArgument("itemId") { type = NavType.StringType; nullable = true; defaultValue = null },
                                        navArgument("source") { type = NavType.StringType; defaultValue = "ALL" }
                                    )) { entry ->
                                        ScreenWrapper(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.example.ui.screens.ScreeningRecommendationsScreen(viewModel, onNavigateBack = { navController.popBackStack() },
                                                initialItemId = entry.arguments?.getString("itemId")?.takeIf { it.isNotBlank() },
                                                source = runCatching { com.example.widget.ScreeningSource.valueOf(entry.arguments?.getString("source").orEmpty()) }.getOrDefault(com.example.widget.ScreeningSource.ALL),
                                                onTaste = { itemId, source -> navController.navigate("screening_taste?itemId=${android.net.Uri.encode(itemId.orEmpty())}&source=${source.name}") })
                                        }
                                    }
                                    composable("screening_taste?itemId={itemId}&source={source}", arguments = listOf(
                                        navArgument("itemId") { type = NavType.StringType; nullable = true; defaultValue = null },
                                        navArgument("source") { type = NavType.StringType; defaultValue = "ALL" }
                                    )) { entry ->
                                        ScreenWrapper(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.example.ui.screens.ScreeningTasteScreen(viewModel, onNavigateBack = { navController.popBackStack() },
                                                initialItemId = entry.arguments?.getString("itemId")?.takeIf { it.isNotBlank() },
                                                source = runCatching { com.example.widget.ScreeningSource.valueOf(entry.arguments?.getString("source").orEmpty()) }.getOrDefault(com.example.widget.ScreeningSource.ALL))
                                        }
                                    }
                                    composable("screening_morning_settings") {
                                        ScreenWrapper(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.example.ui.screens.ScreeningMorningSettingsScreen(onNavigateBack = { navController.popBackStack() })
                                        }
                                    }
                                    composable("screening_feedback/{token}") { entry ->
                                        ScreenWrapper(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.example.ui.screens.ScreeningQuestionScreen(entry.arguments?.getString("token").orEmpty(), viewModel, onNavigateBack = { navController.popBackStack() })
                                        }
                                    }
                                    composable("adaptive_reminders_settings") {
                                        ScreenWrapper(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.example.ui.screens.AdaptiveRemindersSettingsScreen(
                                                viewModel = viewModel,
                                                onScreening = { navController.navigate("screening_recommendations") },
                                                onNavigateBack = { navController.popBackStack() }
                                            )
                                        }
                                    }

                                    composable("movie_api_key") {
                                        ScreenWrapper(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.example.ui.screens.MovieApiKeyScreen(viewModel, onNavigateBack = { navController.popBackStack() })
                                        }
                                    }
                                    composable("trakt_sync_settings") {
                                        ScreenWrapper(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.example.ui.screens.MediaSettingsScreen(onBack = { navController.popBackStack() },
                                                onTrakt = { navController.navigate("trakt_account_settings") }, onTmdb = { navController.navigate("movie_api_key") },
                                                onPending = { navController.navigate("trakt_pending_changes") })
                                        }
                                    }
                                    composable("trakt_account_settings") {
                                        ScreenWrapper(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.example.ui.screens.TraktSyncSettingsScreen(viewModel, onNavigateBack = { navController.popBackStack() })
                                        }
                                    }
                                    composable("trakt_pending_changes") {
                                        ScreenWrapper(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.example.ui.screens.PendingTraktChangesScreen(viewModel, onBack = { navController.popBackStack() },
                                                onAccount = { navController.navigate("trakt_account_settings") })
                                        }
                                    }
                                    composable("edge_panel_settings") {
                                        ScreenWrapper(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.example.ui.screens.EdgePanelSettingsScreen(
                                                viewModel = viewModel,
                                                onNavigateBack = { navController.popBackStack() },
                                                onNavigateToAnimation = { navController.navigate("edge_anim_settings") }
                                            )
                                        }
                                    }
                                    composable("widgets") {
                                        ScreenWrapper(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.example.ui.screens.WidgetGalleryScreen(viewModel,
                                                onBack = { navController.popBackStack() },
                                                onOpenFolio = { navController.navigate("widget_settings") },
                                                onOpenScreening = { navController.navigate("screening_widget_settings") })
                                        }
                                    }
                                    composable("widget_settings") {
                                        ScreenWrapper(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.example.ui.screens.WidgetSettingsScreen(
                                                viewModel = viewModel,
                                                onNavigateBack = { navController.popBackStack() }
                                            )
                                        }
                                    }
                                    composable("screening_widget_settings") {
                                        ScreenWrapper(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.example.ui.screens.ScreeningWidgetSettingsScreen(viewModel,
                                                onNavigateBack = { navController.popBackStack() },
                                                onRecommendations = { itemId, source -> navController.navigate("screening_recommendations?itemId=${android.net.Uri.encode(itemId.orEmpty())}&source=${source.name}") },
                                                onTaste = { itemId, source -> navController.navigate("screening_taste?itemId=${android.net.Uri.encode(itemId.orEmpty())}&source=${source.name}") },
                                                onMorningCheckIn = { navController.navigate("screening_morning_settings") })
                                        }
                                    }
                                    composable("edge_anim_settings") {
                                        ScreenWrapper(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                             com.example.ui.screens.EdgePanelAnimationSettingsScreen(
                                                 viewModel = viewModel,
                                                 onNavigateBack = { navController.popBackStack() }
                                             )
                                        }
                                    }

                                    composable("privacy") {
                                        ScreenWrapper(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.example.ui.screens.LegalScreen(
                                                title = stringResource(R.string.settings_privacy),
                                                markdownContent = stringResource(R.string.legal_privacy_markdown),
                                                onBack = { navController.popBackStack() },
                                                iconRes = com.example.R.drawable.ic_custom_lock,
                                                subtitle = stringResource(R.string.legal_privacy_subtitle)
                                            )
                                        }
                                    }
                                    composable("terms") {
                                        ScreenWrapper(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.example.ui.screens.LegalScreen(
                                                title = stringResource(R.string.settings_terms),
                                                markdownContent = stringResource(R.string.legal_terms_markdown),
                                                onBack = { navController.popBackStack() },
                                                iconRes = com.example.R.drawable.ic_custom_terms,
                                                subtitle = stringResource(R.string.legal_terms_subtitle)
                                            )
                                        }
                                    }
                                    composable("licenses") {
                                        ScreenWrapper(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.example.ui.screens.LegalScreen(
                                                title = stringResource(R.string.settings_licenses),
                                                markdownContent = stringResource(R.string.legal_licenses_markdown),
                                                onBack = { navController.popBackStack() },
                                                iconRes = com.example.R.drawable.ic_custom_code,
                                                subtitle = stringResource(R.string.legal_licenses_subtitle)
                                            )
                                        }
                                    }
                                    composable("faq") {
                                        ScreenWrapper(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.example.ui.screens.FaqScreen(
                                                markdownContent = stringResource(R.string.legal_faq_markdown),
                                                onBack = { navController.popBackStack() }
                                            )
                                        }
                                    }

                                    composable("release_updates") {
                                        ScreenWrapper(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.example.ui.screens.ReleaseUpdatesScreen(
                                                onNavigateBack = { navController.popBackStack() }
                                            )
                                        }
                                    }
                                    composable("support") {
                                        ScreenWrapper(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.example.ui.screens.SupportScreen(
                                                viewModel = viewModel,
                                                onNavigateBack = { navController.popBackStack() },
                                                onNavigateToFeedback = { tabIndex -> navController.navigate("feedback?tab=$tabIndex") }
                                            )
                                        }
                                    }
                                    composable("feedback") {
                                        ScreenWrapper(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.example.ui.screens.FeedbackScreen(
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
                                        ScreenWrapper(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.example.ui.screens.FeedbackScreen(
                                                viewModel = viewModel,
                                                initialTab = tab,
                                                onNavigateBack = { navController.popBackStack() }
                                            )
                                        }
                                    }
                                    composable("about") {
                                        ScreenWrapper(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.example.ui.screens.AboutScreen(
                                                onBack = { navController.popBackStack() },
                                                onNavigateToLicenses = { navController.navigate("licenses") },
                                                onNavigateToFeedback = { navController.navigate("feedback/0") }
                                            )
                                        }
                                    }
                                    composable("media_hub") {
                                        ScreenWrapper(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
                                            com.example.ui.screens.MediaHubScreen(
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
                                        route = "detail/{itemId}",
                                        arguments = listOf(navArgument("itemId") { type = NavType.StringType })
                                    ) { backStackEntry ->
                                        val itemId = backStackEntry.arguments?.getString("itemId") ?: ""
                                        ScreenWrapper(navController = navController, viewModel = viewModel, animatedVisibilityScope = this) {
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
                                com.example.core.performance.MotionTier.MINIMAL -> androidx.compose.animation.EnterTransition.None
                                com.example.core.performance.MotionTier.REDUCED -> fadeIn(tween(durationMillis = 140, easing = LinearEasing))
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
                                com.example.core.performance.MotionTier.MINIMAL -> androidx.compose.animation.ExitTransition.None
                                com.example.core.performance.MotionTier.REDUCED -> fadeOut(tween(durationMillis = 110, easing = LinearEasing))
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
                            com.example.ui.components.ExpressiveAlertDialog(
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

                        // Floating CustomBottomBar / Material 3 NavigationBar Overlay
                        val hideSearchInBottomBar by viewModel.hideSearchInBottomBar.collectAsState()
                        val useMaterialNavBar by viewModel.useMaterialNavBar.collectAsState()
                        val routesWithBottomBar = listOf("home", "search", "folders", "profile", "media_hub")
                        if (currentRoute in routesWithBottomBar && activeCaptureItem == null && activeDetailItem == null) {
                            val items = listOfNotNull(
                                BottomBarItem("home", R.drawable.ic_nav_home_outline, stringResource(R.string.nav_tab_home), selectedIconResId = R.drawable.ic_nav_home_bold),
                                if (!hideSearchInBottomBar) BottomBarItem("search", R.drawable.ic_nav_search_outline, stringResource(R.string.nav_tab_search), selectedIconResId = R.drawable.ic_nav_search_bold) else null,
                                BottomBarItem("media_hub", R.drawable.ic_nav_media_outline, stringResource(R.string.nav_tab_media), selectedIconResId = R.drawable.ic_nav_media_bold),
                                BottomBarItem("folders", R.drawable.ic_nav_folders_outline, stringResource(R.string.nav_tab_folders), selectedIconResId = R.drawable.ic_nav_folders_bold),
                                BottomBarItem("profile", R.drawable.ic_nav_settings_outline, stringResource(R.string.nav_tab_settings), selectedIconResId = R.drawable.ic_nav_settings_bold)
                            )
                            val navInsets = androidx.compose.foundation.layout.WindowInsets.navigationBars
                            val bottomPadding = navInsets.asPaddingValues().calculateBottomPadding()
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                            ) {
                                if (!isFabExpanded) Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .fillMaxWidth()
                                        .then(if (useMaterialNavBar) Modifier else Modifier.padding(bottom = bottomPadding))
                                ) {
                                    CustomBottomBar(
                                        items = items,
                                        currentRoute = currentRoute,
                                        hazeState = hazeState,
                                        viewModel = viewModel,
                                        useMaterialNavBar = useMaterialNavBar,
                                        onNavigate = { route ->
                                            if (currentRoute == "home" && route == "media_hub") {
                                                com.example.ui.screens.TransitionCoordinator.homeVisibleItemIdsProvider?.invoke()?.let {
                                                    com.example.ui.screens.TransitionCoordinator.homeVisibleItemIds = it
                                                }
                                                com.example.ui.screens.TransitionCoordinator.requestScrollHalfVisibleHomeItem?.invoke()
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
                                if (currentRoute in routesWithExpandingFab) {
                                    com.example.ui.components.GlobalExpandingFab(
                                        viewModel = viewModel,
                                        hazeState = hazeState,
                                        compactMenu = compactFabMenu,
                                        isFabExpanded = isFabExpanded,
                                        onFabExpandedChange = { isFabExpanded = it }
                                    )
                                }
                            }
                            com.example.ui.components.MediaSearchBottomSheet(viewModel = viewModel)
                        }

                        com.example.ui.components.DeleteUndoHost(
                            viewModel, Modifier.align(Alignment.BottomCenter)
                                .padding(horizontal = 20.dp, vertical = if (useMaterialNavBar) 104.dp else 96.dp))

                        val showProactiveSurvey by viewModel.showProactiveSurvey.collectAsState()
                        if (showProactiveSurvey) {
                            com.example.ui.components.SurveyBottomSheet(
                                viewModel = viewModel,
                                onDismissRequest = { viewModel.dismissProactiveSurvey() }
                            )
                        }

                        val showMediaSearchBottomSheet by viewModel.showMediaSearchBottomSheet.collectAsState()
                        val userFeedback by viewModel.userFeedback.collectAsState()
                        if (!showMediaSearchBottomSheet) {
                            com.example.ui.components.AppFeedbackBanner(
                                feedbackMessage = userFeedback,
                                onDismiss = { viewModel.dismissFeedback() },
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .statusBarsPadding()
                            )
                        }

                        com.example.ui.components.LanguageSwitchOverlay(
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
                    }
                }
            }
        }
    }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (com.example.notes.StartupCrashGuard.isSafeMode || com.example.notes.NoteMigrationManager.shouldPauseBackground(this)) return
        handleIntent(intent)
        intent.getStringExtra("NAVIGATE_TO")?.takeUnless { it == "capture" }?.let { pendingNavDestination.value = it }
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return

        intent.getStringExtra(com.example.media.recommendation.ScreeningNotifications.EXTRA_TOKEN)?.let { token ->
            pendingNavDestination.value = "screening_feedback/${Uri.encode(token)}"
        }

        val reminderItemId = intent.getStringExtra(com.example.util.AdaptiveReminderNotificationHelper.EXTRA_REMINDER_ITEM_ID)
        if (reminderItemId != null) {
            val fromReminder = intent.getBooleanExtra(com.example.util.AdaptiveReminderNotificationHelper.EXTRA_FROM_REMINDER, false)
            if (fromReminder) {
                com.example.util.AdaptiveReminderStore(applicationContext).recordNotificationOpened(reminderItemId)
            }
            viewModel.openItemById(reminderItemId)
            pendingNavDestination.value = "detail/$reminderItemId"
        }

        val openItemId = intent.getStringExtra("OPEN_ITEM_ID")
        if (openItemId != null) {
            viewModel.openItemById(openItemId)
        }

        if (intent.action == "com.example.ACTION_OPEN_FOLIO_FOLDER" || intent.action == "com.example.ACTION_FOLIO_CAPTURE") {
            val name = intent.getStringExtra("FOLIO_FOLDER")
            lifecycleScope.launch {
                val exists = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    com.example.data.repository.CobaltRepository(applicationContext).getAllFolderEntitiesFlow().first().any { it.name == name }
                }
                if (!exists) pendingNavDestination.value = "widget_settings"
                else if (intent.action == "com.example.ACTION_OPEN_FOLIO_FOLDER") pendingNavDestination.value = "folder/${Uri.encode(name)}"
                else viewModel.startManualCapture(com.example.data.model.SavedItemType.TEXT, initialFolders = listOfNotNull(name))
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
            com.example.notes.TextFileIntents.isTextFile(intent, type)) {
            viewModel.importSharedTextFiles(com.example.notes.TextFileIntents.uris(intent))
        } else if (Intent.ACTION_SEND == action && type != null) {
            val textContent = intent.getStringExtra(Intent.EXTRA_TEXT)
            val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT)
            val mediaUri = androidx.core.content.IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
            viewModel.handleSharedIntent(type, textContent, mediaUri, subject)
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
                    com.example.data.remote.trakt.TraktAuthManager.getInstance(applicationContext).handleAuthCallback(data)
                }
            }
        } else if ("com.example.ACTION_QUICK_TEXT" == action) {
            viewModel.startManualCapture(com.example.data.model.SavedItemType.TEXT)
        } else if ("com.example.ACTION_QUICK_LINK" == action) {
            viewModel.startManualCapture(com.example.data.model.SavedItemType.LINK)
        } else if ("com.example.ACTION_QUICK_IMAGE" == action) {
            viewModel.startManualCapture(com.example.data.model.SavedItemType.IMAGE)
        } else if ("com.example.ACTION_QUICK_CODE" == action) {
            viewModel.startManualCapture(com.example.data.model.SavedItemType.CODE)
        } else if ("com.example.ACTION_QUICK_AUDIO" == action) {
            viewModel.startManualCapture(com.example.data.model.SavedItemType.AUDIO)
        } else if ("com.example.ACTION_QUICK_MEDIA" == action) {
            viewModel.openMediaSearchSheet()
        } else if ("com.example.ACTION_QUICK_OCR" == action) {
            val ocrIntent = Intent(this, OcrCaptureActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            startActivity(ocrIntent)
        } else if (intent.getStringExtra("NAVIGATE_TO") == "capture") {
            val captureType = when (intent.getStringExtra("CAPTURE_TYPE")?.lowercase()) {
                "link" -> com.example.data.model.SavedItemType.LINK
                "code" -> com.example.data.model.SavedItemType.CODE
                "image" -> com.example.data.model.SavedItemType.IMAGE
                "video" -> com.example.data.model.SavedItemType.VIDEO
                "audio" -> com.example.data.model.SavedItemType.AUDIO
                "media" -> com.example.data.model.SavedItemType.MEDIA
                else -> com.example.data.model.SavedItemType.TEXT
            }
            viewModel.startManualCapture(captureType)
        }
    }
}
