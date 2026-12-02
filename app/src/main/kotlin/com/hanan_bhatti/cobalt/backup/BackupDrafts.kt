package com.hanan_bhatti.cobalt.backup

import android.content.Context
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.data.local.AppDatabase
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.data.model.SavedItemType
import com.hanan_bhatti.cobalt.notes.*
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

    private fun draftItem(source: String, title: String, folders: List<String>, type: SavedItemType = SavedItemType.TEXT) = SavedItem(
        id = UUID.nameUUIDFromBytes("backup-draft:$source".toByteArray()).toString(), title = title,
        type = if (type == SavedItemType.CODE) SavedItemType.CODE else SavedItemType.TEXT,
        content = "", folders = folders, timestamp = 0, updatedAt = System.currentTimeMillis())

    private fun draftTitle(title: String) = context.getString(R.string.backup_draft_title, title)

    private fun quickDraftTitle(title: String) = draftTitle(title.ifBlank {
        context.getString(R.string.backup_draft_quick_note)
    })

    private fun sectionDraftTitle(title: String) = context.getString(R.string.backup_section_draft_title,
        title.ifBlank { context.getString(R.string.backup_draft_note) })

    /** Immutable body references plus live journal revisions; cursor movement is not a content change. */
    suspend fun fingerprint(selection: BackupSelection): String? = try {
        NoteWriteLock.mutex.withLock {
            // Keep the existing hash input stable across releases and app locales.
            val parts = sortedMapOf<String, String>()
            for (entry in CaptureDraftRecovery(context, database).list(legacyBackupTitles = true)) {
                val item = draftItem("capture:${entry.id}", entry.title + " (draft)", entry.folders, entry.type)
                if (!selection.includes(item)) continue
                if (entry.problem) return@withLock null
                val record = JSONObject(entry.record)
                if (record.optString("editToken").let { it.isNotBlank() && it != "null" }) return@withLock null
                val fields = listOf("hash", "bytes", "patch", "patchBytes", "diskToken", "checkpointRevision")
                val data = JSONObject().put("title", item.title).put("folders", org.json.JSONArray(item.folders))
                    .put("type", item.type.name).put("revision", entry.revision).put("currentBytes", entry.bytes)
                fields.forEach { data.put(it, record.opt(it) ?: JSONObject.NULL) }
                parts[item.id] = data.toString()
            }
            val quick = context.getSharedPreferences("quick_note_reference", Context.MODE_PRIVATE)
            quick.getString("hash", null)?.let { hash ->
                val item = draftItem("quick", quick.getString("title", "").orEmpty().ifBlank { "Quick Note" } + " (draft)", emptyList())
                if (selection.includes(item)) parts[item.id] = JSONObject().put("hash", hash).put("title", item.title).toString()
            }
            for ((id, value) in context.getSharedPreferences("note_section_drafts", Context.MODE_PRIVATE).all) {
                if (value !is String) continue
                val original = database.savedItemDao().getItemById(id)?.toDomainModel()
                if (original?.isDeleted == true) continue
                val item = draftItem("section:$id", original?.title.orEmpty().ifBlank { "Note" } + " (section draft)", original?.folders.orEmpty())
                if (selection.includes(item)) parts[item.id] = JSONObject(value).put("title", item.title)
                    .put("folders", org.json.JSONArray(item.folders)).toString()
            }
            BackupCrypto.sha(JSONObject(parts as Map<*, *>).toString().toByteArray())
        }
    } catch (cancel: CancellationException) { throw cancel } catch (_: Exception) { null }

    /** Selection counts use draft references and metadata, without opening unsaved writing. */
    suspend fun inventoryItems(): List<SavedItem> = NoteWriteLock.mutex.withLock {
        buildList {
            for (entry in CaptureDraftRecovery(context, database).list()) {
                add(draftItem("capture:${entry.id}", draftTitle(entry.title), entry.folders, entry.type))
            }
            val quick = context.getSharedPreferences("quick_note_reference", Context.MODE_PRIVATE)
            if (quick.getString("hash", null) != null) add(draftItem("quick", quickDraftTitle(""), emptyList()))
            for ((id, value) in context.getSharedPreferences("note_section_drafts", Context.MODE_PRIVATE).all) {
                if (value !is String) continue
                val original = database.savedItemDao().getItemById(id)?.toDomainModel()
                if (original?.isDeleted == true) continue
                add(draftItem("section:$id", sectionDraftTitle(original?.title.orEmpty()), original?.folders.orEmpty()))
            }
        }
    }

    suspend fun export(repo: BackupRepository, boundary: Long, selection: BackupSelection, progress: (Int, Int) -> Unit = { _, _ -> }): List<BackupRecord> {
        val cancellation = currentCoroutineContext()
        val stage = File(context.filesDir, "backup-drafts-${UUID.randomUUID()}")
        check(stage.mkdirs()) { context.getString(com.hanan_bhatti.cobalt.R.string.backup_drafts_stage_failed) }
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
                    val draft = draftItem("capture:${entry.id}", draftTitle(entry.title), entry.folders, entry.type)
                    if (!selection.includes(draft)) continue
                    if (entry.problem) { recordFailure(draft); continue }
                    try { recovery.copyForBackup(entry) { source -> capture(draft, BackupSourceInputStream(source, "draft")) } }
                    catch (cancel: CancellationException) { throw cancel }
                    catch (failure: Exception) {
                        if (isBackupStorageFull(failure)) throw failure
                        recordFailure(draft)
                    }
                }
                val store = PrivateMarkdownStore(context, database = database)
                val quick = context.getSharedPreferences("quick_note_reference", Context.MODE_PRIVATE)
                quick.getString("hash", null)?.let { hash ->
                    val draft = draftItem("quick", quickDraftTitle(quick.getString("title", null).orEmpty()), emptyList())
                    if (selection.includes(draft)) try { capture(draft, open { store.open("quick-note-draft", hash) }) }
                    catch (failure: BackupSourceException) { recordFailure(draft) }
                }
                val sections = context.getSharedPreferences("note_section_drafts", Context.MODE_PRIVATE)
                for ((id, value) in sections.all) if (value is String) {
                    val original = database.savedItemDao().getItemById(id)?.toDomainModel()
                    if (original?.isDeleted == true) continue
                    val draft = draftItem("section:$id", sectionDraftTitle(original?.title.orEmpty()), original?.folders.orEmpty())
                    if (selection.includes(draft)) try { capture(draft, open { store.open("section-draft:$id", JSONObject(value).getString("hash")) }) }
                    catch (failure: BackupSourceException) { recordFailure(draft) }
                }
            }
            val records = ArrayList<BackupRecord>()
            var finished = selectedItems - entries.size
            progress(finished, selectedItems)
            for ((item, file) in entries) {
                try {
                    val payload = open { file.inputStream() }.use { repo.upload(it, expectedBytes = file.length()) }
                    val record = BackupRecord(boundary, item.copy(contentHash = payload.sha256, byteLength = payload.bytes,
                        preview = item.title), body = payload, draft = true)
                    repo.writeRecord(repoDevice, repoPolicy, record)
                    records.add(record)
                } catch (failure: BackupSourceException) { recordFailure(item) }
                progress(++finished, selectedItems)
            }
            return records
        } finally { stage.listFiles().orEmpty().forEach { it.delete() }; stage.delete() }
    }
}
