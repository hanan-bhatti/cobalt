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

package com.hanan_bhatti.cobalt.ui.components.markdown

import android.content.Context
import android.view.inputmethod.InputMethodManager
import com.hanan_bhatti.cobalt.notes.CobaltMentionParser
import com.hanan_bhatti.cobalt.notes.MentionQuery
import io.github.rosemoe.sora.lang.styling.Styles
import io.github.rosemoe.sora.text.Content
import io.github.rosemoe.sora.widget.CodeEditor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal fun CodeEditor.extractSoraMentionQuery(enabled: Boolean): MentionQuery? {
    if (!enabled) return null
    val sel = cursor
    if (sel.isSelected) return null
    val lineIndex = sel.leftLine.coerceIn(0, (text.lineCount - 1).coerceAtLeast(0))
    val lineText = text.getLineString(lineIndex)
    return CobaltMentionParser.extractActiveQueryAtCursor(lineText, sel.leftColumn)
}

internal fun normalizeContinuousMentionInsertion(
    rawInsertion: String,
    precedingChar: Char?,
    followingChar: Char?
): String {
    var result = rawInsertion
    if (result.startsWith('\n') && (precedingChar == null || precedingChar == '\n')) {
        result = result.removePrefix("\n")
    }
    if (result.endsWith('\n') && followingChar == '\n') {
        result = result.dropLast(1)
    }
    return result
}

internal fun CodeEditor.requestFocusAndShowSoftKeyboard() {
    requestFocus()
    (context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager)
        ?.showSoftInput(this, 0)
}

/**
 * Lazily styles visible lines only when Cobalt mentions are present, keeping plain files/tests
 * at `styles == null` while highlighting `@Title` pills in continuous editing mode.
 */
internal class SoraMentionHighlighter(
    private val editor: CodeEditor,
    private val scope: CoroutineScope
) {
    private var job: Job? = null
    private var spans: ViewportMarkdownSpans? = null
    private var spansContent: Content? = null
    private var lastVersion: Long = -1L
    private var lastScanFrom: Int = -1
    private var lastScanTo: Int = -1

    fun reset() {
        job?.cancel()
        spans = null
        spansContent = null
        lastVersion = -1L
        lastScanFrom = -1
        lastScanTo = -1
        editor.setStyles(null)
    }

    fun schedule(enabled: Boolean, immediate: Boolean = false, isReleased: () -> Boolean) {
        if (!enabled || isReleased()) {
            if (editor.styles != null) reset()
            return
        }
        val content = editor.text
        val layout = editor.layout
        val lineCount = content.lineCount.coerceAtLeast(1)
        val firstLine = if (layout != null && layout.rowCount > 0) {
            layout.getLineNumberForRow(editor.firstVisibleRow.coerceIn(0, layout.rowCount - 1))
        } else 0
        val lastLine = if (layout != null && layout.rowCount > 0) {
            layout.getLineNumberForRow(editor.lastVisibleRow.coerceIn(0, layout.rowCount - 1))
        } else minOf(lineCount - 1, 80)

        val scanFrom = (firstLine - 16).coerceIn(0, lineCount - 1)
        val scanTo = (lastLine + 16).coerceIn(scanFrom, lineCount - 1)
        val version = content.documentVersion
        if (spansContent === content && version == lastVersion &&
            scanFrom >= lastScanFrom && scanTo <= lastScanTo) {
            return
        }
        var hasMention = false
        for (line in scanFrom..scanTo) {
            if (content.getLineString(line).contains(CobaltMentionParser.URI_PREFIX)) {
                hasMention = true
                break
            }
        }
        if (!hasMention) {
            if (spans != null || editor.styles != null) reset()
            lastVersion = version
            lastScanFrom = scanFrom
            lastScanTo = scanTo
            return
        }

        val activeSpans = if (spansContent === content && spans != null) {
            spans!!
        } else {
            ViewportMarkdownSpans(content).also {
                spans = it
                spansContent = content
            }
        }

        job?.cancel()
        job = scope.launch {
            if (!immediate) delay(32)
            withContext(Dispatchers.Default) {
                activeSpans.prepare(scanFrom, scanTo)
            }
            if (!isReleased() && editor.text === content && spans === activeSpans) {
                lastVersion = content.documentVersion
                lastScanFrom = scanFrom
                lastScanTo = scanTo
                if (editor.styles?.spans !== activeSpans) {
                    editor.setStyles(Styles(activeSpans, false))
                } else {
                    editor.invalidate()
                }
            }
        }
    }
}
