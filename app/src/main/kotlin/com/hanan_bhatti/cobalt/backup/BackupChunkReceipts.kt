package com.hanan_bhatti.cobalt.backup

import com.hanan_bhatti.cobalt.data.local.AppDatabase

/** Local authenticated receipts for read-back chunks, including a file interrupted before its item receipt. */
internal class BackupChunkReceipts(private val database: AppDatabase, private val repository: String,
    private val destination: String, private val key: ByteArray, private val batchSize: Int = 32) {
    private val sql get() = database.openHelper.writableDatabase
    private data class Receipt(val blob: BackupBlob, val proof: String)
    private val pending = LinkedHashMap<String, Receipt>()
    init {
        require(batchSize in 1..256)
        sql.execSQL("CREATE TABLE IF NOT EXISTS backup_verified_chunks (destination TEXT NOT NULL, id TEXT NOT NULL, hash TEXT NOT NULL, bytes INTEGER NOT NULL, packed INTEGER NOT NULL, proof TEXT NOT NULL, PRIMARY KEY(destination,id))")
    }
    private fun proof(blob: BackupBlob) = BackupCrypto.identity(key,
        "Cobalt-verified-chunk:$repository:$destination:${blob.id}:${blob.sha256}:${blob.bytes}:${blob.packed}".toByteArray())

    fun load(): Set<BackupBlob> = buildSet {
        sql.query("SELECT id,hash,bytes,packed,proof FROM backup_verified_chunks WHERE destination=? LIMIT 100000", arrayOf(destination)).use { cursor ->
            while (cursor.moveToNext()) {
                val blob = BackupBlob(cursor.getString(0), cursor.getString(1), cursor.getInt(2), cursor.getInt(3) == 1)
                if (BackupRepository.validDigest(blob.id) && BackupRepository.validDigest(blob.sha256) &&
                    blob.bytes in 1..BackupRepository.MAX_CHUNK && cursor.getString(4) == proof(blob)) add(blob)
            }
        }
    }

    fun remember(blob: BackupBlob) {
        // These are optional verification caches, not the backup's durable content or item records.
        // Losing an uncommitted batch only requires read-back on resume; it never requires rewriting
        // the synced, authenticated objects. Do not hold a database transaction across storage I/O.
        pending[blob.id] = Receipt(blob, proof(blob))
        if (pending.size >= batchSize) flush()
    }

    fun flush() {
        if (pending.isEmpty()) return
        val database = sql
        database.beginTransaction()
        try {
            database.compileStatement("INSERT OR REPLACE INTO backup_verified_chunks(destination,id,hash,bytes,packed,proof) VALUES(?,?,?,?,?,?)").use { insert ->
                for ((blob, proof) in pending.values) {
                    insert.bindString(1, destination); insert.bindString(2, blob.id)
                    insert.bindString(3, blob.sha256); insert.bindLong(4, blob.bytes.toLong())
                    insert.bindLong(5, if (blob.packed) 1L else 0L); insert.bindString(6, proof)
                    insert.executeInsert(); insert.clearBindings()
                }
            }
            database.setTransactionSuccessful()
        } finally { database.endTransaction() }
        pending.clear()
    }
}
