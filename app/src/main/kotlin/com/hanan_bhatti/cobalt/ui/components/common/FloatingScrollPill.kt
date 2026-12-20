package com.hanan_bhatti.cobalt.ui.components.common

import android.os.Build
import android.os.Trace
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.gestures.stopScroll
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.ui.components.settings.rememberSystemAnimationsEnabled
import com.hanan_bhatti.cobalt.util.HapticManager
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sqrt
import com.hanan_bhatti.cobalt.BuildConfig

/** Universal position and direct-manipulation contract for the floating scrollbar. */
interface ScrollAdapter {
    fun beginScrub() {}
    fun endScrub() {}
    suspend fun reconcileScrubPosition() {}
    suspend fun stopScroll() {}
    val scrollFraction: Float
    val isScrolling: Boolean
    val isScrollable: Boolean
    val totalItems: Int get() = 0
    suspend fun scrollToFraction(fraction: Float)
    suspend fun scrollToTop()
    suspend fun scrollToBottom()
}

/** Item coordinates stay fixed as differently sized cards enter the viewport. */
internal fun lazyScrollFraction(
    total: Int,
    first: Int,
    offset: Int,
    firstPixels: Int,
    lanes: Int,
    canScrollBackward: Boolean,
    canScrollForward: Boolean,
    maxRowPosition: Float = ((total + lanes.coerceAtLeast(1) - 1) / lanes.coerceAtLeast(1)).toFloat()
): Float {
    if (total <= 0 || !canScrollBackward) return 0f
    if (!canScrollForward) return 1f
    val columns = lanes.coerceAtLeast(1)
    val firstRow = first / columns
    val rowPosition = firstRow + offset.coerceAtLeast(0).toFloat() / firstPixels.coerceAtLeast(1)
    val denom = maxRowPosition.coerceAtLeast(1f)
    return (rowPosition / denom).coerceIn(0f, 1f)
}

/** Freeze the target coordinate system for the duration of a gesture. */
internal data class LazyScrubGeometry(
    val total: Int,
    val lanes: Int,
    val averagePixels: Int,
    val maxRowPosition: Float = ((total + lanes.coerceAtLeast(1) - 1) / lanes.coerceAtLeast(1)).toFloat()
) {
    fun target(fraction: Float, measuredPixels: ((Int) -> Int?)? = null): Pair<Int, Int> {
        if (total <= 0) return 0 to 0
        val progress = if (fraction.isFinite()) fraction.coerceIn(0f, 1f) else 0f
        if (progress == 1f) return total - 1 to 0
        val columns = lanes.coerceAtLeast(1)
        val position = progress * maxRowPosition.coerceAtLeast(1f)
        val row = position.toInt()
        val index = (row * columns).coerceIn(0, total - 1)
        val rowPixels = measuredPixels?.invoke(index) ?: averagePixels
        return index to ((position - row) * rowPixels.coerceAtLeast(1)).roundToInt()
    }
}

internal fun estimateMaxRowPosition(
    total: Int,
    lanes: Int,
    averageRowPixels: Int,
    viewportHeightPx: Int,
    beforeContentPadding: Int,
    afterContentPadding: Int
): Float {
    val columns = lanes.coerceAtLeast(1)
    val totalRows = ((total + columns - 1) / columns).coerceAtLeast(1)
    if (viewportHeightPx <= 0 || averageRowPixels <= 0) return totalRows.toFloat()
    val estimatedTotalPx = totalRows.toFloat() * averageRowPixels + beforeContentPadding + afterContentPadding
    val maxScrollablePx = (estimatedTotalPx - viewportHeightPx).coerceAtLeast(averageRowPixels.toFloat())
    return (maxScrollablePx / averageRowPixels).coerceIn(1f, totalRows.toFloat())
}

internal fun nearbyScrubDelta(visibleOffset: Int, targetScrollOffset: Int, viewportPixels: Int): Int? {
    val delta = visibleOffset + targetScrollOffset
    return delta.takeIf { abs(it) <= viewportPixels / 8 }
}

private data class LazyScrollSnapshot(
    val geometry: LazyScrubGeometry,
    val first: Int,
    val offset: Int,
    val firstPixels: Int,
    val remainingPixels: Int
)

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
    private val itemCount: () -> Int,
    private val measuredPixels: (Int) -> Int?,
    private val requestSeek: (Int, Int) -> Unit,
    private val seek: suspend (Int, Int) -> Unit,
    private val animate: suspend (Int) -> Unit,
    private val move: suspend (Float) -> Float,
    private val moveToNearbyItem: suspend (Int, Int) -> Boolean = { _, _ -> false }
) : ScrollAdapter {
    private val currentSnapshot = derivedStateOf { snapshot() }
    private var scrub: LazyScrubGeometry? = null
    private var pendingEndRequest = false

    override fun beginScrub() {
        pendingEndRequest = false
        scrub = currentSnapshot.value.geometry
    }

    override fun endScrub() {
        pendingEndRequest = false
        scrub = null
    }

    override suspend fun reconcileScrubPosition() {
        if (!pendingEndRequest) return
        pendingEndRequest = false
        if (forward()) bottom(false)
    }

    override suspend fun stopScroll() = stop()
    override val scrollFraction: Float get() {
        if (!backward()) return 0f
        if (!forward()) return 1f
        val info = currentSnapshot.value
        return lazyScrollFraction(
            total = info.geometry.total,
            first = info.first,
            offset = info.offset,
            firstPixels = info.firstPixels,
            lanes = info.geometry.lanes,
            canScrollBackward = true,
            canScrollForward = true,
            maxRowPosition = info.geometry.maxRowPosition
        )
    }
    override val isScrolling: Boolean get() = scrolling()
    override val isScrollable: Boolean get() = backward() || forward()
    override val totalItems: Int get() = itemCount()
    override suspend fun scrollToFraction(fraction: Float) {
        val progress = if (fraction.isFinite()) fraction.coerceIn(0f, 1f) else 0f
        val total = itemCount()
        pendingEndRequest = false
        if (total == 0) return
        if (progress == 1f) {
            if (!forward()) return
            if (scrub == null) {
                bottom(false)
            } else {
                requestSeek(total - 1, 0)
                pendingEndRequest = true
            }
        } else {
            val geometry = scrub?.takeIf { it.total == total } ?: currentSnapshot.value.geometry
            val (index, offset) = geometry.target(progress, measuredPixels)
            if (!moveToNearbyItem(index, offset)) requestSeek(index, offset)
        }
    }
    override suspend fun scrollToTop() {
        val info = currentSnapshot.value
        if (info.geometry.total <= 0) return
        if (info.first > 6) {
            seek(5, 0)
        }
        animate(0)
    }
    override suspend fun scrollToBottom() = bottom(true)
    private suspend fun bottom(animated: Boolean) {
        val info = currentSnapshot.value
        val lastIndex = (info.geometry.total - 1).coerceAtLeast(0)
        if (animated && lastIndex - info.first > 6) {
            seek((lastIndex - 5).coerceAtLeast(0), 0)
        }
        lazyScrollToEnd(
            lastIndex,
            seek = { if (animated) animate(it) else seek(it, 0) },
            canScrollForward = forward,
            remainingPixels = { currentSnapshot.value.remainingPixels },
            move = move
        )
    }
}

@Composable
fun rememberLazyListScrollAdapter(state: LazyListState): ScrollAdapter = remember(state) {
    LazyContainerScrollAdapter(
        snapshot = {
            val info = state.layoutInfo
            val items = info.visibleItemsInfo
            val first = items.firstOrNull { it.index == state.firstVisibleItemIndex }
            val avgRow = if (items.isEmpty()) 100 else items.sumOf { it.size }.div(items.size) + info.mainAxisItemSpacing
            val maxRowPos = estimateMaxRowPosition(
                total = info.totalItemsCount,
                lanes = 1,
                averageRowPixels = avgRow,
                viewportHeightPx = info.viewportSize.height,
                beforeContentPadding = info.beforeContentPadding,
                afterContentPadding = info.afterContentPadding
            )
            LazyScrollSnapshot(
                geometry = LazyScrubGeometry(info.totalItemsCount, 1, avgRow, maxRowPos),
                first = state.firstVisibleItemIndex,
                offset = state.firstVisibleItemScrollOffset,
                firstPixels = (first?.size ?: 1) + info.mainAxisItemSpacing,
                remainingPixels = (items.maxOfOrNull { it.offset + it.size } ?: info.viewportEndOffset) +
                    info.afterContentPadding - info.viewportEndOffset
            )
        },
        scrolling = { state.isScrollInProgress }, backward = { state.canScrollBackward }, forward = { state.canScrollForward },
        stop = { state.stopScroll(MutatePriority.UserInput) },
        itemCount = { state.layoutInfo.totalItemsCount },
        measuredPixels = { index ->
            val info = state.layoutInfo
            info.visibleItemsInfo.firstOrNull { it.index == index }?.let { it.size + info.mainAxisItemSpacing }
        },
        requestSeek = state::requestScrollToItem,
        seek = { index, offset -> state.scrollToItem(index, offset) },
        animate = { state.animateScrollToItem(it) },
        move = { state.scrollBy(it) },
        moveToNearbyItem = nearby@{ index, offset ->
            val info = state.layoutInfo
            val visibleItem = info.visibleItemsInfo.firstOrNull { it.index == index } ?: return@nearby false
            val delta = nearbyScrubDelta(visibleItem.offset, offset, info.viewportSize.height) ?: return@nearby false
            if (delta != 0) state.scroll(androidx.compose.foundation.MutatePriority.UserInput) { scrollBy(delta.toFloat()) }
            true
        })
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
            val avgRow = if (items.isEmpty()) 180 else items.sumOf { it.size.height }.div(items.size) + info.mainAxisItemSpacing
            val maxRowPos = estimateMaxRowPosition(
                total = info.totalItemsCount,
                lanes = lanes,
                averageRowPixels = avgRow,
                viewportHeightPx = info.viewportSize.height,
                beforeContentPadding = info.beforeContentPadding,
                afterContentPadding = info.afterContentPadding
            )
            LazyScrollSnapshot(
                geometry = LazyScrubGeometry(info.totalItemsCount, lanes, avgRow, maxRowPos),
                first = state.firstVisibleItemIndex,
                offset = state.firstVisibleItemScrollOffset,
                firstPixels = (firstRowHeight ?: 1) + info.mainAxisItemSpacing,
                remainingPixels = (items.maxOfOrNull { it.offset.y + it.size.height } ?: info.viewportEndOffset) +
                    info.afterContentPadding - info.viewportEndOffset
            )
        },
        scrolling = { state.isScrollInProgress }, backward = { state.canScrollBackward }, forward = { state.canScrollForward },
        stop = { state.stopScroll(MutatePriority.UserInput) },
        itemCount = { state.layoutInfo.totalItemsCount },
        measuredPixels = { index ->
            val info = state.layoutInfo
            val row = info.visibleItemsInfo.firstOrNull { it.index == index }?.row
            row?.let { targetRow ->
                info.visibleItemsInfo.maxOfOrNull { if (it.row == targetRow) it.size.height else 0 }
                    ?.plus(info.mainAxisItemSpacing)
            }
        },
        requestSeek = state::requestScrollToItem,
        seek = { index, offset -> state.scrollToItem(index, offset) },
        animate = { state.animateScrollToItem(it) },
        move = { state.scrollBy(it) },
        moveToNearbyItem = nearby@{ index, offset ->
            val info = state.layoutInfo
            val visibleItem = info.visibleItemsInfo.firstOrNull { it.index == index } ?: return@nearby false
            val delta = nearbyScrubDelta(visibleItem.offset.y, offset, info.viewportSize.height) ?: return@nearby false
            if (delta != 0) state.scroll(androidx.compose.foundation.MutatePriority.UserInput) { scrollBy(delta.toFloat()) }
            true
        })
}

@Composable
fun rememberLazyStaggeredGridScrollAdapter(state: LazyStaggeredGridState): ScrollAdapter = remember(state) {
    LazyContainerScrollAdapter(
        snapshot = {
            val info = state.layoutInfo
            val items = info.visibleItemsInfo
            val lanes = maxOf(2, (items.maxOfOrNull { it.lane } ?: 0) + 1)
            val first = items.firstOrNull { it.index == state.firstVisibleItemIndex }
            val avgRow = if (items.isEmpty()) 180 else items.sumOf { it.size.height }.div(items.size) + info.mainAxisItemSpacing
            val maxRowPos = estimateMaxRowPosition(
                total = info.totalItemsCount,
                lanes = lanes,
                averageRowPixels = avgRow,
                viewportHeightPx = info.viewportSize.height,
                beforeContentPadding = info.beforeContentPadding,
                afterContentPadding = info.afterContentPadding
            )
            LazyScrollSnapshot(
                geometry = LazyScrubGeometry(info.totalItemsCount, lanes, avgRow, maxRowPos),
                first = state.firstVisibleItemIndex,
                offset = state.firstVisibleItemScrollOffset,
                firstPixels = (first?.size?.height ?: 1) + info.mainAxisItemSpacing,
                remainingPixels = (items.maxOfOrNull { it.offset.y + it.size.height } ?: info.viewportEndOffset) +
                    info.afterContentPadding - info.viewportEndOffset
            )
        },
        scrolling = { state.isScrollInProgress }, backward = { state.canScrollBackward }, forward = { state.canScrollForward },
        stop = { state.stopScroll(MutatePriority.UserInput) },
        itemCount = { state.layoutInfo.totalItemsCount },
        measuredPixels = { index ->
            val info = state.layoutInfo
            info.visibleItemsInfo.firstOrNull { it.index == index }?.let { it.size.height + info.mainAxisItemSpacing }
        },
        requestSeek = state::requestScrollToItem,
        seek = { index, offset -> state.scrollToItem(index, offset) },
        animate = { state.animateScrollToItem(it) },
        move = { state.scrollBy(it) },
        moveToNearbyItem = nearby@{ index, offset ->
            val info = state.layoutInfo
            val visibleItem = info.visibleItemsInfo.firstOrNull { it.index == index } ?: return@nearby false
            val delta = nearbyScrubDelta(visibleItem.offset.y, offset, info.viewportSize.height) ?: return@nearby false
            if (delta != 0) state.scroll(MutatePriority.UserInput) { scrollBy(delta.toFloat()) }
            true
        })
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
 * Builds a C1-continuous Bezier contour morphing smoothly between a clean symmetric pill (deform = 0)
 * and a hydrodynamic water teardrop (deform > 0 = moving down -> bottom dome + top narrow wake;
 * deform < 0 = moving up -> top dome + bottom narrow wake).
 */
private fun buildWaterTeardropPath(path: Path, width: Float, height: Float, deform: Float) {
    path.reset()
    if (width <= 0f || height <= 0f) return

    val d = deform.coerceIn(-1f, 1f)
    val u = abs(d)
    val movingDown = d >= 0f

    val w = width
    val h = height
    val cx = w * 0.5f
    val r = minOf(cx, h * 0.38f)

    // Trailing wake narrows smoothly inward while the leading dome stays broad and rounded.
    val rTail = r * (1f - 0.58f * u)
    val yTailShoulder = r * (1f - 0.12f * u)
    val yLeadShoulder = h - r * (1f + 0.06f * u)
    val waistSpan = (yLeadShoulder - yTailShoulder).coerceAtLeast(1f)

    val apexHandle = (0.55f - 0.24f * u) * rTail
    val leadShoulderHandle = 0.55f * r
    val leadEdgeSwelling = 0.045f * cx * u
    val waistCtrl = waistSpan * 0.44f

    val xTailLeft = cx - rTail
    val xTailRight = cx + rTail

    fun py(y: Float): Float = if (movingDown) y else h - y

    // Start at top tail apex
    path.moveTo(cx, py(0f))
    // Tail right side
    path.cubicTo(
        cx + apexHandle, py(0f),
        xTailRight, py(yTailShoulder * 0.42f),
        xTailRight, py(yTailShoulder)
    )
    // S-inflection waist down to right shoulder of leading dome
    path.cubicTo(
        xTailRight, py(yTailShoulder + waistCtrl),
        w, py(yLeadShoulder - waistCtrl),
        w, py(yLeadShoulder)
    )
    // Leading dome right half down to bottom apex
    path.cubicTo(
        w + leadEdgeSwelling, py(h - r * 0.42f),
        cx + leadShoulderHandle, py(h),
        cx, py(h)
    )
    // Leading dome left half up to left shoulder
    path.cubicTo(
        cx - leadShoulderHandle, py(h),
        -leadEdgeSwelling, py(h - r * 0.42f),
        0f, py(yLeadShoulder)
    )
    // Left S-inflection waist back up to tail left shoulder
    path.cubicTo(
        0f, py(yLeadShoulder - waistCtrl),
        xTailLeft, py(yTailShoulder + waistCtrl),
        xTailLeft, py(yTailShoulder)
    )
    // Tail left side back to apex
    path.cubicTo(
        xTailLeft, py(yTailShoulder * 0.42f),
        cx - apexHandle, py(0f),
        cx, py(0f)
    )
    path.close()
}

@Stable
private class PillFluidState {
    var teardropDeform by mutableFloatStateOf(0f)
    var stretchMode by mutableFloatStateOf(0f)
    var inertiaLagY by mutableFloatStateOf(0f)
    var touchSquish by mutableFloatStateOf(0f)
    var rimAccent by mutableFloatStateOf(0f)
    var chevronHighlight by mutableFloatStateOf(0f)
    var touchLocalYFraction by mutableFloatStateOf(0.5f)
}

private class DynamicWaterTeardropShape(
    private val fluid: PillFluidState,
    private val outlinePath: Path
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        buildWaterTeardropPath(outlinePath, size.width, size.height, fluid.teardropDeform)
        return Outline.Generic(outlinePath)
    }
}

/**
 * Minimal blurred capsule scrollbar with up/down jump chevrons and real water-droplet fluid dynamics:
 * volume-preserving stretch, velocity-driven teardrop wake deformation, sudden-stop Rayleigh slosh,
 * and surface-tension touch squish with live glass highlight.
 */
@OptIn(ExperimentalHazeApi::class)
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
    bottomPadding: Dp = 100.dp,
    traceHomeScrub: Boolean = false,
    onBeforeJumpToEnd: (suspend () -> Unit)? = null,
    onScrubStateChange: ((Boolean) -> Unit)? = null,
    scrollIndicatorLabel: ((Float) -> String?)? = null
) {
    val scrollable by remember(adapter) { derivedStateOf { adapter.isScrollable } }
    if (!enabled || !scrollable) return

    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val animationsEnabled = rememberSystemAnimationsEnabled()
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current

    var isDragging by remember { mutableStateOf(false) }
    var isFastScrubbing by remember { mutableStateOf(false) }
    var pointerDown by remember { mutableStateOf(false) }
    var isVisible by remember { mutableStateOf(false) }
    var hideJob by remember { mutableStateOf<Job?>(null) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var scrubTargetFraction by remember { mutableFloatStateOf(0f) }
    var scrubStartFraction by remember { mutableFloatStateOf(0f) }
    var scrubEpoch by remember { mutableLongStateOf(0) }
    var flingVelocityFractionPerSec by remember { mutableFloatStateOf(0f) }

    val fluidState = remember { PillFluidState() }
    val outlinePath = remember { Path() }
    val rimPath = remember { Path() }
    val dynamicShape = remember(fluidState, outlinePath) { DynamicWaterTeardropShape(fluidState, outlinePath) }

    val pillHeight = 56.dp
    val pillWidth = 28.dp
    val pillHeightPx = with(density) { pillHeight.toPx() }
    val arrowHeightPx = pillHeightPx * 0.5f
    val isDark = com.hanan_bhatti.cobalt.ui.theme.LocalIsDarkTheme.current
    val colors = MaterialTheme.colorScheme

    LaunchedEffect(pointerDown) {
        if (pointerDown) {
            HapticManager.performSwipeTick(context, haptic)
        }
    }

    LaunchedEffect(adapter.isScrolling, isDragging, pointerDown) {
        if (adapter.isScrolling || isDragging || pointerDown) {
            hideJob?.cancel()
            isVisible = true
        } else if (isVisible) {
            hideJob?.cancel()
            hideJob = launch {
                delay(1450)
                isVisible = false
            }
        }
    }

    // Frame-paced scrubbing & inertial fling deceleration loop synchronized with display refresh.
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
                        if (traceHomeScrub && BuildConfig.BUILD_TYPE == "performance" &&
                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && Trace.isEnabled()
                        ) {
                            Trace.setCounter("CobaltHomeScrubPermille", (latest * 1000).roundToInt().toLong())
                        }
                        applied = latest
                    } else {
                        adapter.reconcileScrubPosition()
                    }
                    if (!pointerDown && scrubTargetFraction == applied) {
                        var flingVel = flingVelocityFractionPerSec
                        if (abs(flingVel) <= 0.015f) {
                            withFrameNanos { }
                            break
                        }
                        var prevFlingNanos = 0L
                        while (isActive && epoch == scrubEpoch && !pointerDown && abs(flingVel) > 0.015f) {
                            val nowNanos = withFrameNanos { it }
                            val dt = if (prevFlingNanos == 0L) 0.008f else ((nowNanos - prevFlingNanos) / 1_000_000_000f).coerceIn(0.001f, 0.032f)
                            prevFlingNanos = nowNanos

                            val nextFraction = (applied + flingVel * dt).coerceIn(0f, 1f)
                            if (nextFraction != applied) {
                                dragFraction = nextFraction
                                scrubTargetFraction = nextFraction
                                adapter.scrollToFraction(nextFraction)
                                applied = nextFraction
                            }
                            if (nextFraction <= 0f || nextFraction >= 1f) {
                                flingVelocityFractionPerSec = 0f
                                break
                            }
                            // Viscous fluid drag: keeps fast scrub releasing into a smooth deceleration tail.
                            flingVel *= exp(-dt * 4.5f)
                        }
                        flingVelocityFractionPerSec = 0f
                        break
                    }
                }
                if (applied == 1f && epoch == scrubEpoch && !pointerDown) {
                    withFrameNanos { }
                    if (epoch == scrubEpoch && !pointerDown) adapter.reconcileScrubPosition()
                }
            } finally {
                flingVelocityFractionPerSec = 0f
                if (epoch == scrubEpoch) {
                    adapter.endScrub()
                    isDragging = false
                }
            }
        }
    }
    DisposableEffect(adapter) {
        onDispose {
            adapter.endScrub()
            onScrubStateChange?.invoke(false)
        }
    }
    LaunchedEffect(isFastScrubbing, onScrubStateChange) {
        onScrubStateChange?.invoke(isFastScrubbing)
    }
    LaunchedEffect(isDragging) {
        if (!isDragging && isFastScrubbing) {
            delay(100L)
            isFastScrubbing = false
        }
    }

    val visibilityAnim = remember { Animatable(0f) }
    var renderPill by remember { mutableStateOf(false) }
    val shouldShowPill = isVisible || isDragging || pointerDown
    LaunchedEffect(shouldShowPill, animationsEnabled) {
        if (shouldShowPill) {
            renderPill = true
            if (animationsEnabled) {
                visibilityAnim.animateTo(1f, spring(dampingRatio = 0.80f, stiffness = 420f))
            } else {
                visibilityAnim.snapTo(1f)
            }
        } else if (renderPill) {
            if (animationsEnabled) {
                visibilityAnim.animateTo(0f, spring(dampingRatio = 0.84f, stiffness = 360f))
            } else {
                visibilityAnim.snapTo(0f)
            }
            renderPill = false
        }
    }

    if (!renderPill && !shouldShowPill) return

    val resolvedIndicatorLabel by remember(adapter, scrollIndicatorLabel) {
        derivedStateOf(structuralEqualityPolicy()) {
            if (scrollIndicatorLabel != null && (isDragging || pointerDown)) {
                val fraction = if (isDragging) dragFraction else adapter.scrollFraction
                scrollIndicatorLabel(fraction)?.takeIf { it.isNotBlank() }
            } else {
                null
            }
        }
    }
    var lastIndicatorLabel by remember { mutableStateOf("") }
    resolvedIndicatorLabel?.let { lastIndicatorLabel = it }
    val shouldShowIndicator = resolvedIndicatorLabel != null
    val indicatorVisibilityAnim = remember { Animatable(0f) }
    var renderIndicator by remember { mutableStateOf(false) }
    LaunchedEffect(shouldShowIndicator, animationsEnabled) {
        if (shouldShowIndicator) {
            renderIndicator = true
            if (animationsEnabled) {
                indicatorVisibilityAnim.animateTo(1f, spring(dampingRatio = 0.80f, stiffness = 460f))
            } else {
                indicatorVisibilityAnim.snapTo(1f)
            }
        } else if (renderIndicator) {
            if (animationsEnabled) {
                indicatorVisibilityAnim.animateTo(0f, spring(dampingRatio = 0.86f, stiffness = 380f))
            } else {
                indicatorVisibilityAnim.snapTo(0f)
            }
            renderIndicator = false
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { alpha = visibilityAnim.value.coerceIn(0f, 1f) }
    ) {
        val availableTrackHeight = maxHeight - topPadding - bottomPadding - pillHeight
        val trackHeightPx = with(density) { availableTrackHeight.coerceAtLeast(0.dp).toPx() }
        val topPaddingPx = with(density) { topPadding.toPx() }
        val lagUnitPx = density.density
        val chevronNudgeMaxPx = 3.2f * density.density

        LaunchedEffect(adapter, animationsEnabled, renderPill, trackHeightPx) {
            if (!animationsEnabled) {
                fluidState.teardropDeform = 0f
                fluidState.stretchMode = 0f
                fluidState.inertiaLagY = 0f
                fluidState.touchSquish = if (pointerDown) 1f else 0f
                fluidState.rimAccent = if (pointerDown) 1f else 0f
                fluidState.chevronHighlight = if (pointerDown || isDragging) 1f else 0f
                return@LaunchedEffect
            }
            if (!renderPill) return@LaunchedEffect

            var prevNanos = 0L
            var prevFraction = if (isDragging) dragFraction else adapter.scrollFraction
            var filteredVelPx = 0f
            var prevFilteredVelPx = 0f

            // Second-order ODE state (position + velocity) for real droplet fluid mechanics.
            var wakePos = fluidState.teardropDeform
            var wakeVel = 0f
            var rayleighPos = fluidState.stretchMode
            var rayleighVel = 0f
            var touchPos = fluidState.touchSquish
            var touchVel = 0f
            var rimPos = fluidState.rimAccent
            var chevronPos = fluidState.chevronHighlight
            var hitBoundaryPrev = prevFraction <= 0.001f || prevFraction >= 0.999f

            while (isActive) {
                val frameNanos = withFrameNanos { it }
                val dt = if (prevNanos == 0L) 0.008f else ((frameNanos - prevNanos) / 1_000_000_000f).coerceIn(0.001f, 0.032f)
                prevNanos = frameNanos

                val curFraction = if (isDragging) dragFraction else adapter.scrollFraction
                val rawDeltaPx = (curFraction - prevFraction) * trackHeightPx
                val rawVelPx = rawDeltaPx / dt
                prevFraction = curFraction

                // Asymmetric velocity envelope: snappy attack on flick acceleration, viscous decay on
                // release/stop so deceleration momentum visibly tapers off instead of snapping to zero.
                val isAccelerating = abs(rawVelPx) >= abs(filteredVelPx)
                val velRate = if (isAccelerating) 24f else 7.2f
                val velAlpha = 1f - exp(-dt * velRate)
                filteredVelPx += (rawVelPx - filteredVelPx) * velAlpha
                val accelPxPerSec2 = (filteredVelPx - prevFilteredVelPx) / dt
                prevFilteredVelPx = filteredVelPx

                // Algebraic soft saturation: maps px/s -> [-1, 1] teardrop drive smoothly.
                val vRef = 620f
                val signedSpeed = filteredVelPx / (vRef + abs(filteredVelPx))

                // 1) Wake Teardrop Spring (underdamped liquid tail + directional lag)
                val wakeTarget = (signedSpeed * 0.98f).coerceIn(-0.98f, 0.98f)
                val wakeOmega = 16.5f
                val wakeZeta = 0.44f
                val wakeAccel = (wakeTarget - wakePos) * (wakeOmega * wakeOmega) - 2f * wakeZeta * wakeOmega * wakeVel
                wakeVel += wakeAccel * dt
                wakePos = (wakePos + wakeVel * dt).coerceIn(-1f, 1f)

                // 2) Rayleigh Surface-Tension Capillary Stretch / Stop-Squash Mode
                // Viscous speed elongates along travel axis (+stretch); deceleration/stop or hitting
                // top/bottom end-stops injects a negative compression impulse -> squash & wobble!
                val speedElongation = abs(signedSpeed) * 0.19f
                val brakingAgainstMotion = if (filteredVelPx * accelPxPerSec2 < 0f) {
                    (abs(accelPxPerSec2) / 6800f).coerceAtMost(0.50f)
                } else {
                    0f
                }

                val atBoundary = curFraction <= 0.001f || curFraction >= 0.999f
                if (atBoundary && !hitBoundaryPrev && abs(filteredVelPx) > 100f) {
                    val boundaryImpact = (abs(filteredVelPx) / 1300f).coerceIn(0.18f, 1.15f)
                    rayleighVel -= boundaryImpact * 4.6f
                    HapticManager.performSwipeTick(context, haptic)
                }
                hitBoundaryPrev = atBoundary

                val stretchTarget = speedElongation - brakingAgainstMotion * 0.42f
                val rayOmega = 21f
                val rayZeta = 0.28f // liquid water surface-tension wobble on high-velocity stop
                val rayAccel = (stretchTarget - rayleighPos) * (rayOmega * rayOmega) - 2f * rayZeta * rayOmega * rayleighVel
                rayleighVel += rayAccel * dt
                rayleighPos = (rayleighPos + rayleighVel * dt).coerceIn(-0.24f, 0.34f)

                // 3) Surface-tension touch cushion spring
                val touchTarget = if (pointerDown) 1f else 0f
                val touchOmega = 24f
                val touchZeta = 0.46f
                val touchAccel = (touchTarget - touchPos) * (touchOmega * touchOmega) - 2f * touchZeta * touchOmega * touchVel
                touchVel += touchAccel * dt
                touchPos = (touchPos + touchVel * dt).coerceIn(-0.12f, 1.25f)

                // Smooth rim/chevron color envelopes driven inside the same draw-only loop (zero recomposition).
                val rimTarget = maxOf(
                    if (pointerDown) 1f else 0f,
                    (abs(wakePos) * 0.85f).coerceIn(0f, 1f)
                )
                rimPos += (rimTarget - rimPos) * (1f - exp(-dt * 16f))
                val chevronTarget = if (pointerDown || isDragging) 1f else 0f
                chevronPos += (chevronTarget - chevronPos) * (1f - exp(-dt * 18f))

                fluidState.teardropDeform = wakePos
                fluidState.stretchMode = rayleighPos
                fluidState.inertiaLagY = (-wakePos * 4.5f + rayleighVel * 0.22f).coerceIn(-6.5f, 6.5f) * lagUnitPx
                fluidState.touchSquish = touchPos
                fluidState.rimAccent = rimPos
                fluidState.chevronHighlight = chevronPos

                if (!renderPill && !shouldShowPill &&
                    abs(wakePos) < 0.002f && abs(wakeVel) < 0.01f &&
                    abs(rayleighPos) < 0.002f && abs(rayleighVel) < 0.01f &&
                    abs(touchPos) < 0.002f && abs(touchVel) < 0.01f
                ) {
                    fluidState.teardropDeform = 0f
                    fluidState.stretchMode = 0f
                    fluidState.inertiaLagY = 0f
                    fluidState.touchSquish = 0f
                    fluidState.rimAccent = 0f
                    fluidState.chevronHighlight = 0f
                    break
                }
            }
        }

        // Only the pill receives touches. A screen-sized input box prevents
        // sibling scrollables from receiving swipes, even without consuming them.
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .offset {
                    val fraction = if (isDragging) dragFraction else adapter.scrollFraction
                    IntOffset(0, topPaddingPx.roundToInt() + (trackHeightPx * fraction).roundToInt())
                }
                .width(48.dp)
                .height(pillHeight)
                .pointerInput(adapter, trackHeightPx, topPaddingPx, pillHeightPx) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        val initialFraction = if (isDragging) dragFraction else adapter.scrollFraction
                        down.consume()
                        adapter.beginScrub()
                        scrubEpoch++
                        flingVelocityFractionPerSec = 0f
                        pointerDown = true
                        isDragging = true
                        fluidState.touchLocalYFraction = (down.position.y / pillHeightPx).coerceIn(0f, 1f)
                        dragFraction = initialFraction
                        scrubTargetFraction = initialFraction
                        scrubStartFraction = initialFraction
                        var lastMoveMs = down.uptimeMillis
                        var scrubVelPxPerSec = 0f
                        var moved = false
                        var released = false
                        var distance = 0f
                        try {
                            while (true) {
                                val change = awaitPointerEvent(PointerEventPass.Initial).changes
                                    .firstOrNull { it.id == down.id } ?: break
                                fluidState.touchLocalYFraction = (change.position.y / pillHeightPx).coerceIn(0f, 1f)
                                val dy = change.position.y - change.previousPosition.y
                                distance += dy
                                val nowMs = change.uptimeMillis
                                val dtMs = (nowMs - lastMoveMs).coerceAtLeast(1L)
                                if (abs(dy) > 0.01f && nowMs > lastMoveMs) {
                                    val instVel = (dy * 1000f) / dtMs
                                    scrubVelPxPerSec += (instVel - scrubVelPxPerSec) * 0.45f
                                    lastMoveMs = nowMs
                                } else if (dtMs > 45L) {
                                    scrubVelPxPerSec *= 0.4f
                                }
                                if (trackHeightPx > 0f) {
                                    val fracVel = abs(scrubVelPxPerSec) / trackHeightPx
                                    val total = adapter.totalItems
                                    // Velocity-gated hysteresis in items/sec (scales cleanly from 50 to 50k items):
                                    // slow drags always show real cards; only high-speed scrubs switch to skeletons.
                                    val shouldEnter = if (total > 0) (fracVel * total) > 40f else fracVel > 0.65f
                                    val shouldExit = if (total > 0) (fracVel * total) < 16f else fracVel < 0.25f
                                    if (!isFastScrubbing && shouldEnter) {
                                        isFastScrubbing = true
                                    } else if (isFastScrubbing && (shouldExit || (nowMs - lastMoveMs) > 100L)) {
                                        isFastScrubbing = false
                                    }
                                }
                                moved = moved || abs(distance) > viewConfiguration.touchSlop
                                if (moved && trackHeightPx > 0) {
                                    dragFraction = (initialFraction + distance / trackHeightPx).coerceIn(0f, 1f)
                                    scrubTargetFraction = dragFraction
                                }
                                change.consume()
                                if (!change.pressed) {
                                    released = true
                                    break
                                }
                            }
                        } finally {
                            val stalePauseMs = (android.os.SystemClock.uptimeMillis() - lastMoveMs)
                            flingVelocityFractionPerSec = if (released && moved && trackHeightPx > 0f && stalePauseMs < 90L && abs(scrubVelPxPerSec) > 140f) {
                                (scrubVelPxPerSec / trackHeightPx).coerceIn(-4.2f, 4.2f)
                            } else {
                                0f
                            }
                            pointerDown = false
                        }
                        if (released && !moved) {
                            val within = down.position.y
                            val clickEpoch = scrubEpoch
                            coroutineScope.launch {
                                snapshotFlow { isDragging }.first { !it }
                                if (clickEpoch == scrubEpoch) {
                                    if (within < arrowHeightPx) adapter.scrollToTop()
                                    else {
                                        onBeforeJumpToEnd?.invoke()
                                        adapter.scrollToBottom()
                                    }
                                }
                            }
                        }
                    }
                }
        ) {
            val edgeTuckPx = with(density) { 14.dp.toPx() }
            val dragNudgePx = with(density) { 5.dp.toPx() }
            val meniscusColor = Color.White
            val baseOutlineColor = colors.outlineVariant.copy(alpha = if (isDark) 0.45f else 0.60f)
            val primaryRimColor = colors.primary.copy(alpha = if (isDark) 0.86f else 0.88f)
            val baseChevronColor = colors.onSurfaceVariant.copy(alpha = 0.88f)
            val primaryChevronColor = colors.primary
            val upPainter = painterResource(id = R.drawable.ic_custom_chevron_up)
            val downPainter = painterResource(id = R.drawable.ic_custom_chevron_down)
            val upDescription = stringResource(R.string.floating_scroll_pill_a11y_scroll_to_top)
            val downDescription = stringResource(R.string.floating_scroll_pill_a11y_scroll_to_bottom)

            val blurSettings = LocalCobaltBlurSettings.current
            val effectiveBlur = useBlur && !isFastScrubbing && blurSettings.enabled && localHazeState != null
            val pillShape = remember { androidx.compose.foundation.shape.RoundedCornerShape(50) }
            val surfaceColor = cobaltBlurSurfaceColor(CobaltBlurSurfaceRole.FLOATING_PILL)
            val glassHighlightBrush = remember(isDark) {
                Brush.verticalGradient(
                    colors = listOf(
                        meniscusColor.copy(alpha = if (isDark) 0.16f else 0.45f),
                        Color.Transparent,
                        meniscusColor.copy(alpha = if (isDark) 0.06f else 0.18f)
                    )
                )
            }
            var cachedPathWidth = remember { -1f }
            var cachedPathHeight = remember { -1f }
            var cachedPathDeform = remember { Float.NaN }
            val surfaceModifier = Modifier
                .size(width = pillWidth, height = pillHeight)
                .cobaltBlurSurface(
                    hazeState = localHazeState,
                    shape = pillShape,
                    role = CobaltBlurSurfaceRole.FLOATING_PILL,
                    surfaceColor = surfaceColor,
                    settings = blurSettings,
                    enabled = effectiveBlur
                )

            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 8.dp)
                    .then(
                        if (useBlur && localHazeState != null) {
                            Modifier
                        } else {
                            Modifier.graphicsLayer {
                                val vStretch = (1f + fluidState.stretchMode - 0.04f * fluidState.touchSquish).coerceIn(0.84f, 1.24f)
                                val hScale = (1f / sqrt(vStretch)) * (1f + 0.11f * fluidState.touchSquish)
                                val vis = visibilityAnim.value.coerceIn(0f, 1f)
                                val visScale = if (animationsEnabled) 0.86f + 0.14f * vis else 1f
                                scaleX = hScale * visScale
                                scaleY = vStretch * visScale
                                if (animationsEnabled) {
                                    translationX = (1f - vis) * edgeTuckPx - fluidState.touchSquish.coerceAtLeast(0f) * dragNudgePx
                                    translationY = fluidState.inertiaLagY
                                }
                            }
                        }
                    )
                    .then(surfaceModifier)
                    .drawWithContent {
                        drawContent()
                        val deform = fluidState.teardropDeform
                        if (cachedPathWidth != size.width || cachedPathHeight != size.height || cachedPathDeform != deform) {
                            buildWaterTeardropPath(rimPath, size.width, size.height, deform)
                            cachedPathWidth = size.width
                            cachedPathHeight = size.height
                            cachedPathDeform = deform
                        }

                        // Interactive water meniscus specular bloom following touch point.
                        val touchGlowAlpha = (fluidState.touchSquish * 0.22f).coerceIn(0f, 0.28f)
                        if (touchGlowAlpha > 0.01f) {
                            val center = Offset(size.width * 0.5f, size.height * fluidState.touchLocalYFraction)
                            drawPath(
                                path = rimPath,
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        colors.primary.copy(alpha = touchGlowAlpha),
                                        Color.Transparent
                                    ),
                                    center = center,
                                    radius = size.height * 0.55f
                                )
                            )
                        }

                        // Glass droplet specular inner highlight.
                        drawPath(
                            path = rimPath,
                            brush = glassHighlightBrush,
                            style = Stroke(width = 1.dp.toPx())
                        )

                        // Outer fluid surface tension rim (draw-phase lerp, zero recomposition).
                        val rimT = fluidState.rimAccent.coerceIn(0f, 1f)
                        val liveRimColor = lerp(baseOutlineColor, primaryRimColor, rimT)
                        drawPath(
                            path = rimPath,
                            color = liveRimColor,
                            style = Stroke(width = (0.9f + 0.65f * rimT).dp.toPx())
                        )
                    }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(vertical = 7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Canvas(
                        modifier = Modifier
                            .size(13.dp)
                            .semantics {
                                role = Role.Button
                                contentDescription = upDescription
                            }
                            .graphicsLayer { translationY = fluidState.teardropDeform * chevronNudgeMaxPx }
                    ) {
                        val tint = lerp(baseChevronColor, primaryChevronColor, fluidState.chevronHighlight.coerceIn(0f, 1f))
                        with(upPainter) {
                            draw(size = size, colorFilter = ColorFilter.tint(tint))
                        }
                    }
                    Canvas(
                        modifier = Modifier
                            .size(13.dp)
                            .semantics {
                                role = Role.Button
                                contentDescription = downDescription
                            }
                            .graphicsLayer { translationY = fluidState.teardropDeform * chevronNudgeMaxPx }
                    ) {
                        val tint = lerp(baseChevronColor, primaryChevronColor, fluidState.chevronHighlight.coerceIn(0f, 1f))
                        with(downPainter) {
                            draw(size = size, colorFilter = ColorFilter.tint(tint))
                        }
                    }
                }
            }
        }

        if ((renderIndicator || shouldShowIndicator) && lastIndicatorLabel.isNotBlank()) {
            val blurSettings = LocalCobaltBlurSettings.current
            val effectiveBlur = useBlur && !isFastScrubbing && blurSettings.enabled && localHazeState != null
            val indicatorShape = remember { RoundedCornerShape(50) }
            val baseIndicatorRim = colors.outlineVariant.copy(alpha = if (isDark) 0.45f else 0.60f)
            val activeIndicatorRim = colors.primary.copy(alpha = if (isDark) 0.86f else 0.88f)
            val indicatorSurfaceModifier = Modifier.cobaltBlurSurface(
                hazeState = localHazeState,
                shape = indicatorShape,
                role = CobaltBlurSurfaceRole.FLOATING_PILL,
                surfaceColor = cobaltBlurSurfaceColor(CobaltBlurSurfaceRole.FLOATING_PILL),
                settings = blurSettings,
                enabled = effectiveBlur
            )

            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset {
                        val fraction = if (isDragging) dragFraction else adapter.scrollFraction
                        IntOffset(0, topPaddingPx.roundToInt() + (trackHeightPx * fraction).roundToInt())
                    }
                    .padding(end = 46.dp)
                    .height(pillHeight),
                contentAlignment = Alignment.CenterEnd
            ) {
                val slideOffsetPx = with(density) { 10.dp.toPx() }
                Box(
                    modifier = Modifier
                        .graphicsLayer {
                            val indVis = indicatorVisibilityAnim.value.coerceIn(0f, 1f)
                            alpha = indVis
                            val scale = if (animationsEnabled) 0.88f + 0.12f * indVis else 1f
                            scaleX = scale
                            scaleY = scale
                            if (animationsEnabled) {
                                translationX = (1f - indVis) * slideOffsetPx
                                translationY = fluidState.inertiaLagY
                            }
                        }
                        .then(indicatorSurfaceModifier)
                        .drawWithCache {
                            val strokeWidth = ceil(1.dp.toPx())
                            val inset = strokeWidth / 2f
                            val topLeft = Offset(inset, inset)
                            val strokeSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                            val radius = CornerRadius((size.minDimension / 2f - inset).coerceAtLeast(0f))
                            val stroke = Stroke(strokeWidth)
                            onDrawWithContent {
                                drawContent()
                                drawRoundRect(
                                    color = lerp(baseIndicatorRim, activeIndicatorRim, fluidState.rimAccent.coerceIn(0f, 1f)),
                                    topLeft = topLeft,
                                    size = strokeSize,
                                    cornerRadius = radius,
                                    style = stroke
                                )
                            }
                        }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = lastIndicatorLabel,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
