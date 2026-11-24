package com.example.ui.components

import com.example.R
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.viewmodel.CobaltViewModel
import java.text.NumberFormat

/** Import belongs to Add. One activity-level sheet also handles incoming shared files. */
@Composable
fun rememberTextImportAction(viewModel: CobaltViewModel): () -> Unit = {
    if (!viewModel.markdownImport.value.running) viewModel.bookmarkTransfer.chooseImport()
}

@Composable
fun rememberMarkdownImportAction(viewModel: CobaltViewModel): () -> Unit {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.importMarkdown(uri)
    }
    return {
        picker.launch(arrayOf("text/*", "application/json", "application/xml", "application/yaml",
            "application/x-yaml", "application/toml", "application/javascript", "application/mdx", "application/octet-stream"))
    }
}

@Composable
fun TextDocumentImportSheetHost(viewModel: CobaltViewModel) {
    val state by viewModel.markdownImport.collectAsState()
    if (!state.visible) return
    TextDocumentImportSheet(state, viewModel::dismissMarkdownImport, viewModel::cancelMarkdownImport,
        onOpen = {
            state.importedItem?.let { item -> viewModel.dismissMarkdownImport(); viewModel.showDetailItem(item) }
        }, onRetry = viewModel::retryMarkdownImport, onSplit = viewModel::splitMarkdownImport)
}

/** A completed or failed import stays here until an explicit user action. No timer or auto-navigation. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TextDocumentImportSheet(state: CobaltViewModel.MarkdownImportState,
    onDismiss: () -> Unit, onCancel: () -> Unit, onOpen: () -> Unit, onRetry: () -> Unit, onSplit: () -> Unit) {
    val running by rememberUpdatedState(state.running)
    val sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        confirmValueChange = { next -> !running || next != SheetValue.Hidden })
    var confirmSplit by rememberSaveable { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val title = when {
        state.running -> if (state.partsSaved > 0) stringResource(R.string.text_import_splitting) else stringResource(R.string.text_import_importing)
        state.cancelled -> stringResource(R.string.text_import_cancelled)
        state.failed && state.documentsSaved > 0 -> stringResource(R.string.text_import_partial)
        state.failed && state.canSplit -> stringResource(R.string.text_import_too_large)
        state.failed -> stringResource(R.string.text_import_failed)
        state.partsSaved > 0 -> stringResource(R.string.text_import_imported_notes)
        else -> stringResource(R.string.text_import_complete)
    }
    ModalBottomSheet(onDismissRequest = { if (!running) onDismiss() }, sheetState = sheetState,
        containerColor = colors.background, contentColor = colors.onSurface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp)
            .navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(title, Modifier.testTag("import_status_title"), style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Medium)
                state.fileName?.let { name -> Text(name, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant) }
            }
            Column(Modifier.fillMaxWidth().heightIn(max = 340.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)) {
                SettingsGroupLabel(if (state.running) stringResource(R.string.text_import_progress) else stringResource(R.string.text_import_result))
                Surface(color = if (state.failed) colors.errorContainer else colors.surfaceContainerLow,
                    shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (state.running) {
                            LinearProgressIndicator(Modifier.fillMaxWidth().height(6.dp).testTag("import_progress"))
                            Text(if (state.documentsTotal > 1) state.message ?: stringResource(R.string.text_import_importing_many)
                                else if (state.partsSaved > 0) stringResource(R.string.text_import_saving_part, state.partsSaved + 1) else stringResource(R.string.text_import_reading),
                                style = MaterialTheme.typography.bodyMedium)
                        } else {
                            Text(state.message ?: stringResource(R.string.text_import_ready), Modifier.testTag("import_result_message"),
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (state.failed) colors.onErrorContainer else colors.onSurface)
                        }
                        if (state.bytes > 0) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(if (state.running) stringResource(R.string.text_import_processed) else if (state.failed) stringResource(R.string.text_import_read_before_stop) else stringResource(R.string.text_import_imported),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (state.failed) colors.onErrorContainer else colors.onSurfaceVariant)
                            Text(formatImportSize(state.bytes), style = MaterialTheme.typography.labelLarge,
                                color = if (state.failed) colors.onErrorContainer else colors.primary)
                        }
                        if (state.partsSaved > 0) Text(pluralStringResource(R.plurals.text_import_parts_saved, state.partsSaved, state.partsSaved), style = MaterialTheme.typography.labelLarge)
                    }
                }
                if (confirmSplit && !state.running) {
                    Text(stringResource(R.string.text_import_action_import_all_text_as_notes_of_up_to_50_mb_each_your_sourc),
                        style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(onClick = { confirmSplit = false }, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.text_import_action_not_now)) }
                        Button(onClick = { confirmSplit = false; onSplit() }, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.text_import_action_split_now)) }
                    }
                } else if (state.canSplit && !state.running) {
                    OutlinedButton(onClick = { confirmSplit = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        shape = RoundedCornerShape(20.dp)) { Text(stringResource(R.string.text_import_action_split_into_notes)) }
                }
            }
            if (state.running) {
                OutlinedButton(onClick = onCancel, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    shape = RoundedCornerShape(20.dp)) { Text(stringResource(R.string.text_import_action_cancel_import)) }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                        shape = RoundedCornerShape(20.dp)) { Text(stringResource(R.string.text_import_action_done)) }
                    if (state.importedItem != null) {
                        Button(onClick = onOpen, modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                            shape = RoundedCornerShape(20.dp)) { Text(stringResource(R.string.text_import_action_open_note)) }
                    } else if ((state.failed || state.cancelled) && state.documentsTotal == 1 && !state.canSplit) {
                        Button(onClick = onRetry, modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                            shape = RoundedCornerShape(20.dp)) { Text(stringResource(R.string.text_import_action_try_again)) }
                    }
                }
            }
        }
    }
}

/** Decimal units match the 50/55 MB note policy; processed bytes aren't a guessed percentage. */
internal fun formatImportSize(bytes: Long): String {
    val amount = bytes.coerceAtLeast(0)
    if (amount < 1000) return "$amount B"
    val (unit, divisor) = when { amount < 1_000_000 -> "KB" to 1000.0; amount < 1_000_000_000 -> "MB" to 1_000_000.0; else -> "GB" to 1_000_000_000.0 }
    val format = NumberFormat.getNumberInstance().apply { minimumFractionDigits = 0; maximumFractionDigits = 1 }
    return "${format.format(amount / divisor)} $unit"
}
