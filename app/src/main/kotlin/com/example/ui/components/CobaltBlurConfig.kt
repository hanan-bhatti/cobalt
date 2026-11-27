package com.example.ui.components

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

/**
 * Unified Haze blur configuration shared across screens, sheets, overlays, bottom navigation,
 * and dock surfaces.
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
    val fallbackOpacity: Float = DEFAULT_FALLBACK_OPACITY
) {
    companion object {
        const val DEFAULT_BLUR_RADIUS_DP = 25
        const val DEFAULT_TINT_STRENGTH = 0.30f
        const val DEFAULT_NOISE_FACTOR = 0.02f
        const val DEFAULT_INPUT_SCALE = 0.50f
        const val DEFAULT_EFFECT_ALPHA = 1.00f
        const val DEFAULT_VIBRANCY = 0.15f
        const val DEFAULT_EDGE_FADE = 0.00f
        const val DEFAULT_FALLBACK_OPACITY = 0.90f
    }
}

val LocalCobaltBlurSettings = staticCompositionLocalOf { CobaltBlurSettings() }

/**
 * Builds a [HazeStyle] driven by [CobaltBlurSettings], supporting per-surface tint overrides,
 * optical vibrancy highlight layers, grain noise, and fallback opacity.
 */
fun buildCobaltHazeStyle(
    surfaceColor: Color,
    settings: CobaltBlurSettings,
    isScrim: Boolean = false,
    tintAlphaOverride: Float? = null,
    blurRadiusOverride: Dp? = null
): HazeStyle {
    val resolvedTintAlpha = (tintAlphaOverride ?: settings.tintStrength).coerceIn(0.05f, 0.90f)
    val baseTint = HazeTint(surfaceColor.copy(alpha = resolvedTintAlpha))
    val tints = if (!isScrim && settings.vibrancy > 0.01f) {
        val highlightTint = HazeTint(
            color = Color.White.copy(alpha = (settings.vibrancy * 0.16f).coerceIn(0f, 0.18f)),
            blendMode = BlendMode.Softlight
        )
        listOf(baseTint, highlightTint)
    } else {
        listOf(baseTint)
    }
    val fallbackAlpha = if (isScrim) 0.55f else settings.fallbackOpacity.coerceIn(0.40f, 0.98f)
    val resolvedRadius = blurRadiusOverride ?: if (isScrim) {
        (settings.blurRadiusDp * 0.52f).coerceIn(8f, 26f).dp
    } else {
        settings.blurRadiusDp.coerceIn(5, 50).dp
    }
    return HazeStyle(
        backgroundColor = surfaceColor,
        tints = tints,
        blurRadius = resolvedRadius,
        noiseFactor = settings.noiseFactor.coerceIn(0f, 0.15f),
        fallbackTint = HazeTint(surfaceColor.copy(alpha = fallbackAlpha))
    )
}

/**
 * Applies the unified Haze blur effect configured by [settings] onto any glass surface modifier.
 */
fun Modifier.cobaltHazeEffect(
    hazeState: HazeState,
    surfaceColor: Color,
    settings: CobaltBlurSettings,
    isScrim: Boolean = false,
    tintAlphaOverride: Float? = null,
    blurRadiusOverride: Dp? = null,
    applyEdgeMask: Boolean = !isScrim
): Modifier = hazeEffect(state = hazeState) {
    style = buildCobaltHazeStyle(
        surfaceColor = surfaceColor,
        settings = settings,
        isScrim = isScrim,
        tintAlphaOverride = tintAlphaOverride,
        blurRadiusOverride = blurRadiusOverride
    )
    alpha = if (isScrim) 1f else settings.effectAlpha.coerceIn(0.25f, 1f)
    inputScale = HazeInputScale.Fixed(settings.inputScale.coerceIn(0.25f, 1f))
    if (applyEdgeMask && settings.edgeFade > 0.01f) {
        val edgeAlpha = (1f - settings.edgeFade).coerceIn(0.05f, 1f)
        mask = Brush.verticalGradient(
            0f to Color.Black.copy(alpha = edgeAlpha),
            0.22f to Color.Black,
            0.78f to Color.Black,
            1f to Color.Black.copy(alpha = edgeAlpha)
        )
    } else {
        mask = null
    }
}
