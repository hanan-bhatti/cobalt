package com.hanan_bhatti.cobalt.ui.screens.info

import androidx.compose.ui.res.stringResource
import com.hanan_bhatti.cobalt.ui.theme.toThemeColor
import androidx.compose.foundation.shape.CircleShape
import android.content.Context
import androidx.compose.animation.animateContentSize
import androidx.annotation.DrawableRes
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.ui.components.common.AppVersionBadge
import com.hanan_bhatti.cobalt.ui.components.common.bounceClick
import com.hanan_bhatti.cobalt.util.AppVersionManager
import com.hanan_bhatti.cobalt.ui.viewmodel.CobaltViewModel

private data class FaqCategory(
    val id: String,
    val name: String,
    @param:DrawableRes val iconRes: Int,
    val accentColor: Color
)

private data class ExpressiveFaqItem(
    val id: String,
    val categoryId: String,
    val question: String,
    val answer: String,
    @param:androidx.annotation.StringRes val legacyQuestionRes: Int
)

/**
 * Custom Redesigned Expressive Support & Help Center Hub for Cobalt.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SupportScreen(
    viewModel: com.hanan_bhatti.cobalt.ui.viewmodel.CobaltViewModel? = null,
    onNavigateBack: () -> Unit,
    onNavigateToFeedback: (tabIndex: Int) -> Unit,
    modifier: Modifier = Modifier
) {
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
                                    painter = painterResource(id = R.drawable.ic_custom_help),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.support_screen_help_support),
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = stringResource(R.string.support_screen_knowledge_base_faq),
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
                        modifier = Modifier.testTag("back_button_support")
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
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            ExpressiveHelpCenterContent(onNavigateToFeedback = onNavigateToFeedback)
        }
    }
}

@Composable
private fun ExpressiveHelpCenterContent(
    onNavigateToFeedback: (tabIndex: Int) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategoryId by remember { mutableStateOf<String?>(null) }
    val expandedItems = remember { mutableStateMapOf<String, Boolean>() }
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("cobalt_prefs", Context.MODE_PRIVATE) }

    val isDark = com.hanan_bhatti.cobalt.ui.theme.LocalIsDarkTheme.current
    val categories = listOf(
        FaqCategory("getting_started", stringResource(R.string.support_topic_getting_started), R.drawable.ic_custom_star, com.hanan_bhatti.cobalt.ui.theme.CategoryCode.toThemeColor(isDark)),
        FaqCategory("ai_ocr", stringResource(R.string.support_topic_ai_ocr), R.drawable.ic_custom_ocr, com.hanan_bhatti.cobalt.ui.theme.CategoryMedia.toThemeColor(isDark)),
        FaqCategory("sync", stringResource(R.string.support_topic_sync), R.drawable.ic_custom_privacy, com.hanan_bhatti.cobalt.ui.theme.CategoryLink.toThemeColor(isDark)),
        FaqCategory("voice", stringResource(R.string.support_topic_voice), R.drawable.ic_custom_voice, com.hanan_bhatti.cobalt.ui.theme.CategoryAudio.toThemeColor(isDark)),
        FaqCategory("widgets", stringResource(R.string.support_topic_widgets), R.drawable.ic_custom_tools, com.hanan_bhatti.cobalt.ui.theme.CategoryImage.toThemeColor(isDark))
    )

    val faqList = listOf(
        ExpressiveFaqItem(
            "capture",
            "getting_started",
            stringResource(R.string.support_faq_capture_question),
            stringResource(R.string.support_faq_capture_answer),
            R.string.support_faq_capture_legacy_question
        ),
        ExpressiveFaqItem(
            "organize",
            "getting_started",
            stringResource(R.string.support_faq_organize_question),
            stringResource(R.string.support_faq_organize_answer),
            R.string.support_faq_organize_legacy_question
        ),
        ExpressiveFaqItem(
            "side_dock",
            "getting_started",
            stringResource(R.string.support_faq_side_dock_question),
            stringResource(R.string.support_faq_side_dock_answer),
            R.string.support_faq_side_dock_legacy_question
        ),
        ExpressiveFaqItem(
            "vision_ocr",
            "ai_ocr",
            stringResource(R.string.support_faq_vision_ocr_question),
            stringResource(R.string.support_faq_vision_ocr_answer),
            R.string.support_faq_vision_ocr_legacy_question
        ),
        ExpressiveFaqItem(
            "gemini_settings",
            "ai_ocr",
            stringResource(R.string.support_faq_gemini_settings_question),
            stringResource(R.string.support_faq_gemini_settings_answer),
            R.string.support_faq_gemini_settings_legacy_question
        ),
        ExpressiveFaqItem(
            "media_search",
            "ai_ocr",
            stringResource(R.string.support_faq_media_search_question),
            stringResource(R.string.support_faq_media_search_answer),
            R.string.support_faq_media_search_legacy_question
        ),
        ExpressiveFaqItem(
            "local_data",
            "sync",
            stringResource(R.string.support_faq_local_data_question),
            stringResource(R.string.support_faq_local_data_answer),
            R.string.support_faq_local_data_legacy_question
        ),
        ExpressiveFaqItem(
            "offline",
            "sync",
            stringResource(R.string.support_faq_offline_question),
            stringResource(R.string.support_faq_offline_answer),
            R.string.support_faq_offline_legacy_question
        ),
        ExpressiveFaqItem(
            "voice_transcription",
            "voice",
            stringResource(R.string.support_faq_voice_transcription_question),
            stringResource(R.string.support_faq_voice_transcription_answer),
            R.string.support_faq_voice_transcription_legacy_question
        ),
        ExpressiveFaqItem(
            "audio_controls",
            "voice",
            stringResource(R.string.support_faq_audio_controls_question),
            stringResource(R.string.support_faq_audio_controls_answer),
            R.string.support_faq_audio_controls_legacy_question
        ),
        ExpressiveFaqItem(
            "widgets",
            "widgets",
            stringResource(R.string.support_faq_widgets_question),
            stringResource(R.string.support_faq_widgets_answer),
            R.string.support_faq_widgets_legacy_question
        ),
        ExpressiveFaqItem(
            "customize",
            "widgets",
            stringResource(R.string.support_faq_customize_question),
            stringResource(R.string.support_faq_customize_answer),
            R.string.support_faq_customize_legacy_question
        )
    )

    val helpfulFeedback = remember(prefs) {
        val votes = prefs.all
        mutableStateMapOf<String, Boolean>().apply {
            faqList.forEach { item ->
                val vote = (votes["faq_vote_${item.id}"] as? Boolean)
                    ?: (votes["faq_${context.getString(item.legacyQuestionRes)}"] as? Boolean)
                if (vote != null) put(item.id, vote)
            }
        }
    }

    val filteredFaqs = remember(searchQuery, selectedCategoryId, faqList) {
        faqList.filter { item ->
            val matchesCategory = selectedCategoryId == null || item.categoryId == selectedCategoryId
            val matchesSearch = searchQuery.isBlank() ||
                item.question.contains(searchQuery, ignoreCase = true) ||
                item.answer.contains(searchQuery, ignoreCase = true)
            matchesCategory && matchesSearch
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().imePadding(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Expressive Hero Search Banner
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.primaryContainer,
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                )
                            ),
                            shape = RoundedCornerShape(24.dp)
                        )
                        .padding(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column {
                                Text(
                                    text = stringResource(R.string.support_screen_how_can_we_help),
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = stringResource(R.string.support_screen_search_faqs_or_explore_categories_below),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                )
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.release_version, AppVersionManager.currentVersionName),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Search Input Field
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text(stringResource(R.string.support_screen_search_help_articles_faqs), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
                            leadingIcon = {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_custom_search),
                                    contentDescription = stringResource(R.string.support_screen_a11y_search),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_custom_close),
                                            contentDescription = stringResource(R.string.support_screen_a11y_clear),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            maxLines = 1,
                            textStyle = MaterialTheme.typography.bodyMedium,
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = Color.Transparent
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("support_search_input")
                        )
                    }
                }
            }
        }

        // Category Filter Chips
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.support_screen_categories),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.secondary,
                    letterSpacing = 1.sp
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(end = 12.dp)
                ) {
                    item {
                        FilterChip(
                            selected = selectedCategoryId == null,
                            onClick = { selectedCategoryId = null },
                            label = { Text(stringResource(com.hanan_bhatti.cobalt.R.string.support_all_topics_count, faqList.size)) },
                            shape = CircleShape,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }

                    items(categories) { category ->
                        val count = faqList.count { it.categoryId == category.id }
                        val isSelected = selectedCategoryId == category.id
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedCategoryId = if (isSelected) null else category.id },
                            leadingIcon = {
                                Icon(
                                    painter = painterResource(id = category.iconRes),
                                    contentDescription = null,
                                    tint = if (isSelected) MaterialTheme.colorScheme.onPrimary else category.accentColor,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(stringResource(com.hanan_bhatti.cobalt.R.string.support_topic_count, category.name, count)) },
                            shape = CircleShape,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }
            }
        }

        // FAQ Items List
        items(filteredFaqs.size, key = { filteredFaqs[it].id }) { index ->
            val item = filteredFaqs[index]
            val isExpanded = expandedItems[item.id] == true
            val category = categories.find { it.id == item.categoryId } ?: categories.first()

            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                ),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .bounceClick()
                    .animateContentSize()
                    .clickable { expandedItems[item.id] = !isExpanded }
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                color = category.accentColor.copy(alpha = 0.15f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        painter = painterResource(id = category.iconRes),
                                        contentDescription = null,
                                        tint = category.accentColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Text(
                                text = item.question,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Icon(
                            painter = painterResource(id = if (isExpanded) R.drawable.ic_custom_chevron_up else R.drawable.ic_custom_chevron_down),
                            contentDescription = if (isExpanded) stringResource(R.string.disclosure_collapse) else stringResource(R.string.disclosure_expand),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    if (isExpanded) {
                        Spacer(modifier = Modifier.height(12.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = item.answer,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 22.sp
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // Interactive Answer Feedback Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(stringResource(R.string.support_screen_was_this_helpful), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                IconButton(
                                    onClick = {
                                        helpfulFeedback[item.id] = true
                                        prefs.edit().putBoolean("faq_vote_${item.id}", true).apply()
                                        com.hanan_bhatti.cobalt.util.HapticManager.performClick(context)
                                    },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_custom_helpful),
                                        contentDescription = stringResource(R.string.support_screen_a11y_helpful),
                                        tint = if (helpfulFeedback[item.id] == true) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        helpfulFeedback[item.id] = false
                                        prefs.edit().putBoolean("faq_vote_${item.id}", false).apply()
                                        com.hanan_bhatti.cobalt.util.HapticManager.performClick(context)
                                    },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_custom_unhelpful),
                                        contentDescription = stringResource(R.string.support_screen_a11y_not_helpful),
                                        tint = if (helpfulFeedback[item.id] == false) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }

                            OutlinedButton(
                                onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                    val clip = android.content.ClipData.newPlainText(context.getString(R.string.clipboard_faq_answer), "${item.question}\n\n${item.answer}")
                                    clipboard.setPrimaryClip(clip)
                                },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_custom_copy),
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(R.string.support_screen_copy), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }

        // Couldn't find answer footer action card
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                ),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.support_screen_still_need_help),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Text(
                        text = stringResource(R.string.support_screen_submit_a_bug_report_or_suggest_a_new_feature_directly_t),
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = { onNavigateToFeedback(0) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_custom_feedback),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.support_screen_report_bug), style = MaterialTheme.typography.labelMedium)
                        }

                        Button(
                            onClick = { onNavigateToFeedback(1) },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_custom_star),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.support_screen_feature_request), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}
