package com.hanan_bhatti.cobalt.notes

import android.content.Context
import com.hanan_bhatti.cobalt.data.local.AppDatabase
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.data.model.SavedItemType
import com.squareup.moshi.Moshi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

/** New Capture drafts share the existing recovery roots for notes, plus dynamic media staging for new captures. */
@android.annotation.SuppressLint("UseKtx")
class CaptureDraftStore(context: Context,
    private val database: AppDatabase = AppDatabase.getDatabase(context.applicationContext),
    private val store: NoteBodyStore = PrivateMarkdownStore(context.applicationContext)) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("capture_file_sessions", Context.MODE_PRIVATE)
    private val mediaPrefs = appContext.getSharedPreferences("capture_media_drafts", Context.MODE_PRIVATE)
    private val mediaDraftRoot = File(appContext.filesDir, "capture_drafts")
    var onMediaDraftLimitExceeded: ((String) -> Unit)? = null
    data class Loaded(val item: SavedItem, val fileBacked: Boolean)
    data class ExistingDraft(val loaded: Loaded?, val canRestore: Boolean, val errorRes: Int? = null)

    companion object {
        internal const val ITEM = "captureItem"
        private const val MEDIA_ITEM = "mediaDraftItem"
        private val adapter = Moshi.Builder().build().adapter(SavedItem::class.java)
        fun supports(type: SavedItemType) = type in setOf(SavedItemType.TEXT, SavedItemType.CODE, SavedItemType.LINK)
        fun supportsNewCapture(type: SavedItemType) = true
        internal fun metadata(record: JSONObject): SavedItem? = record.optJSONObject(ITEM)?.let { adapter.fromJson(it.toString()) }
        private fun metadata(item: SavedItem) = JSONObject(adapter.toJson(item.copy(
            content = "", extractedText = null, contentHash = null, bodyLocation = "INLINE", byteLength = 0,
            sizeBytes = 0, preview = "", bodyLoaded = true, bodyMissing = false)))
        private fun JSONObject.hasToken(name: String) = optString(name).let { it.isNotBlank() && it != "null" }
        internal fun isEffectivelyEmpty(item: SavedItem): Boolean {
            if (item.title.isNotBlank() || item.folders.isNotEmpty()) return false
            return when (item.type) {
                SavedItemType.CODE -> item.content.isEmpty() || item.content == "// Code snippet"
                SavedItemType.LINK -> item.content.isEmpty() && item.linkDescription.isNullOrBlank() && item.linkTitle.isNullOrBlank() && item.linkImage.isNullOrBlank()
                SavedItemType.IMAGE, SavedItemType.VIDEO, SavedItemType.AUDIO ->
                    item.content.isBlank() && item.thumbnailPath.isNullOrBlank() && item.imageAttachments.isEmpty() && item.extractedText.isNullOrBlank()
                SavedItemType.MEDIA ->
                    item.content.isBlank() && item.thumbnailPath.isNullOrBlank() && item.mediaType.isNullOrBlank() && item.trailerUrl.isNullOrBlank()
                else -> item.content.isEmpty()
            }
        }
    }

    suspend fun write(item: SavedItem, fileBacked: Boolean = false) = withContext(Dispatchers.IO) {
        val cancellation = currentCoroutineContext()
        if (!supports(item.type)) {
            writeMediaDraft(item, cancellation)
            return@withContext
        }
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
                if (isNew && isEffectivelyEmpty(item)) {
                    synchronized(prefs) {
                        check(prefs.edit().remove(item.id).commit()) { "Could not clear the empty draft" }
                    }
                    if (previous != null) runCatching { store.deleteAll(item.id) }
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
        if (!supports(type)) return@withContext loadMediaDraft(type)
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
            synchronized(mediaPrefs) {
                check(mediaPrefs.edit().remove(id).commit()) { "The draft needs acknowledgement" }
            }
            runCatching { File(mediaDraftRoot, id).deleteRecursively() }
        }
    }

    private fun totalDraftMediaBytes(excludingId: String?): Long {
        if (!mediaDraftRoot.isDirectory) return 0L
        return mediaDraftRoot.listFiles().orEmpty().sumOf { dir ->
            if (dir.name == excludingId) 0L
            else if (dir.isDirectory) dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
            else if (dir.isFile) dir.length() else 0L
        }
    }

    private suspend fun writeMediaDraft(item: SavedItem, cancellation: kotlin.coroutines.CoroutineContext) {
        NoteWriteLock.mutex.withLock {
            // Media/audio/video/movie drafts are strictly for new captures, never existing saved items.
            if (database.savedItemDao().getItemById(item.id) != null) return
            val draftDir = File(mediaDraftRoot, item.id)
            if (isEffectivelyEmpty(item)) {
                synchronized(mediaPrefs) {
                    check(mediaPrefs.edit().remove(item.id).commit()) { "Could not clear the empty draft" }
                }
                runCatching { draftDir.deleteRecursively() }
                return
            }
            val stagedItem = if (item.type in setOf(SavedItemType.IMAGE, SavedItemType.VIDEO, SavedItemType.AUDIO)) {
                stageMediaDraftFiles(item, draftDir, cancellation)
            } else item
            if (isEffectivelyEmpty(stagedItem)) {
                synchronized(mediaPrefs) {
                    check(mediaPrefs.edit().remove(item.id).commit()) { "Could not clear the empty draft" }
                }
                runCatching { draftDir.deleteRecursively() }
                return
            }
            val record = JSONObject()
                .put(MEDIA_ITEM, JSONObject(adapter.toJson(stagedItem)))
                .put("captureUpdated", System.currentTimeMillis())
            synchronized(mediaPrefs) {
                check(mediaPrefs.edit().putString(item.id, record.toString()).commit()) { "Could not save the draft reference" }
            }
        }
    }

    private fun stageMediaDraftFiles(item: SavedItem, draftDir: File, cancellation: kotlin.coroutines.CoroutineContext): SavedItem {
        val draftPrefix = draftDir.absolutePath + File.separator
        val candidatePaths = (listOfNotNull(item.content, item.thumbnailPath) + item.imageAttachments.map { it.path })
            .filter { it.startsWith("/") }
            .distinct()
            .filter { File(it).isFile && File(it).length() > 0L }
        val keptInDraft = candidatePaths.filter { it.startsWith(draftPrefix) }.sumOf { File(it).length() }
        val toCopy = candidatePaths.filterNot { it.startsWith(draftPrefix) }.map { File(it) }
        val neededBytes = toCopy.sumOf { it.length() }
        val capBytes = NoteSizePolicy.maxMediaDraftBytes(appContext)
        val usedElsewhere = totalDraftMediaBytes(excludingId = item.id)
        if (neededBytes > 0L && (capBytes <= 0L || usedElsewhere + keptInDraft + neededBytes > capBytes)) {
            runCatching { draftDir.deleteRecursively() }
            onMediaDraftLimitExceeded?.invoke(item.id)
            return item.copy(
                content = if (item.type == SavedItemType.AUDIO) item.content else "",
                thumbnailPath = null,
                imageAttachments = emptyList(),
                sizeBytes = 0L
            )
        }
        val remapped = HashMap<String, String>()
        if (toCopy.isNotEmpty()) {
            draftDir.mkdirs()
            for (src in toCopy) {
                cancellation.ensureActive()
                val dest = File(draftDir, src.name)
                if (!dest.isFile || dest.length() != src.length()) {
                    val tmp = File(draftDir, "${src.name}.tmp")
                    try {
                        src.inputStream().use { input ->
                            FileOutputStream(tmp).use { out ->
                                val buf = ByteArray(NoteSizePolicy.IO_CHUNK_BYTES)
                                var read: Int
                                while (input.read(buf).also { read = it } >= 0) {
                                    cancellation.ensureActive()
                                    out.write(buf, 0, read)
                                }
                                out.flush()
                            }
                        }
                        if (dest.exists()) dest.delete()
                        check(tmp.renameTo(dest)) { "Could not stage draft media" }
                    } catch (error: Throwable) {
                        runCatching { tmp.delete() }
                        throw error
                    }
                }
                remapped[src.absolutePath] = dest.absolutePath
            }
        }
        val nextContent = remapped[item.content] ?: item.content
        val nextThumb = item.thumbnailPath?.let { remapped[it] ?: it }
        val nextAttachments = item.imageAttachments.map { att ->
            att.copy(path = remapped[att.path] ?: att.path)
        }
        if (draftDir.isDirectory) {
            val active = (listOfNotNull(nextContent, nextThumb) + nextAttachments.map { it.path })
                .filter { it.startsWith("/") }
                .toSet()
            draftDir.listFiles().orEmpty().forEach { f ->
                if (f.isFile && f.absolutePath !in active) runCatching { f.delete() }
            }
        }
        return item.copy(content = nextContent, thumbnailPath = nextThumb, imageAttachments = nextAttachments)
    }

    private suspend fun loadMediaDraft(type: SavedItemType): Loaded? = NoteWriteLock.mutex.withLock {
        val candidates = mediaPrefs.all.mapNotNull { (id, raw) ->
            val record = (raw as? String)?.let { runCatching { JSONObject(it) }.getOrNull() } ?: return@mapNotNull null
            val itemJson = record.optJSONObject(MEDIA_ITEM) ?: return@mapNotNull null
            val parsed = runCatching { adapter.fromJson(itemJson.toString()) }.getOrNull() ?: return@mapNotNull null
            if (parsed.id != id || parsed.type != type) return@mapNotNull null
            if (database.savedItemDao().getItemById(id) != null) return@mapNotNull null
            parsed to record.optLong("captureUpdated", parsed.updatedAt)
        }
        val newest = candidates.maxByOrNull { it.second }?.first ?: return@withLock null
        val draftPrefix = File(mediaDraftRoot, newest.id).absolutePath + File.separator
        fun verifiedPath(path: String?): String? {
            if (path.isNullOrBlank()) return path
            if (path.startsWith(draftPrefix)) return path.takeIf { File(it).isFile && File(it).length() > 0L }
            return if (path.startsWith("/")) path.takeIf { File(it).isFile && File(it).length() > 0L } else path
        }
        val verifiedAttachments = newest.imageAttachments.mapNotNull { att ->
            verifiedPath(att.path)?.takeIf { it.isNotBlank() }?.let { att.copy(path = it) }
        }
        val cleanedContent = verifiedPath(newest.content).orEmpty().ifBlank {
            verifiedAttachments.firstOrNull()?.path.orEmpty()
        }
        val cleanedThumb = verifiedPath(newest.thumbnailPath) ?: verifiedAttachments.firstOrNull()?.path
        val cleaned = newest.copy(
            content = cleanedContent,
            thumbnailPath = cleanedThumb,
            imageAttachments = verifiedAttachments
        )
        if (isEffectivelyEmpty(cleaned)) {
            synchronized(mediaPrefs) { mediaPrefs.edit().remove(newest.id).commit() }
            runCatching { File(mediaDraftRoot, newest.id).deleteRecursively() }
            return@withLock null
        }
        Loaded(cleaned, fileBacked = false)
    }

    /** Inspect an unfinished draft matched strictly by [item].id for resuming an existing item edit. */
    suspend fun checkExistingDraft(item: SavedItem): ExistingDraft? = withContext(Dispatchers.IO) {
        if (!supports(item.type)) return@withContext null
        NoteWriteLock.mutex.withLock {
            val raw = prefs.getString(item.id, null) ?: return@withLock null
            val record = runCatching { JSONObject(raw) }.getOrNull()
                ?: return@withLock ExistingDraft(loaded = null, canRestore = false, errorRes = com.hanan_bhatti.cobalt.R.string.capture_screen_unsaved_edit_corrupt)
            val original = record.optString("original").takeUnless { it.isBlank() || it == "null" }
            val savedHash = item.contentHash
            val draftHash = record.optString("hash").takeUnless { it.isBlank() || it == "null" }
            if (original != null && savedHash != null && original != savedHash && draftHash != savedHash) {
                return@withLock ExistingDraft(loaded = null, canRestore = false, errorRes = com.hanan_bhatti.cobalt.R.string.capture_screen_unsaved_edit_version_changed)
            }
            val meta = runCatching { metadata(record) }.getOrNull()
            val mergedBase = if (meta != null) item.copy(
                title = meta.title,
                folders = meta.folders,
                linkTitle = meta.linkTitle ?: item.linkTitle,
                linkDescription = meta.linkDescription ?: item.linkDescription,
                linkImage = meta.linkImage ?: item.linkImage
            ) else item
            val loaded = runCatching {
                val ref = NoteBodyRef(record.getString("hash"), record.getLong("bytes"), record.optString("preview"))
                check(store.size(item.id, ref.hash) == ref.bytes)
                val diskToken = record.optString("diskToken").takeUnless { it.isBlank() || it == "null" }
                val editToken = record.optString("editToken").takeUnless { it.isBlank() || it == "null" }
                val hasPatch = !record.isNull("patch")
                val fileBacked = item.type != SavedItemType.LINK && (
                    diskToken != null || editToken != null || hasPatch ||
                        item.bodyLocation == "FILE" || ref.bytes > NoteEditorWindows.MAX_CHARACTERS
                )
                if (fileBacked) {
                    val draftItem = mergedBase.copy(
                        content = "",
                        contentHash = ref.hash,
                        byteLength = ref.bytes,
                        preview = ref.preview,
                        bodyLocation = "FILE",
                        bodyLoaded = false
                    )
                    // If a large saved note has zero actual modifications and clean metadata, skip phantom prompt.
                    val metadataChanged = mergedBase.title != item.title || mergedBase.folders != item.folders
                    if (!metadataChanged && !hasPatch && editToken == null && ref.hash == savedHash) {
                        if (diskToken != null) {
                            val checkpointRev = record.optLong("checkpointRevision", 0L)
                            val model = store.openLiveEditor(item.id, diskToken, ref, reopen = true) { }
                            val dirtyLive = try { model.status.revision != checkpointRev } finally { model.close() }
                            if (!dirtyLive) return@withLock null
                        } else {
                            return@withLock null
                        }
                    }
                    Loaded(draftItem, fileBacked = true)
                } else {
                    require(ref.bytes <= maxOf(NoteEditorWindows.MAX_CHARACTERS.toLong(), NoteSizePolicy.URL_CHARACTERS * 4L))
                    check(store.verify(item.id, ref.hash, ref.bytes))
                    val text = store.readRange(item.id, ref.hash, 0, ref.bytes.toInt()).toString(Charsets.UTF_8)
                    val metadataChanged = mergedBase.title != item.title || mergedBase.folders != item.folders ||
                        (item.type == SavedItemType.LINK && (
                            mergedBase.linkTitle != item.linkTitle ||
                                mergedBase.linkDescription != item.linkDescription ||
                                mergedBase.linkImage != item.linkImage
                            ))
                    if (text == item.content && !metadataChanged) return@withLock null
                    if (item.type != SavedItemType.LINK && NoteEditorWindows.requiresWindow(text)) {
                        Loaded(mergedBase.copy(
                            content = "",
                            contentHash = ref.hash,
                            byteLength = ref.bytes,
                            preview = ref.preview,
                            bodyLocation = "FILE",
                            bodyLoaded = false
                        ), fileBacked = true)
                    } else {
                        Loaded(mergedBase.copy(content = text, bodyLoaded = true), fileBacked = false)
                    }
                }
            }.getOrNull()
            if (loaded == null) ExistingDraft(loaded = null, canRestore = false, errorRes = com.hanan_bhatti.cobalt.R.string.capture_screen_unsaved_edit_corrupt)
            else ExistingDraft(loaded = loaded, canRestore = true)
        }
    }

    /** Discard an explicitly cancelled draft and clean up staged files/journals safely. */
    suspend fun discard(id: String) = withContext(Dispatchers.IO) {
        NoteWriteLock.mutex.withLock {
            val isSaved = database.savedItemDao().getItemById(id) != null
            val existing = synchronized(prefs) {
                val parsed = prefs.getString(id, null)?.let { runCatching { JSONObject(it) }.getOrNull() }
                check(prefs.edit().remove(id).commit()) { "Could not discard the draft" }
                parsed
            }
            synchronized(mediaPrefs) {
                check(mediaPrefs.edit().remove(id).commit()) { "Could not discard the draft" }
            }
            runCatching { File(mediaDraftRoot, id).deleteRecursively() }
            if (!isSaved) {
                runCatching { store.deleteAll(id) }
                runCatching { store.deleteAll("capture-window:$id") }
            } else {
                existing?.optString("diskToken")?.takeUnless { it.isBlank() || it == "null" }?.let { token ->
                    runCatching { store.retireLiveEditor(id, token) }
                }
                val editToken = existing?.optString("editToken")?.takeUnless { it.isBlank() || it == "null" }
                val ref = existing?.let {
                    runCatching { NoteBodyRef(it.getString("hash"), it.getLong("bytes"), it.optString("preview")) }.getOrNull()
                }
                if (editToken != null && ref != null) {
                    runCatching { store.retireEditJournal(id, editToken, ref) }
                }
                runCatching { store.deleteAll("capture-window:$id") }
            }
        }
    }
}
