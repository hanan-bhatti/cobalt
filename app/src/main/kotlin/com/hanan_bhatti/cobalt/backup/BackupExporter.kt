package com.hanan_bhatti.cobalt.backup

import android.content.Context
import android.net.Uri
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.data.local.SavedItemEntity
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.data.model.SavedItemType
import com.hanan_bhatti.cobalt.data.model.resolvedImageAttachments
import com.hanan_bhatti.cobalt.notes.NotePersistence
import kotlinx.coroutines.CancellationException
import org.json.JSONObject
import java.io.File
import java.io.InputStream

/** Exports user content. Disposable artwork, thumbnails and share-cache copies are not attachments. */
class BackupExporter(private val context: Context, private val journal: BackupJournal) {
    private val histories = LinkedHashMap<Long, String>()
    private var historyCharacters = 0
    internal fun beginRun() {
        histories.clear()
        historyCharacters = 0
    }
    private fun history(sequence: Long): String? {
        histories[sequence]?.let { return it }
        val value = journal.history(sequence) ?: return null
        if (value.length > 128 * 1024) return value
        while (histories.isNotEmpty() && (historyCharacters + value.length > 2 * 1024 * 1024 || histories.size >= 4096)) {
            val oldest = histories.entries.iterator()
            historyCharacters -= oldest.next().value.length
            oldest.remove()
        }
        histories[sequence] = value
        historyCharacters += value.length
        return value
    }

    companion object {
        fun localPath(path: String?): Boolean = path != null &&
            (path.startsWith('/') || path.startsWith("content://") || path.startsWith("file://"))
    }

    private fun primary(source: SavedItem): String? = when (source.type) {
        SavedItemType.IMAGE -> source.resolvedImageAttachments().firstOrNull()?.path?.takeIf(::localPath)
            ?: source.content.takeIf(::localPath)
            ?: source.thumbnailPath?.takeIf { localPath(it) && source.content.isBlank() }
        SavedItemType.VIDEO -> source.content.takeIf(::localPath)
        SavedItemType.AUDIO -> source.thumbnailPath?.takeIf(::localPath) ?: source.content.takeIf(::localPath)
        else -> null
    }
    private fun attachmentEntries(source: SavedItem): List<Pair<String, String>> {
        if (source.type == SavedItemType.IMAGE && source.imageAttachments.isNotEmpty()) {
            return source.resolvedImageAttachments().mapIndexedNotNull { index, att ->
                att.path.takeIf(::localPath)?.let { path ->
                    val field = if (index == 0) "content" else "image_$index"
                    field to path
                }
            }
        }
        val single = primary(source) ?: return emptyList()
        val field = if (source.type == SavedItemType.AUDIO) "thumbnail" else "content"
        return listOf(field to single)
    }
    private fun fingerprint(path: String?): String? = path?.takeIf { it.startsWith('/') }?.let { value ->
        File(value).takeIf { it.isFile }?.let { file ->
            BackupCrypto.sha("${file.canonicalPath}:${file.length()}:${file.lastModified()}".toByteArray())
        }
    }
    private fun combinedFingerprint(entries: List<Pair<String, String>>): String? {
        if (entries.isEmpty()) return null
        if (entries.size == 1) return fingerprint(entries[0].second)
        val parts = entries.map { (field, path) ->
            val fp = fingerprint(path) ?: return null
            "$field:$fp"
        }
        return BackupCrypto.sha(parts.joinToString("|").toByteArray())
    }
    internal fun unchanged(entity: SavedItemEntity, previous: BackupRecord, selection: BackupSelection): Boolean {
        val entries = attachmentEntries(entity.toDomainModel())
        return !selection.attachments || entries.isEmpty() || previous.sourceFingerprint != null &&
            previous.sourceFingerprint == combinedFingerprint(entries)
    }
    /** Known source bytes make progress useful for a single large attachment. Unknown URI sizes use item counts. */
    internal fun sourceBytes(sequence: Long, entity: SavedItemEntity, selection: BackupSelection, bodyBytes: Long? = null, hasHistory: Boolean = true): Long? = runCatching {
        val source = entity.toDomainModel()
        val note = NotePersistence.isNote(source)
        var total = if (note) bodyBytes ?: if (entity.bodyLocation == "FILE") entity.byteLength else entity.content.toByteArray(Charsets.UTF_8).size.toLong() else 0L
        if (selection.attachments) {
            for ((_, path) in attachmentEntries(source)) {
                if (!path.startsWith('/')) return null
                val file = File(path)
                if (!file.isFile) return null
                total = Math.addExact(total, file.length())
            }
        }
        if (selection.history && note && hasHistory) history(sequence)?.let { state ->
            val json = JSONObject(state)
            val seen = hashSetOf(entity.contentHash)
            for (stack in listOf("undo", "redo")) {
                val array = json.getJSONArray(stack)
                repeat(array.length()) { index -> for (side in listOf("before", "after")) {
                    val generation = array.getJSONObject(index).getJSONObject(side)
                    if (seen.add(generation.getString("hash"))) total = Math.addExact(total, generation.getLong("bytes"))
                } }
            }
        }
        total.takeIf { it >= 0 }
    }.getOrNull()

    private fun body(sequence: Long, entity: SavedItemEntity, hash: String? = entity.contentHash,
        part: String = "body"): InputStream = try {
        BackupSourceInputStream(journal.body(sequence, entity, context, hash), part)
    } catch (cancel: CancellationException) { throw cancel } catch (failure: Exception) {
        throw BackupSourceException(if (part == "history") "history_missing" else "body_missing", part, failure)
    }

    private fun exportBody(repo: BackupRepository, sequence: Long, entity: SavedItemEntity,
        hash: String?, bytes: Long?, part: String = "body"): BackupPayload {
        repo.reusePayload(hash, bytes)?.let { return it }
        val tree = try { hash?.let { journal.treeBody(sequence, it) } }
            catch (cancel: CancellationException) { throw cancel }
            catch (failure: Exception) {
                throw BackupSourceException(if (part == "history") "history_missing" else "body_missing", part, failure)
            }
        if (tree != null) {
            if (bytes != null && tree.second.bytes != bytes) throw BackupSourceException("source_changed", part)
            return repo.uploadTree(tree.first, tree.second, part)
        }
        return body(sequence, entity, hash, part).use { repo.upload(it, hash, bytes) }
    }

    private fun attachment(path: String, itemId: String? = null, fieldTag: String? = null): InputStream = try {
        val input = if (path.startsWith('/')) {
            val file = File(path)
            val dek = com.hanan_bhatti.cobalt.security.SessionLockManager.currentDek()
            if (com.hanan_bhatti.cobalt.security.VaultCrypto.isFileEncrypted(file)) {
                val key = dek ?: throw BackupStateException(R.string.backup_unlock_required_for_locked_items)
                val tag = when (fieldTag) {
                    "thumbnail" -> "thumb"
                    "content" -> "media"
                    else -> fieldTag?.let { if (it.startsWith("image-")) "att_${it.removePrefix("image-")}" else it } ?: "media"
                }
                val aad = "cobalt/file/v1/${itemId.orEmpty()}/$tag".toByteArray(Charsets.UTF_8)
                val plain = com.hanan_bhatti.cobalt.security.VaultCrypto.decryptFileToBytes(file, key, aad)
                    ?: throw BackupSourceException("attachment_missing", "attachment")
                java.io.ByteArrayInputStream(plain)
            } else {
                file.inputStream()
            }
        } else {
            context.contentResolver.openInputStream(Uri.parse(path)) ?: throw java.io.FileNotFoundException()
        }
        BackupSourceInputStream(input, "attachment")
    } catch (cancel: CancellationException) { throw cancel } catch (failure: BackupStateException) { throw failure } catch (failure: Exception) {
        throw BackupSourceException("attachment_missing", "attachment", failure)
    }

    fun issue(sequence: Long, item: SavedItem, code: String, part: String, previousCopy: Boolean = false) =
        BackupIssue(item.id, item.title.trim().take(160), code, part, sequence, previousCopy)

    fun export(repo: BackupRepository, sequence: Long, entity: SavedItemEntity, selection: BackupSelection,
        previous: BackupRecord? = null, hasHistory: Boolean = true): BackupRecord {
        val rawSource = entity.toDomainModel()
        val source = if (rawSource.isEncrypted) {
            val dek = com.hanan_bhatti.cobalt.security.SessionLockManager.currentDek()
                ?: throw BackupStateException(R.string.backup_unlock_required_for_locked_items)
            com.hanan_bhatti.cobalt.security.ItemEncryptionManager
                .decryptItemInMemory(context, rawSource, dek)
                .copy(isEncrypted = false, encryptedPayload = null)
        } else {
            rawSource
        }
        val note = NotePersistence.isNote(source)
        if (note && entity.bodyMissing) throw BackupSourceException("body_missing", "body")
        val payload = if (note) {
            if (rawSource.isEncrypted && rawSource.bodyLocation == "FILE") {
                val bytes = source.content.toByteArray(Charsets.UTF_8)
                java.io.ByteArrayInputStream(bytes).use { repo.upload(it, null, bytes.size.toLong()) }
            } else {
                val bytes = if (entity.bodyLocation == "FILE") entity.byteLength else null
                exportBody(repo, sequence, entity, entity.contentHash, bytes)
            }
        } else null
        val assets = LinkedHashMap<String, BackupPayload>()
        val issues = ArrayList<BackupIssue>()
        val attachmentList = attachmentEntries(source)
        val sourceFingerprint = combinedFingerprint(attachmentList)
        val extensions = LinkedHashMap<String, String>()
        if (selection.attachments && attachmentList.isNotEmpty()) {
            val allFingerprintsUnchanged = sourceFingerprint != null && sourceFingerprint == previous?.sourceFingerprint
            for ((field, path) in attachmentList) {
                val entryFingerprint = fingerprint(path)
                try {
                    val bytes = if (path.startsWith('/')) File(path).length() else null
                    val previousAsset = previous?.assets?.get(field)?.takeIf {
                        allFingerprintsUnchanged || (attachmentList.size == 1 && entryFingerprint != null && entryFingerprint == previous.sourceFingerprint)
                    }
                    val expected = if (path.startsWith('/') && !com.hanan_bhatti.cobalt.security.VaultCrypto.isFileEncrypted(File(path))) bytes else null
                    val saved = previousAsset?.let { repo.reusePayload(it.sha256, expected) }
                        ?: attachment(path, source.id, field).use { input -> repo.upload(input, expectedBytes = expected) }
                    if (saved.bytes == 0L) throw BackupSourceException("attachment_missing", "attachment")
                    if (entryFingerprint != fingerprint(path)) throw BackupSourceException("source_changed", "attachment")
                    assets[field] = saved
                    val name = if (path.startsWith('/')) path else Uri.parse(path).lastPathSegment.orEmpty()
                    File(name).extension.lowercase().takeIf { it.matches(Regex("[a-z0-9]{1,10}")) }?.let { ext ->
                        extensions[field] = ext
                    }
                } catch (failure: BackupSourceException) {
                    previous?.assets?.get(field)?.let { old ->
                        try { repo.restore(old, BackupRepository.discardOutput); assets[field] = old }
                        catch (damage: Exception) { if (!isBackupCorruption(damage)) throw damage }
                    }
                    issues.add(issue(sequence, source, failure.code, "attachment", field in assets))
                }
            }
        }
        // Audio lives in thumbnailPath in current saves, and in content in some older libraries.
        // Neither duplicate image aliases nor generated previews need a second payload.
        var historyState: String? = null
        val histories = ArrayList<BackupHistory>()
        if (selection.history && note && hasHistory) {
            try {
                val state = history(sequence)
                if (state != null) {
                    data class Generation(val hash: String, val preview: String, val bytes: Long)
                    val generations: List<Generation> = try {
                        val json = JSONObject(state)
                        require(json.getInt("version") == 1)
                        buildList<Generation> {
                            val seen = HashSet<String>()
                            for (stack in listOf("undo", "redo")) {
                                val array = json.getJSONArray(stack)
                                require(array.length() <= 10)
                                repeat(array.length()) { index ->
                                    for (side in listOf("before", "after")) {
                                        val generation = array.getJSONObject(index).getJSONObject(side)
                                        val hash = generation.getString("hash")
                                        require(BackupRepository.validDigest(hash))
                                        if (hash != payload?.sha256 && seen.add(hash)) {
                                            add(Generation(hash, generation.getString("preview"), generation.getLong("bytes")))
                                        }
                                    }
                                }
                            }
                        }
                    } catch (failure: Exception) { throw BackupSourceException("history_missing", "history", failure) }
                    for (generation in generations) {
                        val saved = exportBody(repo, sequence, entity, generation.hash, generation.bytes, "history")
                        histories.add(BackupHistory(generation.hash, generation.preview, saved))
                    }
                    historyState = state
                }
            } catch (failure: BackupSourceException) {
                histories.clear()
                issues.add(issue(sequence, source, "history_missing", "history"))
            }
        }
        val media = source.type in setOf(SavedItemType.IMAGE, SavedItemType.VIDEO, SavedItemType.AUDIO)
        val exportedAttachments = if (source.type == SavedItemType.IMAGE && source.imageAttachments.isNotEmpty()) {
            source.resolvedImageAttachments().map { att ->
                att.copy(path = if (localPath(att.path)) "" else att.path)
            }
        } else {
            emptyList()
        }
        val item = source.copy(
            content = if (note || media && localPath(source.content)) "" else source.content,
            thumbnailPath = source.thumbnailPath?.takeUnless(::localPath),
            imageAttachments = exportedAttachments,
            folders = source.folders.filter { it !in selection.excludedFolders && (selection.allFolders || it in selection.folders) },
            isSynced = false, isBackedUp = false, isPendingBackup = false, bodyLoaded = false,
            bodyLocation = if (note) "FILE" else source.bodyLocation,
            contentHash = payload?.sha256 ?: source.contentHash, byteLength = payload?.bytes ?: source.byteLength,
            isUnavailable = media && attachmentList.isNotEmpty() && selection.attachments && assets.isEmpty()
        )
        val mergedExtensions = buildMap {
            previous?.assetExtensions.orEmpty().filterKeys { it in assets }.forEach { (k, v) -> put(k, v) }
            extensions.filterKeys { it in assets }.forEach { (k, v) -> put(k, v) }
        }
        return BackupRecord(sequence, item, payload, assets, histories, historyState, issues = issues,
            assetExtensions = mergedExtensions,
            sourceFingerprint = sourceFingerprint)
    }
}
