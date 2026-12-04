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

package com.hanan_bhatti.cobalt.ui.components.media

import android.content.Context
import android.graphics.BitmapFactory
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.carousel.HorizontalUncontainedCarousel
import androidx.compose.material3.carousel.rememberCarouselState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import coil3.compose.AsyncImage
import coil3.memory.MemoryCache
import coil3.request.ImageRequest
import coil3.request.crossfade
import androidx.annotation.DrawableRes
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.data.model.ImageAttachment
import com.hanan_bhatti.cobalt.ui.components.common.CobaltBlurSurfaceRole
import com.hanan_bhatti.cobalt.ui.components.common.LocalCobaltBlurSettings
import com.hanan_bhatti.cobalt.ui.components.common.bounceClick
import com.hanan_bhatti.cobalt.ui.components.common.cobaltBlurSurface
import com.hanan_bhatti.cobalt.ui.components.common.cobaltBlurSurfaceColor
import com.hanan_bhatti.cobalt.ui.components.common.cobaltHazeSource
import com.hanan_bhatti.cobalt.ui.components.common.maybeSharedHeroAnchor
import com.hanan_bhatti.cobalt.ui.components.common.rememberCobaltBlurEnabled
import com.hanan_bhatti.cobalt.ui.theme.LocalIsDarkTheme
import com.hanan_bhatti.cobalt.util.HapticManager
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

enum class ImageGalleryLayout {
    CAROUSEL,
    GRID
}

data class GalleryOriginTarget(
    val rect: Rect,
    val cornerRadiusDp: Float,
    val aspectRatio: Float = 1f,
    val memoryCacheKey: MemoryCache.Key? = null
)

private suspend fun resolveImageAspectRatio(context: Context, path: String): Float =
    withContext(Dispatchers.IO) {
        if (path.isBlank()) return@withContext 1f
        runCatching {
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            var orientation = ExifInterface.ORIENTATION_NORMAL
            if (path.startsWith("content://") || path.startsWith("file://")) {
                val uri = Uri.parse(path)
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, options)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    context.contentResolver.openInputStream(uri)?.use { exifStream ->
                        orientation = ExifInterface(exifStream).getAttributeInt(
                            ExifInterface.TAG_ORIENTATION,
                            ExifInterface.ORIENTATION_NORMAL
                        )
                    }
                }
            } else if (!path.startsWith("http://") && !path.startsWith("https://")) {
                BitmapFactory.decodeFile(path, options)
                orientation = ExifInterface(path).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }
            val swap = orientation == ExifInterface.ORIENTATION_ROTATE_90 ||
                orientation == ExifInterface.ORIENTATION_ROTATE_270 ||
                orientation == ExifInterface.ORIENTATION_TRANSPOSE ||
                orientation == ExifInterface.ORIENTATION_TRANSVERSE
            val rawW = if (swap) options.outHeight else options.outWidth
            val rawH = if (swap) options.outWidth else options.outHeight
            if (rawW > 0 && rawH > 0) {
                (rawW.toFloat() / rawH.toFloat()).coerceIn(0.42f, 2.5f)
            } else {
                1f
            }
        }.getOrDefault(1f)
    }

private fun Modifier.horizontalBleed(edgePadding: Dp): Modifier = this.layout { measurable, constraints ->
    val bleedPx = edgePadding.roundToPx()
    val fullWidth = (constraints.maxWidth + bleedPx * 2).coerceAtLeast(1)
    val placeable = measurable.measure(
        constraints.copy(minWidth = fullWidth, maxWidth = fullWidth)
    )
    layout(constraints.maxWidth, placeable.height) {
        placeable.placeRelative(x = -bleedPx, y = 0)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun DetailImageGallery(
    itemId: String,
    titleForA11y: String,
    attachments: List<ImageAttachment>,
    thumbCacheKey: String?,
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
    activeIndex: Int,
    onActiveIndexChange: (Int) -> Unit,
    onOpenFullscreen: (Int) -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    isDark: Boolean = LocalIsDarkTheme.current,
    horizontalEdgePadding: Dp = 24.dp,
    preferredLayout: ImageGalleryLayout? = null,
    onLayoutChange: ((ImageGalleryLayout) -> Unit)? = null,
    hiddenOriginIndex: Int? = null,
    onRegisterOriginBounds: (Int, GalleryOriginTarget) -> Unit = { _, _ -> },
    onClearOriginBounds: () -> Unit = {}
) {
    val context = LocalContext.current
    if (attachments.isEmpty()) return

    val aspectRatios = remember(itemId) { mutableStateMapOf<Int, Float>() }
    val memoryCacheKeys = remember(itemId) { mutableStateMapOf<Int, MemoryCache.Key>() }
    LaunchedEffect(itemId, attachments) {
        attachments.forEachIndexed { index, att ->
            if (!aspectRatios.containsKey(index)) {
                aspectRatios[index] = resolveImageAspectRatio(context, att.path)
            }
        }
    }

    if (attachments.size == 1) {
        val single = attachments.first()
        val imageRequest = remember(context, single.path, thumbCacheKey) {
            ImageRequest.Builder(context)
                .data(single.path)
                .apply {
                    if (!thumbCacheKey.isNullOrBlank()) placeholderMemoryCacheKey(thumbCacheKey)
                }
                .crossfade(false)
                .build()
        }
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AsyncImage(
                model = imageRequest,
                contentDescription = single.description.ifBlank { titleForA11y },
                contentScale = ContentScale.Fit,
                onSuccess = { state ->
                    val sz = state.painter.intrinsicSize
                    if (sz.width > 0f && sz.height > 0f) {
                        aspectRatios[0] = (sz.width / sz.height).coerceIn(0.42f, 2.5f)
                    }
                    state.result.memoryCacheKey?.let { memoryCacheKeys[0] = it }
                },
                modifier = Modifier
                    .maybeSharedHeroAnchor(
                        sharedTransitionScope = sharedTransitionScope,
                        animatedVisibilityScope = animatedVisibilityScope,
                        key = "media_$itemId",
                        clipShape = RoundedCornerShape(20.dp)
                    )
                    .onGloballyPositioned { coords ->
                        onRegisterOriginBounds(
                            0,
                            GalleryOriginTarget(
                                rect = coords.boundsInRoot(),
                                cornerRadiusDp = 20f,
                                aspectRatio = aspectRatios[0] ?: 1f,
                                memoryCacheKey = memoryCacheKeys[0]
                            )
                        )
                    }
                    .graphicsLayer {
                        alpha = if (hiddenOriginIndex == 0) 0f else 1f
                    }
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.Black.copy(alpha = 0.05f))
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        RoundedCornerShape(20.dp)
                    )
                    .clickable { onOpenFullscreen(0) }
            )

            val cleanCaption = single.description.trim()
            if (cleanCaption.isNotBlank()) {
                ExpandableCleanCaption(
                    caption = cleanCaption,
                    accentColor = accentColor
                )
            }
        }
        return
    }

    var internalLayoutMode by remember(itemId) { mutableStateOf(preferredLayout ?: ImageGalleryLayout.CAROUSEL) }
    val layoutMode = preferredLayout ?: internalLayoutMode
    val safeIndex = activeIndex.coerceIn(0, attachments.lastIndex)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Right-aligned icon-only toggle pill matching Folders page switch
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            GalleryCarouselGridSwitch(
                isGridView = layoutMode == ImageGalleryLayout.GRID,
                accentColor = accentColor,
                isDark = isDark,
                onToggle = { toGrid ->
                    onClearOriginBounds()
                    val nextMode = if (toGrid) ImageGalleryLayout.GRID else ImageGalleryLayout.CAROUSEL
                    internalLayoutMode = nextMode
                    onLayoutChange?.invoke(nextMode)
                }
            )
        }

        AnimatedContent(
            targetState = layoutMode,
            transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
            label = "detailGalleryLayoutMode"
        ) { mode ->
            when (mode) {
                ImageGalleryLayout.CAROUSEL -> {
                    val carouselState = rememberCarouselState(initialItem = safeIndex) { attachments.size }

                    LaunchedEffect(carouselState, attachments.size) {
                        snapshotFlow { carouselState.currentItem }
                            .distinctUntilChanged()
                            .collect { currentIdx ->
                                val clamped = currentIdx.coerceIn(0, attachments.lastIndex)
                                if (clamped != activeIndex) {
                                    onActiveIndexChange(clamped)
                                }
                            }
                    }

                    LaunchedEffect(safeIndex) {
                        if (carouselState.currentItem != safeIndex && !carouselState.isScrollInProgress) {
                            carouselState.scrollToItem(safeIndex)
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        BoxWithConstraints(
                            modifier = Modifier.horizontalBleed(horizontalEdgePadding)
                        ) {
                            val itemWidth = (maxWidth - horizontalEdgePadding * 2 - 20.dp).coerceAtLeast(220.dp)
                            val activeRatio = aspectRatios[safeIndex] ?: 1.25f
                            val targetHeight = (itemWidth / activeRatio).coerceIn(160.dp, 460.dp)
                            val animatedHeight by animateDpAsState(
                                targetValue = targetHeight,
                                animationSpec = spring(
                                    dampingRatio = 0.86f,
                                    stiffness = 360f
                                ),
                                label = "carouselAdaptiveHeight"
                            )

                            HorizontalUncontainedCarousel(
                                state = carouselState,
                                itemWidth = itemWidth,
                                itemSpacing = 12.dp,
                                contentPadding = PaddingValues(horizontal = horizontalEdgePadding),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(animatedHeight)
                            ) { index ->
                                val att = attachments[index]
                                val itemRatio = aspectRatios[index] ?: activeRatio
                                val widthConstrainedHeight = itemWidth / itemRatio
                                val displayWidth: Dp
                                val displayHeight: Dp
                                if (widthConstrainedHeight <= animatedHeight) {
                                    displayWidth = itemWidth
                                    displayHeight = widthConstrainedHeight
                                } else {
                                    displayHeight = animatedHeight
                                    displayWidth = animatedHeight * itemRatio
                                }

                                val request = remember(context, att.path, thumbCacheKey, index) {
                                    ImageRequest.Builder(context)
                                        .data(att.path)
                                        .apply {
                                            if (index == 0 && !thumbCacheKey.isNullOrBlank()) {
                                                placeholderMemoryCacheKey(thumbCacheKey)
                                            }
                                        }
                                        .crossfade(false)
                                        .build()
                                }

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(animatedHeight)
                                        .maskClip(RoundedCornerShape(20.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(width = displayWidth, height = displayHeight)
                                            .then(
                                                if (index == 0) {
                                                    Modifier.maybeSharedHeroAnchor(
                                                        sharedTransitionScope = sharedTransitionScope,
                                                        animatedVisibilityScope = animatedVisibilityScope,
                                                        key = "media_$itemId",
                                                        clipShape = RoundedCornerShape(20.dp)
                                                    )
                                                } else {
                                                    Modifier
                                                }
                                            )
                                            .onGloballyPositioned { coords ->
                                                onRegisterOriginBounds(
                                                    index,
                                                    GalleryOriginTarget(
                                                        rect = coords.boundsInRoot(),
                                                        cornerRadiusDp = 20f,
                                                        aspectRatio = itemRatio,
                                                        memoryCacheKey = memoryCacheKeys[index]
                                                    )
                                                )
                                            }
                                            .graphicsLayer {
                                                alpha = if (hiddenOriginIndex == index) 0f else 1f
                                            }
                                            .clip(RoundedCornerShape(20.dp))
                                            .border(
                                                width = 1.dp,
                                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                                                shape = RoundedCornerShape(20.dp)
                                            )
                                            .clickable {
                                                onActiveIndexChange(index)
                                                onOpenFullscreen(index)
                                            }
                                    ) {
                                        AsyncImage(
                                            model = request,
                                            contentDescription = att.description.ifBlank { titleForA11y },
                                            contentScale = ContentScale.Fit,
                                            onSuccess = { state ->
                                                val sz = state.painter.intrinsicSize
                                                if (sz.width > 0f && sz.height > 0f) {
                                                    val detected = (sz.width / sz.height).coerceIn(0.42f, 2.5f)
                                                    val prev = aspectRatios[index]
                                                    if (prev == null || abs(prev - detected) > 0.02f) {
                                                        aspectRatios[index] = detected
                                                    }
                                                }
                                                state.result.memoryCacheKey?.let { memoryCacheKeys[index] = it }
                                            },
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                            }
                        }

                        val activeCaption = attachments.getOrNull(safeIndex)?.description.orEmpty().trim()
                        if (activeCaption.isNotBlank()) {
                            AnimatedContent(
                                targetState = activeCaption,
                                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                                label = "carouselCleanCaption"
                            ) { caption ->
                                ExpandableCleanCaption(
                                    caption = caption,
                                    accentColor = accentColor
                                )
                            }
                        }
                    }
                }

                ImageGalleryLayout.GRID -> {
                    val screenWidthDp = LocalConfiguration.current.screenWidthDp
                    val columns = when {
                        screenWidthDp >= 840 -> 6
                        screenWidthDp >= 600 -> 5
                        screenWidthDp >= 340 -> 4
                        else -> 3
                    }

                    // Edge-to-edge full-bleed zero-gap, zero-corner-radius masonry wall
                    MasonryImageGrid(
                        columns = columns,
                        attachments = attachments,
                        aspectRatios = aspectRatios,
                        modifier = Modifier.horizontalBleed(horizontalEdgePadding)
                    ) { index, att ->
                        val request = remember(context, att.path, thumbCacheKey, index) {
                            ImageRequest.Builder(context)
                                .data(att.path)
                                .apply {
                                    if (index == 0 && !thumbCacheKey.isNullOrBlank()) {
                                        placeholderMemoryCacheKey(thumbCacheKey)
                                    }
                                }
                                .crossfade(false)
                                .build()
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(
                                    if (index == 0) {
                                        Modifier.maybeSharedHeroAnchor(
                                            sharedTransitionScope = sharedTransitionScope,
                                            animatedVisibilityScope = animatedVisibilityScope,
                                            key = "media_$itemId",
                                            clipShape = RoundedCornerShape(0.dp)
                                        )
                                    } else {
                                        Modifier
                                    }
                                )
                                .onGloballyPositioned { coords ->
                                    onRegisterOriginBounds(
                                        index,
                                        GalleryOriginTarget(
                                            rect = coords.boundsInRoot(),
                                            cornerRadiusDp = 0f,
                                            aspectRatio = aspectRatios[index] ?: 1f,
                                            memoryCacheKey = memoryCacheKeys[index]
                                        )
                                    )
                                }
                                .graphicsLayer {
                                    alpha = if (hiddenOriginIndex == index) 0f else 1f
                                }
                                .clickable {
                                    onActiveIndexChange(index)
                                    onOpenFullscreen(index)
                                }
                        ) {
                            AsyncImage(
                                model = request,
                                contentDescription = att.description.ifBlank { titleForA11y },
                                contentScale = ContentScale.Crop,
                                onSuccess = { state ->
                                    val sz = state.painter.intrinsicSize
                                    if (sz.width > 0f && sz.height > 0f) {
                                        val detected = (sz.width / sz.height).coerceIn(0.42f, 2.5f)
                                        val prev = aspectRatios[index]
                                        if (prev == null || abs(prev - detected) > 0.02f) {
                                            aspectRatios[index] = detected
                                        }
                                    }
                                    state.result.memoryCacheKey?.let { memoryCacheKeys[index] = it }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpandableCleanCaption(
    caption: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    var expanded by remember(caption) { mutableStateOf(false) }
    var overflows by remember(caption) { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(spring(dampingRatio = 0.86f, stiffness = 360f))
            .clickable(enabled = overflows || expanded) { expanded = !expanded },
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = caption,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = if (expanded) Int.MAX_VALUE else 3,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { layoutResult ->
                if (!expanded) {
                    overflows = layoutResult.hasVisualOverflow
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
        if (overflows || expanded) {
            Text(
                text = stringResource(if (expanded) R.string.detail_show_less else R.string.detail_read_more),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = accentColor
            )
        }
    }
}

/**
 * Spring-driven icon-only sliding pill switch matching FolderContentsScreen's FolderListGridSwitch.
 */
@Composable
private fun GalleryCarouselGridSwitch(
    isGridView: Boolean,
    accentColor: Color,
    isDark: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val carouselA11y = stringResource(R.string.detail_gallery_carousel)
    val gridA11y = stringResource(R.string.detail_gallery_grid)

    val darkInk = if (isDark) colors.surfaceContainerLowest else colors.onSurface
    val thumbColor = remember(accentColor, isDark, colors.surfaceContainerLowest) {
        if (isDark) lerpColor(accentColor, colors.surfaceContainerLowest, 0.35f) else accentColor
    }
    val activeIconTint = if (thumbColor.luminance() > 0.55f) darkInk else Color.White

    val thumbOffset by animateDpAsState(
        targetValue = if (isGridView) 38.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "galleryViewThumb"
    )
    val carouselScale by animateFloatAsState(
        targetValue = if (!isGridView) 1.08f else 0.90f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 440f),
        label = "galleryCarouselScale"
    )
    val gridScale by animateFloatAsState(
        targetValue = if (isGridView) 1.08f else 0.90f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 440f),
        label = "galleryGridScale"
    )
    val carouselTint by animateColorAsState(
        targetValue = if (!isGridView) activeIconTint else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(180),
        label = "galleryCarouselTint"
    )
    val gridTint by animateColorAsState(
        targetValue = if (isGridView) activeIconTint else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(180),
        label = "galleryGridTint"
    )

    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        border = BorderStroke(
            0.75.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        ),
        modifier = modifier
            .width(80.dp)
            .height(38.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(3.dp)
        ) {
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .size(width = 36.dp, height = 32.dp)
                    .clip(CircleShape)
                    .background(thumbColor)
            )
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .semantics {
                            role = Role.RadioButton
                            selected = !isGridView
                        }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            if (isGridView) {
                                HapticManager.performClick(context)
                                onToggle(false)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_custom_carousel),
                        contentDescription = carouselA11y,
                        tint = carouselTint,
                        modifier = Modifier
                            .size(16.dp)
                            .graphicsLayer {
                                scaleX = carouselScale
                                scaleY = carouselScale
                            }
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .semantics {
                            role = Role.RadioButton
                            selected = isGridView
                        }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            if (!isGridView) {
                                HapticManager.performClick(context)
                                onToggle(true)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_custom_grid),
                        contentDescription = gridA11y,
                        tint = gridTint,
                        modifier = Modifier
                            .size(16.dp)
                            .graphicsLayer {
                                scaleX = gridScale
                                scaleY = gridScale
                            }
                    )
                }
            }
        }
    }
}

/**
 * Non-scrollable zero-gap masonry grid that places each image in the shortest column
 * using its natural aspect ratio, safe inside DetailScreen's verticalScroll container.
 */
@Composable
private fun MasonryImageGrid(
    columns: Int,
    attachments: List<ImageAttachment>,
    aspectRatios: Map<Int, Float>,
    modifier: Modifier = Modifier,
    itemContent: @Composable (index: Int, attachment: ImageAttachment) -> Unit
) {
    Layout(
        modifier = modifier,
        content = {
            attachments.forEachIndexed { index, attachment ->
                itemContent(index, attachment)
            }
        }
    ) { measurables, constraints ->
        val totalWidth = constraints.maxWidth.coerceAtLeast(columns)
        val baseColWidth = totalWidth / columns
        val remainder = totalWidth % columns
        val colX = IntArray(columns)
        val colWidths = IntArray(columns)
        var runningX = 0
        for (c in 0 until columns) {
            colX[c] = runningX
            val w = baseColWidth + if (c < remainder) 1 else 0
            colWidths[c] = w
            runningX += w
        }

        val colHeights = IntArray(columns)
        val placements = ArrayList<Triple<androidx.compose.ui.layout.Placeable, Int, Int>>(measurables.size)

        measurables.forEachIndexed { index, measurable ->
            var shortestCol = 0
            for (c in 1 until columns) {
                if (colHeights[c] < colHeights[shortestCol]) {
                    shortestCol = c
                }
            }
            val itemWidth = colWidths[shortestCol]
            val ratio = (aspectRatios[index] ?: 1f).coerceIn(0.42f, 2.5f)
            val itemHeight = (itemWidth / ratio).roundToInt().coerceAtLeast(1)

            val placeable = measurable.measure(
                Constraints.fixed(width = itemWidth, height = itemHeight)
            )
            placements.add(Triple(placeable, colX[shortestCol], colHeights[shortestCol]))
            colHeights[shortestCol] += itemHeight
        }

        val layoutHeight = (colHeights.maxOrNull() ?: 0).coerceAtLeast(constraints.minHeight)
        layout(width = totalWidth, height = layoutHeight) {
            placements.forEach { (placeable, x, y) ->
                placeable.placeRelative(x, y)
            }
        }
    }
}

private fun computeFittedFullscreenRect(
    containerWidth: Float,
    containerHeight: Float,
    aspectRatio: Float
): Rect {
    if (containerWidth <= 0f || containerHeight <= 0f) return Rect.Zero
    val safeRatio = aspectRatio.coerceIn(0.25f, 4f)
    val containerRatio = containerWidth / containerHeight
    val fittedW: Float
    val fittedH: Float
    if (safeRatio >= containerRatio) {
        fittedW = containerWidth
        fittedH = containerWidth / safeRatio
    } else {
        fittedH = containerHeight
        fittedW = containerHeight * safeRatio
    }
    val left = (containerWidth - fittedW) / 2f
    val top = (containerHeight - fittedH) / 2f
    return Rect(left, top, left + fittedW, top + fittedH)
}

/**
 * In-window Apple Photos-style fullscreen viewer with zero-flash origin open/close animation,
 * smooth spring double-tap & pinch zoom (zoom in and out cleanly), interactive pull-to-dismiss,
 * Instagram/Photos-style compact expandable caption, and horizontal pager swiping.
 */
@Composable
fun FullscreenImageGalleryOverlay(
    attachments: List<ImageAttachment>,
    initialIndex: Int,
    originBounds: Map<Int, GalleryOriginTarget>,
    onActiveTransitionIndexChange: (Int?) -> Unit,
    onDismissFinished: () -> Unit,
    onPageChanged: (Int) -> Unit = {},
    onShareCurrent: ((Int) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (attachments.isEmpty()) return

    val context = LocalContext.current
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()
    val clampedInitial = initialIndex.coerceIn(0, attachments.lastIndex)
    val pagerState = rememberPagerState(initialPage = clampedInitial) { attachments.size }

    val aspectRatios = remember(attachments) { mutableStateMapOf<Int, Float>() }
    LaunchedEffect(attachments) {
        attachments.forEachIndexed { idx, att ->
            if (!aspectRatios.containsKey(idx)) {
                aspectRatios[idx] = originBounds[idx]?.aspectRatio ?: resolveImageAspectRatio(context, att.path)
            }
        }
    }

    var currentPageScale by remember { mutableFloatStateOf(1f) }
    var showChrome by remember { mutableStateOf(true) }
    var isCaptionExpanded by remember { mutableStateOf(false) }
    var isCaptionOverflowing by remember { mutableStateOf(false) }
    var overlayRootTopLeft by remember { mutableStateOf(Offset.Zero) }
    val galleryHazeState = remember { HazeState() }
    val blurSettings = LocalCobaltBlurSettings.current
    val useBlur = rememberCobaltBlurEnabled(blurSettings)
    val pillBg = cobaltBlurSurfaceColor(CobaltBlurSurfaceRole.FLOATING_PILL)
    val pillBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(
        alpha = if (LocalIsDarkTheme.current) 0.30f else 0.42f
    )

    // Transition animation states (0f = origin tile rect, 1f = fullscreen rect)
    val transitionProgress = remember { Animatable(0f) }
    var isClosing by remember { mutableStateOf(false) }
    var heroReady by remember(clampedInitial) {
        mutableStateOf(originBounds[clampedInitial]?.memoryCacheKey != null)
    }
    var closingStartRect by remember { mutableStateOf<Rect?>(null) }
    var closingStartCornerPx by remember { mutableFloatStateOf(0f) }
    var closingStartBackdropAlpha by remember { mutableFloatStateOf(1f) }

    // Interactive vertical pull-to-dismiss state
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    var isDraggingDismiss by remember { mutableStateOf(false) }

    LaunchedEffect(pagerState.currentPage) {
        currentPageScale = 1f
        dragOffset = Offset.Zero
        isDraggingDismiss = false
        isCaptionExpanded = false
        isCaptionOverflowing = false
        onPageChanged(pagerState.currentPage)
        if (transitionProgress.value > 0.01f || heroReady) {
            onActiveTransitionIndexChange(pagerState.currentPage)
        }
    }

    LaunchedEffect(heroReady, pagerState.currentPage) {
        if (heroReady || transitionProgress.value > 0.02f) {
            onActiveTransitionIndexChange(pagerState.currentPage)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            onActiveTransitionIndexChange(null)
        }
    }

    LaunchedEffect(clampedInitial) {
        isClosing = false
        closingStartRect = null
        transitionProgress.snapTo(0f)
        transitionProgress.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = 0.88f,
                stiffness = 360f
            )
        )
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                overlayRootTopLeft = coords.positionInRoot()
            }
    ) {
        val containerW = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val containerH = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

        val currentPage = pagerState.currentPage.coerceIn(0, attachments.lastIndex)
        val currentAspect = aspectRatios[currentPage] ?: originBounds[currentPage]?.aspectRatio ?: 1f
        val targetFittedRect = computeFittedFullscreenRect(containerW, containerH, currentAspect)

        fun resolveOriginInOverlay(page: Int): Pair<Rect?, Float> {
            val target = originBounds[page] ?: return null to 0f
            val localRect = target.rect.translate(-overlayRootTopLeft)
            val isVisibleInViewport = localRect.bottom > 0f && localRect.top < containerH &&
                localRect.right > 0f && localRect.left < containerW
            return if (isVisibleInViewport) {
                localRect to with(density) { target.cornerRadiusDp.dp.toPx() }
            } else {
                null to 0f
            }
        }

        fun requestDismiss(fromDragged: Boolean = false) {
            if (isClosing) return
            coroutineScope.launch {
                val activePage = pagerState.currentPage.coerceIn(0, attachments.lastIndex)
                val fitted = computeFittedFullscreenRect(
                    containerW,
                    containerH,
                    aspectRatios[activePage] ?: originBounds[activePage]?.aspectRatio ?: 1f
                )
                val dragScale = if (fromDragged) {
                    (1f - (abs(dragOffset.y) / (containerH * 1.4f))).coerceIn(0.62f, 1f)
                } else 1f
                val dragAlpha = if (fromDragged) {
                    (1f - (abs(dragOffset.y) / (containerH * 0.45f))).coerceIn(0f, 1f)
                } else 1f

                val w = fitted.width * dragScale
                val h = fitted.height * dragScale
                val cx = fitted.center.x + dragOffset.x
                val cy = fitted.center.y + dragOffset.y
                closingStartRect = Rect(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f)
                closingStartCornerPx = if (fromDragged && abs(dragOffset.y) > 4f) {
                    with(density) { 16.dp.toPx() }
                } else 0f
                closingStartBackdropAlpha = dragAlpha
                isClosing = true

                transitionProgress.snapTo(1f)
                transitionProgress.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = 0.90f,
                        stiffness = 380f
                    )
                )
                onActiveTransitionIndexChange(null)
                onDismissFinished()
            }
        }

        BackHandler(enabled = true) {
            if (isCaptionExpanded) {
                isCaptionExpanded = false
            } else {
                requestDismiss(fromDragged = false)
            }
        }

        val dragProgressAlpha = if (dragOffset != Offset.Zero) {
            (1f - (abs(dragOffset.y) / (containerH * 0.45f))).coerceIn(0f, 1f)
        } else 1f
        val backdropAlpha = if (isClosing) {
            transitionProgress.value * closingStartBackdropAlpha
        } else {
            transitionProgress.value * dragProgressAlpha
        }

        val isTransitionRunning = isClosing || transitionProgress.value < 0.999f

        Box(
            modifier = Modifier
                .fillMaxSize()
                .cobaltHazeSource(
                    state = galleryHazeState,
                    enabled = useBlur
                )
        ) {
            // Background scrim
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = backdropAlpha.coerceIn(0f, 1f)))
            )

            if (isTransitionRunning) {
            val activePage = pagerState.currentPage.coerceIn(0, attachments.lastIndex)
            val att = attachments[activePage]
            val originCacheKey = originBounds[activePage]?.memoryCacheKey
            val heroRequest = remember(context, att.path, originCacheKey) {
                ImageRequest.Builder(context)
                    .data(att.path)
                    .apply {
                        if (originCacheKey != null) {
                            placeholderMemoryCacheKey(originCacheKey)
                        }
                    }
                    .crossfade(false)
                    .build()
            }
            val (originRectInOverlay, originCornerPx) = resolveOriginInOverlay(activePage)
            val destRect = targetFittedRect

            val animatedRect: Rect
            val animatedCornerPx: Float
            val heroAlpha: Float

            if (isClosing) {
                val startRect = closingStartRect ?: destRect
                val collapseProgress = 1f - transitionProgress.value
                if (originRectInOverlay != null) {
                    animatedRect = Rect(
                        left = lerp(startRect.left, originRectInOverlay.left, collapseProgress),
                        top = lerp(startRect.top, originRectInOverlay.top, collapseProgress),
                        right = lerp(startRect.right, originRectInOverlay.right, collapseProgress),
                        bottom = lerp(startRect.bottom, originRectInOverlay.bottom, collapseProgress)
                    )
                    animatedCornerPx = lerp(closingStartCornerPx, originCornerPx, collapseProgress)
                    heroAlpha = 1f
                } else {
                    val shrinkScale = lerp(1f, 0.84f, collapseProgress)
                    val w = startRect.width * shrinkScale
                    val h = startRect.height * shrinkScale
                    val c = startRect.center
                    animatedRect = Rect(c.x - w / 2f, c.y - h / 2f, c.x + w / 2f, c.y + h / 2f)
                    animatedCornerPx = lerp(closingStartCornerPx, with(density) { 20.dp.toPx() }, collapseProgress)
                    heroAlpha = transitionProgress.value
                }
            } else {
                val t = transitionProgress.value
                if (originRectInOverlay != null) {
                    animatedRect = Rect(
                        left = lerp(originRectInOverlay.left, destRect.left, t),
                        top = lerp(originRectInOverlay.top, destRect.top, t),
                        right = lerp(originRectInOverlay.right, destRect.right, t),
                        bottom = lerp(originRectInOverlay.bottom, destRect.bottom, t)
                    )
                    animatedCornerPx = lerp(originCornerPx, 0f, t)
                    heroAlpha = 1f
                } else {
                    val enterScale = lerp(0.86f, 1f, t)
                    val w = destRect.width * enterScale
                    val h = destRect.height * enterScale
                    val c = destRect.center
                    animatedRect = Rect(c.x - w / 2f, c.y - h / 2f, c.x + w / 2f, c.y + h / 2f)
                    animatedCornerPx = lerp(with(density) { 20.dp.toPx() }, 0f, t)
                    heroAlpha = t
                }
            }

            val widthDp = with(density) { animatedRect.width.coerceAtLeast(1f).toDp() }
            val heightDp = with(density) { animatedRect.height.coerceAtLeast(1f).toDp() }
            val cornerDp = with(density) { animatedCornerPx.coerceAtLeast(0f).toDp() }

            AsyncImage(
                model = heroRequest,
                contentDescription = att.description.ifBlank { stringResource(R.string.detail_screen_a11y_fullscreen_image) },
                contentScale = ContentScale.Crop,
                onSuccess = {
                    heroReady = true
                },
                modifier = Modifier
                    .offset {
                        IntOffset(animatedRect.left.roundToInt(), animatedRect.top.roundToInt())
                    }
                    .size(width = widthDp, height = heightDp)
                    .graphicsLayer { alpha = heroAlpha.coerceIn(0f, 1f) }
                    .clip(RoundedCornerShape(cornerDp))
            )
        } else {
            val dismissThresholdPx = with(density) { 108.dp.toPx() }
            val dragCornerDp = if (dragOffset != Offset.Zero) 16.dp else 0.dp
            val dragScale = if (dragOffset != Offset.Zero) {
                (1f - (abs(dragOffset.y) / (containerH * 1.4f))).coerceIn(0.62f, 1f)
            } else 1f

            HorizontalPager(
                state = pagerState,
                userScrollEnabled = currentPageScale <= 1.02f && !isDraggingDismiss,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val att = attachments[page]
                val originCacheKey = originBounds[page]?.memoryCacheKey
                val pageRequest = remember(context, att.path, originCacheKey) {
                    ImageRequest.Builder(context)
                        .data(att.path)
                        .apply {
                            if (originCacheKey != null) {
                                placeholderMemoryCacheKey(originCacheKey)
                            }
                        }
                        .crossfade(false)
                        .build()
                }
                val scaleAnim = remember(page) { Animatable(1f) }
                val panXAnim = remember(page) { Animatable(0f) }
                val panYAnim = remember(page) { Animatable(0f) }

                LaunchedEffect(pagerState.currentPage) {
                    if (pagerState.currentPage != page) {
                        scaleAnim.snapTo(1f)
                        panXAnim.snapTo(0f)
                        panYAnim.snapTo(0f)
                    } else {
                        currentPageScale = scaleAnim.value
                    }
                }

                LaunchedEffect(scaleAnim.value) {
                    if (pagerState.currentPage == page) {
                        currentPageScale = scaleAnim.value
                    }
                }

                AsyncImage(
                    model = pageRequest,
                    contentDescription = att.description.ifBlank { stringResource(R.string.detail_screen_a11y_fullscreen_image) },
                    contentScale = ContentScale.Fit,
                    onSuccess = { state ->
                        val sz = state.painter.intrinsicSize
                        if (sz.width > 0f && sz.height > 0f) {
                            aspectRatios[page] = (sz.width / sz.height).coerceIn(0.25f, 4f)
                        }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(page) {
                            detectTapGestures(
                                onTap = {
                                    if (isCaptionExpanded) {
                                        isCaptionExpanded = false
                                    } else {
                                        showChrome = !showChrome
                                    }
                                },
                                onDoubleTap = { tapOffset ->
                                    coroutineScope.launch {
                                        val zoomSpring = spring<Float>(
                                            dampingRatio = 0.86f,
                                            stiffness = 380f
                                        )
                                        if (scaleAnim.value > 1.05f) {
                                            launch { scaleAnim.animateTo(1f, zoomSpring) }
                                            launch { panXAnim.animateTo(0f, zoomSpring) }
                                            launch { panYAnim.animateTo(0f, zoomSpring) }
                                        } else {
                                            val targetScale = 2.5f
                                            val centerX = size.width / 2f
                                            val centerY = size.height / 2f
                                            val maxX = (size.width * (targetScale - 1f)) / 2f
                                            val maxY = (size.height * (targetScale - 1f)) / 2f
                                            val targetPanX = ((centerX - tapOffset.x) * (targetScale - 1f))
                                                .coerceIn(-maxX, maxX)
                                            val targetPanY = ((centerY - tapOffset.y) * (targetScale - 1f))
                                                .coerceIn(-maxY, maxY)
                                            launch { scaleAnim.animateTo(targetScale, zoomSpring) }
                                            launch { panXAnim.animateTo(targetPanX, zoomSpring) }
                                            launch { panYAnim.animateTo(targetPanY, zoomSpring) }
                                        }
                                    }
                                }
                            )
                        }
                        .pointerInput(page, dismissThresholdPx) {
                            val touchSlop = viewConfiguration.touchSlop
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                var totalDx = 0f
                                var totalDy = 0f
                                var panLockedWhenZoomed = false
                                var verticalDismissLocked = false
                                var canceledByHorizontal = false
                                val snapPos = down.position

                                do {
                                    val event = awaitPointerEvent()
                                    val activePointers = event.changes.count { it.pressed }
                                    if (activePointers >= 2) {
                                        verticalDismissLocked = false
                                        if (isDraggingDismiss) {
                                            isDraggingDismiss = false
                                            dragOffset = Offset.Zero
                                        }
                                        val zoomChange = event.calculateZoom()
                                        val panChange = event.calculatePan()
                                        val nextScale = (scaleAnim.value * zoomChange).coerceIn(1f, 5f)
                                        val maxX = (size.width * (nextScale - 1f)) / 2f
                                        val maxY = (size.height * (nextScale - 1f)) / 2f
                                        coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
                                            scaleAnim.snapTo(nextScale)
                                            if (nextScale > 1.02f) {
                                                panXAnim.snapTo((panXAnim.value + panChange.x).coerceIn(-maxX, maxX))
                                                panYAnim.snapTo((panYAnim.value + panChange.y).coerceIn(-maxY, maxY))
                                            } else {
                                                panXAnim.snapTo(0f)
                                                panYAnim.snapTo(0f)
                                            }
                                        }
                                        event.changes.forEach { it.consume() }
                                    } else if (event.changes.size == 1) {
                                        val change = event.changes.first()
                                        if (change.positionChanged()) {
                                            if (scaleAnim.value > 1.02f) {
                                                val distFromDown = change.position - snapPos
                                                if (!panLockedWhenZoomed && distFromDown.getDistance() > touchSlop) {
                                                    panLockedWhenZoomed = true
                                                }
                                                if (panLockedWhenZoomed) {
                                                    val panChange = change.position - change.previousPosition
                                                    val curScale = scaleAnim.value
                                                    val maxX = (size.width * (curScale - 1f)) / 2f
                                                    val maxY = (size.height * (curScale - 1f)) / 2f
                                                    coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
                                                        panXAnim.snapTo((panXAnim.value + panChange.x).coerceIn(-maxX, maxX))
                                                        panYAnim.snapTo((panYAnim.value + panChange.y).coerceIn(-maxY, maxY))
                                                    }
                                                    change.consume()
                                                }
                                            } else if (!canceledByHorizontal) {
                                                val delta = change.position - change.previousPosition
                                                totalDx += delta.x
                                                totalDy += delta.y
                                                if (!verticalDismissLocked) {
                                                    val distFromDown = change.position - snapPos
                                                    if (abs(distFromDown.y) > touchSlop &&
                                                        abs(distFromDown.y) > abs(distFromDown.x) * 1.15f
                                                    ) {
                                                        verticalDismissLocked = true
                                                        isDraggingDismiss = true
                                                        dragOffset = Offset(totalDx, totalDy)
                                                        change.consume()
                                                    } else if (abs(distFromDown.x) > touchSlop &&
                                                        abs(distFromDown.x) > abs(distFromDown.y)
                                                    ) {
                                                        canceledByHorizontal = true
                                                    }
                                                } else {
                                                    dragOffset = Offset(totalDx, totalDy)
                                                    change.consume()
                                                }
                                            }
                                        }
                                    }
                                } while (event.changes.any { it.pressed })

                                if (scaleAnim.value in 0.99f..1.05f && (panXAnim.value != 0f || panYAnim.value != 0f || scaleAnim.value != 1f)) {
                                    coroutineScope.launch {
                                        val settle = spring<Float>(dampingRatio = 0.86f, stiffness = 380f)
                                        launch { scaleAnim.animateTo(1f, settle) }
                                        launch { panXAnim.animateTo(0f, settle) }
                                        launch { panYAnim.animateTo(0f, settle) }
                                    }
                                }

                                if (verticalDismissLocked) {
                                    isDraggingDismiss = false
                                    if (abs(dragOffset.y) > dismissThresholdPx) {
                                        requestDismiss(fromDragged = true)
                                    } else {
                                        coroutineScope.launch {
                                            val animX = Animatable(dragOffset.x)
                                            val animY = Animatable(dragOffset.y)
                                            launch {
                                                animX.animateTo(
                                                    0f,
                                                    spring(dampingRatio = 0.82f, stiffness = 420f)
                                                ) { dragOffset = Offset(value, dragOffset.y) }
                                            }
                                            animY.animateTo(
                                                0f,
                                                spring(dampingRatio = 0.82f, stiffness = 420f)
                                            ) { dragOffset = Offset(dragOffset.x, value) }
                                            dragOffset = Offset.Zero
                                        }
                                    }
                                }
                            }
                        }
                        .graphicsLayer {
                            val s = scaleAnim.value
                            val px = panXAnim.value
                            val py = panYAnim.value
                            if (page == pagerState.currentPage && dragOffset != Offset.Zero) {
                                scaleX = s * dragScale
                                scaleY = s * dragScale
                                translationX = px + dragOffset.x
                                translationY = py + dragOffset.y
                            } else {
                                scaleX = s
                                scaleY = s
                                translationX = px
                                translationY = py
                            }
                        }
                        .then(
                            if (page == pagerState.currentPage && dragCornerDp > 0.dp) {
                                Modifier.clip(RoundedCornerShape(dragCornerDp))
                            } else {
                                Modifier
                            }
                        )
                )
            }
            }
        }

        // Fullscreen top & bottom chrome
        AnimatedVisibility(
            visible = !isTransitionRunning && showChrome && !isDraggingDismiss && !isClosing,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(120)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CobaltFloatingIconPill(
                        iconRes = R.drawable.ic_custom_back,
                        contentDescription = stringResource(R.string.common_back),
                        hazeState = galleryHazeState,
                        surfaceColor = pillBg,
                        borderColor = pillBorderColor,
                        useBlur = useBlur,
                        onClick = { requestDismiss(fromDragged = false) }
                    )

                    if (attachments.size > 1) {
                        Box(
                            modifier = Modifier
                                .cobaltBlurSurface(
                                    hazeState = galleryHazeState,
                                    shape = CircleShape,
                                    role = CobaltBlurSurfaceRole.FLOATING_PILL,
                                    surfaceColor = pillBg,
                                    settings = blurSettings,
                                    enabled = useBlur
                                )
                                .border(0.5.dp, pillBorderColor, CircleShape)
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${pagerState.currentPage + 1} / ${attachments.size}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    if (onShareCurrent != null) {
                        CobaltFloatingIconPill(
                            iconRes = R.drawable.ic_custom_share,
                            contentDescription = stringResource(R.string.detail_screen_a11y_share),
                            hazeState = galleryHazeState,
                            surfaceColor = pillBg,
                            borderColor = pillBorderColor,
                            useBlur = useBlur,
                            onClick = { onShareCurrent(pagerState.currentPage) }
                        )
                    } else {
                        Spacer(modifier = Modifier.size(44.dp))
                    }
                }

                    // Instagram + Photos-style compact bottom caption & indicator (bounded, never covers whole screen)
                    val currentCaption = attachments.getOrNull(pagerState.currentPage)?.description.orEmpty().trim()
                    if (currentCaption.isNotBlank() || attachments.size > 1) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color.Transparent,
                                            Color.Black.copy(alpha = if (isCaptionExpanded) 0.86f else 0.68f)
                                        )
                                    )
                                )
                                .navigationBarsPadding()
                                .padding(horizontal = 20.dp, vertical = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (currentCaption.isNotBlank()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .animateContentSize(spring(dampingRatio = 0.86f, stiffness = 360f))
                                        .then(
                                            if (isCaptionExpanded) {
                                                Modifier
                                                    .heightIn(max = 200.dp)
                                                    .verticalScroll(rememberScrollState())
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .clickable(enabled = isCaptionOverflowing || isCaptionExpanded) {
                                            isCaptionExpanded = !isCaptionExpanded
                                        },
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = currentCaption,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color.White.copy(alpha = 0.94f),
                                        maxLines = if (isCaptionExpanded) Int.MAX_VALUE else 2,
                                        overflow = TextOverflow.Ellipsis,
                                        onTextLayout = { result ->
                                            if (!isCaptionExpanded) {
                                                isCaptionOverflowing = result.hasVisualOverflow
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    if (isCaptionOverflowing || isCaptionExpanded) {
                                        Text(
                                            text = stringResource(
                                                if (isCaptionExpanded) R.string.detail_show_less else R.string.detail_read_more
                                            ),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color.White.copy(alpha = 0.72f)
                                        )
                                    }
                                }
                            }
                            if (attachments.size in 2..12) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    repeat(attachments.size) { dotIdx ->
                                        val active = dotIdx == pagerState.currentPage
                                        Box(
                                            modifier = Modifier
                                                .size(width = if (active) 16.dp else 6.dp, height = 6.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (active) Color.White else Color.White.copy(alpha = 0.4f)
                                                )
                                        )
                                    }
                                }
                            }
                        }
                    }
            }
        }
    }
}
