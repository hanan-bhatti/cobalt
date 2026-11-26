package com.example.ui.screens

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.repository.SettingsRepository
import com.example.ui.components.*
import com.example.ui.viewmodel.CobaltViewModel
import com.example.util.HapticManager
import com.example.utils.DevicePerformance
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun AppearanceSettingsScreen(viewModel: CobaltViewModel, onNavigateBack: () -> Unit, onNavigateToTextFonts: () -> Unit) {
    val repository = viewModel.settingsRepository
    val themeMode by repository.themeMode.collectAsState()
    val dynamicColor by repository.dynamicColor.collectAsState()
    val archiveCardStyle by repository.archiveCardStyle.collectAsState()
    val hiddenRecents by repository.hideRecents.collectAsState()
    val hideSearchInBottomBar by repository.hideSearchInBottomBar.collectAsState()
    val typography by viewModel.typographyPrefs.collectAsState()
    val forceDisableBlur by viewModel.forceDisableBlur.collectAsState()
    val blurRadius by viewModel.blurRadius.collectAsState()
    val blurOpacity by viewModel.blurOpacity.collectAsState()
    val context = LocalContext.current
    val canUseBlur = remember(context) { DevicePerformance.isDeviceCapableOfBlur(context) }
    var haptics by remember { mutableStateOf(HapticManager.isHapticsEnabled(context)) }
    var showBlurSheet by rememberSaveable { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val topBarState = rememberCollapsibleTopBarState(listState, maxHeight = 160.dp)
    val topPadding = with(LocalDensity.current) { topBarState.heightPx.toDp() }
    val bottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val themeTitle = stringResource(R.string.settings_app_theme)
    val themeDescription = stringResource(R.string.settings_app_theme_sheet_description)
    val themeChoices = listOf(
        SettingsChoice("System Default", stringResource(R.string.settings_theme_system), stringResource(R.string.settings_theme_system_description), R.drawable.ic_settings_system),
        SettingsChoice("Light", stringResource(R.string.settings_theme_light), stringResource(R.string.settings_theme_light_description), R.drawable.ic_settings_sun),
        SettingsChoice("Dark", stringResource(R.string.settings_theme_dark), stringResource(R.string.settings_theme_dark_description), R.drawable.ic_settings_moon)
    )

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).nestedScroll(topBarState.nestedScrollConnection)) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(top = topPadding + 12.dp, start = 20.dp, end = 20.dp, bottom = bottomPadding + 24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
            modifier = Modifier.fillMaxSize().testTag("appearance_settings_list")
        ) {
            item(key = "theme_colors") {
                SettingsGroupLabel(stringResource(R.string.settings_theme_colors))
                val count = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 2 else 1
                ExpressiveSettingsGroup {
                    ExpressiveSettingsSelectorItem(
                        title = themeTitle,
                        description = stringResource(R.string.settings_app_theme_summary),
                        options = themeChoices.associate { it.key to it.label },
                        selectedKey = themeMode,
                        onSelectionChanged = repository::setThemeMode,
                        leadingIcon = { SettingsIconBadge(R.drawable.ic_settings_theme) },
                        shape = connectedPillShape(0, count),
                        compact = true,
                        sheetContent = { dismiss -> SettingsChoiceSheet(themeTitle, themeDescription, themeChoices, themeMode, repository::setThemeMode, dismiss) }
                    )
                    if (count == 2) {
                        ExpressiveSettingsSwitchItem(
                            title = stringResource(R.string.settings_wallpaper_colors),
                            subtitle = stringResource(R.string.settings_wallpaper_colors_description),
                            checked = dynamicColor,
                            onCheckedChange = repository::setDynamicColor,
                            shape = connectedPillShape(1, count), compact = true
                        )
                    }
                }
            }
            item(key = "card_layout") {
                SettingsGroupLabel(stringResource(R.string.settings_archive_card_style))
                val cardStyleTitle = stringResource(R.string.settings_archive_card_style)
                val cardStyleDescription = stringResource(R.string.settings_archive_card_style_sheet_description)
                val cardStyleChoices = listOf(
                    SettingsChoice(
                        key = SettingsRepository.CARD_STYLE_EDITORIAL,
                        label = stringResource(R.string.settings_card_style_editorial),
                        description = stringResource(R.string.settings_card_style_editorial_description),
                        icon = null
                    ),
                    SettingsChoice(
                        key = SettingsRepository.CARD_STYLE_CLASSIC,
                        label = stringResource(R.string.settings_card_style_classic),
                        description = stringResource(R.string.settings_card_style_classic_description),
                        icon = null
                    )
                )
                ExpressiveSettingsGroup {
                    ExpressiveSettingsSelectorItem(
                        title = cardStyleTitle,
                        description = stringResource(R.string.settings_archive_card_style_summary),
                        options = cardStyleChoices.associate { it.key to it.label },
                        selectedKey = archiveCardStyle,
                        onSelectionChanged = repository::setArchiveCardStyle,
                        leadingIcon = null,
                        shape = RoundedCornerShape(24.dp),
                        compact = true,
                        sheetContent = { dismiss ->
                            CardLayoutStyleSheet(
                                title = cardStyleTitle,
                                description = cardStyleDescription,
                                choices = cardStyleChoices,
                                selectedKey = archiveCardStyle,
                                onSelectionChanged = repository::setArchiveCardStyle,
                                onDismiss = dismiss
                            )
                        }
                    )
                }
            }
            item(key = "text_surfaces") {
                SettingsGroupLabel(stringResource(R.string.settings_reading_surfaces))
                ExpressiveSettingsGroup {
                    ExpressiveSettingsNavigationItem(
                        title = stringResource(R.string.text_fonts_title),
                        subtitle = stringResource(R.string.settings_text_fonts_summary),
                        trailingBadge = stringResource(R.string.settings_font_size_value, if (typography.useCustomFont) typography.fontSize else 16),
                        leadingIcon = { SettingsIconBadge(R.drawable.ic_settings_font) },
                        onClick = onNavigateToTextFonts,
                        shape = connectedPillShape(0, 2), compact = true
                    )
                    ExpressiveSettingsNavigationItem(
                        title = stringResource(R.string.settings_blur),
                        subtitle = if (canUseBlur) stringResource(R.string.settings_blur_summary) else stringResource(R.string.settings_blur_unavailable),
                        trailingBadge = stringResource(if (canUseBlur && !forceDisableBlur) R.string.settings_on else R.string.settings_off),
                        leadingIcon = { SettingsIconBadge(R.drawable.ic_settings_blur) },
                        onClick = { showBlurSheet = true },
                        shape = connectedPillShape(1, 2), compact = true
                    )
                }
            }
            item(key = "interaction_privacy") {
                SettingsGroupLabel(stringResource(R.string.settings_interaction_privacy))
                ExpressiveSettingsGroup {
                    FloatingScrollbarSettingsItem(viewModel, shape = connectedPillShape(0, 3), compact = true)
                    ExpressiveSettingsSwitchItem(
                        title = stringResource(R.string.settings_haptics),
                        subtitle = stringResource(R.string.settings_haptics_description),
                        checked = haptics,
                        onCheckedChange = {
                            haptics = it
                            HapticManager.setHapticsEnabled(context, it)
                            if (it) HapticManager.performSuccess(context)
                        },
                        shape = connectedPillShape(1, 3), compact = true
                    )
                    ExpressiveSettingsSwitchItem(
                        title = stringResource(R.string.settings_screen_privacy),
                        subtitle = stringResource(R.string.settings_screen_privacy_description),
                        checked = hiddenRecents,
                        onCheckedChange = repository::setHideRecents,
                        shape = connectedPillShape(2, 3), compact = true
                    )
                }
            }
            item(key = "navigation_bar") {
                SettingsGroupLabel("Navigation")
                ExpressiveSettingsGroup {
                    ExpressiveSettingsSwitchItem(
                        title = stringResource(R.string.appearance_hide_search_tab),
                        subtitle = stringResource(R.string.appearance_hide_search_tab_hint),
                        checked = hideSearchInBottomBar,
                        onCheckedChange = repository::setHideSearchInBottomBar,
                        shape = RoundedCornerShape(24.dp),
                        compact = true
                    )
                }
            }
        }
        CollapsibleCommonTopBar(
            title = stringResource(R.string.settings_appearance),
            subtitle = stringResource(R.string.settings_appearance_subtitle),
            collapseFraction = topBarState.collapseFraction,
            headerHeight = topPadding,
            onBackClick = onNavigateBack
        )
    }
    if (showBlurSheet) {
        SettingsBottomSheet(stringResource(R.string.settings_blur), stringResource(R.string.settings_blur_sheet_description), { showBlurSheet = false }) {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 560.dp).verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ExpressiveSettingsSwitchItem(
                    title = stringResource(R.string.settings_enable_blur),
                    subtitle = stringResource(if (canUseBlur) R.string.settings_enable_blur_description else R.string.settings_blur_unavailable),
                    checked = canUseBlur && !forceDisableBlur,
                    enabled = canUseBlur,
                    onCheckedChange = { viewModel.setForceDisableBlur(!it) }, compact = true
                )
                if (canUseBlur && !forceDisableBlur) {
                    ExpressiveTypographySliderItem(
                        title = stringResource(R.string.settings_blur_softness),
                        value = blurRadius.toFloat(), valueDisplay = stringResource(R.string.settings_dp_value, blurRadius),
                        valueRange = 5f..50f,
                        onValueChange = { viewModel.setBlurRadius(it.roundToInt()) },
                        leadingIcon = { Icon(painterResource(R.drawable.ic_settings_blur), null, tint = MaterialTheme.colorScheme.onPrimaryContainer) },
                        compact = true
                    )
                    ExpressiveTypographySliderItem(
                        title = stringResource(R.string.settings_tint_strength),
                        value = blurOpacity, valueDisplay = stringResource(R.string.settings_code_percent_value, (blurOpacity * 100).roundToInt()),
                        valueRange = 0.05f.. 0.8f,
                        onValueChange = viewModel::setBlurOpacity,
                        leadingIcon = { Icon(painterResource(R.drawable.ic_settings_blur), null, tint = MaterialTheme.colorScheme.onPrimaryContainer) },
                        compact = true
                    )
                    val currentGuidance = blurAppearanceGuidance(blurRadius, blurOpacity)
                    var displayedGuidance by remember { mutableIntStateOf(currentGuidance) }
                    LaunchedEffect(currentGuidance) {
                        delay(200)
                        displayedGuidance = currentGuidance
                    }
                    androidx.compose.material3.Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 88.dp)
                    ) {
                        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            Icon(painterResource(R.drawable.ic_custom_info), null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            Text(
                                stringResource(displayedGuidance), style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f).testTag("blur_value_guidance").semantics { liveRegion = LiveRegionMode.Polite }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardLayoutStyleSheet(
    title: String,
    description: String,
    choices: List<SettingsChoice>,
    selectedKey: String,
    onSelectionChanged: (String) -> Unit,
    onDismiss: () -> Unit
) {
    SettingsBottomSheet(title = title, description = description, onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            val isEditorial = selectedKey == SettingsRepository.CARD_STYLE_EDITORIAL
            val isDark = com.example.ui.theme.LocalIsDarkTheme.current

            // Wireframe skeleton preview matching the active Home list design (curly lines, zero icons)
            Surface(
                color = if (isEditorial) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.surfaceContainerLowest,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isEditorial) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Copper day chapter header wireframe
                        Box(
                            modifier = Modifier
                                .padding(start = 14.dp, top = 11.dp, bottom = 5.dp)
                                .width(42.dp)
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.85f))
                        )

                        WireframeEditorialListRow(
                            hasMedia = true,
                            isDark = isDark,
                            titleWidthFraction = 0.78f,
                            bodyWidthFraction = 0.92f,
                            showBottomDivider = true
                        )

                        WireframeEditorialListRow(
                            hasMedia = false,
                            isDark = isDark,
                            titleWidthFraction = 0.68f,
                            bodyWidthFraction = 0.84f,
                            showBottomDivider = false
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WireframeListCard(
                            titleWidthFraction = 0.74f,
                            bodyWidthFraction = 0.88f
                        )
                        WireframeListCard(
                            titleWidthFraction = 0.58f,
                            bodyWidthFraction = 0.78f
                        )
                    }
                }
            }

            // Options list (Editorial vs Classic) - clean typography, no icons
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                choices.forEach { choice ->
                    val isSelected = choice.key == selectedKey
                    val foreground = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                    Surface(
                        onClick = {
                            onSelectionChanged(choice.key)
                            onDismiss()
                        },
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { selected = isSelected }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 64.dp)
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    choice.label,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = foreground
                                )
                                choice.description?.let {
                                    Text(
                                        it,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (isSelected) foreground else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (isSelected) {
                                Icon(
                                    painterResource(R.drawable.ic_custom_check),
                                    contentDescription = null,
                                    tint = foreground,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WireframeEditorialListRow(
    hasMedia: Boolean,
    isDark: Boolean,
    titleWidthFraction: Float,
    bodyWidthFraction: Float,
    showBottomDivider: Boolean
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(
                        start = 14.dp,
                        end = if (hasMedia) 10.dp else 14.dp,
                        top = 10.dp,
                        bottom = 11.dp
                    ),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (hasMedia) {
                    WireframeCurlyLine(
                        modifier = Modifier
                            .fillMaxWidth(titleWidthFraction)
                            .height(10.dp),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
                        strokeWidth = 2.dp,
                        waveLength = 8.dp,
                        waveAmplitude = 2.dp
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        WireframeCurlyLine(
                            modifier = Modifier
                                .fillMaxWidth(titleWidthFraction)
                                .height(10.dp),
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
                            strokeWidth = 2.dp,
                            waveLength = 8.dp,
                            waveAmplitude = 2.dp
                        )
                        WireframeDatePillSkeleton(overMedia = false, isDark = isDark)
                    }
                }

                WireframeCurlyLine(
                    modifier = Modifier
                        .fillMaxWidth(bodyWidthFraction)
                        .height(8.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f),
                    strokeWidth = 1.5.dp,
                    waveLength = 7.dp,
                    waveAmplitude = 1.75.dp
                )

                WireframeCurlyLine(
                    modifier = Modifier
                        .fillMaxWidth(0.34f)
                        .height(7.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                    strokeWidth = 1.5.dp,
                    waveLength = 7.dp,
                    waveAmplitude = 1.5.dp
                )
            }

            if (hasMedia) {
                Box(
                    modifier = Modifier
                        .width(72.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                ) {
                    WireframeDatePillSkeleton(
                        overMedia = true,
                        isDark = isDark,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 6.dp, end = 6.dp)
                    )
                }
            }
        }

        if (showBottomDivider) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
            ) {
                Spacer(modifier = Modifier.width(14.dp))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f))
                )
                if (hasMedia) {
                    Box(
                        modifier = Modifier
                            .width(72.dp)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.background)
                    )
                }
            }
        }
    }
}

@Composable
private fun WireframeDatePillSkeleton(
    overMedia: Boolean,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val bgColor = when {
        overMedia -> Color(0xB8141210)
        isDark -> Color(0xFF231F1C)
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val borderColor = if (overMedia) {
        Color.White.copy(alpha = 0.24f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)
    }
    val barColor = if (overMedia) {
        Color(0xFFFAF8F5).copy(alpha = 0.88f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
    }

    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(bgColor)
            .border(width = 0.5.dp, color = borderColor, shape = CircleShape)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(18.dp)
                .height(3.dp)
                .clip(CircleShape)
                .background(barColor)
        )
    }
}

@Composable
fun WireframeListCard(
    titleWidthFraction: Float,
    bodyWidthFraction: Float,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .padding(12.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Skeleton thumbnail placeholder - clean rounded box, no icon
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.8f))
            )

            // Content skeleton wireframe curly lines
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Meta / tag curly line
                WireframeCurlyLine(
                    modifier = Modifier
                        .fillMaxWidth(0.32f)
                        .height(8.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                    strokeWidth = 1.75.dp,
                    waveLength = 7.dp,
                    waveAmplitude = 2.dp
                )

                // Title curly line (prominent)
                WireframeCurlyLine(
                    modifier = Modifier
                        .fillMaxWidth(titleWidthFraction)
                        .height(12.dp),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
                    strokeWidth = 2.25.dp,
                    waveLength = 8.dp,
                    waveAmplitude = 2.5.dp
                )

                // Body description curly line (lighter)
                WireframeCurlyLine(
                    modifier = Modifier
                        .fillMaxWidth(bodyWidthFraction)
                        .height(8.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.40f),
                    strokeWidth = 1.5.dp,
                    waveLength = 7.dp,
                    waveAmplitude = 2.dp
                )
            }
        }
    }
}

@Composable
fun WireframeCurlyLine(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
    strokeWidth: Dp = 2.dp,
    waveLength: Dp = 8.dp,
    waveAmplitude: Dp = 2.5.dp
) {
    val density = LocalDensity.current
    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        val midY = height / 2f
        val strokePx = with(density) { strokeWidth.toPx() }
        val waveLenPx = with(density) { waveLength.toPx() }
        val ampPx = with(density) { waveAmplitude.toPx() }

        if (width <= 0f || waveLenPx <= 0f) return@Canvas

        val path = Path()
        path.moveTo(0f, midY)
        var x = 0f
        var dir = -1f
        while (x < width) {
            val nextX = (x + waveLenPx).coerceAtMost(width)
            val cpX = x + (nextX - x) / 2f
            val cpY = midY + dir * ampPx
            path.quadraticTo(cpX, cpY, nextX, midY)
            x = nextX
            dir = -dir
        }

        drawPath(
            path = path,
            color = color,
            style = Stroke(
                width = strokePx,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
    }
}
