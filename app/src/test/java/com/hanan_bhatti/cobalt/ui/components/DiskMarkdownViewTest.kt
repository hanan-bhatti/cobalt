package com.hanan_bhatti.cobalt.ui.components

import android.app.Activity
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.inputmethod.EditorInfo
import com.hanan_bhatti.cobalt.notes.*
import io.github.rosemoe.sora.text.Content
import java.io.File
import java.nio.file.Files
import java.time.Duration
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import com.hanan_bhatti.cobalt.ui.components.markdown.DiskMarkdownView

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class DiskMarkdownViewTest {
    private class Fixture(val body: String) : AutoCloseable {
        val activity = Robolectric.buildActivity(Activity::class.java).setup()
        val directory = Files.createTempDirectory("cobalt-viewport-test-").toFile()
        val source = object : NoteByteSource {
            val bytes = body.toByteArray()
            override val size = bytes.size.toLong()
            override fun read(offset: Long, count: Int) = bytes.copyOfRange(offset.toInt(), offset.toInt() + count)
        }
        val ref = NoteBodyRef("a".repeat(64), source.size, "")
        val released = AtomicBoolean(false)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val model = DiskTextModel.open(source, ref, File(directory, "append"), File(directory, "state"), HostTestNoteFileOperations,
            release = { released.set(true) })
        val session = DiskEditorSession(scope, model) {
            activity.get().getString(com.hanan_bhatti.cobalt.R.string.editor_disk_save_paused)
        }
        val document = ContinuousNoteDocument(Content(""), source.size, session)
        val view = DiskMarkdownView(activity.get())
        init {
            session.onChanged = { document.changed() }
            view.setWordwrap(false)
            activity.get().setContentView(view)
            view.layout(0, 0, 1080, 1500)
        }
        fun open(position: Int = 0) {
            document.selectionStart = position; document.selectionEnd = position
            document.viewportStart = position; view.bind(document)
            pump { view.isEditable && view.text.length > 0 }
            view.requestFocus()
        }
        fun text(): String = await {
            withContext(Dispatchers.IO) { session.openUtf8().bufferedReader().use { it.readText() } }
        }
        fun <T> await(action: suspend () -> T): T {
            var result: Result<T>? = null
            scope.launch { result = runCatching { action() } }
            pump { result != null }
            return result!!.getOrThrow()
        }
        override fun close() {
            view.dispose(); document.closeSession()
            pump { released.get() }
            scope.cancel(); directory.deleteRecursively(); activity.pause().stop().destroy()
        }
    }
    @Test fun scrollbarMovesTheWrappedViewportWhileHeldAndKeepsTheBottomAfterRelease() {
        val body = (0..9_999).joinToString("\n") { "Line $it: " + "scrolling 🙂 اردو ".repeat(4 + it % 12) } + "\nEND OF NOTE"
        Fixture(body).use { f ->
            f.view.setWordwrap(true, false, true)
            f.open()
            val downTime = SystemClock.uptimeMillis()
            fun touch(action: Int, y: Float) {
                val event = MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), action,
                    f.view.width - 16f, y, 0)
                try { assertTrue(f.view.dispatchTouchEvent(event)) } finally { event.recycle() }
            }
            touch(MotionEvent.ACTION_DOWN, 20f)
            val positionsWhileMoving = mutableSetOf<Int>()
            repeat(36) { step ->
                touch(MotionEvent.ACTION_MOVE, f.view.height * (.05f + step * .02f))
                shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(16))
                Thread.sleep(10)
                if (f.document.viewportStart > 0) positionsWhileMoving += f.document.viewportStart
            }
            assertTrue("Continuous pointer movement must publish intermediate viewports before release",
                positionsWhileMoving.size >= 2)
            touch(MotionEvent.ACTION_MOVE, f.view.height * .30f)
            pump { f.document.viewportStart > body.length / 5 && f.view.isEditable }
            val first = f.document.viewportStart
            touch(MotionEvent.ACTION_MOVE, f.view.height * .72f)
            pump { f.document.viewportStart > body.length / 2 && f.view.isEditable }
            assertTrue("The content must follow a held drag", f.document.viewportStart > first)
            touch(MotionEvent.ACTION_MOVE, f.view.height * .40f)
            pump { f.document.viewportStart in (body.length / 4)..(body.length / 2) && f.view.isEditable }
            touch(MotionEvent.ACTION_MOVE, f.view.height - 1f)
            pump { f.document.viewportStart > body.length * .9 && f.view.offsetY == f.view.scrollMaxY && f.view.isEditable }
            touch(MotionEvent.ACTION_UP, f.view.height - 1f)
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(500))
            assertEquals("Release must preserve the final viewport", f.view.scrollMaxY, f.view.offsetY)
            assertTrue(f.document.viewportStart > body.length * .9)
            assertEquals("Scrolling must not edit the note", body, f.text())
        }
    }
    @Test fun everyFormattingCommandProducesMarkdownAndUndoRestoresIt() {
        val expected = mapOf("Bold" to "**sample**", "Italic" to "_sample_", "Strikethrough" to "~~sample~~",
            "Heading1" to "# sample", "Heading2" to "## sample", "Heading3" to "### sample", "Quote" to "> sample",
            "BulletList" to "- sample", "NumberedList" to "1. sample", "Checklist" to "- [ ] sample",
            "CodeInline" to "`sample`", "CodeBlock" to "```\nsample\n```", "Link" to "[sample](https://example.com)")
        for ((command, result) in expected) Fixture("sample").use { f ->
            f.open(); f.view.setSelectionRegion(0,0,0,6)
            f.document.onFormat!!.invoke(command)
            pump { f.view.isEditable && f.document.pendingEdit?.isActive != true }
            assertEquals(command, result, f.text())
            f.view.undo(); pump { f.view.isEditable && f.document.pendingEdit?.isActive != true }
            assertEquals(command, "sample", f.text())
        }
    }
    @Test fun rapidHardwareUndoRedoRetainsEveryAcceptedAction() {
        Fixture("sample").use { f ->
            f.open()
            repeat(10) {
                f.document.onFormat!!.invoke("Heading1")
                pump { f.view.isEditable && f.document.pendingEdit?.isActive != true }
            }
            val edited = f.text()
            assertNotEquals("sample", edited)
            fun shortcut(code: Int) {
                assertTrue(f.view.onKeyDown(code, android.view.KeyEvent(0L, 0L,
                    android.view.KeyEvent.ACTION_DOWN, code, 0, android.view.KeyEvent.META_CTRL_ON)))
            }
            repeat(10) { shortcut(android.view.KeyEvent.KEYCODE_Z) }
            pump { f.view.isEditable && f.document.pendingEdit?.isActive != true }
            assertEquals("sample", f.text())
            repeat(10) { shortcut(android.view.KeyEvent.KEYCODE_Y) }
            pump { f.view.isEditable && f.document.pendingEdit?.isActive != true }
            assertEquals(edited, f.text())
            assertNotNull(f.view.onCreateInputConnection(EditorInfo()))
        }
    }

    @Test fun linkAtAnEmptyCursorHasAnEditableLabel() {
        Fixture("sample").use { f ->
            f.open(6); f.document.onFormat!!.invoke("Link")
            pump { f.view.isEditable && f.document.pendingEdit?.isActive != true }
            assertEquals("sample[link text](https://example.com)", f.text())
        }
    }
    @Test fun smartListEnterAndBackspaceWorkBeyondTheMaterializedWindow() {
        val original = "plain line\n".repeat(6000) + "- [x] done"
        Fixture(original).use { f ->
            f.open(original.length)
            assertNull("Edit mode remains literal source", f.view.styles)
            val ime = requireNotNull(f.view.onCreateInputConnection(EditorInfo()))
            assertTrue(ime.commitText("\n", 1)); pump { f.view.isEditable && f.document.pendingEdit?.isActive != true }
            assertEquals(original + "\n- [ ] ", f.text())
            val nextIme = requireNotNull(f.view.onCreateInputConnection(EditorInfo()))
            assertTrue(nextIme.deleteSurroundingText(1,0)); pump { f.view.isEditable && f.document.pendingEdit?.isActive != true }
            assertEquals(original + "\n", f.text())
            f.view.undo(); pump { f.view.isEditable && f.document.pendingEdit?.isActive != true }
            assertEquals(original + "\n- [ ] ", f.text())
        }
    }
    @Test fun smartListsDoNotRewriteCodeFences() {
        val original = "```markdown\n- code"
        Fixture(original).use { f ->
            f.open(original.length)
            val ime = requireNotNull(f.view.onCreateInputConnection(EditorInfo()))
            assertTrue(ime.commitText("\n",1)); pump { f.view.isEditable && f.document.pendingEdit?.isActive != true }
            assertEquals(original + "\n", f.text())
        }
    }
    @Test fun nextCellMovesCaretWithoutReloadingOrAddingHistory() {
        val original = "| A | B |\n| --- | --- |\n| x | y |"
        Fixture(original).use { f ->
            f.open(original.indexOf('A'))
            val nativeContent = f.view.text
            val revision = f.session.state.value.revision
            f.document.onFormat!!.invoke("table:next-cell")
            pump { f.view.isEditable && f.document.pendingEdit?.isActive != true }
            assertEquals(original, f.text())
            assertEquals(revision, f.session.state.value.revision)
            assertSame(nativeContent, f.view.text)
            assertEquals(original.indexOf('B'), f.document.selectionStart)
        }
    }
    @Test fun tableEditUsesGlobalDiskCoordinatesAndUndoRestoresTable() {
        val original = "Intro\n\n| A | B |\n| --- | --- |\n| x | y |\n\nEnd"
        Fixture(original).use { f ->
            f.open(original.indexOf('x'))
            f.document.onFormat!!.invoke("table:column")
            pump { f.view.isEditable && f.document.pendingEdit?.isActive != true }
            assertTrue(f.text().contains("| x |  | y |"))
            f.view.undo()
            pump { f.view.isEditable && f.document.pendingEdit?.isActive != true }
            assertEquals(original, f.text())
            f.view.redo()
            pump { f.view.isEditable && f.document.pendingEdit?.isActive != true }
            assertTrue(f.text().contains("| x |  | y |"))
        }
    }
    @Test fun imeEditingAtAGlobalPositionUsesTheDiskDocumentAndUndoRestoresIt() {
        val body = (1..10_000).joinToString("\n") { "Line $it text" }
        Fixture(body).use { f ->
            val position = 70_000
            f.open(position)
            assertTrue(f.view.text.length <= DiskTextModel.MAX_VIEW_CHARACTERS)
            val ime = requireNotNull(f.view.onCreateInputConnection(EditorInfo()))
            assertTrue(ime.commitText("typed😀", 1))
            assertEquals(body.replaceRange(position, position, "typed😀"), f.text())
            f.view.undo()
            pump { f.document.pendingEdit?.isCompleted == true && f.view.isEditable }
            assertEquals(body, f.text())
        }
    }
    @Test fun globalSelectAllReplacementDoesNotLeaveHiddenTextOutsideTheViewport() {
        val body = (1..8_000).joinToString("\n") { "Paragraph $it" }
        Fixture(body).use { f ->
            f.open(50_000)
            f.view.selectAll()
            val ime = requireNotNull(f.view.onCreateInputConnection(EditorInfo()))
            assertTrue(ime.commitText("Replacement😀", 1))
            pump { f.document.pendingEdit?.isCompleted == true && f.view.isEditable }
            assertEquals("Replacement😀", f.text())
            f.view.undo()
            pump { f.document.pendingEdit?.isCompleted == true && f.view.isEditable }
            assertEquals(body, f.text())
        }
    }
    @Test fun rewindowingRejectsAnOldImeConnectionAndKeepsGlobalComposition() {
        val body = (1..9_000).joinToString("\n") { "Line $it" }
        Fixture(body).use { f ->
            f.open()
            val stale = requireNotNull(f.view.onCreateInputConnection(EditorInfo()))
            f.view.jumpToCharacter(60_000)
            pump { f.document.pendingEdit?.isCompleted == true && f.view.isEditable }
            assertFalse(stale.commitText("old window", 1))
            val ime = requireNotNull(f.view.onCreateInputConnection(EditorInfo()))
            assertTrue(ime.setComposingText("नम", 1))
            assertTrue(ime.commitText("नमस्ते😀", 1))
            assertEquals(body.replaceRange(60_000, 60_000, "नमस्ते😀"), f.text())
        }
    }
    @Test fun closingImmediatelyAfterTypingFlushesTheNativeBatchAndStaleImeIsRejected() {
        val body = "Original\n".repeat(6_000)
        val f = Fixture(body)
        try {
            f.open()
            val ime = requireNotNull(f.view.onCreateInputConnection(EditorInfo()))
            assertTrue(ime.commitText("last edit", 1))
            f.view.dispose(); f.document.closeSession()
            assertFalse(ime.commitText("stale", 1))
            pump { f.released.get() }
            val restored = DiskTextModel.open(f.source, f.ref, File(f.directory, "append"), File(f.directory, "state"), HostTestNoteFileOperations)
            try { assertEquals("last edit$body", restored.openUtf8().bufferedReader().use { it.readText() }) }
            finally { restored.close() }
        } finally { f.scope.cancel(); f.directory.deleteRecursively(); f.activity.pause().stop().destroy() }
    }
    @Test fun deletionAtViewportStartUsesGlobalCodePointsAndUndoRestoresEmoji() {
        val body = "😀line\n".repeat(10_000)
        Fixture(body).use { f ->
            f.open(50_000)
            val ime = requireNotNull(f.view.onCreateInputConnection(EditorInfo()))
            assertTrue(ime.setSelection(0, 0))
            val position = f.document.selectionStart
            assertTrue(position > 0)
            assertFalse(ime.setSelection(-1, 0))
            assertFalse(ime.deleteSurroundingText(-1, 0))
            assertTrue(ime.deleteSurroundingTextInCodePoints(1, 0))
            pump { f.document.pendingEdit?.isCompleted == true && f.view.isEditable }
            val previous = body.offsetByCodePoints(position, -1)
            assertEquals(body.removeRange(previous, position), f.text())
            f.view.undo()
            pump { f.document.pendingEdit?.isCompleted == true && f.view.isEditable }
            assertEquals(body, f.text())
        }
    }
    @Test fun closingWithMoreAcceptedEditsThanQueueCapacityDrainsEveryEdit() {
        Fixture("original").use { f ->
            repeat(100) {
                assertTrue(f.session.record(listOf(DiskTextModel.Replacement(0, 0, "x")),
                    DiskTextModel.Position(0, 0), DiskTextModel.Position(1, 1), final = true))
            }
            f.document.closeSession()
            pump { f.released.get() }
            val restored = DiskTextModel.open(f.source, f.ref, File(f.directory, "append"), File(f.directory, "state"), HostTestNoteFileOperations)
            try { assertEquals("x".repeat(100) + "original", restored.text(0, 200)) }
            finally { restored.close() }
        }
    }
    @Test fun hardwareArrowCrossesTheViewportWithoutChangingText() {
        val body = "😀line\n".repeat(10_000)
        Fixture(body).use { f ->
            f.open(50_000)
            val ime = requireNotNull(f.view.onCreateInputConnection(EditorInfo()))
            assertTrue(ime.setSelection(0, 0))
            val position = f.document.selectionStart
            assertTrue(position > 0)
            assertTrue(f.view.onKeyDown(android.view.KeyEvent.KEYCODE_DPAD_LEFT,
                android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_DPAD_LEFT)))
            pump { f.document.pendingEdit?.isCompleted == true && f.view.isEditable }
            assertEquals(body.offsetByCodePoints(position, -1), f.document.selectionStart)
            assertEquals(body, f.text())
        }
    }
    @Test fun preloadedSliceRendersImmediatelyAndMentionAutocompleteReplacesQuery() {
        val body = "Notes header\n" + "x".repeat(400) + " @ide"
        Fixture(body).use { f ->
            var latestQuery: MentionQuery? = null
            f.view.onMentionQueryChange = { latestQuery = it }
            f.document.selectionStart = body.length
            f.document.selectionEnd = body.length
            f.document.initialSliceStart = 0
            f.document.initialSliceText = body
            f.view.bind(f.document)
            // Synchronous initial bind renders without waiting for async window load
            assertEquals(body, f.view.text.toString())
            pump { f.view.isEditable && latestQuery?.query == "ide" }
            val deleteCount = latestQuery!!.replaceEndIndex - latestQuery!!.triggerIndex
            f.document.onFormat!!.invoke("replace_mention:$deleteCount:@[Idea](cobalt://item/id-42) ")
            pump { f.text().contains("@[Idea](cobalt://item/id-42)") && f.view.isEditable }
            assertTrue(f.view.text.toString().endsWith("@[Idea](cobalt://item/id-42) "))
            assertNull(latestQuery)
        }
    }
    companion object {
        private fun pump(ready: () -> Boolean) {
            repeat(1_200) {
                shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(16))
                if (ready()) return
                Thread.sleep(5)
            }
            assertTrue("Viewport/background operation did not complete", ready())
        }
    }
}
