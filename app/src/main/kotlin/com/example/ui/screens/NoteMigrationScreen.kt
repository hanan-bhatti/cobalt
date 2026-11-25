package com.example.ui.screens

import androidx.compose.ui.res.stringResource
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.painterResource
import com.example.R
import com.example.notes.NoteMigrationManager
import com.example.notes.NoteMigrationManager.Phase
import com.example.ui.components.*
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.launch
import androidx.navigation.compose.rememberNavController
import androidx.navigation.compose.composable

@Composable
fun NoteMigrationScreen(startup: Boolean, onDone: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val status by NoteMigrationManager.status.collectAsState()
    var showPrompt by rememberSaveable { mutableStateOf(false) }
    var promptChecked by rememberSaveable { mutableStateOf(false) }
    val navigation = rememberNavController()
    var starting by remember { mutableStateOf(false) }
    val running = starting || status.phase == Phase.RUNNING
    val complete = status.phase == Phase.COMPLETE
    val checked = (status.verified + status.failed).coerceAtMost(status.total)
    val progress by animateFloatAsState(
        targetValue = if (complete) 1f else if (status.total > 0) checked.toFloat() / status.total else 0f,
        animationSpec = tween(250), label = "migrationProgress")
    LaunchedEffect(Unit) {
        NoteMigrationManager.refreshStatus(context)
        if (startup && !promptChecked) {
            showPrompt = NoteMigrationManager.acknowledgePrompt(context)
            promptChecked = true
        }
    }
    fun migrate() {
        if (running) return
        starting = true
        scope.launch {
            try { NoteMigrationManager.run(context) }
            finally { starting = false }
        }
    }

    NoteStorageNavHost(navigation, "migration") {
        composable("migration") {
            NoteStorageRoute(navigation, this) {
                NoteBackSurface(enabled = startup && !showPrompt, onBack = onBack) {
                    NoteSettingsPage(title = stringResource(R.string.settings_storage_update), subtitle = stringResource(R.string.settings_storage_update_summary), onBack = onBack) {
                        item {
                            Text(stringResource(R.string.note_migration_screen_this_tool_is_temporary_and_will_be_removed_soon_your_sa),
                                modifier = Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        item {
                            Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                                Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                                    SettingsIconBadge(when {
                                        complete -> R.drawable.ic_custom_check
                                        status.phase == Phase.ATTENTION -> R.drawable.ic_custom_info
                                        else -> R.drawable.ic_custom_sync
                                    })
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(when {
                                            starting -> stringResource(R.string.note_migration_preparing)
                                            else -> when (status.phase) {
                                                Phase.READY -> stringResource(R.string.note_migration_ready)
                                                Phase.RUNNING -> stringResource(R.string.note_migration_running)
                                                Phase.COMPLETE -> stringResource(R.string.note_migration_complete)
                                                Phase.ATTENTION -> stringResource(R.string.note_migration_attention)
                                                Phase.INTERRUPTED -> stringResource(R.string.note_migration_interrupted)
                                            }
                                        }, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                                        Text(when {
                                            running && status.total > 0 -> stringResource(R.string.note_migration_progress, checked, status.total)
                                            running -> stringResource(R.string.note_migration_prepare_detail)
                                            complete -> stringResource(R.string.note_migration_result, status.verified)
                                            status.phase == Phase.INTERRUPTED -> stringResource(R.string.note_migration_resume_detail)
                                            status.phase == Phase.ATTENTION -> stringResource(R.string.note_migration_retry_detail)
                                            else -> stringResource(R.string.note_migration_ready_detail)
                                        }, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (status.total > 0) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            MigrationCount(stringResource(R.string.note_migration_verified), status.verified, Modifier.weight(1f), false)
                                            MigrationCount(stringResource(R.string.note_migration_attention_count), status.failed, Modifier.weight(1f), status.failed > 0)
                                        }
                                    }
                                    if (running) {
                                        if (running && status.total == 0) LinearProgressIndicator(Modifier.fillMaxWidth().height(6.dp))
                                        else LinearProgressIndicator(progress = { progress },
                                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape))
                                    }
                                    if (running && status.bytes > 0) Text(
                                        stringResource(R.string.note_migration_bytes, formatNoteSize(context, status.bytes)),
                                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (status.phase == Phase.ATTENTION) Text(
                                        stringResource(R.string.note_migration_screen_unfinished_notes_and_their_originals_are_retained_retry),
                                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (status.lastRun > 0) Text(stringResource(R.string.note_migration_last_checked, DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                                        .format(Date(status.lastRun))), style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        item {
                            Button(onClick = { if (complete && startup) onDone() else migrate() }, enabled = !running,
                                shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).bounceClick()) {
                                Text(when {
                                    running -> stringResource(R.string.note_migration_updating)
                                    complete && startup -> stringResource(R.string.note_migration_open)
                                    complete -> stringResource(R.string.note_migration_check_again)
                                    status.phase == Phase.ATTENTION -> stringResource(R.string.note_migration_retry)
                                    status.phase == Phase.INTERRUPTED -> stringResource(R.string.note_migration_resume)
                                    else -> stringResource(R.string.note_migration_update)
                                }, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        if (status.errors.isNotEmpty()) item {
                            Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.errorContainer) {
                                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text(stringResource(R.string.note_migration_screen_needs_attention), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onErrorContainer)
                                    status.errors.forEach { Text(it, style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onErrorContainer) }
                                }
                            }
                        }
                        item {
                            Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                                Row(Modifier.padding(20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Icon(painterResource(R.drawable.ic_custom_info), null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(stringResource(R.string.note_migration_screen_what_this_does), style = MaterialTheme.typography.titleMedium)
                                        Text(stringResource(R.string.note_migration_screen_updates_markdown_note_storage_locally_and_verifies_each),
                                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (showPrompt) ExpressiveAlertDialog(
        onDismissRequest = { showPrompt = false; onBack() }, title = stringResource(R.string.note_migration_confirm),
        text = { Text(stringResource(R.string.note_migration_screen_cobalt_will_update_note_storage_on_this_device_and_veri),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) },
        confirmButtonText = stringResource(R.string.note_migration_update), onConfirm = { showPrompt = false; migrate() },
        dismissButtonText = stringResource(R.string.note_migration_close), onDismiss = { showPrompt = false; onBack() })
}

@Composable
fun NoteStorageErrorScreen(onRetry: () -> Unit, onRecovery: () -> Unit, onBack: () -> Unit) {
    NoteBackSurface(enabled = true, onBack = onBack) {
        NoteSettingsPage(stringResource(R.string.note_migration_storage), stringResource(R.string.note_migration_recovery), onBack) {
            item { NoteStorageNotice(stringResource(R.string.note_migration_error), stringResource(R.string.note_migration_error_body)) }
            item {
                Button(onClick = onRetry, shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).bounceClick()) { Text(stringResource(R.string.note_migration_screen_try_again)) }
            }
            item {
                ExpressiveSettingsNavigationItem(title = stringResource(com.example.R.string.note_migration_screen_title_note_recovery), subtitle = stringResource(com.example.R.string.note_migration_screen_subtitle_read_or_export_your_saved_notes), onClick = onRecovery)
            }
        }
    }
}

@Composable
private fun MigrationCount(label: String, count: Int, modifier: Modifier, needsAttention: Boolean) {
    Surface(modifier = modifier, shape = RoundedCornerShape(20.dp),
        color = if (needsAttention) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(java.text.NumberFormat.getIntegerInstance().format(count), style = MaterialTheme.typography.headlineMedium,
                color = if (needsAttention) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface)
            Text(label, style = MaterialTheme.typography.labelMedium,
                color = if (needsAttention) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
