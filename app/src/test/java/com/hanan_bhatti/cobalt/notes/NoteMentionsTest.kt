package com.hanan_bhatti.cobalt.notes

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NoteMentionsTest {

    @Test
    fun `format and parse mentions handles inline and standalone blocks`() {
        val token = CobaltMentionParser.formatMentionToken("Leather [Jacket]\nRef", "item-123")
        assertEquals("@[Leather (Jacket) Ref](cobalt://item/item-123)", token)

        val md = """
            Checking collar style with $token inline.

            @[Sleeve Sketch](cobalt://item/item-456)
        """.trimIndent()

        val mentions = CobaltMentionParser.extractAllMentions(md)
        assertEquals(2, mentions.size)
        assertEquals("item-123", mentions[0].itemId)
        assertEquals("item-456", mentions[1].itemId)
        assertEquals(listOf("item-123", "item-456"), CobaltMentionParser.extractMentionedItemIds(md))

        assertNull(CobaltMentionParser.extractStandaloneMention("Checking collar style with $token inline."))
        val standalone = CobaltMentionParser.extractStandaloneMention("  @[Sleeve Sketch](cobalt://item/item-456)  ")
        assertNotNull(standalone)
        assertEquals("item-456", standalone!!.itemId)
        assertEquals("Sleeve Sketch", standalone.displayTitle)
    }

    @Test
    fun `extractActiveQueryAtCursor ignores emails and completed mention tokens`() {
        val q1 = CobaltMentionParser.extractActiveQueryAtCursor("Compare @jac", 12)
        assertNotNull(q1)
        assertEquals("jac", q1!!.query)
        assertEquals(8, q1.triggerIndex)

        val q2 = CobaltMentionParser.extractActiveQueryAtCursor("@", 1)
        assertNotNull(q2)
        assertEquals("", q2!!.query)

        assertNull(CobaltMentionParser.extractActiveQueryAtCursor("email test@example.com", 22))
        val completed = "Look at @[Jacket](cobalt://item/abc-1) next"
        assertNull(CobaltMentionParser.extractActiveQueryAtCursor(completed, completed.indexOf(')')))
    }

    @Test
    fun `applyMentionInsertion and adaptMentionDeletion preserve clean markdown`() {
        val initial = TextFieldValue("Pair with @jack", TextRange(15))
        val query = CobaltMentionParser.extractActiveQueryAtCursor(initial.text, initial.selection.start)
        val inserted = CobaltMentionParser.applyMentionInsertion(
            current = initial,
            title = "Jacket Inspo",
            itemId = "id-1",
            activeQuery = query,
            asStandaloneBlock = false
        )
        assertEquals("Pair with @[Jacket Inspo](cobalt://item/id-1) ", inserted.text)
        assertEquals(inserted.text.length, inserted.selection.start)

        // Simulate user backspacing the closing ')' right at the end of the token
        val bareToken = "@[Jacket Inspo](cobalt://item/id-1)"
        val beforeDelete = TextFieldValue("See $bareToken", TextRange("See $bareToken".length))
        val clipped = TextFieldValue(
            text = beforeDelete.text.dropLast(1),
            selection = TextRange(beforeDelete.text.length - 1)
        )
        val adapted = CobaltMentionParser.adaptMentionDeletion(beforeDelete, clipped)
        assertEquals("See ", adapted.text)
        assertEquals(4, adapted.selection.start)
    }

    @Test
    fun `remapMentionIds rewrites only changed backup IDs and leaves external links untouched`() {
        val sample = "Check @[A](cobalt://item/old-1), @[B](cobalt://item/keep-2), [Ext](https://example.com)"
        val remapped = CobaltMentionParser.remapMentionIds(
            sample,
            mapOf("old-1" to "new-1", "keep-2" to "keep-2")
        )
        assertEquals(
            "Check @[A](cobalt://item/new-1), @[B](cobalt://item/keep-2), [Ext](https://example.com)",
            remapped
        )
    }

    @Test
    fun `visual transformation collapses UUIDs and maintains monotonic offset mapping`() {
        val raw = "Start @[Leather Jacket](cobalt://item/abc-123) middle @[Voice Note](cobalt://item/def-456) end"
        val result = CobaltMentionParser.buildEditorVisualTransform(
            original = AnnotatedString(raw),
            primaryColor = Color.Blue,
            chipBackground = Color.Blue.copy(alpha = 0.1f)
        )
        assertEquals("Start @Leather Jacket middle @Voice Note end", result.text.text)

        var prevTrans = -1
        for (i in 0..raw.length) {
            val mapped = result.offsetMapping.originalToTransformed(i)
            assertTrue("orig->trans out of bounds at $i: $mapped", mapped in 0..result.text.length)
            assertTrue("orig->trans non-monotonic at $i: $mapped < $prevTrans", mapped >= prevTrans)
            prevTrans = mapped
        }

        var prevOrig = -1
        for (j in 0..result.text.length) {
            val mapped = result.offsetMapping.transformedToOriginal(j)
            assertTrue("trans->orig out of bounds at $j: $mapped", mapped in 0..raw.length)
            assertTrue("trans->orig non-monotonic at $j: $mapped < $prevOrig", mapped >= prevOrig)
            prevOrig = mapped
        }

        val large = AnnotatedString("@[Big](cobalt://item/1) " + "x".repeat(NoteSizePolicy.MARKDOWN_BLOCK_CHARACTERS + 10))
        val largeResult = CobaltMentionParser.buildEditorVisualTransform(large, Color.Blue, Color.Cyan)
        assertEquals(OffsetMapping.Identity, largeResult.offsetMapping)
    }

    @Test
    fun `toReadablePlainText cleans full and truncated mentions and preserves line checks`() {
        assertEquals(
            "@7866 and @Video Ref",
            CobaltMentionParser.toReadablePlainText("@[7866](cobalt://item/id-1) and @[Video Ref](cobalt://item/id-2)")
        )
        assertEquals(
            "Notes about @Untitled image",
            CobaltMentionParser.toReadablePlainText("Notes about @[Untitled image](cobalt://item/50a4172")
        )
        assertEquals(
            "@Leather Jacket",
            CobaltMentionParser.toReadablePlainText("@[Leather Jacket")
        )

        assertTrue(CobaltMentionParser.isOwnLinePosition("@", 0))
        assertTrue(CobaltMentionParser.isOwnLinePosition("Line 1\n@", 7))
        assertFalse(CobaltMentionParser.isOwnLinePosition("See @", 4))
    }
}
