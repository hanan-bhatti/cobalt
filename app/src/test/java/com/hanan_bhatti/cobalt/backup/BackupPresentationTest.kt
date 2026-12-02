package com.hanan_bhatti.cobalt.backup

import org.junit.Assert.*
import org.junit.Test

class BackupPresentationTest {
    @Test fun onlyPublishedCompletionReachesOneHundredPercent() {
        val copied = BackupProgress(running = true, total = 20, processed = 20, phase = "Copying items")
        assertEquals(0.85f, backupFraction(copied), 0.001f)
        assertTrue(backupFraction(copied.copy(phase = "Verifying saved files", phaseTotal = 20, phaseProcessed = 20)) < 1f)
        assertEquals(0.99f, backupFraction(copied.copy(phase = "Publishing backup index")), 0.001f)
        assertEquals(1f, backupFraction(copied.copy(completed = true)), 0f)
    }
    @Test fun completedLocationsAreNotCountedTwice() {
        val state = BackupProgress(totalDestinations = 2, completedDestinations = 1, total = 20, processed = 20,
            phase = "Save location complete")
        assertEquals(0.5f, backupFraction(state), 0f)
        assertEquals(0.5f, backupFraction(state.copy(checkRun = true)), 0f)
        assertEquals(0.5f, backupFraction(state.copy(phase = "Opening save location", processed = 0)), 0f)
    }
    @Test fun restoreKeepsVerificationSeparateFromPublishingAndEstimatesALargeFile() {
        val mib = 1024L * 1024
        val state = BackupProgress(running = true, restoreRun = true, phase = "Checking selected files",
            processedBytes = 10 * mib, totalBytes = 30 * mib, total = 1, phaseStartedAt = 1000)
        assertEquals(0.2f, backupFraction(state), 0.001f)
        assertEquals(10L, backupStageEstimate(state, 6000))
        assertEquals(0.6f, backupFraction(state.copy(phase = "Restoring items", processed = 0)), 0.001f)
        assertTrue(backupFraction(state.copy(phase = "Restoring items", processed = 1)) < 1f)
    }
    @Test fun anInterruptedLargeFileKeepsItsBarWhileReceiptsAreRebuilt() {
        val copied = BackupProgress(running = true, total = 1, processed = 0, processedBytes = 700, totalBytes = 1000,
            phase = "Copying items")
        val saved = backupFraction(copied)
        assertTrue(saved > 0.5f)
        assertEquals(saved, backupFraction(copied.copy(running = false, paused = true, phase = "Resuming saved progress",
            processedBytes = 0, resumeFloor = saved)), 0f)
    }
    @Test fun speedAndEstimateNeverCarryAcrossPauseOrProcessRestart() {
        val state = BackupProgress(running = true, transferUpdatedAt = 5000, uploadBytesPerSecond = 1000)
        assertEquals(1000, backupRate(state, 5500))
        assertEquals(1000, backupRate(state, 8000))
        assertEquals(1000, backupRate(state, 9000))
        assertEquals(0, backupRate(state, 13000))
        assertEquals(0, backupRate(state.copy(running = false, paused = true), 5500))
        assertEquals(0, backupRate(state, 100))
        assertNull(backupStageEstimate(state, 5500))
    }
    @Test fun freshTransferBetweenUiClockTicksNeverBecomesZero() {
        val state = BackupProgress(running = true, transferUpdatedAt = 5250, uploadBytesPerSecond = 125000)
        assertEquals(125000, backupRate(state, tick = 5000, currentTime = 5251))
        assertEquals(125000, backupRate(state, tick = 5000, currentTime = 6000))
        assertEquals(0, backupRate(state, tick = 5000, currentTime = 13250))
        assertEquals(0, backupRate(state.copy(running = false), tick = 5000, currentTime = 5251))
    }
    @Test fun elapsedTimeNeverRoundsMeasuredMinutesUpward() {
        assertEquals("59s", backupElapsedDuration(59))
        assertEquals("1m 0s", backupElapsedDuration(60))
        assertEquals("1m 1s", backupElapsedDuration(61))
        assertEquals("59m 59s", backupElapsedDuration(3599))
        assertEquals("1h 0m 1s", backupElapsedDuration(3601))
    }
    @Test fun noticesDistinguishPartialCopiesFatalErrorsAndPublishedSuccess() {
        assertEquals(BackupNotice.Warning, backupNotice(BackupProgress(error = true, warning = true, attention = 1)))
        assertEquals(BackupNotice.Error, backupNotice(BackupProgress(error = true, completed = true)))
        assertEquals(BackupNotice.Success, backupNotice(BackupProgress(completed = true)))
        assertEquals(BackupNotice.Neutral, backupNotice(BackupProgress(completed = true, restoreReview = true)))
        assertEquals(BackupNotice.Warning, backupNotice(BackupProgress(paused = true)))
    }
    @Test fun largeFileEstimateUsesMeasuredBytesAndExcludesResumedPrefix() {
        val mib = 1024L * 1024
        val state = BackupProgress(running = true, phase = "Copying items", phaseStartedAt = 1000,
            phaseStartBytes = 10 * mib, processedBytes = 20 * mib, totalBytes = 40 * mib)
        assertEquals(10L, backupStageEstimate(state, 6000))
        assertNull(backupStageEstimate(state.copy(processedBytes = 10 * mib), 6000))
        assertNull(backupStageEstimate(state.copy(running = false), 6000))
    }
}
