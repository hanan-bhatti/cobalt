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

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.util.HapticManager
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Immutable
data class LanguageSwitchTransition(
    val requestId: Long,
    val targetKey: String,
    val fromCode: String,
    val toCode: String,
    val toNativeName: String,
)

val LocalLanguageSwitchHandler = staticCompositionLocalOf<((String) -> Unit)?> { null }

/**
 * Smooth, flicker-free expressive veil transition when switching Cobalt's display language.
 * Applies the locale change mid-veil behind a frosted Expressive badge morph instead of
 * recreating the Activity window.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LanguageSwitchOverlay(
    transition: LanguageSwitchTransition?,
    useBlur: Boolean,
    hazeState: HazeState,
    onVeilProgressChanged: (Float) -> Unit,
    onCommitLocale: (String) -> Unit,
    onFinished: () -> Unit,
) {
    if (transition == null) return

    val context = LocalContext.current
    val blurSettings = LocalCobaltBlurSettings.current
    val profile = LocalPerformanceProfile.current
    val veilAlpha = remember(transition.requestId) { Animatable(0f) }
    val crestScale = remember(transition.requestId) { Animatable(0.72f) }
    val portalScale = remember(transition.requestId) { Animatable(0.18f) }
    var swappedToNewLanguage by remember(transition.requestId) { mutableStateOf(false) }

    val crestRotation = if (profile.allowInfiniteAnimations) {
        val infiniteSpin = rememberInfiniteTransition(label = "languageCrestSpin")
        infiniteSpin.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(durationMillis = 12000, easing = LinearEasing)),
            label = "crestRotation"
        ).value
    } else {
        0f
    }

    val fluidEase = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }
    val exitEase = remember { CubicBezierEasing(0.4f, 0f, 0.2f, 1f) }

    LaunchedEffect(transition.requestId) {
        onVeilProgressChanged(0f)
        // Phase 1: radial glass portal + crest bloom in
        val alphaJob = launch {
            veilAlpha.animateTo(1f, profile.adaptiveTween(durationMillis = 250, easing = fluidEase))
        }
        val portalJob = launch {
            portalScale.animateTo(1.35f, profile.adaptiveTween(durationMillis = 320, easing = fluidEase))
        }
        val crestJob = launch {
            crestScale.animateTo(1f, profile.adaptiveSpring(dampingRatio = 0.56f, stiffness = 360f))
        }
        delay(profile.scaledDurationMillis(230, minMillis = 40).toLong())
        onVeilProgressChanged(1f)
        alphaJob.join()
        portalJob.join()
        crestJob.join()

        // Phase 2: roll badge and commit new locale silently behind the frosted veil
        HapticManager.performSwipeTick(context)
        swappedToNewLanguage = true
        onCommitLocale(transition.targetKey)
        delay(profile.scaledDurationMillis(300, minMillis = 60).toLong())
        HapticManager.performSuccess(context)

        // Phase 3: dissolve veil to reveal freshly localized interface
        onVeilProgressChanged(0f)
        val outAlpha = launch {
            veilAlpha.animateTo(0f, profile.adaptiveTween(durationMillis = 280, easing = exitEase))
        }
        val outCrest = launch {
            crestScale.animateTo(1.10f, profile.adaptiveTween(durationMillis = 280, easing = exitEase))
        }
        outAlpha.join()
        outCrest.join()
        onFinished()
    }

    val surfaceBase = MaterialTheme.colorScheme.surfaceContainerLow
    val auraColor = MaterialTheme.colorScheme.primaryContainer
    val backdropModifier = if (useBlur) {
        Modifier
            .fillMaxSize()
            .cobaltHazeEffect(
                hazeState = hazeState,
                surfaceColor = surfaceBase,
                settings = blurSettings,
                tintAlphaOverride = 0.72f,
                blurRadiusOverride = 28.dp
            )
    } else {
        Modifier
            .fillMaxSize()
            .background(surfaceBase)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = veilAlpha.value }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(modifier = backdropModifier)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = portalScale.value
                    scaleY = portalScale.value
                    alpha = veilAlpha.value
                }
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            auraColor.copy(alpha = 0.42f),
                            surfaceBase.copy(alpha = 0.85f),
                            Color.Transparent
                        )
                    )
                )
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .padding(horizontal = 32.dp)
                .graphicsLayer {
                    scaleX = crestScale.value
                    scaleY = crestScale.value
                    alpha = veilAlpha.value
                }
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(104.dp)) {
                Surface(
                    shape = MaterialShapes.SoftBurst.toShape(),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                    modifier = Modifier
                        .size(92.dp)
                        .graphicsLayer { rotationZ = crestRotation }
                ) {}
                Icon(
                    painter = painterResource(id = R.drawable.ic_custom_globe),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(36.dp)
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            AnimatedContent(
                targetState = swappedToNewLanguage,
                transitionSpec = {
                    (slideInVertically(tween(240, easing = fluidEase)) { it / 2 } + fadeIn(tween(200)))
                        .togetherWith(slideOutVertically(tween(180)) { -it / 2 } + fadeOut(tween(150)))
                },
                label = "languageTagRoll"
            ) { isTarget ->
                val badgeText = if (isTarget) transition.toCode else transition.fromCode
                Surface(
                    shape = CircleShape,
                    color = if (isTarget) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (isTarget) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            AnimatedContent(
                targetState = swappedToNewLanguage,
                transitionSpec = {
                    (fadeIn(tween(240, delayMillis = 50)) + slideInVertically(tween(260, easing = fluidEase)) { it / 3 })
                        .togetherWith(fadeOut(tween(140)))
                },
                label = "languageTitleMorph"
            ) { isTarget ->
                Text(
                    text = if (isTarget) transition.toNativeName else "",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
