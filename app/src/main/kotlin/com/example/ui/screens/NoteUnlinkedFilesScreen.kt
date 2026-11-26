package com.example.ui.screens

import androidx.compose.ui.res.stringResource
import android.app.Activity
import android.content.Intent
import android.webkit.MimeTypeMap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.notes.*
import com.example.ui.components.*
import kotlinx.coroutines.*

@Composable
fun NoteUnlinkedFilesScreen(manager: NoteStorageManager, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var copies by remember { mutableStateOf<List<NoteStorageManager.UnlinkedCopy>>(emptyList()) }
    var report by remember { mutableStateOf<NoteStorageManager.Report?>(null) }
    var busy by remember { mutableStateOf(true) }
    var notice by remember { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf<NoteStorageManager.UnlinkedCopy?>(null) }
    var exporting by remember { mutableStateOf<NoteStorageManager.UnlinkedCopy?>(null) }
    var reviewing by remember { mutableStateOf<NoteStorageManager.UnlinkedReview?>(null) }
    suspend fun refresh() { copies = manager.unlinkedCopies(); report = manager.scan() }
    fun perform(action: suspend () -> String) {
        if (busy) return
        busy = true
        scope.launch {
            try { notice = action(); refresh() }
            catch (cancel: CancellationException) { throw cancel }
            catch (_: Exception) { notice = context.getString(com.example.R.string.storage_unattached_action_failed) }
            finally { busy = false }
        }
    }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val uri = if (result.resultCode == Activity.RESULT_OK) result.data?.data else null
        val copy = exporting
        exporting = null
        if (uri != null && copy != null) perform { manager.exportUnlinked(copy, uri); if (copy.media == null) context.getString(com.example.R.string.storage_unattached_markdown_exported) else context.getString(com.example.R.string.storage_unattached_file_exported) }
    }
    LaunchedEffect(manager) {
        try { refresh() }
        catch (cancel: CancellationException) { throw cancel }
        catch (_: Exception) { notice = context.getString(com.example.R.string.storage_unattached_load_failed) }
        finally { busy = false }
    }
    NoteSettingsPage(
        title = stringResource(com.example.R.string.storage_unattached_files),
        subtitle = stringResource(com.example.R.string.storage_files_outside_saved_items),
        onBack = onBack,
        itemSpacing = 2.dp,
        onRefresh = { perform { refresh(); context.getString(com.example.R.string.storage_unattached_refreshed) } },
        isRefreshing = busy
    ) {
        item {
            StorageActionCard(
                stringResource(com.example.R.string.storage_unattached_files),
                report?.let { formatNoteSize(context, it.unattached) },
                stringResource(com.example.R.string.storage_unattached_keep_hint),
                isLoading = report == null && busy
            )
        }
        item {
            val amount = report?.unlinkedRemovable ?: 0
            Button(
                onClick = { perform { reviewing = manager.reviewUnlinked(); context.getString(com.example.R.string.storage_unattached_review_ready) } },
                enabled = !busy && amount > 0,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
            ) {
                Text(if (amount > 0) stringResource(com.example.R.string.storage_unattached_review_size, formatNoteSize(context, amount)) else stringResource(com.example.R.string.storage_unattached_empty))
            }
        }
        notice?.let { text -> item { StorageMessage(text) } }
        item { Column(Modifier.padding(top = 22.dp)) {
            SettingsGroupLabel(stringResource(com.example.R.string.storage_unattached_review))
            Text(stringResource(R.string.note_unlinked_files_screen_showing_up_to_200_files_cleanup_reviews_all_eligible_fi), Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } }
        if (copies.isEmpty() && busy) {
            items(3) { index ->
                SkeletonStorageRow(shape = connectedPillShape(index, 3), hasBadge = true, badgeWidth = 46.dp)
            }
        }
        itemsIndexed(copies, key = { _, copy -> copy.key }) { index, copy ->
            var menu by remember(copy.key) { mutableStateOf(false) }
            Surface(
                shape = connectedPillShape(index, copies.size),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .combinedClickable(
                        enabled = !busy,
                        onClick = { menu = true },
                        onLongClick = { menu = true }
                    )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(id = if (copy.media != null) R.drawable.ic_nav_media_outline else R.drawable.ic_custom_text),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            copy.title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            stringResource(
                                when {
                                    copy.compressed -> com.example.R.string.storage_unattached_compressed_size
                                    copy.media != null -> com.example.R.string.storage_unattached_media_size
                                    else -> com.example.R.string.storage_unattached_markdown_size
                                },
                                formatNoteSize(context, copy.bytes)
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Box {
                        IconButton(onClick = { menu = true }, enabled = !busy) {
                            Icon(
                                painterResource(R.drawable.ic_custom_more_vert),
                                contentDescription = stringResource(R.string.note_unlinked_files_screen_a11y_file_actions),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                            )
                        }
                        NoteContextMenu(menu, { menu = false }) {
                            if (copy.recoverable) NoteContextAction(if (copy.media == null) stringResource(com.example.R.string.storage_unattached_recover_note) else stringResource(com.example.R.string.storage_unattached_recover_item), R.drawable.ic_custom_undo) {
                                menu = false; perform {
                                    if (manager.recoverUnlinked(copy)) context.getString(com.example.R.string.storage_unattached_item_recovered)
                                    else context.getString(com.example.R.string.storage_unattached_note_recovered)
                                }
                            }
                            NoteContextAction(if (copy.media == null) stringResource(com.example.R.string.storage_version_export) else stringResource(com.example.R.string.storage_unattached_export_file), R.drawable.ic_custom_export) {
                                menu = false; exporting = copy
                                val title = copy.title.filter { it.isLetterOrDigit() || it in " -_" }.take(60).ifBlank { "Recovered note" }
                                val mime = if (copy.media == null) "text/markdown" else
                                    MimeTypeMap.getSingleton().getMimeTypeFromExtension(copy.extension.lowercase()) ?: "application/octet-stream"
                                exporter.launch(Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                                    .setType(mime).putExtra(Intent.EXTRA_TITLE, "$title.${copy.extension}"))
                            }
                            NoteContextAction(stringResource(com.example.R.string.trash_delete), R.drawable.ic_custom_delete, destructive = true) { menu = false; deleting = copy }
                        }
                    }
                }
            }
        }
    }
    deleting?.let { copy -> ExpressiveAlertDialog(onDismissRequest = { deleting = null }, title = stringResource(com.example.R.string.storage_delete_unattached_title),
        text = { Text(stringResource(com.example.R.string.storage_delete_unattached_body, formatNoteSize(context, copy.bytes))) },
        confirmButtonText = stringResource(com.example.R.string.trash_delete), onConfirm = { deleting = null; perform {
            if (manager.removeUnlinked(copy)) context.getString(com.example.R.string.storage_unattached_file_removed) else context.getString(com.example.R.string.storage_unattached_file_in_use)
        } }, dismissButtonText = stringResource(com.example.R.string.common_cancel), onDismiss = { deleting = null }) }
    reviewing?.let { files -> ExpressiveAlertDialog(onDismissRequest = { reviewing = null }, title = stringResource(com.example.R.string.storage_clean_unattached_title),
        text = { Text(stringResource(com.example.R.string.storage_clean_unattached_body, files.count, formatNoteSize(context, files.bytes))) },
        confirmButtonText = stringResource(com.example.R.string.storage_unattached_delete_files), onConfirm = { reviewing = null; perform {
            val result = manager.cleanupUnlinked(files.bytes, files)
            context.resources.getQuantityString(
                com.example.R.plurals.storage_unattached_removed, result.files,
                result.files, formatNoteSize(context, result.bytes)
            )
        } }, dismissButtonText = stringResource(com.example.R.string.common_cancel), onDismiss = { reviewing = null }) }
}
