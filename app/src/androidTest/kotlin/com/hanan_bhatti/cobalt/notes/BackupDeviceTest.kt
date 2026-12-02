package com.hanan_bhatti.cobalt.notes

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hanan_bhatti.cobalt.backup.*
import com.hanan_bhatti.cobalt.data.local.AppDatabase
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.data.model.SavedItemType
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class BackupDeviceTest {
    @Test fun realAndroidCryptoIncrementalRecoveryAndKeepBothRestore()=runBlocking {
        val context=ApplicationProvider.getApplicationContext<Context>();check(com.hanan_bhatti.cobalt.BuildConfig.DEBUG)
        val id=UUID.randomUUID().toString();val device=UUID.randomUUID().toString();val key=BackupCrypto.key();val recovery=BackupCrypto.recoveryKey()
        val header=BackupCrypto.header(id,key,"an orchard beside a quiet river",recovery)
        assertEquals(64,recovery.length);assertArrayEquals(key,BackupCrypto.unlock(header,recovery,true));assertArrayEquals(key,BackupCrypto.unlock(header,"an orchard beside a quiet river",false))
        val dbName="backup-device-test-$id";val database=Room.databaseBuilder(context,AppDatabase::class.java,dbName).build()
        val root=File(context.filesDir,"backup-device-test-$id").also {check(it.mkdirs())}
        val noteIds=ArrayList<String>()
        try {
            val repo=BackupRepository(FileBackupStorage(root),id,key)
            val text="Device recovery 🙂 اردو\n".repeat(10000);val payload=repo.upload(text.byteInputStream())
            val count=repo.storage.list("objects").size;assertEquals(payload,repo.upload(text.byteInputStream()));assertEquals(count,repo.storage.list("objects").size)
            val original=SavedItem(id=UUID.randomUUID().toString(),type=SavedItemType.TEXT,title="Device restore fixture",content="")
            val record=BackupRecord(1,original,payload)
            val point=BackupCheckpoint(repositoryId=id,deviceId=device,deviceName="Device test",created=System.currentTimeMillis(),boundary=1,policyVersion=1,selection=BackupSelection(settings=emptySet()),records=listOf(record),folders=emptyList(),preferences=emptyMap())
            repo.recoveryState(point.copy(records=emptyList()));repo.writeRecord(device,1,record)
            assertEquals(record,repo.recoveryCheckpoints().single().records.single());repo.verify(record)
            val existing=NotePersistence(context,database).save(original.copy(content="Keep this existing note"));noteIds.add(existing.id)
            val restore=BackupRestore(context,database);assertEquals(1 to 0,restore.restore(repo,point,point.selection,false));assertEquals(0 to 1,restore.restore(repo,point,point.selection,false))
            val items=database.savedItemDao().getAllItems();noteIds.addAll(items.map {it.id});assertEquals(2,items.size)
            val restored=items.single {it.id!=existing.id};val store=PrivateMarkdownStore(context,database=database)
            assertEquals(text,store.open(restored.id,restored.contentHash!!).bufferedReader().use {it.readText()});assertEquals(existing.contentHash,database.savedItemDao().getItemById(existing.id)!!.contentHash)
            val objectFile=File(root,"objects/${payload.chunks.first().id}");objectFile.writeBytes(objectFile.readBytes().also {it[it.lastIndex]=(it.last()+1).toByte()});assertTrue(runCatching {repo.verify(record)}.isFailure)
        } finally {
            val store=PrivateMarkdownStore(context,database=database);noteIds.distinct().forEach {store.deleteAll(it)}
            database.close();context.deleteDatabase(dbName);root.deleteRecursively();key.fill(0)
        }
    }
}
