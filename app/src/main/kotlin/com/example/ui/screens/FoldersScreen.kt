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

import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.example.ui.components.bounceClick
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
import androidx.compose.ui.draw.rotate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import com.example.util.ItemTitleResolver
import com.example.util.displayTitle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.painterResource
import com.example.R
import com.example.ui.labelResource
import com.example.data.local.CustomFolderEntity
import com.example.data.model.SavedItem
import com.example.data.model.SavedItemType
import com.example.data.model.getBestImagePath
import coil.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale
import com.example.ui.components.bounceClick
import com.example.ui.viewmodel.CobaltViewModel
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import com.example.ui.components.LocalCobaltBlurSettings
import com.example.ui.components.cobaltHazeEffect
import com.example.utils.DevicePerformance
import com.example.ui.theme.DefaultFolderColor
import com.example.ui.theme.toThemeColor
import com.example.ui.theme.CategoryLink
import com.example.ui.theme.CategoryImage
import com.example.ui.theme.CategoryVideo
import com.example.ui.theme.CategoryText
import com.example.ui.theme.CategoryCode
import com.example.ui.theme.CategoryAudio
import com.example.ui.theme.CategoryMedia

// Preset Palette of aesthetic Pastel/Vibrant Colors
val folderPresetColors = listOf(
    "#FF6B6B" to R.string.folder_color_coral_rose,
    "#FF8E53" to R.string.folder_color_peach_sun,
    "#FFA800" to R.string.folder_color_soft_gold,
    "#4CAF50" to R.string.folder_color_emerald_sage,
    "#00BFA5" to R.string.folder_color_minty_teal,
    "#29B6F6" to R.string.folder_color_ice_blue,
    "#5C6BC0" to R.string.folder_color_royal_indigo,
    "#BA68C8" to R.string.folder_color_lavender_dream,
    "#D81B60" to R.string.folder_color_crimson_berry,
    "#78909C" to R.string.folder_color_slate_silver,
    "#F06292" to R.string.folder_color_flamingo_pink,
    "#FF8A65" to R.string.folder_color_terra_cotta,
    "#FFD54F" to R.string.folder_color_golden_silk,
    "#AED581" to R.string.folder_color_matcha_green,
    "#4DB6AC" to R.string.folder_color_ocean_mist,
    "#4DD0E1" to R.string.folder_color_crystal_cyan,
    "#7986CB" to R.string.folder_color_twilight_blue,
    "#9FA8DA" to R.string.folder_color_periwinkle_sky,
    "#8D6E63" to R.string.folder_color_cocoa_bean,
    "#BCAAA4" to R.string.folder_color_desert_sand
)

// Preset Palette of standard premium Icons (Curated 20-icon set)
val folderPresetIcons = listOf(
    "folder",
    "star",
    "bookmark",
    "idea",
    "checklist",
    "vault",
    "tools",
    "heart",
    "work",
    "school",
    "code",
    "book",
    "home",
    "shopping",
    "globe",
    "music",
    "movie",
    "image",
    "archive",
    "lock"
)

fun parseHexColor(hex: String?, defaultColor: Color = DefaultFolderColor, isDark: Boolean = false): Color {
    if (hex.isNullOrBlank()) return defaultColor.toThemeColor(isDark)
    return try {
        Color(android.graphics.Color.parseColor(hex)).toThemeColor(isDark)
    } catch (e: Exception) {
        defaultColor.toThemeColor(isDark)
    }
}

fun getFolderIconRes(iconName: String?): Int {
    return when (iconName) {
        "folder" -> R.drawable.ic_custom_folder
        "star" -> R.drawable.ic_custom_star
        "bookmark" -> R.drawable.ic_custom_bookmark
        "idea" -> R.drawable.ic_custom_idea
        "checklist", "check", "project" -> R.drawable.ic_custom_checklist
        "vault" -> R.drawable.ic_custom_vault
        "tools" -> R.drawable.ic_custom_tools
        "heart" -> R.drawable.ic_custom_heart
        "work" -> R.drawable.ic_custom_work
        "school", "study" -> R.drawable.ic_custom_school
        "code" -> R.drawable.ic_custom_code
        "book", "text", "document" -> R.drawable.ic_custom_text
        "home" -> R.drawable.ic_custom_home
        "shopping" -> R.drawable.ic_custom_shopping
        "globe", "travel" -> R.drawable.ic_custom_globe
        "music" -> R.drawable.ic_custom_music
        "movie" -> R.drawable.ic_custom_movie
        "image", "gallery" -> R.drawable.ic_custom_image
        "archive" -> R.drawable.ic_custom_archive
        "lock" -> R.drawable.ic_custom_lock
        "pin" -> R.drawable.ic_custom_pin
        "link" -> R.drawable.ic_custom_link
        "key" -> R.drawable.ic_custom_key
        "mail" -> R.drawable.ic_custom_mail
        "video" -> R.drawable.ic_custom_video
        "voice", "audio" -> R.drawable.ic_custom_voice
        "ai", "ocr" -> R.drawable.ic_custom_ocr
        "quote" -> R.drawable.ic_custom_quote
        "import" -> R.drawable.ic_custom_import
        "export" -> R.drawable.ic_custom_export
        else -> R.drawable.ic_custom_folder
    }
}

@Composable
fun FolderIcon(
    iconName: String?,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary
) {
    Icon(
        painter = painterResource(id = getFolderIconRes(iconName)),
        contentDescription = null,
        tint = tint,
        modifier = modifier
    )
}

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

    val isDark = com.example.ui.theme.LocalIsDarkTheme.current
    val gridHazeState = remember { HazeState() }

    var activeBrowseFolder by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(activeBrowseFolder) { viewModel.dismissUndoForNavigation() }

    val activeDetailItem by viewModel.activeDetailItem.collectAsState()

    BackHandler(enabled = activeBrowseFolder != null && activeDetailItem == null) {
        activeBrowseFolder = null
    }
    var folderToCustomize by remember { mutableStateOf<CustomFolderEntity?>(null) }

    var showAddFolderDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }

    var folderSearchQuery by remember { mutableStateOf("") }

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

    val context = LocalContext.current
    val forceDisableBlur by viewModel.forceDisableBlur.collectAsState()
    val blurRadius by viewModel.blurRadius.collectAsState()
    val blurOpacity by viewModel.blurOpacity.collectAsState()
    val useMaterialNavBar by viewModel.useMaterialNavBar.collectAsState()
    val fabBottomMargin by animateDpAsState(
        targetValue = if (useMaterialNavBar) 96.dp else 16.dp,
        label = "foldersFabBottomMargin"
    )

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
            FolderContentsBrowser(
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
            val mainScrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
            Box(modifier = Modifier.fillMaxSize()) {
                Scaffold(
                    modifier = Modifier
                        .fillMaxSize()
                        .nestedScroll(mainScrollBehavior.nestedScrollConnection),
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
                            ),
                            scrollBehavior = mainScrollBehavior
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

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        OutlinedTextField(
                            value = folderSearchQuery,
                            onValueChange = { folderSearchQuery = it },
                            placeholder = { Text(stringResource(R.string.folders_screen_search_folders), style = MaterialTheme.typography.bodyMedium) },
                            leadingIcon = {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_custom_search),
                                    contentDescription = stringResource(R.string.folders_screen_a11y_search_icon),
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            trailingIcon = {
                                if (folderSearchQuery.isNotEmpty()) {
                                    IconButton(onClick = { folderSearchQuery = "" }) {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_custom_close),
                                            contentDescription = stringResource(R.string.folders_screen_a11y_clear_search),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                                focusedIndicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                                unfocusedIndicatorColor = Color.Transparent
                            )
                        )

                        androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                            columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(2),
                            modifier = Modifier
                                .fillMaxSize()
                                .hazeSource(state = gridHazeState)
                                .padding(horizontal = 16.dp),
                            contentPadding = PaddingValues(bottom = if (useMaterialNavBar) 168.dp else 100.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                        if (folderSearchQuery.isBlank()) {
                            // System Built-in Categories Section
                            item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(2) }) {
                                Text(
                                    text = stringResource(R.string.folders_screen_system_categories),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                                )
                            }

                            items(SavedItemType.entries.size) { index ->
                            val type = SavedItemType.entries[index]
                            val count = remember(allItems) {
                                allItems.count { it.type == type && !it.isArchived }
                            }
                            val iconResId = when (type) {
                                SavedItemType.LINK -> R.drawable.ic_custom_link
                                SavedItemType.IMAGE -> R.drawable.ic_custom_image
                                SavedItemType.VIDEO, SavedItemType.MEDIA -> R.drawable.ic_custom_video
                                SavedItemType.CODE -> R.drawable.ic_custom_code
                                SavedItemType.TEXT -> R.drawable.ic_custom_text
                                SavedItemType.AUDIO -> R.drawable.ic_custom_voice
                            }
                            SystemCategoryCard(
                                name = stringResource(type.labelResource),
                                count = count,
                                iconResId = iconResId,
                                onClick = { onOpenFolder?.invoke(type.displayName) ?: run { activeBrowseFolder = type.displayName } },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        }

                        // Pinned Folders Section
                        if (pinnedFolders.isNotEmpty()) {
                            item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(2) }) {
                                Text(
                                    text = stringResource(R.string.folders_screen_pinned_folders),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.padding(top = 16.dp, bottom = 4.dp)
                                )
                            }

                            items(pinnedFolders.size, key = { "pinned_${pinnedFolders[it].name}" }) { index ->
                                val folder = pinnedFolders[index]
                                val count = remember(allItems) {
                                    allItems.count { it.folders.contains(folder.name) }
                                }
                                PinnedFolderCard(
                                    folder = folder,
                                    count = count,
                                    onClick = { onOpenFolder?.invoke(folder.name) ?: run { activeBrowseFolder = folder.name } },
                                    onCustomize = { folderToCustomize = folder },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        // Custom Folders Directory Section
                        item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(2) }) {
                            Text(
                                text = stringResource(R.string.folders_screen_custom_folders),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.padding(top = 16.dp, bottom = 4.dp)
                            )
                        }

                        if (otherFolders.isEmpty() && pinnedFolders.isEmpty()) {
                            item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(2) }) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(32.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        com.example.ui.components.ExpressiveEmptyStateBadge(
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
                                span = { androidx.compose.foundation.lazy.grid.GridItemSpan(2) }
                            ) { index ->
                                val folder = otherFolders[index]
                                val count = remember(allItems) {
                                    allItems.count { it.folders.contains(folder.name) }
                                }
                                FolderDirectoryItem(
                                    folder = folder,
                                    count = count,
                                    onClick = { onOpenFolder?.invoke(folder.name) ?: run { activeBrowseFolder = folder.name } },
                                    onCustomize = { folderToCustomize = folder },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        // Archive Section
                        item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(2) }) {
                            Spacer(modifier = Modifier.height(16.dp))
                        }
                        item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(2) }) {
                            val archiveCount = remember(allItems) {
                                allItems.count { it.isArchived }
                            }
                            SystemCategoryCard(
                                name = "Archive",
                                count = archiveCount,
                                iconResId = com.example.R.drawable.ic_custom_archive,
                                onClick = { onOpenFolder?.invoke("Archive") ?: run { activeBrowseFolder = "Archive" } },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                }
            }
        }

                val blurSettings = LocalCobaltBlurSettings.current
                val useBlurGrid = DevicePerformance.isDeviceCapableOfBlur(context) && blurSettings.enabled
                val folderFabSurface = MaterialTheme.colorScheme.surfaceContainerHigh
                val folderFabModifier = if (useBlurGrid) {
                    Modifier
                        .testTag("fab_create_folder")
                        .size(56.dp)
                        .clip(CircleShape)
                        .cobaltHazeEffect(
                            hazeState = gridHazeState,
                            surfaceColor = folderFabSurface,
                            settings = blurSettings
                        )
                } else {
                    Modifier
                        .testTag("fab_create_folder")
                        .size(56.dp)
                        .clip(CircleShape)
                }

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

    // Add Custom Folder Dialog
    com.example.ui.components.FolderBottomSheet(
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
        useBlur = false,
        hazeState = null,
        existingFolderNames = customFolders
    )

    // Customize Folder Dialog/Sheet (Aesthetics Customizer)
    if (folderToCustomize != null) {
        FolderCustomizerDialog(
            folder = folderToCustomize!!,
            viewModel = viewModel,
            onDismiss = { folderToCustomize = null }
        )
    }
}

@Composable
fun SystemCategoryCard(
    name: String,
    count: Int,
    iconResId: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val isDark = com.example.ui.theme.LocalIsDarkTheme.current
    val baseColor = when (name) {
        "Links" -> CategoryLink
        "Images" -> CategoryImage
        "Videos" -> CategoryVideo
        "Text" -> CategoryText
        "Code" -> CategoryCode
        "Audio" -> CategoryAudio
        "Movies & Anime" -> CategoryMedia
        else -> MaterialTheme.colorScheme.primary
    }.toThemeColor(isDark)
    val cardAlpha = if (isDark) 0.16f else 0.08f
    val borderAlpha = if (isDark) 0.35f else 0.20f
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = baseColor.copy(alpha = cardAlpha),
        border = BorderStroke(1.dp, baseColor.copy(alpha = borderAlpha)),
        modifier = modifier
            .height(72.dp)
            .bounceClick(interactionSource)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    painter = painterResource(id = iconResId),
                    contentDescription = null,
                    tint = baseColor,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = pluralStringResource(R.plurals.folders_item_count, count, count),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = baseColor.copy(alpha = 0.8f)
            )
        }
    }
}

@Composable
fun PinnedFolderCard(
    folder: CustomFolderEntity,
    count: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onCustomize: () -> Unit
) {
    val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val isDark = com.example.ui.theme.LocalIsDarkTheme.current
    val themeColor = parseHexColor(folder.colorHex, MaterialTheme.colorScheme.primary, isDark)
    val cardAlpha = if (isDark) 0.22f else 0.12f
    val borderAlpha = if (isDark) 0.55f else 0.40f
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = themeColor.copy(alpha = cardAlpha),
        border = BorderStroke(1.5.dp, themeColor.copy(alpha = borderAlpha)),
        modifier = modifier
            .height(115.dp)
            .bounceClick(interactionSource)
    ) {
        Column(
            modifier = Modifier
                .padding(12.dp)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.Top
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FolderIcon(
                    iconName = folder.iconName,
                    tint = themeColor,
                    modifier = Modifier.size(26.dp)
                )
                IconButton(
                    onClick = onCustomize,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_custom_settings),
                        contentDescription = stringResource(R.string.folders_screen_a11y_customize),
                        tint = themeColor.copy(alpha = 0.6f),
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = folder.name,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        painter = painterResource(id = R.drawable.ic_custom_pin),
                        contentDescription = stringResource(R.string.folders_screen_a11y_pinned),
                        tint = themeColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = pluralStringResource(R.plurals.folders_item_count, count, count),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                )
            }
        }
    }
}

@Composable
fun FolderDirectoryItem(
    folder: CustomFolderEntity,
    count: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onCustomize: () -> Unit
) {
    val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val isDark = com.example.ui.theme.LocalIsDarkTheme.current
    val themeColor = parseHexColor(folder.colorHex, MaterialTheme.colorScheme.primary, isDark)
    val cardAlpha = if (isDark) 0.16f else 0.08f
    val borderAlpha = if (isDark) 0.35f else 0.20f
    val boxAlpha = if (isDark) 0.25f else 0.15f

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = themeColor.copy(alpha = cardAlpha),
        border = BorderStroke(1.dp, themeColor.copy(alpha = borderAlpha)),
        modifier = modifier
            .height(72.dp)
            .bounceClick(interactionSource)
    ) {
        Row(
            modifier = Modifier
                .padding(12.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                // Colored Folder Icon Box
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(themeColor.copy(alpha = boxAlpha)),
                    contentAlignment = Alignment.Center
                ) {
                    FolderIcon(
                        iconName = folder.iconName,
                        tint = themeColor,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column {
                    Text(
                        text = folder.name,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = pluralStringResource(R.plurals.folders_item_count, count, count),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = themeColor.copy(alpha = 0.8f)
                    )
                }
            }

            IconButton(
                onClick = onCustomize,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_custom_settings),
                    contentDescription = stringResource(R.string.folders_screen_a11y_customize),
                    tint = MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f),
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FolderContentsBrowser(
    folderName: String,
    viewModel: CobaltViewModel,
    onBack: () -> Unit,
    hazeState: HazeState,
    onItemClick: ((SavedItem) -> Unit)? = null,
    sharedTransitionScope: androidx.compose.animation.SharedTransitionScope? = null,
    animatedVisibilityScope: androidx.compose.animation.AnimatedVisibilityScope? = null,
    hasBottomBar: Boolean = false
) {
    val items by viewModel.allItems.collectAsState()
    val context = LocalContext.current
    val useMaterialNavBar by viewModel.useMaterialNavBar.collectAsState()
    val detailFabBottomOffset by animateDpAsState(
        targetValue = if (hasBottomBar && useMaterialNavBar) 80.dp else 0.dp,
        label = "folderDetailFabBottomOffset"
    )

    val detailHazeState = remember { HazeState() }
    val forceDisableBlur by viewModel.forceDisableBlur.collectAsState()
    val blurRadius by viewModel.blurRadius.collectAsState()
    val blurOpacity by viewModel.blurOpacity.collectAsState()

    val systemCategory = remember(folderName) {
        SavedItemType.entries.find { it.displayName == folderName }
    }

    // Filter items matching current browsing folder (either custom tag or system type)
    val folderItems = remember(items, folderName) {
        val isItemArchived: (SavedItem) -> Boolean = { it.isArchived }
        if (systemCategory != null) {
            items.filter { it.type == systemCategory && !isItemArchived(it) }
        } else {
            if (folderName == "Archive") {
                items.filter { isItemArchived(it) }
            } else {
                items.filter { it.folders.contains(folderName) && !isItemArchived(it) }
            }
        }
    }

    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = when {
                                systemCategory != null -> stringResource(systemCategory.labelResource)
                                folderName == "Archive" -> stringResource(R.string.folders_archive_title)
                                else -> folderName
                            },
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = pluralStringResource(R.plurals.folders_item_count, folderItems.size, folderItems.size),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_custom_back),
                            contentDescription = stringResource(R.string.common_back),

                            )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                scrollBehavior = scrollBehavior
            )
        },
        floatingActionButton = {
            val targetType = systemCategory ?: SavedItemType.TEXT
            val fabColor = when (targetType) {
                SavedItemType.LINK -> CategoryLink
                SavedItemType.IMAGE -> CategoryImage
                SavedItemType.VIDEO -> CategoryVideo
                SavedItemType.TEXT -> CategoryText
                SavedItemType.CODE -> CategoryCode
                SavedItemType.AUDIO -> CategoryAudio
                SavedItemType.MEDIA -> CategoryMedia
            }

            val blurSettings = LocalCobaltBlurSettings.current
            val useBlurDetail = DevicePerformance.isDeviceCapableOfBlur(context) && blurSettings.enabled
            val detailFabModifier = if (useBlurDetail) {
                Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .cobaltHazeEffect(
                        hazeState = detailHazeState,
                        surfaceColor = fabColor,
                        settings = blurSettings
                    )
            } else {
                Modifier
                    .size(56.dp)
                    .clip(CircleShape)
            }

            val detailInteractionSource = remember { MutableInteractionSource() }
            Box(modifier = Modifier.padding(bottom = detailFabBottomOffset)) {
                FloatingActionButton(
                    onClick = {
                        if (systemCategory != null) {
                            viewModel.startManualCapture(systemCategory, listOf(folderName))
                        } else {
                            viewModel.startManualCapture(SavedItemType.TEXT, listOf(folderName))
                        }
                    },
                    shape = CircleShape,
                    interactionSource = detailInteractionSource,
                    elevation = FloatingActionButtonDefaults.elevation(
                        defaultElevation = 0.dp,
                        pressedElevation = 0.dp,
                        focusedElevation = 0.dp,
                        hoveredElevation = 0.dp
                    ),
                    containerColor = if (useBlurDetail) Color.Transparent else fabColor.copy(alpha = 0.92f),
                    contentColor = MaterialTheme.colorScheme.background,
                    modifier = detailFabModifier
                        .bounceClick(detailInteractionSource)
                        .clip(CircleShape)
                ) {
                    val iconRes = when (targetType) {
                        SavedItemType.LINK -> R.drawable.ic_custom_link
                        SavedItemType.IMAGE -> R.drawable.ic_custom_image
                        SavedItemType.VIDEO -> R.drawable.ic_custom_video
                        SavedItemType.TEXT -> R.drawable.ic_custom_text
                        SavedItemType.CODE -> R.drawable.ic_custom_code
                        SavedItemType.AUDIO -> R.drawable.ic_custom_voice
                        SavedItemType.MEDIA -> R.drawable.ic_custom_movie
                    }
                    Icon(
                        painter = painterResource(id = iconRes),
                        contentDescription = stringResource(R.string.folders_screen_a11y_capture),
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .hazeSource(state = detailHazeState)) {
            if (folderItems.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
                        com.example.ui.components.ExpressiveEmptyStateBadge(
                            iconRes = R.drawable.ic_custom_folder,
                            polygon = MaterialShapes.Clover4Leaf,
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = stringResource(R.string.folders_screen_this_folder_is_empty),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.folders_screen_save_links_or_files_then_assign_them_to_this_folder_to),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 100.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(folderItems, key = { it.id }) { item ->
                        FolderBrowseItemRow(
                            item = item,
                            viewModel = viewModel,
                            onClick = { onItemClick?.invoke(item) ?: viewModel.showDetailItem(item) },
                            modifier = Modifier.animateItem(),
                            sharedTransitionScope = sharedTransitionScope,
                            animatedVisibilityScope = animatedVisibilityScope
                        )
                    }
                }
            }
        }
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
fun FolderBrowseItemRow(
    item: SavedItem,
    viewModel: CobaltViewModel,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    sharedTransitionScope: androidx.compose.animation.SharedTransitionScope? = null,
    animatedVisibilityScope: androidx.compose.animation.AnimatedVisibilityScope? = null
) {
    val context = LocalContext.current
    val isDark = com.example.ui.theme.LocalIsDarkTheme.current
    val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    var showContextMenu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var showMoveDialog by remember { mutableStateOf(false) }
    var isExpanded by remember { mutableStateOf(false) }

    val typeColor = when (item.type) {
        SavedItemType.LINK -> CategoryLink
        SavedItemType.IMAGE -> CategoryImage
        SavedItemType.VIDEO -> CategoryVideo
        SavedItemType.CODE -> CategoryCode
        SavedItemType.TEXT -> CategoryText
        SavedItemType.AUDIO -> CategoryAudio
        SavedItemType.MEDIA -> CategoryMedia
    }
    val displayImage = item.getBestImagePath()
    val hasImage = !displayImage.isNullOrBlank() && item.type != SavedItemType.AUDIO

    val iconResId = when (item.type) {
        SavedItemType.LINK -> R.drawable.ic_custom_link
        SavedItemType.IMAGE -> R.drawable.ic_custom_image
        SavedItemType.VIDEO -> R.drawable.ic_custom_video
        SavedItemType.CODE -> R.drawable.ic_custom_code
        SavedItemType.TEXT -> R.drawable.ic_custom_text
        SavedItemType.AUDIO -> R.drawable.ic_custom_voice
        SavedItemType.MEDIA -> R.drawable.ic_custom_movie
    }

    if (showMoveDialog) {
        FolderMoveDialog(
            item = item,
            viewModel = viewModel,
            onDismiss = { showMoveDialog = false }
        )
    }

    Box(modifier = modifier) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(animationSpec = spring(stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow))
                .maybeSharedBounds(
                    sharedTransitionScope = sharedTransitionScope,
                    animatedVisibilityScope = animatedVisibilityScope,
                    key = "card_${item.id}",
                    clipShape = RoundedCornerShape(16.dp),
                    enabled = TransitionCoordinator.isDetailTransition()
                )
                .bounceClick(interactionSource)
                .combinedClickable(
                    interactionSource = interactionSource,
                    indication = androidx.compose.foundation.LocalIndication.current,
                    onClick = onClick,
                    onLongClick = { showContextMenu = true }
                )
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .padding(12.dp)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (hasImage) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        ) {
                            AsyncImage(
                                model = displayImage,
                                contentDescription = item.displayTitle(context),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            if (item.type == SavedItemType.VIDEO) {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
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
                    } else {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(typeColor.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(id = iconResId),
                                contentDescription = null,
                                tint = typeColor,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.displayTitle(context),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val rawDesc = if (item.type == SavedItemType.IMAGE || item.type == SavedItemType.VIDEO || item.type == SavedItemType.AUDIO) {
                            item.extractedText?.trim() ?: ""
                        } else {
                            item.linkDescription?.trim() ?: item.content.trim()
                        }
                        val cDesc = ItemTitleResolver.getDisplaySafeDescription(rawDesc, item.type)
                        if (cDesc.isNotBlank() && cDesc.lowercase() != item.displayTitle(context).trim().lowercase()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = cDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Icon(
                        painter = painterResource(id = R.drawable.ic_custom_chevron_right),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier
                            .size(18.dp)
                            .rotate(if (isExpanded) 90f else 0f)
                    )
                }

                // In-place vertical expansion (Quick Peek)
                AnimatedVisibility(
                    visible = isExpanded,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                            modifier = Modifier.padding(bottom = 8.dp)
                        )

                        when (item.type) {
                            SavedItemType.LINK -> {
                                if (!item.linkImage.isNullOrBlank()) {
                                    AsyncImage(
                                        model = item.linkImage,
                                        contentDescription = item.displayTitle(context),
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(95.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                }
                                if (!item.linkDescription.isNullOrBlank()) {
                                    Text(
                                        text = item.linkDescription,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                }
                                Text(
                                    text = item.content,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            SavedItemType.IMAGE, SavedItemType.VIDEO -> {
                                if (hasImage) {
                                    AsyncImage(
                                        model = displayImage,
                                        contentDescription = item.displayTitle(context),
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(110.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                }
                                if (!item.extractedText.isNullOrBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = stringResource(R.string.folders_ocr_excerpt, item.extractedText.trim().take(120)),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(8.dp),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            SavedItemType.TEXT, SavedItemType.CODE -> {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = item.content.trim().take(180),
                                        style = if (item.type == SavedItemType.CODE) com.example.ui.theme.LocalCobaltTypography.current.codeBlock else MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(8.dp),
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            SavedItemType.AUDIO -> {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(8.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                painter = painterResource(id = R.drawable.ic_custom_voice),
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = stringResource(R.string.folders_screen_voice_memo_transcription),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        val transcript = item.extractedText ?: item.content
                                        Text(
                                            text = if (transcript.isNotBlank()) transcript.trim().take(150) else stringResource(R.string.folder_no_transcription),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            SavedItemType.MEDIA -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    item.watchStatus?.let { status ->
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                                        ) {
                                            Text(
                                                text = status,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    item.releaseYear?.let { year ->
                                        Text(text = year, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                    }
                                    item.rating?.let { rating ->
                                        Text(text = stringResource(R.string.media_rating_star, rating), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.Bold)
                                    }
                                }
                                if (item.genres.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = item.genres.joinToString(" • "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        // Footer row with date & full page button
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val formattedDate = remember(item.timestamp) {
                                val sdf = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
                                sdf.format(Date(item.timestamp))
                            }
                            Text(
                                text = stringResource(R.string.screening_explain_saved_date, formattedDate),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                            )

                            TextButton(
                                onClick = onClick,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.height(28.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.folders_screen_full_details),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_custom_chevron_right),
                                    contentDescription = null,
                                    modifier = Modifier.size(12.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }

        MaterialTheme(
            colorScheme = MaterialTheme.colorScheme.copy(
                surfaceContainer = MaterialTheme.colorScheme.surface,
                surfaceContainerLow = MaterialTheme.colorScheme.surface,
                surfaceContainerHigh = MaterialTheme.colorScheme.surface,
                surfaceContainerHighest = MaterialTheme.colorScheme.surface
            )
        ) {
            DropdownMenu(
                expanded = showContextMenu,
                onDismissRequest = { showContextMenu = false },
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.width(220.dp)
            ) {
                // 1. View Detail Action (Toggles in-place animated expansion)
                DropdownMenuItem(
                    leadingIcon = {
                        Icon(
                            painter = painterResource(id = if (isExpanded) R.drawable.ic_custom_close else R.drawable.ic_custom_eye),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    text = { Text(stringResource(if (isExpanded) R.string.folder_hide_details else R.string.folder_show_details), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold) },
                    onClick = {
                        showContextMenu = false
                        isExpanded = !isExpanded
                    },
                    colors = MenuDefaults.itemColors(
                        textColor = MaterialTheme.colorScheme.onSurface,
                        leadingIconColor = MaterialTheme.colorScheme.primary
                    )
                )

                // 2. Content Aware Action
                when (item.type) {
                    SavedItemType.LINK -> {
                        DropdownMenuItem(
                            leadingIcon = {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_custom_globe),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            text = { Text(stringResource(R.string.folders_screen_open_in_browser), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold) },
                            onClick = {
                                showContextMenu = false
                                com.example.util.CobaltCustomTabsLauncher.launch(
                                    context = context,
                                    url = item.content,
                                    isDarkTheme = isDark,
                                    itemId = item.id,
                                    itemTitle = item.displayTitle(context)
                                )
                            },
                            colors = MenuDefaults.itemColors(
                                textColor = MaterialTheme.colorScheme.onSurface,
                                leadingIconColor = MaterialTheme.colorScheme.primary
                            )
                        )
                    }
                    SavedItemType.TEXT, SavedItemType.CODE -> {
                        DropdownMenuItem(
                            leadingIcon = {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_custom_copy),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            text = { Text(stringResource(R.string.folders_screen_copy_to_clipboard), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold) },
                            onClick = {
                                showContextMenu = false
                                val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                val clip = android.content.ClipData.newPlainText(context.getString(R.string.share_chooser_cobalt_note), item.content)
                                clipboard.setPrimaryClip(clip)
                                android.widget.Toast.makeText(context, com.example.R.string.dock_copied, android.widget.Toast.LENGTH_SHORT).show()
                            },
                            colors = MenuDefaults.itemColors(
                                textColor = MaterialTheme.colorScheme.onSurface,
                                leadingIconColor = MaterialTheme.colorScheme.primary
                            )
                        )
                    }
                    SavedItemType.AUDIO -> {
                        DropdownMenuItem(
                            leadingIcon = {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_custom_play),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            text = { Text(stringResource(R.string.folders_screen_listen_play_audio), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold) },
                            onClick = {
                                showContextMenu = false
                                onClick()
                            },
                            colors = MenuDefaults.itemColors(
                                textColor = MaterialTheme.colorScheme.onSurface,
                                leadingIconColor = MaterialTheme.colorScheme.primary
                            )
                        )
                    }
                    SavedItemType.IMAGE, SavedItemType.VIDEO, SavedItemType.MEDIA -> {
                        // "View Fullscreen" removed as requested: onClick() on card already handles this and View Details provides in-place preview
                    }
                }

                // 3. Move Action (For all)
                DropdownMenuItem(
                    leadingIcon = {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_custom_folder),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    text = { Text(stringResource(R.string.folders_screen_move_assign_folders), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold) },
                    onClick = {
                        showContextMenu = false
                        showMoveDialog = true
                    },
                    colors = MenuDefaults.itemColors(
                        textColor = MaterialTheme.colorScheme.onSurface,
                        leadingIconColor = MaterialTheme.colorScheme.primary
                    )
                )

                // 4. Archive Action (For all)
                val isArchived = item.isArchived || item.isArchived
                DropdownMenuItem(
                    leadingIcon = {
                        Icon(
                            painter = painterResource(id = if (isArchived) R.drawable.ic_custom_unarchive else R.drawable.ic_custom_archive),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    text = { Text(stringResource(if (isArchived) R.string.archive_restore_action else R.string.archive_move_action), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold) },
                    onClick = {
                        showContextMenu = false
                        if (isArchived) {
                            viewModel.unarchiveItem(item)
                        } else {
                            viewModel.archiveItem(item)
                        }
                    },
                    colors = MenuDefaults.itemColors(
                        textColor = MaterialTheme.colorScheme.onSurface,
                        leadingIconColor = MaterialTheme.colorScheme.primary
                    )
                )

                // 5. Share Action (For all)
                DropdownMenuItem(
                    leadingIcon = {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_custom_share),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    text = { Text(stringResource(R.string.folders_screen_share), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold) },
                    onClick = {
                        showContextMenu = false
                        viewModel.shareItem(item, context)
                    },
                    colors = MenuDefaults.itemColors(
                        textColor = MaterialTheme.colorScheme.onSurface,
                        leadingIconColor = MaterialTheme.colorScheme.primary
                    )
                )

                // 6. Delete Action (For all)
                DropdownMenuItem(
                    leadingIcon = {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_custom_delete),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    text = { Text(viewModel.deletionAction(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold) },
                    onClick = {
                        showContextMenu = false
                        confirmDelete = true
                    },
                    colors = MenuDefaults.itemColors(
                        textColor = MaterialTheme.colorScheme.error,
                        leadingIconColor = MaterialTheme.colorScheme.error
                    )
                )
            }
        }
    }
    if (confirmDelete) com.example.ui.components.ExpressiveConfirmationDialog(
        onDismissRequest = { confirmDelete = false }, title = viewModel.deletionAction(),
        message = viewModel.deletionMessage(), confirmButtonText = viewModel.deletionAction(),
        onConfirm = { confirmDelete = false; viewModel.deleteSavedItem(item) },
        dismissButtonText = stringResource(com.example.R.string.common_cancel), isDestructive = true)

}

@Composable
fun FolderMoveDialog(
    item: SavedItem,
    viewModel: CobaltViewModel,
    onDismiss: () -> Unit
) {
    val customFolders by viewModel.customFolders.collectAsState()
    val customFolderEntities by viewModel.customFolderEntities.collectAsState()
    val allItems by viewModel.allItems.collectAsState()
    val isFolderRankingEnabled by viewModel.isFolderRankingEnabled.collectAsState()

    val context = LocalContext.current
    com.example.ui.components.MoveToFolderDialog(
        title = stringResource(com.example.R.string.home_choose_folders),
        subtitle = stringResource(com.example.R.string.home_choose_folders_item, item.displayTitle(context).take(28)),
        customFolders = customFolders,
        customFolderEntities = customFolderEntities,
        allItems = allItems,
        currentItem = item,
        initialSelectedFolders = item.folders.toSet(),
        isMultiSelect = true,
        rankingEnabled = isFolderRankingEnabled,
        onDismiss = onDismiss,
        onCreateFolder = { name, iconName ->
            viewModel.createFolder(name = name, iconName = iconName)
        },
        onConfirm = { selected ->
            val updated = item.copy(folders = selected.toList())
            viewModel.updateSavedItem(updated)
        }
    )
}

@Composable
fun FolderCustomizerDialog(
    folder: CustomFolderEntity,
    viewModel: CobaltViewModel,
    onDismiss: () -> Unit
) {
    var showDeleteConfirm by remember { mutableStateOf(false) }
    val allItems by viewModel.allItems.collectAsState()
    val customFolders by viewModel.customFolders.collectAsState()
    val itemCount = remember(allItems, folder.name) {
        allItems.count { it.folders.contains(folder.name) }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(stringResource(R.string.folders_screen_delete_folder)) },
            text = { Text(stringResource(R.string.folders_delete_confirmation, folder.name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteFolder(folder.name)
                        showDeleteConfirm = false
                        onDismiss()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(stringResource(R.string.folders_screen_delete), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }

    com.example.ui.components.FolderBottomSheet(
        isVisible = !showDeleteConfirm,
        onDismiss = onDismiss,
        initialFolder = folder,
        initialItemCount = itemCount,
        onSave = { updatedFolder, originalName ->
            val finalName = updatedFolder.name.trim()
            if (finalName.isNotEmpty()) {
                if (originalName != null && finalName != originalName) {
                    viewModel.renameFolder(originalName, finalName)
                }
                viewModel.updateFolder(
                    CustomFolderEntity(
                        name = finalName,
                        colorHex = updatedFolder.colorHex,
                        iconName = updatedFolder.iconName,
                        isPinned = updatedFolder.isPinned,
                        isSynced = folder.isSynced
                    )
                )
            }
        },
        onDelete = { showDeleteConfirm = true },
        useBlur = false,
        hazeState = null,
        existingFolderNames = customFolders
    )
}
