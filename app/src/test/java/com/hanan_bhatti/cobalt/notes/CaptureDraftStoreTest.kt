package com.hanan_bhatti.cobalt.notes

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.hanan_bhatti.cobalt.data.local.AppDatabase
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.data.model.SavedItemType
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException
import java.io.InputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class CaptureDraftStoreTest {
    private suspend fun fixture(block: suspend (Context, AppDatabase, NoteBodyStore, SavedItem) -> Unit) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        val store = PrivateMarkdownStore(context, fileOperations = HostTestNoteFileOperations, sharedStorage = false)
        val item = SavedItem(type = SavedItemType.CODE, title = "اردو English عنوان", content = "یہ code ہے 🙂\nval answer = 42", folders = listOf("Work", "تحقیق"))
        try { block(context, db, store, item) }
        finally { context.getSharedPreferences("capture_file_sessions", Context.MODE_PRIVATE).edit().remove(item.id).commit(); store.deleteAll(item.id); db.close() }
    }
    @Test fun reopeningRestoresUnicodeTitleBodyTypeAndFoldersAndSaveAcknowledgementClearsIt() = runBlocking { fixture { context, db, store, item ->
        CaptureDraftStore(context, db, store).write(item)
        val restored = CaptureDraftStore(context, db, store).load(SavedItemType.CODE)!!
        assertFalse(restored.fileBacked)
        assertEquals(item.id, restored.item.id); assertEquals(item.title, restored.item.title)
        assertEquals(item.content, restored.item.content); assertEquals(item.folders, restored.item.folders)
        assertEquals(SavedItemType.CODE, restored.item.type)
        CaptureDraftStore(context, db, store).clear(item.id)
        assertNull(CaptureDraftStore(context, db, store).load(SavedItemType.CODE))
    } }
    @Test fun aFailedReplacementKeepsThePreviouslyDurableDraft() = runBlocking { fixture { context, db, store, item ->
        CaptureDraftStore(context, db, store).write(item)
        val failed = object : NoteBodyStore by store {
            override fun writeReplacement(id: String, baseHash: String, input: InputStream, allowOversize: Boolean, progress: (Long) -> Unit): NoteBodyRef = throw IOException("Disk full")
        }
        assertTrue(runCatching { CaptureDraftStore(context, db, failed).write(item.copy(content = "Newest text")) }.isFailure)
        assertEquals(item.content, CaptureDraftStore(context, db, store).load(SavedItemType.CODE)!!.item.content)
        CaptureDraftStore(context, db, store).write(item.copy(content = "Newest text"))
        assertEquals("Newest text", CaptureDraftStore(context, db, store).load(SavedItemType.CODE)!!.item.content)
    } }
    @Test fun matchingDurableDraftCanBePublishedWithoutWritingItsBodyTwice() = runBlocking { fixture { context, db, store, item ->
        var writes = 0
        val counted = object : NoteBodyStore by store {
            override fun writeAtomic(id: String, input: InputStream, allowOversize: Boolean, progress: (Long) -> Unit): NoteBodyRef {
                writes++
                return store.writeAtomic(id, input, allowOversize, progress)
            }
        }
        val drafts = CaptureDraftStore(context, db, counted)
        drafts.write(item)
        assertNull(drafts.preparedBody(item.copy(content = "A newer unsaved body")))
        val ref = drafts.preparedBody(item.copy(title = "Final title"))!!
        val saved = NotePersistence(context, db, counted).commitPrepared(item.copy(title = "Final title", content = "", bodyLoaded = false), ref)
        assertEquals(1, writes)
        assertEquals("Final title", saved.title)
        assertEquals(item.content, store.open(saved.id, saved.contentHash!!).bufferedReader().use { it.readText() })
    } }
    @Test fun aNativeNewDraftKeepsItsJournalAndLatestMetadataWhenReopened() = runBlocking { fixture { context, db, store, item ->
        val drafts = CaptureDraftStore(context, db, store)
        drafts.write(item)
        val prefs = context.getSharedPreferences("capture_file_sessions", Context.MODE_PRIVATE)
        val record = org.json.JSONObject(prefs.getString(item.id, null)!!)
        val ref = NoteBodyRef(record.getString("hash"), record.getLong("bytes"), record.getString("preview"))
        val token = java.util.UUID.randomUUID().toString()
        store.openLiveEditor(item.id, token, ref).use { model -> model.replace(0, 0, "unsaved ") }
        record.put("diskToken", token)
        prefs.edit().putString(item.id, record.toString()).commit()
        val changed = item.copy(title = "New title", folders = listOf("Updated"))
        drafts.write(changed, fileBacked = true)
        val loaded = drafts.load(SavedItemType.CODE)!!
        assertTrue(loaded.fileBacked); assertEquals("New title", loaded.item.title)
        assertEquals(listOf("Updated"), loaded.item.folders)
        val recovery = CaptureDraftRecovery(context, db, store)
        val entry = recovery.list().single { it.id == item.id }
        assertTrue(entry.revision > 0)
        var text = ""
        recovery.copyForBackup(entry) { text = it.bufferedReader().use { reader -> reader.readText() } }
        assertEquals("unsaved ${item.content}", text)
        assertTrue(prefs.contains(item.id))
    } }
    @Test fun editingASavedNoteRetainsASeparateRecoveryDraftWithoutChangingTheSavedBody() = runBlocking { fixture { context, db, store, item ->
        val saved = NotePersistence(context, db, store).saveStream(item, item.content.byteInputStream())
        CaptureDraftStore(context, db, store).write(saved.copy(content = "Unsaved edit", bodyLoaded = true))
        assertNull(CaptureDraftStore(context, db, store).load(SavedItemType.CODE))
        val recovery = CaptureDraftRecovery(context, db, store)
        val entry = recovery.list().single { it.id == item.id }
        var text = ""
        recovery.copyForBackup(entry) { text = it.bufferedReader().use { reader -> reader.readText() } }
        assertEquals("Unsaved edit", text)
        assertEquals(item.content, store.open(saved.id, saved.contentHash!!).bufferedReader().use { it.readText() })
    } }
}
