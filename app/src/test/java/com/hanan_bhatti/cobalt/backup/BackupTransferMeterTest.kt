package com.hanan_bhatti.cobalt.backup

import java.time.Duration
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class BackupTransferMeterTest {
    @Test fun preparationTimeDoesNotDiluteTheFirstTransferRate() {
        var rate = 0L
        val meter = BackupTransferMeter { _, _, value, _, _, _, _ -> rate = value }
        ShadowSystemClock.advanceBy(Duration.ofSeconds(20))
        meter.update(0, 100000, "Uploading")
        ShadowSystemClock.advanceBy(Duration.ofMillis(500))
        meter.update(100000, 100000, "Uploading")
        assertEquals(200000L, rate)
    }

    @Test fun verificationDownloadsHaveSpeedWithoutInflatingUploadedBytes() {
        var speed = 0L
        var uploaded = 0L
        var direction = ""
        var timestamp = 0L
        val meter = BackupTransferMeter { _, _, rate, at, _, bytes, kind ->
            speed = rate; uploaded = bytes; direction = kind; timestamp = at
        }
        meter.update(0, 65536, "Downloading")
        ShadowSystemClock.advanceBy(Duration.ofMillis(500))
        meter.update(32768, 65536, "Downloading")
        assertTrue(speed > 0)
        assertEquals(0L, uploaded)
        assertEquals("Downloading", direction)
        val lastBytes = timestamp
        ShadowSystemClock.advanceBy(Duration.ofSeconds(3))
        meter.update(0, 0, "Checking cloud files")
        assertEquals(lastBytes, timestamp)
        meter.update(0, 100, "Uploading")
        meter.update(100, 100, "Uploading")
        assertEquals(100L, uploaded)
        assertEquals("Uploading", direction)
    }
    @Test fun verificationRequestsKeepTheRollingTrafficRateAndSeparateUploadedBytes() {
        var rate = 0L
        var uploaded = 0L
        val meter = BackupTransferMeter { _, _, value, _, _, bytes, _ -> rate = value; uploaded = bytes }
        meter.update(0, 100000, "Uploading")
        ShadowSystemClock.advanceBy(Duration.ofMillis(500))
        meter.update(100000, 100000, "Uploading")
        assertEquals(200000L, rate)
        meter.update(100000, 100000, "Waiting for server")
        assertEquals(200000L, rate)
        meter.update(0, 1000, "Downloading")
        assertEquals(200000L, rate)
        ShadowSystemClock.advanceBy(Duration.ofMillis(500))
        meter.update(1000, 1000, "Downloading")
        assertEquals(200000L, rate)
        ShadowSystemClock.advanceBy(Duration.ofMillis(500))
        meter.update(0, 0, "Checking cloud files")
        assertEquals(67333L, rate)
        assertEquals(100000L, uploaded)
    }
    @Test fun repeatedCallbacksDoNotCountBytesTwiceAndIdleTrafficExpires() {
        var rate = 0L
        var uploaded = 0L
        var timestamp = 0L
        val meter = BackupTransferMeter { _, _, value, at, _, bytes, _ -> rate = value; uploaded = bytes; timestamp = at }
        meter.update(0, 1000, "Uploading")
        ShadowSystemClock.advanceBy(Duration.ofMillis(500))
        meter.update(1000, 1000, "Uploading")
        meter.update(1000, 1000, "Uploading")
        assertEquals(1000L, uploaded)
        assertEquals(2000L, rate)
        val lastBytes = timestamp
        ShadowSystemClock.advanceBy(Duration.ofMillis(BACKUP_RATE_WINDOW_MILLIS))
        meter.update(0, 0, "Checking cloud files")
        assertEquals(0L, rate)
        assertEquals(lastBytes, timestamp)
    }
}
