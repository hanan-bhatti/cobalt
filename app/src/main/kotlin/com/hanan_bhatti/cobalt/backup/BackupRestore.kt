package com.hanan_bhatti.cobalt.backup

import android.content.Context
import com.hanan_bhatti.cobalt.R
import androidx.room.withTransaction
import com.hanan_bhatti.cobalt.data.local.AppDatabase
import com.hanan_bhatti.cobalt.data.local.SavedItemEntity
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.data.model.SavedItemType
import com.hanan_bhatti.cobalt.data.model.resolvedImageAttachments
import com.hanan_bhatti.cobalt.notes.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

internal object BackupRestoreIdentity {
    private val adapter = BackupRepository.moshi.adapter(BackupRecord::class.java)
    fun current(record: BackupRecord): String = BackupCrypto.sha(adapter.toJson(
        record.copy(sequence = 0, item = record.item.copy(updatedAt = 0), issues = emptyList(), sourceFingerprint = null)).toByteArray())
    fun previousVersionTwo(record: BackupRecord): String = BackupCrypto.sha(adapter.toJson(
        record.copy(sequence = 0, item = record.item.copy(updatedAt = 0), sourceFingerprint = null)).toByteArray())
    fun legacy(record: BackupRecord): String {
        val normalized = if (record.draft) record.copy(sequence = 0, item = record.item.copy(updatedAt = 0)) else record
        // Version-one retry markers predate these fields. Even empty new fields change the JSON hash.
        val fields = (adapter.toJsonValue(normalized) as Map<*, *>).filterKeys {
            it !in setOf("issues", "assetExtensions", "tombstone", "sourceFingerprint")
        }
        return BackupCrypto.sha(BackupRepository.moshi.adapter(Any::class.java).toJson(fields).toByteArray())
    }
}

/** Validate every selected payload before the first live item changes. Retry maps survive process death. */
class BackupRestore(private val context:Context,private val database:AppDatabase,
    private val noteStore:NoteBodyStore = PrivateMarkdownStore(context,database=database)) {
    suspend fun restore(repo:BackupRepository,checkpoint:BackupCheckpoint,selection:BackupSelection,preferences:Boolean,
        phase:(String)->Unit={},progress:(Int,Int)->Unit={_,_->}):Pair<Int,Int> = withContext(Dispatchers.IO) {
        // Retry identity describes what was actually restored, including selected files/history/folders.
        val records=checkpoint.records.filter {!it.tombstone && selection.includes(it.item) && (!it.draft || selection.drafts)}.map { record ->
            record.copy(item = record.item.copy(folders = record.item.folders.filter {
                it !in selection.excludedFolders && (selection.allFolders || it in selection.folders) }),
                assets = if (selection.attachments) record.assets else emptyMap(),
                assetExtensions = if (selection.attachments) record.assetExtensions else emptyMap(),
                history = if (selection.history) record.history else emptyList(),
                historyState = if (selection.history) record.historyState else null)
        }
        require(records.size<=50000)
        require(records.map { it.item.id }.distinct().size == records.size) { context.getString(R.string.backup_restore_error_duplicate_items) }
        val session=BackupCrypto.sha("${checkpoint.repositoryId}:${checkpoint.deviceId}:${checkpoint.created}".toByteArray())
        val directory=File(context.filesDir,"backup-restore/$session")
        check(directory.isDirectory || directory.mkdirs()) {context.getString(R.string.backup_restore_error_start_failed)}
        var complete = false
        try {
        val staged=LinkedHashMap<String,File>()
        fun name(record:BackupRecord,field:String)=BackupCrypto.sha("${record.item.id}:${record.sequence}:$field".toByteArray())
        fun payloads(record: BackupRecord) = listOfNotNull(record.body) + (if(selection.attachments)record.assets.values else emptyList()) + (if(selection.history)record.history.map {it.body}else emptyList())
        val sql=database.openHelper.writableDatabase
        sql.execSQL("CREATE TABLE IF NOT EXISTS backup_restore_map (source TEXT PRIMARY KEY, destination TEXT NOT NULL)")
        val committed = HashMap<String, String>()
        for (record in records) {
            val prefixes = listOf(BackupRestoreIdentity.current(record), BackupRestoreIdentity.legacy(record), BackupRestoreIdentity.previousVersionTwo(record))
                .map { "${checkpoint.repositoryId}:${checkpoint.deviceId}:$it" }
            val prior = sql.query("SELECT destination FROM backup_restore_map WHERE source IN (?,?,?)", prefixes.toTypedArray()).use { if (it.moveToFirst()) it.getString(0) else null }
            if (prior != null && database.savedItemDao().getItemById(prior)?.isDeleted == record.item.isDeleted) committed[record.item.id] = prior
        }
        val required=records.filterNot { it.item.id in committed }.flatMap(::payloads).fold(0L){total,payload->require(payload.bytes>=0);Math.addExact(total,payload.bytes)}
        records.forEach {record->require(!NotePersistence.isNote(record.item) || record.body!=null){context.getString(R.string.backup_restore_body_missing)}}
        val cached = directory.listFiles().orEmpty().filter { it.isFile }.sumOf { it.length() }.coerceAtMost(required)
        val workingSpace = Math.addExact(Math.multiplyExact(required, 2L) - cached, 16 * 1024 * 1024L)
        require(required>=0 && android.os.StatFs(context.filesDir.path).availableBytes>workingSpace) {context.getString(R.string.backup_restore_error_not_enough_storage)}
        phase("Checking selected files")
        var prepared=0
        for(record in records) {
            currentCoroutineContext().ensureActive()
            if (record.item.id in committed) {
                repo.restoredContent(payloads(record).sumOf { it.bytes }); prepared++; progress(prepared, records.size); continue
            }
            val payloads=LinkedHashMap<String,BackupPayload>()
            record.body?.let {payloads["body"]=it}
            if(selection.attachments)record.assets.forEach {(field,body)->
                require(field in setOf("content","thumbnail") || field.matches(Regex("image_[1-9][0-9]*")))
                payloads[field]=body
            }
            if(selection.history)record.history.forEach {payloads["history-${it.hash}"]=it.body}
            for((field,payload) in payloads) {
                val target=File(directory,name(record,field))
                repo.restoreToFile(payload, target); staged[name(record,field)]=target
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
        if(preferences && "Screening" in selection.settings && checkpoint.learning!=null)com.hanan_bhatti.cobalt.media.recommendation.ScreeningStore(context).validateBackupLearning(checkpoint.learning)
        if(preferences)BackupPreferences.validate(checkpoint.preferences,BackupPreferences.groups.toSet())
        database.withTransaction {
            val existingFolderNames = database.customFolderDao().getAllFolders().mapTo(HashSet()) { it.name }
            checkpoint.folders.filter { it.name !in selection.excludedFolders && (selection.allFolders || it.name in selection.folders) }.forEach { folder ->
                if (existingFolderNames.add(folder.name)) database.customFolderDao().insertBookmarkFolder(folder.copy(isSynced = false))
            }
        }
        val restoreSettingsRepo = com.hanan_bhatti.cobalt.data.repository.SettingsRepository(context)
        val knownFoldersCache = database.customFolderDao().getAllFolders().mapTo(HashSet()) { it.name }
        val checkpointFoldersByName = checkpoint.folders.associateBy { it.name }
        var restored=0;var skipped=0;val mapping=LinkedHashMap<String,String>();val restoredNoteIds=ArrayList<String>()
        phase("Restoring items")
        progress(0, records.size)
        for(record in records) {
            currentCoroutineContext().ensureActive()
            val source="${checkpoint.repositoryId}:${checkpoint.deviceId}:"+BackupRestoreIdentity.current(record)
            val legacySource="${checkpoint.repositoryId}:${checkpoint.deviceId}:"+BackupRestoreIdentity.legacy(record)
            val previousSource="${checkpoint.repositoryId}:${checkpoint.deviceId}:"+BackupRestoreIdentity.previousVersionTwo(record)
            val prior=sql.query("SELECT destination FROM backup_restore_map WHERE source IN (?,?,?)",arrayOf(source,legacySource,previousSource)).use {if(it.moveToFirst())it.getString(0)else null}
            if(prior!=null && database.savedItemDao().getItemById(prior)?.let { it.isDeleted == record.item.isDeleted } == true) {mapping[record.item.id]=prior;skipped++;progress(restored+skipped,records.size);continue}
            check(record.item.id !in committed) {
                context.getString(R.string.backup_restore_error_item_changed)
            }
            if(prior!=null)sql.execSQL("DELETE FROM backup_restore_map WHERE source IN (?,?,?)",arrayOf(source,legacySource,previousSource))
            val existing=database.savedItemDao().getItemById(record.item.id)?.toDomainModel()
            if(existing!=null && existing.isDeleted == record.item.isDeleted && equivalent(existing,record)) {mapping[record.item.id]=existing.id;skipped++;progress(restored+skipped,records.size);continue}
            val id=if (existing == null && !record.draft) record.item.id else UUID.randomUUID().toString();mapping[record.item.id]=id
            var item=record.item.copy(id=id,isDeleted=false,isSynced=false,isBackedUp=false,isPendingBackup=false,
                folders=record.item.folders.filter {it !in selection.excludedFolders && (selection.allFolders || it in selection.folders)},
                content=if(record.body!=null)""else record.item.content,
                bodyLoaded=false,bodyMissing=false,contentHash=null,
                thumbnailPath=record.item.thumbnailPath?.takeUnless {it.startsWith('/') || it.startsWith("content://") || it.startsWith("file://")},
                imageAttachments=record.item.imageAttachments.map { att ->
                    att.copy(path=att.path.takeUnless {it.startsWith('/') || it.startsWith("content://") || it.startsWith("file://")}.orEmpty())
                })
            val media=item.type in setOf(SavedItemType.IMAGE,SavedItemType.VIDEO,SavedItemType.AUDIO)
            val assets=if(selection.attachments)record.assets else emptyMap()
            if(media)item=item.copy(isUnavailable=assets.isEmpty() && !item.content.startsWith("https://") && !item.content.startsWith("http://") && !item.thumbnailPath.orEmpty().startsWith("https://") && item.imageAttachments.none { it.path.startsWith("http://") || it.path.startsWith("https://") })
            val publishedAssets=ArrayList<File>()
            try {
                // Cancellation is acknowledged between complete items, never half-way through a publication.
                withContext(NonCancellable) {
                    val restoredMedia=File(context.filesDir,"media/restored");check(restoredMedia.isDirectory || restoredMedia.mkdirs())
                    val restoredFieldPaths = LinkedHashMap<String, String>()
                    for(field in assets.keys) {
                        val extension = record.assetExtensions[field]?.takeIf { it.matches(Regex("[a-zA-Z0-9]{1,10}")) } ?: "bin"
                        val stagedFile=staged.getValue(name(record,field));val target=File(restoredMedia,"${BackupCrypto.sha(id.toByteArray())}_${field}.$extension")
                        // Keep the verified staging receipt until the whole restore succeeds.
                        // Process death or a metadata failure must not make a large file download again.
                        val pending = File(restoredMedia, ".pending-restore-${UUID.randomUUID()}")
                        try {
                            stagedFile.inputStream().use { input -> FileOutputStream(pending).use { output ->
                                input.copyTo(output, 65536); output.fd.sync()
                            } }
                            check(pending.renameTo(target)) { context.getString(R.string.backup_restore_attachment_save_failed) }
                        } finally { pending.delete() }
                        publishedAssets.add(target)
                        restoredFieldPaths[field] = target.path
                        if (field == "content" && item.type != SavedItemType.AUDIO) {
                            item = item.copy(content = target.path)
                        } else if (field == "thumbnail" || (field == "content" && item.type == SavedItemType.AUDIO)) {
                            item = item.copy(thumbnailPath = target.path)
                        }
                    }
                    if (item.type == SavedItemType.IMAGE && item.imageAttachments.isNotEmpty()) {
                        val rebuilt = item.imageAttachments.mapIndexedNotNull { index, att ->
                            val fieldKey = if (index == 0) "content" else "image_$index"
                            val resolvedPath = restoredFieldPaths[fieldKey] ?: att.path
                            resolvedPath.takeIf { it.isNotBlank() }?.let { att.copy(path = it) }
                        }
                        val coverPath = rebuilt.firstOrNull()?.path
                        item = item.copy(
                            imageAttachments = rebuilt,
                            content = coverPath ?: item.content,
                            thumbnailPath = coverPath ?: item.thumbnailPath,
                            isUnavailable = rebuilt.isEmpty() && item.content.isBlank()
                        )
                    } else if (item.type == SavedItemType.IMAGE && restoredFieldPaths["content"] != null) {
                        item = item.copy(thumbnailPath = restoredFieldPaths["content"])
                    }
                    if (item.type == SavedItemType.VIDEO && "content" in assets && "thumbnail" !in assets) {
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
                            require(record.body!=null){context.getString(R.string.backup_restore_body_missing)}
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
                            item.folders.filterNot { it in knownFoldersCache }.forEach { folder ->
                                database.customFolderDao().insertBookmarkFolder(checkpointFoldersByName[folder]?.copy(isSynced = false) ?: com.hanan_bhatti.cobalt.data.local.CustomFolderEntity(folder))
                                knownFoldersCache.add(folder)
                            }
                            val activeDek = com.hanan_bhatti.cobalt.security.SessionLockManager.currentDek()
                            val needsEncryption = item.isLocked ||
                                item.type.name in restoreSettingsRepo.lockedCategories.value ||
                                item.folders.any { it in restoreSettingsRepo.lockedFolders.value }
                            val finalItem = if (activeDek != null && needsEncryption) {
                                try {
                                    val bodyText = if (note) staged.getValue(name(record, "body")).readBytes().toString(Charsets.UTF_8) else null
                                    com.hanan_bhatti.cobalt.security.ItemEncryptionManager.encryptItem(
                                        context = context,
                                        item = item,
                                        dek = activeDek,
                                        encryptLargeVideos = restoreSettingsRepo.encryptLargeVideos.value,
                                        loadedBodyText = bodyText,
                                    )
                                } finally {
                                    com.hanan_bhatti.cobalt.security.VaultCrypto.zeroize(activeDek)
                                }
                            } else {
                                com.hanan_bhatti.cobalt.security.VaultCrypto.zeroize(activeDek)
                                item
                            }
                            database.savedItemDao().insertItem(SavedItemEntity.fromDomainModel(finalItem))
                            if(note && selection.history && record.historyState!=null)sql.execSQL("INSERT OR REPLACE INTO note_history_state(noteId,state) VALUES(?,?)",arrayOf(id,record.historyState))
                            if(record.item.isDeleted) {
                                sql.execSQL("UPDATE saved_items SET isDeleted=1 WHERE id=?",arrayOf(id))
                                val now=System.currentTimeMillis()
                                sql.execSQL("INSERT OR REPLACE INTO trash_entries(itemId,deletedAt,expiresAt,undoOnly,purgeStarted) VALUES(?,?,?,0,0)",arrayOf<Any>(id,now,now+TrashPolicy.RETENTION_MS))
                            }
                            if(note && !finalItem.isEncrypted) {
                                val prefix=staged.getValue(name(record,"body")).inputStream().use {input->
                                    val out=java.io.ByteArrayOutputStream();val buffer=ByteArray(4096)
                                    while(out.size()<NoteSizePolicy.SEARCH_PREFIX_BYTES){val n=input.read(buffer,0,minOf(buffer.size,NoteSizePolicy.SEARCH_PREFIX_BYTES-out.size()));if(n<0)break;out.write(buffer,0,n)}
                                    out.toString("UTF-8")
                                }
                                database.savedItemDao().insertNoteSearch(com.hanan_bhatti.cobalt.data.local.NoteSearchEntity(id,item.title,prefix))
                            }
                            sql.execSQL("INSERT INTO backup_restore_map(source,destination) VALUES(?,?)",arrayOf(source,id))
                        }
                        if(note){persistence.store.committed(id,item.contentHash!!);NoteHistoryPersistence.publish(database,id);restoredNoteIds.add(id)}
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
        val remappedIds = mapping.filter { (oldId, newId) -> oldId != newId }
        if (restoredNoteIds.isNotEmpty() && remappedIds.isNotEmpty()) {
            val persistence = NotePersistence(context, database, noteStore)
            for (noteId in restoredNoteIds) {
                currentCoroutineContext().ensureActive()
                val entity = database.savedItemDao().getItemById(noteId) ?: continue
                val hash = entity.contentHash ?: continue
                if (entity.isDeleted || entity.byteLength > NoteSizePolicy.IMPORT_MAX_BYTES) continue
                val body = persistence.store.open(noteId, hash).use { it.readBytes().toString(Charsets.UTF_8) }
                val remapped = CobaltMentionParser.remapMentionIds(body, remappedIds)
                if (remapped != body) {
                    persistence.saveStream(entity.toDomainModel(), java.io.ByteArrayInputStream(remapped.toByteArray(Charsets.UTF_8)))
                }
            }
        }
        if(preferences) {
            phase("Restoring preferences")
            BackupPreferences.restore(context,checkpoint.preferences,selection.settings)
            if("Reminders" in selection.settings) {
                if(com.hanan_bhatti.cobalt.util.AdaptiveReminderStore(context).isRemindersEnabled)com.hanan_bhatti.cobalt.util.AdaptiveReminderWorker.schedule(context)
                else com.hanan_bhatti.cobalt.util.AdaptiveReminderWorker.cancel(context)
            }
            if("Screening" in selection.settings)com.hanan_bhatti.cobalt.media.recommendation.ScreeningWork.schedule(context,replace=true)
        }
        if(preferences && "Screening" in selection.settings && checkpoint.learning!=null)com.hanan_bhatti.cobalt.media.recommendation.ScreeningStore(context).restoreBackupLearning(checkpoint.learning,mapping)
        phase("Finishing restore")
        complete = true
        restored to skipped
        } finally { if (complete) { directory.listFiles().orEmpty().forEach { it.delete() }; directory.delete() } }
    }
    private fun equivalent(current:SavedItem,record:BackupRecord):Boolean {
        for((field,payload) in record.assets) {
            val path = when {
                field.startsWith("image_") -> {
                    val idx = field.removePrefix("image_").toIntOrNull() ?: return false
                    current.resolvedImageAttachments().getOrNull(idx)?.path ?: return false
                }
                field == "content" && current.type == SavedItemType.IMAGE && current.imageAttachments.isNotEmpty() ->
                    current.resolvedImageAttachments().firstOrNull()?.path ?: current.content
                field == "content" -> current.content
                else -> current.thumbnailPath ?: return false
            }
            val matches=runCatching {
                val input=if(path.startsWith('/'))File(path).inputStream()else context.contentResolver.openInputStream(android.net.Uri.parse(path)) ?: return false
                input.use {PrivateMarkdownStore.digest(it)}==payload.sha256
            }.getOrDefault(false)
            if(!matches)return false
        }
        fun normalize(item:SavedItem,hash:String?)=item.copy(
            content=if(item.type in setOf(SavedItemType.TEXT,SavedItemType.CODE,SavedItemType.IMAGE,SavedItemType.VIDEO))""else item.content,
            thumbnailPath=item.thumbnailPath?.takeUnless {it.startsWith('/') || it.startsWith("content://") || it.startsWith("file://")},
            imageAttachments=if(item.type == SavedItemType.IMAGE) item.imageAttachments.map { att ->
                att.copy(path=att.path.takeUnless {it.startsWith('/') || it.startsWith("content://") || it.startsWith("file://")}.orEmpty())
            } else item.imageAttachments,
            updatedAt=0,bodyLoaded=false,bodyLocation=if(item.type in setOf(SavedItemType.TEXT,SavedItemType.CODE))"FILE"else item.bodyLocation,
            contentHash=hash,isSynced=false,isBackedUp=false,isPendingBackup=false)
        return normalize(current,current.contentHash)==normalize(record.item,record.body?.sha256 ?: record.item.contentHash)
    }
}
