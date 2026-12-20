package com.hanan_bhatti.cobalt.ui.screens.settings

import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import android.appwidget.AppWidgetManager
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.data.local.CustomFolderEntity
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.ui.viewmodel.CobaltViewModel
import com.hanan_bhatti.cobalt.util.displayTitle
import com.hanan_bhatti.cobalt.widget.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.hanan_bhatti.cobalt.ui.components.archive.FolderIcon
import com.hanan_bhatti.cobalt.ui.components.archive.FolderSearchField
import com.hanan_bhatti.cobalt.ui.components.archive.InlineNewFolderCreator
import com.hanan_bhatti.cobalt.ui.components.archive.folderPresetColors
import com.hanan_bhatti.cobalt.ui.components.archive.parseHexColor
import com.hanan_bhatti.cobalt.ui.components.notes.NoteSettingsPage
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsGroup
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsNavigationItem
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsSelectorItem
import com.hanan_bhatti.cobalt.ui.components.settings.FolioLivePreview
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsInfoLabel
import com.hanan_bhatti.cobalt.ui.components.settings.WidgetSetupMenu
import com.hanan_bhatti.cobalt.ui.components.settings.connectedPillShape
import com.hanan_bhatti.cobalt.ui.components.settings.settingsIconColors

private val configSaver = listSaver<FolioConfig, String>(
    save = { listOf(it.folderName.orEmpty(), it.colorHex.orEmpty(), it.order.name, it.removedFolder.orEmpty()) },
    restore = { FolioConfig(it[0].ifEmpty { null }, it[1].ifEmpty { null }, FolioOrder.valueOf(it[2]), it[3].ifEmpty { null }) }
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolioWidgetSettingsScreen(viewModel: CobaltViewModel, onNavigateBack: () -> Unit, configurationId: Int? = null, onConfigured: (() -> Unit)? = null) {
    val context = LocalContext.current
    val store = remember(context) { FolioConfigStore(context) }
    val scope = rememberCoroutineScope()
    val settingsWrites = remember { Mutex() }
    val inventory by viewModel.widgets.state.collectAsState()
    val activeIds = inventory.folioIds
    var creating by rememberSaveable { mutableStateOf(false) }
    var pendingPin by rememberSaveable { mutableStateOf(false) }
    var showFolders by rememberSaveable { mutableStateOf(false) }
    var showLauncherHelp by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var removeId by remember { mutableStateOf<Int?>(null) }
    var pinBefore by remember { mutableStateOf<List<Int>?>(null) }
    var preferredId by remember { mutableStateOf<Int?>(null) }
    var configOverrides by remember { mutableStateOf<Map<Int, FolioConfig>>(emptyMap()) }
    val folders by viewModel.customFolderEntities.collectAsState()
    val allItems by viewModel.folioItems.collectAsState()
    val typography by viewModel.settingsRepository.typographyPrefs.collectAsState()
    val theme by viewModel.settingsRepository.themeMode.collectAsState()
    val dynamic by viewModel.settingsRepository.dynamicColor.collectAsState()
    val pages = when {
        configurationId != null -> listOf(configurationId)
        creating -> listOf(-1)
        else -> activeIds
    }
    val latestPages by rememberUpdatedState(pages)
    val pager = rememberPagerState { latestPages.size.coerceAtLeast(1) }
    val selectedId = pages.getOrElse(pager.currentPage) { pages.firstOrNull() ?: -1 }
    val editing = configurationId != null || creating || activeIds.isNotEmpty()
    var activityConfig by rememberSaveable(configurationId, stateSaver = configSaver) { mutableStateOf(FolioConfig()) }
    var activityEdited by rememberSaveable(configurationId) { mutableStateOf(false) }
    val config = if (configurationId != null && activityEdited) activityConfig
        else configOverrides[selectedId] ?: inventory.folios[selectedId] ?: FolioConfig()
    val folder = folders.find { it.name == config.folderName }
    val lockedFolders by viewModel.lockedFolders.collectAsState()
    val lockedCategories by viewModel.lockedCategories.collectAsState()
    val widgetVisibleItems = remember(allItems, lockedFolders, lockedCategories) {
        allItems.filter { item ->
            com.hanan_bhatti.cobalt.data.repository.CobaltRepository.isVisibleOnExternalSurface(
                item, lockedFolders, lockedCategories
            )
        }
    }
    val selectedItems = remember(widgetVisibleItems, config, folder) { if (folder == null) emptyList() else FolioItems.select(widgetVisibleItems, config) }

    LaunchedEffect(pages) {
        if (pages.isNotEmpty()) {
            val target = preferredId?.let(pages::indexOf)?.takeIf { it >= 0 } ?: pager.currentPage.coerceAtMost(pages.lastIndex)
            pager.scrollToPage(target); preferredId = null
        }
    }
    LaunchedEffect(activeIds) {
        val before = pinBefore
        val added = if (before != null) activeIds.firstOrNull { it !in before } else null
        if (added != null) { preferredId = added; creating = false; pendingPin = false; pinBefore = null }
    }
    LaunchedEffect(inventory) {
        configOverrides = configOverrides.filter { (id, value) -> inventory.folios[id] != value && (id == -1 || id in activeIds) }
    }
    LaunchedEffect(pendingPin) { if (pendingPin) { delay(2_000); pendingPin = false } }
    fun change(updated: FolioConfig) {
        if (configurationId != null) { activityConfig = updated; activityEdited = true }
        else {
            val id = selectedId
            configOverrides = configOverrides + (id to updated)
            scope.launch {
                runCatching {
                    settingsWrites.withLock { withContext(Dispatchers.IO) {
                        if (id == -1) store.save(id, updated)
                        else {
                            check(id in FolioWidgetProvider.ids(context) && store.saveConfigured(id, updated)) { "Widget was removed" }
                            WidgetUpdater.update(context)
                        }
                    } }
                }.onFailure {
                    configOverrides = configOverrides - id
                    Toast.makeText(context, com.hanan_bhatti.cobalt.R.string.toast_widget_settings_screen_couldn_t_save_your_folio_try_again, Toast.LENGTH_LONG).show()
                }
            }
        }
    }
    NoteSettingsPage(title = stringResource(com.hanan_bhatti.cobalt.R.string.folio_widget_name), subtitle = stringResource(com.hanan_bhatti.cobalt.R.string.widget_settings_screen_subtitle_your_favorite_folder_within_reach), onBack = onNavigateBack, itemSpacing = 16.dp,
        actions = { if (configurationId == null && !creating && selectedId > 0) WidgetSetupMenu { removeId = selectedId } }) {
        item {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                if (editing) {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            HorizontalPager(state = pager, key = { latestPages.getOrNull(it) ?: "removed-$it" }, modifier = Modifier.fillMaxWidth()) { page ->
                                val id = latestPages.getOrNull(page) ?: return@HorizontalPager
                                val pageConfig = if (configurationId != null && activityEdited) activityConfig
                                    else configOverrides[id] ?: inventory.folios[id] ?: FolioConfig()
                                val pageFolder = folders.find { it.name == pageConfig.folderName }
                                val pageItems = remember(widgetVisibleItems, pageConfig, pageFolder) { if (pageFolder == null) emptyList() else FolioItems.select(widgetVisibleItems, pageConfig) }
                                Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp), contentAlignment = Alignment.Center) {
                                    FolioLivePreview(pageConfig, pageFolder, pageItems, typography, theme, dynamic,
                                        onChooseFolder = { showFolders = true }, onItem = { viewModel.openItemById(it.id) })
                                }
                            }
                            if (configurationId == null) {
                                if (pages.size > 1) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    pages.forEachIndexed { index, _ ->
                                        val width by animateDpAsState(if (index == pager.currentPage) 20.dp else 6.dp, label = "Folio page")
                                        val color by animateColorAsState(if (index == pager.currentPage) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, label = "Folio indicator")
                                        Box(Modifier.size(width, 6.dp).background(color, CircleShape).clickable { scope.launch { pager.animateScrollToPage(index) } })
                                    }
                                }
                            }
                    }
                    SettingsInfoLabel(stringResource(R.string.folio_customize_title), stringResource(R.string.folio_customize_help))
                    if (!creating && configurationId == null && activeIds.size > 1) Text(
                        stringResource(R.string.folio_pager, pager.currentPage + 1, activeIds.size), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    ExpressiveSettingsGroup {
                        ExpressiveSettingsNavigationItem(stringResource(com.hanan_bhatti.cobalt.R.string.nav_widget_settings_screen_folder), { showFolders = true }, subtitle = folder?.name ?: config.removedFolder?.let { stringResource(R.string.folio_removed_folder, it) } ?: stringResource(R.string.folio_choose_folder_help),
                            leadingIcon = {
                                val accent = settingsIconColors(R.drawable.ic_custom_folder_open)
                                Box(Modifier.size(40.dp).background(accent.first, CircleShape), contentAlignment = Alignment.Center) {
                                    FolderIcon(folder?.iconName, tint = accent.second)
                                }
                            }, trailingBadge = if (folder == null) androidx.compose.ui.res.stringResource(com.hanan_bhatti.cobalt.R.string.widget_folder_choose) else androidx.compose.ui.res.stringResource(com.hanan_bhatti.cobalt.R.string.widget_folder_change), shape = connectedPillShape(0, 3))
                        if (folder?.colorHex.isNullOrBlank()) {
                            val colorOptions = linkedMapOf("default" to stringResource(R.string.folio_gold))
                            for ((hex, label) in folderPresetColors) colorOptions[hex] = stringResource(label)
                            ExpressiveSettingsSelectorItem(stringResource(R.string.folio_color), colorOptions, config.colorHex ?: "default",
                                { change(config.copy(colorHex = it.takeUnless { key -> key == "default" })) }, description = stringResource(R.string.folio_color_help), shape = connectedPillShape(1, 3),
                                optionColor = { key -> parseHexColor(key.takeUnless { it == "default" }, com.hanan_bhatti.cobalt.ui.theme.FolioGold, FolioRenderer.isDark(context)) })
                        } else Surface(shape = connectedPillShape(1, 3), color = MaterialTheme.colorScheme.surfaceContainer) {
                            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(24.dp).background(parseHexColor(folder.colorHex, isDark = FolioRenderer.isDark(context)), CircleShape))
                                Column {
                                    Text(stringResource(R.string.widget_settings_screen_folder_color), style = MaterialTheme.typography.titleMedium)
                                    Text(stringResource(R.string.widget_settings_screen_folio_follows_this_folder_s_color), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        ExpressiveSettingsSelectorItem(stringResource(com.hanan_bhatti.cobalt.R.string.folio_item_order), FolioOrder.entries.associate { it.name to stringResource(it.labelRes) }, config.order.name,
                            { change(config.copy(order = FolioOrder.valueOf(it))) }, description = stringResource(R.string.folio_order_help), shape = connectedPillShape(2, 3))
                    }
                    if (folder != null && selectedItems.isEmpty()) Text(stringResource(R.string.widget_settings_screen_this_folder_is_empty_tap_the_widget_to_add_your_first_n),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(onClick = {
                        if (configurationId == null && !creating) { creating = true; preferredId = -1 }
                        else if (folder != null) {
                            saving = true
                            scope.launch {
                                runCatching {
                                    if (configurationId != null) {
                                        withContext(Dispatchers.IO) {
                                            check(configurationId in FolioWidgetProvider.ids(context)) { "Widget was removed" }
                                            store.save(configurationId, config)
                                        }
                                        WidgetUpdater.update(context); onConfigured?.invoke()
                                    } else {
                                        pendingPin = true; pinBefore = activeIds
                                        if (!withContext(Dispatchers.IO) { FolioWidgetProvider.requestPin(context, config, folder, selectedItems) }) {
                                            pendingPin = false; pinBefore = null; showLauncherHelp = true
                                        }
                                    }
                                }.onFailure { pendingPin = false; pinBefore = null; Toast.makeText(context, com.hanan_bhatti.cobalt.R.string.toast_widget_settings_screen_couldn_t_place_your_folio_try_again, Toast.LENGTH_LONG).show() }
                                saving = false
                            }
                        }
                    }, enabled = !saving && !pendingPin && (folder != null || configurationId == null && !creating), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text(if (configurationId != null) stringResource(R.string.widget_copy_save) else if (!creating) stringResource(R.string.widget_copy_add_another) else stringResource(R.string.widget_copy_add_home))
                    }
                    if (configurationId != null || creating) Text(
                        if (configurationId != null) stringResource(R.string.widget_copy_save_hint) else stringResource(R.string.widget_copy_placement_hint),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (configurationId == null && creating) TextButton(onClick = { creating = false }) { Text(stringResource(R.string.widget_settings_screen_cancel_new_widget)) }
                } else {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(24.dp)) {
                        FolioLivePreview(config, folder, selectedItems, typography, theme, dynamic,
                            onChooseFolder = { creating = true; preferredId = -1; showFolders = true }, onItem = { viewModel.openItemById(it.id) })
                        Button(onClick = { creating = true; preferredId = -1; showFolders = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                            Text(stringResource(R.string.widget_settings_screen_choose_a_folder))
                        }
                    }
                }
            }
        }
    }
    if (showFolders) FolioFolderPicker(folders, allItems, config.folderName, onDismiss = { showFolders = false },
        onSelect = { change(config.copy(folderName = it.name, removedFolder = null)); showFolders = false },
        onCreate = { name, icon -> viewModel.createFolder(name, iconName = icon) })
    removeId?.let { id ->
        AlertDialog(onDismissRequest = { removeId = null }, title = { Text(stringResource(R.string.widget_settings_screen_remove_this_folio_from_cobalt)) },
            text = { Text(stringResource(R.string.widget_settings_screen_remove_the_widget_from_your_home_screen_first_this_clea)) },
            confirmButton = { TextButton(onClick = {
                removeId = null
                scope.launch { withContext(Dispatchers.IO) { store.delete(id); FolioSnapshotStore(context).delete(id) }; viewModel.widgets.refresh() }
            }) { Text(stringResource(R.string.widget_settings_screen_remove_saved_folio)) } },
            dismissButton = { TextButton(onClick = { removeId = null }) { Text(stringResource(R.string.widget_settings_screen_keep_folio)) } })
    }
    if (showLauncherHelp) AlertDialog(onDismissRequest = { showLauncherHelp = false }, title = { Text(stringResource(R.string.widget_settings_screen_add_from_your_home_screen)) },
        text = { Text(stringResource(R.string.widget_settings_screen_long_press_an_empty_space_on_your_home_screen_open_widg)) },
        confirmButton = { TextButton(onClick = { showLauncherHelp = false }) { Text(stringResource(R.string.widget_settings_screen_got_it)) } })
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FolioFolderPicker(folders: List<CustomFolderEntity>, items: List<SavedItem>, selected: String?, onDismiss: () -> Unit, onSelect: (CustomFolderEntity) -> Unit, onCreate: (String, String) -> Unit) {
    var search by rememberSaveable { mutableStateOf("") }
    var creating by rememberSaveable { mutableStateOf(false) }
    var awaiting by rememberSaveable { mutableStateOf<String?>(null) }
    var createError by remember { mutableStateOf(false) }
    LaunchedEffect(folders, awaiting) { folders.find { it.name == awaiting }?.let { awaiting = null; onSelect(it) } }
    LaunchedEffect(awaiting) { if (awaiting != null) { delay(8_000); awaiting = null; createError = true } }
    val filtered = remember(folders, search) { folders.filter { it.name.contains(search, true) }.sortedBy { it.name.lowercase() } }
    val counts = remember(items) { items.filter { !it.isDeleted && !it.isArchived }.flatMap { it.folders }.groupingBy { it }.eachCount() }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))) {
        Column(Modifier.fillMaxWidth().imePadding().padding(horizontal = 16.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.widget_settings_screen_choose_folder), style = MaterialTheme.typography.titleLarge)
            FolderSearchField(search, { search = it })
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                items(filtered, key = { it.name }) { folder ->
                    Surface(onClick = { onSelect(folder) }, shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            FolderIcon(folder.iconName, tint = parseHexColor(folder.colorHex, MaterialTheme.colorScheme.primary, FolioRenderer.isDark(androidx.compose.ui.platform.LocalContext.current)))
                            Text(folder.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text((counts[folder.name] ?: 0).toString(), style = MaterialTheme.typography.labelMedium)
                            if (folder.name == selected) Icon(painterResource(R.drawable.ic_custom_check), androidx.compose.ui.res.stringResource(com.hanan_bhatti.cobalt.R.string.expressive_settings_components_a11y_selected), Modifier.size(20.dp))
                        }
                    }
                }
                if (filtered.isEmpty()) item { Text(if (folders.isEmpty()) stringResource(R.string.widget_copy_no_folders) else stringResource(R.string.widget_copy_no_matching_folders), Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium) }
            }
            if (awaiting != null) LinearProgressIndicator(Modifier.fillMaxWidth())
            else if (creating) InlineNewFolderCreator(onAddFolder = { name, icon -> awaiting = name; createError = false; onCreate(name, icon) }, onCancel = { creating = false }, existingFolders = folders.map { it.name })
            else TextButton(onClick = { creating = true }) { Icon(painterResource(R.drawable.ic_custom_add_folder), null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.widget_settings_screen_new_folder)) }
            if (createError) Text(stringResource(R.string.widget_settings_screen_couldn_t_create_the_folder_please_try_again), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
    }
}

