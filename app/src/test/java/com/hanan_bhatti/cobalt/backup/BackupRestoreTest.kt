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
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[28],application=Application::class)
class BackupRestoreTest {
    private fun restorer(context:Context,db:AppDatabase)=BackupRestore(context,db,
        PrivateMarkdownStore(context,fileOperations=HostTestNoteFileOperations,database=db))
    private suspend fun fixture(onRead: (String) -> Unit = {}, run:suspend (Context,AppDatabase,BackupRepository,BackupCheckpoint)->Unit) {
        val context=ApplicationProvider.getApplicationContext<Context>()
        org.robolectric.shadows.ShadowStatFs.registerStats(context.filesDir.path,1_000_000,900_000,900_000)
        val db=Room.inMemoryDatabaseBuilder(context,AppDatabase::class.java).allowMainThreadQueries().build()
        val root=File(context.cacheDir,"backup-fixture-${UUID.randomUUID()}").also {it.mkdirs()}
        val actual = FileBackupStorage(root)
        val storage = object : BackupStorage by actual {
            override fun read(path: String, limit: Int): ByteArray { onRead(path); return actual.read(path, limit) }
        }
        val repo=BackupRepository(storage,UUID.randomUUID().toString(),BackupCrypto.key())
        val body=repo.upload("restored writing 🙂 اردو".byteInputStream())
        val record=BackupRecord(1,SavedItem(id=UUID.randomUUID().toString(),type=SavedItemType.TEXT,title="Restored note",content="",folders=listOf("Research")),body)
        val checkpoint=BackupCheckpoint(repositoryId=repo.repositoryId,deviceId=UUID.randomUUID().toString(),deviceName="Phone",created=1234,boundary=1,policyVersion=1,selection=BackupSelection(),records=listOf(record),folders=listOf(CustomFolderEntity("Research"),CustomFolderEntity("Empty folder")),preferences=emptyMap())
        try{run(context,db,repo,checkpoint)}finally{db.close();root.deleteRecursively()}
    }
    @Test fun restoreKeepsChangedOriginalCopiesBodyAndEmptyFoldersAndRetriesWithoutDuplicates()=runBlocking {fixture {context,db,repo,point->
        val original=point.records.single().item.copy(content="existing writing",title="Existing note")
        NotePersistence(context,db,PrivateMarkdownStore(context,fileOperations=HostTestNoteFileOperations,database=db)).save(original)
        val selection=point.selection.copy(settings=emptySet())
        val restore=restorer(context,db)
        assertEquals(1 to 0,restore.restore(repo,point,selection,false))
        val items=db.savedItemDao().getAllItems();assertEquals(2,items.size)
        assertEquals("Existing note",db.savedItemDao().getItemById(original.id)!!.title)
        val restored=items.single {it.id!=original.id};val store=PrivateMarkdownStore(context,fileOperations=HostTestNoteFileOperations,database=db)
        assertEquals("restored writing 🙂 اردو",store.open(restored.id,restored.contentHash!!).bufferedReader().use {it.readText()})
        assertEquals(setOf("Research","Empty folder"),db.customFolderDao().getAllFolders().map {it.name}.toSet())
        assertEquals(0 to 1,restore.restore(repo,point,selection,false));assertEquals(2,db.savedItemDao().getAllItems().size)
    }}
    @Test fun corruptLaterPayloadLeavesLiveLibraryAndFoldersUntouched()=runBlocking {fixture {context,db,repo,point->
        val second=point.records.single().copy(item=point.records.single().item.copy(id="damaged"),body=BackupPayload(emptyList(),1,BackupCrypto.sha(byteArrayOf(1))))
        val failure=runCatching {restorer(context,db).restore(repo,point.copy(records=point.records+second),point.selection.copy(settings=emptySet()),false)}
        assertTrue(failure.isFailure);assertTrue(db.savedItemDao().getAllItems().isEmpty());assertTrue(db.customFolderDao().getAllFolders().isEmpty())
    }}
    @Test fun unreferencedHistoryHashFailsBeforePublication()=runBlocking {fixture {context,db,repo,point->
        val generation=NoteGeneration(BackupCrypto.sha("missing".toByteArray()),7,"missing")
        val history=NoteGenerationHistory().apply {record(generation,NoteGeneration(point.records.single().body!!.sha256,24,"new"))}.encode()
        assertTrue(runCatching {restorer(context,db).restore(repo,point.copy(records=listOf(point.records.single().copy(historyState=history))),point.selection,false)}.isFailure)
        assertTrue(db.savedItemDao().getAllItems().isEmpty())
    }}
    @Test fun versionOneRetryMarkerRecognizesAnAlreadyRestoredCopy()=runBlocking {fixture {context,db,repo,point->
        val record = point.records.single()
        val saved = NotePersistence(context,db,PrivateMarkdownStore(context,fileOperations=HostTestNoteFileOperations,database=db))
            .save(record.item.copy(id=UUID.randomUUID().toString(),title="Previously restored copy",content="restored writing 🙂 اردو"))
        // This is the old serialized record: its final field was draft, before issues/extensions/tombstone existed.
        val oldJson = BackupRepository.moshi.adapter(BackupRecord::class.java).toJson(record).substringBefore(",\"issues\":")+"}"
        val source = "${point.repositoryId}:${point.deviceId}:"+BackupCrypto.sha(oldJson.toByteArray())
        val sql=db.openHelper.writableDatabase
        sql.execSQL("CREATE TABLE IF NOT EXISTS backup_restore_map (source TEXT PRIMARY KEY, destination TEXT NOT NULL)")
        sql.execSQL("INSERT INTO backup_restore_map(source,destination) VALUES(?,?)",arrayOf(source,saved.id))
        assertEquals(0 to 1,restorer(context,db).restore(repo,point,point.selection,false))
        assertEquals(listOf(saved.id),db.savedItemDao().getAllItems().map {it.id})
    }}
    @Test fun retryingRestoredTrashAndUnchangedContentWithANewSequenceAddsNothing()=runBlocking {fixture {context,db,repo,point->
        val selection=point.selection.copy(trash=true)
        val deleted=point.copy(records=point.records.map {it.copy(item=it.item.copy(isDeleted=true))},selection=selection)
        val restore=restorer(context,db)
        assertEquals(1 to 0,restore.restore(repo,deleted,selection,false))
        assertTrue(db.savedItemDao().getItemById(point.records.single().item.id)!!.isDeleted)
        val retry=deleted.copy(records=deleted.records.map {it.copy(sequence=it.sequence+50,item=it.item.copy(updatedAt=it.item.updatedAt+1000))})
        assertEquals(0 to 1,restore.restore(repo,retry,selection,false))
        assertEquals(1,db.openHelper.writableDatabase.query("SELECT count(*) FROM saved_items").use {it.moveToFirst();it.getInt(0)})
    }}
    @Test fun clearingPartialBackupDiagnosticsDoesNotDuplicateAKeepBothCopy()=runBlocking {fixture {context,db,repo,point->
        val record=point.records.single()
        NotePersistence(context,db,PrivateMarkdownStore(context,fileOperations=HostTestNoteFileOperations,database=db))
            .save(record.item.copy(title="Changed existing original",content="Keep my existing writing"))
        val issue=BackupIssue(record.item.id,record.item.title,"body_missing",sequence=record.sequence,previousCopy=true)
        val partial=point.copy(complete=false,kind="snapshot",records=listOf(record.copy(issues=listOf(issue))),issues=listOf(issue))
        val restore=restorer(context,db)
        assertEquals(1 to 0,restore.restore(repo,partial,point.selection,false))
        assertEquals(0 to 1,restore.restore(repo,point.copy(records=listOf(record.copy(sequence=record.sequence+5))),point.selection,false))
        assertEquals(2,db.savedItemDao().getAllItems().size)
    }}
    @Test fun insufficientRestoreSpaceIsRejectedBeforeLiveItemsOrFoldersChange()=runBlocking {fixture {context,db,repo,point->
        org.robolectric.shadows.ShadowStatFs.registerStats(context.filesDir.path,16,1,1)
        val failure=runCatching {restorer(context,db).restore(repo,point,point.selection,false)}.exceptionOrNull()
        assertTrue(failure?.message.orEmpty().startsWith("Not enough device storage"))
        assertTrue(db.savedItemDao().getAllItems().isEmpty());assertTrue(db.customFolderDao().getAllFolders().isEmpty())
    }}
    @Test fun aCompletedRestoreReceiptSkipsPayloadReadsOnRetry()=runBlocking {fixture {context,db,repo,point->
        val restore = restorer(context, db)
        assertEquals(1 to 0, restore.restore(repo, point, point.selection, false))
        val unreadable = object : BackupStorage by repo.storage {
            override fun read(path: String, limit: Int): ByteArray = error("A completed item must not download $path")
        }
        assertEquals(0 to 1, restore.restore(BackupRepository(unreadable, repo.repositoryId, BackupCrypto.key()), point, point.selection, false))
    }}
    @Test fun deletingAPreviouslyRestoredItemDuringPreflightProducesARecoverableError()=runBlocking {fixture {context,db,repo,point->
        val restore = restorer(context, db)
        assertEquals(1 to 0, restore.restore(repo, point, point.selection, false))
        val failure = runCatching { restore.restore(repo, point, point.selection, false, phase = {
            if (it == "Restoring items") runBlocking { db.savedItemDao().deleteById(point.records.single().item.id) }
        }) }.exceptionOrNull()
        assertTrue(failure?.message.orEmpty().contains("Resume to check that item again"))
        assertEquals(1 to 0, restore.restore(repo, point, point.selection, false))
    }}
    @Test fun addingAttachmentsOnALaterRestoreDoesNotReuseADetailsOnlyReceipt()=runBlocking {fixture {context,db,repo,point->
        val payload = repo.upload("chosen attachment".byteInputStream())
        val selected = point.copy(records = point.records.map { it.copy(assets = mapOf("thumbnail" to payload)) })
        val restore = restorer(context, db)
        assertEquals(1 to 0, restore.restore(repo, selected, selected.selection.copy(attachments = false), false))
        assertEquals(1 to 0, restore.restore(repo, selected, selected.selection, false))
        val attachment = db.savedItemDao().getAllItems().mapNotNull { it.thumbnailPath }.single()
        assertEquals("chosen attachment", File(attachment).readText())
        assertEquals(0 to 1, restore.restore(repo, selected, selected.selection, false))
        File(attachment).delete()
    }}
    @Test fun publicationFailureRetainsVerifiedAttachmentsForARetryWithoutDownloads()=runBlocking {
        var rejectDownloads = false
        fixture(onRead = { if (rejectDownloads && it.startsWith("objects/")) error("Verified staging must be reused") }) { context, db, repo, point ->
            val asset = repo.upload("verified attachment".byteInputStream())
            val selected = point.copy(records = point.records.map { it.copy(assets = mapOf("thumbnail" to asset)) })
            val actual = PrivateMarkdownStore(context, fileOperations = HostTestNoteFileOperations, database = db)
            val failing = object : NoteBodyStore by actual {
                override fun writeAtomic(id: String, input: java.io.InputStream, allowOversize: Boolean, progress: (Long) -> Unit): NoteBodyRef =
                    throw java.io.IOException("Interrupted publication")
            }
            assertTrue(runCatching { BackupRestore(context, db, failing).restore(repo, selected, selected.selection, false) }.isFailure)
            assertTrue(db.savedItemDao().getAllItems().isEmpty())
            rejectDownloads = true
            assertEquals(1 to 0, BackupRestore(context, db, actual).restore(repo, selected, selected.selection, false))
            val path = db.savedItemDao().getAllItems().single().thumbnailPath!!
            assertEquals("verified attachment", File(path).readText()); File(path).delete()
        }
    }
    @Test fun portablePreferencesExcludeSecretsAndRestoreOnlySelectedGroups()=runBlocking<Unit> {
        val context=ApplicationProvider.getApplicationContext<Context>()
        val settings=context.getSharedPreferences("cobalt_settings",Context.MODE_PRIVATE);settings.edit().clear().putString("theme_mode","Dark").putInt("pref_font_size",20).putString("gemini_api_key","do-not-export").commit()
        val reminder=context.getSharedPreferences("cobalt_adaptive_reminders",Context.MODE_PRIVATE);reminder.edit().clear().putBoolean("reminders_enabled",true).putInt("reminders_delivery_hour",15).commit()
        val exported=BackupPreferences.export(context,BackupPreferences.groups.toSet());assertFalse(exported.values.any {"gemini_api_key" in it});assertTrue(exported["cobalt_adaptive_reminders"]!!.containsKey("reminders_enabled"))
        settings.edit().putString("theme_mode","Light").putInt("pref_font_size",16).commit()
        BackupPreferences.restore(context,exported,setOf("Appearance"));assertEquals("Dark",settings.getString("theme_mode",null));assertEquals(16,settings.getInt("pref_font_size",0));assertEquals("do-not-export",settings.getString("gemini_api_key",null))
        settings.edit().clear().commit();reminder.edit().clear().commit()
    }
    @Test fun journalPinsQueuedBodyAcrossDeletionAndCollection()=runBlocking {fixture {context,db,_,_->
        db.openHelper.writableDatabase.let(BackupJournal::install)
        val journal=BackupJournal(db);journal.enable()
        val store=PrivateMarkdownStore(context,fileOperations=HostTestNoteFileOperations,database=db);val persistence=NotePersistence(context,db,store)
        val note=persistence.save(SavedItem(type=SavedItemType.TEXT,title="Queued",content="Never lose this saved writing"))
        val boundary=journal.boundary();val sequence=journal.sequences(boundary).last()
        db.savedItemDao().deleteById(note.id)
        store.deleteAll(note.id);store.collectSharedStorage()
        assertEquals("Never lose this saved writing",journal.body(sequence,journal.item(sequence),context).bufferedReader().use {it.readText()})
        journal.compact(journal.boundary());store.collectSharedStorage()
        assertEquals(0,journal.pending(journal.boundary()))
    }}
}
