package com.hanan_bhatti.cobalt.backup

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.hanan_bhatti.cobalt.data.local.AppDatabase
import kotlinx.coroutines.CancellationException
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.UUID
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class)
class BackupChunkReceiptsTest {
    @Test fun interruptedUploadReusesAuthenticatedReadBackChunksWithoutDownloadingThemAgain() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        val directory = java.nio.file.Files.createTempDirectory("verified-chunks-").toFile()
        val key = BackupCrypto.key(); val id = UUID.randomUUID().toString()
        val source = Random(201).nextBytes(3 * 1024 * 1024)
        val actual = FileBackupStorage(directory)
        var written = 0
        val fault = object : BackupStorage by actual {
            override fun write(path: String, data: ByteArray) {
                if (path.startsWith("objects/") && ++written == 4) throw CancellationException("Interrupted inside one file")
                actual.write(path, data)
            }
        }
        try {
            val receipts = BackupChunkReceipts(database, id, "destination", key, batchSize = 1)
            assertTrue(runCatching { BackupRepository(fault, id, key, cacheVerifiedPayloads = true,
                verifiedChunk = receipts::remember).upload(source.inputStream()) }.exceptionOrNull() is CancellationException)
            val durable = BackupChunkReceipts(database, id, "destination", key).load()
            assertEquals(3, durable.size)
            assertTrue(BackupChunkReceipts(database, id, "other-destination", key).load().isEmpty())
            assertTrue(BackupChunkReceipts(database, id, "destination", BackupCrypto.key()).load().isEmpty())
            val readIds = mutableSetOf<String>()
            val resumed = object : BackupStorage by actual {
                override fun read(path: String, limit: Int): ByteArray { readIds.add(path.substringAfterLast('/')); return actual.read(path, limit) }
            }
            val payload = BackupRepository(resumed, id, key, cacheVerifiedPayloads = true,
                previousVerifiedBlobs = durable, verifiedChunk = receipts::remember).upload(source.inputStream())
            assertTrue(readIds.intersect(durable.map { it.id }.toSet()).isEmpty())
            assertEquals(BackupCrypto.sha(source), payload.sha256)
            database.openHelper.writableDatabase.execSQL("UPDATE backup_verified_chunks SET proof='tampered'")
            assertTrue(receipts.load().isEmpty())
            val damaged = java.io.File(directory, "objects/${payload.chunks.first().id}")
            damaged.writeBytes(damaged.readBytes().also { it[it.lastIndex] = (it.last() + 1).toByte() })
            assertTrue(runCatching { BackupRepository(actual, id, key).restore(payload, BackupRepository.discardOutput) }.isFailure)
        } finally { database.close(); directory.deleteRecursively(); key.fill(0) }
    }

    @Test fun processLossBeforeReceiptBatchCommitRechecksButNeverRewritesCompletedObjects() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        val directory = java.nio.file.Files.createTempDirectory("uncommitted-receipts-").toFile()
        val key = BackupCrypto.key(); val id = UUID.randomUUID().toString()
        val source = Random(202).nextBytes(3 * 1024 * 1024)
        val actual = FileBackupStorage(directory)
        val completed = mutableSetOf<String>()
        val interrupted = object : BackupStorage by actual {
            override fun write(path: String, data: ByteArray) {
                if (completed.size == 3) throw CancellationException("Process lost before cache commit")
                actual.write(path, data); completed.add(path)
            }
        }
        try {
            val abandoned = BackupChunkReceipts(database, id, "destination", key, batchSize = 4)
            assertTrue(runCatching { BackupRepository(interrupted, id, key, cacheVerifiedPayloads = true,
                verifiedChunk = abandoned::remember).upload(source.inputStream()) }.exceptionOrNull() is CancellationException)
            val receipts = BackupChunkReceipts(database, id, "destination", key)
            assertTrue(receipts.load().isEmpty())
            val read = mutableSetOf<String>(); val rewritten = mutableSetOf<String>()
            val resumed = object : BackupStorage by actual {
                override fun read(path: String, limit: Int): ByteArray { read.add(path); return actual.read(path, limit) }
                override fun write(path: String, data: ByteArray) { rewritten.add(path); actual.write(path, data) }
            }
            val payload = BackupRepository(resumed, id, key, cacheVerifiedPayloads = true,
                loadVerifiedBlobs = receipts::load, verifiedChunk = receipts::remember).upload(source.inputStream())
            receipts.flush()
            assertTrue(read.containsAll(completed))
            assertTrue(rewritten.intersect(completed).isEmpty())
            assertEquals(BackupCrypto.sha(source), payload.sha256)
            assertEquals(payload.chunks.toSet(), receipts.load())
        } finally { database.close(); directory.deleteRecursively(); key.fill(0) }
    }

    @Test fun failedReceiptBatchRollsBackTogetherAndCanBeRetried() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        val key = BackupCrypto.key(); val id = UUID.randomUUID().toString()
        fun blob(index: Int): BackupBlob {
            val hash = BackupCrypto.sha("verified-$index".toByteArray())
            return BackupBlob(BackupCrypto.identity(key, "$hash:0".toByteArray()), hash, 10)
        }
        val blobs = (1..3).map(::blob)
        try {
            val receipts = BackupChunkReceipts(database, id, "destination", key)
            blobs.forEach(receipts::remember)
            assertTrue(receipts.load().isEmpty())
            val sql = database.openHelper.writableDatabase
            sql.execSQL("CREATE TEMP TRIGGER reject_receipt BEFORE INSERT ON backup_verified_chunks WHEN NEW.id='${blobs[1].id}' BEGIN SELECT RAISE(ABORT, 'injected cache failure'); END")
            assertTrue(runCatching { receipts.flush() }.isFailure)
            assertTrue(receipts.load().isEmpty())
            sql.execSQL("DROP TRIGGER reject_receipt")
            receipts.flush()
            assertEquals(blobs.toSet(), receipts.load())
            receipts.flush()
            assertEquals(blobs.toSet(), receipts.load())
        } finally { database.close(); key.fill(0) }
    }
}
