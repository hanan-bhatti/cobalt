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

import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.data.model.SavedItemType
import com.hanan_bhatti.cobalt.ui.components.common.categoryColor
import com.hanan_bhatti.cobalt.ui.components.common.CobaltBlurSettings
import com.hanan_bhatti.cobalt.ui.components.common.CobaltBlurSurfaceRole
import com.hanan_bhatti.cobalt.ui.components.common.CobaltCleanMenuItem
import com.hanan_bhatti.cobalt.ui.components.common.CobaltOriginPopupMenu
import com.hanan_bhatti.cobalt.ui.components.common.ExpressiveConfirmationDialog
import com.hanan_bhatti.cobalt.ui.components.common.LocalCobaltBlurSettings
import com.hanan_bhatti.cobalt.ui.components.common.bounceClick
import com.hanan_bhatti.cobalt.ui.components.common.cobaltBlurSurface
import com.hanan_bhatti.cobalt.ui.components.common.cobaltBlurSurfaceColor
import com.hanan_bhatti.cobalt.ui.components.common.cobaltGlassContainer
import com.hanan_bhatti.cobalt.ui.components.common.cobaltHazeSource
import com.hanan_bhatti.cobalt.ui.components.common.rememberCobaltBlurEnabled
import com.hanan_bhatti.cobalt.ui.components.common.labelResource
import com.hanan_bhatti.cobalt.ui.theme.LocalIsDarkTheme
import com.hanan_bhatti.cobalt.ui.theme.toThemeColor
import com.hanan_bhatti.cobalt.ui.viewmodel.CobaltViewModel
import com.hanan_bhatti.cobalt.util.HapticManager
import com.hanan_bhatti.cobalt.util.displayTitle
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import com.hanan_bhatti.cobalt.ui.components.archive.ArchiveBoxIllustration
import com.hanan_bhatti.cobalt.ui.components.archive.ArchiveItemCard
import com.hanan_bhatti.cobalt.ui.components.archive.FolderBrowseItemRow
import com.hanan_bhatti.cobalt.ui.components.archive.FolderCustomizerDialog
import com.hanan_bhatti.cobalt.ui.components.archive.FolderMoveDialog
import com.hanan_bhatti.cobalt.ui.components.archive.MiniLayeredFolderBadge
import com.hanan_bhatti.cobalt.ui.components.archive.buildFolderSilhouettePath
import com.hanan_bhatti.cobalt.ui.components.archive.getFolderIconRes
import com.hanan_bhatti.cobalt.ui.components.archive.parseHexColor
import com.hanan_bhatti.cobalt.ui.components.archive.rememberArchiveBoxAccent
import com.hanan_bhatti.cobalt.ui.components.archive.rememberFolderLayerPalette
import com.hanan_bhatti.cobalt.ui.screens.settings.BlurSettingsScreen

private enum class FolderSortOption(val labelRes: Int) {
    NEWEST(R.string.filter_sort_newest),
    OLDEST(R.string.filter_sort_oldest),
    TITLE(R.string.filter_sort_title)
}

@OptIn(
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalSharedTransitionApi::class
)
@Composable
fun FolderContentsScreen(
    folderName: String,
    viewModel: CobaltViewModel,
    onBack: () -> Unit,
    hazeState: HazeState,
    onItemClick: ((SavedItem) -> Unit)? = null,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    hasBottomBar: Boolean = false
) {
    val items by viewModel.allItems.collectAsState()
    val customFolderEntities by viewModel.customFolderEntities.collectAsState()
    val context = LocalContext.current
    val isDark = LocalIsDarkTheme.current
    val density = LocalDensity.current
    val useMaterialNavBar by viewModel.useMaterialNavBar.collectAsState()
    val detailFabBottomOffset by animateDpAsState(
        targetValue = if (hasBottomBar && useMaterialNavBar) 80.dp else 0.dp,
        label = "folderDetailFabBottomOffset"
    )
    val detailHazeState = remember { HazeState() }
    val blurSettings = LocalCobaltBlurSettings.current
    val useBlurDetail = rememberCobaltBlurEnabled(blurSettings)

    val isArchive = folderName == "Archive"
    val systemCategory = remember(folderName) {
        SavedItemType.entries.find { it.displayName == folderName }
    }
    val folderEntity = remember(customFolderEntities, folderName) {
        if (systemCategory == null && !isArchive) {
            customFolderEntities.find { it.name == folderName }
        } else {
            null
        }
    }

    val archiveAccent = rememberArchiveBoxAccent()
    val folderColor = when {
        systemCategory != null -> systemCategory.categoryColor.toThemeColor(isDark)
        isArchive -> archiveAccent
        folderEntity != null -> parseHexColor(folderEntity.colorHex, MaterialTheme.colorScheme.primary, isDark)
        else -> MaterialTheme.colorScheme.primary.toThemeColor(isDark)
    }
    val darkInk = if (isDark) MaterialTheme.colorScheme.surfaceContainerLowest else MaterialTheme.colorScheme.onSurface

    val folderIconRes = when {
        systemCategory != null -> iconResForItemType(systemCategory)
        isArchive -> R.drawable.ic_custom_archive
        folderEntity != null -> getFolderIconRes(folderEntity.iconName)
        else -> R.drawable.ic_custom_folder
    }

    val folderTitle = when {
        systemCategory != null -> stringResource(systemCategory.labelResource)
        isArchive -> stringResource(R.string.folders_archive_title)
        else -> folderName
    }

    val folderKindLabel = when {
        systemCategory != null -> stringResource(R.string.folders_inner_type_system)
        isArchive -> stringResource(R.string.folders_archive_title)
        folderEntity?.isPinned == true -> stringResource(R.string.folders_inner_type_pinned)
        else -> stringResource(R.string.folders_inner_type_custom)
    }
    val folderKindIconRes = when {
        systemCategory != null -> folderIconRes
        isArchive -> R.drawable.ic_custom_archive
        folderEntity?.isPinned == true -> R.drawable.ic_custom_pin
        else -> R.drawable.ic_custom_folder
    }

    val folderItems = remember(items, folderName, systemCategory, isArchive) {
        if (systemCategory != null) {
            items.filter { it.type == systemCategory && !it.isArchived }
        } else if (isArchive) {
            items.filter { it.isArchived }
        } else {
            items.filter { it.folders.contains(folderName) && !it.isArchived }
        }
    }

    val availableTypes = remember(folderItems) {
        SavedItemType.entries.filter { type -> folderItems.any { it.type == type } }
    }

    var selectedTypeFilter by rememberSaveable { mutableStateOf<SavedItemType?>(null) }
    var sortOption by rememberSaveable { mutableStateOf(FolderSortOption.NEWEST) }
    val isGridView by viewModel.settingsRepository.folderIsGridView.collectAsState()
    var isSearchExpanded by rememberSaveable { mutableStateOf(false) }
    var innerSearchQuery by rememberSaveable { mutableStateOf("") }
    var showFolderMenu by remember { mutableStateOf(false) }
    var showCustomizeSheet by remember { mutableStateOf(false) }
    var itemToDeleteGrid by remember { mutableStateOf<SavedItem?>(null) }
    var itemToManageFoldersGrid by remember { mutableStateOf<SavedItem?>(null) }

    LaunchedEffect(availableTypes) {
        if (selectedTypeFilter != null && selectedTypeFilter !in availableTypes) {
            selectedTypeFilter = null
        }
    }

    BackHandler(enabled = isSearchExpanded) {
        isSearchExpanded = false
        innerSearchQuery = ""
    }

    val filteredItems = remember(folderItems, selectedTypeFilter, innerSearchQuery, sortOption, context) {
        val query = innerSearchQuery.trim()
        val filtered = folderItems.filter { item ->
            val matchesType = selectedTypeFilter == null || item.type == selectedTypeFilter
            val matchesQuery = query.isEmpty() ||
                item.displayTitle(context).contains(query, ignoreCase = true) ||
                item.content.contains(query, ignoreCase = true) ||
                (item.linkDescription?.contains(query, ignoreCase = true) == true) ||
                (item.extractedText?.contains(query, ignoreCase = true) == true)
            matchesType && matchesQuery
        }
        when (sortOption) {
            FolderSortOption.NEWEST -> filtered.sortedByDescending { it.timestamp }
            FolderSortOption.OLDEST -> filtered.sortedBy { it.timestamp }
            FolderSortOption.TITLE -> {
                val keyed = filtered.map { it to it.displayTitle(context).lowercase() }
                keyed.sortedBy { it.second }.map { it.first }
            }
        }
    }

    val folderColorsMap = remember(customFolderEntities) {
        customFolderEntities.associate { it.name to (it.colorHex ?: "") }
    }

    val startCapture = {
        val targetType = selectedTypeFilter ?: systemCategory ?: SavedItemType.TEXT
        val targetFolders = if (systemCategory == null && !isArchive) listOf(folderName) else emptyList()
        viewModel.startManualCapture(targetType, targetFolders)
    }

    // Collapsible hero header state (enterAlways scroll reaction with smooth clipping)
    var heroHeightPx by remember { mutableIntStateOf(0) }
    var heroOffsetPx by remember { mutableFloatStateOf(0f) }
    val coroutineScope = rememberCoroutineScope()
    val folderListState = androidx.compose.foundation.lazy.rememberLazyListState()
    val folderGridState = androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState()
    val folderLockState by viewModel.lockState.collectAsState()
    val folderBioEnabled by viewModel.biometricUnlockEnabled.collectAsState()
    val folderDisableBioWithDecoy by viewModel.disableBiometricWhenDecoy.collectAsState()
    var pendingFolderItemUnlock by remember { mutableStateOf<(() -> Unit)?>(null) }
    val handleFolderItemClick: (SavedItem, Boolean) -> Unit = { clickedItem, isGrid ->
        val launchDetail = {
            onItemClick?.invoke(clickedItem) ?: viewModel.showDetailItem(clickedItem)
            coroutineScope.launch {
                if (isGrid) {
                    com.hanan_bhatti.cobalt.ui.components.common.snapItemIntoSafeViewport(folderGridState, clickedItem.id)
                } else {
                    com.hanan_bhatti.cobalt.ui.components.common.snapItemIntoSafeViewport(folderListState, clickedItem.id)
                }
            }
            Unit
        }
        if (viewModel.isItemCurrentlyLocked(clickedItem)) {
            pendingFolderItemUnlock = launchDetail
        } else {
            launchDetail()
        }
    }
    pendingFolderItemUnlock?.let { _ ->
        val allowBio = folderBioEnabled && !(folderLockState.isDecoyConfigured && folderDisableBioWithDecoy)
        com.hanan_bhatti.cobalt.ui.components.security.VaultUnlockDialog(
            viewModel = viewModel,
            biometricAllowed = allowBio,
            onDismiss = { pendingFolderItemUnlock = null },
            onUnlocked = {
                val action = pendingFolderItemUnlock
                pendingFolderItemUnlock = null
                action?.invoke()
            },
        )
    }
    val heroCollapseFraction = if (heroHeightPx > 0) {
        (-heroOffsetPx / heroHeightPx.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    LaunchedEffect(folderItems.isEmpty(), filteredItems.isEmpty()) {
        if (folderItems.isEmpty() || filteredItems.isEmpty()) {
            heroOffsetPx = 0f
        }
    }

    val heroNestedScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (heroHeightPx <= 0 || folderItems.isEmpty()) return Offset.Zero
                val minOffset = -heroHeightPx.toFloat()
                val delta = available.y
                if (delta < 0f && heroOffsetPx > minOffset) {
                    val prev = heroOffsetPx
                    heroOffsetPx = (heroOffsetPx + delta).coerceIn(minOffset, 0f)
                    return Offset(0f, heroOffsetPx - prev)
                }
                if (delta > 0f && heroOffsetPx < 0f) {
                    val prev = heroOffsetPx
                    heroOffsetPx = (heroOffsetPx + delta).coerceIn(minOffset, 0f)
                    return Offset(0f, heroOffsetPx - prev)
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (heroHeightPx <= 0 || folderItems.isEmpty()) return Velocity.Zero
                val minOffset = -heroHeightPx.toFloat()
                if (heroOffsetPx > minOffset && heroOffsetPx < 0f) {
                    val target = if (-heroOffsetPx > heroHeightPx * 0.5f) minOffset else 0f
                    coroutineScope.launch {
                        val anim = Animatable(heroOffsetPx)
                        anim.animateTo(target, spring(dampingRatio = 0.84f, stiffness = 420f)) {
                            heroOffsetPx = value
                        }
                    }
                }
                return Velocity.Zero
            }
        }
    }

    val searchFocusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    LaunchedEffect(isSearchExpanded) {
        if (isSearchExpanded) {
            delay(90L)
            try {
                searchFocusRequester.requestFocus()
                keyboardController?.show()
            } catch (_: Exception) {}
        } else {
            keyboardController?.hide()
        }
    }

    val topPillBg = cobaltBlurSurfaceColor(CobaltBlurSurfaceRole.FLOATING_PILL)
    val pillBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.30f else 0.42f)
    val statusTopPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val floatingBarClearance = statusTopPadding + 64.dp

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (folderItems.isNotEmpty()) {
                    Modifier.nestedScroll(heroNestedScrollConnection)
                } else {
                    Modifier
                }
            ),
        floatingActionButton = {
            if (!isArchive && folderItems.isNotEmpty()) {
                val targetType = selectedTypeFilter ?: systemCategory ?: SavedItemType.TEXT
                val detailFabModifier = Modifier
                    .size(56.dp)
                    .cobaltBlurSurface(
                        hazeState = detailHazeState,
                        shape = CircleShape,
                        role = CobaltBlurSurfaceRole.CHROME,
                        surfaceColor = folderColor,
                        settings = blurSettings,
                        enabled = useBlurDetail
                    )
                val detailInteractionSource = remember { MutableInteractionSource() }
                Box(modifier = Modifier.padding(bottom = detailFabBottomOffset)) {
                    FloatingActionButton(
                        onClick = startCapture,
                        shape = CircleShape,
                        interactionSource = detailInteractionSource,
                        elevation = FloatingActionButtonDefaults.elevation(
                            defaultElevation = 0.dp,
                            pressedElevation = 0.dp,
                            focusedElevation = 0.dp,
                            hoveredElevation = 0.dp
                        ),
                        containerColor = if (useBlurDetail) Color.Transparent else folderColor.copy(alpha = 0.92f),
                        contentColor = if (folderColor.luminance() > 0.55f) darkInk else Color.White,
                        modifier = detailFabModifier
                            .bounceClick(detailInteractionSource)
                            .clip(CircleShape)
                    ) {
                        Icon(
                            painter = painterResource(id = iconResForItemType(targetType)),
                            contentDescription = stringResource(R.string.folders_screen_a11y_capture),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        val bottomInset = innerPadding.calculateBottomPadding()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .cobaltGlassContainer(blurSettings)
        ) {
            // Haze-sampled scrolling content layer (flows underneath the floating glass top pills)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .cobaltHazeSource(state = detailHazeState, enabled = useBlurDetail)
                    .background(MaterialTheme.colorScheme.background)
            ) {
                if (folderItems.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = floatingBarClearance, bottom = bottomInset)
                    ) {
                        if (isArchive) {
                            ArchiveInnerEmptyState(modifier = Modifier.fillMaxSize())
                        } else {
                            FolderInnerEmptyState(
                                folderIconRes = folderIconRes,
                                folderColor = folderColor,
                                isDark = isDark,
                                onAddClick = startCapture,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = floatingBarClearance)
                    ) {
                        // Clipped scroll-collapsing Hero Header (above filter chips; smoothly morphs into floating pill)
                        val recentPreviewItems = remember(folderItems) {
                            var first: SavedItem? = null
                            var second: SavedItem? = null
                            for (candidate in folderItems) {
                                if (first == null || candidate.timestamp > first.timestamp) {
                                    second = first
                                    first = candidate
                                } else if (second == null || candidate.timestamp > second.timestamp) {
                                    second = candidate
                                }
                            }
                            listOfNotNull(first, second)
                        }
                        val heroLiftPx = with(density) { 12.dp.toPx() }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clipToBounds()
                                .layout { measurable, constraints ->
                                    val placeable = measurable.measure(constraints)
                                    val visibleHeight = (placeable.height + heroOffsetPx.roundToInt())
                                        .coerceIn(0, placeable.height)
                                    layout(placeable.width, visibleHeight) {
                                        placeable.placeRelative(0, heroOffsetPx.roundToInt())
                                    }
                                }
                        ) {
                            val heroScale = 1f - 0.14f * heroCollapseFraction
                            val heroAlpha = (1f - heroCollapseFraction * 1.40f).coerceIn(0f, 1f)
                            val heroOrigin = if (isArchive) TransformOrigin(0.5f, 0f) else TransformOrigin(0.15f, 0f)
                            val heroMod = Modifier
                                .fillMaxWidth()
                                .onSizeChanged { heroHeightPx = it.height }
                                .graphicsLayer {
                                    alpha = heroAlpha
                                    scaleX = heroScale
                                    scaleY = heroScale
                                    transformOrigin = heroOrigin
                                    translationY = -heroOffsetPx * 0.35f - heroCollapseFraction * heroLiftPx
                                }

                            if (isArchive) {
                                ArchiveHeroHeader(
                                    itemCount = folderItems.size,
                                    modifier = heroMod
                                )
                            } else {
                                FolderHeroHeader(
                                    title = folderTitle,
                                    itemCount = folderItems.size,
                                    kindLabel = folderKindLabel,
                                    kindIconRes = folderKindIconRes,
                                    folderIconRes = folderIconRes,
                                    folderColor = folderColor,
                                    recentItems = recentPreviewItems,
                                    modifier = heroMod
                                )
                            }
                        }

                        // Unified Type Filter Chips (shown for Archive, Custom Folders, and multi-type collections)
                        if (systemCategory == null && availableTypes.size > 1) {
                            FolderTypeFilterRow(
                                availableTypes = availableTypes,
                                selectedType = selectedTypeFilter,
                                accentColor = folderColor,
                                isDark = isDark,
                                onSelectType = { selectedTypeFilter = it },
                                allLabelRes = if (isArchive) R.string.archive_all_items else R.string.filter_all_folders,
                                modifier = Modifier.padding(top = 4.dp, bottom = 6.dp)
                            )
                        }

                        // Unified Controls Bar: Filter/Sort on the left, Spring List/Grid Toggle on the right
                        FolderSortAndViewBar(
                            sortOption = sortOption,
                            onSortChange = { sortOption = it },
                            isGridView = isGridView,
                            onToggleGridView = { viewModel.settingsRepository.setFolderIsGridView(it) },
                            accentColor = folderColor,
                            isDark = isDark,
                            hazeState = detailHazeState,
                            blurSettings = blurSettings,
                            useBlur = useBlurDetail,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                        )

                        if (isArchive && filteredItems.isNotEmpty()) {
                            Text(
                                text = stringResource(R.string.archive_recently_archived),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.8.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 16.dp, top = 6.dp, end = 16.dp, bottom = 4.dp)
                            )
                        }

                        if (filteredItems.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_custom_search),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                        modifier = Modifier.size(32.dp)
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = stringResource(R.string.folders_inner_no_matching_items),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    OutlinedButton(
                                        onClick = {
                                            selectedTypeFilter = null
                                            innerSearchQuery = ""
                                        },
                                        shape = CircleShape
                                    ) {
                                        Text(stringResource(R.string.folders_inner_clear_filters))
                                    }
                                }
                            }
                        } else {
                            AnimatedContent(
                                targetState = isGridView,
                                transitionSpec = {
                                    fadeIn(tween(180)) togetherWith fadeOut(tween(140))
                                },
                                label = "folder_list_grid_switch",
                                modifier = Modifier.fillMaxSize()
                            ) { gridMode ->
                                if (gridMode) {
                                    LazyVerticalStaggeredGrid(
                                        state = folderGridState,
                                        columns = StaggeredGridCells.Fixed(2),
                                        modifier = Modifier.fillMaxSize(),
                                        contentPadding = PaddingValues(
                                            start = 14.dp,
                                            top = 6.dp,
                                            end = 14.dp,
                                            bottom = 100.dp + bottomInset
                                        ),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalItemSpacing = 10.dp
                                    ) {
                                        items(
                                            items = filteredItems,
                                            key = { it.id },
                                            contentType = { item ->
                                                (item.type.ordinal shl 1) or
                                                    (if (!item.thumbnailPath.isNullOrBlank()) 1 else 0)
                                            }
                                        ) { item ->
                                            FolderBrowseGridCard(
                                                item = item,
                                                viewModel = viewModel,
                                                folderColors = folderColorsMap,
                                                hazeState = detailHazeState,
                                                blurSettings = blurSettings,
                                                useBlur = useBlurDetail,
                                                onClick = { handleFolderItemClick(item, true) },
                                                onManageFolders = { itemToManageFoldersGrid = item },
                                                onRequestDelete = { itemToDeleteGrid = item },
                                                sharedTransitionScope = sharedTransitionScope,
                                                animatedVisibilityScope = animatedVisibilityScope,
                                                modifier = Modifier.animateItem()
                                            )
                                        }
                                    }
                                } else {
                                    LazyColumn(
                                        state = folderListState,
                                        modifier = Modifier.fillMaxSize(),
                                        contentPadding = PaddingValues(
                                            start = 16.dp,
                                            top = 6.dp,
                                            end = 16.dp,
                                            bottom = 100.dp + bottomInset
                                        ),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        items(
                                            items = filteredItems,
                                            key = { it.id },
                                            contentType = { item ->
                                                (item.type.ordinal shl 1) or
                                                    (if (!item.thumbnailPath.isNullOrBlank()) 1 else 0)
                                            }
                                        ) { item ->
                                            val archiveSubtitle = if (isArchive) {
                                                val typeName = stringResource(item.type.labelResource)
                                                remember(item.id, item.updatedAt, typeName) {
                                                    val relDate = DateUtils.getRelativeTimeSpanString(
                                                        item.updatedAt,
                                                        System.currentTimeMillis(),
                                                        DateUtils.DAY_IN_MILLIS,
                                                        DateUtils.FORMAT_ABBREV_RELATIVE
                                                    ).toString()
                                                    context.getString(R.string.archive_item_subtitle_format, typeName, relDate)
                                                }
                                            } else {
                                                null
                                            }
                                            FolderBrowseItemRow(
                                                item = item,
                                                viewModel = viewModel,
                                                onClick = { handleFolderItemClick(item, false) },
                                                modifier = Modifier.animateItem(),
                                                sharedTransitionScope = sharedTransitionScope,
                                                animatedVisibilityScope = animatedVisibilityScope,
                                                onQuickRestore = if (isArchive) ({ viewModel.unarchiveItem(item) }) else null,
                                                quickRestoreTint = folderColor,
                                                subtitleOverride = archiveSubtitle,
                                                hazeState = detailHazeState,
                                                blurSettings = blurSettings,
                                                useBlur = useBlurDetail
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Floating Glass Top Bar (DetailScreen-style pills + origin-animated center header & search bar)
            val rawHeaderTarget = if (folderItems.isEmpty()) {
                1f
            } else {
                ((heroCollapseFraction - 0.35f) / 0.65f).coerceIn(0f, 1f)
            }
            val centerPillVisible = rawHeaderTarget > 0.04f && !isSearchExpanded
            val centerPillProgress by animateFloatAsState(
                targetValue = if (centerPillVisible) rawHeaderTarget else 0f,
                animationSpec = spring(dampingRatio = 0.80f, stiffness = 440f),
                label = "floating_folder_header_pill"
            )

            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .zIndex(2f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Left floating Back glass circle
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .cobaltBlurSurface(
                            hazeState = detailHazeState,
                            shape = CircleShape,
                            role = CobaltBlurSurfaceRole.FLOATING_PILL,
                            surfaceColor = topPillBg,
                            settings = blurSettings,
                            enabled = useBlurDetail
                        )
                        .border(0.5.dp, pillBorderColor, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    IconButton(
                        onClick = {
                            if (isSearchExpanded) {
                                isSearchExpanded = false
                                innerSearchQuery = ""
                            } else {
                                onBack()
                            }
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .bounceClick()
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_custom_back),
                            contentDescription = stringResource(R.string.common_back),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // Middle area: Smooth origin-animated floating folder pill OR origin-expanding search pill
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 10.dp)
                        .clipToBounds(),
                    contentAlignment = Alignment.Center
                ) {
                    if (centerPillProgress > 0.01f) {
                        val risePx = with(density) { 10.dp.toPx() }
                        Row(
                            modifier = Modifier
                                .height(44.dp)
                                .widthIn(max = 230.dp)
                                .graphicsLayer {
                                    alpha = centerPillProgress
                                    val s = 0.84f + 0.16f * centerPillProgress
                                    scaleX = s
                                    scaleY = s
                                    transformOrigin = TransformOrigin(0.5f, 1f)
                                    translationY = (1f - centerPillProgress) * risePx
                                }
                                .cobaltBlurSurface(
                                    hazeState = detailHazeState,
                                    shape = CircleShape,
                                    role = CobaltBlurSurfaceRole.FLOATING_PILL,
                                    surfaceColor = topPillBg,
                                    settings = blurSettings,
                                    enabled = useBlurDetail
                                )
                                .border(0.5.dp, pillBorderColor, CircleShape)
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(folderColor.copy(alpha = if (isDark) 0.24f else 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(id = folderIconRes),
                                    contentDescription = null,
                                    tint = if (isDark) lerp(folderColor, Color.White, 0.50f) else folderColor,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Text(
                                text = folderTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Text(
                                text = folderItems.size.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    // Origin-animated floating glass Search Bar expanding from the Search icon on the right
                    androidx.compose.animation.AnimatedVisibility(
                        visible = isSearchExpanded,
                        enter = expandHorizontally(
                            expandFrom = Alignment.End,
                            animationSpec = spring(dampingRatio = 0.82f, stiffness = 440f)
                        ) + scaleIn(
                            initialScale = 0.84f,
                            transformOrigin = TransformOrigin(1f, 0.5f),
                            animationSpec = spring(dampingRatio = 0.80f, stiffness = 440f)
                        ) + fadeIn(tween(150)),
                        exit = shrinkHorizontally(
                            shrinkTowards = Alignment.End,
                            animationSpec = spring(dampingRatio = 0.88f, stiffness = 500f)
                        ) + scaleOut(
                            targetScale = 0.86f,
                            transformOrigin = TransformOrigin(1f, 0.5f),
                            animationSpec = tween(140)
                        ) + fadeOut(tween(120))
                    ) {
                        FolderFloatingSearchPill(
                            query = innerSearchQuery,
                            onQueryChange = { innerSearchQuery = it },
                            accentColor = folderColor,
                            focusRequester = searchFocusRequester,
                            onSubmit = { keyboardController?.hide() },
                            hazeState = detailHazeState,
                            pillBg = topPillBg,
                            pillBorderColor = pillBorderColor,
                            blurSettings = blurSettings,
                            useBlur = useBlurDetail
                        )
                    }
                }

                // Right merged floating Actions glass pill (Search + Vert)
                val actionsPillShape = RoundedCornerShape(50)
                Box {
                    Row(
                        modifier = Modifier
                            .height(44.dp)
                            .cobaltBlurSurface(
                                hazeState = detailHazeState,
                                shape = actionsPillShape,
                                role = CobaltBlurSurfaceRole.FLOATING_PILL,
                                surfaceColor = topPillBg,
                                settings = blurSettings,
                                enabled = useBlurDetail
                            )
                            .border(0.5.dp, pillBorderColor, actionsPillShape)
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (folderItems.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    if (isSearchExpanded) {
                                        isSearchExpanded = false
                                        innerSearchQuery = ""
                                    } else {
                                        isSearchExpanded = true
                                    }
                                },
                                modifier = Modifier
                                    .size(38.dp)
                                    .bounceClick()
                            ) {
                                Icon(
                                    painter = painterResource(
                                        id = if (isSearchExpanded) R.drawable.ic_custom_close else R.drawable.ic_custom_search
                                    ),
                                    contentDescription = stringResource(R.string.folders_screen_a11y_search_icon),
                                    tint = if (isSearchExpanded) folderColor else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = { showFolderMenu = true },
                            modifier = Modifier
                                .size(38.dp)
                                .bounceClick()
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_custom_more_vert),
                                contentDescription = stringResource(R.string.folders_inner_more_options_a11y),
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    // Origin-animated clean glass Popup Menu for the top-right Vert button
                    CobaltOriginPopupMenu(
                        expanded = showFolderMenu,
                        onDismissRequest = { showFolderMenu = false },
                        alignment = Alignment.TopEnd,
                        transformOrigin = TransformOrigin(1f, 0f),
                        hazeState = detailHazeState,
                        blurSettings = blurSettings,
                        useBlur = useBlurDetail
                    ) {
                        if (!isArchive) {
                            CobaltCleanMenuItem(
                                label = stringResource(R.string.folders_inner_add_items),
                                iconRes = R.drawable.ic_custom_plus,
                                accentColor = folderColor,
                                onClick = {
                                    showFolderMenu = false
                                    startCapture()
                                }
                            )
                        }
                        if (folderEntity != null) {
                            CobaltCleanMenuItem(
                                label = stringResource(R.string.folders_screen_a11y_customize),
                                iconRes = R.drawable.ic_custom_settings,
                                accentColor = folderColor,
                                onClick = {
                                    showFolderMenu = false
                                    showCustomizeSheet = true
                                }
                            )
                        }
                        if (folderItems.isNotEmpty()) {
                            CobaltCleanMenuItem(
                                label = stringResource(
                                    if (isGridView) R.string.folders_inner_list_view_a11y
                                    else R.string.folders_inner_grid_view_a11y
                                ),
                                iconRes = if (isGridView) R.drawable.ic_custom_list else R.drawable.ic_custom_grid,
                                accentColor = folderColor,
                                onClick = {
                                    showFolderMenu = false
                                    viewModel.settingsRepository.setFolderIsGridView(!isGridView)
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCustomizeSheet && folderEntity != null) {
        FolderCustomizerDialog(
            folder = folderEntity,
            viewModel = viewModel,
            onDismiss = { showCustomizeSheet = false },
            hazeState = detailHazeState
        )
    }

    itemToManageFoldersGrid?.let { item ->
        FolderMoveDialog(
            item = item,
            viewModel = viewModel,
            onDismiss = { itemToManageFoldersGrid = null }
        )
    }

    itemToDeleteGrid?.let { item ->
        ExpressiveConfirmationDialog(
            onDismissRequest = { itemToDeleteGrid = null },
            title = viewModel.deletionAction(),
            message = viewModel.deletionMessage(),
            confirmButtonText = viewModel.deletionAction(),
            onConfirm = {
                itemToDeleteGrid = null
                viewModel.deleteSavedItem(item)
            },
            dismissButtonText = stringResource(R.string.common_cancel),
            isDestructive = true
        )
    }
}

@Composable
private fun FolderHeroHeader(
    title: String,
    itemCount: Int,
    kindLabel: String,
    kindIconRes: Int,
    folderIconRes: Int,
    folderColor: Color,
    recentItems: List<SavedItem>,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.padding(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        MiniLayeredFolderBadge(
            iconResId = folderIconRes,
            accentColor = folderColor,
            recentItems = recentItems,
            scaleFactor = 1.26f
        )

        Spacer(modifier = Modifier.width(16.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = pluralStringResource(R.plurals.folders_item_count, itemCount, itemCount),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(
                    0.85.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        painter = painterResource(id = kindIconRes),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = kindLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun ArchiveHeroHeader(
    itemCount: Int,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ArchiveBoxIllustration(isEmpty = false)
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.folders_archive_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = pluralStringResource(R.plurals.folders_archived_item_count, itemCount, itemCount),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.archive_tagline),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
        )
    }
}

@Composable
private fun ArchiveInnerEmptyState(
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.padding(horizontal = 32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            ArchiveBoxIllustration(isEmpty = true)
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = stringResource(R.string.home_copy_archive_is_empty),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.archive_tagline),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.archive_empty_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun FolderTypeFilterRow(
    availableTypes: List<SavedItemType>,
    selectedType: SavedItemType?,
    accentColor: Color,
    isDark: Boolean,
    onSelectType: (SavedItemType?) -> Unit,
    modifier: Modifier = Modifier,
    allLabelRes: Int = R.string.filter_all_folders,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp)
) {
    val darkInk = if (isDark) MaterialTheme.colorScheme.surfaceContainerLowest else MaterialTheme.colorScheme.onSurface
    val activeBg = if (isDark) lerp(accentColor, Color.White, 0.12f) else accentColor
    val activeContent = if (activeBg.luminance() > 0.55f) darkInk else Color.White
    val inactiveBg = MaterialTheme.colorScheme.surfaceContainerLow
    val inactiveBorder = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)

    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(key = "filter_all") {
            val selected = selectedType == null
            Surface(
                onClick = { onSelectType(null) },
                shape = CircleShape,
                color = if (selected) activeBg else inactiveBg,
                border = if (selected) null else BorderStroke(1.dp, inactiveBorder)
            ) {
                Text(
                    text = stringResource(allLabelRes),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (selected) activeContent else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }

        items(availableTypes, key = { it.name }) { type ->
            val selected = selectedType == type
            Surface(
                onClick = { onSelectType(if (selected) null else type) },
                shape = CircleShape,
                color = if (selected) activeBg else inactiveBg,
                border = if (selected) null else BorderStroke(1.dp, inactiveBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        painter = painterResource(id = iconResForItemType(type)),
                        contentDescription = null,
                        tint = if (selected) activeContent else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = stringResource(type.labelResource),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (selected) activeContent else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun FolderSortAndViewBar(
    sortOption: FolderSortOption,
    onSortChange: (FolderSortOption) -> Unit,
    isGridView: Boolean,
    onToggleGridView: (Boolean) -> Unit,
    accentColor: Color,
    isDark: Boolean,
    hazeState: HazeState,
    blurSettings: CobaltBlurSettings,
    useBlur: Boolean,
    modifier: Modifier = Modifier
) {
    var showSortMenu by remember { mutableStateOf(false) }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Left: Filter/Sort pill
        Box {
            Surface(
                onClick = { showSortMenu = true },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_custom_filter),
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = stringResource(sortOption.labelRes),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Icon(
                        painter = painterResource(id = R.drawable.ic_custom_chevron_down),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            CobaltOriginPopupMenu(
                expanded = showSortMenu,
                onDismissRequest = { showSortMenu = false },
                alignment = Alignment.TopStart,
                transformOrigin = TransformOrigin(0f, 0f),
                hazeState = hazeState,
                blurSettings = blurSettings,
                useBlur = useBlur
            ) {
                FolderSortOption.entries.forEach { option ->
                    CobaltCleanMenuItem(
                        label = stringResource(option.labelRes),
                        iconRes = null,
                        accentColor = accentColor,
                        selected = option == sortOption,
                        onClick = {
                            onSortChange(option)
                            showSortMenu = false
                        }
                    )
                }
            }
        }

        // Right: BlurSettings-style spring sliding pill List/Grid toggle
        FolderListGridSwitch(
            isGridView = isGridView,
            accentColor = accentColor,
            isDark = isDark,
            onToggle = onToggleGridView
        )
    }
}

/**
 * Spring-driven sliding pill segmented switch matching BlurSettingsScreen's
 * PreviewLightDarkSwitch animation (sliding thumb + icon scale bounce + tint crossfade).
 */
@Composable
private fun FolderListGridSwitch(
    isGridView: Boolean,
    accentColor: Color,
    isDark: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val listA11y = stringResource(R.string.folders_inner_list_view_a11y)
    val gridA11y = stringResource(R.string.folders_inner_grid_view_a11y)

    val darkInk = if (isDark) colors.surfaceContainerLowest else colors.onSurface
    val thumbColor = remember(accentColor, isDark, colors.surfaceContainerLowest) {
        if (isDark) lerp(accentColor, colors.surfaceContainerLowest, 0.35f) else accentColor
    }
    val activeIconTint = if (thumbColor.luminance() > 0.55f) darkInk else Color.White

    val thumbOffset by animateDpAsState(
        targetValue = if (isGridView) 38.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "folderViewThumb"
    )
    val listScale by animateFloatAsState(
        targetValue = if (!isGridView) 1.08f else 0.90f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 440f),
        label = "folderListScale"
    )
    val gridScale by animateFloatAsState(
        targetValue = if (isGridView) 1.08f else 0.90f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 440f),
        label = "folderGridScale"
    )
    val listTint by animateColorAsState(
        targetValue = if (!isGridView) activeIconTint else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(180),
        label = "folderListTint"
    )
    val gridTint by animateColorAsState(
        targetValue = if (isGridView) activeIconTint else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(180),
        label = "folderGridTint"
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
                        painter = painterResource(id = R.drawable.ic_custom_list),
                        contentDescription = listA11y,
                        tint = listTint,
                        modifier = Modifier
                            .size(16.dp)
                            .graphicsLayer {
                                scaleX = listScale
                                scaleY = listScale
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

@Composable
private fun FolderFloatingSearchPill(
    query: String,
    onQueryChange: (String) -> Unit,
    accentColor: Color,
    focusRequester: FocusRequester,
    onSubmit: () -> Unit,
    hazeState: HazeState,
    pillBg: Color,
    pillBorderColor: Color,
    blurSettings: CobaltBlurSettings,
    useBlur: Boolean,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .cobaltBlurSurface(
                hazeState = hazeState,
                shape = CircleShape,
                role = CobaltBlurSurfaceRole.FLOATING_PILL,
                surfaceColor = pillBg,
                settings = blurSettings,
                enabled = useBlur
            )
            .border(0.75.dp, accentColor.copy(alpha = 0.55f).let { if (query.isNotEmpty()) it else pillBorderColor }, CircleShape)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 14.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_custom_search),
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(17.dp)
            )
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(accentColor),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 36.dp)
                        .focusRequester(focusRequester),
                    decorationBox = { field ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (query.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.folders_inner_search_hint),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                            field()
                        }
                    }
                )
            }
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_custom_close),
                        contentDescription = stringResource(R.string.folders_screen_a11y_clear_search),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FolderInnerEmptyState(
    folderIconRes: Int,
    folderColor: Color,
    isDark: Boolean,
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val darkInk = if (isDark) MaterialTheme.colorScheme.surfaceContainerLowest else MaterialTheme.colorScheme.onSurface
    val ctaContainer = if (isDark) lerp(folderColor, Color.White, 0.36f) else folderColor
    val ctaContent = if (ctaContainer.luminance() > 0.52f) darkInk else Color.White

    Box(
        modifier = modifier.padding(horizontal = 32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            FolderEmptyIllustration(
                iconResId = folderIconRes,
                accentColor = folderColor,
                isDark = isDark
            )
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = stringResource(R.string.folders_inner_nothing_here_yet),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.folders_inner_empty_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(24.dp))
            Button(
                onClick = onAddClick,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ctaContainer,
                    contentColor = ctaContent
                ),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
                modifier = Modifier.height(48.dp)
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_custom_plus),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.folders_inner_add_items),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun FolderEmptyIllustration(
    iconResId: Int,
    accentColor: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = rememberFolderLayerPalette(accentColor, isDark)
    val density = LocalDensity.current

    Box(
        modifier = modifier.size(width = 148.dp, height = 126.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        // Sparkle burst lines at top-right
        Canvas(modifier = Modifier.fillMaxSize()) {
            val sparkleColor = lerp(accentColor, Color.White, 0.55f).copy(alpha = if (isDark) 0.85f else 0.7f)
            val strokeW = 2.2.dp.toPx()
            drawLine(
                color = sparkleColor,
                start = Offset(size.width * 0.83f, size.height * 0.14f),
                end = Offset(size.width * 0.86f, size.height * 0.05f),
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
            drawLine(
                color = sparkleColor,
                start = Offset(size.width * 0.88f, size.height * 0.19f),
                end = Offset(size.width * 0.96f, size.height * 0.13f),
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
            drawLine(
                color = sparkleColor,
                start = Offset(size.width * 0.90f, size.height * 0.26f),
                end = Offset(size.width * 0.97f, size.height * 0.25f),
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
        }

        // 3D folder body
        Box(
            modifier = Modifier
                .size(width = 128.dp, height = 104.dp)
                .clip(RoundedCornerShape(18.dp))
        ) {
            // Layer 1: Back shell
            Canvas(modifier = Modifier.fillMaxSize()) {
                val backPath = buildFolderSilhouettePath(
                    size = size,
                    tabTopFraction = 0.04f,
                    pocketTopFraction = 0.14f,
                    tabFlatFraction = 0.34f,
                    slopeEndFraction = 0.50f,
                    topRadiusPx = 12.dp.toPx(),
                    bottomRadiusPx = 18.dp.toPx()
                )
                drawPath(
                    path = backPath,
                    brush = Brush.verticalGradient(listOf(palette.backFillTop, palette.backFillBottom))
                )
                drawPath(
                    path = backPath,
                    brush = Brush.verticalGradient(listOf(palette.backBorderTop, palette.backBorderBottom)),
                    style = Stroke(width = 1.dp.toPx())
                )
            }

            // Layer 2: Peeking ghost note + secondary card
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 2.dp, start = 16.dp, end = 12.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                Box(
                    modifier = Modifier
                        .offset(x = (-14).dp, y = 10.dp)
                        .size(width = 58.dp, height = 56.dp)
                        .graphicsLayer { rotationZ = -9f }
                        .clip(RoundedCornerShape(9.dp))
                        .background(lerp(MaterialTheme.colorScheme.surfaceContainerHighest, accentColor, 0.30f))
                )
                Canvas(
                    modifier = Modifier
                        .offset(x = 12.dp, y = 4.dp)
                        .size(width = 66.dp, height = 62.dp)
                        .graphicsLayer { rotationZ = 8f }
                ) {
                    val r = 10.dp.toPx()
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            listOf(Color(0xFFF3F0EC), Color(0xFFDAD6D0))
                        ),
                        cornerRadius = CornerRadius(r, r)
                    )
                    val lineColor = Color(0xFF8A857E).copy(alpha = 0.45f)
                    val lineH = 3.2.dp.toPx()
                    drawRoundRect(
                        color = lineColor,
                        topLeft = Offset(10.dp.toPx(), 12.dp.toPx()),
                        size = Size(size.width * 0.42f, lineH),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                    )
                    drawRoundRect(
                        color = lineColor,
                        topLeft = Offset(10.dp.toPx(), 19.dp.toPx()),
                        size = Size(size.width * 0.56f, lineH),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                    )
                    drawRoundRect(
                        color = lineColor,
                        topLeft = Offset(10.dp.toPx(), 26.dp.toPx()),
                        size = Size(size.width * 0.48f, lineH),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                    )
                    val ribbonLeft = size.width * 0.68f
                    val ribbonW = 10.dp.toPx()
                    val ribbonH = 16.dp.toPx()
                    val ribbonPath = Path().apply {
                        moveTo(ribbonLeft, 0f)
                        lineTo(ribbonLeft + ribbonW, 0f)
                        lineTo(ribbonLeft + ribbonW, ribbonH)
                        lineTo(ribbonLeft + ribbonW * 0.5f, ribbonH - 4.dp.toPx())
                        lineTo(ribbonLeft, ribbonH)
                        close()
                    }
                    drawPath(ribbonPath, color = accentColor.copy(alpha = 0.85f))
                }
            }

            // Layer 3: Front pocket + centered icon
            val lipPaddingPx = with(density) { 18.dp.toPx() }
            Canvas(modifier = Modifier.fillMaxSize()) {
                val frontPath = buildFolderSilhouettePath(
                    size = size,
                    tabTopFraction = 0.26f,
                    pocketTopFraction = 0.40f,
                    tabFlatFraction = 0.30f,
                    slopeEndFraction = 0.48f,
                    topRadiusPx = 12.dp.toPx(),
                    bottomRadiusPx = 18.dp.toPx()
                )
                drawPath(
                    path = frontPath,
                    color = Color.Black.copy(alpha = if (isDark) 0.36f else 0.14f),
                    style = Stroke(width = 3.5.dp.toPx())
                )
                drawPath(
                    path = frontPath,
                    brush = Brush.linearGradient(
                        colorStops = arrayOf(
                            0.0f to palette.frontTopLeft,
                            0.45f to palette.frontMid,
                            1.0f to palette.frontBottomRight
                        ),
                        start = Offset(0f, lipPaddingPx),
                        end = Offset(size.width * 0.95f, size.height)
                    )
                )
                drawPath(
                    path = frontPath,
                    brush = Brush.linearGradient(
                        colors = listOf(palette.frontRimStart, palette.frontRimEnd),
                        start = Offset(0f, lipPaddingPx),
                        end = Offset(size.width, size.height)
                    ),
                    style = Stroke(width = 1.1.dp.toPx())
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 36.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = iconResId),
                    contentDescription = null,
                    tint = palette.iconTint,
                    modifier = Modifier.size(36.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun FolderBrowseGridCard(
    item: SavedItem,
    viewModel: CobaltViewModel,
    folderColors: Map<String, String>,
    hazeState: HazeState,
    blurSettings: CobaltBlurSettings,
    useBlur: Boolean,
    onClick: () -> Unit,
    onManageFolders: () -> Unit,
    onRequestDelete: () -> Unit,
    modifier: Modifier = Modifier,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null
) {
    val context = LocalContext.current
    val isDark = LocalIsDarkTheme.current
    var showContextMenu by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        ArchiveItemCard(
            item = item,
            onClick = onClick,
            onDelete = onRequestDelete,
            onManageFolders = onManageFolders,
            onArchive = {
                if (item.isArchived) viewModel.unarchiveItem(item)
                else viewModel.archiveItem(item)
            },
            onPin = { viewModel.togglePinItem(item) },
            folderColors = folderColors,
            onLongClick = { showContextMenu = true },
            sharedTransitionScope = sharedTransitionScope,
            animatedVisibilityScope = animatedVisibilityScope
        )

        CobaltOriginPopupMenu(
            expanded = showContextMenu,
            onDismissRequest = { showContextMenu = false },
            alignment = Alignment.TopEnd,
            transformOrigin = TransformOrigin(1f, 0f),
            hazeState = hazeState,
            blurSettings = blurSettings,
            useBlur = useBlur,
            verticalOffset = 8.dp
        ) {
            if (item.type == SavedItemType.LINK) {
                CobaltCleanMenuItem(
                    label = stringResource(R.string.folders_screen_open_in_browser),
                    iconRes = R.drawable.ic_custom_globe,
                    accentColor = MaterialTheme.colorScheme.primary,
                    onClick = {
                        showContextMenu = false
                        com.hanan_bhatti.cobalt.util.CobaltCustomTabsLauncher.launch(
                            context = context,
                            url = item.content,
                            isDarkTheme = isDark,
                            itemId = item.id,
                            itemTitle = item.displayTitle(context)
                        )
                    }
                )
            } else if (item.type == SavedItemType.TEXT || item.type == SavedItemType.CODE) {
                CobaltCleanMenuItem(
                    label = stringResource(R.string.folders_screen_copy_to_clipboard),
                    iconRes = R.drawable.ic_custom_copy,
                    accentColor = MaterialTheme.colorScheme.primary,
                    onClick = {
                        showContextMenu = false
                        val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        val clip = android.content.ClipData.newPlainText(context.getString(R.string.share_chooser_cobalt_note), item.content)
                        clipboard.setPrimaryClip(clip)
                        android.widget.Toast.makeText(context, R.string.dock_copied, android.widget.Toast.LENGTH_SHORT).show()
                    }
                )
            }

            CobaltCleanMenuItem(
                label = stringResource(R.string.folders_screen_move_assign_folders),
                iconRes = R.drawable.ic_custom_folder,
                accentColor = MaterialTheme.colorScheme.primary,
                onClick = {
                    showContextMenu = false
                    onManageFolders()
                }
            )

            CobaltCleanMenuItem(
                label = stringResource(if (item.isArchived) R.string.archive_restore_action else R.string.archive_move_action),
                iconRes = if (item.isArchived) R.drawable.ic_custom_unarchive else R.drawable.ic_custom_archive,
                accentColor = MaterialTheme.colorScheme.primary,
                onClick = {
                    showContextMenu = false
                    if (item.isArchived) viewModel.unarchiveItem(item) else viewModel.archiveItem(item)
                }
            )

            CobaltCleanMenuItem(
                label = stringResource(R.string.folders_screen_share),
                iconRes = R.drawable.ic_custom_share,
                accentColor = MaterialTheme.colorScheme.primary,
                onClick = {
                    showContextMenu = false
                    viewModel.shareItem(item, context)
                }
            )

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
            )

            CobaltCleanMenuItem(
                label = viewModel.deletionAction(),
                iconRes = R.drawable.ic_custom_delete,
                accentColor = MaterialTheme.colorScheme.error,
                onClick = {
                    showContextMenu = false
                    onRequestDelete()
                },
                isDestructive = true
            )
        }
    }
}

private fun iconResForItemType(type: SavedItemType): Int = when (type) {
    SavedItemType.LINK -> R.drawable.ic_custom_link
    SavedItemType.IMAGE -> R.drawable.ic_custom_image
    SavedItemType.VIDEO -> R.drawable.ic_custom_video
    SavedItemType.TEXT -> R.drawable.ic_custom_text
    SavedItemType.CODE -> R.drawable.ic_custom_code
    SavedItemType.AUDIO -> R.drawable.ic_custom_voice
    SavedItemType.MEDIA -> R.drawable.ic_custom_movie
}
