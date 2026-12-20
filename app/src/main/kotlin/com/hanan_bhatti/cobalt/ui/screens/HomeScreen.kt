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

import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.activity.compose.BackHandler
import android.content.Intent
import androidx.compose.ui.platform.LocalContext
import com.hanan_bhatti.cobalt.util.AppFeatureFlags
import com.hanan_bhatti.cobalt.util.displayTitle
import com.hanan_bhatti.cobalt.core.performance.DevicePerformance
import com.hanan_bhatti.cobalt.ui.components.common.FloatingScrollPill
import com.hanan_bhatti.cobalt.ui.components.archive.HomeFilterBottomSheet
import com.hanan_bhatti.cobalt.ui.components.common.kineticScrollCard
import com.hanan_bhatti.cobalt.ui.components.common.rememberKineticGridScrollState
import com.hanan_bhatti.cobalt.ui.components.common.rememberKineticListScrollState
import com.hanan_bhatti.cobalt.ui.components.common.rememberLazyListScrollAdapter
import com.hanan_bhatti.cobalt.ui.components.common.rememberLazyStaggeredGridScrollAdapter
import com.hanan_bhatti.cobalt.ui.components.common.rememberCobaltBlurEnabled
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeInputSharing
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.animation.*
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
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
import com.hanan_bhatti.cobalt.data.repository.SettingsRepository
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
import com.hanan_bhatti.cobalt.ui.components.common.FloatingSelectionActionBar
import com.hanan_bhatti.cobalt.ui.components.common.SelectionBarAction
import com.hanan_bhatti.cobalt.ui.components.common.bounceClick
import com.hanan_bhatti.cobalt.ui.components.archive.InlineNewFolderCreator
import androidx.compose.ui.res.painterResource
import com.hanan_bhatti.cobalt.R
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.geometry.Offset
import coil3.compose.AsyncImage
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.data.model.SavedItemType
import com.hanan_bhatti.cobalt.data.model.getBestImagePath
import com.hanan_bhatti.cobalt.ui.components.common.CobaltWelcomeIllustration
import com.hanan_bhatti.cobalt.ui.components.common.HowToCaptureBottomSheet
import com.hanan_bhatti.cobalt.ui.viewmodel.CobaltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.Canvas
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import com.hanan_bhatti.cobalt.ui.components.archive.ArchiveItemCard
import com.hanan_bhatti.cobalt.ui.components.archive.ArchiveItemRow
import com.hanan_bhatti.cobalt.ui.components.archive.FolderBottomSheet
import com.hanan_bhatti.cobalt.ui.components.archive.HomeEmptyState
import com.hanan_bhatti.cobalt.ui.components.archive.HomePinnedSection
import com.hanan_bhatti.cobalt.ui.components.archive.HomePullSearchBar
import com.hanan_bhatti.cobalt.ui.components.archive.LocalArchiveCardStyle
import com.hanan_bhatti.cobalt.ui.components.archive.LocalEditorialTimeFormat
import com.hanan_bhatti.cobalt.ui.components.archive.LocalEditorialPreviewMeasurer
import com.hanan_bhatti.cobalt.ui.components.archive.MoveToFolderDialog
import com.hanan_bhatti.cobalt.ui.components.archive.SwipeToDismissWrapper
import com.hanan_bhatti.cobalt.ui.components.archive.resolveHomeEmptyState
import com.hanan_bhatti.cobalt.ui.components.archive.rememberEditorialTimeFormat
import com.hanan_bhatti.cobalt.ui.components.common.AppVersionBadge
import com.hanan_bhatti.cobalt.ui.components.common.CobaltBlurSurfaceRole
import com.hanan_bhatti.cobalt.ui.components.common.LocalCobaltBlurSettings
import com.hanan_bhatti.cobalt.ui.components.common.cobaltBlurSurface
import com.hanan_bhatti.cobalt.ui.components.common.cobaltBlurSurfaceColor
import com.hanan_bhatti.cobalt.ui.components.common.rememberCobaltBlurEnabled
import com.hanan_bhatti.cobalt.ui.components.common.ExpressiveConfirmationDialog
import com.hanan_bhatti.cobalt.ui.components.common.ExpressiveEmptyStateBadge
import com.hanan_bhatti.cobalt.ui.components.common.BackupDiscoverySheet
import com.hanan_bhatti.cobalt.ui.components.common.BookmarkImportDiscoverySheet
import com.hanan_bhatti.cobalt.ui.components.common.KoboldExploreSpotlightOverlay
import com.hanan_bhatti.cobalt.ui.components.common.KoboldWhatsNewOverlay
import com.hanan_bhatti.cobalt.ui.components.common.ReleaseNotesBottomSheet
import com.hanan_bhatti.cobalt.ui.components.common.WhatsNewCatalog
import com.hanan_bhatti.cobalt.ui.components.common.ScrollIndicatorFormatter
import com.hanan_bhatti.cobalt.ui.components.common.TransitionCoordinator
import com.hanan_bhatti.cobalt.ui.components.settings.rememberSystemAnimationsEnabled
import com.hanan_bhatti.cobalt.ui.theme.AppColorTheme
import com.hanan_bhatti.cobalt.ui.theme.CobaltTheme

@OptIn(ExperimentalHazeApi::class)
private fun Modifier.homeFeedHazeSource(state: HazeState, enabled: Boolean): Modifier =
    if (enabled) hazeSource(state, inputSharing = HazeInputSharing.Auto) else this

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class, ExperimentalFoundationApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HomeScreen(
    onNavigateToSearch: () -> Unit,
    viewModel: CobaltViewModel,
    onNavigateToProfile: () -> Unit,
    onNavigateToMediaHub: () -> Unit = {},
    onNavigateToBackup: () -> Unit = {},
    onNavigateToBookmarkImport: () -> Unit = {},
    hazeState: HazeState = remember { HazeState() },
    modifier: Modifier = Modifier,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    onItemClick: ((SavedItem) -> Unit)? = null
) {
    val lockState by viewModel.lockState.collectAsState()
    val bioEnabled by viewModel.biometricUnlockEnabled.collectAsState()
    val disableBioWithDecoy by viewModel.disableBiometricWhenDecoy.collectAsState()
    val openItemDetail: (SavedItem) -> Unit = { clickedItem ->
        if (onItemClick != null) onItemClick(clickedItem)
        else viewModel.showDetailItem(clickedItem)
    }
    var pendingUnlockAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    com.hanan_bhatti.cobalt.ui.components.security.SecureWindowEffect(enabled = lockState.isHiddenRevealed)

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
    val seenExploreTips by viewModel.seenExploreTips.collectAsState()
    val seenWhatsNewKeys by viewModel.seenWhatsNewKeys.collectAsState()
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
    var isFastScrubbing by remember { mutableStateOf(false) }
    val pinnedItems = remember(items) { items.filter { it.isPinned && !it.isArchived && !it.isDeleted } }
    var pinnedActionItem by remember { mutableStateOf<SavedItem?>(null) }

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
    val pageSize = 60
    var visibleLimit by rememberSaveable(selectedFolder, homeSortOrder, searchQuery) {
        mutableIntStateOf(pageSize)
    }

    val handleItemClick: (SavedItem) -> Unit = { clickedItem ->
        val launchDetail: () -> Unit = {
            // Open Detail immediately (0ms tap delay), then snap the tapped card into the safe
            // viewport in the background so the return transition never clips under top/bottom bars.
            openItemDetail(clickedItem)
            coroutineScope.launch {
                if (isListView) {
                    com.hanan_bhatti.cobalt.ui.components.common.snapItemIntoSafeViewport(listState, clickedItem.id)
                } else {
                    com.hanan_bhatti.cobalt.ui.components.common.snapItemIntoSafeViewport(gridState, clickedItem.id)
                }
            }
        }
        if (viewModel.isItemCurrentlyLocked(clickedItem)) {
            pendingUnlockAction = launchDetail
        } else {
            launchDetail()
        }
    }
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
                    val headerCount = if (pinnedItems.isNotEmpty() && selectedFolder == "All" && searchQuery.isEmpty()) 1 else 0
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
                    com.hanan_bhatti.cobalt.util.HapticManager.performSwipeTick(context, hapticFeedback)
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
                TopAppBar(
                    title = {
                        Column(
                            modifier = Modifier.combinedClickable(
                                onClick = {},
                                onLongClick = {
                                    if (lockState.isDecoyMode) return@combinedClickable
                                    if (lockState.isPinConfigured && !lockState.isSessionUnlocked && !lockState.isHiddenRevealed) {
                                        pendingUnlockAction = { viewModel.setHiddenRevealed(true) }
                                    } else {
                                        val next = !lockState.isHiddenRevealed
                                        viewModel.setHiddenRevealed(next)
                                        viewModel.showToast(if (next) "Hidden items revealed" else "Hidden items hidden")
                                    }
                                }
                            )
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.home_screen_cobalt),
                                    style = MaterialTheme.typography.displayMedium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                if (lockState.isHiddenRevealed) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_custom_eye),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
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
                            com.hanan_bhatti.cobalt.ui.components.common.ExpressiveEmptyStateBadge(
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
                            com.hanan_bhatti.cobalt.ui.components.common.ExpressiveEmptyStateBadge(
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
                            com.hanan_bhatti.cobalt.ui.components.common.ExpressiveEmptyStateBadge(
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
                    var showWelcomeBackupSheet by remember { mutableStateOf(false) }
                    var showWelcomeImportSheet by remember { mutableStateOf(false) }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        FirstTimeWelcomeContent(
                            archiveCardStyle = archiveCardStyle,
                            onAddFirstItem = { viewModel.openQuickNote() },
                            onHowToCapture = { showHowToCaptureSheet = true },
                            onRestoreBackup = { showWelcomeBackupSheet = true },
                            onImportBookmarks = { showWelcomeImportSheet = true }
                        )
                    }

                    if (showWelcomeBackupSheet) {
                        BackupDiscoverySheet(
                            onDismiss = { showWelcomeBackupSheet = false },
                            onSetUpBackup = {
                                viewModel.markBackupDiscoverySeen()
                                showWelcomeBackupSheet = false
                                onNavigateToBackup()
                            }
                        )
                    }

                    if (showWelcomeImportSheet) {
                        BookmarkImportDiscoverySheet(
                            onDismiss = { showWelcomeImportSheet = false },
                            onStartImport = {
                                viewModel.markBookmarkImportDiscoverySeen()
                                showWelcomeImportSheet = false
                                onNavigateToBookmarkImport()
                            }
                        )
                    }
                }
                HomeEmptyState.CONTENT -> {
                    CompositionLocalProvider(
                        LocalArchiveCardStyle provides archiveCardStyle,
                        LocalEditorialTimeFormat provides rememberEditorialTimeFormat(),
                        LocalEditorialPreviewMeasurer provides if (isListView) null else rememberTextMeasurer(cacheSize = 384)
                    ) {
                        val isEditorialStyle = archiveCardStyle != SettingsRepository.CARD_STYLE_CLASSIC
                        val showEditorialDayHeaders = isEditorialStyle &&
                            searchQuery.isBlank() &&
                            (homeSortOrder == "Newest" || homeSortOrder == "Oldest" || homeSortOrder.isBlank())
                        // Paginate Home feed in 60-item windows so initial layout, day headers,
                        // and scroll diffing stay constant-cost even on multi-thousand-item archives.
                        val feedItems = remember(items, visibleLimit) {
                            if (items.size <= visibleLimit) items else items.subList(0, visibleLimit)
                        }
                        val hasMoreItems = feedItems.size < items.size
                        LaunchedEffect(isListView, listState, gridState, hasMoreItems, feedItems.size, items.size) {
                            if (!hasMoreItems) return@LaunchedEffect
                            snapshotFlow {
                                if (isListView) {
                                    listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                                } else {
                                    gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                                }
                            }.distinctUntilChanged().collect { lastVisible ->
                                if (feedItems.size < items.size && lastVisible >= (feedItems.size - 12).coerceAtLeast(0)) {
                                    visibleLimit = (visibleLimit + pageSize).coerceAtMost(items.size)
                                }
                            }
                        }
                        val dayHeaders by produceState<Map<Int, HomeDayHeader>>(
                            initialValue = emptyMap(),
                            items,
                            showEditorialDayHeaders
                        ) {
                            value = if (!showEditorialDayHeaders || items.isEmpty()) {
                                emptyMap()
                            } else {
                                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                                    buildHomeDayHeaders(items)
                                }
                            }
                        }
                        val currentTimeFormat = LocalEditorialTimeFormat.current
                        LaunchedEffect(feedItems, showEditorialDayHeaders, currentTimeFormat, isEditorialStyle) {
                            if (isEditorialStyle && feedItems.isNotEmpty()) {
                                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                                    com.hanan_bhatti.cobalt.ui.components.archive.prewarmEditorialCardTexts(
                                        context = context,
                                        items = feedItems,
                                        showDateOnlyTime = showEditorialDayHeaders,
                                        timeFormat = currentTimeFormat
                                    )
                                }
                            }
                        }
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
                                val kineticListState = rememberKineticListScrollState(listState, searchAnimationsEnabled)
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier
                                        .fillMaxSize().testTag("home_feed")
                                        .homeFeedHazeSource(state = pillHazeState, enabled = useBlur && !isFastScrubbing)
                                        .background(MaterialTheme.colorScheme.background),
                                    contentPadding = if (isEditorialStyle) {
                                        PaddingValues(top = 4.dp, bottom = 100.dp)
                                    } else {
                                        PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 100.dp)
                                    },
                                    verticalArrangement = Arrangement.spacedBy(if (isEditorialStyle) 0.dp else 10.dp)
                                ) {
                                    if (pinnedItems.isNotEmpty() && selectedFolder == "All" && searchQuery.isEmpty()) {
                                        item(key = "pinned_items_section") {
                                            HomePinnedSection(
                                                pinnedItems = pinnedItems,
                                                expanded = isRecentCapturesExpanded,
                                                folderColors = folderColorsMap,
                                                selectedItemIds = selectedItemIds,
                                                isSelectionMode = isSelectionMode,
                                                onToggleExpanded = { viewModel.setRecentCapturesExpanded(!isRecentCapturesExpanded) },
                                                onItemClick = {
                                                    if (isSelectionMode) viewModel.toggleSelection(it.id)
                                                    else handleItemClick(it)
                                                },
                                                onItemLongClick = {
                                                    if (isSelectionMode) viewModel.toggleSelection(it.id)
                                                    else pinnedActionItem = it
                                                },
                                                onTogglePin = { viewModel.togglePinItem(it) },
                                                onDelete = { itemToDelete = it },
                                                onManageFolders = { itemToManageFolders = it },
                                                onArchive = {
                                                    if (it.isArchived) viewModel.unarchiveItem(it)
                                                    else viewModel.archiveItem(it)
                                                },
                                            )
                                        }
                                    }
                                    itemsIndexed(
                                        items = feedItems,
                                        key = { _, item -> item.id },
                                        contentType = { _, item ->
                                            if (isFastScrubbing) {
                                                -1
                                            } else {
                                                (item.type.ordinal shl 2) or
                                                    (if (!item.thumbnailPath.isNullOrBlank() || !item.extractedText.isNullOrBlank()) 2 else 0) or
                                                    (if (item.isUnavailable) 1 else 0)
                                            }
                                        }
                                    ) { index, item ->
                                        val isLastInDaySection = index == feedItems.lastIndex || index + 1 in dayHeaders
                                        if (isFastScrubbing) {
                                            com.hanan_bhatti.cobalt.ui.components.archive.FastScrubSkeletonRow(
                                                seed = index,
                                                hasMediaHint = !item.thumbnailPath.isNullOrBlank() || item.type == SavedItemType.IMAGE || item.type == SavedItemType.VIDEO,
                                                isEditorialStyle = isEditorialStyle,
                                                showBottomDivider = !isLastInDaySection
                                            )
                                        } else {
                                        val dayHeader = dayHeaders[index]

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
                                            if (dayHeader != null) {
                                                EditorialDaySectionHeader(
                                                    label = dayHeader.label,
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
                                                        onPin = { viewModel.togglePinItem(item) },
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
                                }
                            } else {
                                val kineticGridState = rememberKineticGridScrollState(gridState, searchAnimationsEnabled)
                                val gridEntries = remember(feedItems, dayHeaders) {
                                    buildHomeGridEntries(feedItems, dayHeaders)
                                }
                                LazyVerticalStaggeredGrid(
                                    columns = StaggeredGridCells.Fixed(2),
                                    state = gridState,
                                    modifier = Modifier
                                        .fillMaxSize().testTag("home_feed")
                                        .homeFeedHazeSource(state = pillHazeState, enabled = useBlur && !isFastScrubbing)
                                        .background(MaterialTheme.colorScheme.background),
                                    contentPadding = if (isEditorialStyle) {
                                        PaddingValues(top = 4.dp, bottom = 100.dp)
                                    } else {
                                        PaddingValues(start = 14.dp, top = 12.dp, end = 14.dp, bottom = 100.dp)
                                    },
                                    horizontalArrangement = Arrangement.spacedBy(if (isEditorialStyle) 0.dp else 10.dp),
                                    verticalItemSpacing = if (isEditorialStyle) 0.dp else 10.dp
                                ) {
                                    if (pinnedItems.isNotEmpty() && selectedFolder == "All" && searchQuery.isEmpty()) {
                                        item(key = "pinned_items_section", span = StaggeredGridItemSpan.FullLine) {
                                            HomePinnedSection(
                                                pinnedItems = pinnedItems,
                                                expanded = isRecentCapturesExpanded,
                                                folderColors = folderColorsMap,
                                                selectedItemIds = selectedItemIds,
                                                isSelectionMode = isSelectionMode,
                                                onToggleExpanded = { viewModel.setRecentCapturesExpanded(!isRecentCapturesExpanded) },
                                                onItemClick = {
                                                    if (isSelectionMode) viewModel.toggleSelection(it.id)
                                                    else handleItemClick(it)
                                                },
                                                onItemLongClick = {
                                                    if (isSelectionMode) viewModel.toggleSelection(it.id)
                                                    else pinnedActionItem = it
                                                },
                                                onTogglePin = { viewModel.togglePinItem(it) },
                                                onDelete = { itemToDelete = it },
                                                onManageFolders = { itemToManageFolders = it },
                                                onArchive = {
                                                    if (it.isArchived) viewModel.unarchiveItem(it)
                                                    else viewModel.archiveItem(it)
                                                },
                                            )
                                        }
                                    }
                                    if (isEditorialStyle && !showEditorialDayHeaders && feedItems.isNotEmpty()) {
                                        item(key = "editorial_grid_top_rule", span = StaggeredGridItemSpan.FullLine) {
                                            HorizontalDivider(
                                                thickness = 1.dp,
                                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)
                                            )
                                        }
                                    }
                                    items(
                                        items = gridEntries,
                                        key = { it.key },
                                        contentType = { entry ->
                                            when (entry) {
                                                is HomeGridEntry.Header -> "editorial_day_header"
                                                is HomeGridEntry.Card -> if (isFastScrubbing) "scrub_skeleton_card" else entry.contentType
                                            }
                                        },
                                        span = { entry ->
                                            when (entry) {
                                                is HomeGridEntry.Header -> StaggeredGridItemSpan.FullLine
                                                is HomeGridEntry.Card -> StaggeredGridItemSpan.SingleLane
                                            }
                                        }
                                    ) { entry ->
                                        if (entry is HomeGridEntry.Header) {
                                            Column(modifier = Modifier.fillMaxWidth().animateItem()) {
                                                EditorialDaySectionHeader(
                                                    label = entry.header.label,
                                                    isFirstSection = entry.isFirst
                                                )
                                                HorizontalDivider(
                                                    thickness = 1.dp,
                                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)
                                                )
                                            }
                                        }
                                        if (entry is HomeGridEntry.Card) {
                                            val item = entry.item
                                            if (isFastScrubbing) {
                                                com.hanan_bhatti.cobalt.ui.components.archive.FastScrubSkeletonCard(
                                                    seed = entry.itemIndex,
                                                    hasMediaHint = !item.thumbnailPath.isNullOrBlank() || item.type == SavedItemType.IMAGE || item.type == SavedItemType.VIDEO,
                                                    isEditorialStyle = isEditorialStyle
                                                )
                                            } else {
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
                                                onPin = { viewModel.togglePinItem(item) },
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
                                                        lane = entry.itemIndex % 2,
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
            traceHomeScrub = true,
            onBeforeJumpToEnd = {
                if (visibleLimit < items.size) {
                    visibleLimit = items.size
                    withFrameNanos { }
                }
            },
            onScrubStateChange = { isFastScrubbing = it },
            scrollIndicatorLabel = { fraction ->
                com.hanan_bhatti.cobalt.ui.components.common.ScrollIndicatorFormatter.labelForHome(
                    items = items,
                    sortOrder = homeSortOrder,
                    fraction = fraction
                )
            }
        )


    }
}

        AnimatedVisibility(
            visible = isSelectionMode,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 16.dp, start = 16.dp, end = 16.dp)
        ) {
            val selectedItems = items.filter { it.id in selectedItemIds }
            val isAllSelected = items.isNotEmpty() && items.all { it.id in selectedItemIds }
            val selectedAllPinned = selectedItems.isNotEmpty() && selectedItems.all { it.isPinned }
            val selectedAllLocked = selectedItems.isNotEmpty() && selectedItems.all { it.isLocked }
            val selectedAllHidden = selectedItems.isNotEmpty() && selectedItems.all { it.isHidden }

            val pinLabel = stringResource(if (selectedAllPinned) R.string.action_unpin_item else R.string.action_pin_item)
            val folderLabel = stringResource(R.string.home_screen_a11y_bulk_tag_folders)
            val deleteLabel = stringResource(R.string.home_screen_a11y_bulk_delete_selected)
            val selectAllLabel = if (isAllSelected) context.getString(R.string.home_copy_deselect_all) else context.getString(R.string.home_copy_select_all)
            val lockLabel = stringResource(if (selectedAllLocked) R.string.security_action_unlock else R.string.security_action_lock)
            val hideLabel = stringResource(if (selectedAllHidden) R.string.security_action_unhide else R.string.security_action_hide)

            FloatingSelectionActionBar(
                selectedCount = selectedItemIds.size,
                onClearSelection = { viewModel.clearSelection() },
                hazeState = pillHazeState,
                primaryActions = listOf(
                    SelectionBarAction(
                        label = pinLabel,
                        iconRes = if (selectedAllPinned) R.drawable.ic_custom_unpin else R.drawable.ic_custom_pin,
                        selected = true,
                        onClick = { viewModel.setSelectedItemsPinned(!selectedAllPinned) },
                        testTag = "bulk_pin_button",
                    ),
                    SelectionBarAction(
                        label = folderLabel,
                        iconRes = R.drawable.ic_custom_folder,
                        onClick = { showBulkTagDialog = true },
                        testTag = "bulk_tag_button",
                    ),
                    SelectionBarAction(
                        label = deleteLabel,
                        iconRes = R.drawable.ic_custom_delete,
                        isDestructive = true,
                        onClick = { showBulkDeleteConfirm = true },
                        testTag = "bulk_delete_button",
                    ),
                ),
                overflowActions = listOf(
                    SelectionBarAction(
                        label = selectAllLabel,
                        iconRes = if (isAllSelected) R.drawable.ic_custom_select_all_bold else R.drawable.ic_custom_select_all,
                        selected = isAllSelected,
                        onClick = {
                            if (isAllSelected) viewModel.clearSelection()
                            else viewModel.selectAll(items.map { it.id })
                        },
                        testTag = "select_all_button",
                    ),
                    SelectionBarAction(
                        label = lockLabel,
                        iconRes = if (selectedAllLocked) R.drawable.ic_custom_unlock else R.drawable.ic_custom_lock,
                        selected = selectedAllLocked,
                        showDividerBefore = true,
                        onClick = {
                            if (viewModel.requiresVaultUnlockToLock()) {
                                val ids = selectedItemIds.toList()
                                val nextLocked = !selectedAllLocked
                                pendingUnlockAction = { viewModel.setItemsLockedByIds(ids, nextLocked) }
                            } else {
                                viewModel.setSelectedItemsLocked(!selectedAllLocked)
                            }
                        },
                        testTag = "bulk_lock_button",
                    ),
                    SelectionBarAction(
                        label = hideLabel,
                        iconRes = if (selectedAllHidden) R.drawable.ic_custom_eye else R.drawable.ic_custom_eye_slash,
                        selected = selectedAllHidden,
                        onClick = { viewModel.setSelectedItemsHidden(!selectedAllHidden) },
                        testTag = "bulk_hide_button",
                    ),
                ),
            )
        }

        AnimatedVisibility(
            visible = pinnedActionItem != null && !isSelectionMode,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 96.dp, start = 16.dp, end = 16.dp)
        ) {
            val target = pinnedActionItem
            if (target != null) {
                val pillShape = RoundedCornerShape(32.dp)
                val blurSettings = LocalCobaltBlurSettings.current
                val useBlur = rememberCobaltBlurEnabled()
                val blurSurfaceColor = cobaltBlurSurfaceColor(CobaltBlurSurfaceRole.FLOATING_PILL)

                Row(
                    modifier = Modifier
                        .cobaltBlurSurface(
                            hazeState = pillHazeState,
                            shape = pillShape,
                            role = CobaltBlurSurfaceRole.FLOATING_PILL,
                            surfaceColor = blurSurfaceColor,
                            settings = blurSettings,
                            enabled = useBlur
                        )
                        .border(
                            width = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                            shape = pillShape
                        )
                        .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = target.displayTitle(context),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 150.dp).padding(end = 4.dp)
                    )
                    IconButton(
                        onClick = {
                            viewModel.togglePinItem(target)
                            pinnedActionItem = null
                        },
                        modifier = Modifier.size(38.dp).testTag("pinned_pill_unpin_button")
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_custom_unpin),
                            contentDescription = stringResource(R.string.action_unpin_item),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(
                        onClick = {
                            pinnedActionItem = null
                            viewModel.enterSelectionMode(target.id)
                        },
                        modifier = Modifier.size(38.dp).testTag("pinned_pill_select_button")
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_custom_select_all),
                            contentDescription = stringResource(R.string.home_copy_select_all),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(
                        onClick = { pinnedActionItem = null },
                        modifier = Modifier.size(38.dp).testTag("pinned_pill_close_button")
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_custom_close),
                            contentDescription = stringResource(R.string.common_cancel),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
}

    // Add Custom Folder Dialog
    com.hanan_bhatti.cobalt.ui.components.archive.FolderBottomSheet(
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

    pendingUnlockAction?.let { _ ->
        val allowBio = bioEnabled && !(lockState.isDecoyConfigured && disableBioWithDecoy)
        com.hanan_bhatti.cobalt.ui.components.security.VaultUnlockDialog(
            viewModel = viewModel,
            biometricAllowed = allowBio,
            onDismiss = { pendingUnlockAction = null },
            onUnlocked = {
                val action = pendingUnlockAction
                pendingUnlockAction = null
                action?.invoke()
            },
        )
    }

    // Delete Confirmation Dialog
    if (itemToDelete != null) {
        com.hanan_bhatti.cobalt.ui.components.common.ExpressiveConfirmationDialog(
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
            dismissButtonText = stringResource(com.hanan_bhatti.cobalt.R.string.trash_cancel),
            isDestructive = true
        )
    }

    if (showBulkDeleteConfirm) {
        com.hanan_bhatti.cobalt.ui.components.common.ExpressiveConfirmationDialog(
            onDismissRequest = { showBulkDeleteConfirm = false },
            title = viewModel.deletionAction(),
            message = viewModel.deletionMessage(plural = true),
            confirmButtonText = viewModel.deletionAction(),
            onConfirm = {
                viewModel.deleteSelectedItems()
                showBulkDeleteConfirm = false
            },
            dismissButtonText = stringResource(com.hanan_bhatti.cobalt.R.string.trash_cancel),
            isDestructive = true
        )
    }

    // Manage Item Folders Dialog
    if (itemToManageFolders != null) {
        val item = itemToManageFolders!!
        val liveItem = items.find { it.id == item.id } ?: item

        com.hanan_bhatti.cobalt.ui.components.archive.MoveToFolderDialog(
            title = stringResource(com.hanan_bhatti.cobalt.R.string.home_choose_folders),
            subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.home_choose_folders_item, liveItem.displayTitle(context)),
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
                val updatedFolders = (liveItem.folders.filter { it in selectedSet } +
                    (selectedSet - liveItem.folders.toSet())).distinct()
                if (updatedFolders != liveItem.folders) {
                    viewModel.updateSavedItem(liveItem.copy(folders = updatedFolders))
                }
                itemToManageFolders = null
            }
        )
    }

    // Bulk Tag / Category Assignment Dialog
    if (showBulkTagDialog) {
        com.hanan_bhatti.cobalt.ui.components.archive.MoveToFolderDialog(
            title = stringResource(com.hanan_bhatti.cobalt.R.string.home_add_to_folder),
            subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.home_add_to_folder_hint, selectedItemIds.size),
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
        com.hanan_bhatti.cobalt.ui.components.common.ReleaseNotesBottomSheet(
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

    val homeWhatsNew = remember { WhatsNewCatalog.entryFor(WhatsNewCatalog.SCREEN_HOME) }
    val showHomeWhatsNew = AppFeatureFlags.whatsNew &&
        homeWhatsNew != null &&
        allItems.isNotEmpty() &&
        homeWhatsNew.key !in seenWhatsNewKeys &&
        !showHowToCaptureSheet &&
        !showFilterSheet &&
        !showReleaseNotesSheet

    if (homeWhatsNew != null) {
        KoboldWhatsNewOverlay(
            visible = showHomeWhatsNew,
            eyebrow = homeWhatsNew.eyebrow,
            title = homeWhatsNew.title,
            body = homeWhatsNew.body,
            demo = homeWhatsNew.demo,
            bottomBarPadding = 108.dp,
            onDismiss = { viewModel.markWhatsNewSeen(homeWhatsNew.key) }
        )
    }

    KoboldExploreSpotlightOverlay(
        visible = AppFeatureFlags.exploreTips &&
            allItems.isNotEmpty() &&
            !showHomeWhatsNew &&
            "home" !in seenExploreTips &&
            !showHowToCaptureSheet &&
            !showFilterSheet &&
            !showReleaseNotesSheet,
        eyebrow = "TIP · HOME",
        title = "Quick gestures on Home.",
        body = "Pull down to search, or long-press any card to multi-select, move to folders, or archive.",
        bottomBarPadding = 108.dp,
        onDismiss = { viewModel.markExploreTipSeen("home") }
    )
}
        // The FAB overlay has been moved to MainActivity via GlobalExpandingFab


@Composable
private fun EditorialDaySectionHeader(
    label: String,
    isFirstSection: Boolean
) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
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

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun FirstTimeWelcomeContent(
    archiveCardStyle: String,
    onAddFirstItem: () -> Unit,
    onHowToCapture: () -> Unit,
    onRestoreBackup: () -> Unit,
    onImportBookmarks: () -> Unit
) {
    val welcomeNoteSample = remember {
        SavedItem(
            id = "welcome_sample_note",
            type = SavedItemType.TEXT,
            title = "Books & essays worth revisiting",
            content = "1. The Design of Everyday Things\n2. Notes on quiet software — build tools that stay out of your way.",
            folders = listOf("Reading")
        )
    }
    val welcomeLinkSample = remember {
        SavedItem(
            id = "welcome_sample_link",
            type = SavedItemType.LINK,
            title = "localfirstweb.dev",
            content = "https://localfirstweb.dev",
            linkTitle = "Local-First Software: You Own Your Data",
            linkDescription = "Fast, offline-capable apps where your notes live on your own device.",
            folders = listOf("Bookmarks")
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(top = 16.dp, bottom = 128.dp),
        horizontalAlignment = Alignment.Start
    ) {
        Text(
            text = "Your quiet archive",
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Save links, notes, and media locally",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(20.dp))

        CobaltWelcomeIllustration()

        Spacer(modifier = Modifier.height(20.dp))

        CompositionLocalProvider(
            LocalArchiveCardStyle provides archiveCardStyle,
            LocalEditorialTimeFormat provides rememberEditorialTimeFormat()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ArchiveItemCard(
                    item = welcomeNoteSample,
                    onClick = onAddFirstItem,
                    onDelete = {},
                    onManageFolders = {},
                    onArchive = {},
                    cardStyle = archiveCardStyle
                )
                ArchiveItemCard(
                    item = welcomeLinkSample,
                    onClick = onHowToCapture,
                    onDelete = {},
                    onManageFolders = {},
                    onArchive = {},
                    cardStyle = archiveCardStyle
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = onAddFirstItem,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        ) {
            Text(
                text = stringResource(R.string.home_screen_add_your_first_item),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = onRestoreBackup,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "Restore backup",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            TextButton(
                onClick = onImportBookmarks,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "Import bookmarks",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            TextButton(
                onClick = onHowToCapture,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = stringResource(R.string.home_screen_how_to_capture),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@androidx.compose.ui.tooling.preview.Preview(
    name = "First-Time Welcome (Dark)",
    showBackground = true,
    widthDp = 390,
    heightDp = 844
)
@Composable
fun FirstTimeWelcomeDarkPreview() {
    CobaltTheme(darkTheme = true, colorTheme = AppColorTheme.STONE_COBALT) {
        Surface(color = MaterialTheme.colorScheme.background) {
            FirstTimeWelcomeContent(
                archiveCardStyle = SettingsRepository.CARD_STYLE_EDITORIAL,
                onAddFirstItem = {},
                onHowToCapture = {},
                onRestoreBackup = {},
                onImportBookmarks = {}
            )
        }
    }
}

@androidx.compose.ui.tooling.preview.Preview(
    name = "First-Time Welcome (Light)",
    showBackground = true,
    widthDp = 390,
    heightDp = 844
)
@Composable
fun FirstTimeWelcomeLightPreview() {
    CobaltTheme(darkTheme = false, colorTheme = AppColorTheme.STONE_COBALT) {
        Surface(color = MaterialTheme.colorScheme.background) {
            FirstTimeWelcomeContent(
                archiveCardStyle = SettingsRepository.CARD_STYLE_EDITORIAL,
                onAddFirstItem = {},
                onHowToCapture = {},
                onRestoreBackup = {},
                onImportBookmarks = {}
            )
        }
    }
}
