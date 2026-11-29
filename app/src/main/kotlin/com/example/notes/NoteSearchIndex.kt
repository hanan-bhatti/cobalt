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

package com.example.notes

import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.local.AppDatabase
import com.example.data.model.SavedItem
import com.example.util.ElasticFuzzySearchEngine
import com.example.util.ParsedSearchQuery
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.ByteArrayOutputStream
import java.util.WeakHashMap

data class NoteBodySearchHit(
    val noteId: String,
    val score: Double,
    val snippet: String
)

/**
 * Two-tier full-text note index & streaming deep-scan engine:
 * - Tier 1: Incremental FTS5 (with BM25 + native snippet extraction, falling back to FTS4 if unavailable),
 *   capped per note at [INDEX_CAP_BYTES] (256 KB) to prevent multi-MB SQLite database bloat.
 * - Tier 2: On-the-fly chunked streaming scan over disk-backed Markdown bodies for oversized notes
 *   (> [INDEX_CAP_BYTES]) or symbol/substring queries that SQLite tokenizers miss—using 0 extra disk bytes.
 */
object NoteSearchIndex {

    const val INDEX_CAP_BYTES = 256 * 1024
    private const val STREAM_OVERLAP_CHARS = 256
    private const val BACKFILL_BATCH_LIMIT = 40

    private data class SchemaCaps(val fts5Supported: Boolean)

    private val initializedDbs = WeakHashMap<SupportSQLiteDatabase, SchemaCaps>()

    @Synchronized
    private fun ensureSchema(db: SupportSQLiteDatabase): SchemaCaps {
        initializedDbs[db]?.let { return it }
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS note_fts_state (
                noteId TEXT PRIMARY KEY NOT NULL,
                updatedAt INTEGER NOT NULL,
                contentHash TEXT,
                indexedBytes INTEGER NOT NULL,
                totalBytes INTEGER NOT NULL
            )
            """.trimIndent()
        )
        val fts5Ok = try {
            db.execSQL(
                "CREATE VIRTUAL TABLE IF NOT EXISTS note_fts5 USING fts5(noteId UNINDEXED, title, body, tokenize='unicode61')"
            )
            true
        } catch (_: Throwable) {
            db.execSQL(
                "CREATE VIRTUAL TABLE IF NOT EXISTS note_fts4_body USING FTS4(noteId TEXT NOT NULL, title TEXT NOT NULL, body TEXT NOT NULL, tokenize=unicode61)"
            )
            false
        }
        return SchemaCaps(fts5Ok).also { initializedDbs[db] = it }
    }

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
        val caps = ensureSchema(db)
        val cleanBody = body.replace('\u0000', ' ')
        val table = if (caps.fts5Supported) "note_fts5" else "note_fts4_body"
        db.execSQL("DELETE FROM $table WHERE noteId = ?", arrayOf<Any?>(noteId))
        db.execSQL(
            "INSERT INTO $table(noteId, title, body) VALUES(?, ?, ?)",
            arrayOf<Any?>(noteId, title, cleanBody)
        )
        db.execSQL(
            "INSERT OR REPLACE INTO note_fts_state(noteId, updatedAt, contentHash, indexedBytes, totalBytes) VALUES(?, ?, ?, ?, ?)",
            arrayOf<Any?>(noteId, updatedAt, contentHash, indexedBytes, totalBytes)
        )
    }

    fun updateTitle(db: SupportSQLiteDatabase, noteId: String, title: String) {
        val caps = ensureSchema(db)
        val table = if (caps.fts5Supported) "note_fts5" else "note_fts4_body"
        db.execSQL("UPDATE $table SET title = ? WHERE noteId = ?", arrayOf<Any?>(title, noteId))
    }

    fun removeNote(db: SupportSQLiteDatabase, noteId: String) {
        val caps = ensureSchema(db)
        val table = if (caps.fts5Supported) "note_fts5" else "note_fts4_body"
        db.execSQL("DELETE FROM $table WHERE noteId = ?", arrayOf<Any?>(noteId))
        db.execSQL("DELETE FROM note_fts_state WHERE noteId = ?", arrayOf<Any?>(noteId))
    }

    fun indexFileNote(
        database: AppDatabase,
        store: NoteBodyStore,
        noteId: String,
        title: String,
        hash: String,
        updatedAt: Long,
        totalBytes: Long
    ) {
        val db = database.openHelper.writableDatabase
        val text = readBoundedPrefix(store, noteId, hash, INDEX_CAP_BYTES)
        val indexedBytes = minOf(totalBytes, INDEX_CAP_BYTES.toLong()).coerceAtLeast(0L)
        indexText(db, noteId, title, text, updatedAt, hash, indexedBytes, totalBytes)
    }

    /**
     * Incrementally indexes any live notes that are missing or stale in [note_fts_state].
     */
    suspend fun ensureBackfilled(database: AppDatabase, store: NoteBodyStore, limit: Int = BACKFILL_BATCH_LIMIT) {
        val db = database.openHelper.writableDatabase
        ensureSchema(db)

        data class PendingNote(
            val id: String,
            val title: String,
            val bodyLocation: String,
            val contentHash: String?,
            val byteLength: Long,
            val updatedAt: Long
        )

        val pending = mutableListOf<PendingNote>()
        db.query(
            """
            SELECT s.id, s.title, s.bodyLocation, s.contentHash,
                   CASE WHEN s.bodyLocation = 'FILE' THEN s.byteLength ELSE length(CAST(s.content AS BLOB)) END AS byteLength,
                   s.updatedAt
            FROM saved_items s
            LEFT JOIN note_fts_state st ON st.noteId = s.id
            WHERE s.isDeleted = 0
              AND upper(s.type) IN ('TEXT', 'CODE')
              AND (st.noteId IS NULL
                   OR st.updatedAt != s.updatedAt
                   OR COALESCE(st.contentHash, '') != COALESCE(s.contentHash, ''))
            ORDER BY s.updatedAt DESC
            LIMIT ?
            """.trimIndent(),
            arrayOf<Any?>(limit)
        ).use { cursor ->
            val cId = cursor.getColumnIndexOrThrow("id")
            val cTitle = cursor.getColumnIndexOrThrow("title")
            val cLoc = cursor.getColumnIndexOrThrow("bodyLocation")
            val cHash = cursor.getColumnIndexOrThrow("contentHash")
            val cBytes = cursor.getColumnIndexOrThrow("byteLength")
            val cUpd = cursor.getColumnIndexOrThrow("updatedAt")
            while (cursor.moveToNext()) {
                pending.add(
                    PendingNote(
                        id = cursor.getString(cId),
                        title = cursor.getString(cTitle).orEmpty(),
                        bodyLocation = cursor.getString(cLoc).orEmpty(),
                        contentHash = if (cursor.isNull(cHash)) null else cursor.getString(cHash),
                        byteLength = cursor.getLong(cBytes),
                        updatedAt = cursor.getLong(cUpd)
                    )
                )
            }
        }

        if (pending.isEmpty()) return
        val dao = database.savedItemDao()
        for (note in pending) {
            currentCoroutineContext().ensureActive()
            val text = if (note.bodyLocation == "FILE" && !note.contentHash.isNullOrBlank()) {
                runCatching { readBoundedPrefix(store, note.id, note.contentHash, INDEX_CAP_BYTES) }.getOrNull()
            } else {
                readBoundedInline(dao, note.id, INDEX_CAP_BYTES)
            } ?: continue

            val indexedBytes = minOf(note.byteLength, INDEX_CAP_BYTES.toLong()).coerceAtLeast(0L)
            indexText(
                db = db,
                noteId = note.id,
                title = note.title,
                body = text,
                updatedAt = note.updatedAt,
                contentHash = note.contentHash,
                indexedBytes = indexedBytes,
                totalBytes = note.byteLength
            )
        }
    }

    /**
     * Searches indexed notes using Tier 1 (FTS5 BM25 + snippets, or FTS4 fallback)
     * and Tier 2 (on-the-fly streaming scan for oversized notes > [INDEX_CAP_BYTES] or zero-hit fallback).
     */
    suspend fun search(
        database: AppDatabase,
        store: NoteBodyStore,
        parsed: ParsedSearchQuery,
        allNotes: List<SavedItem>
    ): List<NoteBodySearchHit> {
        if (!parsed.hasTextCriteria) return emptyList()

        ensureBackfilled(database, store, limit = Int.MAX_VALUE)

        val db = database.openHelper.writableDatabase
        val caps = ensureSchema(db)
        val ftsMatch = parsed.toFtsMatchQuery()

        val tier1Hits = LinkedHashMap<String, NoteBodySearchHit>()
        if (ftsMatch != null) {
            val sql = if (caps.fts5Supported) {
                """
                SELECT f.noteId,
                       -bm25(note_fts5, 3.5, 1.0) AS score,
                       snippet(note_fts5, 2, '', '', '…', 20) AS bodySnippet
                FROM note_fts5 f
                JOIN saved_items s ON s.id = f.noteId
                WHERE s.isDeleted = 0 AND note_fts5 MATCH ?
                ORDER BY bm25(note_fts5, 3.5, 1.0) ASC
                LIMIT 200
                """.trimIndent()
            } else {
                """
                SELECT f.noteId,
                       10.0 AS score,
                       '' AS bodySnippet
                FROM note_fts4_body f
                JOIN saved_items s ON s.id = f.noteId
                WHERE s.isDeleted = 0 AND note_fts4_body MATCH ?
                ORDER BY s.updatedAt DESC
                LIMIT 200
                """.trimIndent()
            }

            runCatching {
                db.query(sql, arrayOf<Any?>(ftsMatch)).use { cursor ->
                    val cId = cursor.getColumnIndexOrThrow("noteId")
                    val cScore = cursor.getColumnIndexOrThrow("score")
                    val cSnip = cursor.getColumnIndexOrThrow("bodySnippet")
                    while (cursor.moveToNext()) {
                        val noteId = cursor.getString(cId)
                        val score = cursor.getDouble(cScore).coerceAtLeast(1.0)
                        val rawSnip = cursor.getString(cSnip).orEmpty().replace('\n', ' ').trim()
                        tier1Hits[noteId] = NoteBodySearchHit(noteId, score, rawSnip)
                    }
                }
            }
        }

        // Apply exclusions for Tier 1 hits against stored/indexed snippets and titles
        val itemsById = allNotes.associateBy { it.id }
        val filteredTier1 = tier1Hits.values.filter { hit ->
            val item = itemsById[hit.noteId] ?: return@filter false
            !matchesExcludedTerms(item.title, hit.snippet, parsed.excludedTerms)
        }

        // Tier 2: Stream-scan any oversized FILE notes (> INDEX_CAP_BYTES), or run a streaming fallback
        // if Tier 1 found nothing (handles CamelCase/symbol substrings that unicode61 didn't split).
        val oversizedCandidates = allNotes.filter { note ->
            note.bodyLocation == "FILE" &&
                !note.contentHash.isNullOrBlank() &&
                note.byteLength > INDEX_CAP_BYTES &&
                note.id !in tier1Hits
        }
        val fallbackCandidates = if (filteredTier1.isEmpty()) {
            allNotes.filter { note ->
                note.bodyLocation == "FILE" &&
                    !note.contentHash.isNullOrBlank() &&
                    note.id !in tier1Hits
            }
        } else {
            emptyList()
        }

        val streamTargets = (oversizedCandidates + fallbackCandidates).distinctBy { it.id }
        val streamHits = mutableListOf<NoteBodySearchHit>()
        for (note in streamTargets) {
            currentCoroutineContext().ensureActive()
            val hash = note.contentHash ?: continue
            val snippet = runCatching { streamScanFile(store, note.id, hash, parsed) }.getOrNull()
            if (snippet != null) {
                streamHits.add(NoteBodySearchHit(note.id, score = 8.0, snippet = snippet))
            }
        }

        return (filteredTier1 + streamHits).sortedByDescending { it.score }
    }

    private fun matchesExcludedTerms(title: String, snippet: String, excluded: List<String>): Boolean {
        if (excluded.isEmpty()) return false
        return excluded.any { term ->
            title.contains(term, ignoreCase = true) || snippet.contains(term, ignoreCase = true)
        }
    }

    /**
     * Streams a FILE-backed note in 16 KB chunks with overlap across chunk boundaries so phrases
     * spanning chunk edges are still detected with minimal RAM and 0 database writes.
     */
    internal suspend fun streamScanFile(
        store: NoteBodyStore,
        noteId: String,
        hash: String,
        parsed: ParsedSearchQuery
    ): String? {
        val positiveTargets = (parsed.requiredPhrases + parsed.positiveTerms)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (positiveTargets.isEmpty()) return null

        val foundTerms = BooleanArray(positiveTargets.size)
        var firstSnippet: String? = null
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

                for (idx in positiveTargets.indices) {
                    val needle = positiveTargets[idx]
                    val hit = chunkText.indexOf(needle, ignoreCase = true)
                    if (hit >= 0) {
                        foundTerms[idx] = true
                        if (firstSnippet == null) {
                            firstSnippet = extractWindow(chunkText, hit)
                        }
                    }
                }

                if (foundTerms.all { it } && parsed.excludedTerms.isEmpty()) {
                    return firstSnippet
                }

                carry = if (chunkText.length > STREAM_OVERLAP_CHARS) {
                    chunkText.substring(chunkText.length - STREAM_OVERLAP_CHARS)
                } else {
                    chunkText
                }
            }
        }

        return if (foundTerms.all { it }) firstSnippet else null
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

    private fun extractWindow(text: String, hitIndex: Int, maxChars: Int = 120): String {
        val clean = text.replace('\n', ' ')
        if (clean.length <= maxChars) return clean.trim()
        val start = (hitIndex - 32).coerceAtLeast(0)
        val end = (start + maxChars).coerceAtMost(clean.length)
        val adjustedStart = if (end == clean.length) (end - maxChars).coerceAtLeast(0) else start
        val prefix = if (adjustedStart > 0) "…" else ""
        val suffix = if (end < clean.length) "…" else ""
        return prefix + clean.substring(adjustedStart, end).trim() + suffix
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

    private fun readBoundedInline(dao: com.example.data.local.SavedItemDao, id: String, limitBytes: Int): String {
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
