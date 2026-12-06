package com.hanan_bhatti.cobalt.ui.components.notes

import androidx.compose.ui.res.stringResource
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.notes.ContinuousNoteDocument
import com.hanan_bhatti.cobalt.notes.NoteBodyMetadata
import com.hanan_bhatti.cobalt.notes.NoteTextNavigator
import com.hanan_bhatti.cobalt.ui.components.common.ExpressiveAlertDialog
import com.hanan_bhatti.cobalt.ui.components.markdown.ContinuousMarkdownView
import com.hanan_bhatti.cobalt.ui.components.markdown.DiskMarkdownView
import kotlinx.coroutines.flow.first
import com.hanan_bhatti.cobalt.ui.viewmodel.CobaltViewModel
import com.hanan_bhatti.cobalt.core.performance.DevicePerformance
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import com.hanan_bhatti.cobalt.ui.components.common.LocalCobaltBlurSettings
import com.hanan_bhatti.cobalt.ui.components.common.cobaltHazeEffect
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import com.hanan_bhatti.cobalt.ui.components.common.rememberCobaltBlurEnabled
import com.hanan_bhatti.cobalt.ui.components.markdown.LazyMarkdownNote
import com.hanan_bhatti.cobalt.ui.theme.LocalCobaltTypography

/** One frameless native editor, with a viewport independent of the document's total height. */
@Composable
internal fun ContinuousNoteEditor(viewModel: CobaltViewModel, modifier: Modifier,
    header: @Composable () -> Unit, footer: @Composable () -> Unit, preview: Boolean = false,
    localHazeState: HazeState? = null, bodyBottomPadding: androidx.compose.ui.unit.Dp = 0.dp,
    toolbarBottomClearance: androidx.compose.ui.unit.Dp = 0.dp,
    editorBottomClearance: androidx.compose.ui.unit.Dp = toolbarBottomClearance,
    onMentionQueryChange: (com.hanan_bhatti.cobalt.notes.MentionQuery?) -> Unit = {}) {
    val state by viewModel.fileEditorState.collectAsState()
    val activeItem by viewModel.activeCaptureItem.collectAsState()
    val selectionController = LocalCobaltSelectionController.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val document = state.document
    var native by remember(state.id) { mutableStateOf<ContinuousMarkdownView?>(null) }
    var diskNative by remember(state.id) { mutableStateOf<DiskMarkdownView?>(null) }
    var tool by remember(state.id) { mutableStateOf<String?>(null) }
    var message by remember(state.id) { mutableStateOf<String?>(null) }
    var pasteProgress by remember(state.id) { mutableStateOf<Float?>(null) }
    var previewReady by remember(state.id, document, preview) { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val blurRadius by viewModel.blurRadius.collectAsState()
    val blurOpacity by viewModel.blurOpacity.collectAsState()
    val forceDisableBlur by viewModel.forceDisableBlur.collectAsState()
    val useBlur = com.hanan_bhatti.cobalt.ui.components.common.rememberCobaltBlurEnabled() && !forceDisableBlur
    val editorHazeState = remember { HazeState() }

    LaunchedEffect(message) {
        val msg = message ?: return@LaunchedEffect
        android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
        message = null
    }

    LaunchedEffect(state.id, state.generation?.hash, state.busy) {
        if (state.document == null && !state.busy && state.error == null) viewModel.enableContinuousEditor()
    }
    LaunchedEffect(preview, document, state.busy) {
        if (preview) onMentionQueryChange(null)
        if (preview && document != null && !previewReady && !state.busy) {
            document.freeze(true)
            viewModel.checkpointFileEditor()
            previewReady = !viewModel.fileEditorState.value.dirty
        } else if (!preview) document?.freeze(false)
    }

    Box(modifier = modifier.testTag("capture_continuous_editor")) {
        Column(modifier = Modifier.fillMaxSize()) {
            header()
            pasteProgress?.let { progress ->
                Row(Modifier.fillMaxWidth()) {
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.weight(1f).padding(top = 14.dp))
                    TextButton(onClick = { if (document?.disk != null) diskNative?.cancelPaste() else native?.cancelPaste() }) { Text(stringResource(R.string.common_cancel)) }
                }
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(bottom = bodyBottomPadding)
                    .then(if (useBlur && tool == "find") Modifier.hazeSource(state = editorHazeState) else Modifier)
            ) {
                if (document == null) {
                    Spacer(Modifier.fillMaxSize())
                } else if (preview && previewReady && state.generation != null) {
                    val ref = state.generation!!
                    LazyMarkdownNote(state.id!!, ref.hash, ref.bytes, 0, Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = editorBottomClearance),
                        onBlockChange = if (state.busy) null else { start, end, value, adopt ->
                            viewModel.replaceContinuousNoteRange(start, end, ref.hash, value)
                            val updated = viewModel.fileEditorState.first { !it.busy }
                            check(updated.error == null) { updated.error.orEmpty() }
                            val verified = requireNotNull(updated.generation)
                            check(verified.hash != ref.hash) { context.getString(R.string.note_editor_checkbox_preview_changed) }
                            adopt(verified.hash)
                        })
                } else if (document.disk != null) {
                    val typo = com.hanan_bhatti.cobalt.ui.theme.LocalCobaltTypography.current
                    val bottomObstructionPx = with(androidx.compose.ui.platform.LocalDensity.current) { editorBottomClearance.roundToPx() }
                    key(document) {
                        Box(Modifier.fillMaxSize().testTag("capture_content_input")) {
                            AndroidView(factory = { DiskMarkdownView(it).also { view -> diskNative = view } },
                                modifier = Modifier.fillMaxSize(),
                                onRelease = { view -> onMentionQueryChange(null); view.dispose(); if (diskNative === view) diskNative = null },
                                update = { view ->
                                    view.bottomObstructionPx = bottomObstructionPx
                                    view.applyCobaltTypography(typo, activeItem?.type == com.hanan_bhatti.cobalt.data.model.SavedItemType.CODE)
                                    val isCode = activeItem?.type == com.hanan_bhatti.cobalt.data.model.SavedItemType.CODE
                                    view.markdownListsEnabled = !isCode
                                    view.onMentionQueryChange = if (isCode) ({ onMentionQueryChange(null) }) else onMentionQueryChange
                                    view.message = { message = it }
                                    view.progress = { pasteProgress = it; viewModel.continuousEditorBusy(document, it != null) }
                                    view.tool = { tool = it }
                                    view.bind(document)
                                    view.useCobaltSelectionMenu(selectionController) { document.onFormat?.invoke(it) }
                                    view.setHostEditable(!state.busy && !preview && pasteProgress == null && !document.frozen)
                                    view.applyColors(colors.background.toArgb(), colors.onBackground.toArgb(), colors.primary.toArgb(),
                                        colors.onSurfaceVariant.toArgb(), colors.primary.copy(alpha = 0.22f).toArgb())
                                }
                            )
                        }
                    }
                } else {
                    val typo = com.hanan_bhatti.cobalt.ui.theme.LocalCobaltTypography.current
                    val isCode = activeItem?.type == com.hanan_bhatti.cobalt.data.model.SavedItemType.CODE
                    val bottomObstructionPx = with(androidx.compose.ui.platform.LocalDensity.current) { editorBottomClearance.roundToPx() }
                    key(document) {
                        Box(Modifier.fillMaxSize().testTag("capture_content_input")) {
                            AndroidView(
                                factory = { context -> ContinuousMarkdownView(context).also { native = it } },
                                modifier = Modifier.fillMaxSize(),
                            onRelease = { view -> onMentionQueryChange(null); view.dispose(); if (native === view) native = null },
                            update = { view ->
                                view.bottomObstructionPx = bottomObstructionPx
                                view.applyCobaltTypography(typo, isCode)
                                view.markdownListsEnabled = !isCode
                                view.onMentionQueryChange = if (isCode) ({ onMentionQueryChange(null) }) else onMentionQueryChange
                                view.message = { message = it }
                                view.pasteProgress = { pasteProgress = it; viewModel.continuousEditorBusy(document, it != null) }
                                view.onTool = { tool = it }
                                view.bind(document) { viewModel.continuousEditorChanged(document) }
                                view.useCobaltSelectionMenu(selectionController) { document.onFormat?.invoke(it) }
                                view.isEditable = !state.busy && !preview && pasteProgress == null && !document.frozen
                                view.applyColors(colors.background.toArgb(), colors.onBackground.toArgb(),
                                    colors.primary.toArgb(), colors.onSurfaceVariant.toArgb(), colors.primary.copy(alpha = 0.22f).toArgb())
                            }
                        )
                        }
                    }
                }
            }
            footer()
        }

        // Modern Floating Search & Replace Bar
        androidx.compose.animation.AnimatedVisibility(
            visible = tool == "find",
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .zIndex(10f)
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .padding(bottom = toolbarBottomClearance)
        ) {
            EditorFloatingSearchReplaceBar(
                hazeState = editorHazeState,
                useBlur = useBlur,
                blurRadius = blurRadius,
                blurOpacity = blurOpacity,
                onFind = { query, backwards ->
                    if (document?.disk != null) diskNative?.find(query, backwards)
                    else native?.find(query, backwards)
                },
                onReplace = { query, replacement, all ->
                    if (document?.disk != null) diskNative?.find(query, replacement = replacement, all = all)
                    else native?.find(query, replacement = replacement, all = all)
                },
                onQueryChange = { query ->
                    if (query.isBlank()) {
                        diskNative?.clearSearch()
                        native?.clearSearch()
                    } else {
                        diskNative?.highlightMatches(query)
                        native?.highlightMatches(query)
                    }
                },
                onClose = {
                    diskNative?.clearSearch()
                    native?.clearSearch()
                    tool = null
                }
            )
        }
    }
    state.error?.let { errorMessage ->
        val canRetry = document == null && state.generation != null && !state.busy
        ExpressiveAlertDialog(
            onDismissRequest = { if (!canRetry) viewModel.clearFileEditorError() else viewModel.cancelCapture(preserveDraft = true) },
            title = stringResource(R.string.continuous_note_editor_error_title),
            text = {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
            },
            confirmButtonText = if (canRetry) stringResource(R.string.continuous_note_editor_retry_editing) else stringResource(R.string.continuous_note_editor_ok),
            onConfirm = { if (canRetry) viewModel.enableContinuousEditor() else viewModel.clearFileEditorError() },
            dismissButtonText = if (canRetry) stringResource(R.string.common_cancel) else null,
            onDismiss = if (canRetry) { { viewModel.cancelCapture(preserveDraft = true) } } else null
        )
    }
    if (tool == "outline" && document != null) {
        val headings by produceState<List<NoteTextNavigator.Heading>?>(null, document, document.revision) {
            value = withContext(Dispatchers.Default) {
                val cancellation = kotlin.coroutines.coroutineContext
                if (document.disk != null) {
                    document.disk.openRecoveryUtf8().use { NoteTextNavigator.headings(it) { cancellation.ensureActive() } }
                } else {
                    val snapshot = document.snapshot()
                    try {
                        ContinuousNoteDocument.stream(snapshot).use { NoteTextNavigator.headings(it) { cancellation.ensureActive() } }
                    } finally {
                        snapshot.release()
                    }
                }
            }
        }
        NoteOutlineBottomSheet(
            outline = headings ?: emptyList(),
            onSelectHeading = { offset ->
                if (document.disk != null) {
                    diskNative?.jumpToCharacter(offset.toInt())
                } else {
                    native?.jumpToCharacter(offset.toInt())
                }
                tool = null
            },
            onDismissRequest = { tool = null }
        )
    }
}

@Composable
internal fun EditorFloatingSearchReplaceBar(
    hazeState: HazeState?,
    useBlur: Boolean = true,
    blurRadius: Int = 25,
    blurOpacity: Float = 0.55f,
    onFind: (String, Boolean) -> Unit,
    onReplace: (String, String, Boolean) -> Unit,
    onQueryChange: (String) -> Unit = {},
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }
    var replacement by remember { mutableStateOf("") }
    var showReplace by remember { mutableStateOf(false) }
    var validation by remember { mutableStateOf<String?>(null) }
    val focusRequester = remember { FocusRequester() }
    val replaceFocusRequester = remember { FocusRequester() }
    val isDark = com.hanan_bhatti.cobalt.ui.theme.LocalIsDarkTheme.current
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        withFrameNanos { }
        focusRequester.requestFocus()
    }
    LaunchedEffect(showReplace) {
        if (showReplace) {
            withFrameNanos { }
            replaceFocusRequester.requestFocus()
        }
    }

    LaunchedEffect(query) {
        if (query.isNotBlank()) kotlinx.coroutines.delay(120)
        onQueryChange(query)
    }

    val blurSettings = LocalCobaltBlurSettings.current
    val searchBarSurface = MaterialTheme.colorScheme.surface
    val containerModifier = if (useBlur && hazeState != null) {
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(searchBarSurface.copy(alpha = blurSettings.tintStrength.coerceAtLeast(0.4f)))
            .cobaltHazeEffect(
                hazeState = hazeState,
                surfaceColor = searchBarSurface,
                settings = blurSettings
            )
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.35f else 0.5f),
                RoundedCornerShape(26.dp)
            )
    } else {
        Modifier
            .fillMaxWidth()
            .background(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(26.dp)
            )
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.25f else 0.4f),
                RoundedCornerShape(26.dp)
            )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(12.dp, RoundedCornerShape(26.dp))
            .then(containerModifier)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Find Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_custom_search),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (query.isEmpty()) {
                        Text(
                            text = stringResource(R.string.continuous_note_editor_find_in_note),
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = {
                            if (it.length <= 256) {
                                query = it
                                validation = null
                            } else {
                                validation = context.getString(R.string.note_editor_search_limit, 256)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                            .testTag("editor_find_input"),
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Medium
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { if (query.isNotEmpty()) onFind(query, false) })
                    )
                }

                // Previous match (Up)
                IconButton(
                    onClick = { if (query.isNotEmpty()) onFind(query, true) },
                    enabled = query.isNotEmpty(),
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_custom_chevron_up),
                        contentDescription = stringResource(R.string.continuous_note_editor_a11y_previous_match),
                        tint = if (query.isNotEmpty()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                        modifier = Modifier.size(18.dp)
                    )
                }

                // Next match (Down)
                IconButton(
                    onClick = { if (query.isNotEmpty()) onFind(query, false) },
                    enabled = query.isNotEmpty(),
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_custom_chevron_down),
                        contentDescription = stringResource(R.string.continuous_note_editor_a11y_next_match),
                        tint = if (query.isNotEmpty()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                        modifier = Modifier.size(18.dp)
                    )
                }

                // Toggle Replace Row
                IconButton(
                    onClick = { showReplace = !showReplace },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_custom_sync),
                        contentDescription = stringResource(R.string.continuous_note_editor_a11y_toggle_replace),
                        tint = if (showReplace) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }

                // Close button
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_custom_close),
                        contentDescription = stringResource(R.string.continuous_note_editor_a11y_close_find_and_replace),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Replace Row (Expands when showReplace is true)
            AnimatedVisibility(
                visible = showReplace,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
                        thickness = 0.5.dp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_custom_edit),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 4.dp, vertical = 4.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (replacement.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.continuous_note_editor_replace_with),
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                )
                            }
                            BasicTextField(
                                value = replacement,
                                onValueChange = {
                                    if (it.length <= 4096) {
                                        replacement = it
                                        validation = null
                                    } else {
                                        validation = context.getString(R.string.note_editor_replacement_limit, 4096)
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(replaceFocusRequester)
                                    .testTag("editor_replace_input"),
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Medium
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary)
                            )
                        }

                        // Replace one button
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (query.isNotEmpty()) 0.8f else 0.3f),
                            modifier = Modifier
                                .height(32.dp)
                                .clickable(enabled = query.isNotEmpty()) {
                                    onReplace(query, replacement, false)
                                }
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.fillMaxHeight().padding(horizontal = 10.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.continuous_note_editor_replace),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (query.isNotEmpty()) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                )
                            }
                        }

                        // Replace all button
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = if (query.isNotEmpty()) 0.8f else 0.3f),
                            modifier = Modifier
                                .height(32.dp)
                                .clickable(enabled = query.isNotEmpty()) {
                                    onReplace(query, replacement, true)
                                }
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.fillMaxHeight().padding(horizontal = 10.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.continuous_note_editor_all),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (query.isNotEmpty()) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                )
                            }
                        }
                    }
                }
            }

            validation?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}
