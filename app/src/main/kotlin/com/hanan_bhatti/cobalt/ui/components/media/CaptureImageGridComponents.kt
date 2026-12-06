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

import android.graphics.Bitmap
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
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
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.data.model.ImageAttachment
import com.hanan_bhatti.cobalt.ui.components.common.CobaltBlurSurfaceRole
import com.hanan_bhatti.cobalt.ui.components.common.LocalCobaltBlurSettings
import com.hanan_bhatti.cobalt.ui.components.common.bounceClick
import com.hanan_bhatti.cobalt.ui.components.common.cobaltBlurSurface
import com.hanan_bhatti.cobalt.ui.components.common.cobaltBlurSurfaceColor
import com.hanan_bhatti.cobalt.ui.components.common.cobaltHazeSource
import com.hanan_bhatti.cobalt.ui.components.common.rememberCobaltBlurEnabled
import com.hanan_bhatti.cobalt.ui.components.notes.ImageMarkingCanvas
import com.hanan_bhatti.cobalt.ui.theme.LocalCobaltTypography
import com.hanan_bhatti.cobalt.ui.theme.LocalIsDarkTheme
import com.hanan_bhatti.cobalt.util.HapticManager
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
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
@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CaptureMultiImageGridEditor(
    attachments: List<ImageAttachment>,
    accentColor: Color,
    onAddImagesClick: () -> Unit,
    onOpenImageComposer: (Int) -> Unit,
    onMoveImage: (Int, Int) -> Unit,
    onRemoveImage: (Int) -> Unit,
    onDragStateChange: (Boolean) -> Unit = {},
    pendingCount: Int = 0,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val hapticFeedback = LocalHapticFeedback.current

    if (attachments.isEmpty() && pendingCount <= 0) {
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

    val columns = if (attachments.size + pendingCount <= 3) 2 else 3
    val spacing = 8.dp
    val totalSlots = attachments.size + pendingCount + 1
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

                // Pending skeleton tiles with morphing LoadingIndicator (no inner container)
                for (p in 0 until pendingCount) {
                    val pendingOrigin = slotOrigin(attachments.size + p)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f),
                        modifier = Modifier
                            .offset { IntOffset(pendingOrigin.x.roundToInt(), pendingOrigin.y.roundToInt()) }
                            .size(cellSizeDp)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            androidx.compose.material3.LoadingIndicator(
                                color = accentColor,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }
                }

                // Trailing "+ Add more" slot anchored cleanly after attachments + pending slots
                val addOrigin = slotOrigin(attachments.size + pendingCount)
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
 * Users swipe across all photos, pinch/double-tap to zoom, write per-image descriptions
 * in a clean floating capsule, set the cover image, extract OCR text, or launch the full photo editor.
 */
@Composable
fun CaptureImageFocusComposer(
    attachments: List<ImageAttachment>,
    initialIndex: Int,
    accentColor: Color,
    capturedBitmap: Bitmap?,
    isOcrLoading: Boolean,
    onLoadBitmapForPage: (String) -> Unit,
    onRegionOcr: (Int, Int, Int, Int, Int) -> Unit,
    onUpdateDescription: (Int, String) -> Unit,
    onSetCover: (Int) -> Unit,
    onRemoveImage: (Int) -> Unit,
    onSaveEditedImage: suspend (Int, Bitmap) -> Boolean = { _, _ -> false },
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
    val isDark = LocalIsDarkTheme.current
    val blurSettings = LocalCobaltBlurSettings.current
    val useBlur = rememberCobaltBlurEnabled(blurSettings)
    val composerHazeState = remember { HazeState() }
    val pillBg = cobaltBlurSurfaceColor(CobaltBlurSurfaceRole.FLOATING_PILL)
    val pillBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(
        alpha = if (isDark) 0.30f else 0.42f
    )

    val clampedInitial = initialIndex.coerceIn(0, attachments.lastIndex)
    val pagerState = rememberPagerState(initialPage = clampedInitial) { attachments.size }
    var isDrawMode by remember { mutableStateOf(false) }
    var editingPageIndex by remember { mutableStateOf<Int?>(null) }
    var activePageZoomScale by remember { mutableFloatStateOf(1f) }

    val currentPage = pagerState.currentPage.coerceIn(0, attachments.lastIndex)
    val currentAttachment = attachments[currentPage]

    LaunchedEffect(currentPage, currentAttachment.path) {
        isDrawMode = false
        activePageZoomScale = 1f
        onLoadBitmapForPage(currentAttachment.path)
    }

    BackHandler(enabled = editingPageIndex == null) {
        if (isDrawMode) {
            isDrawMode = false
        } else {
            onDismiss()
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = modifier.fillMaxSize()
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Haze source layer: clean full-bleed photo stage or OCR marking canvas
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .cobaltHazeSource(state = composerHazeState, enabled = useBlur)
                    .background(MaterialTheme.colorScheme.background)
            ) {
                if (isDrawMode && capturedBitmap != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                            .padding(top = 74.dp, bottom = 84.dp, start = 16.dp, end = 16.dp)
                            .verticalScroll(rememberScrollState()),
                        contentAlignment = Alignment.Center
                    ) {
                        ImageMarkingCanvas(
                            bitmap = capturedBitmap,
                            onRegionSelected = { x, y, w, h ->
                                onRegionOcr(currentPage, x, y, w, h)
                                isDrawMode = false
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
                        userScrollEnabled = activePageZoomScale <= 1.03f,
                        modifier = Modifier.fillMaxSize()
                    ) { page ->
                        val att = attachments[page]
                        var pageScale by remember(page, att.path) { mutableFloatStateOf(1f) }
                        var pageOffset by remember(page, att.path) { mutableStateOf(Offset.Zero) }
                        var boxSize by remember { mutableStateOf(IntSize.Zero) }

                        LaunchedEffect(page, pageScale, pagerState.currentPage) {
                            if (page == pagerState.currentPage) {
                                activePageZoomScale = pageScale
                            }
                        }

                        LaunchedEffect(pagerState.currentPage) {
                            if (page != pagerState.currentPage && pageScale != 1f) {
                                pageScale = 1f
                                pageOffset = Offset.Zero
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .onSizeChanged { boxSize = it }
                                .pointerInput(page, att.path) {
                                    detectTapGestures(
                                        onDoubleTap = { tapOffset ->
                                            if (pageScale > 1.05f) {
                                                pageScale = 1f
                                                pageOffset = Offset.Zero
                                            } else {
                                                val targetScale = 2.4f
                                                val cx = boxSize.width / 2f
                                                val cy = boxSize.height / 2f
                                                val rawX = (cx - tapOffset.x) * (targetScale - 1f)
                                                val rawY = (cy - tapOffset.y) * (targetScale - 1f)
                                                val maxX = boxSize.width * (targetScale - 1f) / 2f
                                                val maxY = boxSize.height * (targetScale - 1f) / 2f
                                                pageScale = targetScale
                                                pageOffset = Offset(
                                                    x = rawX.coerceIn(-maxX, maxX),
                                                    y = rawY.coerceIn(-maxY, maxY)
                                                )
                                            }
                                        }
                                    )
                                }
                                .pointerInput(page, att.path) {
                                    awaitEachGesture {
                                        awaitFirstDown(requireUnconsumed = false)
                                        do {
                                            val event = awaitPointerEvent()
                                            val pointerCount = event.changes.count { it.pressed }
                                            if (pointerCount >= 2 || pageScale > 1.03f) {
                                                val zoom = event.calculateZoom()
                                                val pan = event.calculatePan()
                                                val nextScale = (pageScale * zoom).coerceIn(1f, 4f)
                                                val maxX = boxSize.width * (nextScale - 1f) / 2f
                                                val maxY = boxSize.height * (nextScale - 1f) / 2f
                                                pageScale = nextScale
                                                pageOffset = if (nextScale <= 1.02f) {
                                                    Offset.Zero
                                                } else {
                                                    Offset(
                                                        x = (pageOffset.x + pan.x).coerceIn(-maxX, maxX),
                                                        y = (pageOffset.y + pan.y).coerceIn(-maxY, maxY)
                                                    )
                                                }
                                                if (pointerCount >= 2 || abs(pan.x) > 1f || abs(pan.y) > 1f) {
                                                    event.changes.forEach { it.consume() }
                                                }
                                            }
                                        } while (event.changes.any { it.pressed })
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 72.dp),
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
                                    .graphicsLayer {
                                        scaleX = pageScale
                                        scaleY = pageScale
                                        translationX = pageOffset.x
                                        translationY = pageOffset.y
                                    }
                                    .clip(RoundedCornerShape(16.dp))
                            )
                        }
                    }
                }
            }

            // Floating Top Bar (outside hazeSource)
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CobaltFloatingIconPill(
                    iconRes = R.drawable.ic_custom_back,
                    contentDescription = if (isDrawMode) {
                        stringResource(R.string.capture_ocr_cancel)
                    } else {
                        stringResource(R.string.common_back)
                    },
                    hazeState = composerHazeState,
                    surfaceColor = pillBg,
                    borderColor = pillBorderColor,
                    useBlur = useBlur,
                    onClick = {
                        if (isDrawMode) {
                            isDrawMode = false
                        } else {
                            onDismiss()
                        }
                    }
                )

                if (isDrawMode) {
                    Row(
                        modifier = Modifier
                            .cobaltBlurSurface(
                                hazeState = composerHazeState,
                                shape = CircleShape,
                                role = CobaltBlurSurfaceRole.FLOATING_PILL,
                                surfaceColor = pillBg,
                                settings = blurSettings,
                                enabled = useBlur
                            )
                            .border(0.5.dp, accentColor.copy(alpha = 0.45f), CircleShape)
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_custom_ocr),
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = stringResource(R.string.capture_ocr_hint),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                } else if (attachments.size > 1) {
                    Row(
                        modifier = Modifier
                            .cobaltBlurSurface(
                                hazeState = composerHazeState,
                                shape = CircleShape,
                                role = CobaltBlurSurfaceRole.FLOATING_PILL,
                                surfaceColor = pillBg,
                                settings = blurSettings,
                                enabled = useBlur
                            )
                            .border(0.5.dp, pillBorderColor, CircleShape)
                            .padding(horizontal = 13.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (currentPage == 0) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_custom_star),
                                contentDescription = stringResource(R.string.capture_image_cover_badge),
                                tint = accentColor,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        Text(
                            text = "${currentPage + 1} / ${attachments.size}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }

                if (!isDrawMode) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (currentPage > 0 && attachments.size > 1) {
                            ComposerFloatingActionPill(
                                iconRes = R.drawable.ic_custom_star,
                                label = stringResource(R.string.capture_image_cover_badge),
                                hazeState = composerHazeState,
                                surfaceColor = pillBg,
                                borderColor = accentColor.copy(alpha = 0.4f),
                                contentColor = accentColor,
                                useBlur = useBlur,
                                onClick = {
                                    onSetCover(currentPage)
                                    coroutineScope.launch { pagerState.animateScrollToPage(0) }
                                }
                            )
                        }

                        CobaltFloatingIconPill(
                            iconRes = R.drawable.ic_custom_delete,
                            contentDescription = stringResource(R.string.capture_a11y_remove_image),
                            hazeState = composerHazeState,
                            surfaceColor = pillBg,
                            borderColor = pillBorderColor,
                            useBlur = useBlur,
                            tint = MaterialTheme.colorScheme.error,
                            onClick = {
                                val removedIdx = currentPage
                                onRemoveImage(removedIdx)
                                if (attachments.size <= 1) {
                                    onDismiss()
                                } else {
                                    val nextTarget = removedIdx.coerceAtMost(attachments.lastIndex - 1).coerceAtLeast(0)
                                    coroutineScope.launch { pagerState.scrollToPage(nextTarget) }
                                }
                            }
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.size(44.dp))
                }
            }

            // Floating Bottom Action Strip & Sleek Caption Capsule (outside hazeSource)
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .imePadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isDrawMode) {
                        ComposerFloatingActionPill(
                            iconRes = R.drawable.ic_custom_close,
                            label = stringResource(R.string.capture_ocr_cancel),
                            hazeState = composerHazeState,
                            surfaceColor = pillBg,
                            borderColor = pillBorderColor,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            useBlur = useBlur,
                            onClick = { isDrawMode = false }
                        )
                    } else {
                        ComposerFloatingActionPill(
                            iconRes = R.drawable.ic_custom_crop,
                            label = stringResource(R.string.capture_image_edit),
                            hazeState = composerHazeState,
                            surfaceColor = pillBg,
                            borderColor = pillBorderColor,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            useBlur = useBlur,
                            onClick = { editingPageIndex = currentPage }
                        )

                        if (capturedBitmap != null) {
                            if (isOcrLoading) {
                                Row(
                                    modifier = Modifier
                                        .height(42.dp)
                                        .cobaltBlurSurface(
                                            hazeState = composerHazeState,
                                            shape = CircleShape,
                                            role = CobaltBlurSurfaceRole.FLOATING_PILL,
                                            surfaceColor = pillBg,
                                            settings = blurSettings,
                                            enabled = useBlur
                                        )
                                        .border(0.5.dp, pillBorderColor, CircleShape)
                                        .padding(horizontal = 15.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 2.dp,
                                        color = accentColor
                                    )
                                    Text(
                                        text = stringResource(R.string.capture_screen_extracting_text),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                }
                            } else {
                                ComposerFloatingActionPill(
                                    iconRes = R.drawable.ic_custom_ocr,
                                    label = stringResource(R.string.capture_ocr_short),
                                    hazeState = composerHazeState,
                                    surfaceColor = pillBg,
                                    borderColor = pillBorderColor,
                                    contentColor = accentColor,
                                    useBlur = useBlur,
                                    onClick = { isDrawMode = true }
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = !isDrawMode,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    val captionText = currentAttachment.description
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .cobaltBlurSurface(
                                hazeState = composerHazeState,
                                shape = RoundedCornerShape(24.dp),
                                role = CobaltBlurSurfaceRole.FLOATING_PILL,
                                surfaceColor = pillBg,
                                settings = blurSettings,
                                enabled = useBlur
                            )
                            .border(0.5.dp, pillBorderColor, RoundedCornerShape(24.dp))
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (attachments.size > 1) {
                            val canPrev = currentPage > 0
                            IconButton(
                                onClick = {
                                    if (canPrev) {
                                        coroutineScope.launch { pagerState.animateScrollToPage(currentPage - 1) }
                                    }
                                },
                                enabled = canPrev,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_custom_chevron_right),
                                    contentDescription = stringResource(R.string.capture_previous),
                                    tint = MaterialTheme.colorScheme.onSurface.copy(
                                        alpha = if (canPrev) 0.85f else 0.25f
                                    ),
                                    modifier = Modifier
                                        .size(18.dp)
                                        .graphicsLayer { scaleX = -1f }
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(
                                    horizontal = if (attachments.size > 1) 4.dp else 12.dp,
                                    vertical = 7.dp
                                ),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            BasicTextField(
                                value = captionText,
                                onValueChange = { onUpdateDescription(currentPage, it) },
                                textStyle = LocalCobaltTypography.current.body.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textDirection = TextDirection.Content
                                ),
                                maxLines = 4,
                                cursorBrush = SolidColor(accentColor),
                                decorationBox = { innerTextField ->
                                    Box(modifier = Modifier.fillMaxWidth()) {
                                        if (captionText.isEmpty()) {
                                            Text(
                                                text = if (attachments.size > 1) {
                                                    stringResource(R.string.capture_caption_placeholder_numbered, currentPage + 1)
                                                } else {
                                                    stringResource(R.string.capture_caption_placeholder_short)
                                                },
                                                style = LocalCobaltTypography.current.body,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        innerTextField()
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        if (captionText.isNotEmpty()) {
                            IconButton(
                                onClick = { onUpdateDescription(currentPage, "") },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_custom_close),
                                    contentDescription = stringResource(R.string.capture_image_clear_caption),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }

                        if (attachments.size > 1) {
                            val canNext = currentPage < attachments.lastIndex
                            IconButton(
                                onClick = {
                                    if (canNext) {
                                        coroutineScope.launch { pagerState.animateScrollToPage(currentPage + 1) }
                                    }
                                },
                                enabled = canNext,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_custom_chevron_right),
                                    contentDescription = stringResource(R.string.capture_next),
                                    tint = MaterialTheme.colorScheme.onSurface.copy(
                                        alpha = if (canNext) 0.85f else 0.25f
                                    ),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Full-screen photo editing studio overlay when user taps "Edit"
            val activeEditIndex = editingPageIndex
            val editTargetAttachment = activeEditIndex?.let { attachments.getOrNull(it) }
            if (activeEditIndex != null && editTargetAttachment != null) {
                CobaltImageEditorOverlay(
                    imagePath = editTargetAttachment.path,
                    accentColor = accentColor,
                    onApplyEditedBitmap = { editedBitmap ->
                        onSaveEditedImage(activeEditIndex, editedBitmap)
                    },
                    onDismiss = { editingPageIndex = null },
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(10f)
                )
            }
        }
    }
}

@Composable
private fun ComposerFloatingActionPill(
    @DrawableRes iconRes: Int,
    label: String,
    hazeState: HazeState,
    surfaceColor: Color,
    borderColor: Color,
    contentColor: Color,
    useBlur: Boolean,
    onClick: () -> Unit
) {
    val blurSettings = LocalCobaltBlurSettings.current
    Row(
        modifier = Modifier
            .height(42.dp)
            .cobaltBlurSurface(
                hazeState = hazeState,
                shape = CircleShape,
                role = CobaltBlurSurfaceRole.FLOATING_PILL,
                surfaceColor = surfaceColor,
                settings = blurSettings,
                enabled = useBlur
            )
            .border(0.5.dp, borderColor, CircleShape)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 15.dp)
            .bounceClick(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
    }
}
