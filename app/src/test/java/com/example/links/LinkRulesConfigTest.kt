package com.example.links

import com.example.data.model.SavedItem
import com.example.data.model.SavedItemType
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LinkRulesConfigTest {

    @Test
    fun cleanUrl_strips_instagram_tracking() {
        val raw = "https://www.instagram.com/p/C3XYZ123/?igsh=MWZzYW50YWI=&utm_source=ig_web_copy_link"
        val cleaned = LinkRulesConfig.cleanUrl(raw)
        assertEquals("https://www.instagram.com/p/C3XYZ123", cleaned.cleanUrl)
        assertTrue(cleaned.hadTrackingParams)
        assertTrue(cleaned.strippedParams.contains("igsh"))
        assertTrue(cleaned.strippedParams.contains("utm_source"))
    }

    @Test
    fun cleanUrl_preserves_youtube_video_id_and_strips_si() {
        val raw = "https://www.youtube.com/watch?v=dQw4w9WgXcQ&si=abc12345&feature=shared"
        val cleaned = LinkRulesConfig.cleanUrl(raw)
        assertTrue(cleaned.cleanUrl.contains("v=dQw4w9WgXcQ"))
        assertFalse(cleaned.cleanUrl.contains("si="))
        assertFalse(cleaned.cleanUrl.contains("feature="))
        assertTrue(cleaned.hadTrackingParams)
    }

    @Test
    fun cleanUrl_strips_whatsapp_and_tiktok_tracking() {
        val tiktok = "https://www.tiktok.com/@creator/video/123456789?_r=1&_t=8aBC&is_from_webapp=1"
        val cleanedTiktok = LinkRulesConfig.cleanUrl(tiktok)
        assertEquals("https://www.tiktok.com/@creator/video/123456789", cleanedTiktok.cleanUrl)
        assertTrue(cleanedTiktok.hadTrackingParams)
    }

    @Test
    fun evaluate_detects_exact_duplicate_with_tracking() {
        val existing = listOf(
            SavedItem(
                id = "item-1",
                type = SavedItemType.LINK,
                title = "Tech Article",
                content = "https://example.com/article"
            )
        )
        val candidate = "https://example.com/article?utm_source=twitter&utm_medium=social"
        val evaluation = LinkRulesConfig.evaluate(candidate, existing)
        assertEquals(LinkRulesConfig.LinkHierarchyType.EXACT_MATCH, evaluation.type)
        assertEquals("item-1", evaluation.relatedItem?.id)
        assertTrue(evaluation.cleanedUrl.hadTrackingParams)

        val message = LinkFeedbackMessages.resolveSaveMessage(evaluation)
        assertTrue(LinkFeedbackMessages.TRACKING_STRIPPED_DUPLICATE.contains(message))
    }

    @Test
    fun evaluate_detects_child_exists_when_saving_root() {
        // User previously saved google.com/hanan
        val existing = listOf(
            SavedItem(
                id = "item-child",
                type = SavedItemType.LINK,
                title = "Hanan's Profile",
                content = "https://google.com/hanan"
            )
        )
        // User now saves google.com
        val candidate = "google.com"
        val evaluation = LinkRulesConfig.evaluate(candidate, existing)
        assertEquals(LinkRulesConfig.LinkHierarchyType.CHILD_EXISTS, evaluation.type)
        assertEquals("item-child", evaluation.relatedItem?.id)

        val message = LinkFeedbackMessages.resolveSaveMessage(evaluation)
        assertTrue(LinkFeedbackMessages.CHILD_EXISTS.contains(message))
    }

    @Test
    fun evaluate_detects_parent_exists_when_saving_child() {
        // User previously saved stripe.com
        val existing = listOf(
            SavedItem(
                id = "item-parent",
                type = SavedItemType.LINK,
                title = "Stripe Homepage",
                content = "https://stripe.com"
            )
        )
        // User now saves stripe.com/docs/api
        val candidate = "https://stripe.com/docs/api"
        val evaluation = LinkRulesConfig.evaluate(candidate, existing)
        assertEquals(LinkRulesConfig.LinkHierarchyType.PARENT_EXISTS, evaluation.type)
        assertEquals("item-parent", evaluation.relatedItem?.id)

        val message = LinkFeedbackMessages.resolveSaveMessage(evaluation)
        assertTrue(LinkFeedbackMessages.PARENT_EXISTS.contains(message))
    }

    @Test
    fun evaluate_bypasses_broad_parent_child_warnings_for_mega_platforms() {
        // Saving a YouTube video when YouTube root or another video exists should NOT trigger parent/child warnings
        val existing = listOf(
            SavedItem(
                id = "yt-root",
                type = SavedItemType.LINK,
                title = "YouTube",
                content = "https://www.youtube.com"
            )
        )
        val candidate = "https://www.youtube.com/watch?v=12345"
        val evaluation = LinkRulesConfig.evaluate(candidate, existing)
        // Should be NONE because YouTube is a mega-platform
        assertEquals(LinkRulesConfig.LinkHierarchyType.NONE, evaluation.type)
    }

    @Test
    fun message_picker_returns_lively_human_messages() {
        assertTrue(LinkFeedbackMessages.EXACT_DUPLICATE.size >= 7)
        assertTrue(LinkFeedbackMessages.TRACKING_STRIPPED_DUPLICATE.size >= 7)
        assertTrue(LinkFeedbackMessages.CHILD_EXISTS.size >= 8)
        assertTrue(LinkFeedbackMessages.PARENT_EXISTS.size >= 7)
        assertTrue(LinkFeedbackMessages.TRASH_RECOVERY.size >= 5)

        val totalMessages = LinkFeedbackMessages.EXACT_DUPLICATE.size +
            LinkFeedbackMessages.TRACKING_STRIPPED_DUPLICATE.size +
            LinkFeedbackMessages.CHILD_EXISTS.size +
            LinkFeedbackMessages.PARENT_EXISTS.size +
            LinkFeedbackMessages.TRASH_RECOVERY.size

        assertTrue(totalMessages >= 34)
    }
}
