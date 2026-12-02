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

package com.hanan_bhatti.cobalt.ui.components.common

import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.hanan_bhatti.cobalt.core.performance.EffectivePerformanceProfile
import com.hanan_bhatti.cobalt.core.performance.MotionTier
import com.hanan_bhatti.cobalt.ui.theme.LocalIsDarkTheme
import kotlin.math.roundToInt

val LocalPerformanceProfile = staticCompositionLocalOf { EffectivePerformanceProfile.DEFAULT }

/**
 * Dark, theme-anchored backdrop scrim used whenever backdrop blur is disabled
 * (by user toggle, Battery Saver, thermal throttling, or low-end hardware).
 */
@Composable
fun cobaltBackdropFallbackColor(isDarkTheme: Boolean = LocalIsDarkTheme.current): Color {
    val base = MaterialTheme.colorScheme.scrim
    return if (isDarkTheme) {
        base.copy(alpha = 0.72f)
    } else {
        lerp(base, MaterialTheme.colorScheme.onSurface, 0.14f).copy(alpha = 0.56f)
    }
}

fun EffectivePerformanceProfile.scaledDurationMillis(baseMillis: Int, minMillis: Int = 80): Int {
    if (motionTier == MotionTier.MINIMAL || motionScale <= 0.01f) return 0
    return (baseMillis * motionScale).roundToInt().coerceAtLeast(minMillis)
}

fun <T> EffectivePerformanceProfile.adaptiveTween(
    durationMillis: Int,
    delayMillis: Int = 0,
    easing: Easing = FastOutSlowInEasing
): FiniteAnimationSpec<T> {
    if (motionTier == MotionTier.MINIMAL || motionScale <= 0.01f) return snap()
    val scaledDuration = scaledDurationMillis(durationMillis)
    val scaledDelay = if (delayMillis > 0 && motionTier == MotionTier.FULL) delayMillis else 0
    return tween(durationMillis = scaledDuration, delayMillis = scaledDelay, easing = easing)
}

fun <T> EffectivePerformanceProfile.adaptiveSpring(
    dampingRatio: Float = Spring.DampingRatioNoBouncy,
    stiffness: Float = Spring.StiffnessMedium,
    reducedTweenMillis: Int = 140
): FiniteAnimationSpec<T> = when (motionTier) {
    MotionTier.MINIMAL -> snap()
    MotionTier.REDUCED -> tween(durationMillis = reducedTweenMillis, easing = FastOutSlowInEasing)
    MotionTier.BALANCED -> spring(
        dampingRatio = dampingRatio.coerceAtLeast(0.85f),
        stiffness = (stiffness * 1.25f).coerceAtMost(Spring.StiffnessHigh)
    )
    MotionTier.FULL -> spring(dampingRatio = dampingRatio, stiffness = stiffness)
}
