package com.example.ui.screens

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
import com.example.R
import com.example.notes.ContinuousNoteDocument
import com.example.notes.LegacyNoteRecovery
import com.example.notes.NoteBodyMetadata
import com.example.notes.NoteExport
import com.example.notes.NoteTextNavigator
import com.example.notes.PrivateMarkdownStore
import com.example.notes.RecoveryNote
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.example.ui.components.LocalCobaltSelectionController
import com.example.ui.components.useCobaltSelectionMenu
import com.example.ui.components.ContinuousMarkdownView
import com.example.ui.components.DiskMarkdownView
import com.example.ui.components.applyCobaltTypography
import kotlinx.coroutines.flow.first
import com.example.ui.components.NoteBodySkeleton
import com.example.ui.components.NoteOutlineBottomSheet
import com.example.ui.viewmodel.CobaltViewModel
import com.example.utils.DevicePerformance
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch

/** One frameless native editor, with a viewport independent of the document's total height. */
@Composable
internal fun ContinuousNoteEditor(viewModel: CobaltViewModel, modifier: Modifier,
    header: @Composable () -> Unit, footer: @Composable () -> Unit, preview: Boolean = false,
    localHazeState: HazeState? = null, bodyBottomPadding: androidx.compose.ui.unit.Dp = 0.dp) {
    val state by viewModel.fileEditorState.collectAsState()
    val activeItem by viewModel.activeCaptureItem.collectAsState()
    val selectionController = LocalCobaltSelectionController.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val recovery = remember(context) { LegacyNoteRecovery(context) }
    var plain by remember(state.id) { mutableStateOf(false) }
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
    val useBlur = DevicePerformance.isDeviceCapableOfBlur(context) && !forceDisableBlur
    val editorHazeState = remember { HazeState() }
    var exportingId by remember(state.id) { mutableStateOf<String?>(null) }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/markdown")) { uri ->
        val item = activeItem
        val ref = state.generation
        val requested = exportingId
        exportingId = null
        if (uri != null && item != null && ref != null && item.id == state.id && item.id == requested) {
            // Retain the COW snapshot before the editor can close while IO is dispatched.
            val disk = state.document?.disk
            val exportSnapshot = try { if (disk == null) state.document?.snapshot() else null }
            catch (_: OutOfMemoryError) { message = context.getString(R.string.note_editor_export_memory); null }
            catch (_: Exception) { message = context.getString(R.string.note_editor_export_editor_changed); null }
            val requiresSnapshot = state.document != null && disk == null
            if (!requiresSnapshot || exportSnapshot != null) {
                val exportJob = scope.launch {
                    try {
                        withContext(Dispatchers.IO) {
                            val cancellation = kotlin.coroutines.coroutineContext
                            context.contentResolver.openOutputStream(uri, "wt")?.use { output ->
                                if (disk != null) {
                                    disk.openRecoveryUtf8().use { input -> NoteExport.writeDraft(item, input, output) { cancellation.ensureActive() } }
                                } else if (exportSnapshot != null) {
                                    ContinuousNoteDocument.stream(exportSnapshot).use { input ->
                                        NoteExport.writeDraft(item, input, output) { cancellation.ensureActive() }
                                    }
                                } else NoteExport.write(item.copy(contentHash = ref.hash, byteLength = ref.bytes,
                                    bodyLocation = "FILE", content = "", bodyLoaded = false),
                                    PrivateMarkdownStore(context), output) { cancellation.ensureActive() }
                            } ?: error("Destination unavailable")
                        }
                        message = context.getString(R.string.storage_unattached_markdown_exported)
                    } catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
                    catch (_: Exception) { message = context.getString(R.string.note_editor_export_incomplete) }
                }
                exportJob.invokeOnCompletion { exportSnapshot?.release() }
            }
        } else if (uri != null) message = context.getString(R.string.note_editor_export_note_changed)
    }
    fun beginExport(name: String) { exportingId = state.id; export.launch(name) }

    LaunchedEffect(state.id, state.generation?.hash, state.busy) {
        if (state.document == null && !state.busy && state.error == null) viewModel.enableContinuousEditor()
    }
    LaunchedEffect(preview, document, state.busy) {
        if (preview && document != null && !previewReady && !state.busy) {
            document.freeze(true)
            viewModel.checkpointFileEditor()
            previewReady = !viewModel.fileEditorState.value.dirty
        } else if (!preview) document?.freeze(false)
    }

    Box(modifier = modifier.testTag("capture_continuous_editor")) {
        Column(modifier = Modifier.fillMaxSize()) {
            header()
            state.error?.let {
                Text(it, color = colors.error, style = MaterialTheme.typography.bodySmall)
                if (document != null) TextButton(onClick = {
                    beginExport("${activeItem?.title.orEmpty().take(80).ifBlank { "Note" }}-unsaved.md")
                }) { Text(stringResource(R.string.continuous_note_editor_export_unsaved_edits)) }
            }
            message?.let { Text(it, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall) }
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
                    .hazeSource(state = editorHazeState)
            ) {
                val body = state.generation
                if (document == null && plain && body != null) {
                    NoteBodyPlainText(recovery, RecoveryNote(state.id!!, activeItem?.title.orEmpty(), body.bytes), Modifier.fillMaxSize(),
                        body = NoteBodyMetadata(state.id!!, "FILE", body.hash, body.bytes, body.preview, 1, 0))
                } else if (document == null) {
                    if (state.error == null) NoteBodySkeleton()
                    else if (state.generation != null && !state.busy) {
                        Column {
                            Row {
                                TextButton(onClick = { plain = true }) { Text(stringResource(R.string.continuous_note_editor_read_plain_text)) }
                                TextButton(onClick = { beginExport("${activeItem?.title.orEmpty().take(80).ifBlank { "Note" }}.md") }) { Text(stringResource(R.string.continuous_note_editor_export)) }
                            }
                            TextButton(onClick = viewModel::enableContinuousEditor) { Text(stringResource(R.string.continuous_note_editor_retry_editing)) }
                        }
                    } else Text(stringResource(R.string.continuous_note_editor_the_saved_note_is_retained_reopen_it_or_use_note_recove), style = MaterialTheme.typography.bodyMedium)
                } else if (preview && previewReady && state.generation != null) {
                    val ref = state.generation!!
                    LazyMarkdownNote(state.id!!, ref.hash, ref.bytes, 0, Modifier.fillMaxSize(),
                        onBlockChange = if (state.busy) null else { start, end, value, adopt ->
                            viewModel.replaceContinuousNoteRange(start, end, ref.hash, value)
                            val updated = viewModel.fileEditorState.first { !it.busy }
                            check(updated.error == null) { updated.error.orEmpty() }
                            val verified = requireNotNull(updated.generation)
                            check(verified.hash != ref.hash) { context.getString(R.string.note_editor_checkbox_preview_changed) }
                            adopt(verified.hash)
                        })
                } else if (document.disk != null) {
                    val typo = com.example.ui.theme.LocalCobaltTypography.current
                    key(document) {
                        AndroidView(factory = { DiskMarkdownView(it).also { view -> diskNative = view } },
                            modifier = Modifier.fillMaxSize().testTag("capture_content_input"),
                            onRelease = { view -> view.dispose(); if (diskNative === view) diskNative = null },
                            update = { view ->
                                view.applyCobaltTypography(typo, activeItem?.type == com.example.data.model.SavedItemType.CODE)
                                view.markdownListsEnabled = activeItem?.type != com.example.data.model.SavedItemType.CODE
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
                } else {
                    val typo = com.example.ui.theme.LocalCobaltTypography.current
                    val isCode = activeItem?.type == com.example.data.model.SavedItemType.CODE
                    key(document) {
                        AndroidView(
                            factory = { context -> ContinuousMarkdownView(context).also { native = it } },
                            modifier = Modifier.fillMaxSize().testTag("capture_content_input"),
                            onRelease = { view -> view.dispose(); if (native === view) native = null },
                            update = { view ->
                                view.applyCobaltTypography(typo, isCode)
                                view.markdownListsEnabled = !isCode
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
                // Capture's Scaffold already reserves the keyboard and accessory bar.
                .padding(horizontal = 16.dp, vertical = 8.dp)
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
    val isDark = com.example.ui.theme.LocalIsDarkTheme.current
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

    val containerModifier = if (useBlur && hazeState != null) {
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = blurOpacity.coerceAtLeast(0.4f)))
            .hazeEffect(
                state = hazeState,
                style = HazeStyle(
                    backgroundColor = MaterialTheme.colorScheme.surface,
                    tint = HazeTint(MaterialTheme.colorScheme.surface.copy(alpha = blurOpacity)),
                    blurRadius = blurRadius.dp,
                    noiseFactor = 0.02f
                )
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
                            fontSize = 14.sp,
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
                        textStyle = TextStyle(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 14.sp,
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
                                    fontSize = 14.sp,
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
                                textStyle = TextStyle(
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontSize = 14.sp,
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
                                    fontSize = 12.sp,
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
                                    fontSize = 12.sp,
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
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 11.sp
                )
            }
        }
    }
}
