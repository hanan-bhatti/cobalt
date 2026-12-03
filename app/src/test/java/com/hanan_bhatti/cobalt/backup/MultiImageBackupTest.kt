package com.hanan_bhatti.cobalt.backup

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.hanan_bhatti.cobalt.data.local.AppDatabase
import com.hanan_bhatti.cobalt.data.local.SavedItemEntity
import com.hanan_bhatti.cobalt.data.model.ImageAttachment
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.data.model.SavedItemType
import com.hanan_bhatti.cobalt.data.model.resolvedImageAttachments
import com.hanan_bhatti.cobalt.notes.HostTestNoteFileOperations
import com.hanan_bhatti.cobalt.notes.NoteStorageManager
import com.hanan_bhatti.cobalt.notes.PrivateMarkdownStore
import com.hanan_bhatti.cobalt.notes.TrashManager
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class)
class MultiImageBackupTest {

    @Test
    fun multiImageExportAndRestorePreservesAllImagesAndPerImageDescriptions() = runBlocking {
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
        val tempRoot = File(context.cacheDir, "multi-img-backup-${UUID.randomUUID()}").apply { mkdirs() }
        val storageRoot = File(tempRoot, "storage").apply { mkdirs() }
        val mediaRoot = File(tempRoot, "source-media").apply { mkdirs() }

        try {
            val img0 = File(mediaRoot, "cover.jpg").apply { writeBytes("cover-image-bytes".toByteArray()) }
            val img1 = File(mediaRoot, "detail.png").apply { writeBytes("second-image-bytes".toByteArray()) }
            val img2 = File(mediaRoot, "diagram.webp").apply { writeBytes("third-image-bytes".toByteArray()) }

            val item = SavedItem(
                id = "multi-item-1",
                type = SavedItemType.IMAGE,
                title = "Architecture sketches",
                content = img0.absolutePath,
                thumbnailPath = img0.absolutePath,
                extractedText = "Main item note",
                imageAttachments = listOf(
                    ImageAttachment(path = img0.absolutePath, description = "Cover whiteboard"),
                    ImageAttachment(path = img1.absolutePath, description = "Sequence diagram"),
                    ImageAttachment(path = img2.absolutePath, description = "Database schema")
                )
            )

            val journal = BackupJournal(sourceDb)
            val exporter = BackupExporter(context, journal)
            val repo = BackupRepository(FileBackupStorage(storageRoot), UUID.randomUUID().toString(), BackupCrypto.key())
            val selection = BackupSelection(attachments = true)

            val exportedRecord = exporter.export(
                repo = repo,
                sequence = 1L,
                entity = SavedItemEntity.fromDomainModel(item),
                selection = selection
            )

            assertEquals(setOf("content", "image_1", "image_2"), exportedRecord.assets.keys)
            assertEquals(listOf("Cover whiteboard", "Sequence diagram", "Database schema"), exportedRecord.item.imageAttachments.map { it.description })
            assertTrue(exportedRecord.item.imageAttachments.all { it.path.isEmpty() })

            val checkpoint = BackupCheckpoint(
                repositoryId = repo.repositoryId,
                deviceId = UUID.randomUUID().toString(),
                deviceName = "Pixel",
                created = 42L,
                boundary = 1L,
                policyVersion = 1,
                selection = selection,
                records = listOf(exportedRecord),
                folders = emptyList(),
                preferences = emptyMap()
            )

            val store = PrivateMarkdownStore(context, fileOperations = HostTestNoteFileOperations, database = restoreDb)
            val restore = BackupRestore(context, restoreDb, store)
            val result = restore.restore(repo, checkpoint, selection.copy(settings = emptySet()), preferences = false)
            assertEquals(1 to 0, result)

            val restoredEntity = restoreDb.savedItemDao().getItemById(item.id)
            assertNotNull(restoredEntity)
            val restored = restoredEntity!!.toDomainModel()
            val attachments = restored.resolvedImageAttachments()
            assertEquals(3, attachments.size)
            assertEquals(
                listOf("Cover whiteboard", "Sequence diagram", "Database schema"),
                attachments.map { it.description }
            )
            assertEquals("cover-image-bytes", File(attachments[0].path).readText())
            assertEquals("second-image-bytes", File(attachments[1].path).readText())
            assertEquals("third-image-bytes", File(attachments[2].path).readText())
            assertEquals(attachments[0].path, restored.content)
            assertEquals(attachments[0].path, restored.thumbnailPath)
        } finally {
            sourceDb.close()
            restoreDb.close()
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun legacySingleImageBackupStillRestoresCleanly() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        org.robolectric.shadows.ShadowStatFs.registerStats(
            context.filesDir.path,
            1_000_000,
            900_000,
            900_000
        )

        val restoreDb = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val tempRoot = File(context.cacheDir, "legacy-img-backup-${UUID.randomUUID()}").apply { mkdirs() }

        try {
            val repo = BackupRepository(FileBackupStorage(tempRoot), UUID.randomUUID().toString(), BackupCrypto.key())
            val payload = repo.upload("legacy-single-bytes".toByteArray().inputStream())
            val legacyRecord = BackupRecord(
                sequence = 1L,
                item = SavedItem(
                    id = "legacy-img-1",
                    type = SavedItemType.IMAGE,
                    title = "Old single photo",
                    content = ""
                ),
                assets = mapOf("content" to payload),
                assetExtensions = mapOf("content" to ".jpg")
            )
            val checkpoint = BackupCheckpoint(
                repositoryId = repo.repositoryId,
                deviceId = UUID.randomUUID().toString(),
                deviceName = "LegacyPhone",
                created = 10L,
                boundary = 1L,
                policyVersion = 1,
                selection = BackupSelection(attachments = true),
                records = listOf(legacyRecord),
                folders = emptyList(),
                preferences = emptyMap()
            )
            val store = PrivateMarkdownStore(context, fileOperations = HostTestNoteFileOperations, database = restoreDb)
            val result = BackupRestore(context, restoreDb, store)
                .restore(repo, checkpoint, checkpoint.selection.copy(settings = emptySet()), preferences = false)
            assertEquals(1 to 0, result)

            val restored = restoreDb.savedItemDao().getItemById("legacy-img-1")!!.toDomainModel()
            assertEquals("legacy-single-bytes", File(restored.content).readText())
            assertEquals(1, restored.resolvedImageAttachments().size)
        } finally {
            restoreDb.close()
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun upgradedBackupJournalAllowsTrashMoveFolderMoveAndMultiImagePurge() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val mediaDir = File(context.filesDir, "media/images").apply { mkdirs() }
        val itemId = "trash-multi-${UUID.randomUUID()}"
        val img0 = File(mediaDir, "$itemId-0.jpg").apply { writeBytes("zero".toByteArray()) }
        val img1 = File(mediaDir, "$itemId-1.jpg").apply { writeBytes("one".toByteArray()) }
        val img2 = File(mediaDir, "$itemId-2.jpg").apply { writeBytes("two".toByteArray()) }

        try {
            val sql = db.openHelper.writableDatabase
            // Simulate upgraded v17 -> v18 backup_item_versions where ALTER TABLE appended
            // imageAttachmentsJson AFTER historyState.
            val savedColsExceptNew = listOf(
                "id", "type", "title", "content", "timestamp", "foldersJson", "extractedText",
                "thumbnailPath", "orderIndex", "isSynced", "linkTitle", "linkDescription", "linkImage",
                "isBackedUp", "sizeBytes", "isPendingBackup", "isUnavailable", "mediaType", "watchStatus",
                "genresJson", "watchProvidersJson", "trailerUrl", "backdropUrl", "releaseYear", "rating",
                "runtime", "tagline", "budget", "revenue", "status", "productionCompaniesJson",
                "isArchived", "updatedAt", "isDeleted", "traktId", "tmdbId", "imdbId", "inWatchlist",
                "userRating", "lastWatchedAt", "showProgressJson", "mediaFactsJson",
                "watchStatusOverride", "bodyLocation", "contentHash", "byteLength", "formatVersion",
                "preview", "bodyMissing"
            ).joinToString(",")
            sql.execSQL(
                "CREATE TABLE backup_item_versions AS SELECT CAST(0 AS INTEGER) AS sequence, $savedColsExceptNew, CAST(NULL AS TEXT) AS historyState FROM saved_items WHERE 0"
            )
            sql.execSQL("ALTER TABLE backup_item_versions ADD COLUMN imageAttachmentsJson TEXT NOT NULL DEFAULT '[]'")
            BackupJournal.install(sql)
            val journal = BackupJournal(db).apply { enable() }

            val item = SavedItem(
                id = itemId,
                type = SavedItemType.IMAGE,
                title = "Multi photo",
                content = img0.absolutePath,
                thumbnailPath = img0.absolutePath,
                folders = listOf("Design"),
                imageAttachments = listOf(
                    ImageAttachment(img0.absolutePath, "First"),
                    ImageAttachment(img1.absolutePath, "Second"),
                    ImageAttachment(img2.absolutePath, "Third")
                )
            )
            db.savedItemDao().insertItem(SavedItemEntity.fromDomainModel(item))

            // Move to another folder
            db.savedItemDao().insertItem(
                SavedItemEntity.fromDomainModel(item.copy(folders = listOf("Archive")))
            )
            val moved = db.savedItemDao().getItemById(itemId)!!.toDomainModel()
            assertEquals(listOf("Archive"), moved.folders)
            assertEquals(3, moved.resolvedImageAttachments().size)

            // Move to Trash must succeed without SQLite trigger constraint errors
            val trashManager = TrashManager(
                context = context,
                database = db,
                scheduleWork = false,
                fileOperations = HostTestNoteFileOperations
            )
            assertTrue(trashManager.delete(itemId))
            assertTrue(db.savedItemDao().getItemById(itemId)!!.isDeleted)
            assertTrue(img0.exists() && img1.exists() && img2.exists())

            // Verify Trash card storage calculation accurately counts all 3 trashed images even with BackupJournal active
            val expectedTrashBytes = img0.length() + img1.length() + img2.length()
            assertEquals(expectedTrashBytes, trashManager.ownedSizes()[itemId])
            val trashReport = NoteStorageManager(context, db).scan()
            assertEquals(1, trashReport.trashCount)
            assertEquals(expectedTrashBytes, trashReport.trash)

            // Restore from Trash keeps all 3 images + folder
            trashManager.restore(itemId)
            val restored = db.savedItemDao().getItemById(itemId)!!.toDomainModel()
            assertFalse(restored.isDeleted)
            assertEquals(listOf("Archive"), restored.folders)
            assertEquals(3, restored.resolvedImageAttachments().size)

            // Move to Trash again, delete permanently, compact acknowledged backup journal, then expire/clean storage -> all 3 files removed
            assertTrue(trashManager.delete(itemId))
            trashManager.deleteForever(itemId)
            journal.compact(journal.boundary())
            // With backup journal compacted and item gone from DB, unlinked image cleanup removes all 3 files
            listOf(img0, img1, img2).forEach { file ->
                assertFalse(file.path in journal.protectedPaths())
            }
            assertTrue(db.savedItemDao().mediaStorageItems().isEmpty())
        } finally {
            db.close()
            img0.delete()
            img1.delete()
            img2.delete()
        }
    }
}
