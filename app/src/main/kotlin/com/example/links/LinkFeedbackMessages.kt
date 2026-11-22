package com.example.links

/**
 * Human-crafted, lively feedback messages for link saves, duplicate detection,
 * tracking-stripping, and hierarchical URL relationships.
 *
 * To add or edit messages, simply add strings to any list below.
 * No boilerplate or other code modifications needed!
 */
object LinkFeedbackMessages {

    // =========================================================================
    // 1. EXACT DUPLICATES (Already in library)
    // =========================================================================
    val EXACT_DUPLICATE = listOf(
        "You already have this link in your library.",
        "Already saved. Opened your copy.",
        "You saved this earlier — opening it now.",
        "Already in your notes. No need to save it twice.",
        "This one's already here. Took you right to it.",
        "Duplicate caught. Opening your saved link.",
        "You're already holding onto this link."
    )

    // =========================================================================
    // 2. TRACKING JUNK STRIPPED -> DUPLICATE CAUGHT (Insta, WhatsApp, TikTok, UTMs)
    // =========================================================================
    val TRACKING_STRIPPED_DUPLICATE = listOf(
        "Stripped the tracking junk — you already have this saved.",
        "Cut off the Instagram tracking tag. You already saved this link.",
        "Removed the share tracking tags. It's already in your library.",
        "Cleaned off the marketing tags. You saved this one earlier.",
        "Same link, just had a messy tracking tag attached. Opening your copy.",
        "Ditched the WhatsApp referral junk. You already have this page.",
        "Stripped the TikTok tracking tags. Duplicate caught."
    )

    // =========================================================================
    // 3. CHILD EXISTS -> SAVING ROOT DOMAIN (e.g. google.com when google.com/hanan exists)
    // =========================================================================
    val CHILD_EXISTS = listOf(
        "Saved. Heads up: you already have an inner page bookmarked from this site.",
        "Saved. You already have a deeper article saved from this domain.",
        "Saved. By the way, you already bookmarked a specific page here.",
        "Saved the homepage. You've also got a specific subpage saved from earlier.",
        "Saved. Just so you know, there's already an inner page from this site in your notes.",
        "Saved the main domain. You already have a deeper link saved here.",
        "Saved. You already have reading material bookmarked on this site.",
        "Saved the front door. You already have a specific subpage bookmarked here."
    )

    // =========================================================================
    // 4. ROOT EXISTS -> SAVING CHILD SUBPAGE (e.g. site.com/page when site.com exists)
    // =========================================================================
    val PARENT_EXISTS = listOf(
        "Saved. You already have the main website bookmarked.",
        "Saved. Heads up: the root domain for this site is already in your library.",
        "Saved this page. You already saved the homepage earlier.",
        "Saved. This sits right under a site you already bookmarked.",
        "Saved this article. The main site is already in your notes.",
        "Saved. You already have the top-level site archived.",
        "Saved to your library. Connected to the main site you already saved."
    )

    // =========================================================================
    // 5. TRASH RECOVERY
    // =========================================================================
    val TRASH_RECOVERY = listOf(
        "Found this link in your Trash — restored it back to your library.",
        "You had trashed this earlier. Pulled it back out for you.",
        "Rescued this link from the Trash and updated its folders.",
        "Restored from Trash. Welcome back.",
        "This was in your Trash bin. Restored and ready."
    )

    // =========================================================================
    // 6. MESSAGE PICKER
    // =========================================================================

    /**
     * Returns a random message from the given list.
     */
    fun pickRandom(list: List<String>): String = list.random()

    /**
     * Resolves the best human message for a save action based on link hierarchy,
     * tracking parameter status, and trash recovery state.
     */
    fun resolveSaveMessage(
        evaluation: LinkRulesConfig.LinkHierarchyEvaluation,
        isTrashRecovery: Boolean = false
    ): String {
        return when {
            isTrashRecovery -> pickRandom(TRASH_RECOVERY)
            evaluation.type == LinkRulesConfig.LinkHierarchyType.EXACT_MATCH -> {
                if (evaluation.cleanedUrl.hadTrackingParams) pickRandom(TRACKING_STRIPPED_DUPLICATE)
                else pickRandom(EXACT_DUPLICATE)
            }
            evaluation.type == LinkRulesConfig.LinkHierarchyType.CHILD_EXISTS -> pickRandom(CHILD_EXISTS)
            evaluation.type == LinkRulesConfig.LinkHierarchyType.PARENT_EXISTS -> pickRandom(PARENT_EXISTS)
            else -> "Link saved successfully."
        }
    }
}
