package com.example.backup

import android.app.Application
import com.example.data.model.SavedItem
import com.example.data.model.SavedItemType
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
    private fun fixture(run:(File,BackupRepository,String)->Unit) {
        val root=File(System.getProperty("java.io.tmpdir"),"backup-test-${UUID.randomUUID()}").also {it.mkdirs()}
        val repo=BackupRepository(FileBackupStorage(root),UUID.randomUUID().toString(),BackupCrypto.key())
        try{run(root,repo,UUID.randomUUID().toString())}finally{root.deleteRecursively()}
    }
    private fun point(repo:BackupRepository,device:String,records:List<BackupRecord>,at:Long=System.currentTimeMillis(),policy:Long=1)=BackupCheckpoint(repositoryId=repo.repositoryId,deviceId=device,deviceName="Test phone",created=at,boundary=records.maxOfOrNull {it.sequence} ?: 0,policyVersion=policy,selection=BackupSelection(),records=records,folders=emptyList(),preferences=emptyMap())
    private fun record(repo:BackupRepository,sequence:Long,text:String)=BackupRecord(sequence,SavedItem(id="test-note",type=SavedItemType.TEXT,title="Private title",content="",timestamp=1,updatedAt=sequence),body=repo.upload(text.byteInputStream()))
    @Test fun identicalDataAddsNoObjectsAndSmallEditSharesUnchangedChunks()=fixture {root,repo,_->
        val original=Random(540).nextBytes(4*1024*1024)
        val first=repo.upload(original.inputStream());val objects=repo.storage.list("objects").size
        assertEquals(first,repo.upload(original.inputStream()));assertEquals(objects,repo.storage.list("objects").size)
        val changed=original.copyOf().also {it[1_500_000]=77};val second=repo.upload(changed.inputStream())
        assertTrue(second.chunks.map {it.id}.intersect(first.chunks.map {it.id}.toSet()).size>=first.chunks.size-3)
        val output=ByteArrayOutputStream();repo.restore(second,output);assertArrayEquals(changed,output.toByteArray())
        assertFalse(root.walkTopDown().filter {it.isFile}.any {it.readBytes().contentEquals(original)})
    }
    @Test fun authenticatedEarlyRecordRestoresWithoutAnyFullBackup()=fixture {_,repo,device->
        val record=record(repo,1,"Newest note 🙂 اردو")
        repo.recoveryState(point(repo,device,emptyList()))
        repo.writeRecord(device,1,record)
        val recent=repo.recoveryCheckpoints().single();assertFalse(recent.complete);assertEquals(record,recent.records.single())
        repo.verify(record);assertTrue(repo.checkpoints().isEmpty())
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
