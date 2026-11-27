package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import androidx.graphics.shapes.RoundedPolygon
import com.example.R

/**
 * Curated expressive shapes for the 5 SideDock quick-action triggers so
 * resting dock previews and the live dock overlay share the exact same silhouettes.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
fun sideDockActionPolygon(index: Int): RoundedPolygon = when (index) {
    0 -> MaterialShapes.SoftBurst
    1 -> MaterialShapes.Cookie4Sided
    2 -> MaterialShapes.Cookie6Sided
    3 -> MaterialShapes.Clover4Leaf
    else -> MaterialShapes.Sunny
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun sideDockActionShape(index: Int): Shape = sideDockActionPolygon(index).toShape()

@Immutable
data class SideDockActionColors(
    val container: Color,
    val content: Color,
    val border: Color,
    val label: Color,
)

private val SIDE_DOCK_HUE_OFFSETS = floatArrayOf(288f, 0f, 216f, 144f, 72f)

/**
 * Derives 5 distinct, theme-adaptive color sets directly from [MaterialTheme.colorScheme]
 * (classic themes, Stone & Cobalt, Material You dynamic palettes, and Monochrome mode).
 */
@Composable
fun sideDockActionColors(
    index: Int,
    isSelected: Boolean,
    useBlur: Boolean,
): SideDockActionColors {
    val scheme = MaterialTheme.colorScheme
    val blurSettings = LocalCobaltBlurSettings.current
    val slot = index.coerceIn(0, SIDE_DOCK_HUE_OFFSETS.lastIndex)
    val dark = ColorUtils.calculateLuminance(scheme.background.toArgb()) < 0.5
    val primaryHsl = FloatArray(3).also { ColorUtils.colorToHSL(scheme.primary.toArgb(), it) }
    val isMonochrome = primaryHsl[1] < 0.08f
    val restGlassAlpha = ((0.24f + blurSettings.tintStrength * 0.54f) * blurSettings.effectAlpha).coerceIn(0.22f, 0.78f)
    val selectedGlassAlpha = ((0.76f + blurSettings.tintStrength * 0.22f) * blurSettings.effectAlpha).coerceIn(0.68f, 0.96f)
    val restBorderBoost = (0.30f + blurSettings.vibrancy * 0.28f).coerceIn(0.25f, 0.65f)

    if (isMonochrome) {
        val restContainers = listOf(
            scheme.surfaceContainerHigh,
            scheme.primaryContainer,
            scheme.surfaceContainerHighest,
            scheme.secondaryContainer,
            scheme.tertiaryContainer,
        )
        val opaqueRest = lerp(restContainers[slot], scheme.surfaceContainerHighest, 0.35f)
        val restContent = ensureAccessibleContrast(scheme.onSurface, opaqueRest, dark, minRatio = 5.0)
        val selContainer = scheme.primary
        val selContent = ensureAccessibleContrast(scheme.onPrimary, selContainer, dark, minRatio = 5.0)
        val container = if (isSelected) {
            if (useBlur) selContainer.copy(alpha = selectedGlassAlpha) else selContainer
        } else if (useBlur) {
            opaqueRest.copy(alpha = restGlassAlpha)
        } else {
            opaqueRest.copy(alpha = blurSettings.fallbackOpacity.coerceIn(0.75f, 1f))
        }
        val content = if (isSelected) selContent else restContent
        val border = if (isSelected) scheme.primary else restContent.copy(alpha = restBorderBoost)
        val label = if (isSelected) scheme.primary else scheme.onSurface
        return SideDockActionColors(container = container, content = content, border = border, label = label)
    }

    val hue = (primaryHsl[0] + SIDE_DOCK_HUE_OFFSETS[slot]) % 360f
    val saturation = primaryHsl[1].coerceIn(0.44f, 0.78f)
    fun hslColor(s: Float, l: Float) = Color(ColorUtils.HSLToColor(floatArrayOf(hue, s, l)))

    // Harmonize each soft resting container with the dock's surface temperature
    val rawRestBg = hslColor(
        s = if (dark) (saturation * 0.68f).coerceIn(0.30f, 0.54f) else (saturation * 0.85f).coerceIn(0.45f, 0.72f),
        l = if (dark) 0.22f else 0.89f
    )
    val opaqueRestBg = if (slot == 1) {
        lerp(scheme.primaryContainer, scheme.surfaceContainerHighest, if (dark) 0.16f else 0.12f)
    } else {
        lerp(rawRestBg, scheme.surfaceContainerHighest, if (dark) 0.24f else 0.22f)
    }

    val rawAccent = if (slot == 1) {
        scheme.primary
    } else {
        hslColor(
            s = saturation,
            l = if (dark) 0.76f else 0.36f
        )
    }
    val restContent = ensureAccessibleContrast(rawAccent, opaqueRestBg, pushTowardWhite = dark, minRatio = 4.8)

    val selContainer = if (slot == 1) {
        scheme.primary
    } else {
        hslColor(
            s = saturation.coerceIn(0.50f, 0.82f),
            l = if (dark) primaryHsl[2].coerceIn(0.62f, 0.74f) else primaryHsl[2].coerceIn(0.38f, 0.48f)
        )
    }
    val selIsDarkBg = ColorUtils.calculateLuminance(selContainer.toArgb()) < 0.35
    val preferredInk = if (selIsDarkBg) Color.White else scheme.surfaceContainerLowest
    val selContent = if (slot == 1) {
        scheme.onPrimary
    } else {
        ensureAccessibleContrast(preferredInk, selContainer, pushTowardWhite = selIsDarkBg, minRatio = 4.8)
    }
    val labelAccent = ensureAccessibleContrast(rawAccent, scheme.surface, pushTowardWhite = dark, minRatio = 4.5)

    return SideDockActionColors(
        container = if (isSelected) {
            if (useBlur) selContainer.copy(alpha = selectedGlassAlpha) else selContainer
        } else if (useBlur) {
            opaqueRestBg.copy(alpha = restGlassAlpha)
        } else {
            opaqueRestBg.copy(alpha = blurSettings.fallbackOpacity.coerceIn(0.75f, 1f))
        },
        content = if (isSelected) selContent else restContent,
        border = if (isSelected) selContainer else restContent.copy(alpha = restBorderBoost),
        label = if (isSelected) labelAccent else scheme.onSurface,
    )
}

private fun ensureAccessibleContrast(foreground: Color, background: Color, pushTowardWhite: Boolean, minRatio: Double): Color {
    var candidate = foreground
    val target = if (pushTowardWhite) Color.White else Color.Black
    repeat(12) {
        if (ColorUtils.calculateContrast(candidate.toArgb(), background.toArgb()) >= minRatio) {
            return candidate
        }
        candidate = lerp(candidate, target, 0.16f)
    }
    return candidate
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private val SETTINGS_ICON_POLYGONS: List<RoundedPolygon> by lazy {
    listOf(
        MaterialShapes.Cookie4Sided,
        MaterialShapes.SoftBurst,
        MaterialShapes.Flower,
        MaterialShapes.Cookie6Sided,
        MaterialShapes.Clover4Leaf,
        MaterialShapes.Sunny,
        MaterialShapes.Cookie7Sided,
        MaterialShapes.Clover8Leaf,
        MaterialShapes.Cookie9Sided,
        MaterialShapes.VerySunny,
        MaterialShapes.SoftBoom,
        MaterialShapes.Pentagon,
        MaterialShapes.Puffy,
        MaterialShapes.Gem,
        MaterialShapes.Cookie12Sided,
    )
}

/**
 * Curated expressive silhouettes for Settings icon badges (replacing circular containers
 * across both the Settings overview rows and Settings sub-screens).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
fun settingsIconPolygon(@DrawableRes icon: Int): RoundedPolygon = when (icon) {
    R.drawable.ic_settings_appearance, R.drawable.ic_settings_theme -> MaterialShapes.Flower
    R.drawable.ic_custom_organization, R.drawable.ic_custom_folder -> MaterialShapes.Cookie4Sided
    R.drawable.ic_settings_widgets -> MaterialShapes.Cookie7Sided
    R.drawable.ic_settings_floating_dock -> MaterialShapes.SoftBoom
    R.drawable.ic_settings_intelligence -> MaterialShapes.SoftBurst
    R.drawable.ic_custom_reminder -> MaterialShapes.Sunny
    R.drawable.ic_custom_movie -> MaterialShapes.Clover4Leaf
    R.drawable.ic_backup_verified -> MaterialShapes.Pentagon
    R.drawable.ic_transfer_export -> MaterialShapes.Gem
    R.drawable.ic_custom_storage -> MaterialShapes.Cookie6Sided
    R.drawable.ic_custom_sync -> MaterialShapes.VerySunny
    R.drawable.ic_custom_globe -> MaterialShapes.Clover8Leaf
    R.drawable.ic_settings_system_health -> MaterialShapes.Cookie12Sided
    R.drawable.ic_custom_help -> MaterialShapes.Puffy
    R.drawable.ic_custom_feedback -> MaterialShapes.Cookie9Sided
    R.drawable.ic_custom_survey -> MaterialShapes.Cookie4Sided
    R.drawable.ic_custom_info -> MaterialShapes.Pentagon
    else -> {
        val hash = ((icon.toLong() * 2654435761L) ushr 16).toInt() and Int.MAX_VALUE
        SETTINGS_ICON_POLYGONS[hash % SETTINGS_ICON_POLYGONS.size]
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun settingsIconShape(@DrawableRes icon: Int): Shape = settingsIconPolygon(icon).toShape()

/**
 * Soft tonal Material 3 Expressive shape backdrop behind an empty-state icon.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveEmptyStateBadge(
    @DrawableRes iconRes: Int,
    polygon: RoundedPolygon = MaterialShapes.Cookie9Sided,
    containerColor: Color = MaterialTheme.colorScheme.secondaryContainer,
    iconTint: Color = MaterialTheme.colorScheme.onSecondaryContainer,
    badgeSize: Dp = 88.dp,
    iconSize: Dp = 36.dp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(badgeSize)
            .clip(polygon.toShape())
            .background(containerColor),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(iconSize),
        )
    }
}
