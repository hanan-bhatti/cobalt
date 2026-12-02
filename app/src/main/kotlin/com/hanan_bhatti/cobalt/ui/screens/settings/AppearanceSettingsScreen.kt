package com.hanan_bhatti.cobalt.ui.screens.settings

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.data.model.TypographyPrefs
import com.hanan_bhatti.cobalt.data.repository.SettingsRepository
import com.hanan_bhatti.cobalt.ui.theme.AppColorTheme
import com.hanan_bhatti.cobalt.ui.theme.DynamicColorVariant
import com.hanan_bhatti.cobalt.ui.theme.LocalIsDarkTheme
import com.hanan_bhatti.cobalt.ui.theme.CobaltTheme
import com.hanan_bhatti.cobalt.ui.theme.resolveAppColorScheme
import com.hanan_bhatti.cobalt.ui.viewmodel.CobaltViewModel
import com.hanan_bhatti.cobalt.util.HapticManager
import com.hanan_bhatti.cobalt.core.performance.DevicePerformance
import com.hanan_bhatti.cobalt.ui.components.common.CollapsibleTopBar
import com.hanan_bhatti.cobalt.ui.components.common.LocalLanguageSwitchHandler
import com.hanan_bhatti.cobalt.ui.components.settings.ColorPaletteSelectorRow
import com.hanan_bhatti.cobalt.ui.components.settings.DynamicWallpaperPaletteRow
import com.hanan_bhatti.cobalt.ui.components.common.rememberCollapsibleTopBarState
import com.hanan_bhatti.cobalt.ui.components.settings.CardLayoutStyleSheet
import com.hanan_bhatti.cobalt.ui.components.settings.ColorPaletteBottomSheet
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsGroup
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsNavigationItem
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsSelectorItem
import com.hanan_bhatti.cobalt.ui.components.settings.ExpressiveSettingsSwitchItem
import com.hanan_bhatti.cobalt.ui.components.settings.FloatingScrollbarSettingsItem
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsChoice
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsChoiceSheet
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsGroupLabel
import com.hanan_bhatti.cobalt.ui.components.settings.SettingsIconBadge
import com.hanan_bhatti.cobalt.ui.components.settings.connectedPillShape

@Composable
fun AppearanceSettingsScreen(
    viewModel: CobaltViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToTextFonts: () -> Unit,
    onNavigateToBlurSettings: () -> Unit = {}
) {
    val repository = viewModel.settingsRepository
    val themeMode by repository.themeMode.collectAsState()
    val dynamicColor by repository.dynamicColor.collectAsState()
    val colorTheme by repository.colorTheme.collectAsState()
    val dynamicColorVariant by repository.dynamicColorVariant.collectAsState()
    val archiveCardStyle by repository.archiveCardStyle.collectAsState()
    val hiddenRecents by repository.hideRecents.collectAsState()
    val hideSearchInBottomBar by repository.hideSearchInBottomBar.collectAsState()
    val useMaterialNavBar by repository.useMaterialNavBar.collectAsState()
    val appLanguage by repository.appLanguage.collectAsState()
    val typography by viewModel.typographyPrefs.collectAsState()
    val forceDisableBlur by viewModel.forceDisableBlur.collectAsState()
    val blurRadius by viewModel.blurRadius.collectAsState()
    val blurOpacity by viewModel.blurOpacity.collectAsState()
    val context = LocalContext.current
    val isDark = LocalIsDarkTheme.current
    val canUseBlur = remember(context) { DevicePerformance.isDeviceCapableOfBlur(context) }
    val perfProfile by viewModel.performanceProfile.collectAsState()
    var haptics by remember { mutableStateOf(HapticManager.isHapticsEnabled(context)) }
    var showColorPaletteSheet by rememberSaveable { mutableStateOf(false) }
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
    val languageStatus = remember(appLanguage, context) {
        com.hanan_bhatti.cobalt.util.AppLanguageManager.getStatus(context)
    }
    val languageTitle = stringResource(R.string.settings_language)
    val languageSheetDescription = stringResource(R.string.settings_language_sheet_description)
    val systemLanguageOptionLabel = stringResource(R.string.settings_language_system)
    val systemLanguageOptionDescription = if (languageStatus.systemLanguageSupported) {
        stringResource(R.string.settings_language_system_matched, languageStatus.systemLanguageName)
    } else {
        stringResource(R.string.settings_language_system_fallback, languageStatus.systemLanguageName, languageStatus.effectiveNativeName)
    }
    val explicitLanguageDescription = stringResource(R.string.settings_language_explicit_description)
    val languageChoices = remember(languageStatus, systemLanguageOptionLabel, systemLanguageOptionDescription, explicitLanguageDescription) {
        buildList {
            add(
                SettingsChoice(
                    key = com.hanan_bhatti.cobalt.util.AppLanguageManager.SYSTEM_LANGUAGE_KEY,
                    label = systemLanguageOptionLabel,
                    description = systemLanguageOptionDescription,
                    icon = R.drawable.ic_settings_system
                )
            )
            languageStatus.supportedLanguages.forEach { lang ->
                add(
                    SettingsChoice(
                        key = lang.tag,
                        label = lang.nativeName,
                        description = if (lang.nativeName.equals(lang.displayName, ignoreCase = true)) {
                            explicitLanguageDescription
                        } else {
                            lang.displayName
                        },
                        icon = R.drawable.ic_custom_globe
                    )
                )
            }
        }
    }
    val languageSummary = if (languageStatus.selectedKey == com.hanan_bhatti.cobalt.util.AppLanguageManager.SYSTEM_LANGUAGE_KEY) {
        if (languageStatus.systemLanguageSupported) {
            stringResource(R.string.settings_language_summary_system, languageStatus.effectiveNativeName)
        } else {
            stringResource(R.string.settings_language_summary_fallback, languageStatus.systemLanguageName, languageStatus.effectiveNativeName)
        }
    } else {
        stringResource(R.string.settings_language_summary_explicit)
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).nestedScroll(topBarState.nestedScrollConnection)) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(top = topPadding + 12.dp, start = 20.dp, end = 20.dp, bottom = bottomPadding + 24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
            modifier = Modifier.fillMaxSize().testTag("appearance_settings_list")
        ) {
            item(key = "theme_colors") {
                SettingsGroupLabel(stringResource(R.string.settings_theme_colors))
                val hasWallpaperToggle = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                val count = if (hasWallpaperToggle) 3 else 2
                val bottomShape = connectedPillShape(count - 1, count)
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
                    if (hasWallpaperToggle) {
                        ExpressiveSettingsSwitchItem(
                            title = stringResource(R.string.settings_wallpaper_colors),
                            subtitle = stringResource(R.string.settings_wallpaper_colors_description),
                            checked = dynamicColor,
                            onCheckedChange = repository::setDynamicColor,
                            shape = connectedPillShape(1, count),
                            compact = true
                        )
                        AnimatedContent(
                            targetState = dynamicColor,
                            label = "ThemeColorPickerSlot",
                        ) { wallpaperEnabled ->
                            if (wallpaperEnabled) {
                                DynamicWallpaperPaletteRow(
                                    isDark = isDark,
                                    selectedVariant = dynamicColorVariant,
                                    fallbackTheme = colorTheme,
                                    onVariantSelected = repository::setDynamicColorVariant,
                                    shape = bottomShape,
                                )
                            } else {
                                ColorPaletteSelectorRow(
                                    isDark = isDark,
                                    selectedTheme = colorTheme,
                                    onClick = { showColorPaletteSheet = true },
                                    shape = bottomShape,
                                )
                            }
                        }
                    } else {
                        ColorPaletteSelectorRow(
                            isDark = isDark,
                            selectedTheme = colorTheme,
                            onClick = { showColorPaletteSheet = true },
                            shape = bottomShape,
                        )
                    }
                }
            }
            item(key = "app_language") {
                SettingsGroupLabel(languageTitle)
                val languageSwitch = com.hanan_bhatti.cobalt.ui.components.common.LocalLanguageSwitchHandler.current
                ExpressiveSettingsGroup {
                    ExpressiveSettingsSelectorItem(
                        title = languageTitle,
                        description = languageSummary,
                        options = languageChoices.associate { it.key to it.label },
                        selectedKey = languageStatus.selectedKey,
                        onSelectionChanged = { chosen ->
                            if (chosen != appLanguage) {
                                if (languageSwitch != null) {
                                    languageSwitch(chosen)
                                } else {
                                    repository.setAppLanguage(chosen)
                                    context.findHostActivity()?.recreate()
                                }
                            }
                        },
                        leadingIcon = { SettingsIconBadge(R.drawable.ic_custom_globe) },
                        shape = RoundedCornerShape(24.dp),
                        compact = true,
                        sheetContent = { dismiss ->
                            SettingsChoiceSheet(
                                title = languageTitle,
                                description = languageSheetDescription,
                                choices = languageChoices,
                                selectedKey = languageStatus.selectedKey,
                                onSelectionChanged = { chosen ->
                                    if (chosen != appLanguage) {
                                        if (languageSwitch != null) {
                                            languageSwitch(chosen)
                                        } else {
                                            repository.setAppLanguage(chosen)
                                            context.findHostActivity()?.recreate()
                                        }
                                    }
                                },
                                onDismiss = dismiss
                            )
                        }
                    )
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
                    val rowCount = if (canUseBlur) 2 else 1
                    ExpressiveSettingsNavigationItem(
                        title = stringResource(R.string.text_fonts_title),
                        subtitle = stringResource(R.string.settings_text_fonts_summary),
                        trailingBadge = stringResource(R.string.settings_font_size_value, if (typography.useCustomFont) typography.fontSize else 16),
                        leadingIcon = { SettingsIconBadge(R.drawable.ic_settings_font) },
                        onClick = onNavigateToTextFonts,
                        shape = connectedPillShape(0, rowCount), compact = true
                    )
                    if (canUseBlur) {
                        ExpressiveSettingsNavigationItem(
                            title = stringResource(R.string.settings_blur),
                            subtitle = stringResource(R.string.settings_blur_summary),
                            trailingBadge = stringResource(if (!forceDisableBlur && perfProfile.blurAllowed) R.string.settings_on else R.string.settings_off),
                            leadingIcon = { SettingsIconBadge(R.drawable.ic_settings_blur) },
                            onClick = onNavigateToBlurSettings,
                            shape = connectedPillShape(1, rowCount), compact = true
                        )
                    }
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
                SettingsGroupLabel(stringResource(R.string.settings_navigation_group))
                ExpressiveSettingsGroup {
                    ExpressiveSettingsSwitchItem(
                        title = stringResource(R.string.appearance_material_nav_bar),
                        subtitle = stringResource(R.string.appearance_material_nav_bar_hint),
                        checked = useMaterialNavBar,
                        onCheckedChange = repository::setUseMaterialNavBar,
                        shape = connectedPillShape(0, 2),
                        compact = true
                    )
                    ExpressiveSettingsSwitchItem(
                        title = stringResource(R.string.appearance_hide_search_tab),
                        subtitle = stringResource(R.string.appearance_hide_search_tab_hint),
                        checked = hideSearchInBottomBar,
                        onCheckedChange = repository::setHideSearchInBottomBar,
                        shape = connectedPillShape(1, 2),
                        compact = true
                    )
                }
            }
        }
        CollapsibleTopBar(
            title = stringResource(R.string.settings_appearance),
            subtitle = stringResource(R.string.settings_appearance_subtitle),
            collapseFraction = topBarState.collapseFraction,
            headerHeight = topPadding,
            onBackClick = onNavigateBack
        )
    }
    if (showColorPaletteSheet) {
        ColorPaletteBottomSheet(
            isDark = isDark,
            selectedTheme = colorTheme,
            typography = typography,
            onThemeSelected = repository::setColorTheme,
            onDismiss = { showColorPaletteSheet = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)

private tailrec fun android.content.Context.findHostActivity(): android.app.Activity? = when (this) {
    is android.app.Activity -> this
    is android.content.ContextWrapper -> baseContext.findHostActivity()
    else -> null
}
