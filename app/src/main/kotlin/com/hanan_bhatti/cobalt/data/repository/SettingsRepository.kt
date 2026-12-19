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

package com.hanan_bhatti.cobalt.data.repository

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import com.hanan_bhatti.cobalt.data.model.CodeFontFamily
import com.hanan_bhatti.cobalt.data.model.TextFontFamily
import com.hanan_bhatti.cobalt.data.model.TypographyPrefs
import com.hanan_bhatti.cobalt.data.model.TypographyPreset
import com.hanan_bhatti.cobalt.ui.components.common.CobaltBlurPerformanceMode
import com.hanan_bhatti.cobalt.ui.components.common.CobaltBlurSettings
import com.hanan_bhatti.cobalt.ui.components.common.CobaltBlurSurfaceStyle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import com.hanan_bhatti.cobalt.ui.components.common.CobaltGlassSurfaceProfile
import com.hanan_bhatti.cobalt.ui.dock.sideDockPhysics
import com.hanan_bhatti.cobalt.util.PermissionUtils

class SettingsRepository(private val context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("cobalt_settings", Context.MODE_PRIVATE)

    private val secrets = com.hanan_bhatti.cobalt.util.SecretPreferences(prefs, "cobalt_settings")
    private val _hideRecents = MutableStateFlow(prefs.getBoolean("hide_recents", false))
    val hideRecents = _hideRecents.asStateFlow()
    private val _hideSearchInBottomBar = MutableStateFlow(prefs.getBoolean("hide_search_bottom_bar", false))
    val hideSearchInBottomBar = _hideSearchInBottomBar.asStateFlow()
    private val _useMaterialNavBar = MutableStateFlow(prefs.getBoolean(KEY_USE_MATERIAL_NAV_BAR, false))
    val useMaterialNavBar = _useMaterialNavBar.asStateFlow()
    private val _appLanguage = MutableStateFlow(com.hanan_bhatti.cobalt.util.AppLanguageManager.readSelectedKey(context))
    val appLanguage = _appLanguage.asStateFlow()

    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == "hide_recents") {
            _hideRecents.value = prefs.getBoolean("hide_recents", false)
        }
        if (key == "hide_search_bottom_bar") {
            _hideSearchInBottomBar.value = prefs.getBoolean("hide_search_bottom_bar", false)
        }
        if (key == KEY_USE_MATERIAL_NAV_BAR) {
            _useMaterialNavBar.value = prefs.getBoolean(KEY_USE_MATERIAL_NAV_BAR, false)
        }
        if (key == com.hanan_bhatti.cobalt.util.AppLanguageManager.KEY_APP_LANGUAGE) {
            _appLanguage.value = com.hanan_bhatti.cobalt.util.AppLanguageManager.readSelectedKey(context)
        }
        if (key == KEY_ARCHIVE_CARD_STYLE) {
            _archiveCardStyle.value = prefs.getString(KEY_ARCHIVE_CARD_STYLE, CARD_STYLE_EDITORIAL) ?: CARD_STYLE_EDITORIAL
        }
    }

    private fun loadTypographyPrefsInternal(): TypographyPrefs = readTypography(prefs)

    private val _typographyPrefs = MutableStateFlow(loadTypographyPrefsInternal())
    val typographyPrefs: StateFlow<TypographyPrefs> = _typographyPrefs.asStateFlow()

    fun setTypographyPrefs(updated: TypographyPrefs) {
        val validated = updated.validated()
        prefs.edit()
            .putBoolean(KEY_USE_CUSTOM_FONT, validated.useCustomFont)
            .putBoolean(KEY_APPLY_TO_APP_UI, validated.applyToAppUi)
            .putString(KEY_TEXT_FONT, validated.textFont.key)
            .putString(KEY_CODE_FONT, validated.codeFont.key)
            .putInt(KEY_FONT_SIZE, validated.fontSize)
            .putInt(KEY_FONT_WEIGHT, validated.fontWeight)
            .putFloat(KEY_LINE_HEIGHT, validated.lineHeight)
            .putFloat(KEY_LETTER_SPACING, validated.letterSpacing)
            .putInt(KEY_PARAGRAPH_SPACING, validated.paragraphSpacing)
            .putString(KEY_TYPOGRAPHY_PRESET, validated.preset.key)
            .apply()
        _typographyPrefs.value = validated
        notifyAppearanceChanged()
    }

    fun resetTypographyToDefaults() {
        setTypographyPrefs(TypographyPrefs.DEFAULT)
    }

    private fun syncWhatsNewVersionState() {
        val currentVersion = com.hanan_bhatti.cobalt.BuildConfig.VERSION_CODE
        val lastSeenVersion = prefs.getInt(KEY_LAST_SEEN_VERSION_CODE, -1)
        when {
            lastSeenVersion == -1 -> {
                val hasExistingUserState = prefs.contains(KEY_HAS_DISMISSED_ONBOARDING) ||
                    prefs.contains(KEY_THEME_MODE) ||
                    prefs.all.keys.any { it != KEY_LAST_SEEN_VERSION_CODE }
                if (hasExistingUserState) {
                    prefs.edit()
                        .remove(KEY_SEEN_WHATS_NEW_KEYS)
                        .putInt(KEY_LAST_SEEN_VERSION_CODE, currentVersion)
                        .apply()
                    _seenWhatsNewKeys.value = emptySet()
                } else {
                    val allSeen = com.hanan_bhatti.cobalt.ui.components.common.WhatsNewCatalog.allKeys
                    prefs.edit()
                        .putStringSet(KEY_SEEN_WHATS_NEW_KEYS, allSeen)
                        .putInt(KEY_LAST_SEEN_VERSION_CODE, currentVersion)
                        .apply()
                    _seenWhatsNewKeys.value = allSeen
                }
            }
            currentVersion > lastSeenVersion -> {
                prefs.edit()
                    .remove(KEY_SEEN_WHATS_NEW_KEYS)
                    .putInt(KEY_LAST_SEEN_VERSION_CODE, currentVersion)
                    .apply()
                _seenWhatsNewKeys.value = emptySet()
            }
        }
    }

    fun setHideRecents(enabled: Boolean) {
        prefs.edit().putBoolean("hide_recents", enabled).apply()
        _hideRecents.value = enabled
    }

    fun setHideSearchInBottomBar(enabled: Boolean) {
        prefs.edit().putBoolean("hide_search_bottom_bar", enabled).apply()
        _hideSearchInBottomBar.value = enabled
    }

    fun setUseMaterialNavBar(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_USE_MATERIAL_NAV_BAR, enabled).apply()
        _useMaterialNavBar.value = enabled
    }

    fun setAppLanguage(languageKey: String) {
        _appLanguage.value = com.hanan_bhatti.cobalt.util.AppLanguageManager.applySelection(context, languageKey)
    }

    fun syncAppLanguageFromSystem() {
        _appLanguage.value = com.hanan_bhatti.cobalt.util.AppLanguageManager.readSelectedKey(context)
    }
    private val _geminiApiKey = MutableStateFlow(secrets.get(KEY_GEMINI_API_KEY) ?: "")
    val geminiApiKey: StateFlow<String> = _geminiApiKey.asStateFlow()

    private val _selectedModel =
        MutableStateFlow(prefs.getString(KEY_SELECTED_MODEL, "") ?: "")
    val selectedModel: StateFlow<String> = _selectedModel.asStateFlow()

    private val _selectedAudioModel =
        MutableStateFlow(prefs.getString(KEY_SELECTED_AUDIO_MODEL, "") ?: "")
    val selectedAudioModel: StateFlow<String> = _selectedAudioModel.asStateFlow()

    private val _customOcrPrompt =
        MutableStateFlow(prefs.getString(KEY_CUSTOM_OCR_PROMPT, "") ?: "")
    val customOcrPrompt: StateFlow<String> = _customOcrPrompt.asStateFlow()

    private val _ocrSensitivity = MutableStateFlow(prefs.getString(KEY_OCR_SENSITIVITY, "Medium") ?: "Medium")
    val ocrSensitivity: StateFlow<String> = _ocrSensitivity.asStateFlow()

    private val _themeMode = MutableStateFlow(prefs.getString(KEY_THEME_MODE, "Light") ?: "Light")
    val themeMode: StateFlow<String> = _themeMode.asStateFlow()

    private val _archiveCardStyle = MutableStateFlow(prefs.getString(KEY_ARCHIVE_CARD_STYLE, CARD_STYLE_EDITORIAL) ?: CARD_STYLE_EDITORIAL)
    val archiveCardStyle: StateFlow<String> = _archiveCardStyle.asStateFlow()

    private val _isFloatingOcrEnabled = MutableStateFlow(prefs.getBoolean(KEY_FLOATING_OCR, false))
    val isFloatingOcrEnabled: StateFlow<Boolean> = _isFloatingOcrEnabled.asStateFlow()

    private val _edgePanelHeight = MutableStateFlow(prefs.getInt(KEY_EDGE_HEIGHT, 100))
    val edgePanelHeight: StateFlow<Int> = _edgePanelHeight.asStateFlow()

    private val _edgePanelThickness = MutableStateFlow(prefs.getInt(KEY_EDGE_THICKNESS, 6))
    val edgePanelThickness: StateFlow<Int> = _edgePanelThickness.asStateFlow()

    private val _edgePanelOpacity = MutableStateFlow(prefs.getFloat(KEY_EDGE_OPACITY, 0.7f))
    val edgePanelOpacity: StateFlow<Float> = _edgePanelOpacity.asStateFlow()

    private val _edgePanelSide = MutableStateFlow(prefs.getString(KEY_EDGE_SIDE, "Right") ?: "Right")
    val edgePanelSide: StateFlow<String> = _edgePanelSide.asStateFlow()

    private val _edgePanelYPercent = MutableStateFlow(prefs.getFloat(KEY_EDGE_Y_PERCENT, 0.4f))
    val edgePanelYPercent: StateFlow<Float> = _edgePanelYPercent.asStateFlow()

    private val _hasDismissedOnboarding = MutableStateFlow(prefs.getBoolean(KEY_HAS_DISMISSED_ONBOARDING, false))
    val hasDismissedOnboarding: StateFlow<Boolean> = _hasDismissedOnboarding.asStateFlow()

    private val _hasSeenBackupDiscovery = MutableStateFlow(prefs.getBoolean(KEY_HAS_SEEN_BACKUP_DISCOVERY, false))
    val hasSeenBackupDiscovery: StateFlow<Boolean> = _hasSeenBackupDiscovery.asStateFlow()

    private val _hasSeenBookmarkImportDiscovery = MutableStateFlow(prefs.getBoolean(KEY_HAS_SEEN_BOOKMARK_IMPORT_DISCOVERY, false))
    val hasSeenBookmarkImportDiscovery: StateFlow<Boolean> = _hasSeenBookmarkImportDiscovery.asStateFlow()

    private val _seenExploreTips = MutableStateFlow(
        prefs.getStringSet(KEY_SEEN_EXPLORE_TIPS, emptySet())?.toSet() ?: emptySet()
    )
    val seenExploreTips: StateFlow<Set<String>> = _seenExploreTips.asStateFlow()

    private val _isDeveloperModeUnlocked = MutableStateFlow(prefs.getBoolean(KEY_DEVELOPER_MODE_UNLOCKED, false))
    val isDeveloperModeUnlocked: StateFlow<Boolean> = _isDeveloperModeUnlocked.asStateFlow()

    private val _seenWhatsNewKeys = MutableStateFlow(
        prefs.getStringSet(KEY_SEEN_WHATS_NEW_KEYS, emptySet())?.toSet() ?: emptySet()
    )
    val seenWhatsNewKeys: StateFlow<Set<String>> = _seenWhatsNewKeys.asStateFlow()

    private val _isRecentCapturesExpanded = MutableStateFlow(prefs.getBoolean(KEY_RECENT_CAPTURES_EXPANDED, true))
    val isRecentCapturesExpanded: StateFlow<Boolean> = _isRecentCapturesExpanded.asStateFlow()

    private val _isListView = MutableStateFlow(prefs.getBoolean(KEY_IS_LIST_VIEW, true))
    val isListView: StateFlow<Boolean> = _isListView.asStateFlow()

    private val _mediaHubIsListView = MutableStateFlow(prefs.getBoolean(KEY_MEDIA_HUB_IS_LIST_VIEW, false))
    val mediaHubIsListView: StateFlow<Boolean> = _mediaHubIsListView.asStateFlow()

    private val _folderIsGridView = MutableStateFlow(prefs.getBoolean(KEY_FOLDER_IS_GRID_VIEW, false))
    val folderIsGridView: StateFlow<Boolean> = _folderIsGridView.asStateFlow()

    private val _imageGalleryIsGrid = MutableStateFlow(prefs.getBoolean(KEY_IMAGE_GALLERY_IS_GRID, false))
    val imageGalleryIsGrid: StateFlow<Boolean> = _imageGalleryIsGrid.asStateFlow()

    private val _forceDisableBlur = MutableStateFlow(prefs.getBoolean(KEY_FORCE_DISABLE_BLUR, false))
    val forceDisableBlur: StateFlow<Boolean> = _forceDisableBlur.asStateFlow()

    private val _blurRadius = MutableStateFlow(prefs.getInt(KEY_BLUR_RADIUS, CobaltBlurSettings.DEFAULT_BLUR_RADIUS_DP))
    val blurRadius: StateFlow<Int> = _blurRadius.asStateFlow()

    private val _blurOpacity = MutableStateFlow(prefs.getFloat(KEY_BLUR_OPACITY, CobaltBlurSettings.DEFAULT_TINT_STRENGTH))
    val blurOpacity: StateFlow<Float> = _blurOpacity.asStateFlow()

    private val _blurNoiseFactor = MutableStateFlow(prefs.getFloat(KEY_BLUR_NOISE_FACTOR, CobaltBlurSettings.DEFAULT_NOISE_FACTOR))
    val blurNoiseFactor: StateFlow<Float> = _blurNoiseFactor.asStateFlow()

    private val _blurInputScale = MutableStateFlow(prefs.getFloat(KEY_BLUR_INPUT_SCALE, CobaltBlurSettings.DEFAULT_INPUT_SCALE))
    val blurInputScale: StateFlow<Float> = _blurInputScale.asStateFlow()

    private val _blurEffectAlpha = MutableStateFlow(prefs.getFloat(KEY_BLUR_EFFECT_ALPHA, CobaltBlurSettings.DEFAULT_EFFECT_ALPHA))
    val blurEffectAlpha: StateFlow<Float> = _blurEffectAlpha.asStateFlow()

    private val _blurVibrancy = MutableStateFlow(prefs.getFloat(KEY_BLUR_VIBRANCY, CobaltBlurSettings.DEFAULT_VIBRANCY))
    val blurVibrancy: StateFlow<Float> = _blurVibrancy.asStateFlow()

    private val _fullAppLockEnabled = MutableStateFlow(prefs.getBoolean(KEY_FULL_APP_LOCK, false))
    val fullAppLockEnabled: StateFlow<Boolean> = _fullAppLockEnabled.asStateFlow()

    private val _biometricUnlockEnabled = MutableStateFlow(prefs.getBoolean(KEY_BIOMETRIC_UNLOCK, true))
    val biometricUnlockEnabled: StateFlow<Boolean> = _biometricUnlockEnabled.asStateFlow()

    private val _disableBiometricWhenDecoy = MutableStateFlow(prefs.getBoolean(KEY_DISABLE_BIOMETRIC_WITH_DECOY, false))
    val disableBiometricWhenDecoy: StateFlow<Boolean> = _disableBiometricWhenDecoy.asStateFlow()

    private val _lockTimeoutMs = MutableStateFlow(prefs.getLong(KEY_LOCK_TIMEOUT_MS, 60_000L))
    val lockTimeoutMs: StateFlow<Long> = _lockTimeoutMs.asStateFlow()

    private val _hideLockedItems = MutableStateFlow(prefs.getBoolean(KEY_HIDE_LOCKED_ITEMS, false))
    val hideLockedItems: StateFlow<Boolean> = _hideLockedItems.asStateFlow()

    private val _encryptLargeVideos = MutableStateFlow(prefs.getBoolean(KEY_ENCRYPT_LARGE_VIDEOS, false))
    val encryptLargeVideos: StateFlow<Boolean> = _encryptLargeVideos.asStateFlow()

    private val _lockedFolders = MutableStateFlow(
        prefs.getStringSet(KEY_LOCKED_FOLDERS, emptySet())?.toSet() ?: emptySet()
    )
    val lockedFolders: StateFlow<Set<String>> = _lockedFolders.asStateFlow()

    private val _lockedCategories = MutableStateFlow(
        prefs.getStringSet(KEY_LOCKED_CATEGORIES, emptySet())?.toSet() ?: emptySet()
    )
    val lockedCategories: StateFlow<Set<String>> = _lockedCategories.asStateFlow()

    fun setFullAppLockEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_FULL_APP_LOCK, enabled).apply()
        _fullAppLockEnabled.value = enabled
    }

    fun setBiometricUnlockEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BIOMETRIC_UNLOCK, enabled).apply()
        _biometricUnlockEnabled.value = enabled
    }

    fun setDisableBiometricWhenDecoy(disabled: Boolean) {
        prefs.edit().putBoolean(KEY_DISABLE_BIOMETRIC_WITH_DECOY, disabled).apply()
        _disableBiometricWhenDecoy.value = disabled
    }

    fun setLockTimeoutMs(timeoutMs: Long) {
        prefs.edit().putLong(KEY_LOCK_TIMEOUT_MS, timeoutMs).apply()
        _lockTimeoutMs.value = timeoutMs
    }

    fun setHideLockedItems(hide: Boolean) {
        prefs.edit().putBoolean(KEY_HIDE_LOCKED_ITEMS, hide).apply()
        _hideLockedItems.value = hide
    }

    fun setEncryptLargeVideos(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ENCRYPT_LARGE_VIDEOS, enabled).apply()
        _encryptLargeVideos.value = enabled
    }

    fun setFolderLocked(folder: String, locked: Boolean) {
        val next = if (locked) _lockedFolders.value + folder else _lockedFolders.value - folder
        prefs.edit().putStringSet(KEY_LOCKED_FOLDERS, next).apply()
        _lockedFolders.value = next
    }

    fun setCategoryLocked(categoryName: String, locked: Boolean) {
        val next = if (locked) _lockedCategories.value + categoryName else _lockedCategories.value - categoryName
        prefs.edit().putStringSet(KEY_LOCKED_CATEGORIES, next).apply()
        _lockedCategories.value = next
    }

    private val _blurEdgeFade = MutableStateFlow(prefs.getFloat(KEY_BLUR_EDGE_FADE, CobaltBlurSettings.DEFAULT_EDGE_FADE))
    val blurEdgeFade: StateFlow<Float> = _blurEdgeFade.asStateFlow()

    private val _blurSurfaceStyle = MutableStateFlow(readBlurSurfaceStyle(prefs))
    private val _blurGlassRadius = MutableStateFlow(prefs.getInt(KEY_BLUR_GLASS_RADIUS, CobaltBlurSettings.DEFAULT_GLASS_BLUR_RADIUS_DP))
    private val _blurGlassRefraction = MutableStateFlow(prefs.getFloat(KEY_BLUR_GLASS_REFRACTION, CobaltBlurSettings.DEFAULT_GLASS_REFRACTION))
    private val _blurGlassSpecular = MutableStateFlow(prefs.getFloat(KEY_BLUR_GLASS_SPECULAR, CobaltBlurSettings.DEFAULT_GLASS_SPECULAR))
    private val _blurGlassChromatic = MutableStateFlow(prefs.getFloat(KEY_BLUR_GLASS_CHROMATIC, CobaltBlurSettings.DEFAULT_GLASS_CHROMATIC))
    private val _blurGlassProfile = MutableStateFlow(readBlurGlassProfile(prefs))
    private val _blurLiquidMorph = MutableStateFlow(prefs.getBoolean(KEY_BLUR_LIQUID_MORPH, CobaltBlurSettings.DEFAULT_LIQUID_MORPH))
    private val _blurProgressive = MutableStateFlow(prefs.getBoolean(KEY_BLUR_PROGRESSIVE, CobaltBlurSettings.DEFAULT_PROGRESSIVE_BLUR))
    private val _blurPerformanceMode = MutableStateFlow(readBlurPerformanceMode(prefs))
    private val _blurDialogBackdrop = MutableStateFlow(prefs.getBoolean(KEY_BLUR_DIALOG_BACKDROP, CobaltBlurSettings.DEFAULT_DIALOG_BACKDROP_BLUR))

    private val _blurSettings = MutableStateFlow(readBlurSettings(prefs))
    val blurSettings: StateFlow<CobaltBlurSettings> = _blurSettings.asStateFlow()

    private val _performanceMode = MutableStateFlow(readPerformanceMode(prefs))
    val performanceMode: StateFlow<com.hanan_bhatti.cobalt.core.performance.PerformanceModePreference> = _performanceMode.asStateFlow()

    private val _batterySaverBlurPolicy = MutableStateFlow(readBatterySaverBlurPolicy(prefs))
    val batterySaverBlurPolicy: StateFlow<com.hanan_bhatti.cobalt.core.performance.BatterySaverBlurPolicy> = _batterySaverBlurPolicy.asStateFlow()

    private val _reduceAnimations = MutableStateFlow(prefs.getBoolean(KEY_REDUCE_ANIMATIONS, false))
    val reduceAnimations: StateFlow<Boolean> = _reduceAnimations.asStateFlow()

    private val _dynamicColor = MutableStateFlow(prefs.getBoolean(KEY_DYNAMIC_COLOR, true))
    val dynamicColor: StateFlow<Boolean> = _dynamicColor.asStateFlow()

    private val _colorTheme = MutableStateFlow(readColorTheme(prefs))
    val colorTheme: StateFlow<com.hanan_bhatti.cobalt.ui.theme.AppColorTheme> = _colorTheme.asStateFlow()

    private val _dynamicColorVariant = MutableStateFlow(readDynamicColorVariant(prefs))
    val dynamicColorVariant: StateFlow<com.hanan_bhatti.cobalt.ui.theme.DynamicColorVariant> = _dynamicColorVariant.asStateFlow()

    private val _floatingScrollbarEnabled = MutableStateFlow(prefs.getBoolean(KEY_FLOATING_SCROLLBAR_ENABLED, true))
    val floatingScrollbarEnabled: StateFlow<Boolean> = _floatingScrollbarEnabled.asStateFlow()

    private val _floatingScrollbarNotes = MutableStateFlow(prefs.getBoolean(KEY_FLOATING_SCROLLBAR_NOTES, true))
    val floatingScrollbarNotes: StateFlow<Boolean> = _floatingScrollbarNotes.asStateFlow()

    private val _floatingScrollbarHome = MutableStateFlow(prefs.getBoolean(KEY_FLOATING_SCROLLBAR_HOME, true))
    val floatingScrollbarHome: StateFlow<Boolean> = _floatingScrollbarHome.asStateFlow()

    private val _floatingScrollbarMediaHub = MutableStateFlow(prefs.getBoolean(KEY_FLOATING_SCROLLBAR_MEDIA_HUB, true))
    val floatingScrollbarMediaHub: StateFlow<Boolean> = _floatingScrollbarMediaHub.asStateFlow()

    private val _isAutoUpdateCheckEnabled = MutableStateFlow(prefs.getBoolean(KEY_AUTO_UPDATE_CHECK, false))
    val isAutoUpdateCheckEnabled: StateFlow<Boolean> = _isAutoUpdateCheckEnabled.asStateFlow()

    private val _edgePanelAnimPreset = MutableStateFlow(prefs.getString(KEY_EDGE_ANIM_PRESET, "Smooth") ?: "Smooth")
    val edgePanelAnimPreset: StateFlow<String> = _edgePanelAnimPreset.asStateFlow()

    private val _edgePanelAnimStiffness = MutableStateFlow(prefs.getFloat(KEY_EDGE_ANIM_STIFFNESS, 340f))
    val edgePanelAnimStiffness: StateFlow<Float> = _edgePanelAnimStiffness.asStateFlow()

    private val _edgePanelAnimDamping = MutableStateFlow(prefs.getFloat(KEY_EDGE_ANIM_DAMPING, 0.72f))
    val edgePanelAnimDamping: StateFlow<Float> = _edgePanelAnimDamping.asStateFlow()

    private val _profileArchiveStyle = MutableStateFlow(prefs.getString(KEY_PROFILE_ARCHIVE_STYLE, "pills") ?: "pills")
    val profileArchiveStyle: StateFlow<String> = _profileArchiveStyle.asStateFlow()

    private val _isFolderRankingEnabled = MutableStateFlow(prefs.getBoolean(KEY_FOLDER_RANKING_ENABLED, true))
    val isFolderRankingEnabled: StateFlow<Boolean> = _isFolderRankingEnabled.asStateFlow()

    private val _homeFilterFolder = MutableStateFlow(prefs.getString(KEY_HOME_FILTER_FOLDER, "All") ?: "All")
    val homeFilterFolder: StateFlow<String> = _homeFilterFolder.asStateFlow()

    private val _homeSortOrder = MutableStateFlow(prefs.getString(KEY_HOME_SORT_ORDER, "Newest") ?: "Newest")
    val homeSortOrder: StateFlow<String> = _homeSortOrder.asStateFlow()

    private val _mediaHubFilterStatus = MutableStateFlow(prefs.getString(KEY_MEDIA_HUB_FILTER_STATUS, "All") ?: "All")
    val mediaHubFilterStatus: StateFlow<String> = _mediaHubFilterStatus.asStateFlow()

    private val _mediaHubFilterType = MutableStateFlow(prefs.getString(KEY_MEDIA_HUB_FILTER_TYPE, "All Types") ?: "All Types")
    val mediaHubFilterType: StateFlow<String> = _mediaHubFilterType.asStateFlow()

    private val _mediaHubFilterGenre = MutableStateFlow(prefs.getString(KEY_MEDIA_HUB_FILTER_GENRE, "All Genres") ?: "All Genres")
    val mediaHubFilterGenre: StateFlow<String> = _mediaHubFilterGenre.asStateFlow()

    private val _mediaHubSortOrder = MutableStateFlow(prefs.getString(KEY_MEDIA_HUB_SORT_ORDER, "Default") ?: "Default")
    val mediaHubSortOrder: StateFlow<String> = _mediaHubSortOrder.asStateFlow()

    fun setProfileArchiveStyle(style: String) {
        prefs.edit().putString(KEY_PROFILE_ARCHIVE_STYLE, style).apply()
        _profileArchiveStyle.value = style
    }

    fun setArchiveCardStyle(style: String) {
        prefs.edit().putString(KEY_ARCHIVE_CARD_STYLE, style).apply()
        _archiveCardStyle.value = style
    }

    fun setFolderRankingEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_FOLDER_RANKING_ENABLED, enabled).apply()
        _isFolderRankingEnabled.value = enabled
    }

    fun setGeminiApiKey(key: String) {
        try {
            secrets.putAll(mapOf(KEY_GEMINI_API_KEY to key))
            _geminiApiKey.value = key
        } catch (_: Exception) {
            android.widget.Toast.makeText(context, com.hanan_bhatti.cobalt.R.string.toast_settings_repository_couldn_t_protect_the_key_previous_value_retaine, android.widget.Toast.LENGTH_LONG).show()
        }
    }

    fun setSelectedModel(model: String) {
        prefs.edit().putString(KEY_SELECTED_MODEL, model).apply()
        _selectedModel.value = model
    }

    fun setSelectedAudioModel(model: String) {
        prefs.edit().putString(KEY_SELECTED_AUDIO_MODEL, model).apply()
        _selectedAudioModel.value = model
    }

    fun setCustomOcrPrompt(prompt: String) {
        prefs.edit().putString(KEY_CUSTOM_OCR_PROMPT, prompt).apply()
        _customOcrPrompt.value = prompt
    }

    fun resetCustomOcrPrompt() {
        prefs.edit().remove(KEY_CUSTOM_OCR_PROMPT).apply()
        _customOcrPrompt.value = ""
    }

    fun setOcrSensitivity(sensitivity: String) {
        prefs.edit().putString(KEY_OCR_SENSITIVITY, sensitivity).apply()
        _ocrSensitivity.value = sensitivity
    }

    private fun notifyAppearanceChanged() {
        com.hanan_bhatti.cobalt.widget.WidgetUpdater.update(context)
        if (_isFloatingOcrEnabled.value && com.hanan_bhatti.cobalt.util.PermissionUtils.hasOverlayPermission(context)) {
            runCatching {
                context.startService(
                    Intent(context, com.hanan_bhatti.cobalt.CobaltSideDockService::class.java).apply {
                        action = com.hanan_bhatti.cobalt.CobaltSideDockService.ACTION_REFRESH_THEME
                    }
                )
            }
        }
    }

    fun setThemeMode(mode: String) {
        prefs.edit().putString(KEY_THEME_MODE, mode).apply()
        _themeMode.value = mode
        notifyAppearanceChanged()
    }

    fun setFloatingOcrEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_FLOATING_OCR, enabled).apply()
        _isFloatingOcrEnabled.value = enabled
    }

    fun setEdgePanelHeight(height: Int) {
        prefs.edit().putInt(KEY_EDGE_HEIGHT, height).apply()
        _edgePanelHeight.value = height
    }

    fun setEdgePanelThickness(thickness: Int) {
        prefs.edit().putInt(KEY_EDGE_THICKNESS, thickness).apply()
        _edgePanelThickness.value = thickness
    }

    fun setEdgePanelOpacity(opacity: Float) {
        prefs.edit().putFloat(KEY_EDGE_OPACITY, opacity).apply()
        _edgePanelOpacity.value = opacity
    }

    fun setEdgePanelSide(side: String) {
        prefs.edit().putString(KEY_EDGE_SIDE, side).apply()
        _edgePanelSide.value = side
    }

    fun setEdgePanelYPercent(yPercent: Float) {
        prefs.edit().putFloat(KEY_EDGE_Y_PERCENT, yPercent).apply()
        _edgePanelYPercent.value = yPercent
    }

    fun setEdgePanelAnimPreset(preset: String) {
        prefs.edit().putString(KEY_EDGE_ANIM_PRESET, preset).apply()
        _edgePanelAnimPreset.value = preset
    }

    fun setEdgePanelAnimStiffness(stiffness: Float) {
        prefs.edit().putFloat(KEY_EDGE_ANIM_STIFFNESS, stiffness).apply()
        _edgePanelAnimStiffness.value = stiffness
    }

    fun setEdgePanelAnimDamping(damping: Float) {
        prefs.edit().putFloat(KEY_EDGE_ANIM_DAMPING, damping).apply()
        _edgePanelAnimDamping.value = damping
    }

    fun applyEdgePanelAnimPreset(preset: String) {
        val physics = com.hanan_bhatti.cobalt.ui.dock.sideDockPhysics(preset)
        writeEdgePanelAnimation(preset, physics.openingStiffness, physics.openingDamping)
    }

    fun setCustomEdgePanelAnimation(stiffness: Float, damping: Float) {
        writeEdgePanelAnimation("Custom", stiffness.coerceIn(120f, 900f), damping.coerceIn(0.45f, 1f))
    }

    private fun writeEdgePanelAnimation(preset: String, stiffness: Float, damping: Float) {
        prefs.edit().putString(KEY_EDGE_ANIM_PRESET, preset)
            .putFloat(KEY_EDGE_ANIM_STIFFNESS, stiffness)
            .putFloat(KEY_EDGE_ANIM_DAMPING, damping).apply()
        _edgePanelAnimPreset.value = preset
        _edgePanelAnimStiffness.value = stiffness
        _edgePanelAnimDamping.value = damping
    }

    fun setHasDismissedOnboarding(dismissed: Boolean) {
        prefs.edit().putBoolean(KEY_HAS_DISMISSED_ONBOARDING, dismissed).apply()
        _hasDismissedOnboarding.value = dismissed
    }

    fun markBackupDiscoverySeen() {
        prefs.edit().putBoolean(KEY_HAS_SEEN_BACKUP_DISCOVERY, true).apply()
        _hasSeenBackupDiscovery.value = true
    }

    fun markBookmarkImportDiscoverySeen() {
        prefs.edit().putBoolean(KEY_HAS_SEEN_BOOKMARK_IMPORT_DISCOVERY, true).apply()
        _hasSeenBookmarkImportDiscovery.value = true
    }

    fun markExploreTipSeen(key: String) {
        val updated = _seenExploreTips.value + key
        prefs.edit().putStringSet(KEY_SEEN_EXPLORE_TIPS, updated).apply()
        _seenExploreTips.value = updated
    }

    fun resetExploreTips() {
        prefs.edit().remove(KEY_SEEN_EXPLORE_TIPS).apply()
        _seenExploreTips.value = emptySet()
    }

    fun setDeveloperModeUnlocked(unlocked: Boolean) {
        prefs.edit().putBoolean(KEY_DEVELOPER_MODE_UNLOCKED, unlocked).apply()
        _isDeveloperModeUnlocked.value = unlocked
    }

    fun markWhatsNewSeen(key: String) {
        val updated = _seenWhatsNewKeys.value + key
        prefs.edit().putStringSet(KEY_SEEN_WHATS_NEW_KEYS, updated).apply()
        _seenWhatsNewKeys.value = updated
    }

    fun resetAllOnboardingAndExploreTips() {
        prefs.edit()
            .remove(KEY_SEEN_EXPLORE_TIPS)
            .remove(KEY_SEEN_WHATS_NEW_KEYS)
            .putBoolean(KEY_HAS_SEEN_BACKUP_DISCOVERY, false)
            .putBoolean(KEY_HAS_SEEN_BOOKMARK_IMPORT_DISCOVERY, false)
            .putBoolean(KEY_HAS_DISMISSED_ONBOARDING, false)
            .apply()
        _seenExploreTips.value = emptySet()
        _seenWhatsNewKeys.value = emptySet()
        _hasSeenBackupDiscovery.value = false
        _hasSeenBookmarkImportDiscovery.value = false
        _hasDismissedOnboarding.value = false
    }

    fun setRecentCapturesExpanded(expanded: Boolean) {
        prefs.edit().putBoolean(KEY_RECENT_CAPTURES_EXPANDED, expanded).apply()
        _isRecentCapturesExpanded.value = expanded
    }

    fun setIsListView(isList: Boolean) {
        prefs.edit().putBoolean(KEY_IS_LIST_VIEW, isList).apply()
        _isListView.value = isList
    }

    fun setMediaHubIsListView(isList: Boolean) {
        prefs.edit().putBoolean(KEY_MEDIA_HUB_IS_LIST_VIEW, isList).apply()
        _mediaHubIsListView.value = isList
    }

    fun setFolderIsGridView(isGrid: Boolean) {
        prefs.edit().putBoolean(KEY_FOLDER_IS_GRID_VIEW, isGrid).apply()
        _folderIsGridView.value = isGrid
    }

    fun setImageGalleryIsGrid(isGrid: Boolean) {
        prefs.edit().putBoolean(KEY_IMAGE_GALLERY_IS_GRID, isGrid).apply()
        _imageGalleryIsGrid.value = isGrid
    }

    private fun syncBlurSettings() {
        _blurSettings.value = CobaltBlurSettings(
            enabled = !_forceDisableBlur.value,
            blurRadiusDp = _blurRadius.value,
            tintStrength = _blurOpacity.value,
            noiseFactor = _blurNoiseFactor.value,
            inputScale = _blurInputScale.value,
            effectAlpha = _blurEffectAlpha.value,
            vibrancy = _blurVibrancy.value,
            edgeFade = _blurEdgeFade.value,
            fallbackOpacity = CobaltBlurSettings.DEFAULT_FALLBACK_OPACITY,
            surfaceStyle = _blurSurfaceStyle.value,
            glassBlurRadiusDp = _blurGlassRadius.value,
            glassRefraction = _blurGlassRefraction.value,
            glassSpecular = _blurGlassSpecular.value,
            glassChromatic = _blurGlassChromatic.value,
            glassSurfaceProfile = _blurGlassProfile.value,
            liquidMorphEnabled = _blurLiquidMorph.value,
            progressiveBlurEnabled = _blurProgressive.value,
            performanceMode = _blurPerformanceMode.value,
            dialogBackdropBlurEnabled = _blurDialogBackdrop.value
        )
    }

    fun setForceDisableBlur(disabled: Boolean) {
        prefs.edit().putBoolean(KEY_FORCE_DISABLE_BLUR, disabled).apply()
        _forceDisableBlur.value = disabled
        syncBlurSettings()
        syncPerformanceEngineControls()
    }

    fun setPerformanceMode(mode: com.hanan_bhatti.cobalt.core.performance.PerformanceModePreference) {
        prefs.edit().putString(KEY_PERFORMANCE_MODE, mode.name).apply()
        _performanceMode.value = mode
        syncPerformanceEngineControls()
    }

    fun setBatterySaverBlurPolicy(policy: com.hanan_bhatti.cobalt.core.performance.BatterySaverBlurPolicy) {
        prefs.edit().putString(KEY_BATTERY_SAVER_BLUR_POLICY, policy.name).apply()
        _batterySaverBlurPolicy.value = policy
        syncPerformanceEngineControls()
    }

    fun setReduceAnimations(reduced: Boolean) {
        prefs.edit().putBoolean(KEY_REDUCE_ANIMATIONS, reduced).apply()
        _reduceAnimations.value = reduced
        syncPerformanceEngineControls()
    }

    private fun syncPerformanceEngineControls() {
        com.hanan_bhatti.cobalt.core.performance.AdaptivePerformanceEngine.get(context).updateUserControls(
            mode = _performanceMode.value,
            batterySaverBlurPolicy = _batterySaverBlurPolicy.value,
            forceDisableBlur = _forceDisableBlur.value,
            reduceAnimations = _reduceAnimations.value
        )
    }

    fun setBlurRadius(radius: Int) {
        val clamped = radius.coerceIn(4, 50)
        prefs.edit().putInt(KEY_BLUR_RADIUS, clamped).apply()
        _blurRadius.value = clamped
        syncBlurSettings()
    }

    fun setBlurOpacity(opacity: Float) {
        val clamped = opacity.coerceIn(0.0f, 0.80f)
        prefs.edit().putFloat(KEY_BLUR_OPACITY, clamped).apply()
        _blurOpacity.value = clamped
        syncBlurSettings()
    }

    fun setBlurNoiseFactor(noise: Float) {
        val clamped = noise.coerceIn(0f, 0.45f)
        prefs.edit().putFloat(KEY_BLUR_NOISE_FACTOR, clamped).apply()
        _blurNoiseFactor.value = clamped
        syncBlurSettings()
    }

    fun setBlurInputScale(scale: Float) {
        val clamped = scale.coerceIn(0.25f, 1.0f)
        prefs.edit().putFloat(KEY_BLUR_INPUT_SCALE, clamped).apply()
        _blurInputScale.value = clamped
        syncBlurSettings()
    }

    fun setBlurEffectAlpha(alpha: Float) {
        val clamped = alpha.coerceIn(0.25f, 1.0f)
        prefs.edit().putFloat(KEY_BLUR_EFFECT_ALPHA, clamped).apply()
        _blurEffectAlpha.value = clamped
        syncBlurSettings()
    }

    fun setBlurVibrancy(vibrancy: Float) {
        val clamped = vibrancy.coerceIn(0f, 1.0f)
        prefs.edit().putFloat(KEY_BLUR_VIBRANCY, clamped).apply()
        _blurVibrancy.value = clamped
        syncBlurSettings()
    }

    fun setBlurEdgeFade(edgeFade: Float) {
        val clamped = edgeFade.coerceIn(0f, 0.75f)
        prefs.edit().putFloat(KEY_BLUR_EDGE_FADE, clamped).apply()
        _blurEdgeFade.value = clamped
        syncBlurSettings()
    }

    fun setBlurSurfaceStyle(style: CobaltBlurSurfaceStyle) {
        prefs.edit().putString(KEY_BLUR_SURFACE_STYLE, style.name).apply()
        _blurSurfaceStyle.value = style
        syncBlurSettings()
    }

    fun setBlurGlassRadius(radius: Int) {
        val clamped = radius.coerceIn(0, 28)
        prefs.edit().putInt(KEY_BLUR_GLASS_RADIUS, clamped).apply()
        _blurGlassRadius.value = clamped
        syncBlurSettings()
    }

    fun setBlurGlassRefraction(refraction: Float) {
        val clamped = refraction.coerceIn(0f, 1.0f)
        prefs.edit().putFloat(KEY_BLUR_GLASS_REFRACTION, clamped).apply()
        _blurGlassRefraction.value = clamped
        syncBlurSettings()
    }

    fun setBlurGlassSpecular(specular: Float) {
        val clamped = specular.coerceIn(0f, 1.0f)
        prefs.edit().putFloat(KEY_BLUR_GLASS_SPECULAR, clamped).apply()
        _blurGlassSpecular.value = clamped
        syncBlurSettings()
    }

    fun setBlurGlassChromatic(chromatic: Float) {
        val clamped = chromatic.coerceIn(0f, 1.0f)
        prefs.edit().putFloat(KEY_BLUR_GLASS_CHROMATIC, clamped).apply()
        _blurGlassChromatic.value = clamped
        syncBlurSettings()
    }

    fun setBlurGlassSurfaceProfile(profile: com.hanan_bhatti.cobalt.ui.components.common.CobaltGlassSurfaceProfile) {
        prefs.edit().putString(KEY_BLUR_GLASS_PROFILE, profile.name).apply()
        _blurGlassProfile.value = profile
        syncBlurSettings()
    }

    fun setBlurLiquidMorphEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BLUR_LIQUID_MORPH, enabled).apply()
        _blurLiquidMorph.value = enabled
        syncBlurSettings()
    }

    fun setBlurProgressiveEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BLUR_PROGRESSIVE, enabled).apply()
        _blurProgressive.value = enabled
        syncBlurSettings()
    }

    fun setBlurPerformanceMode(mode: CobaltBlurPerformanceMode) {
        prefs.edit().putString(KEY_BLUR_PERFORMANCE_MODE, mode.name).apply()
        _blurPerformanceMode.value = mode
        syncBlurSettings()
    }

    fun setBlurDialogBackdropEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BLUR_DIALOG_BACKDROP, enabled).apply()
        _blurDialogBackdrop.value = enabled
        syncBlurSettings()
    }

    fun resetBlurSettings() {
        prefs.edit()
            .putInt(KEY_BLUR_RADIUS, CobaltBlurSettings.DEFAULT_BLUR_RADIUS_DP)
            .putFloat(KEY_BLUR_OPACITY, CobaltBlurSettings.DEFAULT_TINT_STRENGTH)
            .putFloat(KEY_BLUR_NOISE_FACTOR, CobaltBlurSettings.DEFAULT_NOISE_FACTOR)
            .putFloat(KEY_BLUR_INPUT_SCALE, CobaltBlurSettings.DEFAULT_INPUT_SCALE)
            .putFloat(KEY_BLUR_EFFECT_ALPHA, CobaltBlurSettings.DEFAULT_EFFECT_ALPHA)
            .putFloat(KEY_BLUR_VIBRANCY, CobaltBlurSettings.DEFAULT_VIBRANCY)
            .putFloat(KEY_BLUR_EDGE_FADE, CobaltBlurSettings.DEFAULT_EDGE_FADE)
            .putString(KEY_BLUR_SURFACE_STYLE, CobaltBlurSurfaceStyle.FROSTED.name)
            .putInt(KEY_BLUR_GLASS_RADIUS, CobaltBlurSettings.DEFAULT_GLASS_BLUR_RADIUS_DP)
            .putFloat(KEY_BLUR_GLASS_REFRACTION, CobaltBlurSettings.DEFAULT_GLASS_REFRACTION)
            .putFloat(KEY_BLUR_GLASS_SPECULAR, CobaltBlurSettings.DEFAULT_GLASS_SPECULAR)
            .putFloat(KEY_BLUR_GLASS_CHROMATIC, CobaltBlurSettings.DEFAULT_GLASS_CHROMATIC)
            .putString(KEY_BLUR_GLASS_PROFILE, com.hanan_bhatti.cobalt.ui.components.common.CobaltGlassSurfaceProfile.SQUIRCLE.name)
            .putBoolean(KEY_BLUR_LIQUID_MORPH, CobaltBlurSettings.DEFAULT_LIQUID_MORPH)
            .putBoolean(KEY_BLUR_PROGRESSIVE, CobaltBlurSettings.DEFAULT_PROGRESSIVE_BLUR)
            .putString(KEY_BLUR_PERFORMANCE_MODE, CobaltBlurPerformanceMode.BALANCED.name)
            .putBoolean(KEY_BLUR_DIALOG_BACKDROP, CobaltBlurSettings.DEFAULT_DIALOG_BACKDROP_BLUR)
            .apply()
        _blurRadius.value = CobaltBlurSettings.DEFAULT_BLUR_RADIUS_DP
        _blurOpacity.value = CobaltBlurSettings.DEFAULT_TINT_STRENGTH
        _blurNoiseFactor.value = CobaltBlurSettings.DEFAULT_NOISE_FACTOR
        _blurInputScale.value = CobaltBlurSettings.DEFAULT_INPUT_SCALE
        _blurEffectAlpha.value = CobaltBlurSettings.DEFAULT_EFFECT_ALPHA
        _blurVibrancy.value = CobaltBlurSettings.DEFAULT_VIBRANCY
        _blurEdgeFade.value = CobaltBlurSettings.DEFAULT_EDGE_FADE
        _blurSurfaceStyle.value = CobaltBlurSurfaceStyle.FROSTED
        _blurGlassRadius.value = CobaltBlurSettings.DEFAULT_GLASS_BLUR_RADIUS_DP
        _blurGlassRefraction.value = CobaltBlurSettings.DEFAULT_GLASS_REFRACTION
        _blurGlassSpecular.value = CobaltBlurSettings.DEFAULT_GLASS_SPECULAR
        _blurGlassChromatic.value = CobaltBlurSettings.DEFAULT_GLASS_CHROMATIC
        _blurGlassProfile.value = com.hanan_bhatti.cobalt.ui.components.common.CobaltGlassSurfaceProfile.SQUIRCLE
        _blurLiquidMorph.value = CobaltBlurSettings.DEFAULT_LIQUID_MORPH
        _blurProgressive.value = CobaltBlurSettings.DEFAULT_PROGRESSIVE_BLUR
        _blurPerformanceMode.value = CobaltBlurPerformanceMode.BALANCED
        _blurDialogBackdrop.value = CobaltBlurSettings.DEFAULT_DIALOG_BACKDROP_BLUR
        syncBlurSettings()
    }

    fun setDynamicColor(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DYNAMIC_COLOR, enabled).apply()
        _dynamicColor.value = enabled
        notifyAppearanceChanged()
    }

    fun setColorTheme(theme: com.hanan_bhatti.cobalt.ui.theme.AppColorTheme) {
        prefs.edit().putString(KEY_COLOR_THEME, theme.key).apply()
        _colorTheme.value = theme
        notifyAppearanceChanged()
    }

    fun setDynamicColorVariant(variant: com.hanan_bhatti.cobalt.ui.theme.DynamicColorVariant) {
        prefs.edit().putString(KEY_DYNAMIC_COLOR_VARIANT, variant.key).apply()
        _dynamicColorVariant.value = variant
        notifyAppearanceChanged()
    }

    fun setAutoUpdateCheckEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_UPDATE_CHECK, enabled).apply()
        _isAutoUpdateCheckEnabled.value = enabled
    }

    fun setFloatingScrollbarEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_FLOATING_SCROLLBAR_ENABLED, enabled).apply()
        _floatingScrollbarEnabled.value = enabled
    }

    fun setFloatingScrollbarNotes(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_FLOATING_SCROLLBAR_NOTES, enabled).apply()
        _floatingScrollbarNotes.value = enabled
    }

    fun setFloatingScrollbarHome(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_FLOATING_SCROLLBAR_HOME, enabled).apply()
        _floatingScrollbarHome.value = enabled
    }

    fun setFloatingScrollbarMediaHub(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_FLOATING_SCROLLBAR_MEDIA_HUB, enabled).apply()
        _floatingScrollbarMediaHub.value = enabled
    }

    fun setHomeFilterFolder(folder: String) {
        prefs.edit().putString(KEY_HOME_FILTER_FOLDER, folder).apply()
        _homeFilterFolder.value = folder
    }

    fun setHomeSortOrder(sort: String) {
        prefs.edit().putString(KEY_HOME_SORT_ORDER, sort).apply()
        _homeSortOrder.value = sort
    }

    fun setMediaHubFilterStatus(status: String) {
        prefs.edit().putString(KEY_MEDIA_HUB_FILTER_STATUS, status).apply()
        _mediaHubFilterStatus.value = status
    }

    fun setMediaHubFilterType(type: String) {
        prefs.edit().putString(KEY_MEDIA_HUB_FILTER_TYPE, type).apply()
        _mediaHubFilterType.value = type
    }

    fun setMediaHubFilterGenre(genre: String) {
        prefs.edit().putString(KEY_MEDIA_HUB_FILTER_GENRE, genre).apply()
        _mediaHubFilterGenre.value = genre
    }

    fun setMediaHubSortOrder(sort: String) {
        prefs.edit().putString(KEY_MEDIA_HUB_SORT_ORDER, sort).apply()
        _mediaHubSortOrder.value = sort
    }

    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        when (key) {
            "hide_recents" -> _hideRecents.value = prefs.getBoolean("hide_recents", false)
            KEY_GEMINI_API_KEY -> _geminiApiKey.value = secrets.get(KEY_GEMINI_API_KEY) ?: ""
            KEY_SELECTED_MODEL -> _selectedModel.value =
                prefs.getString(KEY_SELECTED_MODEL, "") ?: ""
            KEY_SELECTED_AUDIO_MODEL -> _selectedAudioModel.value =
                prefs.getString(KEY_SELECTED_AUDIO_MODEL, "") ?: ""
            KEY_CUSTOM_OCR_PROMPT -> _customOcrPrompt.value =
                prefs.getString(KEY_CUSTOM_OCR_PROMPT, "") ?: ""

            KEY_OCR_SENSITIVITY -> _ocrSensitivity.value = prefs.getString(KEY_OCR_SENSITIVITY, "Medium") ?: "Medium"
            KEY_THEME_MODE -> _themeMode.value = prefs.getString(KEY_THEME_MODE, "Light") ?: "Light"
            KEY_FLOATING_OCR -> _isFloatingOcrEnabled.value = prefs.getBoolean(KEY_FLOATING_OCR, false)
            KEY_EDGE_HEIGHT -> _edgePanelHeight.value = prefs.getInt(KEY_EDGE_HEIGHT, 100)
            KEY_EDGE_THICKNESS -> _edgePanelThickness.value = prefs.getInt(KEY_EDGE_THICKNESS, 6)
            KEY_EDGE_OPACITY -> _edgePanelOpacity.value = prefs.getFloat(KEY_EDGE_OPACITY, 0.7f)
            KEY_EDGE_SIDE -> _edgePanelSide.value = prefs.getString(KEY_EDGE_SIDE, "Right") ?: "Right"
            KEY_EDGE_Y_PERCENT -> _edgePanelYPercent.value = prefs.getFloat(KEY_EDGE_Y_PERCENT, 0.4f)
            KEY_HAS_DISMISSED_ONBOARDING -> _hasDismissedOnboarding.value =
                prefs.getBoolean(KEY_HAS_DISMISSED_ONBOARDING, false)

            KEY_RECENT_CAPTURES_EXPANDED -> _isRecentCapturesExpanded.value =
                prefs.getBoolean(KEY_RECENT_CAPTURES_EXPANDED, true)

            KEY_IS_LIST_VIEW -> _isListView.value = prefs.getBoolean(KEY_IS_LIST_VIEW, true)
            KEY_MEDIA_HUB_IS_LIST_VIEW -> _mediaHubIsListView.value = prefs.getBoolean(KEY_MEDIA_HUB_IS_LIST_VIEW, false)
            KEY_FOLDER_IS_GRID_VIEW -> _folderIsGridView.value = prefs.getBoolean(KEY_FOLDER_IS_GRID_VIEW, false)
            KEY_IMAGE_GALLERY_IS_GRID -> _imageGalleryIsGrid.value = prefs.getBoolean(KEY_IMAGE_GALLERY_IS_GRID, false)
            KEY_FORCE_DISABLE_BLUR -> {
                _forceDisableBlur.value = prefs.getBoolean(KEY_FORCE_DISABLE_BLUR, false)
                syncBlurSettings()
                syncPerformanceEngineControls()
            }
            KEY_PERFORMANCE_MODE -> {
                _performanceMode.value = readPerformanceMode(prefs)
                syncPerformanceEngineControls()
            }
            KEY_BATTERY_SAVER_BLUR_POLICY -> {
                _batterySaverBlurPolicy.value = readBatterySaverBlurPolicy(prefs)
                syncPerformanceEngineControls()
            }
            KEY_REDUCE_ANIMATIONS -> {
                _reduceAnimations.value = prefs.getBoolean(KEY_REDUCE_ANIMATIONS, false)
                syncPerformanceEngineControls()
            }
            KEY_BLUR_RADIUS -> {
                _blurRadius.value = prefs.getInt(KEY_BLUR_RADIUS, CobaltBlurSettings.DEFAULT_BLUR_RADIUS_DP)
                syncBlurSettings()
            }
            KEY_BLUR_OPACITY -> {
                _blurOpacity.value = prefs.getFloat(KEY_BLUR_OPACITY, CobaltBlurSettings.DEFAULT_TINT_STRENGTH)
                syncBlurSettings()
            }
            KEY_BLUR_NOISE_FACTOR -> {
                _blurNoiseFactor.value = prefs.getFloat(KEY_BLUR_NOISE_FACTOR, CobaltBlurSettings.DEFAULT_NOISE_FACTOR)
                syncBlurSettings()
            }
            KEY_BLUR_INPUT_SCALE -> {
                _blurInputScale.value = prefs.getFloat(KEY_BLUR_INPUT_SCALE, CobaltBlurSettings.DEFAULT_INPUT_SCALE)
                syncBlurSettings()
            }
            KEY_BLUR_EFFECT_ALPHA -> {
                _blurEffectAlpha.value = prefs.getFloat(KEY_BLUR_EFFECT_ALPHA, CobaltBlurSettings.DEFAULT_EFFECT_ALPHA)
                syncBlurSettings()
            }
            KEY_BLUR_VIBRANCY -> {
                _blurVibrancy.value = prefs.getFloat(KEY_BLUR_VIBRANCY, CobaltBlurSettings.DEFAULT_VIBRANCY)
                syncBlurSettings()
            }
            KEY_BLUR_EDGE_FADE -> {
                _blurEdgeFade.value = prefs.getFloat(KEY_BLUR_EDGE_FADE, CobaltBlurSettings.DEFAULT_EDGE_FADE)
                syncBlurSettings()
            }
            KEY_BLUR_SURFACE_STYLE -> {
                _blurSurfaceStyle.value = readBlurSurfaceStyle(prefs)
                syncBlurSettings()
            }
            KEY_BLUR_GLASS_RADIUS -> {
                _blurGlassRadius.value = prefs.getInt(KEY_BLUR_GLASS_RADIUS, CobaltBlurSettings.DEFAULT_GLASS_BLUR_RADIUS_DP)
                syncBlurSettings()
            }
            KEY_BLUR_GLASS_REFRACTION -> {
                _blurGlassRefraction.value = prefs.getFloat(KEY_BLUR_GLASS_REFRACTION, CobaltBlurSettings.DEFAULT_GLASS_REFRACTION)
                syncBlurSettings()
            }
            KEY_BLUR_GLASS_SPECULAR -> {
                _blurGlassSpecular.value = prefs.getFloat(KEY_BLUR_GLASS_SPECULAR, CobaltBlurSettings.DEFAULT_GLASS_SPECULAR)
                syncBlurSettings()
            }
            KEY_BLUR_GLASS_CHROMATIC -> {
                _blurGlassChromatic.value = prefs.getFloat(KEY_BLUR_GLASS_CHROMATIC, CobaltBlurSettings.DEFAULT_GLASS_CHROMATIC)
                syncBlurSettings()
            }
            KEY_BLUR_GLASS_PROFILE -> {
                _blurGlassProfile.value = readBlurGlassProfile(prefs)
                syncBlurSettings()
            }
            KEY_BLUR_LIQUID_MORPH -> {
                _blurLiquidMorph.value = prefs.getBoolean(KEY_BLUR_LIQUID_MORPH, CobaltBlurSettings.DEFAULT_LIQUID_MORPH)
                syncBlurSettings()
            }
            KEY_BLUR_PROGRESSIVE -> {
                _blurProgressive.value = prefs.getBoolean(KEY_BLUR_PROGRESSIVE, CobaltBlurSettings.DEFAULT_PROGRESSIVE_BLUR)
                syncBlurSettings()
            }
            KEY_BLUR_PERFORMANCE_MODE -> {
                _blurPerformanceMode.value = readBlurPerformanceMode(prefs)
                syncBlurSettings()
            }
            KEY_BLUR_DIALOG_BACKDROP -> {
                _blurDialogBackdrop.value = prefs.getBoolean(KEY_BLUR_DIALOG_BACKDROP, CobaltBlurSettings.DEFAULT_DIALOG_BACKDROP_BLUR)
                syncBlurSettings()
            }
            KEY_DYNAMIC_COLOR -> _dynamicColor.value = prefs.getBoolean(KEY_DYNAMIC_COLOR, true)
            KEY_COLOR_THEME -> _colorTheme.value = readColorTheme(prefs)
            KEY_DYNAMIC_COLOR_VARIANT -> _dynamicColorVariant.value = readDynamicColorVariant(prefs)
            KEY_FLOATING_SCROLLBAR_ENABLED -> _floatingScrollbarEnabled.value = prefs.getBoolean(KEY_FLOATING_SCROLLBAR_ENABLED, true)
            KEY_FLOATING_SCROLLBAR_NOTES -> _floatingScrollbarNotes.value = prefs.getBoolean(KEY_FLOATING_SCROLLBAR_NOTES, true)
            KEY_FLOATING_SCROLLBAR_HOME -> _floatingScrollbarHome.value = prefs.getBoolean(KEY_FLOATING_SCROLLBAR_HOME, true)
            KEY_FLOATING_SCROLLBAR_MEDIA_HUB -> _floatingScrollbarMediaHub.value = prefs.getBoolean(KEY_FLOATING_SCROLLBAR_MEDIA_HUB, true)
            KEY_AUTO_UPDATE_CHECK -> _isAutoUpdateCheckEnabled.value = prefs.getBoolean(KEY_AUTO_UPDATE_CHECK, false)
            KEY_EDGE_ANIM_PRESET -> _edgePanelAnimPreset.value = prefs.getString(KEY_EDGE_ANIM_PRESET, "Smooth") ?: "Smooth"
            KEY_EDGE_ANIM_STIFFNESS -> _edgePanelAnimStiffness.value = prefs.getFloat(KEY_EDGE_ANIM_STIFFNESS, 340f)
            KEY_EDGE_ANIM_DAMPING -> _edgePanelAnimDamping.value = prefs.getFloat(KEY_EDGE_ANIM_DAMPING, 0.72f)
            KEY_PROFILE_ARCHIVE_STYLE -> _profileArchiveStyle.value = prefs.getString(KEY_PROFILE_ARCHIVE_STYLE, "pills") ?: "pills"
            KEY_FOLDER_RANKING_ENABLED -> _isFolderRankingEnabled.value = prefs.getBoolean(KEY_FOLDER_RANKING_ENABLED, true)
            KEY_HOME_FILTER_FOLDER -> _homeFilterFolder.value = prefs.getString(KEY_HOME_FILTER_FOLDER, "All") ?: "All"
            KEY_HOME_SORT_ORDER -> _homeSortOrder.value = prefs.getString(KEY_HOME_SORT_ORDER, "Newest") ?: "Newest"
            KEY_MEDIA_HUB_FILTER_STATUS -> _mediaHubFilterStatus.value = prefs.getString(KEY_MEDIA_HUB_FILTER_STATUS, "All") ?: "All"
            KEY_MEDIA_HUB_FILTER_TYPE -> _mediaHubFilterType.value = prefs.getString(KEY_MEDIA_HUB_FILTER_TYPE, "All Types") ?: "All Types"
            KEY_MEDIA_HUB_FILTER_GENRE -> _mediaHubFilterGenre.value = prefs.getString(KEY_MEDIA_HUB_FILTER_GENRE, "All Genres") ?: "All Genres"
            KEY_MEDIA_HUB_SORT_ORDER -> _mediaHubSortOrder.value = prefs.getString(KEY_MEDIA_HUB_SORT_ORDER, "Default") ?: "Default"
            KEY_USE_CUSTOM_FONT, KEY_APPLY_TO_APP_UI, KEY_TEXT_FONT, KEY_CODE_FONT,
            KEY_FONT_SIZE, KEY_FONT_WEIGHT, KEY_LINE_HEIGHT, KEY_LETTER_SPACING,
            KEY_PARAGRAPH_SPACING, KEY_TYPOGRAPHY_PRESET -> {
                _typographyPrefs.value = loadTypographyPrefsInternal()
            }
        }
    }

    init {
        prefs.registerOnSharedPreferenceChangeListener(prefListener)
        prefs.registerOnSharedPreferenceChangeListener(listener)
        syncWhatsNewVersionState()
        syncPerformanceEngineControls()
    }

    companion object {
        const val KEY_PROFILE_ARCHIVE_STYLE = "profile_archive_style"
        const val KEY_ARCHIVE_CARD_STYLE = "archive_card_style"
        const val CARD_STYLE_EDITORIAL = "Editorial"
        const val CARD_STYLE_CLASSIC = "Classic"
        const val KEY_FOLDER_RANKING_ENABLED = "folder_ranking_enabled"
        const val KEY_GEMINI_API_KEY = "gemini_api_key"
        const val KEY_SELECTED_MODEL = "selected_model"
        const val KEY_SELECTED_AUDIO_MODEL = "selected_audio_model"
        const val KEY_CUSTOM_OCR_PROMPT = "custom_ocr_prompt"

        const val DEFAULT_OCR_PROMPT = """You are a precise OCR and formatting engine. Extract all text from this image.

FORMATTING RULES for extractedText:
- Preserve bold text using **bold** markdown syntax.
- Preserve headings using # / ## / ### based on visual hierarchy (font size, weight, position).
- Preserve bullet points and numbered lists using standard Markdown syntax (- item, 1. item).
- If the text is written right-to-left (e.g. Urdu, Arabic), preserve the original script and reading order exactly. Do not transliterate, translate, or reorder the words.
- Preserve paragraph breaks and line breaks as they visually appear.
- Do not invent formatting that is not visually present in the image.

URL EXTRACTION RULES for urls:
- Transcribe every URL or web address character-for-character with maximum precision, including hyphens, underscores, dots, subdomains, and path segments. Do not guess, simplify, or "clean up" a URL — copy it exactly as it visually appears.
- If a URL has no scheme (e.g. "example.com" or "my-site.dev"), prepend "https://" without altering any other character.
- If you are not fully confident in a specific character within a URL (e.g. due to blur or small font), re-examine that specific region of the image before finalizing your answer, prioritizing accuracy over speed."""
        private const val KEY_OCR_SENSITIVITY = "ocr_sensitivity"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_FLOATING_OCR = "floating_ocr_enabled"
        private const val KEY_EDGE_HEIGHT = "edge_panel_height"
        private const val KEY_EDGE_THICKNESS = "edge_panel_thickness"
        private const val KEY_EDGE_OPACITY = "edge_panel_opacity"
        private const val KEY_EDGE_SIDE = "edge_panel_side"
        private const val KEY_EDGE_Y_PERCENT = "edge_panel_y_percent"
        private const val KEY_HAS_DISMISSED_ONBOARDING = "has_dismissed_onboarding"
        private const val KEY_HAS_SEEN_BACKUP_DISCOVERY = "has_seen_backup_discovery"
        private const val KEY_HAS_SEEN_BOOKMARK_IMPORT_DISCOVERY = "has_seen_bookmark_import_discovery"
        private const val KEY_SEEN_EXPLORE_TIPS = "seen_explore_tips"
        private const val KEY_DEVELOPER_MODE_UNLOCKED = "developer_mode_unlocked"
        private const val KEY_SEEN_WHATS_NEW_KEYS = "seen_whats_new_keys"
        private const val KEY_LAST_SEEN_VERSION_CODE = "last_seen_version_code"
        private const val KEY_RECENT_CAPTURES_EXPANDED = "recent_captures_expanded"
        private const val KEY_IS_LIST_VIEW = "is_list_view"
        private const val KEY_MEDIA_HUB_IS_LIST_VIEW = "media_hub_is_list_view"
        private const val KEY_FOLDER_IS_GRID_VIEW = "folder_is_grid_view"
        private const val KEY_IMAGE_GALLERY_IS_GRID = "image_gallery_is_grid"
        const val KEY_FORCE_DISABLE_BLUR = "force_disable_blur"
        const val KEY_PERFORMANCE_MODE = "performance_mode"
        const val KEY_BATTERY_SAVER_BLUR_POLICY = "battery_saver_blur_policy"
        const val KEY_REDUCE_ANIMATIONS = "reduce_animations"
        const val KEY_BLUR_RADIUS = "blur_radius"
        const val KEY_BLUR_OPACITY = "blur_opacity"
        const val KEY_BLUR_NOISE_FACTOR = "blur_noise_factor"
        const val KEY_BLUR_INPUT_SCALE = "blur_input_scale"
        const val KEY_BLUR_EFFECT_ALPHA = "blur_effect_alpha"
        const val KEY_BLUR_VIBRANCY = "blur_vibrancy"
        const val KEY_BLUR_EDGE_FADE = "blur_edge_fade"
        const val KEY_BLUR_SURFACE_STYLE = "blur_surface_style"
        const val KEY_BLUR_GLASS_RADIUS = "blur_glass_radius"
        const val KEY_BLUR_GLASS_REFRACTION = "blur_glass_refraction"
        const val KEY_BLUR_GLASS_SPECULAR = "blur_glass_specular"
        const val KEY_BLUR_GLASS_CHROMATIC = "blur_glass_chromatic"
        const val KEY_BLUR_GLASS_PROFILE = "blur_glass_profile"
        const val KEY_FULL_APP_LOCK = "security_full_app_lock"
        const val KEY_BIOMETRIC_UNLOCK = "security_biometric_unlock"
        const val KEY_DISABLE_BIOMETRIC_WITH_DECOY = "security_disable_biometric_with_decoy"
        const val KEY_LOCK_TIMEOUT_MS = "security_lock_timeout_ms"
        const val KEY_HIDE_LOCKED_ITEMS = "security_hide_locked_items"
        const val KEY_ENCRYPT_LARGE_VIDEOS = "security_encrypt_large_videos"
        const val KEY_LOCKED_FOLDERS = "security_locked_folders"
        const val KEY_LOCKED_CATEGORIES = "security_locked_categories"
        const val KEY_BLUR_LIQUID_MORPH = "blur_liquid_morph"
        const val KEY_BLUR_PROGRESSIVE = "blur_progressive"
        const val KEY_BLUR_PERFORMANCE_MODE = "blur_performance_mode"
        const val KEY_BLUR_DIALOG_BACKDROP = "blur_dialog_backdrop"
        private const val KEY_DYNAMIC_COLOR = "dynamic_color"
        private const val KEY_USE_MATERIAL_NAV_BAR = "use_material_nav_bar"
        const val KEY_COLOR_THEME = "color_theme"
        const val KEY_DYNAMIC_COLOR_VARIANT = "dynamic_color_variant"
        private const val KEY_FLOATING_SCROLLBAR_ENABLED = "floating_scrollbar_enabled"
        private const val KEY_FLOATING_SCROLLBAR_NOTES = "floating_scrollbar_notes"
        private const val KEY_FLOATING_SCROLLBAR_HOME = "floating_scrollbar_home"
        private const val KEY_FLOATING_SCROLLBAR_MEDIA_HUB = "floating_scrollbar_media_hub"
        private const val KEY_AUTO_UPDATE_CHECK = "auto_update_check_enabled"
        private const val KEY_EDGE_ANIM_PRESET = "edge_panel_anim_preset"
        private const val KEY_EDGE_ANIM_STIFFNESS = "edge_panel_anim_stiffness"
        private const val KEY_EDGE_ANIM_DAMPING = "edge_panel_anim_damping"
        private const val KEY_HOME_FILTER_FOLDER = "home_filter_folder"
        private const val KEY_HOME_SORT_ORDER = "home_sort_order"
        private const val KEY_MEDIA_HUB_FILTER_STATUS = "media_hub_filter_status"
        private const val KEY_MEDIA_HUB_FILTER_TYPE = "media_hub_filter_type"
        private const val KEY_MEDIA_HUB_FILTER_GENRE = "media_hub_filter_genre"
        private const val KEY_MEDIA_HUB_SORT_ORDER = "media_hub_sort_order"

        const val KEY_USE_CUSTOM_FONT = "pref_use_custom_font"
        const val KEY_APPLY_TO_APP_UI = "pref_apply_to_app_ui"
        const val KEY_TEXT_FONT = "pref_text_font"
        const val KEY_CODE_FONT = "pref_code_font"
        const val KEY_FONT_SIZE = "pref_font_size"
        const val KEY_FONT_WEIGHT = "pref_font_weight"
        const val KEY_LINE_HEIGHT = "pref_line_height"
        const val KEY_LETTER_SPACING = "pref_letter_spacing"
        const val KEY_PARAGRAPH_SPACING = "pref_paragraph_spacing"
        const val KEY_TYPOGRAPHY_PRESET = "pref_typography_preset"

        fun readTypography(prefs: SharedPreferences): TypographyPrefs {
            return TypographyPrefs(
                useCustomFont = prefs.getBoolean(KEY_USE_CUSTOM_FONT, true),
                applyToAppUi = prefs.getBoolean(KEY_APPLY_TO_APP_UI, false),
                textFont = TextFontFamily.fromKey(prefs.getString(KEY_TEXT_FONT, "inter")),
                codeFont = CodeFontFamily.fromKey(prefs.getString(KEY_CODE_FONT, "jetbrains_mono")),
                fontSize = prefs.getInt(KEY_FONT_SIZE, 16),
                fontWeight = prefs.getInt(KEY_FONT_WEIGHT, 400),
                lineHeight = prefs.getFloat(KEY_LINE_HEIGHT, 1.5f),
                letterSpacing = prefs.getFloat(KEY_LETTER_SPACING, 0.0f),
                paragraphSpacing = prefs.getInt(KEY_PARAGRAPH_SPACING, 8),
                preset = TypographyPreset.fromKey(prefs.getString(KEY_TYPOGRAPHY_PRESET, "comfortable"))
            ).validated()
        }

        private fun readBlurSurfaceStyle(prefs: SharedPreferences): CobaltBlurSurfaceStyle =
            runCatching {
                CobaltBlurSurfaceStyle.valueOf(
                    prefs.getString(KEY_BLUR_SURFACE_STYLE, CobaltBlurSurfaceStyle.FROSTED.name)
                        ?: CobaltBlurSurfaceStyle.FROSTED.name
                )
            }.getOrDefault(CobaltBlurSurfaceStyle.FROSTED)

        private fun readBlurGlassProfile(prefs: SharedPreferences): com.hanan_bhatti.cobalt.ui.components.common.CobaltGlassSurfaceProfile =
            runCatching {
                com.hanan_bhatti.cobalt.ui.components.common.CobaltGlassSurfaceProfile.valueOf(
                    prefs.getString(KEY_BLUR_GLASS_PROFILE, com.hanan_bhatti.cobalt.ui.components.common.CobaltGlassSurfaceProfile.SQUIRCLE.name)
                        ?: com.hanan_bhatti.cobalt.ui.components.common.CobaltGlassSurfaceProfile.SQUIRCLE.name
                )
            }.getOrDefault(com.hanan_bhatti.cobalt.ui.components.common.CobaltGlassSurfaceProfile.SQUIRCLE)

        private fun readBlurPerformanceMode(prefs: SharedPreferences): CobaltBlurPerformanceMode =
            runCatching {
                CobaltBlurPerformanceMode.valueOf(
                    prefs.getString(KEY_BLUR_PERFORMANCE_MODE, CobaltBlurPerformanceMode.BALANCED.name)
                        ?: CobaltBlurPerformanceMode.BALANCED.name
                )
            }.getOrDefault(CobaltBlurPerformanceMode.BALANCED)

        fun readPerformanceMode(prefs: SharedPreferences): com.hanan_bhatti.cobalt.core.performance.PerformanceModePreference =
            runCatching {
                com.hanan_bhatti.cobalt.core.performance.PerformanceModePreference.valueOf(
                    prefs.getString(KEY_PERFORMANCE_MODE, com.hanan_bhatti.cobalt.core.performance.PerformanceModePreference.AUTO.name)
                        ?: com.hanan_bhatti.cobalt.core.performance.PerformanceModePreference.AUTO.name
                )
            }.getOrDefault(com.hanan_bhatti.cobalt.core.performance.PerformanceModePreference.AUTO)

        fun readBatterySaverBlurPolicy(prefs: SharedPreferences): com.hanan_bhatti.cobalt.core.performance.BatterySaverBlurPolicy =
            runCatching {
                com.hanan_bhatti.cobalt.core.performance.BatterySaverBlurPolicy.valueOf(
                    prefs.getString(KEY_BATTERY_SAVER_BLUR_POLICY, com.hanan_bhatti.cobalt.core.performance.BatterySaverBlurPolicy.AUTO_DISABLE.name)
                        ?: com.hanan_bhatti.cobalt.core.performance.BatterySaverBlurPolicy.AUTO_DISABLE.name
                )
            }.getOrDefault(com.hanan_bhatti.cobalt.core.performance.BatterySaverBlurPolicy.AUTO_DISABLE)

        fun readBlurSettings(prefs: SharedPreferences): CobaltBlurSettings {
            return CobaltBlurSettings(
                enabled = !prefs.getBoolean(KEY_FORCE_DISABLE_BLUR, false),
                blurRadiusDp = prefs.getInt(KEY_BLUR_RADIUS, CobaltBlurSettings.DEFAULT_BLUR_RADIUS_DP).coerceIn(4, 50),
                tintStrength = prefs.getFloat(KEY_BLUR_OPACITY, CobaltBlurSettings.DEFAULT_TINT_STRENGTH).coerceIn(0f, 0.80f),
                noiseFactor = prefs.getFloat(KEY_BLUR_NOISE_FACTOR, CobaltBlurSettings.DEFAULT_NOISE_FACTOR).coerceIn(0f, 0.45f),
                inputScale = prefs.getFloat(KEY_BLUR_INPUT_SCALE, CobaltBlurSettings.DEFAULT_INPUT_SCALE).coerceIn(0.25f, 1.0f),
                effectAlpha = prefs.getFloat(KEY_BLUR_EFFECT_ALPHA, CobaltBlurSettings.DEFAULT_EFFECT_ALPHA).coerceIn(0.25f, 1.0f),
                vibrancy = prefs.getFloat(KEY_BLUR_VIBRANCY, CobaltBlurSettings.DEFAULT_VIBRANCY).coerceIn(0f, 1.0f),
                edgeFade = prefs.getFloat(KEY_BLUR_EDGE_FADE, CobaltBlurSettings.DEFAULT_EDGE_FADE).coerceIn(0f, 0.75f),
                fallbackOpacity = CobaltBlurSettings.DEFAULT_FALLBACK_OPACITY,
                surfaceStyle = readBlurSurfaceStyle(prefs),
                glassBlurRadiusDp = prefs.getInt(KEY_BLUR_GLASS_RADIUS, CobaltBlurSettings.DEFAULT_GLASS_BLUR_RADIUS_DP).coerceIn(0, 28),
                glassRefraction = prefs.getFloat(KEY_BLUR_GLASS_REFRACTION, CobaltBlurSettings.DEFAULT_GLASS_REFRACTION).coerceIn(0f, 1.0f),
                glassSpecular = prefs.getFloat(KEY_BLUR_GLASS_SPECULAR, CobaltBlurSettings.DEFAULT_GLASS_SPECULAR).coerceIn(0f, 1.0f),
                glassChromatic = prefs.getFloat(KEY_BLUR_GLASS_CHROMATIC, CobaltBlurSettings.DEFAULT_GLASS_CHROMATIC).coerceIn(0f, 1.0f),
                glassSurfaceProfile = readBlurGlassProfile(prefs),
                liquidMorphEnabled = prefs.getBoolean(KEY_BLUR_LIQUID_MORPH, CobaltBlurSettings.DEFAULT_LIQUID_MORPH),
                progressiveBlurEnabled = prefs.getBoolean(KEY_BLUR_PROGRESSIVE, CobaltBlurSettings.DEFAULT_PROGRESSIVE_BLUR),
                performanceMode = readBlurPerformanceMode(prefs),
                dialogBackdropBlurEnabled = prefs.getBoolean(KEY_BLUR_DIALOG_BACKDROP, CobaltBlurSettings.DEFAULT_DIALOG_BACKDROP_BLUR)
            )
        }

        fun readColorTheme(prefs: SharedPreferences): com.hanan_bhatti.cobalt.ui.theme.AppColorTheme =
            com.hanan_bhatti.cobalt.ui.theme.AppColorTheme.fromKey(prefs.getString(KEY_COLOR_THEME, null))

        fun readDynamicColorVariant(prefs: SharedPreferences): com.hanan_bhatti.cobalt.ui.theme.DynamicColorVariant =
            com.hanan_bhatti.cobalt.ui.theme.DynamicColorVariant.fromKey(prefs.getString(KEY_DYNAMIC_COLOR_VARIANT, null))
    }
}
