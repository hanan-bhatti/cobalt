package com.example.backup

import android.content.Context
import androidx.room.withTransaction
import com.example.data.local.AppDatabase
import com.example.data.local.CustomFolderEntity
import com.example.data.local.SavedItemEntity
import com.example.notes.NoteWriteLock
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.withLock

data class BackupJournalEntry(val sequence: Long, val entity: SavedItemEntity, val removed: Boolean)
data class BackupSourceSnapshot(val boundary: Long, val entries: List<BackupJournalEntry>, val folders: List<CustomFolderEntity>)
data class BackupRunProgress(val processed: Int, val total: Int, val saved: Int, val attention: Int)
data class BackupRunResult(val checkpoint: BackupCheckpoint, val recoveryBoundary: Long) {
    val complete get() = checkpoint.issues.isEmpty()
    val savedItems get() = checkpoint.records.count { !it.tombstone }
    val attentionItems get() = checkpoint.issues.map { it.itemId }.distinct().size
}

/** The same coordinator runs manual, scheduled and instrumented backups. A failed source never cancels other items. */
class BackupEngine(private val context: Context, private val database: AppDatabase, private val repo: BackupRepository,
    private val deviceId: String, private val policyVersion: Long, private val selection: BackupSelection,
    private val progress: (BackupRunProgress) -> Unit = {}, private val beforePublish: () -> Unit = {},
    private val phase: (String, Int, Int) -> Unit = { _, _, _ -> }) {
    private val journal = BackupJournal(database)
    private val exporter = BackupExporter(context, journal)

    suspend fun capture(): BackupSourceSnapshot = NoteWriteLock.mutex.withLock {
        database.withTransaction {
            BackupJournal.install(database.openHelper.writableDatabase)
            journal.enable()
            val boundary = journal.boundary()
            BackupSourceSnapshot(boundary, journal.entries(boundary), journal.folders(boundary))
        }
    }

    suspend fun run(full: Boolean, after: Long = 0): BackupRunResult {
        phase("Preparing items", 0, 0)
        val source = capture()
        val created = System.currentTimeMillis()
        val preferences = BackupPreferences.export(context, selection.settings)
        val selected = source.entries.filter { !it.removed && selection.includes(it.entity.toDomainModel()) }
        val folders = source.folders.filter { it.name !in selection.excludedFolders &&
            (selection.allFolders || it.name in selection.folders || selected.any { row -> it.name in row.entity.toDomainModel().folders }) }
        val base = BackupCheckpoint(repositoryId = repo.repositoryId, deviceId = deviceId,
            deviceName = android.os.Build.MODEL.take(100), created = created, boundary = source.boundary,
            policyVersion = policyVersion, selection = selection, records = emptyList(), folders = folders,
            preferences = preferences, kind = if (full) "snapshot" else "recovery", selectedItems = selected.size)
        phase("Reading saved backup index", 0, 0)
        val previous = repo.checkpoints(deviceId, verifyPayloads = true).firstOrNull { it.second.complete }?.second
            ?.takeIf { it.policyVersion == policyVersion }
        val old = previous?.records.orEmpty().associateBy { it.item.id }
        repo.recoveryState(base)
        val work = selected.filter { full || it.sequence > after }
        val records = ArrayList<BackupRecord>()
        val issues = ArrayList<BackupIssue>()
        var done = 0
        var draftCount = 0
        fun report() = progress(BackupRunProgress(done, work.size + draftCount, records.count { !it.tombstone },
            issues.map { it.itemId }.distinct().size))
        phase("Copying items", 0, 0)
        report()
        // Removal records are invisible bookkeeping, not additional library items in progress.
        for (entry in source.entries.filter { (it.removed || !selection.includes(it.entity.toDomainModel())) && it.sequence > after }) {
            currentCoroutineContext().ensureActive()
            val item = com.example.data.model.SavedItem(id = entry.entity.id, type = entry.entity.toDomainModel().type,
                title = "", content = "", timestamp = 0, updatedAt = 0, isDeleted = true)
            repo.writeRecord(deviceId, policyVersion, BackupRecord(entry.sequence, item, tombstone = true))
        }
        for (entry in work) {
            currentCoroutineContext().ensureActive()
            val item = entry.entity.toDomainModel()
            try {
                val record = exporter.export(repo, entry.sequence, entry.entity, selection, old[item.id])
                repo.verify(record)
                repo.writeRecord(deviceId, policyVersion, record)
                records.add(record)
                issues.addAll(record.issues)
            } catch (failure: BackupSourceException) {
                val earlier = old[item.id]
                val issue = exporter.issue(entry.sequence, item, failure.code, failure.part, earlier != null)
                issues.add(issue)
                if (earlier != null) {
                    val retained = earlier.copy(sequence = entry.sequence, issues = listOf(issue))
                    repo.verify(retained)
                    repo.writeRecord(deviceId, policyVersion, retained)
                    records.add(retained)
                }
            }
            done++
            report()
        }
        if (selection.drafts) {
            phase("Copying recovery drafts", 0, 0)
            val drafts = BackupDrafts(context, database).apply { repoDevice = deviceId; repoPolicy = policyVersion }
            records.addAll(drafts.export(repo, source.boundary, selection))
            issues.addAll(drafts.issues)
            draftCount = drafts.selectedItems
            done += draftCount
            report()
        }
        val checkpoint = base.copy(complete = full && issues.isEmpty(), records = records, issues = issues,
            selectedItems = selected.size + draftCount,
            learning = if ("Screening" in selection.settings)
                com.example.media.recommendation.ScreeningStore(context).backupLearning(records.map { it.item.id }.toSet()) else null)
        beforePublish()
        currentCoroutineContext().ensureActive()
        // Authenticate all referenced content before publication; mere file existence is insufficient.
        repo.verifyAll(records) { done, total -> phase("Verifying saved files", done, total) }
        phase("Publishing backup index", 0, 0)
        repo.recoveryState(checkpoint)
        if (full) repo.writeCheckpoint(checkpoint, verifyPayloads = false)
        val retryFrom = issues.filter { it.sequence > 0 }.minOfOrNull { it.sequence - 1 }
        return BackupRunResult(checkpoint, minOf(source.boundary, retryFrom ?: source.boundary))
    }
}
