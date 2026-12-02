/*
 * Cobalt - A universal capture and personal knowledge archive
 * Copyright (C) 2026 Hanan Bhatti
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package com.hanan_bhatti.cobalt.notes

import androidx.sqlite.db.SupportSQLiteDatabase
import com.hanan_bhatti.cobalt.data.local.AppDatabase
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.util.ElasticFuzzySearchEngine
import com.hanan_bhatti.cobalt.util.ParsedSearchQuery
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.ByteArrayOutputStream
import java.util.Collections
import java.util.WeakHashMap

data class NoteBodySearchHit(
    val noteId: String,
    val score: Double,
    val snippet: String
)

/**
 * Zero-storage direct parallel note-body search engine (Obsidian / ripgrep style):
 * - Uses 0 extra SQLite / disk storage (cleans up any legacy `note_fts5` / `note_fts4_body` tables).
 * - Reads note bodies directly from [NoteBodyStore] / [SavedItemDao] in bounded parallel I/O workers.
 * - Uses an ephemeral in-memory LRU body cache (~8 MB cap) during an active search session so
 *   subsequent keystrokes are instantaneous, and clears automatically when search resets.
 * - Streams oversized notes (> [INDEX_CAP_BYTES]) in 16 KB overlapping chunks with full fuzzy,
 *   stemming, abbreviation, and symbol matching via [ElasticFuzzySearchEngine].
 */
object NoteSearchIndex {

    const val INDEX_CAP_BYTES = 256 * 1024
    private const val STREAM_OVERLAP_CHARS = 256
    private const val MAX_CACHE_CHARS = 8 * 1024 * 1024
    private const val IO_PARALLELISM = 4

    private val cleanedDbs = Collections.newSetFromMap(WeakHashMap<SupportSQLiteDatabase, Boolean>())

    private val bodyCacheLock = Any()
    private var cachedCharsTotal = 0
    private val bodyCache = object : LinkedHashMap<String, String>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean {
            if (eldest != null && cachedCharsTotal > MAX_CACHE_CHARS) {
                cachedCharsTotal = (cachedCharsTotal - eldest.value.length).coerceAtLeast(0)
                return true
            }
            return false
        }
    }

    fun clearSessionCache() {
        synchronized(bodyCacheLock) {
            bodyCache.clear()
            cachedCharsTotal = 0
        }
    }

    private fun evictNoteFromCache(noteId: String) {
        synchronized(bodyCacheLock) {
            val prefix = "$noteId:"
            val it = bodyCache.entries.iterator()
            while (it.hasNext()) {
                val entry = it.next()
                if (entry.key.startsWith(prefix)) {
                    cachedCharsTotal = (cachedCharsTotal - entry.value.length).coerceAtLeast(0)
                    it.remove()
                }
            }
        }
    }

    private fun getCachedBody(key: String): String? = synchronized(bodyCacheLock) { bodyCache[key] }

    private fun putCachedBody(key: String, body: String) {
        if (body.length > MAX_CACHE_CHARS / 2) return
        synchronized(bodyCacheLock) {
            bodyCache.put(key, body)?.let { old ->
                cachedCharsTotal = (cachedCharsTotal - old.length).coerceAtLeast(0)
            }
            cachedCharsTotal += body.length
        }
    }

    private fun cleanupLegacyFtsTablesIfNeeded(db: SupportSQLiteDatabase) {
        synchronized(cleanedDbs) {
            if (cleanedDbs.contains(db)) return
            cleanedDbs.add(db)
        }
        runCatching { db.execSQL("DROP TABLE IF EXISTS note_fts5") }
        runCatching { db.execSQL("DROP TABLE IF EXISTS note_fts4_body") }
        runCatching { db.execSQL("DROP TABLE IF EXISTS note_fts_state") }
    }

    @Suppress("UNUSED_PARAMETER")
    fun indexText(
        db: SupportSQLiteDatabase,
        noteId: String,
        title: String,
        body: String,
        updatedAt: Long,
        contentHash: String?,
        indexedBytes: Long,
        totalBytes: Long
    ) {
        evictNoteFromCache(noteId)
    }

    @Suppress("UNUSED_PARAMETER")
    fun updateTitle(db: SupportSQLiteDatabase, noteId: String, title: String) {
        evictNoteFromCache(noteId)
    }

    @Suppress("UNUSED_PARAMETER")
    fun removeNote(db: SupportSQLiteDatabase, noteId: String) {
        evictNoteFromCache(noteId)
    }

    @Suppress("UNUSED_PARAMETER")
    fun indexFileNote(
        database: AppDatabase,
        store: NoteBodyStore,
        noteId: String,
        title: String,
        hash: String,
        updatedAt: Long,
        totalBytes: Long
    ) {
        evictNoteFromCache(noteId)
    }

    @Suppress("UNUSED_PARAMETER")
    suspend fun ensureBackfilled(database: AppDatabase, store: NoteBodyStore, limit: Int = 40) {
        // No-op: direct on-the-fly scanning requires zero persistent FTS backfill.
    }

    /**
     * Searches all live notes directly in parallel using [ElasticFuzzySearchEngine] on full note
     * bodies (reading from [bodyCache], [NoteBodyStore], or [SavedItemDao] as needed).
     */
    suspend fun search(
        database: AppDatabase,
        store: NoteBodyStore,
        parsed: ParsedSearchQuery,
        allNotes: List<SavedItem>
    ): List<NoteBodySearchHit> {
        if (!parsed.hasTextCriteria || allNotes.isEmpty()) return emptyList()

        cleanupLegacyFtsTablesIfNeeded(database.openHelper.writableDatabase)

        val dao = database.savedItemDao()
        val semaphore = Semaphore(IO_PARALLELISM)
        val liveNotes = allNotes.filter { !it.isDeleted }

        return coroutineScope {
            liveNotes.map { note ->
                async(Dispatchers.IO) {
                    semaphore.withPermit {
                        currentCoroutineContext().ensureActive()
                        searchSingleNote(dao, store, note, parsed)
                    }
                }
            }.awaitAll().filterNotNull().sortedByDescending { it.score }
        }
    }

    private suspend fun searchSingleNote(
        dao: com.hanan_bhatti.cobalt.data.local.SavedItemDao,
        store: NoteBodyStore,
        note: SavedItem,
        parsed: ParsedSearchQuery
    ): NoteBodySearchHit? {
        val hash = note.contentHash
        if (note.bodyLocation == "FILE" && !hash.isNullOrBlank()) {
            if (note.byteLength > INDEX_CAP_BYTES) {
                return streamScanFile(store, note.id, hash, parsed)
            }
            val cacheKey = "${note.id}:${note.updatedAt}:$hash"
            val body = getCachedBody(cacheKey)
                ?: runCatching { readBoundedPrefix(store, note.id, hash, INDEX_CAP_BYTES) }.getOrNull()
                    ?.also { putCachedBody(cacheKey, it) }
                ?: return null
            val (score, snippet) = ElasticFuzzySearchEngine.scoreBodyAndExtractSnippet(body, parsed)
            return if (score > 0.0) NoteBodySearchHit(note.id, score, snippet.orEmpty()) else null
        }

        // Inline note: SavedItemDao.getAllItems() truncates content at 200 chars, so read full body if needed
        val body = if (note.content.length >= 200) {
            val cacheKey = "${note.id}:${note.updatedAt}:inline"
            getCachedBody(cacheKey)
                ?: runCatching { readBoundedInline(dao, note.id, INDEX_CAP_BYTES) }.getOrNull()
                    ?.ifBlank { note.content }
                    ?.also { putCachedBody(cacheKey, it) }
                ?: note.content
        } else {
            note.content
        }

        val (score, snippet) = ElasticFuzzySearchEngine.scoreBodyAndExtractSnippet(body, parsed)
        return if (score > 0.0) NoteBodySearchHit(note.id, score, snippet.orEmpty()) else null
    }

    /**
     * Streams a FILE-backed note in 16 KB chunks with overlap across chunk boundaries so phrases,
     * fuzzy terms, and symbols spanning chunk edges are detected with minimal RAM and 0 DB writes.
     */
    internal suspend fun streamScanFile(
        store: NoteBodyStore,
        noteId: String,
        hash: String,
        parsed: ParsedSearchQuery
    ): NoteBodySearchHit? {
        if (!parsed.hasTextCriteria) return null

        var bestScore = 0.0
        var bestSnippet: String? = null
        var carry = ""

        store.open(noteId, hash).use { input ->
            val buffer = ByteArray(NoteSizePolicy.IO_CHUNK_BYTES)
            var pendingBytes = ByteArray(0)
            while (true) {
                currentCoroutineContext().ensureActive()
                val readCount = input.read(buffer)
                if (readCount < 0) break
                val combined = if (pendingBytes.isEmpty()) {
                    buffer.copyOf(readCount)
                } else {
                    pendingBytes + buffer.copyOf(readCount)
                }
                val validLength = trimIncompleteUtf8Tail(combined)
                pendingBytes = if (validLength < combined.size) {
                    combined.copyOfRange(validLength, combined.size)
                } else {
                    ByteArray(0)
                }
                if (validLength == 0) continue

                val chunkText = carry + String(combined, 0, validLength, Charsets.UTF_8)

                for (ex in parsed.excludedTerms) {
                    if (chunkText.contains(ex, ignoreCase = true)) {
                        return null
                    }
                }

                val (chunkScore, chunkSnippet) = ElasticFuzzySearchEngine.scoreBodyAndExtractSnippet(chunkText, parsed)
                if (chunkScore > bestScore) {
                    bestScore = chunkScore
                    if (!chunkSnippet.isNullOrBlank()) {
                        bestSnippet = chunkSnippet
                    }
                }

                carry = if (chunkText.length > STREAM_OVERLAP_CHARS) {
                    chunkText.substring(chunkText.length - STREAM_OVERLAP_CHARS)
                } else {
                    chunkText
                }
            }
        }

        return if (bestScore > 0.0) NoteBodySearchHit(noteId, bestScore, bestSnippet.orEmpty()) else null
    }

    private fun trimIncompleteUtf8Tail(bytes: ByteArray): Int {
        if (bytes.isEmpty()) return 0
        var i = bytes.size - 1
        var continuations = 0
        while (i >= 0 && (bytes[i].toInt() and 0xC0) == 0x80 && continuations < 3) {
            continuations++
            i--
        }
        if (i < 0) return bytes.size
        val lead = bytes[i].toInt() and 0xFF
        val expectedBytes = when {
            lead < 0x80 -> 1
            lead in 0xC2..0xDF -> 2
            lead in 0xE0..0xEF -> 3
            lead in 0xF0..0xF4 -> 4
            else -> 1
        }
        val available = bytes.size - i
        return if (available < expectedBytes) i else bytes.size
    }

    private fun readBoundedPrefix(store: NoteBodyStore, id: String, hash: String, limitBytes: Int): String {
        val out = ByteArrayOutputStream(minOf(limitBytes, 32 * 1024))
        var offset = 0L
        while (offset < limitBytes) {
            val chunk = store.readRange(
                id,
                hash,
                offset,
                minOf(NoteSizePolicy.IO_CHUNK_BYTES.toLong(), limitBytes - offset).toInt()
            )
            if (chunk.isEmpty()) break
            out.write(chunk)
            offset += chunk.size
        }
        return out.toString("UTF-8").replace('\u0000', ' ')
    }

    private fun readBoundedInline(dao: com.hanan_bhatti.cobalt.data.local.SavedItemDao, id: String, limitBytes: Int): String {
        val out = ByteArrayOutputStream(minOf(limitBytes, 16 * 1024))
        var offset = 0L
        while (offset < limitBytes) {
            val chunk = dao.readRecoveryBytes(
                id,
                offset + 1,
                minOf(NoteSizePolicy.IO_CHUNK_BYTES.toLong(), limitBytes - offset).toInt()
            ) ?: break
            if (chunk.isEmpty()) break
            out.write(chunk)
            offset += chunk.size
        }
        return out.toString("UTF-8").replace('\u0000', ' ')
    }
}
