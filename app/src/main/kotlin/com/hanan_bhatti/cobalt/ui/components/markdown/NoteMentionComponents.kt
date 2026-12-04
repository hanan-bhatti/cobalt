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

package com.hanan_bhatti.cobalt.ui.components.markdown

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.util.LruCache
import coil3.compose.AsyncImage
import coil3.memory.MemoryCache
import coil3.request.ImageRequest
import coil3.request.crossfade
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.data.model.ImageAttachment
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.data.model.SavedItemType
import com.hanan_bhatti.cobalt.data.model.resolvedImageAttachments
import com.hanan_bhatti.cobalt.notes.CobaltMentionParser
import com.hanan_bhatti.cobalt.ui.components.common.TransitionCoordinator
import com.hanan_bhatti.cobalt.ui.components.common.bounceClick
import com.hanan_bhatti.cobalt.ui.components.media.AudioPlayer
import com.hanan_bhatti.cobalt.ui.components.media.GalleryOriginTarget
import com.hanan_bhatti.cobalt.ui.components.media.UnavailableMediaPlaceholder
import com.hanan_bhatti.cobalt.ui.theme.CategoryAudio
import com.hanan_bhatti.cobalt.ui.theme.CategoryCode
import com.hanan_bhatti.cobalt.ui.theme.CategoryImage
import com.hanan_bhatti.cobalt.ui.theme.CategoryLink
import com.hanan_bhatti.cobalt.ui.theme.CategoryMedia
import com.hanan_bhatti.cobalt.ui.theme.CategoryText
import com.hanan_bhatti.cobalt.ui.theme.CategoryVideo
import com.hanan_bhatti.cobalt.ui.theme.LocalIsDarkTheme
import com.hanan_bhatti.cobalt.util.CobaltCustomTabsLauncher
import com.hanan_bhatti.cobalt.util.ItemTitleResolver
import com.hanan_bhatti.cobalt.util.displayTitle

sealed interface CobaltMentionTargetState {
    data class Active(val item: SavedItem) : CobaltMentionTargetState
    data class InTrash(val fallbackTitle: String, val itemId: String) : CobaltMentionTargetState
    data class Unavailable(val fallbackTitle: String, val itemId: String) : CobaltMentionTargetState
}

@Stable
class MentionImageOriginRegistry {
    private val mapsByGroup = mutableMapOf<String, MutableMap<Int, GalleryOriginTarget>>()
    var hiddenTarget by mutableStateOf<Pair<String, Int>?>(null)

    fun register(groupKey: String, index: Int, target: GalleryOriginTarget) {
        mapsByGroup.getOrPut(groupKey) { mutableMapOf() }[index] = target
    }

    fun boundsFor(groupKey: String): Map<Int, GalleryOriginTarget> =
        mapsByGroup[groupKey]?.toMap() ?: emptyMap()
}

@Immutable
class CobaltMentionHost(
    val itemsById: Map<String, SavedItem>,
    val trashedIds: Set<String>,
    val embedDepth: Int = 0,
    val horizontalBleedDp: Dp = 0.dp,
    val onOpenItem: (String) -> Unit = {},
    val onOpenImages: (attachments: List<ImageAttachment>, initialIndex: Int, title: String, itemId: String) -> Unit = { _, _, _, _ -> },
    val imageOriginRegistry: MentionImageOriginRegistry? = null,
    val onOpenImagesWithOrigin: ((attachments: List<ImageAttachment>, initialIndex: Int, title: String, itemId: String, embedGroupKey: String) -> Unit)? = null
) {
    fun resolve(itemId: String, fallbackTitle: String): CobaltMentionTargetState {
        val cleanTitle = fallbackTitle.trim().ifBlank { "Untitled" }
        val active = itemsById[itemId]
        return when {
            active != null -> CobaltMentionTargetState.Active(active)
            itemId in trashedIds -> CobaltMentionTargetState.InTrash(cleanTitle, itemId)
            else -> CobaltMentionTargetState.Unavailable(cleanTitle, itemId)
        }
    }

    fun openItemFromOrigin(
        itemId: String,
        coords: LayoutCoordinates?,
        localOffset: Offset? = null
    ) {
        if (coords != null) {
            TransitionCoordinator.recordOriginFromLayoutCoordinates(itemId, coords, localOffset)
        } else {
            TransitionCoordinator.promoteLastInlineTapOrigin(itemId)
        }
        onOpenItem(itemId)
    }

    fun openImages(
        attachments: List<ImageAttachment>,
        initialIndex: Int,
        title: String,
        itemId: String,
        embedGroupKey: String
    ) {
        val withOrigin = onOpenImagesWithOrigin
        if (withOrigin != null) {
            withOrigin(attachments, initialIndex, title, itemId, embedGroupKey)
        } else {
            onOpenImages(attachments, initialIndex, title, itemId)
        }
    }

    fun handleLinkNavigation(
        context: Context,
        itemId: String,
        fallbackTitle: String,
        coords: LayoutCoordinates? = null,
        localOffset: Offset? = null
    ) {
        when (resolve(itemId, fallbackTitle)) {
            is CobaltMentionTargetState.Active -> openItemFromOrigin(itemId, coords, localOffset)
            is CobaltMentionTargetState.InTrash -> {
                Toast.makeText(context, R.string.mention_toast_in_trash, Toast.LENGTH_SHORT).show()
            }
            is CobaltMentionTargetState.Unavailable -> {
                Toast.makeText(context, R.string.mention_toast_unavailable, Toast.LENGTH_SHORT).show()
            }
        }
    }
}

private val mediaAspectRatioCache = LruCache<String, Float>(512)

private fun cacheMediaAspectRatio(path: String?, ratio: Float) {
    if (path.isNullOrBlank()) return
    mediaAspectRatioCache.put(path, ratio.coerceIn(0.38f, 2.6f))
}

private fun decodeLocalMediaAspectRatio(path: String?): Float? {
    if (path.isNullOrBlank()) return null
    mediaAspectRatioCache.get(path)?.let { return it }
    if (path.startsWith("http://", ignoreCase = true) || path.startsWith("https://", ignoreCase = true)) {
        return null
    }
    val cleanPath = path.removePrefix("file://")
    return runCatching {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(cleanPath, opts)
        if (opts.outWidth > 0 && opts.outHeight > 0) {
            (opts.outWidth.toFloat() / opts.outHeight.toFloat()).coerceIn(0.38f, 2.6f).also {
                mediaAspectRatioCache.put(path, it)
            }
        } else {
            null
        }
    }.getOrNull()
}

@Composable
private fun rememberMediaAspectRatio(path: String?, fallback: Float): MutableState<Float> {
    val state = remember(path) {
        mutableStateOf(if (path.isNullOrBlank()) fallback else (mediaAspectRatioCache.get(path) ?: fallback))
    }
    LaunchedEffect(path) {
        if (!path.isNullOrBlank() && mediaAspectRatioCache.get(path) == null) {
            val decoded = withContext(Dispatchers.IO) { decodeLocalMediaAspectRatio(path) }
            if (decoded != null) {
                state.value = decoded
            }
        }
    }
    return state
}

private fun buildBoundedThumbRequest(context: Context, model: Any): ImageRequest {
    return ImageRequest.Builder(context)
        .data(model)
        .size(360)
        .crossfade(false)
        .build()
}

private fun computeCompactMediaCardSize(
    availableWidth: Dp,
    aspectRatio: Float,
    targetMaxHeight: Dp = 116.dp,
    maxWidthFraction: Float = 0.58f
): DpSize {
    val safeRatio = aspectRatio.coerceIn(0.38f, 2.6f)
    val maxCardWidth = (availableWidth * maxWidthFraction).coerceAtLeast(96.dp)
    val naturalWidth = targetMaxHeight * safeRatio
    return if (naturalWidth <= maxCardWidth) {
        DpSize(naturalWidth, targetMaxHeight)
    } else {
        DpSize(maxCardWidth, maxCardWidth / safeRatio)
    }
}

val LocalCobaltMentionHost = staticCompositionLocalOf<CobaltMentionHost?> { null }

internal fun mentionCategoryMeta(type: SavedItemType): Pair<Int, Color> = when (type) {
    SavedItemType.TEXT -> R.drawable.ic_custom_text to CategoryText
    SavedItemType.IMAGE -> R.drawable.ic_custom_image to CategoryImage
    SavedItemType.VIDEO -> R.drawable.ic_custom_video to CategoryVideo
    SavedItemType.AUDIO -> R.drawable.ic_custom_voice to CategoryAudio
    SavedItemType.LINK -> R.drawable.ic_custom_link to CategoryLink
    SavedItemType.CODE -> R.drawable.ic_custom_code to CategoryCode
    SavedItemType.MEDIA -> R.drawable.ic_custom_movie to CategoryMedia
}

private fun mentionThumbnailPath(item: SavedItem): String? = when (item.type) {
    SavedItemType.IMAGE -> item.resolvedImageAttachments().firstOrNull()?.path
    SavedItemType.VIDEO, SavedItemType.MEDIA -> item.thumbnailPath?.takeIf { it.isNotBlank() }
    SavedItemType.LINK -> item.linkImage?.takeIf { it.isNotBlank() }
        ?: item.thumbnailPath?.takeIf { it.isNotBlank() }
    SavedItemType.AUDIO, SavedItemType.TEXT, SavedItemType.CODE -> null
}

@Composable
internal fun MentionEmbedBlockCard(
    itemId: String,
    fallbackTitle: String,
    host: CobaltMentionHost,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val resolved = remember(host, itemId, fallbackTitle) {
        host.resolve(itemId, fallbackTitle)
    }

    when (resolved) {
        is CobaltMentionTargetState.InTrash,
        is CobaltMentionTargetState.Unavailable -> {
            val isTrash = resolved is CobaltMentionTargetState.InTrash
            val label = when (resolved) {
                is CobaltMentionTargetState.InTrash -> resolved.fallbackTitle
                is CobaltMentionTargetState.Unavailable -> resolved.fallbackTitle
            }
            Surface(
                onClick = { host.handleLinkNavigation(context, itemId, fallbackTitle) },
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                modifier = modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        painter = painterResource(
                            id = if (isTrash) R.drawable.ic_custom_delete else R.drawable.ic_custom_media_unavailable
                        ),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest
                    ) {
                        Text(
                            text = stringResource(
                                if (isTrash) R.string.mention_status_in_trash else R.string.mention_status_unavailable
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        is CobaltMentionTargetState.Active -> {
            val target = resolved.item
            val title = target.displayTitle(context)
            when (target.type) {
                SavedItemType.IMAGE -> MentionEdgeImageCarouselEmbed(
                    target = target,
                    title = title,
                    host = host,
                    modifier = modifier
                )
                SavedItemType.VIDEO -> MentionEdgeVideoEmbed(
                    target = target,
                    title = title,
                    host = host,
                    modifier = modifier
                )
                SavedItemType.LINK -> MentionHomeStyleLinkCard(
                    target = target,
                    title = title,
                    host = host,
                    modifier = modifier
                )
                SavedItemType.AUDIO -> MentionSlimAudioCard(
                    target = target,
                    title = title,
                    host = host,
                    modifier = modifier
                )
                else -> MentionCompactArchiveCard(
                    target = target,
                    title = title,
                    host = host,
                    modifier = modifier
                )
            }
        }
    }
}

@Composable
private fun MediaOpenActionPill(
    iconRes: Int,
    contentDescription: String,
    count: Int? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = Color.Black.copy(alpha = 0.60f),
        border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.24f)),
        modifier = modifier.bounceClick()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(11.dp)
            )
            if (count != null && count > 1) {
                Text(
                    text = "$count",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
            }
            Icon(
                painter = painterResource(id = R.drawable.ic_custom_chevron_right),
                contentDescription = contentDescription,
                tint = Color.White,
                modifier = Modifier.size(11.dp)
            )
        }
    }
}

@Composable
private fun MentionEdgeImageCarouselEmbed(
    target: SavedItem,
    title: String,
    host: CobaltMentionHost,
    modifier: Modifier = Modifier
) {
    val attachments = remember(target) { target.resolvedImageAttachments() }
    val cardBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val embedGroupKey = remember(target.id) { java.util.UUID.randomUUID().toString() }

    if (target.isUnavailable || attachments.isEmpty()) {
        UnavailableMediaPlaceholder(
            modifier = modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
                .height(104.dp)
                .clip(RoundedCornerShape(14.dp))
        )
        return
    }

    if (attachments.size == 1) {
        val context = LocalContext.current
        val photo = attachments.first()
        var resolvedRatio by rememberMediaAspectRatio(photo.path, 4f / 3f)
        val thumbRequest = remember(photo.path, context) {
            buildBoundedThumbRequest(context, photo.path)
        }
        val tileCoordsRef = remember(photo.path) { arrayOfNulls<LayoutCoordinates>(1) }
        val tileMemKeyRef = remember(photo.path) { arrayOfNulls<MemoryCache.Key>(1) }
        BoxWithConstraints(
            modifier = modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
        ) {
            val cardSize = computeCompactMediaCardSize(
                availableWidth = maxWidth,
                aspectRatio = resolvedRatio,
                targetMaxHeight = 114.dp,
                maxWidthFraction = 0.58f
            )
            Surface(
                onClick = { host.openImages(attachments, 0, title, target.id, embedGroupKey) },
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                border = BorderStroke(0.5.dp, cardBorderColor),
                modifier = Modifier
                    .size(cardSize)
                    .onGloballyPositioned { coords ->
                        tileCoordsRef[0] = coords
                        host.imageOriginRegistry?.register(
                            embedGroupKey,
                            0,
                            GalleryOriginTarget(
                                rect = coords.boundsInRoot(),
                                cornerRadiusDp = 14f,
                                aspectRatio = resolvedRatio,
                                memoryCacheKey = tileMemKeyRef[0]
                            )
                        )
                    }
                    .graphicsLayer {
                        alpha = if (host.imageOriginRegistry?.hiddenTarget == (embedGroupKey to 0)) 0f else 1f
                    }
                    .bounceClick()
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    AsyncImage(
                        model = thumbRequest,
                        contentDescription = photo.description.ifBlank { title },
                        contentScale = ContentScale.Fit,
                        onSuccess = { state ->
                            val sz = state.painter.intrinsicSize
                            val ratio = if (sz.width > 0f && sz.height > 0f) {
                                (sz.width / sz.height).coerceIn(0.38f, 2.6f).also {
                                    resolvedRatio = it
                                    cacheMediaAspectRatio(photo.path, it)
                                }
                            } else resolvedRatio
                            state.result.memoryCacheKey?.let { memKey ->
                                tileMemKeyRef[0] = memKey
                                TransitionCoordinator.registerThumbCacheKey(target.id, memKey.toString())
                            }
                            tileCoordsRef[0]?.takeIf { it.isAttached }?.let { coords ->
                                host.imageOriginRegistry?.register(
                                    embedGroupKey,
                                    0,
                                    GalleryOriginTarget(
                                        rect = coords.boundsInRoot(),
                                        cornerRadiusDp = 14f,
                                        aspectRatio = ratio,
                                        memoryCacheKey = tileMemKeyRef[0]
                                    )
                                )
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                    MediaOpenActionPill(
                        iconRes = R.drawable.ic_custom_image,
                        contentDescription = title,
                        onClick = { host.openItemFromOrigin(target.id, tileCoordsRef[0]) },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                    )
                }
            }
        }
    } else {
        val groupCoordsRef = remember(target.id) { arrayOfNulls<LayoutCoordinates>(1) }
        BoxWithConstraints(
            modifier = modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
        ) {
            val tileHeight = 104.dp
            val maxSingleTileWidth = (maxWidth * 0.72f).coerceAtLeast(120.dp)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.Transparent,
                border = BorderStroke(0.5.dp, cardBorderColor),
                modifier = Modifier
                    .wrapContentWidth(Alignment.Start)
                    .onGloballyPositioned { groupCoordsRef[0] = it }
            ) {
                Box {
                    val context = LocalContext.current
                    LazyRow(
                        modifier = Modifier.height(tileHeight),
                        contentPadding = PaddingValues(0.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        itemsIndexed(
                            items = attachments,
                            key = { index, item -> "${index}_${item.path}" }
                        ) { index, photo ->
                            var tileRatio by rememberMediaAspectRatio(photo.path, 1f)
                            val thumbRequest = remember(photo.path, context) {
                                buildBoundedThumbRequest(context, photo.path)
                            }
                            val tileCoordsRef = remember(photo.path, index) { arrayOfNulls<LayoutCoordinates>(1) }
                            val tileMemKeyRef = remember(photo.path, index) { arrayOfNulls<MemoryCache.Key>(1) }
                            val tileWidth = (tileHeight * tileRatio).coerceAtMost(maxSingleTileWidth)
                            Box(
                                modifier = Modifier
                                    .width(tileWidth)
                                    .fillMaxHeight()
                                    .onGloballyPositioned { coords ->
                                        tileCoordsRef[0] = coords
                                        host.imageOriginRegistry?.register(
                                            embedGroupKey,
                                            index,
                                            GalleryOriginTarget(
                                                rect = coords.boundsInRoot(),
                                                cornerRadiusDp = 8f,
                                                aspectRatio = tileRatio,
                                                memoryCacheKey = tileMemKeyRef[0]
                                            )
                                        )
                                    }
                                    .graphicsLayer {
                                        alpha = if (host.imageOriginRegistry?.hiddenTarget == (embedGroupKey to index)) 0f else 1f
                                    }
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                    .clickable { host.openImages(attachments, index, title, target.id, embedGroupKey) }
                            ) {
                                AsyncImage(
                                    model = thumbRequest,
                                    contentDescription = photo.description.ifBlank { title },
                                    contentScale = ContentScale.Fit,
                                    onSuccess = { state ->
                                        val sz = state.painter.intrinsicSize
                                        val ratio = if (sz.width > 0f && sz.height > 0f) {
                                            (sz.width / sz.height).coerceIn(0.38f, 2.6f).also {
                                                tileRatio = it
                                                cacheMediaAspectRatio(photo.path, it)
                                            }
                                        } else tileRatio
                                        state.result.memoryCacheKey?.let { memKey ->
                                            tileMemKeyRef[0] = memKey
                                            if (index == 0) {
                                                TransitionCoordinator.registerThumbCacheKey(target.id, memKey.toString())
                                            }
                                        }
                                        tileCoordsRef[0]?.takeIf { it.isAttached }?.let { coords ->
                                            host.imageOriginRegistry?.register(
                                                embedGroupKey,
                                                index,
                                                GalleryOriginTarget(
                                                    rect = coords.boundsInRoot(),
                                                    cornerRadiusDp = 8f,
                                                    aspectRatio = ratio,
                                                    memoryCacheKey = tileMemKeyRef[0]
                                                )
                                            )
                                        }
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                    MediaOpenActionPill(
                        iconRes = R.drawable.ic_custom_image,
                        contentDescription = title,
                        count = attachments.size,
                        onClick = { host.openItemFromOrigin(target.id, groupCoordsRef[0]) },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MentionEdgeVideoEmbed(
    target: SavedItem,
    title: String,
    host: CobaltMentionHost,
    modifier: Modifier = Modifier
) {
    val thumb = target.thumbnailPath?.takeIf { it.isNotBlank() }
    val cardBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)

    if (target.isUnavailable) {
        UnavailableMediaPlaceholder(
            modifier = modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
                .height(104.dp)
                .clip(RoundedCornerShape(14.dp))
        )
        return
    }

    val context = LocalContext.current
    var resolvedRatio by rememberMediaAspectRatio(thumb, 16f / 9f)
    val thumbRequest = remember(thumb, context) {
        thumb?.let { buildBoundedThumbRequest(context, it) }
    }
    val cardCoordsRef = remember(target.id) { arrayOfNulls<LayoutCoordinates>(1) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        val cardSize = computeCompactMediaCardSize(
            availableWidth = maxWidth,
            aspectRatio = resolvedRatio,
            targetMaxHeight = 112.dp,
            maxWidthFraction = 0.58f
        )
        Surface(
            onClick = { host.openItemFromOrigin(target.id, cardCoordsRef[0]) },
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFF141418),
            border = BorderStroke(0.5.dp, cardBorderColor),
            modifier = Modifier
                .size(cardSize)
                .onGloballyPositioned { cardCoordsRef[0] = it }
                .bounceClick()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (thumbRequest != null && thumb != null) {
                    AsyncImage(
                        model = thumbRequest,
                        contentDescription = title,
                        contentScale = ContentScale.Fit,
                        onSuccess = { state ->
                            val sz = state.painter.intrinsicSize
                            if (sz.width > 0f && sz.height > 0f) {
                                val ratio = (sz.width / sz.height).coerceIn(0.38f, 2.6f)
                                resolvedRatio = ratio
                                cacheMediaAspectRatio(thumb, ratio)
                            }
                            state.result.memoryCacheKey?.let { memKey ->
                                TransitionCoordinator.registerThumbCacheKey(target.id, memKey.toString())
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.54f))
                        .border(0.8.dp, Color.White.copy(alpha = 0.32f), CircleShape)
                        .align(Alignment.Center),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_custom_play),
                        contentDescription = title,
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                }
                MediaOpenActionPill(
                    iconRes = R.drawable.ic_custom_video,
                    contentDescription = title,
                    onClick = { host.openItemFromOrigin(target.id, cardCoordsRef[0]) },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                )
            }
        }
    }
}

@Composable
private fun MentionHomeStyleLinkCard(
    target: SavedItem,
    title: String,
    host: CobaltMentionHost,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isDark = LocalIsDarkTheme.current
    val domain = remember(target.content) {
        runCatching { Uri.parse(target.content).host?.removePrefix("www.") ?: target.content }
            .getOrDefault(target.content)
    }
    val thumb = target.linkImage?.takeIf {
        it.isNotBlank() && !(target.thumbnailPath.isNullOrBlank() && it.contains("opengraph.githubassets.com", ignoreCase = true))
    }
    val excerpt = target.linkDescription?.takeIf { it.isNotBlank() }
    val cardCoordsRef = remember(target.id) { arrayOfNulls<LayoutCoordinates>(1) }
    val thumbRequest = remember(thumb, context) {
        thumb?.let { buildBoundedThumbRequest(context, it) }
    }

    Surface(
        onClick = { host.openItemFromOrigin(target.id, cardCoordsRef[0]) },
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .onGloballyPositioned { cardCoordsRef[0] = it }
            .bounceClick()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (!excerpt.isNullOrBlank()) {
                    Text(
                        text = excerpt,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.82f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val label = listOfNotNull(
                        domain.takeIf { it.isNotBlank() },
                        target.folders.firstOrNull()
                    ).joinToString(" · ")
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_custom_link),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = {
                            CobaltCustomTabsLauncher.launch(
                                context = context,
                                url = target.content,
                                isDarkTheme = isDark,
                                itemId = target.id,
                                itemTitle = title
                            )
                        },
                        modifier = Modifier.size(26.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_custom_link_external),
                            contentDescription = stringResource(R.string.archive_cards_a11y_open_in_browser),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }

            if (thumbRequest != null) {
                AsyncImage(
                    model = thumbRequest,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    onSuccess = { state ->
                        state.result.memoryCacheKey?.let { memKey ->
                            TransitionCoordinator.registerThumbCacheKey(target.id, memKey.toString())
                        }
                    },
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                )
            }
        }
    }
}

@Composable
private fun MentionSlimAudioCard(
    target: SavedItem,
    title: String,
    host: CobaltMentionHost,
    modifier: Modifier = Modifier
) {
    val cardCoordsRef = remember(target.id) { arrayOfNulls<LayoutCoordinates>(1) }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .onGloballyPositioned { cardCoordsRef[0] = it }
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { host.openItemFromOrigin(target.id, cardCoordsRef[0]) }
                    .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_custom_voice),
                    contentDescription = null,
                    tint = CategoryAudio,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    painter = painterResource(id = R.drawable.ic_custom_chevron_right),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp)
                )
            }
            if (!target.thumbnailPath.isNullOrBlank()) {
                Box(modifier = Modifier.padding(start = 10.dp, end = 10.dp, bottom = 10.dp)) {
                    if (target.isUnavailable) {
                        UnavailableMediaPlaceholder(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(64.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                    } else {
                        AudioPlayer(
                            audioUri = target.thumbnailPath,
                            accentColor = CategoryAudio
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MentionCompactArchiveCard(
    target: SavedItem,
    title: String,
    host: CobaltMentionHost,
    modifier: Modifier = Modifier
) {
    val (iconRes, accentColor) = mentionCategoryMeta(target.type)
    val rawSnippet = when (target.type) {
        SavedItemType.TEXT, SavedItemType.CODE -> target.preview.ifBlank { target.content }
        else -> target.extractedText?.takeIf { it.isNotBlank() }
            ?: target.linkDescription?.takeIf { it.isNotBlank() }
            ?: target.content
    }
    val snippet = CobaltMentionParser.toReadablePlainText(
        ItemTitleResolver.getDisplaySafeDescription(rawSnippet.orEmpty(), target.type)
    ).trim()
    val thumb = target.thumbnailPath?.takeIf { it.isNotBlank() }
    val context = LocalContext.current
    val thumbRequest = remember(thumb, context) {
        thumb?.let { buildBoundedThumbRequest(context, it) }
    }
    val cardCoordsRef = remember(target.id) { arrayOfNulls<LayoutCoordinates>(1) }

    Surface(
        onClick = { host.openItemFromOrigin(target.id, cardCoordsRef[0]) },
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .onGloballyPositioned { cardCoordsRef[0] = it }
            .bounceClick()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (thumbRequest != null) {
                AsyncImage(
                    model = thumbRequest,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    onSuccess = { state ->
                        state.result.memoryCacheKey?.let { memKey ->
                            TransitionCoordinator.registerThumbCacheKey(target.id, memKey.toString())
                        }
                    },
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = iconRes),
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (snippet.isNotBlank()) {
                    Text(
                        text = snippet,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.82f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Icon(
                painter = painterResource(id = R.drawable.ic_custom_chevron_right),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
fun ReferencedInBacklinksSection(
    backlinks: List<SavedItem>,
    onOpenItem: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (backlinks.isEmpty()) return
    val context = LocalContext.current
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
        Spacer(modifier = Modifier.height(2.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.detail_backlinks_title),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                ),
                color = MaterialTheme.colorScheme.primary
            )
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
            ) {
                Text(
                    text = backlinks.size.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            backlinks.forEach { sourceNote ->
                val (iconRes, accentColor) = mentionCategoryMeta(sourceNote.type)
                val rowCoordsRef = remember(sourceNote.id) { arrayOfNulls<LayoutCoordinates>(1) }
                Surface(
                    onClick = {
                        TransitionCoordinator.recordOriginFromLayoutCoordinates(sourceNote.id, rowCoordsRef[0])
                        onOpenItem(sourceNote.id)
                    },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { rowCoordsRef[0] = it }
                        .bounceClick()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(accentColor.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(id = iconRes),
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = sourceNote.displayTitle(context),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val rawSnippet = sourceNote.preview.ifBlank { sourceNote.content }
                                .replace(Regex("""@?\[([^\]]+)\]\(cobalt://item/[^)]+\)"""), "@$1")
                                .trim()
                            if (rawSnippet.isNotBlank()) {
                                Text(
                                    text = rawSnippet,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Icon(
                            painter = painterResource(id = R.drawable.ic_custom_chevron_right),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun NoteMentionInlineAutocompleteBar(
    visible: Boolean,
    query: String,
    items: List<SavedItem>,
    excludeItemId: String?,
    onSelectItem: (SavedItem) -> Unit,
    onPickNewPhotos: () -> Unit,
    onBrowseAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val suggestions = remember(visible, items, query, excludeItemId) {
        if (!visible) return@remember emptyList()
        val needle = query.trim().lowercase()
        items.asSequence()
            .filter { it.id != excludeItemId && !it.isDeleted }
            .filter { item ->
                if (needle.isEmpty()) true
                else {
                    item.displayTitle(context).lowercase().contains(needle) ||
                        item.folders.any { it.lowercase().contains(needle) } ||
                        item.type.displayName.lowercase().contains(needle)
                }
            }
            .take(12)
            .toList()
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 },
        modifier = modifier
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                item(key = "__new_photos__") {
                    Surface(
                        onClick = onPickNewPhotos,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.88f),
                        modifier = Modifier.bounceClick()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_custom_image),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = stringResource(R.string.mention_picker_new_photos),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                items(suggestions, key = { it.id }) { candidate ->
                    val (iconRes, accentColor) = mentionCategoryMeta(candidate.type)
                    val title = candidate.displayTitle(context)
                    Surface(
                        onClick = { onSelectItem(candidate) },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                        modifier = Modifier.bounceClick()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val thumbPath = mentionThumbnailPath(candidate)
                            if (!thumbPath.isNullOrBlank()) {
                                AsyncImage(
                                    model = thumbPath,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                )
                            } else {
                                Icon(
                                    painter = painterResource(id = iconRes),
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.width(120.dp).takeIf { title.length > 22 } ?: Modifier
                            )
                        }
                    }
                }

                item(key = "__browse_all__") {
                    Surface(
                        onClick = onBrowseAll,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.4f),
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                        modifier = Modifier.bounceClick()
                    ) {
                        Text(
                            text = stringResource(R.string.mention_picker_browse_all),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteMentionPickerSheet(
    visible: Boolean,
    items: List<SavedItem>,
    excludeItemId: String?,
    initialQuery: String = "",
    isCreatingPhotos: Boolean = false,
    onDismiss: () -> Unit,
    onSelectItem: (SavedItem) -> Unit,
    onPickNewPhotos: () -> Unit
) {
    if (!visible) return
    val context = LocalContext.current
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
    )
    var searchQuery by remember(visible, initialQuery) { mutableStateOf(initialQuery) }
    var selectedType by remember(visible) { mutableStateOf<SavedItemType?>(null) }

    val filterOptions = remember {
        listOf(
            null to R.string.mention_filter_all,
            SavedItemType.IMAGE to R.string.mention_filter_images,
            SavedItemType.AUDIO to R.string.mention_filter_voice,
            SavedItemType.LINK to R.string.mention_filter_links,
            SavedItemType.TEXT to R.string.mention_filter_notes,
            SavedItemType.CODE to R.string.mention_filter_code,
            SavedItemType.VIDEO to R.string.mention_filter_video,
            SavedItemType.MEDIA to R.string.mention_filter_media
        )
    }

    val filteredItems = remember(items, searchQuery, selectedType, excludeItemId) {
        val needle = searchQuery.trim().lowercase()
        items.asSequence()
            .filter { it.id != excludeItemId && !it.isDeleted }
            .filter { selectedType == null || it.type == selectedType }
            .filter { item ->
                if (needle.isEmpty()) true
                else {
                    item.displayTitle(context).lowercase().contains(needle) ||
                        item.folders.any { it.lowercase().contains(needle) } ||
                        item.preview.lowercase().contains(needle) ||
                        item.content.take(160).lowercase().contains(needle)
                }
            }
            .take(80)
            .toList()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.mention_picker_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_custom_close),
                        contentDescription = stringResource(R.string.common_cancel),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                singleLine = true,
                placeholder = {
                    Text(stringResource(R.string.mention_picker_search_placeholder))
                },
                leadingIcon = {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_custom_search),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_custom_close),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                },
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                ),
                modifier = Modifier.fillMaxWidth()
            )

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(filterOptions) { (typeFilter, labelRes) ->
                    FilterChip(
                        selected = selectedType == typeFilter,
                        onClick = { selectedType = typeFilter },
                        label = { Text(stringResource(labelRes)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                }
            }

            // Prominent quick-add photos action
            Surface(
                onClick = { if (!isCreatingPhotos) onPickNewPhotos() },
                shape = RoundedCornerShape(16.dp),
                color = CategoryImage.copy(alpha = 0.1f),
                border = BorderStroke(1.dp, CategoryImage.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth().bounceClick()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(CategoryImage.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isCreatingPhotos) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = CategoryImage,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_custom_plus),
                                contentDescription = null,
                                tint = CategoryImage,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isCreatingPhotos) {
                                stringResource(R.string.mention_staging_photos)
                            } else {
                                stringResource(R.string.mention_picker_new_photos)
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.mention_picker_new_photos_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (filteredItems.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.mention_picker_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 18.dp)
                ) {
                    items(filteredItems, key = { it.id }) { candidate ->
                        val (iconRes, accentColor) = mentionCategoryMeta(candidate.type)
                        val title = candidate.displayTitle(context)
                        val thumbPath = mentionThumbnailPath(candidate)
                        Surface(
                            onClick = { onSelectItem(candidate) },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth().bounceClick()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (!thumbPath.isNullOrBlank()) {
                                    AsyncImage(
                                        model = thumbPath,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(accentColor.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            painter = painterResource(id = iconRes),
                                            contentDescription = null,
                                            tint = accentColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val subtitle = buildString {
                                        append(candidate.type.displayName)
                                        if (candidate.type == SavedItemType.IMAGE) {
                                            val count = candidate.resolvedImageAttachments().size
                                            if (count > 1) append(" · ${context.getString(R.string.mention_photos_count, count)}")
                                        }
                                        if (candidate.folders.isNotEmpty()) {
                                            append(" · ${candidate.folders.first()}")
                                        }
                                    }
                                    Text(
                                        text = subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_custom_plus),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
