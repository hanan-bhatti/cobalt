package com.hanan_bhatti.cobalt.ui.components.settings

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.data.model.TypographyPrefs
import com.hanan_bhatti.cobalt.data.repository.SettingsRepository
import com.hanan_bhatti.cobalt.ui.theme.AppColorTheme
import com.hanan_bhatti.cobalt.ui.theme.DynamicColorVariant
import com.hanan_bhatti.cobalt.ui.theme.LocalIsDarkTheme
import com.hanan_bhatti.cobalt.ui.theme.CobaltTheme
import com.hanan_bhatti.cobalt.ui.theme.resolveAppColorScheme
import com.hanan_bhatti.cobalt.ui.viewmodel.CobaltViewModel
import com.hanan_bhatti.cobalt.util.HapticManager
import com.hanan_bhatti.cobalt.core.performance.DevicePerformance

@Composable
fun CardLayoutStyleSheet(
    title: String,
    description: String,
    choices: List<SettingsChoice>,
    selectedKey: String,
    onSelectionChanged: (String) -> Unit,
    onDismiss: () -> Unit
) {
    SettingsBottomSheet(title = title, description = description, onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            val isEditorial = selectedKey == SettingsRepository.CARD_STYLE_EDITORIAL
            val isDark = com.hanan_bhatti.cobalt.ui.theme.LocalIsDarkTheme.current

            // Wireframe skeleton preview matching the active Home list design (curly lines, zero icons)
            Surface(
                color = if (isEditorial) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.surfaceContainerLowest,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isEditorial) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Copper day chapter header wireframe
                        Box(
                            modifier = Modifier
                                .padding(start = 14.dp, top = 11.dp, bottom = 5.dp)
                                .width(42.dp)
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.85f))
                        )

                        WireframeEditorialListRow(
                            hasMedia = true,
                            isDark = isDark,
                            titleWidthFraction = 0.78f,
                            bodyWidthFraction = 0.92f,
                            showBottomDivider = true
                        )

                        WireframeEditorialListRow(
                            hasMedia = false,
                            isDark = isDark,
                            titleWidthFraction = 0.68f,
                            bodyWidthFraction = 0.84f,
                            showBottomDivider = false
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WireframeListCard(
                            titleWidthFraction = 0.74f,
                            bodyWidthFraction = 0.88f
                        )
                        WireframeListCard(
                            titleWidthFraction = 0.58f,
                            bodyWidthFraction = 0.78f
                        )
                    }
                }
            }

            // Options list (Editorial vs Classic) - clean typography, no icons
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                choices.forEach { choice ->
                    val isSelected = choice.key == selectedKey
                    val foreground = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                    Surface(
                        onClick = {
                            onSelectionChanged(choice.key)
                        },
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { selected = isSelected }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 64.dp)
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    choice.label,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = foreground
                                )
                                choice.description?.let {
                                    Text(
                                        it,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (isSelected) foreground else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (isSelected) {
                                Icon(
                                    painterResource(R.drawable.ic_custom_check),
                                    contentDescription = null,
                                    tint = foreground,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WireframeEditorialListRow(
    hasMedia: Boolean,
    isDark: Boolean,
    titleWidthFraction: Float,
    bodyWidthFraction: Float,
    showBottomDivider: Boolean
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(
                        start = 14.dp,
                        end = if (hasMedia) 10.dp else 14.dp,
                        top = 10.dp,
                        bottom = 11.dp
                    ),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (hasMedia) {
                    WireframeCurlyLine(
                        modifier = Modifier
                            .fillMaxWidth(titleWidthFraction)
                            .height(10.dp),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
                        strokeWidth = 2.dp,
                        waveLength = 8.dp,
                        waveAmplitude = 2.dp
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        WireframeCurlyLine(
                            modifier = Modifier
                                .fillMaxWidth(titleWidthFraction)
                                .height(10.dp),
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
                            strokeWidth = 2.dp,
                            waveLength = 8.dp,
                            waveAmplitude = 2.dp
                        )
                        WireframeDatePillSkeleton(overMedia = false, isDark = isDark)
                    }
                }

                WireframeCurlyLine(
                    modifier = Modifier
                        .fillMaxWidth(bodyWidthFraction)
                        .height(8.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f),
                    strokeWidth = 1.5.dp,
                    waveLength = 7.dp,
                    waveAmplitude = 1.75.dp
                )

                WireframeCurlyLine(
                    modifier = Modifier
                        .fillMaxWidth(0.34f)
                        .height(7.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                    strokeWidth = 1.5.dp,
                    waveLength = 7.dp,
                    waveAmplitude = 1.5.dp
                )
            }

            if (hasMedia) {
                Box(
                    modifier = Modifier
                        .width(72.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                ) {
                    WireframeDatePillSkeleton(
                        overMedia = true,
                        isDark = isDark,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 6.dp, end = 6.dp)
                    )
                }
            }
        }

        if (showBottomDivider) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
            ) {
                Spacer(modifier = Modifier.width(14.dp))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f))
                )
                if (hasMedia) {
                    Box(
                        modifier = Modifier
                            .width(72.dp)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.background)
                    )
                }
            }
        }
    }
}

@Composable
private fun WireframeDatePillSkeleton(
    overMedia: Boolean,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val bgColor = when {
        overMedia -> com.hanan_bhatti.cobalt.ui.theme.MediaPillOverlayBg
        isDark -> MaterialTheme.colorScheme.surfaceContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val borderColor = if (overMedia) {
        com.hanan_bhatti.cobalt.ui.theme.MediaPillOverlayBorder
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)
    }
    val barColor = if (overMedia) {
        com.hanan_bhatti.cobalt.ui.theme.MediaPillOverlayFg.copy(alpha = 0.88f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
    }

    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(bgColor)
            .border(width = 0.5.dp, color = borderColor, shape = CircleShape)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(18.dp)
                .height(3.dp)
                .clip(CircleShape)
                .background(barColor)
        )
    }
}

@Composable
fun WireframeListCard(
    titleWidthFraction: Float,
    bodyWidthFraction: Float,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .padding(12.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Skeleton thumbnail placeholder - clean rounded box, no icon
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.8f))
            )

            // Content skeleton wireframe curly lines
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Meta / tag curly line
                WireframeCurlyLine(
                    modifier = Modifier
                        .fillMaxWidth(0.32f)
                        .height(8.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                    strokeWidth = 1.75.dp,
                    waveLength = 7.dp,
                    waveAmplitude = 2.dp
                )

                // Title curly line (prominent)
                WireframeCurlyLine(
                    modifier = Modifier
                        .fillMaxWidth(titleWidthFraction)
                        .height(12.dp),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
                    strokeWidth = 2.25.dp,
                    waveLength = 8.dp,
                    waveAmplitude = 2.5.dp
                )

                // Body description curly line (lighter)
                WireframeCurlyLine(
                    modifier = Modifier
                        .fillMaxWidth(bodyWidthFraction)
                        .height(8.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.40f),
                    strokeWidth = 1.5.dp,
                    waveLength = 7.dp,
                    waveAmplitude = 2.dp
                )
            }
        }
    }
}

@Composable
fun WireframeCurlyLine(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
    strokeWidth: Dp = 2.dp,
    waveLength: Dp = 8.dp,
    waveAmplitude: Dp = 2.5.dp
) {
    val density = LocalDensity.current
    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        val midY = height / 2f
        val strokePx = with(density) { strokeWidth.toPx() }
        val waveLenPx = with(density) { waveLength.toPx() }
        val ampPx = with(density) { waveAmplitude.toPx() }

        if (width <= 0f || waveLenPx <= 0f) return@Canvas

        val path = Path()
        path.moveTo(0f, midY)
        var x = 0f
        var dir = -1f
        while (x < width) {
            val nextX = (x + waveLenPx).coerceAtMost(width)
            val cpX = x + (nextX - x) / 2f
            val cpY = midY + dir * ampPx
            path.quadraticTo(cpX, cpY, nextX, midY)
            x = nextX
            dir = -dir
        }

        drawPath(
            path = path,
            color = color,
            style = Stroke(
                width = strokePx,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
    }
}

internal fun AppColorTheme.labelRes(): Int = when (this) {
    AppColorTheme.CLASSIC_ORANGE -> R.string.settings_color_theme_classic_orange
    AppColorTheme.STONE_COBALT -> R.string.settings_color_theme_stone_cobalt
}

internal fun AppColorTheme.descriptionRes(): Int = when (this) {
    AppColorTheme.CLASSIC_ORANGE -> R.string.settings_color_theme_classic_orange_description
    AppColorTheme.STONE_COBALT -> R.string.settings_color_theme_stone_cobalt_description
}

internal fun DynamicColorVariant.labelRes(): Int = when (this) {
    DynamicColorVariant.SYSTEM -> R.string.settings_wallpaper_palette_system
    DynamicColorVariant.VIBRANT -> R.string.settings_wallpaper_palette_vibrant
    DynamicColorVariant.EXPRESSIVE -> R.string.settings_wallpaper_palette_expressive
    DynamicColorVariant.FRUIT_SALAD -> R.string.settings_wallpaper_palette_fruit_salad
    DynamicColorVariant.MONOCHROME -> R.string.settings_wallpaper_palette_monochrome
}

/**
 * Three-segment Material palette circle:
 * top semicircle = [topColor] (primary),
 * bottom-left quarter = [bottomLeftColor] (primaryContainer),
 * bottom-right quarter = [bottomRightColor] (secondary).
 */
@Composable
fun SplitCircleColorSwatch(
    topColor: Color,
    bottomLeftColor: Color,
    bottomRightColor: Color,
    modifier: Modifier = Modifier,
    ringColor: Color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
) {
    Canvas(modifier = modifier.clip(CircleShape)) {
        drawArc(
            color = topColor,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = true,
        )
        drawArc(
            color = bottomLeftColor,
            startAngle = 90f,
            sweepAngle = 90f,
            useCenter = true,
        )
        drawArc(
            color = bottomRightColor,
            startAngle = 0f,
            sweepAngle = 90f,
            useCenter = true,
        )
        drawCircle(
            color = ringColor,
            style = Stroke(width = 1.dp.toPx()),
        )
    }
}

@Composable
internal fun DynamicWallpaperPaletteRow(
    isDark: Boolean,
    selectedVariant: DynamicColorVariant,
    fallbackTheme: AppColorTheme,
    onVariantSelected: (DynamicColorVariant) -> Unit,
    shape: androidx.compose.ui.graphics.Shape,
) {
    val context = LocalContext.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = shape,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("wallpaper_palette_row"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DynamicColorVariant.entries.forEach { variant ->
                val scheme = remember(isDark, variant, fallbackTheme) {
                    resolveAppColorScheme(
                        context = context,
                        darkTheme = isDark,
                        dynamicColor = true,
                        colorTheme = fallbackTheme,
                        dynamicColorVariant = variant,
                    )
                }
                val isSelected = variant == selectedVariant
                val label = stringResource(variant.labelRes())
                Surface(
                    onClick = {
                        HapticManager.performClick(context)
                        onVariantSelected(variant)
                    },
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                        },
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("wallpaper_palette_${variant.key}")
                        .semantics {
                            selected = isSelected
                            contentDescription = label
                        },
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        SplitCircleColorSwatch(
                            topColor = scheme.primary,
                            bottomLeftColor = scheme.primaryContainer,
                            bottomRightColor = scheme.secondary,
                            modifier = Modifier.size(36.dp),
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun ColorPaletteSelectorRow(
    isDark: Boolean,
    selectedTheme: AppColorTheme,
    onClick: () -> Unit,
    shape: androidx.compose.ui.graphics.Shape,
) {
    val context = LocalContext.current
    val activeScheme = remember(isDark, selectedTheme) {
        resolveAppColorScheme(
            context = context,
            darkTheme = isDark,
            dynamicColor = false,
            colorTheme = selectedTheme,
        )
    }
    ExpressiveSettingsNavigationItem(
        title = stringResource(R.string.settings_color_palette),
        subtitle = stringResource(selectedTheme.labelRes()),
        onClick = onClick,
        shape = shape,
        compact = true,
        modifier = Modifier.testTag("color_palette_row"),
        trailingContent = {
            SplitCircleColorSwatch(
                topColor = activeScheme.primary,
                bottomLeftColor = activeScheme.primaryContainer,
                bottomRightColor = activeScheme.secondary,
                modifier = Modifier.size(32.dp),
            )
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ColorPaletteBottomSheet(
    isDark: Boolean,
    selectedTheme: AppColorTheme,
    typography: TypographyPrefs,
    onThemeSelected: (AppColorTheme) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    SettingsBottomSheet(
        title = stringResource(R.string.settings_color_palette),
        description = stringResource(R.string.settings_color_palette_sheet_description),
        onDismiss = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Compact live scoped preview reflecting the active dark/light mode and selected theme
            CobaltTheme(
                darkTheme = isDark,
                dynamicColor = false,
                colorTheme = selectedTheme,
                typographyPrefs = typography,
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.background,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .height(18.dp)
                                            .width(64.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.CenterStart,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .padding(horizontal = 8.dp)
                                                .fillMaxWidth()
                                                .height(5.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)),
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary),
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.76f)
                                        .height(10.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f)),
                                )
                                WireframeCurlyLine(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                    modifier = Modifier
                                        .fillMaxWidth(0.9f)
                                        .height(6.dp),
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .width(48.dp)
                                            .height(16.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.secondary),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .width(38.dp)
                                            .height(16.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.secondaryContainer),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Extensible built-in color theme cards
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppColorTheme.entries.forEach { theme ->
                    val isSelected = theme == selectedTheme
                    val foreground = if (isSelected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                    val previewScheme = remember(isDark, theme) {
                        resolveAppColorScheme(
                            context = context,
                            darkTheme = isDark,
                            dynamicColor = false,
                            colorTheme = theme,
                        )
                    }
                    Surface(
                        onClick = {
                            HapticManager.performClick(context)
                            onThemeSelected(theme)
                        },
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("color_theme_option_${theme.key}")
                            .semantics { selected = isSelected },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 68.dp)
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            SplitCircleColorSwatch(
                                topColor = previewScheme.primary,
                                bottomLeftColor = previewScheme.primaryContainer,
                                bottomRightColor = previewScheme.secondary,
                                modifier = Modifier.size(40.dp),
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = stringResource(theme.labelRes()),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = foreground,
                                )
                                Text(
                                    text = stringResource(theme.descriptionRes()),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (isSelected) {
                                        foreground.copy(alpha = 0.85f)
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_custom_check),
                                    contentDescription = null,
                                    tint = foreground,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

