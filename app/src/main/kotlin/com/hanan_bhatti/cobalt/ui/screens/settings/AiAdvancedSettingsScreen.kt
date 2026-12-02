package com.hanan_bhatti.cobalt.ui.screens.settings

import com.hanan_bhatti.cobalt.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.*
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hanan_bhatti.cobalt.data.remote.ai.AiProviderStore
import com.hanan_bhatti.cobalt.data.remote.ai.AiUsageStore
import com.hanan_bhatti.cobalt.ui.viewmodel.CobaltViewModel
import androidx.compose.ui.platform.LocalContext
import java.text.DateFormat
import java.util.Date
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsNavigationItem
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsFilledTextField
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsGroupLabel
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsIconBadge
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsPageScaffold

@Composable
internal fun AiAdvancedSettingsScreen(viewModel: CobaltViewModel, store: AiProviderStore, onBack: () -> Unit, onGuide: () -> Unit) {
    val detail by viewModel.settingsRepository.ocrSensitivity.collectAsState()
    var prompt by remember { mutableStateOf(store.prompt()) }
    var savedPrompt by remember { mutableStateOf(prompt) }
    var beforeRestore by remember { mutableStateOf<String?>(null) }
    var saved by remember { mutableStateOf(false) }
    SettingsPageScaffold(stringResource(com.hanan_bhatti.cobalt.R.string.settings_page_advanced_settings_title), stringResource(com.hanan_bhatti.cobalt.R.string.settings_page_advanced_settings_subtitle), onBack) {
        item {
            SettingsGroupLabel(stringResource(com.hanan_bhatti.cobalt.R.string.ai_advanced_settings_screen_section_text_detail))
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(24.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.ai_advanced_settings_screen_include_in_captures), style = MaterialTheme.typography.titleMedium)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Low" to stringResource(com.hanan_bhatti.cobalt.R.string.ai_capture_prominent), "Medium" to stringResource(com.hanan_bhatti.cobalt.R.string.ai_capture_clear), "High" to stringResource(com.hanan_bhatti.cobalt.R.string.ai_capture_all_readable)).forEach { (value, label) ->
                            FilterChip(selected = detail == value, onClick = { viewModel.settingsRepository.setOcrSensitivity(value) },
                                label = { Text(label) }, shape = CircleShape, modifier = Modifier.weight(1f))
                        }
                    }
                    Text(when (detail) {
                        "Low" -> stringResource(com.hanan_bhatti.cobalt.R.string.ai_capture_low_summary)
                        "High" -> stringResource(com.hanan_bhatti.cobalt.R.string.ai_capture_high_summary)
                        else -> stringResource(com.hanan_bhatti.cobalt.R.string.ai_capture_normal_summary)
                    }, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item {
            SettingsGroupLabel(stringResource(com.hanan_bhatti.cobalt.R.string.ai_advanced_settings_screen_section_capture_instructions))
            ExpressiveSettingsNavigationItem(stringResource(com.hanan_bhatti.cobalt.R.string.ai_capture_guide), onGuide,
                subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.ai_capture_guide_summary), compact = true,
                leadingIcon = { SettingsIconBadge(com.hanan_bhatti.cobalt.R.drawable.ic_custom_info) })
        }
        item {
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(24.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text(stringResource(R.string.ai_advanced_settings_screen_additional_instructions), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer) {
                            Text(if (savedPrompt.isBlank()) stringResource(com.hanan_bhatti.cobalt.R.string.ai_capture_default) else stringResource(com.hanan_bhatti.cobalt.R.string.ai_capture_custom), style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                        }
                    }
                    SettingsFilledTextField(prompt, { prompt = it; saved = false }, stringResource(com.hanan_bhatti.cobalt.R.string.ai_capture_prompt_label),
                        stringResource(com.hanan_bhatti.cobalt.R.string.ai_capture_prompt_example), minLines = 6, maxLines = 12)
                    Text(if (prompt != savedPrompt) stringResource(com.hanan_bhatti.cobalt.R.string.ai_capture_unsaved) else if (saved) stringResource(com.hanan_bhatti.cobalt.R.string.ai_capture_saved) else stringResource(com.hanan_bhatti.cobalt.R.string.ai_capture_blank_default),
                        style = MaterialTheme.typography.labelMedium, color = if (saved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(enabled = prompt != savedPrompt, onClick = {
                        store.savePrompt(prompt.trim()); viewModel.settingsRepository.setCustomOcrPrompt(prompt.trim())
                        prompt = prompt.trim(); savedPrompt = prompt; saved = true
                    }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(R.string.ai_advanced_settings_screen_save_instructions)) }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        TextButton(enabled = prompt.isNotBlank(), onClick = { beforeRestore = prompt; prompt = ""; saved = false }) { Text(stringResource(R.string.ai_advanced_settings_screen_use_default)) }
                        beforeRestore?.let { previous -> TextButton(onClick = { prompt = previous; beforeRestore = null; saved = false }) { Text(stringResource(R.string.ai_advanced_settings_screen_undo)) } }
                    }
                }
            }
        }
        item {
            Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.ai_advanced_settings_screen_image_capture_only), style = MaterialTheme.typography.labelLarge)
                    Text(stringResource(R.string.ai_advanced_settings_screen_applies_to_full_images_and_selected_regions_cobalt_keep),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
internal fun AiPromptGuideScreen(onBack: () -> Unit) {
    val sections = listOf(
        stringResource(com.hanan_bhatti.cobalt.R.string.ai_capture_guide_scope_title) to stringResource(com.hanan_bhatti.cobalt.R.string.ai_capture_guide_scope_body),
        stringResource(com.hanan_bhatti.cobalt.R.string.ai_capture_guide_one_change_title) to stringResource(com.hanan_bhatti.cobalt.R.string.ai_capture_guide_one_change_body),
        stringResource(com.hanan_bhatti.cobalt.R.string.ai_capture_guide_language_title) to stringResource(com.hanan_bhatti.cobalt.R.string.ai_capture_guide_language_body),
        stringResource(com.hanan_bhatti.cobalt.R.string.ai_capture_guide_titles_title) to stringResource(com.hanan_bhatti.cobalt.R.string.ai_capture_guide_titles_body),
        stringResource(com.hanan_bhatti.cobalt.R.string.ai_capture_guide_formatting_title) to stringResource(com.hanan_bhatti.cobalt.R.string.ai_capture_guide_formatting_body),
        stringResource(com.hanan_bhatti.cobalt.R.string.ai_capture_guide_unclear_title) to stringResource(com.hanan_bhatti.cobalt.R.string.ai_capture_guide_unclear_body),
        stringResource(com.hanan_bhatti.cobalt.R.string.ai_capture_guide_links_title) to stringResource(com.hanan_bhatti.cobalt.R.string.ai_capture_guide_links_body),
        stringResource(com.hanan_bhatti.cobalt.R.string.ai_capture_guide_rewriting_title) to stringResource(com.hanan_bhatti.cobalt.R.string.ai_capture_guide_rewriting_body),
        stringResource(com.hanan_bhatti.cobalt.R.string.ai_capture_guide_format_title) to stringResource(com.hanan_bhatti.cobalt.R.string.ai_capture_guide_format_body),
        stringResource(com.hanan_bhatti.cobalt.R.string.ai_capture_guide_compare_title) to stringResource(com.hanan_bhatti.cobalt.R.string.ai_capture_guide_compare_body),
        stringResource(com.hanan_bhatti.cobalt.R.string.ai_capture_guide_restore_title) to stringResource(com.hanan_bhatti.cobalt.R.string.ai_capture_guide_restore_body)
    )
    SettingsPageScaffold(stringResource(com.hanan_bhatti.cobalt.R.string.settings_page_capture_instructions_title), stringResource(com.hanan_bhatti.cobalt.R.string.settings_page_capture_instructions_subtitle), onBack) {
        sections.forEach { (title, body) ->
            item {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(title, style = MaterialTheme.typography.titleLarge)
                    Text(body, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

