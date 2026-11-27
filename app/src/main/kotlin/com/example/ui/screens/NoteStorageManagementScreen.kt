package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.notes.*
import com.example.ui.components.*
import com.example.util.FeedbackSeverity
import com.example.util.UserFeedbackMessage
import kotlinx.coroutines.*

internal val LocalStorageFeedback = compositionLocalOf<(UserFeedbackMessage) -> Unit> { {} }

internal fun inferStorageFeedbackSeverity(message: String): FeedbackSeverity = when {
    message.contains("couldn’t", ignoreCase = true) ||
        message.contains("couldn't", ignoreCase = true) ||
        message.contains("failed", ignoreCase = true) ||
        message.contains("unavailable", ignoreCase = true) ||
        message.contains("error", ignoreCase = true) ||
        message.contains("canceled", ignoreCase = true) -> FeedbackSeverity.ERROR
    message.contains("in use", ignoreCase = true) ||
        message.contains("attention", ignoreCase = true) -> FeedbackSeverity.WARNING
    message.contains("deleted", ignoreCase = true) ||
        message.contains("removed", ignoreCase = true) ||
        message.contains("cleared", ignoreCase = true) ||
        message.contains("freed", ignoreCase = true) ||
        message.contains("restored", ignoreCase = true) ||
        message.contains("recovered", ignoreCase = true) ||
        message.contains("exported", ignoreCase = true) ||
        message.contains("turned on", ignoreCase = true) ||
        message.contains("enabled", ignoreCase = true) ||
        message.contains("compacted", ignoreCase = true) ||
        message.contains("saved", ignoreCase = true) ||
        message.contains("updated", ignoreCase = true) ||
        message.contains("clean", ignoreCase = true) -> FeedbackSeverity.SUCCESS
    else -> FeedbackSeverity.INFO
}

internal fun ((UserFeedbackMessage) -> Unit).showMessage(
    message: String,
    severity: FeedbackSeverity = inferStorageFeedbackSeverity(message),
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    durationMs: Long = 4000L
) {
    this(
        UserFeedbackMessage(
            id = System.nanoTime(),
            message = message,
            severity = severity,
            actionLabel = actionLabel,
            onAction = onAction,
            durationMs = durationMs
        )
    )
}

/** One storage hub with focused actions; the existing settings shell owns theme and predictive back. */
@Composable
fun NoteStorageManagementScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val manager = remember(context) { NoteStorageManager(context) }
    val trash = remember(context) { TrashManager(context) }
    val navigation = rememberNavController()
    val entry by navigation.currentBackStackEntryAsState()
    val report by manager.overview.collectAsState()
    val currentReport = report ?: remember { NoteStorageManager.Report(0, 0, 0, 0, 0, 0, 0, 0, 5) }
    var trashEnabled by remember(trash) { mutableStateOf(trash.enabled()) }
    var feedbackMessage by remember { mutableStateOf<UserFeedbackMessage?>(null) }

    LaunchedEffect(entry?.destination?.route) {
        if (entry?.destination?.route == "storage") {
            trashEnabled = withContext(Dispatchers.IO) { trash.enabled() }
            try {
                manager.loadOverview()
                manager.scan()
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
            }
        }
    }

    fun open(route: String) {
        navigation.navigate(route) { launchSingleTop = true }
    }

    CompositionLocalProvider(LocalStorageFeedback provides { feedbackMessage = it }) {
        Box(modifier = Modifier.fillMaxSize()) {
            NoteStorageNavHost(navigation, "storage") {
        composable("storage") {
            NoteStorageRoute(navigation, this) {
                NoteSettingsPage(
                    title = stringResource(R.string.settings_storage),
                    subtitle = stringResource(R.string.storage_space_used_on_this_device),
                    onBack = onBack
                ) {
                    item { StorageUsageCard(currentReport, onFreeUpSpace = { open("maintenance") }) }
                    item {
                        StorageTrashCard(
                            trashCount = currentReport.trashCount,
                            trashBytes = currentReport.trash,
                            trashEnabled = trashEnabled,
                            onClick = { open("trash") }
                        )
                    }
                    item {
                        SettingsGroupLabel(stringResource(R.string.storage_library_history))
                        ExpressiveSettingsGroup {
                            ExpressiveSettingsNavigationItem(
                                title = stringResource(R.string.storage_large_items),
                                onClick = { open("large") },
                                subtitle = stringResource(R.string.storage_review_largest_items),
                                trailingBadge = formatNoteSize(context, currentReport.current + currentReport.media),
                                leadingIcon = { SettingsIconBadge(R.drawable.ic_storage_large_items) },
                                shape = connectedPillShape(0, 2),
                                compact = true
                            )
                            ExpressiveSettingsNavigationItem(
                                title = stringResource(R.string.storage_note_history),
                                onClick = { open("history") },
                                subtitle = stringResource(R.string.storage_review_earlier_versions),
                                trailingBadge = formatNoteSize(context, currentReport.older),
                                leadingIcon = { SettingsIconBadge(R.drawable.ic_custom_history) },
                                shape = connectedPillShape(1, 2),
                                compact = true
                            )
                        }
                    }
                    item {
                        SettingsGroupLabel(stringResource(R.string.storage_free_up_space))
                        ExpressiveSettingsGroup {
                            ExpressiveSettingsNavigationItem(
                                title = stringResource(R.string.storage_cache_database),
                                onClick = { open("maintenance") },
                                subtitle = stringResource(R.string.storage_clear_cache_or_free_database_space),
                                leadingIcon = { SettingsIconBadge(R.drawable.ic_storage_database_optimize) },
                                shape = connectedPillShape(0, 2),
                                compact = true
                            )
                            ExpressiveSettingsNavigationItem(
                                title = stringResource(R.string.storage_unattached_files),
                                onClick = { open("unlinked") },
                                subtitle = stringResource(R.string.storage_files_outside_saved_items),
                                trailingBadge = formatNoteSize(context, currentReport.unattached),
                                leadingIcon = { SettingsIconBadge(R.drawable.ic_storage_unlinked) },
                                shape = connectedPillShape(1, 2),
                                compact = true
                            )
                        }
                    }
                }
            }
        }
        composable("trash") {
            NoteStorageRoute(navigation, this) { NoteTrashScreen(trash, onBack = { navigation.popBackStack() }) }
        }
        composable("unlinked") {
            NoteStorageRoute(navigation, this) { NoteUnlinkedFilesScreen(manager, onBack = { navigation.popBackStack() }) }
        }
        composable("history") {
            NoteStorageRoute(navigation, this) {
                NoteHistoryScreen(manager, onBack = { navigation.popBackStack() })
            }
        }
        composable("maintenance") {
            NoteStorageRoute(navigation, this) {
                NoteMaintenanceScreen(manager, onBack = { navigation.popBackStack() })
            }
        }
        composable("large") {
            NoteStorageRoute(navigation, this) {
                NoteLargeItemsScreen(onBack = { navigation.popBackStack() })
            }
        }
    }
            AppFeedbackBanner(
                feedbackMessage = feedbackMessage,
                onDismiss = { feedbackMessage = null },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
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
    description: String
) {
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Medium)
            Text(amount ?: "0 B", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun StorageTrashCard(
    trashCount: Int,
    trashBytes: Long,
    trashEnabled: Boolean,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val hasItems = trashCount > 0 || trashBytes > 0L
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = colors.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                color = if (hasItems) colors.errorContainer.copy(alpha = 0.55f) else colors.surfaceContainerHighest,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_custom_delete),
                        contentDescription = null,
                        tint = if (hasItems) colors.error else colors.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = stringResource(R.string.trash_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface
                )
                Text(
                    text = if (trashEnabled) stringResource(R.string.trash_retention, TrashPolicy.RETENTION_DAYS) else stringResource(R.string.trash_off),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = if (hasItems) colors.errorContainer.copy(alpha = 0.45f) else colors.surfaceContainerHigh
            ) {
                Text(
                    text = pluralStringResource(R.plurals.storage_trash_usage, trashCount, trashCount, formatNoteSize(context, trashBytes)),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (hasItems) colors.error else colors.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
            Icon(
                painter = painterResource(id = R.drawable.ic_custom_chevron_right),
                contentDescription = null,
                tint = colors.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
