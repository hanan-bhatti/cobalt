package com.hanan_bhatti.cobalt.ui.screens.notes

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.data.local.TrashItem
import com.hanan_bhatti.cobalt.data.model.SavedItemType
import com.hanan_bhatti.cobalt.notes.*
import com.hanan_bhatti.cobalt.ui.theme.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collect
import com.hanan_bhatti.cobalt.ui.components.common.ExpressiveAlertDialog
import com.hanan_bhatti.cobalt.ui.components.notes.LocalStorageFeedback
import com.hanan_bhatti.cobalt.ui.components.notes.NoteContextAction
import com.hanan_bhatti.cobalt.ui.components.notes.NoteContextMenu
import com.hanan_bhatti.cobalt.ui.components.notes.NoteSettingsPage
import com.hanan_bhatti.cobalt.ui.components.notes.TrashMascotEmptyState
import com.hanan_bhatti.cobalt.ui.components.notes.formatNoteSize
import com.hanan_bhatti.cobalt.ui.components.notes.showMessage
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsSwitchItem

@Composable
fun NoteTrashScreen(manager: TrashManager, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var rows by remember { mutableStateOf<List<TrashItem>?>(null) }
    var sizes by remember { mutableStateOf<Map<String, Long>>(emptyMap()) }
    var enabled by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    var turnOff by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf<TrashItem?>(null) }
    var emptying by remember { mutableStateOf<Map<String, Long>?>(null) }
    val showFeedback = LocalStorageFeedback.current

    LaunchedEffect(notice) {
        val message = notice ?: return@LaunchedEffect
        showFeedback.showMessage(message)
        notice = null
    }

    fun perform(action: suspend () -> String) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                notice = action()
                enabled = withContext(Dispatchers.IO) { manager.enabled() }
                sizes = manager.ownedSizes()
                NoteStorageOverview.requestRefresh(context)
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                notice = context.getString(R.string.trash_action_failed)
            } finally {
                busy = false
            }
        }
    }

    LaunchedEffect(manager) {
        enabled = withContext(Dispatchers.IO) { manager.enabled() }
        try {
            manager.expire()
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            notice = context.getString(R.string.trash_expire_failed)
        }
        try {
            manager.observe().collect { list ->
                sizes = manager.ownedSizes()
                rows = list
            }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            notice = context.getString(R.string.trash_load_failed)
        }
    }

    val hasUndoWindow = rows.orEmpty().any { it.undoOnly && !it.purgeStarted }
    val clock by produceState(System.currentTimeMillis(), hasUndoWindow) {
        while (isActive) {
            value = System.currentTimeMillis()
            delay(if (hasUndoWindow) 1000 else 60_000)
        }
    }

    NoteSettingsPage(
        title = stringResource(R.string.trash_title),
        subtitle = if (enabled) stringResource(R.string.trash_retention, TrashPolicy.RETENTION_DAYS) else stringResource(R.string.trash_off),
        onBack = onBack,
        itemSpacing = 10.dp,
        actions = {
            if (!rows.isNullOrEmpty()) {
                TextButton(
                    onClick = { emptying = rows.orEmpty().associate { it.id to it.deletedAt } },
                    enabled = !busy
                ) {
                    Text(stringResource(R.string.trash_empty), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    ) {
        item {
            ExpressiveSettingsSwitchItem(
                title = stringResource(R.string.trash_use),
                checked = enabled,
                enabled = !busy && rows != null,
                subtitle = if (enabled) stringResource(R.string.trash_on_hint, TrashPolicy.RETENTION_DAYS)
                else stringResource(R.string.trash_off_hint),
                leadingIcon = {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_custom_delete),
                        contentDescription = null,
                        tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                },
                shape = RoundedCornerShape(24.dp),
                onCheckedChange = { value ->
                    if (!value) turnOff = true
                    else perform { manager.setEnabled(true); context.getString(R.string.trash_enabled) }
                }
            )
        }

        if (rows?.isEmpty() == true) {
            item {
                TrashMascotEmptyState(
                    trashEnabled = enabled,
                    modifier = Modifier.padding(top = 12.dp)
                )
            }
        }

        itemsIndexed(rows.orEmpty(), key = { _, item -> item.id }) { _, item ->
            val time = clock
            val days = TrashPolicy.daysRemaining(time, item.expiresAt)
            val status = when {
                item.purgeStarted || item.undoOnly -> stringResource(R.string.trash_deleting)
                days == 0 -> stringResource(R.string.trash_expired)
                else -> pluralStringResource(R.plurals.trash_days_remaining, days, days)
            }
            val canRestore = !item.purgeStarted && (!item.undoOnly || time < item.expiresAt)
            TrashPreviewCard(
                item = item,
                sizeLabel = formatNoteSize(context, sizes[item.id] ?: item.byteLength),
                statusLabel = status,
                isExpiring = item.purgeStarted || item.undoOnly || days == 0,
                canRestore = canRestore,
                busy = busy,
                onRestore = { perform { manager.restore(item.id); context.getString(R.string.trash_restored) } },
                onDeleteForever = { removing = item }
            )
        }
    }

    if (turnOff) ExpressiveAlertDialog(
        onDismissRequest = { turnOff = false },
        title = stringResource(R.string.trash_turn_off_title),
        text = { Text(stringResource(R.string.trash_turn_off_body, TrashPolicy.UNDO_TOAST_MS / 1000)) },
        confirmButtonText = stringResource(R.string.trash_turn_off),
        onConfirm = { turnOff = false; perform { manager.setEnabled(false); context.getString(R.string.trash_disabled) } },
        dismissButtonText = stringResource(R.string.common_cancel),
        onDismiss = { turnOff = false }
    )
    removing?.let { item ->
        ExpressiveAlertDialog(
            onDismissRequest = { removing = null },
            title = stringResource(R.string.trash_delete_title),
            text = { Text(stringResource(R.string.trash_delete_body)) },
            confirmButtonText = stringResource(R.string.trash_delete),
            isDestructive = true,
            onConfirm = { removing = null; perform { manager.deleteForever(item.id, item.deletedAt); context.getString(R.string.trash_deleted) } },
            dismissButtonText = stringResource(R.string.common_cancel),
            onDismiss = { removing = null }
        )
    }
    emptying?.let { reviewed ->
        ExpressiveAlertDialog(
            onDismissRequest = { emptying = null },
            title = stringResource(R.string.trash_empty_title),
            text = { Text(pluralStringResource(R.plurals.trash_empty_body, reviewed.size, reviewed.size)) },
            confirmButtonText = stringResource(R.string.trash_empty),
            isDestructive = true,
            onConfirm = {
                emptying = null
                perform {
                    val count = manager.empty(reviewed)
                    context.resources.getQuantityString(R.plurals.trash_deleted_count, count, count)
                }
            },
            dismissButtonText = stringResource(R.string.common_cancel),
            onDismiss = { emptying = null }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TrashPreviewCard(
    item: TrashItem,
    sizeLabel: String,
    statusLabel: String,
    isExpiring: Boolean,
    canRestore: Boolean,
    busy: Boolean,
    onRestore: () -> Unit,
    onDeleteForever: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var menu by remember(item.id) { mutableStateOf(false) }
    val itemType = remember(item.type) {
        SavedItemType.entries.firstOrNull { it.name.equals(item.type, ignoreCase = true) } ?: SavedItemType.TEXT
    }
    val (iconRes, accentColor) = remember(itemType) { trashCategoryMeta(itemType) }
    val thumbModel = remember(item.id, itemType, item.thumbnailPath, item.contentPath) {
        when (itemType) {
            SavedItemType.IMAGE -> item.thumbnailPath?.takeIf { it.isNotBlank() } ?: item.contentPath.takeIf { it.isNotBlank() }
            SavedItemType.VIDEO -> item.thumbnailPath?.takeIf { it.isNotBlank() && it != item.contentPath }
            SavedItemType.MEDIA -> item.thumbnailPath?.takeIf { it.isNotBlank() }
            else -> null
        }
    }
    val snippet = remember(item.preview, itemType) {
        if (itemType in setOf(SavedItemType.IMAGE, SavedItemType.VIDEO, SavedItemType.MEDIA)) ""
        else item.preview.lineSequence().map { it.trim() }.firstOrNull { it.isNotBlank() }.orEmpty()
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = colors.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .combinedClickable(
                enabled = !busy,
                onClick = { menu = true },
                onLongClick = { menu = true }
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (thumbModel != null) {
                AsyncImage(
                    model = thumbModel,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
            } else {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = accentColor.copy(alpha = 0.14f),
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(id = iconRes),
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = item.title.ifBlank { stringResource(R.string.title_untitled_item) },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface
                )
                if (snippet.isNotBlank()) {
                    Text(
                        text = snippet,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
                Text(
                    text = stringResource(R.string.trash_size_and_status, sizeLabel, statusLabel),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isExpiring) colors.error else colors.onSurfaceVariant.copy(alpha = 0.85f)
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (canRestore) {
                    IconButton(onClick = onRestore, enabled = !busy) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_custom_undo),
                            contentDescription = stringResource(R.string.trash_restore),
                            tint = colors.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Box {
                    IconButton(onClick = { menu = true }, enabled = !busy) {
                        Icon(
                            painterResource(R.drawable.ic_custom_more_vert),
                            contentDescription = stringResource(R.string.trash_actions),
                            tint = colors.onSurfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    NoteContextMenu(menu, { menu = false }) {
                        if (canRestore) {
                            NoteContextAction(stringResource(R.string.trash_restore), R.drawable.ic_custom_undo) {
                                menu = false
                                onRestore()
                            }
                        }
                        NoteContextAction(stringResource(R.string.trash_delete), R.drawable.ic_custom_delete, destructive = true) {
                            menu = false
                            onDeleteForever()
                        }
                    }
                }
            }
        }
    }
}

private fun trashCategoryMeta(type: SavedItemType): Pair<Int, Color> = when (type) {
    SavedItemType.LINK -> R.drawable.ic_custom_link to CategoryLink
    SavedItemType.IMAGE -> R.drawable.ic_custom_image to CategoryImage
    SavedItemType.VIDEO -> R.drawable.ic_custom_video to CategoryVideo
    SavedItemType.CODE -> R.drawable.ic_custom_code to CategoryCode
    SavedItemType.TEXT -> R.drawable.ic_custom_text to CategoryText
    SavedItemType.AUDIO -> R.drawable.ic_custom_voice to CategoryAudio
    SavedItemType.MEDIA -> R.drawable.ic_custom_movie to CategoryMedia
}
