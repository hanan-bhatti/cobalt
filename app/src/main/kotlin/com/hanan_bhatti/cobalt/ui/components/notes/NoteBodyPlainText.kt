package com.hanan_bhatti.cobalt.ui.components.notes

import com.hanan_bhatti.cobalt.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hanan_bhatti.cobalt.notes.LegacyNoteRecovery
import com.hanan_bhatti.cobalt.notes.RecoveryNote
import com.hanan_bhatti.cobalt.notes.NoteBodyMetadata
import com.hanan_bhatti.cobalt.notes.NoteSizePolicy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.collect
import androidx.compose.ui.text.AnnotatedString
import com.hanan_bhatti.cobalt.ui.components.markdown.SearchHighlight
import com.hanan_bhatti.cobalt.ui.components.markdown.withSearchHighlight
import kotlinx.coroutines.flow.distinctUntilChanged
import com.hanan_bhatti.cobalt.ui.components.common.ScrollAdapter
import com.hanan_bhatti.cobalt.ui.theme.LocalCobaltTypography

@Composable
internal fun NoteBodyPlainText(reader: LegacyNoteRecovery, note: RecoveryNote, modifier: Modifier, jumpByte: Long = 0,
    header: (@Composable () -> Unit)? = null,
    listState: androidx.compose.foundation.lazy.LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(0.dp), body: NoteBodyMetadata? = null,
    searchQuery: String? = null, activeMatchByte: Long? = null,
    isCode: Boolean = false,
    onScrollAdapter: ((com.hanan_bhatti.cobalt.ui.components.common.ScrollAdapter) -> Unit)? = null) {
    val fontScale = LocalDensity.current.fontScale
    val typo = com.hanan_bhatti.cobalt.ui.theme.LocalCobaltTypography.current
    val lineBaseDp = (typo.body.fontSize.value * typo.lineHeightMultiplier)
    var unavailable by remember(reader, note.id, note.byteLength, body?.contentHash) { mutableStateOf(false) }
    val metadata by produceState<NoteBodyMetadata?>(null, reader, note.id, note.byteLength, body?.contentHash) {
        try {
            val snapshot = body ?: reader.bodyMetadata(note.id)
            reader.prefetchDisplay(note, snapshot, 0)
            value = snapshot
        } catch (cancel: CancellationException) { throw cancel }
        catch (_: Exception) { unavailable = true }
    }
    Box(modifier) {
        // Stream text in bounded 16 KB chunks allowing natural full-width paragraph wrapping
        val chunkBytes = NoteSizePolicy.IO_CHUNK_BYTES
        val length = metadata?.byteLength ?: 0
        val count = if (length == 0L) 0 else (length - 1) / chunkBytes + 1
        val headerItems = if (header == null) 0 else 1
        val scrollAdapter = remember(reader, metadata, listState, length, chunkBytes, headerItems) {
            com.hanan_bhatti.cobalt.ui.components.notes.NoteScrollAdapter(listState, length,
                complete = { metadata != null },
                range = { item -> (item - headerItems).takeIf { it >= 0 && it.toLong() < count }?.let {
                    com.hanan_bhatti.cobalt.ui.components.notes.NoteByteRange(it.toLong() * chunkBytes, minOf(length, (it + 1L) * chunkBytes))
                } },
                prepare = { byte ->
                    metadata?.let { reader.prefetchDisplay(note, it, byte) }
                    (byte / chunkBytes).coerceAtMost((count - 1).coerceAtLeast(0)).toInt() + headerItems
                }, onFailure = { unavailable = true })
        }
        SideEffect { onScrollAdapter?.invoke(scrollAdapter) }
        LaunchedEffect(reader, metadata, chunkBytes, listState) {
            val snapshot = metadata ?: return@LaunchedEffect
            snapshotFlow { listState.firstVisibleItemIndex }.distinctUntilChanged().collect { index ->
                try { reader.prefetchDisplay(note, snapshot, (index - if (header == null) 0 else 1).coerceAtLeast(0).toLong() * chunkBytes) }
                catch (cancel: CancellationException) { throw cancel }
                catch (_: Exception) { /* A visible row reports a failed read; prefetch does not replace note text. */ }
            }
        }
        LaunchedEffect(jumpByte, chunkBytes, count) {
            if (jumpByte > 0 && count in 1..Int.MAX_VALUE.toLong()) {
                metadata?.let { reader.prefetchDisplay(note, it, jumpByte) }
                listState.scrollToItem((jumpByte / chunkBytes).coerceIn(0, count - 1).toInt() + if (header == null) 0 else 1)
            }
        }
        if (count > Int.MAX_VALUE) {
            Text(stringResource(R.string.note_body_plain_text_this_note_is_too_large_for_recovery_display_use_export))
        } else LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = contentPadding) {
            if (header != null) item { header(); Spacer(Modifier.height(28.dp)) }
            if (metadata == null && !unavailable) item { NoteBodySkeleton() }
            if (unavailable) item { Text(stringResource(R.string.note_body_plain_text_this_note_could_not_be_read_its_saved_record_is_retaine)) }
            val snapshot = metadata
            if (snapshot != null) items(count.toInt(), key = { it }, contentType = { "plain_note_chunk" }) { index ->
                val chunk by produceState(reader.cachedChunk(note, index, chunkBytes, snapshot), reader, snapshot, index, chunkBytes) {
                    if (value == null) try { value = reader.displayChunk(note, index, chunkBytes, snapshot) }
                    catch (cancel: CancellationException) { throw cancel }
                    catch (_: Exception) { value = "[This part could not be read. The original note is unchanged.]" }
                }
                val text = chunk
                val isChunkActive = activeMatchByte != null && (index.toLong() * chunkBytes <= activeMatchByte && activeMatchByte < (index + 1).toLong() * chunkBytes)
                if (text == null) NoteBodySkeleton(lines = 1)
                else SelectionContainer {
                    val highlight = if (!searchQuery.isNullOrBlank()) SearchHighlight(
                        query = searchQuery,
                        isActive = isChunkActive,
                        activeMatchOffset = activeMatchByte,
                        blockStart = index.toLong() * chunkBytes
                    ) else null
                    val primary = MaterialTheme.colorScheme.primary
                    val isDark = com.hanan_bhatti.cobalt.ui.theme.LocalIsDarkTheme.current
                    val baseText = remember(text, isCode, isDark) {
                        if (isCode) {
                            com.hanan_bhatti.cobalt.ui.components.markdown.CodeHighlighter.highlight(text, isDark)
                        } else {
                            AnnotatedString(text)
                        }
                    }
                    val displayText = if (highlight != null) {
                        baseText.withSearchHighlight(highlight, primary)
                    } else {
                        baseText
                    }
                    val baseStyle = if (isCode) typo.codeBlock else typo.body
                    val bodyContent: @Composable () -> Unit = {
                        Text(
                            text = displayText,
                            modifier = Modifier.fillMaxWidth(),
                            style = baseStyle.copy(
                                lineHeight = (baseStyle.fontSize.value * typo.lineHeightMultiplier).sp,
                                textDirection = if (isCode) androidx.compose.ui.text.style.TextDirection.Ltr else baseStyle.textDirection
                            ),
                            color = if (isCode) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onBackground
                        )
                    }
                    if (isCode) {
                        androidx.compose.material3.Surface(
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(modifier = Modifier.padding(14.dp)) {
                                bodyContent()
                            }
                        }
                    } else {
                        bodyContent()
                    }
                }
            }
        }
    }
}
