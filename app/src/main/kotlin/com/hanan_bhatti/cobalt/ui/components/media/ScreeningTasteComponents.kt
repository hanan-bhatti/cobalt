package com.hanan_bhatti.cobalt.ui.components.media

import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.media.recommendation.*
import com.hanan_bhatti.cobalt.widget.ScreeningSource
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import com.hanan_bhatti.cobalt.ui.components.common.labelResource

@Composable
internal fun TasteSectionTitle(title: String, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
        if (action != null && onAction != null) TextButton(onClick = onAction) { Text(action) }
    }
}

@Composable
internal fun TasteIcon(icon: Int, modifier: Modifier = Modifier, description: String? = null) {
    Icon(painterResource(icon), description, modifier.size(22.dp), tint = MaterialTheme.colorScheme.primary)
}

@Composable
internal fun TastePoster(item: SavedItem?, width: Dp = 48.dp, height: Dp = 68.dp) {
    Box(Modifier.size(width, height).clip(RoundedCornerShape(12.dp))
        .background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
        TasteIcon(if (item?.mediaType == "movie") R.drawable.ic_custom_movie else R.drawable.ic_custom_video)
        val image = item?.thumbnailPath?.takeIf { it.isNotBlank() } ?: item?.backdropUrl?.takeIf { it.isNotBlank() }
        if (image != null) AsyncImage(image, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

@Composable
internal fun TasteMediaHero(item: SavedItem, onOpen: () -> Unit) {
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
                TastePoster(item, 76.dp, 108.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(tasteKind(item), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text(item.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold,
                        maxLines = 3, overflow = TextOverflow.Ellipsis)
                    val facts = listOfNotNull(item.runtime?.takeIf { it > 0 }?.let { "$it min" },
                        item.watchStatusOverride ?: item.watchStatus).filter(String::isNotBlank)
                    if (facts.isNotEmpty()) Text(facts.joinToString(" · "), style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            FilledTonalButton(onClick = onOpen, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(stringResource(R.string.screening_taste_components_open_saved_title))
            }
        }
    }
}

@Composable
internal fun TasteMediaRow(item: SavedItem, subtitle: String, onClick: () -> Unit, badge: String? = null,
    modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().heightIn(min = 88.dp).clickable(role = Role.Button, onClick = onClick)
        .padding(16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        TastePoster(item)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(item.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (badge != null) TasteBadge(badge)
        }
        Icon(painterResource(R.drawable.ic_custom_chevron_right), null, Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun TasteBadge(label: String) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = CircleShape) {
        Text(label, Modifier.padding(horizontal = 10.dp, vertical = 5.dp), style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
internal fun TasteGroup(content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.fillMaxWidth(), content = content)
    }
}

@Composable
internal fun TasteDivider() = HorizontalDivider(Modifier.padding(horizontal = 16.dp),
    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .35f))

@Composable
internal fun TasteEmpty(title: String, message: String, action: String? = null, onAction: (() -> Unit)? = null) {
    TasteGroup {
        Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            TasteIcon(R.drawable.ic_custom_ai_brain, Modifier.size(32.dp))
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (action != null && onAction != null) FilledTonalButton(onClick = onAction,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(action) }
        }
    }
}

@Composable
internal fun TasteGenreGroup(genres: List<ScreeningGenreTaste>, onGenre: (String) -> Unit) {
    TasteGroup {
        genres.forEachIndexed { index, genre ->
            val colors = MaterialTheme.colorScheme
            Column(Modifier.fillMaxWidth().clickable(role = Role.Button) { onGenre(genre.key) }
                .padding(horizontal = 20.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(tasteGenreLabel(genre.key), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(screeningDirectionLabel(genre.direction), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                    }
                    Text(if (genre.titleCount == 0) stringResource(R.string.screening_genre_no_evidence) else pluralStringResource(R.plurals.screening_genre_title_count, genre.titleCount, genre.titleCount),
                        style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                    Icon(painterResource(R.drawable.ic_custom_chevron_right), null, Modifier.size(18.dp), tint = colors.onSurfaceVariant)
                }
                val evidenceDescription = pluralStringResource(
                    R.plurals.screening_genre_evidence, genre.titleCount, tasteGenreLabel(genre.key), screeningDirectionLabel(genre.direction), genre.titleCount
                )
                Canvas(Modifier.fillMaxWidth().height(8.dp).semantics {
                    contentDescription = evidenceDescription
                }) {
                    val center = size.width / 2
                    drawLine(colors.outlineVariant.copy(alpha = .45f), Offset(0f, size.height / 2),
                        Offset(size.width, size.height / 2), size.height, StrokeCap.Round)
                    val weight = genre.weight?.coerceIn(-1.0, 1.0)
                    if (weight != null && weight != 0.0) drawLine(colors.primary, Offset(center, size.height / 2),
                        Offset(center + (center * weight).toFloat(), size.height / 2), size.height, StrokeCap.Round)
                    drawLine(colors.onSurfaceVariant, Offset(center, 0f), Offset(center, size.height), 1.dp.toPx())
                }
            }
            if (index != genres.lastIndex) TasteDivider()
        }
    }
}

@Composable
internal fun TasteEvidenceRow(evidence: ScreeningEvidence, item: SavedItem?, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().testTag("taste_evidence_${evidence.id}").heightIn(min = 88.dp)
        .clickable(role = Role.Button, onClick = onClick).padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        if (item != null) TastePoster(item, 42.dp, 60.dp)
        else TasteIcon(R.drawable.ic_custom_history, Modifier.size(32.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(tasteEvidenceTitle(evidence), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(tasteEvidenceLabel(evidence), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (evidence.ignored || !evidence.active) Text(if (evidence.ignored) stringResource(R.string.screening_details_ignored) else stringResource(R.string.screening_details_removed_or_replaced),
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(painterResource(R.drawable.ic_custom_chevron_right), null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun TasteHistoryRow(change: ScreeningHistoryChange) {
    Row(Modifier.fillMaxWidth().padding(18.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center) { TasteIcon(R.drawable.ic_custom_history) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(change.title ?: stringResource(R.string.screening_details_screening), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(tasteHistoryLabel(change), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(tasteDate(change.at), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

internal data class TasteReason(val icon: Int, val title: String, val detail: String? = null)

@Composable
internal fun tasteReasons(pick: ScreeningRecommendation): List<TasteReason> {
    val reasons = mutableListOf<TasteReason>()
    val f = pick.features
    when {
        (f["near_finish"] ?: 0.0) > 0 -> reasons += TasteReason(R.drawable.ic_custom_check, stringResource(R.string.screening_explain_close_to_finishing), pick.reason?.text(androidx.compose.ui.platform.LocalContext.current))
        (f["continue"] ?: 0.0) > 0 -> reasons += TasteReason(R.drawable.ic_custom_play, stringResource(R.string.screening_explain_continue_watching), pick.reason?.text(androidx.compose.ui.platform.LocalContext.current))
        (f["rediscovery"] ?: 0.0) > 0 -> reasons += TasteReason(R.drawable.ic_custom_history, stringResource(R.string.screening_explain_rediscover_a_saved_title), stringResource(R.string.screening_explain_saved_date, tasteDate(pick.item.timestamp)))
        else -> reasons += TasteReason(R.drawable.ic_custom_bookmark, stringResource(R.string.screening_explain_from_your_watchlist))
    }
    if ((f["title_preference"] ?: 0.0) > 0) reasons += TasteReason(R.drawable.ic_custom_helpful, stringResource(R.string.screening_explain_you_liked_this_title))
    if ((f["preference"] ?: 0.0) >= 1) reasons += TasteReason(R.drawable.ic_custom_heart, stringResource(R.string.screening_explain_matches_your_genre_feedback))
    if ((f["short_pick"] ?: 0.0) > 0) reasons += TasteReason(R.drawable.ic_custom_movie, stringResource(R.string.screening_explain_a_shorter_movie), "${pick.item.runtime} minutes")
    return reasons.take(3)
}

@Composable
internal fun TasteReasons(reasons: List<TasteReason>) {
    TasteGroup {
        reasons.forEachIndexed { index, reason ->
            Row(Modifier.fillMaxWidth().padding(20.dp), horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center) { TasteIcon(reason.icon) }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(reason.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    if (reason.detail != null) Text(reason.detail, style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (index != reasons.lastIndex) TasteDivider()
        }
    }
}

@Composable
internal fun TasteScoreCard(trace: ScreeningScoreTrace, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.screening_taste_components_ranking_points), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(stringResource(R.string.screening_taste_components_score_details), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
            }
            Text(tastePoints(trace.rawPoints), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            Icon(painterResource(R.drawable.ic_custom_chevron_right), null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TasteSheet(title: String, onDismiss: () -> Unit, onBack: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))) {
        Column(Modifier.fillMaxWidth().testTag("taste_detail_sheet").verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp).navigationBarsPadding().padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (onBack != null) IconButton(onClick = onBack) { TasteIcon(R.drawable.ic_custom_back, description = stringResource(R.string.screening_details_back_to_genre)) }
                Text(title, Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                IconButton(onClick = onDismiss) { TasteIcon(R.drawable.ic_custom_close, description = stringResource(R.string.screening_details_close_details)) }
            }
            content()
        }
    }
}

@Composable
internal fun TasteKeyValue(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}

@Composable
internal fun TasteScoreDetails(trace: ScreeningScoreTrace) {
    Text(stringResource(R.string.screening_taste_components_ranking_points_compare_your_saved_titles_they_are_not_a),
        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    TasteGroup {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            val names = mapOf("base" to R.string.screening_details_starting_points, "near_finish" to R.string.screening_explain_close_to_finishing, "continue" to R.string.screening_explain_continue_watching,
                "rediscovery" to R.string.screening_details_rediscovery, "watchlist" to R.string.screening_details_saved_watchlist, "recent_progress" to R.string.screening_details_recent_progress,
                "preference" to R.string.screening_details_genre_feedback, "title_preference" to R.string.screening_details_your_thumb, "age" to R.string.screening_details_time_since_saving,
                "fatigue" to R.string.screening_details_previous_suggestions, "short_pick" to R.string.screening_details_shorter_movie)
            trace.features.filterValues { abs(it) > .000001 }.forEach { (key, value) ->
                TasteKeyValue(names[key]?.let { stringResource(it) } ?: key, tasteSigned(value))
            }
            HorizontalDivider()
            TasteKeyValue(stringResource(R.string.screening_detail_ranking_points), tastePoints(trace.rawPoints))
            TasteKeyValue(stringResource(R.string.screening_detail_variety_adjustment), tasteSigned(trace.varietyAdjustment))
            TasteKeyValue(stringResource(R.string.screening_detail_selection_points), tastePoints(trace.selectionPoints))
        }
    }
    Text(if (trace.shortlist.isEmpty()) stringResource(R.string.screening_details_no_new_weighted_choice_is_recorded_for)
        else stringResource(R.string.screening_details_shortlist_count, trace.shortlist.size, trace.poolSize),
        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(stringResource(com.hanan_bhatti.cobalt.R.string.screening_taste_calculated, tasteDate(trace.generatedAt)),
        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
internal fun TasteSavedTitles(items: List<Pair<ScreeningCanonicalTitle, ScreeningEligibility>>, source: ScreeningSource,
    search: String, onSearch: (String) -> Unit, filter: String, onFilter: (String) -> Unit,
    onBack: () -> Unit, onSelect: (String) -> Unit) {
    val focus = LocalFocusManager.current
    val filtered = items.filter { (title, state) ->
        title.item.title.contains(search.trim(), ignoreCase = true) &&
            (filter == "all" || if (filter == "ready") state.eligible else !state.eligible)
    }
    Scaffold(topBar = {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp).background(MaterialTheme.colorScheme.surfaceContainer, CircleShape)) {
                TasteIcon(R.drawable.ic_custom_back, description = stringResource(R.string.common_back))
            }
            val color = MaterialTheme.colorScheme
            val searchTitlesDescription = stringResource(R.string.a11y_search_saved_titles)
            BasicTextField(search, onSearch, modifier = Modifier.weight(1f).testTag("taste_title_search")
                .semantics { contentDescription = searchTitlesDescription }, singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = color.onSurface), cursorBrush = SolidColor(color.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                decorationBox = { field ->
                    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).background(color.surfaceContainerHigh, RoundedCornerShape(16.dp))
                        .padding(start = 14.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TasteIcon(R.drawable.ic_custom_search)
                        Box(Modifier.weight(1f).padding(vertical = 12.dp)) {
                            if (search.isEmpty()) Text(stringResource(R.string.screening_taste_components_search_saved_titles), style = MaterialTheme.typography.bodyLarge, color = color.onSurfaceVariant)
                            field()
                        }
                        if (search.isNotEmpty()) IconButton(onClick = { onSearch("") }) { TasteIcon(R.drawable.ic_custom_close, description = stringResource(R.string.screening_details_clear_search)) }
                    }
                })
        }
    }) { inset ->
        LazyColumn(Modifier.fillMaxSize().padding(inset).imePadding().testTag("taste_saved_titles"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            item {
                Column(Modifier.padding(horizontal = 8.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.screening_taste_components_saved_titles), style = MaterialTheme.typography.headlineSmall)
                    Text(pluralStringResource(com.hanan_bhatti.cobalt.R.plurals.screening_taste_count, filtered.size, filtered.size, stringResource(source.labelRes)),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf("all" to R.string.screening_details_all, "ready" to R.string.screening_eligibility_ready, "excluded" to R.string.screening_badge_excluded)) { (key, label) ->
                        FilterChip(selected = filter == key, onClick = { onFilter(key) }, label = { Text(stringResource(label)) })
                    }
                }
            }
            if (filtered.isEmpty()) item {
                TasteEmpty(if (search.isBlank()) stringResource(R.string.screening_details_no_titles_here) else stringResource(R.string.screening_details_no_matching_titles),
                    if (search.isBlank()) stringResource(R.string.screening_details_try_another_filter_or_save_a_movie) else stringResource(R.string.screening_details_try_another_title_or_clear_your_search),
                    if (search.isNotBlank()) stringResource(R.string.screening_details_clear_search) else stringResource(R.string.screening_details_show_all_titles), { onSearch(""); onFilter("all") })
            }
            items(filtered, key = { it.first.key }) { (title, state) ->
                TasteGroup { TasteMediaRow(title.item, tasteKind(title.item), { focus.clearFocus(); onSelect(title.item.id) }, tasteEligibilityLabel(state)) }
            }
        }
    }
}

@Composable
internal fun tasteKind(item: SavedItem): String = when (ScreeningRecommendationEngine.kind(item)) {
    "movie" -> stringResource(R.string.dock_movie); "tv" -> stringResource(R.string.screening_widget_kind_show); else -> item.mediaType?.replaceFirstChar { it.titlecase() } ?: stringResource(R.string.screening_details_saved_media)
}

@Composable
internal fun tasteEligibilityLabel(state: ScreeningEligibility): String = stringResource(when (state.reason.label) {
    R.string.screening_eligibility_ready -> R.string.screening_eligibility_ready
    R.string.screening_eligibility_finished, R.string.screening_eligibility_watched -> R.string.screening_badge_finished
    R.string.screening_eligibility_hidden -> R.string.screening_badge_hidden
    R.string.screening_eligibility_skipped -> R.string.screening_badge_skipped
    R.string.screening_eligibility_caught_up -> R.string.screening_badge_caught_up
    R.string.screening_source_outside -> R.string.screening_badge_outside
    R.string.screening_eligibility_unavailable -> R.string.screening_badge_unavailable
    R.string.screening_eligibility_unsupported -> R.string.screening_badge_unsupported
    R.string.screening_eligibility_unreleased -> R.string.screening_badge_unreleased
    else -> R.string.screening_badge_excluded
})

@Composable
internal fun tasteEvidenceTitle(evidence: ScreeningEvidence): String = evidence.title.ifBlank {
    stringResource(R.string.screening_evidence_missing_title)
}

@Composable
internal fun tasteEvidenceLabel(e: ScreeningEvidence): String = when (e.kind) {
    ScreeningEvidenceKind.RATING -> e.rating?.let { stringResource(R.string.screening_evidence_rating, it) }
        ?: stringResource(R.string.screening_evidence_rating_generic)
    ScreeningEvidenceKind.COMPLETION -> stringResource(R.string.screening_explain_marked_finished)
    ScreeningEvidenceKind.LIKE -> if (e.active) stringResource(R.string.screening_explain_liked) else stringResource(R.string.screening_explain_thumb_cleared)
    ScreeningEvidenceKind.DISLIKE -> if (e.active) stringResource(R.string.screening_explain_not_for_me) else stringResource(R.string.screening_explain_thumb_cleared)
    ScreeningEvidenceKind.RESPONSE -> when (e.feedback) {
        ScreeningFeedback.USEFUL -> stringResource(R.string.screening_history_good_pick)
        ScreeningFeedback.NOT_INTERESTED -> stringResource(R.string.notification_screening_not_interested)
        ScreeningFeedback.NOT_NOW -> stringResource(R.string.screening_history_maybe_later)
        ScreeningFeedback.STILL_WATCHING -> stringResource(R.string.screening_history_still_watching)
        ScreeningFeedback.PAUSED -> stringResource(R.string.screening_history_paused)
        ScreeningFeedback.WATCHED -> stringResource(R.string.screening_history_finished)
        null -> stringResource(R.string.screening_history_feedback_updated)
    }
}

@Composable
internal fun tasteEvidenceEffect(e: ScreeningEvidence): String = when {
    e.ignored -> stringResource(R.string.screening_explain_this_feedback_is_saved_but_excluded_from_recomme)
    !e.active -> stringResource(R.string.screening_explain_this_feedback_was_removed_or_replaced_it_has_no)
    e.feedback == ScreeningFeedback.NOT_INTERESTED -> stringResource(R.string.screening_explain_hides_this_title_from_future_picks)
    e.feedback == ScreeningFeedback.NOT_NOW -> stringResource(R.string.screening_explain_skips_this_title_for_seven_days_without_changing)
    e.kind == ScreeningEvidenceKind.LIKE -> if (e.genres.isEmpty()) stringResource(R.string.screening_explain_raises_this_title_s_priority_genre_information_i)
        else stringResource(R.string.screening_explain_raises_this_title_s_priority_and_guides_your_gen)
    e.kind == ScreeningEvidenceKind.DISLIKE -> if (e.genres.isEmpty()) stringResource(R.string.screening_explain_lowers_this_title_s_priority_genre_information_i)
        else stringResource(R.string.screening_explain_lowers_this_title_s_priority_and_guides_your_gen)
    e.genres.isEmpty() -> stringResource(R.string.screening_explain_genre_information_is_not_recorded_for_this_title)
    e.contributes -> stringResource(R.string.screening_explain_genre_effect, tasteGenreSummary(e.genres))
    else -> stringResource(R.string.screening_explain_adds_no_genre_preference)
}

@Composable
internal fun tasteHistoryLabel(c: ScreeningHistoryChange): String = when (c.action) {
    "LIKED" -> stringResource(R.string.screening_history_liked); "DISLIKED" -> stringResource(R.string.screening_history_not_for_me); "CLEAR" -> stringResource(R.string.screening_history_thumb_cleared); "IGNORE" -> stringResource(R.string.screening_history_feedback_ignored)
    "RESTORE" -> stringResource(R.string.screening_history_feedback_restored); "ALLOW" -> stringResource(R.string.screening_history_title_allowed_again); "RESET" -> stringResource(R.string.screening_history_feedback_reset)
    "RATING_OBSERVED" -> stringResource(R.string.screening_history_rating_updated); "USEFUL" -> stringResource(R.string.screening_history_good_pick); "NOT_INTERESTED" -> stringResource(R.string.screening_history_not_interested)
    "NOT_NOW" -> stringResource(R.string.screening_history_maybe_later); "STILL_WATCHING" -> stringResource(R.string.screening_history_still_watching); "PAUSED" -> stringResource(R.string.screening_history_paused); "WATCHED" -> stringResource(R.string.screening_history_finished)
    else -> stringResource(R.string.screening_history_feedback_updated)
}

internal fun tastePoints(value: Double): String = String.format(Locale.getDefault(), "%.2f", value)
internal fun tasteSigned(value: Double): String = String.format(Locale.getDefault(), "%+.2f", if (value == 0.0) 0.0 else value)
@Composable
internal fun tasteDate(at: Long?): String = if (at == null || at <= 0) {
    stringResource(R.string.screening_date_unknown)
} else {
    DateFormat.getDateInstance(DateFormat.MEDIUM, LocalConfiguration.current.locales[0]).format(Date(at))
}
@Composable
internal fun tasteSurface(value: String): String = when (value) {
    "Saved personal rating" -> stringResource(R.string.screening_origin_rating)
    "Saved watch status" -> stringResource(R.string.screening_origin_watch_status)
    "Widget settings" -> stringResource(R.string.screening_origin_widget_settings)
    "Widget · imported" -> stringResource(R.string.screening_origin_imported_widget)
    "Morning question" -> stringResource(R.string.screening_origin_morning_question)
    "Review screen" -> stringResource(R.string.screening_origin_review_screen)
    "Your taste" -> stringResource(R.string.screening_origin_your_taste)
    "Screening response · source not recorded" -> stringResource(R.string.screening_origin_response_unknown)
    "Widget" -> stringResource(R.string.screening_history_widget_surface)
    else -> if (value.startsWith("Widget ")) stringResource(R.string.screening_history_widget_surface) else value
}
@Composable
internal fun tasteGenreLabel(key: String): String =
    ScreeningGenres.labelResource(key)?.let { stringResource(it) } ?: ScreeningGenres.label(key)

@Composable
internal fun tasteGenreSummary(values: List<String>): String {
    val locale = LocalConfiguration.current.locales[0]
    val names = android.icu.text.ListFormatter.getInstance(locale).format(values.take(3).map { tasteGenreLabel(it) })
    val remaining = values.size - 3
    return if (remaining > 0) {
        pluralStringResource(R.plurals.screening_genre_summary_remaining, remaining, names, remaining)
    } else names
}

@Composable
internal fun screeningDirectionLabel(direction: com.hanan_bhatti.cobalt.media.recommendation.ScreeningTasteDirection): String =
    stringResource(
        when (direction) {
            com.hanan_bhatti.cobalt.media.recommendation.ScreeningTasteDirection.NO_FEEDBACK -> R.string.screening_direction_no_feedback
            com.hanan_bhatti.cobalt.media.recommendation.ScreeningTasteDirection.BALANCED -> R.string.screening_direction_balanced
            com.hanan_bhatti.cobalt.media.recommendation.ScreeningTasteDirection.MORE_OFTEN -> R.string.screening_direction_more_often
            com.hanan_bhatti.cobalt.media.recommendation.ScreeningTasteDirection.LESS_OFTEN -> R.string.screening_direction_less_often
        }
    )
