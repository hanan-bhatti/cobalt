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

package com.hanan_bhatti.cobalt.ui.screens.info

import androidx.compose.ui.res.stringResource
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.data.repository.SettingsRepository
import com.hanan_bhatti.cobalt.util.AppVersionManager
import com.hanan_bhatti.cobalt.util.ChangelogManager
import com.hanan_bhatti.cobalt.util.ChangelogRelease
import com.hanan_bhatti.cobalt.util.UpdateCheckResult
import com.hanan_bhatti.cobalt.util.formatReleaseDate
import com.hanan_bhatti.cobalt.util.formatReleaseSize
import com.hanan_bhatti.cobalt.util.localizedMessage
import com.hanan_bhatti.cobalt.ui.components.common.ReleaseApkActions
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.hanan_bhatti.cobalt.ui.components.markdown.ExpressiveMarkdown

/**
 * Clean, modern Material 3 Updates & Changelog Screen.
 * Displays dynamic live release history fetched from GitHub with resilient offline caching.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReleaseUpdatesScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val settingsRepo = remember { SettingsRepository(context) }
    val isAutoUpdateEnabled by settingsRepo.isAutoUpdateCheckEnabled.collectAsState()

    var isCheckingUpdates by remember { mutableStateOf(false) }
    var isRefreshingChangelog by remember { mutableStateOf(false) }
    var updateResult by remember { mutableStateOf<UpdateCheckResult?>(null) }
    var lastCheckedTimeText by remember { mutableStateOf<String?>(null) }
    var releases by remember { mutableStateOf<List<ChangelogRelease>>(emptyList()) }
    var expandedVersion by remember { mutableStateOf<String?>(AppVersionManager.currentVersionName) }

    var historyStatus by remember { mutableStateOf(context.getString(R.string.release_history_refresh_hint)) }
    fun updateHistoryStatus() {
        val feed = ChangelogManager.lastFeed
        historyStatus = feed?.error?.localizedMessage(context) ?: feed?.fetchedAt?.let {
            context.getString(R.string.release_history_checked, SimpleDateFormat("d MMM, h:mm a", Locale.getDefault()).format(Date(it)))
        } ?: context.getString(R.string.release_history_refresh_hint)
    }
    LaunchedEffect(isAutoUpdateEnabled) {
        releases = ChangelogManager.getCachedReleases(context)
        releases = ChangelogManager.getReleases(context, allowNetwork = isAutoUpdateEnabled)
        updateHistoryStatus()
    }

    fun checkForUpdates() {
        if (isCheckingUpdates) return
        isCheckingUpdates = true
        coroutineScope.launch {
            val result = AppVersionManager.checkOnlineUpdates(context)
            isCheckingUpdates = false
            updateResult = result
            releases = ChangelogManager.getReleases(context)
            updateHistoryStatus()
            val timeFmt = SimpleDateFormat("h:mm a", Locale.getDefault())
            lastCheckedTimeText = context.getString(R.string.release_checked_today, timeFmt.format(Date()))
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.release_updates_screen_updates_changelog),
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = stringResource(R.string.release_updates_screen_version_history_releases),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            letterSpacing = 1.sp
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("back_button_release_updates")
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
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(top = 10.dp, bottom = 32.dp)
        ) {
            // Hero Status & Installed Version Card
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.release_updates_screen_cobalt),
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                                    ) {
                                        Text(
                                            text = stringResource(R.string.release_installed_version, AppVersionManager.currentVersionName, AppVersionManager.currentVersionCode),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(4.dp))

                                when (val res = updateResult) {
                                    is UpdateCheckResult.UpdateAvailable -> {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                painter = painterResource(id = R.drawable.ic_custom_download),
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = stringResource(R.string.release_update_available, res.latestVersionName),
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        val details = listOfNotNull(
                                            formatReleaseDate(context, res.releaseDate).ifBlank { null },
                                            formatReleaseSize(context, res.apkSizeBytes)
                                        ).joinToString(" • ")
                                        if (details.isNotBlank()) {
                                            Text(
                                                text = details,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    is UpdateCheckResult.Error -> {
                                        Text(
                                            text = res.message,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                    is UpdateCheckResult.UpToDate -> {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                painter = painterResource(id = R.drawable.ic_custom_check),
                                                contentDescription = null,
                                                tint = com.hanan_bhatti.cobalt.ui.theme.SuccessGreen,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = stringResource(R.string.release_updates_screen_you_re_on_the_latest_version),
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        if (lastCheckedTimeText != null) {
                                            Text(
                                                text = lastCheckedTimeText!!,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                            )
                                        }
                                    }
                                    null -> Text(
                                        text = if (isCheckingUpdates) stringResource(R.string.release_check_in_progress) else stringResource(R.string.release_not_checked),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))

                        // Actions
                        val activeUpdate = updateResult as? UpdateCheckResult.UpdateAvailable
                        if (activeUpdate != null) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                ReleaseApkActions(activeUpdate.latestVersionName, activeUpdate.apkAssets, activeUpdate.releaseUrl)
                                OutlinedButton(onClick = { checkForUpdates() }, enabled = !isCheckingUpdates) {
                                    Text(stringResource(R.string.release_updates_screen_check_again), style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        } else {
                            Button(
                                onClick = { checkForUpdates() },
                                enabled = !isCheckingUpdates,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("check_updates_screen_button")
                            ) {
                                if (isCheckingUpdates) {
                                    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
                                    LoadingIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(stringResource(R.string.release_updates_screen_checking_github), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                } else {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_custom_sync),
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.release_updates_screen_check_for_updates), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }

            // Auto-check Preference Switch Card
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.release_updates_screen_auto_check_on_startup),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = stringResource(R.string.release_updates_screen_queries_github_releases_on_launch_disabled_by_default_f),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        Switch(
                            checked = isAutoUpdateEnabled,
                            onCheckedChange = { settingsRepo.setAutoUpdateCheckEnabled(it) }
                        )
                    }
                }
            }

            // Changelog Section Header with Dynamic Refresh Action
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.release_updates_screen_version_history),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        letterSpacing = 1.sp
                    )

                    TextButton(
                        onClick = {
                            if (!isRefreshingChangelog) {
                                isRefreshingChangelog = true
                                coroutineScope.launch {
                                    releases = ChangelogManager.getReleases(context, forceRefresh = true)
                                    updateHistoryStatus()
                                    isRefreshingChangelog = false
                                }
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        if (isRefreshingChangelog) {
                            @OptIn(ExperimentalMaterial3ExpressiveApi::class)
                            LoadingIndicator(
                                modifier = Modifier.size(16.dp),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Text(stringResource(R.string.release_updates_screen_refresh), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            item { Text(historyStatus, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant) }

            // Dynamic Changelog Release Cards
            items(releases, key = { it.versionName }, contentType = { "release_card" }) { release ->
                val isExpanded = expandedVersion == release.versionName
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (release.isCurrent) {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    },
                    border = BorderStroke(
                        1.dp,
                        if (release.isCurrent) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable {
                            expandedVersion = if (isExpanded) null else release.versionName
                        }
                        .animateContentSize()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = if (release.versionName.equals("Unreleased", ignoreCase = true)) stringResource(R.string.release_upcoming) else stringResource(R.string.release_version, release.versionName),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (release.isCurrent) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Text(
                                            text = stringResource(R.string.release_updates_screen_current),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                } else if (release.isNewer) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer
                                    ) {
                                        Text(
                                            text = stringResource(R.string.release_updates_screen_new),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (release.releaseDate.isNotBlank()) {
                                    Text(
                                        text = formatReleaseDate(context, release.releaseDate),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    painter = painterResource(
                                        id = if (isExpanded) R.drawable.ic_custom_chevron_up else R.drawable.ic_custom_chevron_down
                                    ),
                                    contentDescription = if (isExpanded) stringResource(R.string.release_collapse_notes) else stringResource(R.string.release_expand_notes),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        AnimatedVisibility(
                            visible = isExpanded,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically()
                        ) {
                            Column(modifier = Modifier.padding(top = 10.dp)) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
                                    modifier = Modifier.padding(bottom = 10.dp)
                                )

                                if (release.markdownContent.isNotBlank()) {
                                    ExpressiveMarkdown(
                                        markdown = release.markdownContent,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                Spacer(modifier = Modifier.height(10.dp))
                                ReleaseApkActions(release.versionName, release.apkAssets, release.htmlUrl)
                            }
                        }
                    }
                }
            }
        }
    }
}
