package com.hanan_bhatti.cobalt.backup

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.hanan_bhatti.cobalt.data.local.AppDatabase
import com.hanan_bhatti.cobalt.data.local.CustomFolderEntity
import com.hanan_bhatti.cobalt.data.local.SavedItemEntity
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.data.model.SavedItemType
import com.hanan_bhatti.cobalt.notes.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class)
class BackupEngineTest {
    private class Fixture(val context: Context, val db: AppDatabase, val root: File, val key: ByteArray,
        val id: String, val device: String) {
        val selection = BackupSelection(history = false, settings = emptySet())
        val storage = FileBackupStorage(root)
        fun repository(backend: BackupStorage = storage) = BackupRepository(backend, id, key)
        fun engine(repo: BackupRepository = repository(), policy: Long = 1,
            selection: BackupSelection = this.selection, progress: (BackupRunProgress) -> Unit = {},
            beforePublish: () -> Unit = {}) = BackupEngine(context, db, repo, device, policy, selection, progress, beforePublish)
        suspend fun insert(title: String, type: SavedItemType = SavedItemType.TEXT, content: String = title,
            deleted: Boolean = false, thumbnail: String? = null): SavedItem {
            val item = SavedItem(type = type, title = title, content = content, thumbnailPath = thumbnail, isDeleted = deleted)
            db.savedItemDao().insertItem(SavedItemEntity.fromDomainModel(item))
            return item
        }
        fun text(repo: BackupRepository, record: BackupRecord) = ByteArrayOutputStream().also { repo.restore(record.body!!, it) }.toString("UTF-8")
    }
    private suspend fun fixture(block: suspend Fixture.() -> Unit) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        val root = File(context.cacheDir, "engine-test-${UUID.randomUUID()}").also { check(it.mkdirs()) }
        val key = BackupCrypto.key()
        val fixture = Fixture(context, db, root, key, UUID.randomUUID().toString(), UUID.randomUUID().toString())
        try { fixture.block() } finally {
            val store = PrivateMarkdownStore(context, fileOperations = HostTestNoteFileOperations, database = db)
            db.savedItemDao().getAllItems().forEach { store.deleteAll(it.id) }
            db.close(); root.deleteRecursively(); key.fill(0)
        }
    }

    @Test fun treeEditReadsOnlyChangedPiecesAndRestoresAfterRestart() = runBlocking { fixture {
        val noteId = UUID.randomUUID().toString()
        val store = PrivateMarkdownStore(context, fileOperations = HostTestNoteFileOperations, database = db)
        val original = kotlin.random.Random(852).nextBytes(2 * 1024 * 1024)
        val first = store.writeAtomic(noteId, original.inputStream())
        store.committed(noteId, first.hash)
        fun item(ref: NoteBodyRef) = SavedItem(id = noteId, type = SavedItemType.TEXT,
            title = "Tree backup", content = "", bodyLocation = "FILE", contentHash = ref.hash,
            byteLength = ref.bytes, preview = ref.preview)
        db.savedItemDao().insertItem(SavedItemEntity.fromDomainModel(item(first)))
        val initialRepo = BackupRepository(storage, id, key, cacheVerifiedPayloads = true).apply { batching = true }
        val initial = engine(initialRepo).run(true).checkpoint
        assertEquals(original.size.toLong(), initialRepo.sourceBytesRead)
        assertTrue(initial.records.single().body!!.treePieces.isNotEmpty())

        val at = 700_001
        val insertion = byteArrayOf(42, 43, 44)
        val changed = original.copyOfRange(0, at) + insertion + original.copyOfRange(at, original.size)
        val pieces = listOf(SharedNotePiece(first.hash, 0, at.toLong()),
            SharedNotePiece(null, 0, insertion.size.toLong()) { insertion.inputStream() },
            SharedNotePiece(first.hash, at.toLong(), (original.size - at).toLong()))
        val next = store.writePieces(noteId, changed.inputStream(), pieces)
        store.committed(noteId, next.hash)
        db.savedItemDao().insertItem(SavedItemEntity.fromDomainModel(item(next)))
        val nextRepo = BackupRepository(storage, id, key, cacheVerifiedPayloads = true).apply { batching = true }
        val result = engine(nextRepo).run(true)
        assertTrue(result.complete)
        assertTrue("Read ${nextRepo.sourceBytesRead} source bytes",
            nextRepo.sourceBytesRead <= 2L * SharedNoteTree.CHUNK_BYTES + insertion.size)
        val fresh = repository()
        val saved = fresh.checkpoints(device).first().second.records.single()
        val restored = ByteArrayOutputStream()
        fresh.restore(saved.body!!, restored)
        assertArrayEquals(changed, restored.toByteArray())
        fresh.verifyAll(listOf(saved))
    } }

    @Test fun smallNotesShareStorageAndRecoverFromDurableBatches() = runBlocking { fixture {
        val notes = (1..70).associate { index ->
            val body = "Note $index " + "x".repeat(1024)
            insert("Item $index", content = body).id to body
        }
        val writer = repository().apply { batching = true }
        val point = engine(writer).run(true).checkpoint
        assertEquals(1, point.version)
        val reader = repository()
        val records = reader.recovery(point.copy(complete = false))
        assertEquals(70, records.size)
        assertEquals(2, storage.list("devices/$device/recovery").size)
        assertEquals(2, storage.list("packs").size)
        assertEquals(notes, records.associate { it.item.id to text(reader, it) })
        val sequence = records.last().sequence
        assertEquals(listOf(sequence), reader.recovery(point.copy(complete = false),
            sequences = setOf(sequence)).map { it.sequence })
    } }

    @Test fun expiredDuplicateShareThumbnailDoesNotStopBackupOrCopyCacheJunk() = runBlocking { fixture {
        insert("Before")
        val image = File(root.parentFile, "image-${UUID.randomUUID()}.jpg").also { it.writeBytes(ByteArray(1024) { it.toByte() }) }
        try {
            insert("Image", SavedItemType.IMAGE, image.path, thumbnail = File(context.cacheDir, "share_media_expired.jpg").path)
            insert("After")
            val repo = repository(); val result = engine(repo).run(true)
            assertTrue(result.complete); assertTrue(result.checkpoint.complete)
            assertEquals(3, result.savedItems); assertEquals(3, result.checkpoint.selectedItems)
            val media = result.checkpoint.records.single { it.item.type == SavedItemType.IMAGE }
            assertEquals(setOf("content"), media.assets.keys)
            assertNull(media.item.thumbnailPath); assertEquals("", media.item.content)
            assertEquals(1024L, media.assets.getValue("content").bytes)
            assertEquals(mapOf("content" to "jpg"), media.assetExtensions)
            assertFalse(result.checkpoint.records.any { "share_media" in it.item.content })
            result.checkpoint.records.forEach(repo::verify)
        } finally { image.delete() }
    } }

    @Test fun unchangedFullBackupReadsOnlyMetadataAndPublishesNothingEvenWithDraftsEnabled() = runBlocking { fixture {
        insert("Saved", content = "اردو English 🙂")
        val quick = context.getSharedPreferences("quick_note_reference", Context.MODE_PRIVATE)
        val noteStore = PrivateMarkdownStore(context, fileOperations = HostTestNoteFileOperations, database = db)
        val draft = noteStore.writeAtomic("quick-note-draft", "Unsaved text".byteInputStream())
        quick.edit().putString("hash", draft.hash).putString("title", "Quick title").commit()
        try {
            val chosen = selection.copy(drafts = true)
            val initial = engine(selection = chosen).run(true)
            val reads = mutableListOf<String>(); val writes = mutableListOf<String>(); val lists = mutableListOf<String>()
            val measured = object : BackupStorage by storage {
                override fun read(path: String, limit: Int): ByteArray { reads += path; return storage.read(path, limit) }
                override fun write(path: String, data: ByteArray) { writes += path; storage.write(path, data) }
                override fun list(path: String): List<BackupEntry> { lists += path; return storage.list(path) }
            }
            val noOp = engine(BackupRepository(measured, id, key, cacheVerifiedPayloads = true), selection = chosen).run(true)
            assertTrue(noOp.unchanged); assertEquals(initial.checkpoint, noOp.checkpoint)
            assertTrue(writes.isEmpty()); assertTrue(reads.none { it.startsWith("objects/") }); assertFalse("objects" in lists)
            quick.edit().putString("title", "Changed title").commit()
            assertFalse(engine(selection = chosen).run(true).unchanged)
        } finally { quick.edit().clear().commit(); noteStore.deleteAll("quick-note-draft") }
    } }

    @Test fun interruptedProductionRunReusesCompletedItemsWithoutRereadingTheirPayloads() = runBlocking { fixture {
        val first = insert("First", content = "Already verified writing")
        insert("Second", content = "Still pending")
        val interrupted = runCatching { engine(progress = { if (it.processed == 1) throw CancellationException("killed") }).run(true) }
        assertTrue(interrupted.exceptionOrNull() is CancellationException)
        val receipt = repository().recovery(BackupCheckpoint(repositoryId = id, deviceId = device, deviceName = "test",
            created = 1, boundary = 0, complete = false, policyVersion = 1, selection = selection,
            records = emptyList(), folders = emptyList(), preferences = emptyMap())).first { it.item.id == first.id }
        val oldPaths = receipt.body!!.chunks.map { "objects/${it.id}" }.toSet()
        val reads = mutableListOf<String>()
        val measured = object : BackupStorage by storage {
            override fun read(path: String, limit: Int): ByteArray { reads += path; return storage.read(path, limit) }
        }
        val resumed = engine(BackupRepository(measured, id, key, cacheVerifiedPayloads = true)).run(true)
        assertTrue(resumed.complete); assertEquals(2, resumed.savedItems)
        assertTrue(reads.none { it in oldPaths })
        repository().verifyAll(resumed.checkpoint.records)
    } }
    @Test fun knownIntegrityDamageIsRepairedInsteadOfReportingAlreadyUpToDate()=runBlocking {fixture {
        insert("Repair", content = "Keep this exact writing")
        val before = engine().run(true)
        val file = File(root, "objects/${before.checkpoint.records.single().body!!.chunks.single().id}")
        file.writeBytes(file.readBytes().also { it[it.lastIndex] = (it.last() + 1).toByte() })
        val repaired = BackupEngine(context, db, repository(), device, 1, selection, allowNoop = false).run(true)
        assertTrue(repaired.complete); assertFalse(repaired.unchanged)
        repository().verifyAll(repaired.checkpoint.records)
        assertEquals("Keep this exact writing", text(repository(), repaired.checkpoint.records.single()))
    }}

    @Test fun mediaMetadataEditsKeepOneItemAndReuseAttachment() = runBlocking { fixture {
        for (type in listOf(SavedItemType.IMAGE, SavedItemType.VIDEO, SavedItemType.AUDIO)) {
            val asset = File(context.cacheDir, "metadata-${UUID.randomUUID()}.bin")
            asset.writeBytes(kotlin.random.Random(752).nextBytes(1024 * 1024))
            try {
                val item = insert("Before $type", type, if (type == SavedItemType.AUDIO) "" else asset.path,
                    thumbnail = if (type == SavedItemType.AUDIO) asset.path else null)
                val first = engine(BackupRepository(storage, id, key, cacheVerifiedPayloads = true)).run(true)
                val previous = first.checkpoint.records.single { it.item.id == item.id }
                db.openHelper.writableDatabase.execSQL(
                    "UPDATE saved_items SET title=?, extractedText=?, updatedAt=updatedAt+1 WHERE id=?",
                    arrayOf("After $type", "Updated description", item.id))
                val writes = mutableListOf<String>()
                val measured = object : BackupStorage by storage {
                    override fun write(path: String, data: ByteArray) {
                        writes.add(path)
                        storage.write(path, data)
                    }
                }
                val updated = engine(BackupRepository(measured, id, key, cacheVerifiedPayloads = true)).run(true)
                val rows = updated.checkpoint.records.filter { it.item.id == item.id }
                assertEquals(1, rows.size)
                assertEquals("After $type", rows.single().item.title)
                assertEquals("Updated description", rows.single().item.extractedText)
                assertEquals(previous.assets, rows.single().assets)
                assertTrue(writes.none { it.startsWith("objects/") || it.startsWith("packs/") })
                repository().verifyAll(rows)
            } finally { asset.delete() }
        }
    } }

    @Test fun changingAnExternalAttachmentInPlaceDoesNotProduceAFalseNoOp() = runBlocking { fixture {
        val asset = File(context.cacheDir, "changing-${UUID.randomUUID()}.jpg")
        try {
            asset.writeBytes(ByteArray(1024) { 1 }); asset.setLastModified(1000)
            insert("Photo", SavedItemType.IMAGE, asset.path)
            val before = engine().run(true)
            asset.writeBytes(ByteArray(1024) { 2 }); asset.setLastModified(2000)
            val after = engine(BackupRepository(storage, id, key, cacheVerifiedPayloads = true)).run(true)
            assertFalse(after.unchanged)
            assertNotEquals(before.checkpoint.records.single().assets["content"]!!.sha256,
                after.checkpoint.records.single().assets["content"]!!.sha256)
        } finally { asset.delete() }
    } }

    @Test fun missingPrimaryAndUnreadableNoteStillPublishOtherItemsAndKeepPreviousSnapshot() = runBlocking { fixture {
        val before = insert("Before")
        val repo = repository(); val previous = engine(repo).run(true).checkpoint
        val badNote = insert("Unreadable note")
        db.openHelper.writableDatabase.execSQL("UPDATE saved_items SET bodyMissing=1 WHERE id=?", arrayOf(badNote.id))
        insert("Missing image", SavedItemType.IMAGE, File(context.cacheDir, "share_media_gone.jpg").path)
        val after = insert("After")
        val progress = ArrayList<BackupRunProgress>()
        val result = engine(repo, progress = progress::add).run(true)
        assertFalse(result.complete); assertFalse(result.checkpoint.complete)
        assertEquals(4, progress.last().total); assertEquals(4, progress.last().processed)
        assertEquals(3, result.savedItems); assertEquals(2, result.attentionItems)
        assertTrue(result.checkpoint.records.any { it.item.id == before.id })
        assertTrue(result.checkpoint.records.any { it.item.id == after.id })
        assertTrue(result.checkpoint.records.single { it.item.type == SavedItemType.IMAGE }.item.isUnavailable)
        assertEquals(previous, repo.checkpoints(device).single { it.second.complete }.second)
        previous.records.forEach(repo::verify)
        assertTrue(result.recoveryBoundary < result.checkpoint.boundary)
        val destination=BackupDestination("device","fixture",selection=selection,acknowledged=previous.boundary,
            recoveredSequence=result.recoveryBoundary,recoveredItems=result.checkpoint.records.filter {it.issues.isEmpty()}.associate {it.item.id to it.sequence})
        assertEquals("Healthy later items must not inflate the waiting count.",2,BackupJournal(db).pending(listOf(destination)))
    } }

    @Test fun countIs295LibraryItemsRatherThan322RowsPlusFolderChangesAndRemovedItems() = runBlocking { fixture {
        repeat(295) { insert("Live $it") }
        repeat(27) { insert("Trash $it", deleted = true) }
        repeat(10) { db.customFolderDao().insertBookmarkFolder(CustomFolderEntity("Folder $it")) }
        val progress = ArrayList<BackupRunProgress>()
        val result = engine(progress = progress::add).run(true)
        assertEquals(295, result.checkpoint.selectedItems); assertEquals(295, result.savedItems)
        assertEquals(295, progress.last().total); assertEquals(295, progress.last().processed)
        assertFalse(result.checkpoint.records.any { it.item.isDeleted })
        val deleted = insert("Permanently removed")
        db.savedItemDao().deleteById(deleted.id)
        val retry = engine().run(true)
        assertEquals(295, retry.checkpoint.records.size)
        val inventory = BackupInventory(db.savedItemDao().getAllItems().map { it.toDomainModel() }, true)
        assertEquals(295, inventory.libraryCount)
        assertEquals(295, BackupJournal(db).pending(0, listOf(selection)))
        val includedTrash = ArrayList<BackupRunProgress>()
        val withTrash = engine(selection = selection.copy(trash = true), progress = includedTrash::add).run(true)
        assertEquals(322, withTrash.checkpoint.selectedItems); assertEquals(322, withTrash.savedItems)
        assertEquals(322, includedTrash.last().processed); assertEquals(322, includedTrash.last().saved)
        assertEquals(27, withTrash.checkpoint.records.count { it.item.isDeleted })
    } }

    @Test fun editingAndCollectingANoteDuringBackupKeepsCapturedRevisionAndQueuesNewRevision() = runBlocking { fixture {
        val store = PrivateMarkdownStore(context, fileOperations = HostTestNoteFileOperations, database = db)
        val persistence = NotePersistence(context, db, store)
        val note = persistence.save(SavedItem(type = SavedItemType.TEXT, title = "Original title", content = "Original text 🙂 اردو"))
        var edited = false
        val repo = repository()
        val result = engine(repo, progress = { update ->
            if (!edited && update.processed == 0) {
                edited = true
                runBlocking {
                    persistence.save(note.copy(title = "Edited title", content = "Edited while backing up", bodyLoaded = true), expectedUpdatedAt = note.updatedAt)
                    store.collectSharedStorage()
                }
            }
        }).run(true)
        assertTrue(edited); assertTrue(result.complete)
        val captured = result.checkpoint.records.single()
        assertEquals("Original title", captured.item.title)
        assertEquals("Original text 🙂 اردو", text(repo, captured))
        assertTrue(BackupJournal(db).boundary() > result.checkpoint.boundary)
        assertEquals(1, BackupJournal(db).pending(result.checkpoint.boundary, listOf(selection)))
    } }

    @Test fun interruptedBackupRetriesWithoutDuplicatingObjectsOrPublishingAnIncompleteCompleteSnapshot() = runBlocking { fixture {
        insert("Existing")
        val repo = repository(); val previous = engine(repo).run(true).checkpoint
        insert("New A"); insert("New B")
        val interruption = runCatching { engine(repo, progress = { if (it.processed == 2) throw CancellationException("killed") }).run(true) }
        assertTrue(interruption.exceptionOrNull() is CancellationException)
        assertEquals(previous, repo.checkpoints(device).single().second)
        val retry = engine(repository()).run(true)
        assertTrue(retry.complete); assertEquals(3, retry.checkpoint.records.map { it.item.id }.distinct().size)
        val objectCount = storage.list("objects").size
        val repeated = engine(repository()).run(true)
        assertEquals(objectCount, storage.list("objects").size)
        assertEquals(retry.checkpoint.records, repeated.checkpoint.records)
    } }

    @Test fun resumedRunReusesExactDurableReceiptsAndReprocessesChangedRevisions() = runBlocking { fixture {
        val first = insert("اردو English", content = "یہ ایک test ہے")
        insert("Second")
        val interrupted = runCatching {
            engine(progress = { if (it.processed == 1) throw CancellationException("process lost") }).run(true)
        }
        assertTrue(interrupted.exceptionOrNull() is CancellationException)
        val writes = mutableListOf<String>()
        val recording = object : BackupStorage by storage {
            override fun write(path: String, data: ByteArray) { writes += path; storage.write(path, data) }
        }
        val states = mutableListOf<BackupRunProgress>()
        val resumed = engine(repository(recording), progress = states::add).run(true)
        assertTrue(resumed.complete)
        assertEquals(2, resumed.savedItems)
        assertTrue(states.first().processed > 0)
        assertEquals(1, writes.count { "/recovery/" in it })
        assertEquals("یہ ایک test ہے", text(repository(), resumed.checkpoint.records.first { it.item.id == first.id }))
        db.savedItemDao().insertItem(SavedItemEntity.fromDomainModel(first.copy(content = "نئی تحریر new", updatedAt = first.updatedAt + 1)))
        val changed = engine().run(true)
        assertEquals("نئی تحریر new", text(repository(), changed.checkpoint.records.first { it.item.id == first.id }))
    } }

    @Test fun fullStorageDuringCheckpointPublicationPreservesOldBackupAndRetryRepairsCoverage() = runBlocking { fixture {
        insert("Existing")
        val previous = engine().run(true).checkpoint
        insert("New A"); insert("New B")
        val failing = object : BackupStorage by storage {
            override fun write(path: String, data: ByteArray) {
                if ("/checkpoints/" in path) {
                    storage.write(path, data.copyOf(data.size / 2))
                    // A real kernel ENOSPC, without consuming free space or filling the user's filesystem.
                    java.io.FileOutputStream("/dev/full").use { it.write(data) }
                    error("/dev/full unexpectedly accepted data")
                }
                storage.write(path, data)
            }
        }
        val failure = runCatching { engine(repository(failing)).run(true) }.exceptionOrNull()
        assertNotNull(failure); assertTrue(backupFailureMessage(org.robolectric.RuntimeEnvironment.getApplication(), failure!!).startsWith("Storage is full"))
        val reader = repository()
        assertEquals(previous, reader.checkpoints(device, verifyPayloads = true).single().second)
        assertTrue(reader.warnings.isNotEmpty()); previous.records.forEach(reader::verify)
        val objectCount = storage.list("objects").size
        val retry = engine(repository()).run(true)
        assertTrue(retry.complete); assertEquals(3, retry.savedItems)
        assertEquals(objectCount, storage.list("objects").size)
    } }

    @Test fun selectionChangedDuringTransferCannotPublishRevokedChoices() = runBlocking { fixture {
        insert("Selected")
        assertTrue(runCatching { engine(beforePublish = { error("Backup choices changed") }).run(true) }.isFailure)
        assertTrue(repository().checkpoints().isEmpty())
    } }

    @Test fun recentDeletionDoesNotResurrectAnItemFromTheLastCompleteBackup() = runBlocking { fixture {
        val removed = insert("Remove me"); insert("Keep me")
        val repo = repository(); val previous = engine(repo).run(true).checkpoint
        db.savedItemDao().deleteById(removed.id)
        engine(repo).run(false, previous.boundary)
        val overlay = repo.recovery(previous)
        assertTrue(overlay.single().item.isDeleted)
        val merged = (previous.records + overlay).groupBy { it.item.id }.values.map { it.maxBy { row -> row.sequence } }
            .filter { selection.includes(it.item) }
        assertEquals(listOf("Keep me"), merged.map { it.item.title })
        assertEquals(listOf("Keep me"), repo.recoveryCheckpoints().single().records.map { it.item.title })
    } }

    @Test fun selectedDraftsAreCountedSeparatelyFromLibraryItemsAndTheirBodiesAreBackedUp() = runBlocking { fixture {
        insert("Saved note")
        val store=PrivateMarkdownStore(context,fileOperations=HostTestNoteFileOperations,database=db)
        val draft=store.writeAtomic("quick-note-draft","Unsaved draft 🙂 اردو".byteInputStream())
        val quick=context.getSharedPreferences("quick_note_reference",Context.MODE_PRIVATE)
        quick.edit().putString("hash",draft.hash).commit()
        try {
            val drafts=BackupDrafts(context,db).inventoryItems()
            val inventory=BackupInventory(db.savedItemDao().getAllItems().map {it.toDomainModel()}+drafts,true,drafts.map {it.id}.toSet())
            assertEquals(1,inventory.libraryCount);assertEquals(1,inventory.draftCount)
            assertEquals(1,inventory.unfiledCount)
            val filed=inventory.copy(items=inventory.items.map {it.copy(folders=listOf("Research"))})
            assertEquals(1,filed.folderCount("Research"));assertEquals(0,filed.unfiledCount)
            assertEquals(1,inventory.selected(selection));assertEquals(2,inventory.selected(selection.copy(drafts=true)))
            assertEquals(1,inventory.selectedAcross(listOf(BackupDestination("device","fixture",selection=selection))))
            val updates=ArrayList<BackupRunProgress>()
            val repo=repository();val result=engine(repo,selection=selection.copy(drafts=true),progress=updates::add).run(true)
            assertTrue(result.complete);assertEquals(2,result.savedItems);assertEquals(2,result.checkpoint.selectedItems)
            assertEquals(2,updates.last().processed);assertEquals(2,updates.last().total)
            assertEquals("Unsaved draft 🙂 اردو",text(repo,result.checkpoint.records.single {it.draft}))
        } finally {quick.edit().clear().commit();store.deleteAll("quick-note-draft")}
    } }
    @Test fun excludedUnreadableDraftDoesNotCreateAnIssueOrBlockSelectedLinks() = runBlocking { fixture {
        insert("Saved link",SavedItemType.LINK,"https://example.invalid/saved")
        val quick=context.getSharedPreferences("quick_note_reference",Context.MODE_PRIVATE)
        quick.edit().putString("hash",BackupCrypto.sha("missing draft".toByteArray())).commit()
        try {
            val result=engine(selection=selection.copy(types=setOf("LINK"),drafts=true)).run(true)
            assertTrue(result.complete);assertEquals(1,result.checkpoint.selectedItems);assertEquals(1,result.savedItems)
            assertTrue(result.checkpoint.issues.isEmpty())
        } finally {quick.edit().clear().commit()}
    } }
    @Test fun generatedLocalPreviewOfARemoteVideoIsNotBackedUpAsAnOriginalAttachment() = runBlocking { fixture {
        insert("Remote video",SavedItemType.VIDEO,"https://example.invalid/video.mp4",
            thumbnail=File(context.cacheDir,"share_media_preview.jpg").path)
        val result=engine().run(true)
        assertTrue(result.complete);assertTrue(result.checkpoint.records.single().assets.isEmpty())
        assertEquals("https://example.invalid/video.mp4",result.checkpoint.records.single().item.content)
    } }
    @Test fun verifiedRecentCopiesAreNoLongerWaitingForTheirNextCompleteSnapshot() = runBlocking { fixture {
        insert("Recent A");insert("Recent B")
        val result=engine().run(false)
        val destination=BackupDestination("device","fixture",selection=selection,recoveredSequence=result.recoveryBoundary)
        assertEquals(0,BackupJournal(db).pending(listOf(destination)))
        insert("Still waiting")
        assertEquals(1,BackupJournal(db).pending(listOf(destination)))
    } }
    @Test fun legacyMetadataCountsFollowTheSameFallbackAsTheLibrary() {
        val row=BackupInventoryRow("legacy","unknown-old-type","[Public, Private]",false,false)
        assertEquals(SavedItemType.TEXT,row.item().type)
        assertEquals(listOf("Public","Private"),row.item().folders)
    }
    @Test fun errorMessagesDescribeRecoveryInsteadOfLeakingPrivateFilePaths() {
        val message = backupFailureMessage(org.robolectric.RuntimeEnvironment.getApplication(), java.io.FileNotFoundException("/data/user/0/com.hanan_bhatti.cobalt/cache/share_media_secret.jpg"))
        assertFalse("/data/" in message); assertFalse("share_media" in message); assertTrue("retry" in message)
    }
    @Test fun versionOneBackupsAcceptOptionalFieldsAndRejectFutureFormats() = runBlocking { fixture {
        insert("Compatibility note", content = "Preserve this writing 🙂 اردو")
        val repo = repository(); val current = engine(repo).run(true).checkpoint
        val adapter = BackupRepository.moshi.adapter(BackupCheckpoint::class.java)
        val legacy = org.json.JSONObject(adapter.toJson(current.copy(version = 1)))
        for (field in listOf("kind", "selectedItems", "issues")) legacy.remove(field)
        val records = legacy.getJSONArray("records")
        repeat(records.length()) { index -> for (field in listOf("issues", "assetExtensions", "tombstone")) records.getJSONObject(index).remove(field) }
        val path = "devices/$device/checkpoints/1000-legacy.bin"
        storage.write(path, BackupCrypto.seal(key, "$id:$path", legacy.toString().toByteArray()))
        val loaded = repo.readCheckpoint(path)
        assertEquals(1, loaded.version); assertEquals(current.records, loaded.records)
        assertEquals(current.records.size, loaded.selectedItems)
        assertEquals(1, current.version)
        val currentPath = repo.checkpoints(device).single { it.first != path }.first
        assertTrue(storage.read(currentPath).size < adapter.toJson(current).toByteArray().size)
        val futurePath = "devices/$device/checkpoints/9999999999999-future.bin"
        repo.writePrivate(futurePath, adapter.toJson(current.copy(version = 2)).toByteArray())
        assertEquals(2, repo.checkpoints(device).size)
        assertTrue(repo.warnings.isNotEmpty()); current.records.forEach(repo::verify)
    } }
}
