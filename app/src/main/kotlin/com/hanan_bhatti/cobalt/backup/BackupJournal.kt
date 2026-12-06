package com.hanan_bhatti.cobalt.backup

import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SimpleSQLiteQuery
import com.hanan_bhatti.cobalt.data.local.AppDatabase
import com.hanan_bhatti.cobalt.data.local.SavedItemEntity
import com.hanan_bhatti.cobalt.notes.SharedNoteTree
import com.hanan_bhatti.cobalt.notes.PrivateMarkdownStore
import java.io.InputStream

/** Database triggers cover every writer. Immutable root aliases keep queued note bodies alive through GC/purge. */
class BackupJournal(private val database: AppDatabase) {
    private val sql get() = database.openHelper.writableDatabase
    companion object {
        fun install(db: SupportSQLiteDatabase) {
            db.query("PRAGMA busy_timeout = 5000").use { it.moveToFirst() }
            db.execSQL("CREATE TABLE IF NOT EXISTS backup_runtime (id INTEGER PRIMARY KEY, enabled INTEGER NOT NULL)")
            val hasRuntime = db.query("SELECT 1 FROM backup_runtime WHERE id=1").use { it.moveToFirst() }
            if (!hasRuntime) {
                db.execSQL("INSERT OR IGNORE INTO backup_runtime VALUES(1,0)")
            }
            db.execSQL("CREATE TABLE IF NOT EXISTS backup_events (sequence INTEGER PRIMARY KEY AUTOINCREMENT, kind TEXT NOT NULL, entityId TEXT NOT NULL)")
            val eventColumns = db.query("PRAGMA table_info(backup_events)").use { cursor -> buildSet { while (cursor.moveToNext()) add(cursor.getString(cursor.getColumnIndexOrThrow("name"))) } }
            if ("operation" !in eventColumns) {
                db.execSQL("ALTER TABLE backup_events ADD COLUMN operation TEXT NOT NULL DEFAULT 'save'")
                db.execSQL("UPDATE backup_events SET operation='delete' WHERE kind='item' AND entityId NOT IN (SELECT id FROM saved_items)")
            }
            db.execSQL("CREATE INDEX IF NOT EXISTS backup_events_entity ON backup_events(kind,entityId,sequence)")
            db.execSQL("CREATE TABLE IF NOT EXISTS backup_item_versions AS SELECT CAST(0 AS INTEGER) AS sequence, *, CAST(NULL AS TEXT) AS historyState FROM saved_items WHERE 0")
            val versionCols = db.query("PRAGMA table_info(backup_item_versions)").use { c -> buildSet { while (c.moveToNext()) add(c.getString(c.getColumnIndexOrThrow("name"))) } }
            if ("imageAttachmentsJson" !in versionCols) {
                db.execSQL("ALTER TABLE backup_item_versions ADD COLUMN imageAttachmentsJson TEXT NOT NULL DEFAULT '[]'")
            }
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS backup_item_version_sequence ON backup_item_versions(sequence)")
            db.execSQL("CREATE INDEX IF NOT EXISTS backup_item_version_id ON backup_item_versions(id,sequence)")
            db.execSQL("CREATE TABLE IF NOT EXISTS backup_folder_versions AS SELECT CAST(0 AS INTEGER) AS sequence, *, CAST(0 AS INTEGER) AS deleted FROM custom_folders WHERE 0")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS backup_folder_version_sequence ON backup_folder_versions(sequence)")
            val columns = db.query("PRAGMA table_info(saved_items)").use { c -> buildList { while (c.moveToNext()) add(c.getString(c.getColumnIndexOrThrow("name"))) } }
            val folderColumns = db.query("PRAGMA table_info(custom_folders)").use { c -> buildList { while (c.moveToNext()) add(c.getString(c.getColumnIndexOrThrow("name"))) } }
            val itemTriggers = db.query("SELECT name,sql FROM sqlite_master WHERE type='trigger' AND name IN ('backup_item_insert','backup_item_update','backup_item_delete')").use { cursor ->
                buildMap { while (cursor.moveToNext()) put(cursor.getString(0), cursor.getString(1)) }
            }
            fun pin(hash: String, preview: String) = "INSERT OR IGNORE INTO note_roots(owner,hash,root,bytes,preview,created,staged) SELECT 'backup:'||(SELECT max(sequence) FROM backup_events),hash,root,bytes,$preview,created,0 FROM note_roots WHERE hash=$hash LIMIT 1;"
            val insertColumns = (listOf("sequence") + columns + listOf("historyState")).joinToString(",") { "`$it`" }
            for ((event, ref) in listOf("INSERT" to "NEW", "UPDATE" to "NEW", "DELETE" to "OLD")) {
                val values = columns.joinToString(",") { if (event == "DELETE" && it == "isDeleted") "1" else "$ref.`$it`" }
                val history = "(SELECT state FROM note_history_state WHERE noteId=$ref.id)"
                val historyPins = "INSERT OR IGNORE INTO note_roots(owner,hash,root,bytes,preview,created,staged) SELECT 'backup:'||(SELECT max(sequence) FROM backup_events),hash,root,bytes,preview,created,0 FROM note_roots WHERE $history IS NOT NULL AND instr($history,hash)>0 AND owner NOT LIKE 'backup:%';"
                val triggerName = "backup_item_${event.lowercase()}"
                val definition = "CREATE TRIGGER $triggerName AFTER $event ON saved_items WHEN (SELECT enabled FROM backup_runtime WHERE id=1)=1 BEGIN INSERT INTO backup_events(kind,entityId,operation) VALUES('item',$ref.id,'${if (event == "DELETE") "delete" else "save"}'); INSERT INTO backup_item_versions($insertColumns) VALUES((SELECT max(sequence) FROM backup_events),$values,$history); ${pin("$ref.contentHash", "$ref.preview")} $historyPins END"
                if (itemTriggers[triggerName] != definition) {
                    db.execSQL("DROP TRIGGER IF EXISTS $triggerName")
                    db.execSQL(definition)
                }
                val folderValues = folderColumns.joinToString(",") { "$ref.`$it`" }
                db.execSQL("CREATE TRIGGER IF NOT EXISTS backup_folder_${event.lowercase()} AFTER $event ON custom_folders WHEN (SELECT enabled FROM backup_runtime WHERE id=1)=1 BEGIN INSERT INTO backup_events(kind,entityId) VALUES('folder',$ref.name); INSERT INTO backup_folder_versions VALUES((SELECT max(sequence) FROM backup_events),$folderValues,${if (event == "DELETE") 1 else 0}); END")
            }
            for (event in listOf("INSERT", "UPDATE", "DELETE")) {
                val ref = if (event == "DELETE") "OLD" else "NEW"
                db.execSQL("CREATE TRIGGER IF NOT EXISTS backup_history_${event.lowercase()} AFTER $event ON note_history_state WHEN (SELECT enabled FROM backup_runtime WHERE id=1)=1 BEGIN UPDATE saved_items SET updatedAt=updatedAt WHERE id=$ref.noteId; END")
            }
        }
    }
    fun enabled() = sql.query("SELECT enabled FROM backup_runtime WHERE id=1").use { it.moveToFirst() && it.getInt(0) == 1 }
    fun enable() {
        sql.beginTransaction()
        try {
            if (!enabled()) {
                sql.execSQL("UPDATE backup_runtime SET enabled=1 WHERE id=1")
                // No values change. The trigger takes initial, transactionally consistent snapshots.
                sql.execSQL("UPDATE saved_items SET updatedAt=updatedAt")
                sql.execSQL("UPDATE custom_folders SET name=name")
            }
            sql.setTransactionSuccessful()
        } finally { sql.endTransaction() }
    }
    fun boundary(): Long = sql.query("SELECT COALESCE(max(sequence),0) FROM backup_events").use { it.moveToFirst(); it.getLong(0) }
    fun pending(after: Long): Int = sql.query("SELECT count(DISTINCT entityId) FROM backup_events WHERE sequence>?", arrayOf(after)).use { it.moveToFirst(); it.getInt(0) }
    fun sequences(boundary: Long, latestOnly: Boolean = true, after: Long = 0): List<Long> {
        val query = if (latestOnly) "SELECT max(sequence) FROM backup_item_versions WHERE sequence<=? GROUP BY id ORDER BY max(sequence)" else "SELECT sequence FROM backup_item_versions WHERE sequence>? AND sequence<=? ORDER BY sequence"
        val args: Array<Any> = if (latestOnly) arrayOf(boundary) else arrayOf(after, boundary)
        return sql.query(query, args).use { c -> buildList { while (c.moveToNext()) add(c.getLong(0)) } }
    }
    suspend fun item(sequence: Long): SavedItemEntity {
        val columns = sql.query("PRAGMA table_info(saved_items)").use { c -> buildList { while(c.moveToNext()) add(c.getString(c.getColumnIndexOrThrow("name"))) } }
        val projection = columns.joinToString(",") { if (it == "content") "CASE WHEN upper(type) IN ('TEXT','CODE') THEN '' ELSE content END AS content" else "`$it`" }
        return database.savedItemDao().backupRows(SimpleSQLiteQuery("SELECT $projection FROM backup_item_versions WHERE sequence=?", arrayOf(sequence))).single()
    }
    suspend fun entries(boundary: Long): List<BackupJournalEntry> {
        val removed = HashSet<Long>()
        val bodyBytes = HashMap<Long, Long>()
        val withHistory = HashSet<Long>()
        val latest = sql.query("""SELECT v.id, v.sequence, e.operation,
                CASE WHEN upper(v.type) IN ('TEXT','CODE') THEN
                    CASE WHEN v.bodyLocation='FILE' THEN v.byteLength ELSE length(CAST(v.content AS BLOB)) END END, v.historyState IS NOT NULL
                FROM backup_item_versions v JOIN backup_events e ON e.sequence=v.sequence
                WHERE v.sequence IN (SELECT max(sequence) FROM backup_item_versions WHERE sequence<=? GROUP BY id)""",
            arrayOf(boundary)).use { cursor ->
            buildMap {
                while (cursor.moveToNext()) {
                    val sequence = cursor.getLong(1)
                    put(cursor.getString(0), sequence)
                    if (cursor.getString(2) == "delete") removed.add(sequence)
                    if (cursor.getInt(4) != 0) withHistory.add(sequence)
                    if (!cursor.isNull(3)) bodyBytes[sequence] = cursor.getLong(3)
                }
            }
        }
        val columns = sql.query("PRAGMA table_info(saved_items)").use { cursor ->
            buildList { while (cursor.moveToNext()) add(cursor.getString(cursor.getColumnIndexOrThrow("name"))) }
        }
        val projection = columns.joinToString(",") { if (it == "content")
            "CASE WHEN upper(type) IN ('TEXT','CODE') THEN '' ELSE content END AS content" else "`$it`" }
        // One DAO query fetches the captured revisions without a query and schema lookup per item.
        return database.savedItemDao().backupRows(SimpleSQLiteQuery(
            "SELECT $projection FROM backup_item_versions WHERE sequence IN (SELECT max(sequence) FROM backup_item_versions WHERE sequence<=? GROUP BY id) ORDER BY sequence",
            arrayOf(boundary))).map { entity ->
            val sequence = latest.getValue(entity.id)
            BackupJournalEntry(sequence, entity, sequence in removed, bodyBytes[sequence], sequence in withHistory)
        }
    }
    private fun countPending(after: Long, includes: (Long, com.hanan_bhatti.cobalt.data.model.SavedItem) -> Boolean): Int {
        val boundary = boundary()
        val query = """SELECT v.sequence,v.id,v.type,v.foldersJson,v.isArchived,v.isDeleted
            FROM backup_item_versions v JOIN backup_events e ON e.sequence=v.sequence
            WHERE v.sequence>? AND e.operation<>'delete' AND v.sequence IN
                (SELECT max(sequence) FROM backup_item_versions WHERE sequence<=? GROUP BY id)"""
        return sql.query(query, arrayOf(after, boundary)).use { cursor ->
            var count = 0
            while (cursor.moveToNext()) {
                val item = BackupInventoryRow(cursor.getString(1), cursor.getString(2),
                    cursor.getString(3), cursor.getInt(4) != 0, cursor.getInt(5) != 0).item()
                if (includes(cursor.getLong(0), item)) count++
            }
            count
        }
    }

    suspend fun pending(after: Long, selections: List<BackupSelection>): Int =
        countPending(after) { _, item -> selections.any { it.includes(item) } }

    suspend fun pending(destinations: List<BackupDestination>): Int {
        val earliest = destinations.minOfOrNull { maxOf(it.acknowledged, it.recoveredSequence) } ?: return 0
        return countPending(earliest) { sequence, item ->
            destinations.any {
                sequence > maxOf(it.acknowledged, it.recoveredSequence, it.recoveredItems[item.id] ?: 0) &&
                    it.selection.includes(item)
            }
        }
    }

    fun history(sequence: Long): String? = sql.query("SELECT historyState FROM backup_item_versions WHERE sequence=?", arrayOf(sequence)).use { if (it.moveToFirst() && !it.isNull(0)) it.getString(0) else null }
    internal fun treeBody(sequence: Long, hash: String): Pair<SharedNoteTree, SharedNoteTree.Root>? {
        val tree = SharedNoteTree(database)
        return tree.root("backup:$sequence", hash)?.let { tree to it }
    }

    fun body(sequence: Long, entity: SavedItemEntity, context: android.content.Context, hash: String? = entity.contentHash): InputStream {
        if (hash != null) {
            val tree = SharedNoteTree(database)
            tree.root("backup:$sequence", hash)?.let { return tree.open(it) }
            return PrivateMarkdownStore(context, database = database).open(entity.id, hash)
        }
        return object : InputStream() {
            var offset = 0L; var current = ByteArray(0); var position = 0
            override fun read(): Int { val b = ByteArray(1); return if (read(b,0,1)<0) -1 else b[0].toInt() and 255 }
            override fun read(b: ByteArray, off: Int, len: Int): Int {
                if (len == 0) return 0
                if (position == current.size) {
                    current = sql.query("SELECT substr(CAST(content AS BLOB),?,65536) FROM backup_item_versions WHERE sequence=?", arrayOf(offset+1,sequence)).use { c -> check(c.moveToFirst()); c.getBlob(0) }
                    position = 0; if (current.isEmpty()) return -1
                }
                val n = minOf(len,current.size-position); current.copyInto(b,off,position,position+n); position+=n; offset+=n; return n
            }
        }
    }
    fun folders(boundary: Long): List<com.hanan_bhatti.cobalt.data.local.CustomFolderEntity> = sql.query("SELECT name,colorHex,iconName,isPinned FROM backup_folder_versions WHERE sequence IN (SELECT max(sequence) FROM backup_folder_versions WHERE sequence<=? GROUP BY name) AND deleted=0", arrayOf(boundary)).use { c -> buildList { while(c.moveToNext()) add(com.hanan_bhatti.cobalt.data.local.CustomFolderEntity(c.getString(0),if(c.isNull(1))null else c.getString(1),if(c.isNull(2))null else c.getString(2),c.getInt(3)!=0)) } }
    private fun installed()=sql.query("SELECT 1 FROM sqlite_master WHERE type='table' AND name='backup_runtime'").use {it.moveToFirst()}
    fun protectedPaths(): Set<String> = if(!installed())emptySet() else sql.query("SELECT content,thumbnailPath,imageAttachmentsJson FROM backup_item_versions WHERE upper(type) IN ('IMAGE','VIDEO','AUDIO')").use { c ->
        buildSet {
            while(c.moveToNext()) {
                for(i in 0..1) if(!c.isNull(i) && c.getString(i).startsWith('/')) add(c.getString(i))
                if (!c.isNull(2)) {
                    com.hanan_bhatti.cobalt.data.model.ImageAttachment.listFromJson(c.getString(2))
                        .forEach { att -> if (att.path.startsWith('/')) add(att.path) }
                }
            }
        }
    }
    fun protectedHashes(): Set<String> = if(!installed())emptySet() else sql.query("SELECT DISTINCT contentHash FROM backup_item_versions WHERE contentHash IS NOT NULL").use { c -> buildSet { while(c.moveToNext()) add(c.getString(0)) } }
    fun compact(acknowledged: Long) {
        sql.beginTransaction()
        try {
            val obsolete = "sequence<=? AND (sequence NOT IN (SELECT max(sequence) FROM backup_item_versions GROUP BY id) OR (isDeleted=1 AND id NOT IN (SELECT id FROM saved_items)))"
            sql.execSQL("DELETE FROM note_roots WHERE owner IN (SELECT 'backup:'||sequence FROM backup_item_versions WHERE $obsolete)",arrayOf(acknowledged))
            sql.execSQL("DELETE FROM backup_item_versions WHERE $obsolete",arrayOf(acknowledged))
            sql.execSQL("DELETE FROM backup_folder_versions WHERE sequence<=? AND sequence NOT IN (SELECT max(sequence) FROM backup_folder_versions GROUP BY name)",arrayOf(acknowledged))
            sql.execSQL("DELETE FROM backup_events WHERE sequence<=? AND sequence NOT IN (SELECT sequence FROM backup_item_versions UNION SELECT sequence FROM backup_folder_versions)",arrayOf(acknowledged))
            sql.setTransactionSuccessful()
        } finally { sql.endTransaction() }
    }
}
