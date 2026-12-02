package com.hanan_bhatti.cobalt.notes

import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class CaptureDraftWriteQueueTest {
    @Test fun publishingWaitsForOnlyTheCurrentDraftAndCannotRecreateItAfterSave() = runTest {
        val finishWrite = CompletableDeferred<Unit>()
        val writes = mutableListOf<String>()
        val queue = CaptureDraftWriteQueue(this, write = { value: String -> writes.add(value); finishWrite.await() })
        queue.enqueue("note", "first")
        runCurrent()
        queue.enqueue("note", "newest")
        var published = false
        val save = async { queue.publish("note") { published = true } }
        runCurrent()
        assertFalse(published)
        finishWrite.complete(Unit)
        advanceUntilIdle()
        save.await()
        assertTrue(published)
        assertEquals(listOf("first"), writes)
        assertTrue(queue.pendingValues.isEmpty())
    }

    @Test fun publishingDoesNotWaitForOtherDraftsOrWriteTheBodyTwice() = runTest {
        val finishOther = CompletableDeferred<Unit>()
        val writes = mutableListOf<String>()
        val queue = CaptureDraftWriteQueue(this, write = { value: String ->
            writes.add(value)
            if (value == "other") finishOther.await()
        })
        queue.enqueue("a", "other")
        runCurrent()
        queue.enqueue("b", "saving")
        queue.enqueue("c", "retained")
        val save = async { queue.publish("b") { "saved" } }
        runCurrent()
        assertTrue(save.isCompleted)
        assertEquals("saved", save.await())
        assertEquals(listOf("other"), writes)
        finishOther.complete(Unit)
        advanceUntilIdle()
        assertEquals(listOf("other", "retained"), writes)
    }

    @Test fun aFailedPublishKeepsTheLatestDraftAndResumesItsDurableWrite() = runTest {
        val writes = mutableListOf<String>()
        val queue = CaptureDraftWriteQueue(this, write = { value: String -> writes.add(value) })
        val save = async {
            runCatching { queue.publish("note") {
                queue.enqueue("note", "retained after disk failure")
                throw IOException("Disk full")
            } }
        }
        advanceUntilIdle()
        assertTrue(save.await().isFailure)
        assertEquals(listOf("retained after disk failure"), writes)
    }

    @Test fun aFailedDraftWriteRetainsTheNewestQueuedTextForRetry() = runTest {
        val finishFirst = CompletableDeferred<Unit>()
        var fail = true
        val writes = mutableListOf<String>()
        val queue = CaptureDraftWriteQueue(this, write = { value: String ->
            writes.add(value)
            if (fail) { finishFirst.await(); throw IOException("Disk full") }
        })
        queue.enqueue("note", "first")
        runCurrent()
        queue.enqueue("note", "newest")
        finishFirst.complete(Unit)
        advanceUntilIdle()
        assertEquals(listOf("newest"), queue.pendingValues)
        fail = false
        queue.enqueue("note", "newest")
        advanceUntilIdle()
        assertEquals(listOf("first", "newest"), writes)
    }

    @Test fun flushingAnUnchangedDurableDraftDoesNotWriteAgain() = runTest {
        val writes = mutableListOf<String>()
        val queue = CaptureDraftWriteQueue(this, write = { value: String -> writes.add(value) })
        queue.enqueue("note", "same")
        advanceUntilIdle()
        queue.enqueue("note", "same")
        advanceUntilIdle()
        assertEquals(listOf("same"), writes)
    }
}
