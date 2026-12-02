package com.hanan_bhatti.cobalt.backup

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class)
class BackupProgressPersistenceTest {
    @Test fun restartPreservesCountsBarAndElapsedTimeButClearsStaleMeasurements() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val settings = BackupSettingsStore(context)
        val progress = BackupProgress(running = true, transferRun = true, userInitiated = true,
            sessionId = "resume-session", total = 100, processed = 61, saved = 61, processedBytes = 610, totalBytes = 1000,
            phase = "Copying items", elapsedMillis = 72000, uploadBytesPerSecond = 9999, transferUpdatedAt = 5000,
            phaseStartedAt = 3000, sourceBoundary = 111)
        settings.markInterrupted(progress.sessionId); settings.rememberProgress(progress)
        val restarted = BackupSettingsStore(context)
        val restored = restarted.restoredProgress()!!
        assertTrue(restarted.interruptedTransfer())
        assertTrue(restored.paused); assertFalse(restored.running)
        assertEquals(progress.processed, restored.processed)
        assertEquals(progress.elapsedMillis, restored.elapsedMillis)
        assertEquals(progress.sessionId, restored.sessionId)
        assertEquals(backupFraction(progress), backupFraction(restored), 0f)
        assertEquals(0, restored.uploadBytesPerSecond); assertEquals(0, restored.phaseStartedAt)
        assertTrue(restored.message.contains("Completed files are saved"))
    }
    @Test fun deliberatePauseDoesNotAutoResumeAndPolicyChangesInvalidateSavedProgress() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = BackupSettingsStore(context)
        store.rememberProgress(BackupProgress(paused = true, transferRun = true, sessionId = "paused", total = 10, processed = 3))
        store.markFinished()
        assertFalse(store.interruptedTransfer())
        assertTrue(store.restoredProgress()!!.paused)
        store.save(store.state.value.copy(policyVersion = store.state.value.policyVersion + 1))
        assertNull(store.savedProgress())
    }
    @Test fun liveUpdateDismissalSurvivesProcessRestartButNotANewUserRequest() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        BackupSettingsStore(context).dismissLiveUpdate("dismissed")
        assertTrue(BackupSettingsStore(context).liveUpdateDismissed("dismissed"))
        assertFalse(BackupSettingsStore(context).liveUpdateDismissed("new-request"))
    }
}
