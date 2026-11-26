package com.example.media

import android.content.Context
import com.example.R

internal fun mediaTypeLabel(mediaType: String?): String = when (mediaType?.lowercase(java.util.Locale.ROOT)) {
    "movie" -> "Movie"
    "tv", "tv show", "tv_show" -> "TV Show"
    "anime" -> "Anime"
    "manga" -> "Manga"
    else -> "Media"
}

/** Keep the existing persisted statuses compatible while using reading language for manga. */
internal fun mediaStatusLabel(context: Context, status: String?, mediaType: String?): String {
    val reading = mediaType.equals("manga", true)
    val label = when (status) {
        null, "Plan to Watch" -> if (reading) R.string.media_status_plan_to_read else R.string.trakt_controls_plan_to_watch
        "Watching" -> if (reading) R.string.media_status_reading else R.string.trakt_controls_watching
        "Completed" -> R.string.trakt_controls_completed
        "Dropped" -> R.string.trakt_controls_dropped
        else -> return status
    }
    return context.getString(label)
}
