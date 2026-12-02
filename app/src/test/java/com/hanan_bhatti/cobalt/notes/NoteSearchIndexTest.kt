package com.hanan_bhatti.cobalt.notes

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.hanan_bhatti.cobalt.data.local.AppDatabase
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.data.model.SavedItemType
import com.hanan_bhatti.cobalt.util.SearchQueryParser
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class NoteSearchIndexTest {

    @Test
    fun findsDeepWordsBeyond32KbAndStreamsOversizedFilesBeyond256Kb() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val store = PrivateMarkdownStore(
                context,
                fileOperations = HostTestNoteFileOperations,
                sharedStorage = false,
                database = db
            )
            val persistence = NotePersistence(context, database = db, store = store)

            // Note 1: ~60 KB (past old 32 KB SEARCH_PREFIX_BYTES, inside new 256 KB Tier 1 FTS index)
            val body60Kb = "alpha filler paragraph ".repeat(2_600) + "\nquantum_lattice_checkpoint\n" + "omega tail ".repeat(50)
            val saved60 = persistence.save(
                SavedItem(
                    id = "note-60k",
                    type = SavedItemType.TEXT,
                    title = "Research 60K",
                    content = body60Kb
                )
            )

            // Note 2: ~310 KB (past 256 KB INDEX_CAP_BYTES -> found via Tier 2 on-the-fly streaming scan)
            val body310Kb = "standard log line entry ".repeat(13_000) + "\nhyperion_deep_needle\n"
            val saved310 = persistence.save(
                SavedItem(
                    id = "note-310k",
                    type = SavedItemType.TEXT,
                    title = "Huge Log 310K",
                    content = body310Kb
                )
            )

            // Tier 1 FTS lookup past 32 KB
            val hits60 = NoteSearchIndex.search(
                database = db,
                store = store,
                parsed = SearchQueryParser.parse("quantum_lattice_checkpoint"),
                allNotes = listOf(saved60, saved310)
            )
            assertEquals(listOf("note-60k"), hits60.map { it.noteId })
            assertTrue(hits60.first().snippet.contains("quantum_lattice_checkpoint", ignoreCase = true))

            // Tier 2 streaming lookup past 256 KB
            val hits310 = NoteSearchIndex.search(
                database = db,
                store = store,
                parsed = SearchQueryParser.parse("hyperion_deep_needle"),
                allNotes = listOf(saved60, saved310)
            )
            assertEquals(listOf("note-310k"), hits310.map { it.noteId })
            assertTrue(hits310.first().snippet.contains("hyperion_deep_needle", ignoreCase = true))

            // Fuzzy / abbreviation query deep inside 60 KB file note ("lb 03" -> "lab 03")
            val labNote = persistence.save(
                SavedItem(
                    id = "note-lab",
                    type = SavedItemType.TEXT,
                    title = "Coursework",
                    content = "intro filler ".repeat(1_000) + "\nCompleted Lab 03 assignment\n"
                )
            )
            val fuzzyHits = NoteSearchIndex.search(
                database = db,
                store = store,
                parsed = SearchQueryParser.parse("lb 03"),
                allNotes = listOf(saved60, labNote)
            )
            assertTrue(fuzzyHits.any { it.noteId == "note-lab" })

            // Incremental removal clears note from Tier 1 index
            NoteSearchIndex.removeNote(db.openHelper.writableDatabase, "note-60k")
            db.savedItemDao().setDeleted("note-60k", true, System.currentTimeMillis())
            val afterDelete = NoteSearchIndex.search(
                database = db,
                store = store,
                parsed = SearchQueryParser.parse("quantum_lattice_checkpoint"),
                allNotes = listOf(saved310)
            )
            assertTrue(afterDelete.isEmpty())
        } finally {
            db.close()
        }
    }
}
