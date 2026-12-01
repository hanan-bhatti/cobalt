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

package com.example.ui.screens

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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.example.R
import com.example.data.model.SavedItem
import com.example.data.model.SavedItemType
import com.example.data.model.getBestImagePath
import com.example.ui.components.bounceClick
import com.example.ui.theme.LocalIsDarkTheme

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
internal fun rememberFolderLayerPalette(accentColor: Color, isDark: Boolean): FolderLayerPalette {
    return remember(accentColor, isDark) {
        val safeAccent = if (!isDark && accentColor.luminance() > 0.62f) {
            lerp(accentColor, Color(0xFF1F242D), 0.25f)
        } else {
            accentColor
        }
        FolderLayerPalette(
            safeAccent = safeAccent,
            backFillTop = if (isDark) lerp(Color(0xFF151922), safeAccent, 0.24f) else lerp(Color(0xFFECEFF4), safeAccent, 0.20f),
            backFillBottom = if (isDark) lerp(Color(0xFF0C0F14), safeAccent, 0.14f) else lerp(Color(0xFFE1E5ED), safeAccent, 0.14f),
            backBorderTop = safeAccent.copy(alpha = if (isDark) 0.34f else 0.30f),
            backBorderBottom = if (isDark) Color.White.copy(alpha = 0.05f) else safeAccent.copy(alpha = 0.12f),
            frontTopLeft = if (isDark) lerp(safeAccent, Color.White, 0.16f).copy(alpha = 0.92f) else lerp(safeAccent, Color.White, 0.14f).copy(alpha = 0.94f),
            frontMid = if (isDark) lerp(safeAccent, Color(0xFF12161E), 0.34f).copy(alpha = 0.95f) else safeAccent.copy(alpha = 0.94f),
            frontBottomRight = if (isDark) lerp(safeAccent, Color(0xFF0B0E14), 0.66f).copy(alpha = 0.98f) else lerp(safeAccent, Color(0xFF12161E), 0.34f).copy(alpha = 0.97f),
            frontRimStart = lerp(safeAccent, Color.White, 0.45f).copy(alpha = 0.68f),
            frontRimEnd = safeAccent.copy(alpha = if (isDark) 0.20f else 0.26f),
            iconTint = lerp(safeAccent, Color.White, 0.72f)
        )
    }
}

/**
 * 3-layer tactile folder card with recessed back shell, 3-4 fanned recent items
 * (or faint dashed ghost placeholders when empty), and a frosted gradient front pocket.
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
    val interactionSource = remember { MutableInteractionSource() }
    val cardHeight = if (isCompact) 118.dp else 126.dp

    val visibleItems = remember(recentItems) {
        recentItems.take(4).reversed()
    }
    val palette = rememberFolderLayerPalette(accentColor, isDark)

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
                .padding(top = 2.dp, start = if (isCompact) 22.dp else 36.dp, end = 8.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            val peekWidth = if (isCompact) 48.dp else 68.dp
            val peekHeight = if (isCompact) 54.dp else 60.dp

            if (visibleItems.isEmpty()) {
                val ghostSlots = if (isCompact) {
                    listOf(
                        PeekSlot(offsetX = (-7).dp, offsetY = 6.dp, rotation = -6f, scale = 0.94f),
                        PeekSlot(offsetX = 8.dp, offsetY = 4.dp, rotation = 5f, scale = 1.0f)
                    )
                } else {
                    listOf(
                        PeekSlot(offsetX = (-14).dp, offsetY = 6.dp, rotation = -6f, scale = 0.94f),
                        PeekSlot(offsetX = 14.dp, offsetY = 4.dp, rotation = 5f, scale = 1.0f)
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

        // Layer 3: Frosted gradient front pocket flap + rim + metadata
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
            // Soft depth shadow behind the front flap lip onto the peeking cards
            drawPath(
                path = frontPath,
                color = Color.Black.copy(alpha = if (isDark) 0.36f else 0.14f),
                style = Stroke(width = 4.dp.toPx())
            )
            drawPath(
                path = frontPath,
                brush = Brush.linearGradient(
                    colorStops = arrayOf(
                        0.0f to palette.frontTopLeft,
                        0.45f to palette.frontMid,
                        1.0f to palette.frontBottomRight
                    ),
                    start = Offset(0f, size.height * 0.24f),
                    end = Offset(size.width * 0.95f, size.height)
                )
            )
            drawPath(
                path = frontPath,
                brush = Brush.linearGradient(
                    colors = listOf(palette.frontRimStart, palette.frontRimEnd),
                    start = Offset(0f, size.height * 0.24f),
                    end = Offset(size.width, size.height)
                ),
                style = Stroke(width = 1.1.dp.toPx())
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
                    MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp)
                } else {
                    MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp)
                },
                fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.96f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = pluralStringResource(R.plurals.folders_item_count, count, count),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = Color.White.copy(alpha = 0.66f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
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
    val palette = rememberFolderLayerPalette(accentColor, isDark)
    val visibleItems = remember(recentItems) {
        recentItems.take(2).reversed()
    }
    val w = 58.dp * scaleFactor
    val h = 50.dp * scaleFactor
    val corner = 10.dp * scaleFactor
    val peekW = 27.dp * scaleFactor
    val peekH = 28.dp * scaleFactor
    val peekCorner = 5.dp * scaleFactor

    Box(
        modifier = modifier
            .size(width = w, height = h)
            .clip(RoundedCornerShape(corner))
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
                    PeekSlot(offsetX = (-3).dp * scaleFactor, offsetY = 3.dp * scaleFactor, rotation = -6f, scale = 0.93f),
                    PeekSlot(offsetX = 4.dp * scaleFactor, offsetY = 2.dp * scaleFactor, rotation = 5f, scale = 1.0f)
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
                    listOf(PeekSlot(offsetX = 1.dp * scaleFactor, offsetY = 2.dp * scaleFactor, rotation = 3f, scale = 1.0f))
                } else {
                    listOf(
                        PeekSlot(offsetX = (-5).dp * scaleFactor, offsetY = 3.dp * scaleFactor, rotation = -7f, scale = 0.94f),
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

        // Layer 3: Front pocket flap + centered folder icon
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
                color = Color.Black.copy(alpha = if (isDark) 0.34f else 0.14f),
                style = Stroke(width = (2.2.dp * scaleFactor).toPx())
            )
            drawPath(
                path = frontPath,
                brush = Brush.linearGradient(
                    colorStops = arrayOf(
                        0.0f to palette.frontTopLeft,
                        0.45f to palette.frontMid,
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
                style = Stroke(width = (0.9.dp * scaleFactor).toPx())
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

private fun peekSlotsFor(count: Int, isCompact: Boolean): List<PeekSlot> {
    return if (isCompact) {
        when (count) {
            1 -> listOf(PeekSlot(2.dp, 4.dp, 3f, 1.0f))
            2 -> listOf(
                PeekSlot((-9).dp, 6.dp, -6f, 0.95f),
                PeekSlot(10.dp, 4.dp, 6f, 1.0f)
            )
            3 -> listOf(
                PeekSlot((-16).dp, 7.dp, -8f, 0.92f),
                PeekSlot(0.dp, 3.dp, 1f, 0.97f),
                PeekSlot(15.dp, 6.dp, 8f, 1.0f)
            )
            else -> listOf(
                PeekSlot((-20).dp, 8.dp, -10f, 0.90f),
                PeekSlot((-8).dp, 4.dp, -4f, 0.94f),
                PeekSlot(5.dp, 3.dp, 3f, 0.97f),
                PeekSlot(17.dp, 6.dp, 9f, 1.0f)
            )
        }
    } else {
        when (count) {
            1 -> listOf(PeekSlot(4.dp, 4.dp, 3f, 1.0f))
            2 -> listOf(
                PeekSlot((-15).dp, 6.dp, -6f, 0.95f),
                PeekSlot(16.dp, 4.dp, 6f, 1.0f)
            )
            3 -> listOf(
                PeekSlot((-28).dp, 7.dp, -8f, 0.93f),
                PeekSlot(0.dp, 3.dp, 1f, 0.97f),
                PeekSlot(27.dp, 6.dp, 8f, 1.0f)
            )
            else -> listOf(
                PeekSlot((-36).dp, 8.dp, -10f, 0.91f),
                PeekSlot((-13).dp, 4.dp, -4f, 0.95f),
                PeekSlot(11.dp, 3.dp, 4f, 0.98f),
                PeekSlot(33.dp, 7.dp, 10f, 1.0f)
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
    val fill = accentColor.copy(alpha = (if (isDark) 0.08f else 0.11f) * alphaFactor)
    val stroke = (if (isDark) Color.White else accentColor).copy(
        alpha = (if (isDark) 0.24f else 0.36f) * alphaFactor
    )
    Canvas(modifier = modifier) {
        val radius = cornerRadius.toPx()
        val dash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()), 0f)
        drawRoundRect(
            color = fill,
            cornerRadius = CornerRadius(radius, radius)
        )
        drawRoundRect(
            color = stroke,
            cornerRadius = CornerRadius(radius, radius),
            style = Stroke(width = 0.9.dp.toPx(), pathEffect = dash)
        )
        // Subtle ghost placeholder line near the visible top edge
        val barWidth = size.width * 0.48f
        val barTop = (size.height * 0.16f).coerceIn(4.dp.toPx(), 9.dp.toPx())
        drawRoundRect(
            color = stroke.copy(alpha = stroke.alpha * 0.65f),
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
    val borderColor = if (isDark) Color.White.copy(alpha = 0.20f) else Color.Black.copy(alpha = 0.12f)
    val imagePath = remember(item.id, item.thumbnailPath, item.content, item.linkImage, item.backdropUrl) {
        item.getBestImagePath()
    }

    Box(
        modifier = modifier
            .shadow(elevation = if (isMini) 2.dp else 4.dp, shape = shape, clip = false)
            .clip(shape)
            .border(0.75.dp, borderColor, shape)
    ) {
        if (!imagePath.isNullOrBlank()) {
            AsyncImage(
                model = imagePath,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (item.type == SavedItemType.VIDEO) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = if (isMini) 3.dp else 7.dp)
                        .size(if (isMini) 12.dp else 18.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                        .border(0.8.dp, Color.White.copy(alpha = 0.85f), CircleShape),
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
                SavedItemType.TEXT -> TextPeekSurface(isMini = isMini)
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
    val topBg = remember(accentColor) { lerp(Color(0xFFE7F0FA), accentColor, 0.22f) }
    val bottomBg = remember(accentColor) { lerp(Color(0xFFCFE2F6), accentColor, 0.30f) }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(topBg, bottomBg)))
            .padding(horizontal = if (isMini) 3.dp else 5.dp, vertical = if (isMini) 3.dp else 5.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(if (isMini) 2.dp else 4.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (isMini) 1.5.dp else 2.dp)
            ) {
                repeat(3) {
                    Box(
                        modifier = Modifier
                            .size(if (isMini) 1.8.dp else 2.5.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF3E6896).copy(alpha = 0.45f))
                    )
                }
                Spacer(modifier = Modifier.width(1.dp))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(if (isMini) 2.dp else 3.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.7f))
                )
            }
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.TopCenter
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_custom_globe),
                    contentDescription = null,
                    tint = Color(0xFF2B6CB0).copy(alpha = 0.85f),
                    modifier = Modifier.size(if (isMini) 10.dp else 16.dp)
                )
            }
        }
    }
}

@Composable
private fun TextPeekSurface(isMini: Boolean = false) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFFF6F2EB), Color(0xFFE5DFD4))
                )
            )
            .padding(horizontal = if (isMini) 3.5.dp else 6.dp, vertical = if (isMini) 4.dp else 6.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(if (isMini) 2.dp else 3.5.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.55f)
                    .height(if (isMini) 2.2.dp else 3.5.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF3B3732).copy(alpha = 0.65f))
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.88f)
                    .height(if (isMini) 1.8.dp else 2.5.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF5A554E).copy(alpha = 0.36f))
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.72f)
                    .height(if (isMini) 1.8.dp else 2.5.dp)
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
                    listOf(Color(0xFF1A222C), Color(0xFF10151C))
                )
            )
            .padding(horizontal = if (isMini) 3.dp else 5.dp, vertical = if (isMini) 3.dp else 5.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(if (isMini) 2.dp else 3.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(if (isMini) 1.5.dp else 2.5.dp)) {
                val dotSize = if (isMini) 1.8.dp else 2.5.dp
                Box(Modifier.size(dotSize).clip(CircleShape).background(Color(0xFFFF5F56)))
                Box(Modifier.size(dotSize).clip(CircleShape).background(Color(0xFFFFBD2E)))
                Box(Modifier.size(dotSize).clip(CircleShape).background(Color(0xFF27C93F)))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Box(Modifier.width(if (isMini) 7.dp else 12.dp).height(lineH).clip(CircleShape).background(Color(0xFF66BB6A)))
                Box(Modifier.width(if (isMini) 10.dp else 16.dp).height(lineH).clip(CircleShape).background(Color(0xFF42A5F5)))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Spacer(Modifier.width(if (isMini) 2.dp else 4.dp))
                Box(Modifier.width(if (isMini) 11.dp else 18.dp).height(lineH).clip(CircleShape).background(Color(0xFFFFA726)))
                Box(Modifier.width(if (isMini) 5.dp else 9.dp).height(lineH).clip(CircleShape).background(Color(0xFFCFD8DC).copy(alpha = 0.6f)))
            }
        }
    }
}

@Composable
private fun AudioPeekSurface(accentColor: Color, isMini: Boolean = false) {
    val startBg = remember(accentColor) { lerp(Color(0xFF155E75), accentColor, 0.45f) }
    val endBg = remember(accentColor) { lerp(Color(0xFF312E81), accentColor, 0.30f) }
    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.linearGradient(listOf(startBg, endBg)))
    ) {
        val barHeights = if (isMini) {
            floatArrayOf(0.32f, 0.72f, 0.92f, 0.48f, 0.80f, 0.36f, 0.58f)
        } else {
            floatArrayOf(0.28f, 0.55f, 0.85f, 0.45f, 0.92f, 0.60f, 0.36f, 0.78f, 0.42f, 0.65f, 0.30f)
        }
        val count = barHeights.size
        val hPad = if (isMini) 3.dp.toPx() else 5.dp.toPx()
        val step = (size.width - hPad * 2f) / (count - 1).coerceAtLeast(1)
        val centerY = size.height * 0.28f
        val maxAmp = size.height * 0.20f
        val strokeW = (if (isMini) 1.3.dp else 1.8.dp).toPx()
        barHeights.forEachIndexed { idx, frac ->
            val x = hPad + idx * step
            val half = maxAmp * frac
            drawLine(
                color = Color.White.copy(alpha = 0.88f),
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
    val visibleItems = remember(recentItems) { recentItems.take(2).reversed() }
    val accentColor = if (isDark) Color(0xFF6B7EB8) else Color(0xFF4F6299)
    val boxBodyTop = if (isDark) Color(0xFF404B66) else Color(0xFF697BA3)
    val boxBodyBottom = if (isDark) Color(0xFF2D364C) else Color(0xFF4F5F86)
    val boxLipTop = if (isDark) Color(0xFF536182) else Color(0xFF7B8DB6)
    val boxLipBottom = if (isDark) Color(0xFF414D6A) else Color(0xFF63749B)
    val strokeColor = if (isDark) Color(0xFF7B8EB8).copy(alpha = 0.72f) else Color(0xFF415075).copy(alpha = 0.75f)
    val handleStroke = if (isDark) Color(0xFF93A6D1).copy(alpha = 0.88f) else Color.White.copy(alpha = 0.9f)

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
                            .background(if (isDark) Color(0xFF6E80AA).copy(alpha = 0.72f) else Color(0xFF9FB0D6))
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
                color = if (isDark) Color(0xFF283044) else Color(0xFF465578),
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
    val accentBlue = if (isDark) Color(0xFF6B7EB8) else Color(0xFF4F6299)
    val rimInnerDark = if (isDark) Color(0xFF1F2636) else Color(0xFF394563)
    val rimTopColor = if (isDark) Color(0xFF667391) else Color(0xFF8393B8)
    val collarTop = if (isDark) Color(0xFF5A6785) else Color(0xFF7283A8)
    val collarBottom = if (isDark) Color(0xFF495571) else Color(0xFF5C6D93)
    val bodyTop = if (isDark) Color(0xFF49546E) else Color(0xFF607096)
    val bodyBottom = if (isDark) Color(0xFF3A4359) else Color(0xFF4A597D)
    val handleColor = if (isDark) Color(0xFFB7C3DF) else Color(0xFFE7ECF8)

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
                        .background(if (isDark) Color(0xFF4F5C79) else Color(0xFF7B8BB0))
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
