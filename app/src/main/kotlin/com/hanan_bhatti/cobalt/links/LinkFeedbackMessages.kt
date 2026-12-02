package com.hanan_bhatti.cobalt.links

import androidx.annotation.StringRes
import com.hanan_bhatti.cobalt.R

object LinkFeedbackMessages {
    @StringRes
    fun resolveSaveMessage(
        evaluation: LinkRulesConfig.LinkHierarchyEvaluation,
        isTrashRecovery: Boolean = false
    ): Int = when {
        isTrashRecovery -> R.string.link_feedback_restored
        evaluation.type == LinkRulesConfig.LinkHierarchyType.EXACT_MATCH ->
            if (evaluation.cleanedUrl.hadTrackingParams) R.string.link_feedback_duplicate_cleaned
            else R.string.link_feedback_duplicate
        evaluation.type == LinkRulesConfig.LinkHierarchyType.CHILD_EXISTS -> R.string.link_feedback_page_exists
        evaluation.type == LinkRulesConfig.LinkHierarchyType.PARENT_EXISTS -> R.string.link_feedback_site_exists
        else -> R.string.link_feedback_saved
    }
}
