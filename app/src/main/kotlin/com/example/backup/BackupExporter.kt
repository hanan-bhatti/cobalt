package com.example.backup

import android.content.Context
import android.net.Uri
import com.example.data.local.SavedItemEntity
import com.example.data.model.SavedItem
import com.example.data.model.SavedItemType
import com.example.notes.NotePersistence
import kotlinx.coroutines.CancellationException
import org.json.JSONObject
import java.io.File
import java.io.InputStream

/** Exports user content. Disposable artwork, thumbnails and share-cache copies are not attachments. */
class BackupExporter(private val context: Context, private val journal: BackupJournal) {
    companion object {
        fun localPath(path: String?): Boolean = path != null &&
            (path.startsWith('/') || path.startsWith("content://") || path.startsWith("file://"))
    }

    private fun primary(source: SavedItem): String? = when (source.type) {
        SavedItemType.IMAGE -> source.content.takeIf(::localPath)
            ?: source.thumbnailPath?.takeIf { localPath(it) && source.content.isBlank() }
        SavedItemType.VIDEO -> source.content.takeIf(::localPath)
        SavedItemType.AUDIO -> source.thumbnailPath?.takeIf(::localPath) ?: source.content.takeIf(::localPath)
        else -> null
    }
    private fun fingerprint(path: String?): String? = path?.takeIf { it.startsWith('/') }?.let { value ->
        File(value).takeIf { it.isFile }?.let { file ->
            BackupCrypto.sha("${file.canonicalPath}:${file.length()}:${file.lastModified()}".toByteArray())
        }
    }
    internal fun unchanged(entity: SavedItemEntity, previous: BackupRecord, selection: BackupSelection): Boolean {
        val path = primary(entity.toDomainModel())
        return !selection.attachments || path == null || previous.sourceFingerprint != null &&
            previous.sourceFingerprint == fingerprint(path)
    }
    /** Known source bytes make progress useful for a single large attachment. Unknown URI sizes use item counts. */
    internal fun sourceBytes(sequence: Long, entity: SavedItemEntity, selection: BackupSelection): Long? = runCatching {
        val source = entity.toDomainModel()
        val note = NotePersistence.isNote(source)
        var total = if (note) if (entity.bodyLocation == "FILE") entity.byteLength else entity.content.toByteArray(Charsets.UTF_8).size.toLong() else 0L
        if (selection.attachments) primary(source)?.let { path ->
            if (!path.startsWith('/')) return null
            val file = File(path)
            if (!file.isFile) return null
            total = Math.addExact(total, file.length())
        }
        if (selection.history && note) journal.history(sequence)?.let { state ->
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

    private fun attachment(path: String): InputStream = try {
        val input = if (path.startsWith('/')) File(path).inputStream() else
            context.contentResolver.openInputStream(Uri.parse(path)) ?: throw java.io.FileNotFoundException()
        BackupSourceInputStream(input, "attachment")
    } catch (cancel: CancellationException) { throw cancel } catch (failure: Exception) {
        throw BackupSourceException("attachment_missing", "attachment", failure)
    }

    fun issue(sequence: Long, item: SavedItem, code: String, part: String, previousCopy: Boolean = false) =
        BackupIssue(item.id, item.title.trim().take(160).ifBlank { "Untitled item" }, code, part, sequence, previousCopy)

    fun export(repo: BackupRepository, sequence: Long, entity: SavedItemEntity, selection: BackupSelection,
        previous: BackupRecord? = null): BackupRecord {
        val source = entity.toDomainModel()
        val note = NotePersistence.isNote(source)
        if (note && entity.bodyMissing) throw BackupSourceException("body_missing", "body")
        val payload = if (note) body(sequence, entity).use {
            repo.upload(it, entity.contentHash, if (entity.bodyLocation == "FILE") entity.byteLength else null)
        } else null
        val assets = LinkedHashMap<String, BackupPayload>()
        val issues = ArrayList<BackupIssue>()
        val primary = primary(source)
        val sourceFingerprint = fingerprint(primary)
        val field = if (source.type == SavedItemType.AUDIO) "thumbnail" else "content"
        if (selection.attachments && primary != null) {
            try {
                val saved = attachment(primary).use { input ->
                    repo.upload(input, expectedBytes = if (primary.startsWith('/')) File(primary).length() else null)
                }
                if (saved.bytes == 0L) throw BackupSourceException("attachment_missing", "attachment")
                if (sourceFingerprint != fingerprint(primary)) throw BackupSourceException("source_changed", "attachment")
                assets[field] = saved
            } catch (failure: BackupSourceException) {
                previous?.assets?.get(field)?.let { old ->
                    try { repo.restore(old, BackupRepository.discardOutput); assets[field] = old }
                    catch (damage: Exception) { if (!isBackupCorruption(damage)) throw damage }
                }
                issues.add(issue(sequence, source, failure.code, "attachment", field in assets))
            }
        }
        // Audio lives in thumbnailPath in current saves, and in content in some older libraries.
        // Neither duplicate image aliases nor generated previews need a second payload.
        var historyState: String? = null
        val histories = ArrayList<BackupHistory>()
        if (selection.history && note) {
            try {
                val state = journal.history(sequence)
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
                        val saved = body(sequence, entity, generation.hash, "history").use {
                            repo.upload(it, generation.hash, generation.bytes)
                        }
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
        val item = source.copy(
            content = if (note || media && localPath(source.content)) "" else source.content,
            thumbnailPath = source.thumbnailPath?.takeUnless(::localPath),
            folders = source.folders.filter { it !in selection.excludedFolders && (selection.allFolders || it in selection.folders) },
            isSynced = false, isBackedUp = false, isPendingBackup = false, bodyLoaded = false,
            bodyLocation = if (note) "FILE" else source.bodyLocation,
            contentHash = payload?.sha256 ?: source.contentHash, byteLength = payload?.bytes ?: source.byteLength,
            isUnavailable = media && primary != null && selection.attachments && assets.isEmpty()
        )
        val extension = primary?.let { path ->
            val name = if (path.startsWith('/')) path else Uri.parse(path).lastPathSegment.orEmpty()
            File(name).extension.lowercase().takeIf { it.matches(Regex("[a-z0-9]{1,10}")) }
        }
        return BackupRecord(sequence, item, payload, assets, histories, historyState, issues = issues,
            assetExtensions = if (extension != null && field in assets) mapOf(field to extension) else previous?.assetExtensions.orEmpty().filterKeys { it in assets },
            sourceFingerprint = sourceFingerprint)
    }
}
