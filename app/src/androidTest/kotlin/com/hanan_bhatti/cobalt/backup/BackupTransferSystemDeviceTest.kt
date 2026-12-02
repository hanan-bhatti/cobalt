package com.hanan_bhatti.cobalt.backup

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.os.SystemClock
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hanan_bhatti.cobalt.BuildConfig
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.data.model.SavedItemType
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class BackupTransferSystemDeviceTest {
    private fun context(): Context = ApplicationProvider.getApplicationContext<Context>().also {
        check(BuildConfig.DEBUG && it.packageName.endsWith(".backupvalidation"))
    }

    @Test fun exactRestoreRequestAndCredentialsSurviveRestartWithoutPlaintextSecrets() {
        val context = context(); val store = BackupSettingsStore(context); val key = BackupCrypto.key()
        check(!store.hasRestoreRequest()) { "Finish the disposable restore scenario before this test." }
        val privateTitle = "Disposable restore request private title"
        val credential = "disposable-cloud-app-password"
        val point = BackupCheckpoint(repositoryId = UUID.randomUUID().toString(), deviceId = UUID.randomUUID().toString(),
            deviceName = "Validation", created = 12345, boundary = 1, policyVersion = 1, selection = BackupSelection(),
            records = listOf(BackupRecord(1, SavedItem(type = SavedItemType.LINK, title = privateTitle, content = "https://example.invalid"))),
            folders = emptyList(), preferences = emptyMap())
        val request = BackupRestoreRequest(point.repositoryId, BackupDestination("webdav", "https://example.invalid/backup", "validation"), point)
        try {
            store.rememberRestore(request, key, credential)
            val reopened = BackupSettingsStore(context)
            val (saved, restoredKey) = reopened.savedRestore()
            try { assertEquals(request, saved); assertArrayEquals(key, restoredKey) } finally { restoredKey.fill(0) }
            assertEquals(credential, reopened.restorePassword())
            val prefs = context.getSharedPreferences("cobalt_backup", Context.MODE_PRIVATE).all.toString()
            assertFalse(prefs.contains(credential)); assertFalse(prefs.contains(BackupCrypto.encode(key))); assertFalse(prefs.contains(privateTitle))
            File(context.filesDir, "backup-restore-requests").listFiles().orEmpty().forEach {
                assertFalse(it.readBytes().toString(Charsets.UTF_8).contains(privateTitle))
            }
        } finally { store.clearRestore(); key.fill(0) }
    }

    @Test fun backupAndRestoreHaveEligibleProgressNotificationsAndRespectDismissal() {
        val context = context(); val manager = context.getSystemService(NotificationManager::class.java)
        try {
            for (restore in listOf(false, true)) {
                val state = BackupProgress(running = true, transferRun = true, userInitiated = true, restoreRun = restore,
                    sessionId = UUID.randomUUID().toString(), operation = if (restore) "Restoring backup" else "Backing up",
                    phase = if (restore) "Checking selected files" else "Copying items", total = 10, processed = 4,
                    totalBytes = 1000, processedBytes = 400)
                val notification = BackupNotifications.notification(context, state)
                assertNotNull(notification.deleteIntent); assertTrue(notification.flags and Notification.FLAG_ONGOING_EVENT != 0)
                assertEquals((backupFraction(state) * 100).toInt(), notification.extras.getInt(Notification.EXTRA_PROGRESS))
                if (Build.VERSION.SDK_INT >= 36) assertTrue(notification.hasPromotableCharacteristics())
                manager.notify(7428, notification); SystemClock.sleep(1200)
                val posted = manager.activeNotifications.single { it.id == 7428 }.notification
                if (Build.VERSION.SDK_INT >= 36) assertTrue(posted.hasPromotableCharacteristics())
                BackupSettingsStore(context).dismissLiveUpdate(state.sessionId)
                val dismissed = BackupNotifications.notification(context, state.copy(running = false, paused = true))
                assertNotNull(dismissed.deleteIntent)
            }
        } finally {
            manager.cancel(7428)
        }
    }
}
