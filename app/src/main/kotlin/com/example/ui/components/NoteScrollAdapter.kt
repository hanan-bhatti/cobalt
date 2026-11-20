package com.example.ui.components

import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.gestures.stopScroll
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlin.math.roundToInt

internal data class NoteByteRange(val start: Long, val end: Long)

/** A note's byte length is fixed even while its lazy block index grows. */
internal class NoteScrollAdapter(
    private val state: LazyListState,
    private val bytes: Long,
    private val complete: () -> Boolean,
    private val range: (item: Int) -> NoteByteRange?,
    private val prepare: suspend (byte: Long) -> Int,
    private val onFailure: (Exception) -> Unit = {}
) : ScrollAdapter {
    override val isScrolling: Boolean get() = state.isScrollInProgress
    override val isScrollable: Boolean get() = state.canScrollBackward || state.canScrollForward || (!complete() && bytes > 0)
    override suspend fun stopScroll() { state.stopScroll(MutatePriority.UserInput) }
    override val scrollFraction: Float get() {
        if (bytes <= 0 || !state.canScrollBackward) return 0f
        if (complete() && !state.canScrollForward) return 1f
        val index = state.firstVisibleItemIndex
        val block = range(index) ?: return ((range(index - 1)?.end ?: 0).toDouble() / bytes).toFloat().coerceIn(0f, 1f)
        val height = state.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }?.size?.coerceAtLeast(1) ?: 1
        val within = (state.firstVisibleItemScrollOffset.toDouble() / height).coerceIn(0.0, 1.0)
        return ((block.start + within * (block.end - block.start)) / bytes).toFloat().coerceIn(0f, 1f)
    }

    override suspend fun scrollToFraction(fraction: Float) = seek(fraction, false)
    override suspend fun scrollToTop() { if (state.layoutInfo.totalItemsCount > 0) state.animateScrollToItem(0) }
    override suspend fun scrollToBottom() = seek(1f, true)

    private suspend fun seek(fraction: Float, animateEnd: Boolean) {
        if (bytes <= 0) return
        val progress = if (fraction.isFinite()) fraction.coerceIn(0f, 1f) else 0f
        if (progress == 0f) { state.scrollToItem(0); return }
        val byte = (progress.toDouble() * bytes).toLong().coerceIn(0, bytes - 1)
        val index = try { prepare(byte) }
        catch (cancel: CancellationException) { throw cancel }
        catch (failure: Exception) { onFailure(failure); return }
        // Publishing the block index and laying out LazyColumn are separate.
        // Never use the old prefix's last item for a just-indexed end seek.
        snapshotFlow { state.layoutInfo.totalItemsCount }.first { it > index }
        if (progress == 1f) {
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
