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

package com.hanan_bhatti.cobalt.ui.screens.settings

import androidx.compose.ui.res.stringResource
import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import coil3.compose.AsyncImage
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.data.remote.trakt.TraktAuthManager
import com.hanan_bhatti.cobalt.data.remote.trakt.TraktDeviceAuthState
import com.hanan_bhatti.cobalt.data.remote.trakt.TraktSyncEngine
import com.hanan_bhatti.cobalt.data.remote.trakt.TraktSyncStatus
import com.hanan_bhatti.cobalt.ui.components.common.CollapsibleTopBar
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsGroup
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsNavigationItem
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsSwitchItem
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsGroupLabel
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsBottomSheet
import com.hanan_bhatti.cobalt.ui.components.settings.connectedPillShape
import com.hanan_bhatti.cobalt.ui.components.common.rememberCollapsibleTopBarState
import com.hanan_bhatti.cobalt.ui.viewmodel.CobaltViewModel
import com.hanan_bhatti.cobalt.util.CobaltCustomTabsLauncher
import com.hanan_bhatti.cobalt.util.TraktSyncWorker
import kotlinx.coroutines.launch
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsIconBadge
import com.hanan_bhatti.cobalt.ui.theme.LocalCobaltTypography

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TraktSyncSettingsScreen(
    viewModel: CobaltViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val authManager = remember { TraktAuthManager.getInstance(context) }

    val isConnected by authManager.isConnected.collectAsState()
    val currentUser by authManager.currentUser.collectAsState()
    val syncStatus by TraktSyncEngine.syncStatus.collectAsState()
    val lastSyncAt by remember(authManager) { authManager.observeLastSyncTimestamp() }
        .collectAsState(initial = authManager.getLastSyncTimestamp())
    var clockNow by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(isConnected) {
        while (isConnected) {
            clockNow = System.currentTimeMillis()
            kotlinx.coroutines.delay(30_000)
        }
    }
    val elapsed = (clockNow - lastSyncAt).coerceAtLeast(0)
    val lastSyncLabel = when {
        lastSyncAt <= 0 -> stringResource(R.string.trakt_account_never_synced)
        lastSyncAt > clockNow + 60_000 || elapsed >= 7L * 24 * 60 * 60 * 1000 -> {
            val locale = java.util.Locale.getDefault()
            val pattern = android.text.format.DateFormat.getBestDateTimePattern(locale, "dMMMyyyy")
            stringResource(R.string.trakt_account_last_sync_at, java.text.SimpleDateFormat(pattern, locale).format(java.util.Date(lastSyncAt)))
        }
        elapsed < 60_000 -> stringResource(R.string.trakt_account_just_synced)
        else -> stringResource(R.string.trakt_account_last_sync_at, android.text.format.DateUtils.getRelativeTimeSpanString(lastSyncAt, clockNow,
            android.text.format.DateUtils.MINUTE_IN_MILLIS, android.text.format.DateUtils.FORMAT_ABBREV_RELATIVE))
    }

    val deviceAuthState by authManager.deviceAuthState.collectAsState()

    var isSyncWatched by remember { mutableStateOf(authManager.isSyncWatchedEnabled()) }
    var isSyncTv by remember { mutableStateOf(authManager.isSyncTvProgressEnabled()) }
    var isSyncWatchlist by remember { mutableStateOf(authManager.isSyncWatchlistEnabled()) }
    var isSyncRatings by remember { mutableStateOf(authManager.isSyncRatingsEnabled()) }

    var showAdvancedDialog by remember { mutableStateOf(false) }
    var showDisconnectDialog by remember { mutableStateOf(false) }

    val lazyListState = rememberLazyListState()
    val topBarState = rememberCollapsibleTopBarState(lazyListState, maxHeight = 160.dp)
    val density = LocalDensity.current

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { isGranted ->
            TraktSyncWorker.enqueueOneTimeSync(context)
            Toast.makeText(
                context,
                if (isGranted) context.getString(R.string.trakt_account_background_notified)
                else context.getString(R.string.trakt_account_background_started),
                Toast.LENGTH_SHORT
            ).show()
        }
    )

    fun startSyncWithBackgroundPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val hasPermission = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasPermission) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        TraktSyncWorker.enqueueOneTimeSync(context)
        Toast.makeText(context, com.hanan_bhatti.cobalt.R.string.toast_trakt_sync_settings_screen_trakt_background_sync_started, Toast.LENGTH_SHORT).show()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .nestedScroll(topBarState.nestedScrollConnection)
    ) {
        val currentTopBarHeightDp = with(density) { topBarState.heightPx.toDp() }
        val bottomNavPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

        LazyColumn(
            state = lazyListState,
            contentPadding = PaddingValues(
                top = currentTopBarHeightDp + 12.dp,
                start = 20.dp,
                end = 20.dp,
                bottom = bottomNavPadding + 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(24.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // ──────────────────────────────────────────────
            // SECTION 1: ACCOUNT CONNECTION STATUS
            // ──────────────────────────────────────────────
            item {
                SettingsGroupLabel(stringResource(com.hanan_bhatti.cobalt.R.string.trakt_sync_settings_screen_section_account))
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            val avatar = currentUser?.images?.avatar?.full
                            if (isConnected && !avatar.isNullOrBlank()) {
                                AsyncImage(model = avatar, contentDescription = null, contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(40.dp).clip(CircleShape))
                            } else {
                                com.hanan_bhatti.cobalt.ui.components.settings.SettingsIconBadge(R.drawable.ic_trakt)
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    if (isConnected) currentUser?.name?.takeIf { it.isNotBlank() } ?: currentUser?.username ?: stringResource(R.string.nav_media_settings_screen_trakt_account) else stringResource(R.string.trakt_account_connect),
                                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Medium)
                                val accountHandle = currentUser?.username?.let {
                                    stringResource(R.string.trakt_account_handle, it)
                                } ?: stringResource(R.string.trakt_account_connected)
                                Text(if (isConnected) stringResource(
                                    if (currentUser?.vip == true) R.string.trakt_account_vip_status else R.string.trakt_account_status,
                                    accountHandle, lastSyncLabel
                                ) else stringResource(R.string.trakt_account_sync_help),
                                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        if (isConnected) {
                            when (val status = syncStatus) {
                                is TraktSyncStatus.Syncing -> {
                                    Text(status.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    LinearProgressIndicator(progress = { status.progress.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                                }
                                is TraktSyncStatus.Success -> Text(status.summary, style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                is TraktSyncStatus.Error -> Text(status.errorMessage, style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error)
                                else -> {}
                            }
                            Button(onClick = { startSyncWithBackgroundPermission() }, enabled = syncStatus !is TraktSyncStatus.Syncing,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                                Text(stringResource(if (syncStatus is TraktSyncStatus.Syncing) R.string.trakt_account_syncing else R.string.trakt_account_sync_now))
                            }
                            TextButton(onClick = { showDisconnectDialog = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                                Text(stringResource(R.string.trakt_sync_settings_screen_disconnect_account), color = MaterialTheme.colorScheme.error)
                            }
                        } else {
                            Text(stringResource(R.string.trakt_sync_settings_screen_sign_in_securely_in_your_browser_your_password_stays_wi),
                                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Button(onClick = { authManager.startPkceAuth(context) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                                Text(stringResource(R.string.trakt_sync_settings_screen_connect_with_trakt))
                            }
                            TextButton(onClick = { authManager.startDeviceAuth() }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                                Text(stringResource(R.string.trakt_sync_settings_screen_sign_in_with_a_device_code))
                            }
                        }
                    }
                }
            }

            // ──────────────────────────────────────────────
            // SECTION 2: SYNCHRONIZATION SETTINGS
            // ──────────────────────────────────────────────
            item {
                SettingsGroupLabel(stringResource(com.hanan_bhatti.cobalt.R.string.trakt_sync_settings_screen_section_sync_categories))

                ExpressiveSettingsGroup {
                    ExpressiveSettingsSwitchItem(
                        title = stringResource(com.hanan_bhatti.cobalt.R.string.trakt_sync_settings_screen_title_watched_movies),
                        subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.trakt_sync_settings_screen_subtitle_pause_or_resume_movie_history_uploads_and_imports),
                        checked = isSyncWatched,
                        onCheckedChange = {
                            isSyncWatched = it
                            authManager.setSyncWatchedEnabled(it)
                        },
                        shape = connectedPillShape(0, 4), compact = true
                    )

                    ExpressiveSettingsSwitchItem(
                        title = stringResource(com.hanan_bhatti.cobalt.R.string.trakt_sync_settings_screen_title_tv_shows_seasons),
                        subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.trakt_sync_settings_screen_subtitle_pause_or_resume_tv_progress_uploads_and_imports),
                        checked = isSyncTv,
                        onCheckedChange = {
                            isSyncTv = it
                            authManager.setSyncTvProgressEnabled(it)
                        },
                        shape = connectedPillShape(1, 4), compact = true
                    )

                    ExpressiveSettingsSwitchItem(
                        title = stringResource(com.hanan_bhatti.cobalt.R.string.trakt_sync_settings_screen_title_watchlist),
                        subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.trakt_sync_settings_screen_subtitle_pause_or_resume_watchlist_uploads_and_imports),
                        checked = isSyncWatchlist,
                        onCheckedChange = {
                            isSyncWatchlist = it
                            authManager.setSyncWatchlistEnabled(it)
                        },
                        shape = connectedPillShape(2, 4), compact = true
                    )

                    ExpressiveSettingsSwitchItem(
                        title = stringResource(com.hanan_bhatti.cobalt.R.string.trakt_sync_settings_screen_title_personal_ratings),
                        subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.trakt_sync_settings_screen_subtitle_pause_or_resume_rating_uploads_and_imports_local_chang),
                        checked = isSyncRatings,
                        onCheckedChange = {
                            isSyncRatings = it
                            authManager.setSyncRatingsEnabled(it)
                        },
                        shape = connectedPillShape(3, 4), compact = true
                    )
                }
            }

            // ──────────────────────────────────────────────
            // SECTION 3: ADVANCED & SELF-HOSTED CONFIGURATION
            // ──────────────────────────────────────────────
            item {
                SettingsGroupLabel(stringResource(com.hanan_bhatti.cobalt.R.string.trakt_sync_settings_screen_section_advanced))

                ExpressiveSettingsGroup {
                    val isCustom = authManager.isCustomConfigured()
                    ExpressiveSettingsNavigationItem(
                        title = stringResource(com.hanan_bhatti.cobalt.R.string.trakt_sync_settings_screen_title_api_credentials_endpoint),
                        subtitle = if (isCustom) stringResource(R.string.trakt_account_custom_active) else stringResource(R.string.trakt_account_default_client),
                        trailingBadge = if (isCustom) stringResource(R.string.trakt_account_custom) else null,
                        onClick = { showAdvancedDialog = true },
                        shape = connectedPillShape(0, 1), compact = true
                    )
                }
            }
        }

        // Top bar overlay
        CollapsibleTopBar(
            title = stringResource(com.hanan_bhatti.cobalt.R.string.trakt_sync_settings_screen_title_trakt_account),
            subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.trakt_sync_settings_screen_subtitle_two_way_watch_history_ratings_progress),
            collapseFraction = topBarState.collapseFraction,
            headerHeight = currentTopBarHeightDp,
            onBackClick = onNavigateBack
        )
    }

    // ──────────────────────────────────────────────
    // DEVICE CODE ACTIVATION DIALOG
    // ──────────────────────────────────────────────
    val authState = deviceAuthState
    if (authState !is TraktDeviceAuthState.Idle) {
        Dialog(
            onDismissRequest = {
                authManager.cancelAuth()
            },
            properties = DialogProperties(
                dismissOnBackPress = true,
                dismissOnClickOutside = false,
                usePlatformDefaultWidth = false
            )
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 560.dp)
                        .verticalScroll(rememberScrollState())
                        .imePadding()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_trakt),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    Text(
                        text = stringResource(R.string.trakt_sync_settings_screen_connect_trakt),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    when (authState) {
                        is TraktDeviceAuthState.RequestingCode -> {
                            Spacer(modifier = Modifier.height(12.dp))
                            @OptIn(ExperimentalMaterial3ExpressiveApi::class)
                            ContainedLoadingIndicator(
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = stringResource(R.string.trakt_sync_settings_screen_requesting_secure_code_from_trakt),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            TextButton(onClick = { authManager.cancelAuth() }) {
                                Text(stringResource(R.string.common_cancel), color = MaterialTheme.colorScheme.outline)
                            }
                        }

                        is TraktDeviceAuthState.AuthorizingBrowser -> {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.trakt_sync_settings_screen_please_approve_access_in_your_web_browser_cobalt_will_a),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                @OptIn(ExperimentalMaterial3ExpressiveApi::class)
                                LoadingIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = authState.statusMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                TextButton(
                                    onClick = { authManager.cancelAuth() },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(stringResource(R.string.common_cancel), color = MaterialTheme.colorScheme.outline)
                                }
                                Button(
                                    onClick = {
                                        CobaltCustomTabsLauncher.launch(context, authState.authUri.toString())
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(stringResource(R.string.trakt_sync_settings_screen_open_browser), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary)
                                }
                            }
                        }

                        is TraktDeviceAuthState.ExchangingToken -> {
                            Spacer(modifier = Modifier.height(12.dp))
                            @OptIn(ExperimentalMaterial3ExpressiveApi::class)
                            ContainedLoadingIndicator(
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = stringResource(R.string.trakt_sync_settings_screen_exchanging_authorization_code_with_trakt),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                        }

                        is TraktDeviceAuthState.PendingApproval -> {
                            Text(
                                text = stringResource(R.string.trakt_sync_settings_screen_enter_this_activation_code_at_the_link_below_to_connect),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )

                            // Display Big Activation Code
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 16.dp, horizontal = 20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = authState.userCode,
                                        style = MaterialTheme.typography.displayLarge,
                                        fontWeight = FontWeight.Black,
                                        fontFamily = com.hanan_bhatti.cobalt.ui.theme.LocalCobaltTypography.current.codeFontFamily,
                                        letterSpacing = 4.sp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }

                            // Copy Code & Open Browser Buttons
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                FilledTonalButton(
                                    onClick = {
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        clipboard.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.trakt_account_code_clipboard), authState.userCode))
                                        Toast.makeText(context, com.hanan_bhatti.cobalt.R.string.toast_trakt_sync_settings_screen_code_copied_to_clipboard, Toast.LENGTH_SHORT).show()
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(stringResource(R.string.trakt_sync_settings_screen_copy_code), fontWeight = FontWeight.SemiBold)
                                }

                                Button(
                                    onClick = {
                                        CobaltCustomTabsLauncher.launch(context, authState.verificationUrl)
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(stringResource(R.string.trakt_sync_settings_screen_open_trakt), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary)
                                }
                            }

                            // Polling Status Message
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                @OptIn(ExperimentalMaterial3ExpressiveApi::class)
                                LoadingIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = authState.statusMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            TextButton(
                                onClick = { authManager.cancelAuth() },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(stringResource(R.string.common_cancel), color = MaterialTheme.colorScheme.outline)
                            }
                        }

                        is TraktDeviceAuthState.Success -> {
                            Spacer(modifier = Modifier.height(8.dp))
                            Icon(
                                painter = painterResource(R.drawable.ic_custom_check),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(48.dp)
                            )
                            Text(
                                text = stringResource(R.string.trakt_sync_settings_screen_trakt_connected),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = authState.user?.username?.let {
                                    stringResource(R.string.trakt_account_signed_in_as, stringResource(R.string.trakt_account_handle, it))
                                } ?: stringResource(R.string.trakt_account_connected),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        is TraktDeviceAuthState.Error -> {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = authState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                TextButton(
                                    onClick = { authManager.cancelAuth() },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(stringResource(R.string.trakt_sync_settings_screen_dismiss), color = MaterialTheme.colorScheme.outline)
                                }
                                Button(
                                    onClick = { authManager.startPkceAuth(context) },
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(stringResource(R.string.trakt_sync_settings_screen_try_again), color = MaterialTheme.colorScheme.onPrimary)
                                }
                            }
                        }

                        is TraktDeviceAuthState.Idle -> {}
                    }
                }
            }
        }
    }

    // ──────────────────────────────────────────────
    // ADVANCED / SELF-HOSTED SETTINGS SHEET
    // ──────────────────────────────────────────────
    if (showAdvancedDialog) {
        var customClientIdInput by remember { mutableStateOf(authManager.getCustomClientId() ?: "") }
        var customBaseUrlInput by remember { mutableStateOf(authManager.getCustomBaseUrl() ?: "") }
        var customRedirectUriInput by remember { mutableStateOf(authManager.getCustomRedirectUri() ?: "") }

        SettingsBottomSheet(
            stringResource(R.string.trakt_account_credentials),
            stringResource(R.string.trakt_account_credentials_help),
            { showAdvancedDialog = false }
        ) {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 560.dp).verticalScroll(rememberScrollState()).imePadding().padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                OutlinedTextField(
                    value = customClientIdInput,
                    onValueChange = { customClientIdInput = it },
                    label = { Text(stringResource(R.string.trakt_sync_settings_screen_client_id)) },
                    placeholder = { Text(stringResource(R.string.trakt_sync_settings_screen_default_cobalt_client_id)) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = customBaseUrlInput,
                    onValueChange = { customBaseUrlInput = it },
                    label = { Text(stringResource(R.string.trakt_sync_settings_screen_base_url)) },
                    placeholder = { Text(stringResource(R.string.trakt_sync_settings_screen_https_api_trakt_tv)) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = customRedirectUriInput,
                    onValueChange = { customRedirectUriInput = it },
                    label = { Text(stringResource(R.string.trakt_sync_settings_screen_redirect_uri)) },
                    placeholder = { Text(stringResource(R.string.trakt_sync_settings_screen_https_cobalt_hanan_bhatti_site_callback)) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = {
                        authManager.setCustomClientId(customClientIdInput)
                        authManager.setCustomBaseUrl(customBaseUrlInput)
                        authManager.setCustomRedirectUri(customRedirectUriInput)
                        Toast.makeText(context, com.hanan_bhatti.cobalt.R.string.toast_trakt_sync_settings_screen_credentials_saved, Toast.LENGTH_SHORT).show()
                        showAdvancedDialog = false
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) { Text(stringResource(R.string.trakt_sync_settings_screen_save_credentials)) }
                TextButton(
                    onClick = {
                        authManager.resetToDefaults()
                        customClientIdInput = ""
                        customBaseUrlInput = ""
                        customRedirectUriInput = ""
                        Toast.makeText(context, com.hanan_bhatti.cobalt.R.string.toast_trakt_sync_settings_screen_reset_to_default_credentials, Toast.LENGTH_SHORT).show()
                        showAdvancedDialog = false
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) { Text(stringResource(R.string.trakt_sync_settings_screen_use_default_credentials)) }
                TextButton(onClick = { showAdvancedDialog = false }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        }
    }

    // ──────────────────────────────────────────────
    // DISCONNECT CONFIRMATION DIALOG
    // ──────────────────────────────────────────────
    if (showDisconnectDialog) {
        val coroutineScope = rememberCoroutineScope()
        var isDisconnectingInProgress by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = {
                if (!isDisconnectingInProgress) showDisconnectDialog = false
            },
            title = { Text(stringResource(R.string.trakt_sync_settings_screen_disconnect_trakt), fontWeight = FontWeight.Bold) },
            text = {
                Text(stringResource(R.string.trakt_sync_settings_screen_this_will_remove_your_trakt_account_session_from_cobalt))
            },
            confirmButton = {
                TextButton(
                    enabled = !isDisconnectingInProgress,
                    onClick = {
                        isDisconnectingInProgress = true
                        coroutineScope.launch {
                            val result = authManager.disconnect()
                            isDisconnectingInProgress = false
                            showDisconnectDialog = false
                            Toast.makeText(context, result.userMessage, Toast.LENGTH_LONG).show()
                        }
                    }
                ) {
                    if (isDisconnectingInProgress) {
                        @OptIn(ExperimentalMaterial3ExpressiveApi::class)
                        LoadingIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.error
                        )
                    } else {
                        Text(stringResource(R.string.trakt_sync_settings_screen_disconnect), color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                    }
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isDisconnectingInProgress,
                    onClick = { showDisconnectDialog = false }
                ) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }
}
