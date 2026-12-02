package com.hanan_bhatti.cobalt.media

import android.content.Context
import com.hanan_bhatti.cobalt.R

internal fun mediaTypeLabel(context: Context, mediaType: String?): String = context.getString(
    when (mediaType?.lowercase(java.util.Locale.ROOT)) {
        "movie" -> R.string.dock_movie
        "tv", "tv show", "tv_show" -> R.string.screening_widget_kind_show
        "anime" -> R.string.screening_source_anime_label
        "manga" -> R.string.screening_source_manga_label
        else -> R.string.media_type_generic
    }
)

/** Keep the existing persisted statuses compatible while using reading language for manga. */
internal fun mediaStatusLabel(context: Context, status: String?, mediaType: String?): String {
    val reading = mediaType.equals("manga", true)
    val label = when (status) {
        "Not Started" -> R.string.media_status_not_started
        null, "Plan to Watch", "Planned" -> if (reading) R.string.media_status_plan_to_read else R.string.media_status_planned
        "Watching" -> if (reading) R.string.media_status_reading else R.string.trakt_controls_watching
        "Completed" -> R.string.trakt_controls_completed
        "Rewatching" -> R.string.media_status_rewatching
        "On Hold" -> R.string.media_status_on_hold
        "Dropped" -> R.string.trakt_controls_dropped
        else -> return status
    }
    return context.getString(label)
}
