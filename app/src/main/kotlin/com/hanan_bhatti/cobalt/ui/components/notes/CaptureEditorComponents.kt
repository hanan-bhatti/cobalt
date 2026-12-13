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

package com.hanan_bhatti.cobalt.ui.components.notes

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
import com.hanan_bhatti.cobalt.ui.components.common.LocalCobaltBlurSettings
import com.hanan_bhatti.cobalt.ui.components.common.cobaltHazeEffect
import com.hanan_bhatti.cobalt.core.performance.DevicePerformance
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import com.hanan_bhatti.cobalt.ui.components.archive.FolderIcon
import com.hanan_bhatti.cobalt.ui.components.archive.parseHexColor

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
fun CaptureMarkdownToolbar(
    textFieldValue: TextFieldValue,
    onApplyFormat: (TextFieldValue) -> Unit,
    isPreviewMode: Boolean,
    onTogglePreview: () -> Unit,
    modifier: Modifier = Modifier,
    onNativeCommand: ((String) -> Unit)? = null,
    supportsFindAndOutline: Boolean = false,
    enabled: Boolean = true,
    onMentionClick: (() -> Unit)? = null
) {
    val toolsScrollState = rememberScrollState()

    val headingActions = remember {
        listOf(
            MarkdownToolbarAction("H1", R.string.editor_action_heading_1, FormatType.Heading1, R.drawable.ic_format_h1),
            MarkdownToolbarAction("H2", R.string.editor_action_heading_2, FormatType.Heading2, R.drawable.ic_format_h2),
            MarkdownToolbarAction("H3", R.string.editor_action_heading_3, FormatType.Heading3, R.drawable.ic_format_h3)
        )
    }

    val inlineActions = remember {
        listOf(
            MarkdownToolbarAction("B", R.string.editor_action_bold, FormatType.Bold, R.drawable.ic_format_bold),
            MarkdownToolbarAction("I", R.string.editor_action_italic, FormatType.Italic, R.drawable.ic_format_italic),
            MarkdownToolbarAction("S", R.string.editor_action_strikethrough, FormatType.Strikethrough, R.drawable.ic_format_strikethrough)
        )
    }

    val listActions = remember {
        listOf(
            MarkdownToolbarAction("[ ]", R.string.editor_action_checklist, FormatType.Checklist, R.drawable.ic_format_checklist),
            MarkdownToolbarAction("•", R.string.editor_action_bulleted_list, FormatType.BulletList, R.drawable.ic_format_list_bullet),
            MarkdownToolbarAction("1.", R.string.editor_action_numbered_list, FormatType.NumberedList, R.drawable.ic_format_list_numbered),
            MarkdownToolbarAction("”", R.string.editor_action_quote, FormatType.Quote, R.drawable.ic_format_quote)
        )
    }

    val codeAndLinkActions = remember {
        listOf(
            MarkdownToolbarAction("<>", R.string.editor_action_inline_code, FormatType.CodeInline, R.drawable.ic_format_code_inline),
            MarkdownToolbarAction("```", R.string.editor_action_code_block, FormatType.CodeBlock, R.drawable.ic_format_code_block),
            MarkdownToolbarAction("🔗", R.string.editor_action_link, FormatType.Link, R.drawable.ic_format_link)
        )
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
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
                    Triple("undo", R.drawable.ic_custom_undo, androidx.compose.ui.res.stringResource(com.hanan_bhatti.cobalt.R.string.editor_action_undo)),
                    Triple("redo", R.drawable.ic_custom_redo, androidx.compose.ui.res.stringResource(com.hanan_bhatti.cobalt.R.string.editor_action_redo))
                ).forEach { (command, icon, description) ->
                    Surface(
                        onClick = { onNativeCommand(command) },
                        enabled = enabled,
                        shape = RoundedCornerShape(8.dp),
                        color = Color.Transparent,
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

                if (supportsFindAndOutline) {
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 2.dp)
                            .width(1.dp)
                            .height(16.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                    )

                    listOf(
                        Triple("find", R.drawable.ic_custom_search, androidx.compose.ui.res.stringResource(com.hanan_bhatti.cobalt.R.string.unified_note_body_a11y_find_in_note)),
                        Triple("outline", R.drawable.ic_custom_outline, androidx.compose.ui.res.stringResource(com.hanan_bhatti.cobalt.R.string.note_actions_bottom_sheet_note_outline))
                    ).forEach { (command, icon, description) ->
                        Surface(
                            onClick = { onNativeCommand(command) },
                            enabled = enabled,
                            shape = RoundedCornerShape(8.dp),
                            color = Color.Transparent,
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
                val linkPlaceholder = stringResource(R.string.editor_link_placeholder)
                Surface(
                    onClick = {
                        if (onNativeCommand != null) onNativeCommand(action.type.name)
                        else applyMarkdownFormat(textFieldValue, action.type, linkPlaceholder) { updated ->
                            onApplyFormat(updated)
                        }
                    },
                    enabled = enabled,
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Transparent,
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
                            contentDescription = stringResource(action.descriptionResource),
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
            if (onMentionClick != null) {
                Surface(
                    onClick = onMentionClick,
                    enabled = enabled,
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                    modifier = Modifier
                        .height(32.dp)
                        .bounceClick()
                        .testTag("markdown_action_mention")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 9.dp)
                    ) {
                        Text(
                            text = "@",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
            if (!isPreviewMode) com.hanan_bhatti.cobalt.ui.components.notes.CobaltTableToolbarActions(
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
            color = if (isPreviewMode) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
            border = BorderStroke(
                0.5.dp,
                if (isPreviewMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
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
                    style = MaterialTheme.typography.labelMedium,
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
    folderMap: Map<String, com.hanan_bhatti.cobalt.data.local.CustomFolderEntity>,
    assignedFolders: List<String>,
    onToggleFolder: (String) -> Unit,
    showNewFolderCreator: Boolean,
    onToggleNewFolder: () -> Unit,
    accentColor: Color,
    modifier: Modifier = Modifier,
    rankedFolders: List<com.hanan_bhatti.cobalt.util.RankedFolder>? = null,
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
                    style = MaterialTheme.typography.labelSmall,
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
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            } else {
                val isDark = com.hanan_bhatti.cobalt.ui.theme.LocalIsDarkTheme.current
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
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        border = BorderStroke(
                            width = if (isAssigned) 1.5.dp else 1.dp,
                            color = if (isAssigned) {
                                folderColor
                            } else if (isSuggested) {
                                folderColor.copy(alpha = 0.65f)
                            } else {
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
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
                                style = MaterialTheme.typography.labelMedium,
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
                style = MaterialTheme.typography.labelMedium,
                color = accentColor,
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
    modifier: Modifier = Modifier,
    iconResId: Int = R.drawable.ic_custom_paste,
    fabTestTag: String = "capture_paste_button"
) {
    val onAccent = if (accentColor.luminance() > 0.179f) Color.Black else Color.White
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = accentColor,
        contentColor = onAccent,
        shadowElevation = 4.dp,
        border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.18f)),
        modifier = modifier
            .height(48.dp)
            .bounceClick()
            .testTag(fabTestTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                painter = painterResource(iconResId),
                contentDescription = label,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 160.dp)
            )
        }
    }
}

