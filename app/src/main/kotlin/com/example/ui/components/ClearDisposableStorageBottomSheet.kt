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

package com.example.ui.components

import com.example.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/**
 * Expressive bottom sheet confirmation for clearing disposable older versions and safe cache.
 * Employs a press-and-hold progress fill button for deliberate, destructive safety.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClearDisposableStorageBottomSheet(
    bytes: Long,
    onDismissRequest: () -> Unit,
    onConfirm: () -> Unit,
    busy: Boolean = false
) {
    val context = LocalContext.current
    SettingsBottomSheet(
        stringResource(com.example.R.string.storage_clear_title),
        stringResource(com.example.R.string.storage_clear_size, formatNoteSize(context, bytes)),
        onDismissRequest
    ) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = 560.dp).verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            Column {
                SettingsGroupLabel(stringResource(com.example.R.string.storage_clear_removed))
                Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.clear_disposable_storage_bottom_sheet_reviewed_older_versions_and_temporary_preview_cache), style = MaterialTheme.typography.bodyMedium)
                        Text(stringResource(R.string.clear_disposable_storage_bottom_sheet_saved_undo_redo_history_will_reset_removed_versions_can),
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
            Column {
                SettingsGroupLabel(stringResource(com.example.R.string.storage_clear_kept))
                Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Text(stringResource(R.string.clear_disposable_storage_bottom_sheet_current_notes_saved_media_folders_settings_unsaved_draf),
                        Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.clear_disposable_storage_bottom_sheet_hold_for_five_seconds_to_clear_release_early_to_cancel),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                HoldToClearStorageButton(enabled = !busy, onConfirmed = onConfirm)
                TextButton(onClick = onDismissRequest, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.clear_disposable_storage_bottom_sheet_cancel))
                }
            }
        }
    }
}
