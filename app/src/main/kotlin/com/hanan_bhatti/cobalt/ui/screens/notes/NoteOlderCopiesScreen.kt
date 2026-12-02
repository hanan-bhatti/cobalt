package com.hanan_bhatti.cobalt.ui.screens.notes

import androidx.compose.ui.res.stringResource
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
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.notes.NoteStorageManager
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import com.hanan_bhatti.cobalt.ui.components.common.ExpressiveAlertDialog
import com.hanan_bhatti.cobalt.ui.components.notes.NoteContextAction
import com.hanan_bhatti.cobalt.ui.components.notes.NoteContextMenu
import com.hanan_bhatti.cobalt.ui.components.notes.NoteSettingsPage
import com.hanan_bhatti.cobalt.ui.components.notes.formatNoteSize
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsGroupLabel
import com.hanan_bhatti.cobalt.ui.components.settings.connectedPillShape

@Composable
fun NoteOlderCopiesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val manager = remember { NoteStorageManager(context) }
    val scope = rememberCoroutineScope()
    var copies by remember { mutableStateOf<List<NoteStorageManager.OlderCopy>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var loaded by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var restoring by remember { mutableStateOf<NoteStorageManager.OlderCopy?>(null) }
    var exporting by remember { mutableStateOf<NoteStorageManager.OlderCopy?>(null) }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/markdown")) { uri ->
        val copy = exporting; exporting = null
        if (uri != null && copy != null) {
            busy = true
            scope.launch {
                try { manager.export(copy, uri); message = context.getString(com.hanan_bhatti.cobalt.R.string.storage_version_exported) }
                catch (cancel: CancellationException) { throw cancel }
                catch (_: Exception) { message = context.getString(com.hanan_bhatti.cobalt.R.string.storage_version_export_failed) }
                finally { busy = false }
            }
        }
    }
    LaunchedEffect(manager) {
        try { copies = manager.olderCopies() }
        catch (cancel: CancellationException) { throw cancel }
        catch (_: Exception) { message = context.getString(com.hanan_bhatti.cobalt.R.string.storage_versions_load_failed) }
        finally { loaded = true }
    }
    NoteSettingsPage(
        title = stringResource(com.hanan_bhatti.cobalt.R.string.storage_saved_versions),
        subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.storage_restore_or_export_an_earlier_version),
        onBack = onBack,
        itemSpacing = 2.dp
    ) {
        item { SettingsGroupLabel(stringResource(R.string.storage_saved_versions)) }
        message?.let { text -> item { Text(text, Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium) } }
        if (loaded && copies.isEmpty()) {
            item { Text(stringResource(R.string.note_older_copies_screen_no_older_copies_available), Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium) }
        }
        itemsIndexed(copies, key = { _, copy -> copy.note.id + copy.hash }) { index, copy ->
            var expanded by remember(copy.hash) { mutableStateOf(false) }
            Surface(shape = connectedPillShape(index, copies.size), color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth().combinedClickable(enabled = !busy,
                    onClick = { expanded = true }, onLongClick = { expanded = true })) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.4f),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_custom_undo),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            copy.note.title.ifBlank { stringResource(com.hanan_bhatti.cobalt.R.string.title_untitled_note) },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Medium
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                formatNoteSize(context, copy.bytes),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text("·", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(copy.created)),
                                maxLines = 1,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Box {
                        IconButton(onClick = { expanded = true }, enabled = !busy) {
                            Icon(
                                painterResource(R.drawable.ic_custom_more_vert),
                                contentDescription = stringResource(R.string.note_older_copies_screen_a11y_copy_actions),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                            )
                        }
                        NoteContextMenu(expanded, { expanded = false }) {
                            NoteContextAction(stringResource(com.hanan_bhatti.cobalt.R.string.storage_version_export), R.drawable.ic_custom_export) {
                                expanded = false; exporting = copy
                                exporter.launch(copy.note.title.take(80).ifBlank { "Note" } + "-older.md")
                            }
                            NoteContextAction(stringResource(com.hanan_bhatti.cobalt.R.string.storage_version_restore), R.drawable.ic_custom_undo) { expanded = false; restoring = copy }
                        }
                    }
                }
            }
        }
    }
    restoring?.let { copy -> ExpressiveAlertDialog(onDismissRequest = { restoring = null },
        title = stringResource(com.hanan_bhatti.cobalt.R.string.storage_restore_version_title),
        text = { Text(stringResource(com.hanan_bhatti.cobalt.R.string.storage_restore_version_body, formatNoteSize(context, copy.bytes))) },
        confirmButtonText = stringResource(com.hanan_bhatti.cobalt.R.string.storage_version_restore), onConfirm = {
            restoring = null; busy = true
            scope.launch {
                try { manager.restore(copy); copies = manager.olderCopies(); message = context.getString(com.hanan_bhatti.cobalt.R.string.storage_version_restored) }
                catch (cancel: CancellationException) { throw cancel }
                catch (_: Exception) { message = context.getString(com.hanan_bhatti.cobalt.R.string.storage_version_restore_failed) }
                finally { busy = false }
            }
        }, dismissButtonText = stringResource(com.hanan_bhatti.cobalt.R.string.common_cancel), onDismiss = { restoring = null }) }
}
