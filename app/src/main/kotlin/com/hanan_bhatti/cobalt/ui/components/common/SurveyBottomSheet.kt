package com.hanan_bhatti.cobalt.ui.components.common

import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.shape.CircleShape
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.testTag as sliderTestTag
import com.hanan_bhatti.cobalt.util.surveyReactionLabel
import com.hanan_bhatti.cobalt.util.surveyReactionEmoji
import kotlin.math.roundToInt
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.util.collectEnvironmentReport
import com.hanan_bhatti.cobalt.ui.viewmodel.CobaltViewModel
import com.hanan_bhatti.cobalt.util.FeedbackSubmissionManager
import com.hanan_bhatti.cobalt.util.SurveyResponse
import org.json.JSONObject

private data class SurveyChoice(
    val answer: String,
    @androidx.annotation.StringRes val labelResource: Int,
    @param:DrawableRes @get:DrawableRes val icon: Int
)
private val surveyAreas = listOf(
    SurveyChoice("Notes / Markdown", R.string.survey_choice_notes, R.drawable.ic_custom_text),
    SurveyChoice("Links", R.string.survey_choice_links, R.drawable.ic_custom_link),
    SurveyChoice("Images / video / audio", R.string.survey_choice_images_media, R.drawable.ic_custom_image),
    SurveyChoice("Folders / search", R.string.survey_choice_folders_search, R.drawable.ic_custom_folder),
    SurveyChoice("Media tracking", R.string.survey_choice_movies_tv, R.drawable.ic_custom_movie),
    SurveyChoice("Sharing", R.string.survey_choice_sharing, R.drawable.ic_custom_share),
    SurveyChoice("Saved history / storage", R.string.survey_choice_saved_history, R.drawable.ic_custom_history),
    SurveyChoice("Backups / bookmarks", R.string.survey_choice_backups, R.drawable.ic_custom_storage),
    SurveyChoice("Dock / OCR", R.string.survey_choice_dock_ocr, R.drawable.ic_custom_sidedock),
    SurveyChoice("Widgets", R.string.survey_choice_widgets, R.drawable.ic_settings_widgets),
    SurveyChoice("Appearance / fonts", R.string.survey_choice_appearance, R.drawable.ic_custom_settings),
    SurveyChoice("Reminders", R.string.survey_choice_reminders, R.drawable.ic_custom_reminder)
)
private val surveyImprovements = listOf(
    SurveyChoice("Editing / saving", R.string.survey_choice_editing_saving, R.drawable.ic_custom_text),
    SurveyChoice("Finding / organizing items", R.string.survey_choice_finding_things, R.drawable.ic_custom_search),
    SurveyChoice("Media tracking", R.string.survey_choice_movies_tv, R.drawable.ic_custom_movie),
    SurveyChoice("Sharing", R.string.survey_choice_sharing, R.drawable.ic_custom_share),
    SurveyChoice("Storage / migration", R.string.survey_choice_storage_updates, R.drawable.ic_custom_storage),
    SurveyChoice("Backups / bookmarks", R.string.survey_choice_backups, R.drawable.ic_custom_storage),
    SurveyChoice("Appearance / readability", R.string.survey_choice_look_readability, R.drawable.ic_custom_settings),
    SurveyChoice("Dock / OCR", R.string.survey_choice_dock_ocr, R.drawable.ic_custom_sidedock),
    SurveyChoice("Speed / stability", R.string.survey_choice_speed_stability, R.drawable.ic_custom_sparkle)
)
private val surveyUpdateChoices = listOf(
    SurveyChoice("No problems noticed", R.string.survey_choice_no_problems_noticed, R.drawable.ic_custom_check),
    SurveyChoice("Something missing or changed unexpectedly", R.string.survey_choice_something_changed, R.drawable.ic_custom_feedback),
    SurveyChoice("Update / migration trouble", R.string.survey_choice_migration_trouble, R.drawable.ic_custom_sync),
    SurveyChoice("Not sure", R.string.survey_choice_not_sure, R.drawable.ic_custom_help),
    SurveyChoice("I haven’t upgraded", R.string.survey_choice_i_haven_t_upgraded, R.drawable.ic_custom_history)
)

private fun surveyReactionResource(score: Int): Int = when (score) {
    in 1..2 -> R.string.survey_ui_very_poorly
    in 3..4 -> R.string.survey_reaction_poorly
    in 5..6 -> R.string.survey_reaction_mixed
    in 7..8 -> R.string.survey_reaction_well
    else -> R.string.survey_ui_very_well
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
@Suppress("UNUSED_PARAMETER")
fun SurveyBottomSheet(
    viewModel: CobaltViewModel,
    onDismissRequest: () -> Unit,
    sheetState: SheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
    ),
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val environment = remember(context) { collectEnvironmentReport(context) }
    var responseJson by rememberSaveable { mutableStateOf(SurveyResponse().toJson().toString()) }
    val response = remember(responseJson) { SurveyResponse.fromJson(JSONObject(responseJson)) }
    var status by remember { mutableStateOf<String?>(null) }
    var emailError by remember { mutableStateOf(false) }
    fun displayChoice(answer: String?, choices: List<SurveyChoice>): String? =
        choices.firstOrNull { it.answer == answer }?.let { context.getString(it.labelResource) } ?: answer
    val displayResponse = response.copy(
        overall = response.reactionScore?.let { context.getString(surveyReactionResource(it)) } ?: response.overall,
        areasUsed = response.areasUsed.map { displayChoice(it, surveyAreas) ?: it },
        updateExperience = displayChoice(response.updateExperience, surveyUpdateChoices),
        improvementArea = displayChoice(response.improvementArea, surveyImprovements)
    )
    val emailBody = FeedbackSubmissionManager.formatSurveyEmail(context, displayResponse, environment.deviceModel,
        environment.osVersion, environment.appVersion)
    ModalBottomSheet(onDismissRequest = onDismissRequest, sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        tonalElevation = 3.dp, modifier = modifier) {
        SurveySheetContent(response, onResponseChange = {
            responseJson = it.toJson().toString()
            status = null
        }, version = environment.appVersion, emailBody = emailBody,
            onDismissRequest = onDismissRequest, status = status, emailError = emailError,
            onSendEmail = {
                val opened = FeedbackSubmissionManager.launchSurveyEmail(context, environment.appVersion, emailBody)
                emailError = !opened
                status = if (opened) context.getString(R.string.survey_ui_email_ready)
                    else context.getString(R.string.survey_ui_email_unavailable)
            }, onCopy = { FeedbackSubmissionManager.copyToClipboard(context, context.getString(R.string.survey_ui_clipboard_label), emailBody) })
    }
}

/** The same content is rendered in UI tests; the email action is injected to avoid sending test feedback. */
@Composable
internal fun SurveySheetContent(
    response: SurveyResponse,
    onResponseChange: (SurveyResponse) -> Unit,
    version: String,
    emailBody: String,
    onDismissRequest: () -> Unit,
    onSendEmail: () -> Unit,
    onCopy: () -> Boolean,
    modifier: Modifier = Modifier,
    initialStep: Int = 1,
    status: String? = null,
    emailError: Boolean = false
) {
    var step by rememberSaveable { mutableIntStateOf(initialStep) }
    var preview by rememberSaveable { mutableStateOf(false) }
    var copied by remember { mutableStateOf(false) }
    val list = rememberLazyListState()
    val height = LocalConfiguration.current.screenHeightDp.dp * 0.88f
    LaunchedEffect(step) { list.scrollToItem(0) }
    Column(modifier.fillMaxWidth().heightIn(max = height)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(48.dp).background(Brush.linearGradient(listOf(
                MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.tertiaryContainer)), RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.ic_custom_survey), null,
                    tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(R.string.survey_bottom_sheet_make_cobalt_better), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.survey_bottom_sheet_a_few_taps_your_honest_take), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onDismissRequest) {
                Icon(painterResource(R.drawable.ic_custom_close), stringResource(R.string.survey_ui_close_survey), Modifier.size(20.dp))
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 8.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SurveyStepPill("1", stringResource(R.string.survey_ui_your_experience), active = step == 1, done = step > 1, modifier = Modifier.weight(1f))
            SurveyStepPill("2", stringResource(R.string.survey_ui_your_ideas), active = step == 2, done = false, modifier = Modifier.weight(1f))
        }
        LazyColumn(Modifier.weight(1f).imePadding().testTag("survey_questions"), state = list,
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (step == 1) {
                item(key = "experience") {
                    SurveyQuestionCard(stringResource(R.string.survey_ui_how_s_cobalt_been_for_you), stringResource(R.string.survey_ui_slide_from_1_to_10_or_leave_it_blank), R.drawable.ic_custom_heart) {
                        response.reactionScore?.let { score ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(surveyReactionEmoji(score), style = MaterialTheme.typography.headlineMedium)
                                Text(stringResource(surveyReactionResource(score)), style = MaterialTheme.typography.titleSmall)
                            }
                        }
                        OptionalSurveySlider(response.reactionScore, stringResource(R.string.survey_ui_very_poorly), stringResource(R.string.survey_ui_very_well), "survey_reaction_slider") { score ->
                            onResponseChange(response.copy(reactionScore = score, overall = score?.let(::surveyReactionLabel)))
                        }
                    }
                }
                item(key = "used") {
                    SurveyQuestionCard(stringResource(R.string.survey_ui_what_have_you_been_using), stringResource(R.string.survey_ui_pick_as_many_as_you_like), R.drawable.ic_custom_checklist) {
                        SurveyChoices(surveyAreas, selected = { it in response.areasUsed }) {
                            onResponseChange(response.copy(areasUsed = if (it in response.areasUsed) response.areasUsed - it
                                else response.areasUsed + it))
                        }
                    }
                }
                item(key = "update") {
                    SurveyQuestionCard(stringResource(R.string.survey_ui_how_did_the_update_go), stringResource(R.string.survey_ui_new_here_that_s_an_option_too), R.drawable.ic_custom_sync) {
                        SurveyChoices(surveyUpdateChoices, selected = { response.updateExperience == it }) {
                            onResponseChange(response.copy(updateExperience = it.takeUnless { it == response.updateExperience }))
                        }
                    }
                }
            } else {
                item(key = "improve") {
                    SurveyQuestionCard(stringResource(R.string.survey_ui_what_should_we_polish_next), stringResource(R.string.survey_ui_choose_one_existing_area), R.drawable.ic_custom_sparkle) {
                        SurveyChoices(surveyImprovements, selected = { response.improvementArea == it }) {
                            onResponseChange(response.copy(improvementArea = it.takeUnless { it == response.improvementArea }))
                        }
                    }
                }
                item(key = "details") {
                    SurveyQuestionCard(stringResource(R.string.survey_ui_anything_we_should_know), stringResource(R.string.survey_ui_what_happened_and_what_did_you_expect), R.drawable.ic_custom_feedback) {
                        OutlinedTextField(response.details, onValueChange = { onResponseChange(response.copy(details = it)) },
                            placeholder = { Text(stringResource(R.string.survey_bottom_sheet_a_small_annoyance_a_bug_or_an_idea), style = MaterialTheme.typography.bodyMedium) },
                            minLines = 3, maxLines = 5, shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth().testTag("survey_details_input"))
                    }
                }
                item(key = "recommendation") {
                    SurveyQuestionCard(stringResource(R.string.survey_ui_would_you_recommend_cobalt), stringResource(R.string.survey_ui_optional_leave_it_blank_if_it_s_too_early), R.drawable.ic_custom_star) {
                        OptionalSurveySlider(response.recommendation, stringResource(R.string.survey_ui_not_likely), stringResource(R.string.survey_ui_very_likely), "survey_recommendation_slider") { score ->
                            onResponseChange(response.copy(recommendation = score))
                        }
                    }
                }
                item(key = "email") {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Icon(painterResource(R.drawable.ic_custom_mail), null, tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp))
                        TextButton(onClick = { preview = !preview }) { Text(if (preview) stringResource(R.string.survey_ui_hide_email_preview) else stringResource(R.string.survey_ui_preview_email)) }
                        Spacer(Modifier.weight(1f))
                        Text(stringResource(R.string.survey_version, version), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(stringResource(R.string.survey_bottom_sheet_your_email_app_handles_sending_the_response_includes_ap),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (preview || emailError) Surface(shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface, modifier = Modifier.padding(top = 12.dp)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(emailBody, style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = { copied = onCopy() }) {
                                Icon(painterResource(R.drawable.ic_custom_copy), null, Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(if (copied) stringResource(R.string.survey_ui_copied) else stringResource(R.string.survey_ui_copy_response))
                            }
                        }
                    }
                }
            }
        }
        Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 12.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                status?.let { Text(it, style = MaterialTheme.typography.bodySmall,
                    color = if (emailError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant) }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (step == 2) OutlinedIconButton(onClick = { step = 1 }, modifier = Modifier.size(52.dp)) {
                        Icon(painterResource(R.drawable.ic_custom_back), stringResource(R.string.survey_ui_previous_step), Modifier.size(20.dp))
                    }
                    Button(onClick = { if (step == 1) step = 2 else onSendEmail() },
                        shape = RoundedCornerShape(18.dp), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 52.dp).bounceClick()
                            .testTag(if (step == 1) "survey_next_step_button" else "survey_send_email_button")) {
                        Icon(painterResource(if (step == 1) R.drawable.ic_custom_arrow_right else R.drawable.ic_custom_mail),
                            null, Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(if (step == 1) stringResource(R.string.survey_ui_next_your_ideas) else stringResource(R.string.survey_ui_send_via_email), fontWeight = FontWeight.SemiBold)
                    }
                }
                if (step == 1) Text(stringResource(R.string.survey_bottom_sheet_all_questions_are_optional_nothing_is_selected_for_you),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun SurveyStepPill(number: String, title: String, active: Boolean, done: Boolean, modifier: Modifier) {
    Surface(modifier, shape = RoundedCornerShape(12.dp), color = if (active) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceContainer) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (done) Icon(painterResource(R.drawable.ic_custom_check), null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
            else Text(number, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Text(title, style = MaterialTheme.typography.labelMedium, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal)
        }
    }
}

@Composable
private fun SurveyQuestionCard(title: String, subtitle: String, @DrawableRes icon: Int, content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f)), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)) {
                    Icon(painterResource(icon), null, Modifier.padding(8.dp).size(18.dp), tint = MaterialTheme.colorScheme.primary)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            content()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SurveyChoices(options: List<SurveyChoice>, selected: (String) -> Boolean, onSelect: (String) -> Unit) {
    val haptic = LocalHapticFeedback.current
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        options.forEach { option ->
            FilterChip(selected(option.answer), onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onSelect(option.answer)
            }, label = { Text(stringResource(option.labelResource), style = MaterialTheme.typography.labelLarge) },
                leadingIcon = { Icon(painterResource(option.icon), null, Modifier.size(16.dp)) },
                shape = CircleShape,
                colors = FilterChipDefaults.filterChipColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OptionalSurveySlider(
    value: Int?, lowLabel: String, highLabel: String, tag: String, onChange: (Int?) -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    // The hidden starting position is geometry only. It never becomes an answer until interaction.
    var gestureValue by remember { mutableFloatStateOf(value?.toFloat() ?: 1f) }
    val sliderState = rememberSliderState(gestureValue, 8, 1f..10f)
    LaunchedEffect(value) {
        val next = value?.toFloat() ?: 1f
        gestureValue = next
        sliderState.value = next
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(value?.let { stringResource(R.string.survey_rating_score, it) } ?: stringResource(R.string.survey_rating_unanswered), style = MaterialTheme.typography.titleSmall,
            color = if (value == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f))
        if (value != null) TextButton(onClick = { onChange(null) }, modifier = Modifier.testTag(tag + "_clear")) {
            Icon(painterResource(R.drawable.ic_custom_close), null, Modifier.size(14.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.survey_bottom_sheet_clear))
        }
    }
    val ratingDescription = value?.let { stringResource(R.string.survey_rating_description, it) }
        ?: stringResource(R.string.survey_rating_choose)
    Slider(
        state = sliderState,
        onValueChange = {
            sliderState.value = it
            gestureValue = it
            onChange(it.roundToInt().coerceIn(1, 10))
        },
        interactionSource = interaction,
        onValueChangeFinished = { onChange(gestureValue.roundToInt().coerceIn(1, 10)) },
        modifier = Modifier.fillMaxWidth().clearAndSetSemantics {
            sliderTestTag = tag
            stateDescription = ratingDescription
            progressBarRangeInfo = ProgressBarRangeInfo(value?.toFloat() ?: 1f, 1f..10f, 8)
            setProgress { score -> onChange(score.roundToInt().coerceIn(1, 10)); true }
        },
        thumb = { SliderDefaults.Thumb(interactionSource = interaction,
            modifier = Modifier.alpha(if (value == null) 0f else 1f)) },
        track = { state ->
            if (value == null) Box(Modifier.fillMaxWidth().height(12.dp)
                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), RoundedCornerShape(50)))
            else SliderDefaults.Track(sliderState = state)
        })
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(stringResource(R.string.survey_rating_scale_label, 1, lowLabel), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(stringResource(R.string.survey_rating_scale_label, 10, highLabel), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
