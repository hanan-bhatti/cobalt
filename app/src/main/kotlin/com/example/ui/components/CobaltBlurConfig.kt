package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.glass.ChromaticAberrationMode
import dev.chrisbanes.haze.glass.GlassStyle
import dev.chrisbanes.haze.glass.OpticalSizeValue
import dev.chrisbanes.haze.glass.SurfaceProfile
import dev.chrisbanes.haze.glass.hazeGlass
import dev.chrisbanes.haze.glass.hazeGlassContainer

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
 * Unified Haze blur & liquid glass configuration shared across screens, sheets, overlays,
 * bottom navigation, and dock surfaces.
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
        const val DEFAULT_FALLBACK_OPACITY = 0.94f
        const val DEFAULT_GLASS_BLUR_RADIUS_DP = 4
        const val DEFAULT_GLASS_REFRACTION = 0.72f
        const val DEFAULT_GLASS_SPECULAR = 0.55f
        const val DEFAULT_GLASS_CHROMATIC = 0.35f
        const val DEFAULT_LIQUID_MORPH = true
        const val DEFAULT_PROGRESSIVE_BLUR = false
        const val DEFAULT_DIALOG_BACKDROP_BLUR = true
    }
}

val LocalCobaltBlurSettings = staticCompositionLocalOf { CobaltBlurSettings() }

/**
 * Builds a [HazeBlurStyle] driven by [CobaltBlurSettings], supporting saturation-based vibrancy,
 * tactile frosted grain, and fallback tinting.
 */
fun buildCobaltHazeStyle(
    surfaceColor: Color,
    settings: CobaltBlurSettings,
    isScrim: Boolean = false,
    tintAlphaOverride: Float? = null,
    blurRadiusOverride: Dp? = null,
    @Suppress("UNUSED_PARAMETER") applyEdgeMask: Boolean = !isScrim
): HazeBlurStyle {
    val resolvedTintAlpha = (tintAlphaOverride ?: settings.tintStrength).coerceIn(0.05f, 0.85f)
    val baseTint = HazeColorEffect.tint(surfaceColor.copy(alpha = resolvedTintAlpha))
    val colorEffects = buildList {
        if (!isScrim && settings.vibrancy > 0.01f) {
            val saturation = 1f + settings.vibrancy.coerceIn(0f, 1f) * 1.80f
            val matrix = ColorMatrix().apply { setToSaturation(saturation) }
            add(HazeColorEffect.colorFilter(ColorFilter.colorMatrix(matrix)))
        }
        add(baseTint)
    }
    val fallbackAlpha = if (isScrim) 0.55f else settings.fallbackOpacity.coerceIn(0.40f, 0.98f)
    val resolvedRadius = blurRadiusOverride ?: if (isScrim) {
        (settings.blurRadiusDp * 0.65f).coerceIn(10f, 28f).dp
    } else {
        settings.blurRadiusDp.coerceIn(4, 50).dp
    }
    return HazeBlurStyle {
        backgroundColor(Color.Transparent)
        colorEffects(colorEffects)
        blurRadius(resolvedRadius)
        noiseFactor(if (isScrim) 0f else settings.noiseFactor.coerceIn(0f, 0.45f))
        fallbackColorEffect(HazeColorEffect.tint(surfaceColor.copy(alpha = fallbackAlpha)))
        alpha(1f)
    }
}

/**
 * Builds a [GlassStyle] driven by [CobaltBlurSettings] for Liquid Glass surfaces.
 * Keeps background & tint sheer and whitePoint balanced so the refracted optical lens shines through.
 */
fun buildCobaltGlassStyle(
    surfaceColor: Color,
    settings: CobaltBlurSettings,
    tintAlphaOverride: Float? = null,
    blurRadiusOverride: Dp? = null,
    glassShape: RoundedCornerShape? = null
): GlassStyle {
    val isLightSurface = surfaceColor.luminance() > 0.5f
    val rawTintAlpha = (tintAlphaOverride ?: settings.tintStrength).coerceIn(0f, 0.80f)
    val sheerTintAlpha = if (isLightSurface) {
        (rawTintAlpha * 0.36f).coerceIn(0f, 0.26f)
    } else {
        (rawTintAlpha * 0.40f).coerceIn(0f, 0.30f)
    }
    val resolvedRadius = blurRadiusOverride ?: settings.glassBlurRadiusDp.coerceIn(0, 28).dp
    val refraction = settings.glassRefraction.coerceIn(0f, 1f)
    val refractionDisplacementDp = (refraction * 56f).dp
    val refractionHeight = 0.14f + refraction * 0.26f
    val refractionFold = refraction * 0.35f
    val chromatic = settings.glassChromatic.coerceIn(0f, 1f)
    val specular = settings.glassSpecular.coerceIn(0f, 1f)

    return GlassStyle.clear.then {
        backgroundColor(Color.Transparent)
        if (glassShape != null) {
            shape(glassShape)
        }
        surfaceProfile(settings.glassSurfaceProfile.toHazeProfile())
        chromaticAberrationMode(
            if (chromatic > 0.12f) ChromaticAberrationMode.Full else ChromaticAberrationMode.Simple
        )
        if (isLightSurface) {
            tint(Color.White.copy(alpha = sheerTintAlpha))
            edgeShadow(Color.Black.copy(alpha = 0.08f))
            ambientResponse(0.14f)
            whitePoint(0.10f)
        } else {
            tint(surfaceColor.copy(alpha = sheerTintAlpha))
            edgeShadow(Color.Black.copy(alpha = 0.28f))
            ambientResponse(0.20f)
            whitePoint(-0.08f)
        }
        alpha(1f)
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
                refractionDetailIntensity = 0.76f,
                blurRadius = OpticalSizeValue.Fixed(resolvedRadius),
                progressive = null
            )
        }
    }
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
    tintAlphaOverride: Float? = null,
    blurRadiusOverride: Dp? = null,
    applyEdgeMask: Boolean = !isScrim,
    glassShape: RoundedCornerShape? = null
): Modifier {
    if (isScrim && !settings.dialogBackdropBlurEnabled) {
        return background(surfaceColor.copy(alpha = 0.55f))
    }
    val performanceMode = if (isScrim) {
        HazePerformanceMode.Performance
    } else {
        settings.performanceMode.toHazeMode()
    }
    if (!isScrim && settings.surfaceStyle == CobaltBlurSurfaceStyle.LIQUID_GLASS) {
        val glassStyle = remember(surfaceColor, settings, tintAlphaOverride, blurRadiusOverride, glassShape) {
            buildCobaltGlassStyle(
                surfaceColor = surfaceColor,
                settings = settings,
                tintAlphaOverride = tintAlphaOverride,
                blurRadiusOverride = blurRadiusOverride,
                glassShape = glassShape
            )
        }
        return hazeGlass(
            input = HazeInput.Sources(hazeState),
            style = glassStyle,
            performanceMode = performanceMode
        )
    }
    val blurStyle = remember(surfaceColor, settings, isScrim, tintAlphaOverride, blurRadiusOverride, applyEdgeMask) {
        buildCobaltHazeStyle(
            surfaceColor = surfaceColor,
            settings = settings,
            isScrim = isScrim,
            tintAlphaOverride = tintAlphaOverride,
            blurRadiusOverride = blurRadiusOverride,
            applyEdgeMask = applyEdgeMask
        )
    }
    return hazeBlur(
        input = HazeInput.Sources(hazeState),
        style = blurStyle,
        performanceMode = performanceMode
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
