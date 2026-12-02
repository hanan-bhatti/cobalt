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

import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.activity.compose.BackHandler
import android.content.Intent
import androidx.compose.ui.platform.LocalContext
import com.example.util.displayTitle
import com.example.utils.DevicePerformance
import com.example.ui.components.FloatingScrollPill
import com.example.ui.components.HomeFilterBottomSheet
import com.example.ui.components.kineticScrollCard
import com.example.ui.components.rememberKineticGridScrollState
import com.example.ui.components.rememberKineticListScrollState
import com.example.ui.components.rememberLazyListScrollAdapter
import com.example.ui.components.rememberLazyStaggeredGridScrollAdapter
import com.example.ui.components.cobaltHazeSource
import com.example.ui.components.rememberCobaltBlurEnabled
import dev.chrisbanes.haze.HazeState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.animation.*
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.animation.core.*
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import com.example.data.repository.SettingsRepository
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import com.example.ui.components.bounceClick
import com.example.ui.components.InlineNewFolderCreator
import androidx.compose.ui.res.painterResource
import com.example.R
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.geometry.Offset
import coil3.compose.AsyncImage
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.example.data.model.SavedItem
import com.example.data.model.SavedItemType
import com.example.data.model.getBestImagePath
import com.example.ui.components.CobaltWelcomeIllustration
import com.example.ui.components.HowToCaptureBottomSheet
import com.example.ui.viewmodel.CobaltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.Canvas
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Deterministic resolution for all Home screen empty and content states.
 */
enum class HomeEmptyState {
    LOADING,
    CONTENT,
    SEARCH_EMPTY,
    FILTER_EMPTY,
    RETURNING_EMPTY,
    FIRST_TIME_WELCOME
}

fun resolveHomeEmptyState(
    isLoading: Boolean,
    itemCount: Int,
    totalArchiveCount: Int,
    searchQuery: String,
    hasDismissedOnboarding: Boolean
): HomeEmptyState {
    if (isLoading) return HomeEmptyState.LOADING
    if (itemCount > 0) return HomeEmptyState.CONTENT
    if (searchQuery.isNotBlank()) return HomeEmptyState.SEARCH_EMPTY
    if (totalArchiveCount > 0) return HomeEmptyState.FILTER_EMPTY
    if (hasDismissedOnboarding) return HomeEmptyState.RETURNING_EMPTY
    return HomeEmptyState.FIRST_TIME_WELCOME
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class, ExperimentalFoundationApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HomeScreen(
    onNavigateToSearch: () -> Unit,
    viewModel: CobaltViewModel,
    onNavigateToProfile: () -> Unit,
    onNavigateToMediaHub: () -> Unit = {},
    hazeState: HazeState = remember { HazeState() },
    modifier: Modifier = Modifier,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    onItemClick: ((SavedItem) -> Unit)? = null
) {
    val handleItemClick: (SavedItem) -> Unit = { clickedItem ->
        if (onItemClick != null) {
            onItemClick(clickedItem)
        } else {
            viewModel.showDetailItem(clickedItem)
        }
    }

    val items by viewModel.filteredItems.collectAsState()
    val allItems by viewModel.allItems.collectAsState()
    val isInitialLoading by viewModel.isInitialLoading.collectAsState()
    val isSaving by viewModel.isSaving.collectAsState()
    val customFolders by viewModel.customFolders.collectAsState()
    val customFolderEntities by viewModel.customFolderEntities.collectAsState()
    val isFolderRankingEnabled by viewModel.isFolderRankingEnabled.collectAsState()
    val folderColorsMap = remember(customFolderEntities) {
        customFolderEntities.associate { it.name to (it.colorHex ?: "") }
    }
    val selectedFolder by viewModel.selectedFolder.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val isSelectionMode by viewModel.isSelectionMode.collectAsState()
    val selectedItemIds by viewModel.selectedItemIds.collectAsState()
    val hasDismissedOnboarding by viewModel.hasDismissedOnboarding.collectAsState()
    val emptyState = resolveHomeEmptyState(
        isLoading = isInitialLoading,
        itemCount = items.size,
        totalArchiveCount = allItems.size,
        searchQuery = searchQuery,
        hasDismissedOnboarding = hasDismissedOnboarding
    )
    val themeMode by viewModel.settingsRepository.themeMode.collectAsState()
    val isDark = when (themeMode) {
        "Dark" -> true
        "Light" -> false
        else -> isSystemInDarkTheme()
    }

    var showBulkTagDialog by remember { mutableStateOf(false) }
    var showAddFolderDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    val isListView by viewModel.settingsRepository.isListView.collectAsState()
    val archiveCardStyle by viewModel.archiveCardStyle.collectAsState()
    var itemToManageFolders by remember { mutableStateOf<SavedItem?>(null) }
    var isFabExpanded by remember { mutableStateOf(false) }
    val isRecentCapturesExpanded by viewModel.isRecentCapturesExpanded.collectAsState()

    val context = LocalContext.current
    val speechRecognizerLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            val data = result.data
            val matches = data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)
            val recognizedText = matches?.firstOrNull()
            if (!recognizedText.isNullOrBlank()) {
                viewModel.startManualCapture(SavedItemType.AUDIO)
                viewModel.updateActiveCaptureItem { item ->
                    item.copy(
                        title = context.getString(R.string.global_expanding_fab_voice_memo),
                        content = context.getString(R.string.capture_recognized_transcription, recognizedText)
                    )
                }
                viewModel.saveActiveItem()
            }
        }
    }
    val focusManager = LocalFocusManager.current
    val prefs = remember { context.getSharedPreferences("draft_prefs", android.content.Context.MODE_PRIVATE) }
    var showSearchPageOverlay by remember { mutableStateOf(false) }

    var isPullSearchActive by rememberSaveable { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()
    var pullOffset by remember { mutableFloatStateOf(0f) }
    var pullSettleJob by remember { mutableStateOf<Job?>(null) }
    var pullReleaseVelocity by remember { mutableFloatStateOf(0f) }
    val searchAnimationsEnabled = rememberSystemAnimationsEnabled()
    val latestSearchAnimationsEnabled by rememberUpdatedState(searchAnimationsEnabled)
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val hapticFeedback = LocalHapticFeedback.current
    val density = LocalDensity.current
    val pullThreshold = with(density) { 58.dp.toPx() }
    val maxPullOffset = with(density) { 108.dp.toPx() }
    val searchSpace = 64.dp
    val searchSpacePx = with(density) { searchSpace.toPx() }
    var hasTriggeredThresholdHaptic by remember { mutableStateOf(false) }
    val searchVisible by remember { derivedStateOf { isPullSearchActive || pullOffset > 0f } }
    val searchReady by remember(pullThreshold) { derivedStateOf { pullOffset >= pullThreshold } }

    fun settlePull(target: Float, velocity: Float = 0f) {
        pullSettleJob?.cancel()
        if (!latestSearchAnimationsEnabled) {
            pullOffset = target
            return
        }
        val spec = if (target > 0f) {
            spring<Float>(dampingRatio = 0.76f, stiffness = 420f)
        } else {
            spring<Float>(dampingRatio = 0.86f, stiffness = 460f)
        }
        pullSettleJob = coroutineScope.launch {
            animate(
                initialValue = pullOffset,
                targetValue = target,
                initialVelocity = velocity,
                animationSpec = spec
            ) { value, _ -> pullOffset = value.coerceIn(0f, maxPullOffset) }
            pullOffset = target
        }
    }

    LaunchedEffect(isPullSearchActive, searchAnimationsEnabled) {
        settlePull(if (isPullSearchActive) searchSpacePx else 0f, pullReleaseVelocity)
        pullReleaseVelocity = 0f
        if (isPullSearchActive) {
            delay(if (searchAnimationsEnabled) 90L else 0L)
            try {
                focusRequester.requestFocus()
                keyboardController?.show()
            } catch (_: Exception) {}
        }
    }

    BackHandler(enabled = isPullSearchActive || showSearchPageOverlay || isSelectionMode || isFabExpanded) {
        if (isPullSearchActive) {
            isPullSearchActive = false
            viewModel.setSearchQuery("")
            keyboardController?.hide()
            focusManager.clearFocus()
        } else if (showSearchPageOverlay) {
            showSearchPageOverlay = false
        } else if (isSelectionMode) {
            viewModel.clearSelection()
        } else if (isFabExpanded) {
            isFabExpanded = false
        }
    }

    var itemToDelete by remember { mutableStateOf<SavedItem?>(null) }
    var showBulkDeleteConfirm by remember { mutableStateOf(false) }
    var showReleaseNotesSheet by remember { mutableStateOf(false) }
    var showFilterSheet by remember { mutableStateOf(false) }
    var showHowToCaptureSheet by remember { mutableStateOf(false) }
    val homeSortOrder by viewModel.homeSortOrder.collectAsState()

    LaunchedEffect(allItems.isNotEmpty()) {
        if (allItems.isNotEmpty() && !hasDismissedOnboarding) {
            viewModel.dismissOnboarding()
        }
    }

    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val gridState = rememberLazyStaggeredGridState()
    // Sibling HazeState scoped strictly to the Home scroll container so FloatingScrollPill
    // sits outside the hazeSource subtree (Haze ignores ancestor sources inside the same hierarchy).
    val pillHazeState = hazeState
    val floatingScrollbarEnabled by viewModel.floatingScrollbarEnabled.collectAsState()
    val floatingScrollbarHome by viewModel.floatingScrollbarHome.collectAsState()
    val forceDisableBlur by viewModel.forceDisableBlur.collectAsState()
    val blurRadius by viewModel.blurRadius.collectAsState()
    val blurOpacity by viewModel.blurOpacity.collectAsState()
    val useBlur = rememberCobaltBlurEnabled() && !forceDisableBlur

    DisposableEffect(listState, gridState, isListView) {
        TransitionCoordinator.homeVisibleItemIdsProvider = {
            if (isListView) {
                val layout = listState.layoutInfo
                val vStart = layout.viewportStartOffset
                val vEnd = layout.viewportEndOffset
                layout.visibleItemsInfo.mapNotNull { info ->
                    if (info.offset >= vStart && (info.offset + info.size) <= vEnd) info.key as? String else null
                }.toSet()
            } else {
                val layout = gridState.layoutInfo
                val vStart = layout.viewportStartOffset
                val vEnd = layout.viewportEndOffset
                layout.visibleItemsInfo.mapNotNull { info ->
                    if (info.offset.y >= vStart && (info.offset.y + info.size.height) <= vEnd) info.key as? String else null
                }.toSet()
            }
        }
        onDispose {
            TransitionCoordinator.homeVisibleItemIdsProvider = null
        }
    }

    LaunchedEffect(listState, gridState, isListView, items, isRecentCapturesExpanded, selectedFolder, searchQuery) {
        TransitionCoordinator.requestScrollHalfVisibleHomeItem = {
            if (isListView) {
                val layout = listState.layoutInfo
                val vStart = layout.viewportStartOffset
                val vEnd = layout.viewportEndOffset
                val partiallyClippedMedia = layout.visibleItemsInfo.firstOrNull { info ->
                    val headerCount = if (!isRecentCapturesExpanded && selectedFolder == "All" && searchQuery.isEmpty()) 1 else 0
                    val item = items.getOrNull(info.index - headerCount)
                    if (item?.type == SavedItemType.MEDIA) {
                        val top = info.offset
                        val bottom = info.offset + info.size
                        top < vStart && bottom > vStart
                    } else false
                }
                if (partiallyClippedMedia != null) {
                    coroutineScope.launch {
                        listState.animateScrollToItem(partiallyClippedMedia.index, scrollOffset = 0)
                    }
                }
            }
        }
    }

    val isScrolledToTop by remember(isListView, listState, gridState, emptyState) {
        derivedStateOf {
            if (emptyState != HomeEmptyState.CONTENT) {
                true
            } else if (isListView) {
                listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
            } else {
                gridState.firstVisibleItemIndex == 0 && gridState.firstVisibleItemScrollOffset == 0
            }
        }
    }

    val canStartPull by rememberUpdatedState(isScrolledToTop && !isPullSearchActive && !isSelectionMode)
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    val pullToSearchConnection = remember(pullThreshold, maxPullOffset) {
        object : NestedScrollConnection {
            fun dragDamping(): Float {
                val fraction = (pullOffset / maxPullOffset).coerceIn(0f, 1f)
                return 0.56f * (1f - fraction * 0.68f)
            }

            fun track(delta: Float) {
                // Pointer updates are synchronous. Only release uses a coroutine/spring.
                pullSettleJob?.cancel()
                pullOffset = (pullOffset + delta).coerceIn(0f, maxPullOffset)
                if (pullOffset >= pullThreshold && !hasTriggeredThresholdHaptic) {
                    hasTriggeredThresholdHaptic = true
                    com.example.util.HapticManager.performSwipeTick(context, hapticFeedback)
                } else if (pullOffset < pullThreshold * 0.8f) {
                    hasTriggeredThresholdHaptic = false
                }
            }

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput || isPullSearchActive || isSelectionMode) return Offset.Zero
                if (pullOffset > 0f) {
                    if (available.y < 0f) {
                        val consumed = available.y.coerceAtLeast(-pullOffset)
                        track(consumed)
                        return Offset(0f, consumed)
                    }
                    if (available.y > 0f) {
                        track(available.y * dragDamping())
                        return Offset(0f, available.y)
                    }
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (available.y > 0f && source == NestedScrollSource.UserInput && canStartPull) {
                    track(available.y * dragDamping())
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (isPullSearchActive || pullOffset <= 0f) return Velocity.Zero
                val velocity = (available.y * dragDamping()).coerceIn(-maxPullOffset * 8f, maxPullOffset * 8f)
                hasTriggeredThresholdHaptic = false
                if (pullOffset >= pullThreshold) {
                    pullReleaseVelocity = velocity
                    isPullSearchActive = true
                } else {
                    settlePull(0f, velocity)
                }
                // A search/cancel gesture must not also fling the archive or the app bar.
                return Velocity(0f, available.y)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(pullToSearchConnection)
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            if (isSelectionMode) {
                TopAppBar(
                    title = {
                        Text(
                            text = stringResource(R.string.home_selected_count, selectedItemIds.size),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = { viewModel.clearSelection() },
                            modifier = Modifier.testTag("clear_selection_button")
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_custom_close),
                                contentDescription = stringResource(R.string.home_screen_a11y_clear_selection),
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    },
                    actions = {
                        val isAllSelected = items.isNotEmpty() && items.all { it.id in selectedItemIds }
                        IconButton(
                            onClick = {
                                if (isAllSelected) {
                                    viewModel.clearSelection()
                                } else {
                                    viewModel.selectAll(items.map { it.id })
                                }
                            },
                            modifier = Modifier.testTag("select_all_button")
                        ) {
                            Icon(
                                painter = painterResource(
                                    id = if (isAllSelected) R.drawable.ic_custom_select_all_bold else R.drawable.ic_custom_select_all
                                ),
                                contentDescription = if (isAllSelected) context.getString(R.string.home_copy_deselect_all) else context.getString(R.string.home_copy_select_all),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = { showBulkTagDialog = true },
                            modifier = Modifier.testTag("bulk_tag_button")
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_custom_folder),
                                contentDescription = stringResource(R.string.home_screen_a11y_bulk_tag_folders),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = { showBulkDeleteConfirm = true },
                            modifier = Modifier.testTag("bulk_delete_button")
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_custom_delete),
                                contentDescription = stringResource(R.string.home_screen_a11y_bulk_delete_selected),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                )
            } else {
                TopAppBar(
                    title = {
                        Column {
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.home_screen_cobalt),
                                    style = MaterialTheme.typography.displayMedium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                com.example.ui.components.AppVersionBadge(
                                    onClick = { showReleaseNotesSheet = true },
                                    horizontalPadding = 0.dp,
                                    verticalPadding = 0.dp,
                                    isFrameless = true,
                                    modifier = Modifier.padding(top = 2.dp, start = 2.dp).testTag("topbar_version_badge")
                                )
                            }
                            Text(
                                text = if (selectedFolder != "All") stringResource(R.string.home_folder_item_total, items.size, selectedFolder) else pluralStringResource(R.plurals.home_capture_total, items.size, items.size),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                    },
                    actions = {
                        val hasActiveFilters = selectedFolder != "All" || homeSortOrder != "Newest"
                        IconButton(
                            onClick = { showFilterSheet = true },
                            modifier = Modifier.testTag("home_filter_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_custom_filter),
                                    contentDescription = stringResource(R.string.home_screen_a11y_filter_and_sort),
                                    tint = if (hasActiveFilters) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground
                                )
                                if (hasActiveFilters) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .align(Alignment.TopEnd)
                                            .background(MaterialTheme.colorScheme.primary, androidx.compose.foundation.shape.CircleShape)
                                    )
                                }
                            }
                        }
                        IconButton(
                            onClick = { viewModel.settingsRepository.setIsListView(!isListView) },
                            modifier = Modifier.testTag("toggle_view_button")
                        ) {
                            Icon(
                                painter = painterResource(id = if (isListView) R.drawable.ic_custom_grid else R.drawable.ic_custom_list),
                                contentDescription = if (isListView) context.getString(R.string.home_copy_switch_to_grid_view) else context.getString(R.string.home_copy_switch_to_list_view),
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    ),
                    scrollBehavior = if (isPullSearchActive) null else scrollBehavior
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()) {
            Box(modifier = Modifier.fillMaxSize().clipToBounds()) {
                if (searchVisible) {
                    HomePullSearchBar(
                        revealFraction = { pullOffset / searchSpacePx },
                        thresholdFraction = pullThreshold / searchSpacePx,
                        ready = searchReady,
                        active = isPullSearchActive,
                        query = searchQuery,
                        focusRequester = focusRequester,
                        animationsEnabled = searchAnimationsEnabled,
                        onQueryChange = viewModel::setSearchQuery,
                        onSubmit = { keyboardController?.hide() },
                        onClose = {
                            isPullSearchActive = false
                            viewModel.setSearchQuery("")
                            keyboardController?.hide()
                            focusManager.clearFocus()
                        },
                        modifier = Modifier.zIndex(1f)
                    )
                }

            // Dragging translates a stable viewport; only an opened editor reserves layout space.
            val searchInset = if (isPullSearchActive) searchSpace else 0.dp
            val searchInsetPx = with(density) { searchInset.toPx() }
            Column(
                modifier = Modifier.fillMaxSize().padding(top = searchInset)
                    .graphicsLayer { translationY = pullOffset - searchInsetPx }
            ) {

            // Recent Captures Redesign (Compact, space-saving, and collapsible)
            if (items.isNotEmpty() && selectedFolder == "All" && searchQuery.isEmpty()) {
                if (isRecentCapturesExpanded) HomeRecentCapturesHeader(true) {
                    viewModel.setRecentCapturesExpanded(false)
                }

                AnimatedVisibility(
                    visible = isRecentCapturesExpanded,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    val recentItems = remember(items) { items.sortedByDescending { it.timestamp }.take(5) }
                    Column {
                        LazyRow(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(recentItems, key = { it.id + "_recent" }) { item ->
                                RecentCaptureMicroCard(
                                    item = item,
                                    onClick = { handleItemClick(item) }
                                )
                            }
                        }

                    }
                }
            }

            // Items Grid list or Empty States
            when (emptyState) {
                HomeEmptyState.LOADING -> {
                    Spacer(modifier = Modifier.weight(1f))
                }
                HomeEmptyState.SEARCH_EMPTY -> {
                    // State D: User searches and no items match
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 32.dp, vertical = 24.dp)
                                .padding(bottom = 48.dp)
                        ) {
                            com.example.ui.components.ExpressiveEmptyStateBadge(
                                iconRes = R.drawable.ic_custom_search,
                                polygon = MaterialShapes.SoftBurst,
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = stringResource(R.string.home_screen_no_matching_items),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onBackground,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.home_screen_try_a_different_search),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(20.dp))
                            TextButton(
                                onClick = { viewModel.setSearchQuery("") }
                            ) {
                                Text(
                                    text = stringResource(R.string.home_screen_clear_search),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
                HomeEmptyState.FILTER_EMPTY -> {
                    // State C: User has saved items, but current category/filter has no results
                    val filterCategory = when (selectedFolder) {
                        "Videos" -> Triple(context.getString(R.string.home_copy_no_videos_found), context.getString(R.string.home_copy_there_are_no_saved_videos_matching_this_view), R.drawable.ic_custom_video)
                        "Images" -> Triple(context.getString(R.string.home_copy_no_images_found), context.getString(R.string.home_copy_there_are_no_saved_images_matching_this_view), R.drawable.ic_custom_image)
                        "Links" -> Triple(context.getString(R.string.home_copy_no_links_found), context.getString(R.string.home_copy_there_are_no_saved_links_matching_this_view), R.drawable.ic_custom_link)
                        "Notes" -> Triple(context.getString(R.string.home_copy_no_notes_found), context.getString(R.string.home_copy_there_are_no_saved_notes_matching_this_view), R.drawable.ic_custom_text)
                        "Audio" -> Triple(context.getString(R.string.home_copy_no_audio_found), context.getString(R.string.home_copy_there_are_no_saved_audio_clips_matching_this), R.drawable.ic_custom_voice)
                        "Code" -> Triple(context.getString(R.string.home_copy_no_code_found), context.getString(R.string.home_copy_there_are_no_saved_code_snippets_matching_this), R.drawable.ic_custom_code)
                        "Archive" -> Triple(context.getString(R.string.home_copy_archive_is_empty), context.getString(R.string.home_copy_there_are_no_archived_items_matching_this_view), R.drawable.ic_custom_archive)
                        else -> Triple(context.getString(R.string.home_copy_empty_folder, selectedFolder), context.getString(R.string.home_copy_there_are_no_saved_items_matching_this_view), R.drawable.ic_custom_folder)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 32.dp, vertical = 24.dp)
                                .padding(bottom = 48.dp)
                        ) {
                            com.example.ui.components.ExpressiveEmptyStateBadge(
                                iconRes = filterCategory.third,
                                polygon = MaterialShapes.Cookie9Sided,
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = filterCategory.first,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onBackground,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = filterCategory.second,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(20.dp))
                            FilledTonalButton(
                                onClick = { viewModel.resetHomeFilters() },
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                )
                            ) {
                                Text(
                                    text = stringResource(R.string.home_screen_clear_filter),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
                HomeEmptyState.RETURNING_EMPTY -> {
                    // State B: Returning user with an entirely empty archive
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp)
                                .padding(bottom = 48.dp)
                        ) {
                            com.example.ui.components.ExpressiveEmptyStateBadge(
                                iconRes = R.drawable.ic_cobalt_logo,
                                polygon = MaterialShapes.Clover4Leaf,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                                badgeSize = 76.dp,
                                iconSize = 32.dp,
                            )

                            Spacer(modifier = Modifier.height(16.dp))

                            Text(
                                text = stringResource(R.string.home_screen_nothing_saved_yet),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text = stringResource(R.string.home_screen_your_saved_items_will_appear_here),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(24.dp))

                            Button(
                                onClick = { viewModel.openQuickNote() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp),
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                )
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_custom_plus),
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(R.string.home_screen_add_something),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
                HomeEmptyState.FIRST_TIME_WELCOME -> {
                    // State A: First-time user with an entirely empty archive
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        contentAlignment = BiasAlignment(0f, -0.20f)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp)
                                .padding(bottom = 36.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            CobaltWelcomeIllustration()

                            Spacer(modifier = Modifier.height(22.dp))

                            Text(
                                text = stringResource(R.string.home_screen_welcome_to_cobalt),
                                style = MaterialTheme.typography.headlineLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onBackground,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            Text(
                                text = stringResource(R.string.home_screen_save_links_notes_images_code_and_anything_worth_keeping),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )

                            Spacer(modifier = Modifier.height(28.dp))

                            // Primary action button: "+ Add your first item"
                            Button(
                                onClick = {
                                    viewModel.openQuickNote()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp),
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                )
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_custom_plus),
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(R.string.home_screen_add_your_first_item),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            // Secondary action button: Share icon + "How to capture"
                            FilledTonalButton(
                                onClick = { showHowToCaptureSheet = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp),
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                )
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_custom_share),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(R.string.home_screen_how_to_capture),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
                HomeEmptyState.CONTENT -> {
                    CompositionLocalProvider(LocalArchiveCardStyle provides archiveCardStyle) {
                        val isEditorialStyle = archiveCardStyle != SettingsRepository.CARD_STYLE_CLASSIC
                        val showEditorialDayHeaders = isEditorialStyle &&
                            searchQuery.isBlank() &&
                            (homeSortOrder == "Newest" || homeSortOrder == "Oldest" || homeSortOrder.isBlank())
                        // Lazy content can be measured after the flow emits a newer list.
                        val feedItems = items
                        val dayKeys = remember(feedItems, showEditorialDayHeaders) {
                            if (!showEditorialDayHeaders) emptyList() else feedItems.map { editorialDayKey(it.timestamp) }
                        }
                        val dayLabels = remember(feedItems, showEditorialDayHeaders) {
                            if (!showEditorialDayHeaders) emptyList() else feedItems.map { formatEditorialDayHeader(it.timestamp) }
                        }
                        val kineticListState = rememberKineticListScrollState(listState, searchAnimationsEnabled)
                        val kineticGridState = rememberKineticGridScrollState(gridState, searchAnimationsEnabled)
                        AnimatedContent(
                            targetState = isListView,
                            transitionSpec = {
                                (fadeIn(animationSpec = tween(350, easing = FastOutSlowInEasing)) +
                                        scaleIn(initialScale = 0.92f, animationSpec = tween(350, easing = FastOutSlowInEasing)))
                                    .togetherWith(fadeOut(animationSpec = tween(280, easing = FastOutSlowInEasing)) +
                                            scaleOut(targetScale = 1.05f, animationSpec = tween(280, easing = FastOutSlowInEasing)))
                            },
                            label = "content_view_toggle",
                            modifier = Modifier.weight(1f).fillMaxWidth()
                        ) { targetIsList ->
                            if (targetIsList) {
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(MaterialTheme.colorScheme.background)
                                        .cobaltHazeSource(state = pillHazeState, enabled = useBlur),
                                    contentPadding = if (isEditorialStyle) {
                                        PaddingValues(top = 4.dp, bottom = 100.dp)
                                    } else {
                                        PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 100.dp)
                                    },
                                    verticalArrangement = Arrangement.spacedBy(if (isEditorialStyle) 0.dp else 10.dp)
                                ) {
                                    if (!isRecentCapturesExpanded && selectedFolder == "All" && searchQuery.isEmpty()) {
                                        item(key = "recent_captures_header") {
                                            HomeRecentCapturesHeader(false) { viewModel.setRecentCapturesExpanded(true) }
                                        }
                                    }
                                    itemsIndexed(
                                        items = feedItems,
                                        key = { _, item -> item.id },
                                        contentType = { _, item -> "${item.type.name}_${!item.thumbnailPath.isNullOrBlank() || !item.extractedText.isNullOrBlank()}_${item.isUnavailable}" }
                                    ) { index, item ->
                                        val prevDayKey = if (showEditorialDayHeaders && index > 0) dayKeys[index - 1] else null
                                        val currDayKey = if (showEditorialDayHeaders) dayKeys[index] else null
                                        val nextDayKey = if (showEditorialDayHeaders && index < feedItems.lastIndex) dayKeys[index + 1] else null
                                        val isNewDaySection = showEditorialDayHeaders && currDayKey != prevDayKey
                                        val isLastInDaySection = if (showEditorialDayHeaders) {
                                            currDayKey != nextDayKey
                                        } else {
                                            index == feedItems.lastIndex
                                        }

                                        Column(
                                            modifier = Modifier
                                                .kineticScrollCard(
                                                    key = item.id,
                                                    kineticState = kineticListState,
                                                    lane = 0,
                                                    animationsEnabled = searchAnimationsEnabled
                                                )
                                                .animateItem(fadeInSpec = null, fadeOutSpec = null)
                                        ) {
                                            if (isNewDaySection) {
                                                EditorialDaySectionHeader(
                                                    label = dayLabels[index],
                                                    isFirstSection = index == 0
                                                )
                                            }
                                            SwipeToDismissWrapper(
                                                item = item,
                                                enable = !isSelectionMode,
                                                isDark = isDark,
                                                backgroundShape = if (isEditorialStyle) RectangleShape else RoundedCornerShape(20.dp),
                                                onDismissToDelete = {
                                                    itemToDelete = item
                                                },
                                                onDismissToArchive = {
                                                    if (item.isArchived) {
                                                        viewModel.unarchiveItem(item)
                                                    } else {
                                                        viewModel.archiveItem(item)
                                                    }
                                                },
                                                content = {
                                                    ArchiveItemRow(
                                                        item = item,
                                                        onClick = {
                                                            if (isSelectionMode) {
                                                                viewModel.toggleSelection(item.id)
                                                            } else {
                                                                handleItemClick(item)
                                                            }
                                                        },
                                                        onDelete = {
                                                            itemToDelete = item
                                                        },
                                                        onManageFolders = { itemToManageFolders = item },
                                                        onArchive = {
                                                            if (item.isArchived) {
                                                                viewModel.unarchiveItem(item)
                                                            } else {
                                                                viewModel.archiveItem(item)
                                                            }
                                                        },
                                                        isSelected = selectedItemIds.contains(item.id),
                                                        isSelectionMode = isSelectionMode,
                                                        folderColors = folderColorsMap,
                                                        onLongClick = {
                                                            if (isSelectionMode) {
                                                                viewModel.toggleSelection(item.id)
                                                            } else {
                                                                viewModel.enterSelectionMode(item.id)
                                                            }
                                                        },
                                                        sharedTransitionScope = sharedTransitionScope,
                                                        animatedVisibilityScope = animatedVisibilityScope,
                                                        isAlternateRow = false,
                                                        showTopDivider = isEditorialStyle && !showEditorialDayHeaders && index == 0,
                                                        showBottomDivider = !isLastInDaySection,
                                                        showDateOnlyTime = showEditorialDayHeaders
                                                    )
                                                }
                                            )
                                        }
                                    }
                                }
                            } else {
                                LazyVerticalStaggeredGrid(
                                    columns = StaggeredGridCells.Fixed(2),
                                    state = gridState,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(MaterialTheme.colorScheme.background)
                                        .cobaltHazeSource(state = pillHazeState, enabled = useBlur),
                                    contentPadding = if (isEditorialStyle) {
                                        PaddingValues(top = 4.dp, bottom = 100.dp)
                                    } else {
                                        PaddingValues(start = 14.dp, top = 12.dp, end = 14.dp, bottom = 100.dp)
                                    },
                                    horizontalArrangement = Arrangement.spacedBy(if (isEditorialStyle) 0.dp else 10.dp),
                                    verticalItemSpacing = if (isEditorialStyle) 0.dp else 10.dp
                                ) {
                                    if (!isRecentCapturesExpanded && selectedFolder == "All" && searchQuery.isEmpty()) {
                                        item(key = "recent_captures_header", span = androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan.FullLine) {
                                            HomeRecentCapturesHeader(false) { viewModel.setRecentCapturesExpanded(true) }
                                        }
                                    }
                                    if (isEditorialStyle && !showEditorialDayHeaders && feedItems.isNotEmpty()) {
                                        item(key = "editorial_grid_top_rule", span = androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan.FullLine) {
                                            HorizontalDivider(
                                                thickness = 1.dp,
                                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)
                                            )
                                        }
                                    }
                                    feedItems.forEachIndexed { index, item ->
                                        val prevDayKey = if (showEditorialDayHeaders && index > 0) dayKeys[index - 1] else null
                                        val currDayKey = if (showEditorialDayHeaders) dayKeys[index] else null
                                        val isNewDaySection = showEditorialDayHeaders && currDayKey != prevDayKey

                                        if (isNewDaySection) {
                                            item(
                                                key = "grid_day_${currDayKey}_$index",
                                                span = androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan.FullLine
                                            ) {
                                                Column(modifier = Modifier.fillMaxWidth().animateItem()) {
                                                    EditorialDaySectionHeader(
                                                        label = dayLabels[index],
                                                        isFirstSection = index == 0
                                                    )
                                                    HorizontalDivider(
                                                        thickness = 1.dp,
                                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)
                                                    )
                                                }
                                            }
                                        }
                                        item(
                                            key = item.id,
                                            contentType = "${item.type.name}_${!item.thumbnailPath.isNullOrBlank()}_${item.isUnavailable}"
                                        ) {
                                            ArchiveItemCard(
                                                item = item,
                                                onClick = {
                                                    if (isSelectionMode) {
                                                        viewModel.toggleSelection(item.id)
                                                    } else {
                                                        handleItemClick(item)
                                                    }
                                                },
                                                onDelete = {
                                                    itemToDelete = item
                                                },
                                                onManageFolders = { itemToManageFolders = item },
                                                onArchive = {
                                                    if (item.isArchived) {
                                                        viewModel.unarchiveItem(item)
                                                    } else {
                                                        viewModel.archiveItem(item)
                                                    }
                                                },
                                                isSelected = selectedItemIds.contains(item.id),
                                                isSelectionMode = isSelectionMode,
                                                folderColors = folderColorsMap,
                                                onLongClick = {
                                                    if (isSelectionMode) {
                                                        viewModel.toggleSelection(item.id)
                                                    } else {
                                                        viewModel.enterSelectionMode(item.id)
                                                    }
                                                },
                                                sharedTransitionScope = sharedTransitionScope,
                                                animatedVisibilityScope = animatedVisibilityScope,
                                                showDateOnlyTime = showEditorialDayHeaders,
                                                modifier = Modifier
                                                    .kineticScrollCard(
                                                        key = item.id,
                                                        kineticState = kineticGridState,
                                                        lane = index % 2,
                                                        animationsEnabled = searchAnimationsEnabled
                                                    )
                                                    .animateItem(fadeInSpec = null, fadeOutSpec = null)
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
        }

        val homeScrollAdapter = if (isListView) {
            rememberLazyListScrollAdapter(listState)
        } else {
            rememberLazyStaggeredGridScrollAdapter(gridState)
        }

        FloatingScrollPill(
            adapter = homeScrollAdapter,
            localHazeState = pillHazeState,
            enabled = floatingScrollbarEnabled && floatingScrollbarHome,
            useBlur = useBlur,
            blurRadius = blurRadius,
            blurOpacity = blurOpacity,
            topPadding = 72.dp,
            bottomPadding = 96.dp,
            scrollIndicatorLabel = { fraction ->
                com.example.ui.components.ScrollIndicatorFormatter.labelForHome(
                    items = items,
                    sortOrder = homeSortOrder,
                    fraction = fraction
                )
            }
        )


    }
}
}

    // Add Custom Folder Dialog
    com.example.ui.components.FolderBottomSheet(
        isVisible = showAddFolderDialog,
        onDismiss = {
            showAddFolderDialog = false
            newFolderName = ""
        },
        initialFolder = null,
        onSave = { updatedFolder, _ ->
            val finalName = updatedFolder.name.trim()
            if (finalName.isNotEmpty()) {
                viewModel.createFolder(
                    name = finalName,
                    colorHex = updatedFolder.colorHex,
                    iconName = updatedFolder.iconName,
                    isPinned = updatedFolder.isPinned
                )
                showAddFolderDialog = false
                newFolderName = ""
            }
        },
        useBlur = false,
        hazeState = null,
        existingFolderNames = customFolders
    )

    // Delete Confirmation Dialog
    if (itemToDelete != null) {
        com.example.ui.components.ExpressiveConfirmationDialog(
            onDismissRequest = { itemToDelete = null },
            title = viewModel.deletionAction(),
            message = viewModel.deletionMessage(),
            confirmButtonText = viewModel.deletionAction(),
            onConfirm = {
                itemToDelete?.let {
                    viewModel.deleteSavedItem(it)
                }
                itemToDelete = null
            },
            dismissButtonText = stringResource(com.example.R.string.trash_cancel),
            isDestructive = true
        )
    }

    if (showBulkDeleteConfirm) {
        com.example.ui.components.ExpressiveConfirmationDialog(
            onDismissRequest = { showBulkDeleteConfirm = false },
            title = viewModel.deletionAction(),
            message = viewModel.deletionMessage(plural = true),
            confirmButtonText = viewModel.deletionAction(),
            onConfirm = {
                viewModel.deleteSelectedItems()
                showBulkDeleteConfirm = false
            },
            dismissButtonText = stringResource(com.example.R.string.trash_cancel),
            isDestructive = true
        )
    }

    // Manage Item Folders Dialog
    if (itemToManageFolders != null) {
        val item = itemToManageFolders!!
        val liveItem = items.find { it.id == item.id } ?: item

        com.example.ui.components.MoveToFolderDialog(
            title = stringResource(com.example.R.string.home_choose_folders),
            subtitle = stringResource(com.example.R.string.home_choose_folders_item, liveItem.displayTitle(context)),
            customFolders = customFolders,
            customFolderEntities = customFolderEntities,
            allItems = items,
            currentItem = liveItem,
            initialSelectedFolders = liveItem.folders.toSet(),
            isMultiSelect = true,
            rankingEnabled = isFolderRankingEnabled,
            onDismiss = { itemToManageFolders = null },
            onCreateFolder = { name, iconName ->
                viewModel.createFolder(name = name, iconName = iconName)
            },
            onConfirm = { selectedSet ->
                val added = selectedSet - liveItem.folders.toSet()
                val removed = liveItem.folders.toSet() - selectedSet
                for (folder in added) {
                    viewModel.toggleFolderAssignment(liveItem, folder)
                }
                for (folder in removed) {
                    viewModel.toggleFolderAssignment(liveItem, folder)
                }
                itemToManageFolders = null
            }
        )
    }

    // Bulk Tag / Category Assignment Dialog
    if (showBulkTagDialog) {
        com.example.ui.components.MoveToFolderDialog(
            title = stringResource(com.example.R.string.home_add_to_folder),
            subtitle = stringResource(com.example.R.string.home_add_to_folder_hint, selectedItemIds.size),
            customFolders = customFolders,
            customFolderEntities = customFolderEntities,
            allItems = items,
            initialSelectedFolders = emptySet(),
            isMultiSelect = false,
            rankingEnabled = isFolderRankingEnabled,
            onDismiss = { showBulkTagDialog = false },
            onCreateFolder = { name, iconName ->
                viewModel.createFolder(name = name, iconName = iconName)
            },
            onConfirm = { targetFolders ->
                targetFolders.firstOrNull()?.let { folder ->
                    viewModel.tagSelectedItems(folder)
                }
            }
        )
    }

    if (showReleaseNotesSheet) {
        com.example.ui.components.ReleaseNotesBottomSheet(
            onDismissRequest = { showReleaseNotesSheet = false },
            onNavigateToFullUpdates = {
                showReleaseNotesSheet = false
                onNavigateToProfile()
            }
        )
    }

    if (showFilterSheet) {
        HomeFilterBottomSheet(
            viewModel = viewModel,
            itemCount = items.size,
            onDismissRequest = { showFilterSheet = false }
        )
    }

    if (showHowToCaptureSheet) {
        HowToCaptureBottomSheet(
            onDismissRequest = { showHowToCaptureSheet = false },
            onGotIt = {
                viewModel.dismissOnboarding()
                showHowToCaptureSheet = false
            },
            onCreateNote = {
                viewModel.dismissOnboarding()
                showHowToCaptureSheet = false
                viewModel.openQuickNote()
            }
        )
    }
}
        // The FAB overlay has been moved to MainActivity via GlobalExpandingFab

@Composable
fun SwipeToDismissWrapper(
    item: SavedItem,
    onDismissToDelete: () -> Unit,
    onDismissToArchive: () -> Unit,
    modifier: Modifier = Modifier,
    enable: Boolean = true,
    isScrolling: Boolean = false,
    isDark: Boolean = isSystemInDarkTheme(),
    backgroundShape: Shape = RoundedCornerShape(20.dp),
    content: @Composable () -> Unit
) {
    val isArchived = remember(item.folders) { item.isArchived }
    var offsetPx by remember { mutableFloatStateOf(0f) }
    var cardWidthPx by remember { mutableFloatStateOf(1f) }
    var settleTrigger by remember { mutableIntStateOf(0) }
    val enableState = rememberUpdatedState(enable)
    val deleteState = rememberUpdatedState(onDismissToDelete)
    val archiveState = rememberUpdatedState(onDismissToArchive)

    LaunchedEffect(settleTrigger) {
        if (settleTrigger > 0 && offsetPx != 0f) {
            androidx.compose.animation.core.animate(
                initialValue = offsetPx,
                targetValue = 0f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
            ) { value, _ ->
                offsetPx = value
            }
            offsetPx = 0f
        }
    }

    // Calculate how far swipe has progressed (-1..1 range)
    val swipeProgress = if (cardWidthPx > 0f) (offsetPx / cardWidthPx).coerceIn(-1f, 1f) else 0f
    val absProgress = kotlin.math.abs(swipeProgress)
    val isPastThreshold = absProgress >= 0.5f

    Box(
        modifier = modifier.fillMaxWidth()
    ) {
        // Background layer — only visible while dragging
        if (absProgress > 0.02f) {
            val isArchiveDirection = offsetPx > 0f
            val bgColor by animateColorAsState(
                targetValue = if (isArchiveDirection) {
                    if (isPastThreshold) {
                        if (isDark) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.primary
                    } else {
                        if (isDark) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer
                    }
                } else {
                    if (isPastThreshold) {
                        if (isDark) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.error
                    } else {
                        if (isDark) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.errorContainer
                    }
                },
                animationSpec = tween(200),
                label = "swipe_bg"
            )
            val iconTint by animateColorAsState(
                targetValue = if (isArchiveDirection) {
                    if (isPastThreshold) {
                        if (isDark) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onPrimary
                    } else {
                        if (isDark) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer
                    }
                } else {
                    if (isPastThreshold) {
                        if (isDark) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onError
                    } else {
                        if (isDark) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onErrorContainer
                    }
                },
                animationSpec = tween(200),
                label = "swipe_tint"
            )
            val iconResId = if (isArchiveDirection) {
                if (isArchived) R.drawable.ic_custom_unarchive else R.drawable.ic_custom_archive
            } else {
                R.drawable.ic_custom_delete
            }
            val text = if (isArchiveDirection) {
                if (isArchived) "Restore" else "Archive"
            } else {
                "Delete"
            }
            val alignment = if (isArchiveDirection) Alignment.CenterStart else Alignment.CenterEnd

            // Scale icon based on progress for satisfying feedback
            val iconScale by animateFloatAsState(
                targetValue = if (isPastThreshold) 1.2f else 0.8f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                label = "icon_scale"
            )

            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(bgColor, backgroundShape)
                    .padding(horizontal = 20.dp),
                contentAlignment = alignment
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                    }
                ) {
                    if (isArchiveDirection) {
                        Icon(
                            painter = painterResource(id = iconResId),
                            contentDescription = text,
                            tint = iconTint
                        )
                        Text(
                            text = text,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = iconTint
                        )
                    } else {
                        Text(
                            text = text,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = iconTint
                        )
                        Icon(
                            painter = painterResource(id = iconResId),
                            contentDescription = text,
                            tint = iconTint
                        )
                    }
                }
            }
        }

        // Foreground content with GPU-translated horizontal drag (zero relayout)
        Box(
            modifier = Modifier
                .graphicsLayer { translationX = offsetPx }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { cardWidthPx = size.width.toFloat().coerceAtLeast(1f) },
                        onDragCancel = { settleTrigger++ },
                        onDragEnd = {
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            cardWidthPx = w
                            val progress = kotlin.math.abs(offsetPx / w)
                            if (progress >= 0.5f) {
                                // Only trigger action if dragged past 50%
                                if (offsetPx > 0f) {
                                    archiveState.value()
                                } else {
                                    deleteState.value()
                                }
                            }
                            settleTrigger++
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            if (!enableState.value) return@detectHorizontalDragGestures
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            cardWidthPx = w
                            change.consume()
                            offsetPx = (offsetPx + dragAmount).coerceIn(-w, w)
                        }
                    )
                }
        ) {
            content()
        }
    }
}

@Composable
fun OnboardingSharingGuide(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_cobalt_logo),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.home_screen_your_cobalt_is_ready),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.home_screen_share_from_any_app_or_add_notes_manually),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(32.dp)
                        .testTag("dismiss_onboarding_button")
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_custom_close),
                        contentDescription = stringResource(R.string.home_screen_a11y_dismiss_guide),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            Text(
                text = stringResource(R.string.home_screen_capture_links_photos_code_and_notes_in_seconds),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth()
            )

            SharingGuideVisualMockup()

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
            )

            Text(
                text = stringResource(R.string.home_screen_how_to_get_started),
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )

            OnboardingStepRow(
                stepNumber = "1",
                title = stringResource(com.example.R.string.home_share_step_title),
                description = stringResource(com.example.R.string.home_share_step_body)
            )

            OnboardingStepRow(
                stepNumber = "2",
                title = stringResource(com.example.R.string.home_select_step_title),
                description = stringResource(com.example.R.string.home_select_step_body)
            )

            OnboardingStepRow(
                stepNumber = "3",
                title = stringResource(com.example.R.string.home_manual_step_title),
                description = stringResource(com.example.R.string.home_manual_step_body)
            )
        }
    }
}

@Composable
fun SharingGuideVisualMockup() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
            modifier = Modifier.size(width = 76.dp, height = 72.dp)
        ) {
            Column(
                modifier = Modifier.padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_custom_grid),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(R.string.home_screen_any_app),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Icon(
            painter = painterResource(id = R.drawable.ic_custom_arrow_right),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
            modifier = Modifier
                .padding(horizontal = 12.dp)
                .size(16.dp)
        )

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
            modifier = Modifier.size(width = 82.dp, height = 72.dp)
        ) {
            Column(
                modifier = Modifier.padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_cobalt_logo),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(R.string.home_screen_cobalt),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }
}

@Composable
fun OnboardingStepRow(
    stepNumber: String,
    title: String,
    description: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stepNumber,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold
            )
        }
        Column(
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun FolderChipItem(
    folder: String,
    isSelected: Boolean,
    painter: androidx.compose.ui.graphics.painter.Painter,
    onClick: () -> Unit,
    accentColor: Color? = null
) {
    val chipAccentColor = accentColor ?: MaterialTheme.colorScheme.primary
    val isDark = com.example.ui.theme.LocalIsDarkTheme.current
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (isSelected) {
            chipAccentColor
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        contentColor = if (isSelected) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (isSelected) {
                chipAccentColor
            } else if (accentColor != null) {
                accentColor.copy(alpha = if (isDark) 0.55f else 0.40f)
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
            }
        ),
        modifier = Modifier
            .bounceClick()
            .clip(RoundedCornerShape(20.dp))
            .clickable { onClick() }
            .testTag("folder_chip_$folder")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                painter = painter,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = if (isSelected) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    chipAccentColor
                }
            )
            Text(
                text = folder,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
            )
        }
    }
}


fun getSearchHistory(prefs: android.content.SharedPreferences): List<String> {
    val historyStr = prefs.getString("search_history", "") ?: ""
    return if (historyStr.isBlank()) emptyList() else historyStr.split(",").map { it.trim() }.filter { it.isNotEmpty() }
}

private fun saveSearchHistory(prefs: android.content.SharedPreferences, history: List<String>) {
    prefs.edit().putString("search_history", history.joinToString(",")).apply()
}

fun addQueryToHistory(prefs: android.content.SharedPreferences, query: String) {
    if (query.isBlank()) return
    val trimmed = query.trim()
    val current = getSearchHistory(prefs).toMutableList()
    current.remove(trimmed)
    current.add(0, trimmed)
    val limited = current.take(10) // keep last 10
    saveSearchHistory(prefs, limited)
}

private fun removeQueryFromHistory(prefs: android.content.SharedPreferences, query: String) {
    val current = getSearchHistory(prefs).toMutableList()
    current.remove(query.trim())
    saveSearchHistory(prefs, current)
}

fun clearSearchHistory(prefs: android.content.SharedPreferences) {
    prefs.edit().remove("search_history").apply()
}

@Composable
fun RecentCaptureMicroCard(
    item: SavedItem,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)),
        modifier = Modifier
            .width(135.dp)
            .height(50.dp)
            .bounceClick(interactionSource)
    ) {
        Row(
            modifier = Modifier
                .padding(6.dp)
                .fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Icon / Thumbnail Box
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)),
                contentAlignment = Alignment.Center
            ) {
                when (item.type) {
                    SavedItemType.IMAGE, SavedItemType.VIDEO -> {
                        if (item.isUnavailable) {
                            Icon(
                                painter = painterResource(R.drawable.ic_custom_media_unavailable),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            AsyncImage(
                                model = item.getBestImagePath(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    SavedItemType.LINK -> {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_custom_link),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    SavedItemType.CODE -> {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_custom_code),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    SavedItemType.AUDIO -> {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_custom_voice),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    else -> {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_custom_text),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            // Title
            Text(
                text = item.displayTitle(context),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

private fun editorialDayKey(timestamp: Long): Int {
    val cal = Calendar.getInstance().apply { timeInMillis = timestamp }
    return cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR)
}

private fun formatEditorialDayHeader(timestamp: Long): String {
    val now = Calendar.getInstance()
    val target = Calendar.getInstance().apply { timeInMillis = timestamp }
    val todayStart = (now.clone() as Calendar).apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val targetStart = (target.clone() as Calendar).apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val diffDays = ((todayStart - targetStart) / (24L * 60L * 60L * 1000L)).toInt()
    return when {
        diffDays == 0 -> "TODAY"
        diffDays == 1 -> "YESTERDAY"
        diffDays in 2..6 -> "$diffDays DAYS AGO"
        now.get(Calendar.YEAR) == target.get(Calendar.YEAR) ->
            SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(timestamp)).uppercase(Locale.getDefault())
        else ->
            SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(timestamp)).uppercase(Locale.getDefault())
    }
}

@Composable
private fun EditorialDaySectionHeader(
    label: String,
    isFirstSection: Boolean
) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall.copy(
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.2.sp
        ),
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = 18.dp,
                end = 18.dp,
                top = if (isFirstSection) 10.dp else 20.dp,
                bottom = 6.dp
            )
    )
}
