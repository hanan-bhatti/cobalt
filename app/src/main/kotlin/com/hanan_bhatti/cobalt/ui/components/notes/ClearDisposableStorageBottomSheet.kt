/*
 * Cobalt - A universal capture and personal knowledge archive
 * Copyright (C) 2026 Hanan Bhatti
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package com.hanan_bhatti.cobalt.ui.components.notes

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.notes.NoteStorageManager
import com.hanan_bhatti.cobalt.ui.components.common.HoldToClearStorageButton
import com.hanan_bhatti.cobalt.ui.components.common.HoldToConfirmButton
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsBottomSheet
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsGroupLabel
import com.hanan_bhatti.cobalt.ui.components.settings.connectedPillShape

private data class CleanupSheetRow(
    val iconRes: Int,
    val title: String,
    val subtitle: String? = null,
    val badgeText: String? = null
)

/**
 * Clean bottom sheet detailing what will be removed vs kept before triggering deep cleanup.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClearDisposableStorageBottomSheet(
    bytes: Long,
    onDismissRequest: () -> Unit,
    onConfirm: () -> Unit,
    busy: Boolean = false,
    historyBytes: Long = 0L,
    cacheBytes: Long = 0L
) {
    val context = LocalContext.current
    val removedRows = listOf(
        CleanupSheetRow(
            iconRes = R.drawable.ic_storage_eraser,
            title = stringResource(R.string.clear_disposable_cache_item),
            badgeText = if (cacheBytes > 0L) formatNoteSize(context, cacheBytes) else null
        ),
        CleanupSheetRow(
            iconRes = R.drawable.ic_custom_history,
            title = stringResource(R.string.clear_disposable_history_item),
            subtitle = stringResource(R.string.clear_disposable_history_item_sub),
            badgeText = if (historyBytes > 0L) formatNoteSize(context, historyBytes) else null
        ),
        CleanupSheetRow(
            iconRes = R.drawable.ic_custom_undo,
            title = stringResource(R.string.clear_disposable_undo_item),
            subtitle = stringResource(R.string.clear_disposable_undo_item_sub)
        )
    )

    StorageCleanupSummarySheet(
        title = stringResource(R.string.storage_clear_title),
        description = stringResource(R.string.storage_clear_size, formatNoteSize(context, bytes)),
        removedRows = removedRows,
        onDismissRequest = onDismissRequest,
        confirmButton = { HoldToClearStorageButton(enabled = !busy, onConfirmed = onConfirm) }
    )
}

/**
 * Clean bottom sheet detailing what will be removed vs kept before deleting unattached files.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClearUnlinkedStorageBottomSheet(
    review: NoteStorageManager.UnlinkedReview,
    onDismissRequest: () -> Unit,
    onConfirm: () -> Unit,
    busy: Boolean = false
) {
    val context = LocalContext.current
    val noteBytes = review.notes.sumOf { it.bytes }
    val mediaBytes = review.media.sumOf { it.bytes }
    val removedRows = buildList {
        if (review.notes.isNotEmpty()) {
            add(
                CleanupSheetRow(
                    iconRes = R.drawable.ic_custom_text,
                    title = stringResource(R.string.storage_unattached_sheet_notes_item),
                    subtitle = context.resources.getQuantityString(
                        R.plurals.storage_unattached_sheet_item_count,
                        review.notes.size,
                        review.notes.size
                    ),
                    badgeText = formatNoteSize(context, noteBytes)
                )
            )
        }
        if (review.media.isNotEmpty()) {
            add(
                CleanupSheetRow(
                    iconRes = R.drawable.ic_custom_image,
                    title = stringResource(R.string.storage_unattached_sheet_media_item),
                    subtitle = context.resources.getQuantityString(
                        R.plurals.storage_unattached_sheet_item_count,
                        review.media.size,
                        review.media.size
                    ),
                    badgeText = formatNoteSize(context, mediaBytes)
                )
            )
        }
    }

    StorageCleanupSummarySheet(
        title = stringResource(R.string.storage_unattached_sheet_title),
        description = stringResource(R.string.storage_unattached_sheet_description, formatNoteSize(context, review.bytes)),
        removedRows = removedRows,
        onDismissRequest = onDismissRequest,
        confirmButton = {
            HoldToConfirmButton(
                enabled = !busy,
                label = stringResource(R.string.storage_unattached_hold_clear),
                accessibilityLabel = stringResource(R.string.storage_unattached_hold_clear_description),
                testTag = "clear_unlinked_hold",
                onConfirmed = onConfirm
            )
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StorageCleanupSummarySheet(
    title: String,
    description: String,
    removedRows: List<CleanupSheetRow>,
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val keptTitles = listOf(
        R.string.clear_disposable_kept_notes,
        R.string.clear_disposable_kept_trash,
        R.string.clear_disposable_kept_drafts
    )

    SettingsBottomSheet(
        title = title,
        description = description,
        onDismiss = onDismissRequest
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            if (removedRows.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    SettingsGroupLabel(stringResource(R.string.storage_clear_removed))
                    removedRows.forEachIndexed { index, row ->
                        CleanupSummaryRow(
                            iconRes = row.iconRes,
                            title = row.title,
                            subtitle = row.subtitle,
                            badgeText = row.badgeText,
                            iconTint = colors.error,
                            iconContainerColor = colors.errorContainer.copy(alpha = 0.55f),
                            index = index,
                            total = removedRows.size
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                SettingsGroupLabel(stringResource(R.string.storage_clear_kept))
                keptTitles.forEachIndexed { index, labelRes ->
                    CleanupSummaryRow(
                        iconRes = R.drawable.ic_custom_check,
                        title = stringResource(labelRes),
                        subtitle = null,
                        badgeText = null,
                        iconTint = colors.primary,
                        iconContainerColor = colors.primaryContainer.copy(alpha = 0.55f),
                        index = index,
                        total = keptTitles.size
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                confirmButton()
                TextButton(
                    onClick = onDismissRequest,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        }
    }
}

@Composable
private fun CleanupSummaryRow(
    iconRes: Int,
    title: String,
    subtitle: String?,
    badgeText: String?,
    iconTint: Color,
    iconContainerColor: Color,
    index: Int,
    total: Int
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = connectedPillShape(index, total),
        color = colors.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                color = iconContainerColor,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(id = iconRes),
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    color = colors.onSurface
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
            }
            if (!badgeText.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = colors.surfaceContainerHigh
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }
}
