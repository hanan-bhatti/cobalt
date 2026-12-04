package com.hanan_bhatti.cobalt.ui.components.markdown

import com.hanan_bhatti.cobalt.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hanan_bhatti.cobalt.notes.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.hanan_bhatti.cobalt.ui.components.common.ScrollAdapter
import com.hanan_bhatti.cobalt.ui.components.notes.NoteByteRange
import com.hanan_bhatti.cobalt.ui.components.notes.NoteScrollAdapter
import com.hanan_bhatti.cobalt.ui.theme.LocalCobaltTypography

internal data class PreparedNoteBlock(val text: String, val document: SafeMarkdownDocument?)

/** One serialized reader, bounded IO batches and parsed-block LRU; never a job per link. */
internal class MarkdownReadSession(private val store: NoteBodyStore, private val id: String,
    hash: String, private val byteLimit: Int, private val lineLimit: Int) {
    var generationHash: String = hash
        private set
    val blocks = mutableStateListOf<MarkdownBlocks.Block>()
    var finished by mutableStateOf(false)
        private set
    var cacheVersion by mutableIntStateOf(0)
        private set
    private val scanMutex = Mutex()
    private val ioMutex = Mutex()
    private var cursor: MarkdownBlocks.Cursor? = null
    private var reader: NoteRangeReader? = null
    private var pending: MarkdownBlocks.Block? = null
    @Volatile private var closed = false
    private var cacheBytes = 0L
    private data class Cached(val value: PreparedNoteBlock, val bytes: Long)
    private val cache = LinkedHashMap<Long, Cached>(256, 0.75f, true)
    private val documents = object : LinkedHashMap<String, SafeMarkdownDocument>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, SafeMarkdownDocument>?) = size > 64
    }
    val estimatedCacheBytes: Long get() = synchronized(cache) { cacheBytes }
    fun cached(block: MarkdownBlocks.Block): PreparedNoteBlock? = synchronized(cache) { cache[block.start]?.value }
    private fun parsed(block: MarkdownBlocks.Block, text: String): PreparedNoteBlock {
        val source = block.renderSource(text)
        val document = synchronized(documents) { documents[source] }
            ?: parseSafeMarkdown(source).also { parsedDoc -> synchronized(documents) { documents[source] = parsedDoc } }
        val decorate = document.links <= NoteSizePolicy.DECORATED_LINK_LIMIT
        val value = PreparedNoteBlock(text, document.copy(decorateLinks = decorate))
        val cost = 128L + text.length * 2L + source.length * 2L + document.nodeCount * 96L
        synchronized(cache) {
            cache.remove(block.start)?.let { cacheBytes -= it.bytes }
            cache[block.start] = Cached(value, cost); cacheBytes += cost
            while (cache.size > 1 && (cacheBytes > NoteSizePolicy.MARKDOWN_CACHE_BYTES || cache.size > NoteSizePolicy.MARKDOWN_CACHE_BLOCKS)) {
                val oldest = cache.entries.iterator().next()
                cacheBytes -= oldest.value.bytes; cache.remove(oldest.key)
            }
        }
        return value
    }
    private suspend fun range(start: Long, count: Int): ByteArray = ioMutex.withLock {
        check(!closed)
        withContext(Dispatchers.IO) {
            val input = reader ?: store.openRangeReader(id, generationHash).also { reader = it }
            input.read(start, count)
        }
    }
    private suspend fun prepareBatch(batch: List<MarkdownBlocks.Block>) {
        var index = 0
        while (index < batch.size) {
            currentCoroutineContext().ensureActive()
            val first = index
            while (index + 1 < batch.size && batch[index + 1].end - batch[first].start <= NoteSizePolicy.IO_CHUNK_BYTES) index++
            val selected = batch.subList(first, index + 1)
            val start = selected.first().start
            val bytes = range(start, (selected.last().end - start).toInt())
            withContext(Dispatchers.Default) {
                for (block in selected) {
                    currentCoroutineContext().ensureActive()
                    parsed(block, String(bytes, (block.start - start).toInt(), (block.end - block.start).toInt(), Charsets.UTF_8))
                }
            }
            withContext(Dispatchers.Main.immediate) { cacheVersion++ }
            index++
        }
    }
    /** Synchronously primes the very first viewport (~8 KB) so opening a note renders immediately on frame 0. */
    fun primeInitialViewport() {
        if (blocks.isNotEmpty() || finished || closed) return
        runCatching {
            val source = cursor ?: MarkdownBlocks.Cursor(store.open(id, generationHash), byteLimit, lineLimit).also { cursor = it }
            var eof = false
            val batch = buildList<MarkdownBlocks.Block> {
                var visited = 0
                while (visited++ < 32) {
                    val next = pending?.also { pending = null } ?: source.next()
                    if (next == null) { eof = true; break }
                    if (isNotEmpty() && next.end - first().start > 8_192) { pending = next; break }
                    if (next.visible) add(next)
                }
            }
            if (batch.isNotEmpty()) {
                val input = reader ?: store.openRangeReader(id, generationHash).also { reader = it }
                val start = batch.first().start
                val bytes = input.read(start, (batch.last().end - start).toInt())
                for (block in batch) {
                    parsed(block, String(bytes, (block.start - start).toInt(), (block.end - block.start).toInt(), Charsets.UTF_8))
                }
                cacheVersion++
            }
            blocks.addAll(batch)
            finished = eof
        }
    }
    suspend fun append(prepare: Boolean = true) = scanMutex.withLock {
        if (finished || closed) return@withLock
        // Publish every consumed range. Cancellation is observed between bounded scanner batches.
        withContext(NonCancellable) {
            var eof = false
            val batch = withContext(Dispatchers.IO) {
                val source = cursor ?: MarkdownBlocks.Cursor(store.open(id, generationHash), byteLimit, lineLimit).also { cursor = it }
                val blockLimit = if (prepare) 128 else 512
                val spanLimit = if (prepare) NoteSizePolicy.IO_CHUNK_BYTES else 256 * 1024
                buildList<MarkdownBlocks.Block> {
                    var visited = 0
                    while (visited++ < blockLimit) {
                        val next = pending?.also { pending = null } ?: source.next()
                        if (next == null) { eof = true; break }
                        if (isNotEmpty() && next.end - first().start > spanLimit) { pending = next; break }
                        if (next.visible) add(next)
                    }
                }
            }
            try { if (prepare && batch.isNotEmpty()) prepareBatch(batch) }
            finally {
                withContext(Dispatchers.Main.immediate) { blocks.addAll(batch); finished = eof }
            }
        }
    }
    suspend fun scanToByte(targetByte: Long) = scanMutex.withLock {
        if (finished || closed) return@withLock
        if ((blocks.lastOrNull()?.end ?: 0L) > targetByte) return@withLock
        withContext(NonCancellable) {
            var eof = false
            val collected = ArrayList<MarkdownBlocks.Block>(512)
            withContext(Dispatchers.IO) {
                val source = cursor ?: MarkdownBlocks.Cursor(store.open(id, generationHash), byteLimit, lineLimit).also { cursor = it }
                while (true) {
                    val next = pending?.also { pending = null } ?: source.next()
                    if (next == null) { eof = true; break }
                    if (next.visible) collected.add(next)
                    if (next.end > targetByte) break
                }
            }
            withContext(Dispatchers.Main.immediate) {
                if (collected.isNotEmpty()) blocks.addAll(collected)
                if (eof) finished = true
            }
        }
    }
    suspend fun warm(first: Int, last: Int, yieldBetweenBatches: Boolean = false) {
        val requested = scanMutex.withLock {
            if (closed || blocks.isEmpty() || last < first || last < 0 || first > blocks.lastIndex) return
            blocks.subList(first.coerceAtLeast(0), last.coerceAtMost(blocks.lastIndex) + 1).toList()
        }
        val batches = if (yieldBetweenBatches) requested.chunked(16) else listOf(requested)
        for (batch in batches) {
            currentCoroutineContext().ensureActive()
            val uncached = batch.filter { cached(it) == null }
            if (uncached.isNotEmpty()) prepareBatch(uncached)
            if (yieldBetweenBatches) yield()
        }
    }
    suspend fun warmVisible(first: Int, last: Int) {
        warm(first, last, yieldBetweenBatches = false)
        warm(last + 1, last + NoteSizePolicy.MARKDOWN_PREFETCH_BLOCKS, yieldBetweenBatches = true)
        warm(first - 64, first - 1, yieldBetweenBatches = true)
    }
    suspend fun prepare(block: MarkdownBlocks.Block): PreparedNoteBlock {
        cached(block)?.let { return it }
        check(!closed)
        val text = range(block.start, (block.end - block.start).toInt()).toString(Charsets.UTF_8)
        return withContext(Dispatchers.Default) { parsed(block, text).also { withContext(Dispatchers.Main.immediate) { cacheVersion++ } } }
    }
    suspend fun replaceTask(block: MarkdownBlocks.Block, text: String): PreparedNoteBlock =
        withContext(Dispatchers.Default) { parsed(block, text) }
    /** Task markers have identical byte lengths and cannot change block boundaries. */
    suspend fun adoptTaskGeneration(hash: String) = ioMutex.withLock {
        withContext(Dispatchers.IO) { reader?.close(); reader = null }
        generationHash = hash
    }
    suspend fun close() {
        closed = true
        scanMutex.withLock {
            ioMutex.withLock {
                withContext(Dispatchers.IO) { try { cursor?.close() } finally { reader?.close() } }
            }
        }
        synchronized(cache) { cache.clear(); cacheBytes = 0 }
        synchronized(documents) { documents.clear() }
    }
}

/** First content is prepared from a small prefix; indexing and parsing advance with the viewport. */
@Composable
fun LazyMarkdownNote(id: String, hash: String, bytes: Long, jumpByte: Long, modifier: Modifier,
    onBlockChange: (suspend (Long, Long, String, suspend (String) -> Unit) -> Unit)? = null,
    header: (@Composable () -> Unit)? = null,
    footer: (@Composable () -> Unit)? = null,
    searchQuery: String? = null,
    activeMatchByte: Long? = null,
    state: androidx.compose.foundation.lazy.LazyListState = androidx.compose.foundation.lazy.rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    onScrollAdapter: ((com.hanan_bhatti.cobalt.ui.components.common.ScrollAdapter) -> Unit)? = null) {
    val context = LocalContext.current
    val store = remember { PrivateMarkdownStore(context) }
    val edits = rememberCoroutineScope()
    var taskSaving by remember(id) { mutableStateOf(false) }
    val fontScale = LocalDensity.current.fontScale
    val typo = com.hanan_bhatti.cobalt.ui.theme.LocalCobaltTypography.current
    val typographyKey = remember(typo.prefs) {
        "${typo.prefs.fontSize}_${typo.prefs.lineHeight}_${typo.prefs.fontWeight}_${typo.prefs.textFont.key}"
    }
    BoxWithConstraints(modifier) {
        val lineBaseDp = (typo.body.fontSize.value * typo.lineHeightMultiplier)
        val lineLimit = ((maxHeight.value / (lineBaseDp * fontScale)) * 2).toInt().coerceIn(16, 64)
        val columns = (maxWidth.value / (typo.body.fontSize.value * fontScale)).toInt().coerceAtLeast(1)
        val byteLimit = (columns * lineLimit * 3).coerceIn(1024, 8192)
        val retained = remember(id, bytes, byteLimit, lineLimit, typographyKey) { arrayOfNulls<MarkdownReadSession>(1) }
        val session = remember(id, hash, bytes, byteLimit, lineLimit, typographyKey, taskSaving) {
            retained[0]?.takeIf { it.generationHash == hash || taskSaving }
                ?: MarkdownReadSession(store, id, hash, byteLimit, lineLimit).also {
                    if (jumpByte == 0L) it.primeInitialViewport()
                    retained[0] = it
                }
        }
        var failure by remember(session) { mutableStateOf(false) }
        var jumping by remember(session) { mutableStateOf(false) }
        val headerItems = if (header == null) 0 else 1
        val scrollAdapter = remember(session, state, bytes, headerItems) {
            com.hanan_bhatti.cobalt.ui.components.notes.NoteScrollAdapter(state, bytes,
                complete = { session.finished },
                range = { item -> session.blocks.getOrNull(item - headerItems)?.let {
                    com.hanan_bhatti.cobalt.ui.components.notes.NoteByteRange(it.start, it.end)
                } },
                prepare = { byte ->
                    session.scanToByte(byte)
                    val found = session.blocks.binarySearch { block -> when {
                        block.end <= byte -> -1
                        block.start > byte -> 1
                        else -> 0
                    } }
                    val target = (if (found >= 0) found else -found - 1).coerceIn(0, session.blocks.lastIndex.coerceAtLeast(0))
                    session.warm(target, target + 8)
                    target + headerItems
                }, onFailure = { failure = true })
        }
        SideEffect { onScrollAdapter?.invoke(scrollAdapter) }
        LaunchedEffect(session) {
            try {
                session.append()
                while (!session.finished) { ensureActive(); session.append(prepare = false); yield() }
                awaitCancellation()
            }
            catch (cancel: CancellationException) { throw cancel }
            catch (_: Exception) { failure = true }
            finally { withContext(NonCancellable) { runCatching { session.close() } } }
        }
        LaunchedEffect(session, state) {
            snapshotFlow {
                val first = state.firstVisibleItemIndex
                val last = state.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                // Index growth beyond the warm range must not cancel a useful prefetch repeatedly.
                if (jumping || failure) null else
                    Triple(first, last, minOf(session.blocks.size, last + NoteSizePolicy.MARKDOWN_PREFETCH_BLOCKS + 1))
            }.distinctUntilChanged().collectLatest { visible ->
                val (first, last, count) = visible ?: return@collectLatest
                if (count == 0) return@collectLatest
                try {
                    session.warmVisible((first - headerItems).coerceAtLeast(0),
                        (last - headerItems).coerceAtMost(count - 1))
                } catch (cancel: CancellationException) { throw cancel }
                catch (_: Exception) { failure = true }
            }
        }
        LaunchedEffect(session, jumpByte) {
            if (jumpByte <= 0) return@LaunchedEffect
            jumping = true
            try {
                // A distant jump indexes offsets only; it does not parse skipped content.
                while (!session.finished && (session.blocks.lastOrNull()?.end ?: 0) <= jumpByte) session.append(prepare = false)
                val index = session.blocks.binarySearch { block -> when {
                    block.end <= jumpByte -> -1
                    block.start > jumpByte -> 1
                    else -> 0
                } }
                if (session.blocks.isNotEmpty()) {
                    val target = (if (index >= 0) index else -index - 1).coerceIn(0, session.blocks.lastIndex)
                    session.warm(target, (target + 8).coerceAtMost(session.blocks.lastIndex))
                    state.scrollToItem(target + headerItems)
                }
            } catch (cancel: CancellationException) { throw cancel }
            catch (_: Exception) { failure = true }
            finally { jumping = false }
        }
        LazyColumn(Modifier.fillMaxSize(), state = state, contentPadding = contentPadding) {
            if (header != null) item(key = "note_header") { header(); Spacer(Modifier.height(28.dp)) }
            items(session.blocks.size, key = { session.blocks[it].start }, contentType = { "note_block" }) { index ->
                val block = session.blocks[index]
                val isBlockActive = activeMatchByte != null && (activeMatchByte in block.start until block.end || (block.start == block.end && activeMatchByte == block.start))
                var ready by remember(session, block.start) { mutableStateOf(session.cached(block)) }
                if (ready == null) {
                    // Only observe cacheVersion while this block isn't decoded yet so prepared items never recompose.
                    val _tick = session.cacheVersion
                    session.cached(block)?.let { ready = it }
                }
                LaunchedEffect(session, block.start) {
                    if (ready == null) try { ready = session.prepare(block) }
                    catch (cancel: CancellationException) { throw cancel }
                    catch (_: Exception) { ready = PreparedNoteBlock(context.getString(com.hanan_bhatti.cobalt.R.string.note_block_read_failed), null) }
                }
                val loaded = ready
                val blockModifier = Modifier
                    .fillMaxWidth()
                    .padding(top = if (index > 0 && !block.codeContinuesBefore && session.blocks[index - 1].markdown) 6.dp else 0.dp)

                Box(modifier = blockModifier) {
                    if (loaded == null) {
                        val wraps = ((block.end - block.start + columns - 1) / columns).toInt()
                        val lines = maxOf(block.lines, wraps).coerceIn(1, lineLimit * 2)
                        Spacer(Modifier.fillMaxWidth().height((lines * lineBaseDp * fontScale).dp))
                    }
                    else if (loaded.document != null) MarkdownText(
                        markdown = loaded.text,
                        prepared = loaded.document,
                        onMarkdownChange = onBlockChange?.let { change -> { updated ->
                            if (!taskSaving && MarkdownTaskEdits.isMarkerToggle(loaded.text, updated)) {
                                taskSaving = true
                                edits.launch {
                                    try {
                                        ready = session.replaceTask(block, updated)
                                        change(block.start, block.end, updated) { next -> session.adoptTaskGeneration(next) }
                                    } catch (cancel: CancellationException) { throw cancel }
                                    catch (_: Exception) { ready = session.replaceTask(block, loaded.text) }
                                    finally { taskSaving = false }
                                }
                            }
                        } },
                        highlightQuery = searchQuery,
                        isHighlightActive = isBlockActive,
                        activeMatchOffset = activeMatchByte,
                        blockStart = block.start,
                        codeContinuesBefore = block.codeContinuesBefore,
                        codeContinuesAfter = block.codeContinuesAfter
                    )
                    else SelectionContainer {
                        val highlight = if (!searchQuery.isNullOrBlank()) SearchHighlight(
                            query = searchQuery,
                            isActive = isBlockActive,
                            activeMatchOffset = activeMatchByte,
                            blockStart = block.start
                        ) else null
                        val primary = MaterialTheme.colorScheme.primary
                        Text(
                            text = AnnotatedString(loaded.text).withSearchHighlight(highlight, primary),
                            style = typo.body
                        )
                    }
                }
            }
            if (session.finished && session.blocks.isEmpty() && !failure) item(key = "note_empty") {
                Text(stringResource(R.string.lazy_markdown_note_this_note_has_no_text), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (!session.finished && !failure) item(key = "note_loading") {
                Spacer(Modifier.fillMaxWidth().height(maxHeight))
            }
            if (failure) item(key = "note_error") { Text(stringResource(R.string.lazy_markdown_note_this_note_could_not_be_rendered_use_plain_text_or_expor)) }
            if (footer != null && session.finished) item(key = "note_footer") {
                Spacer(Modifier.height(16.dp))
                footer()
            }
        }
    }
}
