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

package com.hanan_bhatti.cobalt.core.performance

import android.content.Context
import android.os.PowerManager
import android.os.SystemClock
import android.view.Window
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Central adaptive device-performance engine with anti-flapping hysteresis.
 *
 * Downgrades immediately when thermal throttling (>= THERMAL_STATUS_MODERATE or >= 45 C),
 * frame drops (20%–30% for Balanced, > 30% for Low Power), or Battery Saver occurs,
 * and smoothly upgrades back to normal once clean conditions hold for [RECOVERY_HOLD_MS].
 */
class AdaptivePerformanceEngine private constructor(context: Context) {

    companion object {
        private const val RECOVERY_HOLD_MS = 15_000L
        private const val WARM_BATTERY_TEMP_C = 45.0f
        private const val SEVERE_BATTERY_TEMP_C = 48.0f
        private const val COOL_RECOVERY_TEMP_C = 43.0f
        private const val MODERATE_JANK_PERCENT = 20.0f
        private const val RECOVERY_JANK_PERCENT = 12.0f
        private const val MIN_JANK_SAMPLES = 60
        private const val MIN_SEVERE_JANK_COUNT = 8

        @Volatile
        private var instance: AdaptivePerformanceEngine? = null

        fun get(context: Context): AdaptivePerformanceEngine {
            return instance ?: synchronized(this) {
                instance ?: AdaptivePerformanceEngine(context.applicationContext).also { instance = it }
            }
        }
    }

    private val collector = DeviceTelemetryCollector(context)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val jankMonitor = FrameJankMonitor { rate, sampled, janky, severe ->
        collector.updateFrameMetrics(rate, sampled, janky, severe)
    }

    val hardware: HardwareCapabilities = collector.hardware
    val telemetry: StateFlow<LiveDeviceTelemetry> = collector.telemetry

    private val _profile = MutableStateFlow(EffectivePerformanceProfile.DEFAULT)
    val profile: StateFlow<EffectivePerformanceProfile> = _profile.asStateFlow()

    @Volatile
    private var modePreference = PerformanceModePreference.AUTO

    @Volatile
    private var batterySaverPolicy = BatterySaverBlurPolicy.AUTO_DISABLE

    @Volatile
    private var forceDisableBlur = false

    @Volatile
    private var reduceAnimations = false

    private var currentAutoTier: PerformanceTier =
        if (hardware.supportsGpuBlur && hardware.hardwareTier != HardwareTier.LOW) {
            PerformanceTier.ULTRA
        } else {
            PerformanceTier.MINIMAL
        }
    private var recoveryCleanSinceMs: Long = 0L

    init {
        collector.start()
        recompute(immediatePolicyChange = true)
        scope.launch {
            collector.telemetry.collect {
                recompute(immediatePolicyChange = false)
            }
        }
    }

    fun attachWindow(window: Window) {
        jankMonitor.attach(window)
    }

    fun detachWindow(window: Window) {
        jankMonitor.detach(window)
    }

    fun refreshDiagnostics() {
        collector.refreshNow()
        recompute(immediatePolicyChange = false)
    }

    fun updateUserControls(
        mode: PerformanceModePreference,
        batterySaverBlurPolicy: BatterySaverBlurPolicy,
        forceDisableBlur: Boolean,
        reduceAnimations: Boolean = this.reduceAnimations
    ) {
        val changed = mode != modePreference ||
            batterySaverPolicy != batterySaverBlurPolicy ||
            forceDisableBlur != this.forceDisableBlur ||
            reduceAnimations != this.reduceAnimations
        modePreference = mode
        batterySaverPolicy = batterySaverBlurPolicy
        this.forceDisableBlur = forceDisableBlur
        this.reduceAnimations = reduceAnimations
        if (changed) {
            recoveryCleanSinceMs = 0L
            recompute(immediatePolicyChange = true)
        }
    }

    private fun recompute(immediatePolicyChange: Boolean) {
        val t = collector.telemetry.value
        val (targetTier, reason) = evaluateAutoTarget(t)
        val now = SystemClock.elapsedRealtime()

        val effectiveTier = when (modePreference) {
            PerformanceModePreference.ULTRA_LIGHT -> PerformanceTier.MINIMAL
            PerformanceModePreference.BATTERY_SAVER -> PerformanceTier.LOW_POWER
            PerformanceModePreference.QUALITY -> {
                if (hardware.supportsGpuBlur) PerformanceTier.ULTRA else PerformanceTier.MINIMAL
            }
            PerformanceModePreference.AUTO -> {
                if (immediatePolicyChange || targetTier.level <= currentAutoTier.level) {
                    recoveryCleanSinceMs = 0L
                    currentAutoTier = targetTier
                } else if (isRecoverySafe(t)) {
                    if (recoveryCleanSinceMs == 0L) {
                        recoveryCleanSinceMs = now
                    } else if (now - recoveryCleanSinceMs >= RECOVERY_HOLD_MS) {
                        currentAutoTier = stepUpOneTier(currentAutoTier, targetTier)
                        recoveryCleanSinceMs = if (currentAutoTier == targetTier) 0L else now
                    }
                } else {
                    recoveryCleanSinceMs = 0L
                }
                currentAutoTier
            }
        }

        val effectiveReason = when (modePreference) {
            PerformanceModePreference.ULTRA_LIGHT -> "Manual Ultra Light mode"
            PerformanceModePreference.BATTERY_SAVER -> "Manual Battery Saver mode"
            PerformanceModePreference.QUALITY ->
                if (hardware.supportsGpuBlur) "Manual High Quality mode" else "Hardware lacks GPU blur support"
            PerformanceModePreference.AUTO -> reason
        }

        _profile.value = buildProfile(effectiveTier, t, effectiveReason)
    }

    private fun evaluateAutoTarget(t: LiveDeviceTelemetry): Pair<PerformanceTier, String> {
        if (!hardware.supportsGpuBlur || hardware.hardwareTier == HardwareTier.LOW) {
            return PerformanceTier.MINIMAL to "Low-end / legacy hardware"
        }
        if (t.thermalStatus >= PowerManager.THERMAL_STATUS_CRITICAL) {
            return PerformanceTier.MINIMAL to "Critical thermal throttling"
        }
        if (t.isPowerSaveMode && batterySaverPolicy == BatterySaverBlurPolicy.AUTO_DISABLE) {
            return PerformanceTier.LOW_POWER to "Battery Saver active"
        }
        if (!t.isCharging && t.batteryPercent in 1..15) {
            return PerformanceTier.LOW_POWER to "Critical battery (${t.batteryPercent}%)"
        }
        if (t.thermalStatus >= PowerManager.THERMAL_STATUS_SEVERE || t.batteryTempCelsius >= SEVERE_BATTERY_TEMP_C) {
            return PerformanceTier.LOW_POWER to "High device heat (${String.format(java.util.Locale.US, "%.1f", t.batteryTempCelsius)}°C)"
        }

        val moderateThermal = t.thermalStatus == PowerManager.THERMAL_STATUS_MODERATE ||
            t.batteryTempCelsius >= WARM_BATTERY_TEMP_C ||
            (t.thermalHeadroom ?: 0f) >= 0.85f
        if (moderateThermal) {
            return PerformanceTier.BALANCED to "Warm device (${String.format(java.util.Locale.US, "%.1f", t.batteryTempCelsius)}°C)"
        }
        // Frame drops step down to BALANCED only (never disable blur/animations outright on capable hardware).
        if (t.recentSampledFrames >= MIN_JANK_SAMPLES &&
            t.jankRatePercent >= MODERATE_JANK_PERCENT &&
            t.severeJankCount >= MIN_SEVERE_JANK_COUNT
        ) {
            return PerformanceTier.BALANCED to "Frame drops (${t.jankRatePercent.toInt()}% jank)"
        }
        return PerformanceTier.ULTRA to "Optimal conditions"
    }

    private fun isRecoverySafe(t: LiveDeviceTelemetry): Boolean {
        val coolEnough = (t.thermalStatus < PowerManager.THERMAL_STATUS_MODERATE) &&
            t.batteryTempCelsius < COOL_RECOVERY_TEMP_C &&
            (t.thermalHeadroom ?: 0f) < 0.75f
        val smoothEnough = t.recentSampledFrames < MIN_JANK_SAMPLES || t.jankRatePercent < RECOVERY_JANK_PERCENT
        val powerOk = (!t.isPowerSaveMode || batterySaverPolicy == BatterySaverBlurPolicy.ALWAYS_KEEP) &&
            (t.isCharging || t.batteryPercent > 18)
        return coolEnough && smoothEnough && powerOk
    }

    private fun stepUpOneTier(current: PerformanceTier, target: PerformanceTier): PerformanceTier {
        val nextLevel = (current.level + 1).coerceAtMost(target.level)
        return PerformanceTier.entries.first { it.level == nextLevel }
    }

    private fun buildProfile(
        tier: PerformanceTier,
        t: LiveDeviceTelemetry,
        reason: String
    ): EffectivePerformanceProfile {
        val systemReduced = t.systemAnimatorScale == 0f
        val baseBlurAllowed = !forceDisableBlur && hardware.supportsGpuBlur && tier.level >= PerformanceTier.BALANCED.level
        val blurAllowed = if (modePreference == PerformanceModePreference.AUTO &&
            t.isPowerSaveMode &&
            batterySaverPolicy == BatterySaverBlurPolicy.AUTO_DISABLE
        ) {
            false
        } else {
            baseBlurAllowed
        }
        val windowBlurAllowed = blurAllowed && t.crossWindowBlurEnabled

        val motionTier = when {
            systemReduced -> MotionTier.MINIMAL
            tier == PerformanceTier.MINIMAL -> MotionTier.MINIMAL
            tier == PerformanceTier.LOW_POWER || reduceAnimations -> MotionTier.REDUCED
            tier == PerformanceTier.BALANCED -> MotionTier.BALANCED
            else -> MotionTier.FULL
        }

        val motionScale = when {
            systemReduced -> 0f
            motionTier == MotionTier.MINIMAL -> 0f
            motionTier == MotionTier.REDUCED -> 0.55f
            motionTier == MotionTier.BALANCED -> 0.85f
            else -> 1.0f
        } * t.systemAnimatorScale.coerceIn(0f, 2f)

        return EffectivePerformanceProfile(
            tier = tier,
            motionTier = motionTier,
            blurAllowed = blurAllowed,
            windowBlurAllowed = windowBlurAllowed,
            allowLiquidGlass = blurAllowed && tier == PerformanceTier.ULTRA,
            allowAnimatedScreenBlur = blurAllowed && tier == PerformanceTier.ULTRA,
            allowOffscreenEffects = tier.level >= PerformanceTier.BALANCED.level,
            allowInfiniteAnimations = motionTier.level >= MotionTier.BALANCED.level,
            allowPhysicsLoops = motionTier.level >= MotionTier.BALANCED.level,
            allowSharedBounds = motionTier.level >= MotionTier.BALANCED.level,
            maxBlurRadiusDp = when (tier) {
                PerformanceTier.ULTRA -> 50
                PerformanceTier.BALANCED -> 24
                PerformanceTier.LOW_POWER, PerformanceTier.MINIMAL -> 0
            },
            hazeQualityFraction = when (tier) {
                PerformanceTier.ULTRA -> 1.0f
                PerformanceTier.BALANCED -> 0.60f
                PerformanceTier.LOW_POWER, PerformanceTier.MINIMAL -> 0.25f
            },
            motionScale = motionScale,
            activeReason = if (systemReduced) "System animations disabled" else reason
        )
    }
}
