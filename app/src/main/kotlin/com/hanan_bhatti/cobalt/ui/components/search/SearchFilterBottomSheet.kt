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

package com.hanan_bhatti.cobalt.ui.components.search

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.data.local.CustomFolderEntity
import com.hanan_bhatti.cobalt.data.model.SavedItemType
import com.hanan_bhatti.cobalt.ui.components.common.labelResource
import com.hanan_bhatti.cobalt.ui.components.archive.FolderChipItem
import com.hanan_bhatti.cobalt.ui.components.archive.getFolderIconRes
import com.hanan_bhatti.cobalt.ui.components.archive.parseHexColor
import com.hanan_bhatti.cobalt.ui.theme.LocalIsDarkTheme
import com.hanan_bhatti.cobalt.ui.components.common.horizontalFadingEdges
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsSubsectionHeader

/**
 * Shared rounded pill control used across the Search screen pill strip and filter sheets.
 */
@Composable
fun SearchPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes leadingIconRes: Int? = null,
    @DrawableRes trailingIconRes: Int? = null,
    badgeCount: Int = 0
) {
    val colors = MaterialTheme.colorScheme
    val containerColor by animateColorAsState(
        targetValue = if (selected) colors.primary else colors.surfaceContainerHigh,
        label = "search_pill_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) colors.onPrimary else colors.onSurface,
        label = "search_pill_fg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) colors.primary else colors.outline.copy(alpha = 0.35f),
        label = "search_pill_border"
    )

    Surface(
        shape = CircleShape,
        color = containerColor,
        contentColor = contentColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .heightIn(min = 36.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (leadingIconRes != null) {
                Icon(
                    painter = painterResource(id = leadingIconRes),
                    contentDescription = null,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                softWrap = false
            )
            if (badgeCount > 0) {
                Surface(
                    shape = CircleShape,
                    color = if (selected) colors.onPrimary.copy(alpha = 0.22f) else colors.primaryContainer,
                    contentColor = if (selected) colors.onPrimary else colors.onPrimaryContainer
                ) {
                    Text(
                        text = badgeCount.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
            }
            if (trailingIconRes != null) {
                Icon(
                    painter = painterResource(id = trailingIconRes),
                    contentDescription = null,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchFilterBottomSheet(
    filterState: SearchFilterState,
    customFolders: List<String>,
    customFolderEntities: List<CustomFolderEntity>,
    resultCount: Int,
    onUpdateFilter: (SearchFilterState) -> Unit,
    onReset: () -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val filteredFolders = customFolders.filter { it != "Archive" }

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 3.dp,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = CircleShape,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_custom_filter),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.search_filters_sheet_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.search_filters_sheet_subtitle),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.secondary,
                            letterSpacing = 1.sp
                        )
                    }
                }

                if (filterState.hasAnyCustomization) {
                    TextButton(
                        onClick = onReset,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("search_sheet_reset")
                    ) {
                        Text(
                            text = stringResource(R.string.search_filters_reset),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // 1. Sort Order
            SearchSheetPillSection(
                title = stringResource(R.string.filter_sort_by),
                description = stringResource(R.string.filter_home_sort_description)
            ) {
                items(SearchSortOrder.entries, key = { it.name }) { order ->
                    SearchPill(
                        label = stringResource(order.labelResource),
                        selected = filterState.sortOrder == order,
                        onClick = { onUpdateFilter(filterState.copy(sortOrder = order)) }
                    )
                }
            }

            // 2. Content Type (Multi-select)
            SearchSheetPillSection(
                title = stringResource(R.string.search_section_types),
                description = stringResource(R.string.search_section_types_hint)
            ) {
                item(key = "type_all") {
                    SearchPill(
                        label = stringResource(R.string.search_screen_all),
                        selected = filterState.selectedTypes.isEmpty(),
                        onClick = { onUpdateFilter(filterState.copy(selectedTypes = emptySet())) }
                    )
                }
                items(SavedItemType.entries, key = { it.name }) { type ->
                    val isSelected = type in filterState.selectedTypes
                    SearchPill(
                        label = stringResource(type.labelResource),
                        selected = isSelected,
                        onClick = {
                            val updated = if (isSelected) {
                                filterState.selectedTypes - type
                            } else {
                                filterState.selectedTypes + type
                            }
                            onUpdateFilter(filterState.copy(selectedTypes = updated))
                        }
                    )
                }
            }

            // 3. Folders & Archive
            SearchSheetPillSection(
                title = stringResource(R.string.search_section_folders),
                description = stringResource(R.string.search_section_folders_hint)
            ) {
                item(key = "scope_all") {
                    FolderChipItem(
                        folder = stringResource(R.string.search_scope_all_folders),
                        isSelected = filterState.folderScope == SearchFolderScope.ALL,
                        painter = painterResource(id = R.drawable.ic_custom_folder),
                        onClick = {
                            onUpdateFilter(
                                filterState.copy(
                                    folderScope = SearchFolderScope.ALL,
                                    selectedFolders = emptySet()
                                )
                            )
                        }
                    )
                }
                item(key = "scope_unfiled") {
                    FolderChipItem(
                        folder = stringResource(R.string.search_scope_unfiled),
                        isSelected = filterState.folderScope == SearchFolderScope.UNFILED,
                        painter = painterResource(id = R.drawable.ic_custom_outline),
                        onClick = {
                            onUpdateFilter(
                                filterState.copy(
                                    folderScope = SearchFolderScope.UNFILED,
                                    selectedFolders = emptySet()
                                )
                            )
                        }
                    )
                }
                items(filteredFolders, key = { "folder_$it" }) { folder ->
                    val isSelected = filterState.folderScope == SearchFolderScope.SPECIFIC &&
                        folder in filterState.selectedFolders
                    val entity = customFolderEntities.find { it.name.equals(folder, ignoreCase = true) }
                    val iconRes = getFolderIconRes(entity?.iconName)
                    val accent = entity?.colorHex?.takeIf { it.isNotBlank() }?.let { hex ->
                        parseHexColor(hex, defaultColor = MaterialTheme.colorScheme.primary, isDark = isDark)
                    }
                    FolderChipItem(
                        folder = folder,
                        isSelected = isSelected,
                        painter = painterResource(id = iconRes),
                        accentColor = accent,
                        onClick = {
                            val nextFolders = if (isSelected) {
                                filterState.selectedFolders - folder
                            } else {
                                filterState.selectedFolders + folder
                            }
                            onUpdateFilter(
                                filterState.copy(
                                    folderScope = if (nextFolders.isEmpty()) SearchFolderScope.ALL else SearchFolderScope.SPECIFIC,
                                    selectedFolders = nextFolders
                                )
                            )
                        }
                    )
                }
                item(key = "scope_archived") {
                    FolderChipItem(
                        folder = stringResource(R.string.search_include_archived),
                        isSelected = filterState.includeArchived,
                        painter = painterResource(id = R.drawable.ic_custom_archive),
                        onClick = {
                            onUpdateFilter(filterState.copy(includeArchived = !filterState.includeArchived))
                        }
                    )
                }
            }

            // 4. Date Range
            SearchSheetPillSection(
                title = stringResource(R.string.search_section_date),
                description = stringResource(R.string.search_section_date_hint)
            ) {
                items(SearchDateRange.entries, key = { it.name }) { range ->
                    SearchPill(
                        label = stringResource(range.labelResource),
                        selected = filterState.dateRange == range,
                        onClick = { onUpdateFilter(filterState.copy(dateRange = range)) }
                    )
                }
            }

            // 5. Match Scope
            SearchSheetPillSection(
                title = stringResource(R.string.search_section_match_in),
                description = stringResource(R.string.search_section_match_in_hint)
            ) {
                items(SearchMatchScope.entries, key = { it.name }) { scope ->
                    SearchPill(
                        label = stringResource(scope.labelResource),
                        selected = filterState.matchScope == scope,
                        onClick = { onUpdateFilter(filterState.copy(matchScope = scope)) }
                    )
                }
            }

            // 6. Attributes
            SearchSheetPillSection(
                title = stringResource(R.string.search_section_attributes),
                description = stringResource(R.string.search_section_attributes_hint)
            ) {
                item(key = "attr_ocr") {
                    SearchPill(
                        label = stringResource(R.string.search_attr_has_ocr),
                        leadingIconRes = R.drawable.ic_custom_ocr,
                        selected = filterState.onlyWithExtractedText,
                        onClick = {
                            onUpdateFilter(filterState.copy(onlyWithExtractedText = !filterState.onlyWithExtractedText))
                        },
                        modifier = Modifier.testTag("search_filter_has_ocr")
                    )
                }
                item(key = "attr_media") {
                    SearchPill(
                        label = stringResource(R.string.search_attr_has_media),
                        leadingIconRes = R.drawable.ic_custom_attachment,
                        selected = filterState.onlyWithAttachments,
                        onClick = {
                            onUpdateFilter(filterState.copy(onlyWithAttachments = !filterState.onlyWithAttachments))
                        }
                    )
                }
                item(key = "attr_large") {
                    SearchPill(
                        label = stringResource(R.string.search_attr_large_notes),
                        leadingIconRes = R.drawable.ic_custom_markdown,
                        selected = filterState.onlyLargeFileNotes,
                        onClick = {
                            onUpdateFilter(filterState.copy(onlyLargeFileNotes = !filterState.onlyLargeFileNotes))
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = onDismissRequest,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text(
                    text = if (resultCount > 0) {
                        pluralStringResource(R.plurals.filter_show_items, resultCount, resultCount)
                    } else {
                        stringResource(R.string.common_done)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchSortBottomSheet(
    selectedSort: SearchSortOrder,
    onSelectSort: (SearchSortOrder) -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier
) {
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 3.dp,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = CircleShape,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_custom_list),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column {
                    Text(
                        text = stringResource(R.string.search_sort_sheet_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.search_sort_sheet_subtitle),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.secondary,
                        letterSpacing = 1.sp
                    )
                }
            }

            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SearchSortOrder.entries.forEach { order ->
                    SearchPill(
                        label = stringResource(order.labelResource),
                        selected = selectedSort == order,
                        onClick = {
                            onSelectSort(order)
                            onDismissRequest()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchSheetPillSection(
    title: String,
    description: String,
    content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit
) {
    val listState = rememberLazyListState()
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SettingsSubsectionHeader(
            title = title,
            description = description
        )
        LazyRow(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .horizontalFadingEdges(lazyListState = listState, fadeWidth = 24.dp),
            contentPadding = PaddingValues(horizontal = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content
        )
    }
}
