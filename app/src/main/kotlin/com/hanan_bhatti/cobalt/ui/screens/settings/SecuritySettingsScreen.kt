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

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.data.local.CustomFolderEntity
import com.hanan_bhatti.cobalt.data.model.SavedItemType
import com.hanan_bhatti.cobalt.ui.components.archive.getFolderIconRes
import com.hanan_bhatti.cobalt.ui.components.archive.parseHexColor
import com.hanan_bhatti.cobalt.ui.components.common.CollapsibleTopBar
import com.hanan_bhatti.cobalt.ui.components.common.ExpressiveConfirmationDialog
import com.hanan_bhatti.cobalt.ui.components.common.ExpressiveSwitch
import com.hanan_bhatti.cobalt.ui.components.common.labelResource
import com.hanan_bhatti.cobalt.ui.components.common.rememberCollapsibleTopBarState
import com.hanan_bhatti.cobalt.ui.components.security.PinSetupDialog
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsActionItem
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsGroup
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsNavigationItem
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsSelectorItem
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsSwitchItem
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsBottomSheet
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsChoice
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsChoiceSheet
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsGroupLabel
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsIconBadge
import com.hanan_bhatti.cobalt.ui.components.settings.connectedPillShape
import com.hanan_bhatti.cobalt.ui.components.settings.settingsIconColors
import com.hanan_bhatti.cobalt.ui.viewmodel.CobaltViewModel

@Composable
fun SecuritySettingsScreen(
    viewModel: CobaltViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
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
    val customFolderEntities by viewModel.customFolderEntities.collectAsState()
    val allItems by viewModel.allItems.collectAsState()

    var showPrimaryPinSetup by rememberSaveable { mutableStateOf(false) }
    var showDecoyPinSetup by rememberSaveable { mutableStateOf(false) }
    var showRemovePinsConfirm by rememberSaveable { mutableStateOf(false) }
    var showLockedFoldersSheet by rememberSaveable { mutableStateOf(false) }
    var showLockedCategoriesSheet by rememberSaveable { mutableStateOf(false) }
    var pendingUnlockAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val requireUnlockedFor: (() -> Unit) -> Unit = { action ->
        if (lockState.isPinConfigured && !lockState.isSessionUnlocked) {
            pendingUnlockAction = action
        } else {
            action()
        }
    }

    val folderCounts = remember(allItems) {
        val counts = mutableMapOf<String, Int>()
        allItems.forEach { item ->
            item.folders.forEach { folder ->
                counts[folder] = (counts[folder] ?: 0) + 1
            }
        }
        counts
    }
    val categoryCounts = remember(allItems) {
        allItems.groupingBy { it.type }.eachCount()
    }

    val listState = rememberLazyListState()
    val topBarState = rememberCollapsibleTopBarState(listState, maxHeight = 160.dp)
    val topPadding = with(LocalDensity.current) { topBarState.heightPx.toDp() }
    val bottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    val timeoutChoices = remember {
        listOf(
            SettingsChoice("0", "Immediately", "Lock as soon as you leave Cobalt"),
            SettingsChoice("30000", "30 seconds", "Stay unlocked for 30 seconds in background"),
            SettingsChoice("60000", "1 minute", "Stay unlocked for 1 minute in background"),
            SettingsChoice("300000", "5 minutes", "Stay unlocked for 5 minutes in background"),
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .nestedScroll(topBarState.nestedScrollConnection),
    ) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(
                top = topPadding + 12.dp,
                start = 20.dp,
                end = 20.dp,
                bottom = bottomPadding + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(24.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "access_and_unlock") {
                Column {
                    SettingsGroupLabel("Access & unlock")
                    val rowCount = if (lockState.isPinConfigured) 4 else 1
                    ExpressiveSettingsGroup {
                        ExpressiveSettingsActionItem(
                            title = if (lockState.isPinConfigured) "Change Cobalt PIN" else "Set Cobalt PIN",
                            actionLabel = if (lockState.isPinConfigured) "Change" else "Set PIN",
                            subtitle = if (lockState.isPinConfigured) {
                                "4–12 digit PIN is active"
                            } else {
                                "Required for app lock, item encryption, and decoy mode"
                            },
                            leadingIcon = { SettingsIconBadge(R.drawable.ic_custom_key) },
                            shape = connectedPillShape(0, rowCount),
                            compact = true,
                            onClick = { requireUnlockedFor { showPrimaryPinSetup = true } },
                        )
                        if (lockState.isPinConfigured) {
                            ExpressiveSettingsSwitchItem(
                                title = "Biometric unlock",
                                subtitle = "Use fingerprint or face unlock when available",
                                leadingIcon = { SettingsIconBadge(R.drawable.ic_custom_fingerprint) },
                                checked = biometricEnabled,
                                onCheckedChange = { viewModel.setBiometricUnlockEnabled(it) },
                                shape = connectedPillShape(1, rowCount),
                                compact = true,
                            )
                            ExpressiveSettingsActionItem(
                                title = "Lock now",
                                actionLabel = "Lock",
                                subtitle = "Clear active unlock session immediately",
                                leadingIcon = { SettingsIconBadge(R.drawable.ic_custom_lock) },
                                shape = connectedPillShape(2, rowCount),
                                compact = true,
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
                                    SettingsIconBadge(
                                        icon = R.drawable.ic_custom_unlock,
                                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f),
                                        iconColor = MaterialTheme.colorScheme.error,
                                    )
                                },
                                shape = connectedPillShape(3, rowCount),
                                compact = true,
                                onClick = { requireUnlockedFor { showRemovePinsConfirm = true } },
                            )
                        }
                    }
                }
            }

            if (lockState.isPinConfigured && !lockState.isDecoyMode) {
                item(key = "decoy_vault") {
                    Column {
                        SettingsGroupLabel("Decoy vault")
                        val rowCount = if (lockState.isDecoyConfigured) 3 else 1
                        ExpressiveSettingsGroup {
                            ExpressiveSettingsActionItem(
                                title = if (lockState.isDecoyConfigured) "Change decoy PIN" else "Set decoy PIN",
                                actionLabel = if (lockState.isDecoyConfigured) "Change" else "Set PIN",
                                subtitle = if (lockState.isDecoyConfigured) {
                                    "Opens an isolated dummy archive"
                                } else {
                                    "Add a second PIN for a separate dummy vault"
                                },
                                leadingIcon = { SettingsIconBadge(R.drawable.ic_custom_shield_tick) },
                                shape = connectedPillShape(0, rowCount),
                                compact = true,
                                onClick = { showDecoyPinSetup = true },
                            )
                            if (lockState.isDecoyConfigured) {
                                ExpressiveSettingsSwitchItem(
                                    title = "Disable biometric with decoy PIN",
                                    subtitle = "Always require PIN entry while decoy PIN is active",
                                    leadingIcon = { SettingsIconBadge(R.drawable.ic_custom_fingerprint) },
                                    checked = disableBioWithDecoy,
                                    onCheckedChange = { viewModel.setDisableBiometricWhenDecoy(it) },
                                    shape = connectedPillShape(1, rowCount),
                                    compact = true,
                                )
                                ExpressiveSettingsActionItem(
                                    title = "Remove decoy PIN",
                                    actionLabel = "Remove",
                                    subtitle = "Disable dual-PIN decoy access",
                                    destructive = true,
                                    leadingIcon = {
                                        SettingsIconBadge(
                                            icon = R.drawable.ic_custom_close,
                                            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f),
                                            iconColor = MaterialTheme.colorScheme.error,
                                        )
                                    },
                                    shape = connectedPillShape(2, rowCount),
                                    compact = true,
                                    onClick = {
                                        viewModel.removeDecoyPin()
                                        viewModel.showToast("Decoy PIN removed")
                                    },
                                )
                            }
                        }
                    }
                }

                item(key = "lock_behavior") {
                    Column {
                        SettingsGroupLabel("Lock behavior")
                        ExpressiveSettingsGroup {
                            ExpressiveSettingsSwitchItem(
                                title = "Full-app lock",
                                subtitle = "Require PIN or biometric whenever opening Cobalt",
                                leadingIcon = { SettingsIconBadge(R.drawable.ic_custom_lock) },
                                checked = fullAppLock,
                                onCheckedChange = { viewModel.setFullAppLockEnabled(it) },
                                shape = connectedPillShape(0, 4),
                                compact = true,
                            )
                            ExpressiveSettingsSelectorItem(
                                title = "Auto-lock timeout",
                                description = "When leaving Cobalt",
                                options = timeoutChoices.associate { it.key to it.label },
                                selectedKey = lockTimeoutMs.toString(),
                                onSelectionChanged = { selected ->
                                    selected.toLongOrNull()?.let(viewModel::setLockTimeoutMs)
                                },
                                leadingIcon = { SettingsIconBadge(R.drawable.ic_custom_clock) },
                                shape = connectedPillShape(1, 4),
                                compact = true,
                                selectedValueInDescription = true,
                                sheetContent = { dismiss ->
                                    SettingsChoiceSheet(
                                        title = "Auto-lock timeout",
                                        description = "Choose how long Cobalt stays unlocked after you leave the app.",
                                        choices = timeoutChoices,
                                        selectedKey = lockTimeoutMs.toString(),
                                        onSelectionChanged = { selected ->
                                            selected.toLongOrNull()?.let(viewModel::setLockTimeoutMs)
                                        },
                                        onDismiss = dismiss,
                                    )
                                },
                            )
                            ExpressiveSettingsSwitchItem(
                                title = "Hide locked items completely",
                                subtitle = if (hideLockedItems) {
                                    "Locked items are invisible until unlocked"
                                } else {
                                    "Locked items show a redacted card"
                                },
                                leadingIcon = { SettingsIconBadge(R.drawable.ic_custom_eye_slash) },
                                checked = hideLockedItems,
                                onCheckedChange = { viewModel.setHideLockedItems(it) },
                                shape = connectedPillShape(2, 4),
                                compact = true,
                            )
                            ExpressiveSettingsSwitchItem(
                                title = "Encrypt large videos (>100 MB)",
                                subtitle = "Encrypt all video files when locking",
                                leadingIcon = { SettingsIconBadge(R.drawable.ic_custom_video) },
                                checked = encryptLargeVideos,
                                onCheckedChange = { viewModel.setEncryptLargeVideos(it) },
                                shape = connectedPillShape(3, 4),
                                compact = true,
                            )
                        }
                    }
                }

                item(key = "protected_items") {
                    Column {
                        SettingsGroupLabel("Protected items")
                        val folderSummary = when (lockedFolders.size) {
                            0 -> "None"
                            1 -> "1 locked"
                            else -> "${lockedFolders.size} locked"
                        }
                        val categorySummary = when (lockedCategories.size) {
                            0 -> "None"
                            1 -> "1 locked"
                            else -> "${lockedCategories.size} locked"
                        }
                        ExpressiveSettingsGroup {
                            ExpressiveSettingsNavigationItem(
                                title = "Locked folders",
                                subtitle = "Lock and encrypt items inside selected folders",
                                trailingBadge = folderSummary,
                                leadingIcon = { SettingsIconBadge(R.drawable.ic_custom_folder) },
                                onClick = { showLockedFoldersSheet = true },
                                shape = connectedPillShape(0, 2),
                                compact = true,
                            )
                            ExpressiveSettingsNavigationItem(
                                title = "Locked categories",
                                subtitle = "Lock and encrypt items by category",
                                trailingBadge = categorySummary,
                                leadingIcon = { SettingsIconBadge(R.drawable.ic_custom_shield_tick) },
                                onClick = { showLockedCategoriesSheet = true },
                                shape = connectedPillShape(1, 2),
                                compact = true,
                            )
                        }
                    }
                }
            }

            item(key = "hidden_items") {
                Column {
                    SettingsGroupLabel("Hidden items")
                    ExpressiveSettingsGroup {
                        ExpressiveSettingsSwitchItem(
                            title = "Reveal hidden items",
                            subtitle = "Long-press the Cobalt title on Home to toggle quickly",
                            leadingIcon = {
                                SettingsIconBadge(
                                    if (lockState.isHiddenRevealed) R.drawable.ic_custom_eye else R.drawable.ic_custom_eye_slash,
                                )
                            },
                            checked = lockState.isHiddenRevealed,
                            onCheckedChange = { viewModel.setHiddenRevealed(it) },
                            shape = RoundedCornerShape(24.dp),
                            compact = true,
                        )
                    }
                }
            }
        }

        CollapsibleTopBar(
            title = stringResource(R.string.security_settings_title),
            subtitle = "PIN, biometrics, encryption, and hidden items",
            collapseFraction = topBarState.collapseFraction,
            headerHeight = topPadding,
            onBackClick = onNavigateBack,
        )
    }

    if (showLockedFoldersSheet) {
        LockedFoldersSheet(
            customFolders = customFolders,
            customFolderEntities = customFolderEntities,
            lockedFolders = lockedFolders,
            folderCounts = folderCounts,
            onToggleFolderLock = { folder, lock ->
                viewModel.setFolderLocked(folder, lock)
            },
            onDismiss = { showLockedFoldersSheet = false },
        )
    }

    if (showLockedCategoriesSheet) {
        LockedCategoriesSheet(
            lockedCategories = lockedCategories,
            categoryCounts = categoryCounts,
            onToggleCategoryLock = { category, lock ->
                viewModel.setCategoryLocked(category, lock)
            },
            onDismiss = { showLockedCategoriesSheet = false },
        )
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
            title = "Set decoy PIN",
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

    pendingUnlockAction?.let { _ ->
        val allowBio = biometricEnabled && !(lockState.isDecoyConfigured && disableBioWithDecoy)
        com.hanan_bhatti.cobalt.ui.components.security.VaultUnlockDialog(
            viewModel = viewModel,
            biometricAllowed = allowBio,
            title = "Unlock Cobalt",
            subtitle = "Verify your current PIN before changing security settings",
            onDismiss = { pendingUnlockAction = null },
            onUnlocked = {
                val action = pendingUnlockAction
                pendingUnlockAction = null
                action?.invoke()
            },
        )
    }
}

@Composable
private fun LockedFoldersSheet(
    customFolders: List<String>,
    customFolderEntities: List<CustomFolderEntity>,
    lockedFolders: Set<String>,
    folderCounts: Map<String, Int>,
    onToggleFolderLock: (String, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val isDark = ColorUtils.calculateLuminance(MaterialTheme.colorScheme.background.toArgb()) < 0.5
    val entityByName = remember(customFolderEntities) {
        customFolderEntities.associateBy { it.name.lowercase() }
    }
    val allFolderNames = remember(customFolders, customFolderEntities, lockedFolders) {
        (customFolders + customFolderEntities.map { it.name } + lockedFolders)
            .filter { it.isNotBlank() && it != "Archive" }
            .distinctBy { it.lowercase() }
            .sortedWith(String.CASE_INSENSITIVE_ORDER)
    }
    var searchQuery by remember { mutableStateOf("") }
    val filteredFolders = remember(allFolderNames, searchQuery) {
        val query = searchQuery.trim()
        if (query.isEmpty()) allFolderNames
        else allFolderNames.filter { it.contains(query, ignoreCase = true) }
    }

    SettingsBottomSheet(
        title = "Locked folders",
        description = "Items inside locked folders are encrypted and require your PIN or biometric to open.",
        onDismiss = onDismiss,
    ) {
        if (allFolderNames.size > 6) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search folders") },
                leadingIcon = {
                    Icon(
                        painter = painterResource(R.drawable.ic_custom_search),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                },
                singleLine = true,
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
        }

        if (filteredFolders.isEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SettingsIconBadge(R.drawable.ic_custom_folder)
                    Text(
                        text = if (allFolderNames.isEmpty()) "No custom folders yet" else "No matching folders",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = if (allFolderNames.isEmpty()) {
                            "Create a folder first to lock its contents together."
                        } else {
                            "Try a different folder name."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp),
            ) {
                itemsIndexed(filteredFolders, key = { _, name -> name.lowercase() }) { index, folderName ->
                    val entity = entityByName[folderName.lowercase()]
                    val canonicalName = entity?.name ?: folderName
                    val isLocked = canonicalName in lockedFolders || lockedFolders.any { it.equals(canonicalName, ignoreCase = true) }
                    val folderColor = parseHexColor(
                        hex = entity?.colorHex,
                        defaultColor = MaterialTheme.colorScheme.primary,
                        isDark = isDark,
                    )
                    val iconRes = getFolderIconRes(entity?.iconName)
                    val count = folderCounts[canonicalName]
                        ?: folderCounts.entries.firstOrNull { it.key.equals(canonicalName, ignoreCase = true) }?.value
                        ?: 0

                    LockToggleSheetRow(
                        title = canonicalName,
                        subtitle = formatItemCount(count),
                        checked = isLocked,
                        iconRes = iconRes,
                        badgeContainerColor = folderColor.copy(alpha = if (isDark) 0.22f else 0.14f),
                        badgeIconColor = folderColor,
                        shape = connectedPillShape(index, filteredFolders.size),
                        onCheckedChange = { shouldLock -> onToggleFolderLock(canonicalName, shouldLock) },
                    )
                }
            }
        }
    }
}

@Composable
private fun LockedCategoriesSheet(
    lockedCategories: Set<String>,
    categoryCounts: Map<SavedItemType, Int>,
    onToggleCategoryLock: (SavedItemType, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val categories = SavedItemType.entries

    SettingsBottomSheet(
        title = "Locked categories",
        description = "Every item in a locked category is encrypted and protected with your PIN or biometric.",
        onDismiss = onDismiss,
    ) {
        LazyColumn(
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp),
        ) {
            itemsIndexed(categories, key = { _, category -> category.name }) { index, category ->
                val isLocked = category.name in lockedCategories
                val iconRes = categoryIconRes(category)
                val accent = settingsIconColors(iconRes)
                val count = categoryCounts[category] ?: 0

                LockToggleSheetRow(
                    title = stringResource(category.labelResource),
                    subtitle = formatItemCount(count),
                    checked = isLocked,
                    iconRes = iconRes,
                    badgeContainerColor = accent.first,
                    badgeIconColor = accent.second,
                    shape = connectedPillShape(index, categories.size),
                    onCheckedChange = { shouldLock -> onToggleCategoryLock(category, shouldLock) },
                )
            }
        }
    }
}

@Composable
private fun LockToggleSheetRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    @DrawableRes iconRes: Int,
    badgeContainerColor: Color,
    badgeIconColor: Color,
    shape: RoundedCornerShape,
    onCheckedChange: (Boolean) -> Unit,
) {
    Surface(
        color = if (checked) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        shape = shape,
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 68.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .background(badgeContainerColor, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = badgeIconColor,
                    modifier = Modifier.size(21.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (checked) {
                        Icon(
                            painter = painterResource(R.drawable.ic_custom_lock),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
            }

            ExpressiveSwitch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.clearAndSetSemantics { },
            )
        }
    }
}

@DrawableRes
private fun categoryIconRes(category: SavedItemType): Int = when (category) {
    SavedItemType.LINK -> R.drawable.ic_custom_link
    SavedItemType.IMAGE -> R.drawable.ic_custom_image
    SavedItemType.VIDEO -> R.drawable.ic_custom_video
    SavedItemType.CODE -> R.drawable.ic_custom_code
    SavedItemType.TEXT -> R.drawable.ic_custom_text
    SavedItemType.AUDIO -> R.drawable.ic_custom_voice
    SavedItemType.MEDIA -> R.drawable.ic_custom_movie
}

private fun formatItemCount(count: Int): String = when (count) {
    0 -> "No items"
    1 -> "1 item"
    else -> "$count items"
}
