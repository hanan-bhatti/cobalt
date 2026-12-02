package com.hanan_bhatti.cobalt.notes

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class NoteStorageOverviewTest {
    @Test fun everyMeasuredSizeAndCountSurvivesThePersistentDisplayCache() {
        val report = NoteStorageManager.Report(10, 20, 30, 40, 50, 60, 70, 8, -1,
            90, 10, 110, 12, 130, 140, 150, 160, 170, 180, 190, 200, 210)
        assertEquals(report, NoteStorageOverview.decode(NoteStorageOverview.encode(report)))
    }
    @Test fun missingOrCorruptCacheNeverInventsAnEmptyStorageReport() {
        assertNull(NoteStorageOverview.decode(null))
        assertNull(NoteStorageOverview.decode("not json"))
        assertNull(NoteStorageOverview.decode("{}"))
        assertNull(NoteStorageOverview.decode("{\"version\":2}"))
        val report = NoteStorageManager.Report(10, 20, 30, 40, 50, 60, 70, 8, 5)
        assertNull(NoteStorageOverview.decode(NoteStorageOverview.encode(report).replace("\"current\":10", "\"current\":-1")))
    }
}
