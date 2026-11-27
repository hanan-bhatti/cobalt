package com.example.ui.screens

import androidx.compose.ui.res.stringResource
import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.bounceClick
import com.example.util.AppVersionManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.res.painterResource
import com.example.R
import java.util.Locale
import java.util.TimeZone

data class FeedbackEnvironmentReport(
    val userEmail: String,
    val userId: String,
    val appVersion: String,
    val buildCode: Int,
    val buildTag: String,
    val deviceModel: String,
    val osVersion: String,
    val locale: String,
    val timezone: String
)

fun collectEnvironmentReport(
    context: Context,
    userEmail: String? = null,
    userId: String? = null
): FeedbackEnvironmentReport {
    var finalUserEmail = userEmail?.takeIf { it.isNotBlank() } ?: "Guest User"
    var finalUserId = userId?.takeIf { it.isNotBlank() } ?: "guest_session"

    val deviceModel = "${Build.MANUFACTURER.uppercase()} ${Build.MODEL}"
    val osVersion = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
    val locale = Locale.getDefault().toString()
    val timezone = TimeZone.getDefault().id

    return FeedbackEnvironmentReport(
        userEmail = finalUserEmail,
        userId = finalUserId,
        appVersion = AppVersionManager.currentVersionName,
        buildCode = AppVersionManager.currentVersionCode,
        buildTag = AppVersionManager.currentTag.label,
        deviceModel = deviceModel,
        osVersion = osVersion,
        locale = locale,
        timezone = timezone
    )
}

/**
 * Custom Expressive Feedback & Bug Reporting Hub for Cobalt.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedbackScreen(
    viewModel: com.example.ui.viewmodel.CobaltViewModel,
    onNavigateBack: () -> Unit,
    initialTab: Int = 0,
    modifier: Modifier = Modifier
) {
    val pagerState = androidx.compose.foundation.pager.rememberPagerState(
        initialPage = initialTab.coerceIn(0, 1),
        pageCount = { 2 }
    )
    val coroutineScope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_custom_feedback),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.feedback_screen_feedback_contributions),
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = stringResource(R.string.feedback_screen_community_bug_reporting),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                letterSpacing = 1.sp
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("back_button_feedback")
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_custom_back),
                            contentDescription = stringResource(R.string.common_back),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            // Segmented Floating Pill Selector
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val tabs = listOf(stringResource(R.string.feedback_ui_bug_tab), stringResource(R.string.feedback_ui_feature_tab))
                    tabs.forEachIndexed { index, title ->
                        val isSelected = pagerState.currentPage == index
                        val bgAnimColor by animateColorAsState(
                            targetValue = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                            animationSpec = androidx.compose.animation.core.tween(durationMillis = 200),
                            label = "tab_bg"
                        )
                        val textColor by animateColorAsState(
                            targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            animationSpec = androidx.compose.animation.core.tween(durationMillis = 200),
                            label = "tab_text"
                        )

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(bgAnimColor)
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    coroutineScope.launch {
                                        pagerState.animateScrollToPage(index)
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = textColor,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            androidx.compose.foundation.pager.HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalAlignment = Alignment.Top
            ) { page ->
                when (page) {
                    0 -> ExpressiveBugReportContent(viewModel = viewModel, onSuccess = onNavigateBack)
                    1 -> ExpressiveFeatureRequestContent(viewModel = viewModel, onSuccess = onNavigateBack)
                }
            }
        }
    }
}

@Composable
private fun ExpressiveBugReportContent(
    viewModel: com.example.ui.viewmodel.CobaltViewModel,
    onSuccess: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val userEmailState: String? = null
    val envReport = remember(context, userEmailState) {
        collectEnvironmentReport(context, userEmail = userEmailState)
    }

    var bugTitle by remember { mutableStateOf("") }
    var bugDescription by remember { mutableStateOf("") }
    val stepsToReproduce = remember { mutableStateListOf("") }

    var attachmentUri by remember { mutableStateOf<Uri?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }
    var submitSuccess by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val mediaPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            attachmentUri = uri
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 32.dp)
    ) {
        // Reporter Info Header Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth().testTag("reporter_info_header")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_custom_feedback),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.feedback_ui_reporter, envReport.userEmail),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.feedback_ui_device, envReport.deviceModel, envReport.osVersion),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.release_version, envReport.appVersion),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Bug Title
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.feedback_screen_bug_summary_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                OutlinedTextField(
                    value = bugTitle,
                    onValueChange = {
                        bugTitle = it
                        submitSuccess = false
                        if (it.isNotBlank()) errorMessage = null
                    },
                    placeholder = { Text(stringResource(R.string.feedback_screen_e_g_ocr_preview_freezes_on_rotation), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
                    singleLine = true,
                    maxLines = 1,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("bug_title_input")
                )
            }
        }

        // Detailed Description
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.feedback_screen_detailed_description),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                OutlinedTextField(
                    value = bugDescription,
                    onValueChange = {
                        bugDescription = it
                        submitSuccess = false
                        if (it.isNotBlank()) errorMessage = null
                    },
                    placeholder = { Text(stringResource(R.string.feedback_screen_describe_the_unexpected_behavior_and_steps_leading_up_t)) },
                    minLines = 3,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("bug_description_input")
                )
            }
        }

        // Dynamic N Steps to Reproduce
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.feedback_screen_steps_to_reproduce_optional),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    OutlinedButton(
                        onClick = { stepsToReproduce.add("") },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.bounceClick().testTag("add_step_button")
                    ) {
                        Icon(painter = painterResource(R.drawable.ic_custom_plus), contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.feedback_screen_add_step), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                }

                if (stepsToReproduce.isEmpty()) {
                    Text(
                        text = stringResource(R.string.feedback_screen_no_steps_added_yet_tap_add_step_to_list_exact_reproduct),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }
            }
        }

        itemsIndexed(stepsToReproduce) { index, stepText ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().animateContentSize()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        shape = CircleShape,
                        modifier = Modifier.size(24.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "${index + 1}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                    OutlinedTextField(
                        value = stepText,
                        onValueChange = { stepsToReproduce[index] = it },
                        placeholder = { Text(stringResource(com.example.R.string.feedback_step_hint, index + 1), style = MaterialTheme.typography.bodySmall) },
                        singleLine = true,
                        maxLines = 1,
                        textStyle = MaterialTheme.typography.bodyMedium,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
                        ),
                        modifier = Modifier.weight(1f).testTag("step_input_$index")
                    )
                    IconButton(
                        onClick = { stepsToReproduce.removeAt(index) },
                        modifier = Modifier.size(28.dp).bounceClick().testTag("delete_step_button_$index")
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_custom_close),
                            contentDescription = stringResource(R.string.feedback_screen_a11y_delete_step),
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Media Attachment Card
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.feedback_screen_screenshot_or_video_recording_optional),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                if (attachmentUri != null) {
                    val isVideo = remember(attachmentUri) {
                        attachmentUri?.let { com.example.util.FeedbackSubmissionManager.isMediaVideo(context, it) } ?: false
                    }
                    val fileDisplayName = remember(attachmentUri) {
                        attachmentUri?.let { com.example.util.FeedbackSubmissionManager.getFileDisplayName(context, it) } ?: context.getString(R.string.feedback_ui_attachment)
                    }
                    val fileSizeStr = remember(attachmentUri) {
                        attachmentUri?.let { com.example.util.FeedbackSubmissionManager.getFileSizeFormatted(context, it) } ?: ""
                    }
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            painter = painterResource(id = if (isVideo) R.drawable.ic_custom_video else R.drawable.ic_custom_image),
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Column {
                                    Text(if (isVideo) stringResource(R.string.feedback_ui_video_attached) else stringResource(R.string.feedback_ui_screenshot_attached), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                    val subtitle = if (fileSizeStr.isNotBlank()) "$fileDisplayName • $fileSizeStr" else fileDisplayName
                                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            IconButton(onClick = { attachmentUri = null }) {
                                Icon(painter = painterResource(id = R.drawable.ic_custom_close), contentDescription = stringResource(R.string.feedback_screen_a11y_remove), tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                } else {
                    OutlinedButton(
                        onClick = {
                            mediaPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                            )
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().bounceClick().testTag("attach_media_button")
                    ) {
                        Icon(painter = painterResource(R.drawable.ic_custom_attachment), contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.feedback_screen_attach_screenshot_or_recording))
                    }
                }
            }
        }

        if (errorMessage != null) {
            item {
                Text(
                    text = errorMessage!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Submit Button
        item {
            Spacer(modifier = Modifier.height(8.dp))

            if (submitSuccess) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(painter = painterResource(R.drawable.ic_custom_success_circle), contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                            Text(
                                text = stringResource(R.string.feedback_screen_bug_report_submitted_thank_you_for_helping_us_improve_c),
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    bugTitle = ""
                                    bugDescription = ""
                                    stepsToReproduce.clear()
                                    stepsToReproduce.add("")
                                    attachmentUri = null
                                    errorMessage = null
                                    submitSuccess = false
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(stringResource(R.string.feedback_screen_report_another), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            }

                            Button(
                                onClick = onSuccess,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(stringResource(R.string.common_done), maxLines = 1)
                            }
                        }
                    }
                }
            } else
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = {
                            if (bugTitle.isBlank() || bugDescription.isBlank()) {
                                errorMessage = context.getString(R.string.feedback_ui_bug_required)
                                return@Button
                            }

                            isSubmitting = true
                            coroutineScope.launch {
                                try {
                                    val attachmentInfo = attachmentUri?.let { uri ->
                                        val name = com.example.util.FeedbackSubmissionManager.getFileDisplayName(context, uri)
                                        val size = com.example.util.FeedbackSubmissionManager.getFileSizeFormatted(context, uri)
                                        val type = if (com.example.util.FeedbackSubmissionManager.isMediaVideo(context, uri)) "Video Recording" else "Screenshot"
                                        "- **$type**: `$name`${if (size.isNotBlank()) " ($size)" else ""}\n- _Note: Please tap GitHub's 'Attach files' button below to upload this file._"
                                    }
                                    val markdown = com.example.util.FeedbackSubmissionManager.formatBugReportMarkdown(
                                        title = bugTitle,
                                        description = bugDescription,
                                        steps = stepsToReproduce.toList(),
                                        userEmail = envReport.userEmail,
                                        deviceModel = envReport.deviceModel,
                                        osVersion = envReport.osVersion,
                                        appVersion = envReport.appVersion,
                                        attachmentInfo = attachmentInfo
                                    )
                                    viewModel.submitBugReport(
                                        context = context,
                                        title = bugTitle,
                                        description = bugDescription,
                                        steps = stepsToReproduce.toList(),
                                        attachmentUriStr = attachmentUri?.toString(),
                                        userEmail = envReport.userEmail,
                                        userId = envReport.userId,
                                        deviceModel = envReport.deviceModel,
                                        osVersion = envReport.osVersion,
                                        appVersion = envReport.appVersion
                                    )
                                    com.example.util.FeedbackSubmissionManager.launchGitHubIssue(
                                        context = context,
                                        title = "[Bug]: $bugTitle",
                                        body = markdown,
                                        labels = "bug",
                                        hasMediaAttachment = attachmentUri != null
                                    )
                                    submitSuccess = true
                                    com.example.util.HapticManager.performSuccess(context)
                                } catch (e: Exception) {
                                    com.example.util.SafeLogger.e("FeedbackScreen", "Bug report error: ${e.message}", e)
                                    submitSuccess = true
                                } finally {
                                    isSubmitting = false
                                }
                            }
                        },
                        shape = RoundedCornerShape(18.dp),
                        enabled = !isSubmitting,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier.fillMaxWidth().bounceClick().testTag("submit_bug_report_github_button")
                    ) {
                        if (isSubmitting) {
                            CircularWavyProgressIndicator(modifier = Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.feedback_screen_preparing_github_issue))
                        } else {
                            Icon(painter = painterResource(id = R.drawable.ic_custom_github), contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.feedback_screen_open_pre_filled_github_issue), fontWeight = FontWeight.Bold)
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            if (bugTitle.isBlank() || bugDescription.isBlank()) {
                                errorMessage = context.getString(R.string.feedback_ui_bug_required)
                                return@OutlinedButton
                            }

                            isSubmitting = true
                            coroutineScope.launch {
                                try {
                                    val attachmentInfo = attachmentUri?.let { uri ->
                                        val name = com.example.util.FeedbackSubmissionManager.getFileDisplayName(context, uri)
                                        val size = com.example.util.FeedbackSubmissionManager.getFileSizeFormatted(context, uri)
                                        val type = if (com.example.util.FeedbackSubmissionManager.isMediaVideo(context, uri)) "Video Recording" else "Screenshot"
                                        "- **$type**: `$name`${if (size.isNotBlank()) " ($size)" else ""}"
                                    }
                                    val markdown = com.example.util.FeedbackSubmissionManager.formatBugReportMarkdown(
                                        title = bugTitle,
                                        description = bugDescription,
                                        steps = stepsToReproduce.toList(),
                                        userEmail = envReport.userEmail,
                                        deviceModel = envReport.deviceModel,
                                        osVersion = envReport.osVersion,
                                        appVersion = envReport.appVersion,
                                        attachmentInfo = attachmentInfo
                                    )
                                    viewModel.submitBugReport(
                                        context = context,
                                        title = bugTitle,
                                        description = bugDescription,
                                        steps = stepsToReproduce.toList(),
                                        attachmentUriStr = attachmentUri?.toString(),
                                        userEmail = envReport.userEmail,
                                        userId = envReport.userId,
                                        deviceModel = envReport.deviceModel,
                                        osVersion = envReport.osVersion,
                                        appVersion = envReport.appVersion
                                    )
                                    com.example.util.FeedbackSubmissionManager.launchEmailClient(
                                        context = context,
                                        subject = "[Cobalt Bug Report] $bugTitle",
                                        body = markdown,
                                        attachmentUri = attachmentUri
                                    )
                                    submitSuccess = true
                                    com.example.util.HapticManager.performSuccess(context)
                                } catch (e: Exception) {
                                    com.example.util.SafeLogger.e("FeedbackScreen", "Bug report error: ${e.message}", e)
                                    submitSuccess = true
                                } finally {
                                    isSubmitting = false
                                }
                            }
                        },
                        shape = RoundedCornerShape(18.dp),
                        enabled = !isSubmitting,
                        modifier = Modifier.fillMaxWidth().bounceClick().testTag("submit_bug_report_email_button")
                    ) {
                        Icon(painter = painterResource(id = R.drawable.ic_custom_mail), contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.feedback_screen_send_via_email_client), fontWeight = FontWeight.SemiBold)
                    }

                    OutlinedButton(
                        onClick = {
                            if (bugTitle.isBlank() || bugDescription.isBlank()) {
                                errorMessage = context.getString(R.string.feedback_ui_bug_required)
                                return@OutlinedButton
                            }

                            isSubmitting = true
                            coroutineScope.launch {
                                try {
                                    val attachmentInfo = attachmentUri?.let { uri ->
                                        val name = com.example.util.FeedbackSubmissionManager.getFileDisplayName(context, uri)
                                        val size = com.example.util.FeedbackSubmissionManager.getFileSizeFormatted(context, uri)
                                        val type = if (com.example.util.FeedbackSubmissionManager.isMediaVideo(context, uri)) "Video Recording" else "Screenshot"
                                        "- **$type**: `$name`${if (size.isNotBlank()) " ($size)" else ""}"
                                    }
                                    val markdown = com.example.util.FeedbackSubmissionManager.formatBugReportMarkdown(
                                        title = bugTitle,
                                        description = bugDescription,
                                        steps = stepsToReproduce.toList(),
                                        userEmail = envReport.userEmail,
                                        deviceModel = envReport.deviceModel,
                                        osVersion = envReport.osVersion,
                                        appVersion = envReport.appVersion,
                                        attachmentInfo = attachmentInfo
                                    )
                                    viewModel.submitBugReport(
                                        context = context,
                                        title = bugTitle,
                                        description = bugDescription,
                                        steps = stepsToReproduce.toList(),
                                        attachmentUriStr = attachmentUri?.toString(),
                                        userEmail = envReport.userEmail,
                                        userId = envReport.userId,
                                        deviceModel = envReport.deviceModel,
                                        osVersion = envReport.osVersion,
                                        appVersion = envReport.appVersion
                                    )
                                    com.example.util.FeedbackSubmissionManager.shareOrExportFeedback(
                                        context = context,
                                        title = "[Cobalt Bug Report] $bugTitle",
                                        content = markdown,
                                        fileName = "cobalt_bug_report.md",
                                        attachmentUri = attachmentUri
                                    )
                                    submitSuccess = true
                                    com.example.util.HapticManager.performSuccess(context)
                                } catch (e: Exception) {
                                    com.example.util.SafeLogger.e("FeedbackScreen", "Bug report error: ${e.message}", e)
                                    submitSuccess = true
                                } finally {
                                    isSubmitting = false
                                }
                            }
                        },
                        shape = RoundedCornerShape(18.dp),
                        enabled = !isSubmitting,
                        modifier = Modifier.fillMaxWidth().bounceClick().testTag("submit_bug_report_export_button")
                    ) {
                        Icon(painter = painterResource(id = R.drawable.ic_custom_share), contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.feedback_screen_share_or_save_report_file_md), fontWeight = FontWeight.SemiBold)
                    }
                }

        }
    }
}

@Composable
private fun ExpressiveFeatureRequestContent(
    viewModel: com.example.ui.viewmodel.CobaltViewModel,
    onSuccess: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val userEmailState: String? = null
    val envReport = remember(context, userEmailState) {
        collectEnvironmentReport(context, userEmail = userEmailState)
    }

    var featureTitle by remember { mutableStateOf("") }
    var problemStatement by remember { mutableStateOf("") }
    var proposedSolution by remember { mutableStateOf("") }
    var alternativesConsidered by remember { mutableStateOf("") }
    var selectedPriority by remember { mutableStateOf("Important") }
    var userConsent by remember { mutableStateOf(true) }

    var isSubmitting by remember { mutableStateOf(false) }
    var submitSuccess by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val priorities = listOf("Nice to Have", "Important", "Critical / Must-Have")

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 32.dp)
    ) {
        // Idea Author Info Header Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth().testTag("idea_author_info_header")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_custom_sparkle),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.feedback_ui_author, envReport.userEmail),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.feedback_ui_device, envReport.deviceModel, envReport.osVersion),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.release_version, envReport.appVersion),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Feature Title
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.feedback_screen_feature_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                OutlinedTextField(
                    value = featureTitle,
                    onValueChange = {
                        featureTitle = it
                        submitSuccess = false
                        if (it.isNotBlank()) errorMessage = null
                    },
                    placeholder = { Text(stringResource(R.string.feedback_screen_e_g_obsidian_vault_sync), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
                    singleLine = true,
                    maxLines = 1,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("feature_title_input")
                )
            }
        }

        // Problem Statement
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.feedback_screen_what_problem_does_this_feature_solve),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                OutlinedTextField(
                    value = problemStatement,
                    onValueChange = {
                        problemStatement = it
                        submitSuccess = false
                        if (it.isNotBlank()) errorMessage = null
                    },
                    placeholder = { Text(stringResource(R.string.feedback_screen_describe_the_friction_or_workflow_limitation_you_experi)) },
                    minLines = 2,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("feature_problem_input")
                )
            }
        }

        // Proposed Solution
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.feedback_screen_proposed_solution_design),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                OutlinedTextField(
                    value = proposedSolution,
                    onValueChange = {
                        proposedSolution = it
                        submitSuccess = false
                        if (it.isNotBlank()) errorMessage = null
                    },
                    placeholder = { Text(stringResource(R.string.feedback_screen_describe_how_you_envision_this_feature_working_in_cobal)) },
                    minLines = 3,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("feature_solution_input")
                )
            }
        }

        // Priority Level Chips
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.feedback_screen_importance_priority_level),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                val priorityList = remember { listOf("Nice to Have", "Important", "Critical") }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    priorityList.forEach { priority ->
                        val isSelected = selectedPriority == priority
                        val chipColor = when (priority) {
                            "Critical" -> MaterialTheme.colorScheme.error
                            "Important" -> MaterialTheme.colorScheme.primary
                            else -> com.example.ui.theme.SuccessGreen
                        }

                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedPriority = priority },
                            label = {
                                Text(
                                    text = stringResource(when (priority) {
                                        "Critical" -> R.string.feedback_ui_priority_critical
                                        "Important" -> R.string.feedback_ui_priority_important
                                        else -> R.string.feedback_ui_priority_optional
                                    }),
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            shape = CircleShape,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = chipColor,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Consent Checkbox Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().clickable { userConsent = !userConsent }
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Checkbox(
                        checked = userConsent,
                        onCheckedChange = { userConsent = it },
                        colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.primary)
                    )
                    Text(
                        text = stringResource(R.string.feedback_screen_i_consent_to_sharing_this_feature_request_to_help_guide),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (errorMessage != null) {
            item {
                Text(
                    text = errorMessage!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Submit Button
        item {
            Spacer(modifier = Modifier.height(8.dp))

            if (submitSuccess) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(painter = painterResource(R.drawable.ic_custom_sparkle), contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                            Text(
                                text = stringResource(R.string.feedback_screen_feature_request_submitted_we_love_your_ideas),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    featureTitle = ""
                                    problemStatement = ""
                                    proposedSolution = ""
                                    alternativesConsidered = ""
                                    errorMessage = null
                                    submitSuccess = false
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(stringResource(R.string.feedback_screen_new_request), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            }

                            Button(
                                onClick = onSuccess,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(stringResource(R.string.common_done), maxLines = 1)
                            }
                        }
                    }
                }
            } else
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = {
                            if (featureTitle.isBlank() || problemStatement.isBlank() || proposedSolution.isBlank()) {
                                errorMessage = context.getString(R.string.feedback_ui_feature_required)
                                return@Button
                            }

                            isSubmitting = true
                            coroutineScope.launch {
                                try {
                                    val markdown = com.example.util.FeedbackSubmissionManager.formatFeatureRequestMarkdown(
                                        title = featureTitle,
                                        problemStatement = problemStatement,
                                        proposedSolution = proposedSolution,
                                        priority = selectedPriority,
                                        userEmail = envReport.userEmail,
                                        deviceModel = envReport.deviceModel,
                                        osVersion = envReport.osVersion,
                                        appVersion = envReport.appVersion
                                    )
                                    viewModel.submitFeatureRequest(
                                        context = context,
                                        title = featureTitle,
                                        problemStatement = problemStatement,
                                        proposedSolution = proposedSolution,
                                        priority = selectedPriority,
                                        userConsent = userConsent,
                                        userEmail = envReport.userEmail,
                                        userId = envReport.userId,
                                        deviceModel = envReport.deviceModel,
                                        osVersion = envReport.osVersion,
                                        appVersion = envReport.appVersion
                                    )
                                    com.example.util.FeedbackSubmissionManager.launchGitHubIssue(
                                        context = context,
                                        title = "[Feature]: $featureTitle",
                                        body = markdown,
                                        labels = "enhancement"
                                    )
                                    submitSuccess = true
                                    com.example.util.HapticManager.performSuccess(context)
                                } catch (e: Exception) {
                                    com.example.util.SafeLogger.e("FeedbackScreen", "Feature request error: ${e.message}", e)
                                    submitSuccess = true
                                } finally {
                                    isSubmitting = false
                                }
                            }
                        },
                        shape = RoundedCornerShape(18.dp),
                        enabled = !isSubmitting,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier.fillMaxWidth().bounceClick().testTag("submit_feature_request_github_button")
                    ) {
                        if (isSubmitting) {
                            CircularWavyProgressIndicator(modifier = Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.feedback_screen_preparing_github_request))
                        } else {
                            Icon(painter = painterResource(id = R.drawable.ic_custom_github), contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.feedback_screen_open_pre_filled_github_request), fontWeight = FontWeight.Bold)
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            if (featureTitle.isBlank() || problemStatement.isBlank() || proposedSolution.isBlank()) {
                                errorMessage = context.getString(R.string.feedback_ui_feature_required)
                                return@OutlinedButton
                            }

                            isSubmitting = true
                            coroutineScope.launch {
                                try {
                                    val markdown = com.example.util.FeedbackSubmissionManager.formatFeatureRequestMarkdown(
                                        title = featureTitle,
                                        problemStatement = problemStatement,
                                        proposedSolution = proposedSolution,
                                        priority = selectedPriority,
                                        userEmail = envReport.userEmail,
                                        deviceModel = envReport.deviceModel,
                                        osVersion = envReport.osVersion,
                                        appVersion = envReport.appVersion
                                    )
                                    viewModel.submitFeatureRequest(
                                        context = context,
                                        title = featureTitle,
                                        problemStatement = problemStatement,
                                        proposedSolution = proposedSolution,
                                        priority = selectedPriority,
                                        userConsent = userConsent,
                                        userEmail = envReport.userEmail,
                                        userId = envReport.userId,
                                        deviceModel = envReport.deviceModel,
                                        osVersion = envReport.osVersion,
                                        appVersion = envReport.appVersion
                                    )
                                    com.example.util.FeedbackSubmissionManager.launchEmailClient(
                                        context = context,
                                        subject = "[Cobalt Feature Request] $featureTitle",
                                        body = markdown
                                    )
                                    submitSuccess = true
                                    com.example.util.HapticManager.performSuccess(context)
                                } catch (e: Exception) {
                                    com.example.util.SafeLogger.e("FeedbackScreen", "Feature request error: ${e.message}", e)
                                    submitSuccess = true
                                } finally {
                                    isSubmitting = false
                                }
                            }
                        },
                        shape = RoundedCornerShape(18.dp),
                        enabled = !isSubmitting,
                        modifier = Modifier.fillMaxWidth().bounceClick().testTag("submit_feature_request_email_button")
                    ) {
                        Icon(painter = painterResource(id = R.drawable.ic_custom_mail), contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.feedback_screen_send_via_email_client), fontWeight = FontWeight.SemiBold)
                    }

                    OutlinedButton(
                        onClick = {
                            if (featureTitle.isBlank() || problemStatement.isBlank() || proposedSolution.isBlank()) {
                                errorMessage = context.getString(R.string.feedback_ui_feature_required)
                                return@OutlinedButton
                            }

                            isSubmitting = true
                            coroutineScope.launch {
                                try {
                                    val markdown = com.example.util.FeedbackSubmissionManager.formatFeatureRequestMarkdown(
                                        title = featureTitle,
                                        problemStatement = problemStatement,
                                        proposedSolution = proposedSolution,
                                        priority = selectedPriority,
                                        userEmail = envReport.userEmail,
                                        deviceModel = envReport.deviceModel,
                                        osVersion = envReport.osVersion,
                                        appVersion = envReport.appVersion
                                    )
                                    viewModel.submitFeatureRequest(
                                        context = context,
                                        title = featureTitle,
                                        problemStatement = problemStatement,
                                        proposedSolution = proposedSolution,
                                        priority = selectedPriority,
                                        userConsent = userConsent,
                                        userEmail = envReport.userEmail,
                                        userId = envReport.userId,
                                        deviceModel = envReport.deviceModel,
                                        osVersion = envReport.osVersion,
                                        appVersion = envReport.appVersion
                                    )
                                    com.example.util.FeedbackSubmissionManager.shareOrExportFeedback(
                                        context = context,
                                        title = "[Cobalt Feature Request] $featureTitle",
                                        content = markdown,
                                        fileName = "cobalt_feature_request.md"
                                    )
                                    submitSuccess = true
                                    com.example.util.HapticManager.performSuccess(context)
                                } catch (e: Exception) {
                                    com.example.util.SafeLogger.e("FeedbackScreen", "Feature request error: ${e.message}", e)
                                    submitSuccess = true
                                } finally {
                                    isSubmitting = false
                                }
                            }
                        },
                        shape = RoundedCornerShape(18.dp),
                        enabled = !isSubmitting,
                        modifier = Modifier.fillMaxWidth().bounceClick().testTag("submit_feature_request_export_button")
                    ) {
                        Icon(painter = painterResource(id = R.drawable.ic_custom_share), contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.feedback_screen_share_or_save_request_file_md), fontWeight = FontWeight.SemiBold)
                    }
                }

        }
    }
}
