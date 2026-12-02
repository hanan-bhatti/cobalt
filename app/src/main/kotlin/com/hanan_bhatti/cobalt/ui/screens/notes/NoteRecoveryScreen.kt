package com.hanan_bhatti.cobalt.ui.screens.notes

import androidx.compose.ui.res.stringResource
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.notes.LegacyNoteRecovery
import com.hanan_bhatti.cobalt.notes.NoteSizePolicy
import com.hanan_bhatti.cobalt.notes.RecoveryNote
import com.hanan_bhatti.cobalt.notes.StartupCrashGuard
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import androidx.navigation.compose.rememberNavController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import androidx.navigation.NavType
import com.hanan_bhatti.cobalt.ui.components.common.CollapsibleTopBar
import com.hanan_bhatti.cobalt.ui.components.common.ExpressiveConfirmationDialog
import com.hanan_bhatti.cobalt.ui.components.common.rememberCollapsibleTopBarState
import com.hanan_bhatti.cobalt.ui.components.notes.NoteBackSurface
import com.hanan_bhatti.cobalt.ui.components.notes.NoteBodyPlainText
import com.hanan_bhatti.cobalt.ui.components.notes.NoteContextAction
import com.hanan_bhatti.cobalt.ui.components.notes.NoteContextMenu
import com.hanan_bhatti.cobalt.ui.components.notes.NoteSettingsPage
import com.hanan_bhatti.cobalt.ui.components.notes.NoteStorageNavHost
import com.hanan_bhatti.cobalt.ui.components.notes.NoteStorageNotice
import com.hanan_bhatti.cobalt.ui.components.notes.NoteStorageRoute
import com.hanan_bhatti.cobalt.ui.components.notes.formatNoteSize
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsGroupLabel
import com.hanan_bhatti.cobalt.ui.components.settings.connectedPillShape

/** Recovery shares settings visuals without constructing the normal ViewModel or a Markdown tree. */
@Composable
fun NoteRecoveryScreen(onExitSafeMode: () -> Unit, safeMode: Boolean = StartupCrashGuard.isSafeMode,
    navigationBack: Boolean = false) {
    val context = LocalContext.current
    val reader = remember { LegacyNoteRecovery(context) }
    val trash = remember { com.hanan_bhatti.cobalt.notes.TrashManager(context) }
    val scope = rememberCoroutineScope()
    var notes by remember { mutableStateOf<List<RecoveryNote>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    val recoveryListState = rememberLazyListState()
    val navigation = rememberNavController()
    val activeEntry by navigation.currentBackStackEntryAsState()
    val selectedId = activeEntry?.arguments?.getString("noteId")
    fun openNote(id: String) { navigation.navigate("plain/" + android.net.Uri.encode(id)) { launchSingleTop = true } }
    var largeOnly by rememberSaveable { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var deleteId by remember { mutableStateOf<String?>(null) }
    var confirmExit by remember { mutableStateOf(false) }
    var exportId by rememberSaveable { mutableStateOf<String?>(null) }
    var exportTitle by rememberSaveable { mutableStateOf("") }
    var exportBytes by rememberSaveable { mutableLongStateOf(0L) }
    var exportJob by remember { mutableStateOf<Job?>(null) }
    val exportProgress = remember { MutableStateFlow(0L) }
    val exported by exportProgress.collectAsState()
    val exportFraction by animateFloatAsState(
        if (exportBytes > 0) (exported.toDouble() / exportBytes).toFloat().coerceIn(0f, 1f) else 0f,
        animationSpec = tween(200), label = "recoveryExportProgress")

    LaunchedEffect(reader) {
        try { reader.observeNotes().collect { notes = it; loading = false } }
        catch (cancel: CancellationException) { throw cancel }
        catch (_: Exception) { loading = false; message = context.getString(com.hanan_bhatti.cobalt.R.string.note_recovery_list_failed) }
    }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/markdown")) { uri ->
        val id = exportId
        if (uri != null && id != null) {
            val note = RecoveryNote(id, exportTitle, exportBytes)
            busy = true
            exportProgress.value = 0
            exportJob = scope.launch {
                try {
                    reader.export(note, uri) { exportProgress.value = it }
                    message = context.getString(com.hanan_bhatti.cobalt.R.string.note_recovery_exported)
                } catch (cancel: CancellationException) {
                    message = context.getString(com.hanan_bhatti.cobalt.R.string.note_recovery_export_canceled)
                    throw cancel
                } catch (_: Exception) {
                    message = context.getString(com.hanan_bhatti.cobalt.R.string.note_recovery_export_failed)
                } finally { busy = false; exportJob = null }
            }
        }
        exportId = null
    }
    fun export(note: RecoveryNote) {
        exportId = note.id; exportTitle = note.title; exportBytes = note.byteLength
        val safeTitle = if (com.hanan_bhatti.cobalt.util.ItemTitleResolver.isInternalPathOrGeneratedName(note.title)) "" else note.title
        val name = safeTitle.replace(Regex("[^\\p{L}\\p{N} ._-]"), "_").take(80)
        exporter.launch("${name.ifBlank { "note" }}.md")
    }
    fun back() {
        if (selectedId != null) navigation.popBackStack()
        else if (safeMode) confirmExit = true
        else onExitSafeMode()
    }
    val largeNotes = remember(notes) { notes.filter { it.byteLength >= NoteSizePolicy.TIER_A_MAX_BYTES } }
    val filtered = if (largeOnly) largeNotes else notes
    val exportStatus: @Composable () -> Unit = {
        if (busy && exportJob != null) Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.note_recovery_screen_exporting_markdown), style = MaterialTheme.typography.titleSmall)
                        Text(stringResource(com.hanan_bhatti.cobalt.R.string.note_recovery_export_progress, formatNoteSize(context, exported), formatNoteSize(context, exportBytes)),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = { exportJob?.cancel() }) { Text(stringResource(R.string.common_cancel)) }
                }
                LinearProgressIndicator(progress = { exportFraction }, modifier = Modifier.fillMaxWidth().height(6.dp))
            }
        }
    }
    val plainBody: @Composable (RecoveryNote) -> Unit = { displayed ->
        val listState = rememberLazyListState()
        val bar = rememberCollapsibleTopBarState(listState, maxHeight = 160.dp)
        val height = with(LocalDensity.current) { bar.heightPx.toDp() }
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).nestedScroll(bar.nestedScrollConnection)) {
            NoteBodyPlainText(reader, displayed, Modifier.fillMaxSize(), listState = listState,
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = height + 12.dp,
                    bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 24.dp),
                header = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(displayed.title.ifBlank { stringResource(com.hanan_bhatti.cobalt.R.string.title_untitled_note) }, style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                                Text(formatNoteSize(context, displayed.byteLength), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                        exportStatus()
                        message?.let { NoteStorageNotice(stringResource(com.hanan_bhatti.cobalt.R.string.note_recovery_heading), it) }
                    }
                })
            CollapsibleTopBar(stringResource(com.hanan_bhatti.cobalt.R.string.note_recovery_viewer), bar.collapseFraction, height, ::back,
                subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.note_recovery_plain_text, formatNoteSize(context, displayed.byteLength)), actions = {
                    RecoveryNoteMenu(displayed, busy, onExport = { export(displayed) }, onDelete = { deleteId = displayed.id })
                })
        }
    }
    val listBody: @Composable () -> Unit = {
        val titleText = if (safeMode) stringResource(com.hanan_bhatti.cobalt.R.string.note_recovery_safe_mode) else stringResource(com.hanan_bhatti.cobalt.R.string.storage_saved_notes)
        val subtitleText = if (safeMode) stringResource(com.hanan_bhatti.cobalt.R.string.note_recovery_safe_mode_subtitle) else stringResource(com.hanan_bhatti.cobalt.R.string.note_recovery_subtitle)
        NoteSettingsPage(titleText, subtitleText, ::back, itemSpacing = 2.dp, listState = recoveryListState) {
            item {
                Column(Modifier.padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (safeMode) {
                        NoteStorageNotice(stringResource(com.hanan_bhatti.cobalt.R.string.note_recovery_safe_mode_active), stringResource(com.hanan_bhatti.cobalt.R.string.note_recovery_safe_mode_detail))
                    }
                    // Clean single-row filter pills
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val options = listOf(
                            false to stringResource(com.hanan_bhatti.cobalt.R.string.note_recovery_all_filter, notes.size),
                            true to stringResource(com.hanan_bhatti.cobalt.R.string.note_recovery_large_count, largeNotes.size)
                        )
                        for ((isLarge, label) in options) {
                            val isSelected = largeOnly == isLarge
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                border = androidx.compose.foundation.BorderStroke(
                                    width = 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                                ),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .clickable {
                                        if (largeOnly != isLarge) {
                                            largeOnly = isLarge
                                            scope.launch { recoveryListState.animateScrollToItem(0) }
                                        }
                                    }
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                    exportStatus()
                    message?.let { NoteStorageNotice(stringResource(com.hanan_bhatti.cobalt.R.string.note_recovery_heading), it) }
                    SettingsGroupLabel(if (largeOnly) stringResource(com.hanan_bhatti.cobalt.R.string.note_recovery_large_heading, filtered.size) else stringResource(com.hanan_bhatti.cobalt.R.string.note_recovery_all_heading, notes.size))
                    if (largeOnly) Text(stringResource(com.hanan_bhatti.cobalt.R.string.note_recovery_large_filter, formatNoteSize(context, NoteSizePolicy.TIER_A_MAX_BYTES)),
                        Modifier.padding(start = 16.dp), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (!loading && filtered.isEmpty()) item {
                NoteStorageNotice(if (largeOnly) stringResource(com.hanan_bhatti.cobalt.R.string.note_recovery_no_large_notes) else stringResource(com.hanan_bhatti.cobalt.R.string.note_recovery_no_notes),
                    if (largeOnly) stringResource(com.hanan_bhatti.cobalt.R.string.note_recovery_all_hint) else stringResource(com.hanan_bhatti.cobalt.R.string.note_recovery_empty_hint))
            }
            itemsIndexed(filtered, key = { _, note -> note.id }) { index, note ->
                RecoveryNoteCard(note, index, filtered.size, busy,
                    onRead = { openNote(note.id) }, onExport = { export(note) }, onDelete = { deleteId = note.id })
            }
        }
    }
    NoteBackSurface(enabled = !navigationBack && selectedId == null && !confirmExit && deleteId == null, onBack = ::back) {
        NoteStorageNavHost(navigation, "notes") {
            composable("notes") {
                NoteStorageRoute(navigation, this) { listBody() }
            }
            composable("plain/{noteId}", arguments = listOf(navArgument("noteId") { type = NavType.StringType })) { entry ->
                NoteStorageRoute(navigation, this) {
                    val displayed = notes.firstOrNull { it.id == entry.arguments?.getString("noteId") }
                    if (displayed != null) plainBody(displayed)
                    else NoteSettingsPage(stringResource(com.hanan_bhatti.cobalt.R.string.note_recovery_plain_title), stringResource(com.hanan_bhatti.cobalt.R.string.note_recovery_plain_subtitle), ::back) {
                        item { Text(if (loading) stringResource(com.hanan_bhatti.cobalt.R.string.note_recovery_loading) else stringResource(com.hanan_bhatti.cobalt.R.string.note_recovery_unavailable)) }
                    }
                }
            }
        }
    }
    deleteId?.let { id -> ExpressiveConfirmationDialog(onDismissRequest = { deleteId = null },
        title = com.hanan_bhatti.cobalt.notes.TrashPolicy.deletionAction(context, trash.enabled()),
        message = com.hanan_bhatti.cobalt.notes.TrashPolicy.deletionMessage(context, trash.enabled()),
        confirmButtonText = com.hanan_bhatti.cobalt.notes.TrashPolicy.deletionAction(context, trash.enabled()), onConfirm = {
            deleteId = null; busy = true
            scope.launch {
                try { reader.delete(id); if (selectedId == id) navigation.popBackStack() }
                catch (cancel: CancellationException) { throw cancel }
                catch (_: Exception) { message = context.getString(com.hanan_bhatti.cobalt.R.string.note_recovery_delete_failed) }
                finally { busy = false }
            }
        }) }
    if (confirmExit) ExpressiveConfirmationDialog(onDismissRequest = { confirmExit = false },
        title = stringResource(com.hanan_bhatti.cobalt.R.string.note_recovery_leave_safe_mode), message = stringResource(com.hanan_bhatti.cobalt.R.string.note_recovery_leave_safe_mode_body),
        confirmButtonText = stringResource(com.hanan_bhatti.cobalt.R.string.note_recovery_continue), isDestructive = false, onConfirm = onExitSafeMode)
}

@Composable
private fun RecoveryNoteMenu(note: RecoveryNote, busy: Boolean, onExport: () -> Unit, onDelete: () -> Unit) {
    val deletionAction = recoveryDeletionAction()
    var expanded by remember(note.id) { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }, enabled = !busy) { Icon(painterResource(R.drawable.ic_custom_more_vert), stringResource(com.hanan_bhatti.cobalt.R.string.a11y_item_options, note.title)) }
        NoteContextMenu(expanded, onDismiss = { expanded = false }) {
            NoteContextAction(stringResource(com.hanan_bhatti.cobalt.R.string.storage_version_export), R.drawable.ic_custom_export) { expanded = false; onExport() }
            NoteContextAction(deletionAction, R.drawable.ic_custom_delete, destructive = true) { expanded = false; onDelete() }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun RecoveryNoteCard(
    note: RecoveryNote,
    index: Int,
    total: Int,
    busy: Boolean,
    onRead: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val deletionAction = recoveryDeletionAction()
    var menu by remember(note.id) { mutableStateOf(false) }
    Surface(
        shape = connectedPillShape(index, total),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .clip(connectedPillShape(index, total))
            .combinedClickable(
                enabled = !busy,
                onClick = onRead,
                onLongClick = { menu = true },
                onLongClickLabel = stringResource(com.hanan_bhatti.cobalt.R.string.note_recovery_actions)
            )
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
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

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = note.title.ifBlank { stringResource(com.hanan_bhatti.cobalt.R.string.title_untitled_note) },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = formatNoteSize(context, note.byteLength),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Box {
                IconButton(onClick = { menu = true }, enabled = !busy) {
                    Icon(
                        painter = painterResource(R.drawable.ic_custom_more_vert),
                        contentDescription = stringResource(com.hanan_bhatti.cobalt.R.string.a11y_item_options, note.title),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }
                NoteContextMenu(menu, onDismiss = { menu = false }) {
                    NoteContextAction(stringResource(com.hanan_bhatti.cobalt.R.string.note_recovery_read), R.drawable.ic_custom_text) { menu = false; onRead() }
                    NoteContextAction(stringResource(com.hanan_bhatti.cobalt.R.string.storage_version_export), R.drawable.ic_custom_export) { menu = false; onExport() }
                    NoteContextAction(deletionAction, R.drawable.ic_custom_delete, destructive = true) { menu = false; onDelete() }
                }
            }
        }
    }
}

@Composable
private fun RecoveryNoteSize(bytes: Long) {
    val context = LocalContext.current
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.background) {
        Text(formatNoteSize(context, bytes), modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary, maxLines = 1)
    }
}

@Composable
private fun recoveryDeletionAction(): String {
    val context = LocalContext.current
    val enabled = context.getSharedPreferences("note_storage_management", android.content.Context.MODE_PRIVATE)
        .getBoolean("trash_enabled", true)
    return com.hanan_bhatti.cobalt.notes.TrashPolicy.deletionAction(context, enabled)
}
