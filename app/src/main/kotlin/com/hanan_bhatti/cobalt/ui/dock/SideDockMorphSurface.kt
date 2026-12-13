package com.hanan_bhatti.cobalt.ui.dock

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.hanan_bhatti.cobalt.ui.components.common.CobaltBlurSurfaceStyle
import com.hanan_bhatti.cobalt.ui.components.common.LocalCobaltBlurSettings
import com.hanan_bhatti.cobalt.ui.components.common.LocalPerformanceProfile

/** The miniature and the real dock render the same surface and transform, at different scale. */
@Composable
internal fun SideDockMorphSurface(
    side: String,
    card: SideDockCardGeometry,
    morphState: () -> SideDockMorph,
    modifier: Modifier = Modifier,
    interactionModifier: Modifier = Modifier,
    useBlur: Boolean = false,
    blurOpacity: Float = 0.30f,
    handleOpacity: Float = 0.7f,
    content: @Composable BoxScope.() -> Unit
) {
    // Observe each frame in this small renderer, keeping the capture UI out of recomposition.
    val morph = morphState()
    val colors = MaterialTheme.colorScheme
    val blurSettings = LocalCobaltBlurSettings.current
    val profile = LocalPerformanceProfile.current
    val resolvedTint = (if (useBlur) blurSettings.tintStrength else blurOpacity)
    val baseSurface = if (useBlur) {
        val dockAlpha = ((0.38f + resolvedTint * 0.54f) * blurSettings.effectAlpha).coerceIn(0.38f, 0.92f)
        val tintedSurface = if (blurSettings.vibrancy > 0.01f) {
            lerp(colors.surfaceContainerHigh, colors.surfaceContainerHighest, blurSettings.vibrancy * 0.45f)
        } else {
            colors.surfaceContainerHigh
        }
        tintedSurface.copy(alpha = dockAlpha)
    } else {
        colors.surfaceContainerHigh
    }
    val primaryLum = colors.primary.luminance()
    val balancedHandle = if (primaryLum > 0.88f || primaryLum < 0.08f) {
        lerp(colors.primary, colors.surfaceContainerHighest, 0.22f)
    } else {
        colors.primary
    }
    val handleColor = if (useBlur) balancedHandle.copy(alpha = handleOpacity.coerceIn(0.6f, 1f)) else balancedHandle
    val shape = if (side == "Right") RoundedCornerShape(
        topStart = morph.innerCornerDp.dp, bottomStart = morph.innerCornerDp.dp,
        topEnd = morph.outerCornerDp.dp, bottomEnd = morph.outerCornerDp.dp
    ) else RoundedCornerShape(
        topEnd = morph.innerCornerDp.dp, bottomEnd = morph.innerCornerDp.dp,
        topStart = morph.outerCornerDp.dp, bottomStart = morph.outerCornerDp.dp
    )
    val isLiquidGlass = useBlur && profile.allowLiquidGlass && blurSettings.surfaceStyle == CobaltBlurSurfaceStyle.LIQUID_GLASS
    val noiseAlpha = if (useBlur && !isLiquidGlass) (blurSettings.noiseFactor * 4.5f).coerceIn(0f, 0.65f) else 0f
    val vibrancyGlow = if (useBlur) {
        val baseGlow = (blurSettings.vibrancy * 0.14f).coerceIn(0f, 0.16f)
        if (isLiquidGlass) (baseGlow + 0.08f).coerceIn(0f, 0.24f) else baseGlow
    } else 0f
    val edgeFade = if (useBlur && profile.allowOffscreenEffects) blurSettings.edgeFade.coerceIn(0f, 0.75f) else 0f
    val glassBorderColor = lerp(
        colors.outlineVariant,
        Color.White,
        if (useBlur) {
            val mix = 0.28f + blurSettings.vibrancy * 0.45f + if (isLiquidGlass) 0.22f else 0f
            mix.coerceIn(0f, 0.92f)
        } else 0f
    ).copy(alpha = if (isLiquidGlass) 0.62f else if (useBlur) 0.42f else 0.55f)

    Surface(
        modifier = modifier.width(card.widthDp.dp).height(card.heightDp.dp)
            .graphicsLayer {
                transformOrigin = TransformOrigin(if (side == "Right") 1f else 0f, 0.5f)
                scaleX = morph.scaleX
                scaleY = morph.scaleY
                translationX = morph.translationXDp.dp.toPx()
                translationY = morph.translationYDp.dp.toPx()
                alpha = morph.containerAlpha
                this.shape = shape
                clip = true
                if (edgeFade > 0.01f) {
                    compositingStrategy = CompositingStrategy.Offscreen
                }
            }
            .drawWithCache {
                val glowBrush = if (vibrancyGlow > 0.005f) {
                    Brush.verticalGradient(
                        0f to Color.White.copy(alpha = vibrancyGlow),
                        0.45f to Color.Transparent,
                        1f to colors.primary.copy(alpha = vibrancyGlow * 0.6f)
                    )
                } else null
                val fadeBrush = if (edgeFade > 0.01f) {
                    val edgeA = (1f - edgeFade * 0.85f).coerceIn(0.15f, 1f)
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = edgeA),
                        0.12f to Color.Black,
                        0.88f to Color.Black,
                        1f to Color.Black.copy(alpha = edgeA)
                    )
                } else null
                onDrawWithContent {
                    drawContent()
                    if (glowBrush != null) {
                        drawRect(brush = glowBrush)
                    }
                    if (fadeBrush != null) {
                        drawRect(brush = fadeBrush, blendMode = BlendMode.DstIn)
                    }
                }
            }
            .then(interactionModifier),
        shape = shape,
        color = lerp(handleColor, baseSurface, morph.surfaceFraction),
        contentColor = if (useBlur) {
            ensureReadableDockTextColor(colors.onSurface, baseSurface, colors.surface, minContrast = 4.5)
        } else {
            colors.onSurface
        },
        border = BorderStroke(if (useBlur) 0.75.dp else 0.5.dp, lerp(
            Color.Transparent, glassBorderColor, morph.progressFraction
        )),
        tonalElevation = if (useBlur) 0.dp else 4.dp,
        shadowElevation = if (useBlur) 0.dp else (6f * morph.progressFraction).dp
    ) {
        Box(Modifier.fillMaxSize()) {
            content()
            if (noiseAlpha > 0.01f) {
                DockFrostNoiseOverlay(alpha = noiseAlpha)
            }
        }
    }
}

@Composable
private fun DockFrostNoiseOverlay(alpha: Float) {
    val noiseBrush = remember {
        val size = 64
        val pixels = IntArray(size * size)
        var seed = 0x5A17C3
        for (i in pixels.indices) {
            seed = seed * 1664525 + 1013904223
            val v = (seed ushr 24) and 0xFF
            val shade = if (v and 1 == 0) 255 else 0
            val a = ((v ushr 2) and 0x2F)
            pixels[i] = (a shl 24) or (shade shl 16) or (shade shl 8) or shade
        }
        val bitmap = android.graphics.Bitmap.createBitmap(pixels, size, size, android.graphics.Bitmap.Config.ARGB_8888)
        ShaderBrush(ImageShader(bitmap.asImageBitmap(), TileMode.Repeated, TileMode.Repeated))
    }
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { this.alpha = alpha }
            .drawWithCache {
                onDrawBehind {
                    drawRect(brush = noiseBrush)
                }
            }
    )
}
