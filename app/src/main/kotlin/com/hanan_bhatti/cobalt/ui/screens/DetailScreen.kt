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

import com.hanan_bhatti.cobalt.ui.components.common.labelResource
import androidx.compose.ui.res.stringResource
import androidx.compose.animation.EnterExitState
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.activity.compose.BackHandler
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.animation.core.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.lazy.rememberLazyListState
import com.hanan_bhatti.cobalt.ui.components.common.FloatingScrollPill
import com.hanan_bhatti.cobalt.ui.components.common.rememberLazyListScrollAdapter
import com.hanan_bhatti.cobalt.ui.components.common.rememberScrollStateAdapter
import com.hanan_bhatti.cobalt.ui.components.common.bounceClick
import com.hanan_bhatti.cobalt.ui.components.common.CobaltCleanMenuItem
import com.hanan_bhatti.cobalt.ui.components.common.CobaltOriginPopupMenu
import androidx.compose.ui.graphics.TransformOrigin
import com.hanan_bhatti.cobalt.ui.components.markdown.MarkdownText
import com.hanan_bhatti.cobalt.ui.components.notes.NoteFloatingSearchBar
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.ClipEntry
import android.content.ClipData
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import com.hanan_bhatti.cobalt.util.ItemTitleResolver
import com.hanan_bhatti.cobalt.util.displayTitle
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.data.model.SavedItemType
import com.hanan_bhatti.cobalt.data.model.getBestImagePath
import com.hanan_bhatti.cobalt.ui.viewmodel.CobaltViewModel
import java.text.SimpleDateFormat
import dev.chrisbanes.haze.HazeState
import com.hanan_bhatti.cobalt.ui.components.common.CobaltBlurSurfaceRole
import com.hanan_bhatti.cobalt.ui.components.common.LocalCobaltBlurSettings
import com.hanan_bhatti.cobalt.ui.components.common.cobaltBlurSurface
import com.hanan_bhatti.cobalt.ui.components.common.cobaltBlurSurfaceColor
import com.hanan_bhatti.cobalt.ui.components.common.cobaltHazeSource
import com.hanan_bhatti.cobalt.ui.components.common.rememberCobaltBlurEnabled
import java.util.Date
import java.util.Locale
import androidx.compose.ui.res.painterResource
import com.hanan_bhatti.cobalt.R
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import com.hanan_bhatti.cobalt.ui.theme.CategoryLink
import com.hanan_bhatti.cobalt.ui.theme.CategoryImage
import com.hanan_bhatti.cobalt.ui.theme.CategoryVideo
import com.hanan_bhatti.cobalt.ui.theme.CategoryText
import com.hanan_bhatti.cobalt.ui.theme.CategoryCode
import com.hanan_bhatti.cobalt.ui.theme.CategoryAudio
import com.hanan_bhatti.cobalt.ui.theme.CategoryMedia
import com.hanan_bhatti.cobalt.ui.theme.DefaultFolderColor
import androidx.compose.foundation.isSystemInDarkTheme
import com.hanan_bhatti.cobalt.ui.theme.toThemeColor
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.text.style.TextAlign
import com.hanan_bhatti.cobalt.util.isRtlText
import com.hanan_bhatti.cobalt.ui.components.archive.getFolderIconRes
import com.hanan_bhatti.cobalt.ui.components.archive.parseHexColor
import com.hanan_bhatti.cobalt.ui.components.common.ExpressiveConfirmationDialog
import com.hanan_bhatti.cobalt.ui.components.common.ScrollAdapter
import com.hanan_bhatti.cobalt.ui.components.common.TransitionCoordinator
import com.hanan_bhatti.cobalt.ui.components.common.maybeOverlayChrome
import com.hanan_bhatti.cobalt.ui.components.common.maybeSharedBounds
import com.hanan_bhatti.cobalt.ui.components.common.maybeSharedHeroAnchor
import com.hanan_bhatti.cobalt.ui.components.common.maybeSharedTitleAnchor
import com.hanan_bhatti.cobalt.ui.components.common.maybeSkipToLookaheadSize
import com.hanan_bhatti.cobalt.data.model.resolvedImageAttachments
import com.hanan_bhatti.cobalt.ui.components.markdown.CodeHighlighter
import com.hanan_bhatti.cobalt.ui.components.media.AudioPlayer
import com.hanan_bhatti.cobalt.ui.components.media.DetailImageGallery
import com.hanan_bhatti.cobalt.ui.components.media.FullscreenImageGalleryOverlay
import com.hanan_bhatti.cobalt.ui.components.media.GalleryOriginTarget
import com.hanan_bhatti.cobalt.ui.components.media.UnavailableMediaPlaceholder
import com.hanan_bhatti.cobalt.ui.components.media.VideoPlayer
import androidx.compose.ui.zIndex
import com.hanan_bhatti.cobalt.ui.components.notes.NoteDetailActions
import com.hanan_bhatti.cobalt.ui.components.notes.UnifiedNoteBody
import com.hanan_bhatti.cobalt.ui.components.share.ImageShareBottomSheet
import com.hanan_bhatti.cobalt.ui.components.share.LinkShareBottomSheet
import com.hanan_bhatti.cobalt.ui.components.share.MovieShareBottomSheet
import com.hanan_bhatti.cobalt.ui.components.share.NoteShareBottomSheet
import com.hanan_bhatti.cobalt.ui.theme.LocalCobaltTypography

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun DetailScreen(
    viewModel: CobaltViewModel,
    onClose: () -> Unit,
    onEdit: (SavedItem) -> Unit,
    hazeState: HazeState,
    modifier: Modifier = Modifier,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    itemId: String? = null,
    onOpenItem: (String) -> Unit = { viewModel.openItemById(it) }
) {
    val context = LocalContext.current
    val activeItem by viewModel.activeDetailItem.collectAsState()
    val allItems by viewModel.allItems.collectAsState()
    val trashedItemIds by viewModel.trashedItemIds.collectAsState()
    val item = remember(activeItem, allItems, itemId) {
        val active = activeItem
        val targetId = itemId?.takeIf { it.isNotBlank() } ?: active?.id
        if (!targetId.isNullOrBlank()) {
            val summary = allItems.find { it.id == targetId }
            if (active?.id == targetId && com.hanan_bhatti.cobalt.notes.NotePersistence.isNote(active) &&
                (summary == null || active.contentHash == summary.contentHash)) {
                summary?.copy(content = active.content, bodyLoaded = active.bodyLoaded) ?: active
            } else summary ?: active
        } else {
            activeItem
        }
    }
    if (item == null) {
        LaunchedEffect(Unit) {
            onClose()
        }
        return
    }

    val detailLockState by viewModel.lockState.collectAsState()
    val detailBioEnabled by viewModel.biometricUnlockEnabled.collectAsState()
    val detailDisableBioWithDecoy by viewModel.disableBiometricWhenDecoy.collectAsState()
    val detailLockedFolders by viewModel.lockedFolders.collectAsState()
    val detailLockedCategories by viewModel.lockedCategories.collectAsState()
    val isDetailLocked = remember(item, detailLockState, detailLockedFolders, detailLockedCategories) {
        viewModel.isItemCurrentlyLocked(item)
    }
    if (isDetailLocked) {
        val allowBio = detailBioEnabled && !(detailLockState.isDecoyConfigured && detailDisableBioWithDecoy)
        Box(
            modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        ) {
            com.hanan_bhatti.cobalt.ui.components.security.VaultUnlockDialog(
                viewModel = viewModel,
                biometricAllowed = allowBio,
                onDismiss = onClose,
                onUnlocked = { /* StateFlow emits unlocked session and recomposes DetailScreen */ },
            )
        }
        return
    }


    LaunchedEffect(item.id) {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            com.hanan_bhatti.cobalt.util.AdaptiveReminderStore(context).recordItemOpened(item)
        }
    }

    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showActionsPopup by remember { mutableStateOf(false) }
    var showNoteOptionsSheet by remember { mutableStateOf(false) }
    var pendingDetailUnlockAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var showLinkShareSheet by remember { mutableStateOf(false) }
    var showImageShareSheet by remember { mutableStateOf(false) }
    var showMovieShareSheet by remember { mutableStateOf(false) }
    var showNoteShareSheet by remember { mutableStateOf(false) }
    var isLinkCopied by remember { mutableStateOf(false) }
    var isDescCopied by remember { mutableStateOf(false) }

    val localHazeState = remember { HazeState() }

    val customFolders by viewModel.customFolderEntities.collectAsState()
    val isDark = com.hanan_bhatti.cobalt.ui.theme.LocalIsDarkTheme.current
    com.hanan_bhatti.cobalt.ui.components.security.SecureWindowEffect(enabled = item.isLocked || item.isHidden)
    val folderColor = remember(item, customFolders, isDark) {
        val firstFolder = item.folders.firstOrNull()
        val customFolder = if (firstFolder != null) {
            customFolders.find { it.name.equals(firstFolder, ignoreCase = true) }
        } else {
            null
        }
        (if (customFolder != null && !customFolder.colorHex.isNullOrBlank()) {
            try {
                Color(android.graphics.Color.parseColor(customFolder.colorHex))
            } catch (e: Exception) {
                null
            }
        } else {
            null
        } ?: when (item.type) {
            SavedItemType.LINK -> CategoryLink
            SavedItemType.IMAGE -> CategoryImage
            SavedItemType.VIDEO -> CategoryVideo
            SavedItemType.TEXT -> CategoryText
            SavedItemType.CODE -> CategoryCode
            SavedItemType.AUDIO -> CategoryAudio
            SavedItemType.MEDIA -> CategoryMedia
        }).toThemeColor(isDark)
    }

    val scrollState = rememberScrollState()
    val noteListState = rememberLazyListState()
    val clipboard = LocalClipboard.current
    val coroutineScope = rememberCoroutineScope()
    val forceDisableBlur by viewModel.forceDisableBlur.collectAsState()
    val blurRadius by viewModel.blurRadius.collectAsState()
    val blurOpacity by viewModel.blurOpacity.collectAsState()
    val floatingScrollbarEnabled by viewModel.floatingScrollbarEnabled.collectAsState()
    val floatingScrollbarNotes by viewModel.floatingScrollbarNotes.collectAsState()

    var showLeaveAppDialog by remember { mutableStateOf(false) }
    var urlToOpen by remember { mutableStateOf("") }

    val formatter = remember { SimpleDateFormat("MMMM dd, yyyy", Locale.getDefault()) }
    val formattedDate = formatter.format(Date(item.timestamp))

    var scale by remember { mutableStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    LaunchedEffect(item.id) {
        scale = 1f
        offset = Offset.Zero
    }

    val shareDownloadProgress by viewModel.shareDownloadProgress.collectAsState()
    val detailTransferProgress by viewModel.mediaTransferProgress.collectAsState()
    val detailTransferError by viewModel.mediaTransferError.collectAsState()
    val isExternalVideo = item.type == SavedItemType.VIDEO && !viewModel.isVideoStoredInCobalt(item)
    if (shareDownloadProgress != null) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = {},
            title = { Text(stringResource(R.string.detail_screen_preparing_share), fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.detail_screen_downloading_the_saved_media_so_it_can_be_shared))
                    androidx.compose.material3.LinearProgressIndicator(
                        progress = { shareDownloadProgress ?: 0f },
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            },
            confirmButton = {}
        )
    }

    val thumbCacheKey = remember(item.id) { TransitionCoordinator.getThumbCacheKey(item.id) }
    val imageAttachments = remember(item) { item.resolvedImageAttachments() }
    var activeImageIndex by remember(item.id, imageAttachments.size) {
        mutableIntStateOf(0)
    }
    var fullscreenImageIndex by remember(item.id) { mutableStateOf<Int?>(null) }
    var hiddenOriginIndex by remember(item.id) { mutableStateOf<Int?>(null) }
    val galleryOriginBounds = remember(item.id) { mutableStateMapOf<Int, GalleryOriginTarget>() }

    val detailHeader: @Composable () -> Unit = {
            // HEADER SECTION (Only for non-MEDIA types; MEDIA items use redesigned MediaDetailSection hero header)
            if (item.type != SavedItemType.MEDIA) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Eyebrow: Type icon + label · Date
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val iconResId = when (item.type) {
                            SavedItemType.LINK -> R.drawable.ic_custom_link
                            SavedItemType.IMAGE -> R.drawable.ic_custom_image
                            SavedItemType.VIDEO, SavedItemType.MEDIA -> R.drawable.ic_custom_video
                            SavedItemType.CODE -> R.drawable.ic_custom_code
                            SavedItemType.TEXT -> R.drawable.ic_custom_text
                            SavedItemType.AUDIO -> R.drawable.ic_custom_voice
                        }
                        Icon(
                            painter = painterResource(id = iconResId),
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${stringResource(item.type.labelResource).uppercase(Locale.getDefault())}  ·  ${formattedDate.uppercase(Locale.getDefault())}",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.7.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Title
                    val displayTitle = item.displayTitle(context)
                    val isTitleRtl = remember(displayTitle) { isRtlText(displayTitle) }
                    CompositionLocalProvider(
                        LocalLayoutDirection provides if (isTitleRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                    ) {
                        Text(
                            text = displayTitle,
                            modifier = Modifier
                                .maybeSharedTitleAnchor(
                                    sharedTransitionScope = sharedTransitionScope,
                                    animatedVisibilityScope = animatedVisibilityScope,
                                    key = "title_${item.id}"
                                )
                                .fillMaxWidth(),
                            textAlign = if (isTitleRtl) TextAlign.Right else TextAlign.Left,
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontWeight = FontWeight.Bold,
                                textDirection = androidx.compose.ui.text.style.TextDirection.Content
                            ),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    // Folders (soft tonal pills)
                    if (item.folders.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            item.folders.forEach { folder ->
                                val folderEntity = customFolders.find { it.name.equals(folder, ignoreCase = true) }
                                val resolvedColor = if (folderEntity != null && !folderEntity.colorHex.isNullOrBlank()) {
                                    parseHexColor(folderEntity.colorHex, defaultColor = MaterialTheme.colorScheme.primary, isDark = isDark)
                                } else {
                                    when (folder) {
                                        "Links" -> CategoryLink.toThemeColor(isDark)
                                        "Images" -> CategoryImage.toThemeColor(isDark)
                                        "Videos" -> CategoryVideo.toThemeColor(isDark)
                                        "Code" -> CategoryCode.toThemeColor(isDark)
                                        "Text" -> CategoryText.toThemeColor(isDark)
                                        "Audio" -> CategoryAudio.toThemeColor(isDark)
                                        "Movies & Anime" -> CategoryMedia.toThemeColor(isDark)
                                        "Archive" -> MaterialTheme.colorScheme.outline
                                        else -> DefaultFolderColor.toThemeColor(isDark)
                                    }
                                }
                                val folderIconRes = if (folderEntity != null) {
                                    getFolderIconRes(folderEntity.iconName)
                                } else {
                                    when (folder) {
                                        "Links" -> R.drawable.ic_custom_link
                                        "Images" -> R.drawable.ic_custom_image
                                        "Videos" -> R.drawable.ic_custom_video
                                        "Code" -> R.drawable.ic_custom_code
                                        "Text" -> R.drawable.ic_custom_text
                                        "Audio" -> R.drawable.ic_custom_voice
                                        "Movies & Anime" -> R.drawable.ic_custom_movie
                                        "Archive" -> R.drawable.ic_custom_archive
                                        else -> R.drawable.ic_custom_folder
                                    }
                                }
                                Surface(
                                    shape = androidx.compose.foundation.shape.CircleShape,
                                    color = resolvedColor.copy(alpha = if (isDark) 0.16f else 0.10f),
                                    border = BorderStroke(0.5.dp, resolvedColor.copy(alpha = 0.25f)),
                                    modifier = Modifier.testTag("detail_folder_chip_$folder")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            painter = painterResource(id = folderIconRes),
                                            contentDescription = null,
                                            tint = resolvedColor,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = folder,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = resolvedColor,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

    }
    var plainNote by remember(item.id) { mutableStateOf(item.type == SavedItemType.CODE) }
    var noteScrollAdapter by remember(item.id, plainNote) { mutableStateOf<com.hanan_bhatti.cobalt.ui.components.common.ScrollAdapter?>(null) }
    var noteJump by remember(item.id) { mutableLongStateOf(0) }
    var isSearchingNote by remember(item.id) { mutableStateOf(false) }
    var activeSearchQuery by remember(item.id) { mutableStateOf("") }
    var activeMatchOffset by remember(item.id) { mutableStateOf<Long?>(null) }

    BackHandler(enabled = isSearchingNote) {
        isSearchingNote = false
        activeSearchQuery = ""
        activeMatchOffset = null
    }

    val blurSettings = LocalCobaltBlurSettings.current
    val useBlur = rememberCobaltBlurEnabled(blurSettings) && !forceDisableBlur
    val isNote = com.hanan_bhatti.cobalt.notes.NotePersistence.isNote(item)
    val showFloatingAudio = item.type == SavedItemType.AUDIO &&
        !item.thumbnailPath.isNullOrBlank() &&
        !item.isUnavailable &&
        !isSearchingNote
    val view = LocalView.current
    DisposableEffect(view) {
        var ctx: Context = view.context
        while (ctx is ContextWrapper && ctx !is Activity) {
            ctx = ctx.baseContext
        }
        val window = (ctx as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val prevBehavior = controller?.systemBarsBehavior
        if (controller != null) {
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.statusBars())
        }
        onDispose {
            if (controller != null) {
                controller.show(WindowInsetsCompat.Type.statusBars())
                if (prevBehavior != null) {
                    controller.systemBarsBehavior = prevBehavior
                }
            }
        }
    }

    val topSafeInsets = WindowInsets.displayCutout.union(WindowInsets.statusBars).only(WindowInsetsSides.Top)
    val statusBarTop = topSafeInsets.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val detailTopPillClearance = statusBarTop + 58.dp
    val detailBottomBarHeight = if (!isSearchingNote) {
        navBarBottom + 76.dp + if (showFloatingAudio) 68.dp else 0.dp
    } else 0.dp
    var bottomPillHeightPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val bottomPillHeightDp = if (bottomPillHeightPx > 0) {
        with(density) { bottomPillHeightPx.toDp() }
    } else {
        60.dp
    }

    var scrollBarsVisible by remember(item.id) { mutableStateOf(true) }
    LaunchedEffect(item.id, isNote, isSearchingNote) {
        if (isSearchingNote) {
            scrollBarsVisible = true
            return@LaunchedEffect
        }
        if (isNote) {
            var prevIndex = noteListState.firstVisibleItemIndex
            var prevOffset = noteListState.firstVisibleItemScrollOffset
            snapshotFlow {
                noteListState.firstVisibleItemIndex to noteListState.firstVisibleItemScrollOffset
            }.collect { (index, offset) ->
                if (index == 0 && offset <= 12) {
                    scrollBarsVisible = true
                } else if (index > prevIndex || (index == prevIndex && offset > prevOffset + 14)) {
                    scrollBarsVisible = false
                } else if (index < prevIndex || (index == prevIndex && offset < prevOffset - 14)) {
                    scrollBarsVisible = true
                }
                prevIndex = index
                prevOffset = offset
            }
        } else {
            var prevValue = scrollState.value
            snapshotFlow { scrollState.value }.collect { value ->
                if (value <= 12) {
                    scrollBarsVisible = true
                } else if (value > prevValue + 14) {
                    scrollBarsVisible = false
                } else if (value < prevValue - 14) {
                    scrollBarsVisible = true
                }
                prevValue = value
            }
        }
    }
    val effectiveBarsVisible = scrollBarsVisible || isSearchingNote
    val barMotionSpec = remember { spring<androidx.compose.ui.unit.Dp>(dampingRatio = 0.88f, stiffness = 340f) }
    val topHideDistance = statusBarTop + 64.dp
    val scrollTopHideY by animateDpAsState(
        targetValue = if (effectiveBarsVisible) 0.dp else -topHideDistance,
        animationSpec = barMotionSpec,
        label = "detailScrollTopHideY"
    )
    val scrollBottomHideY by animateDpAsState(
        targetValue = if (effectiveBarsVisible) 0.dp else 96.dp,
        animationSpec = barMotionSpec,
        label = "detailScrollBottomHideY"
    )
    val bottomBarAlpha by animateFloatAsState(
        targetValue = if (effectiveBarsVisible) 1f else 0f,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "detailBottomBarAlpha"
    )
    val audioFloatOffsetY by animateDpAsState(
        targetValue = if (effectiveBarsVisible) -(bottomPillHeightDp + 10.dp) else 0.dp,
        animationSpec = barMotionSpec,
        label = "detailAudioFloatOffsetY"
    )

    val backlinks by produceState<List<SavedItem>>(emptyList(), item.id, allItems) {
        value = viewModel.findBacklinks(item.id)
    }
    val itemsById = remember(allItems) { allItems.associateBy { it.id } }
    val mentionImageOriginRegistry = remember(item.id) {
        com.hanan_bhatti.cobalt.ui.components.markdown.MentionImageOriginRegistry()
    }
    var embedFullscreenGallery by remember(item.id) {
        mutableStateOf<Triple<List<com.hanan_bhatti.cobalt.data.model.ImageAttachment>, Int, String>?>(null)
    }
    val detailMentionHost = remember(itemsById, trashedItemIds, onOpenItem, mentionImageOriginRegistry) {
        com.hanan_bhatti.cobalt.ui.components.markdown.CobaltMentionHost(
            itemsById = itemsById,
            trashedIds = trashedItemIds,
            horizontalBleedDp = 24.dp,
            onOpenItem = onOpenItem,
            imageOriginRegistry = mentionImageOriginRegistry,
            onOpenImagesWithOrigin = { attachments, startIdx, _, _, embedGroupKey ->
                embedFullscreenGallery = Triple(attachments, startIdx, embedGroupKey)
            },
            onOpenImages = { attachments, startIdx, _, _ ->
                embedFullscreenGallery = Triple(attachments, startIdx, "")
            }
        )
    }

    Box(
        modifier = modifier.fillMaxSize()
    ) {
        CompositionLocalProvider(
            com.hanan_bhatti.cobalt.ui.components.markdown.LocalCobaltMentionHost provides detailMentionHost
        ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .maybeSharedBounds(
                    sharedTransitionScope = sharedTransitionScope,
                    animatedVisibilityScope = animatedVisibilityScope,
                    key = "card_${item.id}",
                    clipShape = RoundedCornerShape(0.dp),
                    zIndexInOverlay = 1f
                )
                .cobaltHazeSource(state = localHazeState, enabled = useBlur)
                .background(MaterialTheme.colorScheme.background)
        ) {
            if (isNote) {
                UnifiedNoteBody(
                    item = item,
                    viewModel = viewModel,
                    plain = plainNote,
                    jump = noteJump,
                    modifier = Modifier
                        .fillMaxSize()
                        .maybeSkipToLookaheadSize(sharedTransitionScope)
                        .padding(horizontal = 24.dp),
                    contentPadding = PaddingValues(top = detailTopPillClearance, bottom = detailBottomBarHeight + 24.dp),
                    header = detailHeader,
                    footer = if (backlinks.isNotEmpty()) {
                        {
                            com.hanan_bhatti.cobalt.ui.components.markdown.ReferencedInBacklinksSection(
                                backlinks = backlinks,
                                onOpenItem = onOpenItem
                            )
                        }
                    } else null,
                    searchQuery = if (isSearchingNote) activeSearchQuery else null,
                    activeMatchByte = if (isSearchingNote) activeMatchOffset else null,
                    isCode = item.type == SavedItemType.CODE,
                    noteListState = noteListState,
                    onScrollAdapter = { noteScrollAdapter = it }
                )
            } else SelectionContainer {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .maybeSkipToLookaheadSize(sharedTransitionScope)
                            .verticalScroll(scrollState)
                            .then(
                                if (item.type == SavedItemType.MEDIA) Modifier
                                else Modifier
                                    .padding(top = detailTopPillClearance)
                                    .padding(horizontal = 24.dp)
                            )
                            .padding(bottom = detailBottomBarHeight + 24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
            detailHeader()

            // VISUAL MEDIA
            if (item.type == SavedItemType.IMAGE || item.type == SavedItemType.VIDEO) {
                if (item.isUnavailable) {
                    com.hanan_bhatti.cobalt.ui.components.media.UnavailableMediaPlaceholder(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                    )
                } else if (item.type == SavedItemType.VIDEO) {
                    com.hanan_bhatti.cobalt.ui.components.media.VideoPlayer(
                        videoUri = item.content,
                        itemId = item.id,
                        thumbnailUrl = item.thumbnailPath,
                        modifier = Modifier
                            .maybeSharedHeroAnchor(
                                sharedTransitionScope = sharedTransitionScope,
                                animatedVisibilityScope = animatedVisibilityScope,
                                key = "media_${item.id}",
                                clipShape = RoundedCornerShape(20.dp)
                            )
                            .clip(RoundedCornerShape(20.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                    )
                } else {
                    val galleryIsGrid by viewModel.settingsRepository.imageGalleryIsGrid.collectAsState()
                    DetailImageGallery(
                        itemId = item.id,
                        titleForA11y = item.displayTitle(context),
                        attachments = imageAttachments,
                        thumbCacheKey = thumbCacheKey,
                        sharedTransitionScope = sharedTransitionScope,
                        animatedVisibilityScope = animatedVisibilityScope,
                        activeIndex = activeImageIndex,
                        onActiveIndexChange = { activeImageIndex = it },
                        onOpenFullscreen = { index -> fullscreenImageIndex = index },
                        accentColor = folderColor,
                        isDark = isDark,
                        preferredLayout = if (galleryIsGrid) {
                            com.hanan_bhatti.cobalt.ui.components.media.ImageGalleryLayout.GRID
                        } else {
                            com.hanan_bhatti.cobalt.ui.components.media.ImageGalleryLayout.CAROUSEL
                        },
                        onLayoutChange = { nextLayout ->
                            viewModel.settingsRepository.setImageGalleryIsGrid(
                                nextLayout == com.hanan_bhatti.cobalt.ui.components.media.ImageGalleryLayout.GRID
                            )
                        },
                        hiddenOriginIndex = hiddenOriginIndex,
                        onRegisterOriginBounds = { index, target ->
                            galleryOriginBounds[index] = target
                        },
                        onClearOriginBounds = { galleryOriginBounds.clear() },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // LINK PREVIEW IMAGE
            if (item.type == SavedItemType.LINK && !item.linkImage.isNullOrBlank()) {
                val linkImageUrl = item.linkImage
                val linkImageRequest = remember(context, linkImageUrl, thumbCacheKey) {
                    ImageRequest.Builder(context)
                        .data(linkImageUrl)
                        .apply {
                            if (!thumbCacheKey.isNullOrBlank()) placeholderMemoryCacheKey(thumbCacheKey)
                        }
                        .crossfade(false)
                        .build()
                }
                AsyncImage(
                    model = linkImageRequest,
                    contentDescription = item.linkTitle,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .maybeSharedHeroAnchor(
                            sharedTransitionScope = sharedTransitionScope,
                            animatedVisibilityScope = animatedVisibilityScope,
                            key = "media_${item.id}",
                            clipShape = RoundedCornerShape(20.dp)
                        )
                        .clip(RoundedCornerShape(20.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                )
            }

            // LINK PILL CARD (Directly below image)
            if (item.type == SavedItemType.LINK && item.content.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = item.content,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                textDirection = androidx.compose.ui.text.style.TextDirection.Content,
                                fontWeight = FontWeight.Medium
                            ),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    com.hanan_bhatti.cobalt.util.CobaltCustomTabsLauncher.launch(
                                        context = context,
                                        url = item.content,
                                        isDarkTheme = isDark,
                                        itemId = item.id,
                                        itemTitle = item.displayTitle(context)
                                    )
                                }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        DisableSelection {
                            IconButton(
                                onClick = {
                                    coroutineScope.launch {
                                        clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(context.getString(R.string.detail_clipboard_content), item.content)))
                                        isLinkCopied = true
                                        kotlinx.coroutines.delay(1800)
                                        isLinkCopied = false
                                    }
                                },
                                modifier = Modifier.size(32.dp).bounceClick()
                            ) {
                                Icon(
                                    painter = painterResource(id = if (isLinkCopied) R.drawable.ic_custom_copy_success else R.drawable.ic_custom_copy),
                                    contentDescription = stringResource(R.string.detail_screen_a11y_copy),
                                    tint = if (isLinkCopied) com.hanan_bhatti.cobalt.ui.theme.SuccessGreen else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (item.type == SavedItemType.AUDIO && !item.thumbnailPath.isNullOrBlank() && item.isUnavailable) {
                com.hanan_bhatti.cobalt.ui.components.media.UnavailableMediaPlaceholder(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(80.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                )
                Spacer(modifier = Modifier.height(16.dp))
            }

            // DESCRIPTION / LINK META
            val rawDescription = when (item.type) {
                SavedItemType.LINK -> item.linkDescription
                SavedItemType.IMAGE, SavedItemType.VIDEO -> {
                    val userText = item.content.takeIf { !it.startsWith('/') && !it.startsWith("content://") && it.isNotBlank() }
                    userText ?: item.extractedText?.takeIf { it.isNotBlank() }
                        ?: item.linkDescription?.takeIf { it.isNotBlank() }
                }
                SavedItemType.AUDIO -> {
                    item.content.takeIf { it.isNotBlank() }
                        ?: item.extractedText?.takeIf { it.isNotBlank() }
                }
                SavedItemType.CODE, SavedItemType.MEDIA -> null
                else -> item.content.takeIf { it.isNotBlank() }
            }
            val descriptionToShow = ItemTitleResolver.getDisplaySafeDescription(rawDescription.orEmpty(), item.type).takeIf { it.isNotBlank() }

            if (!descriptionToShow.isNullOrBlank()) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Header row with Section Label and Copy Button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val sectionIcon = when (item.type) {
                                SavedItemType.TEXT -> R.drawable.ic_custom_text
                                SavedItemType.AUDIO -> R.drawable.ic_custom_voice
                                SavedItemType.LINK -> R.drawable.ic_custom_link
                                SavedItemType.IMAGE -> R.drawable.ic_custom_image
                                SavedItemType.VIDEO -> R.drawable.ic_custom_video
                                else -> R.drawable.ic_custom_text
                            }
                            Icon(
                                painter = painterResource(id = sectionIcon),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = when (item.type) {
                                    SavedItemType.TEXT -> stringResource(R.string.detail_note_content)
                                    SavedItemType.AUDIO -> stringResource(R.string.detail_transcription)
                                    SavedItemType.LINK, SavedItemType.IMAGE, SavedItemType.VIDEO ->
                                        stringResource(R.string.detail_description)
                                    else -> stringResource(R.string.detail_content)
                                },
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        // Copy Button
                        DisableSelection {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        coroutineScope.launch {
                                            clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(context.getString(R.string.detail_clipboard_content), descriptionToShow)))
                                            isDescCopied = true
                                            kotlinx.coroutines.delay(1800)
                                            isDescCopied = false
                                        }
                                    }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    painter = painterResource(id = if (isDescCopied) R.drawable.ic_custom_copy_success else R.drawable.ic_custom_copy),
                                    contentDescription = stringResource(R.string.detail_screen_a11y_copy),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = stringResource(if (isDescCopied) R.string.survey_ui_copied else R.string.detail_screen_a11y_copy),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    // Rendered Markdown/Text with full bidirectional support
                    MarkdownText(
                        markdown = descriptionToShow,
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
                        onMarkdownChange = { updated ->
                            viewModel.updateSavedItem(item.copy(content = updated))
                        }
                    )
                }
            }

            // CODE SNIPPET (for Code items)
            if (item.type == SavedItemType.CODE && item.content.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.detail_screen_code_snippet),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            DisableSelection {
                                Icon(
                                    painter = painterResource(id = if (isLinkCopied) R.drawable.ic_custom_copy_success else R.drawable.ic_custom_copy),
                                    contentDescription = stringResource(R.string.detail_screen_a11y_copy),
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clickable {
                                            coroutineScope.launch {
                                                clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(context.getString(R.string.detail_clipboard_content), item.content)))
                                                isLinkCopied = true
                                                kotlinx.coroutines.delay(1800)
                                                isLinkCopied = false
                                            }
                                        },
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        
                        val codeText = remember(item.content, isDark) {
                            com.hanan_bhatti.cobalt.ui.components.markdown.CodeHighlighter.highlight(item.content, isDark)
                        }

                        Text(
                            text = codeText,
                            modifier = Modifier.fillMaxWidth(),
                            style = com.hanan_bhatti.cobalt.ui.theme.LocalCobaltTypography.current.codeBlock,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (item.type == SavedItemType.MEDIA) {
                MediaDetailSection(
                    item = item,
                    viewModel = viewModel,
                    sharedTransitionScope = sharedTransitionScope,
                    animatedVisibilityScope = animatedVisibilityScope,
                    edgeToEdgeHero = true,
                    scrollOffsetProvider = { scrollState.value }
                )
            }

            if (backlinks.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                com.hanan_bhatti.cobalt.ui.components.markdown.ReferencedInBacklinksSection(
                    backlinks = backlinks,
                    onOpenItem = onOpenItem
                )
            }

            Spacer(modifier = Modifier.height(40.dp))
            
            if (showLeaveAppDialog) {
                com.hanan_bhatti.cobalt.ui.components.common.ExpressiveConfirmationDialog(
                    onDismissRequest = { showLeaveAppDialog = false },
                    title = stringResource(R.string.detail_external_link_title),
                    message = stringResource(R.string.detail_external_link_message),
                    confirmButtonText = stringResource(com.hanan_bhatti.cobalt.R.string.detail_leave_app),
                    onConfirm = {
                        showLeaveAppDialog = false
                        com.hanan_bhatti.cobalt.util.CobaltCustomTabsLauncher.launch(
                            context = context,
                            url = urlToOpen,
                            isDarkTheme = isDark,
                            itemId = item.id,
                            itemTitle = item.displayTitle(context)
                        )
                    },
                    dismissButtonText = stringResource(com.hanan_bhatti.cobalt.R.string.common_cancel),
                    isDestructive = false,
                    icon = painterResource(id = R.drawable.ic_custom_link_external)
                )
            }
            Spacer(modifier = Modifier.height(detailBottomBarHeight + 16.dp))
        }
        }
    }

    if (isNote && isSearchingNote) {
        val isImeOpen = WindowInsets.ime.asPaddingValues().calculateBottomPadding() > 0.dp
        val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val bottomPadding = if (isImeOpen) 10.dp else (navBottom + 12.dp)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 16.dp, end = 16.dp, bottom = bottomPadding)
            ) {
                NoteFloatingSearchBar(
                    item = item,
                    localHazeState = localHazeState,
                    onJump = { noteJump = it },
                    onClose = {
                        isSearchingNote = false
                        activeSearchQuery = ""
                        activeMatchOffset = null
                    },
                    useBlur = useBlur,
                    blurRadius = blurRadius,
                    blurOpacity = blurOpacity,
                    onSearchStateChanged = { query, offset, _, _ ->
                        activeSearchQuery = query
                        activeMatchOffset = offset
                    }
                )
            }
        }
    }

    val scrollAdapter = if (isNote) {
        noteScrollAdapter ?: rememberLazyListScrollAdapter(noteListState)
    } else {
        rememberScrollStateAdapter(scrollState)
    }

    FloatingScrollPill(
        adapter = scrollAdapter,
        localHazeState = localHazeState,
        modifier = Modifier.maybeOverlayChrome(
            sharedTransitionScope = sharedTransitionScope,
            animatedVisibilityScope = animatedVisibilityScope,
            enter = fadeIn(tween(durationMillis = 200, delayMillis = 120, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(durationMillis = 90, easing = LinearEasing)),
            zIndexInOverlay = 4f
        ),
        enabled = floatingScrollbarEnabled && floatingScrollbarNotes,
        useBlur = useBlur,
        blurRadius = blurRadius,
        blurOpacity = blurOpacity,
        topPadding = detailTopPillClearance,
        bottomPadding = detailBottomBarHeight + 16.dp
    )

    // Top floating pill controls (Close pill + merged Actions pill), scroll-reactive
    val topPillBg = cobaltBlurSurfaceColor(CobaltBlurSurfaceRole.FLOATING_PILL)
    val pillBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.30f else 0.42f)
    val isMediaHero = item.type == SavedItemType.MEDIA
    val openShareSheet: () -> Unit = {
        when {
            item.type == SavedItemType.LINK -> showLinkShareSheet = true
            item.type == SavedItemType.IMAGE -> showImageShareSheet = true
            item.type == SavedItemType.MEDIA -> showMovieShareSheet = true
            isNote -> showNoteShareSheet = true
            else -> viewModel.shareItem(item, context)
        }
    }

    val topBarsActiveBlur by remember(useBlur) {
        derivedStateOf { useBlur && bottomBarAlpha > 0.02f }
    }
    val bottomBarActiveBlur by remember(useBlur) {
        derivedStateOf { useBlur && bottomBarAlpha > 0.02f }
    }

    Row(
        modifier = Modifier
            .align(Alignment.TopCenter)
            .maybeOverlayChrome(
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = animatedVisibilityScope,
                enter = fadeIn(tween(durationMillis = 220, delayMillis = 70, easing = FastOutSlowInEasing)) +
                    slideInVertically(tween(durationMillis = 260, delayMillis = 70, easing = FastOutSlowInEasing)) { -it / 2 },
                exit = fadeOut(tween(durationMillis = 100, easing = LinearEasing)) +
                    slideOutVertically(tween(durationMillis = 120, easing = FastOutSlowInEasing)) { -it / 2 },
                zIndexInOverlay = 4f
            )
            .fillMaxWidth()
            .windowInsetsPadding(topSafeInsets)
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .offset {
                IntOffset(0, scrollTopHideY.roundToPx())
            }
            .graphicsLayer {
                alpha = bottomBarAlpha
            },
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        val closePillShape = androidx.compose.foundation.shape.CircleShape
        Box(
            modifier = Modifier
                .size(44.dp)
                .cobaltBlurSurface(
                    hazeState = localHazeState,
                    shape = closePillShape,
                    role = CobaltBlurSurfaceRole.FLOATING_PILL,
                    surfaceColor = topPillBg,
                    settings = blurSettings,
                    enabled = topBarsActiveBlur
                )
                .border(0.5.dp, pillBorderColor, closePillShape),
            contentAlignment = Alignment.Center
        ) {
            IconButton(
                onClick = {
                    if (isSearchingNote) {
                        isSearchingNote = false
                    } else {
                        onClose()
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .bounceClick()
                    .testTag("detail_back_button")
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_custom_back),
                    contentDescription = stringResource(R.string.common_back),
                    tint = if (isMediaHero && !useBlur) Color.White else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        val actionsPillShape = remember { RoundedCornerShape(50) }
        Box(contentAlignment = Alignment.TopEnd) {
            Row(
                modifier = Modifier
                    .height(44.dp)
                    .cobaltBlurSurface(
                        hazeState = localHazeState,
                        shape = actionsPillShape,
                        role = CobaltBlurSurfaceRole.FLOATING_PILL,
                        surfaceColor = topPillBg,
                        settings = blurSettings,
                        enabled = topBarsActiveBlur
                    )
                    .border(0.5.dp, pillBorderColor, actionsPillShape)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(
                    onClick = { viewModel.togglePinItem(item) },
                    modifier = Modifier
                        .size(38.dp)
                        .bounceClick()
                        .testTag("detail_pin_button")
                ) {
                    Icon(
                        painter = painterResource(id = if (item.isPinned) R.drawable.ic_custom_unpin else R.drawable.ic_custom_pin),
                        contentDescription = stringResource(if (item.isPinned) R.string.action_unpin_item else R.string.action_pin_item),
                        tint = when {
                            item.isPinned -> MaterialTheme.colorScheme.primary
                            isMediaHero && !useBlur -> Color.White
                            else -> MaterialTheme.colorScheme.onSurface
                        },
                        modifier = Modifier.size(19.dp)
                    )
                }
                IconButton(
                    onClick = { showActionsPopup = true },
                    modifier = Modifier
                        .size(38.dp)
                        .bounceClick()
                        .testTag("detail_more_options_button")
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_custom_more_vert),
                        contentDescription = stringResource(R.string.unified_note_body_a11y_note_actions),
                        tint = if (isMediaHero && !useBlur) Color.White else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            CobaltOriginPopupMenu(
                expanded = showActionsPopup,
                onDismissRequest = { showActionsPopup = false },
                alignment = Alignment.TopEnd,
                transformOrigin = TransformOrigin(1f, 0f),
                hazeState = localHazeState,
                blurSettings = blurSettings,
                useBlur = topBarsActiveBlur,
                verticalOffset = 52.dp,
                width = 228.dp
            ) {
                CobaltCleanMenuItem(
                    label = stringResource(if (item.isLocked) R.string.security_action_unlock else R.string.security_action_lock),
                    iconRes = if (item.isLocked) R.drawable.ic_custom_unlock else R.drawable.ic_custom_lock,
                    accentColor = if (item.isLocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    selected = item.isLocked,
                    onClick = {
                        showActionsPopup = false
                        if (viewModel.requiresVaultUnlockToLock()) {
                            pendingDetailUnlockAction = { viewModel.toggleLockItem(item) }
                        } else {
                            viewModel.toggleLockItem(item)
                        }
                    }
                )
                CobaltCleanMenuItem(
                    label = stringResource(if (item.isHidden) R.string.security_action_unhide else R.string.security_action_hide),
                    iconRes = if (item.isHidden) R.drawable.ic_custom_eye else R.drawable.ic_custom_eye_slash,
                    accentColor = if (item.isHidden) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    selected = item.isHidden,
                    onClick = {
                        showActionsPopup = false
                        viewModel.toggleHideItem(item)
                    }
                )
                if (isNote) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                    )
                    CobaltCleanMenuItem(
                        label = stringResource(R.string.unified_note_body_a11y_find_in_note),
                        iconRes = R.drawable.ic_custom_search,
                        accentColor = MaterialTheme.colorScheme.onSurface,
                        onClick = {
                            showActionsPopup = false
                            isSearchingNote = true
                        }
                    )
                    CobaltCleanMenuItem(
                        label = stringResource(R.string.note_actions_bottom_sheet_note_actions),
                        iconRes = R.drawable.ic_custom_more_vert,
                        accentColor = MaterialTheme.colorScheme.onSurface,
                        onClick = {
                            showActionsPopup = false
                            showNoteOptionsSheet = true
                        }
                    )
                }
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                )
                CobaltCleanMenuItem(
                    label = viewModel.deletionAction(),
                    iconRes = R.drawable.ic_custom_delete,
                    accentColor = MaterialTheme.colorScheme.error,
                    isDestructive = true,
                    onClick = {
                        showActionsPopup = false
                        showDeleteConfirm = true
                    }
                )
            }

            if (isNote) {
                NoteDetailActions(
                    item = item,
                    viewModel = viewModel,
                    plain = plainNote,
                    onPlainChange = { plainNote = it },
                    onJump = { noteJump = it },
                    onStartSearch = { isSearchingNote = true },
                    onDeleteClick = { showDeleteConfirm = true },
                    onShareClick = { showNoteShareSheet = true },
                    showButtons = false,
                    externalMenuExpanded = showNoteOptionsSheet,
                    onExternalMenuDismiss = { showNoteOptionsSheet = false }
                )
            }
        }
    }

    // Floating Audio Player above bottom Edit actions (slides down smoothly into its slot when Edit actions hide on scroll)
    if (showFloatingAudio) {
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .maybeOverlayChrome(
                    sharedTransitionScope = sharedTransitionScope,
                    animatedVisibilityScope = animatedVisibilityScope,
                    enter = fadeIn(tween(durationMillis = 220, delayMillis = 80, easing = FastOutSlowInEasing)) +
                        slideInVertically(tween(durationMillis = 280, delayMillis = 80, easing = FastOutSlowInEasing)) { it / 2 },
                    exit = fadeOut(tween(durationMillis = 100, easing = LinearEasing)) +
                        slideOutVertically(tween(durationMillis = 120, easing = FastOutSlowInEasing)) { it / 2 },
                    zIndexInOverlay = 4f
                )
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .graphicsLayer {
                    translationY = audioFloatOffsetY.toPx()
                }
        ) {
            com.hanan_bhatti.cobalt.ui.components.media.AudioPlayer(
                audioUri = item.thumbnailPath,
                accentColor = folderColor,
                hazeState = localHazeState,
                useBlur = useBlur,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    // Bottom floating pill bar (Share + Edit Item), scroll-reactive
    if (!isSearchingNote) {
        val bottomPillShape = remember { RoundedCornerShape(32.dp) }
        val detailBarBg = cobaltBlurSurfaceColor(CobaltBlurSurfaceRole.CHROME)
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .maybeOverlayChrome(
                    sharedTransitionScope = sharedTransitionScope,
                    animatedVisibilityScope = animatedVisibilityScope,
                    enter = fadeIn(tween(durationMillis = 220, delayMillis = 90, easing = FastOutSlowInEasing)) +
                        slideInVertically(tween(durationMillis = 280, delayMillis = 90, easing = FastOutSlowInEasing)) { it / 2 },
                    exit = fadeOut(tween(durationMillis = 100, easing = LinearEasing)) +
                        slideOutVertically(tween(durationMillis = 120, easing = FastOutSlowInEasing)) { it / 2 },
                    zIndexInOverlay = 4f
                )
                .navigationBarsPadding()
                .padding(horizontal = 40.dp, vertical = 12.dp)
                .graphicsLayer {
                    translationY = scrollBottomHideY.toPx()
                    alpha = bottomBarAlpha
                }
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (isExternalVideo || detailTransferProgress.active || detailTransferError != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (detailTransferProgress.active) {
                        com.hanan_bhatti.cobalt.ui.components.media.MediaTransferProgressCard(
                            progress = detailTransferProgress,
                            accentColor = folderColor
                        )
                    } else if (detailTransferError != null) {
                        detailTransferError?.let { err ->
                            com.hanan_bhatti.cobalt.ui.components.media.MediaTransferErrorCard(
                                error = err,
                                onRetry = { viewModel.rescueExternalVideo(item) },
                                onPickReplacement = {
                                    viewModel.dismissMediaTransferError()
                                    onEdit(item)
                                },
                                onOpenStorageSettings = {
                                    runCatching {
                                        context.startActivity(android.content.Intent(android.provider.Settings.ACTION_INTERNAL_STORAGE_SETTINGS))
                                    }
                                },
                                onDismiss = viewModel::dismissMediaTransferError
                            )
                        }
                    } else if (isExternalVideo) {
                        Surface(
                            onClick = { viewModel.rescueExternalVideo(item) },
                            shape = androidx.compose.foundation.shape.CircleShape,
                            color = folderColor,
                            shadowElevation = 6.dp,
                            modifier = Modifier.bounceClick()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_custom_download),
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Save to Cobalt",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
            Row(
                modifier = Modifier
                    .widthIn(min = 240.dp, max = 320.dp)
                    .onSizeChanged { bottomPillHeightPx = it.height }
                    .cobaltBlurSurface(
                        hazeState = localHazeState,
                        shape = bottomPillShape,
                        role = CobaltBlurSurfaceRole.CHROME,
                        surfaceColor = detailBarBg,
                        settings = blurSettings,
                        enabled = bottomBarActiveBlur
                    )
                    .border(0.5.dp, pillBorderColor, bottomPillShape)
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = androidx.compose.foundation.shape.CircleShape,
                    color = if (useBlur) {
                        Color.Transparent
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f)
                    },
                    modifier = Modifier.size(44.dp)
                ) {
                    IconButton(
                        onClick = openShareSheet,
                        modifier = Modifier.fillMaxSize().bounceClick().testTag("detail_bottom_share_button")
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_custom_share),
                            contentDescription = stringResource(R.string.detail_screen_a11y_share),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Button(
                    onClick = { onEdit(item) },
                    shape = androidx.compose.foundation.shape.CircleShape,
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .bounceClick()
                        .testTag("detail_bottom_edit_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = folderColor,
                        contentColor = Color.White
                    )
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_custom_edit),
                        contentDescription = stringResource(R.string.detail_screen_a11y_edit),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.detail_screen_edit_item), fontWeight = FontWeight.Bold)
                }
            }
            }
        }
    }

        fullscreenImageIndex?.let { startIndex ->
            FullscreenImageGalleryOverlay(
                attachments = imageAttachments,
                initialIndex = startIndex,
                originBounds = galleryOriginBounds,
                onActiveTransitionIndexChange = { hiddenOriginIndex = it },
                onDismissFinished = {
                    fullscreenImageIndex = null
                    hiddenOriginIndex = null
                },
                onPageChanged = { activeImageIndex = it },
                onShareCurrent = { currentIndex ->
                    activeImageIndex = currentIndex
                    fullscreenImageIndex = null
                    hiddenOriginIndex = null
                    showImageShareSheet = true
                },
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(50f)
            )
        }

        embedFullscreenGallery?.let { (embedPhotos, embedStartIndex, embedGroupKey) ->
            FullscreenImageGalleryOverlay(
                attachments = embedPhotos,
                initialIndex = embedStartIndex,
                originBounds = if (embedGroupKey.isNotEmpty()) mentionImageOriginRegistry.boundsFor(embedGroupKey) else emptyMap(),
                onActiveTransitionIndexChange = { activeIdx ->
                    mentionImageOriginRegistry.hiddenTarget = if (embedGroupKey.isNotEmpty() && activeIdx != null) {
                        embedGroupKey to activeIdx
                    } else {
                        null
                    }
                },
                onDismissFinished = {
                    mentionImageOriginRegistry.hiddenTarget = null
                    embedFullscreenGallery = null
                },
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(52f)
            )
        }
        } // CompositionLocalProvider
    }

    pendingDetailUnlockAction?.let { _ ->
        val lockState by viewModel.lockState.collectAsState()
        val bioEnabled by viewModel.biometricUnlockEnabled.collectAsState()
        val disableBioWithDecoy by viewModel.disableBiometricWhenDecoy.collectAsState()
        val allowBio = bioEnabled && !(lockState.isDecoyConfigured && disableBioWithDecoy)
        com.hanan_bhatti.cobalt.ui.components.security.VaultUnlockDialog(
            viewModel = viewModel,
            biometricAllowed = allowBio,
            onDismiss = { pendingDetailUnlockAction = null },
            onUnlocked = {
                val action = pendingDetailUnlockAction
                pendingDetailUnlockAction = null
                action?.invoke()
            },
        )
    }

    if (showDeleteConfirm) {
        com.hanan_bhatti.cobalt.ui.components.common.ExpressiveConfirmationDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = viewModel.deletionAction(),
            message = viewModel.deletionMessage(),
            confirmButtonText = viewModel.deletionAction(),
            onConfirm = {
                showDeleteConfirm = false
                viewModel.deleteSavedItem(item)
                onClose()
            },
            dismissButtonText = stringResource(com.hanan_bhatti.cobalt.R.string.common_cancel),
            isDestructive = true
        )
    }

    if (showLinkShareSheet && item.type == SavedItemType.LINK) {
        com.hanan_bhatti.cobalt.ui.components.share.LinkShareBottomSheet(
            item = item,
            onDismissRequest = { showLinkShareSheet = false }
        )
    }

    if (showImageShareSheet && item.type == SavedItemType.IMAGE) {
        com.hanan_bhatti.cobalt.ui.components.share.ImageShareBottomSheet(
            item = item,
            selectedImageIndex = activeImageIndex,
            onDismissRequest = { showImageShareSheet = false }
        )
    }

    if (showMovieShareSheet && item.type == SavedItemType.MEDIA) {
        com.hanan_bhatti.cobalt.ui.components.share.MovieShareBottomSheet(
            item = item,
            onDismissRequest = { showMovieShareSheet = false }
        )
    }

    if (showNoteShareSheet && com.hanan_bhatti.cobalt.notes.NotePersistence.isNote(item)) {
        com.hanan_bhatti.cobalt.ui.components.share.NoteShareBottomSheet(
            item = item,
            onDismissRequest = { showNoteShareSheet = false }
        )
    }
}
