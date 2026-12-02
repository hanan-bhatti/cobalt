package com.hanan_bhatti.cobalt.ui.screens.notes

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.data.model.SavedItemType
import com.hanan_bhatti.cobalt.notes.NoteStorageFile
import com.hanan_bhatti.cobalt.notes.NoteStorageManager
import com.hanan_bhatti.cobalt.notes.NoteStorageOverview
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date
import com.hanan_bhatti.cobalt.ui.components.common.ExpressiveAlertDialog
import com.hanan_bhatti.cobalt.ui.components.notes.LocalStorageFeedback
import com.hanan_bhatti.cobalt.ui.components.notes.NoteSettingsPage
import com.hanan_bhatti.cobalt.ui.components.notes.StorageActionCard
import com.hanan_bhatti.cobalt.ui.components.notes.formatNoteSize
import com.hanan_bhatti.cobalt.ui.components.notes.showMessage
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsActionItem
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsGroup
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsNavigationItem
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsSelectorItem
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsBottomSheet
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsChoice
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsChoiceSheet
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsGroupLabel
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsIconBadge
import com.hanan_bhatti.cobalt.ui.components.settings.connectedPillShape

private data class NoteVersionGroup(
    val note: SavedItem,
    val versions: List<NoteStorageManager.OlderCopy>,
    val totalBytes: Long
)

@Composable
fun NoteHistoryScreen(manager: NoteStorageManager, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val report by manager.overview.collectAsState()
    val currentReport = report ?: remember { NoteStorageManager.Report(0, 0, 0, 0, 0, 0, 0, 0, 5) }

    var copies by remember { mutableStateOf<List<NoteStorageManager.OlderCopy>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    var selectedNoteId by remember { mutableStateOf<String?>(null) }
    var restoring by remember { mutableStateOf<NoteStorageManager.OlderCopy?>(null) }
    var exporting by remember { mutableStateOf<NoteStorageManager.OlderCopy?>(null) }
    var reviewedCleanup by remember { mutableStateOf<List<NoteStorageFile>?>(null) }
    val showFeedback = LocalStorageFeedback.current

    LaunchedEffect(notice) {
        val message = notice ?: return@LaunchedEffect
        showFeedback.showMessage(message)
        notice = null
    }

    suspend fun reload() {
        copies = manager.olderCopies()
        manager.scan()
    }

    fun perform(action: suspend () -> String) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                notice = action()
                reload()
                NoteStorageOverview.requestRefresh(context)
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                notice = context.getString(R.string.storage_action_failed)
            } finally {
                busy = false
            }
        }
    }

    LaunchedEffect(manager) {
        try {
            manager.loadOverview()
            reload()
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
        }
    }

    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/markdown")) { uri ->
        val copy = exporting
        exporting = null
        if (uri != null && copy != null) {
            busy = true
            scope.launch {
                try {
                    manager.export(copy, uri)
                    notice = context.getString(R.string.storage_version_exported)
                } catch (cancel: CancellationException) {
                    throw cancel
                } catch (_: Exception) {
                    notice = context.getString(R.string.storage_version_export_failed)
                } finally {
                    busy = false
                }
            }
        }
    }

    val groups = remember(copies) {
        copies.groupBy { it.note.id }
            .values
            .map { list ->
                val sorted = list.sortedByDescending { it.created }
                NoteVersionGroup(
                    note = sorted.first().note,
                    versions = sorted,
                    totalBytes = sorted.sumOf { it.storedBytes }
                )
            }
            .sortedByDescending { it.versions.first().created }
    }

    val selectedGroup = remember(groups, selectedNoteId) {
        selectedNoteId?.let { id -> groups.firstOrNull { it.note.id == id } }
    }

    val retentionOptions = remember(context) {
        NoteStorageManager.RETENTIONS.associate { count ->
            count.toString() to when {
                count < 0 -> context.getString(R.string.storage_all_versions)
                count == 0 -> context.getString(R.string.storage_no_extra_versions)
                else -> context.resources.getQuantityString(R.plurals.storage_extra_versions, count, count)
            }
        }
    }

    NoteSettingsPage(
        title = stringResource(R.string.storage_saved_history),
        subtitle = stringResource(R.string.storage_earlier_versions_of_your_notes),
        onBack = onBack,
        itemSpacing = 2.dp
    ) {
        item {
            StorageActionCard(
                title = stringResource(R.string.storage_note_history),
                amount = formatNoteSize(context, currentReport.older),
                description = if (groups.isEmpty()) stringResource(R.string.storage_history_empty_summary)
                else pluralStringResource(R.plurals.storage_history_notes_summary, groups.size, groups.size)
            )
        }

        item {
            Spacer(modifier = Modifier.height(18.dp))
            ExpressiveSettingsGroup {
                ExpressiveSettingsSelectorItem(
                    title = stringResource(R.string.storage_versions_to_keep),
                    options = retentionOptions,
                    selectedKey = currentReport.copiesToKeep.toString(),
                    onSelectionChanged = { key ->
                        if (!busy) perform {
                            manager.setRetention(key.toInt())
                            context.getString(R.string.storage_history_preference_updated)
                        }
                    },
                    leadingIcon = { SettingsIconBadge(R.drawable.ic_custom_history) },
                    shape = connectedPillShape(0, 2),
                    compact = true,
                    enabled = !busy,
                    sheetContent = { dismiss ->
                        SettingsChoiceSheet(
                            title = stringResource(R.string.storage_versions_to_keep),
                            description = stringResource(R.string.storage_retention_help),
                            choices = NoteStorageManager.RETENTIONS.map { count ->
                                SettingsChoice(count.toString(), retentionOptions.getValue(count.toString()))
                            },
                            selectedKey = currentReport.copiesToKeep.toString(),
                            onSelectionChanged = { key ->
                                if (!busy) perform {
                                    manager.setRetention(key.toInt())
                                    context.getString(R.string.storage_history_preference_updated)
                                }
                            },
                            onDismiss = dismiss
                        )
                    }
                )

                val cleanableBytes = currentReport.removable
                ExpressiveSettingsActionItem(
                    title = stringResource(R.string.storage_clean_old_versions),
                    actionLabel = stringResource(if (cleanableBytes > 0) R.string.settings_action_clean else R.string.storage_clean),
                    subtitle = if (cleanableBytes > 0) stringResource(R.string.storage_review_clean_history_1_s, formatNoteSize(context, cleanableBytes))
                    else stringResource(R.string.storage_history_is_clean),
                    supportingBadge = if (cleanableBytes > 0) formatNoteSize(context, cleanableBytes) else null,
                    leadingIcon = { SettingsIconBadge(R.drawable.ic_storage_broom) },
                    destructive = cleanableBytes > 0,
                    enabled = !busy && cleanableBytes > 0,
                    shape = connectedPillShape(1, 2),
                    compact = true,
                    onClick = {
                        if (!busy && cleanableBytes > 0) {
                            busy = true
                            scope.launch {
                                try {
                                    reviewedCleanup = manager.reviewHistory()
                                } catch (cancel: CancellationException) {
                                    throw cancel
                                } catch (_: Exception) {
                                    notice = context.getString(R.string.storage_action_failed)
                                } finally {
                                    busy = false
                                }
                            }
                        }
                    }
                )
            }
        }

        if (groups.isNotEmpty()) {
            item {
                SettingsGroupLabel(
                    title = stringResource(R.string.storage_saved_versions),
                    modifier = Modifier.padding(top = 20.dp)
                )
            }
            itemsIndexed(groups, key = { _, group -> group.note.id }) { index, group ->
                ExpressiveSettingsNavigationItem(
                    title = group.note.title.ifBlank { stringResource(R.string.title_untitled_note) },
                    subtitle = stringResource(
                        R.string.storage_history_version_meta,
                        pluralStringResource(R.plurals.storage_history_version_count, group.versions.size, group.versions.size),
                        formatNoteSize(context, group.totalBytes)
                    ),
                    leadingIcon = {
                        SettingsIconBadge(if (group.note.type == SavedItemType.CODE) R.drawable.ic_custom_code else R.drawable.ic_custom_text)
                    },
                    shape = connectedPillShape(index, groups.size),
                    compact = true,
                    onClick = { selectedNoteId = group.note.id }
                )
            }
        }
    }

    selectedGroup?.let { group ->
        SettingsBottomSheet(
            title = group.note.title.ifBlank { stringResource(R.string.title_untitled_note) },
            description = stringResource(
                R.string.storage_history_version_meta,
                pluralStringResource(R.plurals.storage_history_version_count, group.versions.size, group.versions.size),
                formatNoteSize(context, group.totalBytes)
            ),
            onDismiss = { selectedNoteId = null }
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                itemsIndexed(group.versions, key = { _, copy -> copy.hash }) { index, copy ->
                    VersionCopyRow(
                        copy = copy,
                        index = index,
                        total = group.versions.size,
                        busy = busy,
                        onExport = {
                            exporting = copy
                            val safeName = group.note.title.take(80).ifBlank { "Note" }
                            exporter.launch("$safeName-version.md")
                        },
                        onRestore = { restoring = copy }
                    )
                }
            }
        }
    }

    restoring?.let { copy ->
        ExpressiveAlertDialog(
            onDismissRequest = { restoring = null },
            title = stringResource(R.string.storage_restore_version_title),
            text = { Text(stringResource(R.string.storage_restore_version_body, formatNoteSize(context, copy.bytes))) },
            confirmButtonText = stringResource(R.string.storage_version_restore),
            onConfirm = {
                restoring = null
                busy = true
                scope.launch {
                    try {
                        manager.restore(copy)
                        reload()
                        NoteStorageOverview.requestRefresh(context)
                        notice = context.getString(R.string.storage_version_restored)
                    } catch (cancel: CancellationException) {
                        throw cancel
                    } catch (_: Exception) {
                        notice = context.getString(R.string.storage_version_restore_failed)
                    } finally {
                        busy = false
                    }
                }
            },
            dismissButtonText = stringResource(R.string.common_cancel),
            onDismiss = { restoring = null }
        )
    }

    reviewedCleanup?.let { reviewedFiles ->
        val total = remember(reviewedFiles) { reviewedFiles.sumOf { it.bytes } }
        ExpressiveAlertDialog(
            onDismissRequest = { reviewedCleanup = null },
            title = stringResource(R.string.storage_remove_older_versions),
            text = { Text(stringResource(R.string.storage_history_confirm_body, formatNoteSize(context, total))) },
            confirmButtonText = stringResource(R.string.storage_remove_versions),
            onConfirm = {
                reviewedCleanup = null
                perform {
                    val removed = manager.cleanup(total, reviewedEntries = reviewedFiles)
                    context.getString(R.string.storage_removed_1_s_of_history, formatNoteSize(context, removed.bytes))
                }
            },
            dismissButtonText = stringResource(R.string.common_cancel),
            onDismiss = { reviewedCleanup = null }
        )
    }
}

@Composable
private fun VersionCopyRow(
    copy: NoteStorageManager.OlderCopy,
    index: Int,
    total: Int,
    busy: Boolean,
    onExport: () -> Unit,
    onRestore: () -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val dateLabel = remember(copy.created) {
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(copy.created))
    }
    Surface(
        shape = connectedPillShape(index, total),
        color = colors.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SettingsIconBadge(R.drawable.ic_custom_history)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = dateLabel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = colors.onSurface
                )
                Text(
                    text = formatNoteSize(context, copy.bytes),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }
            IconButton(onClick = onExport, enabled = !busy) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_custom_export),
                    contentDescription = stringResource(R.string.storage_version_export),
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(onClick = onRestore, enabled = !busy) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_custom_undo),
                    contentDescription = stringResource(R.string.storage_version_restore),
                    tint = colors.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
