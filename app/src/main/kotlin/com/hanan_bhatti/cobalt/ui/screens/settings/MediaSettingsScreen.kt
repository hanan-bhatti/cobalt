package com.hanan_bhatti.cobalt.ui.screens.settings

import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import kotlinx.coroutines.launch
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.media.MediaProviderSettings
import com.hanan_bhatti.cobalt.ui.components.common.CollapsibleTopBar
import com.hanan_bhatti.cobalt.ui.components.common.ExpressiveAlertDialog
import com.hanan_bhatti.cobalt.ui.components.common.rememberCollapsibleTopBarState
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

/** Shared entry for catalogue search and account sync. Uses the existing settings components. */
@Composable
fun MediaSettingsScreen(onBack: () -> Unit, onTrakt: () -> Unit, onTmdb: () -> Unit, onPending: () -> Unit) {
    val context = LocalContext.current
    val settings = remember(context) { MediaProviderSettings(context) }
    val list = rememberLazyListState()
    val header = rememberCollapsibleTopBarState(list, maxHeight = 160.dp)
    val height = with(LocalDensity.current) { header.heightPx.toDp() }
    var priority by remember { mutableStateOf(settings.priority) }
    var manga by remember { mutableStateOf(settings.mangaEnabled) }
    val db = remember(context) { com.hanan_bhatti.cobalt.data.local.AppDatabase.getDatabase(context) }
    val ignored by remember(db) { db.mediaTombstoneDao().observeCount() }.collectAsState(initial = 0)
    val auth = remember(context) { com.hanan_bhatti.cobalt.data.remote.trakt.TraktAuthManager.getInstance(context) }
    val connected by auth.isConnected.collectAsState()
    val pending by remember(connected) { if (connected) db.traktOutboxDao().observePendingCount(auth.syncSessionId()) else kotlinx.coroutines.flow.flowOf(0) }.collectAsState(initial = 0)
    val scope = rememberCoroutineScope()
    var resetIgnored by remember { mutableStateOf(false) }
    var showServer by rememberSaveable { mutableStateOf(false) }
    if (resetIgnored) ExpressiveAlertDialog(onDismissRequest = { resetIgnored = false }, title = stringResource(R.string.media_settings_copy_allow_removed_titles_to_return),
        text = { Text(stringResource(R.string.media_settings_screen_titles_removed_in_cobalt_may_be_imported_again_during_t)) },
        confirmButtonText = stringResource(com.hanan_bhatti.cobalt.R.string.media_allow_titles_again), onConfirm = { scope.launch { db.mediaTombstoneDao().clearAll() }; resetIgnored = false },
        dismissButtonText = stringResource(com.hanan_bhatti.cobalt.R.string.common_cancel), onDismiss = { resetIgnored = false })
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).imePadding().nestedScroll(header.nestedScrollConnection)) {
        LazyColumn(state = list, contentPadding = PaddingValues(start = 20.dp, end = 20.dp,
            top = height + 12.dp, bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)) {
            item {
                SettingsGroupLabel(stringResource(com.hanan_bhatti.cobalt.R.string.media_settings_screen_section_accounts_api_keys))
                ExpressiveSettingsGroup {
                    ExpressiveSettingsNavigationItem(stringResource(com.hanan_bhatti.cobalt.R.string.nav_media_settings_screen_trakt_account), onTrakt, subtitle = if (connected) stringResource(R.string.media_settings_copy_connected_watched_history_watchlist_and_ratings) else stringResource(R.string.media_settings_copy_connect_to_sync_movies_and_tv_shows_with_trakt), leadingIcon = { SettingsIconBadge(R.drawable.ic_trakt) }, shape = connectedPillShape(0, 2), compact = true)
                    ExpressiveSettingsNavigationItem(stringResource(com.hanan_bhatti.cobalt.R.string.nav_media_settings_screen_tmdb_api_key), onTmdb, subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.media_settings_screen_subtitle_set_up_posters_trailers_and_movie_and_tv_details), leadingIcon = { SettingsIconBadge(R.drawable.ic_custom_movie) }, shape = connectedPillShape(1, 2), compact = true)
                }
            }
            item {
                SettingsGroupLabel(stringResource(com.hanan_bhatti.cobalt.R.string.media_settings_screen_section_search_sources))
                ExpressiveSettingsGroup {
                    listOf("trakt" to "Trakt", "tmdb" to "TMDB", "jikan" to "Jikan").forEachIndexed { index, (key, title) ->
                        var enabled by remember(key) { mutableStateOf(settings.enabled(key)) }
                        ExpressiveSettingsSwitchItem(title = title, subtitle = when(key) {
                            "trakt" -> stringResource(R.string.media_settings_copy_search_movies_and_tv_shows_requires_trakt_connecti)
                            "tmdb" -> stringResource(R.string.media_settings_copy_search_movies_and_tv_shows_requires_tmdb_api_key)
                            else -> stringResource(R.string.media_settings_copy_search_anime_and_manga_no_account_or_api_key_neede)
                        }, checked = enabled, onCheckedChange = { enabled = it; settings.setEnabled(key, it) }, shape = connectedPillShape(index, 4), compact = true)
                    }
                    ExpressiveSettingsSelectorItem(title = stringResource(R.string.media_settings_copy_preferred_movie_tv_source),
                        options = linkedMapOf("trakt" to stringResource(R.string.media_settings_copy_trakt_first), "tmdb" to stringResource(R.string.media_settings_copy_tmdb_first)), selectedKey = priority,
                        onSelectionChanged = { priority = it; settings.priority = it },
                        description = stringResource(R.string.media_settings_copy_used_when_both_sources_find_the_same_title),
                        shape = connectedPillShape(3, 4), compact = true,
                        selectedValueInDescription = true,
                        sheetContent = { dismiss ->
                            SettingsChoiceSheet(
                                stringResource(R.string.media_settings_copy_preferred_movie_tv_source), stringResource(R.string.media_settings_copy_choose_which_source_provides_details_when_both_fin),
                                listOf(SettingsChoice("trakt", stringResource(R.string.media_settings_copy_trakt_first)), SettingsChoice("tmdb", stringResource(R.string.media_settings_copy_tmdb_first))),
                                priority, { priority = it; settings.priority = it }, dismiss)
                        })
                }
            }
            item {
                SettingsGroupLabel(stringResource(com.hanan_bhatti.cobalt.R.string.media_settings_screen_section_anime_manga))
                ExpressiveSettingsGroup {
                    ExpressiveSettingsSwitchItem(title = stringResource(R.string.media_settings_copy_include_manga_in_search), subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.media_settings_screen_subtitle_show_manga_results_alongside_anime_when_jikan_is_enabl),
                        checked = manga, onCheckedChange = { manga = it; settings.mangaEnabled = it },
                        shape = connectedPillShape(0, 2), compact = true)
                    ExpressiveSettingsNavigationItem(
                        title = stringResource(R.string.media_settings_copy_anime_manga_server), subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.media_settings_screen_subtitle_use_public_jikan_or_your_own_server_reading_progress_s),
                        onClick = { showServer = true }, shape = connectedPillShape(1, 2), compact = true)
                }
            }
            item {
                SettingsGroupLabel(stringResource(com.hanan_bhatti.cobalt.R.string.media_settings_screen_section_sync_removed_titles))
                ExpressiveSettingsGroup {
                    ExpressiveSettingsNavigationItem(stringResource(com.hanan_bhatti.cobalt.R.string.nav_media_settings_screen_pending_sync_changes), onPending, subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.media_settings_screen_subtitle_review_changes_waiting_to_sync_with_trakt), trailingBadge = pending.toString(), shape = connectedPillShape(0, 2), compact = true)
                    ExpressiveSettingsActionItem(
                        title = stringResource(com.hanan_bhatti.cobalt.R.string.nav_media_settings_screen_allow_removed_titles_to_return),
                        actionLabel = stringResource(R.string.settings_action_reset),
                        onClick = { resetIgnored = true },
                        subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.media_settings_screen_subtitle_clear_the_list_that_keeps_removed_titles_out_of_import),
                        supportingBadge = ignored.toString(),
                        destructive = ignored > 0,
                        enabled = ignored > 0,
                        shape = connectedPillShape(1, 2),
                        compact = true
                    )
                }
            }
        }
        CollapsibleTopBar(title = stringResource(R.string.media_settings_copy_media_accounts), subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.media_settings_screen_subtitle_search_accounts_and_sync),
            collapseFraction = header.collapseFraction, headerHeight = height, onBackClick = onBack)
    }
    if (showServer) {
        SettingsBottomSheet(stringResource(R.string.media_settings_copy_anime_manga_server), stringResource(R.string.media_settings_copy_use_a_jikan_v4_api_address_no_account_or_api_key_i), { showServer = false }) {
            Column(Modifier.fillMaxWidth().heightIn(max = 560.dp).verticalScroll(rememberScrollState()).imePadding().padding(bottom = 24.dp)) {
                JikanServerSettings(settings)
            }
        }
    }
}

@Composable
internal fun JikanServerSettings(settings: MediaProviderSettings) {
    val context = LocalContext.current
    var endpoint by rememberSaveable { mutableStateOf(settings.jikanUrl) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var saved by rememberSaveable { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val requester = remember { BringIntoViewRequester() }
    val keyboardBottom = WindowInsets.ime.getBottom(LocalDensity.current)
    LaunchedEffect(focused, keyboardBottom) { if (focused) requester.bringIntoView() }
    fun save() {
        try {
            settings.jikanUrl = endpoint
            endpoint = settings.jikanUrl
            saved = true
            error = null
            focus.clearFocus()
        } catch (failure: com.hanan_bhatti.cobalt.media.InvalidJikanUrl) {
            error = context.getString(when (failure.problem) {
                com.hanan_bhatti.cobalt.media.JikanUrlProblem.INVALID_URL -> R.string.jikan_url_invalid
                com.hanan_bhatti.cobalt.media.JikanUrlProblem.EXTRA_PARTS -> R.string.jikan_url_extra_parts
                com.hanan_bhatti.cobalt.media.JikanUrlProblem.HTTPS_REQUIRED -> R.string.jikan_url_https_required
            })
        }
    }
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(value = endpoint, onValueChange = { endpoint = it; error = null; saved = false },
                label = { Text(stringResource(R.string.media_settings_screen_server_url)) }, placeholder = { Text(MediaProviderSettings.DEFAULT_JIKAN) },
                supportingText = { Text(error ?: if (saved) stringResource(R.string.media_settings_copy_server_address_saved) else stringResource(R.string.media_settings_copy_use_a_jikan_v4_api_address_including_v4)) },
                isError = error != null, singleLine = true, shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { save() }),
                modifier = Modifier.fillMaxWidth().bringIntoViewRequester(requester).onFocusChanged { focused = it.isFocused })
            Button(onClick = { save() }, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(R.string.media_settings_screen_save_address)) }
            TextButton(onClick = { endpoint = MediaProviderSettings.DEFAULT_JIKAN; save() }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.media_settings_screen_use_default_server)) }
        }
    }
}
