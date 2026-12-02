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

package com.hanan_bhatti.cobalt.ui.components.archive

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.data.model.SavedItemType
import com.hanan_bhatti.cobalt.data.model.getBestImagePath
import com.hanan_bhatti.cobalt.ui.components.common.LocalCobaltBlurSettings
import com.hanan_bhatti.cobalt.ui.components.common.bounceClick
import com.hanan_bhatti.cobalt.ui.components.common.cobaltHazeSource
import com.hanan_bhatti.cobalt.ui.components.common.rememberCobaltBlurEnabled
import com.hanan_bhatti.cobalt.ui.theme.LocalIsDarkTheme
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur

private data class PeekSlot(
    val offsetX: Dp,
    val offsetY: Dp,
    val rotation: Float,
    val scale: Float
)

@Stable
internal data class FolderLayerPalette(
    val safeAccent: Color,
    val backFillTop: Color,
    val backFillBottom: Color,
    val backBorderTop: Color,
    val backBorderBottom: Color,
    val frontTopLeft: Color,
    val frontMid: Color,
    val frontBottomRight: Color,
    val frontRimStart: Color,
    val frontRimEnd: Color,
    val iconTint: Color
)

@Composable
internal fun rememberArchiveBoxAccent(): Color {
    val colors = MaterialTheme.colorScheme
    return remember(colors.secondary, colors.primary) {
        lerp(colors.secondary, colors.primary, 0.25f)
    }
}

@Composable
internal fun rememberFolderLayerPalette(
    accentColor: Color,
    isDark: Boolean,
    blurActive: Boolean = false
): FolderLayerPalette {
    val colors = MaterialTheme.colorScheme
    return remember(accentColor, isDark, blurActive, colors) {
        val safeAccent = if (!isDark && accentColor.luminance() > 0.62f) {
            lerp(accentColor, colors.onSurface, 0.25f)
        } else {
            accentColor
        }
        val topAlpha = if (blurActive) 0.56f else 0.84f
        val midAlpha = if (blurActive) 0.82f else 0.94f
        val bottomAlpha = if (blurActive) 0.95f else 0.98f
        val darkBase = if (isDark) colors.surfaceContainerLowest else colors.onSurface
        FolderLayerPalette(
            safeAccent = safeAccent,
            backFillTop = lerp(colors.surfaceContainerHigh, safeAccent, if (isDark) 0.28f else 0.22f),
            backFillBottom = lerp(colors.surfaceContainerLowest, safeAccent, if (isDark) 0.16f else 0.15f),
            backBorderTop = safeAccent.copy(alpha = if (isDark) 0.38f else 0.32f),
            backBorderBottom = colors.outlineVariant.copy(alpha = if (isDark) 0.30f else 0.38f),
            frontTopLeft = lerp(safeAccent, Color.White, if (isDark) 0.22f else 0.18f).copy(alpha = topAlpha),
            frontMid = (if (isDark) lerp(safeAccent, colors.surfaceContainerLowest, 0.26f) else safeAccent).copy(alpha = midAlpha),
            frontBottomRight = (if (isDark) lerp(safeAccent, colors.surfaceContainerLowest, 0.64f) else lerp(safeAccent, darkBase, 0.34f)).copy(alpha = bottomAlpha),
            frontRimStart = lerp(safeAccent, Color.White, 0.54f).copy(alpha = 0.78f),
            frontRimEnd = safeAccent.copy(alpha = if (isDark) 0.22f else 0.28f),
            iconTint = lerp(safeAccent, Color.White, 0.76f)
        )
    }
}

@Composable
private fun rememberFolderFrontBlurModifier(
    hazeState: HazeState,
    accentColor: Color,
    blurRadius: Dp,
    enabled: Boolean
): Modifier {
    if (!enabled) return Modifier
    val blurStyle = remember(accentColor, blurRadius) {
        HazeBlurStyle {
            backgroundColor(Color.Transparent)
            colorEffects(listOf(HazeColorEffect.tint(accentColor.copy(alpha = 0.14f))))
            blurRadius(blurRadius)
            progressive(HazeProgressive.verticalGradient(startIntensity = 1f, endIntensity = 0.12f))
        }
    }
    return Modifier.hazeBlur(
        input = HazeInput.Sources(hazeState),
        style = blurStyle,
        performanceMode = HazePerformanceMode.Performance
    )
}

/**
 * 3-layer tactile folder card with recessed back shell, 3-4 fanned recent items
 * (or faint dashed ghost placeholders when empty), and a frosted blurred front pocket.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun LayeredFolderCard(
    name: String,
    count: Int,
    iconResId: Int,
    accentColor: Color,
    recentItems: List<SavedItem>,
    isCompact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    onLongClickLabel: String? = null
) {
    val isDark = LocalIsDarkTheme.current
    val density = LocalDensity.current
    val blurSettings = LocalCobaltBlurSettings.current
    val blurEnabled = rememberCobaltBlurEnabled(blurSettings)
    val cardBlurRadius = (blurSettings.blurRadiusDp * 0.8f).coerceIn(8f, 24f).dp
    val cardHazeState = remember { HazeState() }
    val interactionSource = remember { MutableInteractionSource() }
    val cardHeight = if (isCompact) 118.dp else 126.dp

    val visibleItems = remember(recentItems) {
        recentItems.take(4).reversed()
    }
    val palette = rememberFolderLayerPalette(accentColor, isDark, blurActive = blurEnabled)
    val frontShape = remember(isCompact, density) {
        val topR = with(density) { 14.dp.toPx() }
        val bottomR = with(density) { 18.dp.toPx() }
        GenericShape { size, _ ->
            addPath(
                buildFolderSilhouettePath(
                    size = size,
                    tabTopFraction = 0.25f,
                    pocketTopFraction = 0.40f,
                    tabFlatFraction = if (isCompact) 0.30f else 0.22f,
                    slopeEndFraction = if (isCompact) 0.48f else 0.36f,
                    topRadiusPx = topR,
                    bottomRadiusPx = bottomR
                )
            )
        }
    }

    Box(
        modifier = modifier
            .height(cardHeight)
            .bounceClick(interactionSource)
            .clip(RoundedCornerShape(18.dp))
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick,
                onLongClickLabel = onLongClickLabel
            )
    ) {
        // Source container: Back shell + peeking cards so the front flap blurs them in real time
        Box(
            modifier = Modifier
                .fillMaxSize()
                .cobaltHazeSource(state = cardHazeState, enabled = blurEnabled)
        ) {
            // Layer 1: Recessed folder back silhouette
            Canvas(modifier = Modifier.fillMaxSize()) {
                val backPath = buildFolderSilhouettePath(
                    size = size,
                    tabTopFraction = 0.04f,
                    pocketTopFraction = 0.13f,
                    tabFlatFraction = if (isCompact) 0.32f else 0.24f,
                    slopeEndFraction = if (isCompact) 0.48f else 0.37f,
                    topRadiusPx = 14.dp.toPx(),
                    bottomRadiusPx = 18.dp.toPx()
                )
                drawPath(
                    path = backPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(palette.backFillTop, palette.backFillBottom),
                        startY = 0f,
                        endY = size.height
                    )
                )
                drawPath(
                    path = backPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(palette.backBorderTop, palette.backBorderBottom),
                        startY = 0f,
                        endY = size.height
                    ),
                    style = Stroke(width = 1.dp.toPx())
                )
            }

            // Layer 2: Middle peeking recent item cards (or faint dashed ghost placeholders when empty)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 1.dp, start = if (isCompact) 20.dp else 32.dp, end = 6.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                val peekWidth = if (isCompact) 50.dp else 72.dp
                val peekHeight = if (isCompact) 58.dp else 64.dp

                if (visibleItems.isEmpty()) {
                    val ghostSlots = if (isCompact) {
                        listOf(
                            PeekSlot(offsetX = (-8).dp, offsetY = 6.dp, rotation = -7f, scale = 0.94f),
                            PeekSlot(offsetX = 9.dp, offsetY = 4.dp, rotation = 6f, scale = 1.0f)
                        )
                    } else {
                        listOf(
                            PeekSlot(offsetX = (-15).dp, offsetY = 6.dp, rotation = -7f, scale = 0.94f),
                            PeekSlot(offsetX = 15.dp, offsetY = 4.dp, rotation = 6f, scale = 1.0f)
                        )
                    }
                    ghostSlots.forEachIndexed { idx, slot ->
                        EmptyFolderGhostCard(
                            accentColor = palette.safeAccent,
                            isDark = isDark,
                            alphaFactor = if (idx == 0) 0.65f else 1f,
                            modifier = Modifier
                                .offset(x = slot.offsetX, y = slot.offsetY)
                                .size(width = peekWidth, height = peekHeight)
                                .graphicsLayer {
                                    rotationZ = slot.rotation
                                    scaleX = slot.scale
                                    scaleY = slot.scale
                                }
                        )
                    }
                } else {
                    val slots = peekSlotsFor(count = visibleItems.size, isCompact = isCompact)
                    visibleItems.forEachIndexed { index, item ->
                        val slot = slots[index]
                        FolderPeekItemCard(
                            item = item,
                            accentColor = palette.safeAccent,
                            isDark = isDark,
                            modifier = Modifier
                                .offset(x = slot.offsetX, y = slot.offsetY)
                                .size(width = peekWidth, height = peekHeight)
                                .graphicsLayer {
                                    rotationZ = slot.rotation
                                    scaleX = slot.scale
                                    scaleY = slot.scale
                                }
                        )
                    }
                }
            }
        }

        // Layer 3: Upper-blurred frosted gradient front pocket flap + rim + metadata
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(frontShape)
                .then(
                    rememberFolderFrontBlurModifier(
                        hazeState = cardHazeState,
                        accentColor = palette.safeAccent,
                        blurRadius = cardBlurRadius,
                        enabled = blurEnabled
                    )
                )
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val frontPath = buildFolderSilhouettePath(
                    size = size,
                    tabTopFraction = 0.25f,
                    pocketTopFraction = 0.40f,
                    tabFlatFraction = if (isCompact) 0.30f else 0.22f,
                    slopeEndFraction = if (isCompact) 0.48f else 0.36f,
                    topRadiusPx = 14.dp.toPx(),
                    bottomRadiusPx = 18.dp.toPx()
                )
                drawPath(
                    path = frontPath,
                    brush = Brush.linearGradient(
                        colorStops = arrayOf(
                            0.0f to palette.frontTopLeft,
                            0.42f to palette.frontMid,
                            1.0f to palette.frontBottomRight
                        ),
                        start = Offset(0f, size.height * 0.24f),
                        end = Offset(size.width * 0.95f, size.height)
                    )
                )
                // Soft inner top-lip specular sheen
                drawPath(
                    path = frontPath,
                    brush = Brush.linearGradient(
                        colors = listOf(palette.frontRimStart, palette.frontRimEnd),
                        start = Offset(0f, size.height * 0.24f),
                        end = Offset(size.width, size.height)
                    ),
                    style = Stroke(width = 1.25.dp.toPx())
                )
            }

            // Metadata inside the front pocket
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = if (isCompact) 12.dp else 16.dp,
                        end = if (isCompact) 10.dp else 14.dp,
                        bottom = if (isCompact) 10.dp else 13.dp
                    ),
                verticalArrangement = Arrangement.Bottom
            ) {
                Icon(
                    painter = painterResource(id = iconResId),
                    contentDescription = null,
                    tint = palette.iconTint,
                    modifier = Modifier.size(if (isCompact) 20.dp else 23.dp)
                )
                Spacer(modifier = Modifier.height(if (isCompact) 4.dp else 5.dp))
                Text(
                    text = name,
                    style = if (isCompact) {
                        MaterialTheme.typography.labelLarge
                    } else {
                        MaterialTheme.typography.titleSmall
                    },
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White.copy(alpha = 0.96f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = pluralStringResource(R.plurals.folders_item_count, count, count),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.68f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Compact 3-layer folder badge with 1-2 peeking items (or dashed ghost placeholder)
 * and a centered folder icon on the front flap for Custom Folders list rows.
 */
@Composable
internal fun MiniLayeredFolderBadge(
    iconResId: Int,
    accentColor: Color,
    recentItems: List<SavedItem>,
    modifier: Modifier = Modifier,
    scaleFactor: Float = 1f
) {
    val isDark = LocalIsDarkTheme.current
    val density = LocalDensity.current
    val blurSettings = LocalCobaltBlurSettings.current
    val blurEnabled = rememberCobaltBlurEnabled(blurSettings)
    val badgeBlurRadius = (blurSettings.blurRadiusDp * 0.55f).coerceIn(6f, 18f).dp * scaleFactor
    val badgeHazeState = remember { HazeState() }
    val palette = rememberFolderLayerPalette(accentColor, isDark, blurActive = blurEnabled)
    val visibleItems = remember(recentItems) {
        recentItems.take(2).reversed()
    }
    val w = 58.dp * scaleFactor
    val h = 50.dp * scaleFactor
    val corner = 10.dp * scaleFactor
    val peekW = 28.dp * scaleFactor
    val peekH = 30.dp * scaleFactor
    val peekCorner = 5.5.dp * scaleFactor
    val frontShape = remember(scaleFactor, density) {
        val topR = with(density) { (6.dp * scaleFactor).toPx() }
        val bottomR = with(density) { corner.toPx() }
        GenericShape { size, _ ->
            addPath(
                buildFolderSilhouettePath(
                    size = size,
                    tabTopFraction = 0.24f,
                    pocketTopFraction = 0.40f,
                    tabFlatFraction = 0.30f,
                    slopeEndFraction = 0.48f,
                    topRadiusPx = topR,
                    bottomRadiusPx = bottomR
                )
            )
        }
    }

    Box(
        modifier = modifier
            .size(width = w, height = h)
            .clip(RoundedCornerShape(corner))
    ) {
        // Source container: Back shell + peeking items
        Box(
            modifier = Modifier
                .fillMaxSize()
                .cobaltHazeSource(state = badgeHazeState, enabled = blurEnabled)
        ) {
            // Layer 1: Back shell
            Canvas(modifier = Modifier.fillMaxSize()) {
                val backPath = buildFolderSilhouettePath(
                    size = size,
                    tabTopFraction = 0.04f,
                    pocketTopFraction = 0.14f,
                    tabFlatFraction = 0.34f,
                    slopeEndFraction = 0.50f,
                    topRadiusPx = (6.dp * scaleFactor).toPx(),
                    bottomRadiusPx = corner.toPx()
                )
                drawPath(
                    path = backPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(palette.backFillTop, palette.backFillBottom),
                        startY = 0f,
                        endY = size.height
                    )
                )
                drawPath(
                    path = backPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(palette.backBorderTop, palette.backBorderBottom),
                        startY = 0f,
                        endY = size.height
                    ),
                    style = Stroke(width = 0.85.dp.toPx())
                )
            }

            // Layer 2: 1-2 peeking items (or faint dashed ghost placeholders when empty)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 1.dp * scaleFactor, start = 10.dp * scaleFactor, end = 4.dp * scaleFactor),
                contentAlignment = Alignment.TopCenter
            ) {
                if (visibleItems.isEmpty()) {
                    val ghostSlots = listOf(
                        PeekSlot(offsetX = (-4).dp * scaleFactor, offsetY = 3.dp * scaleFactor, rotation = -7f, scale = 0.93f),
                        PeekSlot(offsetX = 4.dp * scaleFactor, offsetY = 2.dp * scaleFactor, rotation = 6f, scale = 1.0f)
                    )
                    ghostSlots.forEachIndexed { idx, slot ->
                        EmptyFolderGhostCard(
                            accentColor = palette.safeAccent,
                            isDark = isDark,
                            alphaFactor = if (idx == 0) 0.65f else 1f,
                            cornerRadius = peekCorner,
                            modifier = Modifier
                                .offset(x = slot.offsetX, y = slot.offsetY)
                                .size(width = peekW, height = peekH)
                                .graphicsLayer {
                                    rotationZ = slot.rotation
                                    scaleX = slot.scale
                                    scaleY = slot.scale
                                }
                        )
                    }
                } else {
                    val slots = if (visibleItems.size == 1) {
                        listOf(PeekSlot(offsetX = 1.dp * scaleFactor, offsetY = 1.5.dp * scaleFactor, rotation = 4f, scale = 1.0f))
                    } else {
                        listOf(
                            PeekSlot(offsetX = (-5).dp * scaleFactor, offsetY = 3.dp * scaleFactor, rotation = -8f, scale = 0.94f),
                            PeekSlot(offsetX = 5.dp * scaleFactor, offsetY = 1.5.dp * scaleFactor, rotation = 6f, scale = 1.0f)
                        )
                    }
                    visibleItems.forEachIndexed { index, item ->
                        val slot = slots[index]
                        FolderPeekItemCard(
                            item = item,
                            accentColor = palette.safeAccent,
                            isDark = isDark,
                            cornerRadius = peekCorner,
                            isMini = scaleFactor < 1.15f,
                            modifier = Modifier
                                .offset(x = slot.offsetX, y = slot.offsetY)
                                .size(width = peekW, height = peekH)
                                .graphicsLayer {
                                    rotationZ = slot.rotation
                                    scaleX = slot.scale
                                    scaleY = slot.scale
                                }
                        )
                    }
                }
            }
        }

        // Layer 3: Upper-blurred front pocket flap + centered folder icon
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(frontShape)
                .then(
                    rememberFolderFrontBlurModifier(
                        hazeState = badgeHazeState,
                        accentColor = palette.safeAccent,
                        blurRadius = badgeBlurRadius,
                        enabled = blurEnabled
                    )
                )
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val frontPath = buildFolderSilhouettePath(
                    size = size,
                    tabTopFraction = 0.24f,
                    pocketTopFraction = 0.40f,
                    tabFlatFraction = 0.30f,
                    slopeEndFraction = 0.48f,
                    topRadiusPx = (6.dp * scaleFactor).toPx(),
                    bottomRadiusPx = corner.toPx()
                )
                drawPath(
                    path = frontPath,
                    brush = Brush.linearGradient(
                        colorStops = arrayOf(
                            0.0f to palette.frontTopLeft,
                            0.42f to palette.frontMid,
                            1.0f to palette.frontBottomRight
                        ),
                        start = Offset(0f, size.height * 0.22f),
                        end = Offset(size.width * 0.95f, size.height)
                    )
                )
                drawPath(
                    path = frontPath,
                    brush = Brush.linearGradient(
                        colors = listOf(palette.frontRimStart, palette.frontRimEnd),
                        start = Offset(0f, size.height * 0.22f),
                        end = Offset(size.width, size.height)
                    ),
                    style = Stroke(width = (1.dp * scaleFactor).toPx())
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 18.dp * scaleFactor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = iconResId),
                    contentDescription = null,
                    tint = palette.iconTint,
                    modifier = Modifier.size(19.dp * scaleFactor)
                )
            }
        }
    }
}

private fun peekSlotsFor(count: Int, isCompact: Boolean): List<PeekSlot> {
    return if (isCompact) {
        when (count) {
            1 -> listOf(PeekSlot(2.dp, 3.dp, 4f, 1.0f))
            2 -> listOf(
                PeekSlot((-10).dp, 5.dp, -7f, 0.95f),
                PeekSlot(10.dp, 3.dp, 7f, 1.0f)
            )
            3 -> listOf(
                PeekSlot((-17).dp, 6.dp, -9f, 0.92f),
                PeekSlot(0.dp, 2.dp, 1f, 0.97f),
                PeekSlot(16.dp, 5.dp, 9f, 1.0f)
            )
            else -> listOf(
                PeekSlot((-21).dp, 7.dp, -11f, 0.90f),
                PeekSlot((-8).dp, 3.dp, -4f, 0.94f),
                PeekSlot(5.dp, 2.dp, 4f, 0.97f),
                PeekSlot(18.dp, 6.dp, 10f, 1.0f)
            )
        }
    } else {
        when (count) {
            1 -> listOf(PeekSlot(4.dp, 3.dp, 4f, 1.0f))
            2 -> listOf(
                PeekSlot((-16).dp, 5.dp, -7f, 0.95f),
                PeekSlot(16.dp, 3.dp, 7f, 1.0f)
            )
            3 -> listOf(
                PeekSlot((-30).dp, 6.dp, -9f, 0.93f),
                PeekSlot(0.dp, 2.dp, 1f, 0.97f),
                PeekSlot(29.dp, 5.dp, 9f, 1.0f)
            )
            else -> listOf(
                PeekSlot((-38).dp, 7.dp, -11f, 0.91f),
                PeekSlot((-14).dp, 3.dp, -4f, 0.95f),
                PeekSlot(11.dp, 2.dp, 4f, 0.98f),
                PeekSlot(35.dp, 6.dp, 11f, 1.0f)
            )
        }
    }
}

internal fun buildFolderSilhouettePath(
    size: Size,
    tabTopFraction: Float,
    pocketTopFraction: Float,
    tabFlatFraction: Float,
    slopeEndFraction: Float,
    topRadiusPx: Float,
    bottomRadiusPx: Float
): Path {
    val w = size.width
    val h = size.height
    val tabTopY = h * tabTopFraction
    val pocketTopY = h * pocketTopFraction
    val tabFlatEnd = w * tabFlatFraction
    val slopeEnd = w * slopeEndFraction
    val midX = (tabFlatEnd + slopeEnd) * 0.5f
    val tlR = topRadiusPx.coerceAtMost(tabFlatEnd * 0.45f)
    val trR = topRadiusPx.coerceAtMost((w - slopeEnd) * 0.45f)
    val bR = bottomRadiusPx.coerceAtMost(minOf(w, h) * 0.3f)

    return Path().apply {
        moveTo(0f, tabTopY + tlR)
        quadraticTo(0f, tabTopY, tlR, tabTopY)
        lineTo(tabFlatEnd, tabTopY)
        cubicTo(
            midX, tabTopY,
            midX, pocketTopY,
            slopeEnd, pocketTopY
        )
        lineTo(w - trR, pocketTopY)
        quadraticTo(w, pocketTopY, w, pocketTopY + trR)
        lineTo(w, h - bR)
        quadraticTo(w, h, w - bR, h)
        lineTo(bR, h)
        quadraticTo(0f, h, 0f, h - bR)
        close()
    }
}

@Composable
private fun EmptyFolderGhostCard(
    accentColor: Color,
    isDark: Boolean,
    alphaFactor: Float,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 8.dp
) {
    val fillTop = accentColor.copy(alpha = (if (isDark) 0.14f else 0.15f) * alphaFactor)
    val fillBottom = accentColor.copy(alpha = (if (isDark) 0.04f else 0.05f) * alphaFactor)
    val stroke = (if (isDark) Color.White else accentColor).copy(
        alpha = (if (isDark) 0.28f else 0.40f) * alphaFactor
    )
    Canvas(modifier = modifier) {
        val radius = cornerRadius.toPx()
        val dash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()), 0f)
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(fillTop, fillBottom)),
            cornerRadius = CornerRadius(radius, radius)
        )
        drawRoundRect(
            color = stroke,
            cornerRadius = CornerRadius(radius, radius),
            style = Stroke(width = 1.dp.toPx(), pathEffect = dash)
        )
        val barWidth = size.width * 0.46f
        val barTop = (size.height * 0.16f).coerceIn(4.dp.toPx(), 8.dp.toPx())
        drawRoundRect(
            color = stroke.copy(alpha = stroke.alpha * 0.72f),
            topLeft = Offset((size.width - barWidth) * 0.5f, barTop),
            size = Size(barWidth, 2.5.dp.toPx()),
            cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx())
        )
    }
}

@Composable
private fun FolderPeekItemCard(
    item: SavedItem,
    accentColor: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 8.dp,
    isMini: Boolean = false
) {
    val shape = RoundedCornerShape(cornerRadius)
    val borderColor = if (isDark) Color.White.copy(alpha = 0.26f) else Color.White.copy(alpha = 0.72f)
    val imagePath = remember(item.id, item.thumbnailPath, item.content, item.linkImage, item.backdropUrl) {
        item.getBestImagePath()
    }

    Box(
        modifier = modifier
            .shadow(elevation = if (isMini) 3.dp else 5.dp, shape = shape, clip = false)
            .clip(shape)
            .border(0.85.dp, borderColor, shape)
    ) {
        if (!imagePath.isNullOrBlank()) {
            AsyncImage(
                model = imagePath,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            // Subtle glossy top highlight on photo/media cards
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxSize(0.45f)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.White.copy(alpha = 0.18f), Color.Transparent)
                        )
                    )
            )
            if (item.type == SavedItemType.VIDEO) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = if (isMini) 3.dp else 6.dp)
                        .size(if (isMini) 13.dp else 19.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.58f))
                        .border(0.9.dp, Color.White.copy(alpha = 0.88f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_custom_play),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(if (isMini) 6.dp else 9.dp)
                    )
                }
            }
        } else {
            when (item.type) {
                SavedItemType.LINK -> LinkPeekSurface(accentColor, isMini = isMini)
                SavedItemType.TEXT -> TextPeekSurface(accentColor, isMini = isMini)
                SavedItemType.CODE -> CodePeekSurface(isMini = isMini)
                SavedItemType.AUDIO -> AudioPeekSurface(accentColor, isMini = isMini)
                SavedItemType.VIDEO, SavedItemType.MEDIA -> MediaFallbackPeekSurface(accentColor, isMini = isMini)
                SavedItemType.IMAGE -> ImageFallbackPeekSurface(accentColor, isMini = isMini)
            }
        }
    }
}

@Composable
private fun LinkPeekSurface(accentColor: Color, isMini: Boolean = false) {
    val topBarBg = remember(accentColor) { lerp(Color(0xFFD9E9FF), accentColor, 0.25f) }
    val bodyTopBg = remember(accentColor) { lerp(Color(0xFFF3F8FF), accentColor, 0.12f) }
    val bodyBottomBg = remember(accentColor) { lerp(Color(0xFFCDE1FA), accentColor, 0.34f) }
    val badgeTint = remember(accentColor) { lerp(Color(0xFF1D4ED8), accentColor, 0.4f) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(bodyTopBg, bodyBottomBg)))
    ) {
        // Miniature browser header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(topBarBg)
                .padding(horizontal = if (isMini) 3.dp else 5.dp, vertical = if (isMini) 2.dp else 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (isMini) 1.5.dp else 2.dp)
        ) {
            repeat(3) {
                Box(
                    modifier = Modifier
                        .size(if (isMini) 1.8.dp else 2.4.dp)
                        .clip(CircleShape)
                        .background(badgeTint.copy(alpha = 0.5f))
                )
            }
            Spacer(modifier = Modifier.width(1.dp))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(if (isMini) 2.2.dp else 3.2.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.85f))
            )
        }
        // Visible link emblem + domain/title lines in upper peeking zone
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (isMini) 3.dp else 5.dp, vertical = if (isMini) 3.dp else 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (isMini) 2.5.dp else 4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(if (isMini) 10.dp else 15.dp)
                    .clip(CircleShape)
                    .background(badgeTint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_custom_globe),
                    contentDescription = null,
                    tint = badgeTint,
                    modifier = Modifier.size(if (isMini) 7.dp else 10.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(if (isMini) 1.5.dp else 2.5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.9f)
                        .height(if (isMini) 2.dp else 2.8.dp)
                        .clip(CircleShape)
                        .background(badgeTint.copy(alpha = 0.65f))
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.65f)
                        .height(if (isMini) 1.6.dp else 2.2.dp)
                        .clip(CircleShape)
                        .background(badgeTint.copy(alpha = 0.30f))
                )
            }
        }
    }
}

@Composable
private fun TextPeekSurface(accentColor: Color, isMini: Boolean = false) {
    val ribbonColor = remember(accentColor) { lerp(accentColor, Color(0xFFD97706), 0.35f) }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFFFAF6EE), Color(0xFFE7DFD0))
                )
            )
    ) {
        // Subtle bookmark ribbon at top-right of the note sheet
        Canvas(modifier = Modifier.fillMaxSize()) {
            val rW = if (isMini) 4.dp.toPx() else 6.dp.toPx()
            val rH = if (isMini) 6.dp.toPx() else 9.dp.toPx()
            val rLeft = size.width - rW - (if (isMini) 3.dp.toPx() else 5.dp.toPx())
            val ribbon = Path().apply {
                moveTo(rLeft, 0f)
                lineTo(rLeft + rW, 0f)
                lineTo(rLeft + rW, rH)
                lineTo(rLeft + rW * 0.5f, rH - 2.dp.toPx())
                lineTo(rLeft, rH)
                close()
            }
            drawPath(ribbon, color = ribbonColor.copy(alpha = 0.85f))
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = if (isMini) 3.5.dp else 6.dp,
                    end = if (isMini) 8.dp else 13.dp,
                    top = if (isMini) 4.dp else 6.dp
                ),
            verticalArrangement = Arrangement.spacedBy(if (isMini) 2.dp else 3.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.75f)
                    .height(if (isMini) 2.4.dp else 3.5.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF2E2A25).copy(alpha = 0.78f))
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isMini) 1.6.dp else 2.3.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF5A554E).copy(alpha = 0.38f))
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.82f)
                    .height(if (isMini) 1.6.dp else 2.3.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF5A554E).copy(alpha = 0.28f))
            )
        }
    }
}

@Composable
private fun CodePeekSurface(isMini: Boolean = false) {
    val lineH = if (isMini) 1.8.dp else 2.5.dp
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF19222D), Color(0xFF0E131A))
                )
            )
            .padding(horizontal = if (isMini) 3.dp else 5.dp, vertical = if (isMini) 3.dp else 5.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(if (isMini) 2.dp else 2.8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (isMini) 1.4.dp else 2.2.dp)
            ) {
                val dotSize = if (isMini) 1.8.dp else 2.4.dp
                Box(Modifier.size(dotSize).clip(CircleShape).background(Color(0xFFFF5F56)))
                Box(Modifier.size(dotSize).clip(CircleShape).background(Color(0xFFFFBD2E)))
                Box(Modifier.size(dotSize).clip(CircleShape).background(Color(0xFF27C93F)))
                Spacer(Modifier.weight(1f))
                Box(
                    Modifier
                        .width(if (isMini) 7.dp else 12.dp)
                        .height(if (isMini) 1.6.dp else 2.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF58A6FF).copy(alpha = 0.45f))
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Box(Modifier.width(if (isMini) 6.dp else 11.dp).height(lineH).clip(CircleShape).background(Color(0xFFD2A8FF)))
                Box(Modifier.width(if (isMini) 11.dp else 18.dp).height(lineH).clip(CircleShape).background(Color(0xFF79C0FF)))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Spacer(Modifier.width(if (isMini) 2.5.dp else 5.dp))
                Box(Modifier.width(if (isMini) 9.dp else 15.dp).height(lineH).clip(CircleShape).background(Color(0xFF7EE787)))
                Box(Modifier.width(if (isMini) 7.dp else 12.dp).height(lineH).clip(CircleShape).background(Color(0xFFFFA657)))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Spacer(Modifier.width(if (isMini) 2.5.dp else 5.dp))
                Box(Modifier.width(if (isMini) 12.dp else 20.dp).height(lineH).clip(CircleShape).background(Color(0xFFE2E8F0).copy(alpha = 0.55f)))
            }
        }
    }
}

@Composable
private fun AudioPeekSurface(accentColor: Color, isMini: Boolean = false) {
    val startBg = remember(accentColor) { lerp(Color(0xFF0284C7), accentColor, 0.35f) }
    val endBg = remember(accentColor) { lerp(Color(0xFF4338CA), accentColor, 0.25f) }
    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.linearGradient(listOf(startBg, endBg)))
    ) {
        val barHeights = if (isMini) {
            floatArrayOf(0.30f, 0.68f, 0.96f, 0.52f, 0.88f, 0.42f, 0.64f)
        } else {
            floatArrayOf(0.24f, 0.52f, 0.88f, 0.46f, 0.96f, 0.66f, 0.38f, 0.82f, 0.48f, 0.72f, 0.32f)
        }
        val count = barHeights.size
        val hPad = if (isMini) 3.dp.toPx() else 5.dp.toPx()
        val step = (size.width - hPad * 2f) / (count - 1).coerceAtLeast(1)
        val centerY = size.height * 0.26f
        val maxAmp = size.height * 0.19f
        val glowW = (if (isMini) 2.6.dp else 3.6.dp).toPx()
        val strokeW = (if (isMini) 1.3.dp else 1.8.dp).toPx()
        barHeights.forEachIndexed { idx, frac ->
            val x = hPad + idx * step
            val half = maxAmp * frac
            drawLine(
                color = Color(0xFF67E8F9).copy(alpha = 0.38f),
                start = Offset(x, centerY - half),
                end = Offset(x, centerY + half),
                strokeWidth = glowW,
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color.White.copy(alpha = 0.95f),
                start = Offset(x, centerY - half),
                end = Offset(x, centerY + half),
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
private fun MediaFallbackPeekSurface(accentColor: Color, isMini: Boolean = false) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        lerp(Color(0xFF1C2029), accentColor, 0.35f),
                        lerp(Color(0xFF0E1117), accentColor, 0.20f)
                    )
                )
            )
            .padding(top = if (isMini) 3.dp else 7.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Box(
            modifier = Modifier
                .size(if (isMini) 12.dp else 18.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_custom_play),
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.9f),
                modifier = Modifier.size(if (isMini) 6.dp else 9.dp)
            )
        }
    }
}

@Composable
private fun ImageFallbackPeekSurface(accentColor: Color, isMini: Boolean = false) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        lerp(Color(0xFF282036), accentColor, 0.45f),
                        lerp(Color(0xFF14111B), accentColor, 0.22f)
                    )
                )
            )
            .padding(top = if (isMini) 4.dp else 8.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Icon(
            painter = painterResource(id = R.drawable.ic_custom_image),
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.8f),
            modifier = Modifier.size(if (isMini) 10.dp else 15.dp)
        )
    }
}

/**
 * Compact 3D archive storage box badge for the Archive row card in FoldersScreen.
 */
@Composable
internal fun ArchiveBoxBadge(
    recentItems: List<SavedItem>,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val colors = MaterialTheme.colorScheme
    val visibleItems = remember(recentItems) { recentItems.take(2).reversed() }
    val accentColor = rememberArchiveBoxAccent()
    val boxBodyTop = remember(colors, accentColor, isDark) {
        lerp(colors.surfaceContainerHighest, accentColor, if (isDark) 0.34f else 0.38f)
    }
    val boxBodyBottom = remember(colors, accentColor, isDark) {
        lerp(colors.surfaceContainerLow, accentColor, if (isDark) 0.24f else 0.28f)
    }
    val boxLipTop = remember(colors, accentColor, isDark) {
        lerp(colors.surfaceContainerHighest, accentColor, if (isDark) 0.46f else 0.50f)
    }
    val boxLipBottom = remember(colors, accentColor, isDark) {
        lerp(colors.surfaceContainerHigh, accentColor, if (isDark) 0.36f else 0.40f)
    }
    val strokeColor = accentColor.copy(alpha = if (isDark) 0.65f else 0.72f)
    val handleFill = lerp(colors.surfaceContainerLowest, accentColor, 0.18f)
    val handleStroke = if (isDark) lerp(accentColor, Color.White, 0.45f).copy(alpha = 0.85f) else colors.onPrimary.copy(alpha = 0.9f)

    Box(
        modifier = modifier
            .size(width = 58.dp, height = 50.dp)
    ) {
        // Peeking items / empty ghost cards tucked behind the box rim
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 1.dp, start = 4.dp, end = 4.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            if (visibleItems.isEmpty()) {
                val ghostSlots = listOf(
                    PeekSlot(offsetX = (-5).dp, offsetY = 3.dp, rotation = -7f, scale = 0.93f),
                    PeekSlot(offsetX = 5.dp, offsetY = 1.5.dp, rotation = 6f, scale = 1.0f)
                )
                ghostSlots.forEachIndexed { idx, slot ->
                    EmptyFolderGhostCard(
                        accentColor = accentColor,
                        isDark = isDark,
                        alphaFactor = if (idx == 0) 0.65f else 1f,
                        cornerRadius = 5.dp,
                        modifier = Modifier
                            .offset(x = slot.offsetX, y = slot.offsetY)
                            .size(width = 27.dp, height = 26.dp)
                            .graphicsLayer {
                                rotationZ = slot.rotation
                                scaleX = slot.scale
                                scaleY = slot.scale
                            }
                    )
                }
            } else {
                val slots = if (visibleItems.size == 1) {
                    listOf(PeekSlot(offsetX = 2.dp, offsetY = 1.dp, rotation = 5f, scale = 1.0f))
                } else {
                    listOf(
                        PeekSlot(offsetX = (-5).dp, offsetY = 2.5.dp, rotation = -8f, scale = 0.94f),
                        PeekSlot(offsetX = 5.dp, offsetY = 1.dp, rotation = 6f, scale = 1.0f)
                    )
                }
                if (visibleItems.size == 1) {
                    // Subtle slate backing sheet like the Archive card mockup
                    Box(
                        modifier = Modifier
                            .offset(x = (-7).dp, y = 3.dp)
                            .size(width = 24.dp, height = 24.dp)
                            .graphicsLayer { rotationZ = -9f }
                            .clip(RoundedCornerShape(4.dp))
                            .background(lerp(colors.surfaceContainerHigh, accentColor, 0.48f))
                    )
                }
                visibleItems.forEachIndexed { index, item ->
                    val slot = slots[index]
                    FolderPeekItemCard(
                        item = item,
                        accentColor = accentColor,
                        isDark = isDark,
                        cornerRadius = 5.dp,
                        isMini = true,
                        modifier = Modifier
                            .offset(x = slot.offsetX, y = slot.offsetY)
                            .size(width = 27.dp, height = 26.dp)
                            .graphicsLayer {
                                rotationZ = slot.rotation
                                scaleX = slot.scale
                                scaleY = slot.scale
                            }
                    )
                }
            }
        }

        // Front box body + protruding top lip + centered handle cutout
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val bodyInset = 3.dp.toPx()
            val lipTop = h * 0.28f
            val lipHeight = h * 0.19f
            val lipBottom = lipTop + lipHeight
            val bodyRadius = 8.dp.toPx()
            val lipRadius = 4.dp.toPx()
            val strokeW = 1.1.dp.toPx()

            // Box body with rounded bottom corners
            val bodyPath = Path().apply {
                moveTo(bodyInset, lipBottom - 2.dp.toPx())
                lineTo(w - bodyInset, lipBottom - 2.dp.toPx())
                lineTo(w - bodyInset, h - bodyRadius)
                quadraticTo(w - bodyInset, h, w - bodyInset - bodyRadius, h)
                lineTo(bodyInset + bodyRadius, h)
                quadraticTo(bodyInset, h, bodyInset, h - bodyRadius)
                close()
            }
            drawPath(
                path = bodyPath,
                brush = Brush.verticalGradient(listOf(boxBodyTop, boxBodyBottom), startY = lipBottom, endY = h)
            )
            drawPath(
                path = bodyPath,
                color = strokeColor,
                style = Stroke(width = strokeW)
            )

            // Shadow directly beneath the protruding lip
            drawRect(
                color = Color.Black.copy(alpha = if (isDark) 0.30f else 0.14f),
                topLeft = Offset(bodyInset + strokeW * 0.5f, lipBottom),
                size = Size(w - bodyInset * 2f - strokeW, 3.dp.toPx())
            )

            // Protruding top lip
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(boxLipTop, boxLipBottom), startY = lipTop, endY = lipBottom),
                topLeft = Offset(0f, lipTop),
                size = Size(w, lipHeight),
                cornerRadius = CornerRadius(lipRadius, lipRadius)
            )
            drawRoundRect(
                color = strokeColor,
                topLeft = Offset(0f, lipTop),
                size = Size(w, lipHeight),
                cornerRadius = CornerRadius(lipRadius, lipRadius),
                style = Stroke(width = strokeW)
            )

            // Centered handle pill cutout
            val handleW = w * 0.34f
            val handleH = h * 0.17f
            val handleLeft = (w - handleW) * 0.5f
            val handleTop = lipBottom + (h - lipBottom - handleH) * 0.46f
            val handleR = 2.5.dp.toPx()
            drawRoundRect(
                color = handleFill,
                topLeft = Offset(handleLeft, handleTop),
                size = Size(handleW, handleH),
                cornerRadius = CornerRadius(handleR, handleR)
            )
            drawRoundRect(
                color = handleStroke,
                topLeft = Offset(handleLeft, handleTop),
                size = Size(handleW, handleH),
                cornerRadius = CornerRadius(handleR, handleR),
                style = Stroke(width = 1.dp.toPx())
            )
            drawLine(
                color = handleStroke,
                start = Offset(handleLeft + handleW * 0.25f, handleTop + handleH * 0.5f),
                end = Offset(handleLeft + handleW * 0.75f, handleTop + handleH * 0.5f),
                strokeWidth = 1.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}

/**
 * Large 3D open-top archive box illustration for the Archive inner screen hero and empty state.
 */
@Composable
internal fun ArchiveBoxIllustration(
    isEmpty: Boolean,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val colors = MaterialTheme.colorScheme
    val accentBlue = rememberArchiveBoxAccent()
    val rimInnerDark = remember(colors, accentBlue, isDark) {
        lerp(colors.surfaceContainerLowest, accentBlue, if (isDark) 0.14f else 0.24f)
    }
    val rimTopColor = remember(colors, accentBlue, isDark) {
        lerp(colors.surfaceContainerHighest, accentBlue, if (isDark) 0.48f else 0.56f)
    }
    val collarTop = remember(colors, accentBlue, isDark) {
        lerp(colors.surfaceContainerHighest, accentBlue, if (isDark) 0.44f else 0.52f)
    }
    val collarBottom = remember(colors, accentBlue, isDark) {
        lerp(colors.surfaceContainerHigh, accentBlue, if (isDark) 0.34f else 0.42f)
    }
    val bodyTop = remember(colors, accentBlue, isDark) {
        lerp(colors.surfaceContainerHigh, accentBlue, if (isDark) 0.32f else 0.40f)
    }
    val bodyBottom = remember(colors, accentBlue, isDark) {
        lerp(colors.surfaceContainerLow, accentBlue, if (isDark) 0.24f else 0.30f)
    }
    val handleColor = if (isDark) lerp(accentBlue, Color.White, 0.58f) else colors.onPrimary.copy(alpha = 0.92f)

    Box(
        modifier = modifier.size(width = 122.dp, height = 98.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        // Back inner cavity & angled top rim opening
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val rimY = h * 0.36f
            val topOpenY = h * 0.23f
            val insetTop = w * 0.08f
            val collarSide = 2.dp.toPx()

            val cavityPath = Path().apply {
                moveTo(insetTop, topOpenY)
                lineTo(w - insetTop, topOpenY)
                lineTo(w - collarSide, rimY)
                lineTo(collarSide, rimY)
                close()
            }
            drawPath(path = cavityPath, color = rimInnerDark)
            drawPath(
                path = cavityPath,
                color = rimTopColor,
                style = Stroke(width = 2.2.dp.toPx())
            )
        }

        // Peeking document + secondary dark sheet inside the box opening
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 2.dp, start = 14.dp, end = 14.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            if (isEmpty) {
                EmptyFolderGhostCard(
                    accentColor = accentBlue,
                    isDark = isDark,
                    alphaFactor = 0.65f,
                    cornerRadius = 8.dp,
                    modifier = Modifier
                        .offset(x = (-12).dp, y = 11.dp)
                        .size(width = 50.dp, height = 46.dp)
                        .graphicsLayer { rotationZ = -9f }
                )
                EmptyFolderGhostCard(
                    accentColor = accentBlue,
                    isDark = isDark,
                    alphaFactor = 1f,
                    cornerRadius = 8.dp,
                    modifier = Modifier
                        .offset(x = 12.dp, y = 5.dp)
                        .size(width = 56.dp, height = 50.dp)
                        .graphicsLayer { rotationZ = 8f }
                )
            } else {
                Box(
                    modifier = Modifier
                        .offset(x = (-14).dp, y = 12.dp)
                        .size(width = 52.dp, height = 48.dp)
                        .graphicsLayer { rotationZ = -10f }
                        .clip(RoundedCornerShape(8.dp))
                        .background(lerp(colors.surfaceContainerHighest, accentBlue, 0.42f))
                )
                Canvas(
                    modifier = Modifier
                        .offset(x = 11.dp, y = 4.dp)
                        .size(width = 62.dp, height = 54.dp)
                        .graphicsLayer { rotationZ = 9f }
                ) {
                    val r = 9.dp.toPx()
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            listOf(Color(0xFFE3E8F2), Color(0xFFC8D1E2))
                        ),
                        cornerRadius = CornerRadius(r, r)
                    )
                    val lineColor = Color(0xFF7986A3).copy(alpha = 0.55f)
                    val lineH = 3.dp.toPx()
                    drawRoundRect(
                        color = lineColor,
                        topLeft = Offset(9.dp.toPx(), 10.dp.toPx()),
                        size = Size(size.width * 0.42f, lineH),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                    )
                    drawRoundRect(
                        color = lineColor,
                        topLeft = Offset(9.dp.toPx(), 17.dp.toPx()),
                        size = Size(size.width * 0.58f, lineH),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                    )
                    drawRoundRect(
                        color = lineColor,
                        topLeft = Offset(9.dp.toPx(), 24.dp.toPx()),
                        size = Size(size.width * 0.46f, lineH),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                    )
                    val ribbonLeft = size.width * 0.68f
                    val ribbonW = 10.dp.toPx()
                    val ribbonH = 16.dp.toPx()
                    val ribbonPath = Path().apply {
                        moveTo(ribbonLeft, 0f)
                        lineTo(ribbonLeft + ribbonW, 0f)
                        lineTo(ribbonLeft + ribbonW, ribbonH)
                        lineTo(ribbonLeft + ribbonW * 0.5f, ribbonH - 4.dp.toPx())
                        lineTo(ribbonLeft, ribbonH)
                        close()
                    }
                    drawPath(ribbonPath, color = accentBlue)
                }
            }
        }

        // Front box body + protruding collar + handle cutout
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val bodyInset = 5.dp.toPx()
            val collarTopY = h * 0.35f
            val collarH = h * 0.18f
            val collarBottomY = collarTopY + collarH
            val bodyR = 13.dp.toPx()
            val collarR = 4.dp.toPx()

            val bodyPath = Path().apply {
                moveTo(bodyInset, collarBottomY - 2.dp.toPx())
                lineTo(w - bodyInset, collarBottomY - 2.dp.toPx())
                lineTo(w - bodyInset, h - bodyR)
                quadraticTo(w - bodyInset, h, w - bodyInset - bodyR, h)
                lineTo(bodyInset + bodyR, h)
                quadraticTo(bodyInset, h, bodyInset, h - bodyR)
                close()
            }
            drawPath(
                path = bodyPath,
                brush = Brush.verticalGradient(listOf(bodyTop, bodyBottom), startY = collarBottomY, endY = h)
            )

            // Shadow under collar
            drawRect(
                color = Color.Black.copy(alpha = if (isDark) 0.28f else 0.14f),
                topLeft = Offset(bodyInset, collarBottomY),
                size = Size(w - bodyInset * 2f, 4.dp.toPx())
            )

            // Protruding front collar
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(collarTop, collarBottom), startY = collarTopY, endY = collarBottomY),
                topLeft = Offset(0f, collarTopY),
                size = Size(w, collarH),
                cornerRadius = CornerRadius(collarR, collarR)
            )

            // Centered pill-rectangle handle cutout
            val handleW = w * 0.26f
            val handleH = h * 0.13f
            val handleLeft = (w - handleW) * 0.5f
            val handleTop = collarBottomY + (h - collarBottomY - handleH) * 0.44f
            val handleR = 4.dp.toPx()
            drawRoundRect(
                color = handleColor,
                topLeft = Offset(handleLeft, handleTop),
                size = Size(handleW, handleH),
                cornerRadius = CornerRadius(handleR, handleR),
                style = Stroke(width = 2.4.dp.toPx())
            )
        }
    }
}
