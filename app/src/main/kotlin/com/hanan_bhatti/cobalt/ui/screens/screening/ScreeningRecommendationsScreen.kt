package com.hanan_bhatti.cobalt.ui.screens.screening

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hanan_bhatti.cobalt.MainActivity
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.media.recommendation.*
import com.hanan_bhatti.cobalt.ui.components.media.ScreeningCardPreview
import com.hanan_bhatti.cobalt.ui.components.media.TasteEmpty
import com.hanan_bhatti.cobalt.ui.components.media.TasteReasons
import com.hanan_bhatti.cobalt.ui.components.media.TasteScoreCard
import com.hanan_bhatti.cobalt.ui.components.media.TasteScoreDetails
import com.hanan_bhatti.cobalt.ui.components.media.TasteSheet
import com.hanan_bhatti.cobalt.ui.components.media.tasteReasons
import com.hanan_bhatti.cobalt.ui.components.notes.NoteSettingsPage
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsGroup
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsNavigationItem
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsGroupLabel
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsIconBadge
import com.hanan_bhatti.cobalt.ui.components.settings.connectedPillShape
import com.hanan_bhatti.cobalt.ui.viewmodel.CobaltViewModel
import com.hanan_bhatti.cobalt.widget.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScreeningRecommendationsScreen(
    viewModel: CobaltViewModel,
    onNavigateBack: () -> Unit,
    initialItemId: String? = null,
    source: ScreeningSource = ScreeningSource.ALL,
    onTaste: ((String?, ScreeningSource) -> Unit)? = null,
    onMorningCheckIn: (() -> Unit)? = null,
    onWidgetSetup: (() -> Unit)? = null,
    onOpenMedia: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by viewModel.screening.state.collectAsState()
    var activeSourceName by rememberSaveable(source) { mutableStateOf(source.name) }
    val activeSource = remember(activeSourceName) {
        runCatching { ScreeningSource.valueOf(activeSourceName) }.getOrDefault(ScreeningSource.ALL)
    }
    var revision by rememberSaveable(activeSourceName) { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var publicationError by remember { mutableStateOf<String?>(null) }
    var publicationRevision by remember { mutableIntStateOf(0) }
    var showScoreSheet by rememberSaveable { mutableStateOf(false) }
    val excluded = remember(initialItemId, activeSource) { mutableStateListOf<String>() }

    val morningStore = remember(context) { ScreeningStore(context) }
    var morningEnabled by remember { mutableStateOf(morningStore.enabled) }
    var morningHour by remember { mutableIntStateOf(morningStore.hour) }
    var morningMinute by remember { mutableIntStateOf(morningStore.minute) }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                morningEnabled = morningStore.enabled
                morningHour = morningStore.hour
                morningMinute = morningStore.minute
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val pool = remember(state.insights.ranked, activeSource, excluded.toList()) {
        state.insights.ranked.filter { activeSource.accepts(it.item) && it.key !in excluded }
    }

    // Preserve explicit initialItemId on first load for the initial source; otherwise step cleanly through pool.
    var retained by remember(initialItemId, activeSource) {
        mutableStateOf(
            (if (activeSource == source) pool.find { it.item.id == initialItemId } else null)
                ?: ScreeningRecommendationEngine.choose(pool, "preview:0")
        )
    }
    val pick = remember(pool, retained, revision) {
        val current = retained?.let { old -> pool.find { it.key == old.key || it.item.id == old.item.id } }
        if (current != null && revision == 0) {
            retained!!.copy(item = current.item, key = current.key, progress = current.progress)
        } else if (pool.isEmpty()) {
            null
        } else if (revision == 0 && activeSource == source && initialItemId != null) {
            pool.find { it.item.id == initialItemId } ?: ScreeningRecommendationEngine.choose(pool, "preview:0")
        } else {
            val offset = revision.mod(pool.size)
            pool[offset]
        }
    }
    LaunchedEffect(pick) { retained = pick }

    LaunchedEffect(pick?.key, pick?.item?.id, activeSource, publicationRevision) {
        val visible = pick ?: return@LaunchedEffect
        try {
            ScreeningService.reviewDelivery(context, visible, activeSource.name)
            publicationError = null
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            publicationError = context.getString(R.string.screening_pick_history_failed)
        }
    }

    fun submitFeedback(target: ScreeningRecommendation, kind: ScreeningFeedback) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                val delivery = ScreeningService.reviewDelivery(context, target, activeSource.name)
                val saved = delivery != null && ScreeningService.answer(context, delivery.token, kind)
                if (saved) excluded += target.key
                revision++
                Toast.makeText(
                    context,
                    if (saved) context.getString(R.string.screening_pick_response_saved)
                    else context.getString(R.string.screening_pick_question_updated),
                    Toast.LENGTH_SHORT
                ).show()
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                Toast.makeText(
                    context,
                    R.string.toast_screening_recommendations_screen_couldn_t_save_your_response_try_again,
                    Toast.LENGTH_LONG
                ).show()
            } finally {
                busy = false
            }
        }
    }

    fun openMedia() {
        onOpenMedia?.invoke() ?: context.startActivity(
            Intent(context, MainActivity::class.java)
                .putExtra("NAVIGATE_TO", "media_hub")
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        )
    }

    val reading = activeSource == ScreeningSource.MANGA || pick?.item?.mediaType?.lowercase() == "manga"

    NoteSettingsPage(
        title = stringResource(R.string.screening_picks_title),
        subtitle = stringResource(R.string.screening_picks_subtitle),
        onBack = onNavigateBack,
        itemSpacing = 18.dp,
        actions = {
            if (onTaste != null) {
                IconButton(onClick = { onTaste(pick?.item?.id, activeSource) }) {
                    Icon(
                        painterResource(R.drawable.ic_widget_insights),
                        contentDescription = stringResource(R.string.screening_nav_your_taste),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            if (onMorningCheckIn != null) {
                IconButton(onClick = onMorningCheckIn) {
                    Icon(
                        painterResource(R.drawable.ic_custom_reminder),
                        contentDescription = stringResource(R.string.screening_checkin_title),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    ) {
        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(ScreeningSource.entries, key = { it.name }) { candidate ->
                    FilterChip(
                        selected = candidate == activeSource,
                        onClick = { activeSourceName = candidate.name },
                        label = { Text(stringResource(candidate.labelRes)) }
                    )
                }
            }
        }

        item {
            val current = pick
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                if (current != null) {
                    val position = (pool.indexOfFirst { it.key == current.key }.takeIf { it >= 0 } ?: 0) + 1
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            stringResource(R.string.screening_picks_pool_position, position, pool.size),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (pool.size > 1) {
                            TextButton(
                                onClick = { retained = null; revision++ },
                                enabled = !busy,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                            ) {
                                Text(stringResource(R.string.screening_picks_next_pick))
                                Spacer(Modifier.width(4.dp))
                                Icon(
                                    painterResource(R.drawable.ic_custom_arrow_right),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        ScreeningCardPreview(
                            entry = ScreeningWidgetEntry(
                                config = ScreeningWidgetConfig(activeSource),
                                pick = ScreeningPick.from(context, current),
                                poolSize = pool.size
                            ),
                            busy = busy,
                            onOpen = { viewModel.openItemById(current.item.id) }
                        )
                    }

                    // Direct, responsive one-tap feedback controls without forcing a modal sheet.
                    com.hanan_bhatti.cobalt.ui.components.media.ScreeningFeedbackActionButtons(
                        busy = busy,
                        onAnswer = { kind -> submitFeedback(current, kind) }
                    )

                    Button(
                        onClick = { viewModel.openItemById(current.item.id) },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Text(
                            if (reading) stringResource(R.string.screening_pick_update_reading)
                            else stringResource(R.string.screening_pick_update_watch)
                        )
                    }

                    Column {
                        SettingsGroupLabel(stringResource(R.string.screening_picks_why_fits))
                        TasteReasons(tasteReasons(current))
                    }
                    Column {
                        SettingsGroupLabel(stringResource(R.string.screening_taste_score_breakdown))
                        ExpressiveSettingsGroup {
                            TasteScoreCard(
                                trace = ScreeningScoreTrace.from(current),
                                expanded = showScoreSheet,
                                shape = connectedPillShape(0, 1),
                                onClick = { showScoreSheet = true }
                            )
                        }
                    }
                } else {
                    val emptyTitle = when {
                        !state.ready -> stringResource(R.string.screening_pick_loading_pick)
                        excluded.isNotEmpty() -> stringResource(R.string.screening_pick_seen_picks)
                        else -> stringResource(R.string.screening_taste_no_suggestion_available)
                    }
                    val emptyBody = when {
                        !state.ready -> stringResource(R.string.screening_recommendations_screen_subtitle_a_pick_from_the_titles_you_have_saved)
                        excluded.isNotEmpty() -> stringResource(R.string.screening_recommendations_screen_subtitle_open_your_collection_in_media)
                        else -> stringResource(R.string.screening_pick_no_picks)
                    }
                    val primaryActionLabel = when {
                        excluded.isNotEmpty() -> stringResource(R.string.screening_recommendations_screen_start_again)
                        activeSource != ScreeningSource.ALL -> stringResource(R.string.screening_picks_switch_to_all)
                        else -> stringResource(R.string.screening_taste_open_media)
                    }
                    TasteEmpty(
                        title = emptyTitle,
                        message = emptyBody,
                        action = if (state.ready) primaryActionLabel else null,
                        onAction = if (state.ready) {
                            {
                                when {
                                    excluded.isNotEmpty() -> { excluded.clear(); retained = null; revision = 0 }
                                    activeSource != ScreeningSource.ALL -> activeSourceName = ScreeningSource.ALL.name
                                    else -> openMedia()
                                }
                            }
                        } else null
                    )
                    if (state.ready && (excluded.isNotEmpty() || activeSource != ScreeningSource.ALL)) {
                        ExpressiveSettingsGroup {
                            ExpressiveSettingsNavigationItem(
                                title = stringResource(R.string.settings_nav_saved_titles),
                                onClick = ::openMedia,
                                subtitle = stringResource(R.string.screening_recommendations_screen_subtitle_open_your_collection_in_media),
                                leadingIcon = { SettingsIconBadge(R.drawable.ic_custom_movie) },
                                compact = true
                            )
                        }
                    }
                }

                (state.error ?: publicationError)?.let { errorText ->
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f)
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(errorText, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = { publicationRevision++; viewModel.screening.refresh() }) {
                                Text(stringResource(R.string.screening_recommendations_screen_try_again))
                            }
                        }
                    }
                }
            }
        }

        item {
            val navItems = buildList {
                add("taste")
                if (onMorningCheckIn != null) add("morning")
                if (onWidgetSetup != null) add("widget")
            }
            val morningBadge = if (morningEnabled) {
                String.format(Locale.getDefault(), "%02d:%02d", morningHour, morningMinute)
            } else {
                stringResource(R.string.screening_checkin_status_badge_off)
            }
            SettingsGroupLabel(stringResource(R.string.screening_picks_more_in_screening))
            ExpressiveSettingsGroup {
                navItems.forEachIndexed { index, key ->
                    val shape = connectedPillShape(index, navItems.size)
                    when (key) {
                        "taste" -> ExpressiveSettingsNavigationItem(
                            title = stringResource(R.string.screening_nav_your_taste),
                            subtitle = stringResource(R.string.screening_nav_your_taste_subtitle),
                            leadingIcon = { SettingsIconBadge(R.drawable.ic_widget_insights) },
                            onClick = {
                                onTaste?.invoke(pick?.item?.id, activeSource) ?: context.startActivity(
                                    Intent(context, MainActivity::class.java)
                                        .putExtra("NAVIGATE_TO", "screening_taste?itemId=${android.net.Uri.encode(pick?.item?.id.orEmpty())}&source=${activeSource.name}")
                                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                                )
                            },
                            shape = shape,
                            compact = true
                        )
                        "morning" -> ExpressiveSettingsNavigationItem(
                            title = stringResource(R.string.screening_checkin_title),
                            subtitle = stringResource(R.string.screening_nav_morning_checkin_subtitle),
                            leadingIcon = { SettingsIconBadge(R.drawable.ic_custom_reminder) },
                            trailingBadge = morningBadge,
                            onClick = { onMorningCheckIn?.invoke() },
                            shape = shape,
                            compact = true
                        )
                        "widget" -> ExpressiveSettingsNavigationItem(
                            title = stringResource(R.string.screening_picks_widget_setup),
                            subtitle = stringResource(R.string.screening_picks_widget_setup_subtitle),
                            leadingIcon = { SettingsIconBadge(R.drawable.ic_custom_movie) },
                            onClick = { onWidgetSetup?.invoke() },
                            shape = shape,
                            compact = true
                        )
                    }
                }
            }
        }
    }

    if (showScoreSheet && pick != null) {
        TasteSheet(stringResource(R.string.screening_taste_score_breakdown), onDismiss = { showScoreSheet = false }) {
            TasteScoreDetails(ScreeningScoreTrace.from(pick))
        }
    }
}
