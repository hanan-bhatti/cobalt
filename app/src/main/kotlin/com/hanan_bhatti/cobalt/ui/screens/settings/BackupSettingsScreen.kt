package com.hanan_bhatti.cobalt.ui.screens.settings

import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import android.app.Activity
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.ui.components.common.labelResource
import com.hanan_bhatti.cobalt.backup.*
import com.hanan_bhatti.cobalt.backup.descriptionResource
import com.hanan_bhatti.cobalt.data.local.CustomFolderEntity
import com.hanan_bhatti.cobalt.data.model.SavedItemType
import com.hanan_bhatti.cobalt.ui.viewmodel.CobaltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.text.NumberFormat
import java.util.Date
import com.hanan_bhatti.cobalt.ui.components.archive.getFolderIconRes
import com.hanan_bhatti.cobalt.ui.components.common.BackupDiscoverySheet
import com.hanan_bhatti.cobalt.ui.components.archive.parseHexColor
import com.hanan_bhatti.cobalt.ui.components.common.horizontalFadingEdges
import com.hanan_bhatti.cobalt.ui.components.notes.NoteStorageNavHost
import com.hanan_bhatti.cobalt.ui.components.notes.NoteStorageRoute
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsActionItem
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsGroup
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsNavigationItem
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsSwitchItem
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsGroupLabel
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsIconBadge
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsPageScaffold
import com.hanan_bhatti.cobalt.ui.components.settings.connectedPillShape

internal data class BackupPageActions(
    val setup: () -> Unit = {}, val backup: () -> Unit = {}, val stop: () -> Unit = {},
    val device: () -> Unit = {}, val cloud: () -> Unit = {}, val advanced: () -> Unit = {},
    val selection: (Int) -> Unit = {}, val destination: (Int) -> Unit = {},
    val automatic: (Boolean) -> Unit = {}, val interval: (Int) -> Unit = {},
    val restoreDevice: () -> Unit = {}, val restoreCloud: () -> Unit = {},
    val report: () -> Unit = {}, val help: () -> Unit = {}, val notificationSettings: () -> Unit = {}
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BackupSettingsScreen(viewModel: CobaltViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val service = remember(context) { BackupService.get(context) }
    val config by service.settings.state.collectAsState()
    val progress by service.progress.collectAsState()
    val inventory by service.inventory.collectAsState()
    val pending by service.pending.collectAsState()
    val recovery by service.recoveryKey.collectAsState()
    val locked by service.lockedSource.collectAsState()
    val candidates by service.restoreCandidates.collectAsState()
    val folders by viewModel.customFolders.collectAsState()
    val hasSeenBackupDiscovery by viewModel.hasSeenBackupDiscovery.collectAsState()
    val folderEntities by viewModel.customFolderEntities.collectAsState()
    val folderMap = remember(folderEntities) { folderEntities.associateBy { it.name } }
    val navigation = rememberNavController()
    val scope = rememberCoroutineScope()
    var sheet by remember { mutableStateOf("") }
    var destinationIndex by remember { mutableIntStateOf(0) }
    var chosen by remember { mutableStateOf(BackupSelection()) }
    var checkpoint by remember { mutableStateOf<BackupCheckpoint?>(null) }
    var localMessage by remember { mutableStateOf("") }
    val notificationManager = remember(context) { context.getSystemService(android.app.NotificationManager::class.java) }
    var notificationsEnabled by remember { mutableStateOf(notificationManager.areNotificationsEnabled()) }
    var liveUpdatesAllowed by remember { mutableStateOf(android.os.Build.VERSION.SDK_INT < 36 || notificationManager.canPostPromotedNotifications()) }
    fun refreshNotificationAccess() {
        notificationsEnabled = notificationManager.areNotificationsEnabled() &&
            (android.os.Build.VERSION.SDK_INT < 26 || notificationManager.getNotificationChannel(BackupNotifications.CHANNEL)?.importance != android.app.NotificationManager.IMPORTANCE_NONE)
        liveUpdatesAllowed = android.os.Build.VERSION.SDK_INT < 36 || notificationManager.canPostPromotedNotifications()
    }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refreshNotificationAccess() }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) refreshNotificationAccess()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    fun openNotificationSettings() {
        if (android.os.Build.VERSION.SDK_INT >= 33 && androidx.core.content.ContextCompat.checkSelfPermission(context,
                android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            notificationPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        } else {
            val action = if (android.os.Build.VERSION.SDK_INT >= 36 && notificationsEnabled && !liveUpdatesAllowed)
                android.provider.Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS else android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS
            val intent = android.content.Intent(action).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
            if (android.os.Build.VERSION.SDK_INT >= 26 && intent.resolveActivity(context.packageManager) != null) context.startActivity(intent)
            else context.startActivity(android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                android.net.Uri.parse("package:${context.packageName}")))
        }
    }
    val chooseDevice = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { it?.let(service::deviceFolder) }
    val chooseRestore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { it?.let(service::requestRestore) }
    val saveKey = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        val key = recovery
        if (uri != null && key != null) scope.launch {
            localMessage = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openOutputStream(uri, "wt")!!.use {
                    it.write(context.getString(R.string.backup_recovery_key_export, key).toByteArray())
                } }.fold({ context.getString(R.string.backup_feedback_key_saved) }, { context.getString(R.string.backup_feedback_key_save_failed) })
            }
        }
    }
    fun chooseContent(index: Int) {
        destinationIndex = index
        config.destinations.getOrNull(index)?.let { chosen = it.selection; sheet = "selection" }
    }
    LaunchedEffect(recovery, config.repositoryId) {
        if (recovery != null || config.repositoryId.isNotEmpty() && sheet == "setup") sheet = ""
    }
    NoteStorageNavHost(navigation, "backup") {
        composable("backup") {
            NoteStorageRoute(navigation, this) {
                BackupSettingsContent(config, progress, inventory, pending, onBack, BackupPageActions(
                    setup = { sheet = "setup" }, backup = {
                        if (progress.paused && progress.restoreRun) service.resumeRestore() else if (progress.paused && progress.checkRun) service.check() else service.backupNow()
                    }, stop = service::cancel,
                    device = { chooseDevice.launch(null) }, cloud = { sheet = "cloud" },
                    advanced = { navigation.navigate("advanced") { launchSingleTop = true } },
                    selection = ::chooseContent, destination = { destinationIndex = it; sheet = "destination" },
                    automatic = { service.update(config.copy(automatic = it)) }, interval = { service.update(config.copy(intervalHours = it)) },
                    restoreDevice = { chooseRestore.launch(null) }, restoreCloud = { sheet = "restore_cloud" },
                    report = { sheet = "report" }, help = { sheet = "help" }, notificationSettings = ::openNotificationSettings
                ), localMessage, notificationHint = when {
                    !notificationsEnabled -> stringResource(R.string.backup_feedback_notifications_off)
                    !liveUpdatesAllowed -> stringResource(R.string.backup_feedback_live_updates_off)
                    else -> ""
                }, notificationAction = if (!notificationsEnabled) stringResource(R.string.backup_feedback_enable_notifications) else stringResource(R.string.backup_feedback_enable_live_updates))
            }
        }
        composable("advanced") {
            NoteStorageRoute(navigation, this) {
                BackupAdvancedSettingsPage(
                    config = config,
                    progress = progress,
                    service = service,
                    onBack = { navigation.popBackStack() },
                    onUnlockAutomatic = { sheet = "unlock_automatic" }
                )
            }
        }
    }

    if (sheet == "setup") BackupSheet(stringResource(R.string.backup_sheet_protect_your_backup), stringResource(R.string.backup_sheet_your_password_and_recovery_key_can_each_unlock_your_cop), { sheet = "" }) {
        var password by remember { mutableStateOf("") }
        var confirm by remember { mutableStateOf("") }
        BackupPasswordField(password, { password = it }, stringResource(R.string.backup_password_label))
        BackupDescription(stringResource(R.string.backup_sheet_use_15_128_characters_common_and_repeating_passwords_ar))
        BackupPasswordField(confirm, { confirm = it }, stringResource(R.string.backup_password_confirm))
        val error = BackupCrypto.passwordError(password)
        if (password.isNotEmpty() && error != null) BackupError(stringResource(error))
        if (confirm.isNotEmpty() && password != confirm) BackupError(stringResource(R.string.backup_password_mismatch))
        if (progress.error) BackupError(progress.message)
        BackupButton(stringResource(R.string.backup_sheet_create_recovery_key), !progress.running && error == null && password == confirm) { service.create(password) }
    }
    if (recovery != null) BackupSheet(stringResource(R.string.backup_sheet_keep_your_recovery_key), stringResource(R.string.backup_sheet_save_this_somewhere_you_can_reach_without_this_phone), service::dismissRecovery) {
        var ending by remember { mutableStateOf("") }
        SecureBackupContent()
        SelectionContainer { Text(recovery!!, fontFamily = com.hanan_bhatti.cobalt.ui.theme.LocalCobaltTypography.current.codeFontFamily, style = MaterialTheme.typography.bodyLarge) }
        BackupDescription(stringResource(R.string.backup_sheet_64_random_characters_this_full_key_opens_your_backup_if))
        OutlinedButton({ saveKey.launch("Cobalt-recovery-key.txt") }, Modifier.fillMaxWidth(), shape = CircleShape) { Text(stringResource(R.string.backup_settings_screen_save_recovery_key)) }
        if (localMessage.isNotBlank()) BackupDescription(localMessage)
        OutlinedTextField(ending, { ending = it.take(8) }, label = { Text(stringResource(R.string.backup_settings_screen_last_8_characters)) },
            singleLine = true, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth())
        BackupDescription(stringResource(R.string.backup_sheet_enter_the_last_eight_characters_to_confirm_you_kept_the))
        BackupButton(stringResource(R.string.backup_sheet_i_kept_my_key), ending == recovery!!.takeLast(8) && !progress.running) { service.confirmRecovery(ending) }
    }
    if (sheet == "cloud" || sheet == "restore_cloud") BackupCloudSheet(service, sheet == "restore_cloud", progress.running) { sheet = "" }
    if (sheet == "selection") BackupSheet(stringResource(R.string.backup_ui_what_to_back_up), stringResource(R.string.backup_sheet_choose_the_content_saved_to_this_location), { sheet = "" }, scroll = false) {
        BackupChoicePanel(chosen, folders, inventory, folderMap, { chosen = it }, footer = {
            BackupButton(stringResource(R.string.backup_sheet_save_choices), !progress.running) { service.selection(destinationIndex, chosen); sheet = "" }
        })
    }
    if (sheet == "destination") config.destinations.getOrNull(destinationIndex)?.let { destination ->
        val kindLabel = if (destination.kind == "device") stringResource(R.string.backup_destination_device) else stringResource(R.string.backup_destination_cloud)
        val kindIcon = if (destination.kind == "device") R.drawable.ic_backup_device else R.drawable.ic_backup_device
        BackupSheet(kindLabel, destination.label.ifBlank { stringResource(R.string.backup_control_your_connected_save_location) }, { sheet = "" }) {
            ExpressiveSettingsGroup {
                ExpressiveSettingsSwitchItem(
                    title = stringResource(R.string.backup_ui_use_this_location),
                    subtitle = stringResource(R.string.backup_ui_keep_copies_here_when_backing_up),
                    checked = destination.enabled,
                    onCheckedChange = { enabled ->
                        service.update(config.copy(destinations = config.destinations.mapIndexed { i, d -> if (i == destinationIndex) d.copy(enabled = enabled) else d }))
                    },
                    enabled = !progress.running,
                    shape = RoundedCornerShape(24.dp),
                    compact = true
                )
            }

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.backup_settings_screen_location_details), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(stringResource(R.string.backup_settings_screen_backup_size), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(android.text.format.Formatter.formatFileSize(context, destination.bytes), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(stringResource(R.string.backup_settings_screen_last_complete_backup), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(backupDate(destination.lastBackup), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(stringResource(R.string.backup_settings_screen_recent_recovery_copies), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(backupDate(destination.lastRecovery), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    }
                    if (destination.lastAttempt > 0) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(stringResource(R.string.backup_settings_screen_last_attempt), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(stringResource(com.hanan_bhatti.cobalt.R.string.backup_saved_selected, backupItems(destination.savedItems), number(destination.selectedItems)), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            if (destination.error.isNotBlank()) BackupError(destination.error)
            if (destination.issues.isNotEmpty()) {
                OutlinedButton({ sheet = "report" }, Modifier.fillMaxWidth(), shape = CircleShape) {
                    Text(stringResource(R.string.backup_settings_screen_view_items_needing_attention))
                }
            }

            ExpressiveSettingsGroup {
                ExpressiveSettingsNavigationItem(
                    title = stringResource(R.string.backup_ui_choose_what_to_back_up),
                    subtitle = stringResource(R.string.backup_selection_summary, backupItems(inventory.selected(destination.selection))),
                    leadingIcon = { SettingsIconBadge(R.drawable.ic_backup_verified) },
                    onClick = { chooseContent(destinationIndex) },
                    enabled = !progress.running,
                    shape = connectedPillShape(0, 2),
                    compact = true
                )
                if (destination.kind == "device") {
                    ExpressiveSettingsActionItem(
                        title = stringResource(R.string.backup_ui_change_save_location),
                        actionLabel = stringResource(R.string.settings_action_choose),
                        subtitle = stringResource(R.string.backup_control_choose_another_device_folder),
                        leadingIcon = { SettingsIconBadge(kindIcon) },
                        onClick = { sheet = ""; chooseDevice.launch(null) },
                        enabled = !progress.running,
                        shape = connectedPillShape(1, 2),
                        compact = true
                    )
                } else {
                    ExpressiveSettingsNavigationItem(
                        title = stringResource(R.string.backup_ui_change_save_location),
                        subtitle = stringResource(R.string.backup_control_connect_different_cloud_storage),
                        leadingIcon = { SettingsIconBadge(kindIcon) },
                        onClick = { sheet = "cloud" },
                        enabled = !progress.running,
                        shape = connectedPillShape(1, 2),
                        compact = true
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                TextButton(
                    onClick = { sheet = "disconnect" },
                    enabled = !progress.running
                ) {
                    Text(stringResource(R.string.backup_settings_screen_disconnect_location), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
    if (!hasSeenBackupDiscovery && sheet.isEmpty() && locked == null && candidates.isEmpty() && checkpoint == null) {
        BackupDiscoverySheet(
            onDismiss = { viewModel.markBackupDiscoverySeen() },
            onSetUpBackup = { viewModel.markBackupDiscoverySeen() }
        )
    }
    if (sheet == "disconnect") BackupSheet(stringResource(R.string.backup_sheet_disconnect_location), stringResource(R.string.backup_sheet_copies_here_will_stop_existing_backup_files_will_stay_i), { sheet = "" }) {
        BackupButton(stringResource(R.string.backup_sheet_disconnect_location), !progress.running) { service.removeDestination(destinationIndex); sheet = "" }
    }
    if (sheet == "unlock_automatic") BackupUnlockSheet(stringResource(R.string.backup_control_unlock_automatic_backup), progress, { sheet = "" }) { secret, key ->
        service.unlockAutomatic(secret, key); sheet = ""
    }
    if (candidates.isNotEmpty()) BackupSheet(stringResource(R.string.backup_sheet_choose_a_backup_folder), stringResource(R.string.backup_sheet_this_account_has_more_than_one_cobalt_backup), service::dismissRestoreSources) {
        candidates.forEach { source -> BackupNavigationRow(stringResource(R.string.backup_restore_source, source.location.substringAfterLast('/').take(8)),
            stringResource(R.string.backup_unlock_hint), R.drawable.ic_backup_device) { service.chooseRestoreSource(source) } }
    }
    if (locked != null) BackupUnlockSheet(stringResource(R.string.backup_unlock_title), progress, service::dismissUnlock, service::unlock)
    if (progress.available.isNotEmpty() && !progress.running && checkpoint == null) {
        BackupSheet(stringResource(R.string.backup_point_title), stringResource(R.string.backup_point_hint), service::dismissRestore) {
            progress.available.forEach { point ->
                BackupNavigationRow(backupPointLabel(point), stringResource(R.string.backup_point_summary, backupDate(point.created), point.deviceName, backupItems(point.records.count { !it.tombstone })),
                    if (point.complete) R.drawable.ic_backup_verified else R.drawable.ic_backup_restore) {
                    checkpoint = point; chosen = point.selection
                }
            }
            if (progress.message.isNotBlank()) BackupMessage(progress.message, backupNotice(progress))
        }
    }
    checkpoint?.let { point -> if (!progress.running) {
        var recent by remember(point) { mutableStateOf(false) }
        var preview by remember(point) { mutableStateOf(BackupRestorePreview(point)) }
        var loading by remember(point) { mutableStateOf(false) }
        var reviewError by remember(point) { mutableStateOf("") }
        LaunchedEffect(point, recent) {
            loading = true; reviewError = ""
            try { preview = service.previewRestore(point, recent) }
            catch (failure: Exception) { reviewError = backupFailureMessage(context, failure) }
            finally { loading = false }
        }
        val reviewed = preview.checkpoint
        val available = BackupInventory(reviewed.records.filterNot { it.tombstone }.map { it.item }, true,
            reviewed.records.filter { it.draft }.map { it.item.id }.toSet())
        BackupSheet(stringResource(R.string.backup_sheet_review_restore), stringResource(R.string.backup_sheet_existing_items_stay_different_versions_return_as_separa),
            { checkpoint = null; service.dismissRestore() }, scroll = false) {
            BackupChoicePanel(chosen, reviewed.folders.map { it.name }, available, folderMap, { chosen = it }, restoring = true, header = {
                BackupDescription(stringResource(R.string.backup_point_details, backupPointLabel(point), backupDate(point.created)))
                if (point.kind == "snapshot") BackupToggle(stringResource(R.string.backup_control_include_recent_changes), stringResource(R.string.backup_control_review_newer_recovery_copies_from_this_phone), recent, !loading) { recent = it }
                BackupDescription(stringResource(R.string.backup_sheet_files_are_checked_before_items_are_added_you_can_retry))
                if (reviewed.issues.isNotEmpty()) BackupError(pluralStringResource(
                    R.plurals.backup_restore_attention_count,
                    reviewed.issues.map { it.itemId }.distinct().size,
                    number(reviewed.issues.map { it.itemId }.distinct().size)
                ))
                if (preview.warnings.isNotEmpty()) BackupMessage(preview.warnings.joinToString("\n"), BackupNotice.Warning)
                if (loading) LinearWavyProgressIndicator(Modifier.fillMaxWidth())
                if (reviewError.isNotBlank()) BackupError(reviewError)
            }, footer = {
                val count = available.selected(chosen)
                val hasFolders = reviewed.folders.any { it.name !in chosen.excludedFolders && (chosen.allFolders || it.name in chosen.folders) }
                BackupButton(if (count > 0) stringResource(R.string.backup_restore_count, backupItems(count)) else stringResource(R.string.backup_restore_settings),
                    !loading && reviewError.isBlank() && (count > 0 || chosen.settings.isNotEmpty() || hasFolders)) {
                    service.restore(reviewed, chosen, false, chosen.settings.isNotEmpty()); checkpoint = null
                }
            })
        }
    } }
    if (sheet == "report") {
        val issues = (progress.issues + config.destinations.flatMap { it.issues }).distinctBy { it.itemId + it.part + it.code }
        BackupSheet(stringResource(R.string.backup_sheet_items_needing_attention), stringResource(R.string.backup_sheet_available_items_were_saved_fix_these_gaps_then_retry), { sheet = "" }, scroll = false) {
            var search by remember { mutableStateOf("") }
            val filteredIssues = remember(issues, search) {
                if (search.isBlank()) issues else issues.filter { it.title.contains(search, ignoreCase = true) }
            }
            if (issues.isEmpty()) BackupDescription(stringResource(R.string.backup_sheet_no_item_failures_are_recorded_check_the_save_location_i))
            if (issues.size > 8) OutlinedTextField(search, { search = it }, label = { Text(stringResource(R.string.backup_settings_screen_find_an_item)) },
                singleLine = true, shape = CircleShape, modifier = Modifier.fillMaxWidth())
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                items(filteredIssues, key = { it.itemId + it.part + it.code }, contentType = { "issue" }) { issue ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(issue.title.ifBlank { stringResource(R.string.title_untitled_item) }, style = MaterialTheme.typography.titleMedium)
                        BackupDescription(stringResource(issue.descriptionResource()))
                    }
                }
            }
            BackupButton(stringResource(R.string.backup_sheet_retry_backup), !progress.running && config.destinations.any { it.enabled }) { service.backupNow(); sheet = "" }
        }
    }
    if (sheet == "help") BackupSheet(stringResource(R.string.settings_backup_restore), stringResource(R.string.backup_help_intro), { sheet = "" }) {
        BackupHelp(stringResource(R.string.backup_help_counts_title), stringResource(R.string.backup_help_counts_body))
        BackupHelp(stringResource(R.string.backup_help_contents_title), stringResource(R.string.backup_help_contents_body))
        BackupHelp(stringResource(R.string.backup_help_recovery_copies_title), stringResource(R.string.backup_help_recovery_copies_body))
        BackupHelp(stringResource(R.string.backup_help_failed_items_title), stringResource(R.string.backup_help_failed_items_body))
        BackupHelp(stringResource(R.string.backup_help_off_device_title), stringResource(R.string.backup_help_off_device_body))
        BackupHelp(stringResource(R.string.backup_help_recovery_key_title), stringResource(R.string.backup_help_recovery_key_body))
        BackupHelp(stringResource(R.string.backup_help_restore_retry_title), stringResource(R.string.backup_help_restore_retry_body))
        BackupHelp(stringResource(R.string.backup_help_selection_title), stringResource(R.string.backup_help_selection_body))
        BackupHelp(stringResource(R.string.backup_help_shared_files_title), stringResource(R.string.backup_help_shared_files_body))
        BackupHelp(stringResource(R.string.backup_help_verification_title), stringResource(R.string.backup_help_verification_body))
        BackupHelp(stringResource(R.string.backup_help_interrupted_title), stringResource(R.string.backup_help_interrupted_body))
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun BackupSettingsContent(config: BackupConfig, progress: BackupProgress, inventory: BackupInventory, pending: Int,
    onBack: () -> Unit, actions: BackupPageActions = BackupPageActions(), localMessage: String = "",
    notificationHint: String = "", notificationAction: String = "") {
    val context = LocalContext.current
    val connected = config.destinations.isNotEmpty()
    val active = config.destinations.filter { it.enabled }
    val selected = if (connected) inventory.selectedAcross(active) else inventory.selected(BackupSelection())
    val attention = maxOf((progress.issues + config.destinations.flatMap { it.issues }).map { it.itemId }.distinct().size,
        progress.attention, config.destinations.maxOfOrNull { it.attentionItems } ?: 0)
    val isAttention = attention > 0 || config.destinations.any { it.error.isNotBlank() }
    val statusTitle = if (progress.running) {
        com.hanan_bhatti.cobalt.backup.backupOperationLabel(context, progress.operation)
    } else if (progress.paused) {
        if (progress.restoreRun) stringResource(R.string.notification_backup_restore_paused) else if (progress.checkRun) stringResource(R.string.notification_backup_check_paused) else stringResource(R.string.notification_backup_paused)
    } else if (progress.completed && progress.restoreRun) {
        if (progress.restoreReview) stringResource(R.string.backup_restore_points_ready) else stringResource(R.string.notification_backup_restore_complete)
    } else if (isAttention) {
        stringResource(R.string.backup_needs_attention)
    } else if (config.repositoryId.isEmpty()) {
        stringResource(R.string.backup_setup_title)
    } else {
        stringResource(R.string.backup_overview)
    }

    val last = active.minOfOrNull { it.lastBackup } ?: 0
    val statusSubtitle = if (progress.running || progress.paused) {
        if (progress.total > 0) stringResource(if (progress.checkRun) R.string.backup_files_progress else R.string.backup_items_progress, progress.processed, progress.total)
        else if (progress.paused) stringResource(R.string.notification_backup_resume_ready) else if (progress.restoreRun) stringResource(R.string.backup_opening) else stringResource(R.string.backup_preparing_copy)
    } else if (config.repositoryId.isEmpty()) {
        stringResource(R.string.backup_setup_hint)
    } else if (!connected) {
        stringResource(R.string.backup_choose_destination)
    } else {
        stringResource(R.string.backup_last_complete, backupDate(last))
    }

    SettingsPageScaffold(stringResource(R.string.settings_backup_restore), stringResource(R.string.settings_backup_restore_summary), onBack) {
        item {
            SettingsGroupLabel(statusTitle, modifier = Modifier.semantics { heading() })
            BackupCard {
                if (progress.running || progress.paused) {
                    BackupLiveTransferProgress(progress, statusSubtitle)
                    if ((progress.operation == "Backing up" || progress.operation == "Copying recent changes") && progress.attention > 0) {
                        BackupDescription(pluralStringResource(
                            R.plurals.backup_attention_summary, progress.attention,
                            number(progress.saved), number(progress.attention)
                        ))
                    }
                    if (progress.message.isNotBlank()) {
                        BackupMessage(progress.message, backupNotice(progress))
                    }
                    if (progress.paused && !progress.running) {
                        BackupButton(if (progress.restoreRun) stringResource(R.string.backup_control_resume_restore) else if (progress.checkRun) stringResource(R.string.backup_control_resume_check) else stringResource(R.string.backup_control_resume_backup),
                            progress.restoreRun || active.isNotEmpty(), actions.backup)
                    } else OutlinedButton(actions.stop, Modifier.fillMaxWidth().heightIn(min = 44.dp), shape = CircleShape) {
                        Text(if (progress.restoreRun) stringResource(R.string.backup_control_pause_restore) else if (progress.checkRun) stringResource(R.string.backup_control_pause_check) else stringResource(R.string.backup_control_pause_backup))
                    }
                } else {
                    Text(statusSubtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (config.repositoryId.isNotEmpty()) {
                        BackupStatusPills(inventory, selected, pending)

                        val archived = inventory.items.count { !it.isDeleted && it.id !in inventory.draftIds && it.isArchived }
                        if (archived > 0) {
                            BackupDescription(pluralStringResource(R.plurals.backup_archived_inventory, archived, number(archived)))
                        }
                        val selectedTrash = inventory.items.count { item -> item.isDeleted && active.any { it.selection.includes(item) } }
                        if (selectedTrash > 0) {
                            BackupDescription(stringResource(R.string.backup_includes_trash, backupItems(selectedTrash)))
                        }
                        val selectedDrafts = inventory.items.count { item -> item.id in inventory.draftIds && active.any { it.selection.drafts && it.selection.includes(item) } }
                        if (selectedDrafts > 0) {
                            BackupDescription(stringResource(R.string.backup_includes_drafts, backupItems(selectedDrafts)))
                        }
                    }

                    if (progress.message.isNotBlank()) {
                        BackupMessage(progress.message, backupNotice(progress))
                    }
                    if (localMessage.isNotBlank()) BackupDescription(localMessage)

                    if (attention > 0) {
                        TextButton(actions.report, Modifier.fillMaxWidth(), enabled = !progress.running) {
                            Text(stringResource(com.hanan_bhatti.cobalt.R.string.backup_attention_action, backupItems(attention)), color = MaterialTheme.colorScheme.error)
                        }
                    }

                    val buttonText = if (config.repositoryId.isEmpty()) stringResource(R.string.backup_control_set_up_backup)
                        else if (progress.error || attention > 0) stringResource(R.string.backup_sheet_retry_backup)
                        else stringResource(R.string.backup_control_back_up_now)
                    val canClick = config.repositoryId.isEmpty() || active.isNotEmpty()
                    BackupButton(buttonText, enabled = canClick) {
                        if (config.repositoryId.isEmpty()) actions.setup() else actions.backup()
                    }
                }
                if (notificationHint.isNotBlank()) {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        TextButton(actions.notificationSettings) { Text(notificationAction) }
                        Text(notificationHint, Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        item {
            SettingsGroupLabel(stringResource(R.string.backup_group_location))
            val totalLocationItems = config.destinations.size +
                (if (config.destinations.size == 1) 1 else 0) +
                (if (config.destinations.none { it.kind == "device" }) 1 else 0) +
                (if (config.destinations.none { it.kind != "device" }) 1 else 0)
            var itemIdx = 0
            ExpressiveSettingsGroup {
                config.destinations.forEachIndexed { index, destination ->
                    val kindTitle = if (destination.kind == "device") stringResource(R.string.backup_destination_device) else stringResource(R.string.backup_destination_cloud)
                    val statusText = if (destination.enabled) stringResource(R.string.backup_destination_active) else stringResource(R.string.notification_backup_short_paused)
                    val labelText = destination.label.ifBlank { stringResource(R.string.backup_destination_connected) }
                    val sizeText = if (progress.running && progress.cloudTransfer && destination.kind != "device") {
                        stringResource(R.string.backup_destination_uploaded, android.text.format.Formatter.formatFileSize(context, progress.uploadedBytes))
                    } else if (destination.bytes == 0L && destination.lastBackup == 0L && destination.lastRecovery == 0L) {
                        stringResource(R.string.backup_destination_no_backup)
                    } else android.text.format.Formatter.formatFileSize(context, destination.bytes)
                    val countSizeText = stringResource(R.string.backup_destination_selection_size, backupItems(inventory.selected(destination.selection)), sizeText)
                    ExpressiveSettingsNavigationItem(
                        title = kindTitle,
                        subtitle = stringResource(R.string.backup_destination_summary, labelText, statusText, countSizeText),
                        leadingIcon = { SettingsIconBadge(if (destination.kind == "device") R.drawable.ic_backup_folder else R.drawable.ic_backup_device) },
                        onClick = { actions.destination(index) },
                        enabled = !progress.running,
                        shape = connectedPillShape(itemIdx++, totalLocationItems),
                        compact = true
                    )
                }
                if (config.destinations.size == 1) {
                    ExpressiveSettingsNavigationItem(
                        title = stringResource(R.string.backup_ui_what_to_back_up),
                        subtitle = stringResource(R.string.backup_selection_summary, backupItems(inventory.selected(config.destinations[0].selection))),
                        leadingIcon = { SettingsIconBadge(R.drawable.ic_backup_verified) },
                        onClick = { actions.selection(0) },
                        enabled = !progress.running,
                        shape = connectedPillShape(itemIdx++, totalLocationItems),
                        compact = true
                    )
                }
                if (config.destinations.none { it.kind == "device" }) {
                    ExpressiveSettingsActionItem(
                        title = stringResource(R.string.backup_ui_choose_device_folder),
                        actionLabel = stringResource(R.string.settings_action_choose),
                        subtitle = stringResource(R.string.backup_ui_keep_a_copy_here_or_on_an_external_drive),
                        leadingIcon = { SettingsIconBadge(R.drawable.ic_backup_folder) },
                        onClick = actions.device,
                        enabled = config.repositoryId.isNotEmpty() && !progress.running,
                        shape = connectedPillShape(itemIdx++, totalLocationItems),
                        compact = true
                    )
                }
                if (config.destinations.none { it.kind != "device" }) {
                    ExpressiveSettingsNavigationItem(
                        title = stringResource(R.string.backup_ui_connect_cloud_storage),
                        subtitle = stringResource(R.string.backup_ui_use_nextcloud_or_an_https_webdav_folder),
                        leadingIcon = { SettingsIconBadge(R.drawable.ic_backup_device) },
                        onClick = actions.cloud,
                        enabled = config.repositoryId.isNotEmpty() && !progress.running,
                        shape = connectedPillShape(itemIdx++, totalLocationItems),
                        compact = true
                    )
                }
            }
        }
        if (config.repositoryId.isNotEmpty()) item {
            SettingsGroupLabel(stringResource(R.string.backup_group_options))
            ExpressiveSettingsGroup {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = connectedPillShape(0, 2),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        ExpressiveSettingsSwitchItem(
                            title = stringResource(R.string.backup_ui_automatic_backups),
                            subtitle = stringResource(R.string.backup_ui_copy_recent_changes_early_and_complete_copies_on_schedule),
                            checked = config.automatic,
                            onCheckedChange = actions.automatic,
                            enabled = !progress.running,
                            shape = RoundedCornerShape(0.dp),
                            compact = true
                        )
                        BackupFrequencyPills(
                            hours = config.intervalHours,
                            enabled = config.automatic && !progress.running,
                            change = actions.interval
                        )
                    }
                }
                ExpressiveSettingsNavigationItem(
                    title = stringResource(R.string.backup_ui_advanced_settings),
                    subtitle = stringResource(R.string.backup_ui_battery_cloud_connections_and_backup_checks),
                    leadingIcon = { SettingsIconBadge(R.drawable.ic_custom_settings) },
                    onClick = actions.advanced,
                    enabled = !progress.running,
                    shape = connectedPillShape(1, 2),
                    compact = true
                )
            }
        }
        item {
            SettingsGroupLabel(stringResource(R.string.backup_group_restore))
            ExpressiveSettingsGroup {
                ExpressiveSettingsActionItem(
                    title = stringResource(R.string.backup_ui_restore_from_a_folder),
                    actionLabel = stringResource(R.string.settings_action_choose),
                    subtitle = stringResource(R.string.backup_ui_open_a_cobalt_backup_on_this_device),
                    leadingIcon = { SettingsIconBadge(R.drawable.ic_backup_restore) },
                    onClick = actions.restoreDevice,
                    enabled = !progress.running,
                    shape = connectedPillShape(0, 2),
                    compact = true
                )
                ExpressiveSettingsNavigationItem(
                    title = stringResource(R.string.backup_ui_restore_from_cloud),
                    subtitle = stringResource(R.string.backup_ui_connect_nextcloud_or_webdav),
                    leadingIcon = { SettingsIconBadge(R.drawable.ic_backup_device) },
                    onClick = actions.restoreCloud,
                    enabled = !progress.running,
                    shape = connectedPillShape(1, 2),
                    compact = true
                )
            }
        }
        item {
            ExpressiveSettingsNavigationItem(
                title = stringResource(R.string.backup_ui_how_backup_restore_works),
                subtitle = stringResource(R.string.backup_ui_counts_recovery_keys_and_safe_retries),
                leadingIcon = { SettingsIconBadge(R.drawable.ic_custom_info) },
                onClick = actions.help,
                shape = RoundedCornerShape(24.dp),
                compact = true
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BackupStatusPills(inventory: BackupInventory, selected: Int, pending: Int) {
    val loading = stringResource(R.string.backup_inventory_loading)
    val libraryLabel = stringResource(R.string.backup_inventory_library)
    val libraryDescription = stringResource(R.string.backup_inventory_metric, libraryLabel, if (inventory.ready) number(inventory.libraryCount) else loading)
    val selectedLabel = stringResource(R.string.backup_inventory_selected)
    val selectedDescription = stringResource(R.string.backup_inventory_metric, selectedLabel, if (inventory.ready) number(selected) else loading)
    val waitingLabel = stringResource(R.string.backup_inventory_waiting)
    val waitingDescription = stringResource(R.string.backup_inventory_metric, waitingLabel, if (inventory.ready) number(pending) else loading)
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        BackupMetricPill(
            label = libraryLabel,
            count = inventory.libraryCount,
            ready = inventory.ready,
            modifier = Modifier.semantics(mergeDescendants = true) {
                contentDescription = libraryDescription
            }
        )
        BackupMetricPill(
            label = selectedLabel,
            count = selected,
            ready = inventory.ready,
            modifier = Modifier.semantics(mergeDescendants = true) {
                contentDescription = selectedDescription
            }
        )
        BackupMetricPill(
            label = waitingLabel,
            count = pending,
            ready = inventory.ready,
            isAccent = pending > 0,
            modifier = Modifier.semantics(mergeDescendants = true) {
                contentDescription = waitingDescription
            }
        )
    }
}

@Composable
private fun BackupMetricPill(
    label: String,
    count: Int,
    ready: Boolean,
    modifier: Modifier = Modifier,
    isAccent: Boolean = false
) {
    Surface(
        shape = CircleShape,
        color = if (isAccent) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = if (ready) number(count) else "…",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = if (isAccent) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (isAccent) MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable internal fun BackupFrequencyPills(hours: Int, enabled: Boolean = true, change: (Int) -> Unit) {
    val scroll = rememberScrollState()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalFadingEdges(scroll, fadeWidth = 24.dp)
            .horizontalScroll(scroll)
            .selectableGroup()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        listOf(24 to stringResource(R.string.backup_control_daily), 168 to stringResource(R.string.backup_control_weekly), 48 to stringResource(R.string.backup_control_every_2_days), 12 to stringResource(R.string.backup_control_every_12_hours), 6 to stringResource(R.string.backup_control_every_6_hours)).forEach { (value, label) ->
            FilterChip(
                selected = hours == value,
                onClick = { change(value) },
                label = { Text(label, Modifier.widthIn(min = 80.dp), textAlign = TextAlign.Center, maxLines = 1, softWrap = false) },
                enabled = enabled,
                shape = CircleShape,
                border = null,
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.heightIn(min = 48.dp).semantics { role = Role.RadioButton }
            )
        }
    }
}

@Composable internal fun BackupChoicePanel(
    value: BackupSelection,
    folders: List<String>,
    inventory: BackupInventory,
    folderMap: Map<String, CustomFolderEntity> = emptyMap(),
    change: (BackupSelection) -> Unit,
    restoring: Boolean = false,
    header: @Composable () -> Unit = {},
    footer: @Composable () -> Unit = {}
) {
    var section by remember { mutableStateOf("Content") }
    Column(Modifier.fillMaxWidth().fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = if (inventory.ready) stringResource(R.string.backup_selection_summary, backupItems(inventory.selected(value))) else stringResource(R.string.backup_loading_library),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                BackupDescription(
                    if (inventory.ready) {
                        val library = stringResource(
                            if (restoring) R.string.backup_inventory_in_backup else R.string.backup_inventory_in_library,
                            backupItems(inventory.libraryCount)
                        )
                        if (inventory.draftCount > 0) {
                            val drafts = pluralStringResource(R.plurals.backup_inventory_drafts, inventory.draftCount, number(inventory.draftCount))
                            stringResource(R.string.backup_inventory_summary_with_drafts, library, number(inventory.trashCount), drafts)
                        } else {
                            stringResource(R.string.backup_inventory_summary, library, number(inventory.trashCount))
                        }
                    } else stringResource(R.string.backup_inventory_loading)
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                "Content" to R.string.backup_section_content,
                "Folders" to R.string.backup_section_folders,
                "Extras" to R.string.backup_section_extras,
                "Preferences" to R.string.backup_section_preferences
            ).forEach { (key, label) ->
                FilterChip(
                    selected = section == key,
                    onClick = { section = key },
                    label = { Text(stringResource(label)) },
                    shape = CircleShape
                )
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            header()
            BackupSelectionControls(value, folders, inventory, section, restoring, folderMap, change)
        }
        footer()
    }
}

@Composable internal fun BackupSelectionControls(
    value: BackupSelection,
    folders: List<String>,
    inventory: BackupInventory = BackupInventory(),
    section: String? = null,
    restoring: Boolean = false,
    folderMap: Map<String, CustomFolderEntity> = emptyMap(),
    change: (BackupSelection) -> Unit
) {
    val countLocation = if (restoring) R.string.backup_inventory_in_backup else R.string.backup_inventory_in_library
    if (section == null || section == "Content") {
        if (section == null) Text(stringResource(R.string.backup_settings_screen_saved_content), style = MaterialTheme.typography.titleMedium)
        BackupDescription(stringResource(R.string.backup_sheet_choose_the_types_of_saved_items_to_include))
        ExpressiveSettingsGroup {
            SavedItemType.entries.forEachIndexed { index, type ->
                val icon = when (type) {
                    SavedItemType.TEXT -> R.drawable.ic_custom_text
                    SavedItemType.CODE -> R.drawable.ic_custom_code
                    SavedItemType.IMAGE -> R.drawable.ic_custom_image
                    SavedItemType.VIDEO -> R.drawable.ic_custom_video
                    SavedItemType.AUDIO -> R.drawable.ic_custom_voice
                    SavedItemType.MEDIA -> R.drawable.ic_custom_movie
                    SavedItemType.LINK -> R.drawable.ic_custom_link
                }
                val label = stringResource(backupTypeLabelResource(type))
                val countText = if (inventory.ready) stringResource(countLocation, backupItems(inventory.typeCount(type))) else null
                BackupSelectableRow(
                    title = label,
                    description = countText,
                    checked = type.name in value.types,
                    leadingIcon = { SettingsIconBadge(icon) },
                    shape = connectedPillShape(index, SavedItemType.entries.size),
                    onChange = { checked ->
                        change(value.copy(types = if (checked) value.types + type.name else value.types - type.name))
                    }
                )
            }
        }
    }
    if (section == null || section == "Folders") {
        if (section == null) Text(stringResource(R.string.backup_settings_screen_folders), style = MaterialTheme.typography.titleMedium)
        var search by remember { mutableStateOf("") }
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text(stringResource(R.string.backup_settings_screen_find_a_folder)) },
            leadingIcon = { Icon(painterResource(R.drawable.ic_custom_search), null, Modifier.size(20.dp)) },
            trailingIcon = if (search.isNotEmpty()) {
                { IconButton(onClick = { search = "" }) { Icon(painterResource(R.drawable.ic_custom_close), stringResource(R.string.backup_control_clear_search), Modifier.size(18.dp)) } }
            } else null,
            singleLine = true,
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(value.allFolders, { change(value.copy(allFolders = true)) }, label = { Text(stringResource(R.string.backup_settings_screen_all_folders)) }, shape = CircleShape)
            FilterChip(!value.allFolders, { change(value.copy(allFolders = false)) }, label = { Text(stringResource(R.string.backup_settings_screen_choose_folders)) }, shape = CircleShape)
        }
        BackupDescription(if (value.allFolders) stringResource(R.string.backup_control_includes_new_folders_too_uncheck_any_folder_you_want_to_leave_out)
            else stringResource(R.string.backup_control_include_the_folders_you_want_exclude_always_wins_when_an_item_belongs_to_several_folders))

        ExpressiveSettingsGroup {
            BackupSelectableRow(
                title = stringResource(R.string.backup_ui_items_without_a_folder),
                description = if (inventory.ready) backupItems(inventory.unfiledCount) else null,
                checked = value.unfiled,
                leadingIcon = { SettingsIconBadge(R.drawable.ic_custom_folder) },
                shape = RoundedCornerShape(24.dp),
                onChange = { change(value.copy(unfiled = it)) }
            )
        }

        val matchingFolders = folders.distinct().sorted().filter { it.contains(search, ignoreCase = true) }
        if (matchingFolders.isNotEmpty()) {
            if (value.allFolders) {
                ExpressiveSettingsGroup {
                    matchingFolders.forEachIndexed { index, folder ->
                        val entity = folderMap[folder]
                        val folderColor = parseHexColor(entity?.colorHex)
                        val iconRes = getFolderIconRes(entity?.iconName)
                        BackupSelectableRow(
                            title = folder,
                            description = if (inventory.ready) backupItems(inventory.folderCount(folder)) else null,
                            checked = folder !in value.excludedFolders,
                            leadingIcon = {
                                Box(
                                    modifier = Modifier.size(40.dp).background(folderColor.copy(alpha = 0.15f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(painterResource(iconRes), null, tint = folderColor, modifier = Modifier.size(22.dp))
                                }
                            },
                            shape = connectedPillShape(index, matchingFolders.size),
                            onChange = { checked ->
                                change(value.copy(excludedFolders = if (checked) value.excludedFolders - folder else value.excludedFolders + folder))
                            }
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    matchingFolders.forEach { folder ->
                        val entity = folderMap[folder]
                        val folderColor = parseHexColor(entity?.colorHex)
                        val iconRes = getFolderIconRes(entity?.iconName)
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics { contentDescription = folder }
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier.size(36.dp).background(folderColor.copy(alpha = 0.15f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(painterResource(iconRes), null, tint = folderColor, modifier = Modifier.size(20.dp))
                                    }
                                    Column(Modifier.weight(1f)) {
                                        Text(folder, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        if (inventory.ready) {
                                            BackupDescription(backupItems(inventory.folderCount(folder)))
                                        }
                                    }
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilterChip(
                                        selected = folder in value.folders && folder !in value.excludedFolders,
                                        onClick = { change(value.copy(folders = value.folders + folder, excludedFolders = value.excludedFolders - folder)) },
                                        label = { Text(stringResource(R.string.backup_settings_screen_include)) },
                                        shape = CircleShape
                                    )
                                    FilterChip(
                                        selected = folder in value.excludedFolders,
                                        onClick = { change(value.copy(folders = value.folders - folder, excludedFolders = value.excludedFolders + folder)) },
                                        label = { Text(stringResource(R.string.backup_settings_screen_exclude)) },
                                        shape = CircleShape
                                    )
                                    FilterChip(
                                        selected = folder !in value.folders && folder !in value.excludedFolders,
                                        onClick = { change(value.copy(folders = value.folders - folder, excludedFolders = value.excludedFolders - folder)) },
                                        label = { Text(stringResource(R.string.backup_settings_screen_follow_other_folders)) },
                                        shape = CircleShape
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (section == null || section == "Extras") {
        if (section == null) Text(stringResource(R.string.backup_settings_screen_also_include), style = MaterialTheme.typography.titleMedium)
        val extrasList = listOf(
            Triple(R.string.backup_extra_attachments, stringResource(R.string.backup_extra_attachments_help), R.drawable.ic_custom_image),
            Triple(R.string.backup_extra_archived, if (inventory.ready) stringResource(countLocation, backupItems(inventory.items.count { !it.isDeleted && it.id !in inventory.draftIds && it.isArchived })) else stringResource(R.string.backup_extra_archived), R.drawable.ic_custom_archive),
            Triple(R.string.backup_extra_history, stringResource(R.string.backup_extra_history_help), R.drawable.ic_custom_history),
            Triple(R.string.backup_extra_drafts, if (inventory.ready) stringResource(R.string.backup_extra_drafts_count, backupItems(inventory.draftCount)) else stringResource(R.string.backup_extra_drafts_help), R.drawable.ic_custom_text),
            Triple(R.string.trash_title, if (inventory.ready) stringResource(R.string.backup_extra_trash_count, backupItems(inventory.trashCount)) else stringResource(R.string.backup_extra_trash_help), R.drawable.ic_custom_delete)
        )
        ExpressiveSettingsGroup {
            extrasList.forEachIndexed { index, (title, desc, icon) ->
                val checked = when (title) {
                    R.string.backup_extra_attachments -> value.attachments
                    R.string.backup_extra_archived -> value.archived
                    R.string.backup_extra_history -> value.history
                    R.string.backup_extra_drafts -> value.drafts
                    R.string.trash_title -> value.trash
                    else -> false
                }
                BackupToggleRow(
                    title = stringResource(title),
                    description = desc,
                    checked = checked,
                    leadingIcon = { SettingsIconBadge(icon) },
                    shape = connectedPillShape(index, extrasList.size),
                    onChange = { isChecked ->
                        change(when (title) {
                            R.string.backup_extra_attachments -> value.copy(attachments = isChecked)
                            R.string.backup_extra_archived -> value.copy(archived = isChecked)
                            R.string.backup_extra_history -> value.copy(history = isChecked)
                            R.string.backup_extra_drafts -> value.copy(drafts = isChecked)
                            R.string.trash_title -> value.copy(trash = isChecked)
                            else -> value
                        })
                    }
                )
            }
        }
    }
    if (section == null || section == "Preferences") {
        if (section == null) Text(stringResource(R.string.backup_settings_screen_app_preferences), style = MaterialTheme.typography.titleMedium)
        BackupDescription(stringResource(R.string.backup_sheet_include_your_preferences_sign_in_details_keys_permissio))
        val prefInfo = listOf(
            "Appearance" to Triple(R.string.backup_preference_appearance, R.drawable.ic_settings_theme, R.string.backup_preference_appearance_description),
            "Text and reading" to Triple(R.string.backup_preference_text_and_reading, R.drawable.ic_settings_font, R.string.backup_preference_text_and_reading_description),
            "Folders and layout" to Triple(R.string.backup_preference_folders_and_layout, R.drawable.ic_custom_folder, R.string.backup_preference_folders_and_layout_description),
            "Reminders" to Triple(R.string.backup_preference_reminders, R.drawable.ic_custom_reminder, R.string.backup_preference_reminders_description),
            "Side dock" to Triple(R.string.backup_preference_side_dock, R.drawable.ic_custom_sidedock, R.string.backup_preference_side_dock_description),
            "Screening" to Triple(R.string.backup_preference_screening, R.drawable.ic_custom_movie, R.string.backup_preference_screening_description)
        )
        ExpressiveSettingsGroup {
            prefInfo.forEachIndexed { index, (group, copy) ->
                val (label, icon, description) = copy
                BackupSelectableRow(
                    title = stringResource(label),
                    description = stringResource(description),
                    checked = group in value.settings,
                    leadingIcon = { SettingsIconBadge(icon) },
                    shape = connectedPillShape(index, prefInfo.size),
                    onChange = { checked ->
                        change(value.copy(settings = if (checked) value.settings + group else value.settings - group))
                    }
                )
            }
        }
    }
}

@Composable
internal fun BackupAdvancedSettingsPage(
    config: BackupConfig,
    progress: BackupProgress,
    service: BackupService,
    onBack: () -> Unit,
    onUnlockAutomatic: () -> Unit
) {
    SettingsPageScaffold(
        title = stringResource(R.string.backup_ui_advanced_settings),
        subtitle = stringResource(R.string.backup_ui_battery_cloud_connections_and_backup_checks),
        onBack = onBack
    ) {
        item {
            SettingsGroupLabel(stringResource(R.string.backup_group_battery))
            ExpressiveSettingsGroup {
                ExpressiveSettingsSwitchItem(
                    title = stringResource(R.string.backup_ui_only_while_charging),
                    subtitle = stringResource(R.string.backup_ui_otherwise_complete_backups_can_run_with_enough_battery),
                    checked = config.chargingOnly,
                    onCheckedChange = { service.update(config.copy(chargingOnly = it)) },
                    enabled = !progress.running,
                    shape = connectedPillShape(0, if (config.chargingOnly) 1 else 2),
                    compact = true
                )
                if (!config.chargingOnly) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = connectedPillShape(1, 2),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            var battery by remember(config.minimumBattery) { mutableFloatStateOf(config.minimumBattery.toFloat()) }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(stringResource(R.string.backup_settings_screen_minimum_battery), style = MaterialTheme.typography.titleMedium)
                                Text(stringResource(R.string.notification_backup_percent, battery.toInt()), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                            }
                            val minimumBatteryDescription = stringResource(R.string.a11y_minimum_battery)
                            val batterySliderState = rememberSliderState(
                                value = battery,
                                steps = 14,
                                trackRange = 15f..90f
                            )
                            LaunchedEffect(battery) {
                                if (batterySliderState.value != battery) {
                                    batterySliderState.value = battery
                                }
                            }
                            Slider(
                                state = batterySliderState,
                                onValueChange = {
                                    batterySliderState.value = it
                                    battery = it
                                },
                                onValueChangeFinished = { service.update(config.copy(minimumBattery = battery.toInt())) },
                                enabled = !progress.running,
                                modifier = Modifier.semantics { contentDescription = minimumBatteryDescription }
                            )
                        }
                    }
                }
            }
            if (service.waitingReason().isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                BackupDescription(service.waitingReason())
            }
        }

        item {
            SettingsGroupLabel(stringResource(R.string.backup_group_cloud))
            ExpressiveSettingsGroup {
                ExpressiveSettingsSwitchItem(
                    title = stringResource(R.string.backup_ui_allow_backup_on_mobile_data),
                    subtitle = stringResource(R.string.backup_ui_upload_cloud_copies_over_mobile_data_when_wi_fi_is_unavail),
                    checked = !config.wifiOnly,
                    onCheckedChange = { service.update(config.copy(wifiOnly = !it)) },
                    enabled = !progress.running,
                    shape = RoundedCornerShape(24.dp),
                    compact = true
                )
            }
        }

        item {
            SettingsGroupLabel(stringResource(R.string.backup_group_checks))
            ExpressiveSettingsGroup {
                ExpressiveSettingsActionItem(
                    title = stringResource(R.string.backup_ui_check_backup),
                    actionLabel = stringResource(R.string.settings_action_check),
                    subtitle = stringResource(R.string.backup_ui_read_saved_content_and_verify_its_files),
                    leadingIcon = { SettingsIconBadge(R.drawable.ic_storage_database_optimize) },
                    onClick = { service.check() },
                    enabled = !progress.running && config.destinations.any { it.enabled },
                    shape = connectedPillShape(0, 2),
                    compact = true
                )
                ExpressiveSettingsNavigationItem(
                    title = stringResource(R.string.backup_ui_unlock_automatic_backup),
                    subtitle = stringResource(R.string.backup_ui_restore_remembered_access_with_your_password_or_key),
                    leadingIcon = { SettingsIconBadge(R.drawable.ic_backup_key) },
                    onClick = onUnlockAutomatic,
                    enabled = !progress.running,
                    shape = connectedPillShape(1, 2),
                    compact = true
                )
            }
        }
    }
}

@Composable
private fun BackupSelectableRow(
    title: String,
    description: String?,
    checked: Boolean,
    leadingIcon: @Composable () -> Unit,
    shape: Shape = RoundedCornerShape(24.dp),
    onChange: (Boolean) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = shape,
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(checked, role = Role.Checkbox, onValueChange = onChange)
            .semantics { contentDescription = title }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            leadingIcon()
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
                if (description != null) {
                    Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Checkbox(checked = checked, onCheckedChange = null)
        }
    }
}

@Composable
private fun BackupToggleRow(
    title: String,
    description: String?,
    checked: Boolean,
    leadingIcon: (@Composable () -> Unit)? = null,
    shape: Shape = RoundedCornerShape(24.dp),
    enabled: Boolean = true,
    onChange: (Boolean) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = shape,
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = onChange)
            .semantics { contentDescription = title }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (leadingIcon != null) leadingIcon()
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
                if (description != null) {
                    Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Switch(checked = checked, onCheckedChange = null, enabled = enabled)
        }
    }
}

@Composable private fun BackupCloudSheet(service: BackupService, restore: Boolean, busy: Boolean, onDismiss: () -> Unit) {
    BackupSheet(if (restore) stringResource(R.string.backup_control_open_cloud_backup) else stringResource(R.string.backup_control_connect_cloud_storage), stringResource(R.string.backup_control_choose_how_to_connect_your_own_storage), onDismiss) {
        var webdav by remember { mutableStateOf(false) }
        var server by remember { mutableStateOf("") }
        var user by remember { mutableStateOf("") }
        var password by remember { mutableStateOf("") }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(!webdav, { webdav = false }, label = { Text(stringResource(R.string.backup_settings_screen_nextcloud)) }, shape = CircleShape)
            FilterChip(webdav, { webdav = true }, label = { Text(stringResource(R.string.backup_settings_screen_webdav)) }, shape = CircleShape)
        }
        OutlinedTextField(server, { server = it }, label = { Text(if (webdav) stringResource(R.string.backup_control_https_backup_folder) else stringResource(R.string.backup_control_nextcloud_server)) },
            singleLine = true, shape = RoundedCornerShape(20.dp), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri), modifier = Modifier.fillMaxWidth())
        if (webdav) {
            OutlinedTextField(user, { user = it }, label = { Text(stringResource(R.string.backup_settings_screen_username)) }, singleLine = true, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth())
            BackupPasswordField(password, { password = it }, stringResource(R.string.backup_control_app_password))
            BackupDescription(if (restore) stringResource(R.string.backup_control_enter_the_folder_containing_your_cobalt_backup) else stringResource(R.string.backup_control_use_a_dedicated_empty_folder_for_your_new_backup))
        } else BackupDescription(stringResource(R.string.backup_sheet_sign_in_in_your_browser_cobalt_uses_a_separate_app_pass))
        BackupButton(if (restore) stringResource(R.string.backup_control_open_cloud_backup) else stringResource(R.string.backup_control_connect_cloud), !busy && server.startsWith("https://") && (!webdav || user.isNotBlank() && password.isNotBlank())) {
            if (webdav) { if (restore) service.requestCloudRestore(server, user, password) else service.cloudFolder(server, user, password) }
            else service.connectNextcloud(server, restore)
            onDismiss()
        }
    }
}
@Composable private fun BackupUnlockSheet(title: String, progress: BackupProgress, dismiss: () -> Unit, unlock: (String, Boolean) -> Unit) {
    BackupSheet(title, stringResource(R.string.backup_control_use_your_backup_password_or_full_recovery_key), dismiss) {
        var secret by remember { mutableStateOf("") }; var key by remember { mutableStateOf(false) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(!key, { key = false; secret = "" }, label = { Text(stringResource(R.string.backup_settings_screen_password)) }, shape = CircleShape)
            FilterChip(key, { key = true; secret = "" }, label = { Text(stringResource(R.string.backup_settings_screen_recovery_key)) }, shape = CircleShape)
        }
        BackupPasswordField(secret, { secret = it }, if (key) stringResource(R.string.backup_control_64_character_recovery_key) else stringResource(R.string.backup_password_label))
        if (progress.error) BackupError(progress.message)
        BackupButton(stringResource(R.string.backup_unlock_title), !progress.running && secret.isNotBlank()) { unlock(secret, key) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun BackupSheet(title: String, description: String, onDismiss: () -> Unit, scroll: Boolean = true,
    content: @Composable ColumnScope.() -> Unit) {
    val density = LocalDensity.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
        ),
        containerColor = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        // Dialog roots supply their own density. Preserve the caller's text scale, including app previews.
        CompositionLocalProvider(LocalDensity provides density) {
        Column(Modifier.fillMaxWidth().heightIn(max = LocalConfiguration.current.screenHeightDp.dp * 0.94f)
            .padding(horizontal = 20.dp).imePadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f).semantics { heading() })
                IconButton(onDismiss) { Icon(painterResource(R.drawable.ic_custom_close), stringResource(R.string.common_close), Modifier.size(24.dp)) }
            }
            BackupDescription(description)
            Spacer(Modifier.height(16.dp))
            Column(Modifier.weight(1f, fill = !scroll).fillMaxWidth().then(if (scroll) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                .padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp), content = content)
        }
        }
    }
}
@Composable internal fun BackupCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp), content = content)
    }
}
@Composable private fun BackupNavigationRow(title: String, description: String, icon: Int, enabled: Boolean = true, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable(enabled = enabled, role = Role.Button, onClick = onClick)
        .padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        SettingsIconBadge(icon)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(painterResource(R.drawable.ic_custom_chevron_right), null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
@Composable private fun BackupDetail(title: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        BackupDescription(value)
    }
}
@Composable private fun BackupDescription(text: String) { Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
@Composable private fun BackupError(text: String) { Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
@Composable private fun BackupMessage(text: String, notice: BackupNotice) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val color = when (notice) {
        BackupNotice.Error -> MaterialTheme.colorScheme.error
        BackupNotice.Warning -> if (dark) com.hanan_bhatti.cobalt.ui.theme.OnWarningContainerDark else com.hanan_bhatti.cobalt.ui.theme.OnWarningContainerLight
        BackupNotice.Success -> if (dark) com.hanan_bhatti.cobalt.ui.theme.OnSuccessContainerDark else com.hanan_bhatti.cobalt.ui.theme.SuccessBorderGreen
        BackupNotice.Neutral -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Text(text, style = MaterialTheme.typography.bodyMedium, color = color,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
}
@Composable private fun BackupHelp(title: String, text: String) { Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() }); BackupDescription(text)
} }
@Composable private fun BackupButton(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    Button(onClick, Modifier.fillMaxWidth().heightIn(min = 52.dp), enabled = enabled, shape = CircleShape) { Text(text) }
}
@Composable private fun BackupCheckboxRow(title: String, description: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(checked, role = Role.Checkbox, onValueChange = onChange)
        .semantics { contentDescription = title }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            description?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        Checkbox(checked, onCheckedChange = null)
    }
}
@Composable private fun BackupToggle(title: String, description: String?, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = onChange)
        .semantics { contentDescription = title }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            description?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        Switch(checked, onCheckedChange = null, enabled = enabled)
    }
}
@Composable private fun BackupPasswordField(value: String, change: (String) -> Unit, label: String) {
    var visible by remember { mutableStateOf(false) }
    SecureBackupContent()
    OutlinedTextField(value, change, label = { Text(label) }, singleLine = true, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth(),
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        trailingIcon = { TextButton({ visible = !visible }) { Text(if (visible) stringResource(R.string.backup_control_hide) else stringResource(R.string.backup_control_show)) } })
}
private val backupSecureWindows = java.util.WeakHashMap<android.view.Window, Pair<Int, Boolean>>()
@Composable private fun SecureBackupContent() {
    val context = LocalContext.current
    DisposableEffect(context) {
        val window = generateSequence(context) { (it as? android.content.ContextWrapper)?.baseContext }.filterIsInstance<Activity>().firstOrNull()?.window
        if (window != null) {
            val prior = backupSecureWindows[window]
            backupSecureWindows[window] = ((prior?.first ?: 0) + 1) to (prior?.second ?: (window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0))
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        onDispose {
            if (window != null) backupSecureWindows[window]?.let { prior ->
                if (prior.first == 1) { backupSecureWindows.remove(window); if (!prior.second) window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
                else backupSecureWindows[window] = (prior.first - 1) to prior.second
            }
        }
    }
}
private fun number(value: Int) = NumberFormat.getIntegerInstance().format(value)
@Composable
private fun backupItems(value: Int) = pluralStringResource(R.plurals.backup_item_count, value, number(value))
@Composable
private fun backupDate(value: Long) = if (value == 0L) stringResource(R.string.backup_control_not_yet) else DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(value))
@Composable
private fun backupPointLabel(point: BackupCheckpoint) = stringResource(
    when {
        point.kind == "recovery" -> R.string.backup_point_recovery
        point.complete -> R.string.backup_point_complete
        else -> R.string.backup_point_incomplete
    }
)
@androidx.annotation.StringRes
private fun backupTypeLabelResource(type: SavedItemType): Int = when (type) {
    SavedItemType.TEXT -> R.string.backup_type_notes
    SavedItemType.CODE -> R.string.backup_type_code_notes
    SavedItemType.MEDIA -> R.string.backup_preference_screening
    else -> type.labelResource
}

/** Stage counts are independent of item counts, so N/N never implies publication is finished. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BackupLiveTransferProgress(progress: BackupProgress, itemSummary: String) {
    val context = LocalContext.current
    val clock by produceState(android.os.SystemClock.elapsedRealtime(), progress.running) {
        while (progress.running) {
            value = android.os.SystemClock.elapsedRealtime()
            kotlinx.coroutines.delay(1000)
        }
    }
    val now = maxOf(clock, android.os.SystemClock.elapsedRealtime())
    val rate = backupRate(progress, clock, now)
    val copyingItems = progress.phase == "Copying items" || progress.phase == "Backing up items"
    val done = if (copyingItems) progress.processed else progress.phaseProcessed
    val total = if (copyingItems) progress.total else progress.phaseTotal
    val stageEta = backupStageEstimate(progress, now)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
            Text(itemSummary, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (progress.cloudTransfer && progress.running) {
                Text(stringResource(R.string.notification_backup_speed, android.text.format.Formatter.formatFileSize(context, rate)),
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (progress.total > 0 || progress.totalBytes > 0 || progress.resumeFloor > 0 || progress.paused) LinearWavyProgressIndicator(
            progress = { backupFraction(progress) }, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp))
        else LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp))
        if (progress.totalBytes > 0 || stageEta != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (progress.totalBytes > 0) {
                    Text(
                        stringResource(
                            R.string.backup_processed_bytes,
                            android.text.format.Formatter.formatFileSize(context, progress.processedBytes),
                            android.text.format.Formatter.formatFileSize(context, progress.totalBytes)
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Spacer(Modifier.width(1.dp))
                }
                if (stageEta != null) {
                    Text(
                        stringResource(R.string.backup_stage_eta, backupDuration(context, stageEta)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        val isGenericPhase = copyingItems || progress.phase.isBlank() || progress.phase == "Preparing backup" || progress.phase == "Preparing restore"
        if (!isGenericPhase) {
            val phaseLabel = com.hanan_bhatti.cobalt.backup.backupPhaseLabel(context, progress.phase)
            Text(
                if (total > 0 && done > 0) {
                    stringResource(R.string.backup_phase_count, phaseLabel, number(done), number(total))
                } else phaseLabel,
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
