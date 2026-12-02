package com.hanan_bhatti.cobalt.util

import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.data.model.SavedItemType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchQueryParserTest {

    @Test
    fun parsesOperatorsPhrasesAndExclusions() {
        val parsed = SearchQueryParser.parse(
            """folder:"Deep Work" type:code is:archived has:ocr "state machine" -legacy -"old api" coroutines"""
        )

        assertEquals(setOf("Deep Work"), parsed.folderFilters)
        assertEquals(setOf(SavedItemType.CODE), parsed.typeFilters)
        assertEquals(true, parsed.includeArchived)
        assertTrue(parsed.requireOcr)
        assertFalse(parsed.requireMedia)
        assertEquals(listOf("state machine"), parsed.requiredPhrases)
        assertEquals(listOf("legacy", "old api"), parsed.excludedTerms)
        assertEquals(listOf("coroutines"), parsed.positiveTerms)
        assertEquals("state machine coroutines", parsed.textQuery)
        assertEquals("\"state machine\" AND \"coroutines\"*", parsed.toFtsMatchQuery())
    }

    @Test
    fun camelCaseSubTokensAndExclusionsWorkInFuzzySearch() {
        val codeItem = SavedItem(
            id = "c1",
            type = SavedItemType.CODE,
            title = "Auth Helper",
            content = "fun fetchUserProfileToken() {}"
        )
        val excludedItem = SavedItem(
            id = "c2",
            type = SavedItemType.CODE,
            title = "Deprecated Helper",
            content = "fun fetchUserProfileTokenLegacy() {}"
        )

        val parsed = SearchQueryParser.parse("profile -legacy")
        val hits = ElasticFuzzySearchEngine.searchWithScores(listOf(codeItem, excludedItem), parsed)

        assertEquals(listOf("c1"), hits.map { it.first.id })
    }
}
