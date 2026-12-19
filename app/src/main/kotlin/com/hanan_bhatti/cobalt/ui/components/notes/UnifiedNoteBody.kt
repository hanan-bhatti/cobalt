package com.hanan_bhatti.cobalt.ui.components.notes

import androidx.compose.ui.res.stringResource
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.notes.*
import com.hanan_bhatti.cobalt.ui.components.common.bounceClick
import com.hanan_bhatti.cobalt.ui.viewmodel.CobaltViewModel
import kotlinx.coroutines.*
import com.hanan_bhatti.cobalt.ui.components.common.ScrollAdapter
import com.hanan_bhatti.cobalt.ui.components.markdown.LazyMarkdownNote

/** The note body is content inside the existing DetailScreen, never a second screen. */
@Composable
fun UnifiedNoteBody(item: SavedItem, viewModel: CobaltViewModel, plain: Boolean, jump: Long,
    modifier: Modifier, header: @Composable () -> Unit,
    footer: (@Composable () -> Unit)? = null,
    searchQuery: String? = null, activeMatchByte: Long? = null,
    isCode: Boolean = false,
    noteListState: androidx.compose.foundation.lazy.LazyListState = androidx.compose.foundation.lazy.rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    onScrollAdapter: ((com.hanan_bhatti.cobalt.ui.components.common.ScrollAdapter) -> Unit)? = null) {
    val context = LocalContext.current
    var failure by remember(item.id) { mutableStateOf<String?>(null) }
    Column(modifier) {
        failure?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        val hash = item.contentHash
        if (item.bodyMissing || hash == null) LazyColumn(Modifier.fillMaxSize(), state = noteListState, contentPadding = contentPadding) {
            item { header() }
            item { Text(stringResource(R.string.unified_note_body_the_note_body_is_unavailable_its_record_is_retained_see)) }
        } else key(item.id, plain) {
            if (!plain) LazyMarkdownNote(item.id, hash,
                item.byteLength, jump, Modifier.weight(1f).fillMaxWidth(), header = header,
                footer = footer,
                onBlockChange = { start, end, updated, adopt ->
                        try {
                            val drafts = SectionDraftStore(context)
                            val entry = drafts.save(item.id, hash, start, end, updated)
                            val saved = drafts.apply(item.id, entry)
                            adopt(saved.contentHash!!)
                            viewModel.acceptDetailTaskSave(saved, hash)
                            failure = null
                        } catch (cancel: CancellationException) { throw cancel }
                        catch (error: Exception) {
                            failure = context.getString(com.hanan_bhatti.cobalt.R.string.note_write_preserved)
                            throw error
                        }
                },
                searchQuery = searchQuery,
                activeMatchByte = activeMatchByte,
                state = noteListState,
                contentPadding = contentPadding,
                onScrollAdapter = onScrollAdapter)
            else NoteBodyPlainText(remember { LegacyNoteRecovery(context) }, RecoveryNote(item.id, item.title, item.byteLength),
                Modifier.weight(1f).fillMaxWidth(), jump, header,
                listState = noteListState,
                contentPadding = contentPadding,
                searchQuery = searchQuery,
                activeMatchByte = activeMatchByte,
                isCode = isCode,
                onScrollAdapter = onScrollAdapter)
        }
    }
}

@Composable
fun NoteDetailActions(
    item: SavedItem,
    viewModel: CobaltViewModel,
    plain: Boolean,
    onPlainChange: (Boolean) -> Unit,
    onJump: (Long) -> Unit,
    onStartSearch: () -> Unit = {},
    onDeleteClick: (() -> Unit)? = null,
    onShareClick: (() -> Unit)? = null,
    showButtons: Boolean = true,
    externalMenuExpanded: Boolean = false,
    onExternalMenuDismiss: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val persistence = remember { NotePersistence(context) }
    var menu by remember { mutableStateOf(false) }
    val isMenuOpen = if (showButtons) menu else externalMenuExpanded
    var headings by remember { mutableStateOf<List<NoteTextNavigator.Heading>?>(null) }
    var busy by remember { mutableStateOf(false) }
    var failureMessage by remember { mutableStateOf<String?>(null) }
    var work by remember { mutableStateOf<Job?>(null) }
    val history = viewModel.noteGenerationHistory(item.id)
    val historyRevision by history.changes.collectAsState()
    val undoChange = remember(history, historyRevision) { history.undoChange }
    val redoChange = remember(history, historyRevision) { history.redoChange }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/markdown")) { uri ->
        if (uri != null) {
            busy = true
            work = scope.launch {
                try { withContext(Dispatchers.IO) {
                    val current = persistence.load(item.id, false) ?: error("Note missing")
                    val cancellation = currentCoroutineContext()
                    context.contentResolver.openOutputStream(uri, "wt")?.use {
                        NoteExport.write(current, persistence.store, it) { cancellation.ensureActive() }
                    } ?: error("Destination unavailable")
                } } catch (cancel: CancellationException) { throw cancel }
                catch (_: Exception) { failureMessage = context.getString(com.hanan_bhatti.cobalt.R.string.note_export_preserved) }
                finally { busy = false }
            }
        }
    }
    fun restore(undo: Boolean) {
        val change = (if (undo) history.undoChange else history.redoChange) ?: return
        busy = true
        work = scope.launch {
            try {
                val saved = persistence.restoreGeneration(item.id, if (undo) change.after.hash else change.before.hash,
                    if (undo) change.before else change.after, historyDirection = if (undo) -1 else 1)
                viewModel.showDetailItem(saved)
            } catch (cancel: CancellationException) { throw cancel }
            catch (_: Exception) { failureMessage = context.getString(com.hanan_bhatti.cobalt.R.string.note_restore_preserved) }
            finally { busy = false }
        }
    }

    if (showButtons) {
        IconButton(
            onClick = onStartSearch,
            enabled = !busy,
            modifier = Modifier.bounceClick().testTag("detail_find_in_note_button")
        ) {
            Icon(painterResource(R.drawable.ic_custom_search), contentDescription = stringResource(R.string.unified_note_body_a11y_find_in_note),
                modifier = Modifier.size(22.dp))
        }

        IconButton(
            onClick = { menu = true },
            enabled = !busy,
            modifier = Modifier.bounceClick().testTag("detail_more_options_button")
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_custom_more_vert),
                contentDescription = stringResource(R.string.unified_note_body_a11y_note_actions),
                modifier = Modifier.size(22.dp)
            )
        }
    }

    if (isMenuOpen) {
        NoteActionsBottomSheet(
            item = item,
            plain = plain,
            onPlainChange = onPlainChange,
            canUndo = undoChange != null && !busy,
            canRedo = redoChange != null && !busy,
            onUndo = { restore(true) },
            onRedo = { restore(false) },
            onFindInNote = { onStartSearch() },
            onShowOutline = {
                busy = true
                work = scope.launch {
                    try {
                        headings = withContext(Dispatchers.IO) {
                            val cancellation = currentCoroutineContext()
                            persistence.store.open(item.id, item.contentHash ?: error("Body unavailable")).use {
                                NoteTextNavigator.headings(it) { cancellation.ensureActive() }
                            }
                        }
                    } catch (cancel: CancellationException) { throw cancel }
                    catch (_: Exception) { failureMessage = context.getString(com.hanan_bhatti.cobalt.R.string.note_outline_read_failed) }
                    finally { busy = false }
                }
            },
            onExportMarkdown = {
                export.launch(item.title.replace(Regex("[^\\p{L}\\p{N} ._-]"), "_").take(80).ifBlank { "note" } + ".md")
            },
            onShare = {
                onShareClick?.invoke() ?: viewModel.shareItem(item, context)
            },
            trashEnabled = viewModel.trashEnabled(),
            onDelete = {
                onDeleteClick?.invoke()
            },
            onDismissRequest = {
                menu = false
                onExternalMenuDismiss()
            }
        )
    }

    headings?.let { outline ->
        NoteOutlineBottomSheet(
            outline = outline,
            onSelectHeading = { offset ->
                onJump(offset)
                headings = null
            },
            onDismissRequest = { headings = null }
        )
    }

    failureMessage?.let { message ->
        AlertDialog(
            onDismissRequest = { failureMessage = null },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { failureMessage = null }) { Text(stringResource(R.string.unified_note_body_ok)) } }
        )
    }
}
