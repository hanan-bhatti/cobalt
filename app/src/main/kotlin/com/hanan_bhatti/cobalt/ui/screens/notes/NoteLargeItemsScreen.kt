package com.hanan_bhatti.cobalt.ui.screens.notes

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import coil3.compose.AsyncImage
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.data.local.AppDatabase
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.data.model.SavedItemType
import com.hanan_bhatti.cobalt.data.model.calculateSizeBytes
import com.hanan_bhatti.cobalt.notes.LegacyNoteRecovery
import com.hanan_bhatti.cobalt.notes.NoteExport
import com.hanan_bhatti.cobalt.notes.NotePersistence
import com.hanan_bhatti.cobalt.notes.NoteStorageOverview
import com.hanan_bhatti.cobalt.notes.RecoveryNote
import com.hanan_bhatti.cobalt.notes.TrashManager
import com.hanan_bhatti.cobalt.notes.TrashPolicy
import com.hanan_bhatti.cobalt.ui.theme.*
import com.hanan_bhatti.cobalt.util.FeedbackSeverity
import com.hanan_bhatti.cobalt.util.ItemTitleResolver
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.hanan_bhatti.cobalt.ui.components.common.CollapsibleTopBar
import com.hanan_bhatti.cobalt.ui.components.common.ExpressiveConfirmationDialog
import com.hanan_bhatti.cobalt.ui.components.common.rememberCollapsibleTopBarState
import com.hanan_bhatti.cobalt.ui.components.notes.LocalStorageFeedback
import com.hanan_bhatti.cobalt.ui.components.notes.NoteBackSurface
import com.hanan_bhatti.cobalt.ui.components.notes.NoteBodyPlainText
import com.hanan_bhatti.cobalt.ui.components.notes.NoteContextAction
import com.hanan_bhatti.cobalt.ui.components.notes.NoteContextMenu
import com.hanan_bhatti.cobalt.ui.components.notes.NoteSettingsPage
import com.hanan_bhatti.cobalt.ui.components.notes.NoteStorageNavHost
import com.hanan_bhatti.cobalt.ui.components.notes.NoteStorageRoute
import com.hanan_bhatti.cobalt.ui.components.notes.StorageActionCard
import com.hanan_bhatti.cobalt.ui.components.notes.formatNoteSize
import com.hanan_bhatti.cobalt.ui.components.notes.showMessage
import com.hanan_bhatti.cobalt.ui.components.settings.connectedPillShape

private enum class LargeItemsFilter { ALL, MEDIA, NOTES }

private data class LargeItemEntry(
    val item: SavedItem,
    val bytes: Long
)

@Composable
fun NoteLargeItemsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val database = remember(context) { AppDatabase.getDatabase(context) }
    val reader = remember(context) { LegacyNoteRecovery(context) }
    val trash = remember(context) { TrashManager(context) }
    val persistence = remember(context) { NotePersistence(context) }
    val scope = rememberCoroutineScope()
    val navigation = rememberNavController()
    val activeEntry by navigation.currentBackStackEntryAsState()
    val selectedNoteId = activeEntry?.arguments?.getString("noteId")
    val listState = rememberLazyListState()

    var entries by remember { mutableStateOf<List<LargeItemEntry>?>(null) }
    var filter by rememberSaveable { mutableStateOf(LargeItemsFilter.ALL) }
    var busy by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<LargeItemEntry?>(null) }
    var exportTarget by remember { mutableStateOf<LargeItemEntry?>(null) }
    val showFeedback = LocalStorageFeedback.current

    LaunchedEffect(database) {
        database.savedItemDao().getAllItemsFlow()
            .map { rows ->
                rows.map { entity ->
                    val domain = entity.toDomainModel()
                    val size = maxOf(domain.sizeBytes, domain.calculateSizeBytes(), domain.byteLength)
                    LargeItemEntry(domain, size)
                }.sortedWith(
                    compareByDescending<LargeItemEntry> { it.bytes }
                        .thenByDescending { it.item.timestamp }
                )
            }
            .flowOn(Dispatchers.IO)
            .collect { entries = it }
    }

    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/markdown")) { uri ->
        val target = exportTarget
        exportTarget = null
        if (uri != null && target != null) {
            busy = true
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        val current = persistence.load(target.item.id, false) ?: target.item
                        val cancellation = currentCoroutineContext()
                        context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                            NoteExport.write(current, persistence.store, out) { cancellation.ensureActive() }
                        } ?: error("Export destination unavailable")
                    }
                    showFeedback.showMessage(context.getString(R.string.note_recovery_exported))
                } catch (cancel: CancellationException) {
                    throw cancel
                } catch (_: Exception) {
                    showFeedback.showMessage(context.getString(R.string.note_recovery_export_failed), FeedbackSeverity.ERROR)
                } finally {
                    busy = false
                }
            }
        }
    }

    fun startExport(entry: LargeItemEntry) {
        exportTarget = entry
        val safeTitle = if (ItemTitleResolver.isInternalPathOrGeneratedName(entry.item.title)) "" else entry.item.title
        val name = safeTitle.replace(Regex("[^\\p{L}\\p{N} ._-]"), "_").take(80)
        exporter.launch("${name.ifBlank { "note" }}.md")
    }

    fun back() {
        if (selectedNoteId != null) navigation.popBackStack() else onBack()
    }

    val filtered = remember(entries, filter) {
        val all = entries.orEmpty()
        when (filter) {
            LargeItemsFilter.ALL -> all
            LargeItemsFilter.MEDIA -> all.filter { it.item.type in setOf(SavedItemType.VIDEO, SavedItemType.IMAGE, SavedItemType.AUDIO) }
            LargeItemsFilter.NOTES -> all.filter { it.item.type in setOf(SavedItemType.TEXT, SavedItemType.CODE) }
        }
    }
    val totalFilteredBytes = remember(filtered) { filtered.sumOf { it.bytes } }

    NoteBackSurface(enabled = selectedNoteId == null && deleting == null, onBack = ::back) {
        NoteStorageNavHost(navigation, "items") {
            composable("items") {
                NoteStorageRoute(navigation, this) {
                    NoteSettingsPage(
                        title = stringResource(R.string.storage_large_items),
                        subtitle = stringResource(R.string.storage_review_largest_items),
                        onBack = ::back,
                        itemSpacing = 2.dp,
                        listState = listState
                    ) {
                        item {
                            Column(
                                modifier = Modifier.padding(bottom = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                StorageActionCard(
                                    title = stringResource(R.string.storage_large_summary_title),
                                    amount = formatNoteSize(context, totalFilteredBytes),
                                    description = pluralStringResource(
                                        R.plurals.storage_large_items_count,
                                        filtered.size,
                                        filtered.size
                                    )
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val chips = listOf(
                                        LargeItemsFilter.ALL to stringResource(R.string.storage_large_filter_all),
                                        LargeItemsFilter.MEDIA to stringResource(R.string.storage_large_filter_media),
                                        LargeItemsFilter.NOTES to stringResource(R.string.storage_large_filter_notes)
                                    )
                                    for ((option, label) in chips) {
                                        val selected = filter == option
                                        Surface(
                                            shape = RoundedCornerShape(20.dp),
                                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                                            contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(20.dp))
                                                .combinedClickable(
                                                    onClick = {
                                                        if (filter != option) {
                                                            filter = option
                                                            scope.launch { listState.animateScrollToItem(0) }
                                                        }
                                                    }
                                                )
                                        ) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (entries != null && filtered.isEmpty()) {
                            item {
                                StorageActionCard(
                                    title = stringResource(R.string.storage_large_empty_title),
                                    amount = formatNoteSize(context, 0L),
                                    description = stringResource(R.string.storage_large_empty_hint)
                                )
                            }
                        }

                        itemsIndexed(filtered, key = { _, entry -> entry.item.id }) { index, entry ->
                            LargeItemRow(
                                entry = entry,
                                index = index,
                                total = filtered.size,
                                busy = busy,
                                trashEnabled = trash.enabled(),
                                onReadNote = if (entry.item.type in setOf(SavedItemType.TEXT, SavedItemType.CODE)) {
                                    { navigation.navigate("plain/" + Uri.encode(entry.item.id)) { launchSingleTop = true } }
                                } else null,
                                onExportNote = if (entry.item.type in setOf(SavedItemType.TEXT, SavedItemType.CODE)) {
                                    { startExport(entry) }
                                } else null,
                                onDelete = { deleting = entry }
                            )
                        }
                    }
                }
            }
            composable("plain/{noteId}", arguments = listOf(navArgument("noteId") { type = NavType.StringType })) { entry ->
                NoteStorageRoute(navigation, this) {
                    val noteId = entry.arguments?.getString("noteId")
                    val matched = entries?.firstOrNull { it.item.id == noteId }
                    if (matched != null) {
                        val plainState = rememberLazyListState()
                        val plainBar = rememberCollapsibleTopBarState(plainState, maxHeight = 160.dp)
                        val plainHeight = with(LocalDensity.current) { plainBar.heightPx.toDp() }
                        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).nestedScroll(plainBar.nestedScrollConnection)) {
                            NoteBodyPlainText(
                                reader = reader,
                                note = RecoveryNote(matched.item.id, matched.item.title, matched.bytes),
                                modifier = Modifier.fillMaxSize(),
                                listState = plainState,
                                contentPadding = PaddingValues(
                                    start = 20.dp,
                                    end = 20.dp,
                                    top = plainHeight + 12.dp,
                                    bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 24.dp
                                ),
                                header = {
                                    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(
                                                matched.item.title.ifBlank { stringResource(R.string.title_untitled_note) },
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                formatNoteSize(context, matched.bytes),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            )
                            CollapsibleTopBar(
                                title = stringResource(R.string.note_recovery_viewer),
                                collapseFraction = plainBar.collapseFraction,
                                headerHeight = plainHeight,
                                onBackClick = { navigation.popBackStack() },
                                subtitle = stringResource(R.string.note_recovery_plain_text, formatNoteSize(context, matched.bytes)),
                                actions = {
                                    var expanded by remember(matched.item.id) { mutableStateOf(false) }
                                    Box {
                                        IconButton(onClick = { expanded = true }, enabled = !busy) {
                                            Icon(
                                                painterResource(R.drawable.ic_custom_more_vert),
                                                contentDescription = stringResource(R.string.a11y_item_options, matched.item.title)
                                            )
                                        }
                                        NoteContextMenu(expanded, onDismiss = { expanded = false }) {
                                            NoteContextAction(stringResource(R.string.storage_version_export), R.drawable.ic_custom_export) {
                                                expanded = false
                                                startExport(matched)
                                            }
                                            NoteContextAction(TrashPolicy.deletionAction(context, trash.enabled()), R.drawable.ic_custom_delete, destructive = true) {
                                                expanded = false
                                                deleting = matched
                                            }
                                        }
                                    }
                                }
                            )
                        }
                    } else {
                        NoteSettingsPage(
                            title = stringResource(R.string.note_recovery_plain_title),
                            subtitle = stringResource(R.string.note_recovery_plain_subtitle),
                            onBack = { navigation.popBackStack() }
                        ) {
                            item { Text(stringResource(R.string.note_recovery_unavailable)) }
                        }
                    }
                }
            }
        }
    }

    deleting?.let { target ->
        val trashOn = remember(target.item.id) { trash.enabled() }
        ExpressiveConfirmationDialog(
            onDismissRequest = { deleting = null },
            title = TrashPolicy.deletionAction(context, trashOn),
            message = TrashPolicy.deletionMessage(context, trashOn),
            confirmButtonText = TrashPolicy.deletionAction(context, trashOn),
            onConfirm = {
                deleting = null
                busy = true
                scope.launch {
                    try {
                        val moved = trash.delete(target.item.id)
                        if (moved) {
                            NoteStorageOverview.requestRefresh(context)
                            showFeedback.showMessage(
                                message = context.getString(if (trashOn) R.string.delete_feedback_trashed else R.string.delete_feedback_deleted),
                                severity = FeedbackSeverity.INFO,
                                actionLabel = context.getString(R.string.delete_undo_host_undo),
                                onAction = {
                                    scope.launch {
                                        try {
                                            trash.restore(target.item.id)
                                            NoteStorageOverview.requestRefresh(context)
                                            showFeedback.showMessage(context.getString(R.string.storage_large_undo_restored), FeedbackSeverity.SUCCESS)
                                        } catch (cancel: CancellationException) {
                                            throw cancel
                                        } catch (_: Exception) {
                                            showFeedback.showMessage(context.getString(R.string.feedback_undo_unavailable), FeedbackSeverity.ERROR)
                                        }
                                    }
                                },
                                durationMs = TrashPolicy.UNDO_TOAST_MS
                            )
                            if (selectedNoteId == target.item.id) navigation.popBackStack()
                        }
                    } catch (cancel: CancellationException) {
                        throw cancel
                    } catch (_: Exception) {
                        showFeedback.showMessage(context.getString(R.string.note_recovery_delete_failed), FeedbackSeverity.ERROR)
                    } finally {
                        busy = false
                    }
                }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LargeItemRow(
    entry: LargeItemEntry,
    index: Int,
    total: Int,
    busy: Boolean,
    trashEnabled: Boolean,
    onReadNote: (() -> Unit)?,
    onExportNote: (() -> Unit)?,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val item = entry.item
    var menu by remember(item.id) { mutableStateOf(false) }
    val (iconRes, accentColor) = remember(item.type) { itemCategoryMeta(item.type) }
    val thumbModel = remember(item.id, item.type, item.thumbnailPath, item.content) {
        when (item.type) {
            SavedItemType.IMAGE -> item.thumbnailPath?.takeIf { it.isNotBlank() } ?: item.content.takeIf { it.startsWith("/") }
            SavedItemType.VIDEO -> item.thumbnailPath?.takeIf { it.isNotBlank() && it != item.content }
            SavedItemType.MEDIA -> item.thumbnailPath?.takeIf { it.isNotBlank() } ?: item.backdropUrl
            else -> null
        }
    }

    Surface(
        shape = connectedPillShape(index, total),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .clip(connectedPillShape(index, total))
            .combinedClickable(
                enabled = !busy,
                onClick = { onReadNote?.invoke() ?: run { menu = true } },
                onLongClick = { menu = true }
            )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (thumbModel != null) {
                AsyncImage(
                    model = thumbModel,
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
                    text = item.title.ifBlank { stringResource(R.string.title_untitled_item) },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.storage_large_type_and_size, item.type.displayName, formatNoteSize(context, entry.bytes)),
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
                        contentDescription = stringResource(R.string.a11y_item_options, item.title),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }
                NoteContextMenu(menu, onDismiss = { menu = false }) {
                    onReadNote?.let { read ->
                        NoteContextAction(stringResource(R.string.note_recovery_read), R.drawable.ic_custom_text) {
                            menu = false
                            read()
                        }
                    }
                    onExportNote?.let { export ->
                        NoteContextAction(stringResource(R.string.storage_version_export), R.drawable.ic_custom_export) {
                            menu = false
                            export()
                        }
                    }
                    NoteContextAction(TrashPolicy.deletionAction(context, trashEnabled), R.drawable.ic_custom_delete, destructive = true) {
                        menu = false
                        onDelete()
                    }
                }
            }
        }
    }
}

private fun itemCategoryMeta(type: SavedItemType): Pair<Int, Color> = when (type) {
    SavedItemType.LINK -> R.drawable.ic_custom_link to CategoryLink
    SavedItemType.IMAGE -> R.drawable.ic_custom_image to CategoryImage
    SavedItemType.VIDEO -> R.drawable.ic_custom_video to CategoryVideo
    SavedItemType.CODE -> R.drawable.ic_custom_code to CategoryCode
    SavedItemType.TEXT -> R.drawable.ic_custom_text to CategoryText
    SavedItemType.AUDIO -> R.drawable.ic_custom_voice to CategoryAudio
    SavedItemType.MEDIA -> R.drawable.ic_custom_movie to CategoryMedia
}
