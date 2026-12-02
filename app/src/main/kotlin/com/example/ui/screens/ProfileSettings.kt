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

package com.example.ui.screens

import androidx.compose.ui.res.stringResource
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.util.AppFeatureFlags
import com.example.data.repository.SettingsRepository
import com.example.ui.components.CollapsibleCommonTopBar
import com.example.ui.components.ExpressiveSearchableModelSelectorItem
import com.example.ui.components.ExpressiveSegmentedChoiceItem
import com.example.ui.components.ExpressiveSettingsGroup
import com.example.ui.components.ExpressiveSettingsNavigationItem
import com.example.ui.components.SettingsSubsectionHeader
import com.example.ui.components.ExpressiveSettingsSelectorItem
import com.example.ui.components.ExpressiveSettingsSliderItem
import com.example.ui.components.ExpressiveSettingsSwitchItem
import com.example.ui.components.connectedPillShape
import com.example.ui.components.rememberCollapsibleTopBarState
import com.example.ui.viewmodel.CobaltViewModel
import com.example.utils.DevicePerformance

/**
 * Settings Categories representing distinct configuration areas in Cobalt.
 * Inspired by PixelPlayer's Material 3 Expressive category architecture.
 */
enum class SettingsCategory(
    @androidx.annotation.StringRes val titleRes: Int,
    @androidx.annotation.StringRes val subtitleRes: Int,
    val iconRes: Int
) {
    APPEARANCE(
        titleRes = R.string.profile_category_appearance,
        subtitleRes = R.string.profile_settings_subtitle_themes_dynamic_wallpaper_palette_and_frosted_blur,
        iconRes = R.drawable.ic_settings_appearance
    ),
    ORGANIZATION(
        titleRes = R.string.profile_category_organization,
        subtitleRes = R.string.profile_settings_subtitle_folder_ranking_adaptive_suggestions_and_activity_heatm,
        iconRes = R.drawable.ic_custom_organization
    ),
    REMINDERS(
        titleRes = R.string.profile_category_reminders,
        subtitleRes = R.string.profile_settings_subtitle_self_learning_resurfacing_for_neglected_notes_and_fold,
        iconRes = R.drawable.ic_custom_reminder
    ),
    INTELLIGENCE(
        titleRes = R.string.profile_category_intelligence,
        subtitleRes = R.string.profile_settings_subtitle_providers_text_capture_and_voice_notes,
        iconRes = R.drawable.ic_custom_ai_brain
    ),
    FLOATING_DOCK(
        titleRes = R.string.profile_category_floating_dock,
        subtitleRes = R.string.profile_settings_subtitle_screen_edge_handle_instant_ocr_trigger_and_physics,
        iconRes = R.drawable.ic_settings_floating_dock
    ),
    WIDGETS(
        titleRes = R.string.profile_category_widgets,
        subtitleRes = R.string.profile_settings_subtitle_preview_personalize_and_place_your_collections,
        iconRes = R.drawable.ic_settings_widgets
    ),
    STORAGE_RECOVERY(
        titleRes = R.string.profile_category_storage_recovery,
        subtitleRes = R.string.profile_settings_subtitle_saved_notes_draft_recovery_trash_saved_history_and_cac,
        iconRes = R.drawable.ic_custom_storage
    ),
    DATA_MIGRATION(
        titleRes = R.string.profile_category_data_migration,
        subtitleRes = R.string.profile_settings_subtitle_note_storage_update_and_verification_results,
        iconRes = R.drawable.ic_custom_sync
    ),
    WEB_COMPANION(
        titleRes = R.string.profile_category_web_companion,
        subtitleRes = R.string.profile_settings_subtitle_local_browser_access_rotating_pin_lan_sync,
        iconRes = R.drawable.ic_custom_globe
    ),
    SYSTEM_HEALTH(
        titleRes = R.string.profile_category_system_health,
        subtitleRes = R.string.profile_settings_subtitle_battery_settings_and_background_updates,
        iconRes = R.drawable.ic_settings_system_health
    )
}

/**
 * Dual-tone color mapping for Category avatar badges matching PixelPlayer's style.
 * Uses high-contrast, vibrant, and theme-harmonized pairs for pristine clarity in both Light and Dark themes.
 */
fun getSettingsCategoryColors(category: SettingsCategory, isDark: Boolean): Pair<Color, Color> {
    val accent = when (category) {
        SettingsCategory.APPEARANCE -> com.example.ui.theme.MainSettingsAccent.APPEARANCE
        SettingsCategory.ORGANIZATION -> com.example.ui.theme.MainSettingsAccent.NOTES_FOLDERS
        SettingsCategory.REMINDERS -> com.example.ui.theme.MainSettingsAccent.REMINDERS
        SettingsCategory.INTELLIGENCE -> com.example.ui.theme.MainSettingsAccent.AI_MODELS
        SettingsCategory.FLOATING_DOCK -> com.example.ui.theme.MainSettingsAccent.SIDE_DOCK
        SettingsCategory.WIDGETS -> com.example.ui.theme.MainSettingsAccent.WIDGETS
        SettingsCategory.STORAGE_RECOVERY -> com.example.ui.theme.MainSettingsAccent.STORAGE
        SettingsCategory.DATA_MIGRATION -> com.example.ui.theme.MainSettingsAccent.IMPORT_EXPORT
        SettingsCategory.WEB_COMPANION -> com.example.ui.theme.MainSettingsAccent.WEB_COMPANION
        SettingsCategory.SYSTEM_HEALTH -> com.example.ui.theme.MainSettingsAccent.BACKGROUND_ACTIVITY
    }
    return accent.colors(isDark).let { it.container to it.icon }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun SettingsCategory.badgePolygon() = when (this) {
    SettingsCategory.APPEARANCE -> MaterialShapes.Flower
    SettingsCategory.ORGANIZATION -> MaterialShapes.Cookie4Sided
    SettingsCategory.REMINDERS -> MaterialShapes.Sunny
    SettingsCategory.INTELLIGENCE -> MaterialShapes.SoftBurst
    SettingsCategory.FLOATING_DOCK -> MaterialShapes.Pill
    SettingsCategory.WIDGETS -> MaterialShapes.Cookie7Sided
    SettingsCategory.STORAGE_RECOVERY -> MaterialShapes.Clover4Leaf
    SettingsCategory.DATA_MIGRATION -> MaterialShapes.Slanted
    SettingsCategory.WEB_COMPANION -> MaterialShapes.Gem
    SettingsCategory.SYSTEM_HEALTH -> MaterialShapes.Cookie12Sided
}

/**
 * 88dp Category Card with 56dp dual-tone expressive shape avatar, title, subtitle, and chevron.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveCategoryItem(
    category: SettingsCategory,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp)
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val colors = remember(category, isDark) { getSettingsCategoryColors(category, isDark) }
    val badgeShape = category.badgePolygon().toShape()

    Surface(
        onClick = onClick,
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier
            .fillMaxWidth()
            .height(88.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(56.dp)
                    .clip(badgeShape)
                    .background(colors.first)
            ) {
                Icon(
                    painter = painterResource(id = category.iconRes),
                    contentDescription = null,
                    tint = colors.second,
                    modifier = Modifier.size(26.dp)
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(category.titleRes),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(category.subtitleRes),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Icon(
                painter = painterResource(id = R.drawable.ic_custom_chevron_right),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * Main Settings Screen featuring PixelPlayer's collapsible hero header
 * and modular Category Cards leading to dedicated subpages.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: CobaltViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToCategory: ((SettingsCategory) -> Unit)? = null,
    onNavigateToEdgePanelSettings: (() -> Unit)? = null,
    onNavigateToWidgetSettings: (() -> Unit)? = null,
    onNavigateToEdgeAnimSettings: (() -> Unit)? = null,
    onNavigateToGeminiUsage: (() -> Unit)? = null,
    onNavigateToArchiveSettings: (() -> Unit)? = null,
    onNavigateToRemindersSettings: (() -> Unit)? = null,
    onNavigateToTextFontsSettings: (() -> Unit)? = null,
    onNavigateToBlurSettings: (() -> Unit)? = null,
    onNavigateToPerformanceSettings: (() -> Unit)? = null,
    onNavigateToScreeningWidgetSettings: (() -> Unit)? = null
) {
    var selectedCategory by remember { mutableStateOf<SettingsCategory?>(null) }
    var showEdgePanelSettings by remember { mutableStateOf(false) }
    var showWidgetSettings by remember { mutableStateOf(false) }
    var showScreeningWidgetSettings by remember { mutableStateOf(false) }
    var showEdgeAnimSettings by remember { mutableStateOf(false) }
    var showTextFontsSettings by remember { mutableStateOf(false) }
    var showBlurSettings by remember { mutableStateOf(false) }
    var showPerformanceSettings by remember { mutableStateOf(false) }

    BackHandler(enabled = (onNavigateToCategory == null && selectedCategory != null) || (onNavigateToEdgePanelSettings == null && showEdgePanelSettings) || (onNavigateToWidgetSettings == null && showWidgetSettings) || (onNavigateToScreeningWidgetSettings == null && showScreeningWidgetSettings) || (onNavigateToEdgeAnimSettings == null && showEdgeAnimSettings) || (onNavigateToTextFontsSettings == null && showTextFontsSettings) || (onNavigateToBlurSettings == null && showBlurSettings) || (onNavigateToPerformanceSettings == null && showPerformanceSettings)) {
        when {
            showPerformanceSettings -> showPerformanceSettings = false
            showScreeningWidgetSettings -> showScreeningWidgetSettings = false
            showBlurSettings -> showBlurSettings = false
            showTextFontsSettings -> showTextFontsSettings = false
            showEdgeAnimSettings -> showEdgeAnimSettings = false
            showWidgetSettings -> showWidgetSettings = false
            showEdgePanelSettings -> showEdgePanelSettings = false
            selectedCategory != null -> selectedCategory = null
        }
    }

    if (showPerformanceSettings && onNavigateToPerformanceSettings == null) {
        PerformanceSettingsScreen(viewModel = viewModel, onNavigateBack = { showPerformanceSettings = false })
        return
    }

    if (showBlurSettings && onNavigateToBlurSettings == null) {
        BlurSettingsScreen(
            viewModel = viewModel,
            onNavigateBack = { showBlurSettings = false },
            onNavigateToPerformanceSettings = onNavigateToPerformanceSettings ?: { showPerformanceSettings = true }
        )
        return
    }

    if (showTextFontsSettings && onNavigateToTextFontsSettings == null) {
        TextAndFontsSettingsScreen(viewModel = viewModel, onNavigateBack = { showTextFontsSettings = false })
        return
    }

    if (showEdgePanelSettings && !showEdgeAnimSettings && onNavigateToEdgePanelSettings == null) {
        EdgePanelSettingsScreen(viewModel = viewModel, onNavigateBack = { showEdgePanelSettings = false },
            onNavigateToAnimation = onNavigateToEdgeAnimSettings ?: { showEdgeAnimSettings = true })
        return
    }

    if (showWidgetSettings && onNavigateToWidgetSettings == null) {
        WidgetSettingsScreen(viewModel = viewModel, onNavigateBack = { showWidgetSettings = false })
        return
    }
    if (showScreeningWidgetSettings && onNavigateToScreeningWidgetSettings == null) {
        ScreeningWidgetSettingsScreen(viewModel, onNavigateBack = { showScreeningWidgetSettings = false })
        return
    }

    if (showEdgeAnimSettings && onNavigateToEdgeAnimSettings == null) {
        EdgePanelAnimationSettingsScreen(viewModel = viewModel, onNavigateBack = { showEdgeAnimSettings = false })
        return
    }

    if (selectedCategory != null && onNavigateToCategory == null) {
        SettingsCategoryDetailScreen(
            category = selectedCategory!!,
            viewModel = viewModel,
            onNavigateBack = { selectedCategory = null },
            onNavigateToEdgePanelSettings = onNavigateToEdgePanelSettings ?: { showEdgePanelSettings = true },
            onNavigateToWidgetSettings = onNavigateToWidgetSettings ?: { showWidgetSettings = true },
            onNavigateToScreeningWidgetSettings = onNavigateToScreeningWidgetSettings ?: { showScreeningWidgetSettings = true },
            onNavigateToEdgeAnimSettings = onNavigateToEdgeAnimSettings ?: { showEdgeAnimSettings = true },
            onNavigateToGeminiUsage = onNavigateToGeminiUsage ?: {},
            onNavigateToArchiveSettings = onNavigateToArchiveSettings ?: {},
            onNavigateToTextFontsSettings = onNavigateToTextFontsSettings ?: { showTextFontsSettings = true },
            onNavigateToBlurSettings = onNavigateToBlurSettings ?: { showBlurSettings = true },
            onNavigateToPerformanceSettings = onNavigateToPerformanceSettings ?: { showPerformanceSettings = true }
        )
        return
    }

    // Top-level Category Overview Screen
    val lazyListState = rememberLazyListState()
    val topBarState = rememberCollapsibleTopBarState(lazyListState, maxHeight = 170.dp)
    val density = LocalDensity.current

    val transitionState = remember { MutableTransitionState(false) }
    LaunchedEffect(Unit) { transitionState.targetState = true }
    val transition = rememberTransition(transitionState, label = "SettingsAppearTransition")
    val contentAlpha by transition.animateFloat(
        label = "ContentAlpha",
        transitionSpec = { tween(durationMillis = 350) }
    ) { if (it) 1f else 0f }
    val contentOffset by transition.animateDp(
        label = "ContentOffset",
        transitionSpec = { tween(durationMillis = 350, easing = FastOutSlowInEasing) }
    ) { if (it) 0.dp else 24.dp }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .nestedScroll(topBarState.nestedScrollConnection)
            .graphicsLayer {
                alpha = contentAlpha
                translationY = contentOffset.toPx()
            }
    ) {
        val currentTopBarHeightDp = with(density) { topBarState.heightPx.toDp() }
        val bottomNavPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

        LazyColumn(
            state = lazyListState,
            contentPadding = PaddingValues(
                top = currentTopBarHeightDp + 12.dp,
                start = 16.dp,
                end = 16.dp,
                bottom = bottomNavPadding + 88.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                ExpressiveSettingsGroup {
                    val categories = SettingsCategory.entries.filter {
                        it != SettingsCategory.WEB_COMPANION || AppFeatureFlags.webCompanion
                    }
                    val total = categories.size

                    categories.forEachIndexed { index, category ->
                        ExpressiveCategoryItem(
                            category = category,
                            onClick = {
                                if (category == SettingsCategory.ORGANIZATION && onNavigateToArchiveSettings != null) {
                                    onNavigateToArchiveSettings()
                                } else if (category == SettingsCategory.REMINDERS && onNavigateToRemindersSettings != null) {
                                    onNavigateToRemindersSettings()
                                } else if (onNavigateToCategory != null) {
                                    onNavigateToCategory(category)
                                } else {
                                    selectedCategory = category
                                }
                            },
                            shape = connectedPillShape(index, total)
                        )
                        if (index < total - 1) {
                            Spacer(modifier = Modifier.height(2.dp))
                        }
                    }
                }
            }
        }

        CollapsibleCommonTopBar(
            title = stringResource(com.example.R.string.settings_title),
            subtitle = stringResource(com.example.R.string.profile_settings_subtitle_preferences_intelligence_capture_dock),
            collapseFraction = topBarState.collapseFraction,
            headerHeight = currentTopBarHeightDp,
            onBackClick = onNavigateBack
        )
    }
}

/**
 * Dedicated Subpage for a single Settings Category.
 * Features its own collapsible header, informative tooltip headers, and connected capsules.
 */
@Composable
fun SettingsCategoryDetailScreen(
    category: SettingsCategory,
    viewModel: CobaltViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToEdgePanelSettings: () -> Unit,
    onNavigateToWidgetSettings: () -> Unit,
    onNavigateToEdgeAnimSettings: () -> Unit,
    onNavigateToGeminiUsage: () -> Unit = {},
    onNavigateToArchiveSettings: () -> Unit = {},
    onNavigateToRemindersSettings: () -> Unit = {},
    onNavigateToTextFontsSettings: () -> Unit = {},
    onNavigateToBlurSettings: () -> Unit = {},
    onNavigateToPerformanceSettings: () -> Unit = {},
    onNavigateToScreeningWidgetSettings: () -> Unit = {}
) {
    if (category == SettingsCategory.SYSTEM_HEALTH) {
        val perfProfile by viewModel.performanceProfile.collectAsState()
        val perfBadge = when (perfProfile.tier) {
            com.example.core.performance.PerformanceTier.ULTRA -> "Optimal"
            com.example.core.performance.PerformanceTier.BALANCED -> "Balanced"
            com.example.core.performance.PerformanceTier.LOW_POWER -> "Saving"
            com.example.core.performance.PerformanceTier.MINIMAL -> "Minimal"
        }
        BackgroundActivitySettingsScreen(
            onBack = onNavigateBack,
            onNavigateToPerformanceSettings = onNavigateToPerformanceSettings,
            performanceBadge = perfBadge
        )
        return
    }
    if (category == SettingsCategory.INTELLIGENCE) {
        AiModelsSettingsScreen(viewModel, onNavigateBack, onNavigateToGeminiUsage)
        return
    }
    if (category == SettingsCategory.APPEARANCE) {
        AppearanceSettingsScreen(
            viewModel = viewModel,
            onNavigateBack = onNavigateBack,
            onNavigateToTextFonts = onNavigateToTextFontsSettings,
            onNavigateToBlurSettings = onNavigateToBlurSettings
        )
        return
    }
    if (category == SettingsCategory.ORGANIZATION) {
        ArchiveOrganizationSettingsScreen(viewModel, onNavigateBack)
        return
    }
    if (category == SettingsCategory.STORAGE_RECOVERY) {
        NoteStorageManagementScreen(onBack = onNavigateBack)
        return
    }
    if (category == SettingsCategory.DATA_MIGRATION) {
        NoteMigrationScreen(startup = false, onDone = {}, onBack = onNavigateBack)
        return
    }
    if (category == SettingsCategory.WEB_COMPANION) {
        WebCompanionSettingsScreen(viewModel = viewModel, onNavigateBack = onNavigateBack)
        return
    }

    val context = LocalContext.current
    val lazyListState = rememberLazyListState()
    val topBarState = rememberCollapsibleTopBarState(lazyListState, maxHeight = 160.dp)
    val density = LocalDensity.current

    var hasOverlayPermission by remember { mutableStateOf(Settings.canDrawOverlays(context)) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasOverlayPermission = Settings.canDrawOverlays(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .nestedScroll(topBarState.nestedScrollConnection)
    ) {
        val currentTopBarHeightDp = with(density) { topBarState.heightPx.toDp() }
        val bottomNavPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

        LazyColumn(
            state = lazyListState,
            contentPadding = PaddingValues(
                top = currentTopBarHeightDp + 12.dp,
                start = 16.dp,
                end = 16.dp,
                bottom = bottomNavPadding + 88.dp
            ),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            when (category) {
                SettingsCategory.DATA_MIGRATION, SettingsCategory.STORAGE_RECOVERY, SettingsCategory.WEB_COMPANION -> Unit
                // ==========================================
                // SUBPAGE: APPEARANCE & DISPLAY
                // ==========================================
                SettingsCategory.APPEARANCE -> Unit

                // ==========================================
                // SUBPAGE: ARCHIVE & ORGANIZATION
                // ==========================================
                SettingsCategory.ORGANIZATION -> Unit

                // ==========================================
                // SUBPAGE: ADAPTIVE REMINDERS
                // ==========================================
                SettingsCategory.REMINDERS -> {
                    item {
                        SettingsSubsectionHeader(
                            title = stringResource(com.example.R.string.profile_settings_reminders_title),
                            description = stringResource(com.example.R.string.profile_settings_reminders_description),
                            tooltipText = stringResource(com.example.R.string.profile_settings_reminders_help)
                        )

                        ExpressiveSettingsGroup {
                            ExpressiveSettingsNavigationItem(
                                title = stringResource(com.example.R.string.profile_settings_reminders_schedule),
                                subtitle = stringResource(com.example.R.string.profile_settings_subtitle_delivery_time_sensitivity_notification_preview),
                                onClick = onNavigateToRemindersSettings,
                                shape = RoundedCornerShape(24.dp)
                            )
                        }
                    }
                }

                // ==========================================
                // SUBPAGE: INTELLIGENCE & GEMINI AI
                // ==========================================
                SettingsCategory.INTELLIGENCE -> Unit

                SettingsCategory.FLOATING_DOCK -> {
                    item {
                        SettingsSubsectionHeader(
                            title = stringResource(com.example.R.string.profile_settings_dock_title),
                            description = stringResource(com.example.R.string.profile_settings_dock_description),
                            tooltipText = stringResource(com.example.R.string.profile_settings_dock_help)
                        )

                        if (!hasOverlayPermission) {
                            ExpressiveSettingsGroup {
                                Surface(
                                    onClick = {
                                        val intent = Intent(
                                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                            Uri.parse("package:${context.packageName}")
                                        )
                                        context.startActivity(intent)
                                    },
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    shape = RoundedCornerShape(24.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.errorContainer),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_custom_warning_triangle),
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }

                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = stringResource(R.string.profile_settings_grant_overlay_permission),
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = stringResource(R.string.profile_settings_required_by_android_to_display_the_handle_over_other_ap),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }

                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.settings_action_open),
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1
                                                )
                                                Icon(
                                                    painter = painterResource(id = R.drawable.ic_custom_link_external),
                                                    contentDescription = null,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            val isEdgeDockEnabled by viewModel.settingsRepository.isFloatingOcrEnabled.collectAsState()
                            val totalItems = if (isEdgeDockEnabled) 3 else 1
                            var dockIdx = 0

                            ExpressiveSettingsGroup {
                                ExpressiveSettingsSwitchItem(
                                    title = stringResource(com.example.R.string.profile_settings_dock_switch),
                                    subtitle = stringResource(com.example.R.string.profile_settings_subtitle_show_docked_handle_on_screen_edge_for_fast_capture),
                                    checked = isEdgeDockEnabled,
                                    onCheckedChange = { enable ->
                                        viewModel.settingsRepository.setFloatingOcrEnabled(enable)
                                        val serviceIntent = Intent(context, com.example.CobaltSideDockService::class.java)
                                        if (enable) {
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                                context.startForegroundService(serviceIntent)
                                            } else {
                                                context.startService(serviceIntent)
                                            }
                                        } else {
                                            context.stopService(serviceIntent)
                                        }
                                    },
                                    shape = connectedPillShape(dockIdx++, totalItems)
                                )

                                if (isEdgeDockEnabled) {
                                    ExpressiveSettingsNavigationItem(
                                        title = stringResource(com.example.R.string.profile_settings_dock_position),
                                        subtitle = stringResource(com.example.R.string.profile_settings_subtitle_screen_edge_anchor_height_width_and_transparency),
                                        onClick = onNavigateToEdgePanelSettings,
                                        shape = connectedPillShape(dockIdx++, totalItems)
                                    )

                                    ExpressiveSettingsNavigationItem(
                                        title = stringResource(com.example.R.string.profile_settings_dock_motion),
                                        subtitle = stringResource(com.example.R.string.profile_settings_subtitle_spring_stiffness_bounce_damping_and_expand_animations),
                                        onClick = onNavigateToEdgeAnimSettings,
                                        shape = connectedPillShape(dockIdx++, totalItems)
                                    )
                                }
                            }
                        }
                    }
                }

                // ==========================================
                // SUBPAGE: HOME SCREEN WIDGETS
                // ==========================================
                SettingsCategory.WIDGETS -> {
                    item { WidgetGalleryList(viewModel, onOpenFolio = onNavigateToWidgetSettings, onOpenScreening = onNavigateToScreeningWidgetSettings) }
                }

                // ==========================================
                // SUBPAGE: SYSTEM & BACKGROUND HEALTH
                // ==========================================
                SettingsCategory.SYSTEM_HEALTH -> Unit
            }
        }

        CollapsibleCommonTopBar(
            title = stringResource(category.titleRes),
            subtitle = stringResource(category.subtitleRes),
            collapseFraction = topBarState.collapseFraction,
            headerHeight = currentTopBarHeightDp,
            onBackClick = onNavigateBack
        )
    }
}
