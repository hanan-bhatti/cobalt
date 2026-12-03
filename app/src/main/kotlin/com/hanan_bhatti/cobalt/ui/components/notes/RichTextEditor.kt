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
import androidx.compose.ui.res.stringResource
import com.hanan_bhatti.cobalt.R
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hanan_bhatti.cobalt.ui.components.common.bounceClick
import com.hanan_bhatti.cobalt.ui.components.markdown.MarkdownText
import com.hanan_bhatti.cobalt.ui.components.markdown.MarkdownVisualTransformation
import com.hanan_bhatti.cobalt.ui.theme.LocalCobaltTypography

@Composable
fun RichTextEditor(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: @Composable (() -> Unit)? = null,
    minLines: Int = 3,
    maxLines: Int = Int.MAX_VALUE,
    documentKey: String = "editor",
    isProcessing: Boolean = false,
    onWindowChange: ((Int, Int, String) -> Unit)? = null
) {
    if (com.hanan_bhatti.cobalt.notes.NoteEditorWindows.requiresWindow(value)) {
        WindowedNoteInput(value, onValueChange, modifier, documentKey, isProcessing, onWindowChange)
        return
    }
    var textFieldValue by remember {
        mutableStateOf(TextFieldValue(text = value, selection = TextRange(value.length)))
    }

    // Sync external changes
    LaunchedEffect(value) {
        if (textFieldValue.text != value) {
            textFieldValue = textFieldValue.copy(text = value)
        }
    }

    var isPreviewMode by remember { mutableStateOf(false) }

    if (isProcessing) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Mode selector Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
                    )
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Mode toggle segmented pill
                Row(
                    modifier = Modifier
                        .background(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val editBtnColor = if (!isPreviewMode) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                    val editTextColor = if (!isPreviewMode) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                    val previewBtnColor = if (isPreviewMode) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                    val previewTextColor = if (isPreviewMode) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .background(editBtnColor)
                            .clickable { isPreviewMode = false }
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                            .bounceClick()
                            .testTag("markdown_edit_tab"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_custom_edit),
                            contentDescription = stringResource(R.string.rich_text_editor_a11y_edit_mode),
                            tint = editTextColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.rich_text_editor_edit),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = editTextColor
                        )
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .background(previewBtnColor)
                            .clickable { isPreviewMode = true }
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                            .bounceClick()
                            .testTag("markdown_preview_tab"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_custom_eye),
                            contentDescription = stringResource(R.string.rich_text_editor_a11y_preview_mode),
                            tint = previewTextColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.rich_text_editor_preview),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = previewTextColor
                        )
                    }
                }
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
                modifier = Modifier.fillMaxWidth()
            )

            if (!isPreviewMode) {
                // Formatting Toolbar - Bear / Obsidian inspired ergonomic mobile accessory bar
                MarkdownAccessoryToolbar(
                    textFieldValue = textFieldValue,
                    onApplyFormat = { updated ->
                        textFieldValue = updated
                        onValueChange(updated.text)
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
                    modifier = Modifier.fillMaxWidth()
                )

                // Input field with natural Bidirectional / Urdu + English support
                com.hanan_bhatti.cobalt.ui.components.notes.CobaltSelectionFormattingScope(textFieldValue, { updated ->
                    textFieldValue = updated
                    onValueChange(updated.text)
                }) {
                TextField(
                    value = textFieldValue,
                    onValueChange = { incoming ->
                        val it = com.hanan_bhatti.cobalt.notes.MarkdownListEditing.adapt(textFieldValue, incoming)
                        if (com.hanan_bhatti.cobalt.notes.NoteEditorWindows.requiresWindow(it.text)) {
                            if (onWindowChange != null) onWindowChange(0, value.length, it.text)
                            else onValueChange(it.text)
                        } else {
                            textFieldValue = it
                            onValueChange(it.text)
                        }
                    },
                    enabled = !isProcessing,
                    placeholder = placeholder,
                    minLines = minLines,
                    maxLines = maxLines,
                    textStyle = com.hanan_bhatti.cobalt.ui.theme.LocalCobaltTypography.current.body.copy(
                        textDirection = TextDirection.Content,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    visualTransformation = MarkdownVisualTransformation(),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        disabledContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        disabledIndicatorColor = Color.Transparent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp))
                )
                }
            } else {
                // Live Preview Mode
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 160.dp, max = 400.dp)
                        .background(Color.Transparent)
                        .padding(16.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    if (value.isBlank()) {
                        Text(
                            stringResource(R.string.rich_text_editor_nothing_to_preview_yet_start_typing_in_edit_mode),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                textDirection = TextDirection.Content
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                        )
                    } else {
                        MarkdownText(
                            markdown = value,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MarkdownAccessoryToolbar(
    textFieldValue: TextFieldValue,
    onApplyFormat: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier,
    isPreviewMode: Boolean = false,
    onTogglePreview: (() -> Unit)? = null,
    onMentionClick: (() -> Unit)? = null,
    containerColor: Color = Color.Transparent
) {
    Row(
        modifier = modifier
            .background(containerColor)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onTogglePreview != null) {
            Surface(
                onClick = onTogglePreview,
                shape = RoundedCornerShape(10.dp),
                color = if (isPreviewMode) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                modifier = Modifier
                    .height(34.dp)
                    .defaultMinSize(minWidth = 36.dp)
                    .bounceClick()
                    .testTag("markdown_preview_toggle")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 8.dp)
                ) {
                    Text(
                        text = if (isPreviewMode) stringResource(R.string.editor_toggle_edit) else stringResource(R.string.editor_toggle_preview),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isPreviewMode) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        if (onMentionClick != null) {
            Surface(
                onClick = onMentionClick,
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f),
                modifier = Modifier
                    .height(34.dp)
                    .bounceClick()
                    .testTag("markdown_action_mention")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 10.dp)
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

        if (!isPreviewMode) {
            val toolbarActions = listOf(
                MarkdownToolbarAction("H1", R.string.editor_action_heading_1, FormatType.Heading1, R.drawable.ic_format_h1),
                MarkdownToolbarAction("H2", R.string.editor_action_heading_2, FormatType.Heading2, R.drawable.ic_format_h2),
                MarkdownToolbarAction("H3", R.string.editor_action_heading_3, FormatType.Heading3, R.drawable.ic_format_h3),
                MarkdownToolbarAction("B", R.string.editor_action_bold, FormatType.Bold, R.drawable.ic_format_bold),
                MarkdownToolbarAction("I", R.string.editor_action_italic, FormatType.Italic, R.drawable.ic_format_italic),
                MarkdownToolbarAction("S", R.string.editor_action_strikethrough, FormatType.Strikethrough, R.drawable.ic_format_strikethrough),
                MarkdownToolbarAction("[ ]", R.string.editor_action_checklist, FormatType.Checklist, R.drawable.ic_format_checklist),
                MarkdownToolbarAction("•", R.string.editor_action_bulleted_list, FormatType.BulletList, R.drawable.ic_format_list_bullet),
                MarkdownToolbarAction("1.", R.string.editor_action_numbered_list, FormatType.NumberedList, R.drawable.ic_format_list_numbered),
                MarkdownToolbarAction("”", R.string.editor_action_quote, FormatType.Quote, R.drawable.ic_format_quote),
                MarkdownToolbarAction("<>", R.string.editor_action_inline_code, FormatType.CodeInline, R.drawable.ic_format_code_inline),
                MarkdownToolbarAction("```", R.string.editor_action_code_block, FormatType.CodeBlock, R.drawable.ic_format_code_block),
                MarkdownToolbarAction("🔗", R.string.editor_action_link, FormatType.Link, R.drawable.ic_format_link)
            )

            toolbarActions.forEach { action ->
                val linkPlaceholder = stringResource(R.string.editor_link_placeholder)
                Surface(
                    onClick = {
                        applyMarkdownFormat(textFieldValue, action.type, linkPlaceholder) { updated ->
                            onApplyFormat(updated)
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    color = Color.Transparent,
                    modifier = Modifier
                        .size(34.dp)
                        .bounceClick()
                        .testTag("markdown_action_${action.label}")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (action.iconRes != 0) {
                            Icon(
                                painter = painterResource(id = action.iconRes),
                                contentDescription = stringResource(action.descriptionResource),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(19.dp)
                            )
                        } else {
                            Text(
                                text = action.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (action.isBoldLabel) FontWeight.ExtraBold else FontWeight.SemiBold,
                                fontStyle = if (action.isItalicLabel) androidx.compose.ui.text.font.FontStyle.Italic else androidx.compose.ui.text.font.FontStyle.Normal,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
            com.hanan_bhatti.cobalt.ui.components.notes.CobaltTableToolbarActions(textFieldValue, onApplyFormat)
        }
    }
}

data class MarkdownToolbarAction(
    val label: String,
    @androidx.annotation.StringRes val descriptionResource: Int,
    val type: FormatType,
    val iconRes: Int = 0,
    val isBoldLabel: Boolean = false,
    val isItalicLabel: Boolean = false
)

enum class FormatType {
    Bold, Italic, Strikethrough, Heading1, Heading2, Heading3, Quote, BulletList, NumberedList, Checklist, CodeInline, CodeBlock, Link
}

fun applyMarkdownFormat(
    value: TextFieldValue,
    formatType: FormatType,
    linkPlaceholder: String,
    onValueChange: (TextFieldValue) -> Unit
) {
    val text = value.text
    val selection = TextRange(value.selection.min, value.selection.max)
    val selectedText = text.substring(selection.start, selection.end)

    val (newText, newSelection) = when (formatType) {
        FormatType.Bold -> {
            val wrapper = "**"
            val updated = text.substring(0, selection.start) + wrapper + selectedText + wrapper + text.substring(selection.end)
            val start = selection.start + wrapper.length
            val end = start + selectedText.length
            updated to TextRange(start, end)
        }
        FormatType.Italic -> {
            val wrapper = "_"
            val updated = text.substring(0, selection.start) + wrapper + selectedText + wrapper + text.substring(selection.end)
            val start = selection.start + wrapper.length
            val end = start + selectedText.length
            updated to TextRange(start, end)
        }
        FormatType.Strikethrough -> {
            val wrapper = "~~"
            val updated = text.substring(0, selection.start) + wrapper + selectedText + wrapper + text.substring(selection.end)
            val start = selection.start + wrapper.length
            val end = start + selectedText.length
            updated to TextRange(start, end)
        }
        FormatType.Heading1 -> {
            val isLineStart = selection.start == 0 || text.getOrNull(selection.start - 1) == '\n'
            val prefix = if (isLineStart) "# " else "\n# "
            val updated = text.substring(0, selection.start) + prefix + selectedText + text.substring(selection.end)
            val pos = selection.start + prefix.length + selectedText.length
            updated to TextRange(pos, pos)
        }
        FormatType.Heading2 -> {
            val isLineStart = selection.start == 0 || text.getOrNull(selection.start - 1) == '\n'
            val prefix = if (isLineStart) "## " else "\n## "
            val updated = text.substring(0, selection.start) + prefix + selectedText + text.substring(selection.end)
            val pos = selection.start + prefix.length + selectedText.length
            updated to TextRange(pos, pos)
        }
        FormatType.Heading3 -> {
            val isLineStart = selection.start == 0 || text.getOrNull(selection.start - 1) == '\n'
            val prefix = if (isLineStart) "### " else "\n### "
            val updated = text.substring(0, selection.start) + prefix + selectedText + text.substring(selection.end)
            val pos = selection.start + prefix.length + selectedText.length
            updated to TextRange(pos, pos)
        }
        FormatType.Quote -> {
            val isLineStart = selection.start == 0 || text.getOrNull(selection.start - 1) == '\n'
            val prefix = if (isLineStart) "> " else "\n> "
            val updated = text.substring(0, selection.start) + prefix + selectedText + text.substring(selection.end)
            val pos = selection.start + prefix.length + selectedText.length
            updated to TextRange(pos, pos)
        }
        FormatType.BulletList -> {
            val isLineStart = selection.start == 0 || text.getOrNull(selection.start - 1) == '\n'
            val prefix = if (isLineStart) "- " else "\n- "
            val updated = text.substring(0, selection.start) + prefix + selectedText + text.substring(selection.end)
            val pos = selection.start + prefix.length + selectedText.length
            updated to TextRange(pos, pos)
        }
        FormatType.NumberedList -> {
            val isLineStart = selection.start == 0 || text.getOrNull(selection.start - 1) == '\n'
            val prefix = if (isLineStart) "1. " else "\n1. "
            val updated = text.substring(0, selection.start) + prefix + selectedText + text.substring(selection.end)
            val pos = selection.start + prefix.length + selectedText.length
            updated to TextRange(pos, pos)
        }
        FormatType.Checklist -> {
            val isLineStart = selection.start == 0 || text.getOrNull(selection.start - 1) == '\n'
            val prefix = if (isLineStart) "- [ ] " else "\n- [ ] "
            val updated = text.substring(0, selection.start) + prefix + selectedText + text.substring(selection.end)
            val pos = selection.start + prefix.length + selectedText.length
            updated to TextRange(pos, pos)
        }
        FormatType.CodeInline -> {
            val wrapper = "`"
            val updated = text.substring(0, selection.start) + wrapper + selectedText + wrapper + text.substring(selection.end)
            val start = selection.start + wrapper.length
            val end = start + selectedText.length
            updated to TextRange(start, end)
        }
        FormatType.CodeBlock -> {
            val wrapperBefore = "```\n"
            val wrapperAfter = "\n```"
            val updated = text.substring(0, selection.start) + wrapperBefore + selectedText + wrapperAfter + text.substring(selection.end)
            val start = selection.start + wrapperBefore.length
            val end = start + selectedText.length
            updated to TextRange(start, end)
        }
        FormatType.Link -> {
            val linkText = selectedText.ifEmpty { linkPlaceholder }
            val updated = text.substring(0, selection.start) + "[" + linkText + "](https://example.com)" + text.substring(selection.end)
            val start = selection.start + 1
            val end = start + linkText.length
            updated to TextRange(start, end)
        }
    }
    onValueChange(TextFieldValue(newText, newSelection))
}

@Composable
private fun WindowedNoteInput(
    value: String, onValueChange: (String) -> Unit, modifier: Modifier,
    documentKey: String, isProcessing: Boolean, onWindowChange: ((Int, Int, String) -> Unit)?
) {
    var start by androidx.compose.runtime.saveable.rememberSaveable(documentKey) { mutableIntStateOf(0) }
    val window = remember(value, start) { com.hanan_bhatti.cobalt.notes.NoteEditorWindows.at(value, start) }
    var field by remember(documentKey, start) { mutableStateOf(TextFieldValue(window.text)) }
    val previous = remember(documentKey) { mutableStateListOf<Int>() }
    LaunchedEffect(window.text) {
        if (field.text != window.text) field = TextFieldValue(window.text, TextRange(minOf(field.selection.end, window.text.length)))
    }
    fun apply(updated: TextFieldValue) {
        if (!com.hanan_bhatti.cobalt.notes.NoteEditorWindows.requiresWindow(updated.text)) field = updated
        if (onWindowChange != null) onWindowChange(window.start, window.end, updated.text)
        else onValueChange(value.replaceRange(window.start, window.end, updated.text))
    }
    Column(modifier.fillMaxWidth()) {
        Text(stringResource(com.hanan_bhatti.cobalt.R.string.editor_section_count, window.start + 1, window.end, value.length), style = MaterialTheme.typography.labelMedium)
        if (isProcessing) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        MarkdownAccessoryToolbar(textFieldValue = field, onApplyFormat = { apply(it) })
        TextField(value = field, onValueChange = { apply(it) }, enabled = !isProcessing,
            visualTransformation = MarkdownVisualTransformation(), maxLines = 12,
            modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 360.dp),
            textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Content))
        Row {
            TextButton(onClick = { if (previous.isNotEmpty()) start = previous.removeAt(previous.lastIndex) },
                enabled = previous.isNotEmpty() && !isProcessing) { Text(stringResource(R.string.rich_text_editor_previous)) }
            TextButton(onClick = { previous.add(window.start); start = window.end },
                enabled = window.end < value.length && !isProcessing) { Text(stringResource(R.string.rich_text_editor_next)) }
        }
    }
}
