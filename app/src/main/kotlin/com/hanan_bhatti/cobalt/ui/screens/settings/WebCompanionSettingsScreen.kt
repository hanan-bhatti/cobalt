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
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import android.content.ClipData
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.ui.viewmodel.CobaltViewModel
import com.hanan_bhatti.cobalt.web.WebCompanionManager
import com.hanan_bhatti.cobalt.ui.components.common.CollapsibleTopBar
import com.hanan_bhatti.cobalt.ui.components.common.rememberCollapsibleTopBarState
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsActionItem
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsGroup
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsInfoItem
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsSelectorItem
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsSwitchItem
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsIconBadge
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsSubsectionHeader
import com.hanan_bhatti.cobalt.ui.components.settings.connectedPillShape
import com.hanan_bhatti.cobalt.ui.theme.LocalCobaltTypography

/**
 * Web Companion Subpage inside Settings.
 *
 * Matches Cobalt's Material 3 Expressive architecture:
 * - CollapsibleTopBar with smooth scroll-driven collapse
 * - Hero Connection Status Card with live IP & 4-digit PIN
 * - ExpressiveSettingsGroup with connected pill shapes
 * - ExpressiveSettingsSwitchItem and ModalBottomSheet selector
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WebCompanionSettingsScreen(
    viewModel: CobaltViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!com.hanan_bhatti.cobalt.util.AppFeatureFlags.webCompanion) {
        LaunchedEffect(Unit) { onNavigateBack() }
        return
    }
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val coroutineScope = rememberCoroutineScope()

    val isRunning by WebCompanionManager.isRunning.collectAsState()
    val serverUrl by WebCompanionManager.serverUrl.collectAsState()
    val activePin by WebCompanionManager.activePin.collectAsState()
    val activePort by WebCompanionManager.activePort.collectAsState()

    var selectedPort by remember { mutableStateOf(activePort.toString()) }

    val lazyListState = rememberLazyListState()
    val topBarState = rememberCollapsibleTopBarState(lazyListState, maxHeight = 160.dp)
    val density = LocalDensity.current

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
                start = 16.dp,
                end = 16.dp,
                bottom = bottomNavPadding + 88.dp
            ),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // ==========================================
            // 1. HERO CONNECTION STATUS CARD
            // ==========================================
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Status Header
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    color = if (isRunning) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shape = CircleShape,
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_custom_globe),
                                            contentDescription = null,
                                            tint = if (isRunning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }

                                Column {
                                    Text(
                                        text = if (isRunning) stringResource(R.string.web_companion_running) else stringResource(R.string.web_companion_inactive),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (isRunning) stringResource(R.string.web_companion_listening) else stringResource(R.string.web_companion_stopped),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            // Pulsing dot indicator
                            Surface(
                                shape = CircleShape,
                                color = if (isRunning) com.hanan_bhatti.cobalt.ui.theme.SuccessGreen else MaterialTheme.colorScheme.outlineVariant,
                                modifier = Modifier.size(12.dp)
                            ) {}
                        }

                        if (isRunning && serverUrl != null) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                            // Local IP Address Row
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = stringResource(R.string.web_companion_settings_screen_desktop_browser_address),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )

                                Surface(
                                    onClick = {
                                        serverUrl?.let { url ->
                                            coroutineScope.launch {
                                                clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(context.getString(R.string.web_companion_clipboard_url), url)))
                                                Toast.makeText(context, com.hanan_bhatti.cobalt.R.string.toast_web_companion_settings_screen_url_copied_to_clipboard, Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                    ) {
                                        Text(
                                            text = serverUrl.orEmpty(),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            fontFamily = com.hanan_bhatti.cobalt.ui.theme.LocalCobaltTypography.current.codeFontFamily,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_custom_copy),
                                            contentDescription = stringResource(R.string.web_companion_settings_screen_a11y_copy_url),
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }

                            // 4-Digit Security PIN Display
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = stringResource(R.string.web_companion_settings_screen_authentication_pin),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )

                                    TextButton(
                                        onClick = {
                                            WebCompanionManager.rotatePin(context)
                                            Toast.makeText(context, com.hanan_bhatti.cobalt.R.string.toast_web_companion_settings_screen_new_pin_generated, Toast.LENGTH_SHORT).show()
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_custom_sync),
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(text = stringResource(R.string.web_companion_settings_screen_rotate_pin), style = MaterialTheme.typography.labelSmall)
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(vertical = 12.dp)
                                    ) {
                                        Text(
                                            text = if (activePin.length == 4) "${activePin[0]}  ${activePin[1]}  ${activePin[2]}  ${activePin[3]}" else activePin,
                                            style = MaterialTheme.typography.headlineMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontFamily = com.hanan_bhatti.cobalt.ui.theme.LocalCobaltTypography.current.codeFontFamily,
                                            letterSpacing = 4.sp,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ==========================================
            // 2. SERVER CONTROLS
            // ==========================================
            item {
                SettingsSubsectionHeader(
                    title = stringResource(com.hanan_bhatti.cobalt.R.string.web_companion_settings_screen_title_server_controls),
                    description = stringResource(R.string.web_companion_read_edit),
                    tooltipText = stringResource(R.string.web_companion_network_help)
                )

                ExpressiveSettingsGroup {
                    ExpressiveSettingsSwitchItem(
                        title = stringResource(com.hanan_bhatti.cobalt.R.string.web_companion_settings_screen_title_enable_web_companion),
                        subtitle = if (isRunning) stringResource(R.string.web_companion_active_at, serverUrl.orEmpty()) else stringResource(R.string.web_companion_stopped),
                        checked = isRunning,
                        onCheckedChange = { enable ->
                            if (enable) {
                                val port = selectedPort.toIntOrNull() ?: 8080
                                val started = viewModel.startWebCompanion(port)
                                if (!started) {
                                    Toast.makeText(context, com.hanan_bhatti.cobalt.R.string.toast_web_companion_settings_screen_couldn_t_start_server_ensure_wi_fi_is_connected, Toast.LENGTH_LONG).show()
                                }
                            } else {
                                viewModel.stopWebCompanion()
                            }
                        },
                        shape = connectedPillShape(0, 2)
                    )

                    val portOptions = mapOf(
                        "8080" to stringResource(R.string.web_companion_port_recommended, 8080),
                        "8888" to "8888",
                        "9090" to "9090",
                        "53317" to stringResource(R.string.web_companion_port_localsend, 53317)
                    )

                    ExpressiveSettingsSelectorItem(
                        title = stringResource(com.hanan_bhatti.cobalt.R.string.web_companion_settings_screen_title_network_port),
                        description = stringResource(R.string.web_companion_port_help),
                        options = portOptions,
                        selectedKey = selectedPort,
                        onSelectionChanged = { newPort ->
                            selectedPort = newPort
                            if (isRunning) {
                                val port = newPort.toIntOrNull() ?: 8080
                                viewModel.stopWebCompanion()
                                viewModel.startWebCompanion(port)
                            }
                        },
                        shape = connectedPillShape(1, 2)
                    )
                }
            }

            // ==========================================
            // 3. SECURITY & CONFLICT PREVENTION
            // ==========================================
            item {
                SettingsSubsectionHeader(
                    title = stringResource(com.hanan_bhatti.cobalt.R.string.web_companion_settings_screen_title_security_protection),
                    description = stringResource(R.string.web_companion_security_summary),
                    tooltipText = stringResource(R.string.web_companion_security_help)
                )

                ExpressiveSettingsGroup {
                    ExpressiveSettingsActionItem(
                        title = stringResource(com.hanan_bhatti.cobalt.R.string.web_companion_settings_screen_title_rotating_4_digit_pin),
                        actionLabel = stringResource(R.string.settings_action_rotate),
                        subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.web_companion_settings_screen_subtitle_fresh_pin_generated_on_every_server_start_and_rotation),
                        leadingIcon = { SettingsIconBadge(R.drawable.ic_custom_rotate_right) },
                        enabled = isRunning,
                        onClick = {
                            if (isRunning) {
                                viewModel.rotateWebCompanionPin()
                                Toast.makeText(context, com.hanan_bhatti.cobalt.R.string.toast_web_companion_settings_screen_pin_rotated, Toast.LENGTH_SHORT).show()
                            }
                        },
                        shape = connectedPillShape(0, 3),
                        compact = true
                    )

                    ExpressiveSettingsInfoItem(
                        title = stringResource(com.hanan_bhatti.cobalt.R.string.web_companion_settings_screen_title_brute_force_lockout),
                        subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.web_companion_settings_screen_subtitle_5_failed_attempts_triggers_an_automatic_10_minute_ip_b),
                        leadingIcon = { SettingsIconBadge(R.drawable.ic_custom_shield_done) },
                        statusBadge = stringResource(R.string.settings_info_active),
                        shape = connectedPillShape(1, 3),
                        compact = true
                    )

                    ExpressiveSettingsInfoItem(
                        title = stringResource(com.hanan_bhatti.cobalt.R.string.web_companion_settings_screen_title_active_editor_conflict_lock),
                        subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.web_companion_settings_screen_subtitle_notes_currently_open_in_mobile_editor_are_locked_from),
                        leadingIcon = { SettingsIconBadge(R.drawable.ic_custom_edit) },
                        statusBadge = stringResource(R.string.settings_info_active),
                        shape = connectedPillShape(2, 3),
                        compact = true
                    )
                }
            }
        }

        // Standard Collapsible Top Bar
        CollapsibleTopBar(
            title = stringResource(com.hanan_bhatti.cobalt.R.string.web_companion_title),
            subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.web_companion_settings_screen_subtitle_access_notes_from_desktop_via_local_wi_fi),
            collapseFraction = topBarState.collapseFraction,
            headerHeight = currentTopBarHeightDp,
            onBackClick = onNavigateBack
        )
    }
}
