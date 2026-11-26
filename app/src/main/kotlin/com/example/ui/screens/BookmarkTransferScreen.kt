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
                ExpressiveSettingsNavigationItem(stringResource(com.example.R.string.nav_bookmark_transfer_screen_import_bookmarks), { transfer.chooseBookmarks() },
                    subtitle = stringResource(com.example.R.string.bookmark_transfer_screen_subtitle_choose_a_browser_bookmarks_html_file), compact = true,
                    enabled = !state.busy && !markdown.running,
                    leadingIcon = { SettingsIconBadge(R.drawable.ic_transfer_import) }, shape = connectedPillShape(0, 2))
                ExpressiveSettingsNavigationItem(stringResource(com.example.R.string.nav_bookmark_transfer_screen_export_bookmarks), { transfer.prepareExport() },
                    subtitle = stringResource(com.example.R.string.bookmark_transfer_screen_subtitle_save_your_links_as_a_browser_compatible_html_file), compact = true,
                    enabled = !state.busy,
                    leadingIcon = { SettingsIconBadge(R.drawable.ic_transfer_export) }, shape = connectedPillShape(1, 2))
            }
        }
        item {
            SettingsGroupLabel(stringResource(com.example.R.string.bookmark_transfer_screen_section_notes))
            ExpressiveSettingsNavigationItem(stringResource(com.example.R.string.nav_bookmark_transfer_screen_import_markdown_notes), importMarkdown,
                subtitle = stringResource(com.example.R.string.bookmark_transfer_screen_subtitle_choose_a_markdown_or_plain_text_document), compact = true,
                enabled = !state.busy && !markdown.running,
                leadingIcon = { SettingsIconBadge(R.drawable.ic_transfer_markdown) })
        }
        item {
            SettingsGroupLabel(stringResource(com.example.R.string.bookmark_transfer_screen_section_help))
            ExpressiveSettingsNavigationItem(stringResource(com.example.R.string.nav_bookmark_transfer_screen_how_bookmark_transfer_works), { guide = true },
                subtitle = stringResource(com.example.R.string.bookmark_transfer_screen_subtitle_supported_files_folders_and_existing_links), compact = true,
                leadingIcon = { SettingsIconBadge(R.drawable.ic_custom_info) })
        }
    }
    if (guide) SettingsBottomSheet("Bookmark transfer", "Choose a topic for details", { guide = false }) {
        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 480.dp), contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item(key = "files") {
                TransferHelpTopic("Supported files", "Browser HTML · up to 10 MB", "Choose a bookmarks .html or .htm file exported by your browser. An ordinary webpage isn't a bookmark export. Files can contain up to 50,000 bookmarks and be up to 10 MB.\n\nHTTP and HTTPS links are supported. Other addresses, including bookmarklets, are skipped and counted in the review.", guideTopic == "files") {
                    guideTopic = if (guideTopic == "files") null else "files"
                }
            }
            item(key = "saved") {
                TransferHelpTopic("Existing links & dates", "What stays unchanged", "You'll see counts and review options before importing. Saved link titles and descriptions are kept. Missing descriptions can be filled from the file or website. Links in Trash aren't restored.\n\nCobalt keeps saved descriptions and uses descriptions from the HTML file when a saved link has none. If neither provides a description, Cobalt tries to fetch it from the website. Some websites don't provide descriptions or preview images.\n\nNew links use the browser's date added when the file includes a valid date. Otherwise, Cobalt uses the import date and time. Existing links keep their original date added.", guideTopic == "saved") {
                    guideTopic = if (guideTopic == "saved") null else "saved"
                }
            }
            item(key = "folders") {
                TransferHelpTopic("Folder names", "Nested folders and matching names", "Import turns nested folders such as Research → Android into Research / Android. Export reverses this: a slash with a space on each side ( / ) creates a nested browser folder. A slash without those spaces, as in UI/UX, stays part of the folder name. Existing folders are reused only when you choose their names.\n\nA path with an empty part, such as Research /  / Android, stays one folder during export. Paths deeper than 64 folders also stay one folder. Shared parent paths are combined. Extra spaces at the ends of nested path parts are trimmed. Dots such as . or .. remain ordinary folder names. Folder colors and icons stay in Cobalt; HTML doesn't preserve them.", guideTopic == "folders") {
                    guideTopic = if (guideTopic == "folders") null else "folders"
                }
            }
            item(key = "previews") {
                TransferHelpTopic("Previews & background work", "Links save before previews load", "Import saves links in batches without waiting for websites. Cobalt then visits saved links in the background to fetch available preview information. The review cards show the HTML file's contents before those requests begin. No AI is used.\n\nYour links are usable as soon as they're saved. Preview requests wait for a network connection and run in small groups. Pending requests stay queued across app restarts, and failed requests have limited retries. Android may delay background work. You don't need to keep the import sheet open.", guideTopic == "previews") {
                    guideTopic = if (guideTopic == "previews") null else "previews"
                }
            }
            item(key = "export") {
                TransferHelpTopic("What exports include", "Links and folders as HTML", "HTML exports URLs, titles, dates and available descriptions. Browsers may ignore descriptions. Notes, attachments, folder colors and history aren't included. Items in Trash are excluded.", guideTopic == "export") {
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
                export.launch("cobalt-bookmarks-${LocalDate.now()}.html")
            }
            else -> Unit
        }
    }
    when (state.phase) {
        Phase.CHOOSER -> SettingsBottomSheet("Import", "What would you like to bring into Cobalt?", transfer::dismiss) {
            Column(Modifier.padding(bottom = 24.dp).navigationBarsPadding()) {
                ExpressiveSettingsGroup {
                    ExpressiveSettingsNavigationItem(stringResource(com.example.R.string.nav_bookmark_transfer_screen_browser_bookmarks), transfer::chooseBookmarks,
                        subtitle = stringResource(com.example.R.string.bookmark_transfer_screen_subtitle_links_and_folders_from_a_bookmarks_html_file), compact = true,
                        leadingIcon = { SettingsIconBadge(R.drawable.ic_transfer_bookmarks) }, shape = connectedPillShape(0, 2))
                    ExpressiveSettingsNavigationItem(stringResource(com.example.R.string.nav_bookmark_transfer_screen_markdown_notes), { transfer.dismiss(); importMarkdown() },
                        subtitle = stringResource(com.example.R.string.bookmark_transfer_screen_subtitle_a_markdown_or_plain_text_document), compact = true,
                        leadingIcon = { SettingsIconBadge(R.drawable.ic_transfer_markdown) }, shape = connectedPillShape(1, 2))
                }
            }
        }
        Phase.REVIEW -> BookmarkImportReview(state, transfer, folders)
        Phase.EXPORT_REVIEW -> BookmarkExportReview(state, transfer, folders)
        Phase.READING, Phase.IMPORTING, Phase.EXPORT_LOADING, Phase.WRITING -> TransferSheet(
            title = when (state.phase) {
                Phase.READING -> "Reading bookmarks"
                Phase.IMPORTING -> "Importing bookmarks"
                Phase.EXPORT_LOADING -> "Preparing export"
                else -> "Exporting bookmarks"
            }, description = state.fileName.ifBlank { "Your saved links stay on your device." },
            onDismiss = {}, busy = true,
            action = { OutlinedButton(onClick = transfer::cancel, enabled = !state.cancelRequested, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = CircleShape) { Text(if (state.cancelRequested) "Stopping…" else "Cancel") } }
        ) {
            item {
                TransferCard {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text(if (state.phase == Phase.IMPORTING) "${count(state.processed)} of ${count(state.parsed?.entries?.size ?: 0)} entries processed"
                        else "This may take a moment.", style = MaterialTheme.typography.bodyMedium)
                    if (state.phase == Phase.IMPORTING) Text(stringResource(R.string.bookmark_transfer_screen_completed_batches_are_kept_if_you_cancel),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Phase.RESULT -> TransferSheet(
            title = if (state.failed) "Transfer stopped" else if (state.cancelled) "Transfer cancelled" else if (state.exporting) "Export complete" else "Import complete",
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
                    CountLine("Links added", state.counts.added)
                    CountLine("Folders created", state.counts.folders)
                    CountLine("Previews queued", state.counts.previews)
                    CountLine("Already saved", state.counts.existing)
                    CountLine("Folder assignments updated", state.counts.updated)
                    CountLine("Kept in Trash", state.counts.trash)
                    CountLine("Unsupported entries skipped", state.counts.skipped)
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
        TransferSheet(stringResource(R.string.bookmark_review_links), if (parsed.entries.size > 100) "Showing the first 100 entries. All supported entries will be imported." else "Titles, addresses and descriptions from your file.",
            onDismiss = { section = "overview" }, action = {
                FilledTonalButton(onClick = { section = "overview" }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = CircleShape) { Text(stringResource(R.string.common_done)) }
            }) {
            items(parsed.entries.take(100)) { entry -> BookmarkPreviewRow(entry) }
            if (parsed.entries.isEmpty()) item { TransferExplanation("No supported links", "This file may contain empty folders or unsupported addresses.") }
        }
        return
    }
    val names = if (state.singleFolder) listOf(state.destination.trim()) else state.mapping.values.map { it.trim() }
    TransferReviewSheet("Review bookmarks", transfer::dismiss, footer = {
        Button(onClick = transfer::startImport,
            enabled = names.none { it.isBlank() } && (parsed.entries.isNotEmpty() || parsed.folders.isNotEmpty()),
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = CircleShape) { Text(stringResource(R.string.bookmark_transfer_screen_import_bookmarks)) }
        Text(state.fileName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        TextButton(onClick = transfer::chooseBookmarks, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
            Text(stringResource(R.string.bookmark_transfer_screen_choose_another_file), style = MaterialTheme.typography.labelMedium)
        }
    }) {
        item { TransferOverviewCounts(listOf("Links" to count(parsed.entries.size), "Folders" to count(parsed.folders.size), "Already saved" to count(state.existingLinks))) }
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
                if (state.duplicates > 0) CountLine("Repeated entries", state.duplicates)
                if (state.trashLinks > 0) CountLine("Kept in Trash", state.trashLinks)
                if (parsed.skipped > 0) CountLine("Unsupported entries skipped", parsed.skipped)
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
    TransferSheet(stringResource(R.string.bookmark_review_folders), "Keep the file's folders or put all links in one destination.", onBack, action = {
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
                AiFilledField(state.destination, transfer::destination, "Destination folder", "Folder name")
                val folder = folders.find { it.name == state.destination.trim() }
                BookmarkFolderRow(folder ?: CustomFolderEntity(state.destination.trim().ifBlank { "Choose a folder" }),
                    selected = false, subtitle = if (folder == null) "New folder" else "Existing folder",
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
                    AiFilledField(name, { transfer.folderName(path, it) }, "Folder in Cobalt", "Folder name")
                    BookmarkFolderRow(folders.find { it.name == name.trim() } ?: CustomFolderEntity(name.trim().ifBlank { "Choose a folder" }),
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
    TransferReviewSheet("Export bookmarks", transfer::dismiss, footer = {
        Button(onClick = transfer::chooseExportFile, enabled = state.exportCount > 0,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = CircleShape) { Text(stringResource(R.string.bookmark_transfer_screen_save_html_file)) }
        Text("cobalt-bookmarks-${LocalDate.now()}.html", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(stringResource(R.string.bookmark_transfer_screen_choose_where_to_save_in_the_next_step), style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }) {
        item { TransferOverviewCounts(listOf("Links selected" to count(state.exportCount), "Folders" to if (state.allFolders) "All" else count(state.selectedFolders.size))) }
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
                Text("Names with \" / \" become nested folders. Notes, attachments and Trash are excluded.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (state.unsupportedExport > 0) CountLine("Unsupported addresses excluded", state.unsupportedExport)
            }
        }
        if (state.exportCount == 0) item { TransferExplanation("No links selected", "Choose folders or include archived links to continue.") }
    }
}

@Composable
private fun BookmarkExportSelection(state: BookmarkTransferController.State, transfer: BookmarkTransferController,
    folders: List<CustomFolderEntity>, onBack: () -> Unit) {
    var search by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    val details = remember(folders) { folders.associateBy { it.name } }
    val visible = remember(state.exportFolders, search) { state.exportFolders.filter { it.contains(search.trim(), ignoreCase = true) } }
    TransferSheet(stringResource(R.string.bookmark_choose_contents), "${count(state.exportCount)} links selected for export", onBack, action = {
        FilledTonalButton(onClick = onBack, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = CircleShape) { Text(stringResource(R.string.common_done)) }
    }) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(state.allFolders, { transfer.updateExportOptions(all = true) }, label = { Text(stringResource(R.string.bookmark_transfer_screen_all_links)) }, shape = CircleShape, modifier = Modifier.weight(1f))
                FilterChip(!state.allFolders, { transfer.updateExportOptions(all = false) }, label = { Text(stringResource(R.string.bookmark_transfer_screen_choose_folders)) }, shape = CircleShape, modifier = Modifier.weight(1f))
            }
        }
        item { TransferToggle("Archived links", "Include links you've archived", state.includeArchived) { transfer.updateExportOptions(archived = it) } }
        if (!state.allFolders) {
            item { TransferToggle("Ungrouped links", "Links outside custom folders", state.includeUngrouped) { transfer.updateExportOptions(ungrouped = it) } }
            item { FolderSearchField(search, { search = it }) }
            items(visible, key = { it }) { name ->
                val path = remember(name) { com.example.bookmarks.BookmarkHtml.exportPath(name) }
                BookmarkFolderRow(details[name] ?: CustomFolderEntity(name), name in state.selectedFolders, multiple = true,
                    subtitle = if (path.size > 1) "In browser: ${path.joinToString(" → ")}" else if (" / " in name) "Exports as one folder · empty or overly deep path" else null,
                    onClick = { transfer.updateExportOptions(folders = if (name in state.selectedFolders) state.selectedFolders - name else state.selectedFolders + name) })
            }
            if (visible.isEmpty()) item { Text(if (state.exportFolders.isEmpty()) "No folders with exportable links." else "No matching folders.",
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
                if (!busy) IconButton(onClick = onDismiss) { Icon(painterResource(R.drawable.ic_custom_close), "Close") }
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
