package com.hanan_bhatti.cobalt.ui.screens.screening

import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.MainActivity
import com.hanan_bhatti.cobalt.media.recommendation.*
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsActionItem
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsNavigationItem
import com.hanan_bhatti.cobalt.ui.components.notes.NoteSettingsPage
import com.hanan_bhatti.cobalt.ui.viewmodel.CobaltViewModel
import com.hanan_bhatti.cobalt.widget.ScreeningSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import com.hanan_bhatti.cobalt.ui.components.media.TasteBadge
import com.hanan_bhatti.cobalt.ui.components.media.TasteDivider
import com.hanan_bhatti.cobalt.ui.components.media.TasteEmpty
import com.hanan_bhatti.cobalt.ui.components.media.TasteEvidenceRow
import com.hanan_bhatti.cobalt.ui.components.media.TasteGenreGroup
import com.hanan_bhatti.cobalt.ui.components.media.TasteGroup
import com.hanan_bhatti.cobalt.ui.components.media.TasteHistoryRow
import com.hanan_bhatti.cobalt.ui.components.media.TasteIcon
import com.hanan_bhatti.cobalt.ui.components.media.TasteKeyValue
import com.hanan_bhatti.cobalt.ui.components.media.TasteMediaHero
import com.hanan_bhatti.cobalt.ui.components.media.TasteMediaRow
import com.hanan_bhatti.cobalt.ui.components.media.TastePoster
import com.hanan_bhatti.cobalt.ui.components.media.TasteReasons
import com.hanan_bhatti.cobalt.ui.components.media.TasteSavedTitles
import com.hanan_bhatti.cobalt.ui.components.media.TasteScoreCard
import com.hanan_bhatti.cobalt.ui.components.media.TasteScoreDetails
import com.hanan_bhatti.cobalt.ui.components.media.TasteSectionTitle
import com.hanan_bhatti.cobalt.ui.components.media.TasteSheet
import com.hanan_bhatti.cobalt.ui.components.media.screeningDirectionLabel
import com.hanan_bhatti.cobalt.ui.components.media.tasteDate
import com.hanan_bhatti.cobalt.ui.components.media.tasteEligibilityLabel
import com.hanan_bhatti.cobalt.ui.components.media.tasteEvidenceEffect
import com.hanan_bhatti.cobalt.ui.components.media.tasteEvidenceLabel
import com.hanan_bhatti.cobalt.ui.components.media.tasteEvidenceTitle
import com.hanan_bhatti.cobalt.ui.components.media.tasteGenreLabel
import com.hanan_bhatti.cobalt.ui.components.media.tasteGenreSummary
import com.hanan_bhatti.cobalt.ui.components.media.tasteKind
import com.hanan_bhatti.cobalt.ui.components.media.tastePoints
import com.hanan_bhatti.cobalt.ui.components.media.tasteReasons
import com.hanan_bhatti.cobalt.ui.components.media.tasteSigned
import com.hanan_bhatti.cobalt.ui.components.media.tasteSurface
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsGroup
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsIconBadge

@Composable
fun ScreeningTasteScreen(viewModel: CobaltViewModel, onNavigateBack: () -> Unit,
    initialItemId: String? = null, source: ScreeningSource = ScreeningSource.ALL) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by viewModel.screening.state.collectAsState()
    var activeChanges by remember { mutableIntStateOf(0) }
    val busy = activeChanges > 0
    val snackbar = remember { SnackbarHostState() }
    suspend fun finishChange(task: suspend () -> Unit): Boolean {
        return try { task(); true }
        catch (cancel: CancellationException) { throw cancel }
        catch (_: Exception) { false }
        finally { activeChanges-- }
    }
    fun action(message: String, task: suspend () -> Unit) {
        if (activeChanges > 0) return
        activeChanges++
        scope.launch {
            val saved = finishChange(task)
            snackbar.showSnackbar(if (saved) message else context.getString(R.string.screening_feedback_save_failed))
        }
    }
    Box(Modifier.fillMaxSize()) {
        ScreeningTasteContent(state.insights, state.error, busy, initialItemId, source, onNavigateBack,
            onRetry = viewModel.screening::refresh, onOpenTitle = viewModel::openItemById,
            onOpenMedia = { context.startActivity(Intent(context, MainActivity::class.java).putExtra("NAVIGATE_TO", "media_hub")
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)) },
            onIgnore = { evidence, ignored ->
                if (activeChanges == 0) {
                    activeChanges++
                    scope.launch {
                        val saved = finishChange {
                            check(ScreeningService.ignoreEvidence(context, evidence.id, ignored)) { "Evidence is no longer available" }
                        }
                        if (saved) {
                            val result = snackbar.showSnackbar(if (ignored) context.getString(R.string.screening_feedback_removed) else context.getString(R.string.screening_feedback_restored), context.getString(R.string.delete_undo_host_undo))
                            if (result == SnackbarResult.ActionPerformed) {
                                activeChanges++
                                val restored = finishChange { check(ScreeningService.ignoreEvidence(context, evidence.id, !ignored)) }
                                if (!restored) snackbar.showSnackbar(context.getString(R.string.screening_feedback_undo_failed))
                            }
                        } else snackbar.showSnackbar(context.getString(R.string.screening_feedback_save_failed))
                    }
                }
            },
            onClearReaction = { key -> action(context.getString(R.string.screening_feedback_thumb_cleared)) { ScreeningService.clearReaction(context, key) } },
            onRecommendAgain = { key -> action(context.getString(R.string.screening_feedback_filter_cleared)) { ScreeningService.recommendAgain(context, key) } },
            onReset = { action(context.getString(R.string.screening_feedback_reset)) { ScreeningService.resetFeedback(context) } })
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp))
    }
}

/** The presentation reads the shared snapshot; no learning or publication occurs here. */
@Composable
fun ScreeningTasteContent(snapshot: ScreeningInsights, error: String? = null, busy: Boolean = false,
    initialItemId: String? = null, source: ScreeningSource = ScreeningSource.ALL,
    onBack: () -> Unit, onRetry: () -> Unit = {}, onOpenTitle: (String) -> Unit = {}, onOpenMedia: () -> Unit = onBack,
    onIgnore: (ScreeningEvidence, Boolean) -> Unit = { _, _ -> }, onClearReaction: (String) -> Unit = {},
    onRecommendAgain: (String) -> Unit = {}, onReset: () -> Unit = {}) {
    var page by rememberSaveable(initialItemId) { mutableStateOf(if (initialItemId == null) "overview" else "why") }
    var pageStack by rememberSaveable(initialItemId) { mutableStateOf(listOf<String>()) }
    var selectedStack by rememberSaveable(initialItemId) { mutableStateOf(listOf<String?>()) }
    var selectedItem by rememberSaveable(initialItemId) { mutableStateOf(initialItemId) }
    var detail by rememberSaveable { mutableStateOf<String?>(null) }
    var genreKey by rememberSaveable { mutableStateOf<String?>(null) }
    var evidenceId by rememberSaveable { mutableStateOf<String?>(null) }
    var parentGenre by rememberSaveable { mutableStateOf<String?>(null) }
    var learningDetails by rememberSaveable { mutableStateOf(false) }
    var search by rememberSaveable { mutableStateOf("") }
    var titleFilter by rememberSaveable { mutableStateOf("all") }
    var feedbackFilter by rememberSaveable { mutableStateOf("active") }
    var resetDialog by remember { mutableStateOf(false) }
    val profile = snapshot.profile
    val overview = remember(profile) { ScreeningGenres.overview(profile.genres) }
    val titles = snapshot.titles
    val pool = remember(snapshot.ranked, source) { ScreeningRecommendationEngine.diversify(snapshot.ranked.filter { source.accepts(it.item) }) }
    val suggested = remember(pool, snapshot.publications, snapshot.signals.aliases, profile.generatedAt, source) { snapshot.let { data ->
        val last = data.publications.firstOrNull { it.source == source.name && pool.any { p ->
            p.item.id == it.itemId || p.key == (data.signals.aliases[it.key] ?: it.key)
        } }
        val lastKey = last?.key?.let { data.signals.aliases[it] ?: it }
        pool.find { it.item.id == last?.itemId || it.key == lastKey } ?:
            ScreeningRecommendationEngine.choose(pool, "insights:${ScreeningSchedule.day(data.profile.generatedAt)}:${source.name}")
    } }
    val title = titles.find { t -> t.copies.any { it.id == selectedItem } }
    val current = if (selectedItem == null) suggested else pool.find { it.key == title?.key }
    val selectedTitle = title ?: if (selectedItem == null) titles.find { it.key == current?.key } else null
    fun signal(t: ScreeningCanonicalTitle) = snapshot.signalsByKey.getValue(t.key)
    val outsideSource = ScreeningRecommendationReason(R.string.screening_source_outside, listOf(stringResource(source.labelRes)))
    fun eligibility(t: ScreeningCanonicalTitle) = if (!source.accepts(t.item))
        ScreeningEligibility(false, outsideSource)
        else snapshot.eligibilityByKey.getValue(t.key)
    val selectedSignal = selectedTitle?.let(::signal)
    val state = selectedTitle?.let(::eligibility)
    val blocked = snapshot.blockedTitles
    val latestPublication = snapshot.publications.firstOrNull { p -> selectedTitle != null &&
        (p.itemId == selectedTitle.item.id || (snapshot.signals.aliases[p.key] ?: p.key) == selectedTitle.key) }
    val evidence = profile.evidence.find { it.id == evidenceId }
    val genre = profile.genres.find { it.key == genreKey }

    fun go(destination: String, itemId: String? = selectedItem) {
        if (page != destination) {
            pageStack = pageStack + page
            selectedStack = selectedStack + selectedItem
            selectedItem = itemId
            page = destination
        }
    }
    fun back() {
        if (pageStack.isEmpty()) onBack()
        else {
            page = pageStack.last(); pageStack = pageStack.dropLast(1)
            selectedItem = selectedStack.last(); selectedStack = selectedStack.dropLast(1)
        }
    }
    fun showEvidence(e: ScreeningEvidence, fromGenre: Boolean = false) {
        parentGenre = if (fromGenre) genreKey else null
        evidenceId = e.id; learningDetails = false; detail = "evidence"
    }
    fun closeDetail() { detail = null; parentGenre = null; learningDetails = false }
    fun backToGenre() {
        genreKey = parentGenre; parentGenre = null; detail = "genre"; learningDetails = false
    }
    androidx.activity.compose.BackHandler(enabled = pageStack.isNotEmpty() && detail == null, onBack = ::back)
    val heading = when (page) {
        "others" -> stringResource(R.string.screening_taste_other_genres); "feedback" -> stringResource(R.string.screening_pick_feedback_heading); "why" -> stringResource(R.string.screening_taste_why_this_pick)
        "history" -> stringResource(R.string.screening_taste_learning_history); "hidden" -> stringResource(R.string.screening_taste_hidden_titles); else -> stringResource(R.string.screening_taste_recommendation_insights)
    }
    val subtitle = when (page) {
        "others" -> stringResource(R.string.screening_taste_every_genre_stays_part_of_your_taste)
        "feedback" -> stringResource(R.string.screening_taste_what_shapes_your_next_pick)
        "why" -> stringResource(R.string.screening_taste_the_reasons_behind_this_suggestion)
        "history" -> stringResource(R.string.screening_taste_your_recent_feedback_changes)
        "hidden" -> stringResource(R.string.screening_taste_review_titles_you_have_skipped)
        else -> stringResource(R.string.screening_taste_genres_titles_and_recommendation_feedback)
    }

    if (page == "titles") TasteSavedTitles(titles.map { it to eligibility(it) }, source, search, { search = it },
        titleFilter, { titleFilter = it }, ::back, { go("why", it) })
    else NoteSettingsPage(heading, subtitle, ::back, itemSpacing = 24.dp, actions = {
        IconButton(onClick = { detail = "help" }) { TasteIcon(R.drawable.ic_custom_info, description = stringResource(R.string.screening_taste_about_your_taste)) }
    }) {
        if (error != null) item {
            TasteGroup { Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(error, style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = onRetry) { Text(stringResource(R.string.screening_taste_screen_try_again)) }
            } }
        }
        when (page) {
            "overview" -> {
                item {
                    TasteSectionTitle(stringResource(R.string.screening_taste_explore))
                    com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsGroup {
                        ExpressiveSettingsNavigationItem(stringResource(com.hanan_bhatti.cobalt.R.string.settings_nav_saved_titles), { go("titles") },
                            subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.screening_taste_screen_subtitle_review_eligibility_and_why_a_title_is_suggested), trailingBadge = titles.size.toString(),
                            leadingIcon = { com.hanan_bhatti.cobalt.ui.components.settings.SettingsIconBadge(R.drawable.ic_custom_movie) }, compact = true)
                        ExpressiveSettingsNavigationItem(stringResource(com.hanan_bhatti.cobalt.R.string.nav_screening_taste_screen_your_feedback), { go("feedback") },
                            subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.screening_taste_screen_subtitle_ratings_reactions_and_excluded_activity), trailingBadge = profile.evidence.size.toString(),
                            leadingIcon = { com.hanan_bhatti.cobalt.ui.components.settings.SettingsIconBadge(R.drawable.ic_widget_feedback) }, compact = true)
                        ExpressiveSettingsNavigationItem(stringResource(com.hanan_bhatti.cobalt.R.string.nav_screening_taste_screen_hidden_titles), { go("hidden") },
                            subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.screening_taste_screen_subtitle_review_skipped_suggestions_and_allow_them_again), trailingBadge = blocked.size.toString(),
                            leadingIcon = { com.hanan_bhatti.cobalt.ui.components.settings.SettingsIconBadge(R.drawable.ic_widget_hidden_titles) }, compact = true)
                        ExpressiveSettingsNavigationItem(stringResource(com.hanan_bhatti.cobalt.R.string.nav_screening_taste_screen_learning_history), { go("history") },
                            subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.screening_taste_screen_subtitle_see_changes_to_recommendation_feedback), trailingBadge = snapshot.history.size.toString(),
                            leadingIcon = { com.hanan_bhatti.cobalt.ui.components.settings.SettingsIconBadge(R.drawable.ic_custom_history) }, compact = true)
                    }
                }
                item { TasteSectionTitle(stringResource(R.string.screening_taste_your_genres)) }
                if (overview.visible.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Text(if (profile.titleCount == 0) stringResource(R.string.screening_taste_no_taste_feedback_yet) else
                                pluralStringResource(R.plurals.screening_taste_title_count, profile.titleCount, profile.titleCount),
                                Modifier.padding(horizontal = 8.dp), style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            TasteGenreGroup(overview.visible) { genreKey = it; detail = "genre"; learningDetails = false }
                        }
                    }
                    if (overview.others.isNotEmpty()) item {
                        ExpressiveSettingsNavigationItem(stringResource(com.hanan_bhatti.cobalt.R.string.nav_screening_taste_screen_others), { go("others") }, trailingBadge = overview.others.size.toString(),
                            leadingIcon = { TasteIcon(R.drawable.ic_custom_bar_chart) })
                    }
                } else item {
                    TasteEmpty(if (profile.titleCount == 0) stringResource(R.string.screening_taste_your_taste_starts_here) else stringResource(R.string.screening_taste_no_genres_to_show_yet),
                        if (profile.titleCount == 0) stringResource(R.string.screening_taste_rate_a_saved_title_or_give_a) else
                            stringResource(R.string.screening_taste_your_feedback_is_saved_genre_information_is),
                        if (titles.isEmpty()) stringResource(R.string.screening_taste_open_media) else stringResource(R.string.screening_taste_review_a_saved_title),
                        { if (titles.isEmpty()) onOpenMedia() else go("titles") })
                }
                if (suggested != null) {
                    item { TasteSectionTitle(stringResource(R.string.screening_taste_your_next_pick)) }
                    item { TasteGroup { TasteMediaRow(suggested.item, suggested.reason?.text(androidx.compose.ui.platform.LocalContext.current).orEmpty(), {
                        go("why", suggested.item.id)
                    }) } }
                }
                val recent = profile.evidence.filter { it.active && !it.ignored }.sortedByDescending { it.at ?: 0L }.take(3)
                if (recent.isNotEmpty()) {
                    item { TasteSectionTitle(stringResource(R.string.screening_taste_recent_feedback)) }
                    item { TasteGroup { recent.forEachIndexed { index, e ->
                        TasteEvidenceRow(e, titles.find { it.key == e.key }?.item, { showEvidence(e) })
                        if (index != recent.lastIndex) TasteDivider()
                    } } }
                }
                item { ExpressiveSettingsNavigationItem(stringResource(com.hanan_bhatti.cobalt.R.string.nav_screening_taste_screen_see_all_feedback), { go("feedback") },
                    subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.screening_taste_screen_subtitle_review_and_adjust_your_feedback), leadingIcon = { TasteIcon(R.drawable.ic_widget_feedback) }) }
            }
            "others" -> {
                items(overview.others.chunked(6), key = { it.first().key }) { entries ->
                    TasteGenreGroup(entries) { genreKey = it; detail = "genre"; learningDetails = false }
                }
            }
            "feedback" -> {
                item {
                    androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf("active" to R.string.screening_taste_active, "all" to R.string.screening_taste_all_feedback)) { (key, label) ->
                            FilterChip(selected = feedbackFilter == key, onClick = { feedbackFilter = key }, label = { Text(stringResource(label)) })
                        }
                    }
                }
                val feedback = profile.evidence.filter { feedbackFilter == "all" || (it.active && !it.ignored) }
                    .sortedWith(compareByDescending<ScreeningEvidence> { it.at ?: 0L }.thenBy { it.id })
                if (feedback.isEmpty()) item {
                    TasteEmpty(stringResource(R.string.screening_taste_no_active_feedback), stringResource(R.string.screening_taste_your_ratings_and_reactions_will_appear_here),
                        if (profile.evidence.isEmpty()) stringResource(R.string.screening_taste_review_a_saved_title) else stringResource(R.string.screening_taste_show_all_feedback),
                        { if (profile.evidence.isEmpty()) go("titles") else feedbackFilter = "all" })
                }
                items(feedback.chunked(8), key = { it.first().id }) { entries ->
                    TasteGroup { entries.forEachIndexed { index, e ->
                        TasteEvidenceRow(e, titles.find { it.key == e.key }?.item, { showEvidence(e) })
                        if (index != entries.lastIndex) TasteDivider()
                    } }
                }
                if (blocked.isNotEmpty()) item { ExpressiveSettingsNavigationItem(stringResource(com.hanan_bhatti.cobalt.R.string.nav_screening_taste_screen_hidden_titles), { go("hidden") },
                    trailingBadge = blocked.size.toString(), subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.screening_taste_screen_subtitle_review_skipped_suggestions), leadingIcon = { TasteIcon(R.drawable.ic_widget_hidden_titles) }) }
                if (snapshot.history.isNotEmpty()) item { ExpressiveSettingsNavigationItem(stringResource(com.hanan_bhatti.cobalt.R.string.nav_screening_taste_screen_learning_history), { go("history") },
                    subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.screening_taste_screen_subtitle_your_recent_changes), leadingIcon = { TasteIcon(R.drawable.ic_custom_history) }) }
                item {
                    ExpressiveSettingsActionItem(
                        title = stringResource(com.hanan_bhatti.cobalt.R.string.nav_screening_taste_screen_reset_feedback),
                        actionLabel = stringResource(R.string.settings_action_reset),
                        onClick = { resetDialog = true },
                        destructive = true,
                        enabled = !busy,
                        subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.screening_taste_screen_subtitle_keep_saved_ratings_and_progress),
                        leadingIcon = { TasteIcon(R.drawable.ic_custom_undo) }
                    )
                }
            }
            "history" -> {
                if (snapshot.history.isEmpty()) item { Text(stringResource(R.string.screening_taste_screen_no_learning_history_yet_feedback_changes_will_appear_he), style = MaterialTheme.typography.bodyMedium) }
                items(snapshot.history.chunked(6), key = { it.first().id }) { entries ->
                    TasteGroup { entries.forEachIndexed { index, c -> TasteHistoryRow(c); if (index != entries.lastIndex) TasteDivider() } }
                }
            }
            "hidden" -> {
                if (blocked.isEmpty()) item { Text(stringResource(R.string.screening_taste_screen_no_hidden_titles_suggestions_you_hide_will_appear_here), style = MaterialTheme.typography.bodyMedium) }
                items(blocked, key = { it.key }) { t ->
                    TasteGroup { TasteMediaRow(t.item, tasteKind(t.item), { go("why", t.item.id) },
                        tasteEligibilityLabel(eligibility(t))) }
                }
            }
            "why" -> {
                if (selectedTitle != null) item { TasteMediaHero(selectedTitle.item) { onOpenTitle(selectedTitle.item.id) } }
                else item { TasteEmpty(stringResource(R.string.screening_taste_no_suggestion_available), stringResource(R.string.screening_taste_browse_your_saved_titles_to_inspect_another)) }
                if (state != null && !state.eligible) item {
                    TasteGroup { Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        TasteBadge(tasteEligibilityLabel(state))
                        Text(state.reason.text(LocalContext.current), style = MaterialTheme.typography.bodyLarge)
                        state.until?.let { TasteKeyValue(stringResource(R.string.screening_detail_skipped_until), tasteDate(it)) }
                        if (selectedSignal?.notInterested == true || (selectedSignal?.suppressedUntil ?: 0L) > profile.generatedAt)
                            FilledTonalButton(onClick = { onRecommendAgain(selectedTitle.key) }, enabled = !busy,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(R.string.screening_taste_screen_recommend_again)) }
                    } }
                }
                if (current != null) {
                    item { TasteSectionTitle(stringResource(R.string.screening_taste_why_it_fits)) }
                    item { TasteReasons(tasteReasons(current)) }
                    item { TasteScoreCard(ScreeningScoreTrace.from(current)) { detail = "score" } }
                }
                if (latestPublication != null) item {
                    ExpressiveSettingsNavigationItem(stringResource(com.hanan_bhatti.cobalt.R.string.nav_screening_taste_screen_last_suggestion), { detail = "publication"; learningDetails = false },
                        subtitle = stringResource(R.string.screening_history_surface_date, tasteSurface(latestPublication.surface), tasteDate(latestPublication.at)),
                        leadingIcon = { TasteIcon(R.drawable.ic_custom_history) })
                }
                item { ExpressiveSettingsNavigationItem(stringResource(com.hanan_bhatti.cobalt.R.string.settings_nav_saved_titles), { go("titles") },
                    subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.screening_taste_screen_subtitle_check_another_movie_or_show), leadingIcon = { TasteIcon(R.drawable.ic_custom_search) }) }
            }
        }
    }

    when (detail) {
        "genre" -> if (genre != null) TasteSheet(tasteGenreLabel(genre.key), ::closeDetail) {
            TasteBadge(screeningDirectionLabel(genre.direction))
            Text(pluralStringResource(com.hanan_bhatti.cobalt.R.plurals.screening_taste_based_on, genre.titleCount, genre.titleCount),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val entries = profile.evidence.filter { genre.key in it.genres }
            if (entries.isEmpty()) Text(stringResource(R.string.screening_taste_screen_no_feedback_for_this_genre_yet), style = MaterialTheme.typography.bodyMedium)
            else TasteGroup { entries.forEachIndexed { index, e ->
                TasteEvidenceRow(e, titles.find { it.key == e.key }?.item, { showEvidence(e, true) })
                if (index != entries.lastIndex) TasteDivider()
            } }
            TextButton(onClick = { learningDetails = !learningDetails }) { Text(stringResource(R.string.screening_taste_screen_learning_details)) }
            if (learningDetails) {
                TasteKeyValue(stringResource(R.string.screening_detail_learned_weight), genre.weight?.let(::tasteSigned) ?: stringResource(R.string.screening_detail_no_estimate))
                TasteKeyValue(stringResource(R.string.screening_detail_evidence_amount), tastePoints(genre.evidenceAmount))
            }
        }
        "evidence" -> if (evidence != null) TasteSheet(stringResource(R.string.screening_pick_feedback_heading), ::closeDetail,
            if (parentGenre != null) ({ backToGenre() }) else null) {
            val item = titles.find { it.key == evidence.key }?.item
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                if (item != null) TastePoster(item, 56.dp, 80.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(tasteEvidenceTitle(evidence), style = MaterialTheme.typography.titleLarge,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                    TasteBadge(tasteEvidenceLabel(evidence))
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.screening_taste_screen_what_this_changes), style = MaterialTheme.typography.titleMedium)
                Text(tasteEvidenceEffect(evidence), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TasteGroup { Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                TasteKeyValue(stringResource(R.string.screening_publication_source), tasteSurface(evidence.origin))
                TasteKeyValue(stringResource(R.string.screening_detail_recorded), tasteDate(evidence.at))
            } }
            TextButton(onClick = { learningDetails = !learningDetails }) { Text(stringResource(R.string.screening_taste_screen_learning_details)) }
            if (learningDetails) {
                TasteKeyValue(stringResource(R.string.screening_detail_current_influence), tasteSigned(evidence.influence))
                TasteKeyValue(stringResource(R.string.screening_detail_evidence_amount), tastePoints(evidence.amount))
                if (evidence.genres.isNotEmpty()) Text(tasteGenreSummary(evidence.genres), style = MaterialTheme.typography.bodyMedium)
            }
            if (evidence.kind == ScreeningEvidenceKind.RATING || evidence.kind == ScreeningEvidenceKind.RESPONSE) {
                val rating = evidence.kind == ScreeningEvidenceKind.RATING
                Button(onClick = { onIgnore(evidence, !evidence.ignored) }, enabled = !busy,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(if (evidence.ignored) if (rating) stringResource(R.string.screening_taste_use_rating_again) else stringResource(R.string.screening_taste_use_response_again)
                        else if (rating) stringResource(R.string.screening_taste_ignore_rating) else stringResource(R.string.screening_taste_ignore_response))
                }
            } else if (evidence.active && evidence.kind in setOf(ScreeningEvidenceKind.LIKE, ScreeningEvidenceKind.DISLIKE)) {
                Button(onClick = { onClearReaction(evidence.key) }, enabled = !busy,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(R.string.screening_taste_screen_clear_thumb)) }
            }
            evidence.itemId?.let { id -> TextButton(onClick = { onOpenTitle(id) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(R.string.screening_taste_screen_open_saved_title)) } }
        }
        "score" -> if (current != null) TasteSheet(stringResource(R.string.screening_taste_score_breakdown), ::closeDetail) {
            TasteScoreDetails(ScreeningScoreTrace.from(current))
        }
        "publication" -> if (latestPublication != null) TasteSheet(stringResource(R.string.screening_taste_last_suggestion), ::closeDetail) {
            Text(latestPublication.title.ifBlank { stringResource(R.string.screening_evidence_missing_title) }, style = MaterialTheme.typography.titleLarge,
                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
            latestPublication.reason?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
            TasteGroup { Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                TasteKeyValue(stringResource(R.string.screening_detail_where), tasteSurface(latestPublication.surface))
                TasteKeyValue(stringResource(R.string.screening_detail_when), tasteDate(latestPublication.at))
                TasteKeyValue(stringResource(R.string.screening_publication_source), ScreeningSource.entries.firstOrNull { it.name == latestPublication.source }?.let { stringResource(it.labelRes) } ?: latestPublication.source)
            } }
            Text(stringResource(R.string.screening_taste_screen_this_is_the_explanation_saved_with_that_suggestion), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (latestPublication.trace != null) {
                TextButton(onClick = { learningDetails = !learningDetails }) { Text(stringResource(R.string.screening_taste_screen_score_details)) }
                if (learningDetails) TasteScoreDetails(latestPublication.trace)
            } else Text(stringResource(R.string.screening_taste_screen_no_score_details_were_recorded), style = MaterialTheme.typography.bodyMedium)
        }
        "help" -> TasteSheet(stringResource(R.string.screening_taste_how_your_taste_works), ::closeDetail) {
            Text(stringResource(R.string.screening_taste_screen_your_ratings_thumbs_and_screening_responses_guide_your),
                style = MaterialTheme.typography.bodyLarge)
            Text(stringResource(R.string.screening_taste_screen_opening_a_title_or_leaving_a_question_unanswered_adds_n),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TasteGroup { Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                TasteKeyValue(stringResource(R.string.screening_detail_taste_profile), stringResource(R.string.screening_detail_shared_across_saved_media))
                TasteKeyValue(stringResource(R.string.screening_detail_question_history), stringResource(R.string.screening_detail_up_to_180_days_500_responses))
                TasteKeyValue(stringResource(R.string.screening_detail_recorded_changes), stringResource(R.string.screening_detail_latest_200_changes))
            } }
            Text(stringResource(R.string.screening_taste_screen_dates_are_shown_only_when_recorded_reset_clears_screeni),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (resetDialog) AlertDialog(onDismissRequest = { resetDialog = false }, title = { Text(stringResource(R.string.screening_taste_screen_reset_feedback)) },
        text = { Text(stringResource(R.string.screening_taste_screen_clear_your_screening_thumbs_and_question_responses_your)) },
        confirmButton = { TextButton(onClick = { resetDialog = false; onReset() }, enabled = !busy) { Text(stringResource(R.string.screening_taste_screen_clear_screening_feedback)) } },
        dismissButton = { TextButton(onClick = { resetDialog = false }) { Text(stringResource(R.string.screening_taste_screen_keep_feedback)) } })
}
