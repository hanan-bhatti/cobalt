package com.example.backup

import com.example.R
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.zip.DeflaterOutputStream
import java.util.zip.Deflater
import java.util.zip.InflaterInputStream

/** Bounded content-defined chunks, encrypted immutable objects and append-only checkpoint publication. */
class BackupRepository(val storage: BackupStorage, val repositoryId: String, private val key: ByteArray,
    private val cancelled: () -> Unit = {}, private val cacheVerifiedPayloads: Boolean = false,
    private val previousVerifiedBlobs: Set<BackupBlob> = emptySet(), private val verifiedChunk: (BackupBlob) -> Unit = {},
    private val loadVerifiedBlobs: () -> Set<BackupBlob> = { previousVerifiedBlobs },
    private val copied: (Long) -> Unit = {}) {
    companion object {
        val moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
        val discardOutput=object:OutputStream(){override fun write(b:Int){};override fun write(b:ByteArray,off:Int,len:Int){}}
        const val MAX_CHUNK = 4 * 1024 * 1024
        private const val MAX_PACK = 4 * 1024 * 1024
        private const val PACKED_CHUNK = 256 * 1024
        private const val SMALL_CHUNK = 1024 * 1024
        private const val LARGE_FILE = 8 * 1024 * 1024L
        const val MAX_MANIFEST = 16 * 1024 * 1024
        private val gear = LongArray(256) { n -> java.nio.ByteBuffer.wrap(MessageDigest.getInstance("SHA-256").digest(byteArrayOf(n.toByte(), 1))).long }
        fun validDigest(value: String) = value.length == 64 && value.all { it in '0'..'9' || it in 'a'..'f' }
    }
    private val objects by lazy { storage.list("objects").filterNot { it.directory }.map { it.name }.toMutableSet() }
    // A run-scoped verification receipt, never a cross-run substitute for reading storage.
    private val verifiedPayloads = HashSet<BackupPayload>()
    private val reusablePayloads = HashMap<String, BackupPayload>()
    private val treeReferences = HashMap<String, BackupBlob>()
    private val packs by lazy { storage.list("packs").filterNot { it.directory }.mapTo(HashSet()) { it.name } }
    private val checkedBlobs = HashSet<BackupBlob>()
    private var reuseRunVerification = false
    // The unchanged shortcut needs no chunk receipts, decryption, or object listing.
    private val verifiedBlobs by lazy { HashSet<BackupBlob>().apply {
        if (cacheVerifiedPayloads) addAll(loadVerifiedBlobs().take(100_000))
    } }
    private fun verified(payload: BackupPayload) {
        if ((cacheVerifiedPayloads || reuseRunVerification) && verifiedPayloads.size < 100_000) verifiedPayloads.add(payload)
        if (reusablePayloads.size < 100_000) reusablePayloads[payload.sha256] = payload
    }

    internal fun rememberPayloads(records: List<BackupRecord>) {
        records.forEach { record ->
            allPayloads(record).forEach { payload ->
                if (reusablePayloads.size < 100_000) reusablePayloads[payload.sha256] = payload
                if (payload.treePieces.size == payload.chunks.size) {
                    payload.treePieces.forEachIndexed { index, identity ->
                        if (validDigest(identity) && treeReferences.size < 100_000)
                            treeReferences[identity] = payload.chunks[index]
                    }
                }
            }
        }
    }

    internal fun reusePayload(hash: String?, bytes: Long? = null): BackupPayload? {
        val payload = reusablePayloads[hash] ?: return null
        if (bytes != null && payload.bytes != bytes) return null
        try {
            reuseVerifiedPayload(payload)
        } catch (failure: Exception) {
            if (!isBackupCorruption(failure)) throw failure
            reusablePayloads.remove(hash)
            return null
        }
        sourceRead(payload.bytes)
        return payload
    }
    val warnings=ArrayList<String>()
    internal var sourceRead: (Long) -> Unit = {}
    /** Bytes consumed by the uploader. SQLite may load a larger backing chunk for a split piece. */
    internal var sourceBytesRead = 0L
        private set
    internal var restoredContent: (Long) -> Unit = {}
    private fun digestHex(digest: ByteArray) = BackupCrypto.hex(digest)
    private class ChunkBuffer : java.io.ByteArrayOutputStream(65536) { val data: ByteArray get() = buf }
    private fun compressed(data: ByteArray, length: Int, force: Boolean = false): ByteArray? {
        fun pack(length: Int): ByteArray {
            val deflater = Deflater(Deflater.BEST_SPEED)
            return try { java.io.ByteArrayOutputStream().also { out ->
                DeflaterOutputStream(out, deflater, 8192).use { it.write(data, 0, length) }
            }.toByteArray() } finally { deflater.end() }
        }
        if (force) return pack(length)
        // Already compressed media should not spend CPU deflating a gigabyte again.
        val sample = minOf(length, 32 * 1024)
        val probe = pack(sample)
        if (length > sample && probe.size >= sample * 0.98) return null
        val result = if (length == sample) probe else pack(length)
        return result.takeIf { it.size + 32 < length }
    }
    // Only the engine buffers entries. Reads, integrity checks and standalone writes stay immediate.
    internal var batching = false
    private val packLimit = if (storage is WebDavBackupStorage) MAX_PACK else 1024 * 1024
    private val batchLimit = if (storage is WebDavBackupStorage) 256 else 64
    private val smallData = java.io.ByteArrayOutputStream()
    private var packId = java.util.UUID.randomUUID().toString()
    private val smallRefs = HashMap<String, BackupBlob>()
    private val receipts = ArrayList<BackupRecord>()
    private var receiptBytes = 0
    private var lastPack: Pair<String, ByteArray>? = null
    private var checking = false
    private val checkData = LinkedHashMap<String, ByteArray>(16, 0.75f, true)
    private var checkBytes = 0

    private fun rememberCheckData(path: String, data: ByteArray) {
        if (!checking) return
        checkData.remove(path)?.let { checkBytes -= it.size }
        while (checkData.isNotEmpty() && checkBytes + data.size > 8 * 1024 * 1024) {
            val oldest = checkData.entries.iterator()
            checkBytes -= oldest.next().value.size
            oldest.remove()
        }
        checkData[path] = data
        checkBytes += data.size
    }

    internal fun beginBackupRun() {
        reuseRunVerification = true
        sourceBytesRead = 0L
        verifiedPayloads.clear()
        checkedBlobs.clear()
        reusablePayloads.clear()
        treeReferences.clear()
        smallRefs.clear()
        smallData.reset()
        receipts.clear()
        receiptBytes = 0
        lastPack = null
        packId = java.util.UUID.randomUUID().toString()
    }

    private fun flushData() {
        if (smallData.size() == 0) return
        val bytes = smallData.toByteArray()
        val path = "packs/$packId"
        val stored = writePrivate(path, bytes, countContent = true)
        lastPack = packId to stored
        smallData.reset()
        packId = java.util.UUID.randomUUID().toString()
    }

    private fun loadPack(id: String): ByteArray {
        require(java.util.UUID.fromString(id).toString() == id)
        val path = "packs/$id"
        checkData[path]?.let { return it }
        return readPrivate(path).also {
            require(it.size <= MAX_PACK)
            rememberCheckData(path, it)
        }
    }

    private val recordAdapter = moshi.adapter(BackupRecord::class.java)
    private val batchAdapter = moshi.adapter<List<BackupRecord>>(
        com.squareup.moshi.Types.newParameterizedType(List::class.java, BackupRecord::class.java))

    internal fun flushRecords(device: String, policy: Long) {
        flushData()
        if (receipts.isEmpty()) return
        val first = receipts.minOf { it.sequence }
        val last = receipts.maxOf { it.sequence }
        val path = "devices/$device/recovery/batch-$policy-$first-$last-" + java.util.UUID.randomUUID() + ".bin"
        val bytes = writePrivate(path, batchAdapter.toJson(receipts).toByteArray())
        require(batchAdapter.fromJson(bytes.toString(Charsets.UTF_8)) == receipts)
        receipts.clear()
        receiptBytes = 0
    }

    private fun recordsAt(path: String): List<BackupRecord> =
        if (path.substringAfterLast('/').startsWith("batch-")) {
            requireNotNull(batchAdapter.fromJson(readPrivate(path).toString(Charsets.UTF_8))).also { require(it.size in 1..256) }
        } else listOf(readRecord(path))

    internal fun uploadTree(tree: com.example.notes.SharedNoteTree, root: com.example.notes.SharedNoteTree.Root,
        part: String): BackupPayload {
        fun <T> source(action: () -> T): T = try { action() }
            catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
            catch (failure: Exception) {
                throw BackupSourceException(if (part == "history") "history_missing" else "body_missing", part, failure)
            }
        source { require(validDigest(root.hash) && root.bytes >= 0) }
        val iterator = tree.backupPieces(root).iterator()
        val references = ArrayList<BackupBlob>()
        val identities = ArrayList<String>()
        val digest = MessageDigest.getInstance("SHA-256")
        var reused = false
        var bytes = 0L
        while (source { iterator.hasNext() }) {
            cancelled()
            val piece = source { iterator.next() }
            val identity = BackupCrypto.hex(piece.identity)
            val previous = treeReferences[identity]?.takeIf { it.bytes == piece.bytes }
            val reusable = previous?.let { blob ->
                try {
                    reuseVerifiedPayload(BackupPayload(listOf(blob), blob.bytes.toLong(), blob.sha256))
                    blob
                } catch (failure: Exception) {
                    if (!isBackupCorruption(failure)) throw failure
                    treeReferences.remove(identity)
                    null
                }
            }
            val blob = if (reusable != null) {
                reused = true
                sourceRead(piece.bytes.toLong())
                reusable
            } else {
                val data = source { piece.read() }
                digest.update(data)
                // Tree pieces are bounded by 64 KiB, so each upload produces one logical blob.
                upload(data.inputStream(), expectedBytes = data.size.toLong()).chunks.single()
            }
            references.add(blob)
            identities.add(identity)
            if (treeReferences.size < 100_000) treeReferences[identity] = blob
            bytes = Math.addExact(bytes, piece.bytes.toLong())
            source { require(bytes <= root.bytes && references.size <= 100000) }
        }
        source {
            require(bytes == root.bytes)
            if (!reused) require(digestHex(digest.digest()) == root.hash) { "Note tree content checksum mismatch" }
        }
        // The immutable source root supplies the complete-generation hash. Restore and Check
        // independently reconstruct and hash the complete content, including reused pieces.
        return BackupPayload(references, bytes, root.hash, identities).also(::verified)
    }

    fun upload(input: InputStream, expectedHash: String? = null, expectedBytes: Long? = null): BackupPayload {
        val digest = MessageDigest.getInstance("SHA-256"); val references = ArrayList<BackupBlob>(); var total = 0L
        val buffer = ByteArray(65536); var rolling = 0L; val chunk = ChunkBuffer()
        var largeChunks = (expectedBytes ?: 0) >= LARGE_FILE
        fun flush() {
            if(chunk.size()==0) return
            cancelled(); val length = chunk.size(); val data=chunk.data
            val hash=BackupCrypto.sha(data, length)
            if (batching && length <= PACKED_CHUNK) {
                val existing = smallRefs[hash]
                val ref = existing ?: run {
                    if (smallData.size() + length > packLimit) flushData()
                    val id = BackupCrypto.identity(key, "$hash:0".toByteArray(Charsets.US_ASCII))
                    BackupBlob(id, hash, length, false, packId, smallData.size()).also {
                        smallData.write(data, 0, length)
                        if (smallRefs.size < 100_000) smallRefs[hash] = it
                    }
                }
                references.add(ref)
                chunk.reset()
                return
            }
            // A verified immutable chunk already has a usable encoding. Skip deflation on repeat edits.
            run {
                for (packed in listOf(false, true)) {
                    val id = BackupCrypto.identity(key, "$hash:${if (packed) 1 else 0}".toByteArray(Charsets.US_ASCII))
                    val ref = BackupBlob(id, hash, length, packed)
                    if (id in objects && (reuseRunVerification && ref in checkedBlobs || cacheVerifiedPayloads && ref in verifiedBlobs)) {
                        references.add(ref)
                        chunk.reset()
                        return
                    }
                }
            }
            val compressed=compressed(data, length)
            val packed=compressed != null
            val id=BackupCrypto.identity(key,"$hash:${if(packed)1 else 0}".toByteArray(Charsets.US_ASCII));val path="objects/$id"
            val reference=BackupBlob(id,hash,length,packed)
            var valid=false
            if(id in objects) {
                try { if ((!reuseRunVerification || reference !in checkedBlobs) && (!cacheVerifiedPayloads || reference !in verifiedBlobs)) readBlob(reference); valid=true }
                catch(failure:java.security.GeneralSecurityException){storage.delete(path)}
                catch(failure:IllegalArgumentException){storage.delete(path)}
                catch(failure:java.util.zip.ZipException){storage.delete(path)}
                catch(failure:BackupStorageException){ if (failure.code != "missing") throw failure }
            }
            if(!valid) {
                val encrypted=BackupCrypto.sealChunk(key,"$repositoryId:$path",if(packed) 1 else 0,
                    compressed ?: data, compressed?.size ?: length)
                var written = false
                try { storage.write(path, encrypted); written = true }
                catch (failure: BackupStorageException) { if (failure.code != "exists") throw failure }
                // Another device can win the conditional PUT. Its immutable object must authenticate too.
                readBlob(reference)
                if (written) copied(encrypted.size.toLong())
            }
            objects.add(id)
            references.add(reference)
            chunk.reset()
        }
        while(true) {
            cancelled(); val n=input.read(buffer); if(n<0)break; if(n==0)continue
            sourceBytesRead = Math.addExact(sourceBytesRead, n.toLong())
            sourceRead(n.toLong())
            digest.update(buffer,0,n); total=Math.addExact(total,n.toLong())
            // Large attachments amortize SAF operations and cloud round trips. Small notes keep
            // their existing content-defined boundaries; unknown-length streams adapt after 8 MiB.
            val switchAt = if (!largeChunks && total >= LARGE_FILE) (LARGE_FILE - (total - n) - 1).toInt() else -1
            var minimum = if (largeChunks) 512 * 1024 else 65536
            var mask = if (largeChunks) 0x1fffffL else 0x3ffffL
            var maximum = if (largeChunks) MAX_CHUNK else SMALL_CHUNK
            var start = 0
            var length = chunk.size()
            var i = 0
            while (i < n) {
                val skip = minOf(n - i, (minimum - 64 - length).coerceAtLeast(0),
                    if (switchAt >= i) switchAt - i else n - i)
                i += skip
                length += skip
                if (i == n) break
                if (i == switchAt) { largeChunks = true; minimum = 512 * 1024; mask = 0x1fffffL; maximum = MAX_CHUNK }
                rolling=(rolling shl 1)+gear[buffer[i].toInt() and 255]
                length++
                if(length>=minimum && ((rolling and mask)==0L || length>=maximum)) {
                    chunk.write(buffer, start, i - start + 1)
                    flush(); rolling = 0; start = i + 1; length = 0
                }
                i++
            }
            if (start < n) chunk.write(buffer, start, n - start)
            require(references.size<=100000) { "This attachment exceeds the supported size." }
        }
        flush(); val hash=digestHex(digest.digest())
        if (expectedHash != null && hash != expectedHash || expectedBytes != null && total != expectedBytes) {
            throw BackupSourceException("source_changed", if (expectedHash != null) "body" else "attachment")
        }
        return BackupPayload(references,total,hash).also(::verified)
    }
    fun exists(payload: BackupPayload): Boolean = payload.chunks.all { it.packId?.let { id -> storage.exists("packs/$id") } ?: (it.id in objects) }
    private fun validateBlob(blob: BackupBlob) {
        require(validDigest(blob.id) && validDigest(blob.sha256) && blob.bytes in 1..MAX_CHUNK)
        require(BackupCrypto.identity(key,"${blob.sha256}:${if(blob.packed)1 else 0}".toByteArray(Charsets.US_ASCII))==blob.id)
    }
    fun readBlob(blob: BackupBlob): ByteArray {
        cancelled(); validateBlob(blob)
        blob.packId?.let { id ->
            require(!blob.packed && blob.bytes <= PACKED_CHUNK && blob.offset >= 0)
            val data = if (batching && id == packId) smallData.toByteArray()
                else lastPack?.takeIf { it.first == id }?.second ?: loadPack(id).also { lastPack = id to it }
            require(blob.offset <= data.size - blob.bytes)
            return data.copyOfRange(blob.offset, blob.offset + blob.bytes).also { require(BackupCrypto.sha(it) == blob.sha256) }
        }
        val path = "objects/${blob.id}"
        checkData[path]?.let {
            require(it.size == blob.bytes)
            return it
        }
        val plain=BackupCrypto.open(key,"$repositoryId:$path",storage.read(path,MAX_CHUNK+65536))
        require(plain.isNotEmpty() && plain[0]==(if(blob.packed)1 else 0).toByte())
        val data=if(blob.packed) InflaterInputStream(java.io.ByteArrayInputStream(plain, 1, plain.size - 1)).use {
            it.readLimited(blob.bytes, blob.bytes.toLong())
        } else plain.copyOfRange(1,plain.size)
        require(data.size==blob.bytes && BackupCrypto.sha(data)==blob.sha256) { "A backup file failed its integrity check. Try another saved backup." }
        rememberCheckData(path, data)
        if (checkedBlobs.size < 100_000) checkedBlobs.add(blob)
        if (cacheVerifiedPayloads && blob !in verifiedBlobs) verifiedChunk(blob)
        if (cacheVerifiedPayloads && verifiedBlobs.size < 100_000) verifiedBlobs.add(blob)
        return data
    }
    fun restore(payload: BackupPayload, output: OutputStream) {
        require(payload.bytes>=0 && validDigest(payload.sha256) && payload.chunks.size<=100000)
        val digest=MessageDigest.getInstance("SHA-256"); var bytes=0L
        payload.chunks.forEach { blob -> val data=readBlob(blob); bytes=Math.addExact(bytes,data.size.toLong()); require(bytes<=payload.bytes); digest.update(data); output.write(data); restoredContent(data.size.toLong()) }
        require(bytes==payload.bytes && digestHex(digest.digest())==payload.sha256) { "The backup is incomplete. Try another saved backup." }
    }
    /** A private partial file is its own chunk receipt. Verify its prefix locally, then download only missing chunks. */
    internal fun restoreToFile(payload: BackupPayload, target: java.io.File) {
        require(payload.bytes >= 0 && validDigest(payload.sha256) && payload.chunks.size <= 100000)
        payload.chunks.forEach { cancelled(); validateBlob(it) }
        require(payload.chunks.sumOf { it.bytes.toLong() } == payload.bytes)
        if (target.isFile && target.length() == payload.bytes && target.inputStream().use { input ->
                val digest = MessageDigest.getInstance("SHA-256"); val buffer = ByteArray(65536)
                while (true) { cancelled(); val count = input.read(buffer); if (count < 0) break; digest.update(buffer, 0, count) }
                digestHex(digest.digest()) == payload.sha256
            }) { restoredContent(payload.bytes); return }
        val pending = java.io.File(target.parentFile, target.name + ".pending")
        val digest = MessageDigest.getInstance("SHA-256")
        var bytes = 0L
        java.io.RandomAccessFile(pending, "rw").use { output ->
            var reusable = true
            var synced = 0L
            for (blob in payload.chunks) {
                cancelled()
                val local = if (reusable && output.length() >= bytes + blob.bytes) ByteArray(blob.bytes).also {
                    output.seek(bytes); output.readFully(it)
                } else null
                val data = if (local != null && BackupCrypto.sha(local) == blob.sha256) local else {
                    reusable = false
                    output.setLength(bytes); output.seek(bytes)
                    readBlob(blob).also { output.write(it) }
                }
                bytes = Math.addExact(bytes, data.size.toLong()); digest.update(data)
                if (bytes - synced >= 8 * 1024 * 1024) { output.fd.sync(); synced = bytes }
                restoredContent(data.size.toLong())
            }
            output.setLength(bytes); output.fd.sync()
        }
        require(bytes == payload.bytes && digestHex(digest.digest()) == payload.sha256) { "The backup is incomplete. Try another saved backup." }
        if (target.exists()) check(target.delete())
        check(pending.renameTo(target)) { "Verified restore data could not be saved. Free storage and retry." }
    }
    fun verify(record: BackupRecord) {
        allPayloads(record).forEach(::verifyPayload)
    }
    /** Only authenticated, published checkpoints or durable read-back receipts qualify for reuse.
     * A backup checks new content; the explicit Check operation always uses a fresh repository. */
    internal fun reuseVerifiedRecord(record: BackupRecord) {
        allPayloads(record).forEach(::reuseVerifiedPayload)
    }

    private fun reuseVerifiedPayload(payload: BackupPayload) {
        if (!cacheVerifiedPayloads) { verifyPayload(payload); return }
        cancelled()
        if (payload in verifiedPayloads) return
        require(payload.bytes >= 0 && validDigest(payload.sha256) && payload.chunks.size <= 100000)
        require(payload.chunks.sumOf { it.bytes.toLong() } == payload.bytes)
        payload.chunks.forEach { blob ->
            validateBlob(blob)
            val pack = blob.packId
            if (pack != null) {
                require(java.util.UUID.fromString(pack).toString() == pack &&
                    !blob.packed && blob.bytes <= PACKED_CHUNK && blob.offset in 0..(MAX_PACK - blob.bytes))
                if (pack !in packs) throw BackupStorageException("missing", R.string.backup_storage_a_saved_pack_is_missing_it_will)
                if (batching && smallRefs.size < 100_000) smallRefs[blob.sha256] = blob
            } else {
                if (blob.id !in objects) throw BackupStorageException("missing", R.string.backup_storage_a_saved_file_is_missing_it_will)
                if (verifiedBlobs.size < 100_000) verifiedBlobs.add(blob)
            }
        }
        verified(payload)
    }

    private fun verifyPayload(payload: BackupPayload) {
        cancelled()
        if ((cacheVerifiedPayloads || reuseRunVerification) && payload in verifiedPayloads) return
        restore(payload, discardOutput)
        verified(payload)
    }
    fun allPayloads(record: BackupRecord): List<BackupPayload> = listOfNotNull(record.body)+record.assets.values+record.history.map { it.body }
    fun writeRecord(device: String, policy: Long, record: BackupRecord) {
        val json = recordAdapter.toJson(record).toByteArray()
        if (batching && json.size <= 256 * 1024) {
            if (receiptBytes + json.size > 256 * 1024) flushRecords(device, policy)
            receipts.add(record)
            receiptBytes += json.size
            if (receipts.size == batchLimit) flushRecords(device, policy)
            return
        }
        if (batching) flushRecords(device, policy)
        val identity = BackupCrypto.identity(key, json)
        val path="devices/$device/recovery/${record.sequence}-$policy-$identity.bin"
        val stored = try {
            writePrivate(path, json)
        } catch (failure: Exception) {
            if (!isBackupCorruption(failure)) throw failure
            storage.delete(path)
            writePrivate(path, json)
        }
        require(recordAdapter.fromJson(stored.toString(Charsets.UTF_8)) == record)
    }

    fun readRecord(path: String): BackupRecord = requireNotNull(moshi.adapter(BackupRecord::class.java).fromJson(readPrivate(path).toString(Charsets.UTF_8)))
    fun verifyAll(records: List<BackupRecord>, progress: (Int, Int) -> Unit = { _, _ -> }) {
        val payloads = records.flatMap(::allPayloads).distinct()
        checkData.clear()
        checkBytes = 0
        lastPack = null
        checking = true
        try {
            progress(0, payloads.size)
            payloads.forEachIndexed { index, payload ->
                verifyPayload(payload)
                progress(index + 1, payloads.size)
            }
        } finally {
            checking = false
            checkData.clear()
            checkBytes = 0
            lastPack = null
        }
    }
    fun writeCheckpoint(checkpoint: BackupCheckpoint, verifyPayloads: Boolean = true): String {
        require(checkpoint.repositoryId==repositoryId && checkpoint.version == 1 && checkpoint.records.size<=50000)
        if (verifyPayloads) verifyAll(checkpoint.records)
        val name="${checkpoint.created}-${java.util.UUID.randomUUID()}.bin"
        val path="devices/${checkpoint.deviceId}/checkpoints/$name"
        val stored = writePrivate(path, moshi.adapter(BackupCheckpoint::class.java).toJson(checkpoint).toByteArray())
        require(decodeCheckpoint(stored) == checkpoint)
        return name
    }
    fun readCheckpoint(path: String): BackupCheckpoint = decodeCheckpoint(readPrivate(path))
    private fun decodeCheckpoint(bytes: ByteArray): BackupCheckpoint {
        val result=requireNotNull(moshi.adapter(BackupCheckpoint::class.java).fromJson(bytes.toString(Charsets.UTF_8)))
        require(result.version == 1 && result.repositoryId==repositoryId && result.records.size<=50000 && result.folders.size<=50000)
        require(result.deviceId.matches(Regex("[a-f0-9-]{36}")) && result.boundary>=0 && result.created>0)
        require(result.kind in setOf("snapshot", "recovery") && result.selectedItems in 0..50000 && result.issues.size <= 100000)
        require(result.records.map { it.item.id }.distinct().size == result.records.size)
        require(!result.complete || result.issues.isEmpty() && result.records.none { it.issues.isNotEmpty() })
        result.records.forEach { record -> require(record.sequence>=0 && record.item.id.length<=200 && record.item.title.length<=65536 && record.item.folders.size<=1000 && record.history.size<=21) }
        return result
    }
    fun checkpoints(device: String? = null, verifyPayloads: Boolean = false, newestCompleteOnly: Boolean = false): List<Pair<String,BackupCheckpoint>> {
        val devices=if(device==null) storage.list("devices").filter { it.directory && it.name.matches(Regex("[a-f0-9-]{36}")) }.map { it.name } else listOf(device)
        val result=ArrayList<Pair<String,BackupCheckpoint>>()
        for(id in devices) {
            val entries=storage.list("devices/$id/checkpoints").filter { !it.directory && it.name.endsWith(".bin") }.sortedByDescending { it.name }
            // Keep errors visible: silently treating a damaged newest snapshot as current would mislead users.
            require(entries.size<=1000) {"This folder has too many saved backups. Cleanup needs a smaller backup folder."}
            for(entry in entries) {
                cancelled(); val path="devices/$id/checkpoints/${entry.name}"
                try {
                    val point = readCheckpoint(path); if (verifyPayloads) point.records.forEach(::verify); result.add(path to point)
                    if (newestCompleteOnly && point.complete) break
                }
                catch(failure:java.security.GeneralSecurityException){ warnings.add("A saved backup failed its integrity check. You can use an older backup.") }
                catch(failure:IllegalArgumentException){ warnings.add("An incomplete saved backup was skipped. You can use an older backup.") }
                catch(failure:com.squareup.moshi.JsonDataException){ warnings.add("An unsupported saved backup was skipped. You can use an older backup.") }
                catch(failure:com.squareup.moshi.JsonEncodingException){warnings.add("An incomplete saved backup was skipped. You can use an older backup.")}
                catch(failure:BackupStorageException){if(failure.code != "missing") throw failure; warnings.add("A saved backup has a missing file and was skipped. You can use an older backup.")}
                catch(failure:java.util.zip.ZipException){warnings.add("A damaged saved backup was skipped. You can use an older backup.")}
            }
        }
        return result.sortedByDescending { it.second.created }
    }
    fun recovery(checkpoint: BackupCheckpoint, verifyPayloads: Boolean = false, sequences: Set<Long>? = null): List<BackupRecord> {
        if (sequences?.isEmpty() == true) return emptyList()
        val directory="devices/${checkpoint.deviceId}/recovery"
        val wanted = sequences?.toSortedSet()
        return storage.list(directory).filter { entry ->
            val fields = entry.name.split('-', limit = 5)
            !entry.directory && entry.name.endsWith(".bin") && fields.getOrNull(1) == checkpoint.policyVersion.toString() &&
                (wanted == null || if (fields.first() == "batch") {
                    val first = fields.getOrNull(2)?.toLongOrNull()
                    val last = fields.getOrNull(3)?.toLongOrNull()
                    first != null && last != null && wanted.tailSet(first).firstOrNull()?.let { it <= last } == true
                } else fields.first().toLongOrNull()?.let(wanted::contains) == true)
        }.flatMap { entry ->
                try { recordsAt("$directory/${entry.name}").filter { sequences == null || it.sequence in sequences }
                    .onEach { if (verifyPayloads) verify(it) } }
                catch (failure: Exception) {
                    if (!isBackupCorruption(failure)) throw failure
                    warnings.add("A damaged or incomplete recent recovery copy was skipped.")
                    emptyList()
                }
            }
            .filter { !checkpoint.complete || it.sequence>checkpoint.boundary || it.draft }.groupBy { it.item.id }.values.map { records -> records.maxWith(compareBy<BackupRecord> {it.sequence}.thenBy {it.item.updatedAt}) }
    }
    fun recoveryCheckpoints(verifyPayloads: Boolean = true):List<BackupCheckpoint> = storage.list("devices").filter {it.directory && it.name.matches(Regex("[a-f0-9-]{36}"))}.mapNotNull {owner->
        val directory="devices/${owner.name}/state"
        val entries=storage.list(directory).filter {!it.directory && it.name.endsWith(".bin")}.sortedByDescending {it.name}
        var state:BackupCheckpoint?=null
        for(entry in entries) {
            try {state=readCheckpoint("$directory/${entry.name}");break}
            catch(failure:java.security.GeneralSecurityException){warnings.add("A recent recovery list failed its check. An older list will be tried.")}
            catch(failure:IllegalArgumentException){warnings.add("An incomplete recovery list was skipped.")}
            catch(failure:com.squareup.moshi.JsonDataException){warnings.add("An unsupported recovery list was skipped.")}
            catch(failure:com.squareup.moshi.JsonEncodingException){warnings.add("An incomplete recovery list was skipped.")}
        }
        val saved=state ?: return@mapNotNull null
        val records=recovery(saved, verifyPayloads).filter {!it.tombstone && saved.selection.includes(it.item) && (!it.draft || saved.selection.drafts)}
        if(records.isEmpty() && saved.preferences.isEmpty() && saved.folders.isEmpty())null else saved.copy(complete=false,kind="recovery",records=records)
    }
    fun recoveryState(checkpoint:BackupCheckpoint) {
        val path="devices/${checkpoint.deviceId}/state/${checkpoint.created}-${java.util.UUID.randomUUID()}.bin"
        writePrivate(path,moshi.adapter(BackupCheckpoint::class.java).toJson(checkpoint.copy(complete=false,boundary=0,records=emptyList())).toByteArray())
        // A complete state was read back; only now remove older state metadata.
        storage.list("devices/${checkpoint.deviceId}/state").filter { !it.directory }.sortedByDescending {it.name}.drop(2).forEach { storage.delete("devices/${checkpoint.deviceId}/state/${it.name}") }
    }
    fun writePrivate(path: String, data: ByteArray, countContent: Boolean = false): ByteArray {
        require(data.size <= MAX_MANIFEST); cancelled()
        val compressed = compressed(data, data.size, force = countContent)
        val encoded = if (compressed != null) byteArrayOf(67, 66, 80, 1) + compressed else data
        val sealed = BackupCrypto.seal(key, "$repositoryId:$path", encoded)
        var written = true
        try { storage.write(path, sealed) }
        catch (failure: BackupStorageException) {
            if (failure.code != "exists") throw failure
            written = false
        }
        return readPrivate(path).also {
            require(it.contentEquals(data))
            if (countContent && written) copied(sealed.size.toLong())
        }
    }
    fun readPrivate(path: String): ByteArray {
        cancelled()
        val data = BackupCrypto.open(key, "$repositoryId:$path", storage.read(path, MAX_MANIFEST + 64))
        val plain = if (data.size >= 4 && data.copyOfRange(0, 4).contentEquals(byteArrayOf(67, 66, 80, 1)))
            InflaterInputStream(data.inputStream().also { it.skip(4) }).use { it.readLimited(MAX_MANIFEST) } else data
        require(plain.size <= MAX_MANIFEST)
        return plain
    }
    fun size(): Long = storage.list("").filter { !it.directory }.sumOf { it.bytes } + storage.list("packs").sumOf { it.bytes } + storage.list("objects").sumOf { it.bytes } + storage.list("devices").filter { it.directory }.sumOf { device ->
        storage.list("devices/${device.name}/checkpoints").sumOf { it.bytes }+storage.list("devices/${device.name}/recovery").sumOf { it.bytes } +
            storage.list("devices/${device.name}/state").sumOf { it.bytes } }
    fun prune(device: String, boundary: Long) {
        val own=checkpoints(device)
        check(warnings.isEmpty()) { "Some backups could not be read. Cleanup was paused to preserve recovery copies." }
        // Read every branch and recovery record before any destructive cleanup.
        val all=checkpoints()
        val recoveries=storage.list("devices").filter {it.directory && it.name.matches(Regex("[a-f0-9-]{36}"))}.flatMap {owner->
            val dir="devices/${owner.name}/recovery"
            storage.list(dir).filterNot {it.directory}.map {"$dir/${it.name}" to recordsAt("$dir/${it.name}")}
        }
        check(warnings.isEmpty()) {"Some backups could not be read. Cleanup was paused."}
        val retained = own.filter { it.second.complete }.take(2) + own.filter { !it.second.complete }.take(1)
        val obsolete = own.filterNot { it in retained }
        retained.forEach {it.second.records.forEach(::verify)}
        obsolete.forEach { storage.delete(it.first) }
        val directory="devices/$device/recovery"
        val retired = recoveries.filter { (path, rows) ->
            path.startsWith("$directory/") && rows.all { it.sequence <= boundary }
        }.mapTo(HashSet()) { it.first }
        retired.forEach(storage::delete)
        // Global collection includes every device branch and every still-pending recovery record.
        val referenced=HashSet<String>()
        val retainedPacks = HashSet<String>()
        fun retain(record:BackupRecord){ allPayloads(record).forEach { payload -> payload.chunks.forEach { referenced.add(it.id); it.packId?.let(retainedPacks::add) } } }
        all.filterNot {it.first in obsolete.map {old->old.first}}.forEach { (_,checkpoint)->checkpoint.records.forEach(::retain) }
        recoveries.filterNot {it.first in retired}.forEach { it.second.forEach(::retain) }
        if(all.any {it.second.deviceId!=device})return // Shared folders retain objects until a coordinated collector is available.
        val cutoff=System.currentTimeMillis()-48*60*60*1000L
        storage.list("objects").filter { !it.directory && validDigest(it.name) && it.name !in referenced && it.modified in 1..cutoff }.take(256).forEach { cancelled();storage.delete("objects/${it.name}") }
        storage.list("packs").filter { !it.directory && it.name !in retainedPacks && runCatching { java.util.UUID.fromString(it.name).toString() == it.name }.getOrDefault(false) && it.modified in 1..cutoff }.take(256).forEach { cancelled(); storage.delete("packs/${it.name}") }
        for (path in listOf("", "packs", "objects", "devices/$device/checkpoints", "devices/$device/recovery", "devices/$device/state")) {
            cancelled(); storage.cleanupPending(path, cutoff)
        }
    }
}
