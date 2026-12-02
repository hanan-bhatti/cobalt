package com.hanan_bhatti.cobalt.backup

import android.app.Application
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class)
class BackupErrorsTest {
    @Test fun restoreErrorsNameDeviceSpaceAndDoNotSuggestRetypingAnAuthenticatedPassword() {
        assertTrue(restoreFailureMessage(org.robolectric.RuntimeEnvironment.getApplication(), java.io.IOException("No space left on device")).contains("device storage"))
        val verification = restoreFailureMessage(org.robolectric.RuntimeEnvironment.getApplication(), java.security.GeneralSecurityException())
        assertFalse(verification.contains("password"))
        assertTrue(verification.contains("verification"))
        assertTrue(verification.contains("Completed items are kept"))
    }
    @Test fun onlyTransientTransferFailuresAutomaticallyRetry() {
        assertTrue(backupCanRetry(java.net.SocketTimeoutException()))
        assertTrue(backupCanRetry(BackupStorageException("retry", "Server temporarily unavailable")))
        assertFalse(backupCanRetry(BackupStorageException("access", "Sign in again")))
        assertFalse(backupCanRetry(java.security.GeneralSecurityException()))
        assertFalse(backupCanRetry(javax.net.ssl.SSLHandshakeException("Certificate not trusted")))
    }
}
