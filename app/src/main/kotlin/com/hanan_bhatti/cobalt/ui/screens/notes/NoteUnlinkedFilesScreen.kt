package com.hanan_bhatti.cobalt.ui.screens.notes

import android.app.Activity
import android.content.Intent
import android.webkit.MimeTypeMap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.notes.*
import com.hanan_bhatti.cobalt.ui.theme.*
import kotlinx.coroutines.*
import java.io.File
import com.hanan_bhatti.cobalt.ui.components.common.ExpressiveAlertDialog
import com.hanan_bhatti.cobalt.ui.components.notes.ClearUnlinkedStorageBottomSheet
import com.hanan_bhatti.cobalt.ui.components.notes.LocalStorageFeedback
import com.hanan_bhatti.cobalt.ui.components.notes.NoteContextAction
import com.hanan_bhatti.cobalt.ui.components.notes.NoteContextMenu
import com.hanan_bhatti.cobalt.ui.components.notes.NoteSettingsPage
import com.hanan_bhatti.cobalt.ui.components.notes.StorageActionCard
import com.hanan_bhatti.cobalt.ui.components.notes.formatNoteSize
import com.hanan_bhatti.cobalt.ui.components.notes.showMessage
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsActionItem
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsGroup
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsGroupLabel
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsIconBadge
import com.hanan_bhatti.cobalt.ui.components.settings.connectedPillShape

private val UnlinkedImageExtensions = setOf("jpg", "jpeg", "png", "webp", "gif", "heic", "heif", "avif")
private val UnlinkedVideoExtensions = setOf("mp4", "mkv", "mov", "webm", "m4v", "3gp")
private val UnlinkedAudioExtensions = setOf("m4a", "mp3", "wav", "ogg", "aac", "flac", "opus")

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NoteUnlinkedFilesScreen(manager: NoteStorageManager, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val showFeedback = LocalStorageFeedback.current
    val colors = MaterialTheme.colorScheme

    var copies by remember { mutableStateOf<List<NoteStorageManager.UnlinkedCopy>>(emptyList()) }
    var loaded by remember { mutableStateOf(false) }
    var report by remember { mutableStateOf(manager.overview.value) }
    var busy by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<NoteStorageManager.UnlinkedCopy?>(null) }
    var exporting by remember { mutableStateOf<NoteStorageManager.UnlinkedCopy?>(null) }
    var reviewing by remember { mutableStateOf<NoteStorageManager.UnlinkedReview?>(null) }

    suspend fun refresh() {
        copies = manager.unlinkedCopies()
        report = manager.scan()
        loaded = true
        NoteStorageOverview.requestRefresh(context)
    }

    fun perform(action: suspend () -> String?) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                action()?.let { showFeedback.showMessage(it) }
                refresh()
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                showFeedback.showMessage(context.getString(R.string.storage_unattached_action_failed))
            } finally {
                busy = false
            }
        }
    }

    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val uri = if (result.resultCode == Activity.RESULT_OK) result.data?.data else null
        val copy = exporting
        exporting = null
        if (uri != null && copy != null) {
            perform {
                manager.exportUnlinked(copy, uri)
                if (copy.media == null) context.getString(R.string.storage_unattached_markdown_exported)
                else context.getString(R.string.storage_unattached_file_exported)
            }
        }
    }

    LaunchedEffect(manager) {
        try {
            refresh()
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            loaded = true
            showFeedback.showMessage(context.getString(R.string.storage_unattached_load_failed))
        }
    }

    val unattachedTotal = report?.unattached ?: copies.sumOf { it.bytes }
    val removableBytes = report?.unlinkedRemovable ?: 0L

    NoteSettingsPage(
        title = stringResource(R.string.storage_unattached_files),
        subtitle = stringResource(R.string.storage_files_outside_saved_items),
        onBack = onBack,
        itemSpacing = 2.dp
    ) {
        item {
            Column(
                modifier = Modifier.padding(bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StorageActionCard(
                    title = stringResource(R.string.storage_unattached_files),
                    amount = formatNoteSize(context, unattachedTotal),
                    description = if (copies.isNotEmpty()) {
                        pluralStringResource(R.plurals.storage_unattached_count_summary, copies.size, copies.size)
                    } else {
                        stringResource(R.string.storage_unattached_all_clear_sub)
                    }
                )

                ExpressiveSettingsGroup {
                    val hasCleanable = removableBytes > 0L
                    ExpressiveSettingsActionItem(
                        title = stringResource(
                            if (hasCleanable) R.string.storage_unattached_clean_action
                            else R.string.storage_unattached_all_clear_title
                        ),
                        actionLabel = stringResource(if (hasCleanable) R.string.settings_action_clean else R.string.storage_clean),
                        subtitle = if (hasCleanable) {
                            stringResource(R.string.storage_unattached_clean_action_sub, formatNoteSize(context, removableBytes))
                        } else {
                            stringResource(R.string.storage_unattached_empty)
                        },
                        supportingBadge = if (hasCleanable) formatNoteSize(context, removableBytes) else null,
                        leadingIcon = {
                            SettingsIconBadge(
                                icon = if (hasCleanable) R.drawable.ic_storage_broom else R.drawable.ic_custom_check,
                                containerColor = if (hasCleanable) colors.errorContainer.copy(alpha = 0.55f) else colors.surfaceContainerHighest,
                                iconColor = if (hasCleanable) colors.error else colors.onSurfaceVariant
                            )
                        },
                        destructive = hasCleanable,
                        onClick = {
                            if (!busy && hasCleanable) {
                                perform {
                                    reviewing = manager.reviewUnlinked()
                                    null
                                }
                            }
                        },
                        enabled = !busy && hasCleanable,
                        shape = RoundedCornerShape(24.dp),
                        compact = true
                    )
                }
            }
        }

        if (loaded && copies.isEmpty()) {
            item {
                StorageActionCard(
                    title = stringResource(R.string.storage_unattached_empty_title),
                    amount = formatNoteSize(context, 0L),
                    description = stringResource(R.string.storage_unattached_empty_hint)
                )
            }
        } else if (copies.isNotEmpty()) {
            item {
                SettingsGroupLabel(stringResource(R.string.storage_unattached_review))
            }

            itemsIndexed(copies, key = { _, copy -> copy.key }) { index, copy ->
                UnlinkedCopyRow(
                    copy = copy,
                    index = index,
                    total = copies.size,
                    busy = busy,
                    onRecover = {
                        perform {
                            if (manager.recoverUnlinked(copy)) context.getString(R.string.storage_unattached_item_recovered)
                            else context.getString(R.string.storage_unattached_note_recovered)
                        }
                    },
                    onExport = {
                        exporting = copy
                        val safeTitle = copy.title.filter { it.isLetterOrDigit() || it in " -_" }.take(60).ifBlank {
                            context.getString(if (copy.media == null) R.string.unlinked_note_export_title else R.string.unlinked_file_export_title)
                        }
                        val mime = if (copy.media == null) {
                            "text/markdown"
                        } else {
                            MimeTypeMap.getSingleton().getMimeTypeFromExtension(copy.extension.lowercase())
                                ?: "application/octet-stream"
                        }
                        exporter.launch(
                            Intent(Intent.ACTION_CREATE_DOCUMENT)
                                .addCategory(Intent.CATEGORY_OPENABLE)
                                .setType(mime)
                                .putExtra(Intent.EXTRA_TITLE, "$safeTitle.${copy.extension}")
                        )
                    },
                    onDelete = { deleting = copy }
                )
            }
        }
    }

    deleting?.let { copy ->
        ExpressiveAlertDialog(
            onDismissRequest = { deleting = null },
            title = stringResource(R.string.storage_delete_unattached_title),
            text = { Text(stringResource(R.string.storage_delete_unattached_body, formatNoteSize(context, copy.bytes))) },
            confirmButtonText = stringResource(R.string.trash_delete),
            isDestructive = true,
            onConfirm = {
                deleting = null
                perform {
                    if (manager.removeUnlinked(copy)) context.getString(R.string.storage_unattached_file_removed)
                    else context.getString(R.string.storage_unattached_file_in_use)
                }
            },
            dismissButtonText = stringResource(R.string.common_cancel),
            onDismiss = { deleting = null }
        )
    }

    reviewing?.let { files ->
        ClearUnlinkedStorageBottomSheet(
            review = files,
            onDismissRequest = { reviewing = null },
            busy = busy,
            onConfirm = {
                reviewing = null
                perform {
                    val result = manager.cleanupUnlinked(files.bytes, files)
                    context.resources.getQuantityString(
                        R.plurals.storage_unattached_removed,
                        result.files,
                        result.files,
                        formatNoteSize(context, result.bytes)
                    )
                }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun UnlinkedCopyRow(
    copy: NoteStorageManager.UnlinkedCopy,
    index: Int,
    total: Int,
    busy: Boolean,
    onRecover: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    var menu by remember(copy.key) { mutableStateOf(false) }
    val ext = remember(copy.extension) { copy.extension.lowercase() }
    val imageFile = remember(copy.media?.relativePath, ext) {
        val media = copy.media
        if (media != null && ext in UnlinkedImageExtensions) {
            File(File(context.filesDir, "media"), media.relativePath)
        } else {
            null
        }
    }
    val (iconRes, accentColor) = remember(copy.media != null, ext) {
        when {
            copy.media == null -> R.drawable.ic_custom_text to CategoryText
            ext in UnlinkedVideoExtensions -> R.drawable.ic_custom_video to CategoryVideo
            ext in UnlinkedAudioExtensions -> R.drawable.ic_custom_voice to CategoryAudio
            else -> R.drawable.ic_custom_image to CategoryImage
        }
    }
    val shape = connectedPillShape(index, total)

    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .combinedClickable(
                enabled = !busy,
                onClick = { menu = true },
                onLongClick = { menu = true }
            )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (imageFile != null) {
                AsyncImage(
                    model = imageFile,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp))
                )
            } else {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = accentColor.copy(alpha = 0.14f),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(id = iconRes),
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = copy.title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(
                        when {
                            copy.compressed -> R.string.storage_unattached_compressed_size
                            copy.media != null -> R.string.storage_unattached_media_size
                            else -> R.string.storage_unattached_markdown_size
                        },
                        formatNoteSize(context, copy.bytes)
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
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
                    if (copy.recoverable) {
                        NoteContextAction(
                            title = stringResource(
                                if (copy.media == null) R.string.storage_unattached_recover_note
                                else R.string.storage_unattached_recover_item
                            ),
                            iconRes = R.drawable.ic_custom_undo
                        ) {
                            menu = false
                            onRecover()
                        }
                    }
                    NoteContextAction(
                        title = stringResource(
                            if (copy.media == null) R.string.storage_version_export
                            else R.string.storage_unattached_export_file
                        ),
                        iconRes = R.drawable.ic_custom_export
                    ) {
                        menu = false
                        onExport()
                    }
                    NoteContextAction(
                        title = stringResource(R.string.trash_delete),
                        iconRes = R.drawable.ic_custom_delete,
                        destructive = true
                    ) {
                        menu = false
                        onDelete()
                    }
                }
            }
        }
    }
}
