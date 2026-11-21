package com.example.notes

import android.content.Context
import com.example.data.local.AppDatabase
import com.example.data.model.SavedItem
import com.example.data.model.SavedItemType
import com.squareup.moshi.Moshi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** New Capture drafts share the existing recovery roots; preferences never contain their bodies. */
@android.annotation.SuppressLint("UseKtx")
class CaptureDraftStore(context: Context,
    private val database: AppDatabase = AppDatabase.getDatabase(context.applicationContext),
    private val store: NoteBodyStore = PrivateMarkdownStore(context.applicationContext)) {
    private val prefs = context.applicationContext.getSharedPreferences("capture_file_sessions", Context.MODE_PRIVATE)
    data class Loaded(val item: SavedItem, val fileBacked: Boolean)

    companion object {
        internal const val ITEM = "captureItem"
        private val adapter = Moshi.Builder().build().adapter(SavedItem::class.java)
        fun supports(type: SavedItemType) = type in setOf(SavedItemType.TEXT, SavedItemType.CODE, SavedItemType.LINK)
        internal fun metadata(record: JSONObject): SavedItem? = record.optJSONObject(ITEM)?.let { adapter.fromJson(it.toString()) }
        private fun metadata(item: SavedItem) = JSONObject(adapter.toJson(item.copy(
            content = "", extractedText = null, contentHash = null, bodyLocation = "INLINE", byteLength = 0,
            sizeBytes = 0, preview = "", bodyLoaded = true, bodyMissing = false)))
        private fun JSONObject.hasToken(name: String) = optString(name).let { it.isNotBlank() && it != "null" }
    }

    suspend fun write(item: SavedItem, fileBacked: Boolean = false) = withContext(Dispatchers.IO) {
        require(supports(item.type))
        val cancellation = currentCoroutineContext()
        NoteWriteLock.mutex.withLock {
            val original = database.savedItemDao().getItemById(item.id)
            val isNew = original == null
            if (fileBacked) {
                // The editor owns the current body/journal. Only merge its latest title and folders.
                synchronized(prefs) {
                    val record = JSONObject(prefs.getString(item.id, null) ?: error("The editable draft is not ready yet"))
                    record.put(ITEM, metadata(item)).put("captureNew", isNew).put("captureUpdated", System.currentTimeMillis())
                    check(prefs.edit().putString(item.id, record.toString()).commit()) { "Could not save the draft details" }
                }
            } else {
                val previous = prefs.getString(item.id, null)?.let(::JSONObject)
                check(previous == null || !previous.hasToken("diskToken") && !previous.hasToken("editToken")) {
                    "This draft has an editor journal. Resume that editor before changing its body."
                }
                if (isNew && item.content.isEmpty() && item.title.isBlank()) {
                    check(prefs.edit().remove(item.id).commit()) { "Could not clear the empty draft" }
                    return@withLock
                }
                val ref = TextUtf8InputStream(item.content).use { input ->
                    if (previous == null) store.writeAtomic(item.id, input) { cancellation.ensureActive() }
                    else store.writeReplacement(item.id, previous.getString("hash"), input) { cancellation.ensureActive() }
                }
                cancellation.ensureActive()
                val record = JSONObject().put("hash", ref.hash).put("bytes", ref.bytes).put("preview", ref.preview)
                    .put("original", original?.contentHash ?: JSONObject.NULL).put("start", 0).put("end", ref.bytes).put("patch", JSONObject.NULL)
                    .put(ITEM, metadata(item)).put("captureNew", isNew).put("captureUpdated", System.currentTimeMillis())
                synchronized(prefs) {
                    check(prefs.edit().putString(item.id, record.toString()).commit()) { "Could not save the draft reference" }
                }
                runCatching { store.committed(item.id, ref.hash) }
            }
        }
    }

    /** Reuse an exact, already durable inline draft; editor journals need their own checkpoint barrier. */
    internal suspend fun preparedBody(item: SavedItem): NoteBodyRef? = withContext(Dispatchers.IO) {
        if (!NotePersistence.isNote(item) || !item.bodyLoaded) return@withContext null
        NoteWriteLock.mutex.withLock {
            val record = prefs.getString(item.id, null)?.let { runCatching { JSONObject(it) }.getOrNull() }
                ?: return@withLock null
            if (record.hasToken("diskToken") || record.hasToken("editToken") || record.hasToken("patch")) return@withLock null
            val original = database.savedItemDao().getNoteBodyMetadata(item.id)
            if (original != null && original.bodyLocation != "FILE") return@withLock null
            val ref = runCatching { NoteBodyRef(record.getString("hash"), record.getLong("bytes"), record.optString("preview")) }
                .getOrNull() ?: return@withLock null
            val cancellation = currentCoroutineContext()
            val hash = TextUtf8InputStream(item.content).use { input ->
                val digest = java.security.MessageDigest.getInstance("SHA-256")
                val buffer = ByteArray(NoteSizePolicy.IO_CHUNK_BYTES)
                var count: Int
                while (input.read(buffer).also { count = it } >= 0) {
                    cancellation.ensureActive()
                    digest.update(buffer, 0, count)
                }
                digest.digest().joinToString("") { "%02x".format(it.toInt() and 255) }
            }
            ref.takeIf { it.hash == hash && store.size(item.id, it.hash) == it.bytes }
        }
    }

    /** Resume a new draft of this category. Saved notes keep their separate editor recovery path. */
    suspend fun load(type: SavedItemType): Loaded? = withContext(Dispatchers.IO) {
        NoteWriteLock.mutex.withLock {
            val candidates = prefs.all.mapNotNull { (id, value) ->
                val record = (value as? String)?.let { runCatching { JSONObject(it) }.getOrNull() } ?: return@mapNotNull null
                val item = metadata(record) ?: return@mapNotNull null
                require(item.id == id && item.content.isEmpty()) { "The draft details are invalid; recovery retained" }
                if (item.type != type || !record.optBoolean("captureNew", record.isNull("original")) || database.savedItemDao().getItemById(id) != null)
                    return@mapNotNull null
                Triple(item, record, record.optLong("captureUpdated", item.updatedAt))
            }
            val (item, record) = candidates.maxByOrNull { it.third } ?: return@withLock null
            val ref = NoteBodyRef(record.getString("hash"), record.getLong("bytes"), record.optString("preview"))
            check(store.size(item.id, ref.hash) == ref.bytes) { "The draft body is unavailable; recovery retained" }
            val journal = record.hasToken("diskToken") || record.hasToken("editToken") || !record.isNull("patch")
            if (type != SavedItemType.LINK && (journal || ref.bytes > NoteEditorWindows.MAX_CHARACTERS)) {
                return@withLock Loaded(item.copy(contentHash = ref.hash, byteLength = ref.bytes, preview = ref.preview,
                    bodyLocation = "FILE", bodyLoaded = false), true)
            }
            require(ref.bytes <= maxOf(NoteEditorWindows.MAX_CHARACTERS.toLong(), NoteSizePolicy.URL_CHARACTERS * 4L))
            check(store.verify(item.id, ref.hash, ref.bytes)) { "The draft could not be verified; recovery retained" }
            val text = store.readRange(item.id, ref.hash, 0, ref.bytes.toInt()).toString(Charsets.UTF_8)
            if (type != SavedItemType.LINK && NoteEditorWindows.requiresWindow(text))
                Loaded(item.copy(contentHash = ref.hash, byteLength = ref.bytes, preview = ref.preview,
                    bodyLocation = "FILE", bodyLoaded = false), true)
            else Loaded(item.copy(content = text), false)
        }
    }

    /** Only a completed save acknowledges recovery. Closing Capture retains it. */
    suspend fun clear(id: String) = withContext(Dispatchers.IO) {
        NoteWriteLock.mutex.withLock {
            synchronized(prefs) {
                check(prefs.edit().remove(id).commit()) { "The note is saved, but its draft needs acknowledgement" }
            }
        }
    }
}
