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

package com.hanan_bhatti.cobalt.ui.components.archive

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.data.model.SavedItemType
import com.hanan_bhatti.cobalt.data.repository.SettingsRepository
import com.hanan_bhatti.cobalt.ui.components.common.labelResource
import java.util.Locale

private val pinnedCategoryOrder = listOf(
    SavedItemType.TEXT,
    SavedItemType.LINK,
    SavedItemType.IMAGE,
    SavedItemType.VIDEO,
    SavedItemType.CODE,
    SavedItemType.AUDIO,
    SavedItemType.MEDIA,
)

@Composable
internal fun HomePinnedHeader(
    expanded: Boolean,
    count: Int,
    onToggle: () -> Unit,
) {
    Surface(onClick = onToggle, color = MaterialTheme.colorScheme.background) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_custom_pin),
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = stringResource(R.string.home_pinned_header),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                painter = painterResource(if (expanded) R.drawable.ic_custom_chevron_up else R.drawable.ic_custom_chevron_down),
                contentDescription = stringResource(
                    if (expanded) R.string.home_pinned_collapse else R.string.home_pinned_expand
                ),
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.secondary,
            )
        }
    }
}

@Composable
internal fun HomePinnedSection(
    pinnedItems: List<SavedItem>,
    expanded: Boolean,
    folderColors: Map<String, String>,
    selectedItemIds: Set<String> = emptySet(),
    isSelectionMode: Boolean = false,
    onToggleExpanded: () -> Unit,
    onItemClick: (SavedItem) -> Unit,
    onItemLongClick: (SavedItem) -> Unit,
    onTogglePin: (SavedItem) -> Unit,
    onDelete: (SavedItem) -> Unit,
    onManageFolders: (SavedItem) -> Unit,
    onArchive: (SavedItem) -> Unit,
) {
    if (pinnedItems.isEmpty()) return

    val grouped = remember(pinnedItems) {
        val byType = pinnedItems.groupBy { it.type }
        pinnedCategoryOrder.mapNotNull { type ->
            val list = byType[type]
                ?.sortedByDescending { it.pinnedAt ?: it.timestamp }
                ?.takeIf { it.isNotEmpty() }
                ?: return@mapNotNull null
            type to list
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        HomePinnedHeader(
            expanded = expanded,
            count = pinnedItems.size,
            onToggle = onToggleExpanded,
        )
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                grouped.forEach { (type, typeItems) ->
                    PinnedCategoryRow(
                        type = type,
                        items = typeItems,
                        folderColors = folderColors,
                        selectedItemIds = selectedItemIds,
                        isSelectionMode = isSelectionMode,
                        onItemClick = onItemClick,
                        onItemLongClick = onItemLongClick,
                        onTogglePin = onTogglePin,
                        onDelete = onDelete,
                        onManageFolders = onManageFolders,
                        onArchive = onArchive,
                    )
                }
            }
        }
    }
}

@Composable
private fun PinnedCategoryRow(
    type: SavedItemType,
    items: List<SavedItem>,
    folderColors: Map<String, String>,
    selectedItemIds: Set<String>,
    isSelectionMode: Boolean,
    onItemClick: (SavedItem) -> Unit,
    onItemLongClick: (SavedItem) -> Unit,
    onTogglePin: (SavedItem) -> Unit,
    onDelete: (SavedItem) -> Unit,
    onManageFolders: (SavedItem) -> Unit,
    onArchive: (SavedItem) -> Unit,
) {
    val isClassic = LocalArchiveCardStyle.current == SettingsRepository.CARD_STYLE_CLASSIC
    val lazyRowState = rememberLazyListState()
    val canScrollLeft by remember { derivedStateOf { lazyRowState.canScrollBackward } }
    val canScrollRight by remember { derivedStateOf { lazyRowState.canScrollForward } }
    val leftFadeAlpha by animateFloatAsState(if (canScrollLeft) 1f else 0f, label = "leftFade")
    val rightFadeAlpha by animateFloatAsState(if (canScrollRight) 1f else 0f, label = "rightFade")
    val bgColor = MaterialTheme.colorScheme.background

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = stringResource(type.labelResource).uppercase(Locale.getDefault()),
                style = MaterialTheme.typography.labelSmall.copy(
                    letterSpacing = 0.8.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "· ${items.size}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Box(modifier = Modifier.fillMaxWidth()) {
            LazyRow(
                state = lazyRowState,
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = if (isClassic) 16.dp else 0.dp),
                horizontalArrangement = Arrangement.spacedBy(if (isClassic) 10.dp else 0.dp),
            ) {
                items(items, key = { "${it.id}_pinned" }) { item ->
                    ArchiveItemCard(
                        item = item,
                        onClick = { onItemClick(item) },
                        onDelete = { onDelete(item) },
                        onManageFolders = { onManageFolders(item) },
                        onArchive = { onArchive(item) },
                        isSelected = item.id in selectedItemIds,
                        isSelectionMode = isSelectionMode,
                        onLongClick = { onItemLongClick(item) },
                        onPin = { onTogglePin(item) },
                        folderColors = folderColors,
                        modifier = Modifier.width(204.dp),
                    )
                }
            }

            if (leftFadeAlpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .width(28.dp)
                            .fillMaxHeight()
                            .background(Brush.horizontalGradient(listOf(bgColor.copy(alpha = leftFadeAlpha), Color.Transparent)))
                    )
                }
            }

            if (rightFadeAlpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .width(28.dp)
                            .fillMaxHeight()
                            .background(Brush.horizontalGradient(listOf(Color.Transparent, bgColor.copy(alpha = rightFadeAlpha))))
                    )
                }
            }
        }
    }
}
