/*
 * Cobalt - A universal capture and personal knowledge archive
 * Copyright (C) 2026 Hanan Bhatti
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package com.hanan_bhatti.cobalt.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.*
import androidx.compose.animation.core.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.data.model.SavedItemType
import androidx.compose.ui.res.painterResource
import java.util.Locale
import com.hanan_bhatti.cobalt.ui.viewmodel.CobaltViewModel
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.hanan_bhatti.cobalt.ui.components.common.bounceClick
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.Manifest
import android.content.Intent
import android.os.Build
import android.content.Context
import com.hanan_bhatti.cobalt.ui.theme.SuccessGreen
import com.hanan_bhatti.cobalt.ui.theme.toThemeColor
import androidx.compose.foundation.isSystemInDarkTheme
import com.hanan_bhatti.cobalt.ui.theme.CategoryLink
import com.hanan_bhatti.cobalt.ui.theme.CategoryImage
import com.hanan_bhatti.cobalt.ui.theme.CategoryVideo
import com.hanan_bhatti.cobalt.ui.theme.CategoryText
import com.hanan_bhatti.cobalt.ui.theme.CategoryCode
import com.hanan_bhatti.cobalt.ui.theme.CategoryAudio
import com.hanan_bhatti.cobalt.ui.theme.CategoryMedia
import android.net.Uri
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.Role
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsNavigationItem
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsBottomSheet
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsGroupLabel
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsIconBadge
import com.hanan_bhatti.cobalt.ui.components.archive.KnowledgeHeatmap
import com.hanan_bhatti.cobalt.ui.components.common.SurveyBottomSheet
import com.hanan_bhatti.cobalt.ui.components.common.settingsIconShape
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsCategory
import com.hanan_bhatti.cobalt.ui.theme.MainSettingsAccent

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    viewModel: CobaltViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToLegal: (String) -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToMovieApiKey: () -> Unit = {},
    onNavigateToTraktSync: () -> Unit = {},
    onNavigateToCategory: (String) -> Unit = {},
    onNavigateToPreferences: (SettingsCategory) -> Unit = { onNavigateToSettings() },
    onNavigateToWidgets: () -> Unit = { onNavigateToPreferences(SettingsCategory.WIDGETS) },
    onNavigateToSideDock: () -> Unit = { onNavigateToPreferences(SettingsCategory.FLOATING_DOCK) },
    showBackButton: Boolean = false
) {
    val items by viewModel.allItems.collectAsState()
    val archiveStyle by viewModel.settingsRepository.profileArchiveStyle.collectAsState()
    val dockEnabled by viewModel.settingsRepository.isFloatingOcrEnabled.collectAsState()
    val context = LocalContext.current
    val aiRevision by com.hanan_bhatti.cobalt.data.remote.ai.AiProviderStore.changes.collectAsState()
    val aiConnection = remember(aiRevision) { com.hanan_bhatti.cobalt.data.remote.ai.AiProviderStore(context).connection() }
    val geminiKey = aiConnection.key
    val reminders = remember(context) { com.hanan_bhatti.cobalt.util.AdaptiveReminderStore(context) }
    var remindersEnabled by remember { mutableStateOf(reminders.isRemindersEnabled) }
    var overlayAllowed by remember { mutableStateOf(android.provider.Settings.canDrawOverlays(context)) }
    var notificationsAllowed by remember { mutableStateOf(androidx.core.app.NotificationManagerCompat.from(context).areNotificationsEnabled()) }
    var showActivity by rememberSaveable { mutableStateOf(false) }
    var showSurvey by rememberSaveable { mutableStateOf(false) }
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                remindersEnabled = reminders.isRemindersEnabled
                overlayAllowed = android.provider.Settings.canDrawOverlays(context)
                notificationsAllowed = androidx.core.app.NotificationManagerCompat.from(context).areNotificationsEnabled()
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    val stats = remember(items) { archiveCategoryStats(items) }
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    val listState = rememberLazyListState()
    val off = stringResource(R.string.settings_off)
    val on = stringResource(R.string.settings_on)
    val permissionNeeded = stringResource(R.string.settings_permission_needed)

    Scaffold(
        modifier = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                },
                navigationIcon = {
                    if (showBackButton) IconButton(onClick = onNavigateBack) {
                        Icon(painterResource(R.drawable.ic_custom_back), stringResource(R.string.settings_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                scrollBehavior = scrollBehavior
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(padding).testTag("settings_overview_list"),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            item(key = "archive_preview") {
                Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(24.dp)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(R.string.settings_archive), style = MaterialTheme.typography.titleLarge)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.Center) {
                                    Text(
                                        pluralStringResource(R.plurals.settings_saved_item_count, items.size, java.text.NumberFormat.getInstance().format(items.size)),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.heightIn(min = 48.dp).wrapContentHeight(Alignment.CenterVertically)
                                    )
                                    TextButton(onClick = { showActivity = true }, contentPadding = PaddingValues(0.dp)) {
                                        Text(stringResource(R.string.settings_view_activity), style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                            }
                            ArchiveViewToggle(archiveStyle == "heatmap", viewModel.settingsRepository::setProfileArchiveStyle)
                        }
                        if (archiveStyle == "heatmap") {
                            com.hanan_bhatti.cobalt.ui.components.archive.KnowledgeHeatmap(items, compact = true)
                        } else {
                            ArchiveCategoryGrid(stats, onNavigateToCategory, isDark)
                        }
                    }
                }
            }
            item(key = "personalize") {
                SettingsOverviewGroup(stringResource(R.string.settings_personalize)) {
                    SettingsOverviewRow(R.string.settings_appearance, R.string.settings_appearance_summary, R.drawable.ic_settings_appearance, SettingsCategory.APPEARANCE, isDark, onClick = { onNavigateToPreferences(SettingsCategory.APPEARANCE) })
                    SettingsOverviewRow(R.string.settings_notes_folders, R.string.settings_notes_folders_summary, R.drawable.ic_custom_organization, SettingsCategory.ORGANIZATION, isDark, onClick = { onNavigateToPreferences(SettingsCategory.ORGANIZATION) })
                    SettingsOverviewRow(R.string.settings_widgets, R.string.settings_widgets_summary, R.drawable.ic_settings_widgets, SettingsCategory.WIDGETS, isDark, onClick = onNavigateToWidgets)
                }
            }
            item(key = "capture_reminders") {
                SettingsOverviewGroup(stringResource(R.string.settings_capture_reminders)) {
                    SettingsOverviewRow(R.string.settings_side_dock, R.string.settings_side_dock_summary, R.drawable.ic_settings_floating_dock, SettingsCategory.FLOATING_DOCK, isDark, if (!dockEnabled) off else if (!overlayAllowed) permissionNeeded else on, onNavigateToSideDock)
                    SettingsOverviewRow(R.string.settings_gemini, R.string.settings_gemini_summary, R.drawable.ic_settings_intelligence, SettingsCategory.INTELLIGENCE, isDark, if (aiConnection.provider == com.hanan_bhatti.cobalt.data.remote.ai.AiProvider.CUSTOM && aiConnection.baseUrl.isNotBlank() && geminiKey.isBlank()) "Endpoint saved" else stringResource(if (geminiKey.isBlank()) R.string.settings_not_set_up else R.string.settings_key_saved)) { onNavigateToPreferences(SettingsCategory.INTELLIGENCE) }
                    SettingsOverviewRow(R.string.settings_reminders, R.string.settings_reminders_summary, R.drawable.ic_custom_reminder, SettingsCategory.REMINDERS, isDark, if (!remindersEnabled) off else if (!notificationsAllowed) permissionNeeded else on) { onNavigateToPreferences(SettingsCategory.REMINDERS) }
                }
            }
            item(key = "library_device") {
                SettingsOverviewGroup(stringResource(R.string.settings_library_device)) {
                    SettingsOverviewRow(R.string.security_settings_title, R.string.security_settings_subtitle, R.drawable.ic_custom_shield_tick, SettingsCategory.SECURITY, isDark) { onNavigateToPreferences(SettingsCategory.SECURITY) }
                    SettingsOverviewRow(R.string.settings_media_providers, R.string.settings_media_providers_summary, R.drawable.ic_custom_movie, null, isDark, onClick = onNavigateToTraktSync)
                    SettingsOverviewRow(R.string.settings_backup_restore, R.string.settings_backup_restore_summary, R.drawable.ic_backup_verified, null, isDark) { onNavigateToLegal("backup_restore") }
                    SettingsOverviewRow(R.string.settings_import_export, R.string.settings_import_export_summary, R.drawable.ic_transfer_export, null, isDark) { onNavigateToLegal("import_export") }
                    SettingsOverviewRow(R.string.settings_storage, R.string.settings_storage_summary, R.drawable.ic_custom_storage, SettingsCategory.STORAGE_RECOVERY, isDark) { onNavigateToPreferences(SettingsCategory.STORAGE_RECOVERY) }
                    SettingsOverviewRow(R.string.settings_storage_update, R.string.settings_storage_update_summary, R.drawable.ic_custom_sync, null, isDark) { onNavigateToPreferences(SettingsCategory.DATA_MIGRATION) }
                    if (com.hanan_bhatti.cobalt.util.AppFeatureFlags.webCompanion) {
                        SettingsOverviewRow(R.string.settings_web_companion, R.string.settings_web_companion_summary, R.drawable.ic_custom_globe, SettingsCategory.WEB_COMPANION, isDark) { onNavigateToPreferences(SettingsCategory.WEB_COMPANION) }
                    }
                    SettingsOverviewRow(R.string.settings_background, R.string.settings_background_summary, R.drawable.ic_settings_system_health, SettingsCategory.SYSTEM_HEALTH, isDark) { onNavigateToPreferences(SettingsCategory.SYSTEM_HEALTH) }
                }
            }
            item(key = "help_about") {
                SettingsOverviewGroup(stringResource(R.string.settings_help_about)) {
                    SettingsOverviewRow(R.string.settings_help, R.string.settings_help_summary, R.drawable.ic_custom_help, null, isDark) { onNavigateToLegal("support") }
                    SettingsOverviewRow(R.string.settings_feedback, R.string.settings_feedback_summary, R.drawable.ic_custom_feedback, null, isDark) { onNavigateToLegal("feedback") }
                    SettingsOverviewRow(R.string.settings_survey, R.string.settings_survey_summary, R.drawable.ic_custom_survey, null, isDark) { showSurvey = true }
                    SettingsOverviewRow(R.string.settings_updates, R.string.settings_updates_summary, R.drawable.ic_custom_sync, null, isDark, com.hanan_bhatti.cobalt.util.AppVersionManager.currentVersionName) { onNavigateToLegal("release_updates") }
                    SettingsOverviewRow(R.string.settings_about, R.string.settings_about_summary, R.drawable.ic_custom_info, null, isDark) { onNavigateToLegal("about") }
                }
            }
            item(key = "developer_options") {
                val isDeveloperModeUnlocked by viewModel.isDeveloperModeUnlocked.collectAsState()
                if (isDeveloperModeUnlocked) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        onClick = { onNavigateToLegal("developer_settings") },
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.error.copy(alpha = 0.16f),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_custom_developer),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Developer Options",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.error
                                )
                                Text(
                                    text = "Experimental tools · Can reset app state",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                            Icon(
                                painter = painterResource(id = R.drawable.ic_custom_chevron_right),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
            item(key = "legal_version") {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), modifier = Modifier.fillMaxWidth()) {
                        TextButton(onClick = { onNavigateToLegal("privacy") }) { Text(stringResource(R.string.settings_privacy), style = MaterialTheme.typography.labelLarge) }
                        TextButton(onClick = { onNavigateToLegal("terms") }) { Text(stringResource(R.string.settings_terms), style = MaterialTheme.typography.labelLarge) }
                        TextButton(onClick = { onNavigateToLegal("licenses") }) { Text(stringResource(R.string.settings_licenses), style = MaterialTheme.typography.labelLarge) }
                    }
                    Text(stringResource(R.string.settings_app_version, com.hanan_bhatti.cobalt.util.AppVersionManager.currentVersionName, com.hanan_bhatti.cobalt.util.AppVersionManager.currentVersionCode), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
    if (showActivity) {
        SettingsBottomSheet(stringResource(R.string.settings_activity_title), stringResource(R.string.settings_activity_description), { showActivity = false }) {
            Column(Modifier.fillMaxWidth().heightIn(max = 560.dp).verticalScroll(rememberScrollState()).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                com.hanan_bhatti.cobalt.ui.components.archive.KnowledgeHeatmap(items, compact = true)
                SettingsGroupLabel(stringResource(R.string.settings_categories))
                ArchiveCategoryGrid(stats, { category -> showActivity = false; onNavigateToCategory(category) }, isDark)
            }
        }
    }
    if (showSurvey) {
        com.hanan_bhatti.cobalt.ui.components.common.SurveyBottomSheet(viewModel, onDismissRequest = { showSurvey = false })
    }
}

@Composable
private fun SettingsOverviewGroup(title: String, content: @Composable () -> Unit) {
    Column {
        SettingsGroupLabel(title)
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(24.dp)) {
            Column { content() }
        }
    }
}

@Composable
private fun SettingsOverviewRow(
    title: Int,
    subtitle: Int,
    icon: Int,
    category: SettingsCategory?,
    isDark: Boolean,
    value: String? = null,
    onClick: () -> Unit
) {
    val accent = when (title) {
        R.string.settings_appearance -> com.hanan_bhatti.cobalt.ui.theme.MainSettingsAccent.APPEARANCE
        R.string.settings_notes_folders -> com.hanan_bhatti.cobalt.ui.theme.MainSettingsAccent.NOTES_FOLDERS
        R.string.settings_widgets -> com.hanan_bhatti.cobalt.ui.theme.MainSettingsAccent.WIDGETS
        R.string.settings_side_dock -> com.hanan_bhatti.cobalt.ui.theme.MainSettingsAccent.SIDE_DOCK
        R.string.settings_gemini -> com.hanan_bhatti.cobalt.ui.theme.MainSettingsAccent.AI_MODELS
        R.string.settings_reminders -> com.hanan_bhatti.cobalt.ui.theme.MainSettingsAccent.REMINDERS
        R.string.settings_media_providers -> com.hanan_bhatti.cobalt.ui.theme.MainSettingsAccent.MEDIA_ACCOUNTS
        R.string.settings_import_export -> com.hanan_bhatti.cobalt.ui.theme.MainSettingsAccent.IMPORT_EXPORT
        R.string.settings_storage -> com.hanan_bhatti.cobalt.ui.theme.MainSettingsAccent.STORAGE
        R.string.settings_storage_update -> com.hanan_bhatti.cobalt.ui.theme.MainSettingsAccent.STORAGE_UPDATE
        R.string.settings_background -> com.hanan_bhatti.cobalt.ui.theme.MainSettingsAccent.BACKGROUND_ACTIVITY
        R.string.settings_web_companion -> com.hanan_bhatti.cobalt.ui.theme.MainSettingsAccent.WEB_COMPANION
        R.string.settings_help -> com.hanan_bhatti.cobalt.ui.theme.MainSettingsAccent.HELP
        R.string.settings_feedback -> com.hanan_bhatti.cobalt.ui.theme.MainSettingsAccent.FEEDBACK
        R.string.settings_survey -> com.hanan_bhatti.cobalt.ui.theme.MainSettingsAccent.SURVEY
        R.string.settings_updates -> com.hanan_bhatti.cobalt.ui.theme.MainSettingsAccent.UPDATES
        else -> com.hanan_bhatti.cobalt.ui.theme.MainSettingsAccent.ABOUT
    }.colors(isDark)
    ExpressiveSettingsNavigationItem(
        modifier = category?.let { Modifier.testTag("settings_category_${it.name}") } ?: Modifier,
        title = stringResource(title),
        subtitle = stringResource(subtitle),
        leadingIcon = {
            val badgeShape = if (title == R.string.settings_storage_update) {
                com.hanan_bhatti.cobalt.ui.components.common.settingsIconShape(R.drawable.ic_storage_database_optimize)
            } else {
                com.hanan_bhatti.cobalt.ui.components.common.settingsIconShape(icon)
            }
            SettingsIconBadge(icon, containerColor = accent.container, iconColor = accent.icon, shape = badgeShape)
        },
        trailingBadge = value,
        onClick = onClick,
        shape = RoundedCornerShape(0.dp),
        compact = true
    )
}

@Composable
private fun ArchiveViewToggle(isHeatmap: Boolean, onSelect: (String) -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = RoundedCornerShape(12.dp)) {
        Row {
            listOf(
                Triple(true, R.drawable.ic_archive_heatmap, R.string.settings_show_heatmap),
                Triple(false, R.drawable.ic_archive_categories, R.string.settings_show_categories)
            ).forEach { (heatmap, icon, description) ->
                Box(
                    modifier = Modifier.size(48.dp).selectable(selected = isHeatmap == heatmap, role = Role.RadioButton, onClick = { onSelect(if (heatmap) "heatmap" else "pills") }),
                    contentAlignment = Alignment.Center
                ) {
                    Box(Modifier.size(36.dp).background(if (isHeatmap == heatmap) MaterialTheme.colorScheme.primary else Color.Transparent, RoundedCornerShape(9.dp)), contentAlignment = Alignment.Center) {
                        Icon(painterResource(icon), stringResource(description), tint = if (isHeatmap == heatmap) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(24.dp))
                    }
                }
            }
        }
    }
}

private data class ArchiveCategoryStat(val label: Int, val filter: String, val icon: Int, val count: Int, val color: Color)

private fun archiveCategoryStats(items: List<com.hanan_bhatti.cobalt.data.model.SavedItem>): List<ArchiveCategoryStat> = listOf(
    ArchiveCategoryStat(R.string.settings_category_links, "Links", R.drawable.ic_custom_link, items.count { it.type == SavedItemType.LINK }, CategoryLink),
    ArchiveCategoryStat(R.string.settings_category_images, "Images", R.drawable.ic_custom_image, items.count { it.type == SavedItemType.IMAGE }, CategoryImage),
    ArchiveCategoryStat(R.string.settings_category_videos, "Videos", R.drawable.ic_custom_video, items.count { it.type == SavedItemType.VIDEO }, CategoryVideo),
    ArchiveCategoryStat(R.string.settings_category_text, "Text", R.drawable.ic_custom_text, items.count { it.type == SavedItemType.TEXT }, CategoryText),
    ArchiveCategoryStat(R.string.settings_category_code, "Code", R.drawable.ic_custom_code, items.count { it.type == SavedItemType.CODE }, CategoryCode),
    ArchiveCategoryStat(R.string.settings_category_audio, "Audio", R.drawable.ic_custom_voice, items.count { it.type == SavedItemType.AUDIO }, CategoryAudio),
    ArchiveCategoryStat(R.string.settings_category_media, "Movies & Anime", R.drawable.ic_custom_movie, items.count { it.type == SavedItemType.MEDIA }, CategoryMedia)
)

@Composable
private fun ArchiveCategoryGrid(stats: List<ArchiveCategoryStat>, onSelect: (String) -> Unit, isDark: Boolean) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        stats.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { stat ->
                    val color = stat.color.toThemeColor(isDark)
                    Surface(onClick = { onSelect(stat.filter) }, color = color.copy(alpha = if (isDark) 0.16f else 0.1f), shape = CircleShape, modifier = Modifier.weight(1f)) {
                        Row(Modifier.heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(painterResource(stat.icon), null, tint = color, modifier = Modifier.size(20.dp))
                            Text(stringResource(stat.label), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Text(java.text.NumberFormat.getInstance().format(stat.count), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

