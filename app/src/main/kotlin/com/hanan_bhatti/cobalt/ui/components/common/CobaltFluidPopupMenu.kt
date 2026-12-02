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
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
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
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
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
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.core.performance.MotionTier
import com.hanan_bhatti.cobalt.ui.theme.LocalIsDarkTheme
import com.hanan_bhatti.cobalt.util.HapticManager
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.exp

private data class FluidMenuItemEntry(
    val id: Int,
    val staggerIndex: Int,
    val topPx: Float,
    val heightPx: Float,
    val accentColor: Color,
    val isDestructive: Boolean,
    val onClick: () -> Unit
)

/**
 * Single scalar spring-mass channel integrated per display frame.
 * Runs outside recomposition / LaunchedEffect cancellation so 120Hz touch moves
 * never starve springs and release velocities carry smoothly into rebound.
 */
private class SpringChannel(initial: Float = 0f) {
    var pos by mutableFloatStateOf(initial)
    var vel: Float = 0f
    var target: Float = initial

    fun step(dt: Float, omega: Float, zeta: Float) {
        val displacement = pos - target
        val accel = -omega * omega * displacement - 2f * zeta * omega * vel
        vel += accel * dt
        pos += vel * dt
    }

    fun isSettled(epsilonPos: Float = 0.02f, epsilonVel: Float = 0.25f): Boolean {
        return abs(pos - target) < epsilonPos && abs(vel) < epsilonVel
    }

    fun snapTo(value: Float) {
        pos = value
        target = value
        vel = 0f
    }
}

/**
 * Coordinates fast-swipe hit-testing (with sub-frame historical replay) and
 * pure 2D tethered squash-and-stretch spring physics for [CobaltOriginPopupMenu].
 */
private class FluidMenuController {
    private var nextIdCounter = 0
    private var nextStaggerCounter = 0

    var cardCoordinates: LayoutCoordinates? = null
    val items = mutableStateMapOf<Int, FluidMenuItemEntry>()

    var hoveredItemId by mutableStateOf<Int?>(null)
        private set

    var pointerPosition by mutableStateOf<Offset?>(null)
        private set

    var isPointerActive by mutableStateOf(false)
        private set

    // Pure 2D display-vsync spring channels (tightly tethered drift + noticeable squash/stretch)
    val tx = SpringChannel(0f)
    val ty = SpringChannel(0f)
    val scaleX = SpringChannel(1f)
    val scaleY = SpringChannel(1f)

    // Normalized [-1f..1f] 2D directional pull signals shared with pill & active row
    var normPullX by mutableFloatStateOf(0f)
        private set
    var normPullY by mutableFloatStateOf(0f)
        private set

    var physicsWakeTick by mutableIntStateOf(0)
        private set

    var isMenuEntered by mutableStateOf(false)
        internal set

    private var anchorDownPosition: Offset? = null
    private var lastEventTimeMs: Long = 0L
    private var smoothedVelocityX = 0f
    private var smoothedVelocityY = 0f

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
        isPointerActive = false
        anchorDownPosition = null
        smoothedVelocityX = 0f
        smoothedVelocityY = 0f
        tx.snapTo(0f)
        ty.snapTo(0f)
        scaleX.snapTo(1f)
        scaleY.snapTo(1f)
        normPullX = 0f
        normPullY = 0f
        isMenuEntered = false
    }

    fun onPointerDown(
        localPosition: Offset,
        uptimeMs: Long,
        baseTravelXPx: Float,
        tailTravelXPx: Float,
        baseTravelYPx: Float,
        tailTravelYPx: Float,
        cancelSlopXPx: Float,
        cancelSlopYPx: Float,
        context: Context,
        haptic: HapticFeedback
    ) {
        isPointerActive = true
        anchorDownPosition = localPosition
        pointerPosition = localPosition
        lastEventTimeMs = uptimeMs
        smoothedVelocityX = 0f
        smoothedVelocityY = 0f

        val hit = findHitItem(localPosition, cancelSlopXPx, cancelSlopYPx)
        hoveredItemId = hit?.id
        update2dTargets(
            localPosition = localPosition,
            delta = Offset.Zero,
            dtSec = 0.016f,
            baseTravelXPx = baseTravelXPx,
            tailTravelXPx = tailTravelXPx,
            baseTravelYPx = baseTravelYPx,
            tailTravelYPx = tailTravelYPx
        )
        physicsWakeTick++
        if (hit != null) {
            HapticManager.performSwipeTick(context, haptic)
        }
    }

    fun onPointerStep(
        localPosition: Offset,
        previousLocalPosition: Offset,
        uptimeMs: Long,
        baseTravelXPx: Float,
        tailTravelXPx: Float,
        baseTravelYPx: Float,
        tailTravelYPx: Float,
        cancelSlopXPx: Float,
        cancelSlopYPx: Float,
        context: Context,
        haptic: HapticFeedback,
        updatePhysics: Boolean
    ) {
        pointerPosition = localPosition
        val hit = findHitItem(localPosition, cancelSlopXPx, cancelSlopYPx)
        val newId = hit?.id
        if (newId != hoveredItemId) {
            hoveredItemId = newId
            if (newId != null) {
                HapticManager.performSwipeTick(context, haptic)
            }
        }
        if (updatePhysics) {
            val dtSec = ((uptimeMs - lastEventTimeMs).coerceIn(4L, 50L)) / 1000f
            lastEventTimeMs = uptimeMs
            update2dTargets(
                localPosition = localPosition,
                delta = localPosition - previousLocalPosition,
                dtSec = dtSec,
                baseTravelXPx = baseTravelXPx,
                tailTravelXPx = tailTravelXPx,
                baseTravelYPx = baseTravelYPx,
                tailTravelYPx = tailTravelYPx
            )
            physicsWakeTick++
        }
    }

    fun onPointerUp(
        localPosition: Offset,
        velocity: Velocity,
        cancelSlopXPx: Float,
        cancelSlopYPx: Float,
        context: Context,
        haptic: HapticFeedback
    ) {
        val hit = findHitItem(localPosition, cancelSlopXPx, cancelSlopYPx) ?: hoveredItemId?.let { items[it] }
        releaseWithMomentum(velocity)
        hoveredItemId = null
        if (hit != null) {
            HapticManager.performClick(context, haptic)
            hit.onClick()
        }
    }

    fun cancelPointer() {
        releaseWithMomentum(Velocity.Zero)
        hoveredItemId = null
    }

    private fun releaseWithMomentum(velocity: Velocity) {
        isPointerActive = false
        pointerPosition = null
        anchorDownPosition = null
        smoothedVelocityX = 0f
        smoothedVelocityY = 0f

        val vx = velocity.x.coerceIn(-4500f, 4500f)
        val vy = velocity.y.coerceIn(-4500f, 4500f)

        // Subtle tethered position bounce + noticeable squash-and-stretch spring rebound
        tx.target = 0f
        ty.target = 0f
        tx.vel = (tx.vel * 0.45f + vx * 0.14f).coerceIn(-650f, 650f)
        ty.vel = (ty.vel * 0.45f + vy * 0.14f).coerceIn(-650f, 650f)

        scaleX.target = 1f
        scaleY.target = 1f
        val speedImpulseX = (abs(vx) - abs(vy)) * 0.00045f
        scaleX.vel = (scaleX.vel * 0.45f + speedImpulseX).coerceIn(-1.6f, 1.6f)
        scaleY.vel = (scaleY.vel * 0.45f - speedImpulseX).coerceIn(-1.6f, 1.6f)

        normPullX = 0f
        normPullY = 0f
        physicsWakeTick++
    }

    fun decaySwipeVelocityWhileIdle(dtSec: Float) {
        if (!isPointerActive) return
        val decay = exp((-12f * dtSec).toDouble()).toFloat()
        smoothedVelocityX *= decay
        smoothedVelocityY *= decay
    }

    private fun update2dTargets(
        localPosition: Offset,
        delta: Offset,
        dtSec: Float,
        baseTravelXPx: Float,
        tailTravelXPx: Float,
        baseTravelYPx: Float,
        tailTravelYPx: Float
    ) {
        val size = cardCoordinates?.size ?: return
        val width = size.width.toFloat().coerceAtLeast(1f)
        val height = size.height.toFloat().coerceAtLeast(1f)
        val anchor = anchorDownPosition ?: localPosition

        val instVx = (delta.x / dtSec).coerceIn(-3500f, 3500f)
        val instVy = (delta.y / dtSec).coerceIn(-3500f, 3500f)
        smoothedVelocityX = smoothedVelocityX * 0.45f + instVx * 0.55f
        smoothedVelocityY = smoothedVelocityY * 0.45f + instVy * 0.55f

        val dragX = localPosition.x - anchor.x
        val dragY = localPosition.y - anchor.y

        val edgeOvershootX = when {
            localPosition.x < 0f -> localPosition.x
            localPosition.x > width -> localPosition.x - width
            else -> 0f
        }
        val edgeOvershootY = when {
            localPosition.y < 0f -> localPosition.y
            localPosition.y > height -> localPosition.y - height
            else -> 0f
        }

        // Tightly tethered 2D pull keeps the menu anchored near its origin icon
        val forceX = dragX * 0.28f + edgeOvershootX * 0.45f + smoothedVelocityX * 0.008f
        val forceY = dragY * 0.28f + edgeOvershootY * 0.45f + smoothedVelocityY * 0.008f

        val pullX = twoStageElastic(forceX, baseTravelXPx, tailTravelXPx)
        val pullY = twoStageElastic(forceY, baseTravelYPx, tailTravelYPx)

        tx.target = pullX
        ty.target = pullY

        val maxTotalX = (baseTravelXPx + tailTravelXPx).coerceAtLeast(1f)
        val maxTotalY = (baseTravelYPx + tailTravelYPx).coerceAtLeast(1f)
        val nPullX = (pullX / maxTotalX).coerceIn(-1.0f, 1.0f)
        val nPullY = (pullY / maxTotalY).coerceIn(-1.0f, 1.0f)
        normPullX = nPullX
        normPullY = nPullY

        // Pure 2D liquid squash-and-stretch:
        // 1) Pressing compresses inward (~4% cushion squeeze)
        // 2) Horizontal/vertical movement visibly stretches along the motion axis & squashes the perpendicular axis
        // 3) Diagonal movement blooms radially without cancelling out
        val velNormX = (smoothedVelocityX / 1700f).coerceIn(-1.0f, 1.0f)
        val velNormY = (smoothedVelocityY / 1700f).coerceIn(-1.0f, 1.0f)
        val magX = (abs(nPullX) * 0.85f + abs(velNormX) * 0.35f).coerceIn(0f, 1f)
        val magY = (abs(nPullY) * 0.85f + abs(velNormY) * 0.35f).coerceIn(0f, 1f)

        val pressBase = 0.962f
        val axisBias = magX - magY
        val diagonalStretch = minOf(magX, magY) * 0.055f

        val targetSx = if (axisBias >= 0f) {
            pressBase + axisBias * 0.085f + diagonalStretch
        } else {
            pressBase + axisBias * 0.075f + diagonalStretch
        }
        val targetSy = if (axisBias <= 0f) {
            pressBase + (-axisBias) * 0.085f + diagonalStretch
        } else {
            pressBase + (-axisBias) * 0.075f + diagonalStretch
        }

        scaleX.target = targetSx.coerceIn(0.88f, 1.06f)
        scaleY.target = targetSy.coerceIn(0.88f, 1.06f)
    }

    /**
     * Smooth two-stage elastic saturation so pulling further outside keeps adding
     * progressive tension without sliding far off the anchor.
     */
    private fun twoStageElastic(deltaPx: Float, baseLimit: Float, tailLimit: Float): Float {
        if (baseLimit <= 0f) return 0f
        val primary = baseLimit * (deltaPx / (abs(deltaPx) + baseLimit))
        val secondary = if (tailLimit > 0f) {
            val wideScale = baseLimit * 4.5f
            tailLimit * (deltaPx / (abs(deltaPx) + wideScale))
        } else {
            0f
        }
        return primary + secondary
    }

    /**
     * Tolerant corridor hit-test: captures fast diagonal thumb-arc swipes and snaps cleanly
     * across row spacing/dividers so fast swipes never drop between rows or at edges.
     */
    private fun findHitItem(
        localPosition: Offset,
        cancelSlopXPx: Float,
        cancelSlopYPx: Float
    ): FluidMenuItemEntry? {
        val size = cardCoordinates?.size ?: return null
        val width = size.width.toFloat()
        val height = size.height.toFloat()
        if (items.isEmpty()) return null

        if (localPosition.x < -cancelSlopXPx || localPosition.x > width + cancelSlopXPx) return null
        if (localPosition.y < -cancelSlopYPx || localPosition.y > height + cancelSlopYPx) return null

        items.values.firstOrNull { entry ->
            localPosition.y >= entry.topPx && localPosition.y <= entry.topPx + entry.heightPx
        }?.let { return it }

        return items.values.minByOrNull { entry ->
            when {
                localPosition.y < entry.topPx -> entry.topPx - localPosition.y
                localPosition.y > entry.topPx + entry.heightPx -> localPosition.y - (entry.topPx + entry.heightPx)
                else -> 0f
            }
        }
    }
}

/**
 * Computes window position for the overflow-halo [Popup] while keeping the inner menu
 * aligned precisely to [alignment] + [verticalOffsetPx] with unclipped room on screen edges.
 */
private class FluidPopupPositionProvider(
    private val alignment: Alignment,
    private val verticalOffsetPx: Int,
    private val haloPx: Int,
    private val cardWidthPx: Int,
    private val onCardOffsetResolved: (IntOffset) -> Unit
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ): IntOffset {
        val actualCardW = (popupContentSize.width - haloPx * 2)
            .coerceAtLeast(cardWidthPx)
            .coerceAtMost(windowSize.width)
        val actualCardH = (popupContentSize.height - haloPx * 2)
            .coerceAtLeast(1)
            .coerceAtMost(windowSize.height)

        val aligned = alignment.align(
            size = IntSize(actualCardW, actualCardH),
            space = anchorBounds.size,
            layoutDirection = layoutDirection
        )

        val screenMarginPx = (haloPx / 3).coerceAtLeast(8)
        val maxCardX = (windowSize.width - actualCardW - screenMarginPx).coerceAtLeast(screenMarginPx)
        val maxCardY = (windowSize.height - actualCardH - screenMarginPx).coerceAtLeast(screenMarginPx)

        val idealCardX = (anchorBounds.left + aligned.x).coerceIn(screenMarginPx, maxCardX)
        val idealCardY = (anchorBounds.top + aligned.y + verticalOffsetPx).coerceIn(screenMarginPx, maxCardY)

        val maxPopupX = (windowSize.width - popupContentSize.width).coerceAtLeast(0)
        val maxPopupY = (windowSize.height - popupContentSize.height).coerceAtLeast(0)

        val popupX = (idealCardX - haloPx).coerceIn(0, maxPopupX)
        val popupY = (idealCardY - haloPx).coerceIn(0, maxPopupY)

        onCardOffsetResolved(
            IntOffset(
                x = (idealCardX - popupX).coerceAtLeast(0),
                y = (idealCardY - popupY).coerceAtLeast(0)
            )
        )
        return IntOffset(popupX, popupY)
    }
}

private val LocalFluidMenuController = compositionLocalOf<FluidMenuController?> { null }
private val LocalFluidMenuOrigin = compositionLocalOf { TransformOrigin(1f, 0f) }

/**
 * OPPO ColorOS Living Flow / Fluid-inspired glass popup menu:
 * - Overflow-halo Popup window prevents WindowManager clipping during 2D bounces
 * - Pure 2D vsync spring-damper physics (tethered drift, area-conserving squash-and-stretch, velocity bounce)
 * - Touch input anchored outside `graphicsLayer` so visual transforms never distort finger coordinates
 * - Fast-swipe safe with sub-frame historical replay and gapless row selection + haptics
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
        val haloPx = with(density) { 28.dp.roundToPx() }
        val cardWidthPx = with(density) { width.roundToPx() }
        val baseTravelXPx = with(density) { 5.dp.toPx() }
        val tailTravelXPx = with(density) { 5.dp.toPx() }
        val baseTravelYPx = with(density) { 6.dp.toPx() }
        val tailTravelYPx = with(density) { 6.dp.toPx() }
        val cancelSlopXPx = with(density) { 58.dp.toPx() }
        val cancelSlopYPx = with(density) { 32.dp.toPx() }
        val outsideTouchSlopPx = with(density) { 4.dp.toPx() }
        val slideOffsetXPx = with(density) { 10.dp.toPx() }
        val slideOffsetYPx = with(density) { 10.dp.toPx() }

        val transition = rememberTransition(visibleState, label = "fluidMenuTransition")
        val minimalMotion = profile.motionTier == MotionTier.MINIMAL

        // Display-refresh 2D spring-mass simulation loop (runs only while active or settling)
        LaunchedEffect(controller, minimalMotion) {
            while (true) {
                snapshotFlow {
                    controller.isPointerActive ||
                        controller.physicsWakeTick > 0 && (
                            !controller.tx.isSettled() ||
                                !controller.ty.isSettled() ||
                                !controller.scaleX.isSettled(0.0005f, 0.01f) ||
                                !controller.scaleY.isSettled(0.0005f, 0.01f)
                            )
                }.first { it }

                if (minimalMotion) {
                    controller.tx.snapTo(0f)
                    controller.ty.snapTo(0f)
                    controller.scaleX.snapTo(1f)
                    controller.scaleY.snapTo(1f)
                    continue
                }

                var lastNanos = 0L
                while (true) {
                    val now = withFrameNanos { it }
                    val dt = if (lastNanos == 0L) 0.016f else ((now - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.032f)
                    lastNanos = now

                    controller.decaySwipeVelocityWhileIdle(dt)

                    val active = controller.isPointerActive
                    // Snappy compliant tracking while finger is held; under-damped 2D jelly bounce on release
                    val omegaPos = if (active) 34f else 22f
                    val zetaPos = if (active) 0.74f else 0.42f
                    val omegaScale = if (active) 32f else 22f
                    val zetaScale = if (active) 0.68f else 0.40f

                    controller.tx.step(dt, omegaPos, zetaPos)
                    controller.ty.step(dt, omegaPos, zetaPos)
                    controller.scaleX.step(dt, omegaScale, zetaScale)
                    controller.scaleY.step(dt, omegaScale, zetaScale)

                    if (!active &&
                        controller.tx.isSettled() &&
                        controller.ty.isSettled() &&
                        controller.scaleX.isSettled(0.0005f, 0.01f) &&
                        controller.scaleY.isSettled(0.0005f, 0.01f)
                    ) {
                        controller.tx.snapTo(0f)
                        controller.ty.snapTo(0f)
                        controller.scaleX.snapTo(1f)
                        controller.scaleY.snapTo(1f)
                        break
                    }
                }
            }
        }

        val menuScale by transition.animateFloat(
            transitionSpec = {
                if (minimalMotion) {
                    tween(90)
                } else if (targetState) {
                    profile.adaptiveSpring(
                        dampingRatio = 0.68f,
                        stiffness = 520f,
                        reducedTweenMillis = 130
                    )
                } else {
                    tween(125)
                }
            },
            label = "fluidMenuScale"
        ) { target -> if (target) 1f else 0.72f }

        val menuAlpha by transition.animateFloat(
            transitionSpec = { tween(if (targetState) 120 else 110) },
            label = "fluidMenuAlpha"
        ) { target -> if (target) 1f else 0f }

        val animatedCornerDp by transition.animateDp(
            transitionSpec = {
                if (minimalMotion) {
                    tween(90)
                } else if (targetState) {
                    profile.adaptiveSpring(
                        dampingRatio = 0.74f,
                        stiffness = 460f,
                        reducedTweenMillis = 120
                    )
                } else {
                    tween(115)
                }
            },
            label = "fluidCornerMorph"
        ) { target -> if (target) 22.dp else 32.dp }

        val originProgress by transition.animateFloat(
            transitionSpec = {
                if (targetState) {
                    profile.adaptiveSpring(
                        dampingRatio = 0.76f,
                        stiffness = 500f,
                        reducedTweenMillis = 110
                    )
                } else {
                    tween(115)
                }
            },
            label = "fluidOriginSlide"
        ) { target -> if (target) 1f else 0f }

        val menuShape = RoundedCornerShape(animatedCornerDp)
        val menuSurfaceColor = cobaltBlurSurfaceColor(CobaltBlurSurfaceRole.CHROME)
        val menuBorderBrush = Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = if (isDark) 0.20f else 0.65f),
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.28f else 0.36f)
            )
        )

        // Track gliding luminous pill for touched / swiped row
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
                                dampingRatio = 0.72f,
                                stiffness = 780f,
                                reducedTweenMillis = 70
                            )
                        )
                    }
                    launch {
                        pillHeightAnim.animateTo(
                            targetValue = hoveredEntry.heightPx,
                            animationSpec = profile.adaptiveSpring(
                                dampingRatio = 0.74f,
                                stiffness = 740f,
                                reducedTweenMillis = 70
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
            animationSpec = tween(if (hoveredEntry != null) 75 else 150),
            label = "fluidPillAlpha"
        )
        val targetPillColor = when {
            hoveredEntry == null -> MaterialTheme.colorScheme.primary
            hoveredEntry.isDestructive -> MaterialTheme.colorScheme.error
            else -> hoveredEntry.accentColor
        }
        val animatedPillColor by animateColorAsState(
            targetValue = targetPillColor,
            animationSpec = tween(120),
            label = "fluidPillColor"
        )

        val currentHoveredEntry = hoveredEntry
        val pillVelocityStretchPx = if (currentHoveredEntry != null && !minimalMotion) {
            (abs(currentHoveredEntry.topPx - animatedPillTop) * 0.18f).coerceAtMost(with(density) { 9.dp.toPx() })
        } else {
            0f
        }

        val slideDx = (1f - originProgress) * (transformOrigin.pivotFractionX - 0.5f) * 2f * slideOffsetXPx
        val slideDy = (1f - originProgress) * (transformOrigin.pivotFractionY - 0.5f) * 2f * slideOffsetYPx

        var cardOffsetWithinPopup by remember { mutableStateOf(IntOffset(haloPx, haloPx)) }
        val positionProvider = remember(alignment, yOffsetPx, haloPx, cardWidthPx) {
            FluidPopupPositionProvider(
                alignment = alignment,
                verticalOffsetPx = yOffsetPx,
                haloPx = haloPx,
                cardWidthPx = cardWidthPx,
                onCardOffsetResolved = { cardOffsetWithinPopup = it }
            )
        }

        Popup(
            popupPositionProvider = positionProvider,
            onDismissRequest = onDismissRequest,
            properties = PopupProperties(focusable = true)
        ) {
            DisposableEffect(Unit) {
                onDispose {
                    controller.resetSession()
                }
            }

            // Non-transformed outer halo Box owns pointerInput so 2D transforms never shift coordinates
            Box(
                modifier = Modifier
                    .pointerInput(controller, haloPx, cancelSlopXPx, cancelSlopYPx) {
                        val velocityTracker = VelocityTracker()
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()

                            val cardOrigin = Offset(
                                cardOffsetWithinPopup.x.toFloat(),
                                cardOffsetWithinPopup.y.toFloat()
                            )
                            val cardW = (controller.cardCoordinates?.size?.width ?: cardWidthPx).toFloat()
                            val cardH = (controller.cardCoordinates?.size?.height ?: size.height - haloPx * 2).toFloat()
                            val downLocal = down.position - cardOrigin

                            val hitInsideCard = downLocal.x >= -outsideTouchSlopPx &&
                                downLocal.x <= cardW + outsideTouchSlopPx &&
                                downLocal.y >= -outsideTouchSlopPx &&
                                downLocal.y <= cardH + outsideTouchSlopPx

                            if (!hitInsideCard) {
                                onDismissRequest()
                                return@awaitEachGesture
                            }

                            velocityTracker.resetTracking()
                            velocityTracker.addPosition(down.uptimeMillis, downLocal)
                            controller.onPointerDown(
                                localPosition = downLocal,
                                uptimeMs = down.uptimeMillis,
                                baseTravelXPx = baseTravelXPx,
                                tailTravelXPx = tailTravelXPx,
                                baseTravelYPx = baseTravelYPx,
                                tailTravelYPx = tailTravelYPx,
                                cancelSlopXPx = cancelSlopXPx,
                                cancelSlopYPx = cancelSlopYPx,
                                context = context,
                                haptic = haptic
                            )
                            var prevLocal = downLocal
                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                    if (change == null) {
                                        controller.cancelPointer()
                                        break
                                    } else if (!change.pressed) {
                                        change.consume()
                                        velocityTracker.addPosition(change.uptimeMillis, prevLocal)
                                        val releaseVel = velocityTracker.calculateVelocity()
                                        controller.onPointerUp(
                                            localPosition = prevLocal,
                                            velocity = releaseVel,
                                            cancelSlopXPx = cancelSlopXPx,
                                            cancelSlopYPx = cancelSlopYPx,
                                            context = context,
                                            haptic = haptic
                                        )
                                        break
                                    } else {
                                        change.consume()
                                        val historical = change.historical
                                        for (i in historical.indices) {
                                            val sample = historical[i]
                                            val sampleLocal = sample.position - cardOrigin
                                            velocityTracker.addPosition(sample.uptimeMillis, sampleLocal)
                                            controller.onPointerStep(
                                                localPosition = sampleLocal,
                                                previousLocalPosition = prevLocal,
                                                uptimeMs = sample.uptimeMillis,
                                                baseTravelXPx = baseTravelXPx,
                                                tailTravelXPx = tailTravelXPx,
                                                baseTravelYPx = baseTravelYPx,
                                                tailTravelYPx = tailTravelYPx,
                                                cancelSlopXPx = cancelSlopXPx,
                                                cancelSlopYPx = cancelSlopYPx,
                                                context = context,
                                                haptic = haptic,
                                                updatePhysics = false
                                            )
                                            prevLocal = sampleLocal
                                        }
                                        val curLocal = change.position - cardOrigin
                                        velocityTracker.addPosition(change.uptimeMillis, curLocal)
                                        controller.onPointerStep(
                                            localPosition = curLocal,
                                            previousLocalPosition = prevLocal,
                                            uptimeMs = change.uptimeMillis,
                                            baseTravelXPx = baseTravelXPx,
                                            tailTravelXPx = tailTravelXPx,
                                            baseTravelYPx = baseTravelYPx,
                                            tailTravelYPx = tailTravelYPx,
                                            cancelSlopXPx = cancelSlopXPx,
                                            cancelSlopYPx = cancelSlopYPx,
                                            context = context,
                                            haptic = haptic,
                                            updatePhysics = true
                                        )
                                        prevLocal = curLocal
                                    }
                                }
                            } finally {
                                if (controller.pointerPosition != null) {
                                    controller.cancelPointer()
                                }
                            }
                        }
                    }
                    .layout { measurable, constraints ->
                        val cardPlaceable = measurable.measure(constraints)
                        val totalW = cardPlaceable.width + haloPx * 2
                        val totalH = cardPlaceable.height + haloPx * 2
                        layout(totalW, totalH) {
                            cardPlaceable.place(
                                x = cardOffsetWithinPopup.x,
                                y = cardOffsetWithinPopup.y
                            )
                        }
                    }
            ) {
                Box(
                    modifier = Modifier
                        .graphicsLayer {
                            scaleX = menuScale * controller.scaleX.pos
                            scaleY = menuScale * controller.scaleY.pos
                            alpha = menuAlpha
                            translationX = slideDx + controller.tx.pos
                            translationY = slideDy + controller.ty.pos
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
                                    controller.cardCoordinates = coords
                                }
                                .drawBehind {
                                    if (pillVisibility > 0.01f) {
                                        val padPx = 6.dp.toPx()
                                        val pillShiftX = if (minimalMotion) 0f else controller.normPullX * 3.dp.toPx()
                                        val pillLeft = (padPx + pillShiftX).coerceIn(2.dp.toPx(), size.width * 0.25f)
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
                                                                alpha = (if (isDark) 0.36f else 0.26f) * pillVisibility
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
                                                    alpha = (if (isDark) 0.38f else 0.30f) * pillVisibility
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
}

/**
 * Staggered, 2D squeeze-reactive menu row with omnidirectional follow & haptic support.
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
            delay((staggerIndex * 14L).coerceAtMost(75L))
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
        animationSpec = tween(if (minimalMotion) 60 else 135),
        label = "fluidItemAlpha"
    )
    val entryDirectionSign = if (origin.pivotFractionY > 0.5f) 1f else -1f
    val staggerOffsetY by animateDpAsState(
        targetValue = if (isStaggerRevealed) 0.dp else (7.dp * entryDirectionSign),
        animationSpec = profile.adaptiveSpring(
            dampingRatio = 0.76f,
            stiffness = 500f,
            reducedTweenMillis = 80
        ),
        label = "fluidItemOffsetY"
    )

    // Flexible Feedback: noticeable 2D squeeze & directional nudge under active finger
    val rowReboundSpec = profile.adaptiveSpring<Float>(
        dampingRatio = 0.44f,
        stiffness = 380f,
        reducedTweenMillis = 80
    )
    val rowNudgeSpec = profile.adaptiveSpring<Dp>(
        dampingRatio = 0.44f,
        stiffness = 400f,
        reducedTweenMillis = 80
    )

    val normPullX = if (isHovered && !minimalMotion) controller.normPullX else 0f
    val normPullY = if (isHovered && !minimalMotion) controller.normPullY else 0f

    val pressScaleX by animateFloatAsState(
        targetValue = if (isHovered && !minimalMotion) (0.955f + abs(normPullX) * 0.032f) else 1f,
        animationSpec = rowReboundSpec,
        label = "fluidItemSqueezeX"
    )
    val pressScaleY by animateFloatAsState(
        targetValue = if (isHovered && !minimalMotion) (0.955f + abs(normPullY) * 0.032f) else 1f,
        animationSpec = rowReboundSpec,
        label = "fluidItemSqueezeY"
    )
    val iconScale by animateFloatAsState(
        targetValue = if (isHovered && !minimalMotion) 1.15f else 1f,
        animationSpec = rowReboundSpec,
        label = "fluidIconPop"
    )
    val contentNudgeX by animateDpAsState(
        targetValue = if (isHovered && !minimalMotion) (normPullX * 4.5f).dp else 0.dp,
        animationSpec = rowNudgeSpec,
        label = "fluidNudgeX"
    )
    val contentNudgeY by animateDpAsState(
        targetValue = if (isHovered && !minimalMotion) (normPullY * 2.5f).dp else 0.dp,
        animationSpec = rowNudgeSpec,
        label = "fluidNudgeY"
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
        animationSpec = tween(110),
        label = "fluidItemTextTint"
    )
    val iconTint by animateColorAsState(
        targetValue = when {
            isDestructive -> MaterialTheme.colorScheme.error
            isHovered || selected -> effectiveAccent
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(110),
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
                    val container = controller.cardCoordinates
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
                scaleX = pressScaleX
                scaleY = pressScaleY
                translationY = staggerOffsetY.toPx() + contentNudgeY.toPx()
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
