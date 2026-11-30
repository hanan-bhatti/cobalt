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

package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.LinearGradient as AndroidLinearGradient
import android.graphics.Paint as AndroidPaint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect as AndroidRect
import android.graphics.Shader
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed as listItemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.allowRgb565
import coil3.request.crossfade
import coil3.request.transformations
import coil3.size.Precision
import coil3.size.Size as CoilSize
import coil3.transform.Transformation
import com.example.R
import com.example.data.local.AppDatabase
import com.example.data.local.TraktPlaybackEntity
import com.example.data.model.SavedItem
import com.example.data.model.SavedItemType
import com.example.data.model.getBestImagePath
import com.example.data.remote.trakt.TraktAuthManager
import com.example.data.remote.trakt.TraktPlaybackRepository
import com.example.ui.components.FloatingScrollPill
import com.example.ui.components.LocalCobaltBlurSettings
import com.example.ui.components.MediaHubFilterBottomSheet
import com.example.ui.components.cobaltHazeEffect
import com.example.ui.components.kineticScrollCard
import com.example.ui.components.rememberKineticLazyGridScrollState
import com.example.ui.components.rememberKineticListScrollState
import com.example.ui.components.rememberLazyGridScrollAdapter
import com.example.ui.components.rememberLazyListScrollAdapter
import com.example.ui.theme.CategoryAudio
import com.example.ui.theme.CategoryCode
import com.example.ui.theme.CategoryLink
import com.example.ui.theme.CategoryMedia
import com.example.ui.theme.CategoryVideo
import com.example.ui.theme.MediaPillOverlayBg
import com.example.ui.theme.MediaPillOverlayBorder
import com.example.ui.theme.MediaPillOverlayFg
import com.example.ui.theme.StarGold
import com.example.ui.viewmodel.CobaltViewModel
import com.example.utils.DevicePerformance
import com.example.ui.components.CobaltBlurSurfaceRole
import com.example.ui.components.LocalCobaltBlurSettings
import com.example.ui.components.cobaltBlurSurface
import com.example.ui.components.cobaltBlurSurfaceColor
import com.example.ui.components.cobaltHazeSource
import com.example.ui.components.rememberCobaltBlurEnabled
import dev.chrisbanes.haze.HazeState
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun MediaHubScreen(
    viewModel: CobaltViewModel,
    onMediaClick: (SavedItem) -> Unit,
    onNavigateToTraktSync: (() -> Unit)? = null,
    hazeState: HazeState = remember { HazeState() },
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val gridState = rememberLazyGridState()
    val listState = rememberLazyListState()
    val isListView by viewModel.mediaHubIsListView.collectAsState()
    val forceDisableBlur by viewModel.forceDisableBlur.collectAsState()
    val blurRadius by viewModel.blurRadius.collectAsState()
    val blurOpacity by viewModel.blurOpacity.collectAsState()
    val floatingScrollbarEnabled by viewModel.floatingScrollbarEnabled.collectAsState()
    val floatingScrollbarMediaHub by viewModel.floatingScrollbarMediaHub.collectAsState()

    var showFilterSheet by remember { mutableStateOf(false) }

    val allItems by viewModel.allItems.collectAsState()
    val selectedStatus by viewModel.mediaHubFilterStatus.collectAsState()
    val selectedType by viewModel.mediaHubFilterType.collectAsState()
    val selectedGenre by viewModel.mediaHubFilterGenre.collectAsState()
    val selectedSort by viewModel.mediaHubSortOrder.collectAsState()

    val allMediaItems = remember(allItems) {
        allItems.filter { item ->
            item.type == SavedItemType.MEDIA && !item.isArchived
        }
    }

    val typeFilters = remember(allMediaItems) {
        val types = allMediaItems.mapNotNull { it.mediaType?.lowercase() }.toSet()
        val list = mutableListOf("All Types")
        if (types.contains("movie")) list.add("Movies")
        if (types.contains("tv") || types.contains("tv show") || types.contains("tv_show")) list.add("TV shows")
        if (types.contains("anime")) list.add("Anime")
        if (types.contains("manga")) list.add("Manga")
        list
    }

    val genreFilters = remember(allMediaItems, selectedType) {
        val filteredForType = allMediaItems.filter { item ->
            when (selectedType) {
                "All Types" -> true
                "Movies" -> item.mediaType?.lowercase() == "movie"
                "TV shows" -> item.mediaType?.lowercase() in listOf("tv", "tv show", "tv_show")
                "Anime" -> item.mediaType?.lowercase() == "anime"
                "Manga" -> item.mediaType?.lowercase() == "manga"
                else -> true
            }
        }
        val uniqueGenres = filteredForType.flatMap { it.genres }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
        listOf("All Genres") + uniqueGenres
    }

    LaunchedEffect(genreFilters) {
        if (!genreFilters.contains(selectedGenre)) {
            viewModel.setMediaHubFilterGenre("All Genres")
        }
    }

    LaunchedEffect(typeFilters) {
        if (!typeFilters.contains(selectedType)) {
            viewModel.setMediaHubFilterType("All Types")
        }
    }

    val mediaItems = remember(allMediaItems, selectedStatus, selectedType, selectedGenre, selectedSort) {
        allMediaItems.filter { item ->
            when (selectedStatus) {
                "All" -> true
                "Completed" -> item.watchStatus.equals("Completed", ignoreCase = true) || item.watchStatus.equals("Watched", ignoreCase = true)
                else -> item.watchStatus.equals(selectedStatus, ignoreCase = true)
            }
        }.filter { item ->
            when (selectedType) {
                "All Types" -> true
                "Movies" -> item.mediaType?.lowercase() == "movie"
                "TV shows" -> item.mediaType?.lowercase() in listOf("tv", "tv show", "tv_show")
                "Anime" -> item.mediaType?.lowercase() == "anime"
                "Manga" -> item.mediaType?.lowercase() == "manga"
                else -> true
            }
        }.filter { item ->
            if (selectedGenre == "All Genres") true
            else item.genres.contains(selectedGenre)
        }.let { list ->
            when (selectedSort) {
                "Rating" -> list.sortedByDescending { it.rating ?: 0.0 }
                "Newest" -> list.sortedByDescending { it.timestamp }
                "Year" -> list.sortedByDescending { it.releaseYear ?: "" }
                "Title A-Z" -> list.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })
                else -> list
            }
        }
    }

    val hasActiveFilters = selectedStatus != "All" ||
        selectedType != "All Types" ||
        selectedGenre != "All Genres" ||
        selectedSort != "Default"

    val fabColor = cobaltBlurSurfaceColor(CobaltBlurSurfaceRole.CHROME)
    val blurSettings = LocalCobaltBlurSettings.current
    val useBlur = rememberCobaltBlurEnabled(blurSettings) && !forceDisableBlur
    val useMaterialNavBar by viewModel.useMaterialNavBar.collectAsState()
    val fabBottomOffset by animateDpAsState(
        targetValue = if (useMaterialNavBar) 80.dp else 0.dp,
        label = "mediaHubFabBottomOffset"
    )
    val fabModifier = Modifier
        .size(56.dp)
        .cobaltBlurSurface(
            hazeState = hazeState,
            shape = CircleShape,
            role = CobaltBlurSurfaceRole.CHROME,
            surfaceColor = fabColor,
            settings = blurSettings,
            enabled = useBlur
        )

    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()

    Box(modifier = modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .cobaltHazeSource(state = hazeState, enabled = useBlur)
                .nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.media_hub_screen_media_hub),
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                actions = {
                    IconButton(onClick = { viewModel.setMediaHubIsListView(!isListView) }) {
                        Icon(
                            painter = painterResource(
                                id = if (isListView) R.drawable.ic_custom_grid else R.drawable.ic_custom_list
                            ),
                            contentDescription = stringResource(
                                if (isListView) R.string.home_copy_switch_to_grid_view
                                else R.string.home_copy_switch_to_list_view
                            ),
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    IconButton(onClick = { showFilterSheet = true }) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_custom_filter),
                                contentDescription = stringResource(R.string.media_hub_screen_a11y_media_filter),
                                tint = if (hasActiveFilters) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground
                            )
                            if (hasActiveFilters) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .align(Alignment.TopEnd)
                                        .background(MaterialTheme.colorScheme.primary, CircleShape)
                                )
                            }
                        }
                    }
                    if (onNavigateToTraktSync != null) {
                        IconButton(onClick = onNavigateToTraktSync) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_custom_settings),
                                contentDescription = stringResource(R.string.media_hub_screen_a11y_media_settings),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                },
                scrollBehavior = scrollBehavior
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        val contentBottomPadding = if (useMaterialNavBar) 168.dp else 120.dp
        Box(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            MediaHubContent(
                viewModel = viewModel,
                mediaItems = mediaItems,
                hasActiveFilters = hasActiveFilters,
                isListView = isListView,
                useBlur = useBlur,
                blurRadiusDp = blurRadius,
                onMediaClick = onMediaClick,
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = animatedVisibilityScope,
                gridState = gridState,
                listState = listState,
                bottomContentPadding = contentBottomPadding,
                modifier = Modifier.fillMaxSize()
            )
        }
    }

        val hubScrollAdapter = if (isListView) {
            rememberLazyListScrollAdapter(listState)
        } else {
            rememberLazyGridScrollAdapter(gridState)
        }
        FloatingScrollPill(
            adapter = hubScrollAdapter,
            localHazeState = hazeState,
            enabled = floatingScrollbarEnabled && floatingScrollbarMediaHub,
            useBlur = useBlur,
            blurRadius = blurRadius,
            blurOpacity = blurOpacity,
            topPadding = 72.dp,
            bottomPadding = if (useMaterialNavBar) 176.dp else 112.dp,
            scrollIndicatorLabel = { fraction ->
                com.example.ui.components.ScrollIndicatorFormatter.labelForMediaHub(
                    items = mediaItems,
                    sortOrder = selectedSort,
                    fraction = fraction
                )
            }
        )

        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 16.dp + fabBottomOffset)
        ) {
            FloatingActionButton(
                onClick = { viewModel.openMediaSearchSheet() },
                shape = CircleShape,
                containerColor = if (useBlur) Color.Transparent else fabColor.copy(alpha = blurSettings.fallbackOpacity),
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                elevation = FloatingActionButtonDefaults.elevation(
                    defaultElevation = 0.dp,
                    pressedElevation = 0.dp,
                    focusedElevation = 0.dp,
                    hoveredElevation = 0.dp
                ),
                modifier = fabModifier
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_custom_search),
                    contentDescription = stringResource(R.string.media_hub_screen_a11y_search_media),
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }

    if (showFilterSheet) {
        MediaHubFilterBottomSheet(
            viewModel = viewModel,
            mediaCount = mediaItems.size,
            typeFilters = typeFilters,
            genreFilters = genreFilters,
            onDismissRequest = { showFilterSheet = false }
        )
    }
}

@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MediaHubContent(
    viewModel: CobaltViewModel,
    mediaItems: List<SavedItem>,
    hasActiveFilters: Boolean,
    onMediaClick: (SavedItem) -> Unit,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    gridState: LazyGridState = rememberLazyGridState(),
    listState: LazyListState = rememberLazyListState(),
    isListView: Boolean = false,
    useBlur: Boolean = false,
    blurRadiusDp: Int = 20,
    bottomContentPadding: androidx.compose.ui.unit.Dp = 120.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val traktSyncStatus by com.example.data.remote.trakt.TraktSyncEngine.syncStatus.collectAsState()
    val isTraktSyncing = traktSyncStatus is com.example.data.remote.trakt.TraktSyncStatus.Syncing

    val auth = remember(context) { TraktAuthManager.getInstance(context) }
    val playbackSession by auth.playbackSession.collectAsState()
    val playbackPositionsFlow = remember(context, playbackSession) {
        playbackSession?.let { session ->
            AppDatabase.getDatabase(context).traktPlaybackDao().observe(session)
        }
    }
    val playbackPositions by playbackPositionsFlow?.collectAsState(initial = emptyList())
        ?: remember { mutableStateOf(emptyList()) }

    Column(
        modifier = modifier.fillMaxSize()
    ) {
        // Active Trakt Sync Banner
        AnimatedVisibility(visible = isTraktSyncing) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LoadingIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    val msg = (traktSyncStatus as? com.example.data.remote.trakt.TraktSyncStatus.Syncing)?.message
                        ?: stringResource(R.string.notification_trakt_syncing)
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Content List / Grid or Empty State
        if (mediaItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(32.dp)
                ) {
                    com.example.ui.components.ExpressiveEmptyStateBadge(
                        iconRes = R.drawable.ic_custom_movie,
                        polygon = MaterialShapes.Cookie9Sided,
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                        iconTint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = stringResource(R.string.media_hub_screen_no_media_items_found),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(
                            if (hasActiveFilters) R.string.media_hub_no_filter_matches else R.string.media_hub_empty_help
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    if (hasActiveFilters) {
                        Spacer(modifier = Modifier.height(16.dp))
                        OutlinedButton(onClick = { viewModel.resetMediaHubFilters() }) {
                            Text(stringResource(R.string.media_hub_screen_reset_filters))
                        }
                    }
                }
            }
        } else {
            val animationsEnabled = rememberSystemAnimationsEnabled()
            val kineticGridState = rememberKineticLazyGridScrollState(gridState, animationsEnabled)
            val kineticListState = rememberKineticListScrollState(listState, animationsEnabled)

            AnimatedContent(
                targetState = isListView,
                transitionSpec = {
                    (fadeIn(animationSpec = tween(320, easing = FastOutSlowInEasing)) +
                        scaleIn(initialScale = 0.94f, animationSpec = tween(320, easing = FastOutSlowInEasing)))
                        .togetherWith(
                            fadeOut(animationSpec = tween(240, easing = FastOutSlowInEasing)) +
                                scaleOut(targetScale = 1.04f, animationSpec = tween(240, easing = FastOutSlowInEasing))
                        )
                },
                label = "media_hub_layout_toggle",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { targetListView ->
                if (targetListView) {
                    val playbackById = remember(mediaItems, playbackPositions) {
                        if (playbackPositions.isEmpty()) {
                            emptyMap()
                        } else {
                            buildMap(mediaItems.size) {
                                mediaItems.forEach { item ->
                                    TraktPlaybackRepository.find(item, playbackPositions)?.let {
                                        put(item.id, it)
                                    }
                                }
                            }
                        }
                    }
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 8.dp,
                            bottom = bottomContentPadding
                        ),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        listItemsIndexed(
                            items = mediaItems,
                            key = { _, item -> item.id },
                            contentType = { _, item ->
                                val hasArt = !item.backdropUrl.isNullOrBlank() || item.getBestImagePath() != null
                                val hasProgress = item.showProgress != null
                                "full_${hasArt}_$hasProgress"
                            }
                        ) { _, item ->
                            MediaHubFullWidthCard(
                                item = item,
                                playback = playbackById[item.id],
                                useBlur = useBlur,
                                blurRadiusDp = blurRadiusDp,
                                onClick = { onMediaClick(item) },
                                sharedTransitionScope = sharedTransitionScope,
                                animatedVisibilityScope = animatedVisibilityScope,
                                modifier = Modifier.kineticScrollCard(
                                    key = item.id,
                                    kineticState = kineticListState,
                                    lane = 0,
                                    animationsEnabled = animationsEnabled
                                )
                            )
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Adaptive(minSize = 150.dp),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 8.dp,
                            bottom = bottomContentPadding
                        ),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        gridItemsIndexed(
                            items = mediaItems,
                            key = { _, item -> item.id },
                            contentType = { _, item -> item.getBestImagePath() != null }
                        ) { index, item ->
                            MediaItemCard(
                                item = item,
                                useBlur = useBlur,
                                blurRadiusDp = blurRadiusDp,
                                onClick = { onMediaClick(item) },
                                sharedTransitionScope = sharedTransitionScope,
                                animatedVisibilityScope = animatedVisibilityScope,
                                modifier = Modifier.kineticScrollCard(
                                    key = item.id,
                                    kineticState = kineticGridState,
                                    lane = index % 2,
                                    animationsEnabled = animationsEnabled
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FilterChipItem(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (isSelected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        },
        contentColor = if (isSelected) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (isSelected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
            }
        ),
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable { onClick() }
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}

/**
 * Shared edge-to-edge media artwork surface with a true hardware-blurred bottom fade
 * on Android 12+ and an atmospheric scrim guaranteeing high contrast across all themes.
 */
private val FullWidthCardShape = RoundedCornerShape(20.dp)
private val PosterCardShape = RoundedCornerShape(18.dp)
private val HubPillShape = RoundedCornerShape(10.dp)

/**
 * Bakes the lower frosted-glass blur fade directly into Coil's cached RGB_565 bitmap once off the
 * main thread, eliminating live per-card `CompositingStrategy.Offscreen` + `Modifier.blur` GPU
 * render targets during fast list/grid scrolling.
 */
internal class BottomBlurFadeTransformation(
    private val blurStartStop: Float,
    private val blurFullStop: Float,
    blurRadiusDp: Int
) : Transformation() {
    private val sampleRadius: Int = (blurRadiusDp * 0.22f).roundToInt().coerceIn(3, 8)
    private val startKey = (blurStartStop * 100f).roundToInt()
    private val fullKey = (blurFullStop * 100f).roundToInt()

    override val cacheKey: String = "hub_bottom_blur_${startKey}_${fullKey}_r$sampleRadius"

    override suspend fun transform(input: Bitmap, size: CoilSize): Bitmap {
        val safeSrc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && input.config == Bitmap.Config.HARDWARE) {
            input.copy(Bitmap.Config.ARGB_8888, false) ?: return input
        } else {
            input
        }

        val w = safeSrc.width
        val h = safeSrc.height
        if (w < 16 || h < 16) {
            if (safeSrc !== input) safeSrc.recycle()
            return input
        }

        val startY = (h * blurStartStop).toInt().coerceIn(0, h - 4)
        val fullY = (h * blurFullStop).toInt().coerceIn(startY + 2, h)
        val stripH = h - startY
        if (stripH < 4) {
            if (safeSrc !== input) safeSrc.recycle()
            return input
        }

        val output = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565)
        val outputCanvas = AndroidCanvas(output)
        outputCanvas.drawBitmap(safeSrc, 0f, 0f, null)

        val sampleW = (w / 4).coerceIn(24, w)
        val sampleH = (stripH / 4).coerceIn(12, stripH)
        val tiny = Bitmap.createBitmap(sampleW, sampleH, Bitmap.Config.ARGB_8888)
        val filterPaint = AndroidPaint(AndroidPaint.FILTER_BITMAP_FLAG)
        AndroidCanvas(tiny).drawBitmap(
            safeSrc,
            AndroidRect(0, startY, w, h),
            AndroidRect(0, 0, sampleW, sampleH),
            filterPaint
        )
        if (safeSrc !== input) {
            safeSrc.recycle()
        }

        val pixelCount = sampleW * sampleH
        val pixels = IntArray(pixelCount)
        val tmp = IntArray(pixelCount)
        tiny.getPixels(pixels, 0, sampleW, 0, 0, sampleW, sampleH)
        val r = sampleRadius.coerceIn(2, (minOf(sampleW, sampleH) / 2).coerceAtLeast(2))
        boxBlurHorizontal(pixels, tmp, sampleW, sampleH, r)
        boxBlurVertical(tmp, pixels, sampleW, sampleH, r)
        boxBlurHorizontal(pixels, tmp, sampleW, sampleH, r)
        boxBlurVertical(tmp, pixels, sampleW, sampleH, r)
        tiny.setPixels(pixels, 0, sampleW, 0, 0, sampleW, sampleH)

        val strip = Bitmap.createBitmap(w, stripH, Bitmap.Config.ARGB_8888)
        val stripCanvas = AndroidCanvas(strip)
        stripCanvas.drawBitmap(
            tiny,
            null,
            AndroidRect(0, 0, w, stripH),
            filterPaint
        )
        tiny.recycle()

        val fadeH = (fullY - startY).toFloat().coerceAtLeast(2f)
        val maskPaint = AndroidPaint().apply {
            shader = AndroidLinearGradient(
                0f,
                0f,
                0f,
                fadeH,
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.BLACK,
                Shader.TileMode.CLAMP
            )
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        }
        stripCanvas.drawRect(0f, 0f, w.toFloat(), stripH.toFloat(), maskPaint)

        outputCanvas.drawBitmap(strip, 0f, startY.toFloat(), null)
        strip.recycle()
        return output
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        return other is BottomBlurFadeTransformation && cacheKey == other.cacheKey
    }

    override fun hashCode(): Int = cacheKey.hashCode()
}

private fun boxBlurHorizontal(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int) {
    val diam = r * 2 + 1
    for (y in 0 until h) {
        val rowOffset = y * w
        var sumR = 0
        var sumG = 0
        var sumB = 0
        for (i in -r..r) {
            val p = src[rowOffset + i.coerceIn(0, w - 1)]
            sumR += (p ushr 16) and 0xFF
            sumG += (p ushr 8) and 0xFF
            sumB += p and 0xFF
        }
        for (x in 0 until w) {
            dst[rowOffset + x] = (0xFF shl 24) or
                ((sumR / diam) shl 16) or
                ((sumG / diam) shl 8) or
                (sumB / diam)
            val pAdd = src[rowOffset + (x + r + 1).coerceAtMost(w - 1)]
            val pRem = src[rowOffset + (x - r).coerceAtLeast(0)]
            sumR += ((pAdd ushr 16) and 0xFF) - ((pRem ushr 16) and 0xFF)
            sumG += ((pAdd ushr 8) and 0xFF) - ((pRem ushr 8) and 0xFF)
            sumB += (pAdd and 0xFF) - (pRem and 0xFF)
        }
    }
}

private fun boxBlurVertical(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int) {
    val diam = r * 2 + 1
    for (x in 0 until w) {
        var sumR = 0
        var sumG = 0
        var sumB = 0
        for (i in -r..r) {
            val p = src[i.coerceIn(0, h - 1) * w + x]
            sumR += (p ushr 16) and 0xFF
            sumG += (p ushr 8) and 0xFF
            sumB += p and 0xFF
        }
        for (y in 0 until h) {
            dst[y * w + x] = (0xFF shl 24) or
                ((sumR / diam) shl 16) or
                ((sumG / diam) shl 8) or
                (sumB / diam)
            val pAdd = src[(y + r + 1).coerceAtMost(h - 1) * w + x]
            val pRem = src[(y - r).coerceAtLeast(0) * w + x]
            sumR += ((pAdd ushr 16) and 0xFF) - ((pRem ushr 16) and 0xFF)
            sumG += ((pAdd ushr 8) and 0xFF) - ((pRem ushr 8) and 0xFF)
            sumB += (pAdd and 0xFF) - (pRem and 0xFF)
        }
    }
}

@Composable
private fun MediaHubBlurredArtwork(
    imagePath: String?,
    targetWidthPx: Int,
    targetHeightPx: Int,
    contentDescription: String,
    useBlur: Boolean,
    blurRadiusDp: Int,
    blurStartStop: Float,
    blurFullStop: Float,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    if (!imagePath.isNullOrBlank()) {
        val blurTransformation = remember(useBlur, blurStartStop, blurFullStop, blurRadiusDp) {
            if (useBlur) BottomBlurFadeTransformation(blurStartStop, blurFullStop, blurRadiusDp) else null
        }
        val imageRequest = remember(context, imagePath, targetWidthPx, targetHeightPx, blurTransformation) {
            ImageRequest.Builder(context)
                .data(imagePath)
                .size(targetWidthPx, targetHeightPx)
                .precision(Precision.INEXACT)
                .crossfade(false)
                .apply {
                    if (blurTransformation != null) {
                        allowHardware(false)
                        transformations(blurTransformation)
                    } else {
                        allowRgb565(true)
                    }
                }
                .build()
        }
        AsyncImage(
            model = imageRequest,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .drawWithCache {
                    val scrim = Brush.verticalGradient(
                        0f to Color(0x4D0C0A09),
                        0.24f to Color.Transparent,
                        (blurStartStop - 0.04f).coerceAtLeast(0.32f) to Color.Transparent,
                        blurFullStop to Color(0x9A0D0B0A),
                        1f to Color(0xEC0B0A09)
                    )
                    onDrawWithContent {
                        drawContent()
                        drawRect(scrim)
                    }
                }
        )
    } else {
        val primaryGlow = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
        Box(
            modifier = modifier
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .background(
                    Brush.verticalGradient(
                        0f to primaryGlow,
                        0.6f to Color.Transparent,
                        1f to MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.85f)
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_custom_movie),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                modifier = Modifier
                    .size(40.dp)
                    .padding(bottom = 18.dp)
            )
        }
    }
}

private fun formatMediaTypeBadge(item: SavedItem): String {
    val formattedType = when (item.mediaType?.lowercase()) {
        "movie", "film" -> "MOVIE"
        "tv", "tv show", "tv_show", "show", "series" -> "TV"
        "anime" -> "ANIME"
        "manga" -> "MANGA"
        else -> item.mediaType?.uppercase()?.take(8) ?: "MEDIA"
    }
    return if (!item.releaseYear.isNullOrBlank()) {
        "${item.releaseYear} • $formattedType"
    } else {
        formattedType
    }
}

private fun watchStatusDotColor(status: String): Color = when (status.lowercase()) {
    "watching" -> CategoryLink
    "completed", "watched" -> CategoryCode
    "dropped" -> CategoryVideo
    else -> CategoryMedia
}

private fun resolveFullWidthProgress(
    context: android.content.Context,
    item: SavedItem,
    playback: TraktPlaybackEntity?
): Pair<Float, String>? {
    val paused = playback?.progress?.takeIf { it.isFinite() && it > 0.0 && it < 100.0 }
    if (paused != null) {
        val fraction = (paused / 100.0).toFloat().coerceIn(0.02f, 0.99f)
        val epTag = if (playback.season != null && playback.episode != null) {
            "S%02dE%02d · %d%%".format(playback.season, playback.episode, paused.roundToInt())
        } else {
            "${paused.roundToInt()}%"
        }
        return fraction to epTag
    }

    val series = item.showProgress
    if (series != null && series.totalAired > 0 && series.totalWatched in 1 until series.totalAired) {
        val fraction = series.progressFraction.coerceIn(0.02f, 0.99f)
        val next = series.nextUpLabel
        val summary = "${series.totalWatched}/${series.totalAired}"
        val label = if (!next.isNullOrBlank()) "$next · $summary" else summary
        return fraction to label
    }
    return null
}

private fun formatMediaDuration(context: android.content.Context, minutes: Int?): String? {
    val mins = minutes?.takeIf { it in 1..1440 } ?: return null
    return when {
        mins < 60 -> context.getString(R.string.screening_widget_duration_minutes, mins)
        mins % 60 == 0 -> context.getString(R.string.screening_widget_duration_hours, mins / 60)
        else -> context.getString(R.string.screening_widget_duration_hours_minutes, mins / 60, mins % 60)
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun MediaHubFullWidthCard(
    item: SavedItem,
    playback: TraktPlaybackEntity?,
    useBlur: Boolean,
    blurRadiusDp: Int,
    onClick: () -> Unit,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val landscapePath = remember(item.id, item.backdropUrl, item.thumbnailPath) {
        item.backdropUrl?.takeIf { it.isNotBlank() } ?: item.getBestImagePath()
    }
    val hasArtwork = !landscapePath.isNullOrBlank()
    val status = item.watchStatus ?: "Plan to Watch"
    val statusLabel = remember(context, status, item.mediaType) {
        com.example.media.mediaStatusLabel(context, status, item.mediaType)
    }
    val statusDot = remember(status) { watchStatusDotColor(status) }
    val typeBadge = remember(item.mediaType, item.releaseYear) { formatMediaTypeBadge(item) }
    val progressInfo = remember(context, item.id, item.showProgress, playback) {
        resolveFullWidthProgress(context, item, playback)
    }
    val metadataLine = remember(context, item.genres, item.runtime, progressInfo) {
        buildList {
            val genresText = item.genres.filter { it.isNotBlank() }.take(2).joinToString(", ")
            if (genresText.isNotEmpty()) add(genresText)
            formatMediaDuration(context, item.runtime)?.let { add(it) }
            progressInfo?.second?.let { add(it) }
        }.joinToString(" · ")
    }

    val colors = MaterialTheme.colorScheme
    val darkFooterInk = Color(0xFF191A21)
    val accentBarColor = remember(hasArtwork, colors.primary) {
        if (!hasArtwork || ColorUtils.calculateContrast(colors.primary.toArgb(), darkFooterInk.toArgb()) >= 4.5) {
            colors.primary
        } else {
            Color(ColorUtils.blendARGB(colors.primary.toArgb(), android.graphics.Color.WHITE, 0.55f))
        }
    }

    val isHomeHub = TransitionCoordinator.isHomeHubTransition()
    val isDetail = TransitionCoordinator.isDetailTransition()
    val isVisibleOnHome = item.id in TransitionCoordinator.homeVisibleItemIds
    val enableSharedBounds = isDetail || (isHomeHub && isVisibleOnHome)
    val cardShape = FullWidthCardShape

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(206.dp)
            .then(
                if (enableSharedBounds && sharedTransitionScope != null && animatedVisibilityScope != null) {
                    Modifier.maybeSharedBounds(
                        sharedTransitionScope = sharedTransitionScope,
                        animatedVisibilityScope = animatedVisibilityScope,
                        key = "card_${item.id}",
                        clipShape = cardShape,
                        enabled = true
                    )
                } else {
                    Modifier
                }
            )
            .clip(cardShape)
            .background(colors.surfaceContainerHigh)
            .border(0.75.dp, colors.outlineVariant.copy(alpha = 0.28f), cardShape)
            .clickable(onClick = onClick)
    ) {
        MediaHubBlurredArtwork(
            imagePath = landscapePath,
            targetWidthPx = 560,
            targetHeightPx = 316,
            contentDescription = item.title,
            useBlur = useBlur,
            blurRadiusDp = blurRadiusDp,
            blurStartStop = 0.45f,
            blurFullStop = 0.72f,
            modifier = Modifier.fillMaxSize()
        )

            // Top-Left & Top-Right Overlay Badges
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f, fill = false),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HubOverlayPill {
                        Text(
                            text = typeBadge,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MediaPillOverlayFg,
                            maxLines = 1
                        )
                    }
                    HubOverlayPill {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .background(statusDot, CircleShape)
                            )
                            Text(
                                text = statusLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MediaPillOverlayFg,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (item.rating != null && item.rating > 0.0) {
                    Spacer(modifier = Modifier.width(6.dp))
                    HubOverlayPill {
                        Text(
                            text = stringResource(R.string.media_rating_star, item.rating),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = StarGold,
                            maxLines = 1
                        )
                    }
                }
            }

            // Bottom Details Inside Gradient Blur Zone
            val titleInk = if (hasArtwork) MediaPillOverlayFg else colors.onSurface
            val metaInk = if (hasArtwork) MediaPillOverlayFg.copy(alpha = 0.80f) else colors.onSurfaceVariant

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(
                        start = 14.dp,
                        end = 14.dp,
                        bottom = if (progressInfo != null) 14.dp else 12.dp
                    ),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 17.sp,
                        lineHeight = 21.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = titleInk,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (metadataLine.isNotEmpty()) {
                    Text(
                        text = metadataLine,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                        color = metaInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Optional Widget-Style Watch Progress Line Bar (shown only when real progress exists)
            progressInfo?.let { (fraction, _) ->
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(if (hasArtwork) Color.White.copy(alpha = 0.22f) else colors.outlineVariant.copy(alpha = 0.4f))
                ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .height(3.dp)
                        .background(accentBarColor, CircleShape)
                )
            }
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun MediaItemCard(
    item: SavedItem,
    onClick: () -> Unit,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    useBlur: Boolean = false,
    blurRadiusDp: Int = 20,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val imagePath = remember(item.id, item.thumbnailPath, item.backdropUrl) { item.getBestImagePath() }
    val hasArtwork = !imagePath.isNullOrBlank()
    val badgeText = remember(item.mediaType, item.releaseYear) { formatMediaTypeBadge(item) }
    val status = item.watchStatus ?: "Plan to Watch"
    val statusLabel = remember(context, status, item.mediaType) {
        com.example.media.mediaStatusLabel(context, status, item.mediaType)
    }
    val statusDot = remember(status) { watchStatusDotColor(status) }

    val isHomeHub = TransitionCoordinator.isHomeHubTransition()
    val isDetail = TransitionCoordinator.isDetailTransition()
    val isVisibleOnHome = item.id in TransitionCoordinator.homeVisibleItemIds
    val enableSharedBounds = isDetail || (isHomeHub && isVisibleOnHome)
    val cardShape = PosterCardShape

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(0.68f)
            .then(
                if (enableSharedBounds && sharedTransitionScope != null && animatedVisibilityScope != null) {
                    Modifier.maybeSharedBounds(
                        sharedTransitionScope = sharedTransitionScope,
                        animatedVisibilityScope = animatedVisibilityScope,
                        key = "card_${item.id}",
                        clipShape = cardShape,
                        enabled = true
                    )
                } else {
                    Modifier
                }
            )
            .clip(cardShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f), cardShape)
            .clickable(onClick = onClick)
    ) {
        MediaHubBlurredArtwork(
            imagePath = imagePath,
            targetWidthPx = 320,
            targetHeightPx = 470,
            contentDescription = item.title,
            useBlur = useBlur,
            blurRadiusDp = blurRadiusDp,
            blurStartStop = 0.50f,
            blurFullStop = 0.76f,
            modifier = Modifier.fillMaxSize()
        )

            // Top-Left Type/Year Pill
            HubOverlayPill(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    fontWeight = FontWeight.Bold,
                    color = MediaPillOverlayFg,
                    maxLines = 1
                )
            }

            // Top-Right Rating Pill
            if (item.rating != null && item.rating > 0.0) {
                HubOverlayPill(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.media_rating_star, item.rating),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        fontWeight = FontWeight.Bold,
                        color = StarGold,
                        maxLines = 1
                    )
                }
            }

            // Bottom Edge-to-Edge Details Inside Blur Zone
            val titleInk = if (hasArtwork) MediaPillOverlayFg else MaterialTheme.colorScheme.onSurface
            val statusInk = if (hasArtwork) MediaPillOverlayFg.copy(alpha = 0.84f) else MaterialTheme.colorScheme.onSurfaceVariant
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        lineHeight = 18.sp
                    ),
                    color = titleInk,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .background(statusDot, CircleShape)
                    )
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                    fontWeight = FontWeight.Medium,
                    color = statusInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun HubOverlayPill(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .background(MediaPillOverlayBg, HubPillShape)
            .border(0.75.dp, MediaPillOverlayBorder, HubPillShape)
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        content()
    }
}
