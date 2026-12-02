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

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.navigation.NavController
import androidx.navigation.NavBackStackEntry
import androidx.navigation.compose.currentBackStackEntryAsState
import com.hanan_bhatti.cobalt.ui.navigation.isMainRootRoute
import com.hanan_bhatti.cobalt.ui.viewmodel.CobaltViewModel
import com.hanan_bhatti.cobalt.core.performance.DevicePerformance

@Composable
fun ScreenContainer(
    navController: NavController,
    modifier: Modifier = Modifier,
    viewModel: CobaltViewModel? = null,
    disableBlur: Boolean? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    content: @Composable () -> Unit
) {
    val lifecycleOwner = LocalLifecycleOwner.current

    // Lifecycle State
    val initialCurrentState = lifecycleOwner.lifecycle.currentStateAsState().value
    var isResumed by remember { mutableStateOf(initialCurrentState.isAtLeast(Lifecycle.State.RESUMED)) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isResumed = true
            } else if (event == Lifecycle.Event.ON_PAUSE) {
                isResumed = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Collect states to subscribe Compose to their updates. Every event that changes the back
    // stack (navigate / pop commit) emits currentBackStackEntry, so reading these here is what
    // triggers recomposition; the synchronous navController properties below are then re-read
    // with frame-perfect values.
    val visibleEntriesState by navController.visibleEntries.collectAsState()
    val currentBackStackEntryState by navController.currentBackStackEntryAsState()

    val syncVisibleEntries = navController.visibleEntries.collectAsState().value.also { _ -> visibleEntriesState }

    val myEntry = lifecycleOwner as? NavBackStackEntry
    val myRoute = myEntry?.destination?.route
    val isMainRootScreen = isMainRootRoute(myRoute)
    val hasVisibleNonMainRootScreen = syncVisibleEntries.any { entry ->
        entry.destination.route?.let { route -> !isMainRootRoute(route) } == true
    }
    val currentRoute = currentBackStackEntryState?.destination?.route
    val isCurrentNonMainRoot = currentRoute?.let { !isMainRootRoute(it) } == true
    val shouldRunDepthEffects = !isMainRootScreen || hasVisibleNonMainRootScreen || isCurrentNonMainRoot

    // Dim/Blur Logic: the screen "behind" during any transition — forward push, committed pop,
    // or an in-progress predictive back gesture — is always the entry directly below the top of
    // the back stack, i.e. previousBackStackEntry. The incoming screen of a committed pop is
    // currentBackStackEntry (never previous), so it stays clear, and the exiting screen of a pop
    // is no longer in the back stack at all, so it stays clear too.
    //
    // We deliberately do NOT detect "behind" through visibleEntries: when a predictive back
    // gesture starts, prepareForTransition() raises the previous entry to STARTED without
    // re-emitting the visibleEntries StateFlow (NavHost composes the previous entry directly,
    // bypassing visibleEntries — see the comment inside NavHost's AnimatedContent). On a clean
    // gesture the behind screen therefore never appeared in visibleEntries, but after a
    // CANCELLED gesture the entry lingered in the transition set and the next flow emission
    // included it — which made the blur/dim work only on every other back gesture.
    //
    // previousBackStackEntry is a plain synchronous property; the currentBackStackEntryState
    // reference makes Compose re-read it on every navigate/pop commit (both change together).
    val previousEntryId = navController.previousBackStackEntry?.id.also { _ -> currentBackStackEntryState }
    val shouldDim = myEntry != null && previousEntryId == myEntry.id

    val context = LocalContext.current
    val profile = LocalPerformanceProfile.current
    val forceDisableBlur = viewModel?.forceDisableBlur?.collectAsState()?.value ?: false
    val isBlurDisabled = disableBlur ?: (!DevicePerformance.isDeviceCapableOfBlur(context) || forceDisableBlur || !profile.blurAllowed || !profile.allowAnimatedScreenBlur)

    val transition = animatedVisibilityScope?.transition

    // Declarative Animations
    val targetRadius = if (shouldRunDepthEffects && !isResumed) 32f else 0f
    val animatedCornerRadius = if (transition != null) {
        val animatedValue by transition.animateFloat(
            transitionSpec = { profile.adaptiveTween(durationMillis = 350, easing = FastOutSlowInEasing) },
            label = "cornerRadius"
        ) { state ->
            if (shouldRunDepthEffects && (state == EnterExitState.PostExit || state == EnterExitState.PreEnter)) {
                32f
            } else {
                0f
            }
        }
        animatedValue
    } else {
        val fallbackCornerRadius = remember { Animatable(targetRadius) }
        LaunchedEffect(targetRadius, profile.motionScale) {
            fallbackCornerRadius.animateTo(targetRadius, animationSpec = profile.adaptiveTween(durationMillis = 350, easing = FastOutSlowInEasing))
        }
        fallbackCornerRadius.value
    }

    // Dim: If strictly behind Top -> 0.4f (or 0.72f if blur is disabled). Else -> 0f.
    val targetDim = if (shouldRunDepthEffects && shouldDim) {
        if (isBlurDisabled) 0.72f else 0.4f
    } else {
        0f
    }
    val animatedDimAlpha = if (transition != null) {
        val animatedValue by transition.animateFloat(
            transitionSpec = { profile.adaptiveTween(durationMillis = 350, easing = CubicBezierEasing(0.5f, 0f, 0.8f, 0.2f)) },
            label = "dimAlpha"
        ) { state ->
            if (shouldRunDepthEffects && shouldDim && (state == EnterExitState.PostExit || state == EnterExitState.PreEnter)) {
                if (isBlurDisabled) 0.72f else 0.4f
            } else {
                0f
            }
        }
        animatedValue
    } else {
        val fallbackDimAlpha = remember { Animatable(targetDim) }
        LaunchedEffect(targetDim, profile.motionScale) {
            fallbackDimAlpha.animateTo(targetDim, animationSpec = profile.adaptiveTween(durationMillis = 350, easing = FastOutSlowInEasing))
        }
        fallbackDimAlpha.value
    }

    // Blur: If strictly behind Top -> 24dp. Else -> 0dp. Disabled if blur is disabled.
    val targetBlur = if (shouldRunDepthEffects && shouldDim && !isBlurDisabled) 24f else 0f
    val animatedBlurRadius = if (transition != null) {
        val animatedValue by transition.animateDp(
            transitionSpec = { profile.adaptiveTween(durationMillis = 350, easing = CubicBezierEasing(0.5f, 0f, 0.8f, 0.2f)) },
            label = "blurRadius"
        ) { state ->
            if (shouldRunDepthEffects && shouldDim && !isBlurDisabled && (state == EnterExitState.PostExit || state == EnterExitState.PreEnter)) {
                24.dp
            } else {
                0.dp
            }
        }
        animatedValue
    } else {
        val fallbackBlurRadius = remember { Animatable(targetBlur) }
        LaunchedEffect(targetBlur, profile.motionScale) {
            fallbackBlurRadius.animateTo(targetBlur, animationSpec = profile.adaptiveTween(durationMillis = 350, easing = FastOutSlowInEasing))
        }
        fallbackBlurRadius.value.dp
    }

    val hasActiveDepthEffect = shouldRunDepthEffects && (animatedCornerRadius > 0.5f || animatedBlurRadius > 0.5.dp)

    Box(
        modifier = modifier
            .fillMaxSize()
            // Only allocate an offscreen depth layer / RenderEffect blur while a screen is
            // actively dimmed/rounded behind an incoming route; keeping resting foreground
            // screens (like DetailScreen) in Auto avoids breaking Haze backdrop capture.
            .graphicsLayer {
                compositingStrategy = if (hasActiveDepthEffect) {
                    CompositingStrategy.Offscreen
                } else {
                    CompositingStrategy.Auto
                }
                if (shouldRunDepthEffects && animatedCornerRadius > 0.5f) {
                    this.shape = RoundedCornerShape(animatedCornerRadius.dp)
                    this.clip = true
                } else {
                    this.clip = false
                }
            }
            .then(if (shouldRunDepthEffects && animatedBlurRadius > 0.5.dp) Modifier.blur(radius = animatedBlurRadius) else Modifier)
            .background(MaterialTheme.colorScheme.background)
    ) {
        content()

        // Dim Layer Overlay
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = animatedDimAlpha }
                .background(Color.Black)
        )
    }
}
