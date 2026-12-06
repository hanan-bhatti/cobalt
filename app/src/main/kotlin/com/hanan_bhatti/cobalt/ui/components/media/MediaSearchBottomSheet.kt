package com.hanan_bhatti.cobalt.ui.components.media

import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.data.remote.MediaSearchResultItem
import com.hanan_bhatti.cobalt.ui.viewmodel.CobaltViewModel
import kotlinx.coroutines.delay
import java.util.Locale
import com.hanan_bhatti.cobalt.ui.components.common.AppFeedbackBanner

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MediaSearchBottomSheet(viewModel: CobaltViewModel) {
    val showSheet by viewModel.showMediaSearchBottomSheet.collectAsState()
    if (!showSheet) return

    val searchResults by viewModel.mediaSearchResults.collectAsState()
    val isSearchingMedia by viewModel.isSearchingMedia.collectAsState()
    var searchQuery by remember { mutableStateOf("") }
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
    )

    LaunchedEffect(searchQuery) {
        delay(350)
        viewModel.searchMedia(searchQuery)
    }

    ModalBottomSheet(
        onDismissRequest = { viewModel.closeMediaSearchSheet() },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            val userFeedback by viewModel.userFeedback.collectAsState()
            if (userFeedback != null) {
                AppFeedbackBanner(
                    feedbackMessage = userFeedback,
                    onDismiss = { viewModel.dismissFeedback() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                )
            }

            // Header Row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
            ) {
                Text(
                    text = stringResource(R.string.media_search_bottom_sheet_search_movies_tv_anime),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { viewModel.closeMediaSearchSheet() }) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_custom_close),
                        contentDescription = stringResource(R.string.common_close)
                    )
                }
            }

            // Minimal Search Input Text Field
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(stringResource(R.string.media_search_bottom_sheet_search_title)) },
                leadingIcon = {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_custom_search),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_custom_close),
                                contentDescription = stringResource(R.string.media_search_bottom_sheet_a11y_clear),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.15f),
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.1f)
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Wavy Loading Indicator or Results List
            if (isSearchingMedia) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularWavyProgressIndicator(
                        modifier = Modifier.size(48.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }
            } else if (searchResults.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (searchQuery.isBlank()) {
                            stringResource(R.string.media_search_start_hint)
                        } else {
                            stringResource(R.string.media_search_no_results_hint)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )
                }
            } else {
                val allItems by viewModel.allItems.collectAsState()
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = 32.dp)
                ) {
                    items(searchResults, key = { it.id }) { item ->
                        val existingSavedItem = remember(item, allItems) {
                            allItems.firstOrNull { existing ->
                                existing.type == com.hanan_bhatti.cobalt.data.model.SavedItemType.MEDIA && (
                                    (item.tmdbId != null && existing.tmdbId == item.tmdbId) ||
                                    (item.traktId != null && existing.traktId == item.traktId) ||
                                    (!item.imdbId.isNullOrBlank() && existing.imdbId == item.imdbId) ||
                                    existing.id == item.id
                                )
                            }
                        }
                        MediaSearchResultCard(
                            item = item,
                            existingSavedItem = existingSavedItem,
                            onSave = { status ->
                                viewModel.saveMediaItem(item, watchStatus = status)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MediaSearchResultCard(
    item: MediaSearchResultItem,
    onSave: (watchStatus: String) -> Unit,
    existingSavedItem: com.hanan_bhatti.cobalt.data.model.SavedItem? = null,
    modifier: Modifier = Modifier
) {
    var isExpanded by remember { mutableStateOf(false) }
    var expandedStatusMenu by remember { mutableStateOf(false) }
    val watchStatusOptions = listOf("Plan to Watch", "Watching", "Completed", "Dropped")

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        modifier = modifier
            .fillMaxWidth()
            .clickable { isExpanded = !isExpanded }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                // Poster thumbnail
                if (!item.posterUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = item.posterUrl,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(width = 70.dp, height = 100.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(width = 70.dp, height = 100.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_custom_movie),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                // Main Info Column
                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    // Header Row: Media type badge + Year + Rating
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val formattedType = com.hanan_bhatti.cobalt.media.mediaTypeLabel(LocalContext.current, item.mediaType)
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ) {
                            Text(
                                text = formattedType,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }

                        if (existingSavedItem != null) {
                            val inTrash = existingSavedItem.isDeleted
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (inTrash) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = if (inTrash) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer
                            ) {
                                Text(
                                    text = if (inTrash) stringResource(R.string.media_search_in_trash) else stringResource(R.string.media_search_in_library),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        if (!item.releaseYear.isNullOrBlank()) {
                            Text(
                                text = item.releaseYear,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (item.rating != null && item.rating > 0.0) {
                            Text(
                                text = stringResource(R.string.media_rating_search_star, item.rating),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = com.hanan_bhatti.cobalt.ui.theme.StarGold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    // Title
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = if (isExpanded) 4 else 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (!item.overview.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = item.overview,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = if (isExpanded) 10 else 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Save Action Button with Dropdown Menu
                Box {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (existingSavedItem != null && !existingSavedItem.isDeleted) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.height(36.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_custom_check),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(stringResource(R.string.media_search_bottom_sheet_saved), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                }
                            }
                        } else {
                            val inTrash = existingSavedItem?.isDeleted == true
                            Button(
                                onClick = { onSave(if (inTrash) (existingSavedItem.watchStatus ?: "Plan to Watch") else "Plan to Watch") },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (inTrash) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                                    contentColor = if (inTrash) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onPrimary
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                shape = RoundedCornerShape(topStart = 10.dp, bottomStart = 10.dp, topEnd = 0.dp, bottomEnd = 0.dp),
                                modifier = Modifier.height(36.dp)
                            ) {
                                Text(if (inTrash) stringResource(R.string.trash_restore) else stringResource(R.string.capture_save), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = { expandedStatusMenu = true },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (inTrash) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                                    contentColor = if (inTrash) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onPrimary
                                ),
                                contentPadding = PaddingValues(horizontal = 4.dp),
                                shape = RoundedCornerShape(topStart = 0.dp, bottomStart = 0.dp, topEnd = 10.dp, bottomEnd = 10.dp),
                                modifier = Modifier.height(36.dp).width(28.dp)
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_custom_chevron_down),
                                    contentDescription = stringResource(R.string.media_search_bottom_sheet_a11y_select_status),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    DropdownMenu(
                        expanded = expandedStatusMenu,
                        onDismissRequest = { expandedStatusMenu = false }
                    ) {
                        watchStatusOptions.forEach { status ->
                            DropdownMenuItem(
                                text = { Text(com.hanan_bhatti.cobalt.media.mediaStatusLabel(LocalContext.current, status, item.mediaType)) },
                                onClick = {
                                    expandedStatusMenu = false
                                    onSave(status)
                                }
                            )
                        }
                    }
                }
            }

            // Expanded Backdrop & Additional Metadata Preview
            if (isExpanded) {
                Spacer(modifier = Modifier.height(12.dp))

                if (!item.backdropUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = item.backdropUrl,
                        contentDescription = stringResource(com.hanan_bhatti.cobalt.R.string.a11y_media_backdrop, item.title),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(130.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }

                if (item.genres.isNotEmpty()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(item.genres) { genre ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                            ) {
                                Text(
                                    text = genre,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
