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

package com.hanan_bhatti.cobalt.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.data.model.CodeFontFamily
import com.hanan_bhatti.cobalt.data.model.TextFontFamily
import com.hanan_bhatti.cobalt.data.model.TypographyPrefs
import com.hanan_bhatti.cobalt.data.model.TypographyPreset
import com.hanan_bhatti.cobalt.ui.components.common.CollapsibleTopBar
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsGroup
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsSelectorItem
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsSwitchItem
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveTypographySliderItem
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsChoice
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsChoiceSheet
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsGroupLabel
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsIconBadge
import com.hanan_bhatti.cobalt.ui.components.settings.connectedPillShape
import com.hanan_bhatti.cobalt.ui.components.common.rememberCollapsibleTopBarState
import com.hanan_bhatti.cobalt.ui.theme.CobaltTypography
import com.hanan_bhatti.cobalt.ui.theme.resolveCodeFontFamily
import com.hanan_bhatti.cobalt.ui.theme.resolveTextFontFamily
import com.hanan_bhatti.cobalt.ui.viewmodel.CobaltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import com.hanan_bhatti.cobalt.ui.components.settings.TextFontsPreviewCard
import com.hanan_bhatti.cobalt.ui.components.settings.textFontsSettingsItems

/** A separate reading-settings route; NavHost owns predictive Back and its depth animation. */
@Composable
fun TextAndFontsSettingsScreen(
    viewModel: CobaltViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val storedPrefs by viewModel.typographyPrefs.collectAsState()
    var localPrefs by remember(storedPrefs) { mutableStateOf(storedPrefs) }
    val latestPrefs by rememberUpdatedState(localPrefs)
    val latestStoredPrefs by rememberUpdatedState(storedPrefs)

    // The preview updates immediately. Flush on leaving so a quick Back cannot lose the last edit.
    LaunchedEffect(localPrefs) {
        if (localPrefs != storedPrefs) {
            delay(150)
            viewModel.setTypographyPrefs(localPrefs)
        }
    }
    DisposableEffect(viewModel) {
        onDispose {
            if (latestPrefs != latestStoredPrefs) viewModel.setTypographyPrefs(latestPrefs)
        }
    }

    val liveTypography = remember(localPrefs) { CobaltTypography.fromPrefs(localPrefs) }
    val snackbarHost = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val resetMessage = stringResource(R.string.settings_reset_text_done)
    val undoLabel = stringResource(R.string.reset_typography_undo_action)
    val listState = rememberLazyListState()
    val topBarState = rememberCollapsibleTopBarState(listState, maxHeight = 160.dp)
    val topPadding = with(LocalDensity.current) { topBarState.heightPx.toDp() }
    val bottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    val updatePrefs: (TypographyPrefs) -> Unit = { prefs ->
        snackbarHost.currentSnackbarData?.dismiss()
        localPrefs = prefs
    }
    val resetPrefs: () -> Unit = {
        val beforeReset = localPrefs
        localPrefs = TypographyPrefs.DEFAULT
        viewModel.setTypographyPrefs(localPrefs)
        scope.launch {
            snackbarHost.currentSnackbarData?.dismiss()
            if (snackbarHost.showSnackbar(resetMessage, undoLabel, duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed) {
                localPrefs = beforeReset
                viewModel.setTypographyPrefs(beforeReset)
            }
        }
    }

    BoxWithConstraints(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (maxWidth >= 640.dp) {
            Column(Modifier.fillMaxSize()) {
                CollapsibleTopBar(
                    title = stringResource(R.string.text_fonts_title),
                    subtitle = stringResource(R.string.settings_fonts_subtitle),
                    collapseFraction = 0f,
                    headerHeight = 90.dp + WindowInsets.statusBars.asPaddingValues().calculateTopPadding(),
                    onBackClick = onNavigateBack
                )
                Row(
                    Modifier.fillMaxSize().padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(bottom = bottomPadding + 24.dp)
                    ) {
                        item { TextFontsPreviewCard(liveTypography) }
                    }
                    LazyColumn(
                        modifier = Modifier.weight(1.2f),
                        contentPadding = PaddingValues(bottom = bottomPadding + 24.dp),
                        verticalArrangement = Arrangement.spacedBy(24.dp)
                    ) {
                        textFontsSettingsItems(localPrefs, updatePrefs, resetPrefs)
                    }
                }
            }
        } else {
            Box(Modifier.fillMaxSize().nestedScroll(topBarState.nestedScrollConnection)) {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(top = topPadding + 12.dp, start = 20.dp, end = 20.dp, bottom = bottomPadding + 24.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp),
                    modifier = Modifier.fillMaxSize().testTag("text_fonts_settings_list")
                ) {
                    item(key = "reading_preview") { TextFontsPreviewCard(liveTypography) }
                    textFontsSettingsItems(localPrefs, updatePrefs, resetPrefs)
                }
                CollapsibleTopBar(
                    title = stringResource(R.string.text_fonts_title),
                    subtitle = stringResource(R.string.settings_fonts_subtitle),
                    collapseFraction = topBarState.collapseFraction,
                    headerHeight = topPadding,
                    onBackClick = onNavigateBack
                )
            }
        }
        SnackbarHost(snackbarHost, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = bottomPadding))
    }
}
