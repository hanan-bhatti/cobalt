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

import android.content.Context

import android.widget.Toast
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.platform.LocalContext
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.activity.compose.BackHandler
import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.animation.core.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import com.hanan_bhatti.cobalt.ui.components.common.bounceClick
import com.hanan_bhatti.cobalt.ui.components.common.folderSuggestionShimmer
import com.hanan_bhatti.cobalt.ui.components.media.AudioRecorder
import com.hanan_bhatti.cobalt.ui.components.media.AudioPlayer
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.media.toSavedMedia
import com.hanan_bhatti.cobalt.data.model.SavedItemType
import com.hanan_bhatti.cobalt.data.model.resolvedImageAttachments
import androidx.compose.foundation.lazy.itemsIndexed
import com.hanan_bhatti.cobalt.ui.components.media.VideoPlayer
import com.hanan_bhatti.cobalt.ui.components.common.CharacterLimitSubscript
import com.hanan_bhatti.cobalt.ui.components.archive.InlineNewFolderCreator
import com.hanan_bhatti.cobalt.ui.components.markdown.MarkdownText
import com.hanan_bhatti.cobalt.ui.components.common.clampWithCharLimit
import com.hanan_bhatti.cobalt.ui.components.common.horizontalFadingEdges
import com.hanan_bhatti.cobalt.ui.components.common.resolveInputLayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.hanan_bhatti.cobalt.ui.viewmodel.CobaltViewModel
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.ScrollState
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.isSystemInDarkTheme
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.ui.components.common.labelResource
import com.hanan_bhatti.cobalt.ui.theme.CategoryAudio
import com.hanan_bhatti.cobalt.ui.theme.CategoryCode
import com.hanan_bhatti.cobalt.ui.theme.CategoryImage
import com.hanan_bhatti.cobalt.ui.theme.CategoryLink
import com.hanan_bhatti.cobalt.ui.theme.CategoryMedia
import com.hanan_bhatti.cobalt.ui.theme.CategoryText
import com.hanan_bhatti.cobalt.ui.theme.CategoryVideo
import com.hanan_bhatti.cobalt.ui.components.common.CobaltBlurSurfaceRole
import com.hanan_bhatti.cobalt.ui.components.common.LocalCobaltBlurSettings
import com.hanan_bhatti.cobalt.ui.components.common.cobaltBlurSurface
import com.hanan_bhatti.cobalt.ui.components.common.cobaltBlurSurfaceColor
import com.hanan_bhatti.cobalt.ui.components.common.cobaltHazeSource
import com.hanan_bhatti.cobalt.core.performance.DevicePerformance
import dev.chrisbanes.haze.HazeState
import com.hanan_bhatti.cobalt.ui.components.archive.LocalCaptureFolderEditing
import com.hanan_bhatti.cobalt.ui.components.common.ExpressiveConfirmationDialog
import com.hanan_bhatti.cobalt.ui.components.common.LocalPerformanceProfile
import com.hanan_bhatti.cobalt.ui.components.common.rememberCobaltBlurEnabled
import com.hanan_bhatti.cobalt.ui.components.markdown.CodeSyntaxHighlightTransformation
import com.hanan_bhatti.cobalt.ui.components.markdown.MarkdownVisualTransformation
import com.hanan_bhatti.cobalt.ui.components.notes.CaptureMarkdownToolbar
import com.hanan_bhatti.cobalt.ui.components.notes.CapturePasteButton
import com.hanan_bhatti.cobalt.ui.components.notes.CleanFolderRow
import com.hanan_bhatti.cobalt.ui.components.notes.ClipboardPasteChip
import com.hanan_bhatti.cobalt.ui.components.notes.CobaltSelectionFormattingScope
import com.hanan_bhatti.cobalt.ui.components.notes.ContinuousNoteEditor
import com.hanan_bhatti.cobalt.ui.components.notes.RichTextEditor
import com.hanan_bhatti.cobalt.ui.components.notes.rememberNoteFormattingCommand
import com.hanan_bhatti.cobalt.ui.components.media.CaptureImageFocusComposer
import com.hanan_bhatti.cobalt.ui.components.media.CaptureMultiImageGridEditor
import androidx.compose.ui.zIndex
import com.hanan_bhatti.cobalt.ui.theme.LocalCobaltTypography
import com.hanan_bhatti.cobalt.util.ClipboardUrlHelper
import com.hanan_bhatti.cobalt.util.displayTitle

private fun getCategoryMeta(type: SavedItemType): Pair<Int, Color> {
    return when (type) {
        SavedItemType.LINK -> Pair(R.drawable.ic_custom_link, CategoryLink)
        SavedItemType.IMAGE -> Pair(R.drawable.ic_custom_image, CategoryImage)
        SavedItemType.VIDEO -> Pair(R.drawable.ic_custom_video, CategoryVideo)
        SavedItemType.TEXT -> Pair(R.drawable.ic_custom_text, CategoryText)
        SavedItemType.CODE -> Pair(R.drawable.ic_custom_code, CategoryCode)
        SavedItemType.AUDIO -> Pair(R.drawable.ic_custom_voice, CategoryAudio)
        SavedItemType.MEDIA -> Pair(R.drawable.ic_custom_movie, CategoryMedia)
    }
}


@Composable
private fun TextCapturePage(
    item: SavedItem,
    viewModel: CobaltViewModel,
    customFolders: List<String>,
    folderMap: Map<String, com.hanan_bhatti.cobalt.data.local.CustomFolderEntity>,
    pageCategoryColor: Color,
    textContent: TextFieldValue,
    onTextContentChange: (TextFieldValue) -> Unit,
    isPreviewMode: Boolean,
    onTogglePreview: () -> Unit,
    clipboardRawText: String = "",
    clipboardUrl: String? = null,
    clipboardDomain: String = "",
    isKeyboardOpen: Boolean,
    topPadding: androidx.compose.ui.unit.Dp = 0.dp,
    bottomPadding: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
    rankedFolders: List<com.hanan_bhatti.cobalt.util.RankedFolder>? = null,
    localHazeState: HazeState? = null,
    onContinuousMentionQueryChange: (com.hanan_bhatti.cobalt.notes.MentionQuery?) -> Unit = {}
) {
    var showNewFolderCreator by remember { mutableStateOf(false) }
    val file by viewModel.fileEditorState.collectAsState()
    val fileEditing = file.id == item.id
    val bodyFocusRequester = remember { FocusRequester() }
    val bodyKeyboard = LocalSoftwareKeyboardController.current
    val bodyInputBusy by viewModel.noteInputBusy.collectAsState()
    val captureSaving by viewModel.isSaving.collectAsState()
    val bodyEmpty = if (fileEditing) (file.document?.byteLength ?: file.generation?.bytes ?: 0L) == 0L else textContent.text.isEmpty()
    val showPaste = clipboardRawText.isNotEmpty() && bodyEmpty && !isKeyboardOpen && !isPreviewMode && !bodyInputBusy && !captureSaving && !file.busy
    var footerHeight by remember { mutableIntStateOf(0) }
    val footerPadding = with(LocalDensity.current) { footerHeight.toDp() }
    val imeBottomDp = with(LocalDensity.current) { WindowInsets.ime.getBottom(this).toDp() }
    val toolbarBehindKeyboard = isKeyboardOpen && !showNewFolderCreator
    val containerBottomPadding = if (toolbarBehindKeyboard) imeBottomDp else bottomPadding + 8.dp
    val scrollBottomClearance = if (toolbarBehindKeyboard) (bottomPadding - imeBottomDp).coerceAtLeast(0.dp) + 8.dp else 0.dp
    val editorBottomClearance = if (toolbarBehindKeyboard) scrollBottomClearance + 48.dp else 0.dp

    val noteHeader: @Composable () -> Unit = {
            // 1. Clean borderless Title input with 200-char limit validation
            CaptureTitleSection(
                title = item.title,
                pageCategoryColor = pageCategoryColor,
                enabled = !bodyInputBusy && !captureSaving,
                onTitleChange = { viewModel.updateActiveCaptureItem { cur -> cur.copy(title = it) } }
            )

            Spacer(modifier = Modifier.height(12.dp))

    }
    val noteEditor: @Composable () -> Unit = {
        // Small notes retain the original frameless field. File notes use the continuous engine below.
            if (!isPreviewMode) {
                    com.hanan_bhatti.cobalt.ui.components.notes.CobaltSelectionFormattingScope(textContent, onTextContentChange) {
                    val isCodeItem = item.type == SavedItemType.CODE
                    val isDarkTheme = com.hanan_bhatti.cobalt.ui.theme.LocalIsDarkTheme.current
                    val editorBodyStyle = if (isCodeItem) {
                        com.hanan_bhatti.cobalt.ui.theme.LocalCobaltTypography.current.codeBlock
                    } else {
                        com.hanan_bhatti.cobalt.ui.theme.LocalCobaltTypography.current.body
                    }
                    BasicTextField(
                    value = textContent,
                    enabled = !bodyInputBusy && !captureSaving,
                    onValueChange = onTextContentChange,
                    textStyle = editorBodyStyle.copy(
                        textDirection = if (isCodeItem) androidx.compose.ui.text.style.TextDirection.Ltr else androidx.compose.ui.text.style.TextDirection.Content,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Start,
                        color = MaterialTheme.colorScheme.onBackground
                    ),
                    cursorBrush = SolidColor(pageCategoryColor),
                    decorationBox = { innerTextField ->
                        if (textContent.text.isEmpty()) {
                            Text(
                                text = stringResource(
                                    if (isCodeItem) R.string.capture_code_placeholder
                                    else R.string.capture_screen_capture_your_thoughts_or_paste_clipboard_contents
                                ),
                                style = editorBodyStyle.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                )
                            )
                        }
                        innerTextField()
                    },
                    visualTransformation = if (isCodeItem) {
                        CodeSyntaxHighlightTransformation(isDarkTheme)
                    } else {
                        MarkdownVisualTransformation()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 180.dp)
                        .padding(bottom = editorBottomClearance)
                        .focusRequester(bodyFocusRequester)
                        .testTag("capture_content_input")
                )
                    }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 180.dp)
                        .padding(vertical = 4.dp)
                ) {
                    if (textContent.text.isBlank()) {
                        Text(
                            text = stringResource(R.string.capture_screen_nothing_to_preview_yet_start_typing_in_edit_mode),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        )
                    } else if (item.type == SavedItemType.CODE) {
                        val isDarkTheme = com.hanan_bhatti.cobalt.ui.theme.LocalIsDarkTheme.current
                        val highlightedCode = remember(textContent.text, isDarkTheme) {
                            com.hanan_bhatti.cobalt.ui.components.markdown.CodeHighlighter.highlight(textContent.text, isDarkTheme)
                        }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = highlightedCode,
                                style = com.hanan_bhatti.cobalt.ui.theme.LocalCobaltTypography.current.codeBlock.copy(
                                    textDirection = androidx.compose.ui.text.style.TextDirection.Ltr
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp)
                            )
                        }
                    } else {
                        Column {
                            MarkdownText(
                            markdown = textContent.text,
                            color = MaterialTheme.colorScheme.onSurface,
                            onMarkdownChange = { updated ->
                                onTextContentChange(TextFieldValue(updated, TextRange(updated.length)))
                            }
                        )
                        }
                    }
                }
            }

    }
    val noteFooter: @Composable () -> Unit = {
        CaptureFolderFooter(
            item = item,
            viewModel = viewModel,
            customFolders = customFolders,
            folderMap = folderMap,
            pageCategoryColor = pageCategoryColor,
            isKeyboardOpen = isKeyboardOpen,
            showNewFolderCreator = showNewFolderCreator,
            onToggleNewFolder = { showNewFolderCreator = !showNewFolderCreator },
            onCloseNewFolder = { showNewFolderCreator = false },
            rankedFolders = rankedFolders,
            systemCategory = item.type.displayName,
            topSpacer = 8.dp
        )
    }
    val measuredFooter: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth().onSizeChanged { footerHeight = it.height }) { noteFooter() }
    }
    Box(modifier.fillMaxSize()) {
    if (fileEditing) {
        ContinuousNoteEditor(viewModel, modifier.fillMaxSize().padding(horizontal = 20.dp)
            .padding(top = topPadding + 10.dp, bottom = containerBottomPadding), noteHeader, measuredFooter, preview = isPreviewMode,
            localHazeState = localHazeState, bodyBottomPadding = if (showPaste) 72.dp else 0.dp,
            toolbarBottomClearance = scrollBottomClearance,
            editorBottomClearance = editorBottomClearance,
            onMentionQueryChange = onContinuousMentionQueryChange)
    } else Column(modifier.fillMaxSize().padding(horizontal = 20.dp).padding(bottom = containerBottomPadding)) {
        // The short source field does not occupy the viewport. Unhandled taps in
        // the remaining body should focus it too; child title/selection gestures
        // and scrolling keep their normal handling. Preview must remain readonly.
        Column(Modifier.weight(1f).fillMaxWidth().padding(bottom = if (showPaste) 72.dp else 0.dp)
            .pointerInput(isPreviewMode, bodyInputBusy) {
                detectTapGestures {
                    if (!isPreviewMode && !bodyInputBusy) {
                        bodyFocusRequester.requestFocus()
                        bodyKeyboard?.show()
                    }
                }
            }.verticalScroll(rememberScrollState())) {
            Spacer(modifier = Modifier.height(topPadding + 10.dp))
            noteHeader()
            noteEditor()
        }
        measuredFooter()
    }
    AnimatedVisibility(
        visible = showPaste,
        enter = fadeIn() + scaleIn(initialScale = 0.85f),
        exit = fadeOut() + scaleOut(targetScale = 0.85f),
        modifier = Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = bottomPadding + footerPadding + 20.dp)
    ) {
        CapturePasteButton(
            accentColor = pageCategoryColor,
            label = stringResource(R.string.editor_action_paste),
            onClick = {
                if (fileEditing) viewModel.formatContinuousEditor("paste")
                else {
                    val selection = textContent.selection
                    val pasted = textContent.text.replaceRange(selection.min, selection.max, clipboardRawText)
                    onTextContentChange(TextFieldValue(pasted, TextRange(selection.min + clipboardRawText.length)))
                }
            }
        )
    }
    }
}

@Composable
private fun AudioCapturePage(
    item: SavedItem,
    viewModel: CobaltViewModel,
    customFolders: List<String>,
    folderMap: Map<String, com.hanan_bhatti.cobalt.data.local.CustomFolderEntity>,
    pageCategoryColor: Color,
    textContent: TextFieldValue,
    onTextContentChange: (TextFieldValue) -> Unit,
    isPreviewMode: Boolean,
    onTogglePreview: () -> Unit,
    isOcrLoading: Boolean,
    isKeyboardOpen: Boolean,
    topPadding: androidx.compose.ui.unit.Dp = 0.dp,
    bottomPadding: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
    rankedFolders: List<com.hanan_bhatti.cobalt.util.RankedFolder>? = null,
    localHazeState: HazeState? = null,
    clipboardRawText: String = ""
) {
    var showNewFolderCreator by remember { mutableStateOf(false) }
    val bodyFocusRequester = remember { FocusRequester() }
    val bodyKeyboard = LocalSoftwareKeyboardController.current
    val bodyInputBusy by viewModel.noteInputBusy.collectAsState()
    val captureSaving by viewModel.isSaving.collectAsState()
    val bodyEmpty = textContent.text.isEmpty()
    val showPaste = clipboardRawText.isNotEmpty() && bodyEmpty && !isKeyboardOpen && !isPreviewMode && !bodyInputBusy && !captureSaving
    var footerHeight by remember { mutableIntStateOf(0) }
    val footerPadding = with(LocalDensity.current) { footerHeight.toDp() }
    val imeBottomDp = with(LocalDensity.current) { WindowInsets.ime.getBottom(this).toDp() }
    val toolbarBehindKeyboard = isKeyboardOpen && !showNewFolderCreator
    val containerBottomPadding = if (toolbarBehindKeyboard) imeBottomDp else bottomPadding + 8.dp
    val scrollBottomClearance = if (toolbarBehindKeyboard) (bottomPadding - imeBottomDp).coerceAtLeast(0.dp) + 8.dp else 0.dp
    val editorBottomClearance = if (toolbarBehindKeyboard) scrollBottomClearance + 48.dp else 0.dp
    var audioDockHeight by remember { mutableIntStateOf(0) }
    val audioDockPadding = with(LocalDensity.current) { audioDockHeight.toDp() }
    val audioPageHazeState = remember { HazeState() }
    val blurSettings = LocalCobaltBlurSettings.current
    val useBlur = rememberCobaltBlurEnabled(blurSettings)
    val audioPath = item.thumbnailPath?.takeIf { it.isNotBlank() }

    val noteHeader: @Composable () -> Unit = {
        // 1. Clean borderless Title input with 200-char limit validation
        CaptureTitleSection(
            title = item.title,
            pageCategoryColor = pageCategoryColor,
            enabled = !bodyInputBusy && !captureSaving,
            onTitleChange = { viewModel.updateActiveCaptureItem { cur -> cur.copy(title = it) } }
        )

        Spacer(modifier = Modifier.height(12.dp))

        // AI transcribing banner
        if (isOcrLoading) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.dp, pageCategoryColor.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                    .background(pageCategoryColor.copy(alpha = 0.08f))
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
                    LoadingIndicator(
                        modifier = Modifier.size(28.dp),
                        color = pageCategoryColor
                    )
                    Text(
                        stringResource(R.string.capture_screen_transcribing_audio),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium,
                        color = pageCategoryColor
                    )
                }
            }
        }
    }

    val noteEditor: @Composable () -> Unit = {
        if (!isPreviewMode) {
            com.hanan_bhatti.cobalt.ui.components.notes.CobaltSelectionFormattingScope(textContent, onTextContentChange) {
                BasicTextField(
                    value = textContent,
                    enabled = !bodyInputBusy && !captureSaving,
                    onValueChange = onTextContentChange,
                    textStyle = com.hanan_bhatti.cobalt.ui.theme.LocalCobaltTypography.current.body.copy(
                        textDirection = androidx.compose.ui.text.style.TextDirection.Content,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Start,
                        color = MaterialTheme.colorScheme.onBackground
                    ),
                    cursorBrush = SolidColor(pageCategoryColor),
                    decorationBox = { innerTextField ->
                        if (textContent.text.isEmpty() && !isOcrLoading) {
                            Text(
                                text = stringResource(R.string.capture_screen_audio_transcription_will_appear_here_or_you_can_type_yo),
                                style = com.hanan_bhatti.cobalt.ui.theme.LocalCobaltTypography.current.body.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                )
                            )
                        }
                        innerTextField()
                    },
                    visualTransformation = MarkdownVisualTransformation(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 180.dp)
                        .padding(bottom = editorBottomClearance)
                        .focusRequester(bodyFocusRequester)
                        .testTag("capture_content_input")
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 180.dp)
                    .padding(vertical = 4.dp)
            ) {
                if (textContent.text.isBlank()) {
                    Text(
                        text = stringResource(R.string.capture_screen_nothing_to_preview_yet_record_audio_or_type_notes_in_ed),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    )
                } else {
                    Column {
                        MarkdownText(
                            markdown = textContent.text,
                            color = MaterialTheme.colorScheme.onSurface,
                            onMarkdownChange = { updated ->
                                onTextContentChange(TextFieldValue(updated, TextRange(updated.length)))
                            }
                        )
                    }
                }
            }
        }
    }

    val noteFooter: @Composable () -> Unit = {
        CaptureFolderFooter(
            item = item,
            viewModel = viewModel,
            customFolders = customFolders,
            folderMap = folderMap,
            pageCategoryColor = pageCategoryColor,
            isKeyboardOpen = isKeyboardOpen,
            showNewFolderCreator = showNewFolderCreator,
            onToggleNewFolder = { showNewFolderCreator = !showNewFolderCreator },
            onCloseNewFolder = { showNewFolderCreator = false },
            rankedFolders = rankedFolders,
            systemCategory = item.type.displayName,
            topSpacer = 8.dp
        )
    }

    val measuredFooter: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth().onSizeChanged { footerHeight = it.height }) { noteFooter() }
    }

    val audioDockBottomOffset = (if (toolbarBehindKeyboard) bottomPadding else containerBottomPadding) + footerPadding + 10.dp

    Box(modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .cobaltHazeSource(state = audioPageHazeState, enabled = useBlur)
                .background(MaterialTheme.colorScheme.background)
                .padding(horizontal = 20.dp)
                .padding(top = topPadding + 10.dp, bottom = containerBottomPadding)
        ) {
            noteHeader()
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(bottom = if (showPaste) 72.dp else 0.dp)
                    .pointerInput(isPreviewMode, bodyInputBusy) {
                        detectTapGestures {
                            if (!isPreviewMode && !bodyInputBusy) {
                                bodyFocusRequester.requestFocus()
                                bodyKeyboard?.show()
                            }
                        }
                    }
                    .verticalScroll(rememberScrollState())
            ) {
                noteEditor()
                Spacer(modifier = Modifier.height(audioDockPadding + 16.dp))
            }
            measuredFooter()
        }

        // Floating blurred/glass Audio Recorder or Player anchored above folder footer
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = audioDockBottomOffset)
                .onSizeChanged { audioDockHeight = it.height }
        ) {
            if (audioPath == null) {
                AudioRecorder(
                    onRecordComplete = { file: java.io.File ->
                        viewModel.transcribeAudioMemo(file)
                    },
                    accentColor = pageCategoryColor,
                    hazeState = audioPageHazeState,
                    useBlur = useBlur,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                AudioPlayer(
                    audioUri = audioPath,
                    accentColor = pageCategoryColor,
                    onRetryTranscript = {
                        val file = java.io.File(audioPath)
                        if (file.exists()) {
                            viewModel.transcribeAudioMemo(file)
                        }
                    },
                    onReRecord = {
                        viewModel.updateActiveCaptureItem { it.copy(thumbnailPath = null) }
                    },
                    isOcrLoading = isOcrLoading,
                    hazeState = audioPageHazeState,
                    useBlur = useBlur,
                    chipsAbove = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        AnimatedVisibility(
            visible = showPaste,
            enter = fadeIn() + scaleIn(initialScale = 0.85f),
            exit = fadeOut() + scaleOut(targetScale = 0.85f),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = audioDockBottomOffset + audioDockPadding + 8.dp)
        ) {
            CapturePasteButton(
                accentColor = pageCategoryColor,
                label = stringResource(R.string.editor_action_paste),
                onClick = {
                    val selection = textContent.selection
                    val pasted = textContent.text.replaceRange(selection.min, selection.max, clipboardRawText)
                    onTextContentChange(TextFieldValue(pasted, TextRange(selection.min + clipboardRawText.length)))
                }
            )
        }
    }
}

@Composable
private fun LinkCapturePage(
    item: SavedItem,
    viewModel: CobaltViewModel,
    customFolders: List<String>,
    folderMap: Map<String, com.hanan_bhatti.cobalt.data.local.CustomFolderEntity>,
    pageCategoryColor: Color,
    clipboardUrl: String?,
    clipboardDomain: String,
    isKeyboardOpen: Boolean,
    topPadding: androidx.compose.ui.unit.Dp = 0.dp,
    bottomPadding: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
    rankedFolders: List<com.hanan_bhatti.cobalt.util.RankedFolder>? = null,
    localHazeState: HazeState? = null,
    clipboardRawText: String = ""
) {
    var showNewFolderCreator by remember { mutableStateOf(false) }
    val isExtracting by viewModel.isMetadataExtracting.collectAsState()
    val metadataError by viewModel.metadataError.collectAsState()
    val saving by viewModel.isSaving.collectAsState()
    val showPaste = clipboardUrl != null && item.content.isEmpty() && !isKeyboardOpen && !saving && !isExtracting
    var linkFooterHeight by remember { mutableIntStateOf(0) }
    val linkFooterPadding = with(LocalDensity.current) { linkFooterHeight.toDp() }

    val linkFooter: @Composable () -> Unit = {
        CaptureFolderFooter(
            item = item,
            viewModel = viewModel,
            customFolders = customFolders,
            folderMap = folderMap,
            pageCategoryColor = pageCategoryColor,
            isKeyboardOpen = isKeyboardOpen,
            showNewFolderCreator = showNewFolderCreator,
            onToggleNewFolder = { showNewFolderCreator = !showNewFolderCreator },
            onCloseNewFolder = { showNewFolderCreator = false },
            rankedFolders = rankedFolders,
            systemCategory = item.type.displayName
        )
    }

    val measuredFooter: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth().onSizeChanged { linkFooterHeight = it.height }) {
            linkFooter()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp)
                .padding(bottom = bottomPadding + 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(bottom = if (showPaste) 72.dp else 0.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Spacer(modifier = Modifier.height(topPadding + 10.dp))
                // 1. Clean borderless Title input with 200-char limit validation
                CaptureTitleSection(
                    title = item.title,
                    pageCategoryColor = pageCategoryColor,
                    onTitleChange = { viewModel.updateActiveCaptureItem { cur -> cur.copy(title = it) } }
                )

            Spacer(modifier = Modifier.height(14.dp))

            val context = LocalContext.current

            // 4. Single Clean URL Input Box with inline Paste button
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.6f),
                border = BorderStroke(1.dp, pageCategoryColor.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_custom_link),
                        contentDescription = stringResource(R.string.capture_screen_a11y_link),
                        tint = pageCategoryColor,
                        modifier = Modifier.size(18.dp)
                    )

                    BasicTextField(
                        value = item.content,
                        onValueChange = { newUrl ->
                            viewModel.updateActiveCaptureItem { it.copy(content = newUrl) }
                            if (newUrl.isNotBlank() && (newUrl.startsWith("http://") || newUrl.startsWith("https://") || newUrl.contains("."))) {
                                val normalized = if (!newUrl.startsWith("http://") && !newUrl.startsWith("https://")) "https://$newUrl" else newUrl
                                viewModel.fetchLinkPreviewForActiveItem(normalized)
                            }
                        },
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            textDirection = androidx.compose.ui.text.style.TextDirection.Content,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Start,
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(pageCategoryColor),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Done
                        ),
                        decorationBox = { innerTextField ->
                            if (item.content.isEmpty()) {
                                val placeholderText = if (clipboardUrl != null) "https://$clipboardDomain..." else "https://example.com/..."
                                Text(
                                    text = placeholderText,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            innerTextField()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("capture_content_input")
                    )

                    if (item.content.isNotBlank()) {
                        IconButton(
                            onClick = {
                                viewModel.updateActiveCaptureItem {
                                    it.copy(
                                        content = "",
                                        linkTitle = null,
                                        linkDescription = null,
                                        linkImage = null
                                    )
                                }
                            },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_custom_close),
                                contentDescription = stringResource(R.string.capture_screen_a11y_clear_url),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            val allItems by viewModel.allItems.collectAsState()
            val trimmedUrl = item.content.trim()
            val linkEvaluation = remember(trimmedUrl, allItems) {
                if (trimmedUrl.isBlank()) null
                else com.hanan_bhatti.cobalt.links.LinkRulesConfig.evaluate(trimmedUrl, allItems, item.id)
            }

            if (linkEvaluation != null && linkEvaluation.type != com.hanan_bhatti.cobalt.links.LinkRulesConfig.LinkHierarchyType.NONE) {
                val bannerNotice = when (linkEvaluation.type) {
                    com.hanan_bhatti.cobalt.links.LinkRulesConfig.LinkHierarchyType.EXACT_MATCH -> androidx.compose.ui.res.stringResource(com.hanan_bhatti.cobalt.R.string.link_capture_exact_duplicate)
                    com.hanan_bhatti.cobalt.links.LinkRulesConfig.LinkHierarchyType.CHILD_EXISTS -> androidx.compose.ui.res.stringResource(com.hanan_bhatti.cobalt.R.string.link_capture_existing_child)
                    com.hanan_bhatti.cobalt.links.LinkRulesConfig.LinkHierarchyType.PARENT_EXISTS -> androidx.compose.ui.res.stringResource(com.hanan_bhatti.cobalt.R.string.link_capture_existing_parent)
                }
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_custom_link),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = bannerNotice,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 5. Rich Detail-Screen Preview & Editable Description
            if (item.content.isNotBlank()) {
                if (isExtracting) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.5f),
                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            @OptIn(ExperimentalMaterial3ExpressiveApi::class)
                            CircularWavyProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = pageCategoryColor
                            )
                            Text(
                                text = stringResource(R.string.capture_screen_extracting_real_time_link_preview),
                                style = MaterialTheme.typography.labelLarge,
                                color = pageCategoryColor,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                } else if (metadataError != null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.5f),
                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_custom_warning_triangle),
                                        contentDescription = stringResource(R.string.capture_screen_a11y_error),
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.capture_screen_extraction_failed),
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }

                                TextButton(
                                    onClick = {
                                        viewModel.updateActiveCaptureItem {
                                            it.copy(linkTitle = null, linkDescription = null, linkImage = null)
                                        }
                                        viewModel.fetchLinkPreviewForActiveItem(item.content)
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    modifier = Modifier.height(28.dp).bounceClick()
                                ) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_custom_sync),
                                        contentDescription = stringResource(R.string.capture_screen_a11y_retry),
                                        tint = pageCategoryColor,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = stringResource(R.string.capture_screen_retry),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = pageCategoryColor
                                    )
                                }
                            }
                            Text(
                                text = metadataError!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    // Rich Detail-Style Extracted Preview (matching DetailScreen)
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // 1. Big 16:9 Banner Image (or Globe Placeholder if no image)
                        if (!item.linkImage.isNullOrBlank()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(Color.Black.copy(alpha = 0.2f))
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                            ) {
                                AsyncImage(
                                    model = item.linkImage,
                                    contentDescription = item.linkTitle ?: item.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(16f / 9f)
                                )
                            }
                        }

                        // 2. Domain & Refresh Row
                        val uri = try { android.net.Uri.parse(item.content) } catch (_: Exception) { null }
                        val domain = uri?.host ?: item.content
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_custom_globe),
                                    contentDescription = null,
                                    tint = pageCategoryColor,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = domain,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = pageCategoryColor
                                )
                            }

                            TextButton(
                                onClick = {
                                    viewModel.updateActiveCaptureItem {
                                        it.copy(linkTitle = null, linkDescription = null, linkImage = null)
                                    }
                                    viewModel.fetchLinkPreviewForActiveItem(item.content)
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                modifier = Modifier.height(28.dp).bounceClick()
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_custom_sync),
                                    contentDescription = stringResource(R.string.capture_screen_a11y_refresh),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.capture_screen_refresh),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                )
                            }
                        }

                        // 3. Section Header: DESCRIPTION
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_custom_link),
                                contentDescription = null,
                                tint = pageCategoryColor,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = stringResource(R.string.capture_screen_description),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp,
                                color = pageCategoryColor
                            )
                        }

                        // 4. Clean Editable Description Box (matching the clean input box styling)
                        OutlinedTextField(
                            value = item.linkDescription ?: "",
                            onValueChange = { newDesc ->
                                viewModel.updateActiveCaptureItem { it.copy(linkDescription = newDesc) }
                            },
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.capture_screen_add_or_edit_link_description),
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                    )
                                )
                            },
                            shape = RoundedCornerShape(16.dp),
                            minLines = 3,
                            maxLines = 8,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                textDirection = androidx.compose.ui.text.style.TextDirection.Content,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Start,
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = pageCategoryColor,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.5f),
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        // 5. Source Link Card (matching DetailScreen)
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.35f),
                            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.capture_screen_source_link),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = item.content,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = pageCategoryColor,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                IconButton(
                                    onClick = {
                                        com.hanan_bhatti.cobalt.util.CobaltCustomTabsLauncher.launch(
                                            context = context,
                                            url = item.content,
                                            isDarkTheme = true
                                        )
                                    },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_custom_link_external),
                                        contentDescription = stringResource(R.string.capture_screen_a11y_open_link),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            }
            measuredFooter()
        }

        val effectiveFooterPadding = if (!isKeyboardOpen || showNewFolderCreator) maxOf(linkFooterPadding, 48.dp) else 0.dp
        AnimatedVisibility(
            visible = showPaste,
            enter = fadeIn() + scaleIn(initialScale = 0.85f),
            exit = fadeOut() + scaleOut(targetScale = 0.85f),
            modifier = Modifier.align(Alignment.BottomEnd).padding(
                end = 20.dp,
                bottom = bottomPadding + effectiveFooterPadding + 20.dp
            )
        ) {
            val pasteDomain = clipboardDomain.ifBlank { androidx.compose.ui.res.stringResource(com.hanan_bhatti.cobalt.R.string.editor_action_paste) }
            CapturePasteButton(
                accentColor = pageCategoryColor,
                label = pasteDomain,
                onClick = {
                    val urlToUse = clipboardUrl ?: clipboardRawText
                    viewModel.updateActiveCaptureItem { it.copy(content = urlToUse) }
                    if (urlToUse.isNotBlank() && (urlToUse.startsWith("http://") || urlToUse.startsWith("https://") || urlToUse.contains("."))) {
                        val normalized = if (!urlToUse.startsWith("http://") && !urlToUse.startsWith("https://")) "https://$urlToUse" else urlToUse
                        viewModel.fetchLinkPreviewForActiveItem(normalized)
                    }
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CaptureScreen(
    viewModel: CobaltViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val localView = LocalView.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val safeClearFocus = {
        try {
            keyboardController?.hide()
            localView.findFocus()?.clearFocus()
            localView.clearFocus()
        } catch (_: Exception) {}
    }

    DisposableEffect(Unit) {
        onDispose {
            try {
                keyboardController?.hide()
            } catch (_: Exception) {}
        }
    }

    val activeItem by viewModel.activeCaptureItem.collectAsState()

    BackHandler {
        safeClearFocus()
        viewModel.cancelCapture()
    }
    val capturedBitmap by viewModel.capturedBitmap.collectAsState()
    val isOcrLoading by viewModel.isOcrLoading.collectAsState()
    val mediaTransferProgress by viewModel.mediaTransferProgress.collectAsState()
    val mediaTransferError by viewModel.mediaTransferError.collectAsState()
    val pendingImageCount by viewModel.pendingImageCount.collectAsState()
    val isSaving by viewModel.isSaving.collectAsState()
    val ocrError by viewModel.ocrError.collectAsState()
    val customFolders by viewModel.customFolders.collectAsState()
    val extractedLinks by viewModel.extractedLinksToReview.collectAsState()

    LaunchedEffect(ocrError) {
        ocrError?.let {
            Toast.makeText(context, com.hanan_bhatti.cobalt.util.GoogleApiErrorMapper.formatUserFriendlyError(context, it), Toast.LENGTH_LONG).show()
            viewModel.clearOcrError()
        }
    }

    val localHazeState = remember { HazeState() }
    val blurSettings = LocalCobaltBlurSettings.current
    val useBlur = com.hanan_bhatti.cobalt.ui.components.common.rememberCobaltBlurEnabled(blurSettings)
    val blurSurfaceBg = cobaltBlurSurfaceColor(CobaltBlurSurfaceRole.CHROME)
    val clipboard = LocalClipboard.current

    var lastActiveItem by remember { mutableStateOf(activeItem) }
    if (activeItem != null) {
        lastActiveItem = activeItem
    }
    val item = activeItem ?: lastActiveItem ?: return

    val handleSaveClick = {
        if (item.title.length <= 200) {
            safeClearFocus()
            viewModel.saveActiveItem()
        }
    }

    var clipboardRawText by remember { mutableStateOf("", referentialEqualityPolicy()) }
    val clipboardScope = rememberCoroutineScope()
    val clipboardLifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    val clipboardManager = remember(context) { context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager }
    fun refreshClipboard() {
        clipboardScope.launch {
            clipboardRawText = try {
                clipboard.getClipEntry()?.clipData?.let { data ->
                    if (data.itemCount > 0) data.getItemAt(0).text?.toString().orEmpty() else ""
                }.orEmpty()
            } catch (_: Exception) { "" }
        }
    }
    DisposableEffect(clipboardManager, clipboardLifecycle) {
        val listener = android.content.ClipboardManager.OnPrimaryClipChangedListener {
            if (clipboardLifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) refreshClipboard()
        }
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) refreshClipboard()
        }
        clipboardManager.addPrimaryClipChangedListener(listener)
        clipboardLifecycle.addObserver(observer)
        refreshClipboard()
        onDispose { clipboardManager.removePrimaryClipChangedListener(listener); clipboardLifecycle.removeObserver(observer) }
    }

    val clipboardUrl = remember(clipboardRawText) {
        com.hanan_bhatti.cobalt.util.ClipboardUrlHelper.parseUrl(clipboardRawText)
    }
    val clipboardDomain = remember(clipboardUrl) {
        clipboardUrl?.let { com.hanan_bhatti.cobalt.util.ClipboardUrlHelper.extractDomain(it) } ?: ""
    }

    val saveProgress by viewModel.saveProgress.collectAsState()
    val isSavingActive = saveProgress != null
    val animatedProgress by animateFloatAsState(
        targetValue = saveProgress ?: 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "saveProgress"
    )
    val shimmerTranslate = if (isSavingActive && com.hanan_bhatti.cobalt.ui.components.common.LocalPerformanceProfile.current.allowInfiniteAnimations) {
        val transition = rememberInfiniteTransition(label = "shimmer")
        transition.animateFloat(
            initialValue = -1000f,
            targetValue = 1000f,
            animationSpec = infiniteRepeatable(
                animation = tween(1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "shimmerTranslate"
        ).value
    } else {
        0f
    }
    val primaryColor = MaterialTheme.colorScheme.primary
    val onPrimaryColor = MaterialTheme.colorScheme.onPrimary

    val customFolderEntities by viewModel.customFolderEntities.collectAsState()
    val folderMap = remember(customFolderEntities) { customFolderEntities.associateBy { it.name } }
    val allArchiveItems by viewModel.homeItems.collectAsState()
    val allItems by viewModel.allItems.collectAsState()
    val trashedItemIds by viewModel.trashedItemIds.collectAsState()
    val captureContext = LocalContext.current
    val itemsById = remember(allItems) { allItems.associateBy { it.id } }
    val mentionImageOriginRegistry = remember(item.id) {
        com.hanan_bhatti.cobalt.ui.components.markdown.MentionImageOriginRegistry()
    }
    var captureFullscreenGallery by remember {
        mutableStateOf<Triple<List<com.hanan_bhatti.cobalt.data.model.ImageAttachment>, Int, String>?>(null)
    }
    var showMentionPickerSheet by remember { mutableStateOf(false) }
    var isCreatingMentionPhotos by remember { mutableStateOf(false) }
    val isFolderRankingEnabled by viewModel.isFolderRankingEnabled.collectAsState()
    val rankedFolders = remember(customFolders, customFolderEntities, allArchiveItems, item.title, item.content, item.type, isFolderRankingEnabled) {
        com.hanan_bhatti.cobalt.util.FolderRankingEngine.rankFolders(
            folders = customFolders,
            folderEntities = customFolderEntities,
            allItems = allArchiveItems,
            currentItemType = item.type,
            currentItemTitle = item.title,
            currentItemContent = item.content,
            rankingEnabled = isFolderRankingEnabled
        )
    }

    val imeInsets = WindowInsets.ime
    val density = LocalDensity.current
    val imeBottom = imeInsets.getBottom(density)
    val isKeyboardOpen = imeBottom > 0

    val fileEditor by viewModel.fileEditorState.collectAsState()
    val inputBusy by viewModel.noteInputBusy.collectAsState()
    val fileEditing = fileEditor.id == item.id
    var windowStart by remember(item.id) { mutableIntStateOf(0) }
    val normalWindow = remember(item.content, windowStart) { com.hanan_bhatti.cobalt.notes.NoteEditorWindows.at(item.content, windowStart) }
    val visibleText = if (fileEditing) fileEditor.text else if (item.type == SavedItemType.AUDIO) item.content else normalWindow.text
    var textContent by remember(item.id) { mutableStateOf(TextFieldValue(visibleText, TextRange(visibleText.length))) }
    val recentLocalTexts = remember(item.id) { ArrayDeque<String>() }
    LaunchedEffect(visibleText, normalWindow.start, fileEditor.window.start) {
        if (textContent.text != visibleText) {
            // Avoid overwriting newer fast keystrokes if an earlier local snapshot echoes back late.
            if (!fileEditing && visibleText in recentLocalTexts) return@LaunchedEffect
            recentLocalTexts.clear()
            textContent = TextFieldValue(visibleText, TextRange(visibleText.length))
        }
    }
    fun applyEditorText(incoming: TextFieldValue) {
        val listUpdated = if (!fileEditing && (item.type == SavedItemType.TEXT || item.type == SavedItemType.AUDIO))
            com.hanan_bhatti.cobalt.notes.MarkdownListEditing.adapt(textContent, incoming) else incoming
        val updated = if (!fileEditing && (item.type == SavedItemType.TEXT || item.type == SavedItemType.CODE))
            com.hanan_bhatti.cobalt.notes.CobaltMentionParser.adaptMentionDeletion(textContent, listUpdated) else listUpdated
        if (fileEditing) {
            if (!com.hanan_bhatti.cobalt.notes.NoteEditorWindows.sectionNeedsStreaming(updated.text)) textContent = updated
            viewModel.editFileWindow(updated.text)
        } else if (item.type != SavedItemType.AUDIO && (com.hanan_bhatti.cobalt.notes.NoteEditorWindows.requiresWindow(item.content) || com.hanan_bhatti.cobalt.notes.NoteEditorWindows.requiresWindow(updated.text))) {
            // Keep fast typing & focus alive on inline BasicTextField until stageContinuous swaps in the native view.
            textContent = updated
            if (recentLocalTexts.size >= 8) recentLocalTexts.removeFirst()
            recentLocalTexts.addLast(updated.text)
            viewModel.prepareNoteWindow(
                id = item.id,
                start = normalWindow.start,
                end = normalWindow.end,
                replacement = updated.text,
                caretStart = updated.selection.min + normalWindow.start,
                caretEnd = updated.selection.max + normalWindow.start,
                autoFocusKeyboard = isKeyboardOpen
            )
        } else {
            textContent = updated
            if (recentLocalTexts.size >= 8) recentLocalTexts.removeFirst()
            recentLocalTexts.addLast(updated.text)
            viewModel.updateActiveCaptureItem {
                if (it.type == SavedItemType.AUDIO) {
                    it.copy(content = updated.text, extractedText = updated.text, bodyLoaded = true)
                } else {
                    it.copy(content = updated.text, bodyLoaded = true)
                }
            }
        }
    }
    // Keep dialog commands alive when opening the dialog hides/disposes the IME toolbar.
    val composeFormattingCommand = key(item.id) {
        com.hanan_bhatti.cobalt.ui.components.notes.rememberNoteFormattingCommand(textContent, ::applyEditorText)
    }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, item.id) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_PAUSE || event == androidx.lifecycle.Lifecycle.Event.ON_STOP) {
                viewModel.flushCaptureDraft(item.id)
                viewModel.flushFileEditor()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer); viewModel.flushCaptureDraft(item.id); viewModel.flushFileEditor() }
    }
    var isPreviewMode by remember { mutableStateOf(false) }
    val isEditingItem by viewModel.isEditingItem.collectAsState()
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    var continuousMentionQuery by remember(item.id) { mutableStateOf<com.hanan_bhatti.cobalt.notes.MentionQuery?>(null) }
    LaunchedEffect(fileEditing) {
        if (!fileEditing) continuousMentionQuery = null
    }
    val activeMentionQuery = remember(textContent, fileEditing, continuousMentionQuery, isEditingItem, item.type) {
        if (item.type != SavedItemType.TEXT && item.type != SavedItemType.CODE) null
        else if (fileEditing) continuousMentionQuery
        else if (textContent.selection.collapsed) {
            com.hanan_bhatti.cobalt.notes.CobaltMentionParser.extractActiveQueryAtCursor(
                textContent.text,
                textContent.selection.start
            )
        } else null
    }

    fun insertMentionIntoNote(target: SavedItem, asStandaloneBlock: Boolean) {
        val title = target.displayTitle(captureContext)
        val token = com.hanan_bhatti.cobalt.notes.CobaltMentionParser.formatMentionToken(title, target.id)
        if (fileEditing) {
            val deleteCount = activeMentionQuery?.let { (it.replaceEndIndex - it.triggerIndex).coerceAtLeast(0) } ?: 0
            val wrapped = if (asStandaloneBlock) "\n$token\n" else "$token "
            if (deleteCount > 0) {
                viewModel.formatContinuousEditor("replace_mention:$deleteCount:$wrapped")
            } else {
                viewModel.formatContinuousEditor("insert_text:$wrapped")
            }
        } else {
            val updated = com.hanan_bhatti.cobalt.notes.CobaltMentionParser.applyMentionInsertion(
                current = textContent,
                title = title,
                itemId = target.id,
                activeQuery = activeMentionQuery,
                asStandaloneBlock = asStandaloneBlock
            )
            applyEditorText(updated)
        }
    }

    val mentionPhotosPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        if (uris.isNotEmpty() && !isCreatingMentionPhotos) {
            isCreatingMentionPhotos = true
            coroutineScope.launch {
                try {
                    val created = viewModel.createMentionableGalleryItem(uris, item.folders)
                    if (created != null) {
                        insertMentionIntoNote(created, asStandaloneBlock = true)
                        showMentionPickerSheet = false
                    }
                } finally {
                    isCreatingMentionPhotos = false
                }
            }
        }
    }

    val pagerState = androidx.compose.foundation.pager.rememberPagerState(
        initialPage = SavedItemType.entries.indexOf(item.type).coerceAtLeast(0),
        pageCount = { SavedItemType.entries.size }
    )

    // Keep category tab bar smoothly aligned to active item without jarring jumps
    LaunchedEffect(item.type) {
        val index = SavedItemType.entries.indexOf(item.type)
        if (index >= 0) {
            val layoutInfo = listState.layoutInfo
            val visibleItem = layoutInfo.visibleItemsInfo.find { it.index == index }
            if (visibleItem != null) {
                val viewportWidth = layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset
                val itemCenter = visibleItem.offset + visibleItem.size / 2
                val viewportCenter = viewportWidth / 2
                val scrollDelta = itemCenter - viewportCenter
                if (kotlin.math.abs(scrollDelta) > visibleItem.size / 2) {
                    listState.animateScrollBy(scrollDelta.toFloat())
                }
            } else {
                val viewportWidth = layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset
                val centerOffset = -(viewportWidth / 3)
                listState.animateScrollToItem(index, scrollOffset = centerOffset)
            }
        }
    }

    // Sync pager swipe to viewModel only when settled (prevents gesture jank/conflicts)
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect { settledPage ->
            val pageType = SavedItemType.entries.getOrNull(settledPage) ?: return@collect
            if (pageType != item.type) {
                viewModel.switchActiveCaptureType(pageType)
            }
        }
    }

    // Refresh clipboard on tab page change
    LaunchedEffect(pagerState.currentPage) {
        try {
            val entry = clipboard.getClipEntry()
            val text = entry?.clipData?.let { data ->
                if (data.itemCount > 0) data.getItemAt(0).text?.toString().orEmpty() else ""
            } ?: ""
            if (kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { text != clipboardRawText }) {
                clipboardRawText = text
            }
        } catch (_: Exception) {
            clipboardRawText = ""
        }
    }

    // Sync external item.type change to pager when not actively dragging
    LaunchedEffect(item.type) {
        val index = SavedItemType.entries.indexOf(item.type)
        if (index >= 0 && index != pagerState.currentPage && !pagerState.isScrollInProgress) {
            pagerState.animateScrollToPage(index)
        }
    }

    var folderEditing by remember { mutableStateOf(false) }
    var focusedImageComposerIndex by remember { mutableStateOf<Int?>(null) }
    CompositionLocalProvider(com.hanan_bhatti.cobalt.ui.components.archive.LocalCaptureFolderEditing provides { folderEditing = it }) {
    Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            val topBarModifier = Modifier
                .fillMaxWidth()
                .cobaltBlurSurface(
                    hazeState = localHazeState,
                    role = CobaltBlurSurfaceRole.CHROME,
                    surfaceColor = blurSurfaceBg,
                    settings = blurSettings,
                    enabled = useBlur
                )

            Surface(
                modifier = topBarModifier,
                color = Color.Transparent,
                tonalElevation = 0.dp,
                border = if (useBlur) BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f)) else null
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(top = 4.dp, bottom = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Category Chips Row with horizontal fading edges
                    LazyRow(
                        state = listState,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalFadingEdges(listState, fadeWidth = 20.dp)
                            .padding(horizontal = 16.dp, vertical = 2.dp)
                    ) {
                        items(SavedItemType.entries.size) { index ->
                            val t = SavedItemType.entries[index]
                            val isSelected = item.type == t
                            val (iconRes, catColor) = getCategoryMeta(t)

                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (isSelected) catColor.copy(alpha = 0.18f)
                                else if (useBlur) MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.65f)
                                else MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) catColor else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                                ),
                                modifier = Modifier
                                    .bounceClick()
                                    .clickable(enabled = !fileEditing && !inputBusy && !isEditingItem) {
                                        coroutineScope.launch {
                                            pagerState.animateScrollToPage(index)
                                        }
                                        viewModel.switchActiveCaptureType(t)
                                    }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(id = iconRes),
                                        contentDescription = null,
                                        tint = if (isSelected) catColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(t.labelResource),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isSelected) catColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }

                    // Category Indicator Dots adapting color to current category
                    Row(
                        modifier = Modifier
                            .padding(top = 8.dp, bottom = 4.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val (_, activeCatColor) = getCategoryMeta(item.type)
                        SavedItemType.entries.forEachIndexed { index, categoryType ->
                            val isSelected = item.type == categoryType
                            val dotWidth by animateDpAsState(
                                targetValue = if (isSelected) 20.dp else 5.dp,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessLow
                                ),
                                label = "dotWidth"
                            )
                            val dotColor by animateColorAsState(
                                targetValue = if (isSelected) activeCatColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f),
                                label = "dotColor"
                            )

                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 3.dp)
                                    .height(5.dp)
                                    .width(dotWidth)
                                    .clip(RoundedCornerShape(2.5.dp))
                                    .background(dotColor)
                                    .clickable(enabled = !fileEditing && !inputBusy && !isEditingItem) {
                                        coroutineScope.launch { pagerState.animateScrollToPage(index) }
                                        viewModel.switchActiveCaptureType(categoryType)
                                    }
                            )
                        }
                    }
                }
            }
        },
        bottomBar = {
            if (isKeyboardOpen && folderEditing) {
                Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.ime))
            } else if (isKeyboardOpen) {
                if (item.type == SavedItemType.TEXT || item.type == SavedItemType.CODE || item.type == SavedItemType.AUDIO) {
                    val pillColor = cobaltBlurSurfaceColor(CobaltBlurSurfaceRole.FLOATING_PILL)
                    val toolbarShape = remember { RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp) }
                    val toolbarBorder = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)
                    val toolbarModifier = Modifier
                        .fillMaxWidth()
                        .imePadding()
                        .cobaltBlurSurface(
                            hazeState = localHazeState,
                            shape = toolbarShape,
                            role = CobaltBlurSurfaceRole.FLOATING_PILL,
                            surfaceColor = pillColor,
                            settings = blurSettings,
                            enabled = useBlur
                        )
                        .border(0.5.dp, toolbarBorder, toolbarShape)

                    Surface(
                        modifier = toolbarModifier,
                        color = Color.Transparent,
                        tonalElevation = 0.dp
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            if (item.type == SavedItemType.TEXT || item.type == SavedItemType.CODE) {
                                com.hanan_bhatti.cobalt.ui.components.markdown.NoteMentionInlineAutocompleteBar(
                                    visible = !isPreviewMode && activeMentionQuery != null,
                                    query = activeMentionQuery?.query.orEmpty(),
                                    items = allItems,
                                    excludeItemId = item.id,
                                    onSelectItem = { candidate ->
                                        val startIdx = activeMentionQuery?.triggerIndex ?: textContent.selection.min
                                        insertMentionIntoNote(
                                            target = candidate,
                                            asStandaloneBlock = com.hanan_bhatti.cobalt.notes.CobaltMentionParser.isOwnLinePosition(
                                                textContent.text,
                                                startIdx
                                            ) || candidate.type == SavedItemType.IMAGE || candidate.type == SavedItemType.VIDEO || candidate.type == SavedItemType.AUDIO
                                        )
                                    },
                                    onPickNewPhotos = {
                                        mentionPhotosPicker.launch(
                                            androidx.activity.result.PickVisualMediaRequest(
                                                ActivityResultContracts.PickVisualMedia.ImageOnly
                                            )
                                        )
                                    },
                                    onBrowseAll = { showMentionPickerSheet = true }
                                )
                            }
                            CaptureMarkdownToolbar(
                                textFieldValue = textContent,
                                onApplyFormat = ::applyEditorText,
                                onNativeCommand = if (fileEditing) viewModel::formatContinuousEditor else composeFormattingCommand,
                                supportsFindAndOutline = fileEditing,
                                enabled = !fileEditing || (fileEditor.document != null && !fileEditor.busy),
                                isPreviewMode = isPreviewMode,
                                onTogglePreview = { if (!fileEditing || !fileEditor.busy) isPreviewMode = !isPreviewMode },
                                onMentionClick = if (item.type == SavedItemType.TEXT || item.type == SavedItemType.CODE) {
                                    { showMentionPickerSheet = true }
                                } else null,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                } else {
                    Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.ime))
                }
            } else {
                val bottomBarModifier = Modifier
                    .fillMaxWidth()
                    .cobaltBlurSurface(
                        hazeState = localHazeState,
                        role = CobaltBlurSurfaceRole.CHROME,
                        surfaceColor = blurSurfaceBg,
                        settings = blurSettings,
                        enabled = useBlur
                    )

                Surface(
                    modifier = bottomBarModifier,
                    color = Color.Transparent,
                    tonalElevation = 0.dp,
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isEditingItem) {
                            IconButton(
                                onClick = { showDeleteConfirm = true },
                                modifier = Modifier
                                    .size(44.dp)
                                    .bounceClick()
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f))
                                    .testTag("delete_capture_button")
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_custom_delete),
                                    contentDescription = viewModel.deletionAction(),
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        // Cancel Button: right under the left thumb!
                        OutlinedButton(
                            onClick = {
                                safeClearFocus()
                                viewModel.cancelCapture(preserveDraft = false)
                            },
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .bounceClick()
                                .testTag("cancel_capture_button")
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_custom_close),
                                contentDescription = stringResource(R.string.common_cancel),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.common_cancel),
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }

                        if (isPreviewMode) {
                            Button(
                                onClick = { isPreviewMode = false },
                                shape = RoundedCornerShape(20.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = primaryColor,
                                    contentColor = onPrimaryColor
                                ),
                                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                                modifier = Modifier
                                    .weight(1.5f)
                                    .bounceClick()
                                    .testTag("edit_note_button")
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_custom_edit),
                                    contentDescription = stringResource(R.string.capture_screen_a11y_edit_mode),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.capture_screen_edit_note),
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        } else {
                            // Save Button: right under the right thumb!
                            Button(
                                onClick = handleSaveClick,
                                enabled = activeItem != null && !isSavingActive && !inputBusy && (!fileEditing || !fileEditor.busy) && item.title.length <= 200,
                                shape = RoundedCornerShape(20.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isSavingActive) primaryColor.copy(alpha = 0.35f) else primaryColor,
                                    contentColor = onPrimaryColor
                                ),
                                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                                modifier = Modifier
                                    .weight(1.5f)
                                    .bounceClick()
                                    .testTag("save_capture_button")
                                    .clip(RoundedCornerShape(20.dp))
                                    .drawWithContent {
                                        if (isSavingActive) {
                                            drawRoundRect(
                                                color = primaryColor,
                                                size = size.copy(width = size.width * animatedProgress),
                                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(20.dp.toPx())
                                            )
                                            val shimmerBrush = androidx.compose.ui.graphics.Brush.linearGradient(
                                                colors = listOf(
                                                    androidx.compose.ui.graphics.Color.Transparent,
                                                    androidx.compose.ui.graphics.Color.White.copy(alpha = 0.3f),
                                                    androidx.compose.ui.graphics.Color.Transparent
                                                ),
                                                start = androidx.compose.ui.geometry.Offset(shimmerTranslate, 0f),
                                                end = androidx.compose.ui.geometry.Offset(shimmerTranslate + 300f, size.height)
                                            )
                                            drawRoundRect(
                                                brush = shimmerBrush,
                                                size = size.copy(width = size.width * animatedProgress),
                                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(20.dp.toPx())
                                            )
                                        }
                                        drawContent()
                                    }
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_custom_archive),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(if (isSavingActive) R.string.capture_saving else if (isEditingItem) R.string.capture_save_changes else R.string.capture_save),
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        val captureMentionHost = remember(itemsById, trashedItemIds, mentionImageOriginRegistry) {
            com.hanan_bhatti.cobalt.ui.components.markdown.CobaltMentionHost(
                itemsById = itemsById,
                trashedIds = trashedItemIds,
                horizontalBleedDp = 20.dp,
                onOpenItem = { /* Editing preview stays inside CaptureScreen */ },
                imageOriginRegistry = mentionImageOriginRegistry,
                onOpenImagesWithOrigin = { attachments, initialIdx, _, _, embedGroupKey ->
                    captureFullscreenGallery = Triple(attachments, initialIdx, embedGroupKey)
                },
                onOpenImages = { attachments, initialIdx, _, _ ->
                    captureFullscreenGallery = Triple(attachments, initialIdx, "")
                }
            )
        }
        CompositionLocalProvider(
            com.hanan_bhatti.cobalt.ui.components.markdown.LocalCobaltMentionHost provides captureMentionHost
        ) {
        val pageTopPadding = innerPadding.calculateTopPadding()
        val pageBottomPadding = innerPadding.calculateBottomPadding()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .cobaltHazeSource(state = localHazeState, enabled = useBlur)
                .background(MaterialTheme.colorScheme.background)
        ) {
            var isReorderingImages by remember { mutableStateOf(false) }

            // HORIZONTAL PAGER (Fill available height with independent scrollable pages)
            androidx.compose.foundation.pager.HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                userScrollEnabled = !fileEditing && !isEditingItem && !isReorderingImages,
                verticalAlignment = Alignment.Top
            ) { pageIndex ->
                val pageType = SavedItemType.entries[pageIndex]
                val (pageIconRes, pageCategoryColor) = getCategoryMeta(pageType)
                var showNewFolderCreator by remember { mutableStateOf(false) }

                if (pageType == SavedItemType.TEXT || pageType == SavedItemType.CODE) {
                    TextCapturePage(
                        item = item,
                        viewModel = viewModel,
                        customFolders = customFolders,
                        folderMap = folderMap,
                        pageCategoryColor = pageCategoryColor,
                        textContent = textContent,
                        onTextContentChange = ::applyEditorText,
                        isPreviewMode = isPreviewMode,
                        onTogglePreview = { isPreviewMode = !isPreviewMode },
                        clipboardRawText = clipboardRawText,
                        clipboardUrl = clipboardUrl,
                        clipboardDomain = clipboardDomain,
                        isKeyboardOpen = isKeyboardOpen,
                        topPadding = pageTopPadding,
                        bottomPadding = pageBottomPadding,
                        rankedFolders = rankedFolders,
                        localHazeState = localHazeState,
                        onContinuousMentionQueryChange = { continuousMentionQuery = it }
                    )
                } else if (pageType == SavedItemType.AUDIO) {
                    AudioCapturePage(
                        item = item,
                        viewModel = viewModel,
                        customFolders = customFolders,
                        folderMap = folderMap,
                        pageCategoryColor = pageCategoryColor,
                        textContent = textContent,
                        onTextContentChange = ::applyEditorText,
                        isPreviewMode = isPreviewMode,
                        onTogglePreview = { isPreviewMode = !isPreviewMode },
                        isOcrLoading = isOcrLoading,
                        isKeyboardOpen = isKeyboardOpen,
                        topPadding = pageTopPadding,
                        bottomPadding = pageBottomPadding,
                        rankedFolders = rankedFolders,
                        localHazeState = localHazeState
                    )
                } else if (pageType == SavedItemType.LINK) {
                    LinkCapturePage(
                        item = item,
                        viewModel = viewModel,
                        customFolders = customFolders,
                        folderMap = folderMap,
                        pageCategoryColor = pageCategoryColor,
                        clipboardUrl = clipboardUrl,
                        clipboardDomain = clipboardDomain,
                        isKeyboardOpen = isKeyboardOpen,
                        topPadding = pageTopPadding,
                        bottomPadding = pageBottomPadding,
                        rankedFolders = rankedFolders,
                        localHazeState = localHazeState
                    )
                } else {
                    Box(modifier = Modifier.fillMaxSize()) {
                        val pageScrollState = rememberScrollState()
                        val descriptionBringIntoViewRequester = remember { BringIntoViewRequester() }
                        var isDescriptionFocused by remember { mutableStateOf(false) }
                        var mediaFooterHeight by remember { mutableIntStateOf(0) }
                        val mediaFooterPadding = with(LocalDensity.current) { mediaFooterHeight.toDp() }
                        val imeBottomDp = with(LocalDensity.current) { imeBottom.toDp() }
                        val containerBottomPadding = if (isKeyboardOpen && !showNewFolderCreator) imeBottomDp else pageBottomPadding + 8.dp
                        val imageAttachments = remember(item) { item.resolvedImageAttachments() }
                        val multiImagePicker = rememberLauncherForActivityResult(
                            ActivityResultContracts.PickMultipleVisualMedia()
                        ) { uris ->
                            if (uris.isNotEmpty()) {
                                viewModel.handleImagesSelected(uris)
                            }
                        }
                        val mediaPicker = rememberLauncherForActivityResult(
                            ActivityResultContracts.PickVisualMedia()
                        ) { uri ->
                            if (uri != null) {
                                viewModel.handleMediaSelected(uri, pageType)
                            }
                        }
                        val showFloatingMediaAdd = (pageType == SavedItemType.IMAGE || pageType == SavedItemType.VIDEO) && !isKeyboardOpen && !isSaving

                        LaunchedEffect(isDescriptionFocused, imeBottom) {
                            if (isDescriptionFocused) {
                                delay(60)
                                descriptionBringIntoViewRequester.bringIntoView()
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp)
                                .padding(bottom = containerBottomPadding)
                        ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .verticalScroll(pageScrollState, enabled = !isReorderingImages)
                                .padding(
                                    top = pageTopPadding + 6.dp,
                                    bottom = 6.dp + if (showFloatingMediaAdd) 68.dp else 0.dp
                                )
                        ) {
            if (pageType != SavedItemType.MEDIA) {
                // Clean Single Title Input with 200-char limit validation
                CaptureTitleSection(
                    title = item.title,
                    pageCategoryColor = pageCategoryColor,
                    onTitleChange = { viewModel.updateActiveCaptureItem { cur -> cur.copy(title = it) } },
                    modifier = Modifier.padding(bottom = 12.dp)
                )
            }

            // UNIFIED MEDIA PREVIEW
            if (pageType == SavedItemType.IMAGE) {
                CaptureMultiImageGridEditor(
                    attachments = imageAttachments,
                    accentColor = pageCategoryColor,
                    onAddImagesClick = {
                        multiImagePicker.launch(
                            androidx.activity.result.PickVisualMediaRequest(
                                ActivityResultContracts.PickVisualMedia.ImageOnly
                            )
                        )
                    },
                    onOpenImageComposer = { index ->
                        safeClearFocus()
                        focusedImageComposerIndex = index
                    },
                    onMoveImage = viewModel::moveImageAttachment,
                    onRemoveImage = { index ->
                        viewModel.removeImageAttachment(index)
                    },
                    onDragStateChange = { dragging -> isReorderingImages = dragging },
                    pendingCount = pendingImageCount,
                    modifier = Modifier.padding(bottom = 14.dp)
                )
                mediaTransferError?.let { err ->
                    com.hanan_bhatti.cobalt.ui.components.media.MediaTransferErrorCard(
                        error = err,
                        onRetry = {
                            viewModel.dismissMediaTransferError()
                            multiImagePicker.launch(
                                androidx.activity.result.PickVisualMediaRequest(
                                    ActivityResultContracts.PickVisualMedia.ImageOnly
                                )
                            )
                        },
                        onPickReplacement = {
                            viewModel.dismissMediaTransferError()
                            multiImagePicker.launch(
                                androidx.activity.result.PickVisualMediaRequest(
                                    ActivityResultContracts.PickVisualMedia.ImageOnly
                                )
                            )
                        },
                        onOpenStorageSettings = {
                            runCatching {
                                context.startActivity(android.content.Intent(android.provider.Settings.ACTION_INTERNAL_STORAGE_SETTINGS))
                            }
                        },
                        onDismiss = viewModel::dismissMediaTransferError,
                        modifier = Modifier.padding(bottom = 14.dp)
                    )
                }
            } else if (pageType == SavedItemType.VIDEO) {
                val mediaUrl = item.content

                if (mediaTransferProgress.active) {
                    com.hanan_bhatti.cobalt.ui.components.media.MediaTransferProgressCard(
                        progress = mediaTransferProgress,
                        accentColor = pageCategoryColor,
                        modifier = Modifier.padding(bottom = 14.dp)
                    )
                }

                mediaTransferError?.let { err ->
                    com.hanan_bhatti.cobalt.ui.components.media.MediaTransferErrorCard(
                        error = err,
                        onRetry = viewModel::retryLastVideoImport,
                        onPickReplacement = {
                            viewModel.dismissMediaTransferError()
                            mediaPicker.launch(
                                androidx.activity.result.PickVisualMediaRequest(
                                    ActivityResultContracts.PickVisualMedia.VideoOnly
                                )
                            )
                        },
                        onOpenStorageSettings = {
                            runCatching {
                                context.startActivity(android.content.Intent(android.provider.Settings.ACTION_INTERNAL_STORAGE_SETTINGS))
                            }
                        },
                        onDismiss = viewModel::dismissMediaTransferError,
                        modifier = Modifier.padding(bottom = 14.dp)
                    )
                }

                if (mediaUrl.isBlank() && !mediaTransferProgress.active) {
                    Surface(
                        onClick = {
                            mediaPicker.launch(
                                androidx.activity.result.PickVisualMediaRequest(
                                    ActivityResultContracts.PickVisualMedia.VideoOnly
                                )
                            )
                        },
                        shape = RoundedCornerShape(20.dp),
                        color = pageCategoryColor.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, pageCategoryColor.copy(alpha = 0.28f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(152.dp)
                            .padding(bottom = 14.dp)
                            .bounceClick()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(pageCategoryColor.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_custom_video),
                                    contentDescription = null,
                                    tint = pageCategoryColor,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = stringResource(R.string.capture_no_video_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.capture_no_video_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
                            .background(Color.Black),
                        contentAlignment = Alignment.Center
                    ) {
                        VideoPlayer(
                            videoUri = mediaUrl,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }

            if (pageType == SavedItemType.IMAGE || pageType == SavedItemType.VIDEO) {

                // EXTRACTED TEXT FIELD / NOTES FIELD (Only for IMAGE / VIDEO)
                if (isOcrLoading) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(100.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            @OptIn(ExperimentalMaterial3ExpressiveApi::class)
                            LoadingIndicator(
                                modifier = Modifier.size(32.dp),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                stringResource(R.string.capture_screen_extracting_text),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewRequester(descriptionBringIntoViewRequester)
                ) {
                    Text(
                        text = if (item.extractedText != null && capturedBitmap != null) stringResource(R.string.capture_extracted_text) else stringResource(R.string.capture_notes_description),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                    OutlinedTextField(
                        value = item.extractedText ?: "",
                        onValueChange = { viewModel.updateActiveCaptureItem { item -> item.copy(extractedText = it) } },
                        shape = RoundedCornerShape(20.dp),
                        minLines = 3,
                        maxLines = Int.MAX_VALUE,
                        textStyle = com.hanan_bhatti.cobalt.ui.theme.LocalCobaltTypography.current.body.copy(
                            textDirection = androidx.compose.ui.text.style.TextDirection.Content
                        ),
                        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { focusState ->
                                isDescriptionFocused = focusState.isFocused
                            }
                            .padding(bottom = 16.dp)
                            .testTag("ocr_result_output")
                    )
                }

                if (extractedLinks.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.capture_screen_review_extracted_links),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )

                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp)
                    ) {
                        extractedLinks.forEach { reviewItem ->
                            val host = remember(reviewItem.url) {
                                try {
                                    val cleanUrl = if (!reviewItem.url.startsWith("http://") && !reviewItem.url.startsWith("https://")) {
                                        "https://${reviewItem.url}"
                                    } else reviewItem.url
                                    java.net.URI(cleanUrl).host?.removePrefix("www.") ?: "link"
                                } catch (_: Exception) {
                                    "link"
                                }
                            }

                            Surface(
                                onClick = {
                                    viewModel.toggleExtractedLinkSelection(reviewItem.id, !reviewItem.isSelected)
                                },
                                shape = RoundedCornerShape(16.dp),
                                color = if (reviewItem.isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f)
                                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(
                                    1.dp,
                                    if (reviewItem.isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .bounceClick()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Surface(
                                                shape = CircleShape,
                                                color = if (reviewItem.isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                                border = BorderStroke(
                                                    1.5.dp,
                                                    if (reviewItem.isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                                ),
                                                modifier = Modifier
                                                    .size(20.dp)
                                                    .testTag("review_link_checkbox_${reviewItem.id}")
                                            ) {
                                                if (reviewItem.isSelected) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Icon(
                                                            painter = painterResource(id = R.drawable.ic_custom_check),
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.onPrimary,
                                                            modifier = Modifier.size(12.dp)
                                                        )
                                                    }
                                                }
                                            }

                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                                ) {
                                                    Icon(
                                                        painter = painterResource(id = R.drawable.ic_custom_link),
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(12.dp)
                                                    )
                                                    Text(
                                                        text = host,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                            }
                                        }

                                        IconButton(
                                            onClick = {
                                                val clipboardManager = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                                clipboardManager.setPrimaryClip(android.content.ClipData.newPlainText(context.getString(com.hanan_bhatti.cobalt.R.string.clipboard_link), reviewItem.url))
                                                Toast.makeText(context, com.hanan_bhatti.cobalt.R.string.toast_capture_screen_url_copied, Toast.LENGTH_SHORT).show()
                                            },
                                            modifier = Modifier.size(28.dp).bounceClick()
                                        ) {
                                            Icon(
                                                painter = painterResource(id = R.drawable.ic_custom_copy),
                                                contentDescription = stringResource(R.string.capture_screen_a11y_copy_url),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }

                                    if (reviewItem.description.isNotBlank()) {
                                        Text(
                                            text = reviewItem.description,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                textDirection = androidx.compose.ui.text.style.TextDirection.Content
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }

                                    androidx.compose.foundation.text.BasicTextField(
                                        value = reviewItem.url,
                                        onValueChange = { newValue ->
                                            viewModel.updateExtractedLink(reviewItem.id, newValue)
                                        },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodySmall.copy(
                                            textDirection = androidx.compose.ui.text.style.TextDirection.Content,
                                            textAlign = androidx.compose.ui.text.style.TextAlign.Start,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontFamily = com.hanan_bhatti.cobalt.ui.theme.LocalCobaltTypography.current.codeFontFamily
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.7f))
                                            .border(
                                                0.5.dp,
                                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                                RoundedCornerShape(10.dp)
                                            )
                                            .padding(horizontal = 10.dp, vertical = 8.dp)
                                            .testTag("review_link_input_${reviewItem.id}")
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = { viewModel.confirmAndSaveExtractedLinks() },
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .bounceClick()
                                .testTag("confirm_save_extracted_links_button")
                        ) {
                            Text(stringResource(R.string.capture_screen_confirm_save_selected_links), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

            if (pageType == SavedItemType.MEDIA) {
                // Media capture view
                val searchResults by viewModel.mediaSearchResults.collectAsState()
                val isSearchingMedia by viewModel.isSearchingMedia.collectAsState()
                var searchQuery by remember { mutableStateOf("") }

                LaunchedEffect(searchQuery) {
                    delay(350)
                    if (searchQuery.isNotBlank()) { viewModel.searchMedia(searchQuery) }
                }

                if (item.title.isBlank()) {
                    // Redesigned pill search bar (no title above it)
                    var isMediaSearchFocused by remember { mutableStateOf(false) }
                    val isSearchHighlighted = isMediaSearchFocused || searchQuery.isNotEmpty()
                    val isDarkTheme = com.hanan_bhatti.cobalt.ui.theme.LocalIsDarkTheme.current
                    val activeProgress by animateFloatAsState(
                        targetValue = if (isSearchHighlighted) 1f else 0f,
                        animationSpec = spring(dampingRatio = 0.85f, stiffness = 480f),
                        label = "media_search_bar_active"
                    )
                    val baseSurface = if (isDarkTheme) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.surfaceContainerLowest
                    val searchContainerColor = androidx.compose.ui.graphics.lerp(baseSurface, MaterialTheme.colorScheme.surface, activeProgress)
                    val searchBorderColor by animateColorAsState(
                        targetValue = if (isSearchHighlighted) {
                            pageCategoryColor.copy(alpha = 0.9f)
                        } else {
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDarkTheme) 0.55f else 0.75f)
                        },
                        animationSpec = spring(dampingRatio = 0.85f, stiffness = 480f),
                        label = "media_search_border_color"
                    )
                    val searchBorderWidth by animateDpAsState(
                        targetValue = if (isSearchHighlighted) 1.5.dp else 1.dp,
                        animationSpec = spring(dampingRatio = 0.8f, stiffness = 500f),
                        label = "media_search_border_width"
                    )
                    val searchIconTint = androidx.compose.ui.graphics.lerp(
                        MaterialTheme.colorScheme.onSurfaceVariant,
                        pageCategoryColor,
                        activeProgress
                    )

                    Surface(
                        shape = CircleShape,
                        color = searchContainerColor,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        border = BorderStroke(searchBorderWidth, searchBorderColor),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp, bottom = 12.dp)
                            .height(48.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(start = 16.dp, end = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_custom_search),
                                contentDescription = stringResource(R.string.capture_screen_a11y_search),
                                tint = searchIconTint,
                                modifier = Modifier.size(18.dp)
                            )

                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                                        color = MaterialTheme.colorScheme.onSurface,
                                        textDirection = androidx.compose.ui.text.style.TextDirection.Content
                                    ),
                                    cursorBrush = SolidColor(pageCategoryColor),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                                        onSearch = {
                                            if (searchQuery.isNotBlank()) {
                                                viewModel.searchMedia(searchQuery)
                                            }
                                            safeClearFocus()
                                        }
                                    ),
                                    decorationBox = { innerTextField ->
                                        if (searchQuery.isEmpty()) {
                                            Text(
                                                text = stringResource(R.string.capture_screen_search_movies_tv_shows_anime_2),
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        innerTextField()
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .onFocusChanged { isMediaSearchFocused = it.isFocused }
                                )
                            }

                            if (searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { searchQuery = "" },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_custom_close),
                                        contentDescription = stringResource(R.string.capture_screen_a11y_clear_search),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (isSearchingMedia) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            @OptIn(ExperimentalMaterial3ExpressiveApi::class)
                            CircularWavyProgressIndicator()
                        }
                    } else if (searchQuery.isNotBlank() && searchResults.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.capture_media_no_results, searchQuery),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        // Render Search Results List
                        searchResults.forEach { result ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable {
                                        val tempItem = result.toSavedMedia()
                                        viewModel.updateActiveCaptureItem { current ->
                                            tempItem.copy(timestamp = current.timestamp)
                                        }
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Poster
                                    if (!result.posterUrl.isNullOrBlank()) {
                                        coil3.compose.AsyncImage(
                                            model = result.posterUrl,
                                            contentDescription = null,
                                            modifier = Modifier
                                                .size(width = 60.dp, height = 90.dp)
                                                .clip(RoundedCornerShape(8.dp)),
                                            contentScale = ContentScale.Crop
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = result.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        val typeLabel = com.hanan_bhatti.cobalt.media.mediaTypeLabel(LocalContext.current, result.mediaType)
                                        Text(
                                            text = result.releaseYear?.let {
                                                stringResource(R.string.capture_media_year_type, it, typeLabel)
                                            } ?: typeLabel,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(top = 2.dp)
                                        )
                                        if (!result.overview.isNullOrBlank()) {
                                            Text(
                                                text = result.overview,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(top = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // Show Preview with a nice "Change" Button
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.capture_screen_selected_media_preview),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        OutlinedButton(
                            onClick = {
                                viewModel.updateActiveCaptureItem { current ->
                                    current.copy(
                                        title = "",
                                        content = "",
                                        thumbnailPath = null,
                                        backdropUrl = null,
                                        mediaType = null,
                                        watchStatus = null,
                                        releaseYear = null,
                                        genres = emptyList(),
                                        watchProviders = emptyList(),
                                        trailerUrl = null,
                                        folders = emptyList()
                                    )
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_custom_edit),
                                contentDescription = stringResource(R.string.capture_screen_a11y_change),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                stringResource(R.string.capture_screen_change),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Render the full rich MediaDetailSection
                    MediaDetailSection(
                        item = item,
                        viewModel = viewModel,
                        onWatchStatusChanged = { status ->
                            viewModel.updateActiveCaptureItem { current ->
                                current.copy(watchStatus = status)
                            }
                        }
                    )
                }
            } else if (pageType != SavedItemType.IMAGE && pageType != SavedItemType.VIDEO) {
                // MAIN CONTENT EDITOR (for non-media types: Link, Code, Audio, Text)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(bottom = 8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(pageCategoryColor)
                    )
                    Text(
                        text = when (pageType) {
                            SavedItemType.LINK -> androidx.compose.ui.res.stringResource(com.hanan_bhatti.cobalt.R.string.capture_content_link)
                            SavedItemType.CODE -> androidx.compose.ui.res.stringResource(com.hanan_bhatti.cobalt.R.string.capture_content_code)
                            SavedItemType.AUDIO -> androidx.compose.ui.res.stringResource(com.hanan_bhatti.cobalt.R.string.capture_content_audio)
                            SavedItemType.TEXT -> androidx.compose.ui.res.stringResource(com.hanan_bhatti.cobalt.R.string.capture_content_note)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }

                val mediaPicker = androidx.activity.compose.rememberLauncherForActivityResult(
                    androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()
                ) { uri ->
                    if (uri != null) {
                        viewModel.handleMediaSelected(uri, pageType)
                    }
                }

                val editorFont = if (pageType == SavedItemType.CODE) com.hanan_bhatti.cobalt.ui.theme.LocalCobaltTypography.current.codeFontFamily else com.hanan_bhatti.cobalt.ui.theme.LocalCobaltTypography.current.textFontFamily
                val isMultiLine = pageType == SavedItemType.TEXT || pageType == SavedItemType.CODE

                if (pageType == SavedItemType.AUDIO) {
                    AudioRecorder(
                        onRecordComplete = { file: java.io.File ->
                            viewModel.transcribeAudioMemo(file)
                        },
                        modifier = Modifier.padding(bottom = 16.dp)
                    )

                    if (!item.thumbnailPath.isNullOrBlank()) {
                        com.hanan_bhatti.cobalt.ui.components.media.AudioPlayer(
                            audioUri = item.thumbnailPath,
                            modifier = Modifier.padding(bottom = 16.dp)
                        )
                    }

                    if (isOcrLoading) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(100.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .padding(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                @OptIn(ExperimentalMaterial3ExpressiveApi::class)
                                LoadingIndicator(
                                    modifier = Modifier.size(32.dp),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    stringResource(R.string.capture_screen_transcribing_audio),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                    } else {
                        Text(stringResource(R.string.capture_screen_transcription_notes), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.height(4.dp))
                        RichTextEditor(
                            documentKey = item.id,
                            isProcessing = viewModel.noteInputBusy.collectAsState().value,
                            onWindowChange = { start, end, text -> viewModel.prepareNoteWindow(item.id, start, end, text) },
                            value = item.content,
                            onValueChange = { newContent -> viewModel.updateActiveCaptureItem { it.copy(content = newContent) } },
                            placeholder = { Text(stringResource(R.string.capture_screen_audio_transcription_will_appear_here_or_you_can_type_yo)) },
                            minLines = 4,
                            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
                        )
                    }
                } else if (pageType == SavedItemType.TEXT || (pageType == SavedItemType.CODE && com.hanan_bhatti.cobalt.notes.NoteEditorWindows.requiresWindow(item.content))) {
                    RichTextEditor(
                        documentKey = item.id,
                        isProcessing = viewModel.noteInputBusy.collectAsState().value,
                        onWindowChange = { start, end, text -> viewModel.prepareNoteWindow(item.id, start, end, text) },
                        value = item.content,
                        onValueChange = { newContent ->
                            viewModel.updateActiveCaptureItem { captured ->
                                captured.copy(
                                    content = newContent
                                )
                            }
                        },
                        placeholder = { Text(stringResource(R.string.capture_screen_capture_your_thoughts_or_paste_clipboard_contents)) },
                        minLines = if (isMultiLine) 5 else 1,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp)
                            .testTag("capture_content_input")
                    )
                } else {
                    if (pageType == SavedItemType.LINK && item.content.isBlank() && clipboardUrl != null) {
                        ClipboardPasteChip(
                            label = stringResource(R.string.capture_paste_link_domain, clipboardDomain),
                            accentColor = CategoryLink,
                            onClick = {
                                viewModel.updateActiveCaptureItem { it.copy(content = clipboardUrl) }
                                viewModel.fetchLinkPreviewForActiveItem(clipboardUrl)
                            },
                            modifier = Modifier.padding(bottom = 10.dp)
                        )
                    }

                    OutlinedTextField(
                        value = item.content,
                        onValueChange = {
                            if (pageType == SavedItemType.CODE && com.hanan_bhatti.cobalt.notes.NoteEditorWindows.requiresWindow(it)) {
                                viewModel.prepareNoteWindow(item.id, 0, item.content.length, it)
                            } else viewModel.updateActiveCaptureItem { captured -> captured.copy(content = it) }
                        },
                        visualTransformation = if (pageType == SavedItemType.CODE) {
                            com.hanan_bhatti.cobalt.ui.components.markdown.CodeSyntaxHighlightTransformation(com.hanan_bhatti.cobalt.ui.theme.LocalIsDarkTheme.current)
                        } else {
                            androidx.compose.ui.text.input.VisualTransformation.None
                        },
                        keyboardOptions = if (pageType == SavedItemType.LINK) {
                            KeyboardOptions(keyboardType = KeyboardType.Uri)
                        } else {
                            KeyboardOptions.Default
                        },
                        placeholder = {
                            Text(
                                when (pageType) {
                                    SavedItemType.LINK -> "https://example.com/shared-resource"
                                    SavedItemType.CODE -> androidx.compose.ui.res.stringResource(com.hanan_bhatti.cobalt.R.string.capture_code_placeholder)
                                }
                            )
                        },
                        shape = RoundedCornerShape(18.dp),
                        minLines = if (isMultiLine) 5 else 1,
                        maxLines = Int.MAX_VALUE,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                    textDirection = androidx.compose.ui.text.style.TextDirection.Content,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Start,fontFamily = editorFont),
                        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = pageCategoryColor,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface
                        ),
                        trailingIcon = {
                            if (item.content.isNotBlank()) {
                                IconButton(onClick = { viewModel.updateActiveCaptureItem { it.copy(content = "") } }) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_custom_close),
                                        contentDescription = stringResource(R.string.capture_screen_a11y_clear),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp)
                            .testTag("capture_content_input")
                    )
                }
                if (pageType == SavedItemType.LINK && item.content.isNotBlank()) {
                    val trimmedUrl = item.content.trim()
                    val linkEvaluation = remember(trimmedUrl, allItems) {
                        if (trimmedUrl.isBlank()) null
                        else com.hanan_bhatti.cobalt.links.LinkRulesConfig.evaluate(trimmedUrl, allItems, item.id)
                    }

                    if (linkEvaluation != null && linkEvaluation.type != com.hanan_bhatti.cobalt.links.LinkRulesConfig.LinkHierarchyType.NONE) {
                        val bannerNotice = when (linkEvaluation.type) {
                            com.hanan_bhatti.cobalt.links.LinkRulesConfig.LinkHierarchyType.EXACT_MATCH -> androidx.compose.ui.res.stringResource(com.hanan_bhatti.cobalt.R.string.link_capture_exact_duplicate)
                            com.hanan_bhatti.cobalt.links.LinkRulesConfig.LinkHierarchyType.CHILD_EXISTS -> androidx.compose.ui.res.stringResource(com.hanan_bhatti.cobalt.R.string.link_capture_existing_child)
                            com.hanan_bhatti.cobalt.links.LinkRulesConfig.LinkHierarchyType.PARENT_EXISTS -> androidx.compose.ui.res.stringResource(com.hanan_bhatti.cobalt.R.string.link_capture_existing_parent)
                        }
                        if (bannerNotice.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_custom_link),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = bannerNotice,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        }
                    }

                    val isExtracting by viewModel.isMetadataExtracting.collectAsState()
                    val metadataError by viewModel.metadataError.collectAsState()

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .clickable {
                                viewModel.updateActiveCaptureItem {
                                    it.copy(
                                        linkTitle = null,
                                        linkDescription = null,
                                        linkImage = null
                                    )
                                }
                                viewModel.fetchLinkPreviewForActiveItem(item.content)
                            }
                            .testTag("retry_link_extraction")
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.Start,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_custom_sync),
                            contentDescription = stringResource(R.string.capture_screen_a11y_retry_extraction),
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.capture_screen_retry_extraction),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp)
                    ) {
                        if (isExtracting) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                @OptIn(ExperimentalMaterial3ExpressiveApi::class)
                                CircularWavyProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = stringResource(R.string.capture_screen_extracting_real_time_link_preview),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.secondary,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        } else if (metadataError != null) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                horizontalAlignment = Alignment.Start
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_custom_warning_triangle),
                                        contentDescription = stringResource(R.string.capture_screen_a11y_error),
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.capture_screen_extraction_failed),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                                Text(
                                    text = metadataError!!,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else if (!item.linkTitle.isNullOrBlank()) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (!item.linkImage.isNullOrBlank()) {
                                    AsyncImage(
                                        model = item.linkImage,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(56.dp)
                                            .background(
                                                MaterialTheme.colorScheme.outline.copy(alpha = 0.1f),
                                                RoundedCornerShape(12.dp)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_custom_globe),
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.linkTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (!item.linkDescription.isNullOrBlank()) {
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = item.linkDescription,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.secondary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    val uri = try {
                                        android.net.Uri.parse(item.content)
                                    } catch (e: Exception) {
                                        null
                                    }
                                    val domain = uri?.host ?: item.content
                                    Text(
                                        text = domain,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        } else {
                            // Empty state (no data, not extracting)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        viewModel.fetchLinkPreviewForActiveItem(item.content)
                                    }
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_custom_link),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = stringResource(R.string.capture_screen_no_preview_available),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = stringResource(R.string.capture_screen_click_to_attempt_metadata_extraction),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

                        // Bottom clearance inside scroll view
                        Spacer(modifier = Modifier.height(8.dp))
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .onSizeChanged { mediaFooterHeight = it.height }
                        ) {
                            CaptureFolderFooter(
                                item = item,
                                viewModel = viewModel,
                                customFolders = customFolders,
                                folderMap = folderMap,
                                pageCategoryColor = pageCategoryColor,
                                isKeyboardOpen = isKeyboardOpen,
                                showNewFolderCreator = showNewFolderCreator,
                                onToggleNewFolder = { showNewFolderCreator = !showNewFolderCreator },
                                onCloseNewFolder = { showNewFolderCreator = false },
                                rankedFolders = rankedFolders,
                                systemCategory = pageType.displayName,
                                topSpacer = 8.dp,
                                animateCreator = false
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = showFloatingMediaAdd,
                        enter = fadeIn() + scaleIn(initialScale = 0.85f),
                        exit = fadeOut() + scaleOut(targetScale = 0.85f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(
                                end = 20.dp,
                                bottom = pageBottomPadding + mediaFooterPadding + 20.dp
                            )
                    ) {
                        CapturePasteButton(
                            accentColor = pageCategoryColor,
                            label = if (pageType == SavedItemType.IMAGE) {
                                if (imageAttachments.isEmpty()) {
                                    stringResource(R.string.capture_add_image)
                                } else {
                                    stringResource(R.string.capture_add_more_images)
                                }
                            } else {
                                if (item.content.isBlank()) {
                                    stringResource(R.string.capture_add_video)
                                } else {
                                    stringResource(R.string.capture_change_video)
                                }
                            },
                            iconResId = if (pageType == SavedItemType.IMAGE) R.drawable.ic_custom_image else R.drawable.ic_custom_video,
                            fabTestTag = if (pageType == SavedItemType.IMAGE) "capture_add_image_button" else "capture_add_video_button",
                            onClick = {
                                if (pageType == SavedItemType.IMAGE) {
                                    multiImagePicker.launch(
                                        androidx.activity.result.PickVisualMediaRequest(
                                            ActivityResultContracts.PickVisualMedia.ImageOnly
                                        )
                                    )
                                } else {
                                    mediaPicker.launch(
                                        androidx.activity.result.PickVisualMediaRequest(
                                            ActivityResultContracts.PickVisualMedia.VideoOnly
                                        )
                                    )
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    focusedImageComposerIndex?.let { startIndex ->
        val composerAttachments = remember(item) { item.resolvedImageAttachments() }
        val (_, imageCategoryColor) = getCategoryMeta(SavedItemType.IMAGE)
        CaptureImageFocusComposer(
            attachments = composerAttachments,
            initialIndex = startIndex,
            accentColor = imageCategoryColor,
            capturedBitmap = capturedBitmap,
            isOcrLoading = isOcrLoading,
            onLoadBitmapForPage = viewModel::loadBitmapForImagePath,
            onRegionOcr = { index, x, y, w, h -> viewModel.performRegionOcr(x, y, w, h, attachmentIndex = index) },
            onUpdateDescription = viewModel::updateImageAttachmentDescription,
            onSetCover = viewModel::setCoverImageAttachment,
            onRemoveImage = viewModel::removeImageAttachment,
            onSaveEditedImage = viewModel::applyEditedImageAttachment,
            onDismiss = { focusedImageComposerIndex = null },
            modifier = Modifier
                .fillMaxSize()
                .zIndex(45f)
        )
    }
    } // Root capture overlay Box

    captureFullscreenGallery?.let { (embedPhotos, startIdx, embedGroupKey) ->
        com.hanan_bhatti.cobalt.ui.components.media.FullscreenImageGalleryOverlay(
            attachments = embedPhotos,
            initialIndex = startIdx,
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
                captureFullscreenGallery = null
            },
            modifier = Modifier
                .fillMaxSize()
                .zIndex(50f)
        )
    }

    com.hanan_bhatti.cobalt.ui.components.markdown.NoteMentionPickerSheet(
        visible = showMentionPickerSheet,
        items = allItems,
        excludeItemId = item.id,
        initialQuery = activeMentionQuery?.query.orEmpty(),
        isCreatingPhotos = isCreatingMentionPhotos,
        onDismiss = { showMentionPickerSheet = false },
        onSelectItem = { chosen ->
            insertMentionIntoNote(
                target = chosen,
                asStandaloneBlock = true
            )
            showMentionPickerSheet = false
        },
        onPickNewPhotos = {
            mentionPhotosPicker.launch(
                androidx.activity.result.PickVisualMediaRequest(
                    ActivityResultContracts.PickVisualMedia.ImageOnly
                )
            )
        }
    )
    } // CompositionLocalProvider

    } // Folder editor context
    if (showDeleteConfirm) {
        com.hanan_bhatti.cobalt.ui.components.common.ExpressiveConfirmationDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = viewModel.deletionAction(),
            message = viewModel.deletionMessage(),
            confirmButtonText = viewModel.deletionAction(),
            onConfirm = {
                showDeleteConfirm = false
                safeClearFocus()
                viewModel.deleteEditingItem()
            },
            dismissButtonText = stringResource(com.hanan_bhatti.cobalt.R.string.common_cancel),
            isDestructive = true
        )
    }
}
}


@Composable
private fun CaptureFolderFooter(
    item: SavedItem,
    viewModel: CobaltViewModel,
    customFolders: List<String>,
    folderMap: Map<String, com.hanan_bhatti.cobalt.data.local.CustomFolderEntity>,
    pageCategoryColor: Color,
    isKeyboardOpen: Boolean,
    showNewFolderCreator: Boolean,
    onToggleNewFolder: () -> Unit,
    onCloseNewFolder: () -> Unit,
    rankedFolders: List<com.hanan_bhatti.cobalt.util.RankedFolder>?,
    systemCategory: String,
    modifier: Modifier = Modifier,
    topSpacer: androidx.compose.ui.unit.Dp = 0.dp,
    animateCreator: Boolean = true
) {
    if (isKeyboardOpen && !showNewFolderCreator) return

    Column(modifier = modifier.fillMaxWidth()) {
        if (topSpacer > 0.dp) {
            Spacer(modifier = Modifier.height(topSpacer))
        }

        if (animateCreator) {
            AnimatedVisibility(
                visible = showNewFolderCreator,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                InlineNewFolderCreator(
                    onAddFolder = { name, icon ->
                        viewModel.createFolder(name, iconName = icon)
                        viewModel.updateActiveCaptureItem { it.copy(folders = it.folders + name) }
                        onCloseNewFolder()
                    },
                    onCancel = onCloseNewFolder,
                    existingFolders = customFolders,
                    modifier = Modifier.padding(bottom = 10.dp)
                )
            }
        } else if (showNewFolderCreator) {
            InlineNewFolderCreator(
                onAddFolder = { name, icon ->
                    viewModel.createFolder(name, iconName = icon)
                    viewModel.updateActiveCaptureItem { it.copy(folders = it.folders + name) }
                    onCloseNewFolder()
                },
                onCancel = onCloseNewFolder,
                existingFolders = customFolders,
                modifier = Modifier.padding(bottom = 10.dp)
            )
        }

        CleanFolderRow(
            customFolders = customFolders,
            folderMap = folderMap,
            assignedFolders = item.folders,
            onToggleFolder = { folderName ->
                viewModel.updateActiveCaptureItem { cur ->
                    val updated = if (cur.folders.contains(folderName)) cur.folders - folderName else cur.folders + folderName
                    cur.copy(folders = updated)
                }
            },
            showNewFolderCreator = showNewFolderCreator,
            onToggleNewFolder = onToggleNewFolder,
            accentColor = pageCategoryColor,
            rankedFolders = rankedFolders,
            systemCategory = systemCategory
        )
    }
}

@Composable
private fun CaptureTitleSection(
    title: String,
    pageCategoryColor: Color,
    onTitleChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    imeAction: ImeAction = ImeAction.Next
) {
    val maxTitleChars = 200
    val isTitleOverLimit = title.length > maxTitleChars
    val inputDirection = resolveInputLayoutDirection(title)
    val textFieldState = androidx.compose.foundation.text.input.rememberTextFieldState(initialText = title)
    var isFocused by remember { mutableStateOf(false) }
    var hasAutoSelected by remember { mutableStateOf(false) }

    // Sync external title updates (e.g. link metadata or media filename resolution) into TextFieldState.
    LaunchedEffect(title) {
        if (title != textFieldState.text.toString()) {
            textFieldState.edit {
                replace(0, length, title)
                selection = TextRange(length)
            }
            if (!isFocused) {
                hasAutoSelected = false
            }
        }
    }

    // Forward user edits from TextFieldState to ViewModel with char-limit & newline sanitization.
    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }
            .collect { raw ->
                val sanitized = raw.replace("\r", "").replace("\n", " ")
                val clamped = clampWithCharLimit(title, sanitized, maxTitleChars)
                if (clamped != raw) {
                    textFieldState.edit {
                        replace(0, length, clamped)
                        selection = TextRange(length)
                    }
                }
                if (clamped != title) {
                    onTitleChange(clamped)
                }
            }
    }

    LaunchedEffect(isFocused) {
        if (isFocused && !hasAutoSelected && textFieldState.text.isNotEmpty()) {
            kotlinx.coroutines.android.awaitFrame()
            if (isFocused && textFieldState.text.isNotEmpty()) {
                textFieldState.edit { selection = TextRange(0, length) }
                hasAutoSelected = true
            }
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        CompositionLocalProvider(LocalLayoutDirection provides inputDirection) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BasicTextField(
                    state = textFieldState,
                    enabled = enabled,
                    textStyle = MaterialTheme.typography.headlineLarge.copy(
                        textDirection = androidx.compose.ui.text.style.TextDirection.Content,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Start,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    ),
                    cursorBrush = SolidColor(pageCategoryColor),
                    lineLimits = androidx.compose.foundation.text.input.TextFieldLineLimits.SingleLine,
                    keyboardOptions = KeyboardOptions(imeAction = imeAction),
                    decorator = { innerTextField ->
                        if (textFieldState.text.isEmpty()) {
                            Text(
                                text = stringResource(R.string.capture_screen_title),
                                style = MaterialTheme.typography.headlineLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                )
                            )
                        }
                        innerTextField()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .onFocusChanged { focusState ->
                            isFocused = focusState.isFocused
                        }
                        .testTag("capture_title_input")
                )

                if (isFocused && textFieldState.text.isNotEmpty() && enabled) {
                    IconButton(
                        onClick = {
                            textFieldState.edit { replace(0, length, "") }
                            hasAutoSelected = true
                            onTitleChange("")
                        },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_custom_close),
                            contentDescription = stringResource(R.string.capture_screen_a11y_clear_url),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Subtle Divider (turns red if a legacy item already exceeds limit)
        HorizontalDivider(
            thickness = if (isTitleOverLimit) 1.5.dp else 0.75.dp,
            color = if (isTitleOverLimit) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
            modifier = Modifier.fillMaxWidth()
        )

        CharacterLimitSubscript(
            text = title,
            maxLength = maxTitleChars
        )

        if (isTitleOverLimit) {
            Text(
                text = stringResource(R.string.capture_screen_title_cannot_exceed_200_characters),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}
