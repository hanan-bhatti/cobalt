package com.example.ui.screens

import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.stateDescription
import com.example.data.local.CustomFolderEntity
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.semantics
import com.example.R
import com.example.bookmarks.BookmarkTransferController
import com.example.bookmarks.BookmarkTransferController.Phase
import com.example.ui.components.*
import com.example.ui.viewmodel.CobaltViewModel
import java.time.LocalDate
import java.text.NumberFormat

@Composable
fun BookmarkTransferSettingsScreen(viewModel: CobaltViewModel, onBack: () -> Unit) {
    val transfer = viewModel.bookmarkTransfer
    val state by transfer.state.collectAsState()
    val markdown by viewModel.markdownImport.collectAsState()
    val importMarkdown = rememberMarkdownImportAction(viewModel)
    var guide by rememberSaveable { mutableStateOf(false) }
    var guideTopic by rememberSaveable { mutableStateOf<String?>(null) }
    AiSettingsPage(stringResource(com.example.R.string.settings_page_import_export_title), stringResource(com.example.R.string.settings_page_import_export_subtitle), onBack) {
        item {
            SettingsGroupLabel(stringResource(com.example.R.string.bookmark_transfer_screen_section_bookmarks))
            ExpressiveSettingsGroup {
                ExpressiveSettingsActionItem(
                    title = stringResource(com.example.R.string.nav_bookmark_transfer_screen_import_bookmarks),
                    actionLabel = stringResource(R.string.settings_action_import),
                    onClick = { transfer.chooseBookmarks() },
                    subtitle = stringResource(com.example.R.string.bookmark_transfer_screen_subtitle_choose_a_browser_bookmarks_html_file),
                    compact = true,
                    enabled = !state.busy && !markdown.running,
                    leadingIcon = { SettingsIconBadge(R.drawable.ic_transfer_import) },
                    shape = connectedPillShape(0, 2)
                )
                ExpressiveSettingsActionItem(
                    title = stringResource(com.example.R.string.nav_bookmark_transfer_screen_export_bookmarks),
                    actionLabel = stringResource(R.string.settings_action_export),
                    onClick = { transfer.prepareExport() },
                    subtitle = stringResource(com.example.R.string.bookmark_transfer_screen_subtitle_save_your_links_as_a_browser_compatible_html_file),
                    compact = true,
                    enabled = !state.busy,
                    leadingIcon = { SettingsIconBadge(R.drawable.ic_transfer_export) },
                    shape = connectedPillShape(1, 2)
                )
            }
        }
        item {
            SettingsGroupLabel(stringResource(com.example.R.string.bookmark_transfer_screen_section_notes))
            ExpressiveSettingsActionItem(
                title = stringResource(com.example.R.string.nav_bookmark_transfer_screen_import_markdown_notes),
                actionLabel = stringResource(R.string.settings_action_import),
                onClick = importMarkdown,
                subtitle = stringResource(com.example.R.string.bookmark_transfer_screen_subtitle_choose_a_markdown_or_plain_text_document),
                compact = true,
                enabled = !state.busy && !markdown.running,
                leadingIcon = { SettingsIconBadge(R.drawable.ic_transfer_markdown) }
            )
        }
        item {
            SettingsGroupLabel(stringResource(com.example.R.string.bookmark_transfer_screen_section_help))
            ExpressiveSettingsNavigationItem(stringResource(com.example.R.string.nav_bookmark_transfer_screen_how_bookmark_transfer_works), { guide = true },
                subtitle = stringResource(com.example.R.string.bookmark_transfer_screen_subtitle_supported_files_folders_and_existing_links), compact = true,
                leadingIcon = { SettingsIconBadge(R.drawable.ic_custom_info) })
        }
    }
    if (guide) SettingsBottomSheet(stringResource(R.string.bookmark_transfer_bookmark_transfer), stringResource(R.string.bookmark_transfer_choose_help_topic), { guide = false }) {
        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 480.dp), contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item(key = "files") {
                TransferHelpTopic(stringResource(R.string.bookmark_transfer_supported_files), stringResource(R.string.bookmark_transfer_browser_html_up_to_10_mb), stringResource(R.string.bookmark_transfer_choose_a_bookmarks_html_or_htm), guideTopic == "files") {
                    guideTopic = if (guideTopic == "files") null else "files"
                }
            }
            item(key = "saved") {
                TransferHelpTopic(stringResource(R.string.bookmark_transfer_existing_links_dates), stringResource(R.string.bookmark_transfer_what_stays_unchanged), stringResource(R.string.bookmark_transfer_you_ll_see_counts_and_review), guideTopic == "saved") {
                    guideTopic = if (guideTopic == "saved") null else "saved"
                }
            }
            item(key = "folders") {
                TransferHelpTopic(stringResource(R.string.bookmark_transfer_folder_names), stringResource(R.string.bookmark_transfer_nested_folders_and_matching_names), stringResource(R.string.bookmark_transfer_import_turns_nested_folders_such_as), guideTopic == "folders") {
                    guideTopic = if (guideTopic == "folders") null else "folders"
                }
            }
            item(key = "previews") {
                TransferHelpTopic(stringResource(R.string.bookmark_transfer_previews_background_work), stringResource(R.string.bookmark_transfer_links_save_before_previews_load), stringResource(R.string.bookmark_transfer_import_saves_links_in_batches_without), guideTopic == "previews") {
                    guideTopic = if (guideTopic == "previews") null else "previews"
                }
            }
            item(key = "export") {
                TransferHelpTopic(stringResource(R.string.bookmark_transfer_what_exports_include), stringResource(R.string.bookmark_transfer_links_and_folders_as_html), stringResource(R.string.bookmark_transfer_html_exports_urls_titles_dates_and), guideTopic == "export") {
                    guideTopic = if (guideTopic == "export") null else "export"
                }
            }
        }
    }
}

/** One activity-level host owns pickers and sheets, including imports started from either FAB. */
@Composable
fun BookmarkTransferHost(viewModel: CobaltViewModel) {
    val transfer = viewModel.bookmarkTransfer
    val state by transfer.state.collectAsState()
    val folders by transfer.folders.collectAsState(initial = emptyList())
    val importMarkdown = rememberMarkdownImportAction(viewModel)
    val exportFileName = stringResource(R.string.bookmark_export_file_name, LocalDate.now().toString())
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) transfer.pickerCancelled() else transfer.read(uri)
    }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/html")) { uri ->
        if (uri == null) transfer.pickerCancelled() else transfer.write(uri)
    }
    LaunchedEffect(state.phase) {
        when (state.phase) {
            Phase.IMPORT_PICKER -> {
                transfer.pickerLaunched()
                picker.launch(arrayOf("text/html", "application/xhtml+xml", "application/octet-stream"))
            }
            Phase.EXPORT_PICKER -> {
                transfer.pickerLaunched()
                export.launch(exportFileName)
            }
            else -> Unit
        }
    }
    when (state.phase) {
        Phase.CHOOSER -> CobaltBlurredSheetDialog(onDismiss = transfer::dismiss) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.bookmark_transfer_import),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.headlineSmall
                    )
                    IconButton(onClick = transfer::dismiss) {
                        Icon(painterResource(R.drawable.ic_custom_close), stringResource(R.string.common_close))
                    }
                }
                Text(
                    stringResource(R.string.bookmark_transfer_what_would_you_like_to_bring),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                ExpressiveSettingsGroup {
                    ExpressiveSettingsActionItem(
                        title = stringResource(com.example.R.string.nav_bookmark_transfer_screen_browser_bookmarks),
                        actionLabel = stringResource(R.string.settings_action_choose),
                        onClick = transfer::chooseBookmarks,
                        subtitle = stringResource(com.example.R.string.bookmark_transfer_screen_subtitle_links_and_folders_from_a_bookmarks_html_file),
                        compact = true,
                        leadingIcon = { SettingsIconBadge(R.drawable.ic_transfer_bookmarks) },
                        shape = connectedPillShape(0, 2)
                    )
                    ExpressiveSettingsActionItem(
                        title = stringResource(com.example.R.string.nav_bookmark_transfer_screen_markdown_notes),
                        actionLabel = stringResource(R.string.settings_action_choose),
                        onClick = { transfer.dismiss(); importMarkdown() },
                        subtitle = stringResource(com.example.R.string.bookmark_transfer_screen_subtitle_a_markdown_or_plain_text_document),
                        compact = true,
                        leadingIcon = { SettingsIconBadge(R.drawable.ic_transfer_markdown) },
                        shape = connectedPillShape(1, 2)
                    )
                }
            }
        }
        Phase.REVIEW -> BookmarkImportReview(state, transfer, folders)
        Phase.EXPORT_REVIEW -> BookmarkExportReview(state, transfer, folders)
        Phase.READING, Phase.IMPORTING, Phase.EXPORT_LOADING, Phase.WRITING -> TransferSheet(
            title = when (state.phase) {
                Phase.READING -> stringResource(R.string.bookmark_transfer_reading_bookmarks)
                Phase.IMPORTING -> stringResource(R.string.bookmark_transfer_importing_bookmarks)
                Phase.EXPORT_LOADING -> stringResource(R.string.bookmark_transfer_preparing_export)
                else -> stringResource(R.string.bookmark_transfer_exporting_bookmarks)
            }, description = state.fileName.ifBlank { stringResource(R.string.bookmark_transfer_your_saved_links_stay_on_your) },
            onDismiss = {}, busy = true,
            action = { OutlinedButton(onClick = transfer::cancel, enabled = !state.cancelRequested, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = CircleShape) { Text(if (state.cancelRequested) stringResource(R.string.bookmark_transfer_stopping) else stringResource(R.string.common_cancel)) } }
        ) {
            item {
                TransferCard {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text(if (state.phase == Phase.IMPORTING) stringResource(R.string.bookmark_entries_processed, count(state.processed), count(state.parsed?.entries?.size ?: 0))
                        else stringResource(R.string.bookmark_transfer_this_may_take_a_moment), style = MaterialTheme.typography.bodyMedium)
                    if (state.phase == Phase.IMPORTING) Text(stringResource(R.string.bookmark_transfer_screen_completed_batches_are_kept_if_you_cancel),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Phase.RESULT -> TransferSheet(
            title = if (state.failed) stringResource(R.string.bookmark_transfer_transfer_stopped) else if (state.cancelled) stringResource(R.string.bookmark_transfer_transfer_cancelled) else if (state.exporting) stringResource(R.string.bookmark_transfer_export_complete) else stringResource(R.string.bookmark_transfer_import_complete),
            description = state.message,
            onDismiss = transfer::dismiss,
            action = {
                if (state.failed || state.cancelled) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(onClick = transfer::dismiss, modifier = Modifier.weight(1f).heightIn(min = 52.dp), shape = CircleShape) { Text(stringResource(R.string.common_done)) }
                        Button(onClick = {
                            if (state.exporting) transfer.prepareExport() else transfer.retryImport()
                        }, modifier = Modifier.weight(1f).heightIn(min = 52.dp), shape = CircleShape) { Text(stringResource(R.string.bookmark_transfer_screen_try_again)) }
                    }
                } else Button(onClick = transfer::dismiss, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = CircleShape) { Text(stringResource(R.string.common_done)) }
            }
        ) {
            if (!state.exporting && state.parsed != null) item {
                TransferCard {
                    CountLine(stringResource(R.string.bookmark_transfer_links_added), state.counts.added)
                    CountLine(stringResource(R.string.bookmark_transfer_folders_created), state.counts.folders)
                    CountLine(stringResource(R.string.bookmark_transfer_previews_queued), state.counts.previews)
                    CountLine(stringResource(R.string.bookmark_transfer_already_saved), state.counts.existing)
                    CountLine(stringResource(R.string.bookmark_transfer_folder_assignments_updated), state.counts.updated)
                    CountLine(stringResource(R.string.bookmark_transfer_kept_in_trash), state.counts.trash)
                    CountLine(stringResource(R.string.bookmark_transfer_unsupported_entries_skipped), state.counts.skipped)
                }
            }
        }
        else -> Unit
    }
}

@Composable
private fun BookmarkImportReview(state: BookmarkTransferController.State, transfer: BookmarkTransferController, folders: List<CustomFolderEntity>) {
    val parsed = state.parsed ?: return
    var section by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("overview") }
    if (section == "folders") {
        BookmarkImportFolders(state, transfer, folders) { section = "overview" }
        return
    }
    if (section == "links") {
        TransferSheet(stringResource(R.string.bookmark_review_links), if (parsed.entries.size > 100) stringResource(R.string.bookmark_transfer_showing_the_first_100_entries_all) else stringResource(R.string.bookmark_transfer_titles_addresses_and_descriptions_from_your),
            onDismiss = { section = "overview" }, action = {
                FilledTonalButton(onClick = { section = "overview" }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = CircleShape) { Text(stringResource(R.string.common_done)) }
            }) {
            items(parsed.entries.take(100)) { entry -> BookmarkPreviewRow(entry) }
            if (parsed.entries.isEmpty()) item { TransferExplanation(stringResource(R.string.bookmark_transfer_no_supported_links), stringResource(R.string.bookmark_transfer_this_file_may_contain_empty_folders)) }
        }
        return
    }
    val names = if (state.singleFolder) listOf(state.destination.trim()) else state.mapping.values.map { it.trim() }
    TransferReviewSheet(stringResource(R.string.bookmark_transfer_review_bookmarks), transfer::dismiss, footer = {
        Button(onClick = transfer::startImport,
            enabled = names.none { it.isBlank() } && (parsed.entries.isNotEmpty() || parsed.folders.isNotEmpty()),
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = CircleShape) { Text(stringResource(R.string.bookmark_transfer_screen_import_bookmarks)) }
        Text(state.fileName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        TextButton(onClick = transfer::chooseBookmarks, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
            Text(stringResource(R.string.bookmark_transfer_screen_choose_another_file), style = MaterialTheme.typography.labelMedium)
        }
    }) {
        item { TransferOverviewCounts(listOf(stringResource(R.string.bookmark_transfer_links) to count(parsed.entries.size), stringResource(R.string.bookmark_transfer_folders) to count(parsed.folders.size), stringResource(R.string.bookmark_transfer_already_saved) to count(state.existingLinks))) }
        item {
            SettingsGroupLabel(stringResource(com.example.R.string.bookmark_transfer_screen_section_review_import))
            ExpressiveSettingsGroup {
                BookmarkReviewCard(stringResource(R.string.bookmark_review_folders), if (state.singleFolder) stringResource(R.string.bookmark_one_destination, state.destination) else stringResource(R.string.bookmark_keep_folders),
                    R.drawable.ic_custom_folder_open, connectedPillShape(0, 2)) { section = "folders" }
                BookmarkReviewCard(stringResource(R.string.bookmark_review_links), stringResource(R.string.bookmark_review_links_description), R.drawable.ic_transfer_bookmarks, connectedPillShape(1, 2)) { section = "links" }
            }
        }
        if (state.duplicates > 0 || state.trashLinks > 0 || parsed.skipped > 0) item {
            TransferCard {
                if (state.duplicates > 0) CountLine(stringResource(R.string.bookmark_transfer_repeated_entries), state.duplicates)
                if (state.trashLinks > 0) CountLine(stringResource(R.string.bookmark_transfer_kept_in_trash), state.trashLinks)
                if (parsed.skipped > 0) CountLine(stringResource(R.string.bookmark_transfer_unsupported_entries_skipped), parsed.skipped)
            }
        }
        item { Text(stringResource(R.string.bookmark_transfer_screen_existing_titles_and_descriptions_stay_previews_load_in),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
private fun BookmarkImportFolders(state: BookmarkTransferController.State, transfer: BookmarkTransferController,
    folders: List<CustomFolderEntity>, onBack: () -> Unit) {
    val parsed = state.parsed ?: return
    var choosingExisting by remember { mutableStateOf(false) }
    var destinationPath by remember { mutableStateOf<List<String>?>(null) }
    val names = state.mapping.values.map { it.trim() }
    TransferSheet(stringResource(R.string.bookmark_review_folders), stringResource(R.string.bookmark_transfer_keep_the_file_s_folders_or), onBack, action = {
        FilledTonalButton(onClick = onBack, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = CircleShape) { Text(stringResource(R.string.common_done)) }
    }) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(!state.singleFolder, { transfer.singleFolder(false) }, label = { Text(stringResource(R.string.bookmark_transfer_screen_keep_folders)) }, shape = CircleShape, modifier = Modifier.weight(1f))
                FilterChip(state.singleFolder, { transfer.singleFolder(true) }, label = { Text(stringResource(R.string.bookmark_transfer_screen_one_folder)) }, shape = CircleShape, modifier = Modifier.weight(1f))
            }
        }
        if (state.singleFolder) item {
            TransferCard {
                AiFilledField(state.destination, transfer::destination, stringResource(R.string.bookmark_transfer_destination_folder), stringResource(R.string.bookmark_transfer_folder_name))
                val folder = folders.find { it.name == state.destination.trim() }
                BookmarkFolderRow(folder ?: CustomFolderEntity(state.destination.trim().ifBlank { stringResource(R.string.bookmark_transfer_rows_choose_a_folder) }),
                    selected = false, subtitle = if (folder == null) stringResource(R.string.bookmark_transfer_rows_new_folder) else stringResource(R.string.bookmark_transfer_existing_folder),
                    onClick = { destinationPath = null; choosingExisting = true }, selectionControl = false)
            }
        } else {
            item {
                Text(stringResource(R.string.bookmark_transfer_screen_use_a_spaced_slash_between_folder_levels_matching_desti),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (parsed.entries.any { it.path.isEmpty() }) Text(stringResource(R.string.bookmark_transfer_screen_bookmarks_outside_folders_stay_ungrouped), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall)
                if (names.distinct().size != names.size) Text(stringResource(R.string.bookmark_transfer_screen_some_destinations_share_a_name_and_will_be_combined), Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.primary)
            }
            items(state.mapping.entries.toList(), key = { it.key.joinToString("") { segment -> "${segment.length}:$segment" } }) { (path, name) ->
                TransferCard {
                    Text(path.joinToString(" → "), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    AiFilledField(name, { transfer.folderName(path, it) }, stringResource(R.string.bookmark_transfer_folder_in_cobalt), stringResource(R.string.bookmark_transfer_folder_name))
                    BookmarkFolderRow(folders.find { it.name == name.trim() } ?: CustomFolderEntity(name.trim().ifBlank { stringResource(R.string.bookmark_transfer_rows_choose_a_folder) }),
                        selected = false, subtitle = stringResource(com.example.R.string.bookmark_transfer_screen_subtitle_choose_or_create_a_destination), selectionControl = false,
                        onClick = { destinationPath = path; choosingExisting = true })
                }
            }
        }
    }
    if (choosingExisting) BookmarkDestinationPicker(folders, destinationPath?.let { state.mapping[it] } ?: state.destination,
        onSelect = { folder ->
            val path = destinationPath
            if (path == null) transfer.destination(folder.name) else transfer.folderName(path, folder.name)
            choosingExisting = false
        }, onCreate = transfer::createDestinationFolder, onDismiss = { choosingExisting = false })
}

@Composable
private fun BookmarkExportReview(state: BookmarkTransferController.State, transfer: BookmarkTransferController, folders: List<CustomFolderEntity>) {
    var choosing by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    if (choosing) {
        BookmarkExportSelection(state, transfer, folders) { choosing = false }
        return
    }
    TransferReviewSheet(stringResource(R.string.nav_bookmark_transfer_screen_export_bookmarks), transfer::dismiss, footer = {
        Button(onClick = transfer::chooseExportFile, enabled = state.exportCount > 0,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = CircleShape) { Text(stringResource(R.string.bookmark_transfer_screen_save_html_file)) }
        Text(stringResource(R.string.bookmark_export_file_name, LocalDate.now().toString()), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(stringResource(R.string.bookmark_transfer_screen_choose_where_to_save_in_the_next_step), style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }) {
        item { TransferOverviewCounts(listOf(stringResource(R.string.bookmark_transfer_links_selected) to count(state.exportCount), stringResource(R.string.bookmark_transfer_folders) to if (state.allFolders) stringResource(R.string.bookmark_transfer_all) else count(state.selectedFolders.size))) }
        item { BookmarkReviewCard(stringResource(R.string.bookmark_choose_contents), if (state.allFolders) stringResource(if (state.includeArchived) R.string.bookmark_all_with_archive else R.string.bookmark_all_without_archive) else pluralStringResource(R.plurals.bookmark_selected_folder_count, state.selectedFolders.size, count(state.selectedFolders.size)),
            R.drawable.ic_custom_folder_open) { choosing = true } }
        item {
            TransferCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SettingsIconBadge(R.drawable.ic_transfer_export)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stringResource(R.string.bookmark_transfer_screen_bookmarks_html), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Medium)
                        Text(stringResource(R.string.bookmark_transfer_screen_urls_titles_dates_and_descriptions), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Text(stringResource(R.string.bookmark_transfer_names_with_become_nested_folders_notes),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (state.unsupportedExport > 0) CountLine(stringResource(R.string.bookmark_transfer_unsupported_addresses_excluded), state.unsupportedExport)
            }
        }
        if (state.exportCount == 0) item { TransferExplanation(stringResource(R.string.bookmark_transfer_no_links_selected), stringResource(R.string.bookmark_transfer_choose_folders_or_include_archived_links)) }
    }
}

@Composable
private fun BookmarkExportSelection(state: BookmarkTransferController.State, transfer: BookmarkTransferController,
    folders: List<CustomFolderEntity>, onBack: () -> Unit) {
    var search by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    val details = remember(folders) { folders.associateBy { it.name } }
    val visible = remember(state.exportFolders, search) { state.exportFolders.filter { it.contains(search.trim(), ignoreCase = true) } }
    TransferSheet(stringResource(R.string.bookmark_choose_contents), pluralStringResource(R.plurals.bookmark_selected_link_count, state.exportCount, count(state.exportCount)), onBack, action = {
        FilledTonalButton(onClick = onBack, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = CircleShape) { Text(stringResource(R.string.common_done)) }
    }) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(state.allFolders, { transfer.updateExportOptions(all = true) }, label = { Text(stringResource(R.string.bookmark_transfer_screen_all_links)) }, shape = CircleShape, modifier = Modifier.weight(1f))
                FilterChip(!state.allFolders, { transfer.updateExportOptions(all = false) }, label = { Text(stringResource(R.string.bookmark_transfer_screen_choose_folders)) }, shape = CircleShape, modifier = Modifier.weight(1f))
            }
        }
        item { TransferToggle(stringResource(R.string.bookmark_transfer_archived_links), stringResource(R.string.bookmark_transfer_include_links_you_ve_archived), state.includeArchived) { transfer.updateExportOptions(archived = it) } }
        if (!state.allFolders) {
            item { TransferToggle(stringResource(R.string.bookmark_transfer_ungrouped_links), stringResource(R.string.bookmark_transfer_links_outside_custom_folders), state.includeUngrouped) { transfer.updateExportOptions(ungrouped = it) } }
            item { FolderSearchField(search, { search = it }) }
            items(visible, key = { it }) { name ->
                val path = remember(name) { com.example.bookmarks.BookmarkHtml.exportPath(name) }
                BookmarkFolderRow(details[name] ?: CustomFolderEntity(name), name in state.selectedFolders, multiple = true,
                    subtitle = if (path.size > 1) stringResource(R.string.bookmark_browser_path, path.joinToString(" → ")) else if (" / " in name) stringResource(R.string.bookmark_transfer_exports_as_one_folder_empty_or) else null,
                    onClick = { transfer.updateExportOptions(folders = if (name in state.selectedFolders) state.selectedFolders - name else state.selectedFolders + name) })
            }
            if (visible.isEmpty()) item { Text(if (state.exportFolders.isEmpty()) stringResource(R.string.bookmark_transfer_no_folders_with_exportable_links) else stringResource(R.string.bookmark_transfer_no_matching_folders),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TransferReviewSheet(title: String, onDismiss: () -> Unit, footer: @Composable ColumnScope.() -> Unit,
    busy: Boolean = false, content: LazyListScope.() -> Unit) {
    val currentBusy by rememberUpdatedState(busy)
    ModalBottomSheet(onDismissRequest = { if (!currentBusy) onDismiss() },
        sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            confirmValueChange = { !currentBusy || it != SheetValue.Hidden }),
        containerColor = MaterialTheme.colorScheme.background, shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)) {
        Column(Modifier.fillMaxWidth().height(LocalConfiguration.current.screenHeightDp.dp * 0.85f)
            .navigationBarsPadding().imePadding().padding(horizontal = 20.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                if (!busy) IconButton(onClick = onDismiss) { Icon(painterResource(R.drawable.ic_custom_close), stringResource(R.string.common_close)) }
            }
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(top = 16.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp), content = content)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
            Column(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 12.dp), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp), content = footer)
        }
    }
}

@Composable
private fun TransferOverviewCounts(values: List<Pair<String, String>>) {
    Column {
        SettingsGroupLabel(stringResource(com.example.R.string.bookmark_transfer_screen_section_summary))
        ExpressiveSettingsGroup {
            values.forEachIndexed { index, (label, value) ->
                Surface(shape = connectedPillShape(index, values.size), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                        Text(value, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun BookmarkReviewCard(title: String, subtitle: String, icon: Int, shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(24.dp), onClick: () -> Unit) {
    ExpressiveSettingsNavigationItem(title, onClick, subtitle = subtitle, compact = true, shape = shape,
        leadingIcon = { SettingsIconBadge(icon) })
}

/** All transfer steps share a fixed header, scrollable content and bottom action area. */
@Composable
private fun TransferSheet(title: String, description: String, onDismiss: () -> Unit, busy: Boolean = false,
    action: @Composable () -> Unit, content: LazyListScope.() -> Unit) {
    TransferReviewSheet(title, onDismiss, busy = busy, footer = { action() }) {
        item { Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        content()
    }
}

@Composable
private fun TransferToggle(title: String, description: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    ExpressiveSettingsSwitchItem(title = title, subtitle = description, checked = checked,
        onCheckedChange = onChange, compact = true)
}

@Composable
private fun TransferCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable
private fun TransferExplanation(title: String, description: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun CountLine(label: String, value: Int) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Text(count(value), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
    }
}
private fun count(value: Int) = NumberFormat.getIntegerInstance().format(value)

@Composable
private fun TransferHelpTopic(title: String, summary: String, details: String, expanded: Boolean, onToggle: () -> Unit) {
    val helpState = stringResource(if (expanded) com.example.R.string.a11y_expanded else com.example.R.string.a11y_collapsed)
    Column {
        Surface(onClick = onToggle, shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth().semantics { stateDescription = helpState }) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Medium)
                    Text(summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(painterResource(if (expanded) R.drawable.ic_custom_chevron_up else R.drawable.ic_custom_chevron_down),
                    null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (expanded) Text(details, Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
