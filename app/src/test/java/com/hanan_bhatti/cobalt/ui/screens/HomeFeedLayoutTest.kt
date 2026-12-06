package com.hanan_bhatti.cobalt.ui.screens

import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.data.model.SavedItemType
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.util.Locale
import java.util.TimeZone

class HomeFeedLayoutTest {
    @Test
    fun groupsByLocalDayAndKeepsCardOrderAndIndex() {
        val feed = listOf(
            note("latest", "2026-12-05T00:10:00Z"),
            note("same-local-day", "2026-12-04T22:00:00Z"),
            note("previous", "2026-12-04T13:00:00Z"),
            note("recent", "2026-12-02T13:00:00Z"),
            note("same-year", "2026-11-02T13:00:00Z"),
            note("past-year", "2025-12-05T13:00:00Z")
        )

        val headers = buildHomeDayHeaders(
            feed,
            nowMillis = Instant.parse("2026-12-05T12:00:00Z").toEpochMilli(),
            locale = Locale.US,
            timeZone = TimeZone.getTimeZone("Asia/Karachi")
        )
        val grid = buildHomeGridEntries(feed, headers)

        assertEquals(listOf(0, 2, 3, 4, 5), headers.keys.toList())
        assertEquals(listOf("TODAY", "YESTERDAY", "3 DAYS AGO", "NOV 2", "DEC 5, 2025"), headers.values.map { it.label })
        assertEquals(listOf(true, false, false, false, false), grid.filterIsInstance<HomeGridEntry.Header>().map { it.isFirst })
        assertEquals("grid_day_2026339_0", grid.first().key)
        assertEquals(feed.indices.toList(), grid.filterIsInstance<HomeGridEntry.Card>().map { it.itemIndex })
        assertEquals(feed.map { it.id }, grid.filterIsInstance<HomeGridEntry.Card>().map { it.key })
    }

    @Test
    fun feedWithoutDayHeadersContainsOnlyCards() {
        val item = note("only", "2026-12-05T00:10:00Z")
        assertEquals(listOf(HomeGridEntry.Card(item, 0)), buildHomeGridEntries(listOf(item), emptyMap()))
        assertEquals(emptyMap<Int, HomeDayHeader>(), buildHomeDayHeaders(emptyList()))
    }

    private fun note(id: String, timestamp: String): SavedItem = SavedItem(
        id = id,
        title = "Test note",
        content = "",
        type = SavedItemType.TEXT,
        timestamp = Instant.parse(timestamp).toEpochMilli()
    )
}
