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
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.ui.unit.IntOffset

internal fun isMainRootRoute(route: String?): Boolean = when (route) {
    "home",
    "search",
    "media_hub",
    "folders",
    "profile" -> true
    else -> false
}

internal fun mainRootRouteIndex(route: String?): Int? = when (route) {
    "home" -> 0
    "search" -> 1
    "media_hub" -> 2
    "folders" -> 3
    "profile" -> 4
    else -> null
}

private enum class MainRootDirection {
    FORWARD,
    BACKWARD
}

private const val MAIN_ROOT_SLIDE_DURATION_MS = 220
private const val MAIN_ROOT_FADE_IN_DURATION_MS = 180
private const val MAIN_ROOT_FADE_IN_DELAY_MS = 40
private const val MAIN_ROOT_FADE_OUT_DURATION_MS = 90
private const val MAIN_ROOT_DRIFT_FRACTION = 0.06f

private val BottomNavDecelerateEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
private val BottomNavAccelerateEasing = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)

private val MAIN_ROOT_ENTER_SLIDE_SPEC =
    tween<IntOffset>(durationMillis = MAIN_ROOT_SLIDE_DURATION_MS, easing = BottomNavDecelerateEasing)

private val MAIN_ROOT_EXIT_SLIDE_SPEC =
    tween<IntOffset>(durationMillis = MAIN_ROOT_FADE_OUT_DURATION_MS, easing = BottomNavAccelerateEasing)

private val MAIN_ROOT_ENTER_FADE_SPEC = tween<Float>(
    durationMillis = MAIN_ROOT_FADE_IN_DURATION_MS,
    delayMillis = MAIN_ROOT_FADE_IN_DELAY_MS,
    easing = BottomNavDecelerateEasing
)

private val MAIN_ROOT_ENTER_SCALE_SPEC =
    tween<Float>(durationMillis = MAIN_ROOT_SLIDE_DURATION_MS, easing = BottomNavDecelerateEasing)

private val MAIN_ROOT_EXIT_FADE_SPEC =
    tween<Float>(durationMillis = MAIN_ROOT_FADE_OUT_DURATION_MS, easing = BottomNavAccelerateEasing)

private fun mainRootDirection(
    fromRoute: String?,
    toRoute: String?
): MainRootDirection? {
    val fromIndex = mainRootRouteIndex(fromRoute) ?: return null
    val toIndex = mainRootRouteIndex(toRoute) ?: return null
    if (fromIndex == toIndex) return null
    return if (toIndex > fromIndex) MainRootDirection.FORWARD else MainRootDirection.BACKWARD
}

private fun rootTabEnter(directionSign: Int): EnterTransition =
    slideInHorizontally(
        animationSpec = MAIN_ROOT_ENTER_SLIDE_SPEC,
        initialOffsetX = { (it * MAIN_ROOT_DRIFT_FRACTION * directionSign).toInt() }
    ) + fadeIn(animationSpec = MAIN_ROOT_ENTER_FADE_SPEC) + scaleIn(
        initialScale = 0.98f,
        animationSpec = MAIN_ROOT_ENTER_SCALE_SPEC
    )

private fun rootTabExit(directionSign: Int): ExitTransition =
    slideOutHorizontally(
        animationSpec = MAIN_ROOT_EXIT_SLIDE_SPEC,
        targetOffsetX = { (it * MAIN_ROOT_DRIFT_FRACTION * directionSign).toInt() }
    ) + fadeOut(animationSpec = MAIN_ROOT_EXIT_FADE_SPEC)

fun mainRootEnterTransition(
    fromRoute: String?,
    toRoute: String?,
    fallback: EnterTransition,
    motionTier: com.hanan_bhatti.cobalt.core.performance.MotionTier = com.hanan_bhatti.cobalt.core.performance.MotionTier.FULL
): EnterTransition = when (mainRootDirection(fromRoute, toRoute)) {
    MainRootDirection.FORWARD -> when (motionTier) {
        com.hanan_bhatti.cobalt.core.performance.MotionTier.MINIMAL -> EnterTransition.None
        com.hanan_bhatti.cobalt.core.performance.MotionTier.REDUCED -> fadeIn(tween(120))
        else -> rootTabEnter(directionSign = 1)
    }
    MainRootDirection.BACKWARD -> when (motionTier) {
        com.hanan_bhatti.cobalt.core.performance.MotionTier.MINIMAL -> EnterTransition.None
        com.hanan_bhatti.cobalt.core.performance.MotionTier.REDUCED -> fadeIn(tween(120))
        else -> rootTabEnter(directionSign = -1)
    }
    null -> fallback
}

fun mainRootExitTransition(
    fromRoute: String?,
    toRoute: String?,
    fallback: ExitTransition,
    motionTier: com.hanan_bhatti.cobalt.core.performance.MotionTier = com.hanan_bhatti.cobalt.core.performance.MotionTier.FULL
): ExitTransition = when (mainRootDirection(fromRoute, toRoute)) {
    MainRootDirection.FORWARD -> when (motionTier) {
        com.hanan_bhatti.cobalt.core.performance.MotionTier.MINIMAL -> ExitTransition.None
        com.hanan_bhatti.cobalt.core.performance.MotionTier.REDUCED -> fadeOut(tween(90))
        else -> rootTabExit(directionSign = -1)
    }
    MainRootDirection.BACKWARD -> when (motionTier) {
        com.hanan_bhatti.cobalt.core.performance.MotionTier.MINIMAL -> ExitTransition.None
        com.hanan_bhatti.cobalt.core.performance.MotionTier.REDUCED -> fadeOut(tween(90))
        else -> rootTabExit(directionSign = 1)
    }
    null -> fallback
}
