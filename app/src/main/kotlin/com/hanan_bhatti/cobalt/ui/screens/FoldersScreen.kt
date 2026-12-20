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

import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.hanan_bhatti.cobalt.ui.components.common.bounceClick
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.*
import androidx.activity.compose.BackHandler
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import com.hanan_bhatti.cobalt.util.ItemTitleResolver
import com.hanan_bhatti.cobalt.util.displayTitle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.zIndex
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.painterResource
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.util.AppFeatureFlags
import com.hanan_bhatti.cobalt.ui.components.common.KoboldExploreSpotlightOverlay
import com.hanan_bhatti.cobalt.ui.components.common.KoboldWhatsNewOverlay
import com.hanan_bhatti.cobalt.ui.components.common.WhatsNewCatalog
import com.hanan_bhatti.cobalt.ui.components.common.labelResource
import com.hanan_bhatti.cobalt.data.local.CustomFolderEntity
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.data.model.SavedItemType
import com.hanan_bhatti.cobalt.data.model.getBestImagePath
import coil3.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale
import com.hanan_bhatti.cobalt.ui.viewmodel.CobaltViewModel
import dev.chrisbanes.haze.HazeState
import com.hanan_bhatti.cobalt.ui.components.common.CobaltBlurSettings
import com.hanan_bhatti.cobalt.ui.components.common.CobaltBlurSurfaceRole
import com.hanan_bhatti.cobalt.ui.components.common.CobaltCleanMenuItem
import com.hanan_bhatti.cobalt.ui.components.common.CobaltOriginPopupMenu
import com.hanan_bhatti.cobalt.ui.components.common.LocalCobaltBlurSettings
import com.hanan_bhatti.cobalt.ui.components.common.cobaltBlurSurface
import com.hanan_bhatti.cobalt.ui.components.common.cobaltBlurSurfaceColor
import com.hanan_bhatti.cobalt.ui.components.common.cobaltHazeSource
import com.hanan_bhatti.cobalt.ui.components.common.rememberCobaltBlurEnabled
import com.hanan_bhatti.cobalt.core.performance.DevicePerformance
import com.hanan_bhatti.cobalt.ui.components.common.categoryColor
import com.hanan_bhatti.cobalt.ui.theme.DefaultFolderColor
import com.hanan_bhatti.cobalt.ui.theme.toThemeColor
import com.hanan_bhatti.cobalt.ui.theme.CategoryLink
import com.hanan_bhatti.cobalt.ui.theme.CategoryImage
import com.hanan_bhatti.cobalt.ui.theme.CategoryVideo
import com.hanan_bhatti.cobalt.ui.theme.CategoryText
import com.hanan_bhatti.cobalt.ui.theme.CategoryCode
import com.hanan_bhatti.cobalt.ui.theme.CategoryAudio
import com.hanan_bhatti.cobalt.ui.theme.CategoryMedia
import com.hanan_bhatti.cobalt.ui.components.archive.ArchiveBoxBadge
import com.hanan_bhatti.cobalt.ui.components.archive.FolderBottomSheet
import com.hanan_bhatti.cobalt.ui.components.archive.FolderCustomizerDialog
import com.hanan_bhatti.cobalt.ui.components.archive.FolderDirectoryItem
import com.hanan_bhatti.cobalt.ui.components.archive.FoldersPullSearchBar
import com.hanan_bhatti.cobalt.ui.components.archive.PinnedFolderCard
import com.hanan_bhatti.cobalt.ui.components.archive.SystemCategoryCard
import com.hanan_bhatti.cobalt.ui.components.archive.folderPresetColors
import com.hanan_bhatti.cobalt.ui.components.archive.rememberFoldersPullSearchState
import com.hanan_bhatti.cobalt.ui.components.common.ExpressiveEmptyStateBadge

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FoldersScreen(
    viewModel: CobaltViewModel,
    hazeState: HazeState,
    modifier: Modifier = Modifier,
    onItemClick: ((SavedItem) -> Unit)? = null,
    onOpenFolder: ((String) -> Unit)? = null,
    sharedTransitionScope: androidx.compose.animation.SharedTransitionScope? = null,
    animatedVisibilityScope: androidx.compose.animation.AnimatedVisibilityScope? = null
) {
    val allItems by viewModel.allItems.collectAsState()
    val customFolderEntities by viewModel.customFolderEntities.collectAsState()
    val customFolders by viewModel.customFolders.collectAsState()
    val lockState by viewModel.lockState.collectAsState()
    val lockedFolders by viewModel.lockedFolders.collectAsState()
    val lockedCategories by viewModel.lockedCategories.collectAsState()
    val bioEnabled by viewModel.biometricUnlockEnabled.collectAsState()
    val disableBioWithDecoy by viewModel.disableBiometricWhenDecoy.collectAsState()
    var pendingUnlockFolder by remember { mutableStateOf<String?>(null) }

    val isDark = com.hanan_bhatti.cobalt.ui.theme.LocalIsDarkTheme.current
    val gridHazeState = hazeState

    var activeBrowseFolder by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(activeBrowseFolder) { viewModel.dismissUndoForNavigation() }

    val activeDetailItem by viewModel.activeDetailItem.collectAsState()

    BackHandler(enabled = activeBrowseFolder != null && activeDetailItem == null) {
        activeBrowseFolder = null
    }
    var folderToCustomize by remember { mutableStateOf<CustomFolderEntity?>(null) }
    var folderToDelete by remember { mutableStateOf<CustomFolderEntity?>(null) }
    var pendingLockAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val setPinFirstText = stringResource(R.string.security_set_pin_first)
    val popupBlurSettings = LocalCobaltBlurSettings.current
    val popupUseBlur = rememberCobaltBlurEnabled(popupBlurSettings)

    var showAddFolderDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }

    var folderSearchQuery by remember { mutableStateOf("") }

    val gridState = rememberLazyGridState()
    val isGridScrolledToTop by remember(gridState) {
        derivedStateOf {
            gridState.firstVisibleItemIndex == 0 && gridState.firstVisibleItemScrollOffset == 0
        }
    }
    val pullToSearchState = rememberFoldersPullSearchState(
        isScrolledToTop = { isGridScrolledToTop },
        canInteract = { activeBrowseFolder == null && !showAddFolderDialog && folderToCustomize == null }
    )

    BackHandler(enabled = activeBrowseFolder == null && pullToSearchState.isActive) {
        pullToSearchState.close { folderSearchQuery = "" }
    }

    var newFolderColorHex by remember { mutableStateOf(folderPresetColors.first().first) }
    var newFolderIconName by remember { mutableStateOf("folder") }
    var newFolderPinned by remember { mutableStateOf(false) }

    val resetNewFolderFields = {
        showAddFolderDialog = false
        newFolderName = ""
        newFolderColorHex = folderPresetColors.first().first
        newFolderIconName = "folder"
        newFolderPinned = false
    }

    val useMaterialNavBar by viewModel.useMaterialNavBar.collectAsState()
    val fabBottomMargin by animateDpAsState(
        targetValue = if (useMaterialNavBar) 96.dp else 16.dp,
        label = "foldersFabBottomMargin"
    )

    // Precompute O(N) category, folder, and archive summaries off the main thread
    // so opening Folders or navigating back never blocks a frame on sorting allItems.
    val directoryIndex by produceState(
        initialValue = remember { FoldersDirectoryIndex(emptyMap(), emptyMap(), FolderGridSummary(0, emptyList())) },
        allItems
    ) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            buildFoldersDirectoryIndex(allItems)
        }
    }

    val shareDownloadProgress by viewModel.shareDownloadProgress.collectAsState()
    if (shareDownloadProgress != null) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text(stringResource(R.string.folders_screen_preparing_share), fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.folders_screen_downloading_the_saved_media_so_it_can_be_shared))
                    LinearProgressIndicator(
                        progress = { shareDownloadProgress ?: 0f },
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            },
            confirmButton = {}
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
    AnimatedContent(
        targetState = activeBrowseFolder,
        transitionSpec = {
            if (targetState != null) {
                // Slide in to browse items
                slideInHorizontally { it } + fadeIn() togetherWith slideOutHorizontally { -it } + fadeOut()
            } else {
                // Slide out back to list
                slideInHorizontally { -it } + fadeIn() togetherWith slideOutHorizontally { it } + fadeOut()
            }
        },
        label = "folders_navigation"
    ) { browseFolder ->
        if (browseFolder != null) {
            // FOLDER BROWSER VIEW
            FolderContentsScreen(
                folderName = browseFolder,
                viewModel = viewModel,
                onBack = { activeBrowseFolder = null },
                hazeState = hazeState,
                onItemClick = onItemClick,
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = animatedVisibilityScope,
                hasBottomBar = (onOpenFolder == null)
            )
        } else {
            // MAIN FOLDERS DIRECTORY LIST VIEW
            val rootBlurSettings = LocalCobaltBlurSettings.current
            val rootUseBlur = rememberCobaltBlurEnabled(rootBlurSettings)
            val density = LocalDensity.current
            Box(modifier = Modifier.fillMaxSize()) {
                Scaffold(
                    modifier = Modifier
                        .fillMaxSize()
                        .nestedScroll(pullToSearchState.nestedScrollConnection),
                    topBar = {
                        TopAppBar(
                            title = {
                                Text(
                                    text = stringResource(R.string.folders_screen_folders),
                                    style = MaterialTheme.typography.displaySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.background
                            )
                        )
                    },
                    containerColor = MaterialTheme.colorScheme.background
                ) { innerPadding ->
                    val pinnedFolders = remember(customFolderEntities, folderSearchQuery) {
                        customFolderEntities.filter {
                            it.isPinned && it.name.contains(folderSearchQuery, ignoreCase = true)
                        }
                    }
                    val otherFolders = remember(customFolderEntities, folderSearchQuery) {
                        customFolderEntities.filter {
                            !it.isPinned && it.name.contains(folderSearchQuery, ignoreCase = true)
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .cobaltHazeSource(state = gridHazeState, enabled = rootUseBlur)
                            .padding(innerPadding)
                            .clipToBounds()
                    ) {
                        if (pullToSearchState.searchVisible) {
                            FoldersPullSearchBar(
                                state = pullToSearchState,
                                query = folderSearchQuery,
                                onQueryChange = { folderSearchQuery = it },
                                onClose = { pullToSearchState.close { folderSearchQuery = "" } },
                                modifier = Modifier.zIndex(1f)
                            )
                        }

                        val searchInset = if (pullToSearchState.isActive) pullToSearchState.searchSpace else 0.dp
                        val searchInsetPx = with(density) { searchInset.toPx() }
                        LazyVerticalGrid(
                            state = gridState,
                            columns = GridCells.Fixed(6),
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("folders_grid")
                                .padding(top = searchInset)
                                .graphicsLayer {
                                    val dy = pullToSearchState.pullOffset - searchInsetPx
                                    if (dy != 0f) translationY = dy
                                }
                                .padding(horizontal = 16.dp),
                            contentPadding = PaddingValues(bottom = if (useMaterialNavBar) 168.dp else 100.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                        if (folderSearchQuery.isBlank()) {
                            // System Built-in Categories Section
                            item(
                                key = "header_system",
                                span = { androidx.compose.foundation.lazy.grid.GridItemSpan(6) },
                                contentType = "section_header"
                            ) {
                                Text(
                                    text = stringResource(R.string.folders_screen_system_categories),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                                )
                            }

                            items(
                                count = SavedItemType.entries.size,
                                key = { "sys_${SavedItemType.entries[it].name}" },
                                span = { androidx.compose.foundation.lazy.grid.GridItemSpan(2) },
                                contentType = { "system_category" }
                            ) { index ->
                            val type = SavedItemType.entries[index]
                            val summary = directoryIndex.byCategory[type]
                            val iconResId = when (type) {
                                SavedItemType.LINK -> R.drawable.ic_custom_link
                                SavedItemType.IMAGE -> R.drawable.ic_custom_image
                                SavedItemType.VIDEO, SavedItemType.MEDIA -> R.drawable.ic_custom_video
                                SavedItemType.CODE -> R.drawable.ic_custom_code
                                SavedItemType.TEXT -> R.drawable.ic_custom_text
                                SavedItemType.AUDIO -> R.drawable.ic_custom_voice
                            }
                            var showCategoryMenu by remember { mutableStateOf(false) }
                            val isCategoryLocked = type.name in lockedCategories
                            Box(contentAlignment = Alignment.TopCenter) {
                                SystemCategoryCard(
                                    name = stringResource(type.labelResource),
                                    count = summary?.count ?: 0,
                                    iconResId = iconResId,
                                    accentColor = type.categoryColor,
                                    recentItems = summary?.recentItems ?: emptyList(),
                                    isLocked = isCategoryLocked,
                                    onLongClick = { showCategoryMenu = true },
                                    onClick = {
                                        val locked = lockState.isPinConfigured && !lockState.isSessionUnlocked && isCategoryLocked
                                        if (locked) pendingUnlockFolder = type.displayName
                                        else onOpenFolder?.invoke(type.displayName) ?: run { activeBrowseFolder = type.displayName }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                CobaltOriginPopupMenu(
                                    expanded = showCategoryMenu,
                                    onDismissRequest = { showCategoryMenu = false },
                                    alignment = Alignment.TopCenter,
                                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0f),
                                    hazeState = gridHazeState,
                                    blurSettings = popupBlurSettings,
                                    useBlur = popupUseBlur,
                                    verticalOffset = 44.dp,
                                    width = 212.dp,
                                ) {
                                    com.hanan_bhatti.cobalt.ui.components.common.CobaltCleanMenuItem(
                                        label = if (isCategoryLocked) "Unlock category" else "Lock category",
                                        iconRes = if (isCategoryLocked) R.drawable.ic_custom_unlock else R.drawable.ic_custom_lock,
                                        accentColor = if (isCategoryLocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        selected = isCategoryLocked,
                                        onClick = {
                                            showCategoryMenu = false
                                            if (!lockState.isPinConfigured) {
                                                viewModel.showToast(setPinFirstText)
                                            } else if (viewModel.requiresVaultUnlockToLock()) {
                                                pendingLockAction = { viewModel.setCategoryLocked(type, !isCategoryLocked) }
                                            } else {
                                                viewModel.setCategoryLocked(type, !isCategoryLocked)
                                            }
                                        },
                                    )
                                    com.hanan_bhatti.cobalt.ui.components.common.CobaltCleanMenuItem(
                                        label = "Hide all items",
                                        iconRes = R.drawable.ic_custom_eye_slash,
                                        accentColor = MaterialTheme.colorScheme.onSurface,
                                        onClick = {
                                            showCategoryMenu = false
                                            if (viewModel.requiresVaultUnlockToLock()) {
                                                pendingLockAction = { viewModel.setCategoryItemsHidden(type, true) }
                                            } else {
                                                viewModel.setCategoryItemsHidden(type, true)
                                            }
                                        },
                                    )
                                    com.hanan_bhatti.cobalt.ui.components.common.CobaltCleanMenuItem(
                                        label = "Unhide all items",
                                        iconRes = R.drawable.ic_custom_eye,
                                        accentColor = MaterialTheme.colorScheme.onSurface,
                                        onClick = {
                                            showCategoryMenu = false
                                            if (viewModel.requiresVaultUnlockToLock()) {
                                                pendingLockAction = { viewModel.setCategoryItemsHidden(type, false) }
                                            } else {
                                                viewModel.setCategoryItemsHidden(type, false)
                                            }
                                        },
                                    )
                                }
                            }
                        }
                        }

                        // Pinned Folders Section
                        if (pinnedFolders.isNotEmpty()) {
                            item(
                                key = "header_pinned",
                                span = { androidx.compose.foundation.lazy.grid.GridItemSpan(6) },
                                contentType = "section_header"
                            ) {
                                Text(
                                    text = stringResource(R.string.folders_screen_pinned_folders),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.padding(top = 16.dp, bottom = 4.dp)
                                )
                            }

                            items(
                                pinnedFolders.size,
                                key = { "pinned_${pinnedFolders[it].name}" },
                                span = { androidx.compose.foundation.lazy.grid.GridItemSpan(3) },
                                contentType = { "pinned_folder" }
                            ) { index ->
                                val folder = pinnedFolders[index]
                                val summary = directoryIndex.byFolder[folder.name]
                                var showFolderMenu by remember { mutableStateOf(false) }
                                val isFolderLocked = folder.name in lockedFolders
                                Box(contentAlignment = Alignment.TopEnd) {
                                    PinnedFolderCard(
                                        folder = folder,
                                        count = summary?.count ?: 0,
                                        recentItems = summary?.recentItems ?: emptyList(),
                                        isLocked = isFolderLocked,
                                        onClick = {
                                            val locked = lockState.isPinConfigured && !lockState.isSessionUnlocked && isFolderLocked
                                            if (locked) pendingUnlockFolder = folder.name
                                            else onOpenFolder?.invoke(folder.name) ?: run { activeBrowseFolder = folder.name }
                                        },
                                        onCustomize = { showFolderMenu = true },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    FolderActionPopupMenu(
                                        expanded = showFolderMenu,
                                        isLocked = isFolderLocked,
                                        hazeState = gridHazeState,
                                        blurSettings = popupBlurSettings,
                                        useBlur = popupUseBlur,
                                        verticalOffset = 44.dp,
                                        onDismiss = { showFolderMenu = false },
                                        onEdit = {
                                            showFolderMenu = false
                                            folderToCustomize = folder
                                        },
                                        onToggleLock = {
                                            showFolderMenu = false
                                            if (!lockState.isPinConfigured) {
                                                viewModel.showToast(setPinFirstText)
                                            } else if (viewModel.requiresVaultUnlockToLock()) {
                                                pendingLockAction = { viewModel.setFolderLocked(folder.name, !isFolderLocked) }
                                            } else {
                                                viewModel.setFolderLocked(folder.name, !isFolderLocked)
                                            }
                                        },
                                        onHideAll = {
                                            showFolderMenu = false
                                            if (viewModel.requiresVaultUnlockToLock()) {
                                                pendingLockAction = { viewModel.setFolderItemsHidden(folder.name, true) }
                                            } else {
                                                viewModel.setFolderItemsHidden(folder.name, true)
                                            }
                                        },
                                        onUnhideAll = {
                                            showFolderMenu = false
                                            if (viewModel.requiresVaultUnlockToLock()) {
                                                pendingLockAction = { viewModel.setFolderItemsHidden(folder.name, false) }
                                            } else {
                                                viewModel.setFolderItemsHidden(folder.name, false)
                                            }
                                        },
                                        onDelete = {
                                            showFolderMenu = false
                                            if (isFolderLocked && viewModel.requiresVaultUnlockToLock()) {
                                                pendingLockAction = { folderToDelete = folder }
                                            } else {
                                                folderToDelete = folder
                                            }
                                        },
                                    )
                                }
                            }
                        }

                        // Custom Folders Directory Section
                        item(
                            key = "header_custom",
                            span = { androidx.compose.foundation.lazy.grid.GridItemSpan(6) },
                            contentType = "section_header"
                        ) {
                            Text(
                                text = stringResource(R.string.folders_screen_custom_folders),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.padding(top = 16.dp, bottom = 4.dp)
                            )
                        }

                        if (otherFolders.isEmpty() && pinnedFolders.isEmpty()) {
                            item(
                                key = "folders_empty",
                                span = { androidx.compose.foundation.lazy.grid.GridItemSpan(6) },
                                contentType = "empty_state"
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(32.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        com.hanan_bhatti.cobalt.ui.components.common.ExpressiveEmptyStateBadge(
                                            iconRes = R.drawable.ic_custom_folder,
                                            polygon = MaterialShapes.Clover4Leaf,
                                            badgeSize = 80.dp,
                                            iconSize = 32.dp,
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = stringResource(R.string.folders_screen_no_custom_folders_yet),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                }
                            }
                        } else {
                            items(
                                otherFolders.size,
                                key = { "other_${otherFolders[it].name}" },
                                span = { androidx.compose.foundation.lazy.grid.GridItemSpan(6) },
                                contentType = { "folder_row" }
                            ) { index ->
                                val folder = otherFolders[index]
                                val summary = directoryIndex.byFolder[folder.name]
                                var showFolderMenu by remember { mutableStateOf(false) }
                                val isFolderLocked = folder.name in lockedFolders
                                Box(contentAlignment = Alignment.TopEnd) {
                                    FolderDirectoryItem(
                                        folder = folder,
                                        count = summary?.count ?: 0,
                                        recentItems = summary?.recentItems ?: emptyList(),
                                        isLocked = isFolderLocked,
                                        onClick = {
                                            val locked = lockState.isPinConfigured && !lockState.isSessionUnlocked && isFolderLocked
                                            if (locked) pendingUnlockFolder = folder.name
                                            else onOpenFolder?.invoke(folder.name) ?: run { activeBrowseFolder = folder.name }
                                        },
                                        onCustomize = { showFolderMenu = true },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    FolderActionPopupMenu(
                                        expanded = showFolderMenu,
                                        isLocked = isFolderLocked,
                                        hazeState = gridHazeState,
                                        blurSettings = popupBlurSettings,
                                        useBlur = popupUseBlur,
                                        verticalOffset = 48.dp,
                                        onDismiss = { showFolderMenu = false },
                                        onEdit = {
                                            showFolderMenu = false
                                            folderToCustomize = folder
                                        },
                                        onToggleLock = {
                                            showFolderMenu = false
                                            if (!lockState.isPinConfigured) {
                                                viewModel.showToast(setPinFirstText)
                                            } else if (viewModel.requiresVaultUnlockToLock()) {
                                                pendingLockAction = { viewModel.setFolderLocked(folder.name, !isFolderLocked) }
                                            } else {
                                                viewModel.setFolderLocked(folder.name, !isFolderLocked)
                                            }
                                        },
                                        onHideAll = {
                                            showFolderMenu = false
                                            if (viewModel.requiresVaultUnlockToLock()) {
                                                pendingLockAction = { viewModel.setFolderItemsHidden(folder.name, true) }
                                            } else {
                                                viewModel.setFolderItemsHidden(folder.name, true)
                                            }
                                        },
                                        onUnhideAll = {
                                            showFolderMenu = false
                                            if (viewModel.requiresVaultUnlockToLock()) {
                                                pendingLockAction = { viewModel.setFolderItemsHidden(folder.name, false) }
                                            } else {
                                                viewModel.setFolderItemsHidden(folder.name, false)
                                            }
                                        },
                                        onDelete = {
                                            showFolderMenu = false
                                            if (isFolderLocked && viewModel.requiresVaultUnlockToLock()) {
                                                pendingLockAction = { folderToDelete = folder }
                                            } else {
                                                folderToDelete = folder
                                            }
                                        },
                                    )
                                }
                            }
                        }

                        // Archive Section
                        item(
                            key = "archive_spacer",
                            span = { androidx.compose.foundation.lazy.grid.GridItemSpan(6) },
                            contentType = "spacer"
                        ) {
                            Spacer(modifier = Modifier.height(16.dp))
                        }
                        item(
                            key = "archive_card",
                            span = { androidx.compose.foundation.lazy.grid.GridItemSpan(6) },
                            contentType = "archive_row"
                        ) {
                            ArchiveCategoryCard(
                                name = stringResource(R.string.folders_archive_title),
                                count = directoryIndex.archive.count,
                                recentItems = directoryIndex.archive.recentItems,
                                onClick = { onOpenFolder?.invoke("Archive") ?: run { activeBrowseFolder = "Archive" } },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                }
            }
        }

                val blurSettings = LocalCobaltBlurSettings.current
                val useBlurGrid = rememberCobaltBlurEnabled(blurSettings)
                val folderFabSurface = cobaltBlurSurfaceColor(CobaltBlurSurfaceRole.CHROME)
                val folderFabModifier = Modifier
                    .testTag("fab_create_folder")
                    .size(56.dp)
                    .cobaltBlurSurface(
                        hazeState = gridHazeState,
                        shape = CircleShape,
                        role = CobaltBlurSurfaceRole.CHROME,
                        surfaceColor = folderFabSurface,
                        settings = blurSettings,
                        enabled = useBlurGrid
                    )

                val folderInteractionSource = remember { MutableInteractionSource() }
                val navInsets = androidx.compose.foundation.layout.WindowInsets.navigationBars
                val bottomPadding = navInsets.asPaddingValues().calculateBottomPadding()
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(bottom = bottomPadding)
                        .padding(bottom = fabBottomMargin, end = 16.dp)
                ) {
                    FloatingActionButton(
                        onClick = { showAddFolderDialog = true },
                        shape = CircleShape,
                        interactionSource = folderInteractionSource,
                        elevation = FloatingActionButtonDefaults.elevation(
                            defaultElevation = 0.dp,
                            pressedElevation = 0.dp,
                            focusedElevation = 0.dp,
                            hoveredElevation = 0.dp
                        ),
                        containerColor = if (useBlurGrid) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        modifier = folderFabModifier
                            .bounceClick(folderInteractionSource)
                            .clip(CircleShape)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_custom_add_folder),
                            contentDescription = stringResource(R.string.folders_screen_a11y_new_folder),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }
    }

    pendingUnlockFolder?.let { folderToOpen ->
        val allowBio = bioEnabled && !(lockState.isDecoyConfigured && disableBioWithDecoy)
        com.hanan_bhatti.cobalt.ui.components.security.VaultUnlockDialog(
            viewModel = viewModel,
            biometricAllowed = allowBio,
            title = "Unlock $folderToOpen",
            onDismiss = { pendingUnlockFolder = null },
            onUnlocked = {
                val target = pendingUnlockFolder
                pendingUnlockFolder = null
                if (target != null) {
                    onOpenFolder?.invoke(target) ?: run { activeBrowseFolder = target }
                }
            },
        )
    }

    // Add Custom Folder Dialog
    com.hanan_bhatti.cobalt.ui.components.archive.FolderBottomSheet(
        isVisible = showAddFolderDialog,
        onDismiss = { resetNewFolderFields() },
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
                resetNewFolderFields()
            }
        },
        useBlur = rememberCobaltBlurEnabled(),
        hazeState = gridHazeState,
        existingFolderNames = customFolders
    )

    // Customize Folder Dialog/Sheet (Aesthetics Customizer)
    if (folderToCustomize != null) {
        FolderCustomizerDialog(
            folder = folderToCustomize!!,
            viewModel = viewModel,
            onDismiss = { folderToCustomize = null },
            hazeState = gridHazeState
        )
    }

    folderToDelete?.let { target ->
        com.hanan_bhatti.cobalt.ui.components.common.ExpressiveConfirmationDialog(
            onDismissRequest = { folderToDelete = null },
            title = "Delete \"${target.name}\"?",
            message = "Items inside this folder will stay in your archive.",
            confirmButtonText = "Delete",
            onConfirm = {
                folderToDelete = null
                viewModel.deleteFolder(target.name)
            },
            dismissButtonText = stringResource(R.string.common_cancel),
            isDestructive = true,
        )
    }

    pendingLockAction?.let { _ ->
        val allowBio = bioEnabled && !(lockState.isDecoyConfigured && disableBioWithDecoy)
        com.hanan_bhatti.cobalt.ui.components.security.VaultUnlockDialog(
            viewModel = viewModel,
            biometricAllowed = allowBio,
            onDismiss = { pendingLockAction = null },
            onUnlocked = {
                val action = pendingLockAction
                pendingLockAction = null
                action?.invoke()
            },
        )
    }

    val seenExploreTips by viewModel.seenExploreTips.collectAsState()
    val seenWhatsNewKeys by viewModel.seenWhatsNewKeys.collectAsState()
    val foldersWhatsNew = remember { WhatsNewCatalog.entryFor(WhatsNewCatalog.SCREEN_FOLDERS) }
    val showFoldersWhatsNew = AppFeatureFlags.whatsNew &&
        foldersWhatsNew != null &&
        foldersWhatsNew.key !in seenWhatsNewKeys

    if (foldersWhatsNew != null) {
        KoboldWhatsNewOverlay(
            visible = showFoldersWhatsNew,
            eyebrow = foldersWhatsNew.eyebrow,
            title = foldersWhatsNew.title,
            body = foldersWhatsNew.body,
            demo = foldersWhatsNew.demo,
            bottomBarPadding = 108.dp,
            onDismiss = { viewModel.markWhatsNewSeen(foldersWhatsNew.key) }
        )
    }

    KoboldExploreSpotlightOverlay(
        visible = AppFeatureFlags.exploreTips && !showFoldersWhatsNew && "folders" !in seenExploreTips,
        eyebrow = "TIP · FOLDERS",
        title = "Organize your way.",
        body = "Group saved items into custom folders, pin favorites to the top, and browse archived items cleanly.",
        bottomBarPadding = 108.dp,
        onDismiss = { viewModel.markExploreTipSeen("folders") }
    )
    }
}


@Composable
private fun ArchiveCategoryCard(
    name: String,
    count: Int,
    recentItems: List<SavedItem>,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val isDark = com.hanan_bhatti.cobalt.ui.theme.LocalIsDarkTheme.current
    val containerColor = if (isDark) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.surfaceContainerLowest
    val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.45f else 0.55f)

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .height(78.dp)
            .bounceClick(interactionSource)
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 14.dp, vertical = 12.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                ArchiveBoxBadge(recentItems = recentItems)

                Spacer(modifier = Modifier.width(14.dp))

                Column {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = pluralStringResource(R.plurals.folders_archived_item_count, count, count),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Icon(
                painter = painterResource(id = R.drawable.ic_custom_chevron_right),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Immutable
private data class FolderGridSummary(
    val count: Int,
    val recentItems: List<SavedItem>
)

@Immutable
private data class FoldersDirectoryIndex(
    val byCategory: Map<SavedItemType, FolderGridSummary>,
    val byFolder: Map<String, FolderGridSummary>,
    val archive: FolderGridSummary
)

private fun buildFoldersDirectoryIndex(allItems: List<SavedItem>): FoldersDirectoryIndex {
    val sorted = allItems.sortedByDescending { it.timestamp }

    val categoryCounts = java.util.EnumMap<SavedItemType, Int>(SavedItemType::class.java)
    val categoryRecents = java.util.EnumMap<SavedItemType, MutableList<SavedItem>>(SavedItemType::class.java)

    val folderCounts = HashMap<String, Int>()
    val folderActiveRecents = HashMap<String, MutableList<SavedItem>>()
    val folderFallbackRecents = HashMap<String, MutableList<SavedItem>>()

    var archiveCount = 0
    val archiveRecents = ArrayList<SavedItem>(2)

    for (item in sorted) {
        if (item.isArchived) {
            archiveCount++
            if (archiveRecents.size < 2) archiveRecents.add(item)
        } else {
            val t = item.type
            categoryCounts[t] = (categoryCounts[t] ?: 0) + 1
            val list = categoryRecents.getOrPut(t) { ArrayList(4) }
            if (list.size < 4) list.add(item)
        }

        for (folderName in item.folders) {
            folderCounts[folderName] = (folderCounts[folderName] ?: 0) + 1
            if (!item.isArchived) {
                val activeList = folderActiveRecents.getOrPut(folderName) { ArrayList(4) }
                if (activeList.size < 4) activeList.add(item)
            }
            val fallbackList = folderFallbackRecents.getOrPut(folderName) { ArrayList(4) }
            if (fallbackList.size < 4) fallbackList.add(item)
        }
    }

    val byCategory = SavedItemType.entries.associateWith { type ->
        FolderGridSummary(
            count = categoryCounts[type] ?: 0,
            recentItems = categoryRecents[type] ?: emptyList()
        )
    }

    val byFolder = HashMap<String, FolderGridSummary>(folderCounts.size)
    for ((name, total) in folderCounts) {
        val active = folderActiveRecents[name]
        val recents = if (!active.isNullOrEmpty()) active else (folderFallbackRecents[name] ?: emptyList())
        byFolder[name] = FolderGridSummary(count = total, recentItems = recents)
    }

    return FoldersDirectoryIndex(
        byCategory = byCategory,
        byFolder = byFolder,
        archive = FolderGridSummary(count = archiveCount, recentItems = archiveRecents)
    )
}

@Composable
private fun FolderActionPopupMenu(
    expanded: Boolean,
    isLocked: Boolean,
    hazeState: dev.chrisbanes.haze.HazeState,
    blurSettings: CobaltBlurSettings,
    useBlur: Boolean,
    verticalOffset: androidx.compose.ui.unit.Dp,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onToggleLock: () -> Unit,
    onHideAll: () -> Unit,
    onUnhideAll: () -> Unit,
    onDelete: () -> Unit,
) {
    CobaltOriginPopupMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        alignment = Alignment.TopEnd,
        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(1f, 0f),
        hazeState = hazeState,
        blurSettings = blurSettings,
        useBlur = useBlur,
        verticalOffset = verticalOffset,
        width = 224.dp,
    ) {
        com.hanan_bhatti.cobalt.ui.components.common.CobaltCleanMenuItem(
            label = "Edit & customize",
            iconRes = R.drawable.ic_custom_edit,
            accentColor = MaterialTheme.colorScheme.onSurface,
            onClick = onEdit,
        )
        com.hanan_bhatti.cobalt.ui.components.common.CobaltCleanMenuItem(
            label = if (isLocked) "Unlock folder" else "Lock folder",
            iconRes = if (isLocked) R.drawable.ic_custom_unlock else R.drawable.ic_custom_lock,
            accentColor = if (isLocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            selected = isLocked,
            onClick = onToggleLock,
        )
        com.hanan_bhatti.cobalt.ui.components.common.CobaltCleanMenuItem(
            label = "Hide all items",
            iconRes = R.drawable.ic_custom_eye_slash,
            accentColor = MaterialTheme.colorScheme.onSurface,
            onClick = onHideAll,
        )
        com.hanan_bhatti.cobalt.ui.components.common.CobaltCleanMenuItem(
            label = "Unhide all items",
            iconRes = R.drawable.ic_custom_eye,
            accentColor = MaterialTheme.colorScheme.onSurface,
            onClick = onUnhideAll,
        )
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
        )
        com.hanan_bhatti.cobalt.ui.components.common.CobaltCleanMenuItem(
            label = "Delete folder",
            iconRes = R.drawable.ic_custom_delete,
            accentColor = MaterialTheme.colorScheme.error,
            isDestructive = true,
            onClick = onDelete,
        )
    }
}

