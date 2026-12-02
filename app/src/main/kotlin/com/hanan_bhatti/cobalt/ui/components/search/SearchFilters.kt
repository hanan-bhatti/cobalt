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

package com.hanan_bhatti.cobalt.ui.components.search

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.data.model.SavedItemType
import com.hanan_bhatti.cobalt.util.ElasticFuzzySearchEngine
import com.hanan_bhatti.cobalt.util.ItemTitleResolver
import com.hanan_bhatti.cobalt.util.SearchQueryParser
import java.util.Calendar
import java.util.concurrent.TimeUnit
import com.hanan_bhatti.cobalt.ui.components.common.labelResource

enum class SearchDateRange(@StringRes val labelResource: Int) {
    ANY_TIME(R.string.search_date_any),
    TODAY(R.string.search_date_today),
    LAST_7_DAYS(R.string.search_date_7d),
    LAST_30_DAYS(R.string.search_date_30d),
    THIS_YEAR(R.string.search_date_year)
}

enum class SearchFolderScope {
    ALL,
    UNFILED,
    SPECIFIC
}

enum class SearchMatchScope(@StringRes val labelResource: Int) {
    ANYWHERE(R.string.search_match_anywhere),
    TITLES_ONLY(R.string.search_match_titles),
    BODIES_ONLY(R.string.search_match_bodies),
    OCR_AND_TRANSCRIPTS(R.string.search_match_ocr),
    LINKS_AND_DOMAINS(R.string.search_match_links)
}

enum class SearchSortOrder(@StringRes val labelResource: Int) {
    RELEVANCE(R.string.search_sort_best_match),
    UPDATED(R.string.search_sort_updated),
    NEWEST(R.string.filter_sort_newest),
    OLDEST(R.string.filter_sort_oldest),
    ALPHABETICAL(R.string.search_sort_alphabetical),
    LARGEST(R.string.filter_sort_size)
}

data class SearchFilterState(
    val selectedTypes: Set<SavedItemType> = emptySet(),
    val folderScope: SearchFolderScope = SearchFolderScope.ALL,
    val selectedFolders: Set<String> = emptySet(),
    val includeArchived: Boolean = false,
    val dateRange: SearchDateRange = SearchDateRange.ANY_TIME,
    val matchScope: SearchMatchScope = SearchMatchScope.ANYWHERE,
    val onlyWithExtractedText: Boolean = false,
    val onlyWithAttachments: Boolean = false,
    val onlyLargeFileNotes: Boolean = false,
    val sortOrder: SearchSortOrder = SearchSortOrder.RELEVANCE
) {
    val activeFilterCount: Int
        get() = listOf(
            selectedTypes.isNotEmpty(),
            folderScope != SearchFolderScope.ALL,
            includeArchived,
            dateRange != SearchDateRange.ANY_TIME,
            matchScope != SearchMatchScope.ANYWHERE,
            onlyWithExtractedText,
            onlyWithAttachments,
            onlyLargeFileNotes
        ).count { it }

    val hasAnyCustomization: Boolean
        get() = activeFilterCount > 0 || sortOrder != SearchSortOrder.RELEVANCE

    fun resetFiltersOnly(): SearchFilterState = copy(
        selectedTypes = emptySet(),
        folderScope = SearchFolderScope.ALL,
        selectedFolders = emptySet(),
        includeArchived = false,
        dateRange = SearchDateRange.ANY_TIME,
        matchScope = SearchMatchScope.ANYWHERE,
        onlyWithExtractedText = false,
        onlyWithAttachments = false,
        onlyLargeFileNotes = false
    )
}

fun applySearchFiltersAndSort(
    items: List<SavedItem>,
    fileMatchedIds: Set<String>,
    query: String,
    filter: SearchFilterState,
    nowMillis: Long = System.currentTimeMillis()
): List<SavedItem> {
    val dateCutoff = computeDateCutoffMillis(filter.dateRange, nowMillis)
    val parsed = SearchQueryParser.parse(query)
    val trimmedQuery = parsed.textQuery
    val effectiveIncludeArchived = filter.includeArchived || (parsed.includeArchived == true)
    val effectiveTypes = when {
        filter.selectedTypes.isNotEmpty() && parsed.typeFilters.isNotEmpty() ->
            filter.selectedTypes.intersect(parsed.typeFilters)
        filter.selectedTypes.isNotEmpty() -> filter.selectedTypes
        else -> parsed.typeFilters
    }

    val filtered = items.filter { item ->
        if (!effectiveIncludeArchived && item.isArchived) return@filter false
        if (parsed.typeFilters.isNotEmpty() && item.type !in parsed.typeFilters) return@filter false
        if (filter.selectedTypes.isNotEmpty() && item.type !in effectiveTypes) return@filter false

        if (parsed.folderFilters.isNotEmpty()) {
            val matchesInlineFolder = parsed.folderFilters.any { target ->
                item.folders.any { it.equals(target, ignoreCase = true) }
            }
            if (!matchesInlineFolder) return@filter false
        }

        when (filter.folderScope) {
            SearchFolderScope.ALL -> Unit
            SearchFolderScope.UNFILED -> if (item.folders.isNotEmpty()) return@filter false
            SearchFolderScope.SPECIFIC -> {
                if (filter.selectedFolders.isNotEmpty() && item.folders.none { it in filter.selectedFolders }) {
                    return@filter false
                }
            }
        }

        if (dateCutoff != null && maxOf(item.timestamp, item.updatedAt) < dateCutoff) {
            return@filter false
        }

        if ((filter.onlyWithExtractedText || parsed.requireOcr) && item.extractedText.isNullOrBlank()) return@filter false
        if ((filter.onlyWithAttachments || parsed.requireMedia) && !itemHasAttachment(item)) return@filter false
        if (filter.onlyLargeFileNotes && !itemIsLargeFileNote(item)) return@filter false

        if (trimmedQuery.isNotEmpty() && filter.matchScope != SearchMatchScope.ANYWHERE) {
            if (!matchesScope(item, trimmedQuery, filter.matchScope, fileMatchedIds)) {
                return@filter false
            }
        }
        true
    }

    return when (filter.sortOrder) {
        SearchSortOrder.RELEVANCE -> filtered
        SearchSortOrder.UPDATED -> filtered.sortedByDescending { maxOf(it.timestamp, it.updatedAt) }
        SearchSortOrder.NEWEST -> filtered.sortedByDescending { it.timestamp }
        SearchSortOrder.OLDEST -> filtered.sortedBy { it.timestamp }
        SearchSortOrder.ALPHABETICAL -> filtered.sortedWith(
            compareBy(String.CASE_INSENSITIVE_ORDER) { it.title.ifBlank { it.linkTitle.orEmpty() } }
        )
        SearchSortOrder.LARGEST -> filtered.sortedByDescending {
            maxOf(it.sizeBytes, it.byteLength, it.content.length.toLong())
        }
    }
}

private fun itemHasAttachment(item: SavedItem): Boolean {
    return !item.thumbnailPath.isNullOrBlank() ||
        !item.linkImage.isNullOrBlank() ||
        !item.backdropUrl.isNullOrBlank() ||
        item.type == SavedItemType.IMAGE ||
        item.type == SavedItemType.VIDEO ||
        item.type == SavedItemType.AUDIO
}

private fun itemIsLargeFileNote(item: SavedItem): Boolean {
    return item.bodyLocation == "FILE" || item.byteLength >= 4096L || item.sizeBytes >= 4096L
}

private fun matchesScope(
    item: SavedItem,
    query: String,
    scope: SearchMatchScope,
    fileMatchedIds: Set<String>
): Boolean = when (scope) {
    SearchMatchScope.ANYWHERE -> true
    SearchMatchScope.TITLES_ONLY -> {
        ElasticFuzzySearchEngine.matchesText("${item.title} ${item.linkTitle.orEmpty()}", query)
    }
    SearchMatchScope.BODIES_ONLY -> {
        val bodyText = item.preview.ifBlank { item.content }
        item.type != SavedItemType.LINK &&
            (item.id in fileMatchedIds || ElasticFuzzySearchEngine.matchesText(bodyText, query))
    }
    SearchMatchScope.OCR_AND_TRANSCRIPTS -> {
        ElasticFuzzySearchEngine.matchesText(item.extractedText, query)
    }
    SearchMatchScope.LINKS_AND_DOMAINS -> {
        val hasLinkMetadata = item.type == SavedItemType.LINK ||
            !item.linkTitle.isNullOrBlank() ||
            !item.linkDescription.isNullOrBlank()
        hasLinkMetadata && ElasticFuzzySearchEngine.matchesText(
            "${item.content} ${item.linkTitle.orEmpty()} ${item.linkDescription.orEmpty()}",
            query
        )
    }
}

internal fun computeDateCutoffMillis(range: SearchDateRange, nowMillis: Long): Long? {
    return when (range) {
        SearchDateRange.ANY_TIME -> null
        SearchDateRange.TODAY -> Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        SearchDateRange.LAST_7_DAYS -> nowMillis - TimeUnit.DAYS.toMillis(7)
        SearchDateRange.LAST_30_DAYS -> nowMillis - TimeUnit.DAYS.toMillis(30)
        SearchDateRange.THIS_YEAR -> Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.MONTH, Calendar.JANUARY)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
}

/**
 * Extracts a compact single-line subtitle/snippet for [item], centering around the
 * best matching query occurrence when [query] is non-blank.
 */
fun extractSearchSnippet(
    item: SavedItem,
    query: String,
    matchScope: SearchMatchScope = SearchMatchScope.ANYWHERE,
    bodySnippets: Map<String, String> = emptyMap()
): String {
    val defaultRaw = when (item.type) {
        SavedItemType.LINK -> {
            try {
                java.net.URL(item.content).host ?: item.content
            } catch (_: Exception) {
                item.content
            }
        }
        SavedItemType.IMAGE, SavedItemType.VIDEO, SavedItemType.AUDIO, SavedItemType.MEDIA -> {
            item.extractedText?.trim().orEmpty()
        }
        else -> item.preview.ifBlank { item.content }
    }
    val safeDefault = ItemTitleResolver.getDisplaySafeDescription(defaultRaw, item.type)
        .replace('\n', ' ')
        .trim()

    val trimmedQuery = SearchQueryParser.parse(query).textQuery
    if (trimmedQuery.isEmpty()) return safeDefault

    val indexedSnippet = bodySnippets[item.id]?.takeIf { it.isNotBlank() }
    val candidateFields = when (matchScope) {
        SearchMatchScope.OCR_AND_TRANSCRIPTS -> listOfNotNull(item.extractedText)
        SearchMatchScope.LINKS_AND_DOMAINS -> listOfNotNull(item.linkDescription, item.content)
        SearchMatchScope.BODIES_ONLY -> listOfNotNull(indexedSnippet, item.preview.ifBlank { item.content })
        SearchMatchScope.TITLES_ONLY -> listOf(safeDefault)
        SearchMatchScope.ANYWHERE -> listOfNotNull(
            item.extractedText?.takeIf { it.isNotBlank() },
            indexedSnippet,
            item.preview.ifBlank { item.content }.takeIf { it.isNotBlank() },
            item.linkDescription?.takeIf { it.isNotBlank() }
        )
    }.map { ItemTitleResolver.getDisplaySafeDescription(it, item.type).replace('\n', ' ').trim() }
        .filter { it.isNotBlank() }

    val terms = (listOf(trimmedQuery) + ElasticFuzzySearchEngine.tokenize(trimmedQuery)).distinct()
    for (field in candidateFields) {
        val hitIndex = terms.firstNotNullOfOrNull { term ->
            field.indexOf(term, ignoreCase = true).takeIf { it >= 0 }
        }
        if (hitIndex != null) {
            return windowAroundMatch(field, hitIndex)
        }
    }
    return indexedSnippet ?: safeDefault
}

private fun windowAroundMatch(text: String, matchIndex: Int, maxChars: Int = 120): String {
    if (text.length <= maxChars) return text
    val lead = 32
    val start = (matchIndex - lead).coerceAtLeast(0)
    val end = (start + maxChars).coerceAtMost(text.length)
    val adjustedStart = if (end == text.length) (end - maxChars).coerceAtLeast(0) else start
    val prefix = if (adjustedStart > 0) "…" else ""
    val suffix = if (end < text.length) "…" else ""
    return prefix + text.substring(adjustedStart, end).trim() + suffix
}

fun highlightSearchTerms(
    text: String,
    query: String,
    highlightColor: Color
): AnnotatedString {
    val trimmed = query.trim()
    if (trimmed.isEmpty() || text.isEmpty()) return AnnotatedString(text)

    val terms = (listOf(trimmed) + ElasticFuzzySearchEngine.tokenize(trimmed))
        .filter { it.length >= 2 }
        .distinct()
        .sortedByDescending { it.length }
    if (terms.isEmpty()) return AnnotatedString(text)

    val ranges = mutableListOf<IntRange>()
    val lower = text.lowercase()
    for (term in terms) {
        val needle = term.lowercase()
        var idx = lower.indexOf(needle)
        while (idx >= 0) {
            ranges.add(idx until (idx + needle.length))
            idx = lower.indexOf(needle, idx + needle.length)
        }
    }
    if (ranges.isEmpty()) return AnnotatedString(text)

    val merged = ranges.sortedBy { it.first }.fold(mutableListOf<IntRange>()) { acc, r ->
        val last = acc.lastOrNull()
        if (last == null || r.first > last.last + 1) acc.add(r)
        else acc[acc.lastIndex] = last.first..maxOf(last.last, r.last)
        acc
    }

    return buildAnnotatedString {
        append(text)
        for (range in merged) {
            addStyle(
                style = SpanStyle(
                    color = highlightColor,
                    fontWeight = FontWeight.SemiBold,
                    background = highlightColor.copy(alpha = 0.14f)
                ),
                start = range.first,
                end = range.last + 1
            )
        }
    }
}
