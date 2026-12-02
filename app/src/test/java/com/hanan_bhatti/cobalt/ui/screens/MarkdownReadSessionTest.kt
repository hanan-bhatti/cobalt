package com.hanan_bhatti.cobalt.ui.screens

import com.hanan_bhatti.cobalt.notes.*
import java.io.ByteArrayInputStream
import java.io.InputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.async
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.withContext
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.commonmark.node.FencedCodeBlock
import org.commonmark.node.Node
import org.commonmark.node.StrongEmphasis
import org.commonmark.ext.gfm.tables.TableBlock
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.hanan_bhatti.cobalt.ui.components.markdown.MarkdownReadSession

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class MarkdownReadSessionTest {
    private class Store(var bytes: ByteArray) : NoteBodyStore {
        var beforeRead: ((Long) -> Unit)? = null
        var opens = 0
        var closed = 0
        var reads = 0
        val openedHashes = ArrayList<String>()
        override fun open(id: String, hash: String): InputStream = ByteArrayInputStream(bytes)
        override fun readRange(id: String, hash: String, offset: Long, count: Int): ByteArray =
            bytes.copyOfRange(offset.toInt(), minOf(bytes.size, offset.toInt() + count))
        override fun openRangeReader(id: String, hash: String): NoteRangeReader {
            opens++
            openedHashes.add(hash)
            return object : NoteRangeReader {
                override fun read(offset: Long, count: Int): ByteArray {
                    reads++; beforeRead?.invoke(offset); return readRange(id, hash, offset, count)
                }
                override fun close() { closed++ }
            }
        }
        override fun writeAtomic(id: String, input: InputStream, allowOversize: Boolean, progress: (Long) -> Unit): NoteBodyRef = error("Read only")
        override fun verify(id: String, hash: String, bytes: Long) = true
        override fun delete(id: String, hash: String) = Unit
        override fun size(id: String, hash: String): Long = bytes.size.toLong()
        override fun deleteAll(id: String) = Unit
    }
    @Test fun taskSaveRetainsBlocksAndOtherPreparedContentAndSwitchesFutureReads() = runBlocking {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val body = "# Tasks\n\n" + (1..100).joinToString("\n\n") { "- [ ] Task $it 😀" }
        val store = Store(body.toByteArray())
        val session = MarkdownReadSession(store, "note", "before", 128, 4)
        try {
            while (!session.finished) session.append(prepare = false)
            session.warm(0, session.blocks.lastIndex)
            val blocks = session.blocks.toList()
            val target = blocks[blocks.size / 2]
            val old = requireNotNull(session.cached(target))
            val untouched = requireNotNull(session.cached(blocks.first()))
            val updated = MarkdownTaskEdits.toggle(old.text, 0)
            assertTrue(MarkdownTaskEdits.isMarkerToggle(old.text, updated))
            val ready = session.replaceTask(target, updated)
            val beforeReads = store.opens
            val next = store.bytes.copyOf()
            updated.toByteArray().copyInto(next, target.start.toInt())
            store.bytes = next
            session.adoptTaskGeneration("after")
            assertEquals("after", session.generationHash)
            assertEquals(blocks, session.blocks.toList())
            assertSame(untouched, session.cached(blocks.first()))
            assertSame(ready, session.cached(target))
            // A later uncached read must use the new generation, not the old open reader.
            val range = target.copy(start = target.start + 1)
            session.prepare(range)
            assertEquals(beforeReads + 1, store.opens)
            assertEquals("after", store.openedHashes.last())
            session.replaceTask(target, old.text)
            assertEquals(old.text, session.cached(target)!!.text)
        } finally { session.close(); Dispatchers.resetMain() }
    }
    @Test fun onlySingleAsciiTaskMarkerChangesCanReuseTheReader() {
        assertTrue(MarkdownTaskEdits.isMarkerToggle("- [ ] 😀\r\n", "- [x] 😀\r\n"))
        assertTrue(MarkdownTaskEdits.isMarkerToggle("- [X] Done", "- [ ] Done"))
        assertFalse(MarkdownTaskEdits.isMarkerToggle("- [ ] A", "- [x] B"))
        assertFalse(MarkdownTaskEdits.isMarkerToggle("- [ ] A", "- [x] A\n"))
        assertFalse(MarkdownTaskEdits.isMarkerToggle("- [ ] A", "- [ ] A"))
    }
    @Test fun visiblePreparationDoesNotWaitForTheEntireSpeculativeRange() = runBlocking {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val store = Store((1..1000).joinToString("\n\n") { "**Paragraph $it** and some text" }.toByteArray())
        val session = MarkdownReadSession(store, "note", "hash", 128, 4)
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val offsets = java.util.Collections.synchronizedList(ArrayList<Long>())
        try {
            while (!session.finished) session.append(prepare = false)
            store.beforeRead = { offset ->
                offsets.add(offset)
                if (offsets.size == 1) { entered.countDown(); check(release.await(5, TimeUnit.SECONDS)) }
            }
            val warm = async(Dispatchers.Default) { session.warm(0, session.blocks.lastIndex - 1) }
            assertTrue(withContext(Dispatchers.IO) { entered.await(5, TimeUnit.SECONDS) })
            val target = session.blocks.last()
            // UNDISTPATCHED queues the visible request on the mutex before prefetch resumes.
            val visible = async(start = CoroutineStart.UNDISPATCHED) { session.prepare(target) }
            release.countDown()
            assertNotNull(visible.await().document)
            warm.await()
            assertEquals("Offscreen work monopolized the reader", 1, offsets.indexOf(target.start))
        } finally { release.countDown(); session.close(); Dispatchers.resetMain() }
    }
    private fun nodes(root: Node): List<Node> = buildList {
        val pending = ArrayDeque<Node>(); pending.add(root)
        while (pending.isNotEmpty()) {
            val node = pending.removeFirst(); add(node)
            var child = node.firstChild
            while (child != null) { pending.add(child); child = child.next }
        }
    }
    @Test fun exceedingTheLinkCapKeepsMarkdownFormattingAndUsesOneRangeHandle() = runBlocking {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val blockWithManyLinks = (1..350).joinToString(" ") { "[a](b)" }
        val body = "**Bold Header**\n\n$blockWithManyLinks"
        val store = Store(body.toByteArray())
        val session = MarkdownReadSession(store, "note", "hash", 65536, 100)
        try {
            while (!session.finished) session.append(prepare = false)
            session.warm(0, session.blocks.lastIndex)
            val last = session.cached(session.blocks.last())!!
            assertNotNull(last.document!!.node)
            assertFalse(last.document.decorateLinks)
            assertTrue(nodes(last.document.node!!).any { it is org.commonmark.node.Link })
            assertEquals(1, store.opens)
            assertTrue(session.estimatedCacheBytes <= NoteSizePolicy.MARKDOWN_CACHE_BYTES)
        } finally { session.close(); Dispatchers.resetMain() }
        assertEquals(1, store.closed)
    }
    @Test fun longFencesRemainCodeAndDoNotDowngradeToRawMarkdown() = runBlocking {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val body = "```kotlin\n" + "val item = **literal**\n".repeat(100) + "```"
        val store = Store(body.toByteArray())
        val session = MarkdownReadSession(store, "note", "hash", 128, 8)
        try {
            while (!session.finished) session.append(prepare = false)
            session.warm(0, session.blocks.lastIndex)
            for (block in session.blocks) {
                val prepared = session.cached(block)!!
                assertNotNull(prepared.document!!.node)
                assertTrue(nodes(prepared.document.node!!).any { it is FencedCodeBlock })
            }
            assertArrayEquals(store.bytes, session.blocks.flatMap { store.bytes.copyOfRange(it.start.toInt(), it.end.toInt()).toList() }.toByteArray())
        } finally { session.close(); Dispatchers.resetMain() }
    }
    @Test fun crAndCrLfFenceContinuationsPreserveEverySourceByte() = runBlocking {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        try {
            for (ending in listOf("\r", "\r\n", "\n")) {
                val body = "```text" + ending + ("a😀b" + ending).repeat(100) + "```"
                val store = Store(body.toByteArray())
                val session = MarkdownReadSession(store, "note", "hash", 128, 8)
                try {
                    while (!session.finished) session.append(prepare = false)
                    session.warm(0, session.blocks.lastIndex)
                    assertArrayEquals(store.bytes, session.blocks.flatMap {
                        store.bytes.copyOfRange(it.start.toInt(), it.end.toInt()).toList()
                    }.toByteArray())
                    assertTrue(session.blocks.all { block -> nodes(session.cached(block)!!.document!!.node!!).any { it is FencedCodeBlock } })
                } finally { session.close() }
            }
        } finally { Dispatchers.resetMain() }
    }
    @Test fun unicodeTableContinuationHeadersRemainTables() = runBlocking {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val body = "| 名称 | Value |\n| --- | --- |\n" + (1..350).joinToString("\n") { "| item$it | text |" }
        val store = Store(body.toByteArray())
        val session = MarkdownReadSession(store, "note", "hash", 256, 8)
        try {
            while (!session.finished) session.append(prepare = false)
            session.warm(0, session.blocks.lastIndex)
            val continuations = session.blocks.filter { it.tableHeader != null }
            assertTrue(continuations.isNotEmpty())
            for (block in continuations) {
                assertTrue(block.tableHeader!!.contains("名称"))
                assertTrue(nodes(session.cached(block)!!.document!!.node!!).any { it is TableBlock })
            }
        } finally { session.close(); Dispatchers.resetMain() }
    }
}
