package com.hanan_bhatti.cobalt.backup

import android.app.Application
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.data.model.SavedItemType
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.ByteArrayOutputStream
import java.util.UUID
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[28],application=Application::class)
class BackupRepositoryTest {
    private fun fixture(onRead: (String) -> Unit = {}, run:(File,BackupRepository,String)->Unit) {
        val root=File(System.getProperty("java.io.tmpdir"),"backup-test-${UUID.randomUUID()}").also {it.mkdirs()}
        val actual = FileBackupStorage(root)
        val storage = object : BackupStorage by actual {
            override fun read(path: String, limit: Int): ByteArray { onRead(path); return actual.read(path, limit) }
        }
        val repo=BackupRepository(storage,UUID.randomUUID().toString(),BackupCrypto.key())
        try{run(root,repo,UUID.randomUUID().toString())}finally{root.deleteRecursively()}
    }
    private fun point(repo:BackupRepository,device:String,records:List<BackupRecord>,at:Long=System.currentTimeMillis(),policy:Long=1)=BackupCheckpoint(repositoryId=repo.repositoryId,deviceId=device,deviceName="Test phone",created=at,boundary=records.maxOfOrNull {it.sequence} ?: 0,policyVersion=policy,selection=BackupSelection(),records=records,folders=emptyList(),preferences=emptyMap())
    private fun record(repo:BackupRepository,sequence:Long,text:String)=BackupRecord(sequence,SavedItem(id="test-note",type=SavedItemType.TEXT,title="Private title",content="",timestamp=1,updatedAt=sequence),body=repo.upload(text.byteInputStream()))
    @Test fun integrityCheckSharesReadsWithinACheckAndReadsAgainOnTheNextCheck() {
        var reads = 0
        fixture(onRead = { if (it.startsWith("objects/")) reads++ }) { root, repo, _ ->
            val first = repo.upload("first".byteInputStream())
            val second = repo.upload("second".byteInputStream())
            val combined = BackupPayload(first.chunks + second.chunks, first.bytes + second.bytes,
                BackupCrypto.sha("firstsecond".toByteArray()))
            val item = SavedItem(type = SavedItemType.TEXT, title = "Check", content = "")
            val records = listOf(BackupRecord(1, item, body = first), BackupRecord(2, item, body = combined))
            reads = 0
            repo.verifyAll(records)
            assertEquals(2, reads)
            File(root, "objects/${first.chunks.first().id}").writeBytes(byteArrayOf(0))
            assertTrue(runCatching { repo.verifyAll(records) }.isFailure)
        }
    }

    @Test fun savedPayloadReuseIsVerifiedAndMissingCopiesFallBackToTheSource() {
        var reads = 0
        fixture(onRead = { if (it.startsWith("objects/")) reads++ }) { _, repo, _ ->
            val saved = record(repo, 1, "Saved body")
            repo.beginBackupRun()
            repo.rememberPayloads(listOf(saved))
            reads = 0
            assertEquals(saved.body, repo.reusePayload(saved.body!!.sha256))
            assertTrue(reads > 0)
            reads = 0
            assertEquals(saved.body, repo.reusePayload(saved.body.sha256))
            assertEquals(0, reads)
            repo.beginBackupRun()
            repo.rememberPayloads(listOf(saved))
            repo.storage.delete("objects/${saved.body.chunks.first().id}")
            assertNull(repo.reusePayload(saved.body.sha256))
        }
    }

    @Test fun packedBodiesWithCompressionMarkerBytesRestoreExactly() = fixture { _, repo, device ->
        repo.batching = true
        repo.beginBackupRun()
        val data = byteArrayOf(67, 66, 80, 1) + Random(91).nextBytes(100000)
        val payload = repo.upload(data.inputStream())
        repo.flushRecords(device, 1)
        val output = ByteArrayOutputStream()
        repo.restore(payload, output)
        assertArrayEquals(data, output.toByteArray())
        assertNotNull(payload.chunks.first().packId)
    }

    @Test fun chunkScanningPreservesExistingBoundaries() = fixture { _, repo, _ ->
        val data = Random(932).nextBytes(10 * 1024 * 1024)
        val gear = LongArray(256) { value ->
            java.nio.ByteBuffer.wrap(java.security.MessageDigest.getInstance("SHA-256")
                .digest(byteArrayOf(value.toByte(), 1))).long
        }
        for (knownLength in listOf(false, true)) {
            val expected = ArrayList<Int>()
            var rolling = 0L
            var length = 0
            var large = knownLength
            data.forEachIndexed { index, byte ->
                if (index == 8 * 1024 * 1024 - 1) large = true
                rolling = (rolling shl 1) + gear[byte.toInt() and 255]
                length++
                val minimum = if (large) 512 * 1024 else 65536
                val maximum = if (large) BackupRepository.MAX_CHUNK else 1024 * 1024
                val mask = if (large) 0x1fffffL else 0x3ffffL
                if (length >= minimum && ((rolling and mask) == 0L || length >= maximum)) {
                    expected.add(length)
                    rolling = 0
                    length = 0
                }
            }
            if (length > 0) expected.add(length)
            val actual = repo.upload(data.inputStream(), expectedBytes = if (knownLength) data.size.toLong() else null)
            assertEquals(expected, actual.chunks.map { it.bytes })
        }
    }

    @Test fun identicalDataAddsNoObjectsAndSmallEditSharesUnchangedChunks()=fixture {root,repo,_->
        val original=Random(540).nextBytes(4*1024*1024)
        val first=repo.upload(original.inputStream());val objects=repo.storage.list("objects").size
        assertEquals(first,repo.upload(original.inputStream()));assertEquals(objects,repo.storage.list("objects").size)
        val changed=original.copyOf().also {it[1_500_000]=77};val second=repo.upload(changed.inputStream())
        assertTrue(second.chunks.map {it.id}.intersect(first.chunks.map {it.id}.toSet()).size>=first.chunks.size-3)
        val output=ByteArrayOutputStream();repo.restore(second,output);assertArrayEquals(changed,output.toByteArray())
        assertFalse(root.walkTopDown().filter {it.isFile}.any {it.readBytes().contentEquals(original)})
    }
    @Test fun chunkBoundariesDoNotDependOnStreamReadSizes() = fixture { _, repo, _ ->
        val data = Random(73).nextBytes(2 * 1024 * 1024)
        val ordinary = repo.upload(data.inputStream())
        val smallReads = object : java.io.FilterInputStream(data.inputStream()) {
            override fun read(buffer: ByteArray, offset: Int, length: Int) = super.read(buffer, offset, minOf(1234, length))
        }
        assertEquals(ordinary, repo.upload(smallReads))
    }
    @Test fun largeAndUnknownLengthStreamsUseBoundedLargerChunksIndependentOfReadSizes() = fixture { _, repo, _ ->
        val data = Random(803).nextBytes(16 * 1024 * 1024)
        fun input() = object : java.io.FilterInputStream(data.inputStream()) {
            override fun read(buffer: ByteArray, offset: Int, length: Int) = super.read(buffer, offset, minOf(1234, length))
        }
        val known = repo.upload(data.inputStream(), expectedBytes = data.size.toLong())
        assertTrue(known.chunks.size <= 24)
        assertTrue(known.chunks.any { it.bytes > 1024 * 1024 })
        assertTrue(known.chunks.all { it.bytes in 1..BackupRepository.MAX_CHUNK })
        assertEquals(known, repo.upload(input(), expectedBytes = data.size.toLong()))
        val unknown = repo.upload(data.inputStream())
        assertTrue(unknown.chunks.any { it.bytes > 1024 * 1024 })
        assertEquals(unknown, repo.upload(input()))
        val restored = ByteArrayOutputStream(); repo.restore(known, restored)
        assertArrayEquals(data, restored.toByteArray())
    }
    @Test fun versionOneCiphertextRestoresWithoutLoadingCache() {
        val root = java.nio.file.Files.createTempDirectory("legacy-backup-").toFile()
        val key = BackupCrypto.key(); val id = UUID.randomUUID().toString(); val device = UUID.randomUUID().toString()
        val storage = FileBackupStorage(root)
        val data = Random(804).nextBytes(1024 * 1024)
        val hash = BackupCrypto.sha(data); val blobId = BackupCrypto.identity(key, "$hash:0".toByteArray())
        val blob = BackupBlob(blobId, hash, data.size)
        val record = BackupRecord(1, SavedItem(type = SavedItemType.TEXT, title = "Legacy", content = ""),
            body = BackupPayload(listOf(blob), data.size.toLong(), hash))
        var loaded = 0
        val repo = BackupRepository(storage, id, key, cacheVerifiedPayloads = true, loadVerifiedBlobs = { loaded++; emptySet() })
        try {
            val objectPath = "objects/$blobId"
            storage.write(objectPath, BackupCrypto.seal(key, "$id:$objectPath", byteArrayOf(0) + data))
            val checkpoint = point(repo, device, listOf(record), at = 1)
            val path = "devices/$device/checkpoints/1.bin"
            val json = BackupRepository.moshi.adapter(BackupCheckpoint::class.java).toJson(checkpoint).toByteArray()
            storage.write(path, BackupCrypto.seal(key, "$id:$path", json))
            assertEquals(1, checkpoint.version)
            assertEquals(checkpoint, repo.readCheckpoint(path))
            assertEquals(1, repo.checkpoints(device).size)
            assertEquals(0, loaded)
            val restored = ByteArrayOutputStream(); repo.restore(record.body!!, restored)
            assertArrayEquals(data, restored.toByteArray()); assertEquals(1, loaded)
        } finally { root.deleteRecursively(); key.fill(0) }
    }
    @Test fun runScopedVerificationAvoidsRepeatedReadbackAndAFreshCheckStillDetectsDamage() {
        val root = java.nio.file.Files.createTempDirectory("backup-verification-").toFile()
        val key = BackupCrypto.key(); val id = UUID.randomUUID().toString(); val actual = FileBackupStorage(root)
        var reads = 0
        val measured = object : BackupStorage by actual {
            override fun read(path: String, limit: Int): ByteArray { if (path.startsWith("objects/")) reads++; return actual.read(path, limit) }
        }
        try {
            val cached = BackupRepository(measured, id, key, cacheVerifiedPayloads = true)
            val payload = cached.upload(Random(91).nextBytes(2 * 1024 * 1024).inputStream())
            val record = BackupRecord(1, SavedItem(type = SavedItemType.TEXT, title = "Test", content = ""), body = payload)
            val initial = reads
            cached.verify(record); cached.verifyAll(listOf(record))
            assertEquals(payload.chunks.size, initial); assertEquals(initial, reads)
            val file = File(root, "objects/${payload.chunks.first().id}")
            file.writeBytes(file.readBytes().also { it[it.lastIndex] = (it.last() + 1).toByte() })
            assertTrue(runCatching { BackupRepository(actual, id, key).verify(record) }.isFailure)
        } finally { root.deleteRecursively(); key.fill(0) }
    }
    @Test fun aConcurrentConditionalWriteWinnerIsAuthenticatedBeforeItIsReused() {
        val root = java.nio.file.Files.createTempDirectory("backup-put-race-").toFile()
        val key = BackupCrypto.key(); val actual = FileBackupStorage(root)
        var copied = 0L
        val racing = object : BackupStorage by actual {
            override fun write(path: String, data: ByteArray) { actual.write(path, data); throw BackupStorageException("exists", "Concurrent writer") }
        }
        try {
            val repo = BackupRepository(racing, UUID.randomUUID().toString(), key, copied = { copied += it })
            val payload = repo.upload("Concurrent safe content".byteInputStream())
            assertEquals(0L, copied)
            assertEquals("Concurrent safe content", ByteArrayOutputStream().also { repo.restore(payload, it) }.toString("UTF-8"))
        } finally { root.deleteRecursively(); key.fill(0) }
    }
    @Test fun interruptedRestoreDownloadsOnlyMissingChunksAndVerifiesTheCachedPrefix() {
        val root = java.nio.file.Files.createTempDirectory("restore-chunks-").toFile()
        val key = BackupCrypto.key(); val id = UUID.randomUUID().toString(); val actual = FileBackupStorage(root)
        val original = Random(106).nextBytes(3 * 1024 * 1024)
        val payload = BackupRepository(actual, id, key).upload(original.inputStream())
        val target = File(root, "stage")
        var reads = 0
        val interrupted = object : BackupStorage by actual {
            override fun read(path: String, limit: Int): ByteArray {
                if (path.startsWith("objects/") && ++reads == 3) throw kotlinx.coroutines.CancellationException("Stop after two chunks")
                return actual.read(path, limit)
            }
        }
        try {
            assertTrue(runCatching { BackupRepository(interrupted, id, key).restoreToFile(payload, target) }.exceptionOrNull() is kotlinx.coroutines.CancellationException)
            assertEquals(payload.chunks.take(2).sumOf { it.bytes.toLong() }, File(root, "stage.pending").length())
            val fetched = mutableListOf<String>()
            val resumed = object : BackupStorage by actual {
                override fun read(path: String, limit: Int): ByteArray { fetched.add(path); return actual.read(path, limit) }
            }
            BackupRepository(resumed, id, key).restoreToFile(payload, target)
            assertEquals(payload.chunks.drop(2).map { "objects/${it.id}" }, fetched)
            assertArrayEquals(original, target.readBytes())
            fetched.clear()
            BackupRepository(resumed, id, key).restoreToFile(payload, target)
            assertTrue(fetched.isEmpty())
            val invalid = payload.copy(chunks = payload.chunks.toMutableList().also { it[0] = it[0].copy(id = "0".repeat(64)) })
            assertTrue(runCatching { BackupRepository(resumed, id, key).restoreToFile(invalid, target) }.isFailure)
            assertTrue(fetched.isEmpty())
        } finally { root.deleteRecursively(); key.fill(0) }
    }
    @Test fun authenticatedEarlyRecordRestoresWithoutAnyFullBackup()=fixture {_,repo,device->
        val record=record(repo,1,"Newest note 🙂 اردو")
        repo.recoveryState(point(repo,device,emptyList()))
        repo.writeRecord(device,1,record)
        val recent=repo.recoveryCheckpoints().single();assertFalse(recent.complete);assertEquals(record,recent.records.single())
        repo.verify(record);assertTrue(repo.checkpoints().isEmpty())
    }
    @Test fun currentIndexAndExactRecoveryRequestsReadOnlyTheNeededMetadata() {
        val reads = mutableListOf<String>()
        fixture(onRead = { reads += it }) { _, repo, device ->
            val saved = record(repo, 1, "Stable writing")
            listOf(1000L, 2000L, 3000L).forEach { repo.writeCheckpoint(point(repo, device, listOf(saved), it)) }
            reads.clear()
            assertEquals(3000L, repo.checkpoints(device, newestCompleteOnly = true).single().second.created)
            assertEquals(1, reads.count { "/checkpoints/" in it })
            assertEquals(3, repo.checkpoints(device).size)
            repo.writeRecord(device, 1, saved)
            repo.writeRecord(device, 1, record(repo, 2, "Newer writing"))
            reads.clear()
            val receipt = repo.recovery(point(repo, device, emptyList()).copy(complete = false), sequences = setOf(1)).single()
            assertEquals(1L, receipt.sequence)
            assertEquals(1, reads.count { "/recovery/" in it })
        }
    }
    @Test fun changedPolicyCannotReusePreviouslyIncludedRecoveryRecords()=fixture {_,repo,device->
        repo.writeRecord(device,1,record(repo,1,"Old selection"))
        repo.recoveryState(point(repo,device,emptyList(),policy=2))
        assertTrue(repo.recoveryCheckpoints().isEmpty())
        repo.writeRecord(device,2,record(repo,1,"Current selection"))
        assertEquals("Current selection",ByteArrayOutputStream().also {repo.restore(repo.recoveryCheckpoints().single().records.single().body!!,it)}.toString("UTF-8"))
    }
    @Test fun tornNewestCheckpointFallsBackAndStopsCollection()=fixture {_,repo,device->
        val record=record(repo,1,"original");val old=point(repo,device,listOf(record),1000);repo.writeCheckpoint(old)
        repo.storage.write("devices/$device/checkpoints/2000-torn.bin",byteArrayOf(1,2))
        assertEquals(old,repo.checkpoints().single().second);assertTrue(repo.warnings.isNotEmpty())
        assertTrue(runCatching {repo.prune(device,1)}.isFailure);repo.verify(record)
    }
    @Test fun damagedBlobIsRejectedAndNextUploadRepairsIt()=fixture {root,repo,_->
        val text="note text ".repeat(100_000);val payload=repo.upload(text.byteInputStream());val file=File(root,"objects/${payload.chunks.first().id}")
        file.writeBytes(file.readBytes().also {it[it.lastIndex]=(it.last()+1).toByte()})
        assertTrue(runCatching {repo.restore(payload,ByteArrayOutputStream())}.isFailure)
        assertEquals(payload,repo.upload(text.byteInputStream()));repo.restore(payload,ByteArrayOutputStream())
    }
    @Test fun pruningPreservesOtherDevicesAndPendingRecovery()=fixture {_,repo,device->
        val other=UUID.randomUUID().toString();val pending=record(repo,4,"pending")
        val foreign=record(repo,7,"Other phone");repo.writeCheckpoint(point(repo,other,listOf(foreign),7000))
        repeat(3){i->repo.writeCheckpoint(point(repo,device,listOf(record(repo,i+1L,"Version $i")),1000+i.toLong()))}
        repo.writeRecord(device,1,pending);repo.prune(device,3)
        assertEquals(2,repo.checkpoints(device).size);repo.verify(foreign);repo.verify(pending)
    }
    @Test fun singleDeviceCollectionRemovesOnlyOldUnreferencedObjects()=fixture {root,repo,device->
        val old=record(repo,1,"old content");val current=record(repo,2,"current content");val newest=record(repo,3,"newest content")
        listOf(old,current,newest).forEachIndexed {i,r->repo.writeCheckpoint(point(repo,device,listOf(r),1000+i.toLong()))}
        repo.storage.list("objects").forEach {File(root,"objects/${it.name}").setLastModified(System.currentTimeMillis()-3*24*60*60*1000L)}
        repo.prune(device,3)
        assertFalse(repo.storage.exists("objects/${old.body!!.chunks.single().id}"));repo.verify(current);repo.verify(newest)
    }
    @Test fun traversalAndOversizeInputsAreRejected()=fixture {_,repo,_->
        for(path in listOf("../x","/private","a/../b","a//b","a/"))assertTrue(runCatching {repo.storage.write(path,byteArrayOf(1))}.isFailure)
        repo.storage.write("bounded.bin",ByteArray(101));assertTrue(runCatching {repo.storage.read("bounded.bin",100)}.isFailure)
    }
    @Test fun cleanupRemovesOnlyOldAbandonedStagingAndHonorsItsBudget()=fixture {root,repo,device->
        val record=record(repo,1,"Keep this complete backup")
        repo.writeCheckpoint(point(repo,device,listOf(record)))
        val objects=File(root,"objects")
        val age=System.currentTimeMillis()-3*24*60*60*1000L
        val abandoned=List(70) { File(objects,".pending-old-$it").also { file->file.writeBytes(byteArrayOf(1));check(file.setLastModified(age)) } }
        val fresh=File(objects,".pending-active").also {it.writeBytes(byteArrayOf(2))}
        val unrelated=File(objects,"user-file.jpg").also {it.writeBytes(byteArrayOf(3));it.setLastModified(age)}
        repo.prune(device,1)
        assertEquals(6,abandoned.count {it.exists()});assertTrue(fresh.exists());assertTrue(unrelated.exists())
        repo.verify(record)
    }
    @Test fun excludedFolderWinsAcrossTypesAndMultipleFolders() {
        val selection=BackupSelection(types=setOf("TEXT"),allFolders=false,folders=setOf("Public"),excludedFolders=setOf("Private"))
        val item=SavedItem(type=SavedItemType.TEXT,title="Note",content="",folders=listOf("Public","Private"))
        assertFalse(selection.includes(item));assertTrue(selection.includes(item.copy(folders=listOf("Public"))))
        assertFalse(selection.includes(item.copy(folders=listOf("Public"),isDeleted=true)))
    }
}
