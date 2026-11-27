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
import com.example.ui.components.bounceClick
import com.example.ui.components.folderSuggestionShimmer
import com.example.ui.components.AudioRecorderComponent
import com.example.ui.components.AudioPlayerComponent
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
import coil.compose.AsyncImage
import com.example.data.model.SavedItem
import com.example.media.toSavedMedia
import com.example.data.model.SavedItemType
import com.example.ui.components.VideoPlayer
import com.example.ui.components.InlineNewFolderCreator
import com.example.ui.components.MarkdownText
import com.example.ui.components.horizontalFadingEdges
import com.example.ui.viewmodel.CobaltViewModel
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
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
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
import com.example.R
import com.example.ui.labelResource
import com.example.ui.theme.CategoryAudio
import com.example.ui.theme.CategoryCode
import com.example.ui.theme.CategoryImage
import com.example.ui.theme.CategoryLink
import com.example.ui.theme.CategoryMedia
import com.example.ui.theme.CategoryText
import com.example.ui.theme.CategoryVideo
import com.example.utils.DevicePerformance
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource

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

fun Modifier.dashedBorder(
    strokeWidth: androidx.compose.ui.unit.Dp,
    color: Color,
    cornerRadius: androidx.compose.ui.unit.Dp,
    dashLength: androidx.compose.ui.unit.Dp = 4.dp,
    gapLength: androidx.compose.ui.unit.Dp = 3.dp
): Modifier = this.drawBehind {
    val stroke = Stroke(
        width = strokeWidth.toPx(),
        pathEffect = PathEffect.dashPathEffect(
            floatArrayOf(dashLength.toPx(), gapLength.toPx()),
            0f
        )
    )
    drawRoundRect(
        color = color,
        size = size,
        cornerRadius = CornerRadius(cornerRadius.toPx()),
        style = stroke
    )
}

@Composable
fun MarkdownAccessoryToolbar(
    textFieldValue: TextFieldValue,
    onApplyFormat: (TextFieldValue) -> Unit,
    isPreviewMode: Boolean,
    onTogglePreview: () -> Unit,
    modifier: Modifier = Modifier,
    onNativeCommand: ((String) -> Unit)? = null,
    enabled: Boolean = true
) {
    val toolsScrollState = rememberScrollState()

    val headingActions = remember {
        listOf(
            MarkdownToolbarAction("H1", "Heading 1", FormatType.Heading1, R.drawable.ic_format_h1),
            MarkdownToolbarAction("H2", "Heading 2", FormatType.Heading2, R.drawable.ic_format_h2),
            MarkdownToolbarAction("H3", "Heading 3", FormatType.Heading3, R.drawable.ic_format_h3)
        )
    }

    val inlineActions = remember {
        listOf(
            MarkdownToolbarAction("B", "Bold", FormatType.Bold, R.drawable.ic_format_bold),
            MarkdownToolbarAction("I", "Italic", FormatType.Italic, R.drawable.ic_format_italic),
            MarkdownToolbarAction("S", "Strikethrough", FormatType.Strikethrough, R.drawable.ic_format_strikethrough)
        )
    }

    val listActions = remember {
        listOf(
            MarkdownToolbarAction("[ ]", "Task list", FormatType.Checklist, R.drawable.ic_format_checklist),
            MarkdownToolbarAction("•", "Bullet List", FormatType.BulletList, R.drawable.ic_format_list_bullet),
            MarkdownToolbarAction("1.", "Numbered List", FormatType.NumberedList, R.drawable.ic_format_list_numbered),
            MarkdownToolbarAction("”", "Quote", FormatType.Quote, R.drawable.ic_format_quote)
        )
    }

    val codeAndLinkActions = remember {
        listOf(
            MarkdownToolbarAction("<>", "Code Inline", FormatType.CodeInline, R.drawable.ic_format_code_inline),
            MarkdownToolbarAction("```", "Code Block", FormatType.CodeBlock, R.drawable.ic_format_code_block),
            MarkdownToolbarAction("🔗", "Link", FormatType.Link, R.drawable.ic_format_link)
        )
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Horizontal scrolling tools with left & right fading edge
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalFadingEdges(toolsScrollState, fadeWidth = 14.dp)
                .horizontalScroll(toolsScrollState),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onNativeCommand != null) {
                listOf(
                    Triple("undo", R.drawable.ic_custom_undo, "Undo"),
                    Triple("redo", R.drawable.ic_custom_redo, "Redo")
                ).forEach { (command, icon, description) ->
                    Surface(
                        onClick = { onNativeCommand(command) },
                        enabled = enabled,
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        modifier = Modifier
                            .size(32.dp)
                            .bounceClick()
                            .testTag("markdown_action_$command")
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            Icon(
                                painter = painterResource(icon),
                                contentDescription = description,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .padding(horizontal = 2.dp)
                        .width(1.dp)
                        .height(16.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                )

                listOf(
                    Triple("find", R.drawable.ic_custom_search, "Find in note"),
                    Triple("outline", R.drawable.ic_custom_outline, "Outline")
                ).forEach { (command, icon, description) ->
                    Surface(
                        onClick = { onNativeCommand(command) },
                        enabled = enabled,
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        modifier = Modifier
                            .size(32.dp)
                            .bounceClick()
                            .testTag("markdown_action_$command")
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            Icon(
                                painter = painterResource(icon),
                                contentDescription = description,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .padding(horizontal = 2.dp)
                        .width(1.dp)
                        .height(16.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                )
            }

            @Composable
            fun ToolbarActionItem(action: MarkdownToolbarAction) {
                Surface(
                    onClick = {
                        if (onNativeCommand != null) onNativeCommand(action.type.name)
                        else applyMarkdownFormat(textFieldValue, action.type) { updated ->
                            onApplyFormat(updated)
                        }
                    },
                    enabled = enabled,
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    modifier = Modifier
                        .size(32.dp)
                        .bounceClick()
                        .testTag("markdown_action_${action.label}")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Icon(
                            painter = painterResource(id = action.iconRes),
                            contentDescription = action.description,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Headings Group
            headingActions.forEach { ToolbarActionItem(it) }

            Box(
                modifier = Modifier
                    .padding(horizontal = 2.dp)
                    .width(1.dp)
                    .height(16.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
            )

            // Typography Group
            inlineActions.forEach { ToolbarActionItem(it) }

            Box(
                modifier = Modifier
                    .padding(horizontal = 2.dp)
                    .width(1.dp)
                    .height(16.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
            )

            // Lists & Quotes Group
            listActions.forEach { ToolbarActionItem(it) }

            Box(
                modifier = Modifier
                    .padding(horizontal = 2.dp)
                    .width(1.dp)
                    .height(16.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
            )

            // Code & Links Group
            codeAndLinkActions.forEach { ToolbarActionItem(it) }
            if (!isPreviewMode) com.example.ui.components.CobaltTableToolbarActions(
                textFieldValue, onApplyFormat, onNativeCommand, enabled)
        }

        Spacer(modifier = Modifier.width(4.dp))

        // Thin vertical divider pinning Preview to the right
        Box(
            modifier = Modifier
                .width(1.dp)
                .height(18.dp)
                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
        )

        Spacer(modifier = Modifier.width(4.dp))

        // Pinned Preview Toggle Pill
        Surface(
            onClick = onTogglePreview,
            enabled = enabled,
            shape = RoundedCornerShape(8.dp),
            color = if (isPreviewMode) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            border = BorderStroke(
                0.5.dp,
                if (isPreviewMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
            ),
            modifier = Modifier
                .height(32.dp)
                .bounceClick()
                .testTag(if (isPreviewMode) "markdown_edit_tab" else "markdown_preview_tab")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    painter = painterResource(id = if (isPreviewMode) R.drawable.ic_custom_edit else R.drawable.ic_custom_eye),
                    contentDescription = if (isPreviewMode) stringResource(R.string.editor_mode_edit) else stringResource(R.string.editor_mode_preview),
                    tint = if (isPreviewMode) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = if (isPreviewMode) stringResource(R.string.editor_toggle_edit) else stringResource(R.string.editor_toggle_preview),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isPreviewMode) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
fun CleanFolderRow(
    customFolders: List<String>,
    folderMap: Map<String, com.example.data.local.CustomFolderEntity>,
    assignedFolders: List<String>,
    onToggleFolder: (String) -> Unit,
    showNewFolderCreator: Boolean,
    onToggleNewFolder: () -> Unit,
    accentColor: Color,
    modifier: Modifier = Modifier,
    rankedFolders: List<com.example.util.RankedFolder>? = null,
    systemCategory: String? = null
) {
    var showDestinationInfo by remember { mutableStateOf(false) }
    val foldersScrollState = rememberScrollState()

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Sticky + New Button with Dashed Border
        Box(
            modifier = Modifier
                .dashedBorder(
                    strokeWidth = 1.dp,
                    color = if (showNewFolderCreator) accentColor else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                    cornerRadius = 12.dp,
                    dashLength = 4.dp,
                    gapLength = 3.dp
                )
                .clip(RoundedCornerShape(12.dp))
                .clickable { onToggleNewFolder() }
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .bounceClick()
                .testTag("capture_new_folder_button"),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_custom_plus),
                    contentDescription = stringResource(R.string.capture_screen_a11y_new_folder),
                    tint = if (showNewFolderCreator) accentColor else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = stringResource(R.string.capture_screen_new),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (showNewFolderCreator) accentColor else MaterialTheme.colorScheme.primary
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        // Horizontally scrolling folder chips with left & right fading edges
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalFadingEdges(foldersScrollState, fadeWidth = 16.dp)
                .horizontalScroll(foldersScrollState),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val displayFolders = if (!rankedFolders.isNullOrEmpty()) {
                rankedFolders.map { it.name to it.isSuggested }
            } else {
                customFolders.map { it to false }
            }

            if (displayFolders.isEmpty()) {
                Text(
                    text = stringResource(R.string.capture_screen_no_custom_folders_yet),
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            } else {
                val isDark = com.example.ui.theme.LocalIsDarkTheme.current
                displayFolders.forEach { (folderName, isSuggested) ->
                    val isAssigned = assignedFolders.contains(folderName)
                    val entity = folderMap[folderName]
                    val folderColor = parseHexColor(entity?.colorHex, isDark = isDark)

                    Surface(
                        onClick = { onToggleFolder(folderName) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isAssigned) {
                            folderColor.copy(alpha = 0.2f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                        },
                        border = BorderStroke(
                            width = if (isAssigned) 1.5.dp else 1.dp,
                            color = if (isAssigned) {
                                folderColor
                            } else if (isSuggested) {
                                folderColor.copy(alpha = 0.65f)
                            } else {
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                            }
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .folderSuggestionShimmer(
                                color = folderColor,
                                enabled = isSuggested && !isAssigned
                            )
                            .bounceClick()
                            .testTag("tag_chip_$folderName")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            FolderIcon(
                                iconName = entity?.iconName,
                                tint = if (isAssigned) folderColor else if (isSuggested) folderColor.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = folderName,
                                fontSize = 11.sp,
                                fontWeight = if (isAssigned) FontWeight.Bold else FontWeight.Medium,
                                color = if (isAssigned) folderColor else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
        if (systemCategory != null) IconButton(onClick = { showDestinationInfo = true }, modifier = Modifier.size(32.dp)) {
            Icon(painterResource(R.drawable.ic_custom_info), stringResource(R.string.capture_destination_info),
                modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (showDestinationInfo) AlertDialog(onDismissRequest = { showDestinationInfo = false },
        title = { Text(stringResource(R.string.capture_screen_save_destination)) },
        text = {
            Text(
                if (assignedFolders.isEmpty()) {
                    stringResource(R.string.capture_destination_category, systemCategory.orEmpty())
                } else {
                    stringResource(R.string.capture_destination_folders, systemCategory.orEmpty(), assignedFolders.joinToString())
                }
            )
        },
        confirmButton = { TextButton(onClick = { showDestinationInfo = false }) { Text(stringResource(R.string.capture_screen_got_it)) } })

}

@Composable
fun ClipboardPasteChip(
    label: String,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = accentColor.copy(alpha = 0.14f),
        border = BorderStroke(0.75.dp, accentColor.copy(alpha = 0.35f)),
        modifier = modifier
            .bounceClick()
            .testTag("clipboard_paste_chip")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_custom_paste),
                contentDescription = stringResource(R.string.capture_screen_a11y_paste),
                tint = accentColor,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = label,
                color = accentColor,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun CapturePasteButton(
    accentColor: Color,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val onAccent = if (accentColor.luminance() > 0.179f) Color.Black else Color.White
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = accentColor,
            contentColor = onAccent,
            shadowElevation = 2.dp,
            modifier = Modifier
                .widthIn(max = 140.dp)
                .clearAndSetSemantics { }
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
        FloatingActionButton(
            onClick = onClick,
            shape = CircleShape,
            containerColor = accentColor,
            contentColor = onAccent,
            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp),
            modifier = Modifier
                .size(52.dp)
                .testTag("capture_paste_button")
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_custom_paste),
                contentDescription = label,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
fun TextCapturePage(
    item: SavedItem,
    viewModel: CobaltViewModel,
    customFolders: List<String>,
    folderMap: Map<String, com.example.data.local.CustomFolderEntity>,
    pageCategoryColor: Color,
    textContent: TextFieldValue,
    onTextContentChange: (TextFieldValue) -> Unit,
    isPreviewMode: Boolean,
    onTogglePreview: () -> Unit,
    clipboardRawText: String = "",
    clipboardUrl: String? = null,
    clipboardDomain: String = "",
    isKeyboardOpen: Boolean,
    bottomPadding: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
    rankedFolders: List<com.example.util.RankedFolder>? = null,
    localHazeState: HazeState? = null
) {
    var showNewFolderCreator by remember { mutableStateOf(false) }
    val file by viewModel.fileEditorState.collectAsState()
    val fileEditing = file.id == item.id
    val bodyFocusRequester = remember { FocusRequester() }
    val bodyKeyboard = LocalSoftwareKeyboardController.current
    val bodyInputBusy by viewModel.noteInputBusy.collectAsState()
    val captureSaving by viewModel.isSaving.collectAsState()
    val draftStatus by viewModel.captureDraftStatus.collectAsState()
    val bodyEmpty = if (fileEditing) (file.document?.byteLength ?: file.generation?.bytes ?: 0L) == 0L else textContent.text.isEmpty()
    val showPaste = clipboardRawText.isNotEmpty() && bodyEmpty && !isKeyboardOpen && !isPreviewMode && !bodyInputBusy && !captureSaving && !file.busy
    var footerHeight by remember { mutableIntStateOf(0) }
    val footerPadding = with(LocalDensity.current) { footerHeight.toDp() }

    val noteHeader: @Composable () -> Unit = {
            // 1. Clean borderless Title input with 200-char limit validation
            CaptureTitleSection(
                title = item.title,
                pageCategoryColor = pageCategoryColor,
                enabled = !bodyInputBusy && !captureSaving,
                onTitleChange = { viewModel.updateActiveCaptureItem { cur -> cur.copy(title = it) } }
            )

            Spacer(modifier = Modifier.height(12.dp))
            draftStatus.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            if (draftStatus.resumed && draftStatus.error == null)
                Text(stringResource(R.string.capture_screen_draft_restored), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp).testTag("capture_draft_restored"))

    }
    val noteEditor: @Composable () -> Unit = {
        // Small notes retain the original frameless field. File notes use the continuous engine below.
            if (!isPreviewMode) {
                    if (viewModel.noteInputBusy.collectAsState().value) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    com.example.ui.components.CobaltSelectionFormattingScope(textContent, onTextContentChange) {
                    BasicTextField(
                    value = textContent,
                    enabled = !bodyInputBusy && !captureSaving,
                    onValueChange = onTextContentChange,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                    textDirection = androidx.compose.ui.text.style.TextDirection.Content,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Start,
                        fontSize = 16.sp,
                        lineHeight = 24.sp,
                        fontFamily = if (item.type == SavedItemType.CODE)
                            com.example.ui.theme.LocalCobaltTypography.current.codeFontFamily else MaterialTheme.typography.bodyLarge.fontFamily,
                        color = MaterialTheme.colorScheme.onBackground
                    ),
                    cursorBrush = SolidColor(pageCategoryColor),
                    decorationBox = { innerTextField ->
                        if (textContent.text.isEmpty()) {
                            Text(
                                text = stringResource(R.string.capture_screen_capture_your_thoughts_or_paste_clipboard_contents),
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = 16.sp,
                                    lineHeight = 24.sp,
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
            // Only show folders and info line when keyboard is not open (unless creating a new folder)
            if (!isKeyboardOpen || showNewFolderCreator) {
                // Push footer down if content is short
                Spacer(modifier = Modifier.height(8.dp))

                // Inline Folder Creator if opened
                AnimatedVisibility(
                    visible = showNewFolderCreator,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    InlineNewFolderCreator(
                        onAddFolder = { name, icon ->
                            viewModel.createFolder(name, iconName = icon)
                            viewModel.updateActiveCaptureItem { it.copy(folders = it.folders + name) }
                            showNewFolderCreator = false
                        },
                        onCancel = { showNewFolderCreator = false },
                        existingFolders = customFolders,
                        modifier = Modifier.padding(bottom = 10.dp)
                    )
                }

                // 5. Clean Folders Row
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
                    onToggleNewFolder = { showNewFolderCreator = !showNewFolderCreator },
                    accentColor = pageCategoryColor,
                    rankedFolders = rankedFolders, systemCategory = item.type.displayName
                )

                // 6. Minimal Info Caption
            }
    }
    val measuredFooter: @Composable () -> Unit = {
        Box(Modifier.fillMaxWidth().onSizeChanged { footerHeight = it.height }) { noteFooter() }
    }
    Box(modifier.fillMaxSize()) {
    if (fileEditing) {
        ContinuousNoteEditor(viewModel, modifier.fillMaxSize().padding(horizontal = 20.dp)
            .padding(top = 10.dp, bottom = bottomPadding + 8.dp), noteHeader, measuredFooter, preview = isPreviewMode,
            localHazeState = localHazeState, bodyBottomPadding = if (showPaste) 72.dp else 0.dp)
    } else Column(modifier.fillMaxSize().padding(horizontal = 20.dp).padding(top = 10.dp, bottom = 8.dp)) {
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
            noteHeader()
            noteEditor()
        }
        measuredFooter()
    }
    AnimatedVisibility(
        visible = showPaste,
        enter = fadeIn() + scaleIn(initialScale = 0.85f),
        exit = fadeOut() + scaleOut(targetScale = 0.85f),
        modifier = Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = footerPadding + 20.dp)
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
fun AudioCapturePage(
    item: SavedItem,
    viewModel: CobaltViewModel,
    customFolders: List<String>,
    folderMap: Map<String, com.example.data.local.CustomFolderEntity>,
    pageCategoryColor: Color,
    textContent: TextFieldValue,
    onTextContentChange: (TextFieldValue) -> Unit,
    isPreviewMode: Boolean,
    onTogglePreview: () -> Unit,
    isOcrLoading: Boolean,
    isKeyboardOpen: Boolean,
    bottomPadding: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
    rankedFolders: List<com.example.util.RankedFolder>? = null,
    localHazeState: HazeState? = null,
    clipboardRawText: String = ""
) {
    var showNewFolderCreator by remember { mutableStateOf(false) }
    val bodyFocusRequester = remember { FocusRequester() }
    val bodyKeyboard = LocalSoftwareKeyboardController.current
    val bodyInputBusy by viewModel.noteInputBusy.collectAsState()
    val captureSaving by viewModel.isSaving.collectAsState()
    val draftStatus by viewModel.captureDraftStatus.collectAsState()
    val bodyEmpty = textContent.text.isEmpty()
    val showPaste = clipboardRawText.isNotEmpty() && bodyEmpty && !isKeyboardOpen && !isPreviewMode && !bodyInputBusy && !captureSaving
    var footerHeight by remember { mutableIntStateOf(0) }
    val footerPadding = with(LocalDensity.current) { footerHeight.toDp() }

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
                    CircularWavyProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = pageCategoryColor
                    )
                    Text(
                        stringResource(R.string.capture_screen_transcribing_audio),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = pageCategoryColor
                    )
                }
            }
        }

        // Integrated Audio Card
        val hasAudio = !item.thumbnailPath.isNullOrBlank()
        if (!hasAudio) {
            AudioRecorderComponent(
                onRecordComplete = { file: java.io.File ->
                    viewModel.transcribeAudioMemo(file)
                },
                accentColor = pageCategoryColor,
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            AudioPlayerComponent(
                audioUri = item.thumbnailPath!!,
                accentColor = pageCategoryColor,
                onRetryTranscript = {
                    val file = java.io.File(item.thumbnailPath)
                    if (file.exists()) {
                        viewModel.transcribeAudioMemo(file)
                    }
                },
                onReRecord = {
                    viewModel.updateActiveCaptureItem { it.copy(thumbnailPath = null) }
                },
                isOcrLoading = isOcrLoading,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        draftStatus.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        if (draftStatus.resumed && draftStatus.error == null) {
            Text(
                stringResource(R.string.capture_screen_draft_restored),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp).testTag("capture_draft_restored")
            )
        }
    }

    val noteEditor: @Composable () -> Unit = {
        if (!isPreviewMode) {
            if (bodyInputBusy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            com.example.ui.components.CobaltSelectionFormattingScope(textContent, onTextContentChange) {
                BasicTextField(
                    value = textContent,
                    enabled = !bodyInputBusy && !captureSaving,
                    onValueChange = onTextContentChange,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        textDirection = androidx.compose.ui.text.style.TextDirection.Content,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Start,
                        fontSize = 16.sp,
                        lineHeight = 24.sp,
                        color = MaterialTheme.colorScheme.onBackground
                    ),
                    cursorBrush = SolidColor(pageCategoryColor),
                    decorationBox = { innerTextField ->
                        if (textContent.text.isEmpty() && !isOcrLoading) {
                            Text(
                                text = stringResource(R.string.capture_screen_audio_transcription_will_appear_here_or_you_can_type_yo),
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = 16.sp,
                                    lineHeight = 24.sp,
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
        if (!isKeyboardOpen || showNewFolderCreator) {
            Spacer(modifier = Modifier.height(8.dp))

            // Inline Folder Creator if opened
            AnimatedVisibility(
                visible = showNewFolderCreator,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                InlineNewFolderCreator(
                    onAddFolder = { name, icon ->
                        viewModel.createFolder(name, iconName = icon)
                        viewModel.updateActiveCaptureItem { it.copy(folders = it.folders + name) }
                        showNewFolderCreator = false
                    },
                    onCancel = { showNewFolderCreator = false },
                    existingFolders = customFolders,
                    modifier = Modifier.padding(bottom = 10.dp)
                )
            }

            // Clean Folders Row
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
                onToggleNewFolder = { showNewFolderCreator = !showNewFolderCreator },
                accentColor = pageCategoryColor,
                rankedFolders = rankedFolders,
                systemCategory = item.type.displayName
            )
        }
    }

    val measuredFooter: @Composable () -> Unit = {
        Box(Modifier.fillMaxWidth().onSizeChanged { footerHeight = it.height }) { noteFooter() }
    }

    Box(modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp)
                .padding(top = 10.dp, bottom = 8.dp)
        ) {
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
                noteHeader()
                noteEditor()
            }
            measuredFooter()
        }

        AnimatedVisibility(
            visible = showPaste,
            enter = fadeIn() + scaleIn(initialScale = 0.85f),
            exit = fadeOut() + scaleOut(targetScale = 0.85f),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = footerPadding + 20.dp)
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
fun LinkCapturePage(
    item: SavedItem,
    viewModel: CobaltViewModel,
    customFolders: List<String>,
    folderMap: Map<String, com.example.data.local.CustomFolderEntity>,
    pageCategoryColor: Color,
    clipboardUrl: String?,
    clipboardDomain: String,
    isKeyboardOpen: Boolean,
    bottomPadding: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
    rankedFolders: List<com.example.util.RankedFolder>? = null,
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
        if (!isKeyboardOpen || showNewFolderCreator) {
            AnimatedVisibility(
                visible = showNewFolderCreator,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                InlineNewFolderCreator(
                    onAddFolder = { name, icon ->
                        viewModel.createFolder(name, iconName = icon)
                        viewModel.updateActiveCaptureItem { it.copy(folders = it.folders + name) }
                        showNewFolderCreator = false
                    },
                    onCancel = { showNewFolderCreator = false },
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
                onToggleNewFolder = { showNewFolderCreator = !showNewFolderCreator },
                accentColor = pageCategoryColor,
                rankedFolders = rankedFolders,
                systemCategory = item.type.displayName
            )
        }
    }

    val measuredFooter: @Composable () -> Unit = {
        Box(Modifier.fillMaxWidth().onSizeChanged { linkFooterHeight = it.height }) {
            linkFooter()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp)
                .padding(top = 10.dp, bottom = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(bottom = if (showPaste) 72.dp else 0.dp)
                    .verticalScroll(rememberScrollState())
            ) {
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
                            fontSize = 14.sp,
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
                                        fontSize = 14.sp,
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
                else com.example.links.LinkRulesConfig.evaluate(trimmedUrl, allItems, item.id)
            }

            if (linkEvaluation != null && linkEvaluation.type != com.example.links.LinkRulesConfig.LinkHierarchyType.NONE) {
                val bannerNotice = when (linkEvaluation.type) {
                    com.example.links.LinkRulesConfig.LinkHierarchyType.EXACT_MATCH -> "This link is already saved in your library"
                    com.example.links.LinkRulesConfig.LinkHierarchyType.CHILD_EXISTS -> "You already have an inner page saved from this site"
                    com.example.links.LinkRulesConfig.LinkHierarchyType.PARENT_EXISTS -> "The main website for this link is already in your library"
                    else -> ""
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
                                fontSize = 13.sp,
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
                                        fontSize = 12.5.sp,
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
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = pageCategoryColor
                                    )
                                }
                            }
                            Text(
                                text = metadataError!!,
                                fontSize = 11.5.sp,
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
                                    fontSize = 12.sp,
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
                                    fontSize = 11.sp,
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
                                fontSize = 11.sp,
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
                                        fontSize = 13.5.sp,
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
                                fontSize = 13.5.sp,
                                lineHeight = 20.sp,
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
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = item.content,
                                        fontSize = 12.sp,
                                        color = pageCategoryColor,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                IconButton(
                                    onClick = {
                                        com.example.util.CobaltCustomTabsLauncher.launch(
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
                bottom = effectiveFooterPadding + 20.dp
            )
        ) {
            val pasteDomain = clipboardDomain.ifBlank { "Paste" }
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
    val isSaving by viewModel.isSaving.collectAsState()
    val ocrError by viewModel.ocrError.collectAsState()
    val customFolders by viewModel.customFolders.collectAsState()
    val extractedLinks by viewModel.extractedLinksToReview.collectAsState()

    LaunchedEffect(ocrError) {
        ocrError?.let {
            Toast.makeText(context, com.example.util.GoogleApiErrorMapper.formatUserFriendlyError(context, it), Toast.LENGTH_LONG).show()
            viewModel.clearOcrError()
        }
    }

    val localHazeState = remember { HazeState() }
    val forceDisableBlur by viewModel.forceDisableBlur.collectAsState()
    val blurRadius by viewModel.blurRadius.collectAsState()
    val blurOpacity by viewModel.blurOpacity.collectAsState()
    val useBlur = DevicePerformance.isDeviceCapableOfBlur(context) && !forceDisableBlur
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
        com.example.utils.ClipboardUrlHelper.parseUrl(clipboardRawText)
    }
    val clipboardDomain = remember(clipboardUrl) {
        clipboardUrl?.let { com.example.utils.ClipboardUrlHelper.extractDomain(it) } ?: ""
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
    val transition = rememberInfiniteTransition(label = "shimmer")
    val shimmerTranslate by transition.animateFloat(
        initialValue = -1000f,
        targetValue = 1000f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerTranslate"
    )
    val primaryColor = MaterialTheme.colorScheme.primary
    val onPrimaryColor = MaterialTheme.colorScheme.onPrimary

    val customFolderEntities by viewModel.customFolderEntities.collectAsState()
    val folderMap = remember(customFolderEntities) { customFolderEntities.associateBy { it.name } }
    val allArchiveItems by viewModel.homeItems.collectAsState()
    val allItems by viewModel.allItems.collectAsState()
    val isFolderRankingEnabled by viewModel.isFolderRankingEnabled.collectAsState()
    val rankedFolders = remember(customFolders, customFolderEntities, allArchiveItems, item.title, item.content, item.type, isFolderRankingEnabled) {
        com.example.util.FolderRankingEngine.rankFolders(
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
    val normalWindow = remember(item.content, windowStart) { com.example.notes.NoteEditorWindows.at(item.content, windowStart) }
    val visibleText = if (fileEditing) fileEditor.text else if (item.type == SavedItemType.AUDIO) item.content else normalWindow.text
    var textContent by remember(item.id) { mutableStateOf(TextFieldValue(visibleText, TextRange(visibleText.length))) }
    LaunchedEffect(visibleText, normalWindow.start, fileEditor.window.start) {
        if (textContent.text != visibleText) textContent = TextFieldValue(visibleText, TextRange(visibleText.length))
    }
    fun applyEditorText(incoming: TextFieldValue) {
        val updated = if (!fileEditing && (item.type == SavedItemType.TEXT || item.type == SavedItemType.AUDIO))
            com.example.notes.MarkdownListEditing.adapt(textContent, incoming) else incoming
        if (fileEditing) {
            if (!com.example.notes.NoteEditorWindows.sectionNeedsStreaming(updated.text)) textContent = updated
            viewModel.editFileWindow(updated.text)
        } else if (item.type != SavedItemType.AUDIO && (com.example.notes.NoteEditorWindows.requiresWindow(item.content) || com.example.notes.NoteEditorWindows.requiresWindow(updated.text))) {
            viewModel.prepareNoteWindow(item.id, normalWindow.start, normalWindow.end, updated.text,
                updated.selection.min + normalWindow.start, updated.selection.max + normalWindow.start)
        } else {
            textContent = updated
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
        com.example.ui.components.rememberNoteFormattingCommand(textContent, ::applyEditorText)
    }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, item.id) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_PAUSE || event == androidx.lifecycle.Lifecycle.Event.ON_STOP) {
                viewModel.flushCaptureDraft()
                viewModel.flushFileEditor()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer); viewModel.flushCaptureDraft(); viewModel.flushFileEditor() }
    }
    var isPreviewMode by remember { mutableStateOf(false) }
    val isEditingItem by viewModel.isEditingItem.collectAsState()
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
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
    CompositionLocalProvider(com.example.ui.components.LocalCaptureFolderEditing provides { folderEditing = it }) {
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            val topBarModifier = if (useBlur) {
                Modifier
                    .fillMaxWidth()
                    .hazeEffect(
                        state = localHazeState,
                        style = HazeStyle(
                            backgroundColor = MaterialTheme.colorScheme.background,
                            tint = HazeTint(MaterialTheme.colorScheme.background.copy(alpha = blurOpacity)),
                            blurRadius = blurRadius.dp,
                            noiseFactor = 0.02f
                        )
                    )
            } else {
                Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            }

            Surface(
                modifier = topBarModifier,
                color = if (useBlur) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerHigh,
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
                                    .clickable(enabled = !fileEditing && !inputBusy) {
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
                                        color = if (isSelected) catColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 12.sp,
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
                                    .clickable(enabled = !fileEditing && !inputBusy) {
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
                    val toolbarModifier = if (useBlur) {
                        Modifier
                            .fillMaxWidth()
                            .imePadding()
                            .hazeEffect(
                                state = localHazeState,
                                style = HazeStyle(
                                    backgroundColor = MaterialTheme.colorScheme.background,
                                    tint = HazeTint(MaterialTheme.colorScheme.background.copy(alpha = blurOpacity)),
                                    blurRadius = blurRadius.dp,
                                    noiseFactor = 0.02f
                                )
                            )
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .imePadding()
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    }

                    Surface(
                        modifier = toolbarModifier,
                        color = if (useBlur) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerHigh,
                        tonalElevation = 0.dp
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            // Hairline top border
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(0.5.dp)
                                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                            )
                            MarkdownAccessoryToolbar(
                                textFieldValue = textContent,
                                onApplyFormat = ::applyEditorText,
                                onNativeCommand = if (fileEditing) viewModel::formatContinuousEditor else composeFormattingCommand,
                                enabled = !fileEditing || (fileEditor.document != null && !fileEditor.busy),
                                isPreviewMode = isPreviewMode,
                                onTogglePreview = { if (!fileEditing || !fileEditor.busy) isPreviewMode = !isPreviewMode },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                } else {
                    Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.ime))
                }
            } else {
                val bottomBarModifier = if (useBlur) {
                    Modifier
                        .fillMaxWidth()
                        .hazeEffect(
                            state = localHazeState,
                            style = HazeStyle(
                                backgroundColor = MaterialTheme.colorScheme.background,
                                tint = HazeTint(MaterialTheme.colorScheme.background.copy(alpha = blurOpacity)),
                                blurRadius = blurRadius.dp,
                                noiseFactor = 0.02f
                            )
                        )
                } else {
                    Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                }

                Surface(
                    modifier = bottomBarModifier,
                    color = if (useBlur) Color.Transparent else MaterialTheme.colorScheme.background.copy(alpha = 0.92f),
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
                                viewModel.cancelCapture()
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
                                enabled = !isSavingActive && !inputBusy && (!fileEditing || !fileEditor.busy) && item.title.length <= 200,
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
        Box(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(state = localHazeState)
        ) {
            // HORIZONTAL PAGER (Fill available height with independent scrollable pages)
            androidx.compose.foundation.pager.HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                userScrollEnabled = !fileEditing,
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
                        bottomPadding = 0.dp,
                        rankedFolders = rankedFolders,
                        localHazeState = localHazeState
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
                        bottomPadding = 0.dp,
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
                        bottomPadding = 0.dp,
                        rankedFolders = rankedFolders,
                        localHazeState = localHazeState
                    )
                } else {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val minContentHeight = maxHeight
                        val pageScrollState = rememberScrollState()
                        val descriptionBringIntoViewRequester = remember { BringIntoViewRequester() }
                        var isDescriptionFocused by remember { mutableStateOf(false) }

                        LaunchedEffect(isDescriptionFocused, imeBottom) {
                            if (isDescriptionFocused) {
                                delay(60)
                                descriptionBringIntoViewRequester.bringIntoView()
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = minContentHeight)
                            .verticalScroll(pageScrollState)
                            .padding(horizontal = 16.dp, vertical = 6.dp)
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

            // MEDIA DRAWING CANVAS (OCR Region Selection)
            val mediaPicker = androidx.activity.compose.rememberLauncherForActivityResult(
                androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()
            ) { uri ->
                if (uri != null) {
                    viewModel.handleMediaSelected(uri, pageType)
                }
            }

            // UNIFIED MEDIA PREVIEW
            if (pageType == SavedItemType.IMAGE || pageType == SavedItemType.VIDEO) {
                var isDrawMode by remember { mutableStateOf(false) }
                val mediaUrl = item.content

                // Show Media file picker buttons
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = {
                            mediaPicker.launch(
                                androidx.activity.result.PickVisualMediaRequest(
                                    if (pageType == SavedItemType.IMAGE) androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly
                                    else androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.VideoOnly
                                )
                            )
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f).bounceClick(),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = pageCategoryColor.copy(alpha = 0.16f),
                            contentColor = pageCategoryColor
                        )
                    ) {
                        Icon(
                            painter = painterResource(id = if (pageType == SavedItemType.IMAGE) R.drawable.ic_custom_image else R.drawable.ic_custom_video),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (pageType == SavedItemType.IMAGE) stringResource(R.string.capture_select_image) else stringResource(R.string.capture_select_video),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (mediaUrl.isNotBlank() || capturedBitmap != null) {
                        IconButton(
                            onClick = {
                                viewModel.updateActiveCaptureItem { it.copy(content = "") }
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .bounceClick()
                                .background(
                                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
                                    RoundedCornerShape(14.dp)
                                )
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_custom_delete),
                                contentDescription = stringResource(R.string.capture_screen_a11y_delete_file),
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                if (pageType == SavedItemType.IMAGE && capturedBitmap != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.capture_screen_shared_image_ocr),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(stringResource(R.string.capture_screen_draw_mode), fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                            Switch(
                                checked = isDrawMode,
                                onCheckedChange = { isDrawMode = it },
                                modifier = Modifier.graphicsLayer { scaleX = 0.7f; scaleY = 0.7f }
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .border(1.dp, if(isDrawMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
                            .background(Color.Black)
                    ) {
                        ImageMarkingCanvas(
                            bitmap = capturedBitmap!!,
                            onRegionSelected = { x, y, w, h ->
                                viewModel.performRegionOcr(x, y, w, h)
                            },
                            enabled = isDrawMode && !isOcrLoading,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                } else if (pageType == SavedItemType.IMAGE && mediaUrl.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
                    ) {
                        AsyncImage(
                            model = mediaUrl,
                            contentDescription = stringResource(R.string.capture_screen_a11y_selected_image),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                } else if (pageType == SavedItemType.VIDEO && mediaUrl.isNotBlank()) {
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
                            CircularWavyProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                stringResource(R.string.capture_screen_extracting_text),
                                fontSize = 12.sp,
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
                        fontSize = 12.sp,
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
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            textDirection = androidx.compose.ui.text.style.TextDirection.Content,
                            lineHeight = 22.sp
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
                        fontSize = 12.sp,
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
                                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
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
                                                clipboardManager.setPrimaryClip(android.content.ClipData.newPlainText(context.getString(com.example.R.string.clipboard_link), reviewItem.url))
                                                Toast.makeText(context, com.example.R.string.toast_capture_screen_url_copied, Toast.LENGTH_SHORT).show()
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
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 12.sp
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
                    // Show search bar and results list
                    Text(
                        text = stringResource(R.string.capture_screen_search_movies_tv_shows_anime),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.capture_screen_search_movies_tv_shows_anime_2),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        singleLine = true,
                        leadingIcon = {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_custom_search),
                                contentDescription = stringResource(R.string.capture_screen_a11y_search),
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_custom_close),
                                        contentDescription = stringResource(R.string.capture_screen_a11y_clear_search),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        },
                        shape = RoundedCornerShape(20.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                    )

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
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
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
                                        coil.compose.AsyncImage(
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
                                        val typeLabel = com.example.media.mediaTypeLabel(LocalContext.current, result.mediaType)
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
                            Text(stringResource(R.string.capture_screen_change), fontSize = 12.sp, fontWeight = FontWeight.Bold)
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
                            SavedItemType.LINK -> "URL / Link"
                            SavedItemType.CODE -> "Code Snippet Source"
                            SavedItemType.AUDIO -> "Voice Memo"
                            else -> "Note Content"
                        },
                        fontSize = 12.sp,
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

                val editorFont = if (pageType == SavedItemType.CODE) FontFamily.Monospace else FontFamily.SansSerif
                val isMultiLine = pageType == SavedItemType.TEXT || pageType == SavedItemType.CODE

                if (pageType == SavedItemType.AUDIO) {
                    AudioRecorderComponent(
                        onRecordComplete = { file: java.io.File ->
                            viewModel.transcribeAudioMemo(file)
                        },
                        modifier = Modifier.padding(bottom = 16.dp)
                    )

                    if (!item.thumbnailPath.isNullOrBlank()) {
                        com.example.ui.components.AudioPlayerComponent(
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
                                CircularWavyProgressIndicator(
                                    modifier = Modifier.size(24.dp),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    stringResource(R.string.capture_screen_transcribing_audio),
                                    fontSize = 12.sp,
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
                } else if (pageType == SavedItemType.TEXT || (pageType == SavedItemType.CODE && com.example.notes.NoteEditorWindows.requiresWindow(item.content))) {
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
                            if (pageType == SavedItemType.CODE && com.example.notes.NoteEditorWindows.requiresWindow(it)) {
                                viewModel.prepareNoteWindow(item.id, 0, item.content.length, it)
                            } else viewModel.updateActiveCaptureItem { captured -> captured.copy(content = it) }
                        },
                        visualTransformation = if (pageType == SavedItemType.CODE) {
                            com.example.ui.components.CodeSyntaxHighlightTransformation(com.example.ui.theme.LocalIsDarkTheme.current)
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
                                    SavedItemType.CODE -> "Write or paste source code..."
                                    else -> ""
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
                        else com.example.links.LinkRulesConfig.evaluate(trimmedUrl, allItems, item.id)
                    }

                    if (linkEvaluation != null && linkEvaluation.type != com.example.links.LinkRulesConfig.LinkHierarchyType.NONE) {
                        val bannerNotice = when (linkEvaluation.type) {
                            com.example.links.LinkRulesConfig.LinkHierarchyType.EXACT_MATCH -> "This link is already saved in your library"
                            com.example.links.LinkRulesConfig.LinkHierarchyType.CHILD_EXISTS -> "You already have an inner page saved from this site"
                            com.example.links.LinkRulesConfig.LinkHierarchyType.PARENT_EXISTS -> "The main website for this link is already in your library"
                            else -> ""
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
                            fontSize = 12.sp,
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
                                    fontSize = 13.sp,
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
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                                Text(
                                    text = metadataError!!,
                                    fontSize = 12.sp,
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
                                        text = item.linkTitle ?: "",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (!item.linkDescription.isNullOrBlank()) {
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = item.linkDescription ?: "",
                                            fontSize = 11.sp,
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
                                        fontSize = 10.sp,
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
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = stringResource(R.string.capture_screen_click_to_attempt_metadata_extraction),
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

                        if (!isKeyboardOpen || showNewFolderCreator) {
                            // White space eliminator: pushes folders and category assurance note to the bottom of the screen
                            Spacer(modifier = Modifier.weight(1f))
                            Spacer(modifier = Modifier.height(16.dp))

                            if (showNewFolderCreator) {
                                InlineNewFolderCreator(
                                    onAddFolder = { name, icon ->
                                        viewModel.createFolder(name, iconName = icon)
                                        viewModel.updateActiveCaptureItem { it.copy(folders = it.folders + name) }
                                        showNewFolderCreator = false
                                    },
                                    onCancel = { showNewFolderCreator = false },
                                    existingFolders = customFolders,
                                    modifier = Modifier.padding(bottom = 10.dp)
                                )
                            }

                            // Clean Folder Row with sticky dashed + New button and fading edges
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
                                onToggleNewFolder = { showNewFolderCreator = !showNewFolderCreator },
                                accentColor = pageCategoryColor,
                                rankedFolders = rankedFolders, systemCategory = pageType.displayName
                            )

                            // Clean minimal info text
                        }

                        // Bottom clearance for the frosted bottom bar
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }
        }
    }

    } // Folder editor context
    if (showDeleteConfirm) {
        com.example.ui.components.ExpressiveConfirmationDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = viewModel.deletionAction(),
            message = viewModel.deletionMessage(),
            confirmButtonText = viewModel.deletionAction(),
            onConfirm = {
                showDeleteConfirm = false
                safeClearFocus()
                viewModel.deleteEditingItem()
            },
            dismissButtonText = stringResource(com.example.R.string.common_cancel),
            isDestructive = true
        )
    }
}
}

@Composable
fun ImageMarkingCanvas(
    bitmap: Bitmap,
    onRegionSelected: (x: Int, y: Int, width: Int, height: Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    var pathPoints by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var containerWidth by remember { mutableStateOf(0f) }
    var containerHeight by remember { mutableStateOf(0f) }

    val currentEnabled by androidx.compose.runtime.rememberUpdatedState(enabled)
    val currentOnRegionSelected by androidx.compose.runtime.rememberUpdatedState(onRegionSelected)
    val currentBitmap by androidx.compose.runtime.rememberUpdatedState(bitmap)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(bitmap.width.toFloat() / bitmap.height.toFloat())
            .onGloballyPositioned { coordinates ->
                containerWidth = coordinates.size.width.toFloat()
                containerHeight = coordinates.size.height.toFloat()
            }
            .pointerInput(bitmap, currentEnabled) {
                if (currentEnabled) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            pathPoints = listOf(offset)
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            pathPoints = pathPoints + change.position
                        },
                        onDragEnd = {
                            if (pathPoints.isNotEmpty() && containerWidth > 0 && containerHeight > 0) {
                                val minX = pathPoints.minOf { it.x }.coerceIn(0f, containerWidth)
                            val maxX = pathPoints.maxOf { it.x }.coerceIn(0f, containerWidth)
                            val minY = pathPoints.minOf { it.y }.coerceIn(0f, containerHeight)
                            val maxY = pathPoints.maxOf { it.y }.coerceIn(0f, containerHeight)

                            // Map coordinates to original bitmap dimensions
                            val scaleX = currentBitmap.width / containerWidth
                            val scaleY = currentBitmap.height / containerHeight

                            val cropX = (minX * scaleX).toInt()
                            val cropY = (minY * scaleY).toInt()
                            val cropWidth = ((maxX - minX) * scaleX).toInt()
                            val cropHeight = ((maxY - minY) * scaleY).toInt()

                            currentOnRegionSelected(cropX, cropY, cropWidth, cropHeight)
                        }
                    }
                )
                }
            }
    ) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = stringResource(R.string.capture_screen_a11y_shared_visual_asset),
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.FillBounds
        )

        Canvas(modifier = Modifier.fillMaxSize()) {
            if (pathPoints.size > 1) {
                val path = Path().apply {
                    moveTo(pathPoints.first().x, pathPoints.first().y)
                    for (i in 1 until pathPoints.size) {
                        lineTo(pathPoints[i].x, pathPoints[i].y)
                    }
                }
                // Light transparent primary freehand outline stroke
                drawPath(
                    path = path,
                    color = primaryColor.copy(alpha = 0.6f),
                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )

                val minX = pathPoints.minOf { it.x }
                val maxX = pathPoints.maxOf { it.x }
                val minY = pathPoints.minOf { it.y }
                val maxY = pathPoints.maxOf { it.y }

                // Draw a nice translucent region bounding rectangle box
                drawRect(
                    color = primaryColor.copy(alpha = 0.15f),
                    topLeft = Offset(minX, minY),
                    size = Size(maxX - minX, maxY - minY),
                    style = Fill
                )
                drawRect(
                    color = primaryColor,
                    topLeft = Offset(minX, minY),
                    size = Size(maxX - minX, maxY - minY),
                    style = Stroke(width = 1.dp.toPx())
                )
            }
        }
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
    val titleLength = title.length
    val isTitleOverLimit = titleLength > 200

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicTextField(
                value = title,
                enabled = enabled,
                onValueChange = onTitleChange,
                textStyle = MaterialTheme.typography.headlineSmall.copy(
                    textDirection = androidx.compose.ui.text.style.TextDirection.Content,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Start,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                ),
                cursorBrush = SolidColor(pageCategoryColor),
                decorationBox = { innerTextField ->
                    if (title.isEmpty()) {
                        Text(
                            text = stringResource(R.string.capture_screen_title),
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                            )
                        )
                    }
                    innerTextField()
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = imeAction),
                modifier = Modifier
                    .weight(1f)
                    .testTag("capture_title_input")
            )

            if (titleLength > 0) {
                Text(
                    text = stringResource(R.string.capture_title_character_count, titleLength, 200),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = if (isTitleOverLimit) FontWeight.Bold else FontWeight.Normal
                    ),
                    color = if (isTitleOverLimit) MaterialTheme.colorScheme.error 
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Subtle Divider (turns red if over limit)
        HorizontalDivider(
            thickness = if (isTitleOverLimit) 1.5.dp else 0.75.dp,
            color = if (isTitleOverLimit) MaterialTheme.colorScheme.error 
                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
            modifier = Modifier.fillMaxWidth()
        )

        if (isTitleOverLimit) {
            Text(
                text = stringResource(R.string.capture_screen_title_cannot_exceed_200_characters),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}
