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

package com.hanan_bhatti.cobalt.ui.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.ui.graphics.TransformOrigin

// Curva Emphasized oficial de Material 3 (la que usan los Pixel contemporáneos)
val M3EmphasizedEasing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)
const val AOSP_TRANSITION_DURATION = 350

// Equivale a sud_slide_next_in
fun sharedAxisEnterTransition(motionTier: com.hanan_bhatti.cobalt.core.performance.MotionTier = com.hanan_bhatti.cobalt.core.performance.MotionTier.FULL): EnterTransition {
    return when (motionTier) {
        com.hanan_bhatti.cobalt.core.performance.MotionTier.MINIMAL -> EnterTransition.None
        com.hanan_bhatti.cobalt.core.performance.MotionTier.REDUCED -> fadeIn(tween(durationMillis = 140, easing = LinearEasing))
        else -> {
            val dur = if (motionTier == com.hanan_bhatti.cobalt.core.performance.MotionTier.BALANCED) 280 else AOSP_TRANSITION_DURATION
            slideInHorizontally(
                initialOffsetX = { it / 3 },
                animationSpec = tween(durationMillis = dur, easing = M3EmphasizedEasing)
            ) + fadeIn(
                animationSpec = tween(durationMillis = dur, easing = M3EmphasizedEasing)
            )
        }
    }
}

// Equivale a sud_slide_next_out
fun sharedAxisExitTransition(motionTier: com.hanan_bhatti.cobalt.core.performance.MotionTier = com.hanan_bhatti.cobalt.core.performance.MotionTier.FULL): ExitTransition {
    return when (motionTier) {
        com.hanan_bhatti.cobalt.core.performance.MotionTier.MINIMAL -> ExitTransition.None
        com.hanan_bhatti.cobalt.core.performance.MotionTier.REDUCED -> fadeOut(tween(durationMillis = 110, easing = LinearEasing))
        else -> {
            val dur = if (motionTier == com.hanan_bhatti.cobalt.core.performance.MotionTier.BALANCED) 280 else AOSP_TRANSITION_DURATION
            slideOutHorizontally(
                targetOffsetX = { -it / 3 },
                animationSpec = tween(durationMillis = dur, easing = M3EmphasizedEasing)
            ) + scaleOut(
                targetScale = 0.92f,
                animationSpec = tween(durationMillis = dur, easing = M3EmphasizedEasing)
            )
        }
    }
}

// Equivale a sud_slide_back_in (cuando volvés atrás, la pantalla previa reaparece desde la izquierda)
fun sharedAxisPopEnterTransition(motionTier: com.hanan_bhatti.cobalt.core.performance.MotionTier = com.hanan_bhatti.cobalt.core.performance.MotionTier.FULL): EnterTransition {
    return when (motionTier) {
        com.hanan_bhatti.cobalt.core.performance.MotionTier.MINIMAL -> EnterTransition.None
        com.hanan_bhatti.cobalt.core.performance.MotionTier.REDUCED -> fadeIn(tween(durationMillis = 140, easing = LinearEasing))
        else -> {
            val dur = if (motionTier == com.hanan_bhatti.cobalt.core.performance.MotionTier.BALANCED) 280 else AOSP_TRANSITION_DURATION
            slideInHorizontally(
                initialOffsetX = { -it / 3 },
                animationSpec = tween(durationMillis = dur, easing = M3EmphasizedEasing)
            ) + fadeIn(
                animationSpec = tween(durationMillis = dur, easing = M3EmphasizedEasing)
            )
        }
    }
}

// Equivale a sud_slide_back_out (la pantalla secundaria se destruye deslizándose a la derecha)
fun sharedAxisPopExitTransition(motionTier: com.hanan_bhatti.cobalt.core.performance.MotionTier = com.hanan_bhatti.cobalt.core.performance.MotionTier.FULL): ExitTransition {
    return when (motionTier) {
        com.hanan_bhatti.cobalt.core.performance.MotionTier.MINIMAL -> ExitTransition.None
        com.hanan_bhatti.cobalt.core.performance.MotionTier.REDUCED -> fadeOut(tween(durationMillis = 110, easing = LinearEasing))
        else -> {
            val dur = if (motionTier == com.hanan_bhatti.cobalt.core.performance.MotionTier.BALANCED) 280 else AOSP_TRANSITION_DURATION
            slideOutHorizontally(
                targetOffsetX = { it },
                animationSpec = tween(
                    durationMillis = dur,
                    easing = Easing { f -> f * f * f }
                )
            ) + scaleOut(
                targetScale = 0.85f,
                animationSpec = tween(durationMillis = dur, easing = M3EmphasizedEasing)
            )
        }
    }
}

// MD3 Expressive – Emphasized easing (matches Material Motion spec)
// cubic-bezier(0.2, 0, 0, 1.0) — fast start, smooth settle
val EmphasizedEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

// Decelerate for elements entering the screen — mirror of EmphasizedAccelerateEasing
val EmphasizedDecelerateEasing = CubicBezierEasing(0.2f, 0.85f, 0.7f, 1f)

// Accelerate for elements leaving the screen
val EmphasizedAccelerateEasing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

const val TRANSITION_DURATION = 450

// Push: Enter from Right
fun enterTransition(): EnterTransition = slideInHorizontally(
    animationSpec = tween(TRANSITION_DURATION, easing = EmphasizedDecelerateEasing),
    initialOffsetX = { (it * 0.5f).toInt() }
) + scaleIn(
    animationSpec = tween(TRANSITION_DURATION, easing = EmphasizedDecelerateEasing),
    initialScale = 0.92f,
    transformOrigin = TransformOrigin(0.5f, 0.5f)
) + fadeIn(
    animationSpec = tween(TRANSITION_DURATION, easing = EmphasizedAccelerateEasing)
)

// Push: Exit to Left
fun exitTransition(): ExitTransition = slideOutHorizontally(
    animationSpec = tween(TRANSITION_DURATION, easing = EmphasizedAccelerateEasing),
    targetOffsetX = { -(it * 0.25f).toInt() }
) + fadeOut(
    animationSpec = tween(TRANSITION_DURATION / 2, easing = EmphasizedAccelerateEasing)
)

// Pop: Enter from Left
fun popEnterTransition(): EnterTransition = slideInHorizontally(
    animationSpec = tween(TRANSITION_DURATION, easing = EmphasizedDecelerateEasing),
    initialOffsetX = { -(it * 0.25f).toInt() }
) + scaleIn(
    animationSpec = tween(TRANSITION_DURATION, easing = EmphasizedDecelerateEasing),
    initialScale = 0.95f
) + fadeIn(
    animationSpec = tween(TRANSITION_DURATION / 2, easing = EmphasizedDecelerateEasing)
)

// Pop: Exit to Right
fun popExitTransition(): ExitTransition = slideOutHorizontally(
    animationSpec = tween(TRANSITION_DURATION, easing = EmphasizedAccelerateEasing),
    targetOffsetX = { (it * 0.5f).toInt() }
) + scaleOut(
    animationSpec = tween(TRANSITION_DURATION, easing = EmphasizedAccelerateEasing),
    targetScale = 0.92f,
    transformOrigin = TransformOrigin(0.5f, 0.5f)
) + fadeOut(
    animationSpec = tween(TRANSITION_DURATION / 2, easing = EmphasizedAccelerateEasing)
)
