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

package com.hanan_bhatti.cobalt.notes

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText

data class ParsedMention(
    val displayTitle: String,
    val itemId: String,
    val isExplicitMention: Boolean,
    val range: IntRange
)

data class MentionQuery(
    val query: String,
    val triggerIndex: Int,
    val replaceEndIndex: Int
)

object CobaltMentionParser {
    const val URI_PREFIX = "cobalt://item/"
    private const val MAX_QUERY_LENGTH = 40

    private val MENTION_REGEX = Regex("""(@?)\[([^\]\r\n]*)\]\(cobalt://item/([A-Za-z0-9_-]+)\)""")
    private val ID_ONLY_REGEX = Regex("""cobalt://item/([A-Za-z0-9_-]+)""")
    private val TRUNCATED_MENTION_TAIL_REGEX = Regex("""(@?)\[([^\]\r\n]*)\]\(cobalt://[^\s\)\r\n]*$""")
    private val TRUNCATED_BRACKET_TAIL_REGEX = Regex("""@\[([^\]\r\n]*)$""")

    /**
     * Converts raw mention tokens (`@[Title](cobalt://item/<id>)`)—and partially truncated preview
     * tails (`@[Title](cobalt://...`)—into readable plain text `@Title` for titles, drafts, and card excerpts.
     */
    fun toReadablePlainText(raw: String): String {
        if (raw.isEmpty()) return raw
        if (!raw.contains('[')) return raw
        var cleaned = MENTION_REGEX.replace(raw) { match ->
            val label = match.groupValues[2].trim().ifBlank { "item" }
            if (match.groupValues[1] == "@" || raw.contains("cobalt://")) "@$label" else label
        }
        cleaned = TRUNCATED_MENTION_TAIL_REGEX.replace(cleaned) { match ->
            val label = match.groupValues[2].trim().ifBlank { "item" }
            "@$label"
        }
        cleaned = TRUNCATED_BRACKET_TAIL_REGEX.replace(cleaned) { match ->
            val label = match.groupValues[1].trim()
            if (label.isNotEmpty()) "@$label" else "@"
        }
        return cleaned
    }

    /** Returns true if inserting at [index] sits on an empty/own line cleanly (so embed cards isolate). */
    fun isOwnLinePosition(text: String, index: Int): Boolean {
        val safeIdx = index.coerceIn(0, text.length)
        if (safeIdx == 0) return true
        val prevNewline = text.lastIndexOf('\n', safeIdx - 1)
        val linePrefixStart = if (prevNewline >= 0) prevNewline + 1 else 0
        return text.substring(linePrefixStart, safeIdx).isBlank()
    }

    fun sanitizeTitle(rawTitle: String): String {
        val collapsed = rawTitle
            .replace('[', '(')
            .replace(']', ')')
            .replace('\r', ' ')
            .replace('\n', ' ')
            .trim()
        return collapsed.ifBlank { "Untitled" }.take(80)
    }

    fun formatMentionToken(title: String, itemId: String): String {
        val safeTitle = sanitizeTitle(title)
        val safeId = itemId.trim()
        return "@[$safeTitle]($URI_PREFIX$safeId)"
    }

    fun extractAllMentions(markdown: String): List<ParsedMention> {
        if (markdown.isEmpty() || !markdown.contains(URI_PREFIX)) return emptyList()
        return MENTION_REGEX.findAll(markdown).map { match ->
            ParsedMention(
                displayTitle = match.groupValues[2],
                itemId = match.groupValues[3],
                isExplicitMention = match.groupValues[1] == "@",
                range = match.range
            )
        }.toList()
    }

    fun extractMentionedItemIds(markdown: String): List<String> {
        if (markdown.isEmpty() || !markdown.contains(URI_PREFIX)) return emptyList()
        return ID_ONLY_REGEX.findAll(markdown)
            .map { it.groupValues[1] }
            .distinct()
            .toList()
    }

    fun extractStandaloneMention(paragraphRaw: String): ParsedMention? {
        val trimmed = paragraphRaw.trim()
        if (trimmed.isEmpty() || !trimmed.contains(URI_PREFIX)) return null
        val match = MENTION_REGEX.matchEntire(trimmed) ?: return null
        return ParsedMention(
            displayTitle = match.groupValues[2],
            itemId = match.groupValues[3],
            isExplicitMention = match.groupValues[1] == "@",
            range = match.range
        )
    }

    fun remapMentionIds(markdown: String, idMap: Map<String, String>): String {
        if (idMap.isEmpty() || !markdown.contains(URI_PREFIX)) return markdown
        val changed = idMap.filter { (oldId, newId) -> oldId != newId }
        if (changed.isEmpty()) return markdown
        return MENTION_REGEX.replace(markdown) { match ->
            val at = match.groupValues[1]
            val title = match.groupValues[2]
            val oldId = match.groupValues[3]
            val mapped = changed[oldId] ?: return@replace match.value
            "$at[$title]($URI_PREFIX$mapped)"
        }
    }

    /**
     * Detects an active `@query` immediately before `cursor` in plain edit mode.
     * Avoids firing inside email addresses or already-completed `@[Title](cobalt://item/id)` tokens.
     */
    fun extractActiveQueryAtCursor(text: String, cursor: Int): MentionQuery? {
        if (cursor <= 0 || cursor > text.length) return null
        // Do not trigger inside an existing mention token
        if (text.contains(URI_PREFIX)) {
            val insideExisting = MENTION_REGEX.findAll(text).any { match ->
                cursor > match.range.first && cursor <= match.range.last + 1
            }
            if (insideExisting) return null
        }

        val scanStart = (cursor - MAX_QUERY_LENGTH - 1).coerceAtLeast(0)
        for (i in (cursor - 1) downTo scanStart) {
            val ch = text[i]
            if (ch == '\n' || ch == '\r') return null
            if (ch == '@') {
                val validBoundary = i == 0 || text[i - 1].let { prev ->
                    prev.isWhitespace() || prev in charArrayOf('(', '[', '"', '\'', '-', '*', '>')
                }
                if (!validBoundary) return null
                val query = text.substring(i + 1, cursor)
                if (query.startsWith('[')) return null
                return MentionQuery(query = query, triggerIndex = i, replaceEndIndex = cursor)
            }
        }
        return null
    }

    /**
     * Inserts [token] into [current], replacing either an active `@query` before cursor or the
     * current selection. When [asStandaloneBlock] is true, isolates the token on its own line so
     * it renders as a visual embed card in Reader / Preview mode.
     */
    fun applyMentionInsertion(
        current: TextFieldValue,
        title: String,
        itemId: String,
        activeQuery: MentionQuery? = null,
        asStandaloneBlock: Boolean = false
    ): TextFieldValue {
        val text = current.text
        val rawStart = activeQuery?.triggerIndex ?: current.selection.min.coerceIn(0, text.length)
        val rawEnd = activeQuery?.replaceEndIndex ?: current.selection.max.coerceIn(rawStart, text.length)
        val token = formatMentionToken(title, itemId)

        val insertion = if (asStandaloneBlock) {
            val needsLeadingNewline = rawStart > 0 && text[rawStart - 1] != '\n'
            val needsTrailingNewline = rawEnd >= text.length || text[rawEnd] != '\n'
            buildString {
                if (needsLeadingNewline) append('\n')
                append(token)
                if (needsTrailingNewline) append('\n')
            }
        } else {
            val needsTrailingSpace = rawEnd >= text.length || !text[rawEnd].isWhitespace()
            if (needsTrailingSpace) "$token " else token
        }

        val nextText = text.replaceRange(rawStart, rawEnd, insertion)
        val nextCursor = (rawStart + insertion.length).coerceIn(0, nextText.length)
        return TextFieldValue(text = nextText, selection = TextRange(nextCursor))
    }

    /**
     * When the user backspaces into the hidden `(cobalt://item/<id>)` metadata tail of a chip,
     * removes the whole mention atomically so raw UUID syntax never spills into the editor.
     */
    fun adaptMentionDeletion(previous: TextFieldValue, incoming: TextFieldValue): TextFieldValue {
        if (!previous.selection.collapsed || !incoming.selection.collapsed) return incoming
        if (incoming.text.length != previous.text.length - 1) return incoming
        val deletedAt = incoming.selection.start
        if (deletedAt < 0 || deletedAt >= previous.text.length) return incoming
        if (!previous.text.contains(URI_PREFIX)) return incoming

        for (match in MENTION_REGEX.findAll(previous.text)) {
            if (match.groupValues[1] != "@") continue
            val start = match.range.first
            val endExclusive = match.range.last + 1
            val titleEndExclusive = match.groups[2]?.range?.last?.plus(1) ?: continue
            // If user deleted inside hidden `](cobalt://item/<id>)` or trailing `)`, drop whole token
            if (deletedAt in titleEndExclusive until endExclusive) {
                val updatedText = previous.text.removeRange(start, endExclusive)
                return TextFieldValue(
                    text = updatedText,
                    selection = TextRange(start.coerceIn(0, updatedText.length))
                )
            }
        }
        return incoming
    }

    /**
     * Collapses raw `@[Title](cobalt://item/<id>)` tokens into clean visual `@Title` chips
     * while preserving an exact monotonic [OffsetMapping] for Compose BasicTextField.
     */
    fun buildEditorVisualTransform(
        original: AnnotatedString,
        primaryColor: Color,
        chipBackground: Color
    ): TransformedText {
        val raw = original.text
        if (raw.length > NoteSizePolicy.MARKDOWN_BLOCK_CHARACTERS || !raw.contains(URI_PREFIX)) {
            return TransformedText(original, OffsetMapping.Identity)
        }
        val matches = MENTION_REGEX.findAll(raw).filter { it.groupValues[1] == "@" }.toList()
        if (matches.isEmpty()) {
            return TransformedText(original, OffsetMapping.Identity)
        }

        val builder = AnnotatedString.Builder()
        val origToTrans = IntArray(raw.length + 1)
        val transPosList = ArrayList<Int>(raw.length + 1)

        var srcIndex = 0
        fun emitLiteralRange(from: Int, toExclusive: Int) {
            for (i in from until toExclusive) {
                origToTrans[i] = builder.length
                transPosList.add(i)
                builder.append(raw[i])
            }
        }

        for (match in matches) {
            val start = match.range.first
            val endExclusive = match.range.last + 1
            if (start > srcIndex) {
                emitLiteralRange(srcIndex, start)
            }

            // Inside match: '@', '[', title..., '](cobalt://item/id)'
            val titleGroup = match.groups[2]
            val titleStart = titleGroup?.range?.first ?: (start + 2)
            val titleEndExclusive = (titleGroup?.range?.last?.plus(1)) ?: titleStart

            val chipStartInTrans = builder.length
            // '@' character is preserved 1:1
            origToTrans[start] = builder.length
            transPosList.add(start)
            builder.append('@')

            // Hidden '[' character right after '@'
            for (i in (start + 1) until titleStart) {
                origToTrans[i] = builder.length
            }

            // Visible title characters
            val titleText = raw.substring(titleStart, titleEndExclusive).ifEmpty { "item" }
            if (titleEndExclusive > titleStart) {
                for (i in titleStart until titleEndExclusive) {
                    origToTrans[i] = builder.length
                    transPosList.add(i)
                    builder.append(raw[i])
                }
            } else {
                for (ch in titleText) {
                    transPosList.add(titleStart)
                    builder.append(ch)
                }
            }

            val endTrans = builder.length
            // Hidden '](cobalt://item/<id>)' suffix maps past the chip end
            for (i in titleEndExclusive until endExclusive) {
                origToTrans[i] = endTrans
            }

            builder.addStyle(
                SpanStyle(
                    color = primaryColor,
                    fontWeight = FontWeight.SemiBold,
                    background = chipBackground
                ),
                start = chipStartInTrans,
                end = endTrans
            )

            srcIndex = endExclusive
        }

        if (srcIndex < raw.length) {
            emitLiteralRange(srcIndex, raw.length)
        }
        origToTrans[raw.length] = builder.length
        transPosList.add(raw.length)

        val transformed = builder.toAnnotatedString()
        val transToOrig = transPosList.toIntArray()
        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int =
                origToTrans[offset.coerceIn(0, raw.length)]

            override fun transformedToOriginal(offset: Int): Int =
                transToOrig[offset.coerceIn(0, transformed.length)]
        }
        return TransformedText(transformed, mapping)
    }
}
