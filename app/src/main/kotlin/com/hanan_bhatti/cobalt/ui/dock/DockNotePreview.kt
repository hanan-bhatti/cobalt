package com.hanan_bhatti.cobalt.ui.dock

import android.content.Context
import com.hanan_bhatti.cobalt.data.local.AppDatabase
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.notes.LegacyBodyInputStream
import com.hanan_bhatti.cobalt.notes.PrivateMarkdownStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.Reader

internal data class DockNotePreviewResult(
    val text: String,
    val isTruncated: Boolean
)

/** Detail-only bounded read. Recent cards continue to use Room's short projections. */
internal suspend fun loadDockNotePreview(context: Context, item: SavedItem): DockNotePreviewResult = withContext(Dispatchers.IO) {
    val stream = if (item.bodyLocation == "FILE" && item.contentHash != null) {
        PrivateMarkdownStore(context).open(item.id, item.contentHash)
    } else LegacyBodyInputStream(AppDatabase.getDatabase(context).savedItemDao(), item.id)
    stream.reader(Charsets.UTF_8).use(::readDockPreviewResult)
}

internal fun readDockPreview(reader: Reader): String = readDockPreviewResult(reader).text

internal fun readDockPreviewResult(reader: Reader): DockNotePreviewResult {
    val buffer = CharArray(DOCK_NOTE_PREVIEW_CHARACTERS)
    var count = 0
    while (count < buffer.size) {
        val read = reader.read(buffer, count, buffer.size - count)
        if (read < 0) break
        if (read == 0) break
        count += read
    }
    var hasMoreChars = count == buffer.size && reader.read() != -1
    // Do not end a preview halfway through an emoji.
    if (count > 0 && buffer[count - 1].isHighSurrogate()) {
        count--
        hasMoreChars = true
    }
    val text = String(buffer, 0, count)
    var lines = 0
    for (index in text.indices) {
        if (text[index] == '\n' || (text[index] == '\r' && text.getOrNull(index + 1) != '\n')) {
            if (++lines == DOCK_NOTE_PREVIEW_LINES) {
                val truncatedAtLine = index + 1 < text.length || hasMoreChars
                return DockNotePreviewResult(text.substring(0, index + 1), truncatedAtLine)
            }
        }
    }
    return DockNotePreviewResult(text, hasMoreChars)
}

internal const val DOCK_NOTE_PREVIEW_CHARACTERS = 4096
internal const val DOCK_NOTE_PREVIEW_LINES = 120
