package com.hanan_bhatti.cobalt.ui.screens.screening

import com.hanan_bhatti.cobalt.R
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hanan_bhatti.cobalt.data.local.AppDatabase
import com.hanan_bhatti.cobalt.data.local.TraktOutboxEntity
import com.hanan_bhatti.cobalt.data.remote.trakt.TraktAuthManager
import com.hanan_bhatti.cobalt.data.remote.trakt.TraktSyncEngine
import com.hanan_bhatti.cobalt.data.remote.trakt.TraktSyncStatus
import com.hanan_bhatti.cobalt.ui.viewmodel.CobaltViewModel
import com.hanan_bhatti.cobalt.util.TraktSyncWorker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date
import com.hanan_bhatti.cobalt.ui.components.common.CollapsibleTopBar
import com.hanan_bhatti.cobalt.ui.components.common.rememberCollapsibleTopBarState
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsGroupLabel
import com.hanan_bhatti.cobalt.ui.components.settings.connectedPillShape

@Composable
private fun pendingChangeLabel(action: String) = when (action) {
    "watchlist:add" -> stringResource(com.hanan_bhatti.cobalt.R.string.trakt_controls_add_watchlist)
    "watchlist:remove" -> stringResource(com.hanan_bhatti.cobalt.R.string.trakt_controls_remove_watchlist)
    "rating:add" -> stringResource(com.hanan_bhatti.cobalt.R.string.trakt_pending_update_rating)
    "rating:remove" -> stringResource(com.hanan_bhatti.cobalt.R.string.trakt_pending_clear_rating)
    "history:add" -> stringResource(com.hanan_bhatti.cobalt.R.string.trakt_pending_add_history)
    "history:remove" -> stringResource(com.hanan_bhatti.cobalt.R.string.trakt_pending_remove_history)
    else -> stringResource(com.hanan_bhatti.cobalt.R.string.trakt_pending_saved_change)
}

@Composable
fun PendingTraktChangesScreen(viewModel: CobaltViewModel, onBack: () -> Unit, onAccount: () -> Unit) {
    val context = LocalContext.current
    val db = remember(context) { AppDatabase.getDatabase(context) }
    val auth = remember(context) { TraktAuthManager.getInstance(context) }
    val connected by auth.isConnected.collectAsState()
    val session = remember(connected) { auth.syncSessionId() }
    val rows by remember(session, connected) {
        if (connected) db.traktOutboxDao().observePending(session) else flowOf(emptyList())
    }.collectAsState(initial = emptyList())
    val total by remember(session, connected) {
        if (connected) db.traktOutboxDao().observePendingCount(session) else flowOf(0)
    }.collectAsState(initial = 0)
    val library by viewModel.allItems.collectAsState()
    val titles = remember(library) { library.associateBy { it.id } }
    val status by TraktSyncEngine.syncStatus.collectAsState()
    val scope = rememberCoroutineScope()
    var retrying by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<String?>(null) }
    val list = rememberLazyListState()
    val header = rememberCollapsibleTopBarState(list, maxHeight = 160.dp)
    val height = with(LocalDensity.current) { header.heightPx.toDp() }
    fun paused(row: TraktOutboxEntity): Boolean = when {
        row.action.startsWith("rating:") -> !auth.isSyncRatingsEnabled()
        row.action.startsWith("watchlist:") -> !auth.isSyncWatchlistEnabled()
        row.payload.contains("\"movies\":") -> !auth.isSyncWatchedEnabled()
        else -> !auth.isSyncTvProgressEnabled()
    }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).nestedScroll(header.nestedScrollConnection)) {
        LazyColumn(state = list, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(
            start = 20.dp, end = 20.dp, top = height + 12.dp,
            bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 24.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            item(key = "sync_status") {
                SettingsGroupLabel(stringResource(com.hanan_bhatti.cobalt.R.string.trakt_pending_status))
                Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(if (!connected) stringResource(com.hanan_bhatti.cobalt.R.string.trakt_pending_connect) else if (total == 0) stringResource(com.hanan_bhatti.cobalt.R.string.trakt_pending_delivered) else pluralStringResource(com.hanan_bhatti.cobalt.R.plurals.trakt_pending_count, total, total), style = MaterialTheme.typography.titleLarge, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium)
                        Text(if (!connected) stringResource(com.hanan_bhatti.cobalt.R.string.trakt_pending_offline_help)
                            else stringResource(com.hanan_bhatti.cobalt.R.string.trakt_pending_connected_help),
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        (failure ?: (status as? TraktSyncStatus.Error)?.errorMessage)?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                        (status as? TraktSyncStatus.Syncing)?.let {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            Text(it.message, style = MaterialTheme.typography.bodySmall)
                        }
                        if (!connected) Button(onClick = onAccount, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.pending_trakt_changes_screen_connect_account)) }
                        else {
                            Button(onClick = {
                                retrying = true
                                failure = null
                                scope.launch {
                                    try {
                                        withContext(Dispatchers.IO) {
                                            db.traktOutboxDao().retryNow(session)
                                            TraktSyncWorker.enqueueOneTimeSync(context, uploadOnly = true)
                                        }
                                    } catch (cancel: CancellationException) { throw cancel }
                                    catch (_: Exception) { failure = context.getString(com.hanan_bhatti.cobalt.R.string.trakt_pending_schedule_failed) }
                                    finally { retrying = false }
                                }
                            }, enabled = total > 0 && !retrying && status !is TraktSyncStatus.Syncing, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.pending_trakt_changes_screen_retry_now)) }
                            TextButton(onClick = onAccount, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.pending_trakt_changes_screen_manage_sync_categories)) }
                        }
                    }
                }
            }
            if (rows.isNotEmpty()) item(key = "changes_heading") {
                Spacer(Modifier.height(22.dp))
                SettingsGroupLabel(stringResource(com.hanan_bhatti.cobalt.R.string.trakt_pending_waiting))
            }
            itemsIndexed(rows, key = { _, row -> row.key }) { index, row ->
                Surface(shape = connectedPillShape(index, rows.size), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(titles[row.itemId]?.title ?: stringResource(com.hanan_bhatti.cobalt.R.string.trakt_pending_saved_title), style = MaterialTheme.typography.titleLarge, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(pendingChangeLabel(row.action), style = MaterialTheme.typography.bodyMedium)
                        val state = when {
                            paused(row) -> stringResource(com.hanan_bhatti.cobalt.R.string.trakt_pending_paused)
                            row.created > System.currentTimeMillis() -> stringResource(com.hanan_bhatti.cobalt.R.string.trakt_pending_retry_at, DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(row.created)))
                            else -> stringResource(com.hanan_bhatti.cobalt.R.string.trakt_pending_queued)
                        }
                        Text(state, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (total > rows.size) item {
                Text(stringResource(com.hanan_bhatti.cobalt.R.string.trakt_pending_preview, rows.size),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp))
            }
        }
        CollapsibleTopBar(title = stringResource(com.hanan_bhatti.cobalt.R.string.trakt_pending_title), subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.trakt_pending_subtitle),
            collapseFraction = header.collapseFraction, headerHeight = height, onBackClick = onBack)
    }
}
