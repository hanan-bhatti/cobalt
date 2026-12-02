package com.hanan_bhatti.cobalt.ui.screens

import androidx.compose.ui.res.stringResource
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.notes.CaptureDraftRecovery
import kotlinx.coroutines.*
import com.hanan_bhatti.cobalt.ui.components.notes.NoteContextAction
import com.hanan_bhatti.cobalt.ui.components.notes.NoteContextMenu
import com.hanan_bhatti.cobalt.ui.components.notes.NoteSettingsPage
import com.hanan_bhatti.cobalt.ui.components.notes.StorageActionCard
import com.hanan_bhatti.cobalt.ui.components.notes.StorageMessage
import com.hanan_bhatti.cobalt.ui.components.notes.formatNoteSize
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsGroupLabel
import com.hanan_bhatti.cobalt.ui.components.settings.connectedPillShape

@Composable
fun CaptureDraftRecoveryScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val recovery = remember(context) { CaptureDraftRecovery(context) }
    val storageManager = remember(context) { com.hanan_bhatti.cobalt.notes.NoteStorageManager(context) }
    val scope = rememberCoroutineScope()
    var entries by remember { mutableStateOf<List<CaptureDraftRecovery.Entry>>(emptyList()) }
    var storage by remember { mutableStateOf(storageManager.overview.value) }
    var busy by remember { mutableStateOf(false) }
    var loaded by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var exportId by rememberSaveable { mutableStateOf<String?>(null) }
    var exportTitle by rememberSaveable { mutableStateOf("") }
    var exportBytes by rememberSaveable { mutableLongStateOf(0) }
    var exportRecord by rememberSaveable { mutableStateOf("") }
    var exportToken by rememberSaveable { mutableStateOf<String?>(null) }
    suspend fun refresh() { entries = recovery.list(); storage = storageManager.scan() }
    fun perform(action: suspend () -> String) {
        if (busy) return
        busy = true
        scope.launch {
            try { message = action(); refresh() }
            catch (cancel: CancellationException) { throw cancel }
            catch (_: Exception) { message = context.getString(com.hanan_bhatti.cobalt.R.string.draft_recovery_failed) }
            finally { busy = false }
        }
    }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/markdown")) { uri ->
        val id = exportId
        exportId = null
        if (uri != null && id != null) {
            val entry = CaptureDraftRecovery.Entry(id, exportTitle, exportBytes, exportRecord, exportToken)
            perform { recovery.export(entry, uri); context.getString(com.hanan_bhatti.cobalt.R.string.draft_recovery_exported) }
        }
    }
    LaunchedEffect(recovery) {
        try { refresh() }
        catch (cancel: CancellationException) { throw cancel }
        catch (_: Exception) { message = context.getString(com.hanan_bhatti.cobalt.R.string.draft_recovery_load_failed) }
        finally { loaded = true }
    }
    NoteSettingsPage(
        title = stringResource(com.hanan_bhatti.cobalt.R.string.storage_draft_recovery),
        subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.draft_recovery_subtitle),
        onBack = onBack,
        itemSpacing = 2.dp
    ) {
        item {
            StorageActionCard(
                stringResource(com.hanan_bhatti.cobalt.R.string.draft_recovery_autosaved),
                formatNoteSize(context, storage?.recovery ?: 0L),
                stringResource(com.hanan_bhatti.cobalt.R.string.draft_recovery_help)
            )
        }
        item { SettingsGroupLabel(stringResource(com.hanan_bhatti.cobalt.R.string.draft_recovery_available), Modifier.padding(top = 22.dp)) }
        message?.let { text -> item { StorageMessage(text) } }
        if (loaded && entries.isEmpty()) {
            item { StorageActionCard(stringResource(com.hanan_bhatti.cobalt.R.string.draft_recovery_empty), stringResource(com.hanan_bhatti.cobalt.R.string.draft_recovery_zero), stringResource(com.hanan_bhatti.cobalt.R.string.draft_recovery_empty_help)) }
        }
        itemsIndexed(entries, key = { _, entry -> entry.id }) { index, entry ->
            var menu by remember(entry.id) { mutableStateOf(false) }
            Surface(
                shape = connectedPillShape(index, entries.size),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .combinedClickable(
                        enabled = !busy && !entry.problem,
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
                                painter = painterResource(id = R.drawable.ic_custom_text),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            entry.title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            if (entry.problem) stringResource(com.hanan_bhatti.cobalt.R.string.draft_recovery_needs_attention) else stringResource(com.hanan_bhatti.cobalt.R.string.draft_recovery_size, formatNoteSize(context, entry.bytes)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (!entry.problem) Box {
                        IconButton(onClick = { menu = true }, enabled = !busy) {
                            Icon(
                                painterResource(R.drawable.ic_custom_more_vert),
                                contentDescription = stringResource(R.string.capture_draft_recovery_screen_a11y_draft_actions),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                            )
                        }
                        NoteContextMenu(menu, { menu = false }) {
                            NoteContextAction(stringResource(com.hanan_bhatti.cobalt.R.string.draft_recovery_recover), R.drawable.ic_custom_undo) {
                                menu = false; perform { recovery.recover(entry); context.getString(com.hanan_bhatti.cobalt.R.string.draft_recovery_recovered) }
                            }
                            NoteContextAction(stringResource(com.hanan_bhatti.cobalt.R.string.storage_version_export), R.drawable.ic_custom_export) {
                                menu = false
                                exportId = entry.id; exportTitle = entry.title; exportBytes = entry.bytes
                                exportRecord = entry.record; exportToken = entry.token
                                exporter.launch(entry.title.filter { it.isLetterOrDigit() || it in " -_" }.take(80)
                                    .ifBlank { context.getString(R.string.draft_recovery_file_title) } + ".md")
                            }
                        }
                    }
                }
            }
        }
    }
}
