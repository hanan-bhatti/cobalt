package com.hanan_bhatti.cobalt.notes

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.hanan_bhatti.cobalt.backup.BackupCheckpoint
import com.hanan_bhatti.cobalt.backup.BackupCrypto
import com.hanan_bhatti.cobalt.backup.BackupExporter
import com.hanan_bhatti.cobalt.backup.BackupJournal
import com.hanan_bhatti.cobalt.backup.BackupRepository
import com.hanan_bhatti.cobalt.backup.BackupRestore
import com.hanan_bhatti.cobalt.backup.BackupSelection
import com.hanan_bhatti.cobalt.backup.FileBackupStorage
import com.hanan_bhatti.cobalt.data.local.AppDatabase
import com.hanan_bhatti.cobalt.data.local.SavedItemEntity
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.data.model.SavedItemType
import com.hanan_bhatti.cobalt.data.repository.CobaltRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class)
class NoteMentionsIntegrationTest {

    @Test
    fun `findBacklinks discovers file notes and excludes trashed notes`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        org.robolectric.shadows.ShadowStatFs.registerStats(
            context.filesDir.path,
            1_000_000,
            900_000,
            900_000
        )
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val store = PrivateMarkdownStore(context, fileOperations = HostTestNoteFileOperations, database = db)
        val persistence = NotePersistence(context, db, store)
        val repo = CobaltRepository(context, db)
        val targetId = "target-voice-${UUID.randomUUID()}"

        try {
            val targetItem = SavedItem(
                id = targetId,
                type = SavedItemType.AUDIO,
                title = "Design Feedback Audio",
                content = "Transcript here"
            )
            db.savedItemDao().insertItem(SavedItemEntity.fromDomainModel(targetItem))

            val liveNote = SavedItem(
                id = "live-note-${UUID.randomUUID()}",
                type = SavedItemType.TEXT,
                title = "Jacket Project Note",
                content = "Listen closely to @[Design Feedback Audio](cobalt://item/$targetId)\n\nNext steps."
            )
            persistence.save(liveNote)

            val trashedNote = SavedItem(
                id = "trashed-note-${UUID.randomUUID()}",
                type = SavedItemType.TEXT,
                title = "Old Deleted Note",
                content = "Legacy mention @[Design Feedback Audio](cobalt://item/$targetId)"
            )
            persistence.save(trashedNote)
            db.savedItemDao().setDeleted(trashedNote.id, deleted = true, now = System.currentTimeMillis())

            val unrelatedNote = SavedItem(
                id = "unrelated-note-${UUID.randomUUID()}",
                type = SavedItemType.TEXT,
                title = "Grocery List",
                content = "- Milk\n- Eggs"
            )
            persistence.save(unrelatedNote)

            val backlinks = repo.findBacklinks(targetId)
            assertEquals(listOf(liveNote.id), backlinks.map { it.id })
        } finally {
            db.close()
        }
    }

    @Test
    fun `backup restore remaps mention IDs when restored target collides with existing ID`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        org.robolectric.shadows.ShadowStatFs.registerStats(
            context.filesDir.path,
            1_000_000,
            900_000,
            900_000
        )

        val sourceDb = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val restoreDb = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val tempRoot = File(context.cacheDir, "mention-restore-${UUID.randomUUID()}").apply { mkdirs() }
        val storageRoot = File(tempRoot, "storage").apply { mkdirs() }
        val sourceMediaDir = File(tempRoot, "media").apply { mkdirs() }

        val targetId = "shared-target-${UUID.randomUUID()}"
        val noteId = "source-note-${UUID.randomUUID()}"
        val sourceStore = PrivateMarkdownStore(context, fileOperations = HostTestNoteFileOperations, database = sourceDb)
        val restoreStore = PrivateMarkdownStore(context, fileOperations = HostTestNoteFileOperations, database = restoreDb)

        try {
            val sourcePersistence = NotePersistence(context, sourceDb, sourceStore)
            val imgFile = File(sourceMediaDir, "ref.jpg").apply { writeBytes("img-bytes".toByteArray()) }

            val targetItem = SavedItem(
                id = targetId,
                type = SavedItemType.IMAGE,
                title = "Collar Sketch",
                content = imgFile.absolutePath,
                thumbnailPath = imgFile.absolutePath
            )
            val noteBody = "Details:\n\n@[Collar Sketch](cobalt://item/$targetId)\n"
            val sourceNote = SavedItem(
                id = noteId,
                type = SavedItemType.TEXT,
                title = "Fall Jacket Notes",
                content = noteBody
            )

            BackupJournal.install(sourceDb.openHelper.writableDatabase)
            val journal = BackupJournal(sourceDb).apply { enable() }
            sourceDb.savedItemDao().insertItem(SavedItemEntity.fromDomainModel(targetItem))
            sourcePersistence.save(sourceNote)

            val repo = BackupRepository(FileBackupStorage(storageRoot), UUID.randomUUID().toString(), BackupCrypto.key())
            val selection = BackupSelection(attachments = true)
            val exporter = BackupExporter(context, journal)
            val exportedTargetRecord = exporter.export(
                repo = repo,
                sequence = 1L,
                entity = SavedItemEntity.fromDomainModel(targetItem),
                selection = selection
            )
            val exportedNoteRecord = exporter.export(
                repo = repo,
                sequence = 2L,
                entity = sourceDb.savedItemDao().getItemById(noteId)!!,
                selection = selection
            )

            val checkpoint = BackupCheckpoint(
                repositoryId = repo.repositoryId,
                deviceId = UUID.randomUUID().toString(),
                deviceName = "Pixel",
                created = 42L,
                boundary = 2L,
                policyVersion = 1,
                selection = selection,
                records = listOf(exportedTargetRecord, exportedNoteRecord),
                folders = emptyList(),
                preferences = emptyMap()
            )

            // Pre-populate restoreDb with a different item under `targetId` so restore forces a UUID remap
            val conflictingExisting = SavedItem(
                id = targetId,
                type = SavedItemType.TEXT,
                title = "Existing Pre-collision Item",
                content = "Already on device"
            )
            restoreDb.savedItemDao().insertItem(SavedItemEntity.fromDomainModel(conflictingExisting))

            val restore = BackupRestore(context, restoreDb, noteStore = restoreStore)
            val (restoredCount, _) = restore.restore(
                repo = repo,
                checkpoint = checkpoint,
                selection = selection.copy(settings = emptySet()),
                preferences = false
            )
            assertEquals(2, restoredCount)

            val allRestored = restoreDb.savedItemDao().getAllItems().map { it.toDomainModel() }
            val restoredTarget = allRestored.first { it.title == "Collar Sketch" }
            assertFalse("Colliding target ID should have been remapped", restoredTarget.id == targetId)

            val restorePersistence = NotePersistence(context, restoreDb, restoreStore)
            val loadedNote = restorePersistence.load(noteId, includeSmallBody = true)!!
            assertTrue(
                "Expected remapped mention URI for ${restoredTarget.id}, got: ${loadedNote.content}",
                loadedNote.content.contains("cobalt://item/${restoredTarget.id}")
            )
            assertFalse(
                "Old colliding URI should no longer remain in restored note",
                loadedNote.content.contains("cobalt://item/$targetId")
            )

            val restoreRepo = CobaltRepository(context, restoreDb)
            val backlinks = restoreRepo.findBacklinks(restoredTarget.id)
            assertEquals(listOf(noteId), backlinks.map { it.id })
        } finally {
            sourceDb.close()
            restoreDb.close()
            tempRoot.deleteRecursively()
        }
    }
}
