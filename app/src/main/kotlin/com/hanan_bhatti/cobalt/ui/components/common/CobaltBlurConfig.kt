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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.hanan_bhatti.cobalt.ui.theme.LocalIsDarkTheme
import com.hanan_bhatti.cobalt.core.performance.DevicePerformance
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.glass.ChromaticAberrationMode
import dev.chrisbanes.haze.glass.GlassStyle
import dev.chrisbanes.haze.glass.OpticalSizeValue
import dev.chrisbanes.haze.glass.RefractionProfile
import dev.chrisbanes.haze.glass.SurfaceProfile
import dev.chrisbanes.haze.glass.hazeGlass
import dev.chrisbanes.haze.glass.hazeGlassContainer
import dev.chrisbanes.haze.hazeSource

enum class CobaltBlurSurfaceStyle {
    FROSTED,
    LIQUID_GLASS
}

enum class CobaltGlassSurfaceProfile {
    SQUIRCLE,
    CIRCLE,
    CONCAVE,
    LIP;

    fun toHazeProfile(): SurfaceProfile = when (this) {
        SQUIRCLE -> SurfaceProfile.Squircle
        CIRCLE -> SurfaceProfile.Circle
        CONCAVE -> SurfaceProfile.Concave
        LIP -> SurfaceProfile.Lip
    }
}

enum class CobaltBlurPerformanceMode {
    PERFORMANCE,
    BALANCED,
    QUALITY;

    fun toHazeMode(): HazePerformanceMode = when (this) {
        PERFORMANCE -> HazePerformanceMode.Performance
        BALANCED -> HazePerformanceMode.Balanced
        QUALITY -> HazePerformanceMode.Quality
    }
}

/**
 * Semantic surface roles so every blurred/glass element across the app resolves its
 * tint, vibrancy, and fallback color from the app's [MaterialTheme.colorScheme] consistently.
 */
enum class CobaltBlurSurfaceRole {
    /** Navigation bars, bottom bars, FABs, search bars, sheets, and cards. */
    CHROME,
    /** Small floating scrollbar pill & live scroll indicator. */
    FLOATING_PILL,
    /** Modal/sheet backdrop scrims. */
    SCRIM
}

/**
 * Unified Haze blur & liquid glass configuration shared across screens, sheets, overlays,
 * bottom navigation, floating scrollbar, and dock surfaces.
 */
@Immutable
data class CobaltBlurSettings(
    val enabled: Boolean = true,
    val blurRadiusDp: Int = DEFAULT_BLUR_RADIUS_DP,
    val tintStrength: Float = DEFAULT_TINT_STRENGTH,
    val noiseFactor: Float = DEFAULT_NOISE_FACTOR,
    val inputScale: Float = DEFAULT_INPUT_SCALE,
    val effectAlpha: Float = DEFAULT_EFFECT_ALPHA,
    val vibrancy: Float = DEFAULT_VIBRANCY,
    val edgeFade: Float = DEFAULT_EDGE_FADE,
    val fallbackOpacity: Float = DEFAULT_FALLBACK_OPACITY,
    val surfaceStyle: CobaltBlurSurfaceStyle = CobaltBlurSurfaceStyle.FROSTED,
    val glassBlurRadiusDp: Int = DEFAULT_GLASS_BLUR_RADIUS_DP,
    val glassRefraction: Float = DEFAULT_GLASS_REFRACTION,
    val glassSpecular: Float = DEFAULT_GLASS_SPECULAR,
    val glassChromatic: Float = DEFAULT_GLASS_CHROMATIC,
    val glassSurfaceProfile: CobaltGlassSurfaceProfile = CobaltGlassSurfaceProfile.SQUIRCLE,
    val liquidMorphEnabled: Boolean = DEFAULT_LIQUID_MORPH,
    val progressiveBlurEnabled: Boolean = DEFAULT_PROGRESSIVE_BLUR,
    val performanceMode: CobaltBlurPerformanceMode = CobaltBlurPerformanceMode.BALANCED,
    val dialogBackdropBlurEnabled: Boolean = DEFAULT_DIALOG_BACKDROP_BLUR
) {
    companion object {
        const val DEFAULT_BLUR_RADIUS_DP = 20
        const val DEFAULT_TINT_STRENGTH = 0.32f
        const val DEFAULT_NOISE_FACTOR = 0.00f
        const val DEFAULT_INPUT_SCALE = 0.25f
        const val DEFAULT_EFFECT_ALPHA = 1.00f
        const val DEFAULT_VIBRANCY = 0.35f
        const val DEFAULT_EDGE_FADE = 0.00f
        const val DEFAULT_FALLBACK_OPACITY = 1.00f
        const val DEFAULT_GLASS_BLUR_RADIUS_DP = 6
        const val DEFAULT_GLASS_REFRACTION = 0.72f
        const val DEFAULT_GLASS_SPECULAR = 0.55f
        const val DEFAULT_GLASS_CHROMATIC = 0.35f
        const val DEFAULT_LIQUID_MORPH = true
        const val DEFAULT_PROGRESSIVE_BLUR = false
        const val DEFAULT_DIALOG_BACKDROP_BLUR = true
    }
}

val LocalCobaltBlurSettings = staticCompositionLocalOf { CobaltBlurSettings() }

val LocalCobaltHazeState = staticCompositionLocalOf<HazeState?> { null }

/**
 * Single source of truth for whether real-time Haze blur/glass is active on this device
 * with the current [CobaltBlurSettings].
 */
@Composable
fun rememberCobaltBlurEnabled(
    settings: CobaltBlurSettings = LocalCobaltBlurSettings.current
): Boolean {
    val context = LocalContext.current
    val profile = LocalPerformanceProfile.current
    val deviceCapable = remember(context) { DevicePerformance.isDeviceCapableOfBlur(context) }
    return deviceCapable && settings.enabled && profile.blurAllowed
}

/**
 * Resolves the canonical app-theme surface color for [role] strictly from [MaterialTheme.colorScheme]
 * (never device/system colors), so all chrome surfaces look consistent across every screen.
 */
@Composable
fun cobaltBlurSurfaceColor(
    role: CobaltBlurSurfaceRole = CobaltBlurSurfaceRole.CHROME
): Color = when (role) {
    CobaltBlurSurfaceRole.CHROME,
    CobaltBlurSurfaceRole.FLOATING_PILL -> MaterialTheme.colorScheme.surfaceContainerHigh
    CobaltBlurSurfaceRole.SCRIM -> if (LocalIsDarkTheme.current) {
        MaterialTheme.colorScheme.scrim
    } else {
        MaterialTheme.colorScheme.surfaceContainerLowest
    }
}

/**
 * Resolves the effective tint alpha for frosted blur so app-theme chrome stays visually consistent
 * even when high-contrast photography (e.g., Media Hub posters) scrolls underneath.
 */
private fun resolveFrostedTintAlpha(
    settings: CobaltBlurSettings,
    role: CobaltBlurSurfaceRole,
    tintAlphaOverride: Float?
): Float {
    if (tintAlphaOverride != null) return tintAlphaOverride.coerceIn(0.05f, 0.92f)
    val base = settings.tintStrength.coerceIn(0f, 0.85f)
    return when (role) {
        CobaltBlurSurfaceRole.CHROME -> (0.42f + base * 0.56f).coerceIn(0.42f, 0.90f)
        CobaltBlurSurfaceRole.FLOATING_PILL -> (0.48f + base * 0.50f).coerceIn(0.48f, 0.92f)
        CobaltBlurSurfaceRole.SCRIM -> base.coerceIn(0.18f, 0.72f)
    }
}

/**
 * Builds a [HazeBlurStyle] driven by [CobaltBlurSettings], supporting saturation-based vibrancy,
 * tactile frosted grain, progressive vertical blur, and app-theme fallback tinting.
 */
fun buildCobaltHazeStyle(
    surfaceColor: Color,
    settings: CobaltBlurSettings,
    isScrim: Boolean = false,
    role: CobaltBlurSurfaceRole = if (isScrim) CobaltBlurSurfaceRole.SCRIM else CobaltBlurSurfaceRole.CHROME,
    tintAlphaOverride: Float? = null,
    blurRadiusOverride: Dp? = null,
    @Suppress("UNUSED_PARAMETER") applyEdgeMask: Boolean = !isScrim,
    progressiveVertical: Boolean = false
): HazeBlurStyle {
    val resolvedTintAlpha = resolveFrostedTintAlpha(settings, role, tintAlphaOverride)
    val baseTint = HazeColorEffect.tint(surfaceColor.copy(alpha = resolvedTintAlpha))
    val colorEffects = buildList {
        if (!isScrim && settings.vibrancy > 0.01f) {
            // Keep saturation boost subtle so dark/saturated media posters don't overpower app chrome.
            val saturation = 1f + settings.vibrancy.coerceIn(0f, 1f) * 0.55f
            val matrix = ColorMatrix().apply { setToSaturation(saturation) }
            add(HazeColorEffect.colorFilter(ColorFilter.colorMatrix(matrix)))
        }
        add(baseTint)
    }
    val fallbackAlpha = if (isScrim) 0.56f else settings.fallbackOpacity.coerceIn(0.40f, 1.0f)
    val resolvedRadius = blurRadiusOverride ?: if (isScrim) {
        (settings.blurRadiusDp * 0.65f).coerceIn(10f, 28f).dp
    } else {
        settings.blurRadiusDp.coerceIn(4, 50).dp
    }
    val useProgressive = progressiveVertical || (!isScrim && settings.progressiveBlurEnabled)
    return HazeBlurStyle {
        backgroundColor(Color.Transparent)
        colorEffects(colorEffects)
        blurRadius(resolvedRadius)
        noiseFactor(if (isScrim) 0f else settings.noiseFactor.coerceIn(0f, 0.45f))
        fallbackColorEffect(HazeColorEffect.tint(surfaceColor.copy(alpha = fallbackAlpha)))
        if (useProgressive) {
            progressive(HazeProgressive.verticalGradient(startIntensity = 0f, endIntensity = 1f))
        }
        alpha(settings.effectAlpha.coerceIn(0.25f, 1f))
    }
}

/**
 * Builds a [GlassStyle] driven by [CobaltBlurSettings] for Liquid Glass surfaces,
 * tinted strictly with the app theme's [surfaceColor].
 */
fun buildCobaltGlassStyle(
    surfaceColor: Color,
    settings: CobaltBlurSettings,
    isDarkTheme: Boolean = false,
    tintAlphaOverride: Float? = null,
    blurRadiusOverride: Dp? = null,
    glassShape: RoundedCornerShape? = null,
    progressiveVertical: Boolean = false
): GlassStyle {
    val rawTintAlpha = (tintAlphaOverride ?: settings.tintStrength).coerceIn(0f, 0.85f)
    val sheerTintAlpha = if (isDarkTheme) {
        (0.22f + rawTintAlpha * 0.42f).coerceIn(0.22f, 0.58f)
    } else {
        (0.26f + rawTintAlpha * 0.44f).coerceIn(0.26f, 0.62f)
    }
    val resolvedRadius = blurRadiusOverride ?: settings.glassBlurRadiusDp.coerceIn(0, 28).dp
    val refraction = settings.glassRefraction.coerceIn(0f, 1f)
    val refractionDisplacementDp = (refraction * 56f).dp
    val refractionHeight = 0.14f + refraction * 0.26f
    val refractionFold = refraction * 0.35f
    val chromatic = settings.glassChromatic.coerceIn(0f, 1f)
    val specular = settings.glassSpecular.coerceIn(0f, 1f)
    val useProgressive = progressiveVertical || settings.progressiveBlurEnabled

    return GlassStyle.clear.then {
        backgroundColor(Color.Transparent)
        if (glassShape != null) {
            shape(glassShape)
        }
        surfaceProfile(settings.glassSurfaceProfile.toHazeProfile())
        chromaticAberrationMode(
            if (settings.performanceMode == CobaltBlurPerformanceMode.QUALITY && chromatic > 0.35f) {
                ChromaticAberrationMode.Full
            } else {
                ChromaticAberrationMode.Simple
            }
        )
        tint(surfaceColor.copy(alpha = sheerTintAlpha))
        if (isDarkTheme) {
            edgeShadow(Color.Black.copy(alpha = 0.28f))
            ambientResponse(0.20f)
            whitePoint(-0.08f)
        } else {
            edgeShadow(Color.Black.copy(alpha = 0.08f))
            ambientResponse(0.14f)
            whitePoint(0.08f)
        }
        alpha(settings.effectAlpha.coerceIn(0.25f, 1f))
        edgeSoftness(2.dp)
        specularIntensity(specular)
        chromaMultiplier(1.15f)
        chromaticAberrationStrength(chromatic)
        optics {
            copy(
                refractionStrength = refraction,
                refractionHeightFraction = refractionHeight,
                refractionDisplacement = refractionDisplacementDp,
                refractionFoldStrength = refractionFold,
                refractionDetailIntensity = if (settings.performanceMode == CobaltBlurPerformanceMode.QUALITY) 0.76f else 0.35f,
                blurRadius = OpticalSizeValue.Fixed(resolvedRadius),
                progressive = if (useProgressive) {
                    HazeProgressive.verticalGradient(startIntensity = 0f, endIntensity = 1f)
                } else {
                    null
                },
                refractionProfile = RefractionProfile.Surface
            )
        }
    }
}

/**
 * Shared modifier to register a scrollable or screen root as a Haze 2.x source.
 * Keep this outside `sharedBounds` / `graphicsLayer` overlays so Haze can sample reliably.
 */
fun Modifier.cobaltHazeSource(
    state: HazeState,
    enabled: Boolean = true,
    zIndex: Float = 0f
): Modifier = if (enabled) {
    hazeSource(state = state, zIndex = zIndex)
} else {
    this
}

/**
 * Applies the unified Haze blur or Liquid Glass effect configured by [settings].
 * Styles are remembered by value so recompositions do not re-trigger shader invalidations.
 */
@Composable
fun Modifier.cobaltHazeEffect(
    hazeState: HazeState,
    surfaceColor: Color,
    settings: CobaltBlurSettings,
    isScrim: Boolean = false,
    role: CobaltBlurSurfaceRole = if (isScrim) CobaltBlurSurfaceRole.SCRIM else CobaltBlurSurfaceRole.CHROME,
    tintAlphaOverride: Float? = null,
    blurRadiusOverride: Dp? = null,
    applyEdgeMask: Boolean = !isScrim,
    glassShape: RoundedCornerShape? = null,
    progressiveVertical: Boolean = false
): Modifier {
    val isDarkTheme = LocalIsDarkTheme.current
    val profile = LocalPerformanceProfile.current
    if (isScrim && !settings.dialogBackdropBlurEnabled) {
        return background(cobaltBackdropFallbackColor(isDarkTheme))
    }
    val effectiveSettings = remember(settings, profile.maxBlurRadiusDp) {
        val capped = if (profile.maxBlurRadiusDp > 0) {
            settings.blurRadiusDp.coerceAtMost(profile.maxBlurRadiusDp)
        } else {
            settings.blurRadiusDp
        }
        val cappedGlass = if (profile.maxBlurRadiusDp > 0) {
            settings.glassBlurRadiusDp.coerceAtMost(profile.maxBlurRadiusDp)
        } else {
            settings.glassBlurRadiusDp
        }
        if (capped == settings.blurRadiusDp && cappedGlass == settings.glassBlurRadiusDp) {
            settings
        } else {
            settings.copy(blurRadiusDp = capped, glassBlurRadiusDp = cappedGlass)
        }
    }
    val performanceMode = when {
        isScrim -> HazePerformanceMode.Performance
        role == CobaltBlurSurfaceRole.FLOATING_PILL &&
            effectiveSettings.performanceMode != CobaltBlurPerformanceMode.QUALITY ->
            HazePerformanceMode.Performance
        profile.tier == com.hanan_bhatti.cobalt.core.performance.PerformanceTier.BALANCED ->
            HazePerformanceMode.Fixed(profile.hazeQualityFraction.coerceAtMost(0.45f))
        effectiveSettings.performanceMode == CobaltBlurPerformanceMode.PERFORMANCE ->
            HazePerformanceMode.Performance
        effectiveSettings.performanceMode == CobaltBlurPerformanceMode.BALANCED ->
            HazePerformanceMode.Fixed(effectiveSettings.inputScale.coerceIn(0.25f, 0.45f))
        else -> HazePerformanceMode.Quality
    }
    if (!isScrim && effectiveSettings.surfaceStyle == CobaltBlurSurfaceStyle.LIQUID_GLASS && profile.allowLiquidGlass) {
        val glassStyle = remember(
            surfaceColor,
            effectiveSettings,
            isDarkTheme,
            tintAlphaOverride,
            blurRadiusOverride,
            glassShape,
            progressiveVertical
        ) {
            buildCobaltGlassStyle(
                surfaceColor = surfaceColor,
                settings = effectiveSettings,
                isDarkTheme = isDarkTheme,
                tintAlphaOverride = tintAlphaOverride,
                blurRadiusOverride = blurRadiusOverride,
                glassShape = glassShape,
                progressiveVertical = progressiveVertical
            )
        }
        return hazeGlass(
            input = HazeInput.Sources(hazeState),
            style = glassStyle,
            performanceMode = performanceMode
        )
    }
    val blurStyle = remember(
        surfaceColor,
        effectiveSettings,
        isScrim,
        role,
        tintAlphaOverride,
        blurRadiusOverride,
        applyEdgeMask,
        progressiveVertical
    ) {
        buildCobaltHazeStyle(
            surfaceColor = surfaceColor,
            settings = effectiveSettings,
            isScrim = isScrim,
            role = role,
            tintAlphaOverride = tintAlphaOverride,
            blurRadiusOverride = blurRadiusOverride,
            applyEdgeMask = applyEdgeMask,
            progressiveVertical = progressiveVertical
        )
    }
    return hazeBlur(
        input = HazeInput.Sources(hazeState),
        style = blurStyle,
        performanceMode = performanceMode
    )
}

/**
 * Unified surface modifier for all blurred/glass chrome, floating pills, and scrims.
 * Automatically handles clipping, Haze 2.x blur/glass when enabled, and pure solid
 * theme surface (or dark theme-anchored scrim) when disabled or unsupported.
 */
@Composable
fun Modifier.cobaltBlurSurface(
    hazeState: HazeState?,
    shape: Shape = RectangleShape,
    role: CobaltBlurSurfaceRole = CobaltBlurSurfaceRole.CHROME,
    surfaceColor: Color = cobaltBlurSurfaceColor(role),
    settings: CobaltBlurSettings = LocalCobaltBlurSettings.current,
    enabled: Boolean = rememberCobaltBlurEnabled(settings),
    tintAlphaOverride: Float? = null,
    blurRadiusOverride: Dp? = null,
    progressiveVertical: Boolean = false
): Modifier {
    val clipped = if (shape != RectangleShape) clip(shape) else this
    if (!enabled || hazeState == null) {
        return if (role == CobaltBlurSurfaceRole.SCRIM) {
            clipped.background(cobaltBackdropFallbackColor(), shape)
        } else {
            clipped.background(surfaceColor.copy(alpha = 1f), shape)
        }
    }
    return clipped.cobaltHazeEffect(
        hazeState = hazeState,
        surfaceColor = surfaceColor,
        settings = settings,
        isScrim = role == CobaltBlurSurfaceRole.SCRIM,
        role = role,
        tintAlphaOverride = tintAlphaOverride,
        blurRadiusOverride = blurRadiusOverride,
        glassShape = shape as? RoundedCornerShape,
        progressiveVertical = progressiveVertical
    )
}

/**
 * Enables connected liquid-morphing between nearby [hazeGlass] surfaces inside this container.
 */
fun Modifier.cobaltGlassContainer(
    settings: CobaltBlurSettings,
    spacing: Dp = 24.dp
): Modifier = if (
    settings.enabled &&
    settings.surfaceStyle == CobaltBlurSurfaceStyle.LIQUID_GLASS &&
    settings.liquidMorphEnabled
) {
    hazeGlassContainer(spacing)
} else {
    this
}

/**
 * Applies Android 12+ (`FLAG_BLUR_BEHIND`) window backdrop blur to the enclosing [Dialog] window
 * so sheets and expanded FAB overlays blur the entire app window behind them consistently.
 */
@Composable
fun ApplyCobaltDialogWindowBlur(
    enabled: Boolean,
    settings: CobaltBlurSettings = LocalCobaltBlurSettings.current,
    clearDimBehind: Boolean = false
) {
    val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
    androidx.compose.runtime.SideEffect {
        if (dialogWindow != null) {
            if (clearDimBehind) {
                dialogWindow.clearFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            }
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                if (enabled) {
                    dialogWindow.addFlags(android.view.WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    dialogWindow.attributes = dialogWindow.attributes.apply {
                        blurBehindRadius = (settings.blurRadiusDp * 2).coerceIn(20, 80)
                    }
                } else {
                    dialogWindow.clearFlags(android.view.WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                }
            }
        }
    }
}

@Composable
internal fun cobaltDialogScrimModifier(
    @Suppress("UNUSED_PARAMETER") hazeState: HazeState?,
    settings: CobaltBlurSettings,
    useBlur: Boolean
): Modifier {
    val isDarkTheme = LocalIsDarkTheme.current
    val context = LocalContext.current
    val windowBlurSupported = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
        try {
            context.getSystemService(android.view.WindowManager::class.java)?.isCrossWindowBlurEnabled == true
        } catch (_: Throwable) {
            false
        }
    } else {
        false
    }
    val scrimSurface = if (isDarkTheme) Color.Black else MaterialTheme.colorScheme.surfaceContainerLowest
    val scrimColor = if (useBlur && settings.dialogBackdropBlurEnabled && windowBlurSupported) {
        val scrimTint = if (isDarkTheme) {
            (settings.tintStrength * 0.9f).coerceIn(0.18f, 0.50f)
        } else {
            (settings.tintStrength * 0.65f).coerceIn(0.12f, 0.34f)
        }
        scrimSurface.copy(alpha = scrimTint)
    } else {
        cobaltBackdropFallbackColor(isDarkTheme)
    }
    return Modifier
        .fillMaxSize()
        .background(scrimColor)
}

/**
 * Shared blurred bottom-sheet dialog host so sheets (Import, More, Image Picker, Settings, etc.)
 * use Android window `FLAG_BLUR_BEHIND` for the backdrop scrim and Haze for the sheet surface.
 */
@Composable
fun CobaltBlurredSheetDialog(
    onDismiss: () -> Unit,
    canDismiss: Boolean = true,
    hazeState: HazeState? = LocalCobaltHazeState.current,
    shape: RoundedCornerShape = RoundedCornerShape(28.dp),
    visibilityState: MutableTransitionState<Boolean>? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val settings = LocalCobaltBlurSettings.current
    val isDarkTheme = LocalIsDarkTheme.current
    val profile = LocalPerformanceProfile.current
    val blurEnabled = rememberCobaltBlurEnabled(settings)
    val useBackdropWindowBlur = blurEnabled && profile.windowBlurAllowed && settings.dialogBackdropBlurEnabled
    val useHazeSurface = blurEnabled && hazeState != null
    val transitionState = visibilityState ?: remember { MutableTransitionState(true) }

    Dialog(
        onDismissRequest = { if (canDismiss) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        ApplyCobaltDialogWindowBlur(enabled = useBackdropWindowBlur, settings = settings)
        AnimatedVisibility(
            visibleState = transitionState,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize().semantics { testTagsAsResourceId = true }) {
                Box(
                    modifier = cobaltDialogScrimModifier(null, settings, useBackdropWindowBlur).clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { if (canDismiss) onDismiss() }
                    )
                )

                val sheetSurfaceColor = cobaltBlurSurfaceColor(CobaltBlurSurfaceRole.CHROME)
                val sheetModifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 8.dp, vertical = 8.dp)
                    .cobaltBlurSurface(
                        hazeState = hazeState,
                        shape = shape,
                        role = CobaltBlurSurfaceRole.CHROME,
                        surfaceColor = sheetSurfaceColor,
                        settings = settings,
                        enabled = useHazeSurface
                    )
                    .border(
                        BorderStroke(
                            0.5.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDarkTheme) 0.35f else 0.45f)
                        ),
                        shape
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )

                CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
                    Column(
                        modifier = sheetModifier,
                        content = content
                    )
                }
            }
        }
    }
}
