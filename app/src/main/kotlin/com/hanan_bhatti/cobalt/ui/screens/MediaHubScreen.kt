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

package com.hanan_bhatti.cobalt.ui.screens

import androidx.compose.ui.platform.testTag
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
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
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.data.local.AppDatabase
import com.hanan_bhatti.cobalt.data.local.TraktPlaybackEntity
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.data.model.SavedItemType
import com.hanan_bhatti.cobalt.data.model.getBestImagePath
import com.hanan_bhatti.cobalt.data.remote.trakt.TraktAuthManager
import com.hanan_bhatti.cobalt.data.remote.trakt.TraktPlaybackRepository
import com.hanan_bhatti.cobalt.ui.components.common.FloatingScrollPill
import com.hanan_bhatti.cobalt.ui.components.common.LocalCobaltBlurSettings
import com.hanan_bhatti.cobalt.ui.components.media.MediaHubFilterBottomSheet
import com.hanan_bhatti.cobalt.ui.components.common.cobaltHazeEffect
import com.hanan_bhatti.cobalt.ui.components.common.kineticScrollCard
import com.hanan_bhatti.cobalt.ui.components.common.rememberKineticLazyGridScrollState
import com.hanan_bhatti.cobalt.ui.components.common.rememberKineticListScrollState
import com.hanan_bhatti.cobalt.ui.components.common.rememberLazyGridScrollAdapter
import com.hanan_bhatti.cobalt.ui.components.common.rememberLazyListScrollAdapter
import com.hanan_bhatti.cobalt.ui.theme.CategoryAudio
import com.hanan_bhatti.cobalt.ui.theme.CategoryCode
import com.hanan_bhatti.cobalt.ui.theme.CategoryLink
import com.hanan_bhatti.cobalt.ui.theme.CategoryMedia
import com.hanan_bhatti.cobalt.ui.theme.CategoryVideo
import com.hanan_bhatti.cobalt.ui.theme.MediaPillOverlayBg
import com.hanan_bhatti.cobalt.ui.theme.MediaPillOverlayBorder
import com.hanan_bhatti.cobalt.ui.theme.MediaPillOverlayFg
import com.hanan_bhatti.cobalt.ui.theme.StarGold
import com.hanan_bhatti.cobalt.ui.viewmodel.CobaltViewModel
import com.hanan_bhatti.cobalt.core.performance.DevicePerformance
import com.hanan_bhatti.cobalt.ui.components.common.CobaltBlurSurfaceRole
import com.hanan_bhatti.cobalt.ui.components.common.cobaltBlurSurface
import com.hanan_bhatti.cobalt.ui.components.common.cobaltBlurSurfaceColor
import com.hanan_bhatti.cobalt.ui.components.common.cobaltHazeSource
import com.hanan_bhatti.cobalt.ui.components.common.rememberCobaltBlurEnabled
import dev.chrisbanes.haze.HazeState
import kotlin.math.roundToInt
import com.hanan_bhatti.cobalt.ui.components.common.ExpressiveEmptyStateBadge
import com.hanan_bhatti.cobalt.ui.components.media.MediaHubFullWidthCard
import com.hanan_bhatti.cobalt.ui.components.common.ScrollIndicatorFormatter
import com.hanan_bhatti.cobalt.ui.components.media.MediaItemCard
import com.hanan_bhatti.cobalt.ui.components.settings.rememberSystemAnimationsEnabled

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
        val filtered = allMediaItems.filter { item ->
            val matchesStatus = when (selectedStatus) {
                "All" -> true
                "Completed" -> item.watchStatus.equals("Completed", ignoreCase = true) || item.watchStatus.equals("Watched", ignoreCase = true)
                else -> item.watchStatus.equals(selectedStatus, ignoreCase = true)
            }
            if (!matchesStatus) return@filter false
            val matchesType = when (selectedType) {
                "All Types" -> true
                "Movies" -> item.mediaType.equals("movie", ignoreCase = true)
                "TV shows" -> {
                    val t = item.mediaType
                    t.equals("tv", ignoreCase = true) || t.equals("tv show", ignoreCase = true) || t.equals("tv_show", ignoreCase = true)
                }
                "Anime" -> item.mediaType.equals("anime", ignoreCase = true)
                "Manga" -> item.mediaType.equals("manga", ignoreCase = true)
                else -> true
            }
            if (!matchesType) return@filter false
            selectedGenre == "All Genres" || item.genres.contains(selectedGenre)
        }
        when (selectedSort) {
            "Rating" -> filtered.sortedByDescending { it.rating ?: 0.0 }
            "Newest" -> filtered.sortedByDescending { it.timestamp }
            "Year" -> filtered.sortedByDescending { it.releaseYear ?: "" }
            "Title A-Z" -> filtered.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })
            else -> filtered
        }
    }

    val hasActiveFilters = selectedStatus != "All" ||
        selectedType != "All Types" ||
        selectedGenre != "All Genres" ||
        selectedSort != "Default"

    val fabColor = cobaltBlurSurfaceColor(CobaltBlurSurfaceRole.CHROME)
    val blurSettings = LocalCobaltBlurSettings.current
    val useBlur = rememberCobaltBlurEnabled(blurSettings) && !forceDisableBlur
    var isFastScrubbing by remember { mutableStateOf(false) }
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
                .cobaltHazeSource(state = hazeState, enabled = useBlur && !isFastScrubbing)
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
                    IconButton(onClick = { showFilterSheet = true }, modifier = Modifier.testTag("media_filters")) {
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
    val mediaScope = rememberCoroutineScope()
    val mediaLockState by viewModel.lockState.collectAsState()
    val mediaBioEnabled by viewModel.biometricUnlockEnabled.collectAsState()
    val mediaDisableBioWithDecoy by viewModel.disableBiometricWhenDecoy.collectAsState()
    var pendingMediaUnlock by remember { mutableStateOf<(() -> Unit)?>(null) }
    val handleMediaClick: (SavedItem) -> Unit = { item ->
        val launchDetail = {
            onMediaClick(item)
            mediaScope.launch {
                if (isListView) {
                    com.hanan_bhatti.cobalt.ui.components.common.snapItemIntoSafeViewport(listState, item.id)
                } else {
                    com.hanan_bhatti.cobalt.ui.components.common.snapItemIntoSafeViewport(gridState, item.id)
                }
            }
            Unit
        }
        if (viewModel.isItemCurrentlyLocked(item)) {
            pendingMediaUnlock = launchDetail
        } else {
            launchDetail()
        }
    }
    pendingMediaUnlock?.let { _ ->
        val allowBio = mediaBioEnabled && !(mediaLockState.isDecoyConfigured && mediaDisableBioWithDecoy)
        com.hanan_bhatti.cobalt.ui.components.security.VaultUnlockDialog(
            viewModel = viewModel,
            biometricAllowed = allowBio,
            onDismiss = { pendingMediaUnlock = null },
            onUnlocked = {
                val action = pendingMediaUnlock
                pendingMediaUnlock = null
                action?.invoke()
            },
        )
    }
    MediaHubContent(
                viewModel = viewModel,
                mediaItems = mediaItems,
                hasActiveFilters = hasActiveFilters,
                isListView = isListView,
                useBlur = useBlur,
                blurRadiusDp = blurRadius,
                onMediaClick = handleMediaClick,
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
            onScrubStateChange = { isFastScrubbing = it },
            scrollIndicatorLabel = { fraction ->
                com.hanan_bhatti.cobalt.ui.components.common.ScrollIndicatorFormatter.labelForMediaHub(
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
                containerColor = if (useBlur) Color.Transparent else fabColor,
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
    val traktSyncStatus by com.hanan_bhatti.cobalt.data.remote.trakt.TraktSyncEngine.syncStatus.collectAsState()
    val isTraktSyncing = traktSyncStatus is com.hanan_bhatti.cobalt.data.remote.trakt.TraktSyncStatus.Syncing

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
                    val msg = (traktSyncStatus as? com.hanan_bhatti.cobalt.data.remote.trakt.TraktSyncStatus.Syncing)?.message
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
                    com.hanan_bhatti.cobalt.ui.components.common.ExpressiveEmptyStateBadge(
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
                    val kineticListState = rememberKineticListScrollState(listState, animationsEnabled)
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
                        modifier = Modifier.fillMaxSize().testTag("media_feed"),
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
                                (if (!item.backdropUrl.isNullOrBlank() || item.getBestImagePath() != null) 2 else 0) or
                                    (if (item.showProgress != null) 1 else 0)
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
                    val kineticGridState = rememberKineticLazyGridScrollState(gridState, animationsEnabled)
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Adaptive(minSize = 150.dp),
                        modifier = Modifier.fillMaxSize().testTag("media_feed"),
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

