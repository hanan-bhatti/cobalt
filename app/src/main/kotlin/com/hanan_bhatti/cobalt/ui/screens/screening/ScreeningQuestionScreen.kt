package com.hanan_bhatti.cobalt.ui.screens.screening

import com.hanan_bhatti.cobalt.R
import androidx.compose.ui.res.stringResource
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.media.recommendation.*
import com.hanan_bhatti.cobalt.ui.viewmodel.CobaltViewModel
import com.hanan_bhatti.cobalt.widget.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import com.hanan_bhatti.cobalt.ui.components.media.ScreeningCardPreview
import com.hanan_bhatti.cobalt.ui.components.media.ScreeningFeedbackSheet
import com.hanan_bhatti.cobalt.ui.components.notes.NoteSettingsPage
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsNavigationItem
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsSubsectionHeader

/** Notification questions use the same retained catalog and delivery snapshot as the other screens. */
@Composable
fun ScreeningQuestionScreen(token: String, viewModel: CobaltViewModel, onNavigateBack: () -> Unit) {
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
    var feedbackOpen by remember(token) { mutableStateOf(usable) }
    LaunchedEffect(usable) { if (usable) feedbackOpen = true }
    fun answer(kind: ScreeningFeedback) {
        if (busy || !usable) return
        busy = true
        scope.launch {
            try {
                val saved = ScreeningService.answer(context, token, kind)
                answered = true; feedbackOpen = false
                savedMessage = if (saved) context.getString(com.hanan_bhatti.cobalt.R.string.screening_pick_response_used) else context.getString(com.hanan_bhatti.cobalt.R.string.screening_pick_question_unavailable)
            } catch (cancel: CancellationException) { throw cancel }
            catch (_: Exception) { savedMessage = context.getString(com.hanan_bhatti.cobalt.R.string.screening_pick_response_failed) }
            finally { busy = false }
        }
    }
    val reading = item?.mediaType?.lowercase() == "manga"
    NoteSettingsPage(if (reading) stringResource(com.hanan_bhatti.cobalt.R.string.screening_widget_next_read) else stringResource(com.hanan_bhatti.cobalt.R.string.screening_widget_next_watch), stringResource(com.hanan_bhatti.cobalt.R.string.screening_pick_question_subtitle), onNavigateBack) {
        item {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                item?.let { saved ->
                    val display = remember(saved) { ScreeningPick.from(context, ScreeningRecommendation(saved, ScreeningRecommendationEngine.key(saved), 0.0, null, "watchlist",
                        ScreeningRecommendationEngine.progress(saved, now = System.currentTimeMillis()), com.hanan_bhatti.cobalt.media.recommendation.ScreeningQuestion.NEW_PICK, emptyMap())) }
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        ScreeningCardPreview(ScreeningWidgetEntry(pick = display, poolSize = 1), busy, { viewModel.openItemById(saved.id) })
                    }
                    if (usable) {
                        SettingsSubsectionHeader(stringResource(com.hanan_bhatti.cobalt.R.string.screening_pick_feedback_heading), description = stringResource(com.hanan_bhatti.cobalt.R.string.screening_pick_feedback_summary), tooltipText = stringResource(com.hanan_bhatti.cobalt.R.string.screening_pick_question_help))
                        Button(onClick = { feedbackOpen = true }, enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(R.string.screening_recommendations_screen_what_do_you_think)) }
                    }
                    ExpressiveSettingsNavigationItem(if (reading) stringResource(com.hanan_bhatti.cobalt.R.string.screening_pick_update_reading) else stringResource(com.hanan_bhatti.cobalt.R.string.screening_pick_update_watch), { viewModel.openItemById(saved.id) }, subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.screening_recommendations_screen_subtitle_open_this_title_s_existing_details))
                }
                val message = savedMessage ?: when {
                    delivery?.answered == true -> stringResource(com.hanan_bhatti.cobalt.R.string.screening_pick_already_answered)
                    state.ready && !usable -> stringResource(com.hanan_bhatti.cobalt.R.string.screening_pick_question_unavailable)
                    item == null -> stringResource(com.hanan_bhatti.cobalt.R.string.screening_pick_review_saved)
                    else -> null
                }
                message?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                if (item == null) ExpressiveSettingsNavigationItem(stringResource(com.hanan_bhatti.cobalt.R.string.settings_nav_saved_titles), {
                    context.startActivity(android.content.Intent(context, com.hanan_bhatti.cobalt.MainActivity::class.java).putExtra("NAVIGATE_TO", "media_hub")
                        .addFlags(android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP or android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP))
                }, subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.screening_recommendations_screen_subtitle_open_your_collection_in_media))
            }
        }
    }
    if (feedbackOpen && usable) ScreeningFeedbackSheet(item.title, busy, ::answer, onDismiss = { feedbackOpen = false })
}
