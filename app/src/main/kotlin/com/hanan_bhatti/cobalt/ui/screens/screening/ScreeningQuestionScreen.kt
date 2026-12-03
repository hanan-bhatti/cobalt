package com.hanan_bhatti.cobalt.ui.screens.screening

import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
import com.hanan_bhatti.cobalt.ui.components.notes.NoteSettingsPage
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsGroup
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsNavigationItem
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsGroupLabel
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsIconBadge
import com.hanan_bhatti.cobalt.ui.components.settings.connectedPillShape
import com.hanan_bhatti.cobalt.ui.viewmodel.CobaltViewModel
import com.hanan_bhatti.cobalt.widget.ScreeningPick
import com.hanan_bhatti.cobalt.widget.ScreeningWidgetEntry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Notification questions render the prompt and direct one-tap responses inline without covering the card. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScreeningQuestionScreen(
    token: String,
    viewModel: CobaltViewModel,
    onNavigateBack: () -> Unit,
    onBrowsePicks: ((String?) -> Unit)? = null,
    onMorningCheckIn: (() -> Unit)? = null,
    onOpenMedia: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by viewModel.screening.state.collectAsState()
    val delivery = state.insights.deliveries[token]
    val candidate = delivery?.itemId?.let(state.insights.itemsById::get)
    val valid = delivery != null && candidate != null && !candidate.isDeleted && !candidate.isArchived && !candidate.isUnavailable &&
        (ScreeningRecommendationEngine.aliases(candidate) + ScreeningRecommendationEngine.aliases(candidate).mapNotNull(state.insights.signals.aliases::get))
            .contains(delivery.key)
    val item = if (valid) candidate else null
    var answered by remember(token) { mutableStateOf(false) }
    var savedMessage by remember(token) { mutableStateOf<String?>(null) }
    val usable = delivery != null && item != null && !delivery.answered && !answered &&
        ScreeningRecommendationEngine.watchStatus(item) !in setOf("completed", "dropped")
    var busy by remember { mutableStateOf(false) }

    fun answer(kind: ScreeningFeedback) {
        if (busy || !usable) return
        busy = true
        scope.launch {
            try {
                val saved = ScreeningService.answer(context, token, kind)
                answered = true
                savedMessage = if (saved) {
                    context.getString(R.string.screening_pick_response_used)
                } else {
                    context.getString(R.string.screening_pick_question_unavailable)
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                savedMessage = context.getString(R.string.screening_pick_response_failed)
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

    val matchedPick = remember(item, state.insights.ranked) {
        item?.let { saved -> state.insights.ranked.firstOrNull { it.item.id == saved.id } }
    }
    val reading = item?.mediaType?.lowercase() == "manga"

    NoteSettingsPage(
        title = stringResource(R.string.screening_question_screen_title),
        subtitle = stringResource(R.string.screening_pick_question_subtitle),
        onBack = onNavigateBack,
        itemSpacing = 18.dp
    ) {
        item {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                item?.let { saved ->
                    val fallbackRecommendation = remember(saved, matchedPick) {
                        matchedPick ?: ScreeningRecommendation(
                            item = saved,
                            key = ScreeningRecommendationEngine.key(saved),
                            score = 0.0,
                            reason = null,
                            bucket = "watchlist",
                            progress = ScreeningRecommendationEngine.progress(saved, now = System.currentTimeMillis()),
                            question = ScreeningQuestion.NEW_PICK,
                            features = emptyMap()
                        )
                    }
                    val questionRes = when (fallbackRecommendation.question) {
                        ScreeningQuestion.CHECK_FINISHED -> R.string.notification_screening_question_check_finished
                        ScreeningQuestion.CHECK_PROGRESS -> R.string.notification_screening_question_check_progress
                        ScreeningQuestion.FOLLOW_UP -> R.string.notification_screening_question_follow_up
                        ScreeningQuestion.REDISCOVER -> R.string.notification_screening_question_rediscover
                        ScreeningQuestion.NEW_PICK -> R.string.notification_screening_question_new_pick
                    }
                    val titleLabel = saved.title.ifBlank { stringResource(R.string.notification_screening_title_fallback) }
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer
                    ) {
                        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = stringResource(questionRes, titleLabel),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            fallbackRecommendation.reason?.text(context)?.takeIf { it.isNotBlank() }?.let { reason ->
                                Text(
                                    text = reason,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    val display = remember(saved, fallbackRecommendation) {
                        ScreeningPick.from(context, fallbackRecommendation)
                    }
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        ScreeningCardPreview(
                            entry = ScreeningWidgetEntry(pick = display, poolSize = 1),
                            busy = busy,
                            onOpen = { viewModel.openItemById(saved.id) }
                        )
                    }

                    if (usable) {
                        com.hanan_bhatti.cobalt.ui.components.media.ScreeningFeedbackActionButtons(
                            busy = busy,
                            onAnswer = ::answer
                        )
                    }

                    Button(
                        onClick = { viewModel.openItemById(saved.id) },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Text(
                            if (reading) stringResource(R.string.screening_pick_update_reading)
                            else stringResource(R.string.screening_pick_update_watch)
                        )
                    }
                }

                val message = savedMessage ?: when {
                    delivery?.answered == true -> stringResource(R.string.screening_pick_already_answered)
                    state.ready && !usable -> stringResource(R.string.screening_pick_question_unavailable)
                    item == null -> stringResource(R.string.screening_pick_review_saved)
                    else -> null
                }
                if (message != null) {
                    if (item == null) {
                        TasteEmpty(
                            title = stringResource(R.string.screening_question_screen_title),
                            message = message,
                            action = stringResource(R.string.screening_taste_open_media),
                            onAction = ::openMedia
                        )
                    } else {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                        ) {
                            Text(
                                text = message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.fillMaxWidth().padding(16.dp)
                            )
                        }
                    }
                }
            }
        }

        if (onBrowsePicks != null || onMorningCheckIn != null) {
            item {
                val links = buildList {
                    if (onBrowsePicks != null) add("picks")
                    if (onMorningCheckIn != null) add("checkin")
                }
                SettingsGroupLabel(stringResource(R.string.screening_picks_more_in_screening))
                ExpressiveSettingsGroup {
                    links.forEachIndexed { index, key ->
                        val shape = connectedPillShape(index, links.size)
                        if (key == "picks") {
                            ExpressiveSettingsNavigationItem(
                                title = stringResource(R.string.screening_question_browse_more),
                                subtitle = stringResource(R.string.screening_nav_browse_picks_subtitle),
                                leadingIcon = { SettingsIconBadge(R.drawable.ic_widget_current_pick) },
                                onClick = { onBrowsePicks?.invoke(item?.id) },
                                shape = shape,
                                compact = true
                            )
                        } else {
                            ExpressiveSettingsNavigationItem(
                                title = stringResource(R.string.screening_question_checkin_settings),
                                subtitle = stringResource(R.string.screening_nav_morning_checkin_subtitle),
                                leadingIcon = { SettingsIconBadge(R.drawable.ic_custom_reminder) },
                                onClick = { onMorningCheckIn?.invoke() },
                                shape = shape,
                                compact = true
                            )
                        }
                    }
                }
            }
        }
    }
}
