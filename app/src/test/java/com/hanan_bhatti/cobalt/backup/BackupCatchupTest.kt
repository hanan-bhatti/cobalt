package com.hanan_bhatti.cobalt.backup

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class BackupCatchupTest {
    @Test fun editsDuringFullCopyAreCoalescedIntoOneRecentCopy() = runBlocking {
        var requested = 0L
        var pending = false
        var copiedVersion = -1L
        val copies = mutableListOf<Boolean>()
        assertTrue(backupCatchupBatches(true, { requested }, { pending }, { true }, { copiedVersion = it }) { full ->
            copies += full
            if (copies.size == 1) { requested += 200; pending = true } else pending = false
            true
        })
        assertEquals(listOf(true, false), copies)
        assertFalse(pending)
        assertEquals(requested, copiedVersion)
    }

    @Test fun aDraftOrPreferenceChangeAfterCaptureStillGetsAnotherCopy() = runBlocking {
        var requested = 0L
        var copies = 0
        backupCatchupBatches(false, { requested }, { false }, { true }) {
            if (++copies == 1) requested++
            true
        }
        assertEquals(2, copies)
    }

    @Test fun failureKeepsPendingChangesAndDoesNotSpinThroughRetries() = runBlocking {
        var copies = 0
        assertFalse(backupCatchupBatches(false, { 1 }, { true }, { true }) { copies++; false })
        assertEquals(1, copies)
    }

    @Test fun pausingAutomaticBackupStopsFollowupAfterTheCurrentCopy() = runBlocking {
        var copies = 0
        assertTrue(backupCatchupBatches(true, { 1 }, { true }, { false }) { copies++; true })
        assertEquals(1, copies)
    }
}
