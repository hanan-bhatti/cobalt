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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.data.model.SavedItemType
import com.hanan_bhatti.cobalt.ui.components.common.ExpressiveConfirmationDialog
import com.hanan_bhatti.cobalt.ui.components.common.labelResource
import com.hanan_bhatti.cobalt.ui.components.security.PinSetupDialog
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsActionItem
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsGroup
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsSectionHeader
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsSwitchItem
import com.hanan_bhatti.cobalt.ui.components.settings.connectedPillShape
import com.hanan_bhatti.cobalt.ui.viewmodel.CobaltViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SecuritySettingsScreen(
    viewModel: CobaltViewModel,
    onNavigateBack: () -> Unit,
) {
    val lockState by viewModel.lockState.collectAsState()
    val fullAppLock by viewModel.fullAppLockEnabled.collectAsState()
    val biometricEnabled by viewModel.biometricUnlockEnabled.collectAsState()
    val disableBioWithDecoy by viewModel.disableBiometricWhenDecoy.collectAsState()
    val lockTimeoutMs by viewModel.lockTimeoutMs.collectAsState()
    val hideLockedItems by viewModel.hideLockedItems.collectAsState()
    val encryptLargeVideos by viewModel.encryptLargeVideos.collectAsState()
    val lockedFolders by viewModel.lockedFolders.collectAsState()
    val lockedCategories by viewModel.lockedCategories.collectAsState()
    val customFolders by viewModel.customFolders.collectAsState()

    var showPrimaryPinSetup by remember { mutableStateOf(false) }
    var showDecoyPinSetup by remember { mutableStateOf(false) }
    var showRemovePinsConfirm by remember { mutableStateOf(false) }

    val timeoutOptions = listOf(
        0L to "Immediately",
        30_000L to "30 seconds",
        60_000L to "1 minute",
        300_000L to "5 minutes",
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.security_settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            painter = painterResource(R.drawable.ic_custom_back),
                            contentDescription = "Back",
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                ExpressiveSettingsSectionHeader(
                    title = "PIN & Biometric Unlock",
                    description = "Use a dedicated Cobalt PIN alongside fingerprint or face unlock.",
                )
                Spacer(modifier = Modifier.height(8.dp))
                val count = if (lockState.isPinConfigured) 4 else 1
                ExpressiveSettingsGroup {
                    ExpressiveSettingsActionItem(
                        title = if (lockState.isPinConfigured) "Change Cobalt PIN" else "Set Cobalt PIN",
                        actionLabel = if (lockState.isPinConfigured) "Change" else "Set PIN",
                        subtitle = if (lockState.isPinConfigured) "4–12 digit PIN is active" else "Required for app lock, item encryption, and decoy mode",
                        leadingIcon = {
                            Icon(painterResource(R.drawable.ic_custom_key), null, modifier = Modifier.size(22.dp))
                        },
                        shape = connectedPillShape(0, count),
                        onClick = { showPrimaryPinSetup = true },
                    )
                    if (lockState.isPinConfigured) {
                        ExpressiveSettingsSwitchItem(
                            title = "Biometric Unlock",
                            subtitle = "Use fingerprint or face unlock when available",
                            leadingIcon = {
                                Icon(painterResource(R.drawable.ic_custom_fingerprint), null, modifier = Modifier.size(22.dp))
                            },
                            checked = biometricEnabled,
                            onCheckedChange = { viewModel.setBiometricUnlockEnabled(it) },
                            shape = connectedPillShape(1, count),
                        )
                        ExpressiveSettingsActionItem(
                            title = "Lock Now",
                            actionLabel = "Lock",
                            subtitle = "Clear active unlock session immediately",
                            leadingIcon = {
                                Icon(painterResource(R.drawable.ic_custom_lock), null, modifier = Modifier.size(22.dp))
                            },
                            shape = connectedPillShape(2, count),
                            onClick = {
                                viewModel.lockVaultNow()
                                viewModel.showToast("Session locked")
                            },
                        )
                        ExpressiveSettingsActionItem(
                            title = "Remove Cobalt PIN",
                            actionLabel = "Remove",
                            subtitle = "Decrypts locked items and disables app lock",
                            destructive = true,
                            leadingIcon = {
                                Icon(painterResource(R.drawable.ic_custom_unlock), null, modifier = Modifier.size(22.dp))
                            },
                            shape = connectedPillShape(3, count),
                            onClick = { showRemovePinsConfirm = true },
                        )
                    }
                }
            }

            if (lockState.isPinConfigured && !lockState.isDecoyMode) {
                item {
                    ExpressiveSettingsSectionHeader(
                        title = "Decoy Vault (Dual PIN)",
                        description = "A second PIN that opens an isolated dummy archive.",
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    val count = if (lockState.isDecoyConfigured) 3 else 1
                    ExpressiveSettingsGroup {
                        ExpressiveSettingsActionItem(
                            title = if (lockState.isDecoyConfigured) "Change Decoy PIN" else "Set Decoy PIN",
                            actionLabel = if (lockState.isDecoyConfigured) "Change" else "Set PIN",
                            subtitle = if (lockState.isDecoyConfigured) "Decoy PIN is active (must differ from primary PIN)" else "Opens a separate empty vault for dummy notes",
                            leadingIcon = {
                                Icon(painterResource(R.drawable.ic_custom_shield_tick), null, modifier = Modifier.size(22.dp))
                            },
                            shape = connectedPillShape(0, count),
                            onClick = { showDecoyPinSetup = true },
                        )
                        if (lockState.isDecoyConfigured) {
                            ExpressiveSettingsSwitchItem(
                                title = "Disable Biometric with Decoy PIN",
                                subtitle = "Require PIN entry instead of biometric when decoy PIN is configured",
                                leadingIcon = {
                                    Icon(painterResource(R.drawable.ic_custom_fingerprint), null, modifier = Modifier.size(22.dp))
                                },
                                checked = disableBioWithDecoy,
                                onCheckedChange = { viewModel.setDisableBiometricWhenDecoy(it) },
                                shape = connectedPillShape(1, count),
                            )
                            ExpressiveSettingsActionItem(
                                title = "Remove Decoy PIN",
                                actionLabel = "Remove",
                                subtitle = "Disable dual-PIN decoy access",
                                destructive = true,
                                leadingIcon = {
                                    Icon(painterResource(R.drawable.ic_custom_close), null, modifier = Modifier.size(22.dp))
                                },
                                shape = connectedPillShape(2, count),
                                onClick = {
                                    viewModel.removeDecoyPin()
                                    viewModel.showToast("Decoy PIN removed")
                                },
                            )
                        }
                    }
                }

                item {
                    ExpressiveSettingsSectionHeader(
                        title = "Lock Behavior & Encryption",
                        description = "Customize how locked items behave and when Cobalt re-locks.",
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    ExpressiveSettingsGroup {
                        ExpressiveSettingsSwitchItem(
                            title = "Full-App Lock",
                            subtitle = "Require PIN or biometric whenever opening Cobalt",
                            leadingIcon = {
                                Icon(painterResource(R.drawable.ic_custom_lock), null, modifier = Modifier.size(22.dp))
                            },
                            checked = fullAppLock,
                            onCheckedChange = { viewModel.setFullAppLockEnabled(it) },
                            shape = connectedPillShape(0, 3),
                        )
                        ExpressiveSettingsSwitchItem(
                            title = "Hide Locked Items Completely",
                            subtitle = if (hideLockedItems) "Locked items are invisible until unlocked" else "Locked items show a redacted 'Tap to unlock' card",
                            leadingIcon = {
                                Icon(painterResource(R.drawable.ic_custom_eye_slash), null, modifier = Modifier.size(22.dp))
                            },
                            checked = hideLockedItems,
                            onCheckedChange = { viewModel.setHideLockedItems(it) },
                            shape = connectedPillShape(1, 3),
                        )
                        ExpressiveSettingsSwitchItem(
                            title = "Encrypt Large Videos (>100 MB)",
                            subtitle = "Encrypts all video files when locking (slower for multi-GB videos)",
                            leadingIcon = {
                                Icon(painterResource(R.drawable.ic_custom_video), null, modifier = Modifier.size(22.dp))
                            },
                            checked = encryptLargeVideos,
                            onCheckedChange = { viewModel.setEncryptLargeVideos(it) },
                            shape = connectedPillShape(2, 3),
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Auto-Lock Timeout",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            timeoutOptions.forEach { (ms, label) ->
                                FilterChip(
                                    selected = lockTimeoutMs == ms,
                                    onClick = { viewModel.setLockTimeoutMs(ms) },
                                    label = { Text(label) },
                                )
                            }
                        }
                    }
                }

                item {
                    ExpressiveSettingsSectionHeader(
                        title = "Locked Categories",
                        description = "Encrypt and lock every item in selected categories.",
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SavedItemType.entries.forEach { category ->
                            val isSelected = category.name in lockedCategories
                            FilterChip(
                                selected = isSelected,
                                onClick = { viewModel.setCategoryLocked(category, !isSelected) },
                                label = { Text(stringResource(category.labelResource)) },
                                leadingIcon = if (isSelected) {
                                    {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_custom_lock),
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                } else null,
                            )
                        }
                    }
                }

                if (customFolders.isNotEmpty()) {
                    item {
                        ExpressiveSettingsSectionHeader(
                            title = "Locked Folders",
                            description = "Encrypt and lock every item inside selected folders.",
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            customFolders.forEach { folder ->
                                val isSelected = folder in lockedFolders
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { viewModel.setFolderLocked(folder, !isSelected) },
                                    label = { Text(folder) },
                                    leadingIcon = if (isSelected) {
                                        {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_custom_lock),
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    } else null,
                                )
                            }
                        }
                    }
                }
            }

            item {
                ExpressiveSettingsSectionHeader(
                    title = "Hidden Items",
                    description = "Long-press the 'Cobalt' title on Home to toggle hidden items quickly.",
                )
                Spacer(modifier = Modifier.height(8.dp))
                ExpressiveSettingsGroup {
                    ExpressiveSettingsSwitchItem(
                        title = "Reveal Hidden Items",
                        subtitle = "Show hidden items on Home during this session",
                        leadingIcon = {
                            Icon(
                                painter = painterResource(if (lockState.isHiddenRevealed) R.drawable.ic_custom_eye else R.drawable.ic_custom_eye_slash),
                                null,
                                modifier = Modifier.size(22.dp),
                            )
                        },
                        checked = lockState.isHiddenRevealed,
                        onCheckedChange = { viewModel.setHiddenRevealed(it) },
                        shape = connectedPillShape(0, 1),
                    )
                }
            }
        }
    }

    if (showPrimaryPinSetup) {
        PinSetupDialog(
            title = if (lockState.isPinConfigured) "Change Cobalt PIN" else "Set Cobalt PIN",
            subtitle = "Enter a 4–12 digit PIN",
            onDismiss = { showPrimaryPinSetup = false },
            onConfirmPin = { newPin ->
                showPrimaryPinSetup = false
                viewModel.setupPrimaryPin(newPin) {
                    viewModel.showToast("Cobalt PIN saved")
                }
            },
        )
    }

    if (showDecoyPinSetup) {
        PinSetupDialog(
            title = "Set Decoy PIN",
            subtitle = "Must be different from your primary Cobalt PIN",
            onDismiss = { showDecoyPinSetup = false },
            onConfirmPin = { decoyPin ->
                viewModel.setupDecoyPin(decoyPin) { ok ->
                    if (ok) {
                        showDecoyPinSetup = false
                        viewModel.showToast("Decoy PIN saved")
                    } else {
                        viewModel.showToast("Decoy PIN cannot match primary PIN")
                    }
                }
            },
        )
    }

    if (showRemovePinsConfirm) {
        ExpressiveConfirmationDialog(
            onDismissRequest = { showRemovePinsConfirm = false },
            title = "Remove Cobalt PIN?",
            message = "All locked items will be decrypted and app lock will be turned off.",
            confirmButtonText = "Remove",
            onConfirm = {
                showRemovePinsConfirm = false
                viewModel.removeAllPins {
                    viewModel.showToast("Cobalt PIN removed")
                }
            },
            dismissButtonText = stringResource(R.string.common_cancel),
            isDestructive = true,
        )
    }
}
