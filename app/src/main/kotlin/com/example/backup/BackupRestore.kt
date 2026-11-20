package com.example.backup

import android.content.Context
import androidx.room.withTransaction
import com.example.data.local.AppDatabase
import com.example.data.local.SavedItemEntity
import com.example.data.model.SavedItem
import com.example.data.model.SavedItemType
import com.example.notes.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

internal object BackupRestoreIdentity {
    private val adapter = BackupRepository.moshi.adapter(BackupRecord::class.java)
    fun current(record: BackupRecord): String = BackupCrypto.sha(adapter.toJson(
        record.copy(sequence = 0, item = record.item.copy(updatedAt = 0), issues = emptyList())).toByteArray())
    fun previousVersionTwo(record: BackupRecord): String = BackupCrypto.sha(adapter.toJson(
        record.copy(sequence = 0, item = record.item.copy(updatedAt = 0))).toByteArray())
    fun legacy(record: BackupRecord): String {
        val normalized = if (record.draft) record.copy(sequence = 0, item = record.item.copy(updatedAt = 0)) else record
        // Version-one retry markers predate these fields. Even empty new fields change the JSON hash.
        val fields = (adapter.toJsonValue(normalized) as Map<*, *>).filterKeys {
            it !in setOf("issues", "assetExtensions", "tombstone")
        }
        return BackupCrypto.sha(BackupRepository.moshi.adapter(Any::class.java).toJson(fields).toByteArray())
    }
}

/** Validate every selected payload before the first live item changes. Retry maps survive process death. */
class BackupRestore(private val context:Context,private val database:AppDatabase,
    private val noteStore:NoteBodyStore = PrivateMarkdownStore(context,database=database)) {
    suspend fun restore(repo:BackupRepository,checkpoint:BackupCheckpoint,selection:BackupSelection,preferences:Boolean,
        phase:(String)->Unit={},progress:(Int,Int)->Unit={_,_->}):Pair<Int,Int> = withContext(Dispatchers.IO) {
        val records=checkpoint.records.filter {!it.tombstone && selection.includes(it.item) && (!it.draft || selection.drafts)}
        require(records.size<=50000)
        require(records.map { it.item.id }.distinct().size == records.size) { "This restore point contains duplicate items. Choose another restore point." }
        val session=BackupCrypto.sha("${checkpoint.repositoryId}:${checkpoint.deviceId}:${checkpoint.created}".toByteArray())
        val directory=File(context.filesDir,"backup-restore/$session")
        check(directory.isDirectory || directory.mkdirs()) {"The restore could not start. Free device storage and try again."}
        try {
        val staged=LinkedHashMap<String,File>()
        fun name(record:BackupRecord,field:String)=BackupCrypto.sha("${record.item.id}:${record.sequence}:$field".toByteArray())
        val required=records.flatMap {record->listOfNotNull(record.body)+(if(selection.attachments)record.assets.values else emptyList())+(if(selection.history)record.history.map {it.body}else emptyList())}.fold(0L){total,payload->require(payload.bytes>=0);Math.addExact(total,payload.bytes)}
        records.forEach {record->require(!NotePersistence.isNote(record.item) || record.body!=null){"A note in this backup has no body. Try an older backup."}}
        val workingSpace = Math.addExact(Math.multiplyExact(required, 2L), 16 * 1024 * 1024L)
        require(required>=0 && android.os.StatFs(context.filesDir.path).availableBytes>workingSpace) {"Not enough device storage to verify this restore. Free space or select fewer items."}
        phase("Checking selected files")
        var prepared=0
        for(record in records) {
            currentCoroutineContext().ensureActive()
            val payloads=LinkedHashMap<String,BackupPayload>()
            record.body?.let {payloads["body"]=it}
            if(selection.attachments)record.assets.forEach {(field,body)->require(field in setOf("content","thumbnail"));payloads[field]=body}
            if(selection.history)record.history.forEach {payloads["history-${it.hash}"]=it.body}
            for((field,payload) in payloads) {
                val target=File(directory,name(record,field));val temp=File(directory,target.name+".pending")
                try {
                    FileOutputStream(temp).use {output->repo.restore(payload,output);output.fd.sync()}
                    if(target.exists())check(target.delete())
                    check(temp.renameTo(target));staged[name(record,field)]=target
                } finally {temp.delete()}
            }
            prepared++;progress(prepared,records.size)
        }
        // A malformed history/settings payload must fail before publication, too.
        if(selection.history)records.forEach {record->record.historyState?.let {state->
            NoteGenerationHistory().decode(state)
            val available=record.history.map {it.hash}.toSet()+listOfNotNull(record.body?.sha256)
            val json=org.json.JSONObject(state)
            for(stack in listOf("undo","redo")) {val array=json.getJSONArray(stack);require(array.length()<=10)
                repeat(array.length()){i->for(side in listOf("before","after"))require(array.getJSONObject(i).getJSONObject(side).getString("hash") in available)}
            }
            record.history.forEach {require(it.hash==it.body.sha256)}
        } }
        if(preferences && "Screening" in selection.settings && checkpoint.learning!=null)com.example.media.recommendation.ScreeningStore(context).validateBackupLearning(checkpoint.learning)
        if(preferences)BackupPreferences.validate(checkpoint.preferences,BackupPreferences.groups.toSet())
        val sql=database.openHelper.writableDatabase
        sql.execSQL("CREATE TABLE IF NOT EXISTS backup_restore_map (source TEXT PRIMARY KEY, destination TEXT NOT NULL)")
        database.withTransaction {
            checkpoint.folders.filter {it.name !in selection.excludedFolders && (selection.allFolders || it.name in selection.folders)}.forEach {folder->
                if(database.customFolderDao().getAllFolders().none {it.name==folder.name})database.customFolderDao().insertBookmarkFolder(folder.copy(isSynced=false))
            }
        }
        var restored=0;var skipped=0;val mapping=LinkedHashMap<String,String>()
        phase("Restoring items")
        progress(0, records.size)
        for(record in records) {
            currentCoroutineContext().ensureActive()
            val source="${checkpoint.repositoryId}:${checkpoint.deviceId}:"+BackupRestoreIdentity.current(record)
            val legacySource="${checkpoint.repositoryId}:${checkpoint.deviceId}:"+BackupRestoreIdentity.legacy(record)
            val previousSource="${checkpoint.repositoryId}:${checkpoint.deviceId}:"+BackupRestoreIdentity.previousVersionTwo(record)
            val prior=sql.query("SELECT destination FROM backup_restore_map WHERE source IN (?,?,?)",arrayOf(source,legacySource,previousSource)).use {if(it.moveToFirst())it.getString(0)else null}
            if(prior!=null && database.savedItemDao().getItemById(prior)?.let { it.isDeleted == record.item.isDeleted } == true) {mapping[record.item.id]=prior;skipped++;progress(restored+skipped,records.size);continue}
            if(prior!=null)sql.execSQL("DELETE FROM backup_restore_map WHERE source IN (?,?,?)",arrayOf(source,legacySource,previousSource))
            val existing=database.savedItemDao().getItemById(record.item.id)?.toDomainModel()
            if(existing!=null && existing.isDeleted == record.item.isDeleted && equivalent(existing,record)) {mapping[record.item.id]=existing.id;skipped++;progress(restored+skipped,records.size);continue}
            val id=if (existing == null && !record.draft) record.item.id else UUID.randomUUID().toString();mapping[record.item.id]=id
            var item=record.item.copy(id=id,isDeleted=false,isSynced=false,isBackedUp=false,isPendingBackup=false,
                folders=record.item.folders.filter {it !in selection.excludedFolders && (selection.allFolders || it in selection.folders)},
                content=if(record.body!=null)""else record.item.content,
                bodyLoaded=false,bodyMissing=false,contentHash=null,
                thumbnailPath=record.item.thumbnailPath?.takeUnless {it.startsWith('/') || it.startsWith("content://") || it.startsWith("file://")})
            val media=item.type in setOf(SavedItemType.IMAGE,SavedItemType.VIDEO,SavedItemType.AUDIO)
            val assets=if(selection.attachments)record.assets else emptyMap()
            if(media)item=item.copy(isUnavailable=assets.isEmpty() && !item.content.startsWith("https://") && !item.content.startsWith("http://") && !item.thumbnailPath.orEmpty().startsWith("https://"))
            val publishedAssets=ArrayList<File>()
            try {
                // Cancellation is acknowledged between complete items, never half-way through a publication.
                withContext(NonCancellable) {
                    val restoredMedia=File(context.filesDir,"media/restored");check(restoredMedia.isDirectory || restoredMedia.mkdirs())
                    for(field in assets.keys) {
                        val extension = record.assetExtensions[field]?.takeIf { it.matches(Regex("[a-zA-Z0-9]{1,10}")) } ?: "bin"
                        val stagedFile=staged.getValue(name(record,field));val target=File(restoredMedia,"${BackupCrypto.sha(id.toByteArray())}_${field}.$extension")
                        check(stagedFile.renameTo(target));publishedAssets.add(target)
                        item=if(field=="content" && item.type != SavedItemType.AUDIO)item.copy(content=target.path)else item.copy(thumbnailPath=target.path)
                    }
                    if (item.type == SavedItemType.VIDEO && "content" in assets) {
                        val preview = File(restoredMedia, "${BackupCrypto.sha(id.toByteArray())}_preview.jpg")
                        try {
                            val retriever = android.media.MediaMetadataRetriever()
                            val frame = try { retriever.setDataSource(item.content); retriever.getFrameAtTime(0) } finally { retriever.release() }
                            if (frame != null) {
                                try { FileOutputStream(preview).use { output -> check(frame.compress(android.graphics.Bitmap.CompressFormat.JPEG, 85, output)); output.fd.sync() } }
                                finally { frame.recycle() }
                                publishedAssets.add(preview); item = item.copy(thumbnailPath = preview.path)
                            }
                        } catch (_: Exception) { preview.delete() }
                    }
                    NoteWriteLock.mutex.withLock {
                        val persistence=NotePersistence(context,database,noteStore)
                        val note=NotePersistence.isNote(item)
                        if(note) {
                            require(record.body!=null){"A note in this backup has no body. Try an older backup."}
                            // Stage shared roots first. The metadata, history and retry marker commit together below.
                            val ref=staged.getValue(name(record,"body")).inputStream().use {persistence.store.writeAtomic(id,it,allowOversize=true)}
                            require(ref.hash==record.body.sha256)
                            item=item.copy(bodyLocation="FILE",contentHash=ref.hash,byteLength=ref.bytes,sizeBytes=ref.bytes,preview=ref.preview,formatVersion=1)
                            if(selection.history)record.history.forEach {history->
                                val saved=staged.getValue(name(record,"history-${history.hash}")).inputStream().use {persistence.store.writeAtomic(id,it,allowOversize=true)}
                                require(saved.hash==history.hash)
                            }
                        }
                        database.withTransaction {
                            
                            val knownFolders=database.customFolderDao().getAllFolders().map {it.name}.toSet()
                            item.folders.filterNot {it in knownFolders}.forEach {folder->database.customFolderDao().insertBookmarkFolder(checkpoint.folders.firstOrNull {it.name==folder}?.copy(isSynced=false) ?: com.example.data.local.CustomFolderEntity(folder))}
                            database.savedItemDao().insertItem(SavedItemEntity.fromDomainModel(item))
                            if(note && selection.history && record.historyState!=null)sql.execSQL("INSERT OR REPLACE INTO note_history_state(noteId,state) VALUES(?,?)",arrayOf(id,record.historyState))
                            if(record.item.isDeleted) {
                                sql.execSQL("UPDATE saved_items SET isDeleted=1 WHERE id=?",arrayOf(id))
                                val now=System.currentTimeMillis()
                                sql.execSQL("INSERT OR REPLACE INTO trash_entries(itemId,deletedAt,expiresAt,undoOnly,purgeStarted) VALUES(?,?,?,0,0)",arrayOf<Any>(id,now,now+TrashPolicy.RETENTION_MS))
                            }
                            if(note) {
                                val prefix=staged.getValue(name(record,"body")).inputStream().use {input->
                                    val out=java.io.ByteArrayOutputStream();val buffer=ByteArray(4096)
                                    while(out.size()<NoteSizePolicy.SEARCH_PREFIX_BYTES){val n=input.read(buffer,0,minOf(buffer.size,NoteSizePolicy.SEARCH_PREFIX_BYTES-out.size()));if(n<0)break;out.write(buffer,0,n)}
                                    out.toString("UTF-8")
                                }
                                database.savedItemDao().insertNoteSearch(com.example.data.local.NoteSearchEntity(id,item.title,prefix))
                            }
                            sql.execSQL("INSERT INTO backup_restore_map(source,destination) VALUES(?,?)",arrayOf(source,id))
                        }
                        if(note){persistence.store.committed(id,item.contentHash!!);NoteHistoryPersistence.publish(database,id)}
                    }
                }
                restored++
            } catch(failure:Throwable) {
                // Retain any asset already referenced by committed metadata; rollback never deletes live files.
                if(database.savedItemDao().getItemById(id)==null)publishedAssets.forEach {it.delete()}
                throw failure
            }
            progress(restored+skipped,records.size)
        }
        if(preferences) {
            BackupPreferences.restore(context,checkpoint.preferences,selection.settings)
            if("Reminders" in selection.settings) {
                if(com.example.util.AdaptiveReminderStore(context).isRemindersEnabled)com.example.util.AdaptiveReminderWorker.schedule(context)
                else com.example.util.AdaptiveReminderWorker.cancel(context)
            }
            if("Screening" in selection.settings)com.example.media.recommendation.ScreeningWork.schedule(context,replace=true)
        }
        if(preferences && "Screening" in selection.settings && checkpoint.learning!=null)com.example.media.recommendation.ScreeningStore(context).restoreBackupLearning(checkpoint.learning,mapping)
        restored to skipped
        } finally { directory.listFiles().orEmpty().forEach { it.delete() }; directory.delete() }
    }
    private fun equivalent(current:SavedItem,record:BackupRecord):Boolean {
        for((field,payload) in record.assets) {
            val path=if(field=="content")current.content else current.thumbnailPath ?: return false
            val matches=runCatching {
                val input=if(path.startsWith('/'))File(path).inputStream()else context.contentResolver.openInputStream(android.net.Uri.parse(path)) ?: return false
                input.use {PrivateMarkdownStore.digest(it)}==payload.sha256
            }.getOrDefault(false)
            if(!matches)return false
        }
        fun normalize(item:SavedItem,hash:String?)=item.copy(
            content=if(item.type in setOf(SavedItemType.TEXT,SavedItemType.CODE,SavedItemType.IMAGE,SavedItemType.VIDEO))""else item.content,
            thumbnailPath=item.thumbnailPath?.takeUnless {it.startsWith('/') || it.startsWith("content://") || it.startsWith("file://")},
            updatedAt=0,bodyLoaded=false,bodyLocation=if(item.type in setOf(SavedItemType.TEXT,SavedItemType.CODE))"FILE"else item.bodyLocation,
            contentHash=hash,isSynced=false,isBackedUp=false,isPendingBackup=false)
        return normalize(current,current.contentHash)==normalize(record.item,record.body?.sha256 ?: record.item.contentHash)
    }
}
