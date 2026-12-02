package com.hanan_bhatti.cobalt.backup

import android.content.Context
import android.system.ErrnoException
import android.system.OsConstants
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hanan_bhatti.cobalt.BuildConfig
import com.hanan_bhatti.cobalt.data.local.AppDatabase
import com.hanan_bhatti.cobalt.data.local.SavedItemEntity
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.data.model.SavedItemType
import com.hanan_bhatti.cobalt.notes.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class BackupReliabilityDeviceTest {
    private class Fixture(val context: Context, val database: AppDatabase, val root: File) {
        val key = BackupCrypto.key()
        val repositoryId = UUID.randomUUID().toString()
        val device = UUID.randomUUID().toString()
        val selection = BackupSelection(history = false, settings = emptySet())
        val storage = FileBackupStorage(root)
        fun repo(storage: BackupStorage = this.storage) = BackupRepository(storage, repositoryId, key)
        fun engine(repo: BackupRepository = repo(), progress: (BackupRunProgress) -> Unit = {}) =
            BackupEngine(context, database, repo, device, 1, selection, progress)
        suspend fun note(title: String, text: String = title) =
            NotePersistence(context, database).save(SavedItem(type = SavedItemType.TEXT, title = title, content = text))
        fun text(repo: BackupRepository, record: BackupRecord) =
            ByteArrayOutputStream().also { repo.restore(record.body!!, it) }.toString("UTF-8")
    }
    private suspend fun fixture(block: suspend Fixture.() -> Unit) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        check(BuildConfig.DEBUG)
        val id = UUID.randomUUID().toString()
        val name = "backup-reliability-$id"
        val database = Room.databaseBuilder(context, AppDatabase::class.java, name)
            .setJournalMode(RoomDatabaseJournalMode()).build()
        val root = File(context.filesDir, name).also { check(it.mkdirs()) }
        val fixture = Fixture(context, database, root)
        try { fixture.block() } finally {
            val items = database.savedItemDao().getAllItems()
            val store = PrivateMarkdownStore(context, database = database)
            items.forEach { item ->
                store.deleteAll(item.id)
                for (path in listOf(item.content, item.thumbnailPath)) {
                    if (path?.startsWith(File(context.filesDir, "media/restored").path) == true) File(path).delete()
                }
            }
            database.close(); context.deleteDatabase(name); root.deleteRecursively(); fixture.key.fill(0)
        }
    }
    private fun RoomDatabaseJournalMode() = androidx.room.RoomDatabase.JournalMode.TRUNCATE

    @Test fun expiredShareThumbnailAndMissingBodyDoNotStopTheOtherItems() = runBlocking { fixture {
        note("Before", "This note must be backed up.")
        val image = File(root, "original.jpg").also { it.writeBytes(ByteArray(777) { it.toByte() }) }
        val imageItem = SavedItem(type = SavedItemType.IMAGE, title = "Shared image", content = image.path,
            thumbnailPath = File(context.cacheDir, "share_media_expired.jpg").path)
        database.savedItemDao().insertItem(SavedItemEntity.fromDomainModel(imageItem))
        val bad = note("Unavailable writing")
        database.openHelper.writableDatabase.execSQL("UPDATE saved_items SET bodyMissing=1 WHERE id=?", arrayOf(bad.id))
        note("After", "The failure must not stop this note.")
        val repo = repo(); val progress = ArrayList<BackupRunProgress>()
        val result = engine(repo, progress::add).run(true)
        assertFalse(result.complete); assertEquals(3, result.savedItems); assertEquals(1, result.attentionItems)
        assertEquals(4, progress.last().processed); assertEquals(4, progress.last().total)
        assertEquals(setOf("Before", "Shared image", "After"), result.checkpoint.records.map { it.item.title }.toSet())
        assertEquals(setOf("content"), result.checkpoint.records.single { it.item.type == SavedItemType.IMAGE }.assets.keys)
        result.checkpoint.records.forEach(repo::verify)
        val discovered = repo.checkpoints(device, verifyPayloads = true).single().second
        assertFalse(discovered.complete); assertEquals(3, discovered.records.size)
    } }

    @Test fun editsAndGarbageCollectionDuringBackupKeepThePinnedSavedRevision() = runBlocking { fixture {
        val original = note("Saved title", "Saved revision 🙂 اردو\n".repeat(500))
        val store = PrivateMarkdownStore(context, database = database)
        val persistence = NotePersistence(context, database, store)
        var changed = false
        val repo = repo()
        val result = engine(repo) { update ->
            if (!changed && update.processed == 0) {
                changed = true
                runBlocking {
                    persistence.save(original.copy(title = "New title", content = "A later revision", bodyLoaded = true),
                        expectedUpdatedAt = original.updatedAt)
                    store.collectSharedStorage()
                }
            }
        }.run(true)
        assertTrue(changed); assertTrue(result.complete)
        assertEquals("Saved title", result.checkpoint.records.single().item.title)
        assertEquals("Saved revision 🙂 اردو\n".repeat(500), text(repo, result.checkpoint.records.single()))
        assertTrue(BackupJournal(database).boundary() > result.checkpoint.boundary)
        assertEquals(1, BackupJournal(database).pending(result.checkpoint.boundary, listOf(selection)))
    } }

    @Test fun damagedNewFilesAreDetectedWhileTheOlderSnapshotRemainsReadable() = runBlocking { fixture {
        val original = note("Original", "Older complete text")
        val repo = repo(); val older = engine(repo).run(true).checkpoint
        val olderPath = repo.checkpoints(device).single().first
        val olderBytes = storage.read(olderPath)
        NotePersistence(context, database).save(original.copy(content = "Newer text to damage", bodyLoaded = true), expectedUpdatedAt = original.updatedAt)
        val newer = engine(repo).run(true).checkpoint
        val blob = File(root, "objects/${newer.records.single().body!!.chunks.first().id}")
        blob.writeBytes(blob.readBytes().also { it[it.lastIndex] = (it.last() + 1).toByte() })
        storage.write("devices/$device/checkpoints/9999999999999-torn.bin", byteArrayOf(1, 2, 3))
        val reader = repo()
        assertTrue(runCatching { reader.verify(newer.records.single()) }.isFailure)
        assertEquals(older, reader.checkpoints(device, verifyPayloads = true).single().second)
        assertTrue(reader.warnings.isNotEmpty()); assertArrayEquals(olderBytes, storage.read(olderPath))
        assertEquals("Older complete text", text(reader, older.records.single()))
        // A known checksum failure requests repair; an ordinary unchanged backup avoids a data scan.
        val repaired = BackupEngine(context, database, repo(), device, 1, selection, allowNoop = false).run(true)
        assertTrue(repaired.complete); assertFalse(repaired.unchanged)
        assertEquals("Newer text to damage", text(repo(), newer.records.single()))
    } }

    @Test fun enospcDuringObjectsAndCheckpointWritesPreservesPriorBackupAndCanBeRetried() = runBlocking {
        for (phase in listOf("objects", "checkpoints")) fixture {
            note("Existing")
            val older = engine().run(true).checkpoint
            note("New A"); note("New B")
            val failing = object : BackupStorage by storage {
                override fun write(path: String, data: ByteArray) {
                    if (if (phase == "objects") path.startsWith("objects/") else "/checkpoints/" in path) {
                        storage.write(path, data.copyOf(data.size / 2))
                        // Android's device policy blocks /dev/full. Inject its errno at the actual write boundary.
                        throw java.io.IOException("Snapshot write failed", ErrnoException("write", OsConstants.ENOSPC))
                    }
                    storage.write(path, data)
                }
            }
            val failure = runCatching { engine(repo(failing)).run(true) }.exceptionOrNull()
            assertNotNull(failure); assertTrue("$phase: $failure", isBackupStorageFull(failure!!))
            assertEquals(older, repo().checkpoints(device, verifyPayloads = true).single().second)
            older.records.forEach(repo()::verify)
            val retry = engine(repo()).run(true)
            assertTrue(retry.complete); assertEquals(3, retry.savedItems)
            val objects = storage.list("objects").size
            assertTrue(engine(repo()).run(true).complete)
            assertEquals(objects, storage.list("objects").size)
        }
    }

    @Test fun interruptedRestoreReopensDatabaseAndSkipsCompletedItemsWithoutDuplicates() = runBlocking { fixture {
        repeat(24) { note("Restore $it", "Exact saved writing $it 🙂 اردو") }
        val repo = repo(); val point = engine(repo).run(true).checkpoint
        val name = "backup-restore-retry-${UUID.randomUUID()}"
        var target = Room.databaseBuilder(context, AppDatabase::class.java, name).build()
        val ids = ArrayList<String>()
        try {
            var adding = false
            val failure = runCatching { BackupRestore(context, target).restore(repo, point, selection, false,
                phase = { adding = it == "Restoring items" }) { done, _ ->
                if (adding && done == 8) throw CancellationException("Interrupted after eight committed items")
            } }
            assertTrue(failure.exceptionOrNull() is CancellationException)
            assertEquals(8, target.savedItemDao().getAllItems().size)
            target.close()
            target = Room.databaseBuilder(context, AppDatabase::class.java, name).build()
            assertEquals(16 to 8, BackupRestore(context, target).restore(repo(), point, selection, false))
            assertEquals(24, target.savedItemDao().getAllItems().size)
            assertEquals(0 to 24, BackupRestore(context, target).restore(repo(), point, selection, false))
            val store = PrivateMarkdownStore(context, database = target)
            point.records.forEach { record ->
                val restored = target.savedItemDao().getItemById(record.item.id)!!
                ids.add(restored.id)
                assertEquals(record.body!!.sha256, restored.contentHash)
                assertEquals(text(repo, record), store.open(restored.id, restored.contentHash!!).bufferedReader().use { it.readText() })
            }
        } finally {
            val store = PrivateMarkdownStore(context, database = target)
            target.savedItemDao().getAllItems().forEach { store.deleteAll(it.id) }
            target.close(); context.deleteDatabase(name)
        }
    } }

    @Test fun aVideoWithoutADecodablePreviewStillRestoresItsOriginalAndRetriesSafely() = runBlocking { fixture {
        val source=File(root,"preview-edge-case.mp4")
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().context.assets
            .open("backup/unsupported-preview-video.mp4").use { input -> source.outputStream().use { input.copyTo(it) } }
        val video=SavedItem(type=SavedItemType.VIDEO,title="Keep the original video",content=source.path)
        database.savedItemDao().insertItem(SavedItemEntity.fromDomainModel(video))
        val repo=repo();val point=engine(repo).run(true).checkpoint
        val name="backup-video-restore-${UUID.randomUUID()}"
        val target=Room.databaseBuilder(context,AppDatabase::class.java,name).build()
        try {
            val restore=BackupRestore(context,target)
            assertEquals(1 to 0,restore.restore(repo,point,selection,false))
            val item=target.savedItemDao().getItemById(video.id)!!
            assertFalse(item.isUnavailable)
            assertEquals(source.inputStream().use {PrivateMarkdownStore.digest(it)},File(item.content).inputStream().use {PrivateMarkdownStore.digest(it)})
            item.thumbnailPath?.let {assertTrue(File(it).isFile)}
            assertEquals(0 to 1,restore.restore(repo,point,selection,false))
            assertEquals(1,target.savedItemDao().getAllItems().size)
        } finally {
            target.savedItemDao().getAllItems().forEach {item->
                File(item.content).delete();item.thumbnailPath?.let {File(it).delete()}
            }
            target.close();context.deleteDatabase(name)
        }
    } }
    @Test fun corruptedRestoreIsRejectedBeforeChangingItemsOrFolders() = runBlocking { fixture {
        note("First", "Correct first payload"); note("Second", "Payload to damage")
        val repo = repo(); val point = engine(repo).run(true).checkpoint
        val damaged = File(root, "objects/${point.records.last().body!!.chunks.first().id}")
        damaged.writeBytes(damaged.readBytes().also { it[0] = (it[0] + 1).toByte() })
        val name = "backup-corrupt-restore-${UUID.randomUUID()}"
        val target = Room.databaseBuilder(context, AppDatabase::class.java, name).build()
        try {
            val existing = NotePersistence(context, target).save(SavedItem(type = SavedItemType.TEXT, title = "Keep existing", content = "Existing content"))
            assertTrue(runCatching { BackupRestore(context, target).restore(repo(), point, selection, false) }.isFailure)
            assertEquals(listOf(existing.id), target.savedItemDao().getAllItems().map { it.id })
            assertTrue(target.customFolderDao().getAllFolders().isEmpty())
            PrivateMarkdownStore(context, database = target).deleteAll(existing.id)
        } finally { target.close(); context.deleteDatabase(name) }
    } }
}
