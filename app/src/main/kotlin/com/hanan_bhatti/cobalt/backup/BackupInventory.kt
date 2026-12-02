package com.hanan_bhatti.cobalt.backup

import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.data.model.SavedItemType
import org.json.JSONArray

/** Only metadata is read for counts; note bodies, files and journal revisions are not library items. */
data class BackupInventoryRow(
    val id: String,
    val type: String,
    val foldersJson: String,
    val isArchived: Boolean,
    val isDeleted: Boolean
) {
    fun item() = SavedItem(
        id = id, type = runCatching { SavedItemType.valueOf(type.uppercase(java.util.Locale.ROOT)) }.getOrDefault(SavedItemType.TEXT), title = "", content = "",
        folders = runCatching { JSONArray(foldersJson).let { array -> List(array.length()) { array.getString(it) }.filter { it.isNotEmpty() } } }
            .getOrElse { foldersJson.removeSurrounding("[", "]").split(",").map { it.trim().removeSurrounding("\"") }.filter { it.isNotEmpty() } },
        isArchived = isArchived, isDeleted = isDeleted, timestamp = 0, updatedAt = 0
    )
}

data class BackupInventory(val items: List<SavedItem> = emptyList(), val ready: Boolean = false, val draftIds: Set<String> = emptySet()) {
    val libraryCount get() = items.count { !it.isDeleted && it.id !in draftIds }
    val trashCount get() = items.count { it.isDeleted }
    val draftCount get() = draftIds.size
    val unfiledCount get() = items.count { !it.isDeleted && it.id !in draftIds && it.folders.isEmpty() }
    fun selected(selection: BackupSelection) = items.count { selection.includes(it) && (it.id !in draftIds || selection.drafts) }
    fun typeCount(type: SavedItemType) = items.count { !it.isDeleted && it.id !in draftIds && it.type == type }
    fun folderCount(folder: String) = items.count { !it.isDeleted && it.id !in draftIds && folder in it.folders }
    fun selectedAcross(destinations: List<BackupDestination>): Int {
        val choices = destinations.filter { it.enabled }.map { it.selection }
        return items.count { item -> choices.any { it.includes(item) && (item.id !in draftIds || it.drafts) } }
    }
}
