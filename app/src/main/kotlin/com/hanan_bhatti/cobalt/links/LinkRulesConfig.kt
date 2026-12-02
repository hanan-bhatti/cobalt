package com.hanan_bhatti.cobalt.links

import android.net.Uri
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.data.model.SavedItemType

/**
 * Configuration and rules engine for cleaning tracking URLs, stripping platform bloat,
 * and analyzing hierarchical relationships (parent root vs. subpages).
 *
 * Designed for easy maintenance:
 * - To strip new tracking parameters globally: add to [GLOBAL_TRACKING_PARAMS].
 * - To configure domain-specific rules: add to [DOMAIN_SPECIFIC_TRACKING_PARAMS].
 * - To bypass root/child warnings for large platforms: add to [MEGA_PLATFORM_DOMAINS].
 */
object LinkRulesConfig {

    // =========================================================================
    // 1. GLOBAL TRACKING PARAMETERS (Stripped across all websites)
    // =========================================================================
    val GLOBAL_TRACKING_PARAMS = setOf(
        // Google Analytics / Universal UTMs
        "utm_source", "utm_medium", "utm_campaign", "utm_term", "utm_content",
        "utm_id", "utm_source_platform", "utm_creative_format", "utm_marketing_tactic",

        // Ad Clicks / Conversion Trackers
        "gclid", "gclsrc", "dclid", "gbraid", "wbraid", // Google
        "fbclid", "fbadid", "mibextid",                  // Facebook / Meta
        "twclid",                                        // Twitter / X
        "msclkid", "cvid",                               // Microsoft / Bing
        "ysclid",                                        // Yahoo

        // Newsletter / Campaign Trackers
        "mc_cid", "mc_eid",                              // Mailchimp
        "bhs", "publication_id",                         // Beehiiv / Substack
        "_hsenc", "_hsmi", "hsctstracking", "mkt_tok",   // HubSpot / Marketo

        // Generic Referral & Affiliate Parameters
        "aff_id", "affiliate_id", "click_id", "campaign_id", "ref_id"
    )

    // =========================================================================
    // 2. DOMAIN-SPECIFIC TRACKING PARAMETERS
    // =========================================================================
    val DOMAIN_SPECIFIC_TRACKING_PARAMS = mapOf(
        // Instagram
        "instagram.com" to setOf("igsh", "igshid"),

        // WhatsApp
        "whatsapp.com" to setOf("si", "app_absent", "subid"),

        // TikTok
        "tiktok.com" to setOf("_r", "_t", "is_from_webapp", "sender_device", "sender_web_id", "tt_from"),

        // Twitter / X
        "twitter.com" to setOf("s", "t", "ref_src", "ref_url"),
        "x.com" to setOf("s", "t", "ref_src", "ref_url"),

        // YouTube (keeps 'v' and 't', strips share/session parameters)
        "youtube.com" to setOf("si", "feature", "pp"),
        "youtu.be" to setOf("si", "feature"),

        // Amazon (strip search/referral tags, keep product ASIN)
        "amazon.com" to setOf("ref_", "ref", "tag", "linkcode", "qid", "sr", "crid", "sprefix", "th"),
        "amazon.co.uk" to setOf("ref_", "ref", "tag", "linkcode", "qid", "sr", "crid", "sprefix", "th"),
        "amazon.de" to setOf("ref_", "ref", "tag", "linkcode", "qid", "sr", "crid", "sprefix", "th"),

        // LinkedIn
        "linkedin.com" to setOf("trackingid", "refid", "trk", "trkinfo", "li_fat_id", "midsig", "midtoken"),

        // Reddit
        "reddit.com" to setOf("share_id", "rdt", "ref", "ref_source", "utm_name"),

        // Spotify (keep track/album path, strip social/share ID)
        "spotify.com" to setOf("si", "nd", "context"),

        // Pinterest
        "pinterest.com" to setOf("sender", "invite_code", "epik"),

        // AliExpress / Alibaba
        "aliexpress.com" to setOf("spm", "scm", "pdp_npi", "algo_pvid", "btsid"),

        // Medium
        "medium.com" to setOf("source", "sk")
    )

    // =========================================================================
    // 3. MEGA-PLATFORMS (Excluded from generic parent <-> child domain warnings)
    // =========================================================================
    val MEGA_PLATFORM_DOMAINS = setOf(
        "youtube.com", "youtu.be",
        "reddit.com",
        "twitter.com", "x.com",
        "instagram.com", "facebook.com",
        "tiktok.com",
        "wikipedia.org",
        "linkedin.com",
        "pinterest.com",
        "amazon.com", "amazon.co.uk", "amazon.de"
    )

    // =========================================================================
    // 4. CLEANING & NORMALIZATION MODELS
    // =========================================================================

    data class CleanUrlResult(
        val originalUrl: String,
        val cleanUrl: String,
        val strippedParams: List<String> = emptyList()
    ) {
        val hadTrackingParams: Boolean get() = strippedParams.isNotEmpty()
    }

    enum class LinkHierarchyType {
        NONE,                     // Distinct link, no relationship
        EXACT_MATCH,              // Identical canonical link
        CHILD_EXISTS,             // Inner page exists in library, user is saving root/parent
        PARENT_EXISTS             // Root site exists in library, user is saving inner page
    }

    data class LinkHierarchyEvaluation(
        val type: LinkHierarchyType,
        val cleanedUrl: CleanUrlResult,
        val relatedItem: SavedItem? = null
    )

    // =========================================================================
    // 5. URL CLEANER IMPLEMENTATION
    // =========================================================================

    /**
     * Strips all tracking, analytics, and platform-specific referral parameters
     * while preserving functional URL state (like video IDs and timestamps).
     */
    fun cleanUrl(rawUrl: String): CleanUrlResult {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return CleanUrlResult(rawUrl, rawUrl)
        val withScheme = when {
            trimmed.startsWith("https://", ignoreCase = true) -> "https://" + trimmed.substring(8)
            trimmed.startsWith("http://", ignoreCase = true) -> "http://" + trimmed.substring(7)
            else -> "https://$trimmed"
        }

        val uri = try {
            Uri.parse(withScheme)
        } catch (_: Exception) {
            return CleanUrlResult(rawUrl, withScheme)
        }

        val host = (uri.host ?: "").lowercase().removePrefix("www.")
        val queryNames = try { uri.queryParameterNames } catch (_: Exception) { emptySet<String>() }

        val domainRules = DOMAIN_SPECIFIC_TRACKING_PARAMS.entries
            .firstOrNull { host == it.key || host.endsWith("." + it.key) }
            ?.value ?: emptySet()

        val stripped = mutableListOf<String>()
        val keptParams = mutableListOf<Pair<String, String>>()

        for (param in queryNames) {
            val lower = param.lowercase()
            val isTracking = GLOBAL_TRACKING_PARAMS.contains(lower) ||
                lower.startsWith("utm_") ||
                domainRules.contains(lower)

            if (isTracking) {
                stripped.add(param)
            } else {
                val value = uri.getQueryParameter(param)
                if (value != null) {
                    keptParams.add(param to value)
                }
            }
        }

        val path = (uri.path ?: "").trimEnd('/')
        val query = if (keptParams.isNotEmpty()) {
            "?" + keptParams.joinToString("&") { (k, v) ->
                Uri.encode(k) + "=" + Uri.encode(v)
            }
        } else ""

        val scheme = uri.scheme?.lowercase() ?: "https"
        val cleanHost = uri.host ?: host
        val clean = "$scheme://$cleanHost$path$query"

        return CleanUrlResult(
            originalUrl = rawUrl,
            cleanUrl = clean,
            strippedParams = stripped
        )
    }

    // =========================================================================
    // 6. HIERARCHY & RELATIONSHIP EVALUATOR
    // =========================================================================

    /**
     * Evaluates a URL against the user's existing saved links to detect exact
     * duplicates, tracking-stripped matches, or parent <-> child domain hierarchies.
     */
    fun evaluate(
        candidateUrl: String,
        allItems: List<SavedItem>,
        currentItemId: String? = null
    ): LinkHierarchyEvaluation {
        val candidateClean = cleanUrl(candidateUrl)
        val candidateUri = try { Uri.parse(candidateClean.cleanUrl) } catch (_: Exception) {
            return LinkHierarchyEvaluation(LinkHierarchyType.NONE, candidateClean)
        }
        val candidateHost = (candidateUri.host ?: "").lowercase().removePrefix("www.")
        val candidatePath = (candidateUri.path ?: "").trimEnd('/')
        val candidateIsRoot = candidatePath.isEmpty() || candidatePath == "/"

        var exactItem: SavedItem? = null
        var childItem: SavedItem? = null
        var parentItem: SavedItem? = null

        val isMegaPlatform = MEGA_PLATFORM_DOMAINS.any { candidateHost == it || candidateHost.endsWith("." + it) }

        for (item in allItems) {
            if (item.type != SavedItemType.LINK || item.isDeleted || (currentItemId != null && item.id == currentItemId)) continue
            val existingClean = cleanUrl(item.content)

            // 1. Exact canonical URL match
            val candNorm = candidateClean.cleanUrl.removePrefix("https://").removePrefix("http://").trimEnd('/')
            val existNorm = existingClean.cleanUrl.removePrefix("https://").removePrefix("http://").trimEnd('/')
            if (candNorm.equals(existNorm, ignoreCase = true)) {
                exactItem = item
                break
            }

            // Mega platforms: skip broad root <-> child warnings unless matching sub-projects (e.g. GitHub repos)
            if (isMegaPlatform) {
                if (candidateHost == "github.com" || candidateHost.endsWith(".github.com")) {
                    val existingUri = try { Uri.parse(existingClean.cleanUrl) } catch (_: Exception) { null } ?: continue
                    val existingPath = (existingUri.path ?: "").trimEnd('/')
                    val candSegments = candidatePath.split('/').filter { it.isNotBlank() }
                    val existSegments = existingPath.split('/').filter { it.isNotBlank() }
                    if (candSegments.size >= 2 && existSegments.size >= 2 &&
                        candSegments[0].equals(existSegments[0], ignoreCase = true) &&
                        candSegments[1].equals(existSegments[1], ignoreCase = true)
                    ) {
                        if (candSegments.size < existSegments.size && childItem == null) childItem = item
                        else if (candSegments.size > existSegments.size && parentItem == null) parentItem = item
                    }
                }
                continue
            }

            // General domain evaluation
            val existingUri = try { Uri.parse(existingClean.cleanUrl) } catch (_: Exception) { null } ?: continue
            val existingHost = (existingUri.host ?: "").lowercase().removePrefix("www.")
            if (existingHost != candidateHost) continue

            val existingPath = (existingUri.path ?: "").trimEnd('/')
            val existingIsRoot = existingPath.isEmpty() || existingPath == "/"

            // Scenario 1: Candidate is root domain, existing item is an inner page
            if (candidateIsRoot && !existingIsRoot) {
                if (childItem == null) childItem = item
            }
            // Scenario 2: Existing item is root domain, candidate is an inner page
            else if (existingIsRoot && !candidateIsRoot) {
                if (parentItem == null) parentItem = item
            }
            // Scenario 3: Prefix path relationship (e.g. /docs vs /docs/api)
            else if (existingPath.isNotEmpty() && candidatePath.isNotEmpty()) {
                if (candidatePath.startsWith("$existingPath/", ignoreCase = true) && parentItem == null) {
                    parentItem = item
                } else if (existingPath.startsWith("$candidatePath/", ignoreCase = true) && childItem == null) {
                    childItem = item
                }
            }
        }

        return when {
            exactItem != null -> LinkHierarchyEvaluation(LinkHierarchyType.EXACT_MATCH, candidateClean, exactItem)
            childItem != null -> LinkHierarchyEvaluation(LinkHierarchyType.CHILD_EXISTS, candidateClean, childItem)
            parentItem != null -> LinkHierarchyEvaluation(LinkHierarchyType.PARENT_EXISTS, candidateClean, parentItem)
            else -> LinkHierarchyEvaluation(LinkHierarchyType.NONE, candidateClean, null)
        }
    }
}
