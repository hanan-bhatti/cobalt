package com.hanan_bhatti.cobalt.ui.components

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import com.hanan_bhatti.cobalt.ui.components.common.LazyScrubGeometry
import com.hanan_bhatti.cobalt.ui.components.common.lazyScrollFraction
import com.hanan_bhatti.cobalt.ui.components.common.lazyScrollToEnd
import com.hanan_bhatti.cobalt.ui.components.common.nearbyScrubDelta

class FloatingScrollGeometryTest {
    @Test fun aLargeSingleItemHasAnInteriorPositionAndExactEndpoints() {
        assertEquals(0.5f, lazyScrollFraction(1, 0, 500, 1000, 1, true, true), 0.00001f)
        assertEquals(0f, lazyScrollFraction(1, 0, 0, 1000, 1, false, true), 0f)
        assertEquals(1f, lazyScrollFraction(1, 0, 900, 1000, 1, true, false), 0f)
    }
    @Test fun crossingCardBoundariesCannotReverseTheThumb() {
        val before = lazyScrollFraction(500, 249, 999, 1000, 1, true, true)
        val after = lazyScrollFraction(500, 250, 0, 40, 1, true, true)
        assertTrue(after >= before)
        assertTrue(after - before < 0.001f)
    }
    @Test fun frozenGridCoordinatesIncludeTheLastPartialRowAndRejectNonFiniteInput() {
        val grid = LazyScrubGeometry(501, 2, 200)
        assertEquals(500 to 0, grid.target(1f))
        assertEquals(0 to 0, grid.target(Float.NaN))
        assertEquals(0 to 0, grid.target(-1f))
        var previous = -1
        for (step in 0..1000) {
            val index = grid.target(step / 1000f).first
            assertTrue(index >= previous && index in 0..500)
            previous = index
        }
    }
    @Test fun bottomIncludesThePartOfTheFinalItemBelowTheViewport() = runBlocking {
        var atBottom = false
        var sought = -1
        val deltas = mutableListOf<Float>()
        lazyScrollToEnd(7, { sought = it }, { !atBottom }, { 18_000 }) {
            deltas += it; atBottom = true; it
        }
        assertEquals(7, sought)
        assertEquals(listOf(18_000f), deltas)
        assertTrue(atBottom)
    }

    @Test fun nearbyScrubUsesTheSameAnchorInBothDirections() {
        assertEquals(24, nearbyScrubDelta(12, 12, 800))
        assertEquals(-24, nearbyScrubDelta(-36, 12, 800))
        assertEquals(0, nearbyScrubDelta(-12, 12, 800))
        assertNull(nearbyScrubDelta(110, 12, 800))
        assertNull(nearbyScrubDelta(-130, 12, 800))
    }
}
