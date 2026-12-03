package com.hanan_bhatti.cobalt.ui.screens.screening

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected as semanticsSelected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.hanan_bhatti.cobalt.MainActivity
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.media.recommendation.*
import com.hanan_bhatti.cobalt.ui.components.common.CollapsibleTopBar
import com.hanan_bhatti.cobalt.ui.components.common.LocalCobaltBlurSettings
import com.hanan_bhatti.cobalt.ui.components.common.LocalCobaltHazeState
import com.hanan_bhatti.cobalt.ui.components.common.cobaltGlassContainer
import com.hanan_bhatti.cobalt.ui.components.common.cobaltHazeSource
import com.hanan_bhatti.cobalt.ui.components.common.rememberCobaltBlurEnabled
import com.hanan_bhatti.cobalt.ui.components.common.rememberCollapsibleTopBarState
import dev.chrisbanes.haze.HazeState
import com.hanan_bhatti.cobalt.ui.components.media.*
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsActionItem
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsGroup
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsNavigationItem
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsGroupLabel
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsIconBadge
import com.hanan_bhatti.cobalt.ui.components.settings.connectedPillShape
import com.hanan_bhatti.cobalt.ui.viewmodel.CobaltViewModel
import com.hanan_bhatti.cobalt.util.HapticManager
import com.hanan_bhatti.cobalt.widget.ScreeningSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun ScreeningTasteScreen(
    viewModel: CobaltViewModel,
    onNavigateBack: () -> Unit,
    initialItemId: String? = null,
    source: ScreeningSource = ScreeningSource.ALL,
    onBrowsePicks: ((String?, ScreeningSource) -> Unit)? = null,
    onOpenMedia: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by viewModel.screening.state.collectAsState()
    var activeChanges by remember { mutableIntStateOf(0) }
    val busy = activeChanges > 0
    val snackbar = remember { SnackbarHostState() }

    suspend fun finishChange(task: suspend () -> Unit): Boolean {
        return try {
            task()
            true
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            false
        } finally {
            activeChanges--
        }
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
        ScreeningTasteContent(
            snapshot = state.insights,
            error = state.error,
            busy = busy,
            initialItemId = initialItemId,
            source = source,
            onBack = onNavigateBack,
            onRetry = viewModel.screening::refresh,
            onOpenTitle = viewModel::openItemById,
            onOpenMedia = onOpenMedia ?: {
                context.startActivity(
                    Intent(context, MainActivity::class.java)
                        .putExtra("NAVIGATE_TO", "media_hub")
                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                )
            },
            onBrowsePicks = onBrowsePicks,
            onIgnore = { evidence, ignored ->
                if (activeChanges == 0) {
                    activeChanges++
                    scope.launch {
                        val saved = finishChange {
                            check(ScreeningService.ignoreEvidence(context, evidence.id, ignored)) { "Evidence is no longer available" }
                        }
                        if (saved) {
                            val result = snackbar.showSnackbar(
                                if (ignored) context.getString(R.string.screening_feedback_removed) else context.getString(R.string.screening_feedback_restored),
                                context.getString(R.string.delete_undo_host_undo)
                            )
                            if (result == SnackbarResult.ActionPerformed) {
                                activeChanges++
                                val restored = finishChange { check(ScreeningService.ignoreEvidence(context, evidence.id, !ignored)) }
                                if (!restored) snackbar.showSnackbar(context.getString(R.string.screening_feedback_undo_failed))
                            }
                        } else {
                            snackbar.showSnackbar(context.getString(R.string.screening_feedback_save_failed))
                        }
                    }
                }
            },
            onClearReaction = { key -> action(context.getString(R.string.screening_feedback_thumb_cleared)) { ScreeningService.clearReaction(context, key) } },
            onRecommendAgain = { key -> action(context.getString(R.string.screening_feedback_filter_cleared)) { ScreeningService.recommendAgain(context, key) } },
            onReset = { action(context.getString(R.string.screening_feedback_reset)) { ScreeningService.resetFeedback(context) } }
        )
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp))
    }
}

/**
 * Horizontal-swipe 3-tab presentation (Profile, Titles, Activity) with spring-physics
 * tab switcher and Cobalt's grouped settings layout.
 */
@Composable
fun ScreeningTasteContent(
    snapshot: ScreeningInsights,
    error: String? = null,
    busy: Boolean = false,
    initialItemId: String? = null,
    source: ScreeningSource = ScreeningSource.ALL,
    onBack: () -> Unit,
    onRetry: () -> Unit = {},
    onOpenTitle: (String) -> Unit = {},
    onOpenMedia: () -> Unit = onBack,
    onBrowsePicks: ((String?, ScreeningSource) -> Unit)? = null,
    onIgnore: (ScreeningEvidence, Boolean) -> Unit = { _, _ -> },
    onClearReaction: (String) -> Unit = {},
    onRecommendAgain: (String) -> Unit = {},
    onReset: () -> Unit = {}
) {
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()

    val pagerState = rememberPagerState(
        initialPage = if (initialItemId != null) 1 else 0,
        pageCount = { 3 }
    )
    var selectedItem by rememberSaveable(initialItemId) { mutableStateOf(initialItemId) }
    var detail by rememberSaveable(initialItemId) { mutableStateOf(if (initialItemId != null) "title" else null) }
    var genreKey by rememberSaveable { mutableStateOf<String?>(null) }
    var evidenceId by rememberSaveable { mutableStateOf<String?>(null) }
    var parentGenre by rememberSaveable { mutableStateOf<String?>(null) }
    var learningDetails by rememberSaveable { mutableStateOf(false) }
    var showScoreDetails by rememberSaveable { mutableStateOf(false) }
    var showPublicationDetails by rememberSaveable { mutableStateOf(false) }
    var showAllGenres by rememberSaveable { mutableStateOf(false) }
    var search by rememberSaveable { mutableStateOf("") }
    var titleFilter by rememberSaveable { mutableStateOf("all") }
    var activityFilter by rememberSaveable { mutableStateOf("active") }
    var resetDialog by remember { mutableStateOf(false) }

    LaunchedEffect(pagerState.currentPage) {
        if (pagerState.currentPage != 1) focus.clearFocus()
    }

    val profile = snapshot.profile
    val overview = remember(profile) { ScreeningGenres.overview(profile.genres) }
    val titles = snapshot.titles
    val pool = remember(snapshot.ranked, source) { ScreeningRecommendationEngine.diversify(snapshot.ranked.filter { source.accepts(it.item) }) }
    val suggested = remember(pool, snapshot.publications, snapshot.signals.aliases, profile.generatedAt, source) {
        snapshot.let { data ->
            val last = data.publications.firstOrNull {
                it.source == source.name && pool.any { p ->
                    p.item.id == it.itemId || p.key == (data.signals.aliases[it.key] ?: it.key)
                }
            }
            val lastKey = last?.key?.let { data.signals.aliases[it] ?: it }
            pool.find { it.item.id == last?.itemId || it.key == lastKey }
                ?: ScreeningRecommendationEngine.choose(pool, "insights:${ScreeningSchedule.day(data.profile.generatedAt)}:${source.name}")
        }
    }

    val title = titles.find { t -> t.copies.any { it.id == selectedItem } }
    val current = if (selectedItem == null) suggested else pool.find { it.key == title?.key }
    val selectedTitle = title ?: if (selectedItem == null) titles.find { it.key == current?.key } else null
    fun signal(t: ScreeningCanonicalTitle) = snapshot.signalsByKey.getValue(t.key)
    val outsideSource = ScreeningRecommendationReason(R.string.screening_source_outside, listOf(stringResource(source.labelRes)))
    fun eligibility(t: ScreeningCanonicalTitle) = if (!source.accepts(t.item))
        ScreeningEligibility(false, outsideSource)
    else snapshot.eligibilityByKey.getValue(t.key)

    val selectedSignal = selectedTitle?.let(::signal)
    val selectedEligibility = selectedTitle?.let(::eligibility)
    val blocked = snapshot.blockedTitles
    val latestPublication = snapshot.publications.firstOrNull { p ->
        selectedTitle != null &&
            (p.itemId == selectedTitle.item.id || (snapshot.signals.aliases[p.key] ?: p.key) == selectedTitle.key)
    }
    val evidence = profile.evidence.find { it.id == evidenceId }
    val genre = profile.genres.find { it.key == genreKey }

    val titleEntries = remember(titles, source, snapshot.eligibilityByKey) {
        titles.map { it to eligibility(it) }
    }
    val filteredTitles = remember(titleEntries, search, titleFilter) {
        titleEntries.filter { (t, state) ->
            t.item.title.contains(search.trim(), ignoreCase = true) &&
                (titleFilter == "all" || if (titleFilter == "ready") state.eligible else !state.eligible)
        }
    }

    fun openTitle(itemId: String) {
        focus.clearFocus()
        selectedItem = itemId
        showScoreDetails = false
        showPublicationDetails = false
        detail = "title"
    }

    fun showEvidence(e: ScreeningEvidence, fromGenre: Boolean = false) {
        parentGenre = if (fromGenre) genreKey else null
        evidenceId = e.id
        learningDetails = false
        detail = "evidence"
    }

    fun closeDetail() {
        detail = null
        parentGenre = null
        learningDetails = false
        showScoreDetails = false
        showPublicationDetails = false
    }

    fun backToGenre() {
        genreKey = parentGenre
        parentGenre = null
        detail = "genre"
        learningDetails = false
    }

    BackHandler(enabled = detail != null) {
        if (detail == "evidence" && parentGenre != null) backToGenre() else closeDetail()
    }

    val profileListState = rememberLazyListState()
    val titlesListState = rememberLazyListState()
    val activityListState = rememberLazyListState()
    val activeListState = when (pagerState.currentPage) {
        1 -> titlesListState
        2 -> activityListState
        else -> profileListState
    }
    val bar = rememberCollapsibleTopBarState(activeListState, maxHeight = 148.dp)
    val headerHeight = with(LocalDensity.current) { bar.heightPx.toDp() }
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val pageHazeState = remember { HazeState() }
    val blurSettings = LocalCobaltBlurSettings.current
    val useBlur = rememberCobaltBlurEnabled(blurSettings)

    CompositionLocalProvider(LocalCobaltHazeState provides pageHazeState) {
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .cobaltGlassContainer(blurSettings)
                .nestedScroll(bar.nestedScrollConnection)
        ) {
            val horizontalPadding = if (maxWidth < 360.dp) 16.dp else 20.dp
            val contentMaxWidth = if (maxWidth >= 640.dp) 720.dp else Dp.Unspecified

            Box(
                Modifier
                    .fillMaxSize()
                    .cobaltHazeSource(state = pageHazeState, enabled = useBlur)
                    .background(MaterialTheme.colorScheme.background)
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    Column(
                        Modifier
                            .then(if (contentMaxWidth != Dp.Unspecified) Modifier.widthIn(max = contentMaxWidth) else Modifier)
                            .fillMaxSize()
                            .padding(top = headerHeight)
                    ) {
                        TasteSpringTabBar(
                            pagerState = pagerState,
                            onSelectTab = { index ->
                                focus.clearFocus()
                                scope.launch {
                                    pagerState.animateScrollToPage(
                                        page = index,
                                        animationSpec = spring(dampingRatio = 0.78f, stiffness = 380f)
                                    )
                                }
                            },
                            modifier = Modifier.padding(horizontal = horizontalPadding, vertical = 8.dp)
                        )

                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier.weight(1f).fillMaxWidth().testTag("taste_pager")
                        ) { page ->
                            when (page) {
                                0 -> LazyColumn(
                                    state = profileListState,
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(start = horizontalPadding, end = horizontalPadding, top = 8.dp, bottom = bottomInset + 24.dp),
                                    verticalArrangement = Arrangement.spacedBy(20.dp)
                                ) {
                        if (error != null) {
                            item {
                                ExpressiveSettingsGroup {
                                    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                                        Row(
                                            Modifier.fillMaxWidth().padding(16.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Text(error, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                            TextButton(onClick = onRetry) { Text(stringResource(R.string.screening_taste_screen_try_again)) }
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            Column {
                                SettingsGroupLabel(stringResource(R.string.screening_taste_your_genres))
                                if (overview.visible.isNotEmpty()) {
                                    TasteGenreGroup(
                                        visibleGenres = overview.visible,
                                        extraGenres = overview.others,
                                        expanded = showAllGenres,
                                        onToggleExpand = { showAllGenres = !showAllGenres },
                                        onGenre = {
                                            genreKey = it
                                            detail = "genre"
                                            learningDetails = false
                                        }
                                    )
                                } else {
                                    TasteEmpty(
                                        title = if (profile.titleCount == 0) stringResource(R.string.screening_taste_your_taste_starts_here)
                                        else stringResource(R.string.screening_taste_no_genres_to_show_yet),
                                        message = if (profile.titleCount == 0) stringResource(R.string.screening_taste_rate_a_saved_title_or_give_a)
                                        else stringResource(R.string.screening_taste_your_feedback_is_saved_genre_information_is),
                                        action = if (titles.isEmpty()) stringResource(R.string.screening_taste_open_media)
                                        else stringResource(R.string.screening_taste_review_a_saved_title),
                                        onAction = {
                                            if (titles.isEmpty()) onOpenMedia()
                                            else scope.launch { pagerState.animateScrollToPage(1) }
                                        }
                                    )
                                }
                            }
                        }

                        if (suggested != null) {
                            item {
                                Column {
                                    TasteSectionTitle(
                                        title = stringResource(R.string.screening_taste_your_next_pick),
                                        action = if (onBrowsePicks != null) stringResource(R.string.screening_nav_browse_picks) else null,
                                        onAction = onBrowsePicks?.let { browse -> { browse(suggested.item.id, source) } }
                                    )
                                    ExpressiveSettingsGroup {
                                        TasteMediaRow(
                                            item = suggested.item,
                                            subtitle = suggested.reason?.text(context).orEmpty(),
                                            onClick = { openTitle(suggested.item.id) },
                                            badge = stringResource(R.string.screening_taste_inspect_why),
                                            shape = connectedPillShape(0, 1)
                                        )
                                    }
                                }
                            }
                        }

                        val recent = profile.evidence.filter { it.active && !it.ignored }.sortedByDescending { it.at ?: 0L }.take(3)
                        if (recent.isNotEmpty()) {
                            item {
                                Column {
                                    TasteSectionTitle(
                                        title = stringResource(R.string.screening_taste_recent_feedback),
                                        action = stringResource(R.string.screening_taste_see_all),
                                        onAction = {
                                            activityFilter = "active"
                                            scope.launch { pagerState.animateScrollToPage(2) }
                                        }
                                    )
                                    ExpressiveSettingsGroup {
                                        recent.forEachIndexed { index, e ->
                                            TasteEvidenceRow(
                                                evidence = e,
                                                item = titles.find { it.key == e.key }?.item,
                                                shape = connectedPillShape(index, recent.size)
                                            ) { showEvidence(e) }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    1 -> LazyColumn(
                        state = titlesListState,
                        modifier = Modifier.fillMaxSize().imePadding(),
                        contentPadding = PaddingValues(start = horizontalPadding, end = horizontalPadding, top = 8.dp, bottom = bottomInset + 24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                TasteSearchField(search = search, onSearch = { search = it })
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(
                                        listOf(
                                            "all" to R.string.screening_details_all,
                                            "ready" to R.string.screening_eligibility_ready,
                                            "excluded" to R.string.screening_badge_excluded
                                        )
                                    ) { (key, label) ->
                                        FilterChip(
                                            selected = titleFilter == key,
                                            onClick = { titleFilter = key },
                                            label = { Text(stringResource(label)) }
                                        )
                                    }
                                }
                            }
                        }

                        if (filteredTitles.isEmpty()) {
                            item {
                                TasteEmpty(
                                    title = if (search.isBlank()) stringResource(R.string.screening_details_no_titles_here) else stringResource(R.string.screening_details_no_matching_titles),
                                    message = if (search.isBlank()) stringResource(R.string.screening_details_try_another_filter_or_save_a_movie) else stringResource(R.string.screening_details_try_another_title_or_clear_your_search),
                                    action = if (search.isNotBlank()) stringResource(R.string.screening_details_clear_search) else stringResource(R.string.screening_details_show_all_titles),
                                    onAction = { search = ""; titleFilter = "all" }
                                )
                            }
                        } else {
                            item {
                                ExpressiveSettingsGroup {
                                    filteredTitles.forEachIndexed { index, (t, state) ->
                                        TasteMediaRow(
                                            item = t.item,
                                            subtitle = tasteKind(t.item),
                                            onClick = { openTitle(t.item.id) },
                                            badge = tasteEligibilityLabel(state),
                                            shape = connectedPillShape(index, filteredTitles.size)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    else -> LazyColumn(
                        state = activityListState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = horizontalPadding, end = horizontalPadding, top = 8.dp, bottom = bottomInset + 24.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(
                                    listOf(
                                        "active" to R.string.screening_taste_filter_active,
                                        "all" to R.string.screening_taste_filter_all,
                                        "hidden" to R.string.screening_taste_filter_hidden,
                                        "history" to R.string.screening_taste_filter_history
                                    ),
                                    key = { it.first }
                                ) { (key, labelRes) ->
                                    val label = if (key == "hidden" && blocked.isNotEmpty()) {
                                        "${stringResource(labelRes)} (${blocked.size})"
                                    } else {
                                        stringResource(labelRes)
                                    }
                                    FilterChip(
                                        selected = activityFilter == key,
                                        onClick = { activityFilter = key },
                                        label = { Text(label) }
                                    )
                                }
                            }
                        }

                        when (activityFilter) {
                            "hidden" -> {
                                if (blocked.isEmpty()) {
                                    item {
                                        TasteEmpty(
                                            title = stringResource(R.string.screening_taste_empty_hidden_title),
                                            message = stringResource(R.string.screening_taste_screen_no_hidden_titles_suggestions_you_hide_will_appear_here)
                                        )
                                    }
                                } else {
                                    items(blocked, key = { it.key }) { t ->
                                        val blockedSignal = signal(t)
                                        val blockedEligibility = eligibility(t)
                                        val canRestore = blockedSignal.notInterested || blockedSignal.suppressedUntil > profile.generatedAt
                                        val groupSize = if (canRestore) 2 else 1
                                        ExpressiveSettingsGroup {
                                            TasteMediaRow(
                                                item = t.item,
                                                subtitle = blockedEligibility.reason.text(context),
                                                onClick = { openTitle(t.item.id) },
                                                badge = tasteEligibilityLabel(blockedEligibility),
                                                shape = connectedPillShape(0, groupSize)
                                            )
                                            if (canRestore) {
                                                Surface(
                                                    onClick = { if (!busy) onRecommendAgain(t.key) },
                                                    enabled = !busy,
                                                    shape = connectedPillShape(1, groupSize),
                                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Box(
                                                        Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 12.dp),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Text(
                                                            stringResource(R.string.screening_taste_screen_recommend_again),
                                                            style = MaterialTheme.typography.titleSmall,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = MaterialTheme.colorScheme.primary
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            "history" -> {
                                if (snapshot.history.isEmpty()) {
                                    item {
                                        TasteEmpty(
                                            title = stringResource(R.string.screening_taste_empty_history_title),
                                            message = stringResource(R.string.screening_taste_screen_no_learning_history_yet_feedback_changes_will_appear_he)
                                        )
                                    }
                                } else {
                                    item {
                                        Column {
                                            SettingsGroupLabel(stringResource(R.string.screening_taste_learning_history))
                                            ExpressiveSettingsGroup {
                                                snapshot.history.forEachIndexed { index, c ->
                                                    TasteHistoryRow(c, shape = connectedPillShape(index, snapshot.history.size))
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            else -> {
                                val feedback = profile.evidence
                                    .filter { activityFilter == "all" || (it.active && !it.ignored) }
                                    .sortedWith(compareByDescending<ScreeningEvidence> { it.at ?: 0L }.thenBy { it.id })
                                if (feedback.isEmpty()) {
                                    item {
                                        TasteEmpty(
                                            title = stringResource(R.string.screening_taste_no_active_feedback),
                                            message = stringResource(R.string.screening_taste_your_ratings_and_reactions_will_appear_here),
                                            action = if (profile.evidence.isEmpty()) stringResource(R.string.screening_taste_review_a_saved_title)
                                            else stringResource(R.string.screening_taste_show_all_feedback),
                                            onAction = {
                                                if (profile.evidence.isEmpty()) scope.launch { pagerState.animateScrollToPage(1) }
                                                else activityFilter = "all"
                                            }
                                        )
                                    }
                                } else {
                                    item {
                                        Column {
                                            SettingsGroupLabel(stringResource(R.string.screening_taste_section_feedback))
                                            ExpressiveSettingsGroup {
                                                feedback.forEachIndexed { index, e ->
                                                    TasteEvidenceRow(
                                                        evidence = e,
                                                        item = titles.find { it.key == e.key }?.item,
                                                        shape = connectedPillShape(index, feedback.size)
                                                    ) { showEvidence(e) }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            Column {
                                SettingsGroupLabel(stringResource(R.string.screening_taste_section_actions))
                                ExpressiveSettingsGroup {
                                    ExpressiveSettingsActionItem(
                                        title = stringResource(R.string.nav_screening_taste_screen_reset_feedback),
                                        actionLabel = stringResource(R.string.settings_action_reset),
                                        onClick = { resetDialog = true },
                                        destructive = true,
                                        enabled = !busy,
                                        leadingIcon = { SettingsIconBadge(R.drawable.ic_custom_undo) },
                                        shape = connectedPillShape(0, 1),
                                        compact = true
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        }

                CollapsibleTopBar(
                    title = stringResource(R.string.screening_nav_your_taste),
                    subtitle = stringResource(R.string.screening_nav_your_taste_subtitle),
                    collapseFraction = bar.collapseFraction,
                    headerHeight = headerHeight,
                    onBackClick = onBack
                )
            }
        }
    }

    when (detail) {
        "title" -> if (selectedTitle != null) {
            TasteSheet(selectedTitle.item.title, ::closeDetail) {
                TasteMediaHero(selectedTitle.item, showTitle = false) { onOpenTitle(selectedTitle.item.id) }

                if (selectedEligibility != null && !selectedEligibility.eligible) {
                    val canRestore = selectedSignal?.notInterested == true || (selectedSignal?.suppressedUntil ?: 0L) > profile.generatedAt
                    val hasUntil = selectedEligibility.until != null
                    val rows = 2 + (if (hasUntil) 1 else 0) + (if (canRestore) 1 else 0)
                    var idx = 0
                    Column {
                        SettingsGroupLabel(stringResource(R.string.screening_taste_section_eligibility))
                        ExpressiveSettingsGroup {
                            TasteKeyValueRow(
                                label = stringResource(R.string.screening_taste_status_label),
                                value = tasteEligibilityLabel(selectedEligibility),
                                shape = connectedPillShape(idx++, rows),
                                accentValue = true
                            )
                            Surface(
                                shape = connectedPillShape(idx++, rows),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    selectedEligibility.reason.text(LocalContext.current),
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)
                                )
                            }
                            selectedEligibility.until?.let { until ->
                                TasteKeyValueRow(
                                    label = stringResource(R.string.screening_detail_skipped_until),
                                    value = tasteDate(until),
                                    shape = connectedPillShape(idx++, rows)
                                )
                            }
                            if (canRestore) {
                                Surface(
                                    onClick = { if (!busy) onRecommendAgain(selectedTitle.key) },
                                    enabled = !busy,
                                    shape = connectedPillShape(idx, rows),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Box(
                                        Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 12.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            stringResource(R.string.screening_taste_screen_recommend_again),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (current != null) {
                    Column {
                        SettingsGroupLabel(stringResource(R.string.screening_taste_why_it_fits))
                        TasteReasons(tasteReasons(current))
                    }
                    val trace = ScreeningScoreTrace.from(current)
                    Column(
                        Modifier.animateContentSize(spring(dampingRatio = 0.84f, stiffness = 360f)),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Column {
                            SettingsGroupLabel(stringResource(R.string.screening_taste_score_breakdown))
                            ExpressiveSettingsGroup {
                                TasteScoreCard(
                                    trace = trace,
                                    expanded = showScoreDetails,
                                    shape = connectedPillShape(0, 1),
                                    onClick = { showScoreDetails = !showScoreDetails }
                                )
                            }
                        }
                        AnimatedVisibility(
                            visible = showScoreDetails,
                            enter = expandVertically(spring(dampingRatio = 0.82f, stiffness = 360f)) + fadeIn(tween(200)),
                            exit = shrinkVertically(spring(dampingRatio = 0.86f, stiffness = 420f)) + fadeOut(tween(150))
                        ) {
                            TasteScoreDetails(trace)
                        }
                    }
                }

                if (latestPublication != null) {
                    val sourceLabel = ScreeningSource.entries.firstOrNull { it.name == latestPublication.source }
                        ?.let { stringResource(it.labelRes) } ?: latestPublication.source
                    Column(
                        Modifier.animateContentSize(spring(dampingRatio = 0.84f, stiffness = 360f)),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Column {
                            SettingsGroupLabel(stringResource(R.string.nav_screening_taste_screen_last_suggestion))
                            val pubRows = if (showPublicationDetails) 4 else 1
                            ExpressiveSettingsGroup {
                                ExpressiveSettingsNavigationItem(
                                    title = stringResource(R.string.nav_screening_taste_screen_last_suggestion),
                                    onClick = { showPublicationDetails = !showPublicationDetails },
                                    subtitle = stringResource(R.string.screening_history_surface_date, tasteSurface(latestPublication.surface), tasteDate(latestPublication.at)),
                                    leadingIcon = { SettingsIconBadge(R.drawable.ic_custom_history) },
                                    shape = connectedPillShape(0, pubRows),
                                    compact = true
                                )
                                if (showPublicationDetails) {
                                    TasteKeyValueRow(stringResource(R.string.screening_detail_where), tasteSurface(latestPublication.surface), connectedPillShape(1, pubRows))
                                    TasteKeyValueRow(stringResource(R.string.screening_detail_when), tasteDate(latestPublication.at), connectedPillShape(2, pubRows))
                                    TasteKeyValueRow(stringResource(R.string.screening_publication_source), sourceLabel, connectedPillShape(3, pubRows))
                                }
                            }
                        }
                        AnimatedVisibility(
                            visible = showPublicationDetails && latestPublication.trace != null,
                            enter = expandVertically(spring(dampingRatio = 0.82f, stiffness = 360f)) + fadeIn(tween(200)),
                            exit = shrinkVertically(spring(dampingRatio = 0.86f, stiffness = 420f)) + fadeOut(tween(150))
                        ) {
                            latestPublication.trace?.let { TasteScoreDetails(it) }
                        }
                    }
                }
            }
        }

        "genre" -> if (genre != null) TasteSheet(tasteGenreLabel(genre.key), ::closeDetail) {
            val entries = profile.evidence.filter { genre.key in it.genres }
            val detailRows = if (learningDetails) 5 else 3
            Column(Modifier.animateContentSize(spring(dampingRatio = 0.84f, stiffness = 360f))) {
                SettingsGroupLabel(stringResource(R.string.screening_taste_section_details))
                ExpressiveSettingsGroup {
                    TasteKeyValueRow(
                        label = stringResource(R.string.screening_taste_genre_direction_label),
                        value = screeningDirectionLabel(genre.direction),
                        shape = connectedPillShape(0, detailRows),
                        accentValue = true
                    )
                    TasteKeyValueRow(
                        label = stringResource(R.string.screening_taste_genre_titles_label),
                        value = pluralStringResource(R.plurals.screening_genre_title_count, genre.titleCount, genre.titleCount),
                        shape = connectedPillShape(1, detailRows)
                    )
                    AnimatedVisibility(
                        visible = learningDetails,
                        enter = expandVertically(spring(dampingRatio = 0.84f, stiffness = 360f)) + fadeIn(tween(180)),
                        exit = shrinkVertically(spring(dampingRatio = 0.88f, stiffness = 420f)) + fadeOut(tween(140))
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            TasteKeyValueRow(
                                label = stringResource(R.string.screening_detail_learned_weight),
                                value = genre.weight?.let(::tasteSigned) ?: stringResource(R.string.screening_detail_no_estimate),
                                shape = connectedPillShape(2, detailRows)
                            )
                            TasteKeyValueRow(
                                label = stringResource(R.string.screening_detail_evidence_amount),
                                value = tastePoints(genre.evidenceAmount),
                                shape = connectedPillShape(3, detailRows)
                            )
                        }
                    }
                    TasteExpandToggleRow(
                        label = stringResource(R.string.screening_taste_screen_learning_details),
                        expanded = learningDetails,
                        shape = connectedPillShape(detailRows - 1, detailRows),
                        onClick = { learningDetails = !learningDetails }
                    )
                }
            }

            if (entries.isNotEmpty()) {
                Column {
                    SettingsGroupLabel(stringResource(R.string.screening_taste_section_feedback))
                    ExpressiveSettingsGroup {
                        entries.forEachIndexed { index, e ->
                            TasteEvidenceRow(
                                evidence = e,
                                item = titles.find { it.key == e.key }?.item,
                                shape = connectedPillShape(index, entries.size)
                            ) { showEvidence(e, true) }
                        }
                    }
                }
            }
        }

        "evidence" -> if (evidence != null) TasteSheet(
            tasteEvidenceTitle(evidence),
            ::closeDetail,
            if (parentGenre != null) ({ backToGenre() }) else null
        ) {
            val item = titles.find { it.key == evidence.key }?.item
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                if (item != null) TastePoster(item, 56.dp, 80.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (item != null) {
                        Text(tasteKind(item), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                    TasteBadge(tasteEvidenceLabel(evidence))
                }
            }

            val extraCount = if (learningDetails) 2 + (if (evidence.genres.isNotEmpty()) 1 else 0) else 0
            val detailRows = 3 + extraCount
            Column(Modifier.animateContentSize(spring(dampingRatio = 0.84f, stiffness = 360f))) {
                SettingsGroupLabel(stringResource(R.string.screening_taste_section_details))
                ExpressiveSettingsGroup {
                    TasteKeyValueRow(
                        label = stringResource(R.string.screening_publication_source),
                        value = tasteSurface(evidence.origin),
                        shape = connectedPillShape(0, detailRows)
                    )
                    TasteKeyValueRow(
                        label = stringResource(R.string.screening_detail_recorded),
                        value = tasteDate(evidence.at),
                        shape = connectedPillShape(1, detailRows)
                    )
                    AnimatedVisibility(
                        visible = learningDetails,
                        enter = expandVertically(spring(dampingRatio = 0.84f, stiffness = 360f)) + fadeIn(tween(180)),
                        exit = shrinkVertically(spring(dampingRatio = 0.88f, stiffness = 420f)) + fadeOut(tween(140))
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            TasteKeyValueRow(
                                label = stringResource(R.string.screening_detail_current_influence),
                                value = tasteSigned(evidence.influence),
                                shape = connectedPillShape(2, detailRows)
                            )
                            TasteKeyValueRow(
                                label = stringResource(R.string.screening_detail_evidence_amount),
                                value = tastePoints(evidence.amount),
                                shape = connectedPillShape(3, detailRows)
                            )
                            if (evidence.genres.isNotEmpty()) {
                                TasteKeyValueRow(
                                    label = stringResource(R.string.screening_taste_genres_label),
                                    value = tasteGenreSummary(evidence.genres),
                                    shape = connectedPillShape(4, detailRows)
                                )
                            }
                        }
                    }
                    TasteExpandToggleRow(
                        label = stringResource(R.string.screening_taste_screen_learning_details),
                        expanded = learningDetails,
                        shape = connectedPillShape(detailRows - 1, detailRows),
                        onClick = { learningDetails = !learningDetails }
                    )
                }
            }

            val hasIgnoreOrClear = evidence.kind == ScreeningEvidenceKind.RATING ||
                evidence.kind == ScreeningEvidenceKind.RESPONSE ||
                (evidence.active && evidence.kind in setOf(ScreeningEvidenceKind.LIKE, ScreeningEvidenceKind.DISLIKE))
            val hasOpenTitle = evidence.itemId != null
            val actionRows = (if (hasIgnoreOrClear) 1 else 0) + (if (hasOpenTitle) 1 else 0)
            if (actionRows > 0) {
                var actIdx = 0
                Column {
                    SettingsGroupLabel(stringResource(R.string.screening_taste_section_actions))
                    ExpressiveSettingsGroup {
                        if (evidence.kind == ScreeningEvidenceKind.RATING || evidence.kind == ScreeningEvidenceKind.RESPONSE) {
                            val rating = evidence.kind == ScreeningEvidenceKind.RATING
                            ExpressiveSettingsNavigationItem(
                                title = if (evidence.ignored) {
                                    if (rating) stringResource(R.string.screening_taste_use_rating_again) else stringResource(R.string.screening_taste_use_response_again)
                                } else {
                                    if (rating) stringResource(R.string.screening_taste_ignore_rating) else stringResource(R.string.screening_taste_ignore_response)
                                },
                                onClick = { if (!busy) onIgnore(evidence, !evidence.ignored) },
                                enabled = !busy,
                                shape = connectedPillShape(actIdx++, actionRows),
                                compact = true
                            )
                        } else if (evidence.active && evidence.kind in setOf(ScreeningEvidenceKind.LIKE, ScreeningEvidenceKind.DISLIKE)) {
                            ExpressiveSettingsNavigationItem(
                                title = stringResource(R.string.screening_taste_screen_clear_thumb),
                                onClick = { if (!busy) onClearReaction(evidence.key) },
                                enabled = !busy,
                                shape = connectedPillShape(actIdx++, actionRows),
                                compact = true
                            )
                        }
                        evidence.itemId?.let { id ->
                            ExpressiveSettingsNavigationItem(
                                title = stringResource(R.string.screening_taste_screen_open_saved_title),
                                onClick = { onOpenTitle(id) },
                                shape = connectedPillShape(actIdx, actionRows),
                                compact = true
                            )
                        }
                    }
                }
            }
        }
    }

    if (resetDialog) {
        AlertDialog(
            onDismissRequest = { resetDialog = false },
            title = { Text(stringResource(R.string.screening_taste_screen_reset_feedback)) },
            text = { Text(stringResource(R.string.screening_taste_screen_clear_your_screening_thumbs_and_question_responses_your)) },
            confirmButton = {
                TextButton(onClick = { resetDialog = false; onReset() }, enabled = !busy) {
                    Text(stringResource(R.string.screening_taste_screen_clear_screening_feedback))
                }
            },
            dismissButton = {
                TextButton(onClick = { resetDialog = false }) {
                    Text(stringResource(R.string.screening_taste_screen_keep_feedback))
                }
            }
        )
    }
}

/**
 * Spring-physics sliding pill tab switcher modeled after BlurSettingsScreen's PreviewLightDarkSwitch,
 * synced smoothly with HorizontalPager swipe and tap transitions.
 */
@Composable
private fun TasteSpringTabBar(
    pagerState: PagerState,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val tabs = listOf(
        "profile" to R.string.screening_taste_tab_profile,
        "titles" to R.string.screening_taste_tab_titles,
        "activity" to R.string.screening_taste_tab_activity
    )
    var trackWidthPx by remember { mutableIntStateOf(0) }
    val pagerPosition = (pagerState.currentPage + pagerState.currentPageOffsetFraction)
        .coerceIn(0f, (tabs.size - 1).toFloat())
    val animatedFraction by animateFloatAsState(
        targetValue = pagerPosition,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "tasteTabPillFraction"
    )
    val effectiveFraction = if (pagerState.isScrollInProgress) pagerPosition else animatedFraction
    val tabWidthPx = if (trackWidthPx > 0) trackWidthPx.toFloat() / tabs.size else 0f

    Surface(
        modifier = modifier.fillMaxWidth().defaultMinSize(minHeight = 46.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
    ) {
        // Measure inner track width via onSizeChanged rather than BoxWithConstraints so IntrinsicSize.Min never queries a SubcomposeLayout.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(3.dp)
                .onSizeChanged { trackWidthPx = it.width }
        ) {
            if (tabWidthPx > 0f) {
                Box(
                    modifier = Modifier
                        .offset { IntOffset((tabWidthPx * effectiveFraction).roundToInt(), 0) }
                        .width(with(density) { tabWidthPx.toDp() })
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 40.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEachIndexed { index, (key, labelRes) ->
                    val selected = pagerState.currentPage == index
                    val textColor by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = tween(180),
                        label = "tasteTabTint_$key"
                    )
                    val labelScale by animateFloatAsState(
                        targetValue = if (selected) 1.03f else 0.96f,
                        animationSpec = spring(dampingRatio = 0.65f, stiffness = 440f),
                        label = "tasteTabScale_$key"
                    )
                    val labelText = stringResource(labelRes)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .semantics {
                                role = Role.Tab
                                semanticsSelected = selected
                            }
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                if (!selected) {
                                    HapticManager.performClick(context)
                                    onSelectTab(index)
                                }
                            }
                            .testTag("taste_tab_$key"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = labelText,
                            color = textColor,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .padding(horizontal = 6.dp, vertical = 10.dp)
                                .graphicsLayer {
                                    scaleX = labelScale
                                    scaleY = labelScale
                                }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TasteExpandToggleRow(
    label: String,
    expanded: Boolean,
    shape: androidx.compose.ui.graphics.Shape,
    onClick: () -> Unit
) {
    val chevronRot by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = spring(dampingRatio = 0.80f, stiffness = 440f),
        label = "tasteExpandChevron"
    )
    Surface(
        onClick = onClick,
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f)
            )
            Icon(
                painterResource(R.drawable.ic_custom_chevron_down),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .size(18.dp)
                    .graphicsLayer { rotationZ = chevronRot }
            )
        }
    }
}
