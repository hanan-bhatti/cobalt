package com.example.ui.components

import androidx.compose.ui.res.stringResource
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.gestures.stopScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
import com.example.R
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import kotlin.math.roundToInt
import kotlin.math.abs

/** Universal position and direct-manipulation contract for the floating scrollbar. */
interface ScrollAdapter {
    fun beginScrub() {}
    fun endScrub() {}
    suspend fun stopScroll() {}
    val scrollFraction: Float
    val isScrolling: Boolean
    val isScrollable: Boolean
    suspend fun scrollToFraction(fraction: Float)
    suspend fun scrollToTop()
    suspend fun scrollToBottom()
}

/** Item coordinates stay fixed as differently sized cards enter the viewport. */
internal fun lazyScrollFraction(total: Int, first: Int, offset: Int, firstPixels: Int,
    lanes: Int, canScrollBackward: Boolean, canScrollForward: Boolean): Float {
    if (total <= 0 || !canScrollBackward) return 0f
    if (!canScrollForward) return 1f
    val position = first + offset.coerceAtLeast(0).toFloat() / firstPixels.coerceAtLeast(1) * lanes.coerceAtLeast(1)
    return (position / total).coerceIn(0f, 1f)
}

/** Freeze the target coordinate system for the duration of a gesture. */
internal data class LazyScrubGeometry(val total: Int, val lanes: Int, val averagePixels: Int) {
    fun target(fraction: Float): Pair<Int, Int> {
        if (total <= 0) return 0 to 0
        val progress = if (fraction.isFinite()) fraction.coerceIn(0f, 1f) else 0f
        if (progress == 1f) return total - 1 to 0
        val columns = lanes.coerceAtLeast(1)
        val position = progress * ((total + columns - 1) / columns)
        val row = position.toInt()
        return (row * columns).coerceIn(0, total - 1) to
            ((position - row) * averagePixels.coerceAtLeast(1)).roundToInt()
    }
}

private data class LazyScrollSnapshot(val geometry: LazyScrubGeometry, val first: Int,
    val offset: Int, val firstPixels: Int, val remainingPixels: Int,
    val fractionLanes: Int)

internal suspend fun lazyScrollToEnd(last: Int, seek: suspend (Int) -> Unit,
    canScrollForward: () -> Boolean, remainingPixels: () -> Int, move: suspend (Float) -> Float) {
    if (last < 0) return
    seek(last)
    // A final item can be much taller than the viewport. Its top is not the
    // document's bottom; include its entire measured extent and content padding.
    repeat(3) {
        if (!canScrollForward()) return
        if (move(remainingPixels().coerceAtLeast(1).toFloat()) == 0f) return
    }
}

internal suspend fun LazyListState.scrollToAbsoluteEnd(animate: Boolean = false) {
    lazyScrollToEnd(layoutInfo.totalItemsCount - 1,
        seek = { if (animate) animateScrollToItem(it) else scrollToItem(it) },
        canScrollForward = { canScrollForward },
        remainingPixels = {
            val info = layoutInfo
            ((info.visibleItemsInfo.maxOfOrNull { it.offset + it.size } ?: info.viewportEndOffset) +
                info.afterContentPadding - info.viewportEndOffset).coerceAtLeast(1)
        },
        move = { scrollBy(it) })
}

private class LazyContainerScrollAdapter(
    private val snapshot: () -> LazyScrollSnapshot,
    private val scrolling: () -> Boolean,
    private val backward: () -> Boolean,
    private val forward: () -> Boolean,
    private val stop: suspend () -> Unit,
    private val seek: suspend (Int, Int) -> Unit,
    private val animate: suspend (Int) -> Unit,
    private val move: suspend (Float) -> Float
) : ScrollAdapter {
    private var scrub: LazyScrubGeometry? = null
    override fun beginScrub() { scrub = snapshot().geometry }
    override fun endScrub() { scrub = null }
    override suspend fun stopScroll() = stop()
    override val scrollFraction: Float get() {
        val info = snapshot()
        return lazyScrollFraction(info.geometry.total, info.first, info.offset, info.firstPixels,
            info.fractionLanes, backward(), forward())
    }
    override val isScrolling: Boolean get() = scrolling()
    override val isScrollable: Boolean get() = backward() || forward()
    override suspend fun scrollToFraction(fraction: Float) {
        val progress = if (fraction.isFinite()) fraction.coerceIn(0f, 1f) else 0f
        if (progress == 1f) bottom(false)
        else {
            val geometry = scrub ?: snapshot().geometry
            val (requestedIndex, estimatedOffset) = geometry.target(progress)
            val index = requestedIndex.coerceAtMost((snapshot().geometry.total - 1).coerceAtLeast(0))
            // First measure the requested card/row, then apply its own height.
            // Using a viewport average here makes the thumb snap on release as
            // soon as it meets a taller or shorter card.
            seek(index, 0)
            val measured = snapshot()
            if (measured.first == index && estimatedOffset > 0) {
                val within = estimatedOffset.toDouble() / geometry.averagePixels.coerceAtLeast(1)
                seek(index, (within * measured.firstPixels).roundToInt())
            }
        }
    }
    override suspend fun scrollToTop() { if (snapshot().geometry.total > 0) animate(0) }
    override suspend fun scrollToBottom() = bottom(true)
    private suspend fun bottom(animated: Boolean) {
        lazyScrollToEnd(snapshot().geometry.total - 1,
            seek = { if (animated) animate(it) else seek(it, 0) },
            canScrollForward = forward, remainingPixels = { snapshot().remainingPixels }, move = move)
    }
}

@Composable
fun rememberLazyListScrollAdapter(state: LazyListState): ScrollAdapter = remember(state) {
    LazyContainerScrollAdapter(
        snapshot = {
            val info = state.layoutInfo
            val items = info.visibleItemsInfo
            val first = items.firstOrNull { it.index == state.firstVisibleItemIndex }
            LazyScrollSnapshot(
                LazyScrubGeometry(info.totalItemsCount, 1,
                    if (items.isEmpty()) 100 else items.sumOf { it.size }.div(items.size) + info.mainAxisItemSpacing),
                state.firstVisibleItemIndex, state.firstVisibleItemScrollOffset,
                (first?.size ?: 1) + info.mainAxisItemSpacing,
                (items.maxOfOrNull { it.offset + it.size } ?: info.viewportEndOffset) +
                    info.afterContentPadding - info.viewportEndOffset,
                fractionLanes = 1)
        },
        scrolling = { state.isScrollInProgress }, backward = { state.canScrollBackward }, forward = { state.canScrollForward },
        stop = { state.stopScroll(MutatePriority.UserInput) },
        seek = { index, offset -> state.scrollToItem(index, offset) },
        animate = { state.animateScrollToItem(it) }, move = { state.scrollBy(it) })
}

@Composable
fun rememberLazyGridScrollAdapter(state: LazyGridState): ScrollAdapter = remember(state) {
    var lanes = 1
    var width = 0
    LazyContainerScrollAdapter(
        snapshot = {
            val info = state.layoutInfo
            if (width != info.viewportSize.width) { width = info.viewportSize.width; lanes = 1 }
            val items = info.visibleItemsInfo
            lanes = maxOf(lanes, items.maxOfOrNull { it.column + 1 } ?: 1)
            val first = items.firstOrNull { it.index == state.firstVisibleItemIndex }
            val firstRowHeight = first?.let { selected ->
                items.filter { it.row == selected.row }.maxOfOrNull { it.size.height }
            }
            LazyScrollSnapshot(
                LazyScrubGeometry(info.totalItemsCount, lanes,
                    if (items.isEmpty()) 180 else items.sumOf { it.size.height }.div(items.size) + info.mainAxisItemSpacing),
                state.firstVisibleItemIndex, state.firstVisibleItemScrollOffset,
                (firstRowHeight ?: 1) + info.mainAxisItemSpacing,
                (items.maxOfOrNull { it.offset.y + it.size.height } ?: info.viewportEndOffset) +
                    info.afterContentPadding - info.viewportEndOffset,
                fractionLanes = lanes)
        },
        scrolling = { state.isScrollInProgress }, backward = { state.canScrollBackward }, forward = { state.canScrollForward },
        stop = { state.stopScroll(MutatePriority.UserInput) },
        seek = { index, offset -> state.scrollToItem(index, offset) },
        animate = { state.animateScrollToItem(it) }, move = { state.scrollBy(it) })
}

@Composable
fun rememberLazyStaggeredGridScrollAdapter(state: LazyStaggeredGridState): ScrollAdapter = remember(state) {
    LazyContainerScrollAdapter(
        snapshot = {
            val info = state.layoutInfo
            val items = info.visibleItemsInfo
            val lanes = maxOf(2, (items.maxOfOrNull { it.lane } ?: 0) + 1)
            val first = items.firstOrNull { it.index == state.firstVisibleItemIndex }
            LazyScrollSnapshot(
                LazyScrubGeometry(info.totalItemsCount, lanes,
                    if (items.isEmpty()) 180 else items.sumOf { it.size.height }.div(items.size) + info.mainAxisItemSpacing),
                state.firstVisibleItemIndex, state.firstVisibleItemScrollOffset,
                (first?.size?.height ?: 1) + info.mainAxisItemSpacing,
                (items.maxOfOrNull { it.offset.y + it.size.height } ?: info.viewportEndOffset) +
                    info.afterContentPadding - info.viewportEndOffset,
                fractionLanes = 1)
        },
        scrolling = { state.isScrollInProgress }, backward = { state.canScrollBackward }, forward = { state.canScrollForward },
        stop = { state.stopScroll(MutatePriority.UserInput) },
        seek = { index, offset -> state.scrollToItem(index, offset) },
        animate = { state.animateScrollToItem(it) }, move = { state.scrollBy(it) })
}

@Composable
fun rememberScrollStateAdapter(state: ScrollState): ScrollAdapter = remember(state) {
    object : ScrollAdapter {
        private var scrubMaximum: Int? = null
        override fun beginScrub() { scrubMaximum = state.maxValue }
        override fun endScrub() { scrubMaximum = null }
        override suspend fun stopScroll() { state.stopScroll(MutatePriority.UserInput) }
        override val scrollFraction: Float get() =
            if (state.maxValue > 0) (state.value.toFloat() / state.maxValue).coerceIn(0f, 1f) else 0f
        override val isScrolling: Boolean get() = state.isScrollInProgress
        override val isScrollable: Boolean get() = state.maxValue > 0
        override suspend fun scrollToFraction(fraction: Float) {
            val progress = if (fraction.isFinite()) fraction.coerceIn(0f, 1f) else 0f
            state.scrollTo((progress * if (progress == 1f) state.maxValue else scrubMaximum ?: state.maxValue).roundToInt())
        }
        override suspend fun scrollToTop() { state.animateScrollTo(0) }
        override suspend fun scrollToBottom() { state.animateScrollTo(state.maxValue) }
    }
}

/**
 * Animated tactile glassmorphic floating pill scrollbar with drag-scrubbing and top/bottom jump buttons.
 * Uses frame-paced 60fps/120fps display refresh synchronization matching the native editor logic.
 */
@Composable
fun FloatingScrollPill(
    adapter: ScrollAdapter,
    localHazeState: HazeState? = null,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    useBlur: Boolean = true,
    blurRadius: Int = 25,
    blurOpacity: Float = 0.55f,
    topPadding: Dp = 80.dp,
    bottomPadding: Dp = 100.dp
) {
    val scrollable by remember(adapter) { derivedStateOf { adapter.isScrollable } }
    if (!enabled || !scrollable) return

    val coroutineScope = rememberCoroutineScope()
    var isDragging by remember { mutableStateOf(false) }
    var pointerDown by remember { mutableStateOf(false) }
    var isVisible by remember { mutableStateOf(false) }
    var hideJob by remember { mutableStateOf<Job?>(null) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var scrubTargetFraction by remember { mutableFloatStateOf(0f) }
    var scrubStartFraction by remember { mutableFloatStateOf(0f) }
    var scrubEpoch by remember { mutableLongStateOf(0) }

    LaunchedEffect(adapter.isScrolling, isDragging) {
        if (adapter.isScrolling || isDragging) {
            hideJob?.cancel()
            isVisible = true
        } else if (isVisible) {
            hideJob?.cancel()
            hideJob = launch {
                delay(1500)
                isVisible = false
            }
        }
    }

    // Frame-paced scrubbing loop matching the native editor: continuously syncs with display refresh
    LaunchedEffect(adapter, scrubEpoch, isDragging) {
        if (isDragging) {
            val epoch = scrubEpoch
            var applied = scrubStartFraction
            try {
                adapter.stopScroll()
                while (isActive && epoch == scrubEpoch) {
                    withFrameNanos { }
                    val latest = scrubTargetFraction
                    if (latest != applied) {
                        adapter.scrollToFraction(latest)
                        applied = latest
                    }
                    if (!pointerDown && scrubTargetFraction == applied) {
                        // Keep the thumb at the finger's last position until the
                        // final viewport has been applied, including a fast lift.
                        withFrameNanos { }
                        break
                    }
                }
            } finally {
                if (epoch == scrubEpoch) {
                    adapter.endScrub()
                    isDragging = false
                }
            }
        }
    }
    DisposableEffect(adapter) { onDispose { adapter.endScrub() } }

    val alpha by animateFloatAsState(
        targetValue = if (isVisible || isDragging) 1f else 0f,
        animationSpec = tween(durationMillis = 280),
        label = "floating_pill_alpha"
    )

    if (alpha <= 0.005f) return

    val pillHeight = 76.dp
    val pillWidth = 36.dp
    val isDark = com.example.ui.theme.LocalIsDarkTheme.current

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { this.alpha = alpha }
    ) {
        val density = LocalDensity.current
        val availableTrackHeight = maxHeight - topPadding - bottomPadding - pillHeight
        val trackHeightPx = with(density) { availableTrackHeight.coerceAtLeast(0.dp).toPx() }
        val topPaddingPx = with(density) { topPadding.toPx() }
        val pillHeightPx = with(density) { pillHeight.toPx() }
        val arrowHeightPx = with(density) { 24.dp.toPx() }

        // Only the pill receives touches. A screen-sized input box prevents
        // sibling scrollables from receiving swipes, even without consuming them.
        Box(Modifier
            .align(Alignment.TopEnd)
            .offset {
                val fraction = if (isDragging) dragFraction else adapter.scrollFraction
                IntOffset(0, topPaddingPx.roundToInt() + (trackHeightPx * fraction).roundToInt())
            }
            .width(48.dp)
            .height(pillHeight)
            .pointerInput(adapter, trackHeightPx, topPaddingPx) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val initialFraction = if (isDragging) dragFraction else adapter.scrollFraction
                down.consume()
                adapter.beginScrub()
                scrubEpoch++
                pointerDown = true
                isDragging = true
                dragFraction = initialFraction
                scrubTargetFraction = initialFraction
                scrubStartFraction = initialFraction
                var moved = false
                var released = false
                var distance = 0f
                try {
                    while (true) {
                        val change = awaitPointerEvent(PointerEventPass.Initial).changes
                            .firstOrNull { it.id == down.id } ?: break
                        // Both positions use the current local coordinates, so
                        // their delta stays valid while the pill follows the finger.
                        distance += change.position.y - change.previousPosition.y
                        moved = moved || abs(distance) > viewConfiguration.touchSlop
                        if (moved && trackHeightPx > 0) {
                            dragFraction = (initialFraction + distance / trackHeightPx).coerceIn(0f, 1f)
                            scrubTargetFraction = dragFraction
                        }
                        change.consume()
                        if (!change.pressed) { released = true; break }
                    }
                } finally { pointerDown = false }
                if (released && !moved) {
                    val within = down.position.y
                    val clickEpoch = scrubEpoch
                    if (within < arrowHeightPx || within > pillHeightPx - arrowHeightPx) coroutineScope.launch {
                        snapshotFlow { isDragging }.first { !it }
                        if (clickEpoch == scrubEpoch) {
                            if (within < arrowHeightPx) adapter.scrollToTop() else adapter.scrollToBottom()
                        }
                    }
                }
            }
        }) {

        val scale by animateFloatAsState(
            targetValue = if (isDragging) 1.08f else 1.0f,
            animationSpec = tween(150),
            label = "floating_pill_scale"
        )

        val containerModifier = if (useBlur && localHazeState != null) {
            Modifier
                .size(width = pillWidth, height = pillHeight)
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surface.copy(alpha = blurOpacity.coerceAtLeast(0.4f)))
                .hazeEffect(
                    state = localHazeState,
                    style = HazeStyle(
                        backgroundColor = MaterialTheme.colorScheme.surface,
                        tint = HazeTint(MaterialTheme.colorScheme.surface.copy(alpha = blurOpacity)),
                        blurRadius = blurRadius.dp,
                        noiseFactor = 0.02f
                    )
                )
                .border(
                    width = if (isDragging) 1.5.dp else 0.75.dp,
                    color = if (isDragging) MaterialTheme.colorScheme.primary.copy(alpha = 0.75f)
                            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.35f else 0.5f),
                    shape = RoundedCornerShape(18.dp)
                )
        } else {
            Modifier
                .size(width = pillWidth, height = pillHeight)
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f))
                .border(
                    width = if (isDragging) 1.5.dp else 0.75.dp,
                    color = if (isDragging) MaterialTheme.colorScheme.primary.copy(alpha = 0.75f)
                            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.25f else 0.4f),
                    shape = RoundedCornerShape(18.dp)
                )
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = 8.dp)
                .graphicsLayer { scaleX = scale; scaleY = scale }
                .then(containerModifier)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top Chevron (Tap to jump to top)
                IconButton(
                    onClick = {
                        coroutineScope.launch { adapter.scrollToTop() }
                    },
                    modifier = Modifier
                        .size(24.dp)
                        .padding(top = 2.dp)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_custom_chevron_up),
                        contentDescription = stringResource(R.string.floating_scroll_pill_a11y_scroll_to_top),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp)
                    )
                }

                // Center tactile grip handle
                Box(
                    modifier = Modifier
                        .width(12.dp)
                        .height(3.dp)
                        .clip(RoundedCornerShape(1.5.dp))
                        .background(
                            if (isDragging) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                        )
                )

                // Bottom Chevron (Tap to jump to bottom)
                IconButton(
                    onClick = {
                        coroutineScope.launch { adapter.scrollToBottom() }
                    },
                    modifier = Modifier
                        .size(24.dp)
                        .padding(bottom = 2.dp)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_custom_chevron_down),
                        contentDescription = stringResource(R.string.floating_scroll_pill_a11y_scroll_to_bottom),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
        }
    }
}
