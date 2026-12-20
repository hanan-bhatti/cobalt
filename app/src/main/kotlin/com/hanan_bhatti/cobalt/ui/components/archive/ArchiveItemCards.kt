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

import androidx.compose.ui.res.stringResource
import android.content.Intent
import android.util.LruCache
import androidx.compose.foundation.isSystemInDarkTheme
import com.hanan_bhatti.cobalt.util.CobaltCustomTabsLauncher
import com.hanan_bhatti.cobalt.util.ItemTitleResolver
import com.hanan_bhatti.cobalt.util.displayTitle
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowRgb565
import coil3.request.crossfade
import coil3.size.Precision
import kotlin.math.roundToInt
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.data.model.SavedItemType
import com.hanan_bhatti.cobalt.data.model.getBestImagePath
import com.hanan_bhatti.cobalt.data.model.resolvedImageAttachments
import com.hanan_bhatti.cobalt.media.mediaSynopsis
import com.hanan_bhatti.cobalt.media.mediaTypeLabel
import com.hanan_bhatti.cobalt.ui.components.common.labelResource
import com.hanan_bhatti.cobalt.R
import java.text.SimpleDateFormat
import java.lang.ref.WeakReference
import java.util.Date
import java.util.Locale
import com.hanan_bhatti.cobalt.ui.theme.ArchiveLinkColor
import com.hanan_bhatti.cobalt.ui.theme.ArchiveImageVideoColor
import com.hanan_bhatti.cobalt.ui.theme.ArchiveCodeColor
import com.hanan_bhatti.cobalt.ui.theme.ArchiveTextColor
import com.hanan_bhatti.cobalt.ui.theme.ArchiveAudioColor
import com.hanan_bhatti.cobalt.ui.theme.ArchiveMediaColor
import com.hanan_bhatti.cobalt.ui.theme.toThemeColor
import android.net.Uri
import androidx.compose.ui.text.font.FontStyle
import com.hanan_bhatti.cobalt.data.repository.SettingsRepository
import com.hanan_bhatti.cobalt.ui.theme.LocalCobaltTypography
import androidx.compose.runtime.compositionLocalOf
import com.hanan_bhatti.cobalt.ui.components.common.TransitionCoordinator
import com.hanan_bhatti.cobalt.ui.components.common.maybeSharedBounds
import com.hanan_bhatti.cobalt.ui.components.common.maybeSharedHeroAnchor
import com.hanan_bhatti.cobalt.ui.components.common.maybeSharedTitleAnchor
import com.hanan_bhatti.cobalt.ui.components.common.maybeSkipToLookaheadSize
import com.hanan_bhatti.cobalt.ui.components.markdown.CodeHighlighter
import com.hanan_bhatti.cobalt.ui.components.markdown.parseMarkdown
import com.hanan_bhatti.cobalt.ui.components.media.UnavailableMediaPlaceholder

val LocalArchiveCardStyle = compositionLocalOf { SettingsRepository.CARD_STYLE_EDITORIAL }
internal val LocalEditorialTimeFormat = compositionLocalOf<String?> { null }

@Composable
internal fun rememberEditorialTimeFormat(): String {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    return remember(context, configuration) { editorialTimeFormat(context) }
}

private fun Any?.isNotNullOrBlank(): Boolean {
    return this != null && this.toString().isNotBlank()
}

@Composable
private fun rememberCardThumbnailModel(
    data: Any?,
    widthDp: Int,
    heightDp: Int,
    itemId: String? = null
): Any? {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val wPx = (widthDp * density).roundToInt().coerceAtLeast(64)
    val hPx = (heightDp * density).roundToInt().coerceAtLeast(64)
    return remember(context, data, wPx, hPx, itemId) {
        if (data == null) null
        else {
            val cacheKey = if (itemId != null) {
                "card_thumb_${itemId}_${data.hashCode()}_${wPx}x${hPx}"
            } else {
                null
            }
            if (itemId != null && cacheKey != null) {
                TransitionCoordinator.registerThumbCacheKey(itemId, cacheKey)
            }
            ImageRequest.Builder(context)
                .data(data)
                .size(wPx, hPx)
                .precision(Precision.INEXACT)
                .allowRgb565(true)
                .apply {
                    if (cacheKey != null) memoryCacheKey(cacheKey)
                }
                .crossfade(false)
                .build()
        }
    }
}

@Composable
private fun EditorialSinglePassRow(
    hasTrailingMediaBlock: Boolean,
    trailingWidth: androidx.compose.ui.unit.Dp = 100.dp,
    minHeightWithMedia: androidx.compose.ui.unit.Dp = 92.dp,
    content: @Composable () -> Unit
) {
    Layout(
        content = content,
        modifier = Modifier.fillMaxWidth()
    ) { measurables, constraints ->
        val maxW = constraints.maxWidth
        val trailingW = if (hasTrailingMediaBlock && measurables.size > 1) {
            trailingWidth.roundToPx().coerceAtMost(maxW)
        } else {
            0
        }
        val mainMaxW = (maxW - trailingW).coerceAtLeast(0)
        val mainPlaceable = measurables[0].measure(
            constraints.copy(minWidth = mainMaxW, maxWidth = mainMaxW, minHeight = 0)
        )
        val minRowH = if (hasTrailingMediaBlock) minHeightWithMedia.roundToPx() else 0
        val rowH = maxOf(mainPlaceable.height, minRowH).coerceAtLeast(constraints.minHeight)
        val trailingPlaceable = if (hasTrailingMediaBlock && measurables.size > 1) {
            measurables[1].measure(Constraints.fixed(trailingW, rowH))
        } else {
            null
        }
        layout(maxW, rowH) {
            mainPlaceable.placeRelative(0, 0)
            trailingPlaceable?.placeRelative(mainMaxW, 0)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalSharedTransitionApi::class)
@Composable
fun ArchiveItemCard(
    item: SavedItem,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    onManageFolders: () -> Unit,
    onArchive: () -> Unit,
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
    isSelectionMode: Boolean = false,
    folderColors: Map<String, String> = emptyMap(),
    onLongClick: (() -> Unit)? = null,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    cardStyle: String = LocalArchiveCardStyle.current,
    showDateOnlyTime: Boolean = false,
    onPin: (() -> Unit)? = null
) {
    val activeStyle = cardStyle.ifBlank { LocalArchiveCardStyle.current }
    if (activeStyle == SettingsRepository.CARD_STYLE_CLASSIC) {
        ClassicArchiveItemCard(
            item = item,
            onClick = onClick,
            onDelete = onDelete,
            onManageFolders = onManageFolders,
            onArchive = onArchive,
            modifier = modifier,
            isSelected = isSelected,
            isSelectionMode = isSelectionMode,
            folderColors = folderColors,
            onLongClick = onLongClick,
            sharedTransitionScope = sharedTransitionScope,
            animatedVisibilityScope = animatedVisibilityScope,
            onPin = onPin
        )
    } else {
        EditorialArchiveItemCard(
            item = item,
            onClick = onClick,
            onDelete = onDelete,
            onManageFolders = onManageFolders,
            onArchive = onArchive,
            modifier = modifier,
            isSelected = isSelected,
            isSelectionMode = isSelectionMode,
            folderColors = folderColors,
            onLongClick = onLongClick,
            sharedTransitionScope = sharedTransitionScope,
            animatedVisibilityScope = animatedVisibilityScope,
            showDateOnlyTime = showDateOnlyTime,
            onPin = onPin
        )
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalSharedTransitionApi::class)
private enum class ArchiveCardMotion { None, Detail, HomeHub }

@Composable
private fun archiveCardMotion(itemId: String): ArchiveCardMotion = remember(itemId) {
    derivedStateOf(structuralEqualityPolicy()) {
        when {
            TransitionCoordinator.isDetailTransitionFor(itemId) -> ArchiveCardMotion.Detail
            TransitionCoordinator.isHomeHubTransition() && itemId in TransitionCoordinator.homeVisibleItemIds ->
                ArchiveCardMotion.HomeHub
            else -> ArchiveCardMotion.None
        }
    }
}.value

private fun Modifier.archiveSelectionScale(scale: State<Float>?): Modifier =
    if (scale == null) this else graphicsLayer {
        val value = scale.value
        scaleX = value
        scaleY = value
    }

@Composable
fun ClassicArchiveItemCard(
    item: SavedItem,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    onManageFolders: () -> Unit,
    onArchive: () -> Unit,
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
    isSelectionMode: Boolean = false,
    folderColors: Map<String, String> = emptyMap(),
    onLongClick: (() -> Unit)? = null,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    onPin: (() -> Unit)? = null
) {
    var showContextMenu by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }

    val scale = if (isSelectionMode) {
        animateFloatAsState(
            targetValue = if (isSelected) 1.04f else 1.0f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
            label = "card_scale"
        )
    } else {
        null
    }

    // Dynamic coloring based on type
    val isDark = com.hanan_bhatti.cobalt.ui.theme.LocalIsDarkTheme.current
    val typeColor = when (item.type) {
        SavedItemType.LINK -> ArchiveLinkColor
        SavedItemType.IMAGE, SavedItemType.VIDEO -> ArchiveImageVideoColor
        SavedItemType.CODE -> ArchiveCodeColor
        SavedItemType.TEXT -> ArchiveTextColor
        SavedItemType.AUDIO -> ArchiveAudioColor
        SavedItemType.MEDIA -> ArchiveMediaColor
    }.toThemeColor(isDark)

    Box(
        modifier = modifier
            .padding(4.dp)
            .archiveSelectionScale(scale)
    ) {
        val motion = archiveCardMotion(item.id)
        val isDetailTransition = motion == ArchiveCardMotion.Detail
        val enableSharedBounds = motion != ArchiveCardMotion.None

        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (isSelected) {
                    MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.18f else 0.10f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                }
            ),
            border = BorderStroke(
                width = if (isSelected) 1.5.dp else 0.5.dp,
                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 4.dp else 0.dp),
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (enableSharedBounds) {
                        Modifier.maybeSharedBounds(
                            sharedTransitionScope = sharedTransitionScope,
                            animatedVisibilityScope = animatedVisibilityScope,
                            key = "card_${item.id}",
                            clipShape = RoundedCornerShape(18.dp),
                            zIndexInOverlay = 1f,
                            enabled = true
                        )
                    } else Modifier
                )
                .combinedClickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick,
                    onLongClick = onLongClick ?: { showContextMenu = true }
                )
                .testTag("item_card_${item.id}")
        ) {
            Column(modifier = Modifier.maybeSkipToLookaheadSize(sharedTransitionScope, enabled = enableSharedBounds).padding(10.dp)) {
                // Header: Icon + Type + Date
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .background(typeColor.copy(alpha = 0.15f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        val iconResId = when (item.type) {
                            SavedItemType.LINK -> R.drawable.ic_custom_link
                            SavedItemType.IMAGE -> R.drawable.ic_custom_image
                            SavedItemType.VIDEO -> R.drawable.ic_custom_video
                            SavedItemType.CODE -> R.drawable.ic_custom_code
                            SavedItemType.TEXT -> R.drawable.ic_custom_text
                            SavedItemType.AUDIO -> R.drawable.ic_custom_voice
                            SavedItemType.MEDIA -> R.drawable.ic_custom_movie
                        }
                        Icon(
                            painter = painterResource(id = iconResId),
                            contentDescription = null,
                            tint = typeColor,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = if (item.type == SavedItemType.MEDIA) mediaTypeLabel(context, item.mediaType) else context.getString(item.type.labelResource),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = typeColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    if (isSelectionMode) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primary
                                    else Color.Transparent
                                )
                                .border(
                                    width = if (isSelected) 0.dp else 1.5.dp,
                                    color = if (isSelected) Color.Transparent else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_custom_check),
                                    contentDescription = stringResource(R.string.archive_cards_a11y_selected),
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    } else {
                        val formattedDate = remember(item.timestamp) {
                            formatCachedDate("MMM dd, yyyy", item.timestamp)
                        }
                        Text(
                            text = formattedDate,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            maxLines = 1
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Title
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.displayTitle(context),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .weight(1f)
                            .maybeSharedTitleAnchor(
                                sharedTransitionScope = sharedTransitionScope,
                                animatedVisibilityScope = animatedVisibilityScope,
                                key = "title_${item.id}",
                                enabled = isDetailTransition
                            )
                    )

                    if (item.type == SavedItemType.LINK) {
                        val isDark = com.hanan_bhatti.cobalt.ui.theme.LocalIsDarkTheme.current
                        IconButton(
                            onClick = {
                                CobaltCustomTabsLauncher.launch(
                                    context = context,
                                    url = item.content,
                                    isDarkTheme = isDark,
                                    itemId = item.id,
                                    itemTitle = item.displayTitle(context)
                                )
                            },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_custom_link_external),
                                contentDescription = stringResource(R.string.archive_cards_a11y_open_in_browser),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                // Sub-description
                val cDesc = resolveCardDescription(item)
                if (cDesc.isNotBlank() && cDesc.lowercase() != item.displayTitle(context).trim().lowercase()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    val primaryColor = MaterialTheme.colorScheme.primary
                    val codeFont = com.hanan_bhatti.cobalt.ui.theme.LocalCobaltTypography.current.codeFontFamily
                    val parsedDesc = remember(cDesc, primaryColor, codeFont) {
                        parseMarkdown(cDesc, primaryColor, codeFontFamily = codeFont)
                    }
                    Text(
                        text = parsedDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Media Preview (if applicable)
                val displayImage = item.getBestImagePath()
                val showMediaPreview = displayImage.isNotNullOrBlank() ||
                        item.type == SavedItemType.VIDEO ||
                        item.type == SavedItemType.AUDIO ||
                        item.type == SavedItemType.CODE

                if (showMediaPreview) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(90.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    ) {
                        val hasImage = displayImage.isNotNullOrBlank() && item.type != SavedItemType.AUDIO

                        if (item.isUnavailable) {
                            com.hanan_bhatti.cobalt.ui.components.media.UnavailableMediaPlaceholder(
                                modifier = Modifier.fillMaxSize()
                            )
                        } else if (hasImage) {
                            val canAnchorMedia = item.type == SavedItemType.IMAGE ||
                                item.type == SavedItemType.LINK ||
                                item.type == SavedItemType.MEDIA
                            AsyncImage(
                                model = rememberCardThumbnailModel(displayImage, 180, 180, item.id),
                                contentDescription = item.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .maybeSharedHeroAnchor(
                                        sharedTransitionScope = sharedTransitionScope,
                                        animatedVisibilityScope = animatedVisibilityScope,
                                        key = "media_${item.id}",
                                        clipShape = RoundedCornerShape(12.dp),
                                        enabled = isDetailTransition && canAnchorMedia
                                    )
                                    .clip(RoundedCornerShape(12.dp))
                            )
                            if (item.type == SavedItemType.VIDEO) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .background(Color.Black.copy(alpha = 0.5f), CircleShape)
                                        .align(Alignment.Center),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_custom_play),
                                        contentDescription = stringResource(R.string.archive_cards_a11y_video),
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            } else if (item.type == SavedItemType.IMAGE) {
                                val imageCount = remember(item) { item.resolvedImageAttachments().size }
                                if (imageCount > 1) {
                                    MultiImageCountBadge(
                                        count = imageCount,
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(6.dp)
                                    )
                                }
                            }
                        } else {
                            when (item.type) {
                                SavedItemType.VIDEO -> {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                brush = Brush.verticalGradient(
                                                    colors = listOf(
                                                        ArchiveImageVideoColor.copy(alpha = 0.15f),
                                                        MaterialTheme.colorScheme.error.copy(alpha = 0.25f)
                                                    )
                                                )
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                painter = painterResource(id = R.drawable.ic_custom_video),
                                                contentDescription = stringResource(R.string.archive_cards_a11y_video),
                                                tint = ArchiveImageVideoColor,
                                                modifier = Modifier.size(24.dp)
                                            )
                                            Text(
                                                text = stringResource(R.string.archive_cards_video_media),
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = ArchiveImageVideoColor
                                            )
                                        }
                                    }
                                }
                                SavedItemType.AUDIO -> {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                brush = Brush.verticalGradient(
                                                    colors = listOf(
                                                        ArchiveAudioColor.copy(alpha = 0.15f),
                                                        ArchiveTextColor.copy(alpha = 0.25f)
                                                    )
                                                )
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                painter = painterResource(id = R.drawable.ic_custom_voice),
                                                contentDescription = stringResource(R.string.archive_cards_a11y_audio),
                                                tint = ArchiveAudioColor,
                                                modifier = Modifier.size(24.dp)
                                            )
                                            Text(
                                                text = stringResource(R.string.archive_cards_audio_recording),
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = ArchiveAudioColor
                                            )
                                        }
                                    }
                                }
                                SavedItemType.CODE -> {
                                    val isDark = com.hanan_bhatti.cobalt.ui.theme.LocalIsDarkTheme.current
                                    val codeText = remember(item.content, isDark) {
                                        com.hanan_bhatti.cobalt.ui.components.markdown.CodeHighlighter.highlight(item.content.take(400), isDark)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                            .padding(6.dp)
                                    ) {
                                        Text(
                                            text = codeText,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = LocalCobaltTypography.current.codeFontFamily
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 8,
                                            overflow = TextOverflow.Clip,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                                else -> {
                                    Box(
                                        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_custom_link),
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Tags / Folders
                val customFoldersList = item.folders
                if (customFoldersList.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        customFoldersList.take(3).forEach { folder ->
                            val isArchiveBadge = folder == "Archive"
                            val folderColor = if (isArchiveBadge) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                val hex = folderColors[folder]
                                parseHexColor(hex, MaterialTheme.colorScheme.primary, isDark = isDark)
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = folderColor.copy(alpha = 0.15f),
                                border = BorderStroke(0.5.dp, folderColor.copy(alpha = 0.3f))
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    if (isArchiveBadge) {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_custom_archive),
                                            contentDescription = null,
                                            modifier = Modifier.size(10.dp).padding(end = 2.dp),
                                            tint = folderColor
                                        )
                                    }
                                    Text(
                                        text = folder,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = folderColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.widthIn(max = 60.dp)
                                    )
                                }
                            }
                        }
                        if (customFoldersList.size > 3) {
                            Text(
                                text = "+${customFoldersList.size - 3}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        if (showContextMenu) {
            ArchiveCardContextMenu(
                expanded = true,
                onDismissRequest = { showContextMenu = false },
                item = item,
                isDark = isDark,
                onManageFolders = onManageFolders,
                onArchive = onArchive,
                onDelete = onDelete,
                onPin = onPin
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalSharedTransitionApi::class)
@Composable
fun ArchiveItemRow(
    item: SavedItem,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    onManageFolders: () -> Unit,
    onArchive: () -> Unit,
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
    isSelectionMode: Boolean = false,
    folderColors: Map<String, String> = emptyMap(),
    onLongClick: (() -> Unit)? = null,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    cardStyle: String = LocalArchiveCardStyle.current,
    isAlternateRow: Boolean = false,
    showTopDivider: Boolean = false,
    showBottomDivider: Boolean = true,
    showDateOnlyTime: Boolean = false,
    onPin: (() -> Unit)? = null
) {
    val activeStyle = cardStyle.ifBlank { LocalArchiveCardStyle.current }
    if (activeStyle == SettingsRepository.CARD_STYLE_CLASSIC) {
        ClassicArchiveItemRow(
            item = item,
            onClick = onClick,
            onDelete = onDelete,
            onManageFolders = onManageFolders,
            onArchive = onArchive,
            modifier = modifier,
            isSelected = isSelected,
            isSelectionMode = isSelectionMode,
            folderColors = folderColors,
            onLongClick = onLongClick,
            sharedTransitionScope = sharedTransitionScope,
            animatedVisibilityScope = animatedVisibilityScope,
            onPin = onPin
        )
    } else {
        EditorialArchiveItemRow(
            item = item,
            onClick = onClick,
            onDelete = onDelete,
            onManageFolders = onManageFolders,
            onArchive = onArchive,
            modifier = modifier,
            isSelected = isSelected,
            isSelectionMode = isSelectionMode,
            folderColors = folderColors,
            onLongClick = onLongClick,
            sharedTransitionScope = sharedTransitionScope,
            animatedVisibilityScope = animatedVisibilityScope,
            isAlternateRow = isAlternateRow,
            showTopDivider = showTopDivider,
            showBottomDivider = showBottomDivider,
            showDateOnlyTime = showDateOnlyTime,
            onPin = onPin
        )
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalSharedTransitionApi::class)
@Composable
fun ClassicArchiveItemRow(
    item: SavedItem,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    onManageFolders: () -> Unit,
    onArchive: () -> Unit,
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
    isSelectionMode: Boolean = false,
    folderColors: Map<String, String> = emptyMap(),
    onLongClick: (() -> Unit)? = null,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    onPin: (() -> Unit)? = null
) {
    // Similar to Card but horizontally aligned
    var showContextMenu by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }

    val scale = if (isSelectionMode) {
        animateFloatAsState(
            targetValue = if (isSelected) 1.02f else 1.0f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
            label = "row_scale"
        )
    } else {
        null
    }

    val typeColor = when (item.type) {
        SavedItemType.LINK -> ArchiveLinkColor
        SavedItemType.IMAGE, SavedItemType.VIDEO -> ArchiveImageVideoColor
        SavedItemType.CODE -> ArchiveCodeColor
        SavedItemType.TEXT -> ArchiveTextColor
        SavedItemType.AUDIO -> ArchiveAudioColor
        SavedItemType.MEDIA -> ArchiveMediaColor
    }

    Box(
        modifier = modifier
            .padding(horizontal = 4.dp, vertical = 2.dp)
            .archiveSelectionScale(scale)
    ) {
        val motion = archiveCardMotion(item.id)
        val isDetailTransition = motion == ArchiveCardMotion.Detail
        val enableSharedBounds = motion != ArchiveCardMotion.None

        val isDark = com.hanan_bhatti.cobalt.ui.theme.LocalIsDarkTheme.current
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (isSelected) {
                    MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.18f else 0.10f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                }
            ),
            border = BorderStroke(
                width = if (isSelected) 1.5.dp else 0.5.dp,
                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (enableSharedBounds) {
                        Modifier.maybeSharedBounds(
                            sharedTransitionScope = sharedTransitionScope,
                            animatedVisibilityScope = animatedVisibilityScope,
                            key = "card_${item.id}",
                            clipShape = RoundedCornerShape(16.dp),
                            zIndexInOverlay = 1f,
                            enabled = true
                        )
                    } else Modifier
                )
                .combinedClickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick,
                    onLongClick = onLongClick ?: { showContextMenu = true }
                )
                .testTag("item_row_${item.id}")
        ) {
            Row(modifier = Modifier.maybeSkipToLookaheadSize(sharedTransitionScope, enabled = enableSharedBounds).padding(12.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                // Left thumbnail
                val displayImage = item.getBestImagePath()
                val hasImage = displayImage.isNotNullOrBlank() && item.type != SavedItemType.AUDIO

                if (item.isUnavailable) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    ) {
                        com.hanan_bhatti.cobalt.ui.components.media.UnavailableMediaPlaceholder(
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                } else if (hasImage) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    ) {
                        val canAnchorMedia = item.type == SavedItemType.IMAGE ||
                            item.type == SavedItemType.LINK ||
                            item.type == SavedItemType.MEDIA
                        AsyncImage(
                            model = rememberCardThumbnailModel(displayImage, 88, 88, item.id),
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .maybeSharedHeroAnchor(
                                    sharedTransitionScope = sharedTransitionScope,
                                    animatedVisibilityScope = animatedVisibilityScope,
                                    key = "media_${item.id}",
                                    clipShape = RoundedCornerShape(12.dp),
                                    enabled = isDetailTransition && canAnchorMedia
                                )
                                .clip(RoundedCornerShape(12.dp))
                        )
                        if (item.type == SavedItemType.VIDEO) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .background(Color.Black.copy(alpha = 0.5f), CircleShape)
                                    .align(Alignment.Center),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_custom_play),
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(10.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                } else if (item.type == SavedItemType.CODE) {
                    val isDark = com.hanan_bhatti.cobalt.ui.theme.LocalIsDarkTheme.current
                    val codeText = remember(item.content, isDark) {
                        com.hanan_bhatti.cobalt.ui.components.markdown.CodeHighlighter.highlight(item.content.take(400), isDark)
                    }
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                            .padding(6.dp)
                    ) {
                        Text(
                            text = codeText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = LocalCobaltTypography.current.codeFontFamily
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 7,
                            overflow = TextOverflow.Clip,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                } else {
                    val iconResId = when (item.type) {
                        SavedItemType.LINK -> R.drawable.ic_custom_link
                        SavedItemType.TEXT -> R.drawable.ic_custom_text
                        SavedItemType.AUDIO -> R.drawable.ic_custom_voice
                        SavedItemType.VIDEO -> R.drawable.ic_custom_video
                        SavedItemType.IMAGE -> R.drawable.ic_custom_image
                        SavedItemType.CODE -> R.drawable.ic_custom_code
                        SavedItemType.MEDIA -> R.drawable.ic_custom_movie
                    }
                    val placeholderBg = typeColor.copy(alpha = 0.15f)
                    val placeholderTint = typeColor

                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(placeholderBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = iconResId),
                            contentDescription = null,
                            tint = placeholderTint,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                }

                // Middle Content
                Column(modifier = Modifier.weight(1f)) {
                    // Type & Date
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = (if (item.type == SavedItemType.MEDIA) mediaTypeLabel(context, item.mediaType) else context.getString(item.type.labelResource)).uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = typeColor
                        )
                        val formattedDate = remember(item.timestamp) {
                            formatCachedDate("MMM dd", item.timestamp)
                        }
                        Text(
                            text = formattedDate,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = item.displayTitle(context),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.maybeSharedTitleAnchor(
                            sharedTransitionScope = sharedTransitionScope,
                            animatedVisibilityScope = animatedVisibilityScope,
                            key = "title_${item.id}",
                            enabled = isDetailTransition
                        )
                    )

                    val cDesc = remember(item.id, item.content, item.linkDescription, item.extractedText) {
                        resolveCardDescription(item)
                    }
                    val cardTitle = item.displayTitle(context)
                    if (cDesc.isNotBlank() && cDesc.lowercase() != cardTitle.trim().lowercase()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        val primaryColor = MaterialTheme.colorScheme.primary
                        val codeFontFamily = com.hanan_bhatti.cobalt.ui.theme.LocalCobaltTypography.current.codeFontFamily
                        val parsedDescription = remember(cDesc, primaryColor, codeFontFamily) {
                            parseMarkdown(cDesc, primaryColor, codeFontFamily = codeFontFamily)
                        }
                        Text(
                            text = parsedDescription,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (isSelectionMode) {
                    Spacer(modifier = Modifier.width(10.dp))
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.primary
                                else Color.Transparent
                            )
                            .border(
                                width = if (isSelected) 0.dp else 1.5.dp,
                                color = if (isSelected) Color.Transparent else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_custom_check),
                                contentDescription = stringResource(R.string.archive_cards_a11y_selected),
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }

        if (showContextMenu) {
            ArchiveCardContextMenu(
                expanded = true,
                onDismissRequest = { showContextMenu = false },
                item = item,
                isDark = isDark,
                onManageFolders = onManageFolders,
                onArchive = onArchive,
                onDelete = onDelete,
                onPin = onPin
            )
        }
    }
}

private val cachedDateFormatters = object : ThreadLocal<MutableMap<String, SimpleDateFormat>>() {
    override fun initialValue(): MutableMap<String, SimpleDateFormat> = HashMap()
}

private fun formatCachedDate(pattern: String, timestamp: Long, locale: Locale = Locale.getDefault()): String {
    val key = "$pattern|${locale.toLanguageTag()}"
    val map = cachedDateFormatters.get()!!
    val formatter = map.getOrPut(key) { SimpleDateFormat(pattern, locale) }
    return formatter.format(Date(timestamp))
}

private fun formatRelativeDate(context: android.content.Context, timestamp: Long): String {
    val now = System.currentTimeMillis()
    val diff = (now - timestamp).coerceAtLeast(0)
    val minutes = diff / (60 * 1000)
    val hours = diff / (60 * 60 * 1000)
    val days = diff / (24 * 60 * 60 * 1000)
    return when {
        minutes < 1 -> context.getString(R.string.dock_just_now)
        minutes < 60 -> context.getString(R.string.dock_minutes_ago, minutes)
        hours < 24 -> context.getString(R.string.dock_hours_ago, hours)
        days < 7 -> context.getString(R.string.dock_days_ago, days)
        else -> formatCachedDate("MMM d", timestamp)
    }
}

private fun formatEditorialTimePill(
    context: android.content.Context,
    timestamp: Long,
    timeOnly: Boolean,
    timeFormat: String? = null
): String {
    if (timeOnly) {
        return formatCachedDate(timeFormat ?: editorialTimeFormat(context), timestamp)
    }
    return formatRelativeDate(context, timestamp)
}

private fun editorialTimeFormat(context: android.content.Context): String =
    if (android.text.format.DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a"

private val domainCache = LruCache<String, String>(512)

private fun extractDomain(url: String): String {
    domainCache.get(url)?.let { return it }
    val domain = runCatching {
        val uri = Uri.parse(url)
        val host = uri.host ?: url
        host.removePrefix("www.")
    }.getOrDefault(url)
    domainCache.put(url, domain)
    return domain
}

internal class EditorialCardText(
    val itemRef: WeakReference<SavedItem>,
    val displayTitle: String,
    val excerpt: String,
    val datePillText: String,
    val metaText: String
)

private val editorialCardTextCache = object : LruCache<String, EditorialCardText>(512 * 1024) {
    override fun sizeOf(key: String, value: EditorialCardText): Int =
        128 + (key.length + value.displayTitle.length + value.excerpt.length + value.datePillText.length + value.metaText.length) * 2
}

private fun editorialCardTextKey(itemId: String, showDateOnlyTime: Boolean): String =
    if (showDateOnlyTime) "$itemId|t" else "$itemId|r"

private fun resolveAndCacheEditorialCardText(
    context: android.content.Context,
    item: SavedItem,
    showDateOnlyTime: Boolean,
    timeFormat: String?
): EditorialCardText {
    val key = editorialCardTextKey(item.id, showDateOnlyTime)
    val cached = editorialCardTextCache.get(key)
    if (cached != null && cached.itemRef.get() === item) return cached
    val displayTitle = item.displayTitle(context)
    val excerpt = cachedEditorialExcerpt(item, displayTitle)
    val datePillText = formatEditorialTimePill(context, item.timestamp, timeOnly = showDateOnlyTime, timeFormat = timeFormat)
    val metaText = if (item.type == SavedItemType.LINK) {
        val domain = extractDomain(item.content)
        val secondary = item.folders.firstOrNull()
        listOfNotNull(domain.takeIf { it.isNotBlank() }, secondary).joinToString(" · ")
    } else {
        editorialMetaSummary(context, item, includeDate = null)
    }
    val entry = EditorialCardText(WeakReference(item), displayTitle, excerpt, datePillText, metaText)
    editorialCardTextCache.put(key, entry)
    return entry
}

/**
 * Precomputes editorial card display strings off the UI thread so even slow drags
 * and normal scrolling hit an O(1) LRU cache with zero Uri.parse, regex, or date work.
 */
internal fun prewarmEditorialCardTexts(
    context: android.content.Context,
    items: List<SavedItem>,
    showDateOnlyTime: Boolean,
    timeFormat: String?
) {
    val appContext = context.applicationContext
    val limit = items.size.coerceAtMost(400)
    for (i in 0 until limit) {
        resolveAndCacheEditorialCardText(appContext, items[i], showDateOnlyTime, timeFormat)
    }
}

private fun detectCodeLanguage(title: String, content: String): String {
    val cleanTitle = title.trim().uppercase()
    val known = listOf("KOTLIN", "JAVA", "PYTHON", "RUST", "GO", "SWIFT", "TYPESCRIPT", "JAVASCRIPT", "C++", "C", "HTML", "CSS", "SQL", "BASH", "JSON", "XML", "YAML")
    for (lang in known) {
        if (cleanTitle.contains(lang)) return lang
    }
    val firstLine = content.lineSequence().firstOrNull()?.trim()?.uppercase() ?: ""
    for (lang in known) {
        if (firstLine.contains(lang)) return lang
    }
    return "CODE"
}

private fun resolveCardDescription(item: SavedItem): String {
    val rawDesc = when (item.type) {
        SavedItemType.MEDIA -> item.mediaSynopsis()
        SavedItemType.IMAGE, SavedItemType.VIDEO, SavedItemType.AUDIO -> item.extractedText?.trim().orEmpty()
        else -> item.linkDescription?.trim() ?: item.content.trim()
    }
    val readable = com.hanan_bhatti.cobalt.notes.CobaltMentionParser.toReadablePlainText(rawDesc)
    return ItemTitleResolver.getDisplaySafeDescription(readable, item.type)
}

private val editorialHeading = Regex("^#{1,6}\\s+")
private val editorialRule = Regex("^([*\\-_])\\1{2,}$")
private val editorialBoldAsterisks = Regex("\\*\\*(.*?)\\*\\*")
private val editorialBoldUnderscores = Regex("__(.*?)__")
private class EditorialExcerpt(
    val item: WeakReference<SavedItem>,
    val title: String,
    val text: String
)

private val editorialCardExcerpts = object : LruCache<String, EditorialExcerpt>(256 * 1024) {
    override fun sizeOf(key: String, value: EditorialExcerpt): Int =
        96 + (key.length + value.title.length + value.text.length) * 2
}

private fun cachedEditorialExcerpt(item: SavedItem, title: String): String {
    val cached = editorialCardExcerpts.get(item.id)
    if (cached != null && cached.item.get() === item && cached.title == title) return cached.text
    val excerpt = resolveEditorialExcerpt(item, title)
    editorialCardExcerpts.put(item.id, EditorialExcerpt(WeakReference(item), title, excerpt))
    return excerpt
}

private fun resolveEditorialExcerpt(item: SavedItem, displayTitle: String): String {
    val raw = resolveCardDescription(item)
    if (raw.isBlank()) return ""
    val normalizedTitle = displayTitle.trim().lowercase()
    return buildString {
        var firstLine = true
        raw.lineSequence().forEach { line ->
            var cleaned = line.trim()
            if (cleaned.startsWith('#')) cleaned = cleaned.replace(editorialHeading, "")
            when (cleaned.firstOrNull()) {
                '*', '-', '_' -> cleaned = cleaned.replace(editorialRule, "")
                else -> Unit
            }
            if ("**" in cleaned) cleaned = cleaned.replace(editorialBoldAsterisks, "$1")
            if ("__" in cleaned) cleaned = cleaned.replace(editorialBoldUnderscores, "$1")
            cleaned = cleaned.replace("`", "").trim()
            if (cleaned.isEmpty()) return@forEach
            if (firstLine) {
                firstLine = false
                if (normalizedTitle.isNotEmpty()) {
                    val first = cleaned.lowercase()
                    if (first.startsWith(normalizedTitle) && first.length <= normalizedTitle.length + 2) {
                        return@forEach
                    }
                }
            }
            if (isNotEmpty()) append('\n')
            append(cleaned)
        }
    }
}

private fun editorialMetaSummary(
    context: android.content.Context,
    item: SavedItem,
    includeDate: String? = null
): String {
    val primaryTag = when {
        item.folders.isNotEmpty() -> item.folders.first()
        item.type == SavedItemType.MEDIA -> mediaTypeLabel(context, item.mediaType)
        item.type == SavedItemType.IMAGE || item.type == SavedItemType.VIDEO ||
            item.type == SavedItemType.AUDIO || item.type == SavedItemType.CODE -> context.getString(item.type.labelResource)
        else -> null
    }
    return listOfNotNull(primaryTag?.takeIf { it.isNotBlank() }, includeDate?.takeIf { it.isNotBlank() })
        .joinToString(" · ")
}

@Composable
private fun ArchiveCardContextMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    item: SavedItem,
    isDark: Boolean,
    onManageFolders: () -> Unit,
    onArchive: () -> Unit,
    onDelete: () -> Unit,
    onPin: (() -> Unit)? = null
) {
    val context = LocalContext.current
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest
    ) {
        if (item.type == SavedItemType.LINK) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.archive_cards_open_link), style = MaterialTheme.typography.bodyMedium) },
                onClick = {
                    onDismissRequest()
                    CobaltCustomTabsLauncher.launch(
                        context = context,
                        url = item.content,
                        isDarkTheme = isDark,
                        itemId = item.id,
                        itemTitle = item.displayTitle(context)
                    )
                },
                leadingIcon = {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_custom_link_external),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            )
        }
        DropdownMenuItem(
            text = { Text(stringResource(R.string.archive_cards_move_to_folder), style = MaterialTheme.typography.bodyMedium) },
            onClick = { onDismissRequest(); onManageFolders() },
            leadingIcon = { Icon(painterResource(id = R.drawable.ic_custom_folder_open), null, modifier = Modifier.size(20.dp)) }
        )
        if (onPin != null) {
            DropdownMenuItem(
                text = { Text(stringResource(if (item.isPinned) R.string.action_unpin_item else R.string.action_pin_item), style = MaterialTheme.typography.bodyMedium) },
                onClick = { onDismissRequest(); onPin() },
                leadingIcon = { Icon(painterResource(id = if (item.isPinned) R.drawable.ic_custom_unpin else R.drawable.ic_custom_pin), null, modifier = Modifier.size(20.dp)) }
            )
        }
        val isArchived = item.isArchived
        DropdownMenuItem(
            text = { Text(stringResource(if (isArchived) R.string.archive_restore_action else R.string.archive_move_action), style = MaterialTheme.typography.bodyMedium) },
            onClick = { onDismissRequest(); onArchive() },
            leadingIcon = { Icon(painterResource(id = if (isArchived) R.drawable.ic_custom_unarchive else R.drawable.ic_custom_archive), null, modifier = Modifier.size(20.dp)) }
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.archive_cards_delete), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error) },
            onClick = { onDismissRequest(); onDelete() },
            leadingIcon = { Icon(painterResource(id = R.drawable.ic_custom_delete), null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp)) }
        )
    }
}

@Composable
private fun EditorialLinkOpenButton(
    item: SavedItem,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    IconButton(
        onClick = {
            CobaltCustomTabsLauncher.launch(
                context = context,
                url = item.content,
                isDarkTheme = isDark,
                itemId = item.id,
                itemTitle = item.displayTitle(context)
            )
        },
        modifier = modifier.size(24.dp)
    ) {
        Icon(
            painter = painterResource(id = R.drawable.ic_custom_link_external),
            contentDescription = stringResource(R.string.archive_cards_a11y_open_in_browser),
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
            modifier = Modifier.size(15.dp)
        )
    }
}

@Composable
private fun EditorialQuietFooter(
    metaText: String,
    modifier: Modifier = Modifier,
    trailingContent: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = metaText,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        if (trailingContent != null) {
            Spacer(modifier = Modifier.width(6.dp))
            trailingContent()
        }
    }
}

@Composable
private fun EditorialSelectionIndicator(
    isSelected: Boolean,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(
                if (isSelected) MaterialTheme.colorScheme.primary
                else Color.Transparent
            )
            .border(
                width = if (isSelected) 0.dp else 1.5.dp,
                color = if (isSelected) Color.Transparent else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                shape = CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        if (isSelected) {
            Icon(
                painter = painterResource(id = R.drawable.ic_custom_check),
                contentDescription = stringResource(R.string.archive_cards_a11y_selected),
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(13.dp)
            )
        }
    }
}

private class SwissGridSeamState {
    var isLeftColumn: Boolean = true
    var isRightColumn: Boolean = false
    var topMediaHeightPx: Float = 0f
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalSharedTransitionApi::class)
@Composable
fun EditorialArchiveItemCard(
    item: SavedItem,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    onManageFolders: () -> Unit,
    onArchive: () -> Unit,
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
    isSelectionMode: Boolean = false,
    folderColors: Map<String, String> = emptyMap(),
    onLongClick: (() -> Unit)? = null,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    showDateOnlyTime: Boolean = false,
    onPin: (() -> Unit)? = null
) {
    var showContextMenu by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }

    val scale = if (isSelectionMode) {
        animateFloatAsState(
            targetValue = if (isSelected) 0.985f else 1.0f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
            label = "editorial_card_scale"
        )
    } else {
        null
    }

    val isDark = com.hanan_bhatti.cobalt.ui.theme.LocalIsDarkTheme.current
    val motion = archiveCardMotion(item.id)
    val isDetailTransition = motion == ArchiveCardMotion.Detail
    val enableSharedBounds = motion != ArchiveCardMotion.None

    val displayTitle = remember(item.id, item.title, item.type, item.timestamp) {
        item.displayTitle(context)
    }
    val cDesc = remember(item, displayTitle) {
        when (item.type) {
            SavedItemType.TEXT, SavedItemType.IMAGE, SavedItemType.VIDEO, SavedItemType.LINK ->
                cachedEditorialExcerpt(item, displayTitle)
            else -> ""
        }
    }
    val isQuoteStyle = item.type == SavedItemType.TEXT &&
        (cDesc.startsWith("\"") || cDesc.startsWith("\u201C"))
    val timeFormat = if (showDateOnlyTime) LocalEditorialTimeFormat.current else null
    val datePillText = remember(context, item.timestamp, showDateOnlyTime, timeFormat) {
        formatEditorialTimePill(context, item.timestamp, timeOnly = showDateOnlyTime, timeFormat = timeFormat)
    }
    val rawDisplayImage = item.getBestImagePath()
    val hasLinkImage = item.type == SavedItemType.LINK &&
        rawDisplayImage.isNotNullOrBlank()
    val isPurePhotoTile = (item.type == SavedItemType.IMAGE || item.type == SavedItemType.VIDEO) &&
        !item.isUnavailable &&
        rawDisplayImage.isNotNullOrBlank() &&
        item.title.isBlank() &&
        item.extractedText.isNullOrBlank() &&
        item.folders.isEmpty()

    val backgroundColor = MaterialTheme.colorScheme.background
    val solidHairlineColor = MaterialTheme.colorScheme.outlineVariant.compositeOver(backgroundColor)
    val seamState = remember { SwissGridSeamState() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .onPlaced { coords ->
                val x = coords.positionInParent().x
                val parentW = coords.parentLayoutCoordinates?.size?.width?.toFloat() ?: 0f
                seamState.isLeftColumn = x < 4f
                seamState.isRightColumn = parentW > 0f && x >= 4f
            }
            .archiveSelectionScale(scale)
    ) {
        Surface(
            shape = RectangleShape,
            color = if (isSelected) {
                MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.18f else 0.10f)
            } else {
                backgroundColor
            },
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (enableSharedBounds) {
                        Modifier.maybeSharedBounds(
                            sharedTransitionScope = sharedTransitionScope,
                            animatedVisibilityScope = animatedVisibilityScope,
                            key = "card_${item.id}",
                            clipShape = RectangleShape,
                            enabled = true
                        )
                    } else Modifier
                )
                .combinedClickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick,
                    onLongClick = onLongClick ?: { showContextMenu = true }
                )
                .drawWithContent {
                    drawContent()
                    val strokePx = 1.dp.toPx()
                    val halfPx = strokePx / 2f
                    val mediaH = seamState.topMediaHeightPx.coerceIn(0f, size.height)

                    // Center 1dp vertical seam (0.5dp per adjacent edge to prevent double opacity)
                    if (seamState.isLeftColumn) {
                        val lineX = size.width - (halfPx / 2f)
                        if (mediaH > 0f) {
                            drawLine(
                                color = backgroundColor,
                                start = Offset(lineX, 0f),
                                end = Offset(lineX, mediaH),
                                strokeWidth = halfPx
                            )
                        }
                        if (mediaH < size.height) {
                            drawLine(
                                color = solidHairlineColor,
                                start = Offset(lineX, mediaH),
                                end = Offset(lineX, size.height),
                                strokeWidth = halfPx
                            )
                        }
                    } else if (seamState.isRightColumn) {
                        val lineX = halfPx / 2f
                        if (mediaH > 0f) {
                            drawLine(
                                color = backgroundColor,
                                start = Offset(lineX, 0f),
                                end = Offset(lineX, mediaH),
                                strokeWidth = halfPx
                            )
                        }
                        if (mediaH < size.height) {
                            drawLine(
                                color = solidHairlineColor,
                                start = Offset(lineX, mediaH),
                                end = Offset(lineX, size.height),
                                strokeWidth = halfPx
                            )
                        }
                    }

                    // Bottom 1dp seam (background cut on pure full-bleed photo tiles, hairline otherwise)
                    val bottomY = size.height - halfPx
                    drawLine(
                        color = if (isPurePhotoTile) backgroundColor else solidHairlineColor,
                        start = Offset(0f, bottomY),
                        end = Offset(size.width, bottomY),
                        strokeWidth = strokePx
                    )
                }
                .testTag("item_card_${item.id}")
        ) {
            Column(modifier = Modifier.fillMaxWidth().maybeSkipToLookaheadSize(sharedTransitionScope, enabled = enableSharedBounds)) {
                when (item.type) {
                    SavedItemType.TEXT -> {
                        remember(item.id, item.type) { seamState.topMediaHeightPx = 0f }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top
                            ) {
                                EditorialPreviewText(
                                    text = displayTitle,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 6.dp)
                                        .maybeSharedTitleAnchor(
                                            sharedTransitionScope = sharedTransitionScope,
                                            animatedVisibilityScope = animatedVisibilityScope,
                                            key = "title_${item.id}",
                                            enabled = isDetailTransition
                                        )
                                )
                                if (isSelectionMode) {
                                    EditorialSelectionIndicator(isSelected = isSelected)
                                } else {
                                    EditorialDatePill(text = datePillText, overMedia = false, isDark = isDark)
                                }
                            }

                            if (cDesc.isNotBlank()) {
                                Spacer(modifier = Modifier.height(5.dp))
                                EditorialPreviewText(
                                    text = cDesc,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontStyle = if (isQuoteStyle) FontStyle.Italic else FontStyle.Normal
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.84f),
                                    maxLines = 4,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            val folderTag = item.folders.firstOrNull().orEmpty()
                            if (folderTag.isNotBlank()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                EditorialPreviewText(
                                    text = folderTag,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    SavedItemType.IMAGE, SavedItemType.VIDEO -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .onPlaced { coords -> seamState.topMediaHeightPx = coords.size.height.toFloat() }
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        ) {
                            if (item.isUnavailable) {
                                com.hanan_bhatti.cobalt.ui.components.media.UnavailableMediaPlaceholder(
                                    Modifier
                                        .fillMaxWidth()
                                        .height(148.dp)
                                )
                            } else if (rawDisplayImage.isNotNullOrBlank()) {
                                AsyncImage(
                                    model = rememberCardThumbnailModel(rawDisplayImage, 200, 230, item.id),
                                    contentDescription = item.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 124.dp, max = 230.dp)
                                        .maybeSharedHeroAnchor(
                                            sharedTransitionScope = sharedTransitionScope,
                                            animatedVisibilityScope = animatedVisibilityScope,
                                            key = "media_${item.id}",
                                            clipShape = RectangleShape,
                                            enabled = isDetailTransition && item.type == SavedItemType.IMAGE
                                        )
                                )
                                if (item.type == SavedItemType.VIDEO) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .background(Color.Black.copy(alpha = 0.50f), CircleShape)
                                            .align(Alignment.Center),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_custom_play),
                                            contentDescription = stringResource(R.string.archive_cards_a11y_video),
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                } else if (item.type == SavedItemType.IMAGE) {
                                    val imageCount = remember(item) { item.resolvedImageAttachments().size }
                                    if (imageCount > 1) {
                                        MultiImageCountBadge(
                                            count = imageCount,
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(8.dp)
                                        )
                                    }
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(132.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        painter = painterResource(id = if (item.type == SavedItemType.VIDEO) R.drawable.ic_custom_video else R.drawable.ic_custom_image),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(8.dp)
                            ) {
                                if (isSelectionMode) {
                                    EditorialSelectionIndicator(isSelected = isSelected)
                                } else {
                                    EditorialDatePill(text = datePillText, overMedia = true, isDark = isDark)
                                }
                            }
                        }

                        if (!isPurePhotoTile) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = displayTitle,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.maybeSharedTitleAnchor(
                                        sharedTransitionScope = sharedTransitionScope,
                                        animatedVisibilityScope = animatedVisibilityScope,
                                        key = "title_${item.id}",
                                        enabled = isDetailTransition
                                    )
                                )

                                if (cDesc.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = cDesc,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                val meta = editorialMetaSummary(context, item, includeDate = null)
                                if (meta.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = meta,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    SavedItemType.LINK -> {
                        if (hasLinkImage) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(114.dp)
                                    .onPlaced { coords -> seamState.topMediaHeightPx = coords.size.height.toFloat() }
                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                            ) {
                                AsyncImage(
                                    model = rememberCardThumbnailModel(rawDisplayImage, 200, 120, item.id),
                                    contentDescription = item.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .maybeSharedHeroAnchor(
                                            sharedTransitionScope = sharedTransitionScope,
                                            animatedVisibilityScope = animatedVisibilityScope,
                                            key = "media_${item.id}",
                                            clipShape = RectangleShape,
                                            enabled = isDetailTransition
                                        )
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(8.dp)
                                ) {
                                    if (isSelectionMode) {
                                        EditorialSelectionIndicator(isSelected = isSelected)
                                    } else {
                                        EditorialDatePill(text = datePillText, overMedia = true, isDark = isDark)
                                    }
                                }
                            }
                        } else {
                            remember(item.id, item.type, hasLinkImage) { seamState.topMediaHeightPx = 0f }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 11.dp)
                        ) {
                            if (hasLinkImage) {
                                Text(
                                    text = displayTitle,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.maybeSharedTitleAnchor(
                                        sharedTransitionScope = sharedTransitionScope,
                                        animatedVisibilityScope = animatedVisibilityScope,
                                        key = "title_${item.id}",
                                        enabled = isDetailTransition
                                    )
                                )
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Text(
                                        text = displayTitle,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(end = 6.dp)
                                            .maybeSharedTitleAnchor(
                                                sharedTransitionScope = sharedTransitionScope,
                                                animatedVisibilityScope = animatedVisibilityScope,
                                                key = "title_${item.id}",
                                                enabled = isDetailTransition
                                            )
                                    )
                                    if (isSelectionMode) {
                                        EditorialSelectionIndicator(isSelected = isSelected)
                                    } else {
                                        EditorialDatePill(text = datePillText, overMedia = false, isDark = isDark)
                                    }
                                }
                            }

                            if (cDesc.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = cDesc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.80f),
                                    maxLines = if (hasLinkImage) 2 else 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Spacer(modifier = Modifier.height(7.dp))
                            val domain = remember(item.content) { extractDomain(item.content) }
                            val secondary = item.folders.firstOrNull()
                            val linkLabel = listOfNotNull(domain.takeIf { it.isNotBlank() }, secondary).joinToString(" · ")

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.weight(1f, fill = false)
                                ) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_custom_link),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.9f),
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Text(
                                        text = linkLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.9f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (!isSelectionMode) {
                                    EditorialLinkOpenButton(item = item, isDark = isDark)
                                }
                            }
                        }
                    }

                    SavedItemType.AUDIO -> {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .fillMaxWidth()
                                .onPlaced { coords -> seamState.topMediaHeightPx = coords.size.height.toFloat() }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .background(MaterialTheme.colorScheme.primary, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_custom_play),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(11.dp)
                                    )
                                }

                                val heights = listOf(6.dp, 13.dp, 19.dp, 10.dp, 20.dp, 14.dp, 17.dp, 8.dp, 15.dp, 11.dp)
                                Row(
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    heights.forEachIndexed { i, h ->
                                        Box(
                                            Modifier
                                                .width(2.5.dp)
                                                .height(h)
                                                .background(
                                                    if (i % 2 == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                                                    CircleShape
                                                )
                                        )
                                    }
                                }

                                if (isSelectionMode) {
                                    EditorialSelectionIndicator(isSelected = isSelected)
                                } else {
                                    EditorialDatePill(text = datePillText, overMedia = false, isDark = isDark)
                                }
                            }
                        }

                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                            Text(
                                text = displayTitle,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.maybeSharedTitleAnchor(
                                    sharedTransitionScope = sharedTransitionScope,
                                    animatedVisibilityScope = animatedVisibilityScope,
                                    key = "title_${item.id}",
                                    enabled = isDetailTransition
                                )
                            )

                            if (item.extractedText.isNotNullOrBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "\"${item.extractedText!!.trim()}\"",
                                    style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.82f),
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            val meta = editorialMetaSummary(context, item, includeDate = null)
                            if (meta.isNotBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    SavedItemType.CODE -> {
                        val lang = remember(item.title, item.content) { detectCodeLanguage(item.title, item.content) }
                        val codeFont = LocalCobaltTypography.current.codeFontFamily

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            modifier = Modifier
                                .fillMaxWidth()
                                .onPlaced { coords -> seamState.topMediaHeightPx = coords.size.height.toFloat() }
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(Modifier.size(5.dp).background(MaterialTheme.colorScheme.error.copy(alpha = 0.75f), CircleShape))
                                        Box(Modifier.size(5.dp).background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.75f), CircleShape))
                                        Box(Modifier.size(5.dp).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.75f), CircleShape))
                                        Spacer(Modifier.width(2.dp))
                                        Text(
                                            text = lang,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = codeFont,
                                                fontWeight = FontWeight.Medium
                                            ),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                                        )
                                    }

                                    if (isSelectionMode) {
                                        EditorialSelectionIndicator(isSelected = isSelected)
                                    } else {
                                        EditorialDatePill(text = datePillText, overMedia = false, isDark = isDark)
                                    }
                                }

                                Spacer(modifier = Modifier.height(6.dp))

                                val codeText = remember(item.content, isDark) {
                                    com.hanan_bhatti.cobalt.ui.components.markdown.CodeHighlighter.highlight(item.content.take(400), isDark)
                                }
                                Text(
                                    text = codeText,
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = codeFont),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 5,
                                    overflow = TextOverflow.Clip,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                            Text(
                                text = displayTitle,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.maybeSharedTitleAnchor(
                                    sharedTransitionScope = sharedTransitionScope,
                                    animatedVisibilityScope = animatedVisibilityScope,
                                    key = "title_${item.id}",
                                    enabled = isDetailTransition
                                )
                            )

                            val folderTag = item.folders.firstOrNull().orEmpty()
                            if (folderTag.isNotBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = folderTag,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    SavedItemType.MEDIA -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(176.dp)
                                .onPlaced { coords -> seamState.topMediaHeightPx = coords.size.height.toFloat() }
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        ) {
                            if (rawDisplayImage.isNotNullOrBlank()) {
                                AsyncImage(
                                    model = rememberCardThumbnailModel(rawDisplayImage, 200, 180, item.id),
                                    contentDescription = item.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .maybeSharedHeroAnchor(
                                            sharedTransitionScope = sharedTransitionScope,
                                            animatedVisibilityScope = animatedVisibilityScope,
                                            key = "media_${item.id}",
                                            clipShape = RectangleShape,
                                            enabled = isDetailTransition
                                        )
                                )
                            } else {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_custom_movie),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                                        modifier = Modifier.size(36.dp)
                                    )
                                }
                            }

                            Surface(
                                color = Color.Black.copy(alpha = 0.68f),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(8.dp)
                            ) {
                                Text(
                                    text = mediaTypeLabel(context, item.mediaType),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(8.dp)
                            ) {
                                if (isSelectionMode) {
                                    EditorialSelectionIndicator(isSelected = isSelected)
                                } else {
                                    EditorialDatePill(text = datePillText, overMedia = true, isDark = isDark)
                                }
                            }
                        }

                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                            Text(
                                text = displayTitle,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.maybeSharedTitleAnchor(
                                    sharedTransitionScope = sharedTransitionScope,
                                    animatedVisibilityScope = animatedVisibilityScope,
                                    key = "title_${item.id}",
                                    enabled = isDetailTransition
                                )
                            )

                            val synopsis = item.mediaSynopsis()
                            if (synopsis.isNotBlank()) {
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = synopsis,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            val meta = editorialMetaSummary(context, item, includeDate = null)
                            if (meta.isNotBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showContextMenu) {
            ArchiveCardContextMenu(
                expanded = true,
                onDismissRequest = { showContextMenu = false },
                item = item,
                isDark = isDark,
                onManageFolders = onManageFolders,
                onArchive = onArchive,
                onDelete = onDelete,
                onPin = onPin
            )
        }
    }
}

@Composable
private fun EditorialDatePill(
    text: String,
    overMedia: Boolean,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val containerColor = when {
        overMedia -> com.hanan_bhatti.cobalt.ui.theme.MediaPillOverlayBg
        isDark -> MaterialTheme.colorScheme.surfaceContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val borderColor = if (overMedia) {
        com.hanan_bhatti.cobalt.ui.theme.MediaPillOverlayBorder
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)
    }
    val contentColor = if (overMedia) {
        com.hanan_bhatti.cobalt.ui.theme.MediaPillOverlayFg
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(100.dp))
            .background(containerColor)
            .border(width = 0.5.dp, color = borderColor, shape = RoundedCornerShape(100.dp))
            .padding(horizontal = 7.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        EditorialPreviewText(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            maxLines = 1,
            softWrap = false
        )
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalSharedTransitionApi::class)
@Composable
fun EditorialArchiveItemRow(
    item: SavedItem,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    onManageFolders: () -> Unit,
    onArchive: () -> Unit,
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
    isSelectionMode: Boolean = false,
    folderColors: Map<String, String> = emptyMap(),
    onLongClick: (() -> Unit)? = null,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    isAlternateRow: Boolean = false,
    showTopDivider: Boolean = false,
    showBottomDivider: Boolean = true,
    showDateOnlyTime: Boolean = false,
    onPin: (() -> Unit)? = null
) {
    var showContextMenu by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }

    val scale = if (isSelectionMode) {
        animateFloatAsState(
            targetValue = if (isSelected) 0.99f else 1.0f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
            label = "editorial_row_scale"
        )
    } else {
        null
    }

    val isDark = com.hanan_bhatti.cobalt.ui.theme.LocalIsDarkTheme.current
    val motion = archiveCardMotion(item.id)
    val isDetailTransition = motion == ArchiveCardMotion.Detail
    val enableSharedBounds = motion != ArchiveCardMotion.None

    val rawDisplayImage = item.getBestImagePath()
    val hasImage = rawDisplayImage.isNotNullOrBlank() &&
        item.type != SavedItemType.AUDIO
    val displayImage = if (hasImage) rawDisplayImage else null
    val hasTrailingMediaBlock = hasImage || item.isUnavailable || item.type == SavedItemType.CODE
    val editorialTimeFormat = LocalEditorialTimeFormat.current
    val cardText = remember(context, item, showDateOnlyTime, editorialTimeFormat) {
        resolveAndCacheEditorialCardText(context, item, showDateOnlyTime, editorialTimeFormat)
    }
    val displayTitle = cardText.displayTitle
    val cDesc = cardText.excerpt
    val isQuoteStyle = item.type == SavedItemType.TEXT &&
        (cDesc.startsWith("\"") || cDesc.startsWith("\u201C"))
    val datePillText = cardText.datePillText
    val rowMetaText = cardText.metaText

    Box(
        modifier = modifier
            .fillMaxWidth()
            .archiveSelectionScale(scale)
    ) {
        Surface(
            shape = RectangleShape,
            color = if (isSelected) {
                MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.18f else 0.10f)
            } else {
                MaterialTheme.colorScheme.background
            },
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (enableSharedBounds) {
                        Modifier.maybeSharedBounds(
                            sharedTransitionScope = sharedTransitionScope,
                            animatedVisibilityScope = animatedVisibilityScope,
                            key = "card_${item.id}",
                            clipShape = RectangleShape,
                            enabled = true
                        )
                    } else Modifier
                )
                .combinedClickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick,
                    onLongClick = onLongClick ?: { showContextMenu = true }
                )
                .testTag("item_row_${item.id}")
        ) {
            Column(modifier = Modifier.fillMaxWidth().maybeSkipToLookaheadSize(sharedTransitionScope, enabled = enableSharedBounds)) {
                if (showTopDivider) {
                    HorizontalDivider(
                        thickness = 0.75.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f),
                        modifier = Modifier.padding(start = 18.dp)
                    )
                }
                EditorialSinglePassRow(hasTrailingMediaBlock = hasTrailingMediaBlock) {
                    // Full-width info column (left gutter reclaimed for info)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = 18.dp,
                                end = if (hasTrailingMediaBlock) 12.dp else 16.dp,
                                top = 12.dp,
                                bottom = 12.dp
                            )
                    ) {
                        if (hasTrailingMediaBlock) {
                            Text(
                                text = displayTitle,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.maybeSharedTitleAnchor(
                                    sharedTransitionScope = sharedTransitionScope,
                                    animatedVisibilityScope = animatedVisibilityScope,
                                    key = "title_${item.id}",
                                    enabled = isDetailTransition
                                )
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top
                            ) {
                                Text(
                                    text = displayTitle,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 10.dp)
                                        .maybeSharedTitleAnchor(
                                            sharedTransitionScope = sharedTransitionScope,
                                            animatedVisibilityScope = animatedVisibilityScope,
                                            key = "title_${item.id}",
                                            enabled = isDetailTransition
                                        )
                                )
                                if (isSelectionMode) {
                                    EditorialSelectionIndicator(isSelected = isSelected)
                                } else {
                                    EditorialDatePill(
                                        text = datePillText,
                                        overMedia = false,
                                        isDark = isDark
                                    )
                                }
                            }
                        }

                        if (cDesc.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = cDesc,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontStyle = if (isQuoteStyle) FontStyle.Italic else FontStyle.Normal
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.82f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (rowMetaText.isNotBlank() || (!hasTrailingMediaBlock && item.type == SavedItemType.LINK)) {
                            Spacer(modifier = Modifier.height(7.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier.weight(1f, fill = false)
                                ) {
                                    if (item.type == SavedItemType.LINK) {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_custom_link),
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.9f),
                                            modifier = Modifier.size(11.dp)
                                        )
                                    } else if (item.type == SavedItemType.AUDIO) {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_custom_voice),
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.9f),
                                            modifier = Modifier.size(11.dp)
                                        )
                                    }
                                    if (rowMetaText.isNotBlank()) {
                                        Text(
                                            text = rowMetaText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (item.type == SavedItemType.LINK) {
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.9f)
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (!hasTrailingMediaBlock && item.type == SavedItemType.LINK) {
                                    EditorialLinkOpenButton(item = item, isDark = isDark)
                                }
                            }
                        }
                    }

                    // Crisp 0dp-gap trailing media / code block with top-right visible date pill
                    if (item.isUnavailable) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        ) {
                            com.hanan_bhatti.cobalt.ui.components.media.UnavailableMediaPlaceholder(Modifier.fillMaxSize())
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 8.dp, end = 8.dp)
                            ) {
                                if (isSelectionMode) {
                                    EditorialSelectionIndicator(isSelected = isSelected)
                                } else {
                                    EditorialDatePill(text = datePillText, overMedia = true, isDark = isDark)
                                }
                            }
                        }
                    } else if (hasImage) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        ) {
                            val canAnchorMedia = item.type == SavedItemType.IMAGE ||
                                item.type == SavedItemType.LINK ||
                                item.type == SavedItemType.MEDIA
                            AsyncImage(
                                model = rememberCardThumbnailModel(displayImage, 110, 120, item.id),
                                contentDescription = item.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .maybeSharedHeroAnchor(
                                        sharedTransitionScope = sharedTransitionScope,
                                        animatedVisibilityScope = animatedVisibilityScope,
                                        key = "media_${item.id}",
                                        clipShape = RectangleShape,
                                        enabled = isDetailTransition && canAnchorMedia
                                    )
                            )
                            if (item.type == SavedItemType.VIDEO) {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .background(Color.Black.copy(alpha = 0.52f), CircleShape)
                                        .align(Alignment.Center),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_custom_play),
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(11.dp)
                                    )
                                }
                            } else if (item.type == SavedItemType.IMAGE) {
                                val imageCount = remember(item) { item.resolvedImageAttachments().size }
                                if (imageCount > 1) {
                                    MultiImageCountBadge(
                                        count = imageCount,
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(6.dp)
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 8.dp, end = 8.dp)
                            ) {
                                if (isSelectionMode) {
                                    EditorialSelectionIndicator(isSelected = isSelected)
                                } else {
                                    EditorialDatePill(text = datePillText, overMedia = true, isDark = isDark)
                                }
                            }
                        }
                    } else if (item.type == SavedItemType.CODE) {
                        val codeText = remember(item.content, isDark) {
                            com.hanan_bhatti.cobalt.ui.components.markdown.CodeHighlighter.highlight(item.content.take(400), isDark)
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                .padding(8.dp)
                        ) {
                            Text(
                                text = codeText,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = LocalCobaltTypography.current.codeFontFamily
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 5,
                                overflow = TextOverflow.Clip,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier.align(Alignment.TopEnd)
                            ) {
                                if (isSelectionMode) {
                                    EditorialSelectionIndicator(isSelected = isSelected)
                                } else {
                                    EditorialDatePill(text = datePillText, overMedia = true, isDark = isDark)
                                }
                            }
                        }
                    }
                }

                if (showBottomDivider) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                    ) {
                        Spacer(modifier = Modifier.width(18.dp))
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f))
                        )
                        if (hasTrailingMediaBlock) {
                            Box(
                                modifier = Modifier
                                    .width(100.dp)
                                    .fillMaxHeight()
                                    .background(MaterialTheme.colorScheme.background)
                            )
                        }
                    }
                }
            }
        }

        if (showContextMenu) {
            ArchiveCardContextMenu(
                expanded = true,
                onDismissRequest = { showContextMenu = false },
                item = item,
                isDark = isDark,
                onManageFolders = onManageFolders,
                onArchive = onArchive,
                onDelete = onDelete,
                onPin = onPin
            )
        }
    }
}

@Composable
private fun MultiImageCountBadge(
    count: Int,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = Color.Black.copy(alpha = 0.64f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_custom_image),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(11.dp)
            )
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp
                ),
                color = Color.White
            )
        }
    }
}

/**
 * Lightweight zero-text, zero-image, zero-layer placeholder shown only during active
 * high-speed scrollbar thumb dragging. Eliminates StaticLayout shaping, Compose subtree
 * churn, favicon bitmap uploads, and GC pressure while keeping 100% of real card
 * animations and visual effects intact during normal scrolling and at rest.
 */
@Composable
fun FastScrubSkeletonRow(
    seed: Int,
    hasMediaHint: Boolean,
    isEditorialStyle: Boolean,
    showBottomDivider: Boolean = true,
    modifier: Modifier = Modifier
) {
    val barColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.85f)
    val softColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f)
    val dividerColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    val titleFraction = 0.52f + ((seed and 7) * 0.05f)
    val bodyFraction = 0.72f + (((seed ushr 3) and 3) * 0.06f)

    if (isEditorialStyle) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.24f)
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(softColor)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(titleFraction)
                            .height(14.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(barColor)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(bodyFraction)
                            .height(11.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(softColor)
                    )
                }
                if (hasMediaHint) {
                    Box(
                        modifier = Modifier
                            .size(width = 72.dp, height = 64.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(barColor)
                    )
                }
            }
            if (showBottomDivider) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(dividerColor)
                )
            }
        }
    } else {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .height(84.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(titleFraction)
                        .height(14.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(barColor)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(bodyFraction)
                        .height(11.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(softColor)
                )
            }
            if (hasMediaHint) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(barColor)
                )
            }
        }
    }
}

@Composable
fun FastScrubSkeletonCard(
    seed: Int,
    hasMediaHint: Boolean,
    isEditorialStyle: Boolean,
    modifier: Modifier = Modifier
) {
    val barColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.85f)
    val softColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f)
    val cardShape = if (isEditorialStyle) RectangleShape else RoundedCornerShape(20.dp)
    val bgColor = if (isEditorialStyle) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.surfaceContainerLow
    val cardHeight = if (hasMediaHint) 196.dp else 132.dp
    val titleFraction = 0.58f + ((seed and 7) * 0.04f)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(cardHeight)
            .clip(cardShape)
            .background(bgColor)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (hasMediaHint) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(barColor)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth(titleFraction)
                .height(14.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(barColor)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth(0.84f)
                .height(11.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(softColor)
        )
    }
}
