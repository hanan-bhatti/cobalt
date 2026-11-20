package com.example.backup

import android.content.Context
import com.example.data.local.AppDatabase
import com.example.data.model.SavedItem
import com.example.data.model.SavedItemType
import com.example.notes.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/** Lease drafts locally before network IO. One unreadable draft cannot stop the rest of the library. */
class BackupDrafts(private val context: Context, private val database: AppDatabase) {
    val issues = ArrayList<BackupIssue>()
    var repoDevice = ""
    var repoPolicy = 1L
    private val selectedIds = LinkedHashSet<String>()
    val selectedItems get() = selectedIds.size

    private fun draftItem(source: String, title: String, folders: List<String>) = SavedItem(
        id = UUID.nameUUIDFromBytes("backup-draft:$source".toByteArray()).toString(), title = title,
        type = SavedItemType.TEXT, content = "", folders = folders, timestamp = 0, updatedAt = System.currentTimeMillis())

    /** Selection counts use draft references and metadata, without opening unsaved writing. */
    suspend fun inventoryItems(): List<SavedItem> = NoteWriteLock.mutex.withLock {
        buildList {
            for (entry in CaptureDraftRecovery(context, database).list()) {
                val original = database.savedItemDao().getItemById(entry.id)?.toDomainModel()
                add(draftItem("capture:${entry.id}", entry.title + " (draft)", original?.folders.orEmpty()))
            }
            val quick = context.getSharedPreferences("quick_note_reference", Context.MODE_PRIVATE)
            if (quick.getString("hash", null) != null) add(draftItem("quick", "Quick Note (draft)", emptyList()))
            for ((id, value) in context.getSharedPreferences("note_section_drafts", Context.MODE_PRIVATE).all) {
                if (value !is String) continue
                val original = database.savedItemDao().getItemById(id)?.toDomainModel()
                if (original?.isDeleted == true) continue
                add(draftItem("section:$id", original?.title.orEmpty().ifBlank { "Note" } + " (section draft)", original?.folders.orEmpty()))
            }
        }
    }

    suspend fun export(repo: BackupRepository, boundary: Long, selection: BackupSelection): List<BackupRecord> {
        val cancellation = currentCoroutineContext()
        val stage = File(context.filesDir, "backup-drafts-${UUID.randomUUID()}")
        check(stage.mkdirs()) { "Drafts could not be staged. Free device storage, then retry." }
        val entries = ArrayList<Pair<SavedItem, File>>()
        fun recordFailure(item: SavedItem) {
            if (!selection.includes(item)) return
            selectedIds.add(item.id)
            issues.add(BackupIssue(item.id, item.title.take(160), "draft_missing", "draft", boundary))
        }
        fun open(source: () -> java.io.InputStream): java.io.InputStream = try { BackupSourceInputStream(source(), "draft") }
            catch (cancel: CancellationException) { throw cancel }
            catch (failure: Exception) { throw BackupSourceException("draft_missing", "draft", failure) }
        fun capture(item: SavedItem, input: java.io.InputStream) {
            if (!selection.includes(item)) { input.close(); return }
            selectedIds.add(item.id)
            val file = File(stage, entries.size.toString())
            try {
                input.use { source -> FileOutputStream(file).use { output ->
                    val buffer = ByteArray(65536)
                    while (true) { cancellation.ensureActive(); val n = source.read(buffer); if (n < 0) break; output.write(buffer, 0, n) }
                    output.fd.sync()
                } }
                entries.add(item to file)
            } catch (failure: BackupSourceException) { file.delete(); recordFailure(item) }
        }
        try {
            NoteWriteLock.mutex.withLock {
                val recovery = CaptureDraftRecovery(context, database)
                for (entry in recovery.list()) {
                    val original = database.savedItemDao().getItemById(entry.id)?.toDomainModel()
                    val draft = draftItem("capture:${entry.id}", entry.title + " (draft)", original?.folders.orEmpty())
                    if (!selection.includes(draft)) continue
                    if (entry.problem) { recordFailure(draft); continue }
                    try { recovery.copyForBackup(entry) { source -> capture(draft, BackupSourceInputStream(source, "draft")) } }
                    catch (cancel: CancellationException) { throw cancel }
                    catch (failure: Exception) {
                        if (backupFailureMessage(failure).startsWith("Storage is full")) throw failure
                        recordFailure(draft)
                    }
                }
                val store = PrivateMarkdownStore(context, database = database)
                val quick = context.getSharedPreferences("quick_note_reference", Context.MODE_PRIVATE)
                quick.getString("hash", null)?.let { hash ->
                    val draft = draftItem("quick", quick.getString("title", "").orEmpty().ifBlank { "Quick Note" } + " (draft)", emptyList())
                    if (selection.includes(draft)) try { capture(draft, open { store.open("quick-note-draft", hash) }) }
                    catch (failure: BackupSourceException) { recordFailure(draft) }
                }
                val sections = context.getSharedPreferences("note_section_drafts", Context.MODE_PRIVATE)
                for ((id, value) in sections.all) if (value is String) {
                    val original = database.savedItemDao().getItemById(id)?.toDomainModel()
                    if (original?.isDeleted == true) continue
                    val draft = draftItem("section:$id", original?.title.orEmpty().ifBlank { "Note" } + " (section draft)", original?.folders.orEmpty())
                    if (selection.includes(draft)) try { capture(draft, open { store.open("section-draft:$id", JSONObject(value).getString("hash")) }) }
                    catch (failure: BackupSourceException) { recordFailure(draft) }
                }
            }
            val records = ArrayList<BackupRecord>()
            for ((item, file) in entries) {
                try {
                    val payload = open { file.inputStream() }.use { repo.upload(it, expectedBytes = file.length()) }
                    val record = BackupRecord(boundary, item.copy(contentHash = payload.sha256, byteLength = payload.bytes,
                        preview = item.title), body = payload, draft = true)
                    repo.writeRecord(repoDevice, repoPolicy, record)
                    records.add(record)
                } catch (failure: BackupSourceException) { recordFailure(item) }
            }
            return records
        } finally { stage.listFiles().orEmpty().forEach { it.delete() }; stage.delete() }
    }
}
