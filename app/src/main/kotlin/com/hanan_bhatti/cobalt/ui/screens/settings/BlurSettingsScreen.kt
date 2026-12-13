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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import com.hanan_bhatti.cobalt.util.AppFeatureFlags
import com.hanan_bhatti.cobalt.ui.components.common.KoboldWhatsNewOverlay
import com.hanan_bhatti.cobalt.ui.components.common.WhatsNewCatalog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.ui.components.common.CobaltBlurSettings
import com.hanan_bhatti.cobalt.ui.components.common.CobaltBlurSurfaceStyle
import com.hanan_bhatti.cobalt.ui.components.common.CobaltGlassSurfaceProfile
import com.hanan_bhatti.cobalt.ui.components.common.CollapsibleTopBar
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSegmentedChoiceItem
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsActionItem
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsGroup
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsNavigationItem
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsSectionHeader
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsSwitchItem
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveTypographySliderItem
import com.hanan_bhatti.cobalt.ui.components.common.LocalCobaltBlurSettings
import com.hanan_bhatti.cobalt.ui.components.common.cobaltHazeEffect
import com.hanan_bhatti.cobalt.ui.components.settings.connectedPillShape
import com.hanan_bhatti.cobalt.ui.components.common.rememberCollapsibleTopBarState
import com.hanan_bhatti.cobalt.ui.theme.CategoryCode
import com.hanan_bhatti.cobalt.ui.theme.CategoryImage
import com.hanan_bhatti.cobalt.ui.theme.CategoryLink
import com.hanan_bhatti.cobalt.ui.theme.CategoryMedia
import com.hanan_bhatti.cobalt.ui.theme.CategoryText
import com.hanan_bhatti.cobalt.ui.theme.LocalColorTheme
import com.hanan_bhatti.cobalt.ui.theme.LocalDynamicColorVariant
import com.hanan_bhatti.cobalt.ui.theme.LocalIsDarkTheme
import com.hanan_bhatti.cobalt.ui.theme.CobaltTheme
import com.hanan_bhatti.cobalt.ui.viewmodel.CobaltViewModel
import com.hanan_bhatti.cobalt.util.HapticManager
import com.hanan_bhatti.cobalt.core.performance.DevicePerformance
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlin.math.roundToInt

/**
 * Dedicated Blur Settings screen featuring a pinned interactive Light/Dark glass preview
 * and all Haze controls organized below.
 */
@Composable
fun BlurSettingsScreen(
    viewModel: CobaltViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToPerformanceSettings: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val repository = viewModel.settingsRepository
    val dynamicColor by repository.dynamicColor.collectAsState()
    val colorTheme = LocalColorTheme.current
    val dynamicColorVariant = LocalDynamicColorVariant.current
    val typography by viewModel.typographyPrefs.collectAsState()
    val forceDisableBlur by viewModel.forceDisableBlur.collectAsState()
    val blurRadius by viewModel.blurRadius.collectAsState()
    val blurOpacity by viewModel.blurOpacity.collectAsState()
    val blurSettings by viewModel.blurSettings.collectAsState()
    val context = LocalContext.current
    val appIsDark = LocalIsDarkTheme.current
    val canUseBlur = remember(context) { DevicePerformance.isDeviceCapableOfBlur(context) }
    val perfProfile by viewModel.performanceProfile.collectAsState()
    val batterySaverPolicy by viewModel.batterySaverBlurPolicy.collectAsState()
    val activeTierBadge = when (perfProfile.tier) {
        com.hanan_bhatti.cobalt.core.performance.PerformanceTier.ULTRA -> "Optimal"
        com.hanan_bhatti.cobalt.core.performance.PerformanceTier.BALANCED -> "Balanced"
        com.hanan_bhatti.cobalt.core.performance.PerformanceTier.LOW_POWER -> "Saving"
        com.hanan_bhatti.cobalt.core.performance.PerformanceTier.MINIMAL -> "Minimal"
    }

    var previewDark by rememberSaveable(appIsDark) { mutableStateOf(appIsDark) }
    var isPreviewCollapsed by rememberSaveable { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val topBarState = rememberCollapsibleTopBarState(listState, maxHeight = 148.dp)
    val topBarHeightDp = with(LocalDensity.current) { topBarState.heightPx.toDp() }
    val bottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        if (maxWidth >= 640.dp) {
            Column(Modifier.fillMaxSize()) {
                CollapsibleTopBar(
                    title = stringResource(R.string.settings_blur),
                    subtitle = stringResource(R.string.settings_blur_sheet_description),
                    collapseFraction = 1f,
                    headerHeight = 64.dp + statusTop,
                    onBackClick = onNavigateBack
                )
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(top = 8.dp, bottom = bottomPadding + 24.dp)
                    ) {
                        BlurLivePreviewSection(
                            previewDark = previewDark,
                            onPreviewDarkChanged = { previewDark = it },
                            useBlur = canUseBlur && !forceDisableBlur && perfProfile.blurAllowed,
                            blurSettings = blurSettings,
                            dynamicColor = dynamicColor,
                            colorTheme = colorTheme,
                            dynamicColorVariant = dynamicColorVariant,
                            typography = typography,
                            isCompact = false
                        )
                    }
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.weight(1.2f),
                        contentPadding = PaddingValues(top = 8.dp, bottom = bottomPadding + 28.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        blurSettingsItems(
                            viewModel = viewModel,
                            canUseBlur = canUseBlur,
                            forceDisableBlur = forceDisableBlur,
                            blurRadius = blurRadius,
                            blurOpacity = blurOpacity,
                            blurSettings = blurSettings,
                            activeTierLabel = activeTierBadge,
                            disableInBatterySaver = batterySaverPolicy == com.hanan_bhatti.cobalt.core.performance.BatterySaverBlurPolicy.AUTO_DISABLE,
                            onDisableInBatterySaverChanged = { disable ->
                                viewModel.setBatterySaverBlurPolicy(
                                    if (disable) com.hanan_bhatti.cobalt.core.performance.BatterySaverBlurPolicy.AUTO_DISABLE
                                    else com.hanan_bhatti.cobalt.core.performance.BatterySaverBlurPolicy.ALWAYS_KEEP
                                )
                            },
                            onNavigateToPerformanceSettings = onNavigateToPerformanceSettings
                        )
                    }
                }
            }
        } else {
            val isShortScreen = maxHeight < 760.dp
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(topBarState.nestedScrollConnection)
            ) {
                CollapsibleTopBar(
                    title = stringResource(R.string.settings_blur),
                    subtitle = stringResource(R.string.settings_blur_sheet_description),
                    collapseFraction = topBarState.collapseFraction,
                    headerHeight = topBarHeightDp,
                    onBackClick = onNavigateBack
                )
                BlurLivePreviewSection(
                    previewDark = previewDark,
                    onPreviewDarkChanged = { previewDark = it },
                    useBlur = canUseBlur && !forceDisableBlur && perfProfile.blurAllowed,
                    blurSettings = blurSettings,
                    dynamicColor = dynamicColor,
                    colorTheme = colorTheme,
                    dynamicColorVariant = dynamicColorVariant,
                    typography = typography,
                    isCompact = isShortScreen,
                    isCollapsed = isPreviewCollapsed,
                    onToggleCollapse = { isPreviewCollapsed = !isPreviewCollapsed },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 6.dp,
                        bottom = bottomPadding + 28.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    blurSettingsItems(
                        viewModel = viewModel,
                        canUseBlur = canUseBlur,
                        forceDisableBlur = forceDisableBlur,
                        blurRadius = blurRadius,
                        blurOpacity = blurOpacity,
                        blurSettings = blurSettings,
                        activeTierLabel = activeTierBadge,
                        disableInBatterySaver = batterySaverPolicy == com.hanan_bhatti.cobalt.core.performance.BatterySaverBlurPolicy.AUTO_DISABLE,
                        onDisableInBatterySaverChanged = { disable ->
                            viewModel.setBatterySaverBlurPolicy(
                                if (disable) com.hanan_bhatti.cobalt.core.performance.BatterySaverBlurPolicy.AUTO_DISABLE
                                else com.hanan_bhatti.cobalt.core.performance.BatterySaverBlurPolicy.ALWAYS_KEEP
                            )
                        },
                        onNavigateToPerformanceSettings = onNavigateToPerformanceSettings
                    )
                }
            }
        }
        val seenWhatsNewKeys by viewModel.seenWhatsNewKeys.collectAsState()
        val blurWhatsNew = remember(canUseBlur) {
            WhatsNewCatalog.entryFor(WhatsNewCatalog.SCREEN_BLUR, supportsBlur = canUseBlur)
        }
        if (blurWhatsNew != null) {
            KoboldWhatsNewOverlay(
                visible = AppFeatureFlags.whatsNew && blurWhatsNew.key !in seenWhatsNewKeys,
                eyebrow = blurWhatsNew.eyebrow,
                title = blurWhatsNew.title,
                body = blurWhatsNew.body,
                demo = blurWhatsNew.demo,
                onDismiss = { viewModel.markWhatsNewSeen(blurWhatsNew.key) }
            )
        }
    }
}

private fun LazyListScope.blurSettingsItems(
    viewModel: CobaltViewModel,
    canUseBlur: Boolean,
    forceDisableBlur: Boolean,
    blurRadius: Int,
    blurOpacity: Float,
    blurSettings: CobaltBlurSettings,
    activeTierLabel: String,
    disableInBatterySaver: Boolean,
    onDisableInBatterySaverChanged: (Boolean) -> Unit,
    onNavigateToPerformanceSettings: () -> Unit
) {
    item(key = "blur_master_toggle") {
        ExpressiveSettingsGroup {
            ExpressiveSettingsSwitchItem(
                title = stringResource(R.string.settings_enable_blur),
                subtitle = stringResource(
                    if (canUseBlur) R.string.settings_enable_blur_description else R.string.settings_blur_unavailable
                ),
                checked = canUseBlur && !forceDisableBlur,
                enabled = canUseBlur,
                onCheckedChange = { viewModel.setForceDisableBlur(!it) },
                compact = true
            )
        }
    }

    if (canUseBlur && !forceDisableBlur) {
        val isLiquidGlass = blurSettings.surfaceStyle == CobaltBlurSurfaceStyle.LIQUID_GLASS

        item(key = "blur_header_style") {
            ExpressiveSettingsSectionHeader(
                title = stringResource(R.string.settings_blur_section_style)
            )
        }

        item(key = "blur_surface_style") {
            val frostedLabel = stringResource(R.string.settings_blur_surface_frosted)
            val liquidGlassLabel = stringResource(R.string.settings_blur_surface_liquid_glass)
            val squircleLabel = stringResource(R.string.settings_blur_profile_squircle)
            val circleLabel = stringResource(R.string.settings_blur_profile_circle)
            val concaveLabel = stringResource(R.string.settings_blur_profile_concave)
            val lipLabel = stringResource(R.string.settings_blur_profile_lip)
            val styleRows = if (isLiquidGlass) 2 else 1
            ExpressiveSettingsGroup {
                ExpressiveSegmentedChoiceItem(
                    title = stringResource(R.string.settings_blur_surface_style),
                    options = listOf(frostedLabel, liquidGlassLabel),
                    selectedOption = if (isLiquidGlass) liquidGlassLabel else frostedLabel,
                    onOptionSelected = { selected ->
                        viewModel.setBlurSurfaceStyle(
                            if (selected == liquidGlassLabel) CobaltBlurSurfaceStyle.LIQUID_GLASS
                            else CobaltBlurSurfaceStyle.FROSTED
                        )
                    },
                    leadingIcon = {
                        Icon(
                            painter = painterResource(R.drawable.ic_blur_surface_style),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    shape = connectedPillShape(0, styleRows)
                )
                if (isLiquidGlass) {
                    ExpressiveSegmentedChoiceItem(
                        title = stringResource(R.string.settings_blur_glass_profile),
                        options = listOf(squircleLabel, circleLabel, concaveLabel, lipLabel),
                        selectedOption = when (blurSettings.glassSurfaceProfile) {
                            CobaltGlassSurfaceProfile.SQUIRCLE -> squircleLabel
                            CobaltGlassSurfaceProfile.CIRCLE -> circleLabel
                            CobaltGlassSurfaceProfile.CONCAVE -> concaveLabel
                            CobaltGlassSurfaceProfile.LIP -> lipLabel
                        },
                        onOptionSelected = { selected ->
                            val profile = when (selected) {
                                circleLabel -> CobaltGlassSurfaceProfile.CIRCLE
                                concaveLabel -> CobaltGlassSurfaceProfile.CONCAVE
                                lipLabel -> CobaltGlassSurfaceProfile.LIP
                                else -> CobaltGlassSurfaceProfile.SQUIRCLE
                            }
                            viewModel.setBlurGlassSurfaceProfile(profile)
                        },
                        leadingIcon = {
                            Icon(
                                painter = painterResource(R.drawable.ic_blur_refraction),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        shape = connectedPillShape(1, styleRows)
                    )
                }
            }
        }

        item(key = "blur_header_tuning") {
            ExpressiveSettingsSectionHeader(
                title = stringResource(R.string.settings_blur_section_tuning)
            )
        }

        item(key = "blur_tuning_sliders") {
            val totalRows = if (isLiquidGlass) 5 else 4
            ExpressiveSettingsGroup {
                if (isLiquidGlass) {
                    ExpressiveTypographySliderItem(
                        title = stringResource(R.string.settings_blur_glass_refraction),
                        value = blurSettings.glassRefraction,
                        valueDisplay = stringResource(R.string.settings_code_percent_value, (blurSettings.glassRefraction * 100).roundToInt()),
                        valueRange = 0f..1.0f,
                        onValueChange = viewModel::setBlurGlassRefraction,
                        leadingIcon = {
                            Icon(
                                painter = painterResource(R.drawable.ic_blur_refraction),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        shape = connectedPillShape(0, totalRows),
                        compact = true
                    )
                    ExpressiveTypographySliderItem(
                        title = stringResource(R.string.settings_blur_glass_frost),
                        value = blurSettings.glassBlurRadiusDp.toFloat(),
                        valueDisplay = stringResource(R.string.settings_dp_value, blurSettings.glassBlurRadiusDp),
                        valueRange = 0f..28f,
                        onValueChange = { viewModel.setBlurGlassRadius(it.roundToInt()) },
                        leadingIcon = {
                            Icon(
                                painter = painterResource(R.drawable.ic_settings_blur),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        shape = connectedPillShape(1, totalRows),
                        compact = true
                    )
                    ExpressiveTypographySliderItem(
                        title = stringResource(R.string.settings_tint_strength),
                        value = blurOpacity.coerceIn(0f, 0.60f),
                        valueDisplay = stringResource(R.string.settings_code_percent_value, (blurOpacity.coerceIn(0f, 0.60f) * 100).roundToInt()),
                        valueRange = 0f..0.60f,
                        onValueChange = viewModel::setBlurOpacity,
                        leadingIcon = {
                            Icon(
                                painter = painterResource(R.drawable.ic_blur_tint),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        shape = connectedPillShape(2, totalRows),
                        compact = true
                    )
                    ExpressiveTypographySliderItem(
                        title = stringResource(R.string.settings_blur_specular_shine),
                        value = blurSettings.glassSpecular,
                        valueDisplay = stringResource(R.string.settings_code_percent_value, (blurSettings.glassSpecular * 100).roundToInt()),
                        valueRange = 0f..1.0f,
                        onValueChange = viewModel::setBlurGlassSpecular,
                        leadingIcon = {
                            Icon(
                                painter = painterResource(R.drawable.ic_blur_vibrancy),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        shape = connectedPillShape(3, totalRows),
                        compact = true
                    )
                    ExpressiveTypographySliderItem(
                        title = stringResource(R.string.settings_blur_glass_chromatic),
                        value = blurSettings.glassChromatic,
                        valueDisplay = stringResource(R.string.settings_code_percent_value, (blurSettings.glassChromatic * 100).roundToInt()),
                        valueRange = 0f..1.0f,
                        onValueChange = viewModel::setBlurGlassChromatic,
                        leadingIcon = {
                            Icon(
                                painter = painterResource(R.drawable.ic_blur_chromatic),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        shape = connectedPillShape(4, totalRows),
                        compact = true
                    )
                } else {
                    ExpressiveTypographySliderItem(
                        title = stringResource(R.string.settings_blur_softness),
                        value = blurRadius.toFloat().coerceIn(4f, 50f),
                        valueDisplay = stringResource(R.string.settings_dp_value, blurRadius),
                        valueRange = 4f..50f,
                        onValueChange = { viewModel.setBlurRadius(it.roundToInt()) },
                        leadingIcon = {
                            Icon(
                                painter = painterResource(R.drawable.ic_settings_blur),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        shape = connectedPillShape(0, totalRows),
                        compact = true
                    )
                    ExpressiveTypographySliderItem(
                        title = stringResource(R.string.settings_tint_strength),
                        value = blurOpacity.coerceIn(0.05f, 0.80f),
                        valueDisplay = stringResource(R.string.settings_code_percent_value, (blurOpacity.coerceIn(0.05f, 0.80f) * 100).roundToInt()),
                        valueRange = 0.05f..0.80f,
                        onValueChange = viewModel::setBlurOpacity,
                        leadingIcon = {
                            Icon(
                                painter = painterResource(R.drawable.ic_blur_tint),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        shape = connectedPillShape(1, totalRows),
                        compact = true
                    )
                    ExpressiveTypographySliderItem(
                        title = stringResource(R.string.settings_blur_vibrancy),
                        value = blurSettings.vibrancy,
                        valueDisplay = stringResource(R.string.settings_code_percent_value, (blurSettings.vibrancy * 100).roundToInt()),
                        valueRange = 0f..1.0f,
                        onValueChange = viewModel::setBlurVibrancy,
                        leadingIcon = {
                            Icon(
                                painter = painterResource(R.drawable.ic_blur_vibrancy),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        shape = connectedPillShape(2, totalRows),
                        compact = true
                    )
                    ExpressiveTypographySliderItem(
                        title = stringResource(R.string.settings_blur_grain),
                        value = blurSettings.noiseFactor,
                        valueDisplay = stringResource(R.string.settings_code_percent_value, ((blurSettings.noiseFactor / 0.45f) * 100).roundToInt()),
                        valueRange = 0f..0.45f,
                        onValueChange = viewModel::setBlurNoiseFactor,
                        leadingIcon = {
                            Icon(
                                painter = painterResource(R.drawable.ic_blur_grain),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        shape = connectedPillShape(3, totalRows),
                        compact = true
                    )
                }
            }
        }

        item(key = "blur_header_performance") {
            ExpressiveSettingsSectionHeader(
                title = stringResource(R.string.settings_blur_section_performance)
            )
        }

        item(key = "blur_performance_and_backdrop") {
            ExpressiveSettingsGroup {
                ExpressiveSettingsSwitchItem(
                    title = stringResource(R.string.settings_blur_dialog_backdrop),
                    subtitle = stringResource(R.string.settings_blur_dialog_backdrop_desc),
                    checked = blurSettings.dialogBackdropBlurEnabled,
                    onCheckedChange = viewModel::setBlurDialogBackdropEnabled,
                    leadingIcon = {
                        Icon(
                            painter = painterResource(R.drawable.ic_blur_backdrop),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    shape = connectedPillShape(0, 3),
                    compact = true
                )
                ExpressiveSettingsSwitchItem(
                    title = stringResource(R.string.settings_performance_battery_switch),
                    subtitle = stringResource(R.string.settings_performance_battery_switch_desc),
                    checked = disableInBatterySaver,
                    onCheckedChange = onDisableInBatterySaverChanged,
                    leadingIcon = {
                        Icon(
                            painter = painterResource(R.drawable.ic_custom_battery_power),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    shape = connectedPillShape(1, 3),
                    compact = true
                )
                ExpressiveSettingsNavigationItem(
                    title = stringResource(R.string.settings_performance_title),
                    subtitle = stringResource(R.string.settings_performance_nav_summary),
                    trailingBadge = activeTierLabel,
                    leadingIcon = {
                        Icon(
                            painter = painterResource(R.drawable.ic_blur_performance),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    onClick = onNavigateToPerformanceSettings,
                    shape = connectedPillShape(2, 3),
                    compact = true
                )
            }
        }

        item(key = "blur_reset_action") {
            val context = LocalContext.current
            ExpressiveSettingsGroup {
                ExpressiveSettingsActionItem(
                    title = stringResource(R.string.settings_blur_reset),
                    actionLabel = stringResource(R.string.settings_blur_reset),
                    onClick = {
                        HapticManager.performClick(context)
                        viewModel.resetBlurSettings()
                    },
                    shape = connectedPillShape(0, 1)
                )
            }
        }
    }
}

@Composable
private fun BlurLivePreviewSection(
    previewDark: Boolean,
    onPreviewDarkChanged: (Boolean) -> Unit,
    useBlur: Boolean,
    blurSettings: CobaltBlurSettings,
    dynamicColor: Boolean,
    colorTheme: com.hanan_bhatti.cobalt.ui.theme.AppColorTheme,
    dynamicColorVariant: com.hanan_bhatti.cobalt.ui.theme.DynamicColorVariant,
    typography: com.hanan_bhatti.cobalt.data.model.TypographyPrefs,
    isCompact: Boolean = false,
    isCollapsed: Boolean = false,
    onToggleCollapse: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(
                animationSpec = spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow)
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(if (isCollapsed) 0.dp else 10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Text(
                        text = stringResource(R.string.settings_blur_preview_label),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (!isCollapsed) {
                        Text(
                            text = stringResource(R.string.settings_blur_preview_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PreviewLightDarkSwitch(
                        isDark = previewDark,
                        onToggle = onPreviewDarkChanged
                    )
                    if (onToggleCollapse != null) {
                        val chevronRot by animateFloatAsState(
                            targetValue = if (isCollapsed) 0f else 180f,
                            animationSpec = spring(dampingRatio = 0.85f, stiffness = 480f),
                            label = "previewCollapseChevron"
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = CircleShape,
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .clickable {
                                    HapticManager.performClick(context)
                                    onToggleCollapse()
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_custom_chevron_down),
                                    contentDescription = stringResource(
                                        if (isCollapsed) R.string.settings_blur_preview_show
                                        else R.string.settings_blur_preview_hide
                                    ),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .size(16.dp)
                                        .graphicsLayer { rotationZ = chevronRot }
                                )
                            }
                        }
                    }
                }
            }

            if (!isCollapsed) {
                CobaltTheme(
                    darkTheme = previewDark,
                    dynamicColor = dynamicColor,
                    colorTheme = colorTheme,
                    dynamicColorVariant = dynamicColorVariant,
                    typographyPrefs = typography
                ) {
                    CompositionLocalProvider(LocalCobaltBlurSettings provides blurSettings) {
                        BlurInteractiveViewport(
                            isDark = previewDark,
                            useBlur = useBlur,
                            blurSettings = blurSettings,
                            viewportHeight = if (isCompact) 156.dp else 194.dp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewLightDarkSwitch(
    isDark: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lightA11y = stringResource(R.string.settings_blur_preview_light_a11y)
    val darkA11y = stringResource(R.string.settings_blur_preview_dark_a11y)

    val thumbOffset by animateDpAsState(
        targetValue = if (isDark) 38.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "previewThemeThumb"
    )
    val sunScale by animateFloatAsState(
        targetValue = if (!isDark) 1.08f else 0.90f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 440f),
        label = "previewSunScale"
    )
    val moonScale by animateFloatAsState(
        targetValue = if (isDark) 1.08f else 0.90f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 440f),
        label = "previewMoonScale"
    )
    val sunTint by animateColorAsState(
        targetValue = if (!isDark) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(180),
        label = "previewSunTint"
    )
    val moonTint by animateColorAsState(
        targetValue = if (isDark) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(180),
        label = "previewMoonTint"
    )

    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = modifier
            .width(80.dp)
            .height(38.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(3.dp)
        ) {
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .size(width = 36.dp, height = 32.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
            )
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .semantics {
                            role = Role.RadioButton
                            selected = !isDark
                            contentDescription = lightA11y
                        }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            if (isDark) {
                                HapticManager.performClick(context)
                                onToggle(false)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_settings_sun),
                        contentDescription = lightA11y,
                        tint = sunTint,
                        modifier = Modifier
                            .size(16.dp)
                            .graphicsLayer {
                                scaleX = sunScale
                                scaleY = sunScale
                            }
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .semantics {
                            role = Role.RadioButton
                            selected = isDark
                            contentDescription = darkA11y
                        }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            if (!isDark) {
                                HapticManager.performClick(context)
                                onToggle(true)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_settings_moon),
                        contentDescription = darkA11y,
                        tint = moonTint,
                        modifier = Modifier
                            .size(16.dp)
                            .graphicsLayer {
                                scaleX = moonScale
                                scaleY = moonScale
                            }
                    )
                }
            }
        }
    }
}

private data class BlurPreviewSampleCard(
    val iconRes: Int,
    val accent: Color,
    val title: String,
    val subtitle: String,
    val tag: String
)

@Composable
private fun BlurInteractiveViewport(
    isDark: Boolean,
    useBlur: Boolean,
    blurSettings: CobaltBlurSettings,
    viewportHeight: Dp = 194.dp
) {
    val hazeState = remember { HazeState() }
    val scrollState = rememberScrollState(initial = 40)
    val surfaceBg = MaterialTheme.colorScheme.background
    val cardBg = MaterialTheme.colorScheme.surfaceContainer
    val outlineColor = MaterialTheme.colorScheme.outlineVariant

    val cards = remember {
        listOf(
            BlurPreviewSampleCard(
                iconRes = R.drawable.ic_custom_link,
                accent = CategoryLink,
                title = "Design Systems & Glass",
                subtitle = "https://cobalt.notes/blur-spec",
                tag = "LINK"
            ),
            BlurPreviewSampleCard(
                iconRes = R.drawable.ic_custom_movie,
                accent = CategoryMedia,
                title = "Atmospheric Cinema",
                subtitle = "4K HDR · Watchlist Collection",
                tag = "MEDIA"
            ),
            BlurPreviewSampleCard(
                iconRes = R.drawable.ic_custom_code,
                accent = CategoryCode,
                title = "RenderPipeline.kt",
                subtitle = "HazeInputScale.Fixed(0.25f)",
                tag = "CODE"
            ),
            BlurPreviewSampleCard(
                iconRes = R.drawable.ic_custom_image,
                accent = CategoryImage,
                title = "Wallpaper References",
                subtitle = "Chromatic gradients & grain",
                tag = "IMAGE"
            ),
            BlurPreviewSampleCard(
                iconRes = R.drawable.ic_custom_text,
                accent = CategoryText,
                title = "Typography Notes",
                subtitle = "Optical contrast & hierarchy",
                tag = "NOTE"
            )
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(viewportHeight)
            .clip(RoundedCornerShape(18.dp))
            .background(surfaceBg)
    ) {
        // Backdrop marked as hazeSource: rich color blobs + crisp lines + draggable cards
        Box(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(hazeState)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val blobAlpha = if (isDark) 0.56f else 0.44f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(CategoryLink.copy(alpha = blobAlpha), Color.Transparent),
                        center = Offset(size.width * 0.16f, size.height * 0.28f),
                        radius = size.width * 0.42f
                    ),
                    center = Offset(size.width * 0.16f, size.height * 0.28f),
                    radius = size.width * 0.42f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(CategoryMedia.copy(alpha = blobAlpha), Color.Transparent),
                        center = Offset(size.width * 0.52f, size.height * 0.62f),
                        radius = size.width * 0.44f
                    ),
                    center = Offset(size.width * 0.52f, size.height * 0.62f),
                    radius = size.width * 0.44f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(CategoryText.copy(alpha = blobAlpha * 0.9f), Color.Transparent),
                        center = Offset(size.width * 0.86f, size.height * 0.26f),
                        radius = size.width * 0.36f
                    ),
                    center = Offset(size.width * 0.86f, size.height * 0.26f),
                    radius = size.width * 0.36f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(CategoryCode.copy(alpha = blobAlpha * 0.85f), Color.Transparent),
                        center = Offset(size.width * 0.82f, size.height * 0.84f),
                        radius = size.width * 0.32f
                    ),
                    center = Offset(size.width * 0.82f, size.height * 0.84f),
                    radius = size.width * 0.32f
                )
                // Crisp subtle grid lines so Blur amount and Render quality are easy to judge
                val stepY = size.height / 5f
                val gridTint = outlineColor.copy(alpha = if (isDark) 0.28f else 0.42f)
                for (i in 1..4) {
                    drawLine(
                        color = gridTint,
                        start = Offset(0f, stepY * i),
                        end = Offset(size.width, stepY * i),
                        strokeWidth = 1.dp.toPx()
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .horizontalScroll(scrollState)
                    .padding(horizontal = 12.dp, vertical = 22.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                cards.forEach { sample ->
                    Surface(
                        color = cardBg.copy(alpha = if (isDark) 0.88f else 0.92f),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, sample.accent.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .width(154.dp)
                            .height(142.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(10.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .background(sample.accent.copy(alpha = 0.22f), RoundedCornerShape(9.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        painter = painterResource(sample.iconRes),
                                        contentDescription = null,
                                        tint = sample.accent,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                                Text(
                                    text = sample.tag,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = sample.accent
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(26.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(
                                                sample.accent.copy(alpha = 0.85f),
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
                                            )
                                        )
                                    )
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = sample.title,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                                Text(
                                    text = sample.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // Foreground Glass #1: Top floating status/search bar pill
        val surfaceColor = MaterialTheme.colorScheme.surfaceContainerHigh
        val glassModifier: @Composable (Modifier, RoundedCornerShape?) -> Modifier = { base, shape ->
            if (useBlur) {
                base.cobaltHazeEffect(
                    hazeState = hazeState,
                    surfaceColor = surfaceColor,
                    settings = blurSettings,
                    glassShape = shape
                )
            } else {
                base.background(surfaceColor)
            }
        }

        Row(
            modifier = glassModifier(
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .fillMaxWidth()
                    .clip(CircleShape),
                CircleShape
            )
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_custom_search),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = stringResource(R.string.settings_blur),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            val activeRadius = if (blurSettings.surfaceStyle == CobaltBlurSurfaceStyle.LIQUID_GLASS) {
                blurSettings.glassBlurRadiusDp
            } else {
                blurSettings.blurRadiusDp
            }
            Text(
                text = "$activeRadius dp",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
        }

        // Foreground Glass #2: Mini Cobalt floating bottom bar + action button
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = glassModifier(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(28.dp)),
                    RoundedCornerShape(28.dp)
                )
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.primary, CircleShape)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_nav_home_bold),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.settings_home),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimary,
                        maxLines = 1
                    )
                }
                listOf(
                    R.drawable.ic_nav_search_outline,
                    R.drawable.ic_nav_media_outline,
                    R.drawable.ic_nav_folders_outline,
                    R.drawable.ic_nav_settings_outline
                ).forEach { navIcon ->
                    Icon(
                        painter = painterResource(navIcon),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .padding(horizontal = 5.dp, vertical = 6.dp)
                            .size(16.dp)
                    )
                }
            }

            Box(
                modifier = glassModifier(
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape),
                    CircleShape
                ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_custom_plus),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
