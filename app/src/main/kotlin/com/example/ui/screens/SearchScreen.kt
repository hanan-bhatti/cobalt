/*
 * Cobalt - A universal capture and personal knowledge archive
 * Copyright (C) 2026 Hanan Bhatti
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package com.example.ui.screens

import com.example.ui.labelResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import com.example.R
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import com.example.util.displayTitle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.example.data.model.SavedItem
import com.example.data.model.SavedItemType
import com.example.data.model.getBestImagePath
import com.example.ui.components.SearchFilterBottomSheet
import com.example.ui.components.SearchPill
import com.example.ui.components.SearchSortBottomSheet
import com.example.ui.components.horizontalFadingEdges
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.viewmodel.CobaltViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SearchScreen(
    viewModel: CobaltViewModel,
    onNavigateBack: () -> Unit,
    onItemClick: (SavedItem) -> Unit
) {
    val searchQuery by viewModel.searchQuery.collectAsState()
    val searchCandidates by viewModel.searchCandidates.collectAsState()
    val customFolders by viewModel.customFolders.collectAsState()
    val customFolderEntities by viewModel.customFolderEntities.collectAsState()
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("draft_prefs", android.content.Context.MODE_PRIVATE) }
    var historyList by remember { mutableStateOf(getSearchHistory(prefs)) }
    var filterState by remember { mutableStateOf(SearchFilterState()) }
    var showFilterSheet by remember { mutableStateOf(false) }
    var showSortSheet by remember { mutableStateOf(false) }
    val useMaterialNavBar by viewModel.useMaterialNavBar.collectAsState()
    val listBottomPadding = if (useMaterialNavBar) 168.dp else 100.dp
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val pillRowState = rememberLazyListState()

    BackHandler {
        viewModel.setSearchQuery("")
        onNavigateBack()
    }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.setSearchQuery("")
        }
    }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                SearchScreenOutlinedBar(
                    query = searchQuery,
                    focusRequester = focusRequester,
                    onQueryChange = { viewModel.setSearchQuery(it) },
                    onSubmit = {
                        if (searchQuery.isNotBlank()) {
                            addQueryToHistory(prefs, searchQuery)
                            historyList = getSearchHistory(prefs)
                        }
                        focusManager.clearFocus()
                    },
                    onClearOrDismiss = {
                        if (searchQuery.isNotEmpty()) {
                            viewModel.setSearchQuery("")
                        } else {
                            focusManager.clearFocus()
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            val displayItems = remember(searchCandidates, searchQuery, filterState) {
                applySearchFiltersAndSort(
                    items = searchCandidates.items,
                    fileMatchedIds = searchCandidates.fileMatchedIds,
                    query = searchQuery,
                    filter = filterState
                )
            }

            // Pill filter & sort strip
            LazyRow(
                state = pillRowState,
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalFadingEdges(lazyListState = pillRowState, fadeWidth = 24.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                item(key = "pill_filters") {
                    val activeCount = filterState.activeFilterCount
                    SearchPill(
                        label = if (activeCount > 0) {
                            stringResource(R.string.search_filters_pill_count, activeCount)
                        } else {
                            stringResource(R.string.search_filters_pill)
                        },
                        leadingIconRes = R.drawable.ic_custom_filter,
                        selected = activeCount > 0,
                        onClick = { showFilterSheet = true },
                        modifier = Modifier.testTag("search_filters_pill")
                    )
                }

                item(key = "pill_sort") {
                    val sortLabel = stringResource(filterState.sortOrder.labelResource)
                    SearchPill(
                        label = stringResource(R.string.search_sort_pill_prefix, sortLabel),
                        leadingIconRes = R.drawable.ic_custom_list,
                        trailingIconRes = R.drawable.ic_custom_chevron_down,
                        selected = filterState.sortOrder != SearchSortOrder.RELEVANCE,
                        onClick = { showSortSheet = true },
                        modifier = Modifier.testTag("search_sort_pill")
                    )
                }

                if (filterState.dateRange != SearchDateRange.ANY_TIME) {
                    item(key = "pill_active_date") {
                        SearchPill(
                            label = stringResource(filterState.dateRange.labelResource),
                            trailingIconRes = R.drawable.ic_custom_close,
                            selected = true,
                            onClick = { filterState = filterState.copy(dateRange = SearchDateRange.ANY_TIME) }
                        )
                    }
                }

                if (filterState.folderScope != SearchFolderScope.ALL) {
                    item(key = "pill_active_folder") {
                        val folderLabel = when (filterState.folderScope) {
                            SearchFolderScope.UNFILED -> stringResource(R.string.search_scope_unfiled)
                            SearchFolderScope.SPECIFIC -> filterState.selectedFolders.joinToString(", ")
                            SearchFolderScope.ALL -> ""
                        }
                        SearchPill(
                            label = folderLabel,
                            leadingIconRes = R.drawable.ic_custom_folder,
                            trailingIconRes = R.drawable.ic_custom_close,
                            selected = true,
                            onClick = {
                                filterState = filterState.copy(
                                    folderScope = SearchFolderScope.ALL,
                                    selectedFolders = emptySet()
                                )
                            }
                        )
                    }
                }

                if (filterState.includeArchived) {
                    item(key = "pill_active_archived") {
                        SearchPill(
                            label = stringResource(R.string.search_include_archived),
                            leadingIconRes = R.drawable.ic_custom_archive,
                            trailingIconRes = R.drawable.ic_custom_close,
                            selected = true,
                            onClick = { filterState = filterState.copy(includeArchived = false) }
                        )
                    }
                }

                if (filterState.matchScope != SearchMatchScope.ANYWHERE) {
                    item(key = "pill_active_match_scope") {
                        SearchPill(
                            label = stringResource(filterState.matchScope.labelResource),
                            trailingIconRes = R.drawable.ic_custom_close,
                            selected = true,
                            onClick = { filterState = filterState.copy(matchScope = SearchMatchScope.ANYWHERE) }
                        )
                    }
                }

                item(key = "pill_type_all") {
                    SearchPill(
                        label = stringResource(R.string.search_screen_all),
                        selected = filterState.selectedTypes.isEmpty(),
                        onClick = { filterState = filterState.copy(selectedTypes = emptySet()) }
                    )
                }

                items(SavedItemType.entries, key = { "pill_type_${it.name}" }) { type ->
                    val isSelected = type in filterState.selectedTypes
                    SearchPill(
                        label = stringResource(type.labelResource),
                        selected = isSelected,
                        onClick = {
                            val updated = if (isSelected) {
                                filterState.selectedTypes - type
                            } else {
                                filterState.selectedTypes + type
                            }
                            filterState = filterState.copy(selectedTypes = updated)
                        }
                    )
                }

                if (filterState.activeFilterCount > 0) {
                    item(key = "pill_reset") {
                        SearchPill(
                            label = stringResource(R.string.search_filters_reset),
                            selected = false,
                            onClick = { filterState = filterState.resetFiltersOnly() },
                            modifier = Modifier.testTag("search_reset_filters_pill")
                        )
                    }
                }
            }

            if (searchQuery.isEmpty()) {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = listBottomPadding),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (historyList.isNotEmpty()) {
                        item {
                            Text(
                                text = stringResource(R.string.search_screen_recent_searches),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                        items(historyList) { query ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        viewModel.setSearchQuery(query)
                                        focusManager.clearFocus()
                                    }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_custom_history),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(16.dp))
                                Text(
                                    text = query,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        }
                        item {
                            TextButton(
                                onClick = {
                                    clearSearchHistory(prefs)
                                    historyList = emptyList()
                                },
                                modifier = Modifier.padding(horizontal = 8.dp)
                            ) {
                                Text(stringResource(R.string.search_screen_clear_history))
                            }
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
                                thickness = 0.5.dp,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.search_screen_suggested_items),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                            )
                            Text(
                                text = pluralStringResource(R.plurals.search_result_count, displayItems.size, displayItems.size),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                            )
                        }
                    }

                    if (displayItems.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    com.example.ui.components.ExpressiveEmptyStateBadge(
                                        iconRes = R.drawable.ic_custom_search,
                                        polygon = MaterialShapes.SoftBurst,
                                        badgeSize = 76.dp,
                                        iconSize = 32.dp,
                                    )
                                    Spacer(modifier = Modifier.height(14.dp))
                                    Text(
                                        text = stringResource(
                                            if (filterState.activeFilterCount > 0) R.string.search_screen_no_results_found
                                            else R.string.search_screen_no_items_saved_yet
                                        ),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (filterState.activeFilterCount > 0) {
                                        Spacer(modifier = Modifier.height(12.dp))
                                        OutlinedButton(onClick = { filterState = filterState.resetFiltersOnly() }) {
                                            Text(stringResource(R.string.search_filters_clear_filters))
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        items(displayItems, key = { it.id }) { item ->
                            SearchItemRow(
                                item = item,
                                query = searchQuery,
                                matchScope = filterState.matchScope,
                                bodySnippets = searchCandidates.snippetsById,
                                onClick = { onItemClick(item) }
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 76.dp, end = 16.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
                                thickness = 0.5.dp
                            )
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = pluralStringResource(R.plurals.search_result_count, displayItems.size, displayItems.size),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                    if (filterState.activeFilterCount > 0) {
                        Text(
                            text = stringResource(R.string.search_filters_clear_filters),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.clickable { filterState = filterState.resetFiltersOnly() }
                        )
                    }
                }

                if (displayItems.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            com.example.ui.components.ExpressiveEmptyStateBadge(
                                iconRes = R.drawable.ic_custom_search,
                                polygon = MaterialShapes.SoftBurst,
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = stringResource(R.string.search_screen_no_results_found),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = stringResource(R.string.search_screen_try_adjusting_your_search_or_filters),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (filterState.activeFilterCount > 0) {
                                Spacer(modifier = Modifier.height(14.dp))
                                OutlinedButton(onClick = { filterState = filterState.resetFiltersOnly() }) {
                                    Text(stringResource(R.string.search_filters_clear_filters))
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = listBottomPadding), // For bottom nav spacing
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(displayItems, key = { it.id }) { item ->
                            SearchItemRow(
                                item = item,
                                query = searchQuery,
                                matchScope = filterState.matchScope,
                                bodySnippets = searchCandidates.snippetsById,
                                onClick = { onItemClick(item) },
                                modifier = Modifier.animateItem()
                            )
                            HorizontalDivider(
                                modifier = Modifier
                                    .padding(start = 76.dp, end = 16.dp)
                                    .animateItem(),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
                                thickness = 0.5.dp
                            )
                        }
                    }
                }
            }

            if (showFilterSheet) {
                SearchFilterBottomSheet(
                    filterState = filterState,
                    customFolders = customFolders,
                    customFolderEntities = customFolderEntities,
                    resultCount = displayItems.size,
                    onUpdateFilter = { filterState = it },
                    onReset = { filterState = SearchFilterState() },
                    onDismissRequest = { showFilterSheet = false }
                )
            }

            if (showSortSheet) {
                SearchSortBottomSheet(
                    selectedSort = filterState.sortOrder,
                    onSelectSort = { filterState = filterState.copy(sortOrder = it) },
                    onDismissRequest = { showSortSheet = false }
                )
            }
        }
    }
}

/**
 * Full-width outlined pill search bar matching the Home pull-to-search surface,
 * with a trailing cross action to clear text or dismiss focus.
 */
@Composable
private fun SearchScreenOutlinedBar(
    query: String,
    focusRequester: FocusRequester,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onClearOrDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val isDark = LocalIsDarkTheme.current
    var isFocused by remember { mutableStateOf(false) }
    val isHighlighted = isFocused || query.isNotEmpty()

    val activeProgress by animateFloatAsState(
        targetValue = if (isHighlighted) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 480f),
        label = "search_screen_bar_active"
    )
    val baseSurface = if (isDark) colors.surfaceContainerLow else colors.surfaceContainerLowest
    val containerColor = lerp(baseSurface, colors.surface, activeProgress)
    val borderColor by animateColorAsState(
        targetValue = if (isHighlighted) {
            colors.primary.copy(alpha = 0.9f)
        } else {
            colors.outlineVariant.copy(alpha = if (isDark) 0.72f else 0.9f)
        },
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 480f),
        label = "search_screen_border_color"
    )
    val borderWidth by animateDpAsState(
        targetValue = if (isHighlighted) 1.5.dp else 1.dp,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 500f),
        label = "search_screen_border_width"
    )
    val accentTint = lerp(colors.onSurfaceVariant, colors.primary, activeProgress)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(46.dp),
        shape = CircleShape,
        color = containerColor,
        contentColor = colors.onSurface,
        border = BorderStroke(borderWidth, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 15.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_custom_search),
                contentDescription = stringResource(R.string.search_screen_a11y_search),
                tint = accentTint,
                modifier = Modifier.size(18.dp)
            )

            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = colors.onSurface
                    ),
                    cursorBrush = SolidColor(colors.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 36.dp)
                        .focusRequester(focusRequester)
                        .onFocusChanged { isFocused = it.isFocused }
                        .testTag("search_input_overlay"),
                    decorationBox = { innerTextField ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (query.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.home_pull_search_bar_search_saved_items),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            innerTextField()
                        }
                    }
                )
            }

            AnimatedVisibility(
                visible = query.isNotEmpty() || isFocused,
                enter = fadeIn() + scaleIn(initialScale = 0.85f),
                exit = fadeOut() + scaleOut(targetScale = 0.85f)
            ) {
                IconButton(
                    onClick = onClearOrDismiss,
                    modifier = Modifier
                        .requiredSize(36.dp)
                        .testTag("clear_search_button")
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_custom_close),
                        contentDescription = stringResource(R.string.search_screen_a11y_clear_search),
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun SearchItemRow(
    item: SavedItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    query: String = "",
    matchScope: SearchMatchScope = SearchMatchScope.ANYWHERE,
    bodySnippets: Map<String, String> = emptyMap()
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left Icon / Thumbnail
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
            contentAlignment = Alignment.Center
        ) {
            when (item.type) {
                SavedItemType.IMAGE, SavedItemType.VIDEO -> {
                    AsyncImage(
                        model = item.getBestImagePath(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                SavedItemType.LINK -> {
                    if (!item.linkImage.isNullOrBlank()) {
                        AsyncImage(
                            model = item.linkImage,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_custom_link),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                SavedItemType.CODE -> {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_custom_code),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                SavedItemType.MEDIA -> {
                    val poster = item.getBestImagePath()
                    if (!poster.isNullOrBlank()) {
                        AsyncImage(
                            model = poster,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_custom_movie),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                SavedItemType.AUDIO -> {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_custom_voice),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                SavedItemType.TEXT -> {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_custom_text),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        val context = LocalContext.current

        // Center Content
        val highlightQuery = remember(query) { com.example.util.SearchQueryParser.parse(query).textQuery }
        Column(
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = highlightSearchTerms(
                    text = item.displayTitle(context),
                    query = highlightQuery,
                    highlightColor = MaterialTheme.colorScheme.primary
                ),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            val snippet = remember(item, query, matchScope, bodySnippets) {
                extractSearchSnippet(item, query, matchScope, bodySnippets)
            }

            if (snippet.isNotBlank()) {
                Text(
                    text = highlightSearchTerms(
                        text = snippet,
                        query = highlightQuery,
                        highlightColor = MaterialTheme.colorScheme.primary
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            // Meta info (Type • Date • Archived badge)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(item.type.labelResource),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                )
                Text(
                    text = " · ",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                )
                Text(
                    text = formatRelativeTime(item.timestamp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                )
                if (item.isArchived) {
                    Text(
                        text = " · ",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                    )
                    Text(
                        text = stringResource(R.string.search_badge_archived),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        // Right Arrow
        Icon(
            painter = painterResource(id = R.drawable.ic_custom_arrow_right),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
fun formatRelativeTime(timestamp: Long): String {
    val now = System.currentTimeMillis()
    val diff = now - timestamp
    val days = TimeUnit.MILLISECONDS.toDays(diff)
    val hours = TimeUnit.MILLISECONDS.toHours(diff)

    return when {
        days == 0L && hours == 0L -> stringResource(R.string.dock_just_now)
        days == 0L -> stringResource(R.string.dock_hours_ago, hours)
        days == 1L -> stringResource(R.string.search_yesterday)
        days < 7L -> stringResource(R.string.dock_days_ago, days)
        else -> {
            val sdf = SimpleDateFormat("MMM d", Locale.getDefault())
            sdf.format(Date(timestamp))
        }
    }
}
