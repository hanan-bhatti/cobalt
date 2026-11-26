package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.notes.*
import com.example.ui.components.*
import kotlinx.coroutines.*

/** One storage hub with focused actions; the existing settings shell owns theme and predictive back. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NoteStorageManagementScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val manager = remember(context) { NoteStorageManager(context) }
    val trash = remember(context) { TrashManager(context) }
    val scope = rememberCoroutineScope()
    val navigation = rememberNavController()
    val entry by navigation.currentBackStackEntryAsState()
    val report by manager.overview.collectAsState()
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var confirmation by remember { mutableStateOf<String?>(null) }
    var reviewed by remember { mutableLongStateOf(0) }
    var reviewedFiles by remember { mutableStateOf<List<NoteStorageFile>>(emptyList()) }
    var disposableReview by remember { mutableStateOf<NoteStorageManager.DisposableReview?>(null) }

    fun perform(action: suspend () -> String) {
        if (busy) return
        busy = true
        scope.launch {
            try { message = action(); manager.scan() }
            catch (cancel: CancellationException) { throw cancel }
            catch (_: Exception) { message = context.getString(R.string.storage_action_failed) }
            finally { busy = false }
        }
    }

    fun refresh() = perform { context.getString(R.string.storage_sizes_updated) }

    LaunchedEffect(entry?.destination?.route) {
        if (entry?.destination?.route in setOf("storage", "history", "maintenance")) {
            try { manager.loadOverview(); manager.scan() }
            catch (cancel: CancellationException) { throw cancel }
            catch (_: Exception) { message = context.getString(R.string.storage_load_failed) }
        }
    }

    fun open(route: String) { navigation.navigate(route) { launchSingleTop = true } }

    NoteStorageNavHost(navigation, "storage") {
        composable("storage") {
            NoteStorageRoute(navigation, this) {
                NoteSettingsPage(
                    title = stringResource(R.string.settings_storage),
                    subtitle = stringResource(R.string.storage_space_used_on_this_device),
                    onBack = onBack,
                    onRefresh = ::refresh,
                    isRefreshing = busy
                ) {
                    item { StorageUsageCard(report) }
                    item {
                        BoxWithConstraints(Modifier.fillMaxWidth()) {
                            val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceAtLeast(1f)
                            val stack = maxWidth < 320.dp * fontScale
                            val cards: @Composable (Modifier) -> Unit = { cardModifier ->
                                StorageQuickAccess(
                                    title = stringResource(R.string.trash_title), detail = report?.let { pluralStringResource(R.plurals.storage_trash_usage, it.trashCount, it.trashCount, formatNoteSize(context, it.trash)) } ?: stringResource(R.string.trash_items),
                                    icon = R.drawable.ic_custom_delete, onClick = { open("trash") },
                                    modifier = cardModifier, accent = MaterialTheme.colorScheme.tertiaryContainer,
                                    onAccent = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                StorageQuickAccess(
                                    title = stringResource(R.string.storage_draft_recovery), detail = report?.let { formatNoteSize(context, it.recovery) } ?: stringResource(R.string.storage_unsaved_writing),
                                    icon = R.drawable.ic_custom_history, onClick = { open("drafts") },
                                    modifier = cardModifier, accent = MaterialTheme.colorScheme.secondaryContainer,
                                    onAccent = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            if (stack) Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                cards(Modifier.fillMaxWidth())
                            } else Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                cards(Modifier.weight(1f).fillMaxHeight())
                            }
                        }
                    }
                    item {
                        SettingsGroupLabel(stringResource(R.string.storage_notes_history))
                        ExpressiveSettingsGroup {
                            ExpressiveSettingsNavigationItem(
                                title = stringResource(R.string.storage_saved_notes), onClick = { open("recovery") }, subtitle = stringResource(R.string.storage_browse_saved_notes),
                                leadingIcon = { SettingsIconBadge(R.drawable.ic_custom_text) },
                                shape = connectedPillShape(0, 2), compact = true
                            )
                            ExpressiveSettingsNavigationItem(
                                title = stringResource(R.string.storage_note_history), onClick = { open("history") }, subtitle = stringResource(R.string.storage_review_earlier_versions),
                                trailingBadge = report?.let { formatNoteSize(context, it.older) },
                                leadingIcon = { SettingsIconBadge(R.drawable.ic_custom_history) },
                                shape = connectedPillShape(1, 2), compact = true
                            )
                        }
                    }
                    item {
                        SettingsGroupLabel(stringResource(R.string.storage_free_up_space))
                        ExpressiveSettingsGroup {
                            ExpressiveSettingsNavigationItem(
                                title = stringResource(R.string.storage_cache_database), onClick = { open("maintenance") },
                                subtitle = stringResource(R.string.storage_clear_cache_or_free_database_space),
                                leadingIcon = { SettingsIconBadge(R.drawable.ic_custom_storage) },
                                shape = connectedPillShape(0, 2), compact = true
                            )
                            ExpressiveSettingsNavigationItem(
                                title = stringResource(R.string.storage_unattached_files), onClick = { open("unlinked") },
                                subtitle = stringResource(R.string.storage_files_outside_saved_items),
                                trailingBadge = report?.let { formatNoteSize(context, it.unattached) },
                                leadingIcon = { SettingsIconBadge(R.drawable.ic_storage_unlinked) },
                                shape = connectedPillShape(1, 2), compact = true
                            )
                        }
                    }
                    message?.let { text -> item { StorageMessage(text) } }
                }
            }
        }
        composable("drafts") { NoteStorageRoute(navigation, this) { CaptureDraftRecoveryScreen { navigation.popBackStack() } } }
        composable("trash") {
            NoteStorageRoute(navigation, this) { NoteTrashScreen(trash, onBack = { navigation.popBackStack() }) }
        }
        composable("unlinked") {
            NoteStorageRoute(navigation, this) { NoteUnlinkedFilesScreen(manager, onBack = { navigation.popBackStack() }) }
        }
        composable("history") {
            NoteStorageRoute(navigation, this) {
                NoteSettingsPage(
                    title = stringResource(R.string.storage_saved_history),
                    subtitle = stringResource(R.string.storage_earlier_versions_of_your_notes),
                    onBack = { navigation.popBackStack() },
                    onRefresh = ::refresh,
                    isRefreshing = busy
                ) {
                    item {
                        SettingsGroupLabel(stringResource(R.string.storage_storage_used))
                        StorageActionCard(
                            stringResource(R.string.storage_note_history),
                            report?.let { formatNoteSize(context, it.older) },
                            stringResource(R.string.storage_history_safety),
                            isLoading = report == null && busy
                        )
                    }
                    item {
                        SettingsGroupLabel(stringResource(R.string.storage_keep_versions))
                        ExpressiveSettingsSelectorItem(
                            stringResource(R.string.storage_versions_to_keep),
                            NoteStorageManager.RETENTIONS.associate { it.toString() to if (it < 0) stringResource(R.string.storage_all_versions) else if (it == 0) stringResource(R.string.storage_no_extra_versions) else pluralStringResource(R.plurals.storage_extra_versions, it, it) },
                            report?.copiesToKeep?.toString() ?: "5",
                            onSelectionChanged = { key ->
                                if (!busy) perform { manager.setRetention(key.toInt()); context.getString(R.string.storage_history_preference_updated) }
                            },
                            description = stringResource(R.string.storage_retention_summary), compact = true,
                            sheetContent = { dismiss ->
                                SettingsChoiceSheet(
                                    stringResource(R.string.storage_versions_to_keep), stringResource(R.string.storage_retention_help),
                                    NoteStorageManager.RETENTIONS.map { copies ->
                                        SettingsChoice(copies.toString(), if (copies < 0) stringResource(R.string.storage_all_versions) else if (copies == 0) stringResource(R.string.storage_no_extra_versions) else pluralStringResource(R.plurals.storage_extra_versions, copies, copies))
                                    },
                                    report?.copiesToKeep?.toString() ?: "5",
                                    { key -> if (!busy) perform { manager.setRetention(key.toInt()); context.getString(R.string.storage_history_preference_updated) } },
                                    dismiss)
                            }
                        )
                    }
                    item {
                        SettingsGroupLabel(stringResource(R.string.storage_manage_history))
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            ExpressiveSettingsNavigationItem(
                                stringResource(R.string.storage_browse_versions),
                                onClick = { open("copies") },
                                subtitle = stringResource(R.string.storage_restore_or_export_an_earlier_version), compact = true
                            )
                            val amount = report?.removable ?: 0
                            Button(
                                onClick = {
                                    perform {
                                        reviewedFiles = manager.reviewHistory()
                                        reviewed = reviewedFiles.sumOf { it.bytes }
                                        confirmation = "history"
                                        context.getString(R.string.storage_review_the_versions_selected_for_removal)
                                    }
                                },
                                enabled = !busy && amount > 0,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                            ) {
                                Text(if (amount > 0) stringResource(R.string.storage_review_clean_history_1_s, formatNoteSize(context, amount)) else stringResource(R.string.storage_history_is_clean))
                            }
                        }
                    }
                    message?.let { text -> item { StorageMessage(text) } }
                }
            }
        }
        composable("maintenance") {
            NoteStorageRoute(navigation, this) {
                NoteSettingsPage(
                    title = stringResource(R.string.storage_cache_database),
                    subtitle = stringResource(R.string.storage_free_up_space_on_this_device),
                    onBack = { navigation.popBackStack() },
                    onRefresh = ::refresh,
                    isRefreshing = busy
                ) {
                    item {
                        SettingsGroupLabel(stringResource(R.string.storage_temporary_files))
                        val clearable = report?.clearableCache ?: 0
                        StorageMaintenanceCard(
                            iconRes = R.drawable.ic_custom_sparkle,
                            title = stringResource(R.string.storage_app_cache),
                            amount = report?.let { formatNoteSize(context, it.cache) },
                            description = stringResource(R.string.storage_cache_description),
                            actionButtonText = if (clearable > 0) stringResource(R.string.storage_clear_preview_cache_1_s, formatNoteSize(context, clearable)) else stringResource(R.string.storage_cache_is_clean),
                            onActionClick = {
                                perform {
                                    manager.clearCache()
                                    context.getString(R.string.storage_preview_cache_cleared)
                                }
                            },
                            actionEnabled = !busy && clearable > 0,
                            isLoading = report == null && busy
                        )
                    }
                    item {
                        SettingsGroupLabel(stringResource(R.string.storage_database))
                        val freeDb = report?.freeDatabase ?: 0
                        StorageMaintenanceCard(
                            iconRes = R.drawable.ic_custom_storage,
                            title = stringResource(R.string.storage_app_database),
                            amount = report?.let { formatNoteSize(context, it.database) },
                            description = stringResource(R.string.storage_free_unused_space_notes_and_settings_stay),
                            actionButtonText = if (freeDb > 0) stringResource(R.string.storage_optimize_database_up_to_1_s, formatNoteSize(context, freeDb)) else stringResource(R.string.storage_database_is_optimized),
                            onActionClick = {
                                reviewed = freeDb
                                confirmation = "database"
                            },
                            actionEnabled = !busy && freeDb > 0,
                            isLoading = report == null && busy
                        )
                    }
                    item {
                        SettingsGroupLabel(stringResource(R.string.storage_advanced_cleanup))
                        StorageMaintenanceCard(
                            iconRes = R.drawable.ic_custom_delete,
                            title = stringResource(R.string.storage_history_cache),
                            amount = report?.let {
                                val totalDisposable = it.clearableCache + it.removable
                                formatNoteSize(context, totalDisposable)
                            },
                            description = stringResource(R.string.storage_cleanup_description),
                            actionButtonText = stringResource(R.string.storage_review_cleanup),
                            onActionClick = {
                                perform {
                                    disposableReview = manager.reviewDisposable()
                                    confirmation = "disposable"
                                    context.getString(R.string.storage_review_cleanup)
                                }
                            },
                            actionEnabled = !busy,
                            isDestructive = true,
                            isLoading = report == null && busy
                        )
                    }
                    message?.let { text -> item { StorageMessage(text) } }
                }
            }
        }
        composable("copies") { NoteStorageRoute(navigation, this) { NoteOlderCopiesScreen { navigation.popBackStack() } } }
        composable("recovery") {
            NoteStorageRoute(navigation, this) {
                NoteRecoveryScreen(onExitSafeMode = { navigation.popBackStack() }, safeMode = false, navigationBack = true)
            }
        }
    }

    confirmation?.let { kind ->
        if (kind == "disposable") {
            ClearDisposableStorageBottomSheet(
                bytes = disposableReview?.bytes ?: 0L,
                busy = busy,
                onDismissRequest = {
                    confirmation = null
                    disposableReview = null
                },
                onConfirm = {
                    val review = disposableReview ?: return@ClearDisposableStorageBottomSheet
                    confirmation = null
                    disposableReview = null
                    perform {
                        val removed = manager.clearDisposable(review)
                        context.getString(R.string.storage_cleanup_complete, removed.files)
                    }
                }
            )
        } else {
            ExpressiveAlertDialog(
                onDismissRequest = { confirmation = null },
                title = if (kind == "history") stringResource(R.string.storage_remove_older_versions) else stringResource(R.string.storage_optimize_the_database),
                text = {
                    Text(
                        if (kind == "history") stringResource(R.string.storage_history_confirm_body, formatNoteSize(context, reviewed))
                        else stringResource(R.string.storage_database_confirm_body)
                    )
                },
                confirmButtonText = if (kind == "history") stringResource(R.string.storage_remove_versions) else stringResource(R.string.storage_optimize),
                onConfirm = {
                    confirmation = null
                    perform {
                        if (kind == "history") {
                            val removed = manager.cleanup(reviewed, reviewedEntries = reviewedFiles)
                            context.getString(R.string.storage_removed_1_s_of_history, formatNoteSize(context, removed.bytes))
                        } else {
                            manager.optimizeDatabase()
                            context.getString(R.string.storage_database_optimized)
                        }
                    }
                },
                dismissButtonText = stringResource(R.string.common_cancel),
                onDismiss = { confirmation = null }
            )
        }
    }
}

@Composable
internal fun StorageMessage(text: String) {
    Text(
        text,
        Modifier.padding(horizontal = 12.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
internal fun StorageActionCard(
    title: String,
    amount: String?,
    description: String,
    isLoading: Boolean = false
) {
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Medium)
            if (isLoading || amount == null || amount == "—") {
                SkeletonBox(
                    modifier = Modifier.width(110.dp).height(32.dp),
                    shape = RoundedCornerShape(8.dp)
                )
            } else {
                Text(amount, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            }
            Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun StorageMaintenanceCard(
    iconRes: Int,
    title: String,
    amount: String?,
    description: String,
    actionButtonText: String,
    onActionClick: () -> Unit,
    actionEnabled: Boolean,
    isDestructive: Boolean = false,
    isLoading: Boolean = false
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    color = if (isDestructive) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
                            else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(id = iconRes),
                            contentDescription = null,
                            tint = if (isDestructive) MaterialTheme.colorScheme.error
                                   else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (isLoading || amount == null || amount == "—") {
                        SkeletonBox(
                            modifier = Modifier.width(72.dp).height(20.dp),
                            shape = RoundedCornerShape(6.dp)
                        )
                    } else {
                        Text(
                            text = amount,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (isDestructive) {
                OutlinedButton(
                    onClick = onActionClick,
                    enabled = actionEnabled,
                    border = BorderStroke(
                        width = 1.2.dp,
                        color = if (actionEnabled) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.error.copy(alpha = 0.38f)
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Icon(
                        painter = painterResource(id = iconRes),
                        contentDescription = null,
                        tint = if (actionEnabled) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.error.copy(alpha = 0.38f),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = actionButtonText,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = if (actionEnabled) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.error.copy(alpha = 0.38f)
                    )
                }
            } else {
                Button(
                    onClick = onActionClick,
                    enabled = actionEnabled,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text(
                        text = actionButtonText,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun StorageQuickAccess(title: String, detail: String, icon: Int, onClick: () -> Unit,
    modifier: Modifier, accent: androidx.compose.ui.graphics.Color, onAccent: androidx.compose.ui.graphics.Color) {
    Surface(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(50), color = accent, contentColor = onAccent) {
        val minimumHeight = 96.dp * androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceAtLeast(1f)
        Column(Modifier.fillMaxWidth().heightIn(min = minimumHeight).padding(horizontal = 14.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(painterResource(icon), null, modifier = Modifier.size(20.dp))
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Medium)
            }
            Text(detail, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
}
