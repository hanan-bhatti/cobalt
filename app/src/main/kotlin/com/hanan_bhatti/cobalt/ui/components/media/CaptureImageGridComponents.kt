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

package com.hanan_bhatti.cobalt.ui.components.media

import android.os.SystemClock
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.data.model.ImageAttachment
import com.hanan_bhatti.cobalt.ui.components.common.bounceClick
import com.hanan_bhatti.cobalt.ui.components.notes.ImageMarkingCanvas
import com.hanan_bhatti.cobalt.ui.theme.LocalCobaltTypography
import com.hanan_bhatti.cobalt.util.HapticManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private data class KeyedImageAttachment(
    val instanceKey: String,
    val attachment: ImageAttachment
)

private data class DropReleaseState(
    val key: String,
    val releaseTopLeft: Offset
)

private data class DropImpactWave(
    val id: Int,
    val droppedIndex: Int,
    val origin: Offset
)

/**
 * Physics-driven grid multi-image composer for CaptureScreen.
 * Long-press any photo to drag & reorder smoothly; displaced neighbors glide on elastic springs,
 * cushion subtly away from the floating tile, and react with a radial impact ripple when dropped.
 */
@Composable
fun CaptureMultiImageGridEditor(
    attachments: List<ImageAttachment>,
    accentColor: Color,
    onAddImagesClick: () -> Unit,
    onOpenImageComposer: (Int) -> Unit,
    onMoveImage: (Int, Int) -> Unit,
    onRemoveImage: (Int) -> Unit,
    onDragStateChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val hapticFeedback = LocalHapticFeedback.current

    if (attachments.isEmpty()) {
        Surface(
            onClick = onAddImagesClick,
            shape = RoundedCornerShape(20.dp),
            color = accentColor.copy(alpha = 0.08f),
            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.28f)),
            modifier = modifier
                .fillMaxWidth()
                .height(152.dp)
                .bounceClick()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_custom_image),
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.capture_no_images_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.capture_no_images_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
        return
    }

    val columns = if (attachments.size <= 3) 2 else 3
    val spacing = 8.dp
    val totalSlots = attachments.size + 1
    val rows = (totalSlots + columns - 1) / columns

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = stringResource(R.string.capture_tap_tile_hint),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val spacingPx = with(density) { spacing.toPx() }
            val maxWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
            val cellSizePx = ((maxWidthPx - spacingPx * (columns - 1)) / columns).coerceAtLeast(1f)
            val cellSizeDp = with(density) { cellSizePx.toDp() }
            val gridHeightDp = with(density) {
                (rows * cellSizePx + (rows - 1).coerceAtLeast(0) * spacingPx).toDp()
            }

            fun slotOrigin(index: Int): Offset {
                val col = index % columns
                val row = index / columns
                return Offset(
                    x = col * (cellSizePx + spacingPx),
                    y = row * (cellSizePx + spacingPx)
                )
            }

            fun slotCenter(index: Int): Offset = slotOrigin(index) + Offset(cellSizePx / 2f, cellSizePx / 2f)

            val keyedAttachments = remember(attachments) {
                val seenCounts = HashMap<String, Int>(attachments.size)
                attachments.map { att ->
                    val count = seenCounts[att.path] ?: 0
                    seenCounts[att.path] = count + 1
                    val uniqueKey = if (count == 0) att.path else "${att.path}#$count"
                    KeyedImageAttachment(instanceKey = uniqueKey, attachment = att)
                }
            }
            val gridHeightPx = with(density) { gridHeightDp.toPx() }.coerceAtLeast(1f)
            val currentKeyedAttachments by rememberUpdatedState(keyedAttachments)
            val currentOnMoveImage by rememberUpdatedState(onMoveImage)
            val currentOnDragStateChange by rememberUpdatedState(onDragStateChange)

            var draggedKey by remember { mutableStateOf<String?>(null) }
            var dragGrabOffset by remember { mutableStateOf(Offset.Zero) }
            var floatingTopLeft by remember { mutableStateOf(Offset.Zero) }
            var dragTiltTargetDeg by remember { mutableFloatStateOf(0f) }
            var pendingRelease by remember { mutableStateOf<DropReleaseState?>(null) }
            var dropCounter by remember { mutableIntStateOf(0) }
            var lastDropImpact by remember { mutableStateOf<DropImpactWave?>(null) }

            // Synchronous local order keeps pointer hit-testing & swaps exact even across
            // rapid multi-event frames before Compose recomposition updates `attachments`.
            val liveDragOrder = remember { mutableListOf<String>() }
            var lastSwapFromSlot by remember { mutableIntStateOf(-1) }
            var lastSwapElapsedMs by remember { mutableLongStateOf(0L) }

            LaunchedEffect(draggedKey, floatingTopLeft) {
                if (draggedKey != null) {
                    delay(80L)
                    dragTiltTargetDeg = 0f
                }
            }

            val draggedSlotIndex = draggedKey?.let { key ->
                keyedAttachments.indexOfFirst { it.instanceKey == key }.takeIf { it >= 0 }
            }

            fun finishDrag(triggerImpact: Boolean) {
                val activeKey = draggedKey ?: return
                val finalIdx = liveDragOrder.indexOf(activeKey)
                    .takeIf { it >= 0 }
                    ?: currentKeyedAttachments.indexOfFirst { it.instanceKey == activeKey }.coerceAtLeast(0)
                pendingRelease = DropReleaseState(
                    key = activeKey,
                    releaseTopLeft = floatingTopLeft
                )
                if (triggerImpact) {
                    dropCounter += 1
                    lastDropImpact = DropImpactWave(
                        id = dropCounter,
                        droppedIndex = finalIdx,
                        origin = slotCenter(finalIdx)
                    )
                    HapticManager.performClick(context)
                }
                liveDragOrder.clear()
                lastSwapFromSlot = -1
                lastSwapElapsedMs = 0L
                draggedKey = null
                dragTiltTargetDeg = 0f
                currentOnDragStateChange(false)
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(gridHeightDp)
                    .pointerInput(columns, cellSizePx, spacingPx) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { startOffset ->
                                val list = currentKeyedAttachments
                                val touchedIndex = list.indices.firstOrNull { idx ->
                                    val origin = slotOrigin(idx)
                                    startOffset.x in origin.x..(origin.x + cellSizePx) &&
                                        startOffset.y in origin.y..(origin.y + cellSizePx)
                                } ?: return@detectDragGesturesAfterLongPress
                                liveDragOrder.clear()
                                liveDragOrder.addAll(list.map { it.instanceKey })
                                val origin = slotOrigin(touchedIndex)
                                dragGrabOffset = startOffset - origin
                                draggedKey = list[touchedIndex].instanceKey
                                floatingTopLeft = origin
                                dragTiltTargetDeg = 0f
                                pendingRelease = null
                                lastSwapFromSlot = -1
                                lastSwapElapsedMs = 0L
                                hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                                currentOnDragStateChange(true)
                            },
                            onDrag = { change, dragAmount ->
                                val activeKey = draggedKey ?: return@detectDragGesturesAfterLongPress
                                change.consume()
                                // Lock tile position directly to pointer to prevent delta drift on fast sweeps
                                floatingTopLeft = change.position - dragGrabOffset
                                dragTiltTargetDeg = (dragAmount.x * 0.25f).coerceIn(-5f, 5f)

                                if (liveDragOrder.size != currentKeyedAttachments.size) {
                                    // External mutation happened while dragging; re-sync safely keeping active item valid
                                    val freshKeys = currentKeyedAttachments.map { it.instanceKey }
                                    liveDragOrder.clear()
                                    liveDragOrder.addAll(freshKeys)
                                    lastSwapFromSlot = -1
                                }

                                val activeIndex = liveDragOrder.indexOf(activeKey)
                                if (activeIndex !in liveDragOrder.indices) return@detectDragGesturesAfterLongPress

                                val rawCenter = floatingTopLeft + Offset(cellSizePx / 2f, cellSizePx / 2f)
                                val clampedCenter = Offset(
                                    x = rawCenter.x.coerceIn(0f, maxWidthPx),
                                    y = rawCenter.y.coerceIn(0f, gridHeightPx)
                                )
                                val distToActive = (clampedCenter - slotCenter(activeIndex)).getDistance()
                                val swapRadius = cellSizePx * 0.44f
                                val nowMs = SystemClock.uptimeMillis()

                                val hoveredCandidate = liveDragOrder.indices
                                    .asSequence()
                                    .filter { it != activeIndex }
                                    .map { it to (clampedCenter - slotCenter(it)).getDistance() }
                                    .filter { (candidateIdx, dist) ->
                                        // Hysteresis: require clear cell penetration + closer than active slot + anti-bounce cooldown
                                        val passesBounds = dist < swapRadius && dist < distToActive * 0.85f
                                        val inBounceCooldown =
                                            candidateIdx == lastSwapFromSlot && (nowMs - lastSwapElapsedMs) < 95L
                                        passesBounds && !inBounceCooldown
                                    }
                                    .minByOrNull { it.second }
                                    ?.first

                                if (hoveredCandidate != null) {
                                    val moved = liveDragOrder.removeAt(activeIndex)
                                    liveDragOrder.add(hoveredCandidate, moved)
                                    lastSwapFromSlot = activeIndex
                                    lastSwapElapsedMs = nowMs
                                    currentOnMoveImage(activeIndex, hoveredCandidate)
                                    HapticManager.performClick(context)
                                }
                            },
                            onDragEnd = { finishDrag(triggerImpact = true) },
                            onDragCancel = { finishDrag(triggerImpact = false) }
                        )
                    }
            ) {
                // Active landing slot indicator under floating card
                if (draggedSlotIndex != null) {
                    val slotPos = slotOrigin(draggedSlotIndex)
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(slotPos.x.roundToInt(), slotPos.y.roundToInt()) }
                            .size(cellSizeDp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(accentColor.copy(alpha = 0.12f))
                            .border(
                                width = 1.5.dp,
                                color = accentColor.copy(alpha = 0.48f),
                                shape = RoundedCornerShape(16.dp)
                            )
                    )
                }

                val cushionRadiusPx = cellSizePx * 1.55f
                val maxRepulsionPx = with(density) { 5.dp.toPx() }
                val maxImpactPx = with(density) { 8.dp.toPx() }

                keyedAttachments.forEachIndexed { index, keyed ->
                    val att = keyed.attachment
                    key(keyed.instanceKey) {
                        val isDragged = keyed.instanceKey == draggedKey
                        val targetOrigin = slotOrigin(index)
                        var settledSlotOrigin by remember { mutableStateOf(targetOrigin) }

                        val glideOffset = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
                        val impactOffset = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
                        val impactScale = remember { Animatable(1f) }

                        LaunchedEffect(isDragged) {
                            if (isDragged) {
                                glideOffset.snapTo(Offset.Zero)
                                impactOffset.snapTo(Offset.Zero)
                                impactScale.snapTo(1f)
                            }
                        }

                        // Elastic spring glide when slot changes OR when released/canceled from finger drag.
                        // `settledSlotOrigin` is updated BEFORE suspending so rapid swap cancellations never double-count deltas.
                        LaunchedEffect(targetOrigin, isDragged) {
                            if (!isDragged) {
                                val release = pendingRelease
                                if (release?.key == keyed.instanceKey) {
                                    pendingRelease = null
                                    settledSlotOrigin = targetOrigin
                                    glideOffset.snapTo(release.releaseTopLeft - targetOrigin)
                                    glideOffset.animateTo(
                                        targetValue = Offset.Zero,
                                        animationSpec = spring(
                                            dampingRatio = 0.68f,
                                            stiffness = 380f
                                        )
                                    )
                                } else if (settledSlotOrigin != targetOrigin) {
                                    val delta = settledSlotOrigin - targetOrigin
                                    settledSlotOrigin = targetOrigin
                                    glideOffset.snapTo(glideOffset.value + delta)
                                    glideOffset.animateTo(
                                        targetValue = Offset.Zero,
                                        animationSpec = spring(
                                            dampingRatio = 0.74f,
                                            stiffness = 360f
                                        )
                                    )
                                } else {
                                    settledSlotOrigin = targetOrigin
                                }
                            } else {
                                settledSlotOrigin = targetOrigin
                            }
                        }

                        // ColorOS/HyperOS landing shockwave ripple when a photo is placed down
                        LaunchedEffect(lastDropImpact?.id) {
                            val impact = lastDropImpact ?: return@LaunchedEffect
                            if (isDragged) return@LaunchedEffect

                            if (index == impact.droppedIndex) {
                                impactScale.snapTo(1.07f)
                                impactScale.animateTo(
                                    0.955f,
                                    spring(dampingRatio = 0.62f, stiffness = 540f)
                                )
                                impactScale.animateTo(
                                    1f,
                                    spring(dampingRatio = 0.45f, stiffness = 330f)
                                )
                            } else {
                                val myCenter = slotCenter(index)
                                val delta = myCenter - impact.origin
                                val dist = delta.getDistance()
                                val maxWaveDist = cellSizePx * 3.4f
                                if (dist > 0.5f && dist < maxWaveDist) {
                                    val staggerMs = ((dist / cellSizePx) * 26f).toLong().coerceAtMost(95L)
                                    if (staggerMs > 0L) delay(staggerMs)

                                    val decay = 1f / (1f + (dist / cellSizePx) * 0.72f)
                                    val dir = delta / dist
                                    val nudge = dir * (maxImpactPx * decay)
                                    val squishScale = 1f - 0.065f * decay

                                    launch {
                                        impactOffset.animateTo(
                                            nudge,
                                            spring(dampingRatio = 0.58f, stiffness = 520f)
                                        )
                                        impactOffset.animateTo(
                                            Offset.Zero,
                                            spring(dampingRatio = 0.44f, stiffness = 310f)
                                        )
                                    }
                                    launch {
                                        impactScale.animateTo(
                                            squishScale,
                                            spring(dampingRatio = 0.58f, stiffness = 520f)
                                        )
                                        impactScale.animateTo(
                                            1f,
                                            spring(dampingRatio = 0.44f, stiffness = 310f)
                                        )
                                    }
                                }
                            }
                        }

                        // Live cushion proximity reaction while hovering with a dragged card
                        val targetProximityOffset: Offset
                        val targetProximityScale: Float
                        if (draggedKey != null && !isDragged) {
                            val floatingCenter = floatingTopLeft + Offset(cellSizePx / 2f, cellSizePx / 2f)
                            val vec = slotCenter(index) - floatingCenter
                            val dist = vec.getDistance()
                            if (dist in 1f..cushionRadiusPx) {
                                val t = 1f - (dist / cushionRadiusPx)
                                targetProximityOffset = (vec / dist) * (maxRepulsionPx * t)
                                targetProximityScale = 1f - 0.045f * t
                            } else {
                                targetProximityOffset = Offset.Zero
                                targetProximityScale = 1f
                            }
                        } else {
                            targetProximityOffset = Offset.Zero
                            targetProximityScale = 1f
                        }

                        val proximityOffset by animateOffsetAsState(
                            targetValue = targetProximityOffset,
                            animationSpec = spring(dampingRatio = 0.75f, stiffness = 400f),
                            label = "gridProximityOffset"
                        )
                        val proximityScale by animateFloatAsState(
                            targetValue = targetProximityScale,
                            animationSpec = spring(dampingRatio = 0.75f, stiffness = 400f),
                            label = "gridProximityScale"
                        )
                        val pickupScale by animateFloatAsState(
                            targetValue = if (isDragged) 1.08f else 1f,
                            animationSpec = spring(dampingRatio = 0.62f, stiffness = 440f),
                            label = "gridPickupScale"
                        )
                        val animatedTilt by animateFloatAsState(
                            targetValue = if (isDragged) dragTiltTargetDeg else 0f,
                            animationSpec = spring(dampingRatio = 0.7f, stiffness = 380f),
                            label = "gridDragTilt"
                        )
                        val cardElevation by animateFloatAsState(
                            targetValue = if (isDragged) with(density) { 18.dp.toPx() } else 0f,
                            animationSpec = spring(dampingRatio = 0.8f, stiffness = 400f),
                            label = "gridDragElevation"
                        )

                        val finalPosition = if (isDragged) {
                            floatingTopLeft
                        } else {
                            targetOrigin + glideOffset.value + impactOffset.value + proximityOffset
                        }
                        val combinedScale = pickupScale * impactScale.value * proximityScale

                        Box(
                            modifier = Modifier
                                .zIndex(if (isDragged) 20f else 1f)
                                .offset {
                                    IntOffset(
                                        x = finalPosition.x.roundToInt(),
                                        y = finalPosition.y.roundToInt()
                                    )
                                }
                                .size(cellSizeDp)
                                .graphicsLayer {
                                    scaleX = combinedScale
                                    scaleY = combinedScale
                                    rotationZ = animatedTilt
                                    shadowElevation = cardElevation
                                }
                                .clip(RoundedCornerShape(16.dp))
                                .border(
                                    width = if (isDragged) 2.dp else 1.dp,
                                    color = if (isDragged) {
                                        accentColor
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                    },
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                .clickable(enabled = draggedKey == null) {
                                    HapticManager.performClick(context)
                                    onOpenImageComposer(index)
                                }
                        ) {
                            AsyncImage(
                                model = att.path,
                                contentDescription = att.description.ifBlank {
                                    stringResource(R.string.capture_screen_a11y_selected_image)
                                },
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )

                            if (index == 0 && attachments.size > 1) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color.Black.copy(alpha = 0.62f),
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(7.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.capture_image_cover_badge),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }

                            if (!isDragged) {
                                Surface(
                                    onClick = {
                                        HapticManager.performClick(context)
                                        onRemoveImage(index)
                                    },
                                    shape = CircleShape,
                                    color = Color.Black.copy(alpha = 0.62f),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(7.dp)
                                        .size(26.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_custom_close),
                                            contentDescription = stringResource(R.string.capture_a11y_remove_image),
                                            tint = Color.White,
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }
                            }

                            if (att.description.isNotBlank()) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
                                            )
                                        )
                                        .padding(horizontal = 8.dp, vertical = 7.dp)
                                ) {
                                    Text(
                                        text = att.description,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            } else {
                                Surface(
                                    shape = CircleShape,
                                    color = Color.Black.copy(alpha = 0.54f),
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(7.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.capture_add_caption_short),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.92f),
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Trailing "+ Add more" slot anchored cleanly at attachments.size
                val addOrigin = slotOrigin(attachments.size)
                val addAnimatedOffset by animateOffsetAsState(
                    targetValue = addOrigin,
                    animationSpec = spring(dampingRatio = 0.74f, stiffness = 360f),
                    label = "addSlotPosition"
                )
                Surface(
                    onClick = onAddImagesClick,
                    enabled = draggedKey == null,
                    shape = RoundedCornerShape(16.dp),
                    color = accentColor.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.3f)),
                    modifier = Modifier
                        .offset {
                            IntOffset(addAnimatedOffset.x.roundToInt(), addAnimatedOffset.y.roundToInt())
                        }
                        .size(cellSizeDp)
                        .bounceClick()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_custom_plus),
                            contentDescription = stringResource(R.string.capture_add_more_images),
                            tint = accentColor,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.capture_add_more_images),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = accentColor,
                            textAlign = TextAlign.Center,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

/**
 * Focused full-screen composer modal overlay for CaptureScreen.
 * Users swipe left/right across all photos (or step with Previous/Next) to inspect full-size
 * images, write per-image descriptions with keyboard handling, set the cover image, or draw OCR.
 */
@Composable
fun CaptureImageFocusComposer(
    attachments: List<ImageAttachment>,
    initialIndex: Int,
    accentColor: Color,
    capturedBitmap: Bitmap?,
    isOcrLoading: Boolean,
    onLoadBitmapForPage: (String) -> Unit,
    onRegionOcr: (Int, Int, Int, Int) -> Unit,
    onUpdateDescription: (Int, String) -> Unit,
    onSetCover: (Int) -> Unit,
    onRemoveImage: (Int) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(attachments.isEmpty()) {
        if (attachments.isEmpty()) {
            onDismiss()
        }
    }
    if (attachments.isEmpty()) return

    val coroutineScope = rememberCoroutineScope()
    val clampedInitial = initialIndex.coerceIn(0, attachments.lastIndex)
    val pagerState = rememberPagerState(initialPage = clampedInitial) { attachments.size }
    var isDrawMode by remember { mutableStateOf(false) }

    val currentPage = pagerState.currentPage.coerceIn(0, attachments.lastIndex)
    val currentAttachment = attachments[currentPage]

    LaunchedEffect(currentPage, currentAttachment.path) {
        isDrawMode = false
        onLoadBitmapForPage(currentAttachment.path)
    }

    BackHandler(enabled = true) {
        onDismiss()
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
        ) {
            // Top Toolbar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalButton(
                    onClick = onDismiss,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Text(
                        text = stringResource(R.string.capture_done),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Text(
                    text = if (attachments.size > 1) {
                        stringResource(R.string.capture_image_counter, currentPage + 1, attachments.size)
                    } else {
                        stringResource(R.string.capture_image_description_label)
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (currentPage > 0 && attachments.size > 1) {
                        FilledTonalButton(
                            onClick = {
                                onSetCover(currentPage)
                                coroutineScope.launch { pagerState.animateScrollToPage(0) }
                            },
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = accentColor.copy(alpha = 0.16f),
                                contentColor = accentColor
                            )
                        ) {
                            Text(
                                text = stringResource(R.string.capture_set_as_cover),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    if (capturedBitmap != null) {
                        FilledTonalButton(
                            onClick = { isDrawMode = !isDrawMode },
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = if (isDrawMode) accentColor else MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = if (isDrawMode) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        ) {
                            Text(
                                text = stringResource(R.string.capture_screen_draw_mode),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            val removedIdx = currentPage
                            onRemoveImage(removedIdx)
                            if (attachments.size <= 1) {
                                onDismiss()
                            } else {
                                val nextTarget = removedIdx.coerceAtMost(attachments.lastIndex - 1).coerceAtLeast(0)
                                coroutineScope.launch { pagerState.scrollToPage(nextTarget) }
                            }
                        },
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f))
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_custom_delete),
                            contentDescription = stringResource(R.string.capture_a11y_remove_image),
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Center Full-Aspect Image Stage (Swipe Left/Right across photos)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                if (isDrawMode && capturedBitmap != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        contentAlignment = Alignment.Center
                    ) {
                        ImageMarkingCanvas(
                            bitmap = capturedBitmap,
                            onRegionSelected = { x, y, w, h ->
                                onRegionOcr(x, y, w, h)
                                isDrawMode = false
                                onDismiss()
                            },
                            enabled = !isOcrLoading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                        )
                    }
                } else {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize()
                    ) { page ->
                        val att = attachments[page]
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            AsyncImage(
                                model = att.path,
                                contentDescription = att.description.ifBlank {
                                    stringResource(R.string.capture_screen_a11y_selected_image)
                                },
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(18.dp))
                            )
                        }
                    }
                }
            }

            // Bottom Per-Image Caption Input Card
            Surface(
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (attachments.size > 1) {
                                stringResource(R.string.capture_image_description_numbered, currentPage + 1)
                            } else {
                                stringResource(R.string.capture_image_description_label)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = accentColor
                        )

                        if (attachments.size > 1) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = {
                                        if (currentPage > 0) {
                                            coroutineScope.launch { pagerState.animateScrollToPage(currentPage - 1) }
                                        }
                                    },
                                    enabled = currentPage > 0,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.capture_previous),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        if (currentPage < attachments.lastIndex) {
                                            coroutineScope.launch { pagerState.animateScrollToPage(currentPage + 1) }
                                        } else {
                                            onDismiss()
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = stringResource(
                                            if (currentPage < attachments.lastIndex) R.string.capture_next else R.string.capture_done
                                        ),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = accentColor
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = currentAttachment.description,
                        onValueChange = { onUpdateDescription(currentPage, it) },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.capture_image_description_placeholder),
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                            )
                        },
                        shape = RoundedCornerShape(16.dp),
                        minLines = 2,
                        maxLines = 4,
                        textStyle = LocalCobaltTypography.current.body.copy(
                            textDirection = TextDirection.Content
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = accentColor,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
