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

package com.hanan_bhatti.cobalt.util

import com.hanan_bhatti.cobalt.data.model.SavedItemType

data class ParsedSearchQuery(
    val rawQuery: String,
    val positiveTerms: List<String> = emptyList(),
    val requiredPhrases: List<String> = emptyList(),
    val excludedTerms: List<String> = emptyList(),
    val folderFilters: Set<String> = emptySet(),
    val typeFilters: Set<SavedItemType> = emptySet(),
    val includeArchived: Boolean? = null,
    val requireOcr: Boolean = false,
    val requireMedia: Boolean = false
) {
    /** Plain positive query text for lexical/fuzzy matching and snippet highlighting. */
    val textQuery: String
        get() = (requiredPhrases + positiveTerms).joinToString(" ").trim()

    val hasTextCriteria: Boolean
        get() = positiveTerms.isNotEmpty() || requiredPhrases.isNotEmpty()

    val hasAnyCriteria: Boolean
        get() = hasTextCriteria ||
            excludedTerms.isNotEmpty() ||
            folderFilters.isNotEmpty() ||
            typeFilters.isNotEmpty() ||
            includeArchived != null ||
            requireOcr ||
            requireMedia

    /**
     * Builds an FTS5/FTS4 MATCH expression for positive terms and phrases.
     * Exclusions are filtered separately in Kotlin for consistent behavior across FTS4 and FTS5.
     */
    fun toFtsMatchQuery(): String? {
        val clauses = mutableListOf<String>()
        for (phrase in requiredPhrases) {
            val tokens = extractFtsTokens(phrase)
            if (tokens.isNotEmpty()) {
                clauses.add("\"${tokens.joinToString(" ")}\"")
            }
        }
        for (term in positiveTerms) {
            val tokens = extractFtsTokens(term)
            for (token in tokens) {
                clauses.add("\"$token\"*")
            }
        }
        if (clauses.isEmpty()) return null
        return clauses.distinct().take(12).joinToString(" AND ")
    }

    private fun extractFtsTokens(text: String): List<String> {
        return TOKEN_REGEX.findAll(text)
            .map { it.value.take(64) }
            .filter { it.isNotEmpty() }
            .toList()
    }

    companion object {
        private val TOKEN_REGEX = Regex("[\\p{L}\\p{N}_]+")
    }
}

/**
 * Parses structured search queries supporting:
 * - `"exact phrase"` and `-"excluded phrase"`
 * - `-exclude`
 * - `folder:work` / `folder:"my notes"`
 * - `type:note|text|code|link|image|video|audio|media`
 * - `is:archived`, `has:ocr`, `has:media`
 */
object SearchQueryParser {

    fun parse(rawQuery: String): ParsedSearchQuery {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) return ParsedSearchQuery(rawQuery = "")

        val positiveTerms = mutableListOf<String>()
        val requiredPhrases = mutableListOf<String>()
        val excludedTerms = mutableListOf<String>()
        val folderFilters = mutableSetOf<String>()
        val typeFilters = mutableSetOf<SavedItemType>()
        var includeArchived: Boolean? = null
        var requireOcr = false
        var requireMedia = false

        var i = 0
        val len = trimmed.length
        while (i < len) {
            while (i < len && trimmed[i].isWhitespace()) i++
            if (i >= len) break

            val isNegated = trimmed[i] == '-' && i + 1 < len && !trimmed[i + 1].isWhitespace()
            if (isNegated) i++

            if (i < len && trimmed[i] == '"') {
                val endQuote = trimmed.indexOf('"', i + 1)
                val phrase = if (endQuote > i) {
                    val value = trimmed.substring(i + 1, endQuote).trim()
                    i = endQuote + 1
                    value
                } else {
                    val value = trimmed.substring(i + 1).trim()
                    i = len
                    value
                }
                if (phrase.isNotEmpty()) {
                    if (isNegated) excludedTerms.add(phrase) else requiredPhrases.add(phrase)
                }
                continue
            }

            val tokenStart = i
            var colonHandled = false
            while (i < len && !trimmed[i].isWhitespace()) {
                if (trimmed[i] == ':' && i + 1 < len && trimmed[i + 1] == '"' && !isNegated) {
                    val key = trimmed.substring(tokenStart, i).lowercase()
                    val qStart = i + 2
                    val qEnd = trimmed.indexOf('"', qStart)
                    val value = if (qEnd >= qStart) {
                        i = qEnd + 1
                        trimmed.substring(qStart, qEnd).trim()
                    } else {
                        i = len
                        trimmed.substring(qStart).trim()
                    }
                    if (key == "folder" && value.isNotEmpty()) {
                        folderFilters.add(value)
                        colonHandled = true
                    } else if (value.isNotEmpty()) {
                        positiveTerms.add(value)
                        colonHandled = true
                    }
                    break
                }
                i++
            }
            if (colonHandled) continue

            val token = trimmed.substring(tokenStart, i).trim()
            if (token.isEmpty()) continue

            if (!isNegated && token.contains(':')) {
                val sep = token.indexOf(':')
                val key = token.substring(0, sep).lowercase()
                val value = token.substring(sep + 1).trim()
                if (value.isNotEmpty()) {
                    val consumed = when (key) {
                        "folder", "in" -> {
                            folderFilters.add(value)
                            true
                        }
                        "type" -> {
                            parseType(value)?.let { typeFilters.add(it); true } ?: false
                        }
                        "is" -> when (value.lowercase()) {
                            "archived", "archive" -> {
                                includeArchived = true
                                true
                            }
                            else -> false
                        }
                        "has" -> when (value.lowercase()) {
                            "ocr", "text", "transcript" -> {
                                requireOcr = true
                                true
                            }
                            "media", "attachment", "image" -> {
                                requireMedia = true
                                true
                            }
                            else -> false
                        }
                        else -> false
                    }
                    if (consumed) continue
                }
            }

            if (isNegated) excludedTerms.add(token) else positiveTerms.add(token)
        }

        return ParsedSearchQuery(
            rawQuery = trimmed,
            positiveTerms = positiveTerms,
            requiredPhrases = requiredPhrases,
            excludedTerms = excludedTerms,
            folderFilters = folderFilters,
            typeFilters = typeFilters,
            includeArchived = includeArchived,
            requireOcr = requireOcr,
            requireMedia = requireMedia
        )
    }

    private fun parseType(raw: String): SavedItemType? = when (raw.lowercase()) {
        "note", "notes", "text" -> SavedItemType.TEXT
        "code", "snippet" -> SavedItemType.CODE
        "link", "links", "url", "bookmark" -> SavedItemType.LINK
        "image", "images", "photo", "img" -> SavedItemType.IMAGE
        "video", "videos" -> SavedItemType.VIDEO
        "audio", "voice", "memo" -> SavedItemType.AUDIO
        "media", "movie", "movies", "tv", "anime", "manga" -> SavedItemType.MEDIA
        else -> null
    }
}
