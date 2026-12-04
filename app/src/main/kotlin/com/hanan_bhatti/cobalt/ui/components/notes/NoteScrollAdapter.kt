package com.hanan_bhatti.cobalt.ui.components.notes

import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.gestures.stopScroll
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import com.hanan_bhatti.cobalt.ui.components.common.LazyScrubGeometry
import com.hanan_bhatti.cobalt.ui.components.common.ScrollAdapter
import com.hanan_bhatti.cobalt.ui.components.common.estimateMaxRowPosition
import com.hanan_bhatti.cobalt.ui.components.common.lazyScrollFraction
import com.hanan_bhatti.cobalt.ui.components.common.scrollToAbsoluteEnd
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlin.math.roundToInt

internal data class NoteByteRange(val start: Long, val end: Long)

/** A note's byte length is fixed while blocks index; once indexed, uses stable item geometry so the pill never jumps. */
internal class NoteScrollAdapter(
    private val state: LazyListState,
    private val bytes: Long,
    private val complete: () -> Boolean,
    private val range: (item: Int) -> NoteByteRange?,
    private val prepare: suspend (byte: Long) -> Int,
    private val onFailure: (Exception) -> Unit = {}
) : ScrollAdapter {
    private var scrub: LazyScrubGeometry? = null
    private var runningAvgItemPx: Int = 0

    override val isScrolling: Boolean get() = state.isScrollInProgress
    override val isScrollable: Boolean get() = state.canScrollBackward || state.canScrollForward || (!complete() && bytes > 0)

    override fun beginScrub() {
        scrub = if (complete()) currentItemGeometry() else null
    }

    override fun endScrub() {
        scrub = null
    }

    override suspend fun stopScroll() {
        state.stopScroll(MutatePriority.UserInput)
    }

    private fun currentItemGeometry(): LazyScrubGeometry? {
        val info = state.layoutInfo
        val total = info.totalItemsCount
        if (total <= 0) return null
        val visible = info.visibleItemsInfo
        val sampleAvg = if (visible.isNotEmpty()) {
            (visible.sumOf { it.size }.toFloat() / visible.size).roundToInt().coerceAtLeast(1)
        } else 1
        // Smooth average item height over time instead of snapping on every block transition.
        val avgPx = if (runningAvgItemPx <= 0) sampleAvg else ((runningAvgItemPx * 3 + sampleAvg) / 4).coerceAtLeast(1)
        runningAvgItemPx = avgPx
        val viewportPx = (info.viewportEndOffset - info.viewportStartOffset).coerceAtLeast(0)
        return LazyScrubGeometry(
            total = total,
            lanes = 1,
            averagePixels = avgPx,
            maxRowPosition = estimateMaxRowPosition(
                total = total,
                lanes = 1,
                averageRowPixels = avgPx,
                viewportHeightPx = viewportPx,
                beforeContentPadding = info.beforeContentPadding,
                afterContentPadding = info.afterContentPadding
            )
        )
    }

    override val scrollFraction: Float get() {
        if (bytes <= 0 || !state.canScrollBackward) return 0f
        if (complete() && !state.canScrollForward) return 1f
        if (complete()) {
            val geometry = currentItemGeometry()
            if (geometry != null) {
                val visibleFirst = state.layoutInfo.visibleItemsInfo.firstOrNull()?.size ?: geometry.averagePixels
                return lazyScrollFraction(
                    total = geometry.total,
                    first = state.firstVisibleItemIndex,
                    offset = state.firstVisibleItemScrollOffset,
                    firstPixels = visibleFirst,
                    lanes = 1,
                    canScrollBackward = state.canScrollBackward,
                    canScrollForward = state.canScrollForward,
                    maxRowPosition = geometry.maxRowPosition
                )
            }
        }
        val index = state.firstVisibleItemIndex
        val block = range(index) ?: return ((range(index - 1)?.end ?: 0).toDouble() / bytes).toFloat().coerceIn(0f, 1f)
        val height = state.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }?.size?.coerceAtLeast(1) ?: 1
        val within = (state.firstVisibleItemScrollOffset.toDouble() / height).coerceIn(0.0, 1.0)
        val currentByte = block.start + within * (block.end - block.start)
        return (currentByte / bytes.coerceAtLeast(1L).toDouble()).toFloat().coerceIn(0f, 1f)
    }

    override suspend fun scrollToFraction(fraction: Float) = seek(fraction, false)
    override suspend fun scrollToTop() {
        if (state.layoutInfo.totalItemsCount > 0) state.animateScrollToItem(0)
    }
    override suspend fun scrollToBottom() = seek(1f, true)

    private suspend fun seek(fraction: Float, animateEnd: Boolean) {
        if (bytes <= 0) return
        val progress = if (fraction.isFinite()) fraction.coerceIn(0f, 1f) else 0f
        if (progress == 0f) {
            state.scrollToItem(0)
            return
        }
        val atEnd = progress >= 0.992f
        val itemGeometry = if (complete()) (scrub ?: currentItemGeometry()) else null
        if (itemGeometry != null && !atEnd) {
            val (requestedIndex, estimatedOffset) = itemGeometry.target(progress)
            val index = requestedIndex.coerceIn(0, (itemGeometry.total - 1).coerceAtLeast(0))
            // Single scrollToItem pass per drag frame avoids double LazyColumn re-measurement at 120Hz.
            val knownHeight = state.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }?.size
            val resolvedOffset = if (knownHeight != null && estimatedOffset > 0) {
                ((estimatedOffset.toDouble() / itemGeometry.averagePixels.coerceAtLeast(1)) * knownHeight)
                    .roundToInt()
                    .coerceIn(0, knownHeight)
            } else {
                estimatedOffset.coerceAtLeast(0)
            }
            state.scrollToItem(index, resolvedOffset)
            return
        }

        val byte = if (atEnd) (bytes - 1).coerceAtLeast(0) else (progress.toDouble() * bytes).toLong().coerceIn(0, bytes - 1)
        val index = try {
            prepare(byte)
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (failure: Exception) {
            onFailure(failure)
            return
        }
        snapshotFlow { state.layoutInfo.totalItemsCount }.first { it > index }
        if (atEnd) {
            if (animateEnd) state.animateScrollToItem(index) else state.scrollToItem(index)
            withFrameNanos { }
            state.scrollToAbsoluteEnd()
            return
        }
        val block = range(index) ?: return
        val within = ((byte - block.start).toDouble() / (block.end - block.start).coerceAtLeast(1)).coerceIn(0.0, 1.0)
        var height = state.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }?.size
        if (height == null) {
            state.scrollToItem(index)
            withFrameNanos { }
            height = state.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }?.size
        }
        state.scrollToItem(index, (within * (height ?: 1)).roundToInt())
    }
}
