package com.hanan_bhatti.cobalt.widget

import com.hanan_bhatti.cobalt.R

import com.hanan_bhatti.cobalt.media.recommendation.ScreeningRecommendation
import com.hanan_bhatti.cobalt.media.recommendation.ScreeningRecommendationEngine
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.data.local.TraktPlaybackEntity
import com.hanan_bhatti.cobalt.data.remote.trakt.TraktPlaybackRepository
import com.hanan_bhatti.cobalt.media.recommendation.ScreeningScoreTrace

enum class ScreeningSource(val labelRes: Int, val descriptionRes: Int) {
    ALL(com.hanan_bhatti.cobalt.R.string.screening_source_all_label, com.hanan_bhatti.cobalt.R.string.screening_source_all_description),
    MOVIES(com.hanan_bhatti.cobalt.R.string.screening_source_movies_label, com.hanan_bhatti.cobalt.R.string.screening_source_movies_description),
    SHOWS(com.hanan_bhatti.cobalt.R.string.screening_source_shows_label, com.hanan_bhatti.cobalt.R.string.screening_source_shows_description),
    ANIME(com.hanan_bhatti.cobalt.R.string.screening_source_anime_label, com.hanan_bhatti.cobalt.R.string.screening_source_anime_description),
    MANGA(com.hanan_bhatti.cobalt.R.string.screening_source_manga_label, com.hanan_bhatti.cobalt.R.string.screening_source_manga_description);

    fun accepts(item: SavedItem): Boolean {
        val type = item.mediaType?.trim()?.lowercase()
        return when (this) {
            ALL -> true
            MOVIES -> type != "anime" && ScreeningRecommendationEngine.kind(item) == "movie"
            SHOWS -> type != "anime" && ScreeningRecommendationEngine.kind(item) == "tv"
            ANIME -> type == "anime"
            MANGA -> type == "manga"
        }
    }
}

data class ScreeningWidgetConfig(val source: ScreeningSource = ScreeningSource.ALL)
enum class ScreeningThumb {
    LIKED, DISLIKED;

    @androidx.annotation.StringRes
    fun descriptionResource(selected: Boolean): Int = when (this) {
        LIKED -> if (selected) R.string.screening_widget_like_selected else R.string.screening_widget_like_title
        DISLIKED -> if (selected) R.string.screening_widget_dislike_selected else R.string.screening_widget_dislike_title
    }
}

/** Only display metadata and an item identity; no bodies, synopsis or episode history. */
data class ScreeningPick(
    val itemId: String,
    val key: String,
    val title: String,
    val metadata: String,
    val reason: String,
    val artwork: String?,
    val kind: String,
    val playbackProgress: Double? = null,
    val playbackSession: String? = null,
    val trace: ScreeningScoreTrace? = null
) {
    companion object {
        fun from(context: android.content.Context, pick: ScreeningRecommendation): ScreeningPick {
            val item = pick.item
            val kind = when (item.mediaType?.trim()?.lowercase()) {
                "anime" -> "anime"
                "manga" -> "manga"
                else -> ScreeningRecommendationEngine.kind(item) ?: "movie"
            }
            val genre = context.getString(when (kind) {
                "anime" -> R.string.screening_source_anime_label
                "manga" -> R.string.screening_source_manga_label
                "tv" -> R.string.screening_widget_kind_show
                else -> R.string.dock_movie
            })
            val duration = item.runtime?.takeIf { it in 1..1440 }?.let { minutes ->
                when {
                    minutes < 60 -> context.getString(R.string.screening_widget_duration_minutes, minutes)
                    minutes % 60 == 0 -> context.getString(R.string.screening_widget_duration_hours, minutes / 60)
                    else -> context.getString(R.string.screening_widget_duration_hours_minutes, minutes / 60, minutes % 60)
                }
            }
            val metadata = if (duration == null) genre else context.getString(R.string.screening_widget_metadata, genre, duration)
            val title = item.title.ifBlank {
                context.getString(if (kind == "tv") R.string.screening_widget_untitled_show else R.string.screening_widget_untitled_movie)
            }
            return ScreeningPick(item.id, pick.key, title.take(180),
                metadata.take(180), pick.reason?.text(context).orEmpty().take(240),
                (item.backdropUrl?.takeIf { it.isNotBlank() } ?: item.thumbnailPath?.takeIf { it.isNotBlank() })?.take(2048), kind,
                trace = ScreeningScoreTrace.from(pick))
        }
    }
}

data class ScreeningWidgetEntry(
    val config: ScreeningWidgetConfig = ScreeningWidgetConfig(),
    val pick: ScreeningPick? = null,
    val poolSize: Int = 0,
    val seen: List<String> = emptyList(),
    val day: String = "",
    val generation: Long = 0,
    val thumb: ScreeningThumb? = null
) {
    val canAdvance: Boolean get() = pick != null && poolSize > 1
}

/** Periodic refresh keeps today's pick; Next cycles through eligible titles without a dislike. */
object ScreeningWidgetSelection {
    internal fun withPlayback(entry: ScreeningWidgetEntry, item: SavedItem?, session: String?, positions: List<TraktPlaybackEntity>): ScreeningWidgetEntry {
        val playback = if (item != null && session != null) TraktPlaybackRepository.find(item, positions.filter { it.session == session }) else null
        return entry.copy(pick = entry.pick?.copy(playbackProgress = playback?.progress, playbackSession = playback?.session))
    }

    fun update(context: android.content.Context, entry: ScreeningWidgetEntry, ranked: List<ScreeningRecommendation>, id: Int, day: String, advance: Boolean = false): ScreeningWidgetEntry {
        val pool = ranked.filter { entry.config.source.accepts(it.item) }
        val current = entry.pick?.let { old -> pool.find {
            it.key == old.key || it.item.id == old.itemId || old.key in ScreeningRecommendationEngine.aliases(it.item)
        } }
        val validKeys = pool.map { it.key }.toSet()
        var seen = if (entry.day == day) entry.seen.filter { it in validKeys } else emptyList()
        val keep = current != null && ((!advance && entry.day == day) || (advance && pool.size == 1))
        val selected = if (keep) current else {
            val exclude = seen.toSet() + listOfNotNull(current?.key)
            ScreeningRecommendationEngine.choose(pool, "widget:$id:$day:${entry.generation + 1}", exclude)
                ?: run {
                    seen = emptyList()
                    ScreeningRecommendationEngine.choose(pool, "widget:$id:$day:${entry.generation + 1}",
                        if (pool.size > 1) setOfNotNull(current?.key) else emptySet())
                }
        }
        val pick = selected?.let { ScreeningPick.from(context, it) }?.let { fresh ->
            entry.pick?.takeIf { keep }?.let { old -> fresh.copy(trace = old.trace, reason = old.reason) } ?: fresh
        }
        // Enriching aliases or replacing a duplicate copy keeps the same published suggestion.
        val changed = (!keep && (pick?.key != entry.pick?.key || pick?.itemId != entry.pick?.itemId)) || entry.day != day
        return entry.copy(pick = pick, poolSize = pool.size, seen = (seen + listOfNotNull(pick?.key)).distinct().takeLast(200),
            day = day, generation = if (changed) entry.generation + 1 else entry.generation,
            thumb = if (pick?.itemId == entry.pick?.itemId) entry.thumb else null)
    }
}
