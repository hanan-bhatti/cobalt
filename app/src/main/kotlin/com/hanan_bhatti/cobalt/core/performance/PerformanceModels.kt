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

import android.os.PowerManager

enum class HardwareTier {
    LOW,
    MID,
    HIGH
}

enum class PerformanceTier(val level: Int) {
    MINIMAL(0),
    LOW_POWER(1),
    BALANCED(2),
    ULTRA(3)
}

enum class MotionTier(val level: Int) {
    MINIMAL(0),
    REDUCED(1),
    BALANCED(2),
    FULL(3)
}

enum class PerformanceModePreference {
    AUTO,
    QUALITY,
    BATTERY_SAVER,
    ULTRA_LIGHT
}

enum class BatterySaverBlurPolicy {
    AUTO_DISABLE,
    ALWAYS_KEEP
}

data class HardwareCapabilities(
    val hardwareTier: HardwareTier = HardwareTier.MID,
    val sdkInt: Int = 31,
    val totalRamMb: Long = 4096L,
    val memoryClassMb: Int = 256,
    val cpuCores: Int = 8,
    val isLowRamDevice: Boolean = false,
    val mediaPerformanceClass: Int = 0,
    val displayRefreshRateHz: Float = 60f
) {
    val supportsGpuBlur: Boolean
        get() = sdkInt >= android.os.Build.VERSION_CODES.S && !isLowRamDevice && totalRamMb >= 2800L
}

data class LiveDeviceTelemetry(
    val isPowerSaveMode: Boolean = false,
    val batteryPercent: Int = 100,
    val isCharging: Boolean = false,
    val batteryTempCelsius: Float = 30.0f,
    val thermalStatus: Int = -1,
    val thermalHeadroom: Float? = null,
    val crossWindowBlurEnabled: Boolean = true,
    val systemAnimatorScale: Float = 1.0f,
    val jankRatePercent: Float = 0f,
    val recentSampledFrames: Int = 0,
    val recentJankyFrames: Int = 0,
    val severeJankCount: Int = 0
) {
    fun thermalStatusLabel(): String = when {
        thermalStatus < 0 -> "Battery sensor (${String.format(java.util.Locale.US, "%.1f", batteryTempCelsius)}°C)"
        thermalStatus == PowerManager.THERMAL_STATUS_NONE -> "Normal"
        thermalStatus == PowerManager.THERMAL_STATUS_LIGHT -> "Light"
        thermalStatus == PowerManager.THERMAL_STATUS_MODERATE -> "Moderate"
        thermalStatus == PowerManager.THERMAL_STATUS_SEVERE -> "Severe"
        thermalStatus == PowerManager.THERMAL_STATUS_CRITICAL -> "Critical"
        thermalStatus == PowerManager.THERMAL_STATUS_EMERGENCY -> "Emergency"
        thermalStatus >= PowerManager.THERMAL_STATUS_SHUTDOWN -> "Shutdown"
        else -> "Unknown ($thermalStatus)"
    }
}

data class EffectivePerformanceProfile(
    val tier: PerformanceTier = PerformanceTier.ULTRA,
    val motionTier: MotionTier = MotionTier.FULL,
    val blurAllowed: Boolean = true,
    val windowBlurAllowed: Boolean = true,
    val allowLiquidGlass: Boolean = true,
    val allowAnimatedScreenBlur: Boolean = true,
    val allowOffscreenEffects: Boolean = true,
    val allowInfiniteAnimations: Boolean = true,
    val allowPhysicsLoops: Boolean = true,
    val allowSharedBounds: Boolean = true,
    val maxBlurRadiusDp: Int = 50,
    val hazeQualityFraction: Float = 1.0f,
    val motionScale: Float = 1.0f,
    val activeReason: String = "Optimal conditions"
) {
    companion object {
        val DEFAULT = EffectivePerformanceProfile()
    }
}
