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
            catch (_: Exception) { message = "This action could not finish. Your current notes are retained. Refresh and try again." }
            finally { busy = false }
        }
    }

    fun refresh() = perform { "Storage sizes updated" }

    LaunchedEffect(entry?.destination?.route) {
        if (entry?.destination?.route in setOf("storage", "history", "maintenance")) {
            try { manager.loadOverview(); manager.scan() }
            catch (cancel: CancellationException) { throw cancel }
            catch (_: Exception) { message = "Storage details could not be loaded. Try Refresh." }
        }
    }

    fun open(route: String) { navigation.navigate(route) { launchSingleTop = true } }

    NoteStorageNavHost(navigation, "storage") {
        composable("storage") {
            NoteStorageRoute(navigation, this) {
                NoteSettingsPage(
                    title = "Storage",
                    subtitle = "Space used on this device",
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
                                    title = "Trash", detail = report?.let { "${it.trashCount} items · ${formatNoteSize(context, it.trash)}" } ?: "Deleted items",
                                    icon = R.drawable.ic_custom_delete, onClick = { open("trash") },
                                    modifier = cardModifier, accent = MaterialTheme.colorScheme.tertiaryContainer,
                                    onAccent = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                StorageQuickAccess(
                                    title = "Draft recovery", detail = report?.let { formatNoteSize(context, it.recovery) } ?: "Unsaved writing",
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
                        SettingsGroupLabel("Notes & history")
                        ExpressiveSettingsGroup {
                            ExpressiveSettingsNavigationItem(
                                title = "Saved notes", onClick = { open("recovery") }, subtitle = "Browse and inspect stored notes",
                                leadingIcon = { SettingsIconBadge(R.drawable.ic_custom_text) },
                                shape = connectedPillShape(0, 2), compact = true
                            )
                            ExpressiveSettingsNavigationItem(
                                title = "Note history", onClick = { open("history") }, subtitle = "Review earlier versions and edit history",
                                trailingBadge = report?.let { formatNoteSize(context, it.older) },
                                leadingIcon = { SettingsIconBadge(R.drawable.ic_custom_history) },
                                shape = connectedPillShape(1, 2), compact = true
                            )
                        }
                    }
                    item {
                        SettingsGroupLabel("Free up space")
                        ExpressiveSettingsGroup {
                            ExpressiveSettingsNavigationItem(
                                title = "Cache & database", onClick = { open("maintenance") },
                                subtitle = "Clear temporary previews and optimize the database",
                                leadingIcon = { SettingsIconBadge(R.drawable.ic_custom_storage) },
                                shape = connectedPillShape(0, 2), compact = true
                            )
                            ExpressiveSettingsNavigationItem(
                                title = "Unattached files", onClick = { open("unlinked") },
                                subtitle = "Review files not linked to saved items",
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
                    title = "Saved history",
                    subtitle = "Earlier versions of your notes",
                    onBack = { navigation.popBackStack() },
                    onRefresh = ::refresh,
                    isRefreshing = busy
                ) {
                    item {
                        SettingsGroupLabel("Storage used")
                        StorageActionCard(
                            "Note history",
                            report?.let { formatNoteSize(context, it.older) },
                            "Earlier versions of your notes. Current notes stay saved when you clean up history.",
                            isLoading = report == null && busy
                        )
                    }
                    item {
                        SettingsGroupLabel("Keep versions")
                        ExpressiveSettingsSelectorItem(
                            "Versions to keep",
                            NoteStorageManager.RETENTIONS.associate { it.toString() to if (it < 0) "All versions" else if (it == 0) "No extra versions" else "$it extra versions" },
                            report?.copiesToKeep?.toString() ?: "5",
                            onSelectionChanged = { key ->
                                if (!busy) perform { manager.setRetention(key.toInt()); "History preference updated" }
                            },
                            description = "Applied during cleanup. Active Undo stays protected.", compact = true,
                            sheetContent = { dismiss ->
                                SettingsChoiceSheet(
                                    "Versions to keep", "Choose how many extra versions remain after cleanup. Active Undo stays protected.",
                                    NoteStorageManager.RETENTIONS.map { copies ->
                                        SettingsChoice(copies.toString(), if (copies < 0) "All versions" else if (copies == 0) "No extra versions" else "$copies extra versions")
                                    },
                                    report?.copiesToKeep?.toString() ?: "5",
                                    { key -> if (!busy) perform { manager.setRetention(key.toInt()); "History preference updated" } },
                                    dismiss)
                            }
                        )
                    }
                    item {
                        SettingsGroupLabel("Manage history")
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            ExpressiveSettingsNavigationItem(
                                "Browse versions",
                                onClick = { open("copies") },
                                subtitle = "Restore or export an earlier version", compact = true
                            )
                            val amount = report?.removable ?: 0
                            Button(
                                onClick = {
                                    perform {
                                        reviewedFiles = manager.reviewHistory()
                                        reviewed = reviewedFiles.sumOf { it.bytes }
                                        confirmation = "history"
                                        "Review the versions selected for removal"
                                    }
                                },
                                enabled = !busy && amount > 0,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                            ) {
                                Text(if (amount > 0) "Review & clean history · ${formatNoteSize(context, amount)}" else "History is clean")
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
                    title = "Cache & database",
                    subtitle = "Free up space on this device",
                    onBack = { navigation.popBackStack() },
                    onRefresh = ::refresh,
                    isRefreshing = busy
                ) {
                    item {
                        SettingsGroupLabel("Temporary files")
                        val clearable = report?.clearableCache ?: 0
                        StorageMaintenanceCard(
                            iconRes = R.drawable.ic_custom_sparkle,
                            title = "App cache",
                            amount = report?.let { formatNoteSize(context, it.cache) },
                            description = "Clear temporary previews and exports. Saved notes and media stay; previews load again as needed.",
                            actionButtonText = if (clearable > 0) "Clear preview cache · ${formatNoteSize(context, clearable)}" else "Cache is clean",
                            onActionClick = {
                                perform {
                                    manager.clearCache()
                                    "Eligible preview cache cleared. Previews rebuild as you browse."
                                }
                            },
                            actionEnabled = !busy && clearable > 0,
                            isLoading = report == null && busy
                        )
                    }
                    item {
                        SettingsGroupLabel("Database")
                        val freeDb = report?.freeDatabase ?: 0
                        StorageMaintenanceCard(
                            iconRes = R.drawable.ic_custom_storage,
                            title = "App database",
                            amount = report?.let { formatNoteSize(context, it.database) },
                            description = "Reclaim unused database space. Your notes and settings stay saved.",
                            actionButtonText = if (freeDb > 0) "Optimize database · up to ${formatNoteSize(context, freeDb)}" else "Database is optimized",
                            onActionClick = {
                                reviewed = freeDb
                                confirmation = "database"
                            },
                            actionEnabled = !busy && freeDb > 0,
                            isLoading = report == null && busy
                        )
                    }
                    item {
                        SettingsGroupLabel("Advanced cleanup")
                        StorageMaintenanceCard(
                            iconRes = R.drawable.ic_custom_delete,
                            title = "History & cache",
                            amount = report?.let {
                                val totalDisposable = it.clearableCache + it.removable
                                formatNoteSize(context, totalDisposable)
                            },
                            description = "Remove older versions and preview cache, and reset saved Undo / Redo. Review before clearing; removed versions cannot be restored.",
                            actionButtonText = "Review cleanup",
                            onActionClick = {
                                perform {
                                    disposableReview = manager.reviewDisposable()
                                    confirmation = "disposable"
                                    "Review cleanup before holding the button"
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
                        "Cleared ${removed.files} disposable versions and safe cache. Saved data and unsaved writing are protected."
                    }
                }
            )
        } else {
            ExpressiveAlertDialog(
                onDismissRequest = { confirmation = null },
                title = if (kind == "history") "Remove older versions?" else "Optimize the database?",
                text = {
                    Text(
                        if (kind == "history") "Remove up to ${formatNoteSize(context, reviewed)} of reviewed history and completed recovery logs? Your current notes and active drafts stay intact. Removed versions cannot be restored."
                        else "Rebuild SQLite to reclaim empty pages. Keep Cobalt open while this runs. Temporary free space is required; your notes and settings are kept."
                    )
                },
                confirmButtonText = if (kind == "history") "Remove versions" else "Optimize",
                onConfirm = {
                    confirmation = null
                    perform {
                        if (kind == "history") {
                            val removed = manager.cleanup(reviewed, reviewedEntries = reviewedFiles)
                            "Removed ${formatNoteSize(context, removed.bytes)} of history"
                        } else {
                            manager.optimizeDatabase()
                            "Database optimized"
                        }
                    }
                },
                dismissButtonText = "Cancel",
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
