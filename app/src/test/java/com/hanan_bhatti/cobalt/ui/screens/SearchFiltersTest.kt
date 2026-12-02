package com.hanan_bhatti.cobalt.ui.screens

import androidx.compose.ui.graphics.Color
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.data.model.SavedItemType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit
import com.hanan_bhatti.cobalt.ui.components.search.SearchDateRange
import com.hanan_bhatti.cobalt.ui.components.search.SearchFilterState
import com.hanan_bhatti.cobalt.ui.components.search.SearchFolderScope
import com.hanan_bhatti.cobalt.ui.components.search.SearchMatchScope
import com.hanan_bhatti.cobalt.ui.components.search.SearchSortOrder
import com.hanan_bhatti.cobalt.ui.components.search.applySearchFiltersAndSort
import com.hanan_bhatti.cobalt.ui.components.search.extractSearchSnippet
import com.hanan_bhatti.cobalt.ui.components.search.highlightSearchTerms

class SearchFiltersTest {

    private val now = 1_750_000_000_000L

    private fun item(
        id: String,
        type: SavedItemType = SavedItemType.TEXT,
        title: String = "Title $id",
        content: String = "Content $id",
        timestamp: Long = now,
        updatedAt: Long = timestamp,
        folders: List<String> = emptyList(),
        extractedText: String? = null,
        isArchived: Boolean = false,
        sizeBytes: Long = 100L,
        bodyLocation: String = "INLINE",
        preview: String = "",
        linkDescription: String? = null
    ) = SavedItem(
        id = id,
        type = type,
        title = title,
        content = content,
        timestamp = timestamp,
        updatedAt = updatedAt,
        folders = folders,
        extractedText = extractedText,
        isArchived = isArchived,
        sizeBytes = sizeBytes,
        bodyLocation = bodyLocation,
        preview = preview,
        linkDescription = linkDescription
    )

    @Test
    fun filtersByTypeFolderArchiveAndAttributes() {
        val items = listOf(
            item("a", type = SavedItemType.TEXT, folders = listOf("Work"), extractedText = "ocr text"),
            item("b", type = SavedItemType.LINK, folders = emptyList(), content = "https://example.com"),
            item("c", type = SavedItemType.TEXT, folders = listOf("Work"), isArchived = true),
            item("d", type = SavedItemType.CODE, folders = listOf("Dev"), bodyLocation = "FILE", sizeBytes = 12_000L)
        )

        // Default excludes archived
        assertEquals(
            listOf("a", "b", "d"),
            applySearchFiltersAndSort(items, emptySet(), "", SearchFilterState(), now).map { it.id }
        )

        // Multi-type + includeArchived + specific folder
        val workFilter = SearchFilterState(
            selectedTypes = setOf(SavedItemType.TEXT),
            folderScope = SearchFolderScope.SPECIFIC,
            selectedFolders = setOf("Work"),
            includeArchived = true
        )
        assertEquals(
            listOf("a", "c"),
            applySearchFiltersAndSort(items, emptySet(), "", workFilter, now).map { it.id }
        )

        // Unfiled + Links
        val unfiledFilter = SearchFilterState(
            selectedTypes = setOf(SavedItemType.LINK),
            folderScope = SearchFolderScope.UNFILED
        )
        assertEquals(
            listOf("b"),
            applySearchFiltersAndSort(items, emptySet(), "", unfiledFilter, now).map { it.id }
        )

        // Attributes: OCR & large file notes
        assertEquals(
            listOf("a"),
            applySearchFiltersAndSort(items, emptySet(), "", SearchFilterState(onlyWithExtractedText = true), now).map { it.id }
        )
        assertEquals(
            listOf("d"),
            applySearchFiltersAndSort(items, emptySet(), "", SearchFilterState(onlyLargeFileNotes = true), now).map { it.id }
        )
    }

    @Test
    fun filtersByDateRangeAndSortsAllOrders() {
        val items = listOf(
            item("old", title = "Zebra", timestamp = now - TimeUnit.DAYS.toMillis(40), updatedAt = now - TimeUnit.DAYS.toMillis(2), sizeBytes = 500),
            item("week", title = "Alpha", timestamp = now - TimeUnit.DAYS.toMillis(3), updatedAt = now - TimeUnit.DAYS.toMillis(3), sizeBytes = 2_000),
            item("today", title = "Middle", timestamp = now - TimeUnit.MINUTES.toMillis(10), updatedAt = now - TimeUnit.MINUTES.toMillis(10), sizeBytes = 100)
        )

        assertEquals(
            listOf("old", "week", "today"),
            applySearchFiltersAndSort(items, emptySet(), "", SearchFilterState(dateRange = SearchDateRange.LAST_7_DAYS), now).map { it.id }
        )
        assertEquals(
            listOf("today", "old", "week"),
            applySearchFiltersAndSort(items, emptySet(), "", SearchFilterState(sortOrder = SearchSortOrder.UPDATED), now).map { it.id }
        )
        assertEquals(
            listOf("today", "week", "old"),
            applySearchFiltersAndSort(items, emptySet(), "", SearchFilterState(sortOrder = SearchSortOrder.NEWEST), now).map { it.id }
        )
        assertEquals(
            listOf("old", "week", "today"),
            applySearchFiltersAndSort(items, emptySet(), "", SearchFilterState(sortOrder = SearchSortOrder.OLDEST), now).map { it.id }
        )
        assertEquals(
            listOf("week", "today", "old"),
            applySearchFiltersAndSort(items, emptySet(), "", SearchFilterState(sortOrder = SearchSortOrder.ALPHABETICAL), now).map { it.id }
        )
        assertEquals(
            listOf("week", "old", "today"),
            applySearchFiltersAndSort(items, emptySet(), "", SearchFilterState(sortOrder = SearchSortOrder.LARGEST), now).map { it.id }
        )
    }

    @Test
    fun matchScopeFiltersSpecificFieldsAndFileMatches() {
        val titleItem = item("title_hit", title = "Kotlin Coroutines", content = "Other body")
        val bodyItem = item("body_hit", title = "Notes", content = "Structured concurrency with coroutines")
        val fileItem = item("file_hit", title = "Big Note", content = "", preview = "First lines", bodyLocation = "FILE")
        val ocrItem = item("ocr_hit", type = SavedItemType.IMAGE, title = "Screenshot", content = "", extractedText = "Coroutines slide deck")
        val linkItem = item("link_hit", type = SavedItemType.LINK, title = "Bookmark", content = "https://kotlinlang.org/coroutines")

        val all = listOf(titleItem, bodyItem, fileItem, ocrItem, linkItem)
        val fileIds = setOf("file_hit")

        assertEquals(
            listOf("title_hit"),
            applySearchFiltersAndSort(all, fileIds, "coroutines", SearchFilterState(matchScope = SearchMatchScope.TITLES_ONLY), now).map { it.id }
        )
        assertEquals(
            listOf("body_hit", "file_hit"),
            applySearchFiltersAndSort(all, fileIds, "coroutines", SearchFilterState(matchScope = SearchMatchScope.BODIES_ONLY), now).map { it.id }
        )
        assertEquals(
            listOf("ocr_hit"),
            applySearchFiltersAndSort(all, fileIds, "coroutines", SearchFilterState(matchScope = SearchMatchScope.OCR_AND_TRANSCRIPTS), now).map { it.id }
        )
        assertEquals(
            listOf("link_hit"),
            applySearchFiltersAndSort(all, fileIds, "coroutines", SearchFilterState(matchScope = SearchMatchScope.LINKS_AND_DOMAINS), now).map { it.id }
        )
    }

    @Test
    fun snippetExtractionCentersAroundMatchAndHighlightsTerms() {
        val longBody = "Intro paragraph with general context ".repeat(4) +
            "crucial quantum checkpoint details " +
            "followed by trailing summary notes.".repeat(3)
        val note = item("n1", content = longBody)

        val snippet = extractSearchSnippet(note, "quantum")
        assertTrue(snippet.contains("quantum"))
        assertTrue(snippet.length <= 122)

        val highlighted = highlightSearchTerms(snippet, "quantum", Color.Cyan)
        assertFalse(highlighted.spanStyles.isEmpty())
    }
}
