package com.hanan_bhatti.cobalt.notes

import android.content.Context
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.data.model.SavedItem
import java.io.InputStream
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.Mutex
import org.json.JSONObject

/** File-backed editing state shared by the original capture screen and its toolbar. */
class FileEditorSession(context: Context, private val scope: CoroutineScope,
    private val persistence: NotePersistence = NotePersistence(context.applicationContext)) {
    data class State(val id: String? = null, val originalHash: String? = null, val generation: NoteBodyRef? = null,
        val window: EditableNoteWindow = EditableNoteWindow(0, 0, ""), val text: String = "", val dirty: Boolean = false,
        val busy: Boolean = false, val error: String? = null, val previous: List<Long> = emptyList(),
        val document: ContinuousNoteDocument? = null, val caretStart: Int = 0, val caretEnd: Int = 0,
        val editToken: String? = null, val diskToken: String? = null, val checkpointRevision: Long = 0)
    private val context = context.applicationContext
    private val mutable = MutableStateFlow(State())
    val state = mutable.asStateFlow()
    private val store = persistence.store
    private val prefs = this.context.getSharedPreferences("capture_file_sessions", Context.MODE_PRIVATE)
    private var journal: Job? = null
    private var operation: Job? = null
    private var failedPaste: String? = null
    private var closing: Job? = null
    private val failedClosings = HashMap<String, State>() // Main only; never discard unsaved RAM after an IO failure.
    private val checkpointMutex = Mutex()
    private var editWriter: ContinuousEditWriter? = null

    fun clearError() {
        mutable.value = mutable.value.copy(error = null)
    }

    fun hasFailedClosing(id: String): Boolean = failedClosings.containsKey(id)

    fun clearFailedClosing(id: String) {
        failedClosings.remove(id)
    }

    private suspend fun attachJournal(owner: State): State {
        val document = owner.document ?: return owner
        val id = owner.id ?: error("Missing note identity")
        val ref = owner.generation ?: error("Missing journal base")
        editWriter?.close()
        document.disk?.let { disk ->
            val next = owner.copy(diskToken = document.diskToken)
            document.awaitRecovery = { disk.flush() }
            disk.onChanged = {
                document.changed(); document.byteLength = disk.state.value.bytes
                if (mutable.value.document === document) continuousChanged(document)
            }
            disk.onFailure = { message ->
                document.recoveryReady = false; document.freeze(true)
                if (mutable.value.document === document) mutable.value = mutable.value.copy(error = message)
            }
            withContext(Dispatchers.IO) { snapshot(next) }
            return next
        }
        val token = owner.editToken ?: java.util.UUID.randomUUID().toString()
        val log = withContext(Dispatchers.IO) {
            if (owner.editToken == null) store.createEditJournal(id, token, ref) else store.editJournal(id, token)
        }
        val next = owner.copy(editToken = token)
        withContext(Dispatchers.IO) { snapshot(next) }
        val writer = ContinuousEditWriter(scope, log) {
            scope.launch(Dispatchers.Main.immediate) {
                if (mutable.value.document === document) {
                    document.recoveryReady = false
                    document.freeze(true)
                    document.pendingEdit?.cancel()
                    mutable.value = mutable.value.copy(error =
                        context.getString(R.string.editor_session_journal_backlog))
                }
            }
        }
        editWriter = writer
        document.recoveryReady = true
        document.awaitRecovery = { writer.flush() }
        document.onEdit = { start, removed, inserted -> writer.record(document.content, start, removed, inserted) }
        return next
    }

    /** Called once per session. Editing no longer changes focus between separate text fields. */
    fun enableContinuous() {
        val current = mutable.value
        if (current.id == null || current.generation == null || current.busy || current.document != null) return
        journal?.cancel()
        mutable.value = current.copy(busy = true)
        operation = scope.launch {
            var opening = current
            try {
                journal?.join()
                // Promote a recovered legacy window to a verified private draft before admission.
                // Plain-text/export fallback must include that edit, not only the saved original.
                if (current.dirty) {
                    opening = replace(current, current.text)
                    if (mutable.value.id == current.id && mutable.value.generation?.hash == current.generation.hash) {
                        mutable.value = opening.copy(busy = true)
                    }
                }
                opening.editToken?.let { token ->
                    val before = opening
                    val recovered = withContext(Dispatchers.IO) {
                        val cancellation = currentCoroutineContext()
                        val ref = store.recoverEditJournal(before.id!!, token, before.generation!!) { cancellation.ensureActive() }
                        val next = before.copy(generation = ref, editToken = null,
                            window = EditableNoteWindow(0, 0, ""), text = "", dirty = false)
                        snapshot(next)
                        runCatching { store.retireEditJournal(before.id!!, token, ref) }
                        next
                    }
                    opening = recovered
                    if (mutable.value.id == before.id && mutable.value.generation?.hash == before.generation?.hash) {
                        mutable.value = recovered.copy(busy = true)
                    }
                }
                val source = opening
                val loaded = withContext(Dispatchers.IO) {
                    val ref = source.generation ?: error("Body unavailable")
                    val token = source.diskToken ?: java.util.UUID.randomUUID().toString()
                    val cancellation = currentCoroutineContext()
                    val model = store.openLiveEditor(source.id!!, token, ref, reopen = source.diskToken != null) { cancellation.ensureActive() }
                    if (source.diskToken == null || model.status.revision == source.checkpointRevision) {
                        model.select(source.caretStart.coerceIn(0, model.status.characters), source.caretEnd.coerceIn(0, model.status.characters))
                    }
                    buildInitialDiskDocument(
                        token = token,
                        model = model,
                        checkpointRevision = source.checkpointRevision,
                        preloadWindow = false,
                        autoFocusKeyboard = false
                    )
                }
                if (mutable.value.id == source.id && mutable.value.generation?.hash == source.generation?.hash) {
                    val next = opening.copy(document = loaded, busy = false, dirty = loaded.revision != loaded.savedRevision)
                    try { mutable.value = attachJournal(next) }
                    catch (error: Throwable) { withContext(NonCancellable + Dispatchers.IO) { loaded.closeSession() }; throw error }
                } else withContext(Dispatchers.IO) { loaded.closeSession() }
            } catch (cancel: CancellationException) { throw cancel }
            catch (_: EditorCapacityException) { continuousFailure(opening, context.getString(R.string.editor_capacity_limit)) }
            catch (_: OutOfMemoryError) { continuousFailure(opening, context.getString(R.string.editor_session_open_out_of_memory)) }
            catch (_: Exception) { continuousFailure(opening, context.getString(R.string.editor_session_open_failed)) }
        }
    }

    private fun continuousFailure(owner: State, message: String) {
        if (mutable.value.id == owner.id && mutable.value.generation?.hash == owner.generation?.hash) {
            mutable.value = owner.copy(busy = false, error = message)
        }
    }

    /** Native editor events are already incremental; never send the entire document through Compose. */
    fun continuousChanged(document: ContinuousNoteDocument) {
        val current = mutable.value
        if (current.document !== document) return
        document.changed()
        val recoveryError = if (document.disk?.state?.value?.error == null && document.disk != null || editWriter?.healthy == true) null else current.error ?:
            context.getString(R.string.editor_session_recovery_paused)
        mutable.value = current.copy(dirty = true, error = recoveryError)
        journal?.cancel()
        journal = if (current.busy) null else scope.launch {
            delay(250)
            flushEditOperations()
        }
    }

    fun continuousBusy(document: ContinuousNoteDocument, busy: Boolean) {
        val current = mutable.value
        if (current.document !== document) return
        mutable.value = current.copy(busy = busy)
        if (busy) journal?.cancel()
        if (!busy && current.dirty) {
            journal?.cancel()
            journal = scope.launch { delay(250); flushEditOperations() }
        }
    }

    /** A checkbox edit from the formatted preview uses the same document and undo history. */
    fun replaceContinuousRange(start: Long, end: Long, expectedHash: String, replacement: String) {
        val current = mutable.value
        val document = current.document ?: return
        if (current.busy || current.generation?.hash != expectedHash) return
        val revision = document.revision
        val wasFrozen = document.frozen
        document.freeze(true)
        mutable.value = current.copy(busy = true)
        journal?.cancel()
        operation = scope.launch {
            try {
                journal?.join()
                val range = withContext(Dispatchers.Default) {
                    val cancellation = currentCoroutineContext()
                    if (document.disk != null) return@withContext store.open(current.id!!, expectedHash).use {
                        ContinuousTextSearch.utf16Range(it, start, end) { cancellation.ensureActive() }
                    }
                    val content = document.snapshot()
                    try { ContinuousTextSearch.utf16Range(content, start, end) { cancellation.ensureActive() } }
                    finally { content.release() }
                }
                check(document.revision == revision && mutable.value.document === document) { context.getString(R.string.editor_session_preview_changed) }
                if (document.disk != null) {
                    document.disk.replace(range.first, range.second, java.io.StringReader(replacement))
                } else {
                    document.content.replace(range.first, range.second, replacement)
                    // Formatted preview has no native View/ContentChangeEvent bridge attached.
                    document.recordEdit(range.first, range.second - range.first, replacement)
                    continuousChanged(document)
                }
                val (ref, savedRevision) = checkpointContinuous(mutable.value)
                if (document.revision == savedRevision) document.byteLength = ref.bytes
                mutable.value = mutable.value.copy(generation = ref, busy = false,
                    dirty = document.revision != savedRevision, error = null)
            } catch (cancel: CancellationException) { throw cancel }
            catch (_: Exception) { mutable.value = mutable.value.copy(busy = false,
                error = context.getString(R.string.editor_session_preview_failed)) }
            finally { document.freeze(wasFrozen || mutable.value.error != null || if (document.disk != null) document.disk.state.value.error != null else editWriter?.healthy != true) }
        }
    }

    private suspend fun flushEditOperations() {
        try {
            val document = mutable.value.document
            if (document?.disk != null) {
                // Retry a failed journal before queueing ordinary selection commands.
                document.disk.flush()
                document.disk.select(document.selectionStart, document.selectionEnd)
                document.disk.flush()
            } else editWriter?.flush()
        }
        catch (cancel: CancellationException) { throw cancel }
        catch (_: Exception) {
            mutable.value = mutable.value.copy(error = context.getString(R.string.editor_session_journal_failed))
        }
    }

    private suspend fun checkpointContinuous(current: State): Pair<NoteBodyRef, Long> = checkpointMutex.withLock {
        val document = current.document ?: error("No continuous document")
        document.disk?.let { disk ->
            val frozen = document.frozen
            withContext(Dispatchers.Main.immediate) { document.freeze(true) }
            try {
                disk.flush()
                disk.select(document.selectionStart, document.selectionEnd)
                disk.flush(); document.changed(); document.byteLength = disk.state.value.bytes
                document.recoveryReady = true
                val revision = disk.state.value.revision
                if (revision == document.savedRevision && current.generation != null) return@withLock current.generation to revision
                val ref = withContext(Dispatchers.IO) {
                    val cancellation = currentCoroutineContext()
                    val pieces = disk.execute { it.sharedPieces() }
                    disk.openUtf8().use { input ->
                        if (pieces == null && current.generation != null) store.writeReplacement(current.id!!,
                            current.generation.hash, input, document.permittedBytes > NoteSizePolicy.IMPORT_MAX_BYTES) { cancellation.ensureActive() }
                        else store.writePieces(current.id!!, input, pieces,
                            document.permittedBytes > NoteSizePolicy.IMPORT_MAX_BYTES) { cancellation.ensureActive() }
                    }
                }
                val next = current.copy(generation = ref, dirty = false, diskToken = document.diskToken, checkpointRevision = revision)
                withContext(Dispatchers.IO) { snapshot(next); store.committed(current.id!!, ref.hash) }
                disk.execute { it.acceptCheckpoint(ref) }
                document.savedRevision = revision; document.byteLength = ref.bytes
                if (mutable.value.document === document) mutable.value = next
                return@withLock ref to revision
            } finally { withContext(NonCancellable + Dispatchers.Main.immediate) { document.freeze(frozen) } }
        }
        // Reopening preview or saving metadata must not stream an unchanged body again.
        // A failed recovery writer still requires a full checkpoint, even when clean.
        if (!current.dirty && document.revision == document.savedRevision && editWriter?.healthy == true) {
            return@withLock requireNotNull(current.generation) to document.savedRevision
        }
        val wasFrozen = document.frozen
        withContext(Dispatchers.Main.immediate) { document.recoveryReady = false; document.freeze(true) }
        var completed = false
        try {
            editWriter?.close(); editWriter = null
            document.onEdit = null; document.awaitRecovery = null
            val revision = document.revision
            val ref = withContext(Dispatchers.IO) {
                val frozenContent = document.snapshot()
                val cancellation = currentCoroutineContext()
                try {
                    ContinuousNoteDocument.stream(frozenContent).use { input ->
                        val baseHash = current.generation?.hash
                        if (baseHash != null) store.writeReplacement(current.id!!, baseHash, input,
                            document.permittedBytes > NoteSizePolicy.IMPORT_MAX_BYTES) { cancellation.ensureActive() }
                        else store.writeAtomic(current.id!!, input,
                            document.permittedBytes > NoteSizePolicy.IMPORT_MAX_BYTES) { cancellation.ensureActive() }
                    }
                } finally { frozenContent.release() }
            }
            check(ref.bytes <= document.permittedBytes) { context.getString(R.string.editor_session_draft_limit) }
            val previousToken = withContext(Dispatchers.IO) {
                prefs.getString(current.id, null)?.let { JSONObject(it).optString("editToken") }
                    ?.takeUnless { it == "null" || it.isBlank() }
            }
            val next = current.copy(generation = ref, window = EditableNoteWindow(0, 0, ""),
                dirty = false, editToken = null)
            // Publish a verified full copy before starting a fresh delta log; old log remains recoverable.
            withContext(Dispatchers.IO) { snapshot(next); runCatching { store.committed(current.id!!, ref.hash) } }
            withContext(Dispatchers.Main.immediate) {
                if (mutable.value.document === document) mutable.value = mutable.value.copy(
                    generation = ref, editToken = null, dirty = false)
            }
            previousToken?.let { token -> withContext(Dispatchers.IO) {
                runCatching { store.retireEditJournal(current.id!!, token, ref) }
            } }
            val attached = attachJournal(next)
            withContext(Dispatchers.Main.immediate) {
                if (mutable.value.document === document) mutable.value = mutable.value.copy(editToken = attached.editToken)
            }
            document.savedRevision = revision
            completed = true
            ref to revision
        } finally { withContext(NonCancellable + Dispatchers.Main.immediate) { document.freeze(if (completed) wasFrozen else true) } }
    }

    private fun snapshot(s: State, patch: NoteBodyRef? = null, previousCheckpoint: String? = null) {
        val id = s.id ?: return
        val ref = s.generation ?: return
        val json = JSONObject().put("original", s.originalHash ?: JSONObject.NULL).put("hash", ref.hash)
            .put("bytes", ref.bytes).put("preview", ref.preview).put("start", s.window.start).put("end", s.window.end)
            .put("patch", patch?.hash ?: JSONObject.NULL).put("patchBytes", patch?.bytes ?: 0)
            .put("previousCheckpoint", previousCheckpoint ?: JSONObject.NULL)
            .put("caretStart", s.document?.selectionStart ?: s.caretStart)
            .put("caretEnd", s.document?.selectionEnd ?: s.caretEnd)
            .put("editToken", s.editToken ?: JSONObject.NULL)
            .put("diskToken", s.diskToken ?: s.document?.diskToken ?: JSONObject.NULL)
            .put("checkpointRevision", s.checkpointRevision)
        synchronized(prefs) {
            prefs.getString(id, null)?.let(::JSONObject)?.optJSONObject(CaptureDraftStore.ITEM)?.let {
                json.put(CaptureDraftStore.ITEM, it)
            }
            prefs.getString(id, null)?.let(::JSONObject)?.optLong("captureUpdated")?.let { json.put("captureUpdated", it) }
            prefs.getString(id, null)?.let(::JSONObject)?.optBoolean("captureNew")?.let { json.put("captureNew", it) }
            check(prefs.edit().putString(id, json.toString()).commit()) { "Could not journal edits; retry before closing" }
        }
    }
    private suspend fun readWindow(id: String, ref: NoteBodyRef, start: Long) = persistence.window(id, ref.hash, start)

    suspend fun open(item: SavedItem) {
        closing?.join(); operation?.cancelAndJoin(); journal?.cancelAndJoin()
        failedPaste = null
        failedClosings.remove(item.id)?.let { retained ->
            mutable.value = retained.copy(busy = false,
                error = context.getString(R.string.editor_session_close_failed))
            retained.document?.let { it.recoveryReady = false; it.freeze(true) }
            return
        }
        mutable.value = State(id = item.id, originalHash = item.contentHash, busy = true)
        try {
            val loaded = withContext(Dispatchers.IO) {
                val hash = item.contentHash ?: error("Body needs migration")
                var ref = NoteBodyRef(hash, item.byteLength, item.preview)
                var start = 0L
                var patchText: String? = null
                var patchEnd: Long? = null
                val saved = prefs.getString(item.id, null)?.let { JSONObject(it) }
                if (saved != null) {
                    val original = saved.optString("original").takeUnless { it == "null" || it.isBlank() }
                    check(original == hash || (saved.getString("hash") == hash && saved.isNull("patch"))) {
                        context.getString(R.string.editor_session_draft_other_version)
                    }
                    ref = NoteBodyRef(saved.getString("hash"), saved.getLong("bytes"), saved.getString("preview"))
                    check(store.verify(item.id, ref.hash, ref.bytes)) { "Draft body unavailable; reference retained" }
                    start = saved.getLong("start")
                    if (!saved.isNull("patch")) {
                        check(saved.getInt("patchBytes") <= 16_384) { "Invalid draft window" }
                        patchText = store.readRange("capture-window:${item.id}", saved.getString("patch"),
                            0, saved.getInt("patchBytes")).toString(Charsets.UTF_8)
                        patchEnd = saved.getLong("end")
                    }
                }
                val window = readWindow(item.id, ref, start)
                State(item.id, hash, ref, if (patchEnd != null) window.copy(end = patchEnd) else window, patchText ?: window.text, patchText != null,
                    caretStart = saved?.optInt("caretStart", 0) ?: 0, caretEnd = saved?.optInt("caretEnd", 0) ?: 0,
                    editToken = saved?.optString("editToken")?.takeUnless { it == "null" || it.isBlank() },
                    diskToken = saved?.optString("diskToken")?.takeUnless { it == "null" || it.isBlank() },
                    checkpointRevision = saved?.optLong("checkpointRevision", 0) ?: 0)
            }
            if (mutable.value.id == item.id) mutable.value = loaded
        } catch (cancel: CancellationException) { throw cancel }
        catch (_: Exception) { mutable.value = mutable.value.copy(busy = false, error = context.getString(R.string.editor_session_body_open_failed)) }
    }

    private fun buildInitialDiskDocument(
        token: String,
        model: DiskTextModel,
        checkpointRevision: Long,
        preloadWindow: Boolean,
        autoFocusKeyboard: Boolean
    ): ContinuousNoteDocument {
        val initialSlice = if (preloadWindow) {
            extractBoundedViewportSlice(model, model.status.selection.caret)
        } else null
        val disk = DiskEditorSession(scope, model) {
            context.getString(com.hanan_bhatti.cobalt.R.string.editor_disk_save_paused)
        }
        return ContinuousNoteDocument(io.github.rosemoe.sora.text.Content(""), model.status.bytes, disk, token).also {
            it.restoredRevision(model.status.revision)
            it.savedRevision = checkpointRevision
            it.selectionStart = model.status.selection.anchor
            it.selectionEnd = model.status.selection.caret
            it.autoFocusKeyboard = autoFocusKeyboard
            if (initialSlice != null) {
                it.initialSliceStart = initialSlice.first
                it.initialSliceText = initialSlice.second
                it.viewportStart = initialSlice.first
            }
        }
    }

    /** A large paste is staged privately; it does not save over the original note. */
    suspend fun stage(item: SavedItem, input: InputStream, caretStart: Int = 0, caretEnd: Int = caretStart) = withContext(Dispatchers.IO) {
        closing?.join(); journal?.cancelAndJoin()
        if (failedClosings.containsKey(item.id)) throw EditorEditFailure(R.string.editor_session_unsaved_stage_blocked)
        failedPaste = null
        val cancellation = currentCoroutineContext()
        val ref = NoteWriteLock.mutex.withLock { store.writeAtomic(item.id, input) { cancellation.ensureActive() } }
        val window = readWindow(item.id, ref, 0)
        val next = State(item.id, item.contentHash, ref, window, window.text,
            caretStart = caretStart.coerceAtLeast(0), caretEnd = maxOf(caretStart, caretEnd, 0))
        snapshot(next)
        // Closing capture is serialized on Main. Never reopen its state after cancellation during fsync.
        withContext(Dispatchers.Main.immediate) {
            cancellation.ensureActive()
            mutable.value = next
        }
    }

    /** Stages and opens the live disk-backed editor in one atomic transition without blank skeleton frames. */
    suspend fun stageContinuous(
        item: SavedItem,
        input: InputStream,
        caretStart: Int = 0,
        caretEnd: Int = caretStart,
        autoFocusKeyboard: Boolean = false
    ) = withContext(Dispatchers.IO) {
        closing?.join(); operation?.cancelAndJoin(); journal?.cancelAndJoin()
        if (failedClosings.containsKey(item.id)) throw EditorEditFailure(R.string.editor_session_unsaved_stage_blocked)
        failedPaste = null
        val cancellation = currentCoroutineContext()
        val ref = NoteWriteLock.mutex.withLock { store.writeAtomic(item.id, input) { cancellation.ensureActive() } }
        val token = java.util.UUID.randomUUID().toString()
        val model = store.openLiveEditor(item.id, token, ref, reopen = false) { cancellation.ensureActive() }
        val loaded = try {
            val clampedStart = caretStart.coerceIn(0, model.status.characters)
            val clampedEnd = caretEnd.coerceIn(0, model.status.characters)
            model.select(clampedStart, clampedEnd)
            buildInitialDiskDocument(
                token = token,
                model = model,
                checkpointRevision = 0L,
                preloadWindow = true,
                autoFocusKeyboard = autoFocusKeyboard
            )
        } catch (error: Throwable) {
            runCatching { model.close() }
            throw error
        }
        val window = readWindow(item.id, ref, 0)
        val next = State(
            id = item.id,
            originalHash = item.contentHash,
            generation = ref,
            window = window,
            text = window.text,
            caretStart = loaded.selectionStart,
            caretEnd = loaded.selectionEnd,
            diskToken = token,
            document = loaded,
            dirty = false
        )
        snapshot(next)
        withContext(Dispatchers.Main.immediate) {
            cancellation.ensureActive()
            try {
                mutable.value = attachJournal(next)
            } catch (error: Throwable) {
                withContext(NonCancellable + Dispatchers.IO) { loaded.closeSession() }
                throw error
            }
        }
    }

    fun edit(text: String) {
        val current = mutable.value
        if (current.document != null) return // Continuous documents accept native range operations only.
        if (current.busy || current.generation == null || text == current.text) return
        journal?.cancel()
        if (!NoteEditorWindows.sectionNeedsStreaming(text)) {
            mutable.value = current.copy(text = text, dirty = true, error = null)
            journal = scope.launch { delay(300); flushJournal() }
        } else {
            failedPaste = text
            mutable.value = current.copy(busy = true, error = null)
            operation = scope.launch {
                try { journal?.join(); mutable.value = replace(current, text); failedPaste = null }
                catch (cancel: CancellationException) { throw cancel }
                catch (_: Exception) { mutable.value = current.copy(error = context.getString(R.string.editor_session_paste_stage_failed)) }
            }
        }
    }

    suspend fun flushJournal(fullCheckpoint: Boolean = true) {
        val current = mutable.value
        if (current.id == null || current.generation == null || current.busy) return
        if (current.document != null) {
            if (!fullCheckpoint) { flushEditOperations(); return }
            if (!current.dirty) return
            try {
                val (ref, revision) = checkpointContinuous(current)
                if (mutable.value.document === current.document) {
                    current.document.savedRevision = revision
                    if (current.document.revision == revision) current.document.byteLength = ref.bytes
                    mutable.value = mutable.value.copy(generation = ref,
                        dirty = current.document.revision != revision, error = null)
                }
            } catch (cancel: CancellationException) { throw cancel }
            catch (_: Exception) { mutable.value = mutable.value.copy(error = context.getString(R.string.editor_session_checkpoint_failed)) }
            return
        }
        try { withContext(Dispatchers.IO) {
            val cancellation = currentCoroutineContext()
            val patch = if (current.dirty) TextUtf8InputStream(current.text).use { input ->
                store.writeAtomic("capture-window:${current.id}", input) { cancellation.ensureActive() }
            } else null
            cancellation.ensureActive(); if (mutable.value === current) snapshot(current, patch)
        } } catch (cancel: CancellationException) { throw cancel }
        catch (_: Exception) { mutable.value = mutable.value.copy(error = context.getString(R.string.editor_session_journal_retry)) }
    }

    private suspend fun replace(current: State, text: String): State = withContext(Dispatchers.IO) {
        val id = current.id ?: error("No editor")
        val ref = current.generation ?: error("No body")
        val cancellation = currentCoroutineContext()
        val updated = NoteWriteLock.mutex.withLock {
            val patch = TextUtf8InputStream(text).use { store.writeAtomic("capture-window:$id", it) { cancellation.ensureActive() } }
            val table = PieceTable(FileNoteByteSource(store, id, ref.hash, ref.bytes))
            table.replace(current.window.start, current.window.end, FileNoteByteSource(store, "capture-window:$id", patch.hash, patch.bytes))
            check(NoteSizePolicy.acceptsEdit(table.size, ref.bytes)) { "Note exceeds 55 MB" }
            table.openStream().use { store.writeAtomic(id, it, ref.bytes > NoteSizePolicy.IMPORT_MAX_BYTES) { cancellation.ensureActive() } }
        }
        val window = readWindow(id, updated, current.window.start)
        current.copy(generation = updated, window = window, text = window.text, dirty = false, busy = false, error = null).also { snapshot(it) }
    }

    /** Switch the internally focused range when the user taps another part of the scrolling document. */
    fun focus(start: Long, end: Long, expectedHash: String) {
        val current = mutable.value
        val ref = current.generation ?: return
        if (current.busy || ref.hash != expectedHash || start < 0 || end < start || end > ref.bytes) return
        if (current.window.start == start && current.window.end == end) return
        journal?.cancel()
        mutable.value = current.copy(busy = true)
        operation = scope.launch {
            try {
                journal?.join()
                val staged = if (current.dirty) replace(current, current.text) else current
                val updated = staged.generation!!
                val delta = updated.bytes - ref.bytes
                val shifted = if (start >= current.window.end) delta else 0L
                val from = start + shifted
                val until = end + shifted
                val text = withContext(Dispatchers.IO) {
                    store.readRange(current.id!!, updated.hash, from, (until - from).toInt()).toString(Charsets.UTF_8)
                }
                val next = staged.copy(window = EditableNoteWindow(from, until, text), text = text,
                    dirty = false, busy = false)
                withContext(Dispatchers.IO) { snapshot(next) }
                mutable.value = next
            } catch (cancel: CancellationException) { throw cancel }
            catch (_: Exception) { mutable.value = current.copy(error = context.getString(R.string.editor_session_focus_failed)) }
        }
    }

    suspend fun save(item: SavedItem): SavedItem {
        operation?.join(); journal?.cancelAndJoin()
        var current = mutable.value
        check(current.id == item.id && current.generation != null) { "Editable body unavailable" }
        if (current.document != null) {
            val document = current.document
            document.freeze(true)
            mutable.value = current.copy(busy = true)
            try {
                document.pendingEdit?.join()
                val (ref, _) = checkpointContinuous(current)
                val saved = persistence.commitPrepared(item.copy(content = "", contentHash = current.originalHash,
                    bodyLoaded = false), ref)
                withContext(Dispatchers.IO) { check(prefs.edit().remove(item.id).commit()) }
                editWriter?.close(); editWriter = null; document.onEdit = null; document.awaitRecovery = null
                val completedToken = mutable.value.editToken
                completedToken?.let { token -> withContext(Dispatchers.IO) {
                    runCatching { store.retireEditJournal(item.id, token, ref) }
                } }
                document.disk?.let { disk ->
                    disk.onChanged = null; disk.onFailure = null
                    document.diskToken?.let { token -> disk.retireAfterClose { store.retireLiveEditor(item.id, token) } }
                }
                mutable.value = State()
                failedClosings.remove(item.id)
                document.closeSession()
                return saved
            } catch (error: Exception) {
                document.freeze(editWriter?.healthy != true)
                mutable.value = mutable.value.copy(busy = false,
                    error = context.getString(R.string.editor_session_save_failed))
                throw error
            }
        }
        failedPaste?.let { current = replace(current, it); failedPaste = null }
        if (current.dirty) current = replace(current, current.text)
        mutable.value = current
        val ref = current.generation!!
        val saved = persistence.commitPrepared(item.copy(content = "", contentHash = current.originalHash,
            bodyLoaded = false), ref)
        withContext(Dispatchers.IO) { prefs.edit().remove(item.id).commit() }
        mutable.value = State()
        return saved
    }

    fun close() {
        operation?.cancel()
        val current = mutable.value
        current.document?.pendingEdit?.cancel()
        journal?.cancel()
        if (current.id != null && current.generation != null) closing = scope.launch {
            operation?.join(); journal?.join(); current.document?.pendingEdit?.join()
            val recovered = flushJournalSnapshot(current)
            if (recovered) current.document?.closeSession()
            else {
                current.document?.freeze(true)
                failedClosings[current.id] = current
            }
        }
        mutable.value = State()
    }

    /** Discard an explicitly cancelled editor session without touching any saved note body. */
    fun discard() {
        operation?.cancel()
        val current = mutable.value
        current.document?.pendingEdit?.cancel()
        journal?.cancel()
        failedPaste = null
        val id = current.id
        if (id != null) failedClosings.remove(id)
        if (id != null) closing = scope.launch {
            runCatching { operation?.join(); journal?.join(); current.document?.pendingEdit?.join() }
            withContext(NonCancellable + Dispatchers.IO) {
                checkpointMutex.withLock {
                    editWriter?.close(); editWriter = null
                    current.document?.let { doc -> doc.onEdit = null; doc.awaitRecovery = null }
                    val existing = synchronized(prefs) {
                        val raw = prefs.getString(id, null)?.let { runCatching { JSONObject(it) }.getOrNull() }
                        prefs.edit().remove(id).commit()
                        raw
                    }
                    val diskToken = current.diskToken ?: current.document?.diskToken
                        ?: existing?.optString("diskToken")?.takeUnless { it.isBlank() || it == "null" }
                    val editToken = current.editToken
                        ?: existing?.optString("editToken")?.takeUnless { it.isBlank() || it == "null" }
                    val ref = current.generation ?: existing?.let {
                        runCatching { NoteBodyRef(it.getString("hash"), it.getLong("bytes"), it.optString("preview")) }.getOrNull()
                    }
                    current.document?.disk?.let { disk ->
                        if (diskToken != null) disk.retireAfterClose { store.retireLiveEditor(id, diskToken) }
                    } ?: run {
                        if (diskToken != null) runCatching { store.retireLiveEditor(id, diskToken) }
                    }
                    if (editToken != null && ref != null) runCatching { store.retireEditJournal(id, editToken, ref) }
                    if (current.originalHash == null) {
                        runCatching { store.deleteAll(id) }
                        runCatching { store.deleteAll("capture-window:$id") }
                    }
                }
                current.document?.closeSession()
            }
        }
        mutable.value = State()
    }
    private suspend fun flushJournalSnapshot(current: State): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            if (current.document != null) {
                current.document.disk?.let { disk ->
                    disk.select(current.document.selectionStart, current.document.selectionEnd)
                    disk.flush(); current.document.changed()
                }
                if (current.dirty || current.document.revision != current.document.savedRevision) {
                    checkpointContinuous(current)
                }
                checkpointMutex.withLock {
                    editWriter?.close(); editWriter = null; current.document.onEdit = null; current.document.awaitRecovery = null
                    // Only update cursor metadata. A full checkpoint may have advanced the base
                    // while close was waiting; never overwrite it with captured stale State.
                    synchronized(prefs) {
                    val json = prefs.getString(current.id, null)?.let { JSONObject(it) }
                    if (json != null) {
                        if (!json.optBoolean("captureNew") && current.originalHash != null && json.optString("hash") == current.originalHash &&
                            current.document.revision == current.document.savedRevision && json.isNull("patch")) {
                            // Opening and closing an unchanged saved note must not leave a phantom draft.
                            check(prefs.edit().remove(current.id).commit())
                            current.document.disk?.let { disk -> current.document.diskToken?.let { token ->
                                disk.retireAfterClose { store.retireLiveEditor(current.id!!, token) }
                            } }
                            json.optString("editToken").takeUnless { it.isBlank() || it == "null" }?.let { token ->
                                runCatching { store.retireEditJournal(current.id!!, token,
                                    NoteBodyRef(json.getString("hash"), json.getLong("bytes"), json.getString("preview"))) }
                            }
                        } else {
                            json.put("caretStart", current.document.selectionStart).put("caretEnd", current.document.selectionEnd)
                            check(prefs.edit().putString(current.id, json.toString()).commit())
                        }
                    }
                    }
                }
                return@runCatching
            }
            val existing = prefs.getString(current.id, null)?.let { JSONObject(it) }
            if (existing != null && existing.optString("hash") != current.generation?.hash) return@runCatching
            val patch = if (current.dirty) TextUtf8InputStream(current.text).use { store.writeAtomic("capture-window:${current.id}", it) } else null
            snapshot(current, patch)
        }.isSuccess
    }
}
