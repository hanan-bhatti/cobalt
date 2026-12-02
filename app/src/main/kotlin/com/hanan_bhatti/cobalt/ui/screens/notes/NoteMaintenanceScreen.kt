package com.hanan_bhatti.cobalt.ui.screens.notes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.notes.NoteStorageManager
import com.hanan_bhatti.cobalt.notes.NoteStorageOverview
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import com.hanan_bhatti.cobalt.ui.components.common.ExpressiveAlertDialog
import com.hanan_bhatti.cobalt.ui.components.notes.ClearDisposableStorageBottomSheet
import com.hanan_bhatti.cobalt.ui.components.notes.LocalStorageFeedback
import com.hanan_bhatti.cobalt.ui.components.notes.NoteSettingsPage
import com.hanan_bhatti.cobalt.ui.components.notes.StorageActionCard
import com.hanan_bhatti.cobalt.ui.components.notes.formatNoteSize
import com.hanan_bhatti.cobalt.ui.components.notes.showMessage
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsActionItem
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsGroup
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsGroupLabel
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsIconBadge
import com.hanan_bhatti.cobalt.ui.components.settings.connectedPillShape

@Composable
fun NoteMaintenanceScreen(manager: NoteStorageManager, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val report by manager.overview.collectAsState()
    val currentReport = report ?: remember { NoteStorageManager.Report(0, 0, 0, 0, 0, 0, 0, 0, 5) }

    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    var confirmDatabase by remember { mutableStateOf(false) }
    var disposableReview by remember { mutableStateOf<NoteStorageManager.DisposableReview?>(null) }
    val showFeedback = LocalStorageFeedback.current

    LaunchedEffect(notice) {
        val message = notice ?: return@LaunchedEffect
        showFeedback.showMessage(message)
        notice = null
    }

    LaunchedEffect(manager) {
        try {
            manager.loadOverview()
            manager.scan()
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
        }
    }

    fun perform(action: suspend () -> String) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                notice = action()
                manager.scan()
                NoteStorageOverview.requestRefresh(context)
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                notice = context.getString(R.string.storage_action_failed)
            } finally {
                busy = false
            }
        }
    }

    val clearableCache = currentReport.clearableCache
    val freeDb = currentReport.freeDatabase
    val safeQuickBytes = clearableCache + freeDb
    val deepCleanBytes = clearableCache + currentReport.older

    NoteSettingsPage(
        title = stringResource(R.string.storage_cache_database),
        subtitle = stringResource(R.string.storage_free_up_space_on_this_device),
        onBack = onBack,
        itemSpacing = 2.dp
    ) {
        item {
            StorageActionCard(
                title = stringResource(R.string.storage_cache_database),
                amount = formatNoteSize(context, currentReport.cache + currentReport.database),
                description = if (safeQuickBytes > 0L) {
                    stringResource(R.string.storage_maintenance_ready_summary, formatNoteSize(context, safeQuickBytes))
                } else {
                    stringResource(R.string.storage_maintenance_clean_summary)
                }
            )
        }

        item {
            Spacer(modifier = Modifier.height(18.dp))
            ExpressiveSettingsGroup {
                ExpressiveSettingsActionItem(
                    title = stringResource(R.string.storage_app_cache),
                    actionLabel = stringResource(if (clearableCache > 0L) R.string.settings_action_clear else R.string.storage_clean),
                    subtitle = if (clearableCache > 0L) {
                        stringResource(R.string.storage_clear_preview_cache_1_s, formatNoteSize(context, clearableCache))
                    } else {
                        stringResource(R.string.storage_cache_is_clean)
                    },
                    supportingBadge = formatNoteSize(context, currentReport.cache),
                    leadingIcon = { SettingsIconBadge(R.drawable.ic_storage_eraser) },
                    destructive = clearableCache > 0L,
                    enabled = !busy && clearableCache > 0L,
                    shape = connectedPillShape(0, 2),
                    compact = true,
                    onClick = {
                        if (!busy && clearableCache > 0L) {
                            perform {
                                manager.clearCache()
                                context.getString(R.string.storage_preview_cache_cleared)
                            }
                        }
                    }
                )

                ExpressiveSettingsActionItem(
                    title = stringResource(R.string.storage_app_database),
                    actionLabel = stringResource(if (freeDb > 0L) R.string.settings_action_optimize else R.string.storage_clean),
                    subtitle = if (freeDb > 0L) {
                        stringResource(R.string.storage_optimize_database_up_to_1_s, formatNoteSize(context, freeDb))
                    } else {
                        stringResource(R.string.storage_database_is_optimized)
                    },
                    supportingBadge = formatNoteSize(context, currentReport.database),
                    leadingIcon = { SettingsIconBadge(R.drawable.ic_storage_database_optimize) },
                    enabled = !busy && freeDb > 0L,
                    shape = connectedPillShape(1, 2),
                    compact = true,
                    onClick = {
                        if (!busy && freeDb > 0L) confirmDatabase = true
                    }
                )
            }
        }

        item {
            SettingsGroupLabel(
                title = stringResource(R.string.storage_advanced_cleanup),
                modifier = Modifier.padding(top = 20.dp)
            )
            DeepCleanupCard(
                amountLabel = formatNoteSize(context, deepCleanBytes),
                enabled = !busy && deepCleanBytes > 0L,
                onClick = {
                    if (!busy) {
                        busy = true
                        scope.launch {
                            try {
                                disposableReview = manager.reviewDisposable()
                            } catch (cancel: CancellationException) {
                                throw cancel
                            } catch (_: Exception) {
                                notice = context.getString(R.string.storage_action_failed)
                            } finally {
                                busy = false
                            }
                        }
                    }
                }
            )
        }
    }

    if (confirmDatabase) {
        ExpressiveAlertDialog(
            onDismissRequest = { confirmDatabase = false },
            title = stringResource(R.string.storage_optimize_the_database),
            text = { Text(stringResource(R.string.storage_database_confirm_body)) },
            confirmButtonText = stringResource(R.string.storage_optimize),
            onConfirm = {
                confirmDatabase = false
                perform {
                    manager.optimizeDatabase()
                    context.getString(R.string.storage_database_optimized)
                }
            },
            dismissButtonText = stringResource(R.string.common_cancel),
            onDismiss = { confirmDatabase = false }
        )
    }

    disposableReview?.let { review ->
        val historyBytes = remember(review) { review.entries.sumOf { it.bytes } }
        ClearDisposableStorageBottomSheet(
            bytes = review.bytes,
            historyBytes = historyBytes,
            cacheBytes = review.cacheBytes,
            busy = busy,
            onDismissRequest = { disposableReview = null },
            onConfirm = {
                disposableReview = null
                perform {
                    val removed = manager.clearDisposable(review)
                    context.getString(R.string.storage_cleanup_complete, removed.files)
                }
            }
        )
    }
}

@Composable
private fun DeepCleanupCard(
    amountLabel: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = colors.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    color = colors.errorContainer.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_storage_broom),
                            contentDescription = null,
                            tint = colors.error,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.storage_history_cache),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface
                    )
                    Text(
                        text = stringResource(R.string.storage_cleanup_short_summary),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (enabled) colors.errorContainer.copy(alpha = 0.45f) else colors.surfaceContainerHigh
                ) {
                    Text(
                        text = amountLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (enabled) colors.error else colors.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            OutlinedButton(
                onClick = onClick,
                enabled = enabled,
                border = BorderStroke(
                    width = 1.2.dp,
                    color = if (enabled) colors.error else colors.error.copy(alpha = 0.35f)
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Text(
                    text = stringResource(R.string.storage_review_cleanup),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = if (enabled) colors.error else colors.error.copy(alpha = 0.38f)
                )
            }
        }
    }
}
