package com.hanan_bhatti.cobalt.ui.screens.settings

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
import com.hanan_bhatti.cobalt.data.local.CustomFolderEntity
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.semantics
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.bookmarks.BookmarkTransferController
import com.hanan_bhatti.cobalt.bookmarks.BookmarkTransferController.Phase
import com.hanan_bhatti.cobalt.ui.viewmodel.CobaltViewModel
import java.time.LocalDate
import java.text.NumberFormat
import com.hanan_bhatti.cobalt.ui.components.notes.rememberMarkdownImportAction
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsActionItem
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsGroup
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsNavigationItem
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsBottomSheet
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsGroupLabel
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsIconBadge
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsPageScaffold
import com.hanan_bhatti.cobalt.ui.components.settings.TransferHelpTopic
import com.hanan_bhatti.cobalt.ui.components.common.BookmarkImportDiscoverySheet
import com.hanan_bhatti.cobalt.ui.components.settings.connectedPillShape

@Composable
fun BookmarkTransferSettingsScreen(viewModel: CobaltViewModel, onBack: () -> Unit) {
    val transfer = viewModel.bookmarkTransfer
    val state by transfer.state.collectAsState()
    val hasSeenBookmarkImportDiscovery by viewModel.hasSeenBookmarkImportDiscovery.collectAsState()
    val markdown by viewModel.markdownImport.collectAsState()
    val importMarkdown = rememberMarkdownImportAction(viewModel)
    var guide by rememberSaveable { mutableStateOf(false) }
    var guideTopic by rememberSaveable { mutableStateOf<String?>(null) }
    SettingsPageScaffold(stringResource(com.hanan_bhatti.cobalt.R.string.settings_page_import_export_title), stringResource(com.hanan_bhatti.cobalt.R.string.settings_page_import_export_subtitle), onBack) {
        item {
            SettingsGroupLabel(stringResource(com.hanan_bhatti.cobalt.R.string.bookmark_transfer_screen_section_bookmarks))
            ExpressiveSettingsGroup {
                ExpressiveSettingsActionItem(
                    title = stringResource(com.hanan_bhatti.cobalt.R.string.nav_bookmark_transfer_screen_import_bookmarks),
                    actionLabel = stringResource(R.string.settings_action_import),
                    onClick = { transfer.chooseBookmarks() },
                    subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.bookmark_transfer_screen_subtitle_choose_a_browser_bookmarks_html_file),
                    compact = true,
                    enabled = !state.busy && !markdown.running,
                    leadingIcon = { SettingsIconBadge(R.drawable.ic_transfer_import) },
                    shape = connectedPillShape(0, 2)
                )
                ExpressiveSettingsActionItem(
                    title = stringResource(com.hanan_bhatti.cobalt.R.string.nav_bookmark_transfer_screen_export_bookmarks),
                    actionLabel = stringResource(R.string.settings_action_export),
                    onClick = { transfer.prepareExport() },
                    subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.bookmark_transfer_screen_subtitle_save_your_links_as_a_browser_compatible_html_file),
                    compact = true,
                    enabled = !state.busy,
                    leadingIcon = { SettingsIconBadge(R.drawable.ic_transfer_export) },
                    shape = connectedPillShape(1, 2)
                )
            }
        }
        item {
            SettingsGroupLabel(stringResource(com.hanan_bhatti.cobalt.R.string.bookmark_transfer_screen_section_notes))
            ExpressiveSettingsActionItem(
                title = stringResource(com.hanan_bhatti.cobalt.R.string.nav_bookmark_transfer_screen_import_markdown_notes),
                actionLabel = stringResource(R.string.settings_action_import),
                onClick = importMarkdown,
                subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.bookmark_transfer_screen_subtitle_choose_a_markdown_or_plain_text_document),
                compact = true,
                enabled = !state.busy && !markdown.running,
                leadingIcon = { SettingsIconBadge(R.drawable.ic_transfer_markdown) }
            )
        }
        item {
            SettingsGroupLabel(stringResource(com.hanan_bhatti.cobalt.R.string.bookmark_transfer_screen_section_help))
            ExpressiveSettingsNavigationItem(stringResource(com.hanan_bhatti.cobalt.R.string.nav_bookmark_transfer_screen_how_bookmark_transfer_works), { guide = true },
                subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.bookmark_transfer_screen_subtitle_supported_files_folders_and_existing_links), compact = true,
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
    if (!hasSeenBookmarkImportDiscovery && !state.busy) {
        BookmarkImportDiscoverySheet(
            onDismiss = { viewModel.markBookmarkImportDiscoverySeen() },
            onStartImport = {
                viewModel.markBookmarkImportDiscoverySeen()
                transfer.chooseBookmarks()
            }
        )
    }
}

