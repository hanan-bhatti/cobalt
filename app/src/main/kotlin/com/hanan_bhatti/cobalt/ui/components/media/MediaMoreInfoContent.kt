package com.hanan_bhatti.cobalt.ui.components.media

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.data.remote.trakt.TraktDates
import java.text.NumberFormat
import java.util.Locale

@Composable
internal fun MediaMoreInfoContent(item: SavedItem) {
    val context = LocalContext.current
    val progress = item.showProgress
    val currencyFormatter = NumberFormat.getCurrencyInstance(Locale.US).apply {
        maximumFractionDigits = 0
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Text(
            text = stringResource(R.string.media_more_info_content_additional_information),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )

        // 1. KEY FACTS CARD (deduplicated)
        val episodesValue = item.mediaFacts?.episodeCount
            ?: progress?.totalAired?.takeIf { item.mediaType == "tv" && it > 0 }
        val facts = listOfNotNull(
            progress?.premiered?.let { TraktDates.displayDate(it) }?.let { stringResource(R.string.media_info_premiered) to it },
            (item.mediaFacts?.publicationStatus ?: item.status)?.takeIf { it.isNotBlank() }?.let { stringResource(R.string.media_info_status) to it },
            episodesValue?.let { stringResource(R.string.media_info_episodes) to it.toString() },
            item.mediaFacts?.chapterCount?.let { stringResource(R.string.media_info_chapters) to it.toString() },
            item.mediaFacts?.volumeCount?.let { stringResource(R.string.media_info_volumes) to it.toString() },
            progress?.seasons?.count { it.seasonNumber > 0 }?.takeIf { item.mediaType == "tv" && it > 0 }?.let { stringResource(R.string.media_info_seasons) to it.toString() },
            item.runtime?.takeIf { it > 0 }?.let { stringResource(R.string.media_info_runtime) to stringResource(R.string.media_info_runtime_minutes, it) },
            progress?.totalRuntimeFormatted?.let { stringResource(R.string.media_info_total_runtime) to it },
            progress?.ending?.let { stringResource(R.string.media_info_ending) to it.replaceFirstChar { c -> c.titlecase() } },
            progress?.network?.takeIf { it.isNotBlank() }?.let { stringResource(R.string.media_info_network) to it },
            progress?.country?.takeIf { it.isNotBlank() }?.let { value ->
                stringResource(R.string.media_info_country) to value.split(',').joinToString(", ") { codeStr ->
                    val code = codeStr.trim().uppercase(Locale.ROOT)
                    runCatching { Locale.Builder().setRegion(code).build().displayCountry }
                        .getOrNull()?.takeIf { it.isNotBlank() } ?: codeStr.trim()
                }
            },
            progress?.language?.takeIf { it.isNotBlank() }?.let {
                stringResource(R.string.media_info_language) to Locale.forLanguageTag(it).displayLanguage.ifBlank { it }
            },
            progress?.contentRating?.takeIf { it.isNotBlank() }?.let { stringResource(R.string.media_info_age_rating) to it }
        )

        if (facts.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    facts.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            pair.forEach { (label, value) ->
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = value,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // 2. MYANIMELIST RATING (Jikan items)
        if (item.mediaFacts?.source == "Jikan" && item.rating?.let { it.isFinite() && it in 0.0..10.0 } == true) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.media_more_info_content_myanimelist_rating),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = stringResource(R.string.media_info_score_out_of_ten, item.rating),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        // 3. RATINGS & SCORE DISTRIBUTION
        if (progress != null) {
            val metacritic = progress.metacriticScore?.trim()?.substringBefore('/')?.toDoubleOrNull()
                ?.takeIf { it.isFinite() && it in 0.0..100.0 }
            val hasRatings = progress.traktRatingPercent != null || progress.tmdbRating != null ||
                externalRatingBadges(progress).isNotEmpty() || metacritic != null

            if (hasRatings) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    MoreInfoSectionLabel(stringResource(R.string.media_more_info_content_ratings))
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (progress.traktRatingPercent != null || progress.tmdbRating != null || metacritic != null) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    progress.traktRatingPercent?.let {
                                        MoreInfoScorePill(stringResource(R.string.media_info_trakt_score, it))
                                    }
                                    progress.tmdbRating?.let {
                                        MoreInfoScorePill(stringResource(R.string.media_info_tmdb_score, it))
                                    }
                                    metacritic?.let {
                                        MoreInfoScorePill(stringResource(R.string.media_info_metacritic_score, it))
                                    }
                                }
                            }

                            MediaRatingsRow(progress)

                            progress.traktVotes?.takeIf { it > 0 }?.let {
                                Text(
                                    text = pluralStringResource(R.plurals.media_info_trakt_votes, it, it),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (progress.ratingDistribution.values.any { it > 0 }) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                                val values = (1..10).map { progress.ratingDistribution[it.toString()] ?: 0 }
                                val maximum = values.maxOrNull()?.coerceAtLeast(1) ?: 1
                                val primary = MaterialTheme.colorScheme.primary
                                Text(
                                    text = stringResource(R.string.media_more_info_content_trakt_rating_distribution),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Canvas(Modifier.fillMaxWidth().height(72.dp)) {
                                    val unit = size.width / 10
                                    values.forEachIndexed { i, value ->
                                        val height = size.height * value / maximum
                                        drawRoundRect(
                                            color = primary,
                                            topLeft = Offset(i * unit + 3.dp.toPx(), size.height - height),
                                            size = Size((unit - 6.dp.toPx()).coerceAtLeast(1f), height),
                                            cornerRadius = CornerRadius(4.dp.toPx())
                                        )
                                    }
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    (1..10).forEach {
                                        Text(
                                            text = it.toString(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (progress.seasonRatings.size > 1) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    MoreInfoSectionLabel(stringResource(R.string.media_more_info_content_quality_across_seasons))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        progress.seasonRatings.forEach { point ->
                            MoreInfoScorePill(
                                stringResource(R.string.media_info_season_score, point.seasonNumber, point.ratingPercent)
                            )
                        }
                    }
                }
            }

            // 4. COMMUNITY STATS PILL CARDS
            val stats = listOfNotNull(
                progress.plays?.let { stringResource(R.string.media_info_plays) to it },
                progress.watchers?.let { stringResource(R.string.media_info_watchers) to it },
                progress.listsCount?.let { stringResource(R.string.media_info_lists) to it },
                progress.favoritesCount?.let { stringResource(R.string.media_info_favorites) to it }
            )
            if (stats.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    MoreInfoSectionLabel(stringResource(R.string.media_more_info_content_community))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        stats.forEach { (label, value) ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = formatCompactStat(value),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. PRODUCTION & BOX OFFICE CARD
        val creators = progress?.creators?.takeIf { it.isNotEmpty() }?.joinToString(", ")
        val production = item.productionCompanies.takeIf { it.isNotEmpty() }?.joinToString(", ")
        val budget = item.budget?.takeIf { it > 0 }?.let { currencyFormatter.format(it) }
        val revenue = item.revenue?.takeIf { it > 0 }?.let { currencyFormatter.format(it) }

        if (creators != null || production != null || budget != null || revenue != null) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MoreInfoSectionLabel(stringResource(R.string.media_more_info_content_production))
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (creators != null) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = stringResource(R.string.media_more_info_content_created_by),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = creators,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        if (production != null) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                if (creators != null) {
                                    Text(
                                        text = stringResource(R.string.media_more_info_content_production),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = production,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                        if (budget != null || revenue != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                if (budget != null) {
                                    Text(
                                        text = stringResource(R.string.media_info_budget, budget),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (revenue != null) {
                                    Text(
                                        text = stringResource(R.string.media_info_revenue, revenue),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 6. MORE ON THE WEB PILLS
        val links = listOfNotNull(
            item.traktId?.let { stringResource(R.string.media_info_trakt) to "https://trakt.tv/${if (item.mediaType == "tv") "shows" else "movies"}/$it" },
            item.tmdbId?.let { stringResource(R.string.media_info_tmdb) to "https://www.themoviedb.org/${item.mediaType}/$it" },
            item.imdbId?.let { stringResource(R.string.media_info_imdb) to "https://www.imdb.com/title/$it/" },
            item.mediaFacts?.sourceUrl?.takeIf { it.startsWith("https://") }?.let { stringResource(R.string.media_info_myanimelist) to it },
            progress?.homepage?.takeIf { it.startsWith("https://") || it.startsWith("http://") }?.let { stringResource(R.string.media_info_official_website) to it }
        )
        if (links.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MoreInfoSectionLabel(stringResource(R.string.media_more_info_content_more_on_the_web))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    links.forEach { (label, url) ->
                        val isTrakt = label.equals(stringResource(R.string.media_info_trakt), ignoreCase = true)
                        Surface(
                            onClick = { com.hanan_bhatti.cobalt.util.CobaltCustomTabsLauncher.launch(context, url) },
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Icon(
                                    painter = painterResource(id = if (isTrakt) R.drawable.ic_trakt else R.drawable.ic_custom_link_external),
                                    contentDescription = null,
                                    tint = if (isTrakt) Color(0xFFED1C24) else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MoreInfoSectionLabel(title: String) {
    Text(
        text = title.uppercase(Locale.getDefault()),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.sp,
        color = MaterialTheme.colorScheme.secondary
    )
}

@Composable
private fun MoreInfoScorePill(text: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

private fun formatCompactStat(value: Number): String {
    val n = value.toLong()
    return when {
        n >= 1_000_000L -> String.format(Locale.US, "%.1fM", n / 1_000_000.0).replace(".0M", "M")
        n >= 1_000L -> String.format(Locale.US, "%.1fK", n / 1_000.0).replace(".0K", "K")
        else -> n.toString()
    }
}
