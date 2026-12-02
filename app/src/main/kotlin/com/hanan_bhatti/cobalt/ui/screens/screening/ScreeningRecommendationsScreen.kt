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

private data class ScreeningFeedbackTarget(val pick: ScreeningRecommendation)

@Composable
fun ScreeningRecommendationsScreen(viewModel: CobaltViewModel, onNavigateBack: () -> Unit,
    initialItemId: String? = null, source: ScreeningSource = ScreeningSource.ALL,
    onTaste: ((String?, ScreeningSource) -> Unit)? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by viewModel.screening.state.collectAsState()
    var revision by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var publicationError by remember { mutableStateOf<String?>(null) }
    var publicationRevision by remember { mutableIntStateOf(0) }
    var feedbackTarget by remember { mutableStateOf<ScreeningFeedbackTarget?>(null) }
    val excluded = remember(initialItemId, source) { mutableStateListOf<String>() }
    val pool = remember(state.insights.ranked, source, excluded.toList()) {
        state.insights.ranked.filter { source.accepts(it.item) && it.key !in excluded }
    }
    // Initial composition uses already prepared data. Refreshing keeps the visible decision and its trace.
    var retained by remember(initialItemId, source) { mutableStateOf(
        pool.find { it.item.id == initialItemId } ?: ScreeningRecommendationEngine.choose(pool, "preview:0")) }
    val pick = remember(pool, retained, revision) {
        val current = retained?.let { old -> pool.find { it.key == old.key || it.item.id == old.item.id } }
        if (current != null) retained!!.copy(item = current.item, key = current.key, progress = current.progress)
        else pool.find { revision == 0 && it.item.id == initialItemId } ?: ScreeningRecommendationEngine.choose(pool, "preview:$revision")
    }
    LaunchedEffect(pick) { retained = pick }
    LaunchedEffect(pick?.key, pick?.item?.id, source, publicationRevision) {
        val visible = pick ?: return@LaunchedEffect
        try {
            ScreeningService.reviewDelivery(context, visible, source.name)
            publicationError = null
        } catch (cancel: CancellationException) { throw cancel }
        catch (_: Exception) { publicationError = context.getString(com.hanan_bhatti.cobalt.R.string.screening_pick_history_failed) }
    }
    fun feedback(kind: ScreeningFeedback) {
        val target = feedbackTarget ?: return
        if (busy) return
        busy = true
        scope.launch {
            try {
                // Reservation is durable but never gates the card or opening the sheet.
                val delivery = ScreeningService.reviewDelivery(context, target.pick, source.name)
                val saved = delivery != null && ScreeningService.answer(context, delivery.token, kind)
                if (saved) excluded += target.pick.key
                feedbackTarget = null
                revision++
                Toast.makeText(context, if (saved) context.getString(com.hanan_bhatti.cobalt.R.string.screening_pick_response_saved) else context.getString(com.hanan_bhatti.cobalt.R.string.screening_pick_question_updated), Toast.LENGTH_SHORT).show()
            } catch (cancel: CancellationException) { throw cancel }
            catch (_: Exception) { Toast.makeText(context, com.hanan_bhatti.cobalt.R.string.toast_screening_recommendations_screen_couldn_t_save_your_response_try_again, Toast.LENGTH_LONG).show() }
            finally { busy = false }
        }
    }
    fun openMedia() {
        context.startActivity(android.content.Intent(context, com.hanan_bhatti.cobalt.MainActivity::class.java)
            .putExtra("NAVIGATE_TO", "media_hub")
            .addFlags(android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP or android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP))
    }
    val reading = source == ScreeningSource.MANGA || pick?.item?.mediaType?.lowercase() == "manga"
    NoteSettingsPage(title = if (reading) stringResource(com.hanan_bhatti.cobalt.R.string.screening_widget_next_read) else stringResource(com.hanan_bhatti.cobalt.R.string.screening_widget_next_watch), subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.screening_recommendations_screen_subtitle_a_pick_from_the_titles_you_have_saved), onBack = onNavigateBack) {
        item {
            val current = pick
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                if (current != null) {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        ScreeningCardPreview(ScreeningWidgetEntry(config = ScreeningWidgetConfig(source), pick = ScreeningPick.from(context, current), poolSize = pool.size),
                            busy, onOpen = { viewModel.openItemById(current.item.id) })
                    }
                    ExpressiveSettingsNavigationItem(stringResource(com.hanan_bhatti.cobalt.R.string.nav_screening_recommendations_screen_why_this_pick), {
                        onTaste?.invoke(current.item.id, source) ?: context.startActivity(android.content.Intent(context, com.hanan_bhatti.cobalt.MainActivity::class.java)
                            .putExtra("NAVIGATE_TO", "screening_taste?itemId=${android.net.Uri.encode(current.item.id)}&source=${source.name}")
                            .addFlags(android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP or android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP))
                    }, subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.screening_recommendations_screen_subtitle_inspect_its_score_and_the_feedback_behind_it))
                    SettingsSubsectionHeader(stringResource(com.hanan_bhatti.cobalt.R.string.screening_pick_feedback_heading), description = stringResource(com.hanan_bhatti.cobalt.R.string.screening_pick_feedback_summary),
                        tooltipText = stringResource(com.hanan_bhatti.cobalt.R.string.screening_pick_feedback_help))
                    Button(onClick = { feedbackTarget = ScreeningFeedbackTarget(current) },
                        enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(R.string.screening_recommendations_screen_what_do_you_think)) }
                    ExpressiveSettingsNavigationItem(if (reading) stringResource(com.hanan_bhatti.cobalt.R.string.screening_pick_update_reading) else stringResource(com.hanan_bhatti.cobalt.R.string.screening_pick_update_watch),
                        onClick = { viewModel.openItemById(current.item.id) }, subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.screening_recommendations_screen_subtitle_open_this_title_s_existing_details))
                } else {
                    Text(if (!state.ready) stringResource(com.hanan_bhatti.cobalt.R.string.screening_pick_loading_pick)
                        else if (excluded.isNotEmpty()) stringResource(com.hanan_bhatti.cobalt.R.string.screening_pick_seen_picks)
                        else stringResource(com.hanan_bhatti.cobalt.R.string.screening_pick_no_picks),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    ExpressiveSettingsNavigationItem(stringResource(com.hanan_bhatti.cobalt.R.string.settings_nav_saved_titles), ::openMedia, subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.screening_recommendations_screen_subtitle_open_your_collection_in_media))
                    if (excluded.isNotEmpty()) TextButton(onClick = { excluded.clear(); retained = null; revision++ }) { Text(stringResource(R.string.screening_recommendations_screen_start_again)) }
                }
                (state.error ?: publicationError)?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = { publicationRevision++; viewModel.screening.refresh() }) { Text(stringResource(R.string.screening_recommendations_screen_try_again)) }
                }
            }
        }
    }
    feedbackTarget?.let { target -> ScreeningFeedbackSheet(target.pick.item.title, busy, ::feedback, onDismiss = { feedbackTarget = null }) }
}

