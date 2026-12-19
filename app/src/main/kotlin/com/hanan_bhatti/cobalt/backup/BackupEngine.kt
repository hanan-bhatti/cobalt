package com.hanan_bhatti.cobalt.backup

import android.content.Context
import androidx.room.withTransaction
import com.hanan_bhatti.cobalt.data.local.AppDatabase
import com.hanan_bhatti.cobalt.data.local.CustomFolderEntity
import com.hanan_bhatti.cobalt.data.local.SavedItemEntity
import com.hanan_bhatti.cobalt.notes.NoteWriteLock
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.withLock

data class BackupJournalEntry(val sequence: Long, val entity: SavedItemEntity, val removed: Boolean, val bodyBytes: Long? = null, val hasHistory: Boolean = true)
data class BackupSourceSnapshot(val boundary: Long, val entries: List<BackupJournalEntry>, val folders: List<CustomFolderEntity>)
data class BackupRunProgress(val processed: Int, val total: Int, val saved: Int, val attention: Int,
    val processedBytes: Long = 0, val totalBytes: Long = 0, val sourceBoundary: Long = 0)
data class BackupRunResult(val checkpoint: BackupCheckpoint, val recoveryBoundary: Long, val unchanged: Boolean = false) {
    val complete get() = checkpoint.issues.isEmpty()
    val savedItems get() = checkpoint.records.count { !it.tombstone }
    val attentionItems get() = checkpoint.issues.map { it.itemId }.distinct().size
}

/** The same coordinator runs manual, scheduled and instrumented backups. A failed source never cancels other items. */
class BackupEngine(private val context: Context, private val database: AppDatabase, private val repo: BackupRepository,
    private val deviceId: String, private val policyVersion: Long, private val selection: BackupSelection,
    private val progress: (BackupRunProgress) -> Unit = {}, private val beforePublish: () -> Unit = {},
    private val allowNoop: Boolean = true,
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
        if (com.hanan_bhatti.cobalt.security.SessionLockManager.state.value.isDecoyMode) {
            throw BackupStateException(com.hanan_bhatti.cobalt.R.string.backup_disabled_in_decoy_mode)
        }
        repo.beginBackupRun()
        exporter.beginRun()
        phase("Preparing items", 0, 0)
        val source = capture()
        if (source.entries.any { !it.removed && it.entity.isEncrypted } &&
            com.hanan_bhatti.cobalt.security.SessionLockManager.currentDek() == null) {
            throw BackupStateException(com.hanan_bhatti.cobalt.R.string.backup_unlock_required_for_locked_items)
        }
        val created = System.currentTimeMillis()
        val preferences = BackupPreferences.export(context, selection.settings)
        val selected = source.entries.filter { !it.removed && selection.includes(it.entity.toDomainModel()) }
        val draftSource = BackupDrafts(context, database)
        val draftFingerprint = if (selection.drafts) draftSource.fingerprint(selection) else null
        val selectedFolders = if (selection.allFolders) emptySet() else selected.flatMap { it.entity.toDomainModel().folders }.toSet()
        val folders = source.folders.filter { it.name !in selection.excludedFolders &&
            (selection.allFolders || it.name in selection.folders || it.name in selectedFolders) }
        val base = BackupCheckpoint(repositoryId = repo.repositoryId, deviceId = deviceId,
            deviceName = android.os.Build.MODEL.take(100), created = created, boundary = source.boundary,
            policyVersion = policyVersion, selection = selection, records = emptyList(), folders = folders,
            preferences = preferences, kind = if (full) "snapshot" else "recovery", selectedItems = selected.size, draftFingerprint = draftFingerprint)
        phase("Reading saved backup index", 0, 0)
        val previous = repo.checkpoints(deviceId, verifyPayloads = false, newestCompleteOnly = true).firstOrNull { it.second.complete }?.second
            ?.takeIf { it.policyVersion == policyVersion }
        val old = previous?.records.orEmpty().associateBy { it.item.id }
        val learning = if ("Screening" in selection.settings)
            com.hanan_bhatti.cobalt.media.recommendation.ScreeningStore(context).backupLearning(selected.map { it.entity.id }.toSet()) else null
        val plannedDrafts = if (selection.drafts) draftSource.inventoryItems().count(selection::includes) else 0
        if (allowNoop && full && previous != null && previous.selection == selection && repo.warnings.isEmpty() &&
            previous.records.none { it.tombstone || it.issues.isNotEmpty() } &&
            (!selection.drafts || draftFingerprint != null) && previous.draftFingerprint == draftFingerprint &&
            previous.records.filterNot { it.draft }.associate { it.item.id to it.sequence } == selected.associate { it.entity.id to it.sequence } &&
            previous.folders == folders && previous.preferences == preferences && previous.learning == learning &&
            selected.all { entry -> old[entry.entity.id]?.let { exporter.unchanged(entry.entity, it, selection) } == true }) {
            // A no-op is not a checksum scan. The separate Check backup action reads all saved data.
            progress(BackupRunProgress(previous.selectedItems, previous.selectedItems, previous.selectedItems, 0, sourceBoundary = source.boundary))
            phase("Already up to date", previous.selectedItems, previous.selectedItems)
            return BackupRunResult(previous, source.boundary, unchanged = true)
        }
        repo.rememberPayloads(previous?.records.orEmpty())
        repo.recoveryState(base)
        val work = selected.filter { full || it.sequence > after }
        val records = ArrayList<BackupRecord>()
        val issues = ArrayList<BackupIssue>()
        var done = 0
        var draftCount = plannedDrafts
        var savedCount = 0
        val attentionItems = HashSet<String>()
        fun addRecord(record: BackupRecord) { records.add(record); if (!record.tombstone) savedCount++ }
        fun addIssues(newIssues: List<BackupIssue>) { issues.addAll(newIssues); newIssues.forEach { attentionItems.add(it.itemId) } }
        var processedBytes = 0L
        val sizes = work.map { exporter.sourceBytes(it.sequence, it.entity, selection, it.bodyBytes, it.hasHistory) }
        val totalBytes = sizes.filterNotNull().sum()
        fun report() = progress(BackupRunProgress(done, work.size + draftCount, savedCount,
            attentionItems.size, processedBytes.coerceAtMost(totalBytes), totalBytes, source.boundary))
        var lastReport = System.nanoTime()
        var remainingSourceBytes = 0L
        repo.sourceRead = { bytes ->
            if (remainingSourceBytes > 0) {
                val counted = minOf(bytes, remainingSourceBytes)
                remainingSourceBytes -= counted
                processedBytes = Math.addExact(processedBytes, counted)
                val now = System.nanoTime()
                if (now - lastReport >= 100_000_000L) {
                    report()
                    lastReport = now
                }
            }
        }
        // Recovery records are durable per-item receipts. Reuse only the exact journal
        // revision under this selection policy, and authenticate it before counting it.
        phase("Finding resumable items", 0, 0)
        val wanted = work.filter { entry -> old[entry.entity.id]?.let {
            it.sequence == entry.sequence && exporter.unchanged(entry.entity, it, selection) } != true }.map { it.sequence }.toSet()
        val receipts = repo.recovery(base.copy(complete = false), sequences = wanted).filter { !it.draft && !it.tombstone && it.issues.isEmpty() }
            .associateBy { it.item.id }
        repo.rememberPayloads(receipts.values.toList())
        val resumed = HashSet<String>()
        work.forEachIndexed { index, entry ->
            currentCoroutineContext().ensureActive()
            phase("Checking resumable items", index, work.size)
            val receipt = (receipts[entry.entity.id] ?: old[entry.entity.id])?.takeIf {
                it.sequence == entry.sequence && exporter.unchanged(entry.entity, it, selection) }
            if (receipt != null) {
                try {
                    repo.reuseVerifiedRecord(receipt)
                    addRecord(receipt)
                    resumed.add(entry.entity.id)
                    processedBytes = Math.addExact(processedBytes, sizes[index] ?: 0L)
                    done++
                    report()
                } catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
                catch (failure: Exception) { if (!isBackupCorruption(failure)) throw failure }
            }
        }
        phase("Copying items", 0, 0)
        report()
        // Removal records are invisible bookkeeping, not additional library items in progress.
        for (entry in source.entries.filter { (it.removed || !selection.includes(it.entity.toDomainModel())) && it.sequence > after }) {
            currentCoroutineContext().ensureActive()
            val item = com.hanan_bhatti.cobalt.data.model.SavedItem(id = entry.entity.id, type = entry.entity.toDomainModel().type,
                title = "", content = "", timestamp = 0, updatedAt = 0, isDeleted = true)
            repo.writeRecord(deviceId, policyVersion, BackupRecord(entry.sequence, item, tombstone = true))
        }
        for ((index, entry) in work.withIndex()) {
            remainingSourceBytes = sizes[index] ?: 0L
            if (entry.entity.id in resumed) continue
            currentCoroutineContext().ensureActive()
            val item = entry.entity.toDomainModel()
            try {
                val record = exporter.export(repo, entry.sequence, entry.entity, selection, old[item.id], entry.hasHistory)
                repo.verify(record)
                repo.writeRecord(deviceId, policyVersion, record)
                addRecord(record)
                addIssues(record.issues)
            } catch (failure: BackupSourceException) {
                val earlier = old[item.id]
                val issue = exporter.issue(entry.sequence, item, failure.code, failure.part, earlier != null)
                addIssues(listOf(issue))
                if (earlier != null) {
                    val retained = earlier.copy(sequence = entry.sequence, issues = listOf(issue))
                    repo.verify(retained)
                    repo.writeRecord(deviceId, policyVersion, retained)
                    addRecord(retained)
                }
            }
            done++
            report()
        }
        remainingSourceBytes = 0L
        if (selection.drafts) {
            phase("Copying recovery drafts", 0, 0)
            val drafts = BackupDrafts(context, database).apply { repoDevice = deviceId; repoPolicy = policyVersion }
            drafts.export(repo, source.boundary, selection) { finished, count ->
                draftCount = count
                done = work.size + finished
                report()
            }.forEach(::addRecord)
            addIssues(drafts.issues)
            draftCount = drafts.selectedItems
            done = work.size + draftCount
            report()
        }
        repo.flushRecords(deviceId, policyVersion)
        val checkpoint = base.copy(complete = full && issues.isEmpty(), records = records, issues = issues,
            selectedItems = selected.size + draftCount,
            draftFingerprint = draftFingerprint.takeIf { !selection.drafts || it == draftSource.fingerprint(selection) },
            learning = learning)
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
