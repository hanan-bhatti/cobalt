package com.hanan_bhatti.cobalt.ui.screens.settings

import com.hanan_bhatti.cobalt.R
import androidx.compose.ui.res.stringResource
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.hanan_bhatti.cobalt.MainActivity
import com.hanan_bhatti.cobalt.media.recommendation.ScreeningSchedule
import com.hanan_bhatti.cobalt.ui.viewmodel.CobaltViewModel
import com.hanan_bhatti.cobalt.widget.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.hanan_bhatti.cobalt.ui.components.media.ScreeningCardPreview
import com.hanan_bhatti.cobalt.ui.components.media.ScreeningSourceSelectorItem
import com.hanan_bhatti.cobalt.ui.components.notes.NoteSettingsPage
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsGroup
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsNavigationItem
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsGroupLabel
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsIconBadge
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsInfoLabel
import com.hanan_bhatti.cobalt.ui.components.settings.WidgetSetupMenu
import com.hanan_bhatti.cobalt.ui.components.settings.connectedPillShape
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScreeningWidgetSettingsScreen(
    viewModel: CobaltViewModel,
    onNavigateBack: () -> Unit,
    onRecommendations: ((String?, ScreeningSource) -> Unit)? = null,
    configurationId: Int? = null,
    onConfigured: (() -> Unit)? = null,
    onTaste: ((String?, ScreeningSource) -> Unit)? = null,
    onMorningCheckIn: (() -> Unit)? = null,
    onOpenMedia: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settingsWrites = remember { Mutex() }
    val store = remember(context) { ScreeningWidgetStore(context) }
    val morningStore = remember(context) { com.hanan_bhatti.cobalt.media.recommendation.ScreeningStore(context) }
    val inventory by viewModel.widgets.state.collectAsState()
    val screening by viewModel.screening.state.collectAsState()
    val activeIds = inventory.screeningIds
    var creating by rememberSaveable { mutableStateOf(false) }
    var activitySource by rememberSaveable(configurationId) { mutableStateOf<String?>(null) }
    var sourceOverrides by remember { mutableStateOf<Map<Int, ScreeningSource>>(emptyMap()) }
    var busy by remember { mutableStateOf(false) }
    var pendingPin by rememberSaveable { mutableStateOf(false) }
    var launcherHelp by remember { mutableStateOf(false) }
    var removeId by remember { mutableStateOf<Int?>(null) }
    var pinBefore by remember { mutableStateOf<List<Int>?>(null) }
    var preferredId by remember { mutableStateOf<Int?>(null) }
    var morningEnabled by remember { mutableStateOf(morningStore.enabled) }
    var morningHour by remember { mutableIntStateOf(morningStore.hour) }
    var morningMinute by remember { mutableIntStateOf(morningStore.minute) }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                morningEnabled = morningStore.enabled
                morningHour = morningStore.hour
                morningMinute = morningStore.minute
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val pages = when {
        configurationId != null -> listOf(configurationId)
        creating -> listOf(-1)
        else -> activeIds
    }
    val latestPages by rememberUpdatedState(pages)
    val pager = rememberPagerState { latestPages.size.coerceAtLeast(1) }
    val selectedId = pages.getOrElse(pager.currentPage) { pages.firstOrNull() ?: -1 }
    val editing = configurationId != null || creating || activeIds.isNotEmpty()
    val day = ScreeningSchedule.day(System.currentTimeMillis())

    LaunchedEffect(pages) {
        if (pages.isNotEmpty()) {
            val target = preferredId?.let(pages::indexOf)?.takeIf { it >= 0 } ?: pager.currentPage.coerceAtMost(pages.lastIndex)
            pager.scrollToPage(target)
            preferredId = null
        }
    }
    LaunchedEffect(activeIds) {
        val before = pinBefore
        val added = if (before != null) activeIds.firstOrNull { it !in before } else null
        if (added != null) { preferredId = added; creating = false; pendingPin = false; pinBefore = null }
    }
    LaunchedEffect(inventory) {
        sourceOverrides = sourceOverrides.filter { (id, source) -> inventory.screenings[id]?.config?.source != source &&
            (id == -1 || id in activeIds) }
    }
    // A launcher may show its pin dialog without pausing Cobalt. Cancellation remains retryable.
    LaunchedEffect(pendingPin) { if (pendingPin) { delay(2_000); pendingPin = false } }

    fun preview(id: Int): ScreeningWidgetEntry {
        val saved = inventory.screenings[id] ?: ScreeningWidgetEntry()
        val source = if (configurationId != null) activitySource?.let(ScreeningSource::valueOf) ?: saved.config.source
            else sourceOverrides[id] ?: saved.config.source
        val entry = saved.copy(config = ScreeningWidgetConfig(source))
        return if (screening.ready) ScreeningWidgetSelection.update(context, entry, screening.insights.ranked, id, day) else entry
    }
    val entry = remember(selectedId, inventory, screening.insights, screening.ready, activitySource, sourceOverrides, day) { preview(selectedId) }
    fun openMedia() {
        onOpenMedia?.invoke() ?: context.startActivity(
            Intent(context, MainActivity::class.java)
                .putExtra("NAVIGATE_TO", "media_hub")
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        )
    }
    fun openPick(pick: ScreeningPick?) {
        if (pick == null) openMedia()
        else if (configurationId == null) viewModel.openItemById(pick.itemId)
        else context.startActivity(Intent(context, MainActivity::class.java).putExtra("OPEN_ITEM_ID", pick.itemId)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
    }
    fun changeSource(source: ScreeningSource) {
        if (configurationId != null) activitySource = source.name
        else {
            val id = selectedId
            sourceOverrides = sourceOverrides + (id to source)
            scope.launch {
                try {
                    settingsWrites.withLock { withContext(Dispatchers.IO) {
                        if (id == -1) store.saveConfig(id, ScreeningWidgetConfig(source))
                        else {
                            check(id in ScreeningWidgetProvider.ids(context) && store.saveConfigured(id, ScreeningWidgetConfig(source))) { "Widget was removed" }
                            WidgetUpdater.update(context)
                        }
                    } }
                } catch (_: Exception) {
                    sourceOverrides = sourceOverrides - id
                    Toast.makeText(context, com.hanan_bhatti.cobalt.R.string.toast_screening_widget_settings_screen_couldn_t_save_your_card_settings_try_again, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    NoteSettingsPage(title = stringResource(com.hanan_bhatti.cobalt.R.string.screening_widget_name), subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.screening_widget_settings_screen_subtitle_your_next_watch_or_your_next_read), onBack = onNavigateBack, itemSpacing = 16.dp,
        actions = { if (configurationId == null && !creating && selectedId > 0) WidgetSetupMenu { removeId = selectedId } }) {
        item {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                if (editing) {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        HorizontalPager(state = pager, key = { latestPages.getOrNull(it) ?: "removed-$it" }, modifier = Modifier.fillMaxWidth()) { page ->
                            val id = latestPages.getOrNull(page) ?: return@HorizontalPager
                            val pageEntry = remember(id, inventory, screening.insights, screening.ready, activitySource, sourceOverrides, day) { preview(id) }
                            Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp), contentAlignment = Alignment.Center) {
                                ScreeningCardPreview(pageEntry, busy, onOpen = { openPick(pageEntry.pick) }, feedbackOrigin = "Widget settings")
                            }
                        }
                        if (pages.size > 1) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            pages.forEachIndexed { index, _ ->
                                val width by animateDpAsState(if (index == pager.currentPage) 20.dp else 6.dp, label = "Screening page")
                                val color by animateColorAsState(if (index == pager.currentPage) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, label = "Screening indicator")
                                Box(Modifier.size(width, 6.dp).background(color, CircleShape).clickable { scope.launch { pager.animateScrollToPage(index) } })
                            }
                        }
                    }
                    if (configurationId == null && !creating && activeIds.isNotEmpty()) Text(
                        stringResource(R.string.screening_card_pager, pager.currentPage + 1, activeIds.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Column {
                        SettingsGroupLabel(stringResource(R.string.folio_customize_title))
                        ExpressiveSettingsGroup { ScreeningSourceSelectorItem(entry.config.source, ::changeSource) }
                    }
                    if (entry.pick == null && screening.ready) Text(stringResource(R.string.screening_widget_settings_screen_no_eligible_picks_for_this_source_choose_another_source),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(onClick = {
                        if (configurationId == null && !creating) { creating = true; preferredId = -1 }
                        else {
                            busy = true
                            scope.launch {
                                try {
                                    if (configurationId != null) {
                                        withContext(Dispatchers.IO) {
                                            check(configurationId in ScreeningWidgetProvider.ids(context)) { "Widget was removed" }
                                            store.save(configurationId, entry)
                                            ScreeningWidgetProvider.showSaved(context); ScreeningWidgetRefreshWorker.enqueue(context)
                                        }
                                        onConfigured?.invoke()
                                    } else {
                                        pendingPin = true; pinBefore = activeIds
                                        if (!withContext(Dispatchers.IO) { ScreeningWidgetProvider.requestPin(context, entry) }) { pendingPin = false; pinBefore = null; launcherHelp = true }
                                    }
                                } catch (_: Exception) { pendingPin = false; pinBefore = null; Toast.makeText(context, com.hanan_bhatti.cobalt.R.string.toast_screening_widget_settings_screen_couldn_t_place_your_card_try_again, Toast.LENGTH_LONG).show() }
                                finally { busy = false }
                            }
                        }
                    }, enabled = !busy && !pendingPin, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text(if (configurationId != null) stringResource(R.string.screening_save_widget) else if (!creating) stringResource(R.string.screening_card_add_another) else stringResource(R.string.screening_add_home))
                    }
                    if (configurationId == null && creating) TextButton(onClick = { creating = false }) { Text(stringResource(R.string.screening_widget_settings_screen_cancel_new_widget)) }
                } else {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp)) {
                        ScreeningCardPreview(entry, busy, onOpen = { openPick(entry.pick) }, feedbackOrigin = "Widget settings")
                        Button(onClick = { creating = true; preferredId = -1 }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(R.string.screening_widget_settings_screen_set_up_screening_card)) }
                    }
                }
                if (configurationId == null && !creating) {
                    val morningBadge = if (morningEnabled) {
                        String.format(Locale.getDefault(), "%02d:%02d", morningHour, morningMinute)
                    } else {
                        stringResource(R.string.screening_checkin_status_badge_off)
                    }
                    Spacer(Modifier.height(4.dp))
                    SettingsGroupLabel(stringResource(R.string.screening_picks_more_in_screening))
                    ExpressiveSettingsGroup {
                        ExpressiveSettingsNavigationItem(
                            title = stringResource(R.string.screening_nav_browse_picks),
                            onClick = {
                                onRecommendations?.invoke(entry.pick?.itemId, entry.config.source) ?: context.startActivity(
                                    Intent(context, MainActivity::class.java)
                                        .putExtra("NAVIGATE_TO", "screening_recommendations?itemId=${android.net.Uri.encode(entry.pick?.itemId.orEmpty())}&source=${entry.config.source.name}")
                                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                                )
                            },
                            subtitle = stringResource(R.string.screening_nav_browse_picks_subtitle),
                            leadingIcon = { SettingsIconBadge(R.drawable.ic_widget_current_pick) },
                            shape = connectedPillShape(0, 3),
                            compact = true
                        )
                        ExpressiveSettingsNavigationItem(
                            title = stringResource(R.string.screening_nav_your_taste),
                            onClick = {
                                onTaste?.invoke(null, entry.config.source) ?: context.startActivity(
                                    Intent(context, MainActivity::class.java)
                                        .putExtra("NAVIGATE_TO", "screening_taste?source=${entry.config.source.name}")
                                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                                )
                            },
                            subtitle = stringResource(R.string.screening_nav_your_taste_subtitle),
                            leadingIcon = { SettingsIconBadge(R.drawable.ic_widget_insights) },
                            shape = connectedPillShape(1, 3),
                            compact = true
                        )
                        ExpressiveSettingsNavigationItem(
                            title = stringResource(R.string.screening_checkin_title),
                            onClick = {
                                onMorningCheckIn?.invoke() ?: context.startActivity(
                                    Intent(context, MainActivity::class.java)
                                        .putExtra("NAVIGATE_TO", "screening_morning_settings")
                                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                                )
                            },
                            subtitle = stringResource(R.string.screening_nav_morning_checkin_subtitle),
                            leadingIcon = { SettingsIconBadge(R.drawable.ic_custom_reminder) },
                            trailingBadge = morningBadge,
                            shape = connectedPillShape(2, 3),
                            compact = true
                        )
                    }
                }
                screening.error?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = viewModel.screening::refresh) { Text(stringResource(R.string.screening_widget_settings_screen_try_again)) }
                }
            }
        }
    }
    removeId?.let { id ->
        AlertDialog(onDismissRequest = { removeId = null }, title = { Text(stringResource(R.string.screening_widget_settings_screen_remove_this_card_from_cobalt)) },
            text = { Text(stringResource(R.string.screening_widget_settings_screen_remove_the_widget_from_your_home_screen_first_this_clea)) },
            confirmButton = { TextButton(onClick = {
                removeId = null
                scope.launch { withContext(Dispatchers.IO) { store.delete(id) }; viewModel.widgets.refresh() }
            }) { Text(stringResource(R.string.screening_widget_settings_screen_remove_saved_card)) } },
            dismissButton = { TextButton(onClick = { removeId = null }) { Text(stringResource(R.string.screening_widget_settings_screen_keep_card)) } })
    }
    if (launcherHelp) AlertDialog(onDismissRequest = { launcherHelp = false }, title = { Text(stringResource(R.string.screening_widget_settings_screen_add_from_your_home_screen)) },
        text = { Text(stringResource(R.string.screening_widget_settings_screen_long_press_an_empty_space_on_your_home_screen_open_widg)) },
        confirmButton = { TextButton(onClick = { launcherHelp = false }) { Text(stringResource(R.string.screening_widget_settings_screen_got_it)) } })
}
