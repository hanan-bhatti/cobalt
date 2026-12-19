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

package com.hanan_bhatti.cobalt.ui.screens.settings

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
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.util.AppFeatureFlags
import com.hanan_bhatti.cobalt.data.repository.SettingsRepository
import com.hanan_bhatti.cobalt.ui.components.common.CollapsibleTopBar
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSearchableModelSelectorItem
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSegmentedChoiceItem
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsGroup
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsNavigationItem
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsSubsectionHeader
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsSelectorItem
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsSliderItem
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsSwitchItem
import com.hanan_bhatti.cobalt.ui.components.settings.connectedPillShape
import com.hanan_bhatti.cobalt.ui.components.common.rememberCollapsibleTopBarState
import com.hanan_bhatti.cobalt.ui.viewmodel.CobaltViewModel
import com.hanan_bhatti.cobalt.core.performance.DevicePerformance
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsCategory
import com.hanan_bhatti.cobalt.ui.components.settings.WidgetGalleryList
import com.hanan_bhatti.cobalt.ui.screens.notes.NoteMigrationScreen
import com.hanan_bhatti.cobalt.ui.screens.notes.NoteStorageManagementScreen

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
    if (category == SettingsCategory.SECURITY) {
        SecuritySettingsScreen(viewModel = viewModel, onNavigateBack = onNavigateBack)
        return
    }
    if (category == SettingsCategory.SYSTEM_HEALTH) {
        val perfProfile by viewModel.performanceProfile.collectAsState()
        val perfBadge = when (perfProfile.tier) {
            com.hanan_bhatti.cobalt.core.performance.PerformanceTier.ULTRA -> "Optimal"
            com.hanan_bhatti.cobalt.core.performance.PerformanceTier.BALANCED -> "Balanced"
            com.hanan_bhatti.cobalt.core.performance.PerformanceTier.LOW_POWER -> "Saving"
            com.hanan_bhatti.cobalt.core.performance.PerformanceTier.MINIMAL -> "Minimal"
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
                            title = stringResource(com.hanan_bhatti.cobalt.R.string.profile_settings_reminders_title),
                            description = stringResource(com.hanan_bhatti.cobalt.R.string.profile_settings_reminders_description),
                            tooltipText = stringResource(com.hanan_bhatti.cobalt.R.string.profile_settings_reminders_help)
                        )

                        ExpressiveSettingsGroup {
                            ExpressiveSettingsNavigationItem(
                                title = stringResource(com.hanan_bhatti.cobalt.R.string.profile_settings_reminders_schedule),
                                subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.profile_settings_subtitle_delivery_time_sensitivity_notification_preview),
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
                            title = stringResource(com.hanan_bhatti.cobalt.R.string.profile_settings_dock_title),
                            description = stringResource(com.hanan_bhatti.cobalt.R.string.profile_settings_dock_description),
                            tooltipText = stringResource(com.hanan_bhatti.cobalt.R.string.profile_settings_dock_help)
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
                                    title = stringResource(com.hanan_bhatti.cobalt.R.string.profile_settings_dock_switch),
                                    subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.profile_settings_subtitle_show_docked_handle_on_screen_edge_for_fast_capture),
                                    checked = isEdgeDockEnabled,
                                    onCheckedChange = { enable ->
                                        viewModel.settingsRepository.setFloatingOcrEnabled(enable)
                                        val serviceIntent = Intent(context, com.hanan_bhatti.cobalt.CobaltSideDockService::class.java)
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
                                        title = stringResource(com.hanan_bhatti.cobalt.R.string.profile_settings_dock_position),
                                        subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.profile_settings_subtitle_screen_edge_anchor_height_width_and_transparency),
                                        onClick = onNavigateToEdgePanelSettings,
                                        shape = connectedPillShape(dockIdx++, totalItems)
                                    )

                                    ExpressiveSettingsNavigationItem(
                                        title = stringResource(com.hanan_bhatti.cobalt.R.string.profile_settings_dock_motion),
                                        subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.profile_settings_subtitle_spring_stiffness_bounce_damping_and_expand_animations),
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
                SettingsCategory.SYSTEM_HEALTH, SettingsCategory.SECURITY -> Unit
            }
        }

        CollapsibleTopBar(
            title = stringResource(category.titleRes),
            subtitle = stringResource(category.subtitleRes),
            collapseFraction = topBarState.collapseFraction,
            headerHeight = currentTopBarHeightDp,
            onBackClick = onNavigateBack
        )
    }
}
