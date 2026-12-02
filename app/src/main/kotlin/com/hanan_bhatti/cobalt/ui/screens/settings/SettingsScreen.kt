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
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveCategoryItem
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsCategory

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
        SideDockSettingsScreen(viewModel = viewModel, onNavigateBack = { showEdgePanelSettings = false },
            onNavigateToAnimation = onNavigateToEdgeAnimSettings ?: { showEdgeAnimSettings = true })
        return
    }

    if (showWidgetSettings && onNavigateToWidgetSettings == null) {
        FolioWidgetSettingsScreen(viewModel = viewModel, onNavigateBack = { showWidgetSettings = false })
        return
    }
    if (showScreeningWidgetSettings && onNavigateToScreeningWidgetSettings == null) {
        ScreeningWidgetSettingsScreen(viewModel, onNavigateBack = { showScreeningWidgetSettings = false })
        return
    }

    if (showEdgeAnimSettings && onNavigateToEdgeAnimSettings == null) {
        SideDockAnimationSettingsScreen(viewModel = viewModel, onNavigateBack = { showEdgeAnimSettings = false })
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

        CollapsibleTopBar(
            title = stringResource(com.hanan_bhatti.cobalt.R.string.settings_title),
            subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.profile_settings_subtitle_preferences_intelligence_capture_dock),
            collapseFraction = topBarState.collapseFraction,
            headerHeight = currentTopBarHeightDp,
            onBackClick = onNavigateBack
        )
    }
}
