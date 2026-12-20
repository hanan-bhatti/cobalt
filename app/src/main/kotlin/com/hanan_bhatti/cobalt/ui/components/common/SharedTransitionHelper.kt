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

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import com.hanan_bhatti.cobalt.core.performance.MotionTier

object TransitionCoordinator {
    private var navigationMotion by mutableStateOf(NavigationMotion())

    // The set of item IDs that are fully visible in the Home viewport
    var homeVisibleItemIds by mutableStateOf<Set<String>>(emptySet())

    // Lazy provider evaluated only on navigation transitions so scrolling never allocates Sets
    var homeVisibleItemIdsProvider: (() -> Set<String>)? = null

    // Callback to scroll a half-visible item on Home into full view
    var requestScrollHalfVisibleHomeItem: (() -> Unit)? = null

    // Lightweight ring-buffered cache key handoff so DetailScreen's AsyncImage draws the
    // exact card thumbnail on frame 0 without a blank flash while full-res decodes.
    private val recentThumbCacheKeys = object : LinkedHashMap<String, String>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean = size > 48
    }

    fun registerThumbCacheKey(itemId: String, cacheKey: String) {
        synchronized(recentThumbCacheKeys) {
            recentThumbCacheKeys[itemId] = cacheKey
        }
    }

    fun getThumbCacheKey(itemId: String): String? = synchronized(recentThumbCacheKeys) {
        recentThumbCacheKeys[itemId]
    }

    // Transient tap-origin TransformOrigin pivots so opening a mention card / link in DetailScreen
    // expands from the exact tapped origin and collapses back to it on back navigation.
    private val pendingOriginPivotByItemId = object : LinkedHashMap<String, TransformOrigin>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, TransformOrigin>?): Boolean = size > 24
    }
    private val originPivotByNavEntryId = object : LinkedHashMap<String, TransformOrigin>(24, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, TransformOrigin>?): Boolean = size > 24
    }

    fun recordOriginFromLayoutCoordinates(
        targetItemId: String,
        coords: LayoutCoordinates?,
        localOffset: Offset? = null
    ) {
        val attached = coords?.takeIf { it.isAttached } ?: return
        var root = attached
        while (root.parentLayoutCoordinates != null) {
            root = root.parentLayoutCoordinates!!
        }
        val rootW = root.size.width.toFloat().coerceAtLeast(1f)
        val rootH = root.size.height.toFloat().coerceAtLeast(1f)
        val rootPoint = if (localOffset != null) {
            attached.localToRoot(localOffset)
        } else {
            attached.boundsInRoot().center
        }
        val px = (rootPoint.x / rootW).coerceIn(0.06f, 0.94f)
        val py = (rootPoint.y / rootH).coerceIn(0.06f, 0.94f)
        synchronized(pendingOriginPivotByItemId) {
            pendingOriginPivotByItemId[targetItemId] = TransformOrigin(px, py)
        }
    }

    fun resolveOriginForEnter(entryId: String, itemId: String?): TransformOrigin? {
        synchronized(originPivotByNavEntryId) {
            originPivotByNavEntryId[entryId]?.let { return it }
        }
        if (itemId.isNullOrBlank()) return null
        val pending = synchronized(pendingOriginPivotByItemId) {
            pendingOriginPivotByItemId.remove(itemId)
        } ?: return null
        synchronized(originPivotByNavEntryId) {
            originPivotByNavEntryId[entryId] = pending
        }
        return pending
    }

    fun peekOriginForExit(entryId: String): TransformOrigin? = synchronized(originPivotByNavEntryId) {
        originPivotByNavEntryId[entryId]
    }

    @Volatile
    private var lastInlineTapPivot: TransformOrigin? = null

    fun recordInlineTapFromLayoutCoordinates(coords: LayoutCoordinates?, localOffset: Offset) {
        val attached = coords?.takeIf { it.isAttached } ?: return
        var root = attached
        while (root.parentLayoutCoordinates != null) {
            root = root.parentLayoutCoordinates!!
        }
        val rootW = root.size.width.toFloat().coerceAtLeast(1f)
        val rootH = root.size.height.toFloat().coerceAtLeast(1f)
        val rootPoint = attached.localToRoot(localOffset)
        lastInlineTapPivot = TransformOrigin(
            pivotFractionX = (rootPoint.x / rootW).coerceIn(0.06f, 0.94f),
            pivotFractionY = (rootPoint.y / rootH).coerceIn(0.06f, 0.94f)
        )
    }

    fun promoteLastInlineTapOrigin(targetItemId: String) {
        val tap = lastInlineTapPivot ?: return
        lastInlineTapPivot = null
        synchronized(pendingOriginPivotByItemId) {
            pendingOriginPivotByItemId[targetItemId] = tap
        }
    }

    fun updateNavigation(route: String, itemId: String?) {
        navigationMotion = navigationMotion.moveTo(route, itemId)
    }

    fun isHomeHubTransition(): Boolean = navigationMotion.isHomeHubTransition()

    fun isDetailTransitionFor(itemId: String): Boolean = navigationMotion.isDetailTransitionFor(itemId)
}

/**
 * Container spatial spring tuned for card -> detail morphing (interruptible for predictive back).
 */
@OptIn(ExperimentalSharedTransitionApi::class)
val AppleSpringBoundsTransform = BoundsTransform { _, _ ->
    spring(
        dampingRatio = 0.88f,
        stiffness = 380f,
        visibilityThreshold = Rect.VisibilityThreshold
    )
}

/**
 * Slightly brisker spatial spring for hero visual anchors (images, posters, titles) so the
 * eye anchor leads the container transform and settles crisply on its target slot.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
val HeroAnchorBoundsTransform = BoundsTransform { _, _ ->
    spring(
        dampingRatio = 0.85f,
        stiffness = 440f,
        visibilityThreshold = Rect.VisibilityThreshold
    )
}

@OptIn(ExperimentalSharedTransitionApi::class)
private val BalancedBoundsTransform = BoundsTransform { _, _ ->
    spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 480f,
        visibilityThreshold = Rect.VisibilityThreshold
    )
}

val PhysicsSpringBoundsTransform = AppleSpringBoundsTransform

@OptIn(ExperimentalSharedTransitionApi::class)
fun Modifier.maybeSharedElement(
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
    key: Any,
    boundsTransform: BoundsTransform = HeroAnchorBoundsTransform,
    clipShape: Shape? = null,
    zIndexInOverlay: Float = 2f,
    enabled: Boolean = true
): Modifier = composed {
    val profile = LocalPerformanceProfile.current
    if (enabled && profile.allowSharedBounds && sharedTransitionScope != null && animatedVisibilityScope != null) {
        val resolvedTransform = if (profile.motionTier == MotionTier.BALANCED) BalancedBoundsTransform else boundsTransform
        with(sharedTransitionScope) {
            val clip = if (clipShape != null) OverlayClip(clipShape) else null
            if (clip != null) {
                this@composed.sharedElement(
                    sharedContentState = rememberSharedContentState(key = key),
                    animatedVisibilityScope = animatedVisibilityScope,
                    boundsTransform = resolvedTransform,
                    clipInOverlayDuringTransition = clip,
                    zIndexInOverlay = zIndexInOverlay
                )
            } else {
                this@composed.sharedElement(
                    sharedContentState = rememberSharedContentState(key = key),
                    animatedVisibilityScope = animatedVisibilityScope,
                    boundsTransform = resolvedTransform,
                    zIndexInOverlay = zIndexInOverlay
                )
            }
        }
    } else {
        this
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
fun Modifier.maybeSharedBounds(
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
    key: Any,
    boundsTransform: BoundsTransform = AppleSpringBoundsTransform,
    clipShape: Shape? = null,
    zIndexInOverlay: Float = 1f,
    resizeMode: SharedTransitionScope.ResizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
    enter: EnterTransition = fadeIn(
        animationSpec = tween(
            durationMillis = 190,
            easing = FastOutSlowInEasing
        )
    ),
    exit: ExitTransition = fadeOut(
        animationSpec = tween(
            durationMillis = 140,
            easing = LinearEasing
        )
    ),
    enabled: Boolean = true
): Modifier = composed {
    val profile = LocalPerformanceProfile.current
    if (enabled && profile.allowSharedBounds && sharedTransitionScope != null && animatedVisibilityScope != null) {
        val resolvedTransform = if (profile.motionTier == MotionTier.BALANCED) BalancedBoundsTransform else boundsTransform
        with(sharedTransitionScope) {
            val clip = if (clipShape != null) OverlayClip(clipShape) else null
            if (clip != null) {
                this@composed.sharedBounds(
                    sharedContentState = rememberSharedContentState(key = key),
                    animatedVisibilityScope = animatedVisibilityScope,
                    boundsTransform = resolvedTransform,
                    clipInOverlayDuringTransition = clip,
                    enter = enter,
                    exit = exit,
                    resizeMode = resizeMode,
                    zIndexInOverlay = zIndexInOverlay
                )
            } else {
                this@composed.sharedBounds(
                    sharedContentState = rememberSharedContentState(key = key),
                    animatedVisibilityScope = animatedVisibilityScope,
                    boundsTransform = resolvedTransform,
                    enter = enter,
                    exit = exit,
                    resizeMode = resizeMode,
                    zIndexInOverlay = zIndexInOverlay
                )
            }
        }
    } else {
        this
    }
}

/**
 * Shared visual eye-anchor modifier for images, posters, and backdrops.
 * Uses [SharedTransitionScope.ResizeMode.scaleToBounds] with [ContentScale.Crop] so media
 * glides between different card/detail aspect ratios without squishing or frame-by-frame reflow,
 * while riding above the morphing card container ([zIndexInOverlay] = 2.5f > 1f).
 */
@OptIn(ExperimentalSharedTransitionApi::class)
fun Modifier.maybeSharedHeroAnchor(
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
    key: Any,
    clipShape: Shape = RectangleShape,
    contentScale: ContentScale = ContentScale.Crop,
    alignment: Alignment = Alignment.Center,
    zIndexInOverlay: Float = 2.5f,
    enabled: Boolean = true
): Modifier = if (!enabled || sharedTransitionScope == null || animatedVisibilityScope == null) this else maybeSharedBounds(
    sharedTransitionScope = sharedTransitionScope,
    animatedVisibilityScope = animatedVisibilityScope,
    key = key,
    boundsTransform = HeroAnchorBoundsTransform,
    clipShape = clipShape,
    zIndexInOverlay = zIndexInOverlay,
    resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(contentScale, alignment),
    enter = fadeIn(animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing)),
    exit = fadeOut(animationSpec = tween(durationMillis = 130, easing = LinearEasing))
)

/**
 * Shared title eye-anchor modifier using width-matched graphical scaling so headlines scale
 * fluidly between card typography and detail typography without line-wrap reflow jitter.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
fun Modifier.maybeSharedTitleAnchor(
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
    key: Any,
    zIndexInOverlay: Float = 2.2f,
    enabled: Boolean = true
): Modifier = if (!enabled || sharedTransitionScope == null || animatedVisibilityScope == null) this else maybeSharedBounds(
    sharedTransitionScope = sharedTransitionScope,
    animatedVisibilityScope = animatedVisibilityScope,
    key = key,
    boundsTransform = HeroAnchorBoundsTransform,
    clipShape = RectangleShape,
    zIndexInOverlay = zIndexInOverlay,
    resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(ContentScale.FillWidth, Alignment.TopStart),
    enter = fadeIn(animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing)),
    exit = fadeOut(animationSpec = tween(durationMillis = 120, easing = LinearEasing))
)

/**
 * Locks child measurement to its final lookahead size during an active shared bounds transition
 * so body copy, chips, and sections inside an expanding card never reflow frame-by-frame.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
fun Modifier.maybeSkipToLookaheadSize(
    sharedTransitionScope: SharedTransitionScope?,
    enabled: Boolean = true
): Modifier = if (!enabled || sharedTransitionScope == null) this else composed {
    val allowShared = LocalPerformanceProfile.current.allowSharedBounds
    if (allowShared) {
        with(sharedTransitionScope) {
            this@composed.skipToLookaheadSize()
        }
    } else {
        this
    }
}

/**
 * Keeps floating chrome (top action pills, bottom edit bar, scroll pill) in the
 * [SharedTransitionScope] overlay strictly above the expanding card container and anchors
 * ([zIndexInOverlay] = 4f), preventing mid-transition occlusion and end-of-animation popping.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
fun Modifier.maybeOverlayChrome(
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
    enter: EnterTransition,
    exit: ExitTransition,
    zIndexInOverlay: Float = 4f,
    enabled: Boolean = true
): Modifier = composed {
    val profile = LocalPerformanceProfile.current
    if (!enabled || profile.motionTier == MotionTier.MINIMAL) return@composed this
    val withOverlay = if (profile.allowSharedBounds && sharedTransitionScope != null) {
        with(sharedTransitionScope) {
            this@composed.renderInSharedTransitionScopeOverlay(
                zIndexInOverlay = zIndexInOverlay
            )
        }
    } else {
        this@composed
    }
    if (animatedVisibilityScope != null) {
        with(animatedVisibilityScope) {
            withOverlay.animateEnterExit(
                enter = enter,
                exit = exit
            )
        }
    } else {
        withOverlay
    }
}

private fun safeViewportScrollDelta(
    itemStart: Int,
    itemSize: Int,
    viewportStart: Int,
    viewportEnd: Int,
    beforePad: Int,
    afterPad: Int
): Float {
    val safeTop = viewportStart + beforePad
    val safeBottom = viewportEnd - afterPad
    if (safeBottom <= safeTop) return 0f
    return when {
        itemStart < safeTop -> (itemStart - safeTop).toFloat()
        itemStart + itemSize > safeBottom -> (itemStart + itemSize - safeBottom).toFloat()
        else -> 0f
    }
}

/**
 * Snaps a partially occluded item cleanly inside the safe viewport using instant [scrollBy]
 * (0ms tap delay, zero per-frame scroll overhead) so shared-element return transitions never clip.
 */
suspend fun snapItemIntoSafeViewport(
    state: androidx.compose.foundation.lazy.LazyListState,
    key: Any
) {
    val layout = state.layoutInfo
    val info = layout.visibleItemsInfo.firstOrNull { it.key == key } ?: return
    val delta = safeViewportScrollDelta(
        itemStart = info.offset,
        itemSize = info.size,
        viewportStart = layout.viewportStartOffset,
        viewportEnd = layout.viewportEndOffset,
        beforePad = layout.beforeContentPadding,
        afterPad = layout.afterContentPadding
    )
    if (kotlin.math.abs(delta) > 1f) {
        state.scroll { scrollBy(delta) }
    }
}

suspend fun snapItemIntoSafeViewport(
    state: androidx.compose.foundation.lazy.grid.LazyGridState,
    key: Any
) {
    val layout = state.layoutInfo
    val info = layout.visibleItemsInfo.firstOrNull { it.key == key } ?: return
    val delta = safeViewportScrollDelta(
        itemStart = info.offset.y,
        itemSize = info.size.height,
        viewportStart = layout.viewportStartOffset,
        viewportEnd = layout.viewportEndOffset,
        beforePad = layout.beforeContentPadding,
        afterPad = layout.afterContentPadding
    )
    if (kotlin.math.abs(delta) > 1f) {
        state.scroll { scrollBy(delta) }
    }
}

suspend fun snapItemIntoSafeViewport(
    state: androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState,
    key: Any
) {
    val layout = state.layoutInfo
    val info = layout.visibleItemsInfo.firstOrNull { it.key == key } ?: return
    val delta = safeViewportScrollDelta(
        itemStart = info.offset.y,
        itemSize = info.size.height,
        viewportStart = layout.viewportStartOffset,
        viewportEnd = layout.viewportEndOffset,
        beforePad = layout.beforeContentPadding,
        afterPad = layout.afterContentPadding
    )
    if (kotlin.math.abs(delta) > 1f) {
        state.scroll { scrollBy(delta) }
    }
}
