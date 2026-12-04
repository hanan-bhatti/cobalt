package com.hanan_bhatti.cobalt.ui.components.markdown

import android.content.Context
import com.hanan_bhatti.cobalt.R
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputConnectionWrapper
import android.view.inputmethod.InputMethodManager
import androidx.core.graphics.ColorUtils
import com.hanan_bhatti.cobalt.notes.*
import io.github.rosemoe.sora.event.ContentChangeEvent
import io.github.rosemoe.sora.event.ScrollEvent
import io.github.rosemoe.sora.event.SelectionChangeEvent
import io.github.rosemoe.sora.text.Content
import io.github.rosemoe.sora.widget.CodeEditor
import io.github.rosemoe.sora.widget.component.EditorAutoCompletion
import io.github.rosemoe.sora.widget.schemes.EditorColorScheme
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.Reader
import kotlin.coroutines.resume

/** One native editing surface with a bounded, invisible materialization window and global selection. */
internal class DiskMarkdownView(context: Context) : CodeEditor(context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var document: ContinuousNoteDocument? = null
    private val session get() = requireNotNull(document?.disk)
    private var start = 0
    private var total = 0
    private var anchor = 0
    private var caret = 0
    private var oldLeft = 0
    private var oldRight = 0
    private var windowEpoch = 0L
    private var binding = false
    var markdownListsEnabled = true
    private val listFences = com.hanan_bhatti.cobalt.notes.MarkdownFenceIndex()
    private var skipListAssistance = false
    private var composing = false
    private var loading = false
    private var loadFailed = false
    private var blocked = false
    private var queuedActions = 0
    private var preservingIme = false
    private var backpressure = false
    private var hostEditable = true
    private var isRestoringScroll = false
    private var targetAnchorChar = 0
    private val viewportMutex = Mutex()
    private var nativeLayoutBusy = false
    private var scrollbarAlpha = 0f
    private var scrollbarFadeJob: Job? = null
    private var isDraggingScrollbar = false
    private var scrollbarPointerDown = false
    private var scrubEpoch = 0L
    private var scrubFraction = 0f
    private var scrubThumbHeight = 0f
    private var viewportCharacters = 0
    private var scrollbarViewWidth = 0
    private var scrollbarViewHeight = 0
    private var scrollbarDragTouchY = 0f
    private var scrubTargetChar = 0
    private var scrubJob: Job? = null
    private val scrollbarThumbRect = RectF()
    private val scrollbarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private var pendingBefore = DiskTextModel.Position(0, 0)
    private val pending = ArrayList<DiskTextModel.Replacement>()
    private var delivery: Job? = null
    private var rewindow: Job? = null
    private var released = false
    var message: (String) -> Unit = {}
    var progress: (Float?) -> Unit = {}
    var tool: (String) -> Unit = {}
    var onMentionQueryChange: (MentionQuery?) -> Unit = {}
    var bottomObstructionPx: Int = 0
    private val mentionHighlighter = SoraMentionHighlighter(this, scope)
    private var pendingAutoFocusKeyboard = false

    private fun notifyMentionQuery() {
        onMentionQueryChange(if (binding) null else extractSoraMentionQuery(markdownListsEnabled))
    }

    private fun resetMentionSpans() = mentionHighlighter.reset()

    private fun scheduleMentionSpans() = mentionHighlighter.schedule(markdownListsEnabled) { released }

    private fun requestFocusAndShowKeyboard() {
        requestFocusAndShowSoftKeyboard()
    }

    override fun getScrollMaxY(): Int = super.getScrollMaxY() + bottomObstructionPx

    override fun ensurePositionVisible(line: Int, column: Int, noAnimation: Boolean) {
        super.ensurePositionVisible(line, column, noAnimation)
        ensurePositionVisibleAboveObstruction(line, column, noAnimation, bottomObstructionPx)
    }

    private val freeze: (Boolean) -> Unit = { frozen ->
        setEditingAvailable(hostEditable && !frozen && !loading && !loadFailed && !blocked && !backpressure)
    }
    // Sora's setEditable(false) hides IME. An IO barrier is temporary, not a user dismissal.
    private fun setEditingAvailable(value: Boolean) {
        preservingIme = hostEditable && !released
        try { isEditable = value } finally { preservingIme = false }
    }
    override fun hideSoftInput() { if (!preservingIme) super.hideSoftInput() }
    override fun setLayoutBusy(busy: Boolean) {
        nativeLayoutBusy = busy
        super.setLayoutBusy(busy)
    }
    private val format: (String) -> Unit = { command ->
        when (command) {
            "undo" -> undo()
            "redo" -> redo()
            "paste" -> pasteText()
            "find", "outline" -> tool(command)
            else -> formatGlobal(command)
        }
    }
    init {
        setDisableSoftKbdIfHardKbdAvailable(false)
        setBackgroundColor(android.graphics.Color.TRANSPARENT)
        isLineNumberEnabled = false; isHighlightCurrentLine = false; isHighlightCurrentBlock = false
        isHighlightBracketPair = false; isDisplayLnPanel = false; isCursorAnimationEnabled = false
        setDividerWidth(0f); setTextSize(16f); setWordwrap(true, false, true)
        isVerticalScrollBarEnabled = false; isHorizontalScrollBarEnabled = false
        inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
        props.apply { autoIndent = false; symbolPairAutoCompletion = false; formatPastedText = false
            stickyScroll = false; drawSideBlockLine = false; maxIPCTextLength = 8192
            maxAccessibilityTextLength = 16_384; clipboardTextLengthLimit = 512 * 1024 }
        getComponent(EditorAutoCompletion::class.java).isEnabled = false
        subscribeEvent(ContentChangeEvent::class.java) { event, _ ->
            if (binding || event.action == ContentChangeEvent.ACTION_SET_NEW_TEXT || document == null) return@subscribeEvent
            if (pending.isEmpty()) pendingBefore = DiskTextModel.Position(anchor, caret)
            val position = start + event.changeStart.index
            listFences.invalidate(position)
            val removed = if (event.action == ContentChangeEvent.ACTION_DELETE) event.changedText.length else 0
            val inserted = if (event.action == ContentChangeEvent.ACTION_INSERT) event.changedText.toString() else ""
            pending.add(DiskTextModel.Replacement(position, position + removed, inserted))
            total += inserted.length - removed
            anchor = position + inserted.length; caret = anchor
            syncDocumentSelection()
            if (pending.size >= 48 || text.length > DiskTextModel.MAX_VIEW_CHARACTERS + 8192) { backpressure = true; setEditingAvailable(false) }
            if (delivery?.isActive != true) delivery = scope.launch { yield(); deliver() }
            notifyMentionQuery()
            scheduleMentionSpans()
        }
        subscribeEvent(SelectionChangeEvent::class.java) { event, _ ->
            if (binding || document == null) return@subscribeEvent
            // An endpoint outside the window remains global until the user actually moves it.
            if (event.left.index != oldLeft) anchor = start + event.left.index
            if (event.right.index != oldRight) caret = start + event.right.index
            oldLeft = event.left.index; oldRight = event.right.index
            syncDocumentSelection()
            notifyMentionQuery()
        }
        subscribeEvent(ScrollEvent::class.java) { _, _ ->
            if (!binding && !loading && !isRestoringScroll) {
                saveAnchor()
                maybeRewindow()
                scheduleMentionSpans()
            }
            triggerScrollbar()
        }
    }
    fun bind(value: ContinuousNoteDocument) {
        if (document === value) return
        check(value.disk != null)
        listFences.invalidate(0)
        document?.detachView(); value.attachView(); document = value
        anchor = value.selectionStart; caret = value.selectionEnd; total = value.disk.state.value.characters
        pendingAutoFocusKeyboard = value.autoFocusKeyboard
        value.autoFocusKeyboard = false
        value.onFreeze = freeze; value.onFormat = format
        value.disk.captureForExport = { deliverNow(final = true) }
        value.disk.deliverPending = { check(deliverNow()) { "Native edits are waiting for recovery" } }
        value.disk.onBackpressure = { value ->
            backpressure = value
            if (!value && pending.isNotEmpty()) deliverNow()
            freeze(document?.frozen != false)
        }
        val preloaded = value.initialSliceText
        if (preloaded != null) {
            val preloadedStart = value.initialSliceStart
            value.initialSliceText = null
            binding = true
            try {
                windowEpoch++
                start = preloadedStart
                setText(Content(preloaded).also { it.setUndoEnabled(false) }, true, null)
                resetMentionSpans()
                val a = (minOf(anchor, caret) - start).coerceIn(0, text.length)
                val b = (maxOf(anchor, caret) - start).coerceIn(0, text.length)
                val left = text.indexer.getCharPosition(a); val right = text.indexer.getCharPosition(b)
                setSelectionRegion(left.line, left.column, right.line, right.column, false)
                oldLeft = a; oldRight = b
                loadFailed = false
            } finally { binding = false }
            freeze(document?.frozen != false)
            scheduleMentionSpans()
            post {
                if (!released && document === value) {
                    if (pendingAutoFocusKeyboard) {
                        pendingAutoFocusKeyboard = false
                        requestFocusAndShowKeyboard()
                    }
                    if (isEditable) ensureSelectionVisible()
                    notifyMentionQuery()
                }
            }
        } else {
            rewindow = scope.launch { load(if (value.viewportStart == 0 && caret > 0) caret else value.viewportStart, false, caret) }
        }
    }
    private fun syncDocumentSelection() { document?.let { it.selectionStart = anchor; it.selectionEnd = caret } }
    private suspend fun deliver() { deliverNow() }
    private fun deliverNow(final: Boolean = false): Boolean {
        if (pending.isEmpty()) return true
        val batch = pending.toList()
        val accepted = session.record(batch, pendingBefore, DiskTextModel.Position(anchor, caret), final)
        if (accepted) { pending.clear(); backpressure = false; freeze(document?.frozen != false) }
        else { backpressure = true; setEditingAvailable(false) }
        return accepted
    }
    private fun visiblePosition(): Int {
        if (isRestoringScroll) return targetAnchorChar
        if (layout.rowCount == 0) return start
        val row = layout.getRowAt(firstVisibleRow.coerceIn(0, layout.rowCount - 1))
        return start + text.getCharIndex(row.lineIndex, row.startColumn)
    }
    private fun saveAnchor() {
        if (isRestoringScroll) return
        document?.let { it.viewportStart = visiblePosition(); it.scrollY = offsetY % rowHeight }
    }
    private fun maybeRewindow() {
        if (composing || loading || isRestoringScroll || isDraggingScrollbar || pending.isNotEmpty() || delivery?.isActive == true || document?.frozen != false) return
        val visible = visiblePosition()
        val margin = minOf(4096, maxOf(32, text.length / 5))
        if ((start > 0 && visible - start < margin) || (start + text.length < total && start + text.length - visible < margin * 2)) {
            if (rewindow?.isActive != true) rewindow = scope.launch { load(visible, true) }
        }
    }
    private suspend fun load(target: Int, keepScroll: Boolean, reveal: Int? = null,
        accept: () -> Boolean = { true }, onApplied: () -> Unit = {}, latestTarget: (() -> Int)? = null) {
        viewportMutex.withLock {
        if (released) return
        loading = true
        isRestoringScroll = true
        targetAnchorChar = target
        setEditingAvailable(false)
        try {
            delivery?.join(); check(pending.isEmpty()) { "Native edits need recovery before changing the viewport" }
            val previousVelocity = if (keepScroll && !scroller.isFinished) {
                val currV = scroller.currVelocity.toInt()
                if (scroller.finalY >= offsetY) currV else -currV
            } else 0
            val pixel = if (keepScroll) offsetY % rowHeight else if (reveal != null) document?.scrollY ?: 0 else 0
            val oldX = offsetX
            val scrubbing = isDraggingScrollbar && scrollbarPointerDown
            val windowBack = if (scrubbing) 1536 else 8192
            val windowSize = if (scrubbing) maxOf(4096, viewportCharacters * 2)
                .coerceAtMost(8192) else DiskTextModel.MAX_VIEW_CHARACTERS
            val maxBreaks = if (scrubbing) 96 else 512
            val data = session.execute { model ->
                extractBoundedViewportSlice(model, target, windowBack, windowSize, maxBreaks)
            }
            if (released) return
            if (!accept()) return
            binding = true
            try {
                windowEpoch++
                start = data.first; total = data.third
                setText(Content(data.second).also { it.setUndoEnabled(false) }, true, null)
                resetMentionSpans()
                val a = (minOf(anchor, caret) - start).coerceIn(0, text.length)
                val b = (maxOf(anchor, caret) - start).coerceIn(0, text.length)
                val left = text.indexer.getCharPosition(a); val right = text.indexer.getCharPosition(b)
                setSelectionRegion(left.line, left.column, right.line, right.column, false)
                oldLeft = a; oldRight = b
                loadFailed = false
            } finally { binding = false }
            scheduleMentionSpans()

            if (restoreAnchor(target, pixel, oldX, previousVelocity, reveal, accept, latestTarget)) {
                saveAnchor()
                onApplied()
            }
        } catch (cancel: CancellationException) { throw cancel }
        catch (_: Exception) {
            loadFailed = true
            isRestoringScroll = false
            message(context.getString(R.string.editor_viewport_unavailable))
        }
        finally {
            loading = false
            isRestoringScroll = false
            freeze(document?.frozen != false)
            if (pendingAutoFocusKeyboard && isEditable) {
                pendingAutoFocusKeyboard = false
                post {
                    if (!released && isEditable) requestFocusAndShowKeyboard()
                }
            }
            // Restart only after editability is restored: Sora returns null while blocked.
            if (!isDraggingScrollbar && isEditable && isFocused) post {
                if (!released && isEditable && isFocused) {
                    (context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).restartInput(this)
                }
            }
            triggerScrollbar()
        }
        }
    }
    private suspend fun nextViewportFrame() = suspendCancellableCoroutine<Unit> { continuation ->
        val callback = Runnable { if (continuation.isActive) continuation.resume(Unit) }
        postOnAnimation(callback)
        continuation.invokeOnCancellation { removeCallbacks(callback) }
    }
    private suspend fun restoreAnchor(target: Int, pixel: Int, x: Int, velocity: Int, reveal: Int?,
        accept: () -> Boolean = { true }, latestTarget: (() -> Int)? = null): Boolean {
        if (released) return false
        // setText starts asynchronous word-wrap layout. A callback from an older
        // window must never restore its position over a newer drag target.
        // A ready, reused window can move in this frame. Waiting another frame
        // and rejecting every newer finger position starves a continuous drag.
        var attempts = 0
        while (nativeLayoutBusy || layout.rowCount == 0 || layout.getLineNumberForRow(layout.rowCount - 1) + 1 != text.lineCount) {
            if (released) return false
            check(attempts++ < 120) { "The note layout did not become ready" }
            nextViewportFrame()
        }
        if (!accept()) return false
        val resolvedTarget = latestTarget?.invoke()?.takeIf { it in start..(start + text.length) } ?: target
        targetAnchorChar = resolvedTarget
        val local = (resolvedTarget - start).coerceIn(0, text.length)
        val position = text.indexer.getCharPosition(local)
        val y = if (resolvedTarget >= total) scrollMaxY else
            (layout.getCharLayoutOffset(position.line, position.column)[0].toInt() - rowHeight + pixel).coerceIn(0, scrollMaxY)
        scroller.forceFinished(true)
        scroller.startScroll(x.coerceIn(0, scrollMaxX), y, 0, 0, 0); scroller.abortAnimation()
        if (velocity != 0) scroller.fling(offsetX, y, 0, velocity, 0, scrollMaxX, 0, scrollMaxY, 0, 0)
        if (reveal != null) ensureSelectionVisible()
        isRestoringScroll = false
        invalidate()
        return true
    }

    private suspend fun seekScrollbar(target: Int, epoch: Long): Boolean {
        var reused = false
        viewportMutex.withLock {
            val end = start + text.length
            val margin = maxOf(4096, viewportCharacters * 2)
            if (!loading && !nativeLayoutBusy && (start == 0 || target >= start + 512) &&
                (end == total || target <= end - margin) && target in start..end) {
                isRestoringScroll = true
                targetAnchorChar = target
                try {
                    reused = restoreAnchor(target, 0, offsetX, 0, null,
                        accept = { epoch == scrubEpoch }, latestTarget = { scrubTargetChar })
                    if (reused) { saveAnchor(); loadFailed = false }
                } catch (cancel: CancellationException) { throw cancel }
                catch (_: Exception) {
                    loadFailed = true
                    message(context.getString(R.string.editor_viewport_unavailable))
                    return false
                }
                finally { isRestoringScroll = false }
            }
        }
        if (reused) return true
        var applied = false
        load(target, keepScroll = false,
            accept = { epoch == scrubEpoch }, onApplied = { applied = true }, latestTarget = { scrubTargetChar })
        return applied
    }
    private fun action(invalidateSyntax: Boolean = true, block: suspend () -> Unit) {
        val owner = document ?: return
        if (released || owner.frozen) return
        if (queuedActions >= 64) {
            message(context.getString(R.string.editor_actions_pending))
            return
        }
        // Join the preceding action instead of dropping clicks while it reloads the viewport.
        // pendingEdit always points to the tail, so Save waits for the entire accepted sequence.
        val previous = owner.pendingEdit
        queuedActions++
        owner.pendingEdit = scope.launch {
            try {
                previous?.join()
                rewindow?.join()
                if (released || document !== owner) return@launch
                blocked = true; setEditingAvailable(false)
                delivery?.join(); session.flush(); session.select(anchor, caret)
                if (invalidateSyntax) listFences.invalidate(0)
                block()
            } catch (cancel: CancellationException) { throw cancel }
            catch (_: Exception) { message(context.getString(R.string.editor_action_unchanged)) }
            finally {
                queuedActions--
                blocked = false; progress(null); freeze(owner.frozen)
                if (isEditable && isFocused) {
                    (context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).restartInput(this@DiskMarkdownView)
                }
            }
        }
    }
    override fun undo() { action { session.undo(); restoreModelSelection() } }
    override fun redo() { action { session.redo(); restoreModelSelection() } }
    override fun canUndo(): Boolean = document?.disk?.state?.value?.canUndo == true
    override fun canRedo(): Boolean = document?.disk?.state?.value?.canRedo == true
    private suspend fun restoreModelSelection(reload: Boolean = true) {
        session.state.value.let { anchor = it.anchor; caret = it.caret; total = it.characters }
        syncDocumentSelection()
        // If another rapid paste/edit is already queued behind this one, skip intermediate viewport reloads.
        if (queuedActions > 1) return
        if (!reload && anchor in start..start + text.length && caret in start..start + text.length) {
            val position = text.indexer.getCharPosition(caret - start)
            binding = true
            try {
                setSelectionRegion(position.line, position.column, position.line, position.column, true)
                oldLeft = caret - start; oldRight = oldLeft
            } finally { binding = false }
        } else load(caret, false, caret)
    }
    override fun selectAll() {
        anchor = 0; caret = total; syncDocumentSelection()
        binding = true
        try { super.selectAll(); oldLeft = cursor.left; oldRight = cursor.right } finally { binding = false }
    }
    private fun globalSelection() = minOf(anchor, caret) to maxOf(anchor, caret)
    private fun outsideSelection(): Boolean = globalSelection().let { it.first < start || it.second > start + text.length }
    private fun deleteAcrossWindow(before: Int, after: Int, codePoints: Boolean): Boolean {
        // Reject invalid/unbounded IME requests rather than deleting a different range.
        if (before !in 0..8192 || after !in 0..8192) return false
        val (left, right) = globalSelection()
        action {
            val range = session.execute { model ->
                if (left != right) left to right else {
                    val multiplier = if (codePoints) 2 else 1
                    val preceding = model.text((left - before * multiplier).coerceAtLeast(0), minOf(left, before * multiplier))
                    val following = model.text(right, minOf(model.status.characters - right, after * multiplier))
                    val from = if (codePoints) preceding.offsetByCodePoints(preceding.length,
                        -minOf(before, preceding.codePointCount(0, preceding.length))) else (preceding.length - before).coerceAtLeast(0)
                    val until = if (codePoints) following.offsetByCodePoints(0,
                        minOf(after, following.codePointCount(0, following.length))) else minOf(after, following.length)
                    (left - preceding.length + from) to (right + until)
                }
            }
            session.replace(range.first, range.second, java.io.StringReader("")); restoreModelSelection()
        }
        return true
    }
    private fun crossesWindow(before: Int, after: Int, codePoints: Boolean = false): Boolean {
        val (left, right) = globalSelection()
        val scale = if (codePoints) 2L else 1L
        return outsideSelection() || left.toLong() - before * scale < start || right.toLong() + after * scale > start + text.length
    }
    override fun copyText() = copyText(false)
    override fun copyText(shouldCopyLine: Boolean) {
        val (from, until) = globalSelection()
        if (from == until) { super.copyText(shouldCopyLine); return }
        if (until - from > DiskTextModel.MAX_VIEW_CHARACTERS) { message(context.getString(R.string.editor_disk_clipboard_selection_large)); return }
        action {
            val selected = session.execute { it.text(from, until - from) }
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            clipboard.setPrimaryClip(android.content.ClipData.newPlainText(context.getString(R.string.app_name), selected))
            message(context.getString(R.string.survey_ui_copied))
        }
    }
    override fun cutText() {
        val (from, until) = globalSelection()
        if (from == until) return
        if (until - from > DiskTextModel.MAX_VIEW_CHARACTERS) { message(context.getString(R.string.editor_cut_selection_large)); return }
        action {
            val selected = session.execute { it.text(from, until - from) }
            (context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager)
                .setPrimaryClip(android.content.ClipData.newPlainText(context.getString(R.string.app_name), selected))
            session.replace(from, until, java.io.StringReader("")); restoreModelSelection()
        }
    }
    override fun pasteText() {
        action {
            val context = currentCoroutineContext()
            val value = withContext(Dispatchers.IO) {
                val clip = (this@DiskMarkdownView.context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).primaryClip
                clip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(this@DiskMarkdownView.context)
            } ?: return@action
            replaceGlobal(value, context)
        }
    }
    override fun pasteText(value: CharSequence?) { if (value != null) action { replaceGlobal(value, currentCoroutineContext()) } }
    private suspend fun replaceGlobal(value: CharSequence, cancellation: kotlin.coroutines.CoroutineContext) {
        val (from, until) = globalSelection()
        val showProgressBar = value.length >= 131_072
        if (showProgressBar) progress(0f)
        val reader = object : Reader() {
            var position = 0
            override fun read(chars: CharArray, offset: Int, length: Int): Int {
                cancellation.ensureActive()
                if (position == value.length) return -1
                val count = minOf(length, value.length - position)
                repeat(count) { chars[offset + it] = value[position + it] }; position += count
                if (showProgressBar && position % 65_536 < count) post { progress(position.toFloat() / value.length.coerceAtLeast(1)) }
                return count
            }
            override fun close() = Unit
        }
        session.replace(from, until, reader); restoreModelSelection()
    }
    fun highlightMatches(query: String) {
        if (query.isBlank()) {
            clearSearch()
            return
        }
        try {
            searcher.search(query, io.github.rosemoe.sora.widget.EditorSearcher.SearchOptions(true, false))
        } catch (_: Exception) {}
    }

    fun clearSearch() {
        try {
            if (searcher.hasQuery()) {
                searcher.stopSearch()
            }
        } catch (_: Exception) {}
        postInvalidate()
    }

    fun jumpToCharacter(position: Int) { action { session.select(position, position); restoreModelSelection() } }
    fun find(query: String, backwards: Boolean = false, replacement: String? = null, all: Boolean = false) {
        if (query.isEmpty()) return
        highlightMatches(query)
        action {
            val cancellation = currentCoroutineContext()
            if (all && replacement != null) {
                val count = session.execute { it.replaceAll(query, replacement) { cancellation.ensureActive() } }
                message(context.resources.getQuantityString(R.plurals.editor_matches_replaced, count, count))
                restoreModelSelection()
            } else {
                val from = if (backwards) minOf(anchor, caret) else maxOf(anchor, caret)
                val match = session.execute { it.find(query, from, backwards) { cancellation.ensureActive() } }
                if (match == null) message(context.getString(R.string.editor_search_no_matches))
                else {
                    if (replacement != null) session.replace(match, match + query.length, java.io.StringReader(replacement))
                    else session.select(match, match + query.length)
                    restoreModelSelection()
                }
            }
        }
    }
    private fun formatGlobal(command: String) {
        if (command.startsWith("replace_mention:")) {
            val payload = command.removePrefix("replace_mention:")
            val sep = payload.indexOf(':')
            if (sep >= 0) {
                val deleteCount = payload.substring(0, sep).toIntOrNull()?.coerceAtLeast(0) ?: 0
                val rawInsertion = payload.substring(sep + 1)
                action {
                    val (from, to) = globalSelection()
                    val replaceFrom = (from - deleteCount).coerceAtLeast(0)
                    session.execute { model ->
                        val prevChar = if (replaceFrom > 0) model.text(replaceFrom - 1, 1).firstOrNull() else null
                        val nextChar = if (to < model.status.characters) model.text(to, 1).firstOrNull() else null
                        val insertion = normalizeContinuousMentionInsertion(rawInsertion, prevChar, nextChar)
                        val caretPos = replaceFrom + insertion.length
                        model.replace(replaceFrom, to, insertion, DiskTextModel.Position(caretPos, caretPos))
                    }
                    restoreModelSelection(reload = true)
                    post { if (!released) notifyMentionQuery() }
                }
                return
            }
        }
        if (command.startsWith("insert_text:")) {
            val insertion = command.removePrefix("insert_text:")
            action {
                val (from, to) = globalSelection()
                session.execute { model ->
                    val caret = from + insertion.length
                    model.replace(from, to, insertion, DiskTextModel.Position(caret, caret))
                }
                restoreModelSelection(reload = true)
            }
            return
        }
        if (command.startsWith("table:")) {
            action {
                val position = globalSelection().first
                val cancellation = kotlinx.coroutines.currentCoroutineContext()
                try {
                    val selectionOnly = session.execute { model ->
                        val edit = com.hanan_bhatti.cobalt.notes.MarkdownTableEdits.plan(model.status.characters, position, command,
                            model::text, { context.getString(R.string.editor_table_column_title, it) },
                            { cancellation.ensureActive() })
                        if (edit.selectionOnly) model.select(edit.caret, edit.caret)
                        else model.replace(edit.start, edit.end, edit.text, DiskTextModel.Position(edit.caret, edit.caret))
                        edit.selectionOnly
                    }
                    restoreModelSelection(reload = !selectionOnly)
                } catch (failure: IllegalArgumentException) { message(failure.editorEditMessage(context, R.string.editor_table_unchanged)) }
            }
            return
        }
        val pair = when(command) { "Bold" -> "**" to "**"; "Italic" -> "_" to "_"; "Strikethrough" -> "~~" to "~~"
            "CodeInline" -> "`" to "`"; "CodeBlock" -> "```\n" to "\n```"; "Link" -> "[" to "](https://example.com)"; else -> null }
        if (pair != null) action {
            val (from, until) = globalSelection()
            session.execute { model ->
                if (command == "Link" && from == until) {
                    val placeholder = context.getString(R.string.editor_link_placeholder)
                    model.replace(from, until, "${pair.first}$placeholder${pair.second}",
                        DiskTextModel.Position(from + 1, from + 1 + placeholder.length))
                }
                else model.replaceBatch(listOf(DiskTextModel.Replacement(until, until, pair.second), DiskTextModel.Replacement(from, from, pair.first)),
                    after = DiskTextModel.Position(from + pair.first.length, until + pair.first.length))
            }
            restoreModelSelection()
        } else {
            val prefix = when(command) { "Heading1" -> "# "; "Heading2" -> "## "; "Heading3" -> "### "; "Quote" -> "> "; "BulletList" -> "- "; "NumberedList" -> "1. "; "Checklist" -> "- [ ] "; else -> return }
            action {
                val from = globalSelection().first
                val preceding = session.execute { if (from == 0) "" else it.text(from - 1, 1) }
                session.execute { it.replace(from, from, (if (from > 0 && preceding != "\n" && preceding != "\r") "\n" else "") + prefix) }
                restoreModelSelection()
            }
        }
    }
    private fun assistList(backspace: Boolean): Boolean {
        if (!markdownListsEnabled || skipListAssistance || !isEditable || anchor != caret ||
            (backspace && composing) || text.getColumnCount(cursor.leftLine) > MarkdownListEditing.MAX_LINE_CHARACTERS) return false
        val visible = text.getLineString(cursor.leftLine)
        if (!MarkdownListEditing.canHandle(visible, cursor.leftColumn, backspace)) return false
        val position = caret
        action(invalidateSyntax = false) {
            val cancellation = currentCoroutineContext()
            session.execute { model ->
                val around = MarkdownListEditing.around(model.status.characters, position, model::text)
                val edit = around?.let { (lineStart, line) ->
                    val fenced = listFences.inside(position, model::text) { cancellation.ensureActive() }
                    if (backspace) MarkdownListEditing.backspace(line, position - lineStart, lineStart, fenced)
                    else MarkdownListEditing.enter(line, position - lineStart, lineStart, fenced)
                } ?: MarkdownListEditing.Edit(if (backspace) position - 1 else position, position,
                    if (backspace) "" else "\n", if (backspace) position - 1 else position + 1)
                model.replace(edit.start, edit.end, edit.text, DiskTextModel.Position(edit.caret, edit.caret))
                listFences.invalidate(edit.start)
            }
            restoreModelSelection()
        }
        return true
    }
    override fun commitText(value: CharSequence, applyAutoIndent: Boolean, applySymbolCompletion: Boolean) {
        if (value.toString() == "\n" && assistList(false)) return
        super.commitText(value, applyAutoIndent, applySymbolCompletion)
    }

    override fun onCreateInputConnection(outAttrs: EditorInfo): InputConnection? {
        val delegate = super.onCreateInputConnection(outAttrs) ?: return null
        val epoch = windowEpoch
        return object : InputConnectionWrapper(delegate, false) {
            override fun commitText(value: CharSequence?, newCursorPosition: Int): Boolean {
                if (released || epoch != windowEpoch || !isEditable) return false
                composing = false
                if (value?.toString() == "\n" && assistList(false)) return true
                if (value != null && (outsideSelection() || value.length > 8192)) { pasteText(value); return true }
                return super.commitText(value, newCursorPosition)
            }
            override fun setComposingText(value: CharSequence?, newCursorPosition: Int): Boolean {
                if (released || epoch != windowEpoch || !isEditable) return false
                if (outsideSelection()) { if (value != null) pasteText(value); return value != null }
                composing = true; return super.setComposingText(value, newCursorPosition)
            }
            override fun finishComposingText(): Boolean { if (released || epoch != windowEpoch) return false; composing = false; val result = super.finishComposingText(); post { maybeRewindow() }; return result }
            override fun deleteSurroundingText(beforeLength: Int, afterLength: Int): Boolean {
                if (released || epoch != windowEpoch || !isEditable) return false
                if (beforeLength < 0 || afterLength < 0) return false
                if (beforeLength == 1 && afterLength == 0 && assistList(true)) return true
                if (crossesWindow(beforeLength, afterLength)) return deleteAcrossWindow(beforeLength, afterLength, false)
                return super.deleteSurroundingText(beforeLength, afterLength)
            }
            override fun deleteSurroundingTextInCodePoints(beforeLength: Int, afterLength: Int): Boolean {
                if (released || epoch != windowEpoch || !isEditable) return false
                if (beforeLength < 0 || afterLength < 0) return false
                if (beforeLength == 1 && afterLength == 0 && assistList(true)) return true
                if (crossesWindow(beforeLength, afterLength, true)) return deleteAcrossWindow(beforeLength, afterLength, true)
                return super.deleteSurroundingTextInCodePoints(beforeLength, afterLength)
            }
            override fun setSelection(start: Int, end: Int): Boolean {
                if (released || epoch != windowEpoch || !isEditable) return false
                if (start !in 0..text.length || end !in 0..text.length) return false
                val result = super.setSelection(start, end)
                if (result) { anchor = this@DiskMarkdownView.start + start; caret = this@DiskMarkdownView.start + end; syncDocumentSelection() }
                return result
            }
            override fun getSelectedText(flags: Int): CharSequence? = if (released || epoch != windowEpoch || outsideSelection()) null else super.getSelectedText(flags)
            override fun getTextBeforeCursor(length: Int, flags: Int): CharSequence? =
                if (released || epoch != windowEpoch || globalSelection().first < start) null else super.getTextBeforeCursor(length.coerceIn(0, 8192), flags)
            override fun getTextAfterCursor(length: Int, flags: Int): CharSequence? =
                if (released || epoch != windowEpoch || globalSelection().second > start + text.length) null else super.getTextAfterCursor(length.coerceIn(0, 8192), flags)
        }
    }
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (!released && hostEditable && event.isCtrlPressed && !event.isAltPressed &&
            (keyCode == KeyEvent.KEYCODE_Z || keyCode == KeyEvent.KEYCODE_Y)) {
            if (keyCode == KeyEvent.KEYCODE_Y || event.isShiftPressed) redo() else undo()
            return true
        }
        if (keyCode == KeyEvent.KEYCODE_DEL && !event.isCtrlPressed && !event.isAltPressed && assistList(true)) return true
        if (keyCode == KeyEvent.KEYCODE_ENTER && !event.isShiftPressed && !event.isCtrlPressed && !event.isAltPressed && assistList(false)) return true

        if (!released && isEditable && !event.isCtrlPressed && !event.isAltPressed && !event.isMetaPressed &&
            (keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT)) {
            val backwards = keyCode == KeyEvent.KEYCODE_DPAD_LEFT
            if (outsideSelection() || (backwards && caret <= start && start > 0) ||
                (!backwards && caret >= start + text.length && caret < total)) {
                val previousAnchor = anchor
                val previousCaret = caret
                val (left, right) = globalSelection()
                action {
                    val position = session.execute { model ->
                        when {
                            !event.isShiftPressed && left != right -> if (backwards) left else right
                            backwards -> {
                                val chars = model.text((previousCaret - 2).coerceAtLeast(0), minOf(previousCaret, 2))
                                previousCaret - if (chars.isEmpty()) 0 else Character.charCount(chars.codePointBefore(chars.length))
                            }
                            else -> {
                                val chars = model.text(previousCaret, minOf(2, model.status.characters - previousCaret))
                                previousCaret + if (chars.isEmpty()) 0 else Character.charCount(chars.codePointAt(0))
                            }
                        }
                    }
                    session.select(if (event.isShiftPressed) previousAnchor else position, position)
                    restoreModelSelection()
                }
                return true
            }
        }
        if (!released && isEditable && (keyCode == KeyEvent.KEYCODE_DEL || keyCode == KeyEvent.KEYCODE_FORWARD_DEL)) {
            val before = if (keyCode == KeyEvent.KEYCODE_DEL) 1 else 0
            val after = 1 - before
            if (crossesWindow(before, after, true)) return deleteAcrossWindow(before, after, true)
        }
        if (!released && isEditable && outsideSelection() && !event.isCtrlPressed && !event.isAltPressed && !event.isMetaPressed &&
            event.unicodeChar != 0 && Character.isValidCodePoint(event.unicodeChar)) {
            pasteText(String(Character.toChars(event.unicodeChar))); return true
        }
        val previous = skipListAssistance
        skipListAssistance = event.isShiftPressed || event.isCtrlPressed || event.isAltPressed
        return try { super.onKeyDown(keyCode, event) } finally { skipListAssistance = previous }
    }

    private fun triggerScrollbar() {
        scrollbarFadeJob?.cancel()
        scrollbarAlpha = 1f
        invalidate()
        if (!isDraggingScrollbar) {
            scrollbarFadeJob = scope.launch {
                delay(1500)
                val steps = 8
                for (i in (steps - 1) downTo 0) {
                    delay(25)
                    scrollbarAlpha = i.toFloat() / steps
                    invalidate()
                }
                scrollbarAlpha = 0f
                invalidate()
            }
        }
    }

    private fun updateScrollbarThumbRect(): RectF {
        val viewHeight = height.toFloat()
        val viewWidth = width.toFloat()
        if (viewHeight <= 0f || viewWidth <= 0f || total <= 0) {
            scrollbarThumbRect.setEmpty()
            return scrollbarThumbRect
        }
        if (!nativeLayoutBusy && !loading && start == 0 && text.length >= total && layout.layoutHeight <= height) {
            scrollbarThumbRect.setEmpty()
            return scrollbarThumbRect
        }

        val minThumbHeight = dpUnit * 48f
        val trackWidth = dpUnit * if (isDraggingScrollbar) 8f else 4f
        val marginRight = dpUnit * 3f

        if (scrollbarViewWidth != width || scrollbarViewHeight != height) {
            scrollbarViewWidth = width; scrollbarViewHeight = height; viewportCharacters = 0
        }
        if (viewportCharacters == 0 && !nativeLayoutBusy && !loading && layout.rowCount > 0) {
            val first = layout.getRowAt(firstVisibleRow.coerceIn(0, layout.rowCount - 1))
            val last = layout.getRowAt(lastVisibleRow.coerceIn(0, layout.rowCount - 1))
            viewportCharacters = (text.getCharIndex(last.lineIndex, last.endColumn) -
                text.getCharIndex(first.lineIndex, first.startColumn)).coerceAtLeast(1)
        }
        val docRatio = (viewportCharacters.toFloat() / total.coerceAtLeast(1)).coerceIn(0f, 1f)
        val thumbHeight = (if (isDraggingScrollbar) scrubThumbHeight else viewHeight * docRatio)
            .coerceIn(minThumbHeight.coerceAtMost(viewHeight), viewHeight)
        val scrollableChars = maxOf(1, total - viewportCharacters)
        val globalPos = if (isRestoringScroll) targetAnchorChar else visiblePosition()
        val progress = if (isDraggingScrollbar) {
            scrubFraction
        } else if (start + text.length >= total && offsetY >= scrollMaxY) {
            1f
        } else {
            (globalPos.toFloat() / scrollableChars).coerceIn(0f, 1f)
        }

        val trackHeight = viewHeight - thumbHeight
        val thumbTop = progress * trackHeight
        val thumbRight = viewWidth - marginRight
        val thumbLeft = thumbRight - trackWidth

        scrollbarThumbRect.set(thumbLeft, thumbTop, thumbRight, thumbTop + thumbHeight)
        return scrollbarThumbRect
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        drawGlobalScrollBar(canvas)
    }

    private fun drawGlobalScrollBar(canvas: Canvas) {
        if (scrollbarAlpha <= 0f || total <= 0) return
        val rect = updateScrollbarThumbRect()
        if (rect.isEmpty) return

        val thumbColor = if (isDraggingScrollbar) {
            colorScheme.getColor(EditorColorScheme.SELECTION_HANDLE)
        } else {
            colorScheme.getColor(EditorColorScheme.SCROLL_BAR_THUMB)
        }

        val baseAlpha = Color.alpha(thumbColor).takeIf { it > 0 } ?: 200
        val alphaInt = (baseAlpha * scrollbarAlpha).toInt().coerceIn(0, 255)
        scrollbarPaint.color = (thumbColor and 0x00FFFFFF) or (alphaInt shl 24)

        val save = canvas.save()
        canvas.translate(offsetX.toFloat(), offsetY.toFloat())
        try {
            val radius = rect.width() / 2f
            canvas.drawRoundRect(rect, radius, radius, scrollbarPaint)
        } finally {
            canvas.restoreToCount(save)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (released) return super.onTouchEvent(event)
        val rect = updateScrollbarThumbRect()

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val isNearTrack = scrollbarAlpha > 0.05f && event.x >= width - dpUnit * 48f
                val isNearThumb = isNearTrack && event.y >= rect.top - dpUnit * 20f && event.y <= rect.bottom + dpUnit * 20f

                if (isNearThumb || (isNearTrack && !rect.isEmpty)) {
                    isDraggingScrollbar = true
                    scrollbarPointerDown = true
                    loadFailed = false
                    scrubEpoch++
                    scrubJob?.cancel()
                    scrubThumbHeight = rect.height()
                    scroller.forceFinished(true)
                    scrollbarDragTouchY = if (isNearThumb) event.y - rect.top else rect.height() / 2f
                    parent?.requestDisallowInterceptTouchEvent(true)
                    triggerScrollbar()
                    handleScrollbarDrag(event.y)
                    return true
                }
            }
            MotionEvent.ACTION_MOVE -> {
                if (isDraggingScrollbar) {
                    parent?.requestDisallowInterceptTouchEvent(true)
                    triggerScrollbar()
                    handleScrollbarDrag(event.y)
                    return true
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (isDraggingScrollbar) {
                    scrollbarPointerDown = false
                    triggerScrollbar()
                    invalidate()
                    return true
                }
            }
        }
        return super.onTouchEvent(event)
    }

    private fun handleScrollbarDrag(touchY: Float) {
        val viewHeight = height.toFloat()
        val thumbHeight = scrollbarThumbRect.height()
        val trackHeight = viewHeight - thumbHeight
        if (trackHeight <= 0f || total <= 0) return

        val newThumbTop = (touchY - scrollbarDragTouchY).coerceIn(0f, trackHeight)
        val progress = (newThumbTop / trackHeight).coerceIn(0f, 1f)
        val target = if (progress == 1f) total else (progress * (total - viewportCharacters).coerceAtLeast(1)).toInt().coerceIn(0, total)
        scrubFraction = progress
        scrubTargetChar = target
        invalidate()

        if (scrubJob?.isActive != true) {
            val epoch = scrubEpoch
            scrubJob = scope.launch {
                try {
                    rewindow?.cancelAndJoin()
                    var applied = visiblePosition()
                    while (isActive && epoch == scrubEpoch) {
                        nextViewportFrame()
                        val current = scrubTargetChar
                        if (current != applied) {
                            if (seekScrollbar(current, epoch)) applied = current
                            else if (loadFailed) break
                        }
                        if (!scrollbarPointerDown && applied == scrubTargetChar) {
                            if (total > text.length && text.length < DiskTextModel.MAX_VIEW_CHARACTERS / 2) {
                                load(applied, keepScroll = false, accept = { epoch == scrubEpoch })
                            } else {
                                nextViewportFrame()
                            }
                            break
                        }
                    }
                } finally {
                    if (epoch == scrubEpoch) {
                        isDraggingScrollbar = false; scrollbarPointerDown = false
                        parent?.requestDisallowInterceptTouchEvent(false)
                        saveAnchor(); triggerScrollbar()
                        if (!released && isEditable && isFocused) {
                            (context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).restartInput(this@DiskMarkdownView)
                        }
                    }
                }
            }
        }
    }

    fun setHostEditable(value: Boolean) { hostEditable = value; freeze(document?.frozen != false) }
    fun cancelPaste() { document?.pendingEdit?.cancel() }
    fun applyColors(background: Int, foreground: Int, accent: Int, muted: Int, selection: Int) {
        val matchedDim = android.graphics.Color.argb(
            40,
            android.graphics.Color.red(accent),
            android.graphics.Color.green(accent),
            android.graphics.Color.blue(accent)
        )
        val activeBright = android.graphics.Color.argb(
            120,
            android.graphics.Color.red(accent),
            android.graphics.Color.green(accent),
            android.graphics.Color.blue(accent)
        )
        colorScheme.apply {
            setColor(EditorColorScheme.WHOLE_BACKGROUND, background)
            setColor(EditorColorScheme.TEXT_NORMAL, foreground)
            setColor(EditorColorScheme.TEXT_SELECTED, foreground)
            setColor(EditorColorScheme.SELECTION_INSERT, accent)
            setColor(EditorColorScheme.SELECTION_HANDLE, accent)
            setColor(EditorColorScheme.SELECTED_TEXT_BACKGROUND, activeBright)
            setColor(EditorColorScheme.MATCHED_TEXT_BACKGROUND, matchedDim)
            setColor(EditorColorScheme.MATCHED_TEXT_BORDER, android.graphics.Color.TRANSPARENT)
            setColor(EditorColorScheme.KEYWORD, accent)
            setColor(EditorColorScheme.LITERAL, muted)
            setColor(EditorColorScheme.COMMENT, ColorUtils.setAlphaComponent(muted, 96))
            setColor(EditorColorScheme.SCROLL_BAR_THUMB, muted)
            setColor(EditorColorScheme.SCROLL_BAR_TRACK, android.graphics.Color.TRANSPARENT)
            setColor(EditorColorScheme.TEXT_ACTION_WINDOW_BACKGROUND, background)
            setColor(EditorColorScheme.TEXT_ACTION_WINDOW_ICON_COLOR, foreground)
        }
        scheduleMentionSpans()
        invalidate()
    }
    fun dispose() {
        if (released) return
        released = true
        onMentionQueryChange(null)
        mentionHighlighter.reset()
        isDraggingScrollbar = false
        scrollbarFadeJob?.cancel()
        scrubJob?.cancel()
        saveAnchor()
        document?.let {
            deliverNow(final = true)
            it.onFormat = null; it.onFreeze = null; it.disk?.deliverPending = null; it.disk?.captureForExport = null; it.disk?.onBackpressure = null; it.detachView()
        }
        document = null; scope.cancel(); release()
    }
}
