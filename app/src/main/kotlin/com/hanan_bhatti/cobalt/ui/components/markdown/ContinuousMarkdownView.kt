package com.hanan_bhatti.cobalt.ui.components.markdown

import android.content.Context
import com.hanan_bhatti.cobalt.R
import android.graphics.Typeface
import android.view.KeyEvent
import android.text.InputType
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputConnectionWrapper
import androidx.core.graphics.ColorUtils
import com.hanan_bhatti.cobalt.notes.ContinuousNoteDocument
import com.hanan_bhatti.cobalt.notes.MentionQuery
import com.hanan_bhatti.cobalt.notes.ContinuousTextSearch
import com.hanan_bhatti.cobalt.notes.ContinuousEditorCapacity
import com.hanan_bhatti.cobalt.notes.EditorCapacityException
import com.hanan_bhatti.cobalt.notes.EditorEditFailure
import com.hanan_bhatti.cobalt.notes.editorEditMessage
import com.hanan_bhatti.cobalt.notes.TextUtf8InputStream
import com.hanan_bhatti.cobalt.notes.NoteEditorWindows
import com.hanan_bhatti.cobalt.notes.NoteSizePolicy
import com.hanan_bhatti.cobalt.notes.NoteTextSlice
import com.hanan_bhatti.cobalt.ui.components.notes.FormatType
import io.github.rosemoe.sora.event.ContentChangeEvent
import io.github.rosemoe.sora.event.ScrollEvent
import io.github.rosemoe.sora.event.SelectionChangeEvent
import io.github.rosemoe.sora.widget.CodeEditor
import io.github.rosemoe.sora.widget.component.EditorAutoCompletion
import io.github.rosemoe.sora.widget.schemes.EditorColorScheme
import kotlinx.coroutines.*

internal fun CodeEditor.ensurePositionVisibleAboveObstruction(
    line: Int,
    column: Int,
    noAnimation: Boolean,
    bottomObstructionPx: Int
) {
    if (bottomObstructionPx <= 0 || layout == null) return
    val yOffset = layout.getCharLayoutOffset(line, column)[0]
    val currentScroller = scroller ?: return
    val currFinalY = if (currentScroller.isFinished) offsetY else currentScroller.finalY
    val safeBottom = height - bottomObstructionPx
    if (safeBottom > 0 && yOffset > safeBottom + currFinalY) {
        val targetY = (yOffset - safeBottom + rowHeight).toInt().coerceIn(0, scrollMaxY)
        if (targetY > currFinalY) {
            if (noAnimation) {
                currentScroller.startScroll(offsetX, targetY, 0, 0, 0)
                currentScroller.abortAnimation()
            } else {
                currentScroller.forceFinished(true)
                currentScroller.startScroll(offsetX, offsetY, 0, targetY - offsetY)
            }
            invalidate()
        }
    }
}

/** One fixed-height native editing surface: one IME connection and selection for the whole note. */
internal class ContinuousMarkdownView(context: Context) : CodeEditor(context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    var markdownListsEnabled = true
    private val listFences = com.hanan_bhatti.cobalt.notes.MarkdownFenceIndex()
    private var skipListAssistance = false
    private var composing = false
    private var document: ContinuousNoteDocument? = null
    private var paste: Job? = null
    private var finding: Job? = null
    private var binding = false
    private var changed: () -> Unit = {}
    var message: (String) -> Unit = {}
    var pasteProgress: (Float?) -> Unit = {}
    var onTool: (String) -> Unit = {}
    var onMentionQueryChange: (MentionQuery?) -> Unit = {}
    var bottomObstructionPx: Int = 0
    private var preservingIme = false
    private val mentionHighlighter = SoraMentionHighlighter(this, scope)

    private fun notifyMentionQuery() {
        onMentionQueryChange(if (binding) null else extractSoraMentionQuery(markdownListsEnabled))
    }

    private fun scheduleMentionSpans() = mentionHighlighter.schedule(markdownListsEnabled) { isReleased }

    override fun getScrollMaxY(): Int = super.getScrollMaxY() + bottomObstructionPx

    override fun ensurePositionVisible(line: Int, column: Int, noAnimation: Boolean) {
        super.ensurePositionVisible(line, column, noAnimation)
        ensurePositionVisibleAboveObstruction(line, column, noAnimation, bottomObstructionPx)
    }
    private fun setEditingAvailable(value: Boolean) {
        preservingIme = document != null && document?.frozen == false
        try { isEditable = value } finally { preservingIme = false }
    }
    override fun hideSoftInput() { if (!preservingIme) super.hideSoftInput() }
    private val freeze: (Boolean) -> Unit = { setEditingAvailable(!it && paste?.isActive != true) }
    private val format: (String) -> Unit = { command ->
        if (document?.pendingEdit?.isActive != true) when (command) {
            "undo" -> if (canUndo() && isEditable) undo()
            "redo" -> if (canRedo() && isEditable) redo()
            "find", "outline" -> onTool(command)
            "paste" -> pasteText()
            else -> if (isEditable) formatSelection(command)
        }
    }

    init {
        setDisableSoftKbdIfHardKbdAvailable(false)
        setBackgroundColor(android.graphics.Color.TRANSPARENT)
        isLineNumberEnabled = false
        isHighlightCurrentLine = false
        isHighlightCurrentBlock = false
        isHighlightBracketPair = false
        isDisplayLnPanel = false
        isCursorAnimationEnabled = false
        setDividerWidth(0f)
        setTextSize(16f)
        setTypefaceText(Typeface.DEFAULT)
        setWordwrap(true, false, true)
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        props.apply {
            autoIndent = false
            symbolPairAutoCompletion = false
            formatPastedText = false
            stickyScroll = false
            drawSideBlockLine = false
            maxIPCTextLength = 16_384
            maxAccessibilityTextLength = 16_384
            clipboardTextLengthLimit = 512 * 1024
        }
        getComponent(EditorAutoCompletion::class.java).isEnabled = false
        subscribeEvent(ContentChangeEvent::class.java) { event, _ ->
            listFences.invalidate(event.changeStart.index)
            if (event.action != ContentChangeEvent.ACTION_SET_NEW_TEXT && document != null) {
                val doc = document!!
                val previous = doc.byteLength
                val part = event.changedText
                val splitSurrogate = part.isNotEmpty() && (Character.isLowSurrogate(part[0]) || Character.isHighSurrogate(part[part.length - 1]))
                doc.byteLength = if (previous != null && part.length <= 8192 && !splitSurrogate) {
                    val count = NoteEditorWindows.utf8Bytes(event.changedText)
                    previous + if (event.action == ContentChangeEvent.ACTION_INSERT) count else -count
                } else null // A large deletion is counted in a worker, never by scanning it on Main.
                if (!event.isCausedByUndoManager) {
                    doc.undoPressure += part.length.toLong() * 2
                    if (doc.undoPressure > NoteSizePolicy.EDITOR_UNDO_PRESSURE_BYTES) {
                        // Keep the active undo transaction, discard older retained character buffers.
                        // A single very large transaction can still exceed this pressure threshold.
                        text.setMaxUndoStackSize(1)
                        text.setMaxUndoStackSize(com.hanan_bhatti.cobalt.notes.PieceTable.MAX_UNDO_OPERATIONS)
                        doc.undoPressure = 0
                        if (!doc.undoTrimNotified) {
                            doc.undoTrimNotified = true
                            message(context.getString(R.string.editor_undo_memory))
                        }
                    }
                }
                doc.recordEdit(event.changeStart.index,
                    if (event.action == ContentChangeEvent.ACTION_DELETE) part.length else 0,
                    if (event.action == ContentChangeEvent.ACTION_INSERT) part else "")
                changed()
                notifyMentionQuery()
                scheduleMentionSpans()
            }
        }
        subscribeEvent(SelectionChangeEvent::class.java) { event, _ ->
            if (!binding) {
                document?.let { it.selectionStart = event.left.index; it.selectionEnd = event.right.index }
                notifyMentionQuery()
            }
        }
        subscribeEvent(ScrollEvent::class.java) { _, _ ->
            if (!binding) {
                document?.let { it.scrollX = offsetX; it.scrollY = offsetY }
                scheduleMentionSpans()
            }
        }
    }

    fun bind(value: ContinuousNoteDocument, onChange: () -> Unit) {
        changed = onChange
        if (document === value) return
        val start = value.selectionStart
        val end = value.selectionEnd
        val x = value.scrollX
        val y = value.scrollY
        val shouldAutoFocus = value.autoFocusKeyboard
        value.autoFocusKeyboard = false
        val previousDocument = document
        value.attachView()
        listFences.invalidate(0)
        document = value
        binding = true
        try {
            setText(value.content, true, null)
            mentionHighlighter.reset()
            if (start != 0 || end != 0) {
                val left = value.content.indexer.getCharPosition(start.coerceIn(0, value.content.length))
                val right = value.content.indexer.getCharPosition(end.coerceIn(0, value.content.length))
                setSelectionRegion(left.line, left.column, right.line, right.column, false)
            }
        } finally { binding = false }
        previousDocument?.detachView()
        value.onFreeze = freeze
        value.onFormat = format
        freeze(value.frozen)
        scheduleMentionSpans()
        // Restore cursor/selection without forcing the keyboard open when returning from another screen.
        post {
            if (!isReleased && document === value) {
                if (shouldAutoFocus && isEditable) requestFocusAndShowSoftKeyboard()
                if (x == 0 && y == 0 && end > 0 && value.revision == 0L) revealInitialSelection(value)
                else restoreViewport(x, y, value)
                notifyMentionQuery()
            }
        }
    }

    private fun revealInitialSelection(expected: ContinuousNoteDocument, attempt: Int = 0) {
        if (isReleased || document !== expected || expected.frozen) return
        if (isEditable) ensureSelectionVisible()
        else if (attempt < 120) postDelayed({ revealInitialSelection(expected, attempt + 1) }, 16)
    }

    private fun restoreViewport(x: Int, y: Int, expected: ContinuousNoteDocument, attempt: Int = 0) {
        if (isReleased || document !== expected) return
        if (layout.layoutHeight < y && attempt < 60) {
            postDelayed({ restoreViewport(x, y, expected, attempt + 1) }, 16)
            return
        }
        scroller.forceFinished(true)
        scroller.startScroll(x.coerceIn(0, scrollMaxX), y.coerceIn(0, scrollMaxY), 0, 0, 0)
        scroller.abortAnimation()
        invalidate()
    }

    fun codeTypeface(code: Boolean) {
        val expected = if (code) Typeface.MONOSPACE else Typeface.DEFAULT
        if (typefaceText != expected) setTypefaceText(expected)
    }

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
    }


    private fun formatSelection(command: String) {
        if (command.startsWith("table:")) { editTable(command); return }
        if (command.startsWith("replace_mention:")) {
            val payload = command.removePrefix("replace_mention:")
            val sep = payload.indexOf(':')
            if (sep >= 0) {
                val deleteCount = payload.substring(0, sep).toIntOrNull()?.coerceAtLeast(0) ?: 0
                val rawInsertion = payload.substring(sep + 1)
                val from = cursor.left
                val until = cursor.right
                val replaceFrom = (from - deleteCount).coerceAtLeast(0)
                val prevChar = if (replaceFrom > 0) text[replaceFrom - 1] else null
                val nextChar = if (until < text.length) text[until] else null
                val insertion = normalizeContinuousMentionInsertion(rawInsertion, prevChar, nextChar)
                val known = document?.byteLength
                if (known == null) { message(context.getString(R.string.editor_format_size_pending)); return }
                val addBytes = NoteEditorWindows.utf8Bytes(insertion)
                if (known + addBytes > (document?.permittedBytes ?: NoteSizePolicy.IMPORT_MAX_BYTES)) {
                    message(context.getString(R.string.editor_format_size_limit)); return
                }
                text.beginBatchEdit()
                try {
                    text.replace(replaceFrom, until, insertion)
                    val next = replaceFrom + insertion.length
                    select(next, next)
                } finally { text.endBatchEdit() }
                requestFocusAndShowSoftKeyboard()
                notifyMentionQuery()
                return
            }
        }
        if (command.startsWith("insert_text:")) {
            val insertion = command.removePrefix("insert_text:")
            val known = document?.byteLength
            if (known == null) { message(context.getString(R.string.editor_format_size_pending)); return }
            val addBytes = NoteEditorWindows.utf8Bytes(insertion)
            if (known + addBytes > (document?.permittedBytes ?: NoteSizePolicy.IMPORT_MAX_BYTES)) {
                message(context.getString(R.string.editor_format_size_limit)); return
            }
            val from = cursor.left
            val until = cursor.right
            text.beginBatchEdit()
            try {
                text.replace(from, until, insertion)
                val next = from + insertion.length
                select(next, next)
            } finally { text.endBatchEdit() }
            requestFocus()
            return
        }
        val type = FormatType.entries.firstOrNull { it.name == command } ?: return
        val from = cursor.left
        val until = cursor.right
        // Add wrappers at endpoints, rather than copying a potentially multi-megabyte selection.
        val pair = when (type) {
            FormatType.Bold -> "**" to "**"
            FormatType.Italic -> "_" to "_"
            FormatType.Strikethrough -> "~~" to "~~"
            FormatType.CodeInline -> "`" to "`"
            FormatType.CodeBlock -> "```\n" to "\n```"
            FormatType.Link -> "[" to "](https://example.com)"
            else -> null
        }
        val known = document?.byteLength
        if (known == null) { message(context.getString(R.string.editor_format_size_pending)); return }
        // Formatting inserts only a few Markdown delimiters, without duplicating the selection.
        val linkPlaceholder = if (from == until && type == FormatType.Link)
            context.getString(R.string.editor_link_placeholder) else ""
        val overhead = if (pair != null) pair.first.length + pair.second.length +
            NoteEditorWindows.utf8Bytes(linkPlaceholder).toInt() else when (type) {
            FormatType.Heading1, FormatType.Quote, FormatType.BulletList -> 2
            FormatType.Heading2, FormatType.NumberedList -> 3
            FormatType.Heading3 -> 4
            FormatType.Checklist -> 6
            else -> 0
        }
        if (known + overhead > (document?.permittedBytes ?: NoteSizePolicy.IMPORT_MAX_BYTES)) {
            message(context.getString(R.string.editor_format_size_limit)); return
        }
        text.beginBatchEdit()
        try {
            if (pair != null) {
                if (from == until && type == FormatType.Link) {
                    commitText("${pair.first}$linkPlaceholder${pair.second}", false, false)
                    select(from + 1, from + 1 + linkPlaceholder.length)
                } else {
                    insertAt(until, pair.second)
                    insertAt(from, pair.first)
                    select(from + pair.first.length, until + pair.first.length)
                }
            } else {
                val prefix = when (type) {
                    FormatType.Heading1 -> "# "
                    FormatType.Heading2 -> "## "
                    FormatType.Heading3 -> "### "
                    FormatType.Quote -> "> "
                    FormatType.BulletList -> "- "
                    FormatType.NumberedList -> "1. "
                    FormatType.Checklist -> "- [ ] "
                    else -> ""
                }
                val position = text.indexer.getCharPosition(from)
                val start = from - position.column
                insertAt(start, prefix)
                select(from + prefix.length, until + prefix.length)
            }
        } finally { text.endBatchEdit() }
        requestFocus()
    }

    private fun editTable(command: String) {
        val doc = document ?: return
        if (!isEditable || doc.pendingEdit?.isActive == true) return
        val position = cursor.left
        val revision = doc.revision
        setEditingAvailable(false)
        doc.pendingEdit = scope.launch {
            try {
                val frozen = doc.snapshot()
                val edit = try {
                    withContext(Dispatchers.Default) {
                        val cancellation = currentCoroutineContext()
                        val proposed = com.hanan_bhatti.cobalt.notes.MarkdownTableEdits.plan(frozen.length, position, command,
                            { start, count -> NoteTextSlice(frozen, start, start + count).toString() },
                            { context.getString(R.string.editor_table_column_title, it) },
                            { cancellation.ensureActive() })
                        val removed = NoteEditorWindows.utf8Bytes(NoteTextSlice(frozen, proposed.start, proposed.end))
                        val added = NoteEditorWindows.utf8Bytes(proposed.text)
                        val known = doc.byteLength ?: throw EditorEditFailure(R.string.editor_table_size_pending)
                        if (known - removed + added > doc.permittedBytes) throw EditorEditFailure(R.string.editor_table_size_limit)
                        proposed
                    }
                } finally { frozen.release() }
                if (!(document === doc && doc.revision == revision && !doc.frozen)) throw EditorEditFailure(R.string.editor_table_changed)
                if (edit.selectionOnly) { select(edit.caret, edit.caret); return@launch }
                beginStandaloneEdit()
                try { text.replace(edit.start, edit.end, edit.text); select(edit.caret, edit.caret) }
                finally { text.endBatchEdit() }
                requestFocus()
            } catch (cancel: CancellationException) { throw cancel }
            catch (failure: Exception) { message(failure.editorEditMessage(context, R.string.editor_table_unchanged)) }
            finally { if (document === doc) freeze(doc.frozen) }
        }
    }

    fun select(start: Int, end: Int, requestFocus: Boolean = false) {
        val left = text.indexer.getCharPosition(start.coerceIn(0, text.length))
        val right = text.indexer.getCharPosition(end.coerceIn(0, text.length))
        setSelectionRegion(left.line, left.column, right.line, right.column, requestFocus)
    }

    private fun insertAt(index: Int, value: CharSequence) {
        val position = text.indexer.getCharPosition(index)
        text.insert(position.line, position.column, value)
    }

    private fun beginStandaloneEdit() {
        // Finish an older IME batch before creating an independent cancellable transaction.
        restartInput()
        while (text.nestedBatchEdit > 0) text.endBatchEdit()
        text.beginBatchEdit(); text.endBatchEdit()
        text.beginBatchEdit()
    }

    /** Paste preprocessing is off Main; insertion yields between small native edits and is one undo step. */
    override fun pasteText(value: CharSequence?) {
        val doc = document ?: return
        if (value == null || doc.frozen || doc.pendingEdit?.isActive == true) return
        // Clipboard usually supplies String/SpannedString, both immutable. Copy mutable sources once.
        val incoming = if (value is String || value is android.text.SpannedString) value else value.toString()
        val left = cursor.left
        val right = cursor.right
        val version = doc.revision
        setEditingAvailable(false)
        pasteProgress(0f)
        paste = scope.launch {
            var batch = false
            var modified = false
            var originalBytes: Long? = null
            var resultingBytes: Long? = null
            try {
                withContext(Dispatchers.Default) {
                    val cancellation = currentCoroutineContext()
                    val inserted = NoteEditorWindows.utf8Bytes(incoming) { cancellation.ensureActive() }
                    // Count only bounded snapshots in the worker, including multibyte selections.
                    val frozen = doc.snapshot()
                    try {
                        val original = ContinuousNoteDocument.stream(frozen).use { source ->
                            val bytes = ByteArray(NoteSizePolicy.IO_CHUNK_BYTES)
                            var total = 0L
                            while (true) { cancellation.ensureActive(); val count = source.read(bytes); if (count < 0) break; total += count }
                            total
                        }
                        val selected = NoteEditorWindows.utf8Bytes(NoteTextSlice(frozen, left, right)) { cancellation.ensureActive() }
                        originalBytes = original
                        resultingBytes = original - selected + inserted
                        if (resultingBytes > doc.permittedBytes) throw EditorEditFailure(R.string.editor_paste_size_limit)
                        val runtime = Runtime.getRuntime()
                        val modelBudget = ContinuousEditorCapacity.replacementBudget(
                            ContinuousEditorCapacity.estimate(original, frozen.lineCount.toLong()),
                            runtime.maxMemory(), runtime.totalMemory() - runtime.freeMemory())
                        if (incoming.length > 8192 || right - left > 8192) {
                            val parts = listOf(
                                TextUtf8InputStream(NoteTextSlice(frozen, 0, left)),
                                TextUtf8InputStream(incoming),
                                TextUtf8InputStream(NoteTextSlice(frozen, right, frozen.length)))
                            java.io.SequenceInputStream(java.util.Collections.enumeration(parts)).use { proposed ->
                                ContinuousEditorCapacity.check(proposed, modelBudget) { cancellation.ensureActive() }
                            }
                        } else {
                            val proposedLines = frozen.lineCount.toLong() + ContinuousEditorCapacity.lineBreaks(incoming) -
                                ContinuousEditorCapacity.lineBreaks(NoteTextSlice(frozen, left, right))
                            if (ContinuousEditorCapacity.estimate(resultingBytes, proposedLines.coerceAtLeast(1)) > modelBudget) throw EditorCapacityException()
                        }
                    } finally { frozen.release() }
                }
                if (doc.revision != version) throw EditorEditFailure(R.string.editor_paste_changed)
                beginStandaloneEdit(); batch = true
                if (right > left) { text.delete(left, right); modified = true }
                var offset = 0
                var chunks = 0
                while (offset < incoming.length) {
                    ensureActive()
                    var end = minOf(offset + 2048, incoming.length)
                    if (end < incoming.length && Character.isHighSurrogate(incoming[end - 1]) && Character.isLowSurrogate(incoming[end])) end--
                    insertAt(left + offset, incoming.subSequence(offset, end)); modified = true
                    offset = end
                    pasteProgress(offset.toFloat() / incoming.length.coerceAtLeast(1))
                    if (++chunks % 8 == 0) doc.awaitRecovery?.invoke()
                    yield()
                }
                select(left + incoming.length, left + incoming.length)
                doc.byteLength = resultingBytes
            } catch (cancel: CancellationException) {
                if (batch) { text.endBatchEdit(); batch = false }
                if (modified) text.undo()
                if (originalBytes != null) doc.byteLength = originalBytes
                throw cancel
            } catch (error: Exception) {
                if (batch) { text.endBatchEdit(); batch = false }
                if (modified) text.undo()
                if (originalBytes != null) doc.byteLength = originalBytes
                message(error.editorEditMessage(context, R.string.editor_paste_unchanged))
            } finally {
                if (batch) text.endBatchEdit()
                setEditingAvailable(!doc.frozen)
                pasteProgress(null)
                if (doc.pendingEdit === currentCoroutineContext()[Job]) doc.pendingEdit = null
            }
        }.also { doc.pendingEdit = it }
    }

    fun cancelPaste() { paste?.cancel(); finding?.cancel() }

    /** Never delete a selection when Android refuses to put it on the clipboard. */
    override fun cutText() {
        if (!isEditable || document?.pendingEdit?.isActive == true) return
        var start = cursor.left
        var end = cursor.right
        if (start == end) {
            val line = cursor.leftLine
            start -= cursor.leftColumn
            end = if (line + 1 < text.lineCount) text.getCharIndex(line + 1, 0) else text.length
        }
        if (end - start > props.clipboardTextLengthLimit) { message(context.getString(R.string.editor_clipboard_selection_large)); return }
        try {
            val selected = text.substring(start, end)
            clipboardManager.setPrimaryClip(android.content.ClipData.newPlainText(context.getString(R.string.app_name), selected))
        } catch (_: RuntimeException) {
            message(context.getString(R.string.editor_clipboard_copy_failed)); return
        }
        text.delete(start, end)
        select(start, start)
    }

    /** Stock search copies the entire document; this literal search uses a COW snapshot instead. */
    fun find(query: String, backwards: Boolean = false, replacement: String? = null, all: Boolean = false) {
        val doc = document ?: return
        if (query.isEmpty() || query.length > ContinuousTextSearch.MAX_QUERY || doc.pendingEdit?.isActive == true) return
        highlightMatches(query)
        if (replacement != null && !isEditable) return
        if (replacement == query) {
            if (all) message(context.getString(R.string.editor_replace_unchanged)) else find(query, backwards)
            return
        }
        finding?.cancel()
        val version = doc.revision
        val selectedMatch = cursor.right - cursor.left == query.length && query.indices.all { text[cursor.left + it] == query[it] }
        val start = if (all) 0 else if (backwards || (replacement != null && selectedMatch)) cursor.left else cursor.right
        finding = scope.launch {
            var batch = false
            var modified = false
            var applying = false
            try {
                val matches = withContext(Dispatchers.Default) {
                    val cancellation = currentCoroutineContext()
                    val frozen = doc.snapshot()
                    try {
                        val positions = if (all) ContinuousTextSearch.matches(frozen, query, checkCancelled = { cancellation.ensureActive() })
                        else if (backwards) {
                            var offset = 0
                            var found = -1
                            while (offset < minOf(start, frozen.length)) {
                                val batch = ContinuousTextSearch.matches(frozen, query, offset, 256) { cancellation.ensureActive() }
                                for (position in batch) if (position < start) found = position
                                if (batch.isEmpty() || batch.last() >= start) break
                                offset = batch.last() + query.length
                            }
                            if (found < 0) {
                                offset = 0
                                while (offset < frozen.length) {
                                    val batch = ContinuousTextSearch.matches(frozen, query, offset, 256) { cancellation.ensureActive() }
                                    if (batch.isEmpty()) break
                                    found = batch.last(); offset = found + query.length
                                }
                            }
                            if (found >= 0) listOf(found) else emptyList()
                        } else {
                            ContinuousTextSearch.matches(frozen, query, start.coerceAtMost(frozen.length), 1) { cancellation.ensureActive() }
                                .ifEmpty { ContinuousTextSearch.matches(frozen, query, 0, 1) { cancellation.ensureActive() } }
                        }
                        if (replacement != null && positions.size <= ContinuousTextSearch.MAX_REPLACEMENTS) {
                            val original = ContinuousNoteDocument.stream(frozen).use { input ->
                                val buffer = ByteArray(NoteSizePolicy.IO_CHUNK_BYTES)
                                var bytes = 0L
                                while (true) { cancellation.ensureActive(); val count = input.read(buffer); if (count < 0) break; bytes += count }
                                bytes
                            }
                            val delta = NoteEditorWindows.utf8Bytes(replacement) - NoteEditorWindows.utf8Bytes(query)
                            val proposedBytes = original + delta * positions.size
                            if (proposedBytes > doc.permittedBytes) throw EditorEditFailure(R.string.editor_replace_size_limit)
                            val runtime = Runtime.getRuntime()
                            val lines = frozen.lineCount.toLong() + positions.size *
                                (ContinuousEditorCapacity.lineBreaks(replacement) - ContinuousEditorCapacity.lineBreaks(query))
                            val budget = ContinuousEditorCapacity.replacementBudget(
                                ContinuousEditorCapacity.estimate(original, frozen.lineCount.toLong()),
                                runtime.maxMemory(), runtime.totalMemory() - runtime.freeMemory())
                            if (ContinuousEditorCapacity.estimate(proposedBytes, lines.coerceAtLeast(1)) > budget) throw EditorCapacityException()
                        }
                        positions
                    } finally { frozen.release() }
                }
                if (doc.revision != version || isReleased) { message(context.getString(R.string.editor_search_changed)); return@launch }
                if (matches.isEmpty()) { message(context.getString(R.string.editor_search_no_matches)); return@launch }
                if (replacement == null) { select(matches.first(), matches.first() + query.length, false); return@launch }
                if (doc.frozen || paste?.isActive == true) return@launch
                setEditingAvailable(false)
                applying = true
                pasteProgress(0f)
                beginStandaloneEdit(); batch = true
                for ((index, position) in matches.asReversed().withIndex()) {
                    text.replace(position, position + query.length, replacement); modified = true
                    if (index % 16 == 0) {
                        pasteProgress(index.toFloat() / matches.size)
                        doc.awaitRecovery?.invoke(); yield()
                    }
                }
                text.endBatchEdit(); batch = false
                select(matches.first(), matches.first() + replacement.length, false)
                message(if (all) context.resources.getQuantityString(R.plurals.editor_matches_replaced, matches.size, matches.size) else context.getString(R.string.editor_replace_one))
            } catch (cancel: CancellationException) {
                if (batch) { text.endBatchEdit(); batch = false }
                if (modified) text.undo()
                throw cancel
            } catch (error: Exception) {
                if (batch) { text.endBatchEdit(); batch = false }
                if (modified) text.undo()
                message(error.editorEditMessage(context, R.string.editor_search_unchanged))
            } finally {
                if (batch) text.endBatchEdit()
                if (applying) { setEditingAvailable(!doc.frozen); pasteProgress(null) }
                if (doc.pendingEdit === currentCoroutineContext()[Job]) doc.pendingEdit = null
            }
        }.also { if (replacement != null) doc.pendingEdit = it }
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

    fun jumpToHeading(line: Int) { jumpToLine(line.coerceIn(0, text.lineCount - 1)); requestFocus() }
    fun jumpToCharacter(position: Int) {
        val pos = text.indexer.getCharPosition(position.coerceIn(0, text.length))
        jumpToHeading(pos.line)
    }
    override fun beginSearchMode() { onTool("find") }

    /** null means the selection needs a worker count; false means the size limit refuses it. */
    private fun acceptsInput(value: CharSequence): Boolean? {
        val doc = document ?: return false
        val bytes = doc.byteLength ?: return null
        if (cursor.right - cursor.left > 8192 || value.length > 2048) return null
        val removed = NoteEditorWindows.utf8Bytes(NoteTextSlice(text, cursor.left, cursor.right))
        val proposedBytes = bytes - removed + NoteEditorWindows.utf8Bytes(value)
        val accepted = proposedBytes <= doc.permittedBytes
        if (!accepted) message(context.getString(R.string.editor_note_size_limit))
        val lines = text.lineCount.toLong() + ContinuousEditorCapacity.lineBreaks(value) -
            ContinuousEditorCapacity.lineBreaks(NoteTextSlice(text, cursor.left, cursor.right))
        if (ContinuousEditorCapacity.estimate(proposedBytes, lines.coerceAtLeast(1)) > ContinuousEditorCapacity.MAX_MODEL_BUDGET) {
            message(context.getString(R.string.editor_memory_limit))
            return false
        }
        return accepted
    }

    private fun assistList(backspace: Boolean): Boolean {
        val doc = document ?: return false
        if (!markdownListsEnabled || skipListAssistance || !isEditable || cursor.isSelected ||
            doc.pendingEdit?.isActive == true || (backspace && composing)) return false
        val lineNumber = cursor.leftLine
        if (text.getColumnCount(lineNumber) > com.hanan_bhatti.cobalt.notes.MarkdownListEditing.MAX_LINE_CHARACTERS) return false
        val line = text.getLineString(lineNumber)
        if (!com.hanan_bhatti.cobalt.notes.MarkdownListEditing.canHandle(line, cursor.leftColumn, backspace)) return false
        val position = cursor.left; val lineStart = position - cursor.leftColumn; val version = doc.revision
        setEditingAvailable(false)
        doc.pendingEdit = scope.launch {
            try {
                val frozen = doc.snapshot()
                val edit = try { withContext(Dispatchers.Default) {
                    val cancel = currentCoroutineContext()
                    val fenced = listFences.inside(position,
                        { start, count -> NoteTextSlice(frozen, start, start + count).toString() }, { cancel.ensureActive() })
                    val proposed = (if (backspace) com.hanan_bhatti.cobalt.notes.MarkdownListEditing.backspace(line, position - lineStart, lineStart, fenced)
                        else com.hanan_bhatti.cobalt.notes.MarkdownListEditing.enter(line, position - lineStart, lineStart, fenced))
                        ?: com.hanan_bhatti.cobalt.notes.MarkdownListEditing.Edit(if (backspace) position - 1 else position, position,
                            if (backspace) "" else "\n", if (backspace) position - 1 else position + 1)
                    val known = doc.byteLength ?: throw EditorEditFailure(R.string.editor_list_size_pending)
                    val bytes = known - NoteEditorWindows.utf8Bytes(NoteTextSlice(frozen, proposed.start, proposed.end)) + NoteEditorWindows.utf8Bytes(proposed.text)
                    if (bytes > doc.permittedBytes) throw EditorEditFailure(R.string.editor_list_size_limit)
                    proposed
                } } finally { frozen.release() }
                if (!(document === doc && doc.revision == version && !doc.frozen)) throw EditorEditFailure(R.string.editor_list_changed)
                beginStandaloneEdit()
                try { text.replace(edit.start, edit.end, edit.text); select(edit.caret, edit.caret) }
                finally { text.endBatchEdit() }
            } catch (cancel: CancellationException) { throw cancel }
            catch (failure: Exception) { message(failure.editorEditMessage(context, R.string.editor_list_unchanged)) }
            finally { if (document === doc) freeze(doc.frozen) }
        }
        return true
    }
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode == KeyEvent.KEYCODE_DEL && !event.isCtrlPressed && !event.isAltPressed && assistList(true)) return true
        val previous = skipListAssistance
        skipListAssistance = event.isShiftPressed || event.isCtrlPressed || event.isAltPressed
        return try { super.onKeyDown(keyCode, event) } finally { skipListAssistance = previous }
    }

    override fun commitText(text: CharSequence, applyAutoIndent: Boolean, applySymbolCompletion: Boolean) {
        if (document?.frozen == true || document?.pendingEdit?.isActive == true) return
        if (text.toString() == "\n" && assistList(false)) return
        when (acceptsInput(text)) {
            null -> pasteText(text)
            true -> super.commitText(text, applyAutoIndent, applySymbolCompletion)
            false -> Unit
        }
    }

    override fun onCreateInputConnection(outAttrs: EditorInfo): InputConnection? {
        val target = super.onCreateInputConnection(outAttrs) ?: return null
        val guarded = object : InputConnectionWrapper(target, false) {
            override fun commitText(text: CharSequence?, newCursorPosition: Int): Boolean {
                composing = false
                if (text?.toString() == "\n" && assistList(false)) return true
                if (document?.frozen == true || document?.pendingEdit?.isActive == true) return false
                if (text != null) when (acceptsInput(text)) {
                    null -> { pasteText(text); return true }
                    false -> return false
                    true -> Unit
                }
                return super.commitText(text, newCursorPosition)
            }
            override fun setComposingText(text: CharSequence?, newCursorPosition: Int): Boolean {
                composing = true
                if (document?.frozen == true || document?.pendingEdit?.isActive == true) return false
                if (text != null && text.length > 4096) { message(context.getString(R.string.editor_composition_large)); return false }
                // Composition can replace an existing composing span. This conservative bound only
                // refuses at the document ceiling; it never changes or truncates composing text.
                val known = document?.byteLength
                if (text != null && known != null && known + NoteEditorWindows.utf8Bytes(text) > document!!.permittedBytes) {
                    message(context.getString(R.string.editor_composition_size_limit)); return false
                }
                return super.setComposingText(text, newCursorPosition)
            }
            override fun setComposingRegion(start: Int, end: Int): Boolean {
                composing = start != end
                if (document?.frozen == true || document?.pendingEdit?.isActive == true || kotlin.math.abs(end.toLong() - start) > 4096) return false
                return super.setComposingRegion(start, end)
            }
            override fun finishComposingText(): Boolean { composing = false; return super.finishComposingText() }
            override fun deleteSurroundingText(beforeLength: Int, afterLength: Int): Boolean {
                if (beforeLength == 1 && afterLength == 0 && assistList(true)) return true
                return super.deleteSurroundingText(beforeLength, afterLength)
            }
            override fun deleteSurroundingTextInCodePoints(beforeLength: Int, afterLength: Int): Boolean {
                if (beforeLength == 1 && afterLength == 0 && assistList(true)) return true
                return super.deleteSurroundingTextInCodePoints(beforeLength, afterLength)
            }
            override fun getTextBeforeCursor(length: Int, flags: Int): CharSequence? =
                super.getTextBeforeCursor(length.coerceIn(0, 16_384), flags)
            override fun getTextAfterCursor(length: Int, flags: Int): CharSequence? =
                super.getTextAfterCursor(length.coerceIn(0, 16_384), flags)
        }
        return if (android.os.Build.VERSION.SDK_INT >= 33) ModernInputConnection(guarded) else guarded
    }

    @androidx.annotation.RequiresApi(33)
    private class ModernInputConnection(target: InputConnection) : InputConnectionWrapper(target, false) {
        override fun commitText(text: CharSequence, newCursorPosition: Int, textAttribute: android.view.inputmethod.TextAttribute?): Boolean =
            super.commitText(text, newCursorPosition)
        override fun setComposingText(text: CharSequence, newCursorPosition: Int, textAttribute: android.view.inputmethod.TextAttribute?): Boolean =
            super.setComposingText(text, newCursorPosition)
        @androidx.annotation.RequiresApi(34)
        override fun replaceText(start: Int, end: Int, text: CharSequence, newCursorPosition: Int,
            textAttribute: android.view.inputmethod.TextAttribute?): Boolean {
            if (!super.setSelection(start, end)) return false
            return super.commitText(text, newCursorPosition)
        }
    }
    fun dispose() {
        onMentionQueryChange(null)
        mentionHighlighter.reset()
        document?.let { doc ->
            if (doc.onFreeze === freeze) doc.onFreeze = null
            if (doc.onFormat === format) doc.onFormat = null
        }
        scope.cancel()
        release()
        document?.detachView()
        document = null
    }
}
