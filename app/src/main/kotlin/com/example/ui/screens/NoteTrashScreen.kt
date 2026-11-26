package com.example.ui.screens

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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.TrashItem
import com.example.notes.*
import com.example.ui.components.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collect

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
    fun perform(action: suspend () -> String) {
        if (busy) return
        busy = true
        scope.launch {
            try { notice = action(); enabled = withContext(Dispatchers.IO) { manager.enabled() }; sizes = manager.ownedSizes() }
            catch (cancel: CancellationException) { throw cancel }
            catch (_: Exception) { notice = context.getString(R.string.trash_action_failed) }
            finally { busy = false }
        }
    }
    LaunchedEffect(manager) {
        enabled = withContext(Dispatchers.IO) { manager.enabled() }
        try {
            manager.expire()
        } catch (cancel: CancellationException) { throw cancel }
        catch (_: Exception) { notice = context.getString(R.string.trash_expire_failed) }
        try { manager.observe().collect { list -> sizes = manager.ownedSizes(); rows = list } }
        catch (cancel: CancellationException) { throw cancel }
        catch (_: Exception) { notice = context.getString(R.string.trash_load_failed) }
    }
    val hasUndoWindow = rows.orEmpty().any { it.undoOnly && !it.purgeStarted }
    val clock by produceState(System.currentTimeMillis(), hasUndoWindow) {
        while (isActive) { value = System.currentTimeMillis(); delay(if (hasUndoWindow) 1000 else 60_000) }
    }
    NoteSettingsPage(
        title = stringResource(R.string.trash_title),
        subtitle = if (enabled) stringResource(R.string.trash_retention, TrashPolicy.RETENTION_DAYS) else stringResource(R.string.trash_off),
        onBack = onBack,
        itemSpacing = 2.dp,
        onRefresh = { perform { manager.expire(); context.getString(R.string.trash_updated) } },
        isRefreshing = busy,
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
            SettingsGroupLabel(stringResource(R.string.trash_settings))
            ExpressiveSettingsSwitchItem(
                title = stringResource(R.string.trash_use), compact = true,
                checked = enabled,
                enabled = !busy && rows != null,
                subtitle = if (enabled) stringResource(R.string.trash_on_hint, TrashPolicy.RETENTION_DAYS)
                    else stringResource(R.string.trash_off_hint),
                onCheckedChange = { value -> if (!value) turnOff = true else perform { manager.setEnabled(true); context.getString(R.string.trash_enabled) } }
            )
        }
        notice?.let { text -> item { StorageMessage(text) } }
        item { SettingsGroupLabel(stringResource(R.string.trash_items), Modifier.padding(top = 22.dp)) }
        if (rows == null && busy) {
            items(3) { index ->
                SkeletonStorageRow(shape = connectedPillShape(index, 3), hasBadge = true, badgeWidth = 48.dp)
            }
        } else if (rows?.isEmpty() == true) {
            item { StorageActionCard(stringResource(R.string.trash_is_empty), stringResource(R.string.trash_zero_items), stringResource(R.string.trash_empty_hint)) }
        }
        itemsIndexed(rows.orEmpty(), key = { _, item -> item.id }) { index, item ->
            var menu by remember(item.id) { mutableStateOf(false) }
            val time = clock
            val days = TrashPolicy.daysRemaining(time, item.expiresAt)
            val status = when {
                item.purgeStarted || item.undoOnly -> stringResource(R.string.trash_deleting)
                days == 0 -> stringResource(R.string.trash_expired)
                else -> pluralStringResource(R.plurals.trash_days_remaining, days, days)
            }
            Surface(
                shape = connectedPillShape(index, rows.orEmpty().size),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .combinedClickable(
                        enabled = !busy,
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
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_custom_delete),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            item.title.ifBlank { stringResource(R.string.title_untitled_item) },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            stringResource(R.string.trash_size_and_status, formatNoteSize(context, sizes[item.id] ?: item.byteLength), status),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Box {
                        IconButton(onClick = { menu = true }, enabled = !busy) {
                            Icon(
                                painterResource(R.drawable.ic_custom_more_vert),
                                contentDescription = stringResource(R.string.trash_actions),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                            )
                        }
                        NoteContextMenu(menu, { menu = false }) {
                            if (!item.purgeStarted && (!item.undoOnly || time < item.expiresAt)) {
                                NoteContextAction(stringResource(R.string.trash_restore), R.drawable.ic_custom_undo) {
                                    menu = false; perform { manager.restore(item.id); context.getString(R.string.trash_restored) }
                                }
                            }
                            NoteContextAction(stringResource(R.string.trash_delete), R.drawable.ic_custom_delete, destructive = true) {
                                menu = false; removing = item
                            }
                        }
                    }
                }
            }
        }
        item {
            StorageMessage(stringResource(R.string.trash_space_hint))
        }
    }
    if (turnOff) ExpressiveAlertDialog(onDismissRequest = { turnOff = false }, title = stringResource(R.string.trash_turn_off_title),
        text = { Text(stringResource(R.string.trash_turn_off_body, TrashPolicy.UNDO_GRACE_MS / 1000)) },
        confirmButtonText = stringResource(R.string.trash_turn_off), onConfirm = { turnOff = false; perform { manager.setEnabled(false); context.getString(R.string.trash_disabled) } },
        dismissButtonText = stringResource(R.string.common_cancel), onDismiss = { turnOff = false })
    removing?.let { item -> ExpressiveAlertDialog(onDismissRequest = { removing = null }, title = stringResource(R.string.trash_delete_title),
        text = { Text(stringResource(R.string.trash_delete_body)) },
        confirmButtonText = stringResource(R.string.trash_delete), onConfirm = { removing = null; perform { manager.deleteForever(item.id, item.deletedAt); context.getString(R.string.trash_deleted) } },
        dismissButtonText = stringResource(R.string.common_cancel), onDismiss = { removing = null }) }
    emptying?.let { reviewed -> ExpressiveAlertDialog(onDismissRequest = { emptying = null }, title = stringResource(R.string.trash_empty_title),
        text = { Text(pluralStringResource(R.plurals.trash_empty_body, reviewed.size, reviewed.size)) },
        confirmButtonText = stringResource(R.string.trash_empty), onConfirm = { emptying = null; perform { val count = manager.empty(reviewed); context.resources.getQuantityString(R.plurals.trash_deleted_count, count, count) } },
        dismissButtonText = stringResource(R.string.common_cancel), onDismiss = { emptying = null }) }
}
