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

import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.rememberTransition
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected as semanticsSelected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.core.performance.MotionTier
import com.hanan_bhatti.cobalt.ui.theme.LocalIsDarkTheme
import com.hanan_bhatti.cobalt.util.HapticManager
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.launch
import kotlin.math.abs

private data class FluidMenuItemEntry(
    val id: Int,
    val staggerIndex: Int,
    val topPx: Float,
    val heightPx: Float,
    val accentColor: Color,
    val isDestructive: Boolean,
    val onClick: () -> Unit
)

private class FluidMenuController {
    private var nextIdCounter = 0
    private var nextStaggerCounter = 0

    var containerCoordinates: LayoutCoordinates? = null
    val items = mutableStateMapOf<Int, FluidMenuItemEntry>()

    var hoveredItemId by mutableStateOf<Int?>(null)
        private set

    var pointerPosition by mutableStateOf<Offset?>(null)
        private set

    var rubberBandOvershootPx by mutableFloatStateOf(0f)
        private set

    var isMenuEntered by mutableStateOf(false)
        internal set

    fun allocateId(): Int = nextIdCounter++

    fun allocateStaggerIndex(): Int = nextStaggerCounter++

    fun registerItem(
        id: Int,
        staggerIndex: Int,
        topPx: Float,
        heightPx: Float,
        accentColor: Color,
        isDestructive: Boolean,
        onClick: () -> Unit
    ) {
        items[id] = FluidMenuItemEntry(
            id = id,
            staggerIndex = staggerIndex,
            topPx = topPx,
            heightPx = heightPx,
            accentColor = accentColor,
            isDestructive = isDestructive,
            onClick = onClick
        )
    }

    fun unregisterItem(id: Int) {
        items.remove(id)
        if (hoveredItemId == id) {
            hoveredItemId = null
        }
    }

    fun resetSession() {
        nextStaggerCounter = 0
        hoveredItemId = null
        pointerPosition = null
        rubberBandOvershootPx = 0f
        isMenuEntered = false
    }

    fun onPointerDown(
        position: Offset,
        slopPx: Float,
        maxOvershootPx: Float,
        context: Context,
        haptic: HapticFeedback
    ) {
        pointerPosition = position
        val hit = findHitItem(position, slopPx)
        hoveredItemId = hit?.id
        updateOvershoot(position.y, maxOvershootPx)
        if (hit != null) {
            HapticManager.performSwipeTick(context, haptic)
        }
    }

    fun onPointerMove(
        position: Offset,
        slopPx: Float,
        maxOvershootPx: Float,
        context: Context,
        haptic: HapticFeedback
    ) {
        pointerPosition = position
        val hit = findHitItem(position, slopPx)
        val newId = hit?.id
        if (newId != hoveredItemId) {
            hoveredItemId = newId
            if (newId != null) {
                HapticManager.performSwipeTick(context, haptic)
            }
        }
        updateOvershoot(position.y, maxOvershootPx)
    }

    fun onPointerUp(
        position: Offset,
        slopPx: Float,
        context: Context,
        haptic: HapticFeedback
    ) {
        val hit = findHitItem(position, slopPx) ?: hoveredItemId?.let { items[it] }
        hoveredItemId = null
        pointerPosition = null
        rubberBandOvershootPx = 0f
        if (hit != null) {
            HapticManager.performClick(context, haptic)
            hit.onClick()
        }
    }

    fun cancelPointer() {
        hoveredItemId = null
        pointerPosition = null
        rubberBandOvershootPx = 0f
    }

    private fun updateOvershoot(pointerY: Float, maxOvershootPx: Float) {
        val containerHeight = containerCoordinates?.size?.height?.toFloat() ?: return
        rubberBandOvershootPx = when {
            pointerY < 0f -> (pointerY.coerceAtLeast(-maxOvershootPx) * 0.14f)
            pointerY > containerHeight -> ((pointerY - containerHeight).coerceAtMost(maxOvershootPx) * 0.14f)
            else -> 0f
        }
    }

    private fun findHitItem(position: Offset, slopPx: Float): FluidMenuItemEntry? {
        val width = containerCoordinates?.size?.width?.toFloat() ?: return null
        if (position.x < -slopPx || position.x > width + slopPx) return null
        return items.values.firstOrNull { entry ->
            position.y >= entry.topPx - 1f && position.y <= entry.topPx + entry.heightPx + 1f
        }
    }
}

private val LocalFluidMenuController = compositionLocalOf<FluidMenuController?> { null }
private val LocalFluidMenuOrigin = compositionLocalOf { TransformOrigin(1f, 0f) }

/**
 * OPPO ColorOS Living Flow / Fluid-inspired glass popup menu:
 * - Origin-anchored under-damped spring scaling + corner-radius morphing
 * - Dynamic frosted Haze surface with luminous edge border
 * - Touch-following radial luminous highlight pill that glides across rows on swipe/scrub
 * - Staggered item entrance and tactile press/hover squeeze + haptic ticks
 * - Rubber-band elastic pull when dragging slightly past top/bottom bounds
 */
@Composable
fun CobaltOriginPopupMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    alignment: Alignment,
    transformOrigin: TransformOrigin,
    hazeState: HazeState?,
    blurSettings: CobaltBlurSettings,
    useBlur: Boolean,
    verticalOffset: Dp = 50.dp,
    width: Dp = 228.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val visibleState = remember { MutableTransitionState(false) }
    visibleState.targetState = expanded

    val controller = remember { FluidMenuController() }
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val profile = LocalPerformanceProfile.current

    LaunchedEffect(expanded) {
        if (expanded) {
            controller.isMenuEntered = true
            HapticManager.performClick(context, haptic)
        } else {
            controller.cancelPointer()
            controller.isMenuEntered = false
        }
    }

    if (visibleState.currentState || visibleState.targetState) {
        val isDark = LocalIsDarkTheme.current
        val density = LocalDensity.current
        val yOffsetPx = with(density) { verticalOffset.roundToPx() }
        val slopPx = with(density) { 12.dp.toPx() }
        val maxOvershootPx = with(density) { 48.dp.toPx() }
        val slideOffsetXPx = with(density) { 10.dp.toPx() }
        val slideOffsetYPx = with(density) { 10.dp.toPx() }

        val transition = rememberTransition(visibleState, label = "fluidMenuTransition")
        val minimalMotion = profile.motionTier == MotionTier.MINIMAL

        val menuScale by transition.animateFloat(
            transitionSpec = {
                if (minimalMotion) {
                    tween(90)
                } else if (targetState) {
                    profile.adaptiveSpring(
                        dampingRatio = 0.72f,
                        stiffness = 430f,
                        reducedTweenMillis = 140
                    )
                } else {
                    tween(130)
                }
            },
            label = "fluidMenuScale"
        ) { target -> if (target) 1f else 0.42f }

        val menuAlpha by transition.animateFloat(
            transitionSpec = { tween(if (targetState) 140 else 110) },
            label = "fluidMenuAlpha"
        ) { target -> if (target) 1f else 0f }

        val animatedCornerDp by transition.animateDp(
            transitionSpec = {
                if (minimalMotion) {
                    tween(90)
                } else if (targetState) {
                    profile.adaptiveSpring(
                        dampingRatio = 0.76f,
                        stiffness = 420f,
                        reducedTweenMillis = 130
                    )
                } else {
                    tween(120)
                }
            },
            label = "fluidCornerMorph"
        ) { target -> if (target) 22.dp else 32.dp }

        val originProgress by transition.animateFloat(
            transitionSpec = {
                if (targetState) {
                    profile.adaptiveSpring(
                        dampingRatio = 0.78f,
                        stiffness = 460f,
                        reducedTweenMillis = 120
                    )
                } else {
                    tween(120)
                }
            },
            label = "fluidOriginSlide"
        ) { target -> if (target) 1f else 0f }

        val rubberBandY by animateFloatAsState(
            targetValue = if (minimalMotion) 0f else controller.rubberBandOvershootPx,
            animationSpec = profile.adaptiveSpring(
                dampingRatio = 0.62f,
                stiffness = 480f,
                reducedTweenMillis = 90
            ),
            label = "fluidRubberBandY"
        )

        val menuShape = RoundedCornerShape(animatedCornerDp)
        val menuSurfaceColor = cobaltBlurSurfaceColor(CobaltBlurSurfaceRole.CHROME)
        val menuBorderBrush = Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = if (isDark) 0.20f else 0.65f),
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.28f else 0.36f)
            )
        )

        // Track gliding luminous pill for touched / swiped row:
        // Snaps immediately under initial touch; glides smoothly with spring physics when swiping across rows.
        val hoveredEntry = controller.hoveredItemId?.let { controller.items[it] }
        val pillTopAnim = remember { Animatable(0f) }
        val pillHeightAnim = remember { Animatable(with(density) { 44.dp.toPx() }) }
        var hadHoveredRow by remember { mutableStateOf(false) }

        LaunchedEffect(hoveredEntry?.id, hoveredEntry?.topPx, hoveredEntry?.heightPx, minimalMotion) {
            if (hoveredEntry != null) {
                if (!hadHoveredRow || minimalMotion) {
                    pillTopAnim.snapTo(hoveredEntry.topPx)
                    pillHeightAnim.snapTo(hoveredEntry.heightPx)
                } else {
                    launch {
                        pillTopAnim.animateTo(
                            targetValue = hoveredEntry.topPx,
                            animationSpec = profile.adaptiveSpring(
                                dampingRatio = 0.76f,
                                stiffness = 540f,
                                reducedTweenMillis = 90
                            )
                        )
                    }
                    launch {
                        pillHeightAnim.animateTo(
                            targetValue = hoveredEntry.heightPx,
                            animationSpec = profile.adaptiveSpring(
                                dampingRatio = 0.78f,
                                stiffness = 520f,
                                reducedTweenMillis = 90
                            )
                        )
                    }
                }
                hadHoveredRow = true
            } else {
                hadHoveredRow = false
            }
        }

        val animatedPillTop = pillTopAnim.value
        val animatedPillHeight = pillHeightAnim.value
        val pillVisibility by animateFloatAsState(
            targetValue = if (hoveredEntry != null) 1f else 0f,
            animationSpec = tween(if (hoveredEntry != null) 95 else 150),
            label = "fluidPillAlpha"
        )
        val targetPillColor = when {
            hoveredEntry == null -> MaterialTheme.colorScheme.primary
            hoveredEntry.isDestructive -> MaterialTheme.colorScheme.error
            else -> hoveredEntry.accentColor
        }
        val animatedPillColor by animateColorAsState(
            targetValue = targetPillColor,
            animationSpec = tween(140),
            label = "fluidPillColor"
        )

        val currentHoveredEntry = hoveredEntry
        val pillVelocityStretchPx = if (currentHoveredEntry != null && !minimalMotion) {
            (abs(currentHoveredEntry.topPx - animatedPillTop) * 0.16f).coerceAtMost(with(density) { 8.dp.toPx() })
        } else {
            0f
        }

        val slideDx = (1f - originProgress) * (transformOrigin.pivotFractionX - 0.5f) * 2f * slideOffsetXPx
        val slideDy = (1f - originProgress) * (transformOrigin.pivotFractionY - 0.5f) * 2f * slideOffsetYPx

        Popup(
            alignment = alignment,
            offset = IntOffset(0, yOffsetPx),
            onDismissRequest = onDismissRequest,
            properties = PopupProperties(focusable = true)
        ) {
            DisposableEffect(Unit) {
                onDispose {
                    controller.resetSession()
                }
            }
            val stretchScaleY = 1f + (abs(rubberBandY) / with(density) { 180.dp.toPx() }).coerceAtMost(0.035f)
            Box(
                modifier = Modifier
                    .graphicsLayer {
                        scaleX = menuScale
                        scaleY = menuScale * stretchScaleY
                        alpha = menuAlpha
                        translationX = slideDx
                        translationY = slideDy + rubberBandY
                        this.transformOrigin = transformOrigin
                    }
            ) {
                CompositionLocalProvider(
                    LocalFluidMenuController provides controller,
                    LocalFluidMenuOrigin provides transformOrigin
                ) {
                    Column(
                        modifier = Modifier
                            .width(width)
                            .shadow(elevation = 14.dp, shape = menuShape, clip = false)
                            .cobaltBlurSurface(
                                hazeState = hazeState,
                                shape = menuShape,
                                role = CobaltBlurSurfaceRole.CHROME,
                                surfaceColor = menuSurfaceColor,
                                settings = blurSettings,
                                enabled = useBlur
                            )
                            .border(0.85.dp, menuBorderBrush, menuShape)
                            .onGloballyPositioned { coords ->
                                controller.containerCoordinates = coords
                            }
                            .pointerInput(controller) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    down.consume()
                                    controller.onPointerDown(down.position, slopPx, maxOvershootPx, context, haptic)
                                    var lastPos = down.position
                                    try {
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val change = event.changes.firstOrNull { it.id == down.id }
                                            if (change == null) {
                                                controller.cancelPointer()
                                                break
                                            } else if (!change.pressed) {
                                                change.consume()
                                                controller.onPointerUp(lastPos, slopPx, context, haptic)
                                                break
                                            } else {
                                                lastPos = change.position
                                                change.consume()
                                                controller.onPointerMove(change.position, slopPx, maxOvershootPx, context, haptic)
                                            }
                                        }
                                    } finally {
                                        // Clean reset on coroutine cancellation (e.g. Back press / focus dismissal)
                                        if (controller.pointerPosition != null) {
                                            controller.cancelPointer()
                                        }
                                    }
                                }
                            }
                            .drawBehind {
                                if (pillVisibility > 0.01f) {
                                    val padPx = 6.dp.toPx()
                                    val pillLeft = padPx
                                    val pillWidth = (size.width - padPx * 2f).coerceAtLeast(0f)
                                    val pillTop = (animatedPillTop - pillVelocityStretchPx * 0.5f)
                                        .coerceAtLeast(padPx * 0.5f)
                                    val pillHeight = (animatedPillHeight + pillVelocityStretchPx)
                                        .coerceAtLeast(0f)
                                    val cornerPx = 15.dp.toPx()

                                    if (pillWidth > 0f && pillHeight > 0f) {
                                        val pillPath = Path().apply {
                                            addRoundRect(
                                                RoundRect(
                                                    left = pillLeft,
                                                    top = pillTop,
                                                    right = pillLeft + pillWidth,
                                                    bottom = pillTop + pillHeight,
                                                    cornerRadius = CornerRadius(cornerPx, cornerPx)
                                                )
                                            )
                                        }

                                        // Frosted tinted fluid highlight
                                        drawPath(
                                            path = pillPath,
                                            color = animatedPillColor.copy(
                                                alpha = (if (isDark) 0.18f else 0.13f) * pillVisibility
                                            )
                                        )

                                        // Touch-following luminous glow centered at live finger coordinate
                                        val pointer = controller.pointerPosition ?: Offset(
                                            pillLeft + pillWidth * 0.5f,
                                            pillTop + pillHeight * 0.5f
                                        )
                                        val glowCenter = Offset(
                                            x = pointer.x.coerceIn(pillLeft, pillLeft + pillWidth),
                                            y = pointer.y.coerceIn(pillTop, pillTop + pillHeight)
                                        )
                                        clipPath(pillPath) {
                                            drawCircle(
                                                brush = Brush.radialGradient(
                                                    colors = listOf(
                                                        animatedPillColor.copy(
                                                            alpha = (if (isDark) 0.34f else 0.24f) * pillVisibility
                                                        ),
                                                        Color.Transparent
                                                    ),
                                                    center = glowCenter,
                                                    radius = pillWidth * 0.68f
                                                ),
                                                radius = pillWidth * 0.68f,
                                                center = glowCenter
                                            )
                                        }

                                        // Luminous edge rim around gliding pill
                                        drawRoundRect(
                                            color = animatedPillColor.copy(
                                                alpha = (if (isDark) 0.36f else 0.28f) * pillVisibility
                                            ),
                                            topLeft = Offset(pillLeft, pillTop),
                                            size = Size(pillWidth, pillHeight),
                                            cornerRadius = CornerRadius(cornerPx, cornerPx),
                                            style = Stroke(width = 0.85.dp.toPx())
                                        )
                                    }
                                }
                            }
                            .padding(6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        content = content
                    )
                }
            }
        }
    }
}

/**
 * Staggered, squeeze-reactive menu row with touch-following fluid highlight & haptic support.
 */
@Composable
fun CobaltCleanMenuItem(
    label: String,
    iconRes: Int?,
    accentColor: Color,
    onClick: () -> Unit,
    selected: Boolean = false,
    isDestructive: Boolean = false
) {
    val controller = LocalFluidMenuController.current
    val origin = LocalFluidMenuOrigin.current
    val profile = LocalPerformanceProfile.current
    val isDark = LocalIsDarkTheme.current
    val minimalMotion = profile.motionTier == MotionTier.MINIMAL

    val itemId = remember(controller) { controller?.allocateId() ?: -1 }
    val staggerIndex = remember(controller) { controller?.allocateStaggerIndex() ?: 0 }
    val currentOnClick by rememberUpdatedState(onClick)
    val effectiveAccent = if (isDestructive) MaterialTheme.colorScheme.error else accentColor

    var isStaggerRevealed by remember(controller) { mutableStateOf(minimalMotion) }
    LaunchedEffect(controller?.isMenuEntered, minimalMotion) {
        if (minimalMotion) {
            isStaggerRevealed = true
        } else if (controller?.isMenuEntered == true) {
            kotlinx.coroutines.delay((staggerIndex * 22L).coerceAtMost(130L))
            isStaggerRevealed = true
        } else {
            isStaggerRevealed = false
        }
    }

    if (controller != null && itemId >= 0) {
        DisposableEffect(controller, itemId) {
            onDispose {
                controller.unregisterItem(itemId)
            }
        }
    }

    val isHovered = controller?.hoveredItemId == itemId && itemId >= 0

    // Stagger entrance translation + alpha
    val staggerAlpha by animateFloatAsState(
        targetValue = if (isStaggerRevealed) 1f else 0f,
        animationSpec = tween(if (minimalMotion) 60 else 160),
        label = "fluidItemAlpha"
    )
    val entryDirectionSign = if (origin.pivotFractionY > 0.5f) 1f else -1f
    val staggerOffsetY by animateDpAsState(
        targetValue = if (isStaggerRevealed) 0.dp else (8.dp * entryDirectionSign),
        animationSpec = profile.adaptiveSpring(
            dampingRatio = 0.78f,
            stiffness = 460f,
            reducedTweenMillis = 90
        ),
        label = "fluidItemOffsetY"
    )

    // Flexible Feedback: tactile squeeze & icon pop under active finger
    val pressScale by animateFloatAsState(
        targetValue = if (isHovered && !minimalMotion) 0.968f else 1f,
        animationSpec = profile.adaptiveSpring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
            reducedTweenMillis = 80
        ),
        label = "fluidItemSqueeze"
    )
    val iconScale by animateFloatAsState(
        targetValue = if (isHovered && !minimalMotion) 1.12f else 1f,
        animationSpec = profile.adaptiveSpring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
            reducedTweenMillis = 80
        ),
        label = "fluidIconPop"
    )
    val contentNudgeX by animateDpAsState(
        targetValue = if (isHovered && !minimalMotion) 2.5.dp else 0.dp,
        animationSpec = profile.adaptiveSpring(
            dampingRatio = 0.78f,
            stiffness = 520f,
            reducedTweenMillis = 80
        ),
        label = "fluidNudgeX"
    )

    // Resting selected tint (the gliding pill handles active touch/hover state)
    val restingBg = if (selected && !isDestructive && !isHovered) {
        effectiveAccent.copy(alpha = if (isDark) 0.14f else 0.11f)
    } else {
        Color.Transparent
    }
    val contentTint by animateColorAsState(
        targetValue = when {
            isDestructive -> MaterialTheme.colorScheme.error
            isHovered || selected -> effectiveAccent
            else -> MaterialTheme.colorScheme.onSurface
        },
        animationSpec = tween(120),
        label = "fluidItemTextTint"
    )
    val iconTint by animateColorAsState(
        targetValue = when {
            isDestructive -> MaterialTheme.colorScheme.error
            isHovered || selected -> effectiveAccent
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(120),
        label = "fluidItemIconTint"
    )

    val rowShape = RoundedCornerShape(15.dp)

    Surface(
        shape = rowShape,
        color = restingBg,
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                if (controller != null && itemId >= 0) {
                    val container = controller.containerCoordinates
                    val topY = if (container != null && container.isAttached && coords.isAttached) {
                        container.localPositionOf(coords, Offset.Zero).y
                    } else {
                        coords.positionInParent().y
                    }
                    controller.registerItem(
                        id = itemId,
                        staggerIndex = staggerIndex,
                        topPx = topY,
                        heightPx = coords.size.height.toFloat(),
                        accentColor = effectiveAccent,
                        isDestructive = isDestructive,
                        onClick = { currentOnClick() }
                    )
                }
            }
            .clip(rowShape)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                semanticsSelected = selected
                onClick(label = label) {
                    currentOnClick()
                    true
                }
            }
            .graphicsLayer {
                alpha = staggerAlpha
                scaleX = pressScale
                scaleY = pressScale
                translationY = staggerOffsetY.toPx()
                translationX = contentNudgeX.toPx()
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (iconRes != null) {
                Icon(
                    painter = painterResource(id = iconRes),
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier
                        .size(18.dp)
                        .graphicsLayer {
                            scaleX = iconScale
                            scaleY = iconScale
                        }
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected || isHovered) FontWeight.SemiBold else FontWeight.Medium,
                color = contentTint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (selected) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_custom_check),
                    contentDescription = null,
                    tint = effectiveAccent,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
