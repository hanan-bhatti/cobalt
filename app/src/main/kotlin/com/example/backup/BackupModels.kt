package com.example.backup

import com.example.data.model.SavedItem
import com.example.data.model.SavedItemType
import com.example.data.local.CustomFolderEntity
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class BackupSelection(
    val types: Set<String> = SavedItemType.entries.map { it.name }.toSet(),
    val allFolders: Boolean = true,
    val folders: Set<String> = emptySet(),
    val excludedFolders: Set<String> = emptySet(),
    val unfiled: Boolean = true,
    val archived: Boolean = true,
    val attachments: Boolean = true,
    val trash: Boolean = false,
    val history: Boolean = true,
    val drafts: Boolean = false,
    val settings: Set<String> = BackupPreferences.groups.toSet()
) {
    fun includes(item: SavedItem): Boolean = item.type.name in types && (!item.isDeleted || trash) &&
        (!item.isArchived || archived) && item.folders.none { it in excludedFolders } &&
        (if (item.folders.isEmpty()) unfiled else allFolders || item.folders.any { it in folders })
}
@JsonClass(generateAdapter = true)
data class BackupDestination(val kind: String, val location: String, val username: String = "", val enabled: Boolean = true,
    val selection: BackupSelection = BackupSelection(), val lastBackup: Long = 0, val lastRecovery: Long = 0,
    val lastCheck: Long = 0, val bytes: Long = 0, val recoveredSequence: Long = 0, val acknowledged: Long = 0, val error: String = "",
    val label: String = "", val lastAttempt: Long = 0, val savedItems: Int = 0, val selectedItems: Int = 0,
    val attentionItems: Int = 0, val issues: List<BackupIssue> = emptyList(), val recoveredItems: Map<String, Long> = emptyMap(),
    val integrityAttention: Boolean = false)
@JsonClass(generateAdapter = true)
data class BackupConfig(val repositoryId: String = "", val deviceId: String = java.util.UUID.randomUUID().toString(),
    val automatic: Boolean = true, val chargingOnly: Boolean = false, val minimumBattery: Int = 30,
    val wifiOnly: Boolean = true, val intervalHours: Int = 24, val destinations: List<BackupDestination> = emptyList(),
    val policyVersion: Long = 1)
@JsonClass(generateAdapter = true)
data class BackupBlob(val id: String, val sha256: String, val bytes: Int, val packed: Boolean = false, val packId: String? = null, val offset: Int = 0)
@JsonClass(generateAdapter = true)
data class BackupPayload(val chunks: List<BackupBlob>, val bytes: Long, val sha256: String,
    val treePieces: List<String> = emptyList())
@JsonClass(generateAdapter = true)
data class BackupHistory(val hash: String, val preview: String, val body: BackupPayload)
@JsonClass(generateAdapter = true)
data class BackupRecord(val sequence: Long, val item: SavedItem, val body: BackupPayload? = null,
    val assets: Map<String, BackupPayload> = emptyMap(), val history: List<BackupHistory> = emptyList(), val historyState: String? = null,
    val draft: Boolean = false, val issues: List<BackupIssue> = emptyList(),
    val assetExtensions: Map<String, String> = emptyMap(), val tombstone: Boolean = false,
    val sourceFingerprint: String? = null)
@JsonClass(generateAdapter = true)
data class BackupIssue(val itemId: String, val title: String, val code: String, val part: String = "item",
    val sequence: Long = 0, val previousCopy: Boolean = false) {
    fun description(): String = when (code) {
        "body_missing" -> if (previousCopy) "The saved text could not be read. An earlier copy was kept. Reopen this note and retry." else "The saved text could not be read. Recover this note in Storage, then retry."
        "source_changed" -> "This file changed while copying. Its saved revision will be retried."
        "attachment_missing" -> if (previousCopy) "An attachment is unavailable. An earlier copy was kept. Reconnect or replace the file and retry." else "An attachment is unavailable. Its item details were saved. Reconnect or replace the file and retry."
        "history_missing" -> "The current note was saved. Some undo history is unavailable. Recover it or turn off history."
        "draft_missing" -> "This draft needs recovery. Open Storage to recover it, then retry."
        else -> "This item could not be read. Reopen it and retry. Other items were saved."
    }
}
@JsonClass(generateAdapter = true)
data class BackupCheckpoint(val version: Int = 1, val complete: Boolean = true, val repositoryId: String, val deviceId: String, val deviceName: String,
    val created: Long, val boundary: Long, val policyVersion: Long, val selection: BackupSelection,
    val records: List<BackupRecord>, val folders: List<CustomFolderEntity>, val preferences: Map<String, Map<String, BackupPreference>>,
    val learning: String? = null, val kind: String = if (complete) "snapshot" else "recovery",
    val selectedItems: Int = records.count { !it.tombstone }, val issues: List<BackupIssue> = emptyList(),
    val draftFingerprint: String? = null)
@JsonClass(generateAdapter = true)
data class BackupPreference(val type: String, val value: String)
@JsonClass(generateAdapter = true)
data class BackupProgress(val running: Boolean = false, val operation: String = "", val processed: Int = 0,
    val total: Int = 0, val copiedBytes: Long = 0, val message: String = "", val error: Boolean = false,
    val available: List<BackupCheckpoint> = emptyList(), val restoreSource: BackupDestination? = null,
    val restored: Int = 0, val skipped: Int = 0, val saved: Int = 0, val attention: Int = 0,
    val issues: List<BackupIssue> = emptyList(),
    val destination: String = "", val cloudTransfer: Boolean = false,
    val phase: String = "", val phaseStartedAt: Long = 0, val phaseStartProcessed: Int = 0, val phaseProcessed: Int = 0, val phaseTotal: Int = 0,
    val uploadedBytes: Long = 0, val uploadSent: Long = 0, val uploadTotal: Long = 0, val uploadBytesPerSecond: Long = 0,
    val transferUpdatedAt: Long = 0, val networkActivity: String = "", val transferDirection: String = "",
    val paused: Boolean = false, val completed: Boolean = false, val transferRun: Boolean = false,
    val userInitiated: Boolean = false, val sessionId: String = "", val destinationKey: String = "",
    val completedDestinations: Int = 0, val totalDestinations: Int = 1,
    val processedBytes: Long = 0, val totalBytes: Long = 0, val elapsedMillis: Long = 0,
    val sourceBoundary: Long = 0, val resumeFloor: Float = 0f, val full: Boolean = true,
    val checkRun: Boolean = false, val phaseStartBytes: Long = 0, val restoreRun: Boolean = false,
    val restoreReview: Boolean = false, val notificationId: Int = 7421, val warning: Boolean = false)
@JsonClass(generateAdapter = true)
data class BackupPersistedProgress(val repositoryId: String, val policyVersion: Long, val progress: BackupProgress)
@JsonClass(generateAdapter = true)
data class BackupRestoreRequest(val repositoryId: String, val source: BackupDestination,
    val checkpoint: BackupCheckpoint? = null, val selection: BackupSelection = BackupSelection(),
    val preferences: Boolean = true, val recent: Boolean = false)
data class BackupRestorePreview(val checkpoint: BackupCheckpoint, val warnings: List<String> = emptyList())
