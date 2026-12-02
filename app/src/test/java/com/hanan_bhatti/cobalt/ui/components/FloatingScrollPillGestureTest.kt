package com.hanan_bhatti.cobalt.ui.components

import android.app.Application
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.hanan_bhatti.cobalt.ui.components.common.FloatingScrollPill
import com.hanan_bhatti.cobalt.ui.components.common.ScrollAdapter
import com.hanan_bhatti.cobalt.ui.components.common.rememberLazyListScrollAdapter
import com.hanan_bhatti.cobalt.ui.components.notes.NoteByteRange
import com.hanan_bhatti.cobalt.ui.components.notes.NoteScrollAdapter

/** Real touch delivery, measurement and asynchronous lazy-list publication. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class FloatingScrollPillGestureTest {
    @get:Rule val compose = createComposeRule()

    private fun advance() { repeat(24) { compose.mainClock.advanceTimeBy(32) } }

    private fun grip(): Offset {
        val top = compose.onNodeWithContentDescription("Scroll to top").fetchSemanticsNode().boundsInRoot
        val bottom = compose.onNodeWithContentDescription("Scroll to bottom").fetchSemanticsNode().boundsInRoot
        return Offset(top.center.x, (top.center.y + bottom.center.y) / 2)
    }

    private fun dragToEnd() {
        val from = grip()
        val end = compose.onRoot().fetchSemanticsNode().boundsInRoot.bottom - 1
        println("SCROLL_GESTURE grip=$from end=$end root=${compose.onRoot().fetchSemanticsNode().boundsInRoot}")
        compose.onRoot().performTouchInput {
            down(from)
            moveTo(Offset(from.x, end), delayMillis = 8)
            up()
        }
        advance()
    }

    @Test fun ordinarySwipesKeepReachingTheListWhileThePillIsVisible() {
        compose.mainClock.autoAdvance = false
        val state = LazyListState()
        compose.setContent {
            MaterialTheme {
                val real = rememberLazyListScrollAdapter(state)
                val adapter = remember(real) { object : ScrollAdapter by real { override val isScrolling get() = true } }
                Box(Modifier.fillMaxSize()) {
                    LazyColumn(Modifier.fillMaxSize(), state = state) {
                        items(100) { Text("Card $it", Modifier.fillMaxWidth().height(100.dp)) }
                    }
                    FloatingScrollPill(adapter, useBlur = false, topPadding = 10.dp, bottomPadding = 10.dp)
                }
            }
        }
        advance()
        compose.onNodeWithContentDescription("Scroll to top").assertIsDisplayed()
        compose.onRoot().performTouchInput { swipeUp(durationMillis = 200) }
        advance()
        val first = state.firstVisibleItemIndex
        assertTrue("A visible scrollbar must not block the first content swipe", first > 0)
        compose.onRoot().performTouchInput { swipeUp(durationMillis = 200) }
        advance()
        compose.runOnIdle {
            assertTrue("The next swipe must work while the scrollbar remains visible", state.firstVisibleItemIndex > first)
        }
    }

    @Test fun aFastReleaseReachesTheBottomOfAnOversizedLastCardAndArrowsStillWork() {
        compose.mainClock.autoAdvance = false
        val state = LazyListState()
        compose.setContent {
            MaterialTheme {
                val real = rememberLazyListScrollAdapter(state)
                val adapter = remember(real) { object : ScrollAdapter by real {
                    override val isScrolling get() = true
                    override fun beginScrub() { println("SCROLL_GESTURE begin list"); real.beginScrub() }
                    override suspend fun scrollToFraction(fraction: Float) {
                        println("SCROLL_GESTURE list fraction=$fraction")
                        real.scrollToFraction(fraction)
                    }
                } }
                Box(Modifier.fillMaxSize()) {
                    LazyColumn(Modifier.fillMaxSize(), state = state) {
                        items(40) { Text("Card $it", Modifier.fillMaxWidth().height((40 + it % 7 * 31).dp)) }
                        item {
                            Box(Modifier.fillMaxWidth().height(4000.dp), contentAlignment = Alignment.BottomStart) {
                                Text("Tail marker")
                            }
                        }
                    }
                    FloatingScrollPill(adapter, useBlur = false, topPadding = 10.dp, bottomPadding = 10.dp)
                }
            }
        }
        advance()
        dragToEnd()
        compose.runOnIdle { assertFalse(state.canScrollForward) }
        compose.onNodeWithText("Tail marker").assertIsDisplayed()
        val top = compose.onNodeWithContentDescription("Scroll to top").fetchSemanticsNode().boundsInRoot.center
        compose.onRoot().performTouchInput { click(top) }
        advance()
        compose.runOnIdle { assertFalse(state.canScrollBackward) }
    }

    @Test fun bottomSeekWaitsForTheNewlyPreparedNoteIndexToBeLaidOut() {
        compose.mainClock.autoAdvance = false
        val state = LazyListState()
        var count by mutableIntStateOf(8)
        compose.setContent {
            MaterialTheme {
                val real = remember {
                    NoteScrollAdapter(state, 24_000,
                        complete = { count == 240 },
                        range = { item -> if (item < count) NoteByteRange(item * 100L, (item + 1) * 100L) else null },
                        prepare = { byte -> count = 240; (byte / 100).toInt() })
                }
                val adapter = remember(real) { object : ScrollAdapter by real {
                    override val isScrolling get() = true
                    override fun beginScrub() { println("SCROLL_GESTURE begin note"); real.beginScrub() }
                    override suspend fun scrollToFraction(fraction: Float) {
                        println("SCROLL_GESTURE note fraction=$fraction")
                        real.scrollToFraction(fraction)
                    }
                } }
                Box(Modifier.fillMaxSize()) {
                    LazyColumn(Modifier.fillMaxSize(), state = state) {
                        items(count) { Text(if (it == 239) "Note end" else "Block $it",
                            Modifier.fillMaxWidth().height((80 + it % 9 * 37).dp)) }
                    }
                    FloatingScrollPill(adapter, useBlur = false, topPadding = 10.dp, bottomPadding = 10.dp)
                }
            }
        }
        advance()
        dragToEnd()
        compose.runOnIdle { assertEquals(240, count); assertFalse(state.canScrollForward) }
        compose.onNodeWithText("Note end").assertIsDisplayed()
    }
}
