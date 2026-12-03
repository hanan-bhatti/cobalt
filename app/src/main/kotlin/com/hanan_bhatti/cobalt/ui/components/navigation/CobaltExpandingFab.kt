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

package com.hanan_bhatti.cobalt.ui.components.navigation
import androidx.compose.ui.res.stringResource
import androidx.activity.compose.BackHandler
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.*
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextRange
import androidx.compose.animation.core.MutableTransitionState
import com.hanan_bhatti.cobalt.ui.components.notes.MarkdownAccessoryToolbar
import com.hanan_bhatti.cobalt.ui.components.markdown.MarkdownVisualTransformation


import androidx.compose.animation.*
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import kotlin.math.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.data.model.SavedItemType
import com.hanan_bhatti.cobalt.util.displayTitle
import kotlinx.coroutines.launch
import com.hanan_bhatti.cobalt.ui.components.common.bounceClick
import com.hanan_bhatti.cobalt.ui.viewmodel.CobaltViewModel
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeState
import com.hanan_bhatti.cobalt.core.performance.DevicePerformance
import com.hanan_bhatti.cobalt.ui.theme.*
import androidx.compose.foundation.isSystemInDarkTheme
import com.hanan_bhatti.cobalt.ui.components.archive.FolderBottomSheet
import com.hanan_bhatti.cobalt.ui.components.common.CharacterLimitSubscript
import com.hanan_bhatti.cobalt.ui.components.common.CobaltBlurSurfaceRole
import com.hanan_bhatti.cobalt.ui.components.common.CobaltBlurredSheetDialog
import com.hanan_bhatti.cobalt.ui.components.common.clampWithCharLimit
import com.hanan_bhatti.cobalt.ui.components.common.cobaltBackdropFallbackColor
import com.hanan_bhatti.cobalt.ui.components.common.cobaltBlurSurface
import com.hanan_bhatti.cobalt.ui.components.common.cobaltBlurSurfaceColor
import com.hanan_bhatti.cobalt.ui.components.common.cobaltHazeEffect
import com.hanan_bhatti.cobalt.ui.components.common.rememberCobaltBlurEnabled
import com.hanan_bhatti.cobalt.ui.components.common.resolveInputLayoutDirection
import com.hanan_bhatti.cobalt.ui.components.markdown.MarkdownText
import com.hanan_bhatti.cobalt.ui.components.notes.CobaltSelectionFormattingScope
import com.hanan_bhatti.cobalt.ui.components.notes.CobaltSelectionMenuHost
import com.hanan_bhatti.cobalt.ui.components.notes.rememberTextImportAction
import com.hanan_bhatti.cobalt.ui.theme.LocalCobaltTypography


data class RadialMenuItem(
    val iconResId: Int,
    val label: String,
    val color: Color,
    val action: () -> Unit
)

@OptIn(ExperimentalHazeApi::class)
@Composable
fun CobaltExpandingFab(
    viewModel: CobaltViewModel,
    hazeState: HazeState,
    compactMenu: Boolean,
    isFabExpanded: Boolean,
    onFabExpandedChange: (Boolean) -> Unit
) {
    var showAddFolderDialog by remember { mutableStateOf(false) }
    var showQuickNoteOverlay by remember { mutableStateOf(false) }
    var userHasEditedInSession by remember(showQuickNoteOverlay) { mutableStateOf(false) }
    val importText = rememberTextImportAction(viewModel)
    val quickDraft by viewModel.quickDraft.collectAsState()
    val captureTitle = quickDraft.title
    val captureContent = quickDraft.text
    LaunchedEffect(showQuickNoteOverlay) { if (showQuickNoteOverlay) viewModel.loadQuickDraft() }

    val quickNoteRequested by viewModel.showQuickNoteRequested.collectAsState()
    LaunchedEffect(quickNoteRequested) {
        if (quickNoteRequested) {
            showQuickNoteOverlay = true
            viewModel.consumeQuickNoteRequest()
        }
    }

    val isSelectionMode by viewModel.isSelectionMode.collectAsState()
    val allItems by viewModel.allItems.collectAsState()
    val trashedItemIds by viewModel.trashedItemIds.collectAsState()
    val customFolders by viewModel.customFolders.collectAsState()
    val isSaving by viewModel.isSaving.collectAsState()
    val blurSettings by viewModel.blurSettings.collectAsState()
    val useMaterialNavBar by viewModel.useMaterialNavBar.collectAsState()
    val fabBottomMargin by animateDpAsState(
        targetValue = if (useMaterialNavBar) 96.dp else 16.dp,
        label = "fabBottomMargin"
    )

    if (isSelectionMode) return

    val useBlur = rememberCobaltBlurEnabled(blurSettings)

    val isDark = com.hanan_bhatti.cobalt.ui.theme.LocalIsDarkTheme.current
    var showMoreActions by remember { mutableStateOf(false) }
    val imageAction = rememberFabImageAction(viewModel, hazeState = hazeState, useBlur = useBlur)
    BackHandler(enabled = isFabExpanded) { onFabExpandedChange(false) }
    val items = listOf(
        RadialMenuItem(R.drawable.ic_custom_edit, androidx.compose.ui.res.stringResource(com.hanan_bhatti.cobalt.R.string.dock_action_note), CategoryText.toThemeColor(isDark)) { showQuickNoteOverlay = true },
        RadialMenuItem(R.drawable.ic_custom_link, androidx.compose.ui.res.stringResource(com.hanan_bhatti.cobalt.R.string.dock_action_link), CategoryLink.toThemeColor(isDark)) { viewModel.startManualCapture(SavedItemType.LINK) },
        RadialMenuItem(R.drawable.ic_custom_image, androidx.compose.ui.res.stringResource(com.hanan_bhatti.cobalt.R.string.capture_category_image), CategoryImage.toThemeColor(isDark), imageAction),
        RadialMenuItem(R.drawable.ic_custom_voice, androidx.compose.ui.res.stringResource(com.hanan_bhatti.cobalt.R.string.fab_capture_voice), CategoryAudio.toThemeColor(isDark)) { viewModel.startManualCapture(SavedItemType.AUDIO) },
        RadialMenuItem(R.drawable.ic_transfer_import, androidx.compose.ui.res.stringResource(com.hanan_bhatti.cobalt.R.string.global_expanding_fab_import), CategoryText.toThemeColor(isDark), importText),
        RadialMenuItem(R.drawable.ic_custom_more_vert, androidx.compose.ui.res.stringResource(com.hanan_bhatti.cobalt.R.string.fab_capture_more), MaterialTheme.colorScheme.onSurface) { showMoreActions = true }
    )
    if (showMoreActions) FabActionSheet(stringResource(R.string.fab_copy_more_actions), listOf(
        RadialMenuItem(R.drawable.ic_custom_movie, stringResource(R.string.fab_copy_media), CategoryMedia.toThemeColor(isDark)) { viewModel.openMediaSearchSheet() },
        RadialMenuItem(R.drawable.ic_custom_add_folder, stringResource(R.string.fab_copy_new_folder), DefaultFolderColor.toThemeColor(isDark)) { showAddFolderDialog = true },
        RadialMenuItem(R.drawable.ic_custom_video, androidx.compose.ui.res.stringResource(com.hanan_bhatti.cobalt.R.string.capture_category_video), CategoryVideo.toThemeColor(isDark)) { viewModel.startManualCapture(SavedItemType.VIDEO) },
        RadialMenuItem(R.drawable.ic_custom_code, androidx.compose.ui.res.stringResource(com.hanan_bhatti.cobalt.R.string.settings_category_code), CategoryCode.toThemeColor(isDark)) { viewModel.startManualCapture(SavedItemType.CODE) }
    ), onDismiss = { showMoreActions = false }, hazeState = hazeState, useBlur = useBlur)
    if (compactMenu && isFabExpanded) FabActionSheet(stringResource(R.string.fab_copy_add), items, onDismiss = { onFabExpandedChange(false) }, hazeState = hazeState, useBlur = useBlur)
    val navInsets = androidx.compose.foundation.layout.WindowInsets.navigationBars
    val bottomPadding = navInsets.asPaddingValues().calculateBottomPadding()
    val blurSurfaceColor = cobaltBlurSurfaceColor(CobaltBlurSurfaceRole.CHROME)
    val baseFabModifier = Modifier.cobaltBlurSurface(
        hazeState = hazeState,
        shape = CircleShape,
        role = CobaltBlurSurfaceRole.CHROME,
        surfaceColor = blurSurfaceColor,
        settings = blurSettings,
        enabled = useBlur
    )
    val fabFallbackColor = MaterialTheme.colorScheme.surfaceContainerHigh
    Box(modifier = Modifier.fillMaxSize()) {
        if (isFabExpanded && !compactMenu) {
            val scrimColor = if (useBlur && blurSettings.dialogBackdropBlurEnabled) {
                val scrimBase = if (isDark) Color.Black else MaterialTheme.colorScheme.surfaceContainerLowest
                val scrimAlpha = if (isDark) {
                    (blurSettings.tintStrength * 0.9f).coerceIn(0.18f, 0.50f)
                } else {
                    (blurSettings.tintStrength * 0.65f).coerceIn(0.12f, 0.34f)
                }
                scrimBase.copy(alpha = scrimAlpha)
            } else {
                cobaltBackdropFallbackColor(isDark)
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scrimColor)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onFabExpandedChange(false) }
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(bottom = bottomPadding)
                .padding(bottom = fabBottomMargin, end = 16.dp)
        ) {
            if (compactMenu) FloatingActionButton(onClick = { onFabExpandedChange(true) }, modifier = baseFabModifier.testTag("fab_expand")) {
                Icon(painterResource(R.drawable.ic_custom_plus), stringResource(R.string.fab_copy_add_options))
            } else GestureRadialFab(
                items = items,
                isExpanded = isFabExpanded,
                onToggleExpand = onFabExpandedChange,
                fabBaseModifier = baseFabModifier,
                fabContainerColor = if (useBlur) Color.Transparent else fabFallbackColor,
                fabContentColor = MaterialTheme.colorScheme.onSurface,
                mainIconResId = R.drawable.ic_custom_plus
            )
        }
    }

    FolderBottomSheet(
        isVisible = showAddFolderDialog,
        onDismiss = { showAddFolderDialog = false },
        initialFolder = null,
        onSave = { folder, _ ->
            viewModel.createFolder(folder.name, folder.colorHex, folder.iconName, folder.isPinned)
            showAddFolderDialog = false
        },
        useBlur = useBlur,
        hazeState = hazeState,
        existingFolderNames = customFolders
    )

    QuickNoteBottomSheet(
        isVisible = showQuickNoteOverlay,
        onDismiss = {
            showQuickNoteOverlay = false
        },
        onCancel = {
            showQuickNoteOverlay = false
            viewModel.discardQuickDraft()
        },
        captureTitle = captureTitle,
        onTitleChange = {
            userHasEditedInSession = true
            viewModel.updateQuickDraftTitle(it)
        },
        captureContent = captureContent,
        onContentChange = {
            userHasEditedInSession = true
            viewModel.updateQuickDraft(it)
        },
        isSaving = isSaving || !quickDraft.ready || quickDraft.busy,
        savedDraftPreview = quickDraft.snapshot?.takeIf { !quickDraft.pending && !quickDraft.busy && captureContent.isEmpty() && it.bytes > 0 }?.preview,
        draftError = quickDraft.error,
        onRetryDraft = viewModel::loadQuickDraft,
        hasPendingDraft = quickDraft.pending || quickDraft.snapshot != null,
        onContinueInEditor = {
            if (captureContent.isBlank() && !quickDraft.pending && quickDraft.snapshot == null) {
                showQuickNoteOverlay = false
                viewModel.startManualCapture(SavedItemType.TEXT)
            } else viewModel.saveQuickDraft(emptyList(), edit = true, onSaved = { showQuickNoteOverlay = false })
        },
        onRestoreDraft = {
            viewModel.saveQuickDraft(emptyList(), open = true, edit = true, onSaved = { showQuickNoteOverlay = false })
        },

        onSave = {
            viewModel.saveQuickDraft(emptyList()) {
                showQuickNoteOverlay = false
            }
        },
        useBlur = useBlur,
        hazeState = hazeState,
        mentionItems = allItems,
        trashedIds = trashedItemIds,
        onCreateMentionGallery = { uris ->
            viewModel.createMentionableGalleryItem(uris)
        }
    )
}

@Composable
fun GestureRadialFab(
    items: List<RadialMenuItem>,
    isExpanded: Boolean,
    onToggleExpand: (Boolean) -> Unit,
    fabBaseModifier: Modifier = Modifier,
    fabContainerColor: Color,
    fabContentColor: Color,
    mainIconResId: Int
) {
    var highlightedIndex by remember { mutableIntStateOf(-1) }
    val currentItems by rememberUpdatedState(items)
    val currentExpanded by rememberUpdatedState(isExpanded)
    val toggle by rememberUpdatedState(onToggleExpand)
    val haptics = LocalHapticFeedback.current
    val radius = if (items.size > 5) 192.dp else 160.dp
    val density = LocalDensity.current
    val radiusPx = with(density) { radius.toPx() }
    val progress by animateFloatAsState(if (isExpanded) 1f else 0f,
        spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow))
    LaunchedEffect(isExpanded) { if (!isExpanded) highlightedIndex = -1 }
    BackHandler(enabled = isExpanded) { onToggleExpand(false) }

    fun highlight(index: Int) {
        if (index != highlightedIndex) {
            highlightedIndex = index
            if (index >= 0) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    Box(contentAlignment = Alignment.BottomEnd) {
        if (progress > 0.01f) {
            items.forEachIndexed { index, item ->
                val angle = Math.toRadians(180.0 + if (items.size > 1) 90.0 * index / (items.size - 1) else 0.0)
                val active = index == highlightedIndex
                val scale by animateFloatAsState(if (active) 1.08f else 1f, spring())
                Box(Modifier.offset {
                    IntOffset((cos(angle) * radiusPx * progress - with(density) { 4.dp.toPx() }).roundToInt(),
                        (sin(angle) * radiusPx * progress - with(density) { 4.dp.toPx() }).roundToInt())
                }.size(48.dp).graphicsLayer { alpha = progress; scaleX = scale; scaleY = scale }
                    .then(fabBaseModifier).clip(CircleShape)
                    .background(if (active) item.color.copy(alpha = 1f) else fabContainerColor)
                    .semantics { selected = active }
                    .clickable(enabled = isExpanded, onClickLabel = item.label) {
                        highlight(index)
                        onToggleExpand(false)
                        item.action()
                    }, contentAlignment = Alignment.Center) {
                    Icon(painterResource(item.iconResId), item.label, tint = if (active) radialFabIconColor(item.color.copy(alpha = 1f)) else item.color,
                        modifier = Modifier.size(22.dp))
                }
            }
            val label = items.getOrNull(highlightedIndex)?.label ?: stringResource(R.string.fab_copy_choose_action)
            Surface(Modifier.align(Alignment.BottomEnd).offset(y = -(radius + 56.dp)),
                shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Text(label, Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
            }
        }
        val expandedDescription = stringResource(if (isExpanded) R.string.a11y_expanded else R.string.a11y_collapsed)
        val addOptionsDescription = stringResource(R.string.a11y_add_options)
        Box(Modifier.size(56.dp).testTag("fab_expand").then(fabBaseModifier)
            .semantics {
                contentDescription = addOptionsDescription
                stateDescription = expandedDescription
                role = androidx.compose.ui.semantics.Role.Button
                onClick { toggle(!currentExpanded); true }
            }
            .pointerInput(items.size, radiusPx) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    val initiallyExpanded = currentExpanded
                    var dragged = false
                    var held = false
                    var cancelled = false
                    try {
                        while (true) {
                            val event = if (!held && !dragged) {
                                withTimeoutOrNull((viewConfiguration.longPressTimeoutMillis -
                                    (android.os.SystemClock.uptimeMillis() - down.uptimeMillis)).coerceAtLeast(1)) { awaitPointerEvent() }
                            } else awaitPointerEvent()
                            if (event == null) {
                                held = true
                                toggle(true)
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                continue
                            }
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change == null || event.changes.size != 1 || change.isConsumed) { cancelled = true; break }
                            if (!change.pressed) {
                                change.consume()
                                if (dragged) {
                                    val index = highlightedIndex
                                    toggle(false)
                                    if (index in currentItems.indices) currentItems[index].action()
                                } else toggle(if (held) true else !initiallyExpanded)
                                break
                            }
                            if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) dragged = true
                            if (dragged) {
                                toggle(true)
                                val delta = change.position - Offset(size.width / 2f, size.height / 2f)
                                highlight(radialFabIndex(delta.x / density.density, delta.y / density.density, radius.value, currentItems.size))
                            }
                            change.consume()
                        }
                    } finally {
                        if (cancelled || !currentEvent.changes.all { !it.pressed }) {
                            if (dragged || held) toggle(false)
                        }
                        highlight(-1)
                    }
                }
            }.background(fabContainerColor, CircleShape), contentAlignment = Alignment.Center) {
            val rotation by animateFloatAsState(if (isExpanded) 45f else 0f)
            Icon(painterResource(mainIconResId), null, tint = fabContentColor,
                modifier = Modifier.size(24.dp).graphicsLayer { rotationZ = rotation })
        }
    }
}


@OptIn(ExperimentalHazeApi::class)
@Composable
fun ClassicExpandingFab(viewModel: CobaltViewModel, hazeState: HazeState) {
    var isFabExpanded by remember { mutableStateOf(false) }
    var showAddFolderDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    var showQuickNoteOverlay by remember { mutableStateOf(false) }
    var userHasEditedInSession by remember(showQuickNoteOverlay) { mutableStateOf(false) }
    val importText = rememberTextImportAction(viewModel)
    val quickDraft by viewModel.quickDraft.collectAsState()
    val captureTitle = quickDraft.title
    val captureContent = quickDraft.text
    LaunchedEffect(showQuickNoteOverlay) { if (showQuickNoteOverlay) viewModel.loadQuickDraft() }

    val quickNoteRequested by viewModel.showQuickNoteRequested.collectAsState()
    LaunchedEffect(quickNoteRequested) {
        if (quickNoteRequested) {
            showQuickNoteOverlay = true
            viewModel.consumeQuickNoteRequest()
        }
    }

    val isSelectionMode by viewModel.isSelectionMode.collectAsState()
    val allItems by viewModel.allItems.collectAsState()
    val trashedItemIds by viewModel.trashedItemIds.collectAsState()
    val customFolders by viewModel.customFolders.collectAsState()
    val isSaving by viewModel.isSaving.collectAsState()
    val blurSettings by viewModel.blurSettings.collectAsState()
    val useMaterialNavBar by viewModel.useMaterialNavBar.collectAsState()
    val fabBottomMargin by animateDpAsState(
        targetValue = if (useMaterialNavBar) 96.dp else 16.dp,
        label = "fabBottomMargin"
    )

    if (isSelectionMode) return

    val useBlur = rememberCobaltBlurEnabled(blurSettings)

    Box(modifier = Modifier.fillMaxSize()) {
        // Scrim: fillMaxSize so it covers HomeScreen lazy list date headers
        androidx.compose.animation.AnimatedVisibility(
            visible = isFabExpanded,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            val isDarkTheme = LocalIsDarkTheme.current
            val scrimSurface = if (isDarkTheme) Color.Black else MaterialTheme.colorScheme.surfaceContainerLowest
            val scrimTint = if (isDarkTheme) {
                (blurSettings.tintStrength * 0.9f).coerceIn(0.18f, 0.50f)
            } else {
                (blurSettings.tintStrength * 0.65f).coerceIn(0.12f, 0.34f)
            }
            val bgModifier = if (useBlur) {
                Modifier
                    .fillMaxSize()
                    .cobaltHazeEffect(
                        hazeState = hazeState,
                        surfaceColor = scrimSurface,
                        settings = blurSettings,
                        isScrim = false,
                        role = CobaltBlurSurfaceRole.SCRIM,
                        tintAlphaOverride = scrimTint
                    )
            } else {
                Modifier
                    .fillMaxSize()
                    .background(cobaltBackdropFallbackColor(isDarkTheme))
            }

            Box(
                modifier = bgModifier
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        isFabExpanded = false
                    }
            )
        }

        val navInsets = androidx.compose.foundation.layout.WindowInsets.navigationBars
        val bottomPadding = navInsets.asPaddingValues().calculateBottomPadding()
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(bottom = bottomPadding)
                .padding(bottom = fabBottomMargin, end = 16.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = isFabExpanded,
                    enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                    exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
                ) {
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(bottom = 8.dp)
                    ) {
                        // Movie / Anime
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.global_expanding_fab_movie_anime), color = Color.White, fontWeight = FontWeight.Medium, modifier = Modifier.padding(end = 8.dp))
                            SmallFloatingActionButton(
                                onClick = {
                                    isFabExpanded = false
                                    viewModel.openMediaSearchSheet()
                                },
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentColor = MaterialTheme.colorScheme.primary
                            ) {
                                Icon(painter = painterResource(id = R.drawable.ic_custom_movie), contentDescription = stringResource(R.string.global_expanding_fab_a11y_movie_anime))
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.global_expanding_fab_import), color = Color.White, fontWeight = FontWeight.Medium, modifier = Modifier.padding(end = 8.dp))
                            SmallFloatingActionButton(onClick = { isFabExpanded = false; importText() },
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentColor = MaterialTheme.colorScheme.primary) {
                                Icon(painterResource(R.drawable.ic_transfer_import), contentDescription = stringResource(R.string.global_expanding_fab_a11y_import_bookmarks_or_notes))
                            }
                        }

                        // Quick Note
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.global_expanding_fab_quick_note), color = Color.White, fontWeight = FontWeight.Medium, modifier = Modifier.padding(end = 8.dp))
                            SmallFloatingActionButton(
                                onClick = {
                                    isFabExpanded = false
                                    showQuickNoteOverlay = true
                                },
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentColor = MaterialTheme.colorScheme.primary
                            ) {
                                Icon(painter = painterResource(id = R.drawable.ic_custom_edit), contentDescription = stringResource(R.string.global_expanding_fab_a11y_quick_note))
                            }
                        }

                        // Voice Memo
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.global_expanding_fab_voice_memo), color = Color.White, fontWeight = FontWeight.Medium, modifier = Modifier.padding(end = 8.dp))
                            SmallFloatingActionButton(
                                onClick = {
                                    isFabExpanded = false
                                    viewModel.startManualCapture(SavedItemType.AUDIO)
                                },
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentColor = MaterialTheme.colorScheme.primary
                            ) {
                                Icon(painter = painterResource(id = R.drawable.ic_custom_voice), contentDescription = stringResource(R.string.global_expanding_fab_a11y_voice_memo))
                            }
                        }

                        // New Folder
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.global_expanding_fab_new_folder), color = Color.White, fontWeight = FontWeight.Medium, modifier = Modifier.padding(end = 8.dp))
                            SmallFloatingActionButton(
                                onClick = {
                                    isFabExpanded = false
                                    showAddFolderDialog = true
                                },
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentColor = MaterialTheme.colorScheme.primary
                            ) {
                                Icon(painter = painterResource(id = R.drawable.ic_custom_add_folder), contentDescription = stringResource(R.string.global_expanding_fab_a11y_new_folder))
                            }
                        }

                        // New Item
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.global_expanding_fab_new_item), color = Color.White, fontWeight = FontWeight.Medium, modifier = Modifier.padding(end = 8.dp))
                            SmallFloatingActionButton(
                                onClick = {
                                    isFabExpanded = false
                                    viewModel.startManualCapture(SavedItemType.TEXT)
                                },
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentColor = MaterialTheme.colorScheme.primary
                            ) {
                                Icon(painter = painterResource(id = R.drawable.ic_custom_plus), contentDescription = stringResource(R.string.global_expanding_fab_a11y_new_item))
                            }
                        }
                    }
                }

                val fabBlurSurfaceColor = cobaltBlurSurfaceColor(CobaltBlurSurfaceRole.CHROME)
                val fabModifier = Modifier
                    .testTag("fab_expand")
                    .size(56.dp)
                    .cobaltBlurSurface(
                        hazeState = hazeState,
                        shape = CircleShape,
                        role = CobaltBlurSurfaceRole.CHROME,
                        surfaceColor = fabBlurSurfaceColor,
                        settings = blurSettings,
                        enabled = useBlur
                    )

                val fabInteractionSource = remember { MutableInteractionSource() }
                FloatingActionButton(
                    onClick = { isFabExpanded = !isFabExpanded },
                    shape = CircleShape,
                    interactionSource = fabInteractionSource,
                    elevation = FloatingActionButtonDefaults.elevation(
                        defaultElevation = 0.dp,
                        pressedElevation = 0.dp,
                        focusedElevation = 0.dp,
                        hoveredElevation = 0.dp
                    ),
                    containerColor = if (useBlur) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    modifier = fabModifier
                        .bounceClick(fabInteractionSource)
                        .clip(CircleShape)
                ) {
                    val rotation by animateFloatAsState(targetValue = if (isFabExpanded) 45f else 0f)
                    Icon(
                        painter = painterResource(id = R.drawable.ic_custom_plus),
                        contentDescription = stringResource(R.string.global_expanding_fab_a11y_add_options),
                        modifier = Modifier.graphicsLayer(rotationZ = rotation)
                    )
                }
            }
        }
    }

    FolderBottomSheet(
        isVisible = showAddFolderDialog,
        onDismiss = { showAddFolderDialog = false },
        initialFolder = null,
        onSave = { folder, _ ->
            viewModel.createFolder(folder.name, folder.colorHex, folder.iconName, folder.isPinned)
            showAddFolderDialog = false
        },
        useBlur = useBlur,
        hazeState = hazeState,
        existingFolderNames = customFolders
    )

    QuickNoteBottomSheet(
        isVisible = showQuickNoteOverlay,
        onDismiss = {
            showQuickNoteOverlay = false
        },
        onCancel = {
            showQuickNoteOverlay = false
            viewModel.discardQuickDraft()
        },
        captureTitle = captureTitle,
        onTitleChange = {
            userHasEditedInSession = true
            viewModel.updateQuickDraftTitle(it)
        },
        captureContent = captureContent,
        onContentChange = {
            userHasEditedInSession = true
            viewModel.updateQuickDraft(it)
        },
        isSaving = isSaving || !quickDraft.ready || quickDraft.busy,
        savedDraftPreview = quickDraft.snapshot?.takeIf { !quickDraft.pending && !quickDraft.busy && captureContent.isEmpty() && it.bytes > 0 }?.preview,
        draftError = quickDraft.error,
        onRetryDraft = viewModel::loadQuickDraft,
        hasPendingDraft = quickDraft.pending || quickDraft.snapshot != null,
        onRestoreDraft = {
            viewModel.saveQuickDraft(emptyList(), open = true, edit = true, onSaved = { showQuickNoteOverlay = false })
        },
        onContinueInEditor = {
            viewModel.saveQuickDraft(emptyList(), open = true, edit = true, onSaved = { showQuickNoteOverlay = false })
        },
        onSave = {
            viewModel.saveQuickDraft(emptyList()) {
                showQuickNoteOverlay = false
            }
        },
        useBlur = useBlur,
        hazeState = hazeState,
        mentionItems = allItems,
        trashedIds = trashedItemIds,
        onCreateMentionGallery = { uris ->
            viewModel.createMentionableGalleryItem(uris)
        }
    )
}


@Composable
fun QuickNoteBottomSheet(
    isVisible: Boolean,
    onDismiss: () -> Unit,
    captureTitle: String,
    onTitleChange: (String) -> Unit,
    captureContent: String,
    onContentChange: (String) -> Unit,
    isSaving: Boolean,
    onSave: () -> Unit,
    @Suppress("UNUSED_PARAMETER") useBlur: Boolean,
    @Suppress("UNUSED_PARAMETER") hazeState: HazeState,
    savedDraftPreview: String? = null,
    draftError: String? = null,
    hasPendingDraft: Boolean = false,
    onRetryDraft: () -> Unit = {},
    onRestoreDraft: () -> Unit = {},
    onContinueInEditor: (() -> Unit)? = null,
    onCancel: () -> Unit = onDismiss,
    mentionItems: List<SavedItem> = emptyList(),
    trashedIds: Set<String> = emptySet(),
    onCreateMentionGallery: (suspend (List<android.net.Uri>) -> SavedItem?)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val titleFocusRequester = remember { FocusRequester() }
    var didRequestInitialFocus by remember(isVisible) { mutableStateOf(false) }

    var contentValue by remember(isVisible) {
        mutableStateOf(TextFieldValue(text = captureContent, selection = TextRange(captureContent.length)))
    }
    var locallyEdited by remember(isVisible) { mutableStateOf(false) }
    LaunchedEffect(captureContent, isSaving) {
        // Hydrate a loading draft once. Persistence echoes never own live input.
        if (!locallyEdited && contentValue.text != captureContent) {
            contentValue = TextFieldValue(captureContent, selection = TextRange(captureContent.length))
        }
    }
    fun submitContent(text: String) { locallyEdited = true; onContentChange(text) }
    var isPreviewMode by remember { mutableStateOf(false) }
    var showMentionPicker by remember { mutableStateOf(false) }
    var isCreatingPhotos by remember { mutableStateOf(false) }

    val activeMentionQuery = remember(contentValue, isPreviewMode, savedDraftPreview) {
        if (!isPreviewMode && savedDraftPreview == null && contentValue.selection.collapsed) {
            com.hanan_bhatti.cobalt.notes.CobaltMentionParser.extractActiveQueryAtCursor(
                contentValue.text,
                contentValue.selection.start
            )
        } else null
    }

    fun insertMentionToken(target: SavedItem, asStandaloneBlock: Boolean) {
        val title = target.displayTitle(context)
        val updated = com.hanan_bhatti.cobalt.notes.CobaltMentionParser.applyMentionInsertion(
            current = contentValue,
            title = title,
            itemId = target.id,
            activeQuery = activeMentionQuery,
            asStandaloneBlock = asStandaloneBlock
        )
        if (!com.hanan_bhatti.cobalt.notes.NoteEditorWindows.requiresWindow(updated.text)) {
            contentValue = updated
        }
        submitContent(updated.text)
    }

    val quickNotePhotoPicker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        val creator = onCreateMentionGallery
        if (uris.isNotEmpty() && creator != null && !isCreatingPhotos) {
            isCreatingPhotos = true
            scope.launch {
                try {
                    val created = creator(uris)
                    if (created != null) {
                        insertMentionToken(created, asStandaloneBlock = true)
                        showMentionPicker = false
                    }
                } finally {
                    isCreatingPhotos = false
                }
            }
        }
    }

    val transitionState = remember { MutableTransitionState(isVisible) }
    transitionState.targetState = isVisible

    if (transitionState.currentState || transitionState.targetState || !transitionState.isIdle) {
        CobaltBlurredSheetDialog(
            onDismiss = {
                onDismiss()
                focusManager.clearFocus()
            },
            hazeState = null,
            visibilityState = transitionState
        ) {
            LaunchedEffect(isVisible, isSaving) {
                if (isVisible && !isSaving && !didRequestInitialFocus) {
                    didRequestInitialFocus = true
                    withFrameNanos { }
                    try {
                        titleFocusRequester.requestFocus()
                        keyboardController?.show()
                    } catch (_: Exception) {
                        // Ignore focus error
                    }
                }
            }
            CobaltSelectionMenuHost {
                val imePadding = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                ) {
                    // Header: Action row (Cancel & Save)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = {
                                onCancel()
                                focusManager.clearFocus()
                            }
                        ) {
                            Text(
                                stringResource(R.string.common_cancel),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.global_expanding_fab_quick_note), style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            onContinueInEditor?.let { continueEditing ->
                                IconButton(onClick = continueEditing, enabled = !isSaving, modifier = Modifier.size(36.dp)) {
                                    Icon(painterResource(R.drawable.ic_custom_link_external),
                                        stringResource(R.string.fab_copy_save_continue), modifier = Modifier.size(18.dp))
                                }
                            }
                        }

                        Button(
                            onClick = {
                                onSave()
                                focusManager.clearFocus()
                            },
                            enabled = !isSaving && (captureContent.isNotBlank() || savedDraftPreview != null || hasPendingDraft),
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            if (isSaving) {
                                @OptIn(ExperimentalMaterial3ExpressiveApi::class)
                                CircularWavyProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Text(
                                    stringResource(R.string.global_expanding_fab_save),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Content area: Title, Divider, and Markdown Body (Adaptive height, no void gaps)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 240.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 12.dp)
                    ) {
                        // 1. Clean Title Input (Borderless, 200-char limit)
                        val maxTitleChars = 200
                        CompositionLocalProvider(LocalLayoutDirection provides resolveInputLayoutDirection(captureTitle)) {
                            BasicTextField(
                                value = captureTitle,
                                onValueChange = { incoming ->
                                    val clamped = clampWithCharLimit(captureTitle, incoming, maxTitleChars)
                                    if (clamped != captureTitle) onTitleChange(clamped)
                                },
                                enabled = !isSaving,
                                singleLine = true,
                                textStyle = MaterialTheme.typography.headlineMedium.copy(
                                    textDirection = androidx.compose.ui.text.style.TextDirection.Content,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold
                                ),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                keyboardActions = KeyboardActions(
                                    onNext = { focusManager.moveFocus(FocusDirection.Down) }
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                decorationBox = { innerTextField ->
                                    if (captureTitle.isEmpty()) {
                                        Text(
                                            text = stringResource(R.string.global_expanding_fab_title),
                                            style = MaterialTheme.typography.headlineMedium.copy(
                                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                                fontWeight = FontWeight.Bold
                                            )
                                        )
                                    }
                                    innerTextField()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(titleFocusRequester)
                                    .testTag("quick_note_title")
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // 2. Clean Horizontal Line
                        HorizontalDivider(
                            thickness = 0.75.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
                            modifier = Modifier.fillMaxWidth()
                        )

                        CharacterLimitSubscript(
                            text = captureTitle,
                            maxLength = maxTitleChars
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        // 3. Body Input (Borderless or Markdown Preview)
                        draftError?.let {
                            Text(it, color = MaterialTheme.colorScheme.error)
                            TextButton(onClick = onRetryDraft) { Text(stringResource(R.string.global_expanding_fab_retry_loading_draft)) }
                        }
                        if (savedDraftPreview != null) {
                            val cleanDraftPreview = remember(savedDraftPreview) {
                                com.hanan_bhatti.cobalt.notes.CobaltMentionParser.toReadablePlainText(savedDraftPreview)
                            }
                            Text(if (locallyEdited) stringResource(R.string.fab_copy_pasted_saved) else stringResource(R.string.fab_copy_resume_hint))
                            Text(cleanDraftPreview, maxLines = 3)
                            TextButton(onClick = onContinueInEditor ?: onRestoreDraft, enabled = !isSaving) {
                                Text(if (locallyEdited) stringResource(R.string.fab_copy_continue_editing) else stringResource(R.string.fab_copy_resume))
                            }
                        } else if (!isPreviewMode) {
                            val fabBodyStyle = com.hanan_bhatti.cobalt.ui.theme.LocalCobaltTypography.current.body
                            CobaltSelectionFormattingScope(contentValue, { updated ->
                                if (!com.hanan_bhatti.cobalt.notes.NoteEditorWindows.requiresWindow(updated.text)) contentValue = updated
                                submitContent(updated.text)
                            }) {
                            BasicTextField(
                                value = contentValue,
                                enabled = !isSaving,
                                onValueChange = { incoming ->
                                    val listUpdated = com.hanan_bhatti.cobalt.notes.MarkdownListEditing.adapt(contentValue, incoming)
                                    val updated = com.hanan_bhatti.cobalt.notes.CobaltMentionParser.adaptMentionDeletion(contentValue, listUpdated)
                                    if (!com.hanan_bhatti.cobalt.notes.NoteEditorWindows.requiresWindow(updated.text)) contentValue = updated
                                    submitContent(updated.text)
                                },
                                textStyle = fabBodyStyle.copy(
                                    textDirection = androidx.compose.ui.text.style.TextDirection.Content,
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                visualTransformation = MarkdownVisualTransformation(),
                                decorationBox = { innerTextField ->
                                    if (contentValue.text.isEmpty()) {
                                        Text(
                                            text = stringResource(R.string.global_expanding_fab_start_typing_thoughts_in_markdown),
                                            style = fabBodyStyle.copy(
                                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                                            )
                                        )
                                    }
                                    innerTextField()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 70.dp)
                                    .testTag("quick_note_body")
                            )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 70.dp)
                                    .padding(vertical = 4.dp)
                            ) {
                                if (contentValue.text.isBlank()) {
                                    Text(
                                        text = stringResource(R.string.global_expanding_fab_nothing_to_preview_yet_start_typing_in_edit_mode),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                    )
                                } else {
                                    val itemsById = remember(mentionItems) { mentionItems.associateBy { it.id } }
                                    val quickMentionHost = remember(itemsById, trashedIds) {
                                        com.hanan_bhatti.cobalt.ui.components.markdown.CobaltMentionHost(
                                            itemsById = itemsById,
                                            trashedIds = trashedIds,
                                            horizontalBleedDp = 20.dp
                                        )
                                    }
                                    CompositionLocalProvider(
                                        com.hanan_bhatti.cobalt.ui.components.markdown.LocalCobaltMentionHost provides quickMentionHost
                                    ) {
                                        MarkdownText(
                                            markdown = contentValue.text,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            onMarkdownChange = { updated ->
                                                contentValue = TextFieldValue(text = updated, selection = TextRange(updated.length))
                                                submitContent(updated)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 4. Markdown Accessory Toolbar Pinned Above Keyboard
                    if (!isSaving && savedDraftPreview == null && (imePadding > 0.dp || isPreviewMode)) {
                        Box(
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                com.hanan_bhatti.cobalt.ui.components.markdown.NoteMentionInlineAutocompleteBar(
                                    visible = !isPreviewMode && activeMentionQuery != null,
                                    query = activeMentionQuery?.query.orEmpty(),
                                    items = mentionItems,
                                    excludeItemId = null,
                                    onSelectItem = { candidate ->
                                        val startIdx = activeMentionQuery?.triggerIndex ?: contentValue.selection.min
                                        insertMentionToken(
                                            target = candidate,
                                            asStandaloneBlock = com.hanan_bhatti.cobalt.notes.CobaltMentionParser.isOwnLinePosition(
                                                contentValue.text,
                                                startIdx
                                            ) || candidate.type == SavedItemType.IMAGE || candidate.type == SavedItemType.VIDEO || candidate.type == SavedItemType.AUDIO
                                        )
                                    },
                                    onPickNewPhotos = {
                                        quickNotePhotoPicker.launch(
                                            androidx.activity.result.PickVisualMediaRequest(
                                                androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly
                                            )
                                        )
                                    },
                                    onBrowseAll = { showMentionPicker = true }
                                )
                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                MarkdownAccessoryToolbar(
                                    textFieldValue = contentValue,
                                    onApplyFormat = { updated ->
                                        if (!com.hanan_bhatti.cobalt.notes.NoteEditorWindows.requiresWindow(updated.text)) contentValue = updated
                                        submitContent(updated.text)
                                    },
                                    isPreviewMode = isPreviewMode,
                                    onTogglePreview = { isPreviewMode = !isPreviewMode },
                                    onMentionClick = { showMentionPicker = true },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        }

        com.hanan_bhatti.cobalt.ui.components.markdown.NoteMentionPickerSheet(
            visible = showMentionPicker,
            items = mentionItems,
            excludeItemId = null,
            initialQuery = activeMentionQuery?.query.orEmpty(),
            isCreatingPhotos = isCreatingPhotos,
            onDismiss = { showMentionPicker = false },
            onSelectItem = { chosen ->
                insertMentionToken(target = chosen, asStandaloneBlock = true)
                showMentionPicker = false
            },
            onPickNewPhotos = {
                quickNotePhotoPicker.launch(
                    androidx.activity.result.PickVisualMediaRequest(
                        androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly
                    )
                )
            }
        )
    }
}
