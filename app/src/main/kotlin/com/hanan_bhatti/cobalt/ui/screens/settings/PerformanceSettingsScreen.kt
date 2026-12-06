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

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.core.performance.BatterySaverBlurPolicy
import com.hanan_bhatti.cobalt.core.performance.MotionTier
import com.hanan_bhatti.cobalt.core.performance.PerformanceModePreference
import com.hanan_bhatti.cobalt.core.performance.PerformanceTier
import com.hanan_bhatti.cobalt.ui.components.common.CollapsibleTopBar
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSegmentedChoiceItem
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsGroup
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsSectionHeader
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsSwitchItem
import com.hanan_bhatti.cobalt.ui.components.common.LocalPerformanceProfile
import com.hanan_bhatti.cobalt.ui.components.common.adaptiveSpring
import com.hanan_bhatti.cobalt.ui.components.settings.connectedPillShape
import com.hanan_bhatti.cobalt.ui.components.common.rememberCollapsibleTopBarState
import com.hanan_bhatti.cobalt.ui.viewmodel.CobaltViewModel
import com.hanan_bhatti.cobalt.util.HapticManager
import kotlinx.coroutines.delay
import java.util.Locale

/**
 * Clean Material 3 Expressive Performance & Diagnostics subpage.
 * Uses progressive disclosure: glanceable status card + clear controls up front,
 * and a collapsed-by-default Device Diagnostics accordion that only polls while open.
 */
@Composable
fun PerformanceSettingsScreen(
    viewModel: CobaltViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    experimentalSettings: (@Composable () -> Unit)? = null
) {
    val context = LocalContext.current
    val performanceMode by viewModel.performanceMode.collectAsState()
    val batterySaverPolicy by viewModel.batterySaverBlurPolicy.collectAsState()
    val reduceAnimations by viewModel.reduceAnimations.collectAsState()
    val profile by viewModel.performanceProfile.collectAsState()
    val telemetry by viewModel.liveTelemetry.collectAsState()
    val hardware = viewModel.hardwareCapabilities
    val supportsBlur = hardware.supportsGpuBlur

    var showDiagnostics by rememberSaveable { mutableStateOf(false) }

    // Only poll thermal headroom / battery telemetry while the Diagnostics accordion is expanded.
    LaunchedEffect(showDiagnostics) {
        viewModel.refreshPerformanceDiagnostics()
        while (showDiagnostics) {
            delay(2_000L)
            viewModel.refreshPerformanceDiagnostics()
        }
    }

    val listState = rememberLazyListState()
    val topBarState = rememberCollapsibleTopBarState(listState, maxHeight = 148.dp)
    val topBarHeightDp = with(LocalDensity.current) { topBarState.heightPx.toDp() }
    val bottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    val autoLabel = stringResource(R.string.settings_performance_mode_auto)
    val qualityLabel = stringResource(R.string.settings_performance_mode_quality)
    val batteryLabel = stringResource(R.string.settings_performance_mode_battery)
    val ultraLightLabel = stringResource(R.string.settings_performance_mode_ultra_light)

    val selectedModeLabel = when (performanceMode) {
        PerformanceModePreference.AUTO -> autoLabel
        PerformanceModePreference.QUALITY -> qualityLabel
        PerformanceModePreference.BATTERY_SAVER -> batteryLabel
        PerformanceModePreference.ULTRA_LIGHT -> ultraLightLabel
    }
    val modeSubtitle = when (performanceMode) {
        PerformanceModePreference.AUTO -> stringResource(R.string.settings_performance_mode_auto_desc)
        PerformanceModePreference.QUALITY -> stringResource(R.string.settings_performance_mode_quality_desc)
        PerformanceModePreference.BATTERY_SAVER -> stringResource(R.string.settings_performance_mode_battery_desc)
        PerformanceModePreference.ULTRA_LIGHT -> stringResource(R.string.settings_performance_mode_ultra_light_desc)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .nestedScroll(topBarState.nestedScrollConnection)
    ) {
        CollapsibleTopBar(
            title = stringResource(R.string.settings_performance_title),
            subtitle = stringResource(R.string.settings_performance_subtitle),
            collapseFraction = topBarState.collapseFraction,
            headerHeight = topBarHeightDp,
            onBackClick = onNavigateBack
        )

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = bottomPadding + 28.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (experimentalSettings != null) item { experimentalSettings() }
            item(key = "perf_status_hero") {
                val heroHeadline = when (profile.tier) {
                    PerformanceTier.ULTRA -> "Running smoothly"
                    PerformanceTier.BALANCED -> "Balanced for smoothness"
                    PerformanceTier.LOW_POWER -> "Saving battery & heat"
                    PerformanceTier.MINIMAL -> "Ultra Light active"
                }
                val heroSubtitle = when (profile.tier) {
                    PerformanceTier.ULTRA -> if (supportsBlur) {
                        "Full visual effects and smooth motion are active."
                    } else {
                        "Clean solid surfaces and smooth motion are active."
                    }
                    else -> profile.activeReason
                }
                val visualsChip = when {
                    !supportsBlur -> "Solid"
                    !profile.blurAllowed -> "Solid"
                    profile.allowLiquidGlass -> "Liquid Glass"
                    else -> "Frosted"
                }
                val motionChip = when (profile.motionTier) {
                    MotionTier.FULL -> "Fluid"
                    MotionTier.BALANCED -> "Balanced"
                    MotionTier.REDUCED -> "Reduced"
                    MotionTier.MINIMAL -> "Minimal"
                }
                val deviceChip = if (telemetry.isPowerSaveMode) {
                    "Battery Saver"
                } else {
                    "${String.format(Locale.US, "%.0f", telemetry.batteryTempCelsius)}°C · ${telemetry.thermalStatusLabel()}"
                }

                val badgeBg = when (profile.tier) {
                    PerformanceTier.ULTRA -> MaterialTheme.colorScheme.primaryContainer
                    PerformanceTier.BALANCED -> MaterialTheme.colorScheme.secondaryContainer
                    PerformanceTier.LOW_POWER, PerformanceTier.MINIMAL -> MaterialTheme.colorScheme.tertiaryContainer
                }
                val badgeTint = when (profile.tier) {
                    PerformanceTier.ULTRA -> MaterialTheme.colorScheme.onPrimaryContainer
                    PerformanceTier.BALANCED -> MaterialTheme.colorScheme.onSecondaryContainer
                    PerformanceTier.LOW_POWER, PerformanceTier.MINIMAL -> MaterialTheme.colorScheme.onTertiaryContainer
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                color = badgeBg,
                                shape = CircleShape,
                                modifier = Modifier.size(42.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_blur_performance),
                                        contentDescription = null,
                                        tint = badgeTint,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = heroHeadline,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = heroSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatusPillChip(label = "Visuals", value = visualsChip)
                            StatusPillChip(label = "Motion", value = motionChip)
                            StatusPillChip(label = "Device", value = deviceChip)
                        }
                    }
                }
            }

            item(key = "perf_controls_header") {
                ExpressiveSettingsSectionHeader(
                    title = stringResource(R.string.settings_performance_section_controls)
                )
            }

            item(key = "perf_controls_group") {
                val totalRows = if (supportsBlur) 3 else 2
                ExpressiveSettingsGroup {
                    ExpressiveSegmentedChoiceItem(
                        title = stringResource(R.string.settings_performance_mode),
                        subtitle = modeSubtitle,
                        options = listOf(autoLabel, qualityLabel, batteryLabel, ultraLightLabel),
                        selectedOption = selectedModeLabel,
                        onOptionSelected = { chosen ->
                            HapticManager.performClick(context)
                            val next = when (chosen) {
                                qualityLabel -> PerformanceModePreference.QUALITY
                                batteryLabel -> PerformanceModePreference.BATTERY_SAVER
                                ultraLightLabel -> PerformanceModePreference.ULTRA_LIGHT
                                else -> PerformanceModePreference.AUTO
                            }
                            viewModel.setPerformanceMode(next)
                        },
                        leadingIcon = {
                            Icon(
                                painter = painterResource(R.drawable.ic_blur_performance),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        shape = connectedPillShape(0, totalRows)
                    )

                    if (supportsBlur) {
                        ExpressiveSettingsSwitchItem(
                            title = stringResource(R.string.settings_performance_battery_switch),
                            subtitle = stringResource(R.string.settings_performance_battery_switch_desc),
                            checked = batterySaverPolicy == BatterySaverBlurPolicy.AUTO_DISABLE,
                            onCheckedChange = { disable ->
                                viewModel.setBatterySaverBlurPolicy(
                                    if (disable) BatterySaverBlurPolicy.AUTO_DISABLE
                                    else BatterySaverBlurPolicy.ALWAYS_KEEP
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    painter = painterResource(R.drawable.ic_custom_battery_power),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            shape = connectedPillShape(1, totalRows),
                            compact = true
                        )
                    }

                    ExpressiveSettingsSwitchItem(
                        title = stringResource(R.string.settings_performance_reduce_animations),
                        subtitle = stringResource(R.string.settings_performance_reduce_animations_desc),
                        checked = reduceAnimations,
                        onCheckedChange = viewModel::setReduceAnimations,
                        leadingIcon = {
                            Icon(
                                painter = painterResource(R.drawable.ic_settings_appearance),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        shape = connectedPillShape(if (supportsBlur) 2 else 1, totalRows),
                        compact = true
                    )
                }
            }

            item(key = "perf_diagnostics_accordion") {
                val perfProfile = LocalPerformanceProfile.current
                val chevronRotation by animateFloatAsState(
                    targetValue = if (showDiagnostics) 180f else 0f,
                    animationSpec = perfProfile.adaptiveSpring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    ),
                    label = "diagnosticsChevron"
                )

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .animateContentSize(
                            animationSpec = perfProfile.adaptiveSpring(
                                dampingRatio = 0.88f,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        )
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    HapticManager.performClick(context)
                                    showDiagnostics = !showDiagnostics
                                }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_settings_system_health),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.settings_performance_section_telemetry),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(R.string.settings_performance_diagnostics_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                painter = painterResource(R.drawable.ic_custom_chevron_down),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .size(20.dp)
                                    .graphicsLayer { rotationZ = chevronRotation }
                            )
                        }

                        if (showDiagnostics) {
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                            )
                            val headroomText = telemetry.thermalHeadroom?.let {
                                String.format(Locale.US, "%.2f", it)
                            } ?: "N/A"
                            val batteryStateText = buildString {
                                append("${telemetry.batteryPercent}%")
                                if (telemetry.isCharging) append(" · Charging")
                                if (telemetry.isPowerSaveMode) append(" · Battery Saver ON")
                            }
                            val jankText = if (telemetry.recentSampledFrames > 0) {
                                "${String.format(Locale.US, "%.1f", telemetry.jankRatePercent)}% (${telemetry.recentJankyFrames}/${telemetry.recentSampledFrames}, ${telemetry.severeJankCount} severe)"
                            } else {
                                "Sampling..."
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                DiagnosticMetricRow(
                                    label = "Hardware",
                                    value = "${hardware.hardwareTier.name} · ${hardware.totalRamMb} MB · ${hardware.cpuCores} cores"
                                )
                                DiagnosticMetricRow(
                                    label = "Display",
                                    value = "${hardware.displayRefreshRateHz.toInt()} Hz · API ${hardware.sdkInt}"
                                )
                                DiagnosticMetricRow(
                                    label = "Thermal",
                                    value = "${telemetry.thermalStatusLabel()} · ${String.format(Locale.US, "%.1f", telemetry.batteryTempCelsius)}°C (Headroom $headroomText)"
                                )
                                DiagnosticMetricRow(
                                    label = "Battery",
                                    value = batteryStateText
                                )
                                DiagnosticMetricRow(
                                    label = "Frame Drops",
                                    value = jankText
                                )
                                DiagnosticMetricRow(
                                    label = "OS Blur / Scale",
                                    value = "${if (telemetry.crossWindowBlurEnabled) "Allowed" else "Blocked"} · ${String.format(Locale.US, "%.2fx", telemetry.systemAnimatorScale)}"
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(
                                        onClick = {
                                            HapticManager.performClick(context)
                                            viewModel.refreshPerformanceDiagnostics()
                                        }
                                    ) {
                                        Text(stringResource(R.string.settings_performance_refresh))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusPillChip(
    label: String,
    value: String
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = CircleShape,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "$label:",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun DiagnosticMetricRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = 12.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f, fill = false)
        )
    }
}
