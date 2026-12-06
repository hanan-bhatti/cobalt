package com.hanan_bhatti.cobalt.ui.components.common

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.requireDensity
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlin.math.abs
import kotlin.math.exp

/**
 * Live scroll physics state driving subtle card tilt and shared zero-coroutine directional entry glide.
 */
@Stable
class KineticScrollState {
    var tiltDeg by mutableFloatStateOf(0f)
        internal set
    var scrollDirection by mutableIntStateOf(1)
        internal set
    var isScrolling by mutableFloatStateOf(0f)
        internal set
    var clockNanos by mutableLongStateOf(0L)
        internal set
    internal var latestFrameNanos: Long = 0L
}

@Composable
fun rememberKineticListScrollState(
    listState: LazyListState,
    animationsEnabled: Boolean
): KineticScrollState {
    val state = remember { KineticScrollState() }
    LaunchedEffect(listState, animationsEnabled) {
        if (!animationsEnabled) {
            state.reset()
            return@LaunchedEffect
        }
        runKineticScrollIntegrator(
            state = state,
            activeProvider = { listState.isScrollInProgress },
            trackScroll = { prevKey, prevOffset ->
                val items = listState.layoutInfo.visibleItemsInfo
                if (items.isEmpty()) {
                    Triple(null, 0, 0f)
                } else {
                    val matched = if (prevKey != null) items.firstOrNull { it.key == prevKey } else null
                    val anchor = matched ?: items.first()
                    val deltaPx = if (matched != null) (prevOffset - matched.offset).toFloat() else 0f
                    Triple(anchor.key, anchor.offset, deltaPx)
                }
            }
        )
    }
    return state
}

@Composable
fun rememberKineticGridScrollState(
    gridState: LazyStaggeredGridState,
    animationsEnabled: Boolean
): KineticScrollState {
    val state = remember { KineticScrollState() }
    LaunchedEffect(gridState, animationsEnabled) {
        if (!animationsEnabled) {
            state.reset()
            return@LaunchedEffect
        }
        runKineticScrollIntegrator(
            state = state,
            activeProvider = { gridState.isScrollInProgress },
            trackScroll = { prevKey, prevOffset ->
                val items = gridState.layoutInfo.visibleItemsInfo
                if (items.isEmpty()) {
                    Triple(null, 0, 0f)
                } else {
                    val matched = if (prevKey != null) items.firstOrNull { it.key == prevKey } else null
                    val anchor = matched ?: items.first()
                    val deltaPx = if (matched != null) (prevOffset - matched.offset.y).toFloat() else 0f
                    Triple(anchor.key, anchor.offset.y, deltaPx)
                }
            }
        )
    }
    return state
}

@Composable
fun rememberKineticLazyGridScrollState(
    gridState: LazyGridState,
    animationsEnabled: Boolean
): KineticScrollState {
    val state = remember { KineticScrollState() }
    LaunchedEffect(gridState, animationsEnabled) {
        if (!animationsEnabled) {
            state.reset()
            return@LaunchedEffect
        }
        runKineticScrollIntegrator(
            state = state,
            activeProvider = { gridState.isScrollInProgress },
            trackScroll = { prevKey, prevOffset ->
                val items = gridState.layoutInfo.visibleItemsInfo
                if (items.isEmpty()) {
                    Triple(null, 0, 0f)
                } else {
                    val matched = if (prevKey != null) items.firstOrNull { it.key == prevKey } else null
                    val anchor = matched ?: items.first()
                    val deltaPx = if (matched != null) (prevOffset - matched.offset.y).toFloat() else 0f
                    Triple(anchor.key, anchor.offset.y, deltaPx)
                }
            }
        )
    }
    return state
}

private fun KineticScrollState.reset() {
    tiltDeg = 0f
    scrollDirection = 1
    isScrolling = 0f
    clockNanos = 0L
    latestFrameNanos = 0L
}

private suspend fun runKineticScrollIntegrator(
    state: KineticScrollState,
    activeProvider: () -> Boolean,
    trackScroll: (prevKey: Any?, prevOffset: Int) -> Triple<Any?, Int, Float>
) {
    var prevNanos = 0L
    var prevKey: Any? = null
    var prevOffset = 0
    var filteredVelPx = 0f
    var tiltPos = 0f
    var tiltVel = 0f
    var lastActivityNanos = 0L

    while (currentCoroutineContext().isActive) {
        val frameNanos = androidx.compose.runtime.withFrameNanos { it }
        val dt = if (prevNanos == 0L) 0.008f else ((frameNanos - prevNanos) / 1_000_000_000f).coerceIn(0.001f, 0.032f)
        prevNanos = frameNanos
        state.latestFrameNanos = frameNanos

        val scrollingNow = activeProvider()
        val (nextKey, nextOffset, deltaPx) = trackScroll(prevKey, prevOffset)
        prevKey = nextKey
        prevOffset = nextOffset

        val rawVelPx = if (dt > 0f) deltaPx / dt else 0f

        if (rawVelPx > 25f) state.scrollDirection = 1
        else if (rawVelPx < -25f) state.scrollDirection = -1

        val isAccelerating = abs(rawVelPx) >= abs(filteredVelPx)
        val velRate = if (isAccelerating) 24f else 10f
        val alpha = 1f - exp(-dt * velRate)
        filteredVelPx += (rawVelPx - filteredVelPx) * alpha
        if (!scrollingNow && abs(rawVelPx) < 5f) {
            filteredVelPx *= exp(-dt * 12f)
        }

        val speedSat = filteredVelPx / (2100f + abs(filteredVelPx))
        val targetTilt = -(speedSat * 2.3f).coerceIn(-2.3f, 2.3f)

        val omega = 21f
        val zeta = 0.70f
        val accel = (targetTilt - tiltPos) * (omega * omega) - 2f * zeta * omega * tiltVel
        tiltVel += accel * dt
        tiltPos = (tiltPos + tiltVel * dt).coerceIn(-2.8f, 2.8f)

        if (scrollingNow || abs(tiltPos) > 0.01f || abs(tiltVel) > 0.04f) {
            lastActivityNanos = frameNanos
        }

        state.tiltDeg = if (abs(tiltPos) < 0.01f && !scrollingNow) 0f else tiltPos
        state.isScrolling = if (scrollingNow) 1f else 0f

        if (lastActivityNanos != 0L) {
            state.clockNanos = frameNanos
        }
        if (lastActivityNanos == 0L || frameNanos - lastActivityNanos >= 360_000_000L) {
            snapshotFlow {
                activeProvider() || trackScroll(prevKey, prevOffset).let { (key, offset) ->
                    key != prevKey || offset != prevOffset
                }
            }.first { it }
            prevNanos = 0L
            lastActivityNanos = 0L
        }
    }
}

/**
 * Pure GPU-composited scroll entry glide, scale settle, and velocity-driven kinetic pitch for feed
 * cards, implemented as a zero-allocation Modifier.Node using a single shared frame clock.
 */
fun Modifier.kineticScrollCard(
    key: Any,
    kineticState: KineticScrollState,
    lane: Int = 0,
    animationsEnabled: Boolean = true
): Modifier = if (!animationsEnabled) {
    this
} else {
    this then KineticScrollCardElement(
        key = key,
        kineticState = kineticState,
        lane = lane
    )
}

private data class KineticScrollCardElement(
    val key: Any,
    val kineticState: KineticScrollState,
    val lane: Int
) : ModifierNodeElement<KineticScrollCardNode>() {
    override fun create(): KineticScrollCardNode = KineticScrollCardNode(key, kineticState, lane)

    override fun update(node: KineticScrollCardNode) {
        node.updateParams(key, kineticState, lane)
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "kineticScrollCard"
        properties["key"] = key
        properties["lane"] = lane
    }
}

private class KineticScrollCardNode(
    private var key: Any,
    private var kineticState: KineticScrollState,
    private var lane: Int
) : Modifier.Node(), LayoutModifierNode {

    private var startNanos: Long = 0L
    private var direction: Int = 1

    override fun onAttach() {
        captureEntryMotion()
    }

    fun updateParams(key: Any, kineticState: KineticScrollState, lane: Int) {
        val keyChanged = this.key != key || this.kineticState !== kineticState
        this.key = key
        this.kineticState = kineticState
        this.lane = lane
        if (keyChanged) {
            captureEntryMotion()
        }
    }

    private fun captureEntryMotion() {
        val scrollingAtEntry = kineticState.isScrolling > 0.5f
        startNanos = if (scrollingAtEntry && kineticState.latestFrameNanos > 0L) {
            kineticState.latestFrameNanos
        } else {
            0L
        }
        direction = kineticState.scrollDirection
    }

    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints
    ): MeasureResult {
        val placeable = measurable.measure(constraints)
        val densityValue = requireDensity().density
        val entrySlidePx = 13.dp.value * densityValue * (if (lane % 2 == 0) 0.92f else 1.12f)

        return layout(placeable.width, placeable.height) {
            placeable.placeWithLayer(0, 0) {
                if (startNanos > 0L) {
                    val now = kineticState.clockNanos
                    val elapsedSec = if (now > startNanos) {
                        (now - startNanos) / 1_000_000_000f
                    } else {
                        0f
                    }
                    val progress = (elapsedSec / 0.24f).coerceIn(0f, 1f)
                    if (progress < 0.999f) {
                        val inv = 1f - progress
                        val eased = 1f - inv * inv * inv
                        val remaining = 1f - eased
                        // Keep text high-contrast (>= 0.96 alpha) to prevent eye fatigue during rapid flings.
                        alpha = 0.96f + 0.04f * eased
                        val scale = 0.94f + 0.06f * eased
                        scaleX = scale
                        scaleY = scale
                        translationY = direction * remaining * entrySlidePx
                    } else {
                        startNanos = 0L
                    }
                }
                val tilt = kineticState.tiltDeg
                if (abs(tilt) > 0.01f) {
                    rotationX = tilt
                    cameraDistance = 20f * densityValue
                }
            }
        }
    }
}
