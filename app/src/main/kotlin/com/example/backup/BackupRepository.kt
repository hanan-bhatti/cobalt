package com.example.backup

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
        private const val SMALL_CHUNK = 1024 * 1024
        private const val LARGE_FILE = 8 * 1024 * 1024L
        const val MAX_MANIFEST = 16 * 1024 * 1024
        private val gear = LongArray(256) { n -> java.nio.ByteBuffer.wrap(MessageDigest.getInstance("SHA-256").digest(byteArrayOf(n.toByte(), 1))).long }
        fun validDigest(value: String) = value.length == 64 && value.all { it in '0'..'9' || it in 'a'..'f' }
    }
    private val objects by lazy { storage.list("objects").filterNot { it.directory }.map { it.name }.toMutableSet() }
    // A run-scoped verification receipt, never a cross-run substitute for reading storage.
    private val verifiedPayloads = HashSet<BackupPayload>()
    // The unchanged shortcut needs no chunk receipts, decryption, or object listing.
    private val verifiedBlobs by lazy { HashSet<BackupBlob>().apply {
        if (cacheVerifiedPayloads) addAll(loadVerifiedBlobs().take(100_000))
    } }
    private fun verified(payload: BackupPayload) { if (cacheVerifiedPayloads && verifiedPayloads.size < 100_000) verifiedPayloads.add(payload) }
    val warnings=ArrayList<String>()
    internal var verifiedContent: (Long) -> Unit = {}
    internal var restoredContent: (Long) -> Unit = {}
    private fun digestHex(digest: ByteArray) = BackupCrypto.hex(digest)
    private class ChunkBuffer : java.io.ByteArrayOutputStream(65536) { val data: ByteArray get() = buf }
    private fun compressed(data: ByteArray, length: Int): ByteArray? {
        fun pack(length: Int): ByteArray {
            val deflater = Deflater(Deflater.BEST_SPEED)
            return try { java.io.ByteArrayOutputStream().also { out ->
                DeflaterOutputStream(out, deflater, 8192).use { it.write(data, 0, length) }
            }.toByteArray() } finally { deflater.end() }
        }
        // Already compressed media should not spend CPU deflating a gigabyte again.
        val sample = minOf(length, 32 * 1024)
        val probe = pack(sample)
        if (length > sample && probe.size >= sample * 0.98) return null
        val result = if (length == sample) probe else pack(length)
        return result.takeIf { it.size + 32 < length }
    }
    fun upload(input: InputStream, expectedHash: String? = null, expectedBytes: Long? = null): BackupPayload {
        val digest = MessageDigest.getInstance("SHA-256"); val references = ArrayList<BackupBlob>(); var total = 0L
        val buffer = ByteArray(65536); var rolling = 0L; val chunk = ChunkBuffer()
        var largeChunks = (expectedBytes ?: 0) >= LARGE_FILE
        fun flush() {
            if(chunk.size()==0) return
            cancelled(); val length = chunk.size(); val data=chunk.data
            val hash=BackupCrypto.sha(data, length)
            val compressed=compressed(data, length)
            val packed=compressed != null
            val id=BackupCrypto.identity(key,"$hash:${if(packed)1 else 0}".toByteArray(Charsets.US_ASCII));val path="objects/$id"
            val reference=BackupBlob(id,hash,length,packed)
            var valid=false
            if(id in objects) {
                try { if (!cacheVerifiedPayloads || reference !in verifiedBlobs) readBlob(reference); valid=true }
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
            verifiedContent(length.toLong())
            chunk.reset()
        }
        while(true) {
            cancelled(); val n=input.read(buffer); if(n<0)break; if(n==0)continue
            digest.update(buffer,0,n); total=Math.addExact(total,n.toLong())
            // Large attachments amortize SAF operations and cloud round trips. Small notes keep
            // their existing content-defined boundaries; unknown-length streams adapt after 8 MiB.
            val switchAt = if (!largeChunks && total >= LARGE_FILE) (LARGE_FILE - (total - n) - 1).toInt() else -1
            var minimum = if (largeChunks) 512 * 1024 else 65536
            var mask = if (largeChunks) 0x1fffffL else 0x3ffffL
            var maximum = if (largeChunks) MAX_CHUNK else SMALL_CHUNK
            var start = 0
            var length = chunk.size()
            for(i in 0 until n) {
                if (i == switchAt) { largeChunks = true; minimum = 512 * 1024; mask = 0x1fffffL; maximum = MAX_CHUNK }
                rolling=(rolling shl 1)+gear[buffer[i].toInt() and 255]
                length++
                if(length>=minimum && ((rolling and mask)==0L || length>=maximum)) {
                    chunk.write(buffer, start, i - start + 1)
                    flush(); rolling = 0; start = i + 1; length = 0
                }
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
    fun exists(payload: BackupPayload): Boolean = payload.chunks.all { it.id in objects }
    private fun validateBlob(blob: BackupBlob) {
        require(validDigest(blob.id) && validDigest(blob.sha256) && blob.bytes in 1..MAX_CHUNK)
        require(BackupCrypto.identity(key,"${blob.sha256}:${if(blob.packed)1 else 0}".toByteArray(Charsets.US_ASCII))==blob.id)
    }
    fun readBlob(blob: BackupBlob): ByteArray {
        cancelled(); validateBlob(blob)
        val path="objects/${blob.id}"; val plain=BackupCrypto.open(key,"$repositoryId:$path",storage.read(path,MAX_CHUNK+65536))
        require(plain.isNotEmpty() && plain[0]==(if(blob.packed)1 else 0).toByte())
        val data=if(blob.packed) InflaterInputStream(java.io.ByteArrayInputStream(plain, 1, plain.size - 1)).use {
            it.readLimited(blob.bytes, blob.bytes.toLong())
        } else plain.copyOfRange(1,plain.size)
        require(data.size==blob.bytes && BackupCrypto.sha(data)==blob.sha256) { "A backup file failed its integrity check. Try another saved backup." }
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
        if (!cacheVerifiedPayloads) { verify(record); return }
        allPayloads(record).forEach { payload ->
            cancelled()
            require(payload.bytes >= 0 && validDigest(payload.sha256) && payload.chunks.size <= 100000)
            require(payload.chunks.sumOf { it.bytes.toLong() } == payload.bytes)
            payload.chunks.forEach { blob ->
                require(blob.bytes in 1..MAX_CHUNK && validDigest(blob.id) && validDigest(blob.sha256))
                require(BackupCrypto.identity(key, "${blob.sha256}:${if (blob.packed) 1 else 0}".toByteArray(Charsets.US_ASCII)) == blob.id)
                if (blob.id !in objects) throw BackupStorageException("missing", "A saved file is missing. It will be copied again.")
                if (verifiedBlobs.size < 100_000) verifiedBlobs.add(blob)
            }
            verified(payload)
        }
    }
    private fun verifyPayload(payload: BackupPayload) {
        cancelled()
        if (cacheVerifiedPayloads && payload in verifiedPayloads) return
        restore(payload, discardOutput)
        verified(payload)
    }
    fun allPayloads(record: BackupRecord): List<BackupPayload> = listOfNotNull(record.body)+record.assets.values+record.history.map { it.body }
    fun writeRecord(device: String, policy: Long, record: BackupRecord) {
        val identity=BackupCrypto.identity(key,moshi.adapter(BackupRecord::class.java).toJson(record).toByteArray())
        val path="devices/$device/recovery/${record.sequence}-$policy-$identity.bin"
        if(storage.exists(path)) {
            try {require(readRecord(path)==record);return}
            catch(failure:java.security.GeneralSecurityException){storage.delete(path)}
            catch(failure:IllegalArgumentException){storage.delete(path)}
            catch(failure:com.squareup.moshi.JsonDataException){storage.delete(path)}
        }
        writePrivate(path,moshi.adapter(BackupRecord::class.java).toJson(record).toByteArray())
        require(readRecord(path)==record)
    }
    fun readRecord(path: String): BackupRecord = requireNotNull(moshi.adapter(BackupRecord::class.java).fromJson(readPrivate(path).toString(Charsets.UTF_8)))
    fun verifyAll(records: List<BackupRecord>, progress: (Int, Int) -> Unit = { _, _ -> }) {
        val payloads = records.flatMap(::allPayloads).distinct()
        progress(0, payloads.size)
        payloads.forEachIndexed { index, payload -> verifyPayload(payload); progress(index + 1, payloads.size) }
    }
    fun writeCheckpoint(checkpoint: BackupCheckpoint, verifyPayloads: Boolean = true): String {
        require(checkpoint.repositoryId==repositoryId && checkpoint.version in 1..3 && checkpoint.records.size<=50000)
        if (verifyPayloads) verifyAll(checkpoint.records)
        val name="${checkpoint.created}-${java.util.UUID.randomUUID()}.bin"
        val path="devices/${checkpoint.deviceId}/checkpoints/$name"
        writePrivate(path,moshi.adapter(BackupCheckpoint::class.java).toJson(checkpoint).toByteArray())
        require(readCheckpoint(path)==checkpoint)
        return name
    }
    fun readCheckpoint(path: String): BackupCheckpoint {
        val result=requireNotNull(moshi.adapter(BackupCheckpoint::class.java).fromJson(readPrivate(path).toString(Charsets.UTF_8)))
        require(result.version in 1..3 && result.repositoryId==repositoryId && result.records.size<=50000 && result.folders.size<=50000)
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
        return storage.list(directory).filter { !it.directory && it.name.endsWith(".bin") && it.name.split('-').getOrNull(1)==checkpoint.policyVersion.toString() &&
            (sequences == null || it.name.substringBefore('-').toLongOrNull() in sequences) }.mapNotNull { entry->
                try {readRecord("$directory/${entry.name}").also { if (verifyPayloads) verify(it) }}catch(failure:Exception){if(!isBackupCorruption(failure))throw failure;warnings.add("A damaged or incomplete recent recovery copy was skipped.");null}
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
    fun writePrivate(path: String, data: ByteArray) {
        require(data.size <= MAX_MANIFEST); cancelled()
        val compressed = java.io.ByteArrayOutputStream().also { output -> DeflaterOutputStream(output).use { it.write(data) } }.toByteArray()
        val encoded = if (compressed.size + 32 < data.size) byteArrayOf(67, 66, 80, 1) + compressed else data
        storage.write(path, BackupCrypto.seal(key, "$repositoryId:$path", encoded)); readPrivate(path)
    }
    fun readPrivate(path: String): ByteArray {
        cancelled()
        val data = BackupCrypto.open(key, "$repositoryId:$path", storage.read(path, MAX_MANIFEST + 64))
        val plain = if (data.size >= 4 && data.copyOfRange(0, 4).contentEquals(byteArrayOf(67, 66, 80, 1)))
            InflaterInputStream(data.inputStream().also { it.skip(4) }).use { it.readLimited(MAX_MANIFEST) } else data
        require(plain.size <= MAX_MANIFEST)
        return plain
    }
    fun size(): Long = storage.list("objects").sumOf { it.bytes } + storage.list("devices").filter { it.directory }.sumOf { device ->
        storage.list("devices/${device.name}/checkpoints").sumOf { it.bytes }+storage.list("devices/${device.name}/recovery").sumOf { it.bytes } }
    fun prune(device: String, boundary: Long) {
        val own=checkpoints(device)
        check(warnings.isEmpty()) { "Some backups could not be read. Cleanup was paused to preserve recovery copies." }
        // Read every branch and recovery record before any destructive cleanup.
        val all=checkpoints()
        val recoveries=storage.list("devices").filter {it.directory && it.name.matches(Regex("[a-f0-9-]{36}"))}.flatMap {owner->
            val dir="devices/${owner.name}/recovery"
            storage.list(dir).filterNot {it.directory}.map {"$dir/${it.name}" to readRecord("$dir/${it.name}")}
        }
        check(warnings.isEmpty()) {"Some backups could not be read. Cleanup was paused."}
        val retained = own.filter { it.second.complete }.take(2) + own.filter { !it.second.complete }.take(1)
        val obsolete = own.filterNot { it in retained }
        retained.forEach {it.second.records.forEach(::verify)}
        obsolete.forEach { storage.delete(it.first) }
        val directory="devices/$device/recovery"
        storage.list(directory).filterNot { it.directory }.forEach { file ->
            val path="$directory/${file.name}"; val record=readRecord(path)
            if(record.sequence<=boundary)storage.delete(path)
        }
        // Global collection includes every device branch and every still-pending recovery record.
        val referenced=HashSet<String>()
        fun retain(record:BackupRecord){ allPayloads(record).forEach { payload -> payload.chunks.forEach { referenced.add(it.id) } } }
        all.filterNot {it.first in obsolete.map {old->old.first}}.forEach { (_,checkpoint)->checkpoint.records.forEach(::retain) }
        recoveries.filterNot {it.first.startsWith("devices/$device/recovery/") && it.second.sequence<=boundary}.forEach {retain(it.second)}
        if(all.any {it.second.deviceId!=device})return // Shared folders retain objects until a coordinated collector is available.
        val cutoff=System.currentTimeMillis()-48*60*60*1000L
        storage.list("objects").filter { !it.directory && validDigest(it.name) && it.name !in referenced && it.modified in 1..cutoff }.take(256).forEach { cancelled();storage.delete("objects/${it.name}") }
        for (path in listOf("", "objects", "devices/$device/checkpoints", "devices/$device/recovery", "devices/$device/state")) {
            cancelled(); storage.cleanupPending(path, cutoff)
        }
    }
}
