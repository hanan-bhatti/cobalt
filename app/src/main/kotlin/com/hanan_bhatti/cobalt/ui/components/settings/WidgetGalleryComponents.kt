package com.hanan_bhatti.cobalt.ui.components.settings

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
import com.hanan_bhatti.cobalt.ui.components.common.SkeletonBox

private data class WidgetDesign(val titleRes: Int, val subtitleRes: Int, val icon: Int, val available: Boolean = false)

@Composable
fun WidgetGalleryList(viewModel: CobaltViewModel, onOpenFolio: () -> Unit, onOpenScreening: () -> Unit) {
    val context = LocalContext.current
    val inventory by viewModel.widgets.state.collectAsState()
    val folders by viewModel.customFolderEntities.collectAsState()
    val items by viewModel.folioItems.collectAsState()
    val typography by viewModel.settingsRepository.typographyPrefs.collectAsState()
    val theme by viewModel.settingsRepository.themeMode.collectAsState()
    val dynamic by viewModel.settingsRepository.dynamicColor.collectAsState()
    val screening by viewModel.screening.state.collectAsState()
    val folioConfig = inventory.folioIds.firstOrNull()?.let { inventory.folios[it] } ?: inventory.folios[-1] ?: FolioConfig()
    val folder = folders.find { it.name == folioConfig.folderName }
    val folioItems = remember(items, folioConfig) { FolioItems.select(items, folioConfig) }
    val screeningId = inventory.screeningIds.firstOrNull() ?: -1
    val savedScreening = inventory.screenings[screeningId] ?: ScreeningWidgetEntry()
    val screeningEntry = remember(savedScreening, screening.insights, screening.ready) {
        if (screening.ready) ScreeningWidgetSelection.update(context, savedScreening, screening.insights.ranked, screeningId,
            com.hanan_bhatti.cobalt.media.recommendation.ScreeningSchedule.day(System.currentTimeMillis())) else savedScreening
    }
    val available = listOf(
        WidgetDesign(R.string.folio_widget_name, R.string.widget_gallery_pocket_folio_subtitle, R.drawable.ic_custom_folder_open, true),
        WidgetDesign(R.string.screening_widget_name, R.string.widget_gallery_screening_card_subtitle, R.drawable.ic_custom_movie, true)
    )
    val upcoming = listOf(
        WidgetDesign(R.string.widget_gallery_capture_ticket, R.string.widget_gallery_capture_ticket_subtitle, R.drawable.ic_widget_capture),
        WidgetDesign(R.string.widget_gallery_archive_window, R.string.widget_gallery_archive_window_subtitle, R.drawable.ic_widget_archive),
        WidgetDesign(R.string.widget_gallery_focus_page, R.string.widget_gallery_focus_page_subtitle, R.drawable.ic_widget_focus_note)
    )
    Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
        Column {
            SettingsGroupLabel(stringResource(com.hanan_bhatti.cobalt.R.string.widget_settings_screen_section_available_widgets))
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                available.forEach { design ->
                    val action = if (design.titleRes == R.string.folio_widget_name) onOpenFolio else onOpenScreening
                    Surface(onClick = action, shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                        Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(20.dp)) {
                            if (design.titleRes == R.string.folio_widget_name) {
                                FolioLivePreview(folioConfig, folder, folioItems, typography, theme, dynamic,
                                    onChooseFolder = {}, onItem = {}, interactive = false)
                            } else ScreeningGalleryPreview(screeningEntry)
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(stringResource(design.titleRes), style = MaterialTheme.typography.titleLarge, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                                Text(stringResource(design.subtitleRes), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                            }
                        }
                    }
                }
            }
        }
        Column {
            SettingsGroupLabel(stringResource(com.hanan_bhatti.cobalt.R.string.widget_settings_screen_section_coming_soon))
            Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    upcoming.forEach { design ->
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            SettingsIconBadge(design.icon)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(stringResource(design.titleRes), style = MaterialTheme.typography.titleMedium)
                                Text(stringResource(design.subtitleRes), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}


@Composable
internal fun FolioLivePreview(config: FolioConfig, folder: CustomFolderEntity?, items: List<SavedItem>, typography: Any, theme: String, dynamic: Boolean, onChooseFolder: () -> Unit, onItem: (SavedItem) -> Unit, interactive: Boolean = true) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current.density
    val colors = MaterialTheme.colorScheme
    val bitmap = remember(config, folder, items, typography, theme, dynamic, colors, configuration.fontScale, configuration.uiMode, density) {
        FolioRenderer.render(context, config, folder, items, (316 * density).toInt(), (248 * density).toInt(), colors = colors, drawItems = false).asImageBitmap()
    }
    BoxWithConstraints(Modifier.widthIn(max = 316.dp).fillMaxWidth().aspectRatio(316f / 248f)) {
        Image(bitmap, null, Modifier.fillMaxSize())
        val previewDescription = if (folder == null) {
            stringResource(R.string.folio_preview_description)
        } else {
            pluralStringResource(R.plurals.folio_preview_folder, items.size, folder.name, items.size)
        }
        Box(Modifier.fillMaxSize().then(if (interactive) Modifier.clickable(onClick = onChooseFolder) else Modifier)
            .semantics { contentDescription = previewDescription })
        val previewItems = items.take(5)
        var previewRows by remember(previewItems, colors, configuration.fontScale, typography) {
            mutableStateOf<List<Pair<SavedItem, androidx.compose.ui.graphics.ImageBitmap>>>(emptyList())
        }
        LaunchedEffect(previewItems, colors, configuration.fontScale, typography) {
            previewRows = withContext(Dispatchers.IO) {
                FolioRows.prepare(context, previewItems)
                previewItems.map { it to FolioRows.render(context, it, (280 * density).toInt().coerceIn(100, 560), colors).asImageBitmap() }
            }
        }
        if (folder != null && previewItems.isNotEmpty()) {
            LazyColumn(Modifier.offset(x = maxWidth * (18f / 316), y = maxHeight * (88f / 248))
                .size(maxWidth * (280f / 316), maxHeight * (108f / 248)), userScrollEnabled = interactive) {
                items(previewRows, key = { it.first.id }) { (item, row) ->
                    Image(row, contentDescription = listOf(item.displayTitle(context), FolioRows.excerpt(item)).filter { it.isNotBlank() }.joinToString(". "),
                        modifier = Modifier.fillMaxWidth().aspectRatio(280f / 56f).then(if (interactive) Modifier.clickable { onItem(item) } else Modifier))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)

@Composable
internal fun ScreeningGalleryPreview(entry: ScreeningWidgetEntry) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current.density
    var bitmap by remember { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    LaunchedEffect(entry, colors, density) {
        bitmap = withContext(Dispatchers.IO) {
            val width = (336 * density).toInt().coerceIn(1, 900)
            ScreeningRenderer.render(context, entry, width, (width * 264f / 336).toInt().coerceAtLeast(1),
                artwork = ScreeningArtworkCache.cached(context, entry.pick?.artwork), colors = colors).asImageBitmap()
        }
    }
    Box(Modifier.widthIn(max = 336.dp).fillMaxWidth().aspectRatio(336f / 264f), contentAlignment = Alignment.Center) {
        bitmap?.let { Image(it, stringResource(R.string.widget_copy_screening_preview), Modifier.fillMaxSize()) }
            ?: SkeletonBox(Modifier.fillMaxSize(), RoundedCornerShape(28.dp))
    }
}
