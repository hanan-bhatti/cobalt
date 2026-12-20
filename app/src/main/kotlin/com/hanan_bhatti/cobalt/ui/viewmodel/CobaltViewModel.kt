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

package com.hanan_bhatti.cobalt.ui.viewmodel

import com.hanan_bhatti.cobalt.ui.components.common.labelResource

import android.app.Application
import coil3.request.allowHardware
import coil3.toBitmap
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.hanan_bhatti.cobalt.util.SafeLogger as Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.hanan_bhatti.cobalt.media.toSavedMedia
import com.hanan_bhatti.cobalt.data.model.ImageAttachment
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.notes.EditorEditFailure
import com.hanan_bhatti.cobalt.notes.editorEditMessage
import com.hanan_bhatti.cobalt.data.model.SavedItemType
import com.hanan_bhatti.cobalt.data.model.allImagePaths
import com.hanan_bhatti.cobalt.data.model.calculateSizeBytes
import com.hanan_bhatti.cobalt.data.model.resolvedImageAttachments
import com.hanan_bhatti.cobalt.data.repository.CobaltRepository
import com.hanan_bhatti.cobalt.data.remote.MediaSearchResultItem
import com.hanan_bhatti.cobalt.util.ItemTitleResolver
import com.hanan_bhatti.cobalt.util.displayTitle
import com.hanan_bhatti.cobalt.util.loadTitleFallbacks
import com.hanan_bhatti.cobalt.widget.WidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import com.hanan_bhatti.cobalt.ui.components.common.CobaltBlurPerformanceMode
import com.hanan_bhatti.cobalt.ui.components.common.CobaltBlurSurfaceStyle
import com.hanan_bhatti.cobalt.ui.components.common.CobaltGlassSurfaceProfile
import com.hanan_bhatti.cobalt.util.ClipboardUrlHelper

class CobaltViewModel(application: Application) : AndroidViewModel(application) {

    private val context = application.applicationContext
    private val repository = CobaltRepository(context)
    val bookmarkTransfer = com.hanan_bhatti.cobalt.bookmarks.BookmarkTransferController(context, viewModelScope)
    private val fileEditor = com.hanan_bhatti.cobalt.notes.FileEditorSession(context, viewModelScope)
    val fileEditorState = fileEditor.state
    fun enableContinuousEditor() = fileEditor.enableContinuous()
    fun continuousEditorChanged(document: com.hanan_bhatti.cobalt.notes.ContinuousNoteDocument) = fileEditor.continuousChanged(document)
    fun continuousEditorBusy(document: com.hanan_bhatti.cobalt.notes.ContinuousNoteDocument, busy: Boolean) = fileEditor.continuousBusy(document, busy)
    fun formatContinuousEditor(format: String) { fileEditorState.value.document?.onFormat?.invoke(format) }
    suspend fun checkpointFileEditor() = fileEditor.flushJournal()
    fun replaceContinuousNoteRange(start: Long, end: Long, hash: String, text: String) =
        fileEditor.replaceContinuousRange(start, end, hash, text)
    fun editFileWindow(text: String) = fileEditor.edit(text)
    fun focusFileWindow(start: Long, end: Long, hash: String) = fileEditor.focus(start, end, hash)
    fun flushFileEditor() { viewModelScope.launch { fileEditor.flushJournal(fullCheckpoint = false) } }
    fun clearFileEditorError() = fileEditor.clearError()
    val settingsRepository = com.hanan_bhatti.cobalt.data.repository.SettingsRepository(context)

    /** Returns true when the device has an active internet-capable network. */
    private fun isNetworkAvailable(): Boolean {
        val cm = context.getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) ||
               caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR) ||
               caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_ETHERNET)
    }

    private val _availableUpdate = MutableStateFlow<com.hanan_bhatti.cobalt.util.UpdateCheckResult.UpdateAvailable?>(null)
    val availableUpdate: StateFlow<com.hanan_bhatti.cobalt.util.UpdateCheckResult.UpdateAvailable?> = _availableUpdate.asStateFlow()

    init {
        com.hanan_bhatti.cobalt.security.SessionLockManager.init(context)
        checkForAppUpdatesOnStartup()
    }

    fun checkForAppUpdatesOnStartup() {
        viewModelScope.launch {
            if (!settingsRepository.isAutoUpdateCheckEnabled.value) return@launch
            if (!isNetworkAvailable()) return@launch
            when (val result = com.hanan_bhatti.cobalt.util.AppVersionManager.checkOnlineUpdates(getApplication())) {
                is com.hanan_bhatti.cobalt.util.UpdateCheckResult.UpdateAvailable -> {
                    _availableUpdate.value = result
                }
                else -> {
                    _availableUpdate.value = null
                }
            }
        }
    }

    fun dismissUpdateBanner() {
        _availableUpdate.value = null
    }

    val isFloatingOcrEnabled = settingsRepository.isFloatingOcrEnabled
    fun setFloatingOcrEnabled(enabled: Boolean) {
        settingsRepository.setFloatingOcrEnabled(enabled)
    }

    val archiveCardStyle: StateFlow<String> = settingsRepository.archiveCardStyle
    fun setArchiveCardStyle(style: String) {
        settingsRepository.setArchiveCardStyle(style)
    }

    val edgePanelHeight = settingsRepository.edgePanelHeight
    fun setEdgePanelHeight(height: Int) {
        settingsRepository.setEdgePanelHeight(height)
    }

    val edgePanelThickness = settingsRepository.edgePanelThickness
    fun setEdgePanelThickness(thickness: Int) {
        settingsRepository.setEdgePanelThickness(thickness)
    }

    val edgePanelOpacity = settingsRepository.edgePanelOpacity
    fun setEdgePanelOpacity(opacity: Float) {
        settingsRepository.setEdgePanelOpacity(opacity)
    }

    val edgePanelSide = settingsRepository.edgePanelSide
    fun setEdgePanelSide(side: String) {
        settingsRepository.setEdgePanelSide(side)
    }

    val edgePanelYPercent = settingsRepository.edgePanelYPercent
    fun setEdgePanelYPercent(yPercent: Float) {
        settingsRepository.setEdgePanelYPercent(yPercent)
    }

    val hasDismissedOnboarding = settingsRepository.hasDismissedOnboarding
    fun dismissOnboarding() {
        settingsRepository.setHasDismissedOnboarding(true)
    }

    val hasSeenBackupDiscovery = settingsRepository.hasSeenBackupDiscovery
    fun markBackupDiscoverySeen() {
        settingsRepository.markBackupDiscoverySeen()
    }

    val hasSeenBookmarkImportDiscovery = settingsRepository.hasSeenBookmarkImportDiscovery
    fun markBookmarkImportDiscoverySeen() {
        settingsRepository.markBookmarkImportDiscoverySeen()
    }

    val seenExploreTips = settingsRepository.seenExploreTips
    fun markExploreTipSeen(key: String) {
        settingsRepository.markExploreTipSeen(key)
    }

    val isDeveloperModeUnlocked = settingsRepository.isDeveloperModeUnlocked
    fun unlockDeveloperMode() {
        settingsRepository.setDeveloperModeUnlocked(true)
    }
    fun lockDeveloperMode() {
        settingsRepository.setDeveloperModeUnlocked(false)
    }
    val seenWhatsNewKeys = settingsRepository.seenWhatsNewKeys
    fun markWhatsNewSeen(key: String) {
        settingsRepository.markWhatsNewSeen(key)
    }
    fun resetAllOnboardingAndExploreTips() {
        settingsRepository.resetAllOnboardingAndExploreTips()
    }

    private val _showProactiveSurvey = MutableStateFlow(false)
    val showProactiveSurvey: StateFlow<Boolean> = _showProactiveSurvey.asStateFlow()

    fun dismissProactiveSurvey() {
        _showProactiveSurvey.value = false
        prefs.edit().putLong("survey_last_dismissed", System.currentTimeMillis()).apply()
    }

    fun checkProactiveSurvey() {
        val count = prefs.getInt("saved_items_count", 0) + 1
        prefs.edit().putInt("saved_items_count", count).apply()

        val surveySubmitted = prefs.getBoolean("survey_submitted", false)
        val lastDismissed = prefs.getLong("survey_last_dismissed", 0L)
        val now = System.currentTimeMillis()
        val cooldownPassed = (now - lastDismissed) > (7 * 24 * 60 * 60 * 1000L)

        if (!surveySubmitted && (count == 5 || (count > 5 && count % 15 == 0 && cooldownPassed))) {
            _showProactiveSurvey.value = true
        }
    }

    val blurSettings = settingsRepository.blurSettings

    val forceDisableBlur = settingsRepository.forceDisableBlur
    fun setForceDisableBlur(disabled: Boolean) {
        settingsRepository.setForceDisableBlur(disabled)
    }

    val blurRadius = settingsRepository.blurRadius
    fun setBlurRadius(radius: Int) {
        settingsRepository.setBlurRadius(radius)
    }

    val blurOpacity = settingsRepository.blurOpacity
    fun setBlurOpacity(opacity: Float) {
        settingsRepository.setBlurOpacity(opacity)
    }

    val blurNoiseFactor = settingsRepository.blurNoiseFactor
    fun setBlurNoiseFactor(noise: Float) = settingsRepository.setBlurNoiseFactor(noise)

    val blurInputScale = settingsRepository.blurInputScale
    fun setBlurInputScale(scale: Float) = settingsRepository.setBlurInputScale(scale)

    val blurEffectAlpha = settingsRepository.blurEffectAlpha
    fun setBlurEffectAlpha(alpha: Float) = settingsRepository.setBlurEffectAlpha(alpha)

    val blurVibrancy = settingsRepository.blurVibrancy
    fun setBlurVibrancy(vibrancy: Float) = settingsRepository.setBlurVibrancy(vibrancy)

    val blurEdgeFade = settingsRepository.blurEdgeFade
    fun setBlurEdgeFade(edgeFade: Float) = settingsRepository.setBlurEdgeFade(edgeFade)

    fun setBlurSurfaceStyle(style: com.hanan_bhatti.cobalt.ui.components.common.CobaltBlurSurfaceStyle) = settingsRepository.setBlurSurfaceStyle(style)
    fun setBlurGlassRadius(radius: Int) = settingsRepository.setBlurGlassRadius(radius)
    fun setBlurGlassRefraction(refraction: Float) = settingsRepository.setBlurGlassRefraction(refraction)
    fun setBlurGlassSpecular(specular: Float) = settingsRepository.setBlurGlassSpecular(specular)
    fun setBlurGlassChromatic(chromatic: Float) = settingsRepository.setBlurGlassChromatic(chromatic)
    fun setBlurGlassSurfaceProfile(profile: com.hanan_bhatti.cobalt.ui.components.common.CobaltGlassSurfaceProfile) = settingsRepository.setBlurGlassSurfaceProfile(profile)
    fun setBlurLiquidMorphEnabled(enabled: Boolean) = settingsRepository.setBlurLiquidMorphEnabled(enabled)
    fun setBlurProgressiveEnabled(enabled: Boolean) = settingsRepository.setBlurProgressiveEnabled(enabled)
    fun setBlurPerformanceMode(mode: com.hanan_bhatti.cobalt.ui.components.common.CobaltBlurPerformanceMode) = settingsRepository.setBlurPerformanceMode(mode)
    fun setBlurDialogBackdropEnabled(enabled: Boolean) = settingsRepository.setBlurDialogBackdropEnabled(enabled)

    fun resetBlurSettings() = settingsRepository.resetBlurSettings()

    private val performanceEngine = com.hanan_bhatti.cobalt.core.performance.AdaptivePerformanceEngine.get(application)
    val performanceMode = settingsRepository.performanceMode
    val batterySaverBlurPolicy = settingsRepository.batterySaverBlurPolicy
    val reduceAnimations = settingsRepository.reduceAnimations
    val performanceProfile = performanceEngine.profile
    val liveTelemetry = performanceEngine.telemetry
    val hardwareCapabilities = performanceEngine.hardware

    fun setPerformanceMode(mode: com.hanan_bhatti.cobalt.core.performance.PerformanceModePreference) =
        settingsRepository.setPerformanceMode(mode)

    fun setBatterySaverBlurPolicy(policy: com.hanan_bhatti.cobalt.core.performance.BatterySaverBlurPolicy) =
        settingsRepository.setBatterySaverBlurPolicy(policy)

    fun setReduceAnimations(reduced: Boolean) = settingsRepository.setReduceAnimations(reduced)

    fun refreshPerformanceDiagnostics() = performanceEngine.refreshDiagnostics()

    val floatingScrollbarEnabled = settingsRepository.floatingScrollbarEnabled
    fun setFloatingScrollbarEnabled(enabled: Boolean) = settingsRepository.setFloatingScrollbarEnabled(enabled)

    val floatingScrollbarNotes = settingsRepository.floatingScrollbarNotes
    fun setFloatingScrollbarNotes(enabled: Boolean) = settingsRepository.setFloatingScrollbarNotes(enabled)

    val floatingScrollbarHome = settingsRepository.floatingScrollbarHome
    fun setFloatingScrollbarHome(enabled: Boolean) = settingsRepository.setFloatingScrollbarHome(enabled)

    val floatingScrollbarMediaHub = settingsRepository.floatingScrollbarMediaHub
    fun setFloatingScrollbarMediaHub(enabled: Boolean) = settingsRepository.setFloatingScrollbarMediaHub(enabled)

    val isRecentCapturesExpanded = settingsRepository.isRecentCapturesExpanded
    fun setRecentCapturesExpanded(expanded: Boolean) {
        settingsRepository.setRecentCapturesExpanded(expanded)
    }

    val isFolderRankingEnabled = settingsRepository.isFolderRankingEnabled
    fun setFolderRankingEnabled(enabled: Boolean) {
        settingsRepository.setFolderRankingEnabled(enabled)
    }

    val hideSearchInBottomBar = settingsRepository.hideSearchInBottomBar
    fun setHideSearchInBottomBar(enabled: Boolean) = settingsRepository.setHideSearchInBottomBar(enabled)

    val useMaterialNavBar = settingsRepository.useMaterialNavBar
    fun setUseMaterialNavBar(enabled: Boolean) = settingsRepository.setUseMaterialNavBar(enabled)

    val typographyPrefs = settingsRepository.typographyPrefs
    fun setTypographyPrefs(prefs: com.hanan_bhatti.cobalt.data.model.TypographyPrefs) {
        settingsRepository.setTypographyPrefs(prefs)
    }
    fun resetTypographyToDefaults() {
        settingsRepository.resetTypographyToDefaults()
    }

    fun isApiKeySet(): Boolean {
        val connection = com.hanan_bhatti.cobalt.data.remote.ai.AiProviderStore(context).connection()
        return connection.key.isNotBlank() || (connection.provider == com.hanan_bhatti.cobalt.data.remote.ai.AiProvider.CUSTOM && connection.baseUrl.isNotBlank())
    }

    private val _tmdbApiKey = MutableStateFlow(repository.getTmdbApiKey())
    val tmdbApiKey: StateFlow<String> = _tmdbApiKey.asStateFlow()

    fun updateTmdbApiKey(key: String) {
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { repository.setTmdbApiKey(key.trim()) }
                _tmdbApiKey.value = key.trim()
                showToast(context.getString(com.hanan_bhatti.cobalt.R.string.feedback_api_key_saved))
            } catch (_: Exception) { showToast(context.getString(com.hanan_bhatti.cobalt.R.string.feedback_key_failed)) }
        }
    }

    // ----------------------------------------------------
    // STATE FLOWS
    // ----------------------------------------------------

    private val initialCachedItems = CobaltRepository.cachedItems?.filterNot { it.isHidden }
    private val initialCachedFolders = CobaltRepository.cachedFolderEntities
    private val _hasLoadedFromDb = MutableStateFlow(initialCachedItems != null)

    val lockState = com.hanan_bhatti.cobalt.security.SessionLockManager.state
    val fullAppLockEnabled = settingsRepository.fullAppLockEnabled
    val biometricUnlockEnabled = settingsRepository.biometricUnlockEnabled
    val disableBiometricWhenDecoy = settingsRepository.disableBiometricWhenDecoy
    val lockTimeoutMs = settingsRepository.lockTimeoutMs
    val hideLockedItems = settingsRepository.hideLockedItems
    val encryptLargeVideos = settingsRepository.encryptLargeVideos
    val lockedFolders = settingsRepository.lockedFolders
    val lockedCategories = settingsRepository.lockedCategories

    fun setFullAppLockEnabled(enabled: Boolean) {
        settingsRepository.setFullAppLockEnabled(enabled)
        com.hanan_bhatti.cobalt.security.SessionLockManager.refreshConfig(context)
    }

    fun setBiometricUnlockEnabled(enabled: Boolean) = settingsRepository.setBiometricUnlockEnabled(enabled)
    fun setDisableBiometricWhenDecoy(disabled: Boolean) = settingsRepository.setDisableBiometricWhenDecoy(disabled)
    fun setLockTimeoutMs(timeoutMs: Long) = settingsRepository.setLockTimeoutMs(timeoutMs)
    fun setHideLockedItems(hide: Boolean) = settingsRepository.setHideLockedItems(hide)
    fun setEncryptLargeVideos(enabled: Boolean) = settingsRepository.setEncryptLargeVideos(enabled)

    fun setFolderLocked(folder: String, locked: Boolean) {
        val pinConfigured = com.hanan_bhatti.cobalt.security.SessionLockManager.state.value.isPinConfigured
        val dek = com.hanan_bhatti.cobalt.security.SessionLockManager.currentDek()
        if (pinConfigured && dek == null) {
            showToast("Unlock your Cobalt PIN first")
            return
        }
        settingsRepository.setFolderLocked(folder, locked)
        if (dek == null) {
            WidgetUpdater.update(context)
            return
        }
        val dirs = settingsRepository.lockedFolders.value
        val cats = settingsRepository.lockedCategories.value.mapNotNull { runCatching { SavedItemType.valueOf(it) }.getOrNull() }.toSet()
        viewModelScope.launch {
            try {
                if (locked) {
                    repository.reencryptProtectedItems(dek, dirs, cats, settingsRepository.encryptLargeVideos.value)
                } else {
                    repository.decryptUnprotectedItems(dek, dirs, cats)
                }
                WidgetUpdater.update(context)
            } finally {
                com.hanan_bhatti.cobalt.security.VaultCrypto.zeroize(dek)
            }
        }
    }

    fun setCategoryLocked(category: SavedItemType, locked: Boolean) {
        val pinConfigured = com.hanan_bhatti.cobalt.security.SessionLockManager.state.value.isPinConfigured
        val dek = com.hanan_bhatti.cobalt.security.SessionLockManager.currentDek()
        if (pinConfigured && dek == null) {
            showToast("Unlock your Cobalt PIN first")
            return
        }
        settingsRepository.setCategoryLocked(category.name, locked)
        if (dek == null) {
            WidgetUpdater.update(context)
            return
        }
        val dirs = settingsRepository.lockedFolders.value
        val cats = settingsRepository.lockedCategories.value.mapNotNull { runCatching { SavedItemType.valueOf(it) }.getOrNull() }.toSet()
        viewModelScope.launch {
            try {
                if (locked) {
                    repository.reencryptProtectedItems(dek, dirs, cats, settingsRepository.encryptLargeVideos.value)
                } else {
                    repository.decryptUnprotectedItems(dek, dirs, cats)
                }
                WidgetUpdater.update(context)
            } finally {
                com.hanan_bhatti.cobalt.security.VaultCrypto.zeroize(dek)
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val allItems: StateFlow<List<SavedItem>> = combine(
        com.hanan_bhatti.cobalt.security.SessionLockManager.state
            .map { it.isDecoyMode }
            .distinctUntilChanged()
            .flatMapLatest {
                repository.getAllItemsFlow().onStart {
                    if (initialCachedItems.isNullOrEmpty()) {
                        val firstPage = repository.getHomeFeedPage(limit = 60, offset = 0)
                        if (firstPage.isNotEmpty()) emit(firstPage)
                    }
                }
            },
        com.hanan_bhatti.cobalt.security.SessionLockManager.state,
        settingsRepository.lockedFolders,
        settingsRepository.lockedCategories,
        settingsRepository.hideLockedItems,
    ) { rawItems, session, lockedDirs, lockedCats, hideLocked ->
        val lockedCategoryEnums = lockedCats.mapNotNull { runCatching { SavedItemType.valueOf(it) }.getOrNull() }.toSet()
        val dek = com.hanan_bhatti.cobalt.security.SessionLockManager.currentDek()
        try {
            rawItems.mapNotNull { item ->
                if (item.isHidden && !session.isHiddenRevealed) return@mapNotNull null
                val isProtected = com.hanan_bhatti.cobalt.security.SessionLockManager.isItemProtected(
                    item, lockedDirs, lockedCategoryEnums
                )
                if (!isProtected && !item.isEncrypted) {
                    item
                } else if (dek != null) {
                    com.hanan_bhatti.cobalt.security.ItemEncryptionManager.decryptItemInMemory(context, item, dek)
                } else if (hideLocked) {
                    null
                } else {
                    item.copy(
                        title = context.getString(com.hanan_bhatti.cobalt.R.string.security_locked_item_title),
                        content = "",
                        preview = context.getString(com.hanan_bhatti.cobalt.R.string.security_locked_item_subtitle),
                        extractedText = null,
                        linkTitle = null,
                        linkDescription = null,
                        linkImage = null,
                        thumbnailPath = null,
                        imageAttachments = emptyList(),
                        mediaType = null,
                        watchStatus = null,
                        watchStatusOverride = null,
                        genres = emptyList(),
                        watchProviders = emptyList(),
                        richWatchProviders = emptyList(),
                        trailerUrl = null,
                        backdropUrl = null,
                        releaseYear = null,
                        rating = null,
                        runtime = null,
                        tagline = null,
                        budget = null,
                        revenue = null,
                        status = null,
                        productionCompanies = emptyList(),
                        traktId = null,
                        tmdbId = null,
                        imdbId = null,
                        inWatchlist = false,
                        userRating = null,
                        lastWatchedAt = null,
                        showProgress = null,
                        mediaFacts = null,
                        isLocked = true,
                    )
                }
            }
        } finally {
            com.hanan_bhatti.cobalt.security.VaultCrypto.zeroize(dek)
        }
    }
        .flowOn(Dispatchers.Default)
        .onEach { _hasLoadedFromDb.value = true }
        .stateIn(viewModelScope, SharingStarted.Eagerly, initialCachedItems ?: emptyList())

    val trashedItemIds: StateFlow<Set<String>> = repository.observeDeletedItemIds()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptySet())

    suspend fun findBacklinks(targetId: String): List<SavedItem> = repository.findBacklinks(targetId)

    /**
     * Stages 1..N picked photos as an archive IMAGE item so it can be inserted immediately as a
     * mention/embed inside an active note without leaving the editor.
     */
    suspend fun createMentionableGalleryItem(
        uris: List<Uri>,
        folders: List<String> = emptyList()
    ): SavedItem? {
        val distinct = uris.distinct()
        if (distinct.isEmpty()) return null
        return try {
            val fallbacks = context.loadTitleFallbacks()
            var firstDisplayName: String? = null
            val attachments = ArrayList<ImageAttachment>(distinct.size)
            withContext(Dispatchers.IO) {
                for (uri in distinct) {
                    val displayName = ItemTitleResolver.queryDisplayName(context, uri)
                    if (firstDisplayName == null && !displayName.isNullOrBlank()) {
                        firstDisplayName = displayName
                    }
                    val bytes = readUriBytes(uri)
                    if (bytes != null) {
                        val localPath = repository.saveToLocalCache("media_${UUID.randomUUID()}.jpg", bytes)
                        attachments.add(ImageAttachment(path = localPath, description = ""))
                    }
                }
            }
            if (attachments.isEmpty()) return null
            val cover = attachments.first().path
            val baseNameNoExt = firstDisplayName?.substringBeforeLast('.')?.trim()
            val readableDisplayName = firstDisplayName?.takeUnless { baseNameNoExt.isNullOrBlank() || baseNameNoExt.all(Char::isDigit) }
            val rawItem = SavedItem(
                type = SavedItemType.IMAGE,
                title = ItemTitleResolver.resolveItemTitle(
                    userTitle = null,
                    displayName = readableDisplayName,
                    type = SavedItemType.IMAGE,
                    isCameraCapture = readableDisplayName == null,
                    fallbacks = fallbacks
                ),
                content = cover,
                thumbnailPath = cover,
                imageAttachments = attachments,
                folders = folders.distinct()
            ).let { it.copy(sizeBytes = it.calculateSizeBytes()) }
            repository.saveItem(rawItem, null)
            repository.getItemForOpen(rawItem.id) ?: rawItem
        } catch (cancel: kotlinx.coroutines.CancellationException) {
            throw cancel
        } catch (e: Exception) {
            Log.e("CobaltVM", "Error creating mentionable gallery item: ${e.message}")
            null
        }
    }

    val screening = com.hanan_bhatti.cobalt.media.recommendation.ScreeningReadModel.get(context)
    val widgets = com.hanan_bhatti.cobalt.widget.WidgetInventory.get(context)

    val folioItems: StateFlow<List<SavedItem>> = com.hanan_bhatti.cobalt.notes.backgroundNoteDatabaseReads(context) { repository.getWidgetItemsFlow() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val customFolderEntities: StateFlow<List<com.hanan_bhatti.cobalt.data.local.CustomFolderEntity>> = com.hanan_bhatti.cobalt.notes.backgroundNoteDatabaseReads(context) {
        repository.getAllFolderEntitiesFlow().map { folders -> folders.filter { it.name != "Archive" } }
    }
        .stateIn(viewModelScope, SharingStarted.Eagerly, initialCachedFolders?.filter { it.name != "Archive" } ?: emptyList())

    val customFolders: StateFlow<List<String>> = customFolderEntities
        .map { folders -> folders.map { it.name } }
        .stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            initialCachedFolders?.map { it.name }?.filter { it != "Archive" } ?: emptyList()
        )

    private val _selectedFolder = MutableStateFlow(settingsRepository.homeFilterFolder.value)
    val selectedFolder: StateFlow<String> = _selectedFolder.asStateFlow()

    val homeSortOrder: StateFlow<String> = settingsRepository.homeSortOrder
    val mediaHubFilterStatus: StateFlow<String> = settingsRepository.mediaHubFilterStatus
    val mediaHubFilterType: StateFlow<String> = settingsRepository.mediaHubFilterType
    val mediaHubFilterGenre: StateFlow<String> = settingsRepository.mediaHubFilterGenre
    val mediaHubSortOrder: StateFlow<String> = settingsRepository.mediaHubSortOrder
    val mediaHubIsListView: StateFlow<Boolean> = settingsRepository.mediaHubIsListView

    fun setMediaHubIsListView(isList: Boolean) = settingsRepository.setMediaHubIsListView(isList)

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val initialHomeItems = CobaltRepository.filterAndSortHomeItems(
        items = initialCachedItems ?: emptyList(),
        folder = _selectedFolder.value,
        sortOrder = settingsRepository.homeSortOrder.value
    )

    // Home Items (filtered by folder and sort order, independent of search)
    val homeItems: StateFlow<List<SavedItem>> = combine(
        allItems,
        _selectedFolder,
        settingsRepository.homeSortOrder
    ) { items, folder, sortOrder ->
        CobaltRepository.filterAndSortHomeItems(items, folder, sortOrder)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, initialHomeItems)

    data class SearchCandidateSet(
        val items: List<SavedItem> = emptyList(),
        val fileMatchedIds: Set<String> = emptySet(),
        val snippetsById: Map<String, String> = emptyMap()
    )

    // Ephemeral session cache for active Search queries; cleared automatically when query resets.
    private val searchSessionCache = object : LinkedHashMap<String, SearchCandidateSet>(24, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, SearchCandidateSet>?): Boolean = size > 24
    }

    // Search candidates over all non-deleted items (independent of Home's folder filter)
    @OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
    val searchCandidates: StateFlow<SearchCandidateSet> = combine(
        allItems,
        _searchQuery.debounce { if (it.isBlank()) 0L else 90L }
    ) { items, query -> items to query }
        .flatMapLatest { (items, query) ->
            flow {
                val trimmed = query.trim()
                if (trimmed.isEmpty()) {
                    synchronized(searchSessionCache) { searchSessionCache.clear() }
                    com.hanan_bhatti.cobalt.notes.NoteSearchIndex.clearSessionCache()
                    emit(SearchCandidateSet(items, emptySet(), emptyMap()))
                    return@flow
                }
                val maxUpdatedAt = items.maxOfOrNull { it.updatedAt } ?: 0L
                val cacheKey = "${items.size}:$maxUpdatedAt:$trimmed"
                synchronized(searchSessionCache) { searchSessionCache[cacheKey] }?.let {
                    emit(it)
                    return@flow
                }

                val parsed = com.hanan_bhatti.cobalt.util.SearchQueryParser.parse(trimmed)
                val metadataScored = withContext(Dispatchers.Default) {
                    com.hanan_bhatti.cobalt.util.ElasticFuzzySearchEngine.searchWithScores(items, parsed)
                }
                val needsBodyScan = parsed.hasTextCriteria &&
                    (parsed.typeFilters.isEmpty() ||
                        SavedItemType.TEXT in parsed.typeFilters ||
                        SavedItemType.CODE in parsed.typeFilters)
                val bodyResult = if (needsBodyScan) {
                    repository.searchNotesWithSnippets(parsed, items)
                } else {
                    CobaltRepository.NoteBodySearchResult(emptyList(), emptySet(), emptyMap(), emptyMap())
                }

                val scoreById = HashMap<String, Double>(metadataScored.size + bodyResult.scoresById.size)
                val itemById = LinkedHashMap<String, SavedItem>(metadataScored.size + bodyResult.items.size)
                for ((item, score) in metadataScored) {
                    itemById[item.id] = item
                    scoreById[item.id] = score
                }
                for (item in bodyResult.items) {
                    itemById.putIfAbsent(item.id, item)
                    val bodyScore = bodyResult.scoresById[item.id] ?: 0.0
                    val existing = scoreById[item.id]
                    scoreById[item.id] = if (existing != null) {
                        maxOf(existing, bodyScore) + minOf(existing, bodyScore) * 0.25
                    } else {
                        bodyScore
                    }
                }

                val ranked = itemById.values.sortedWith(
                    compareByDescending<SavedItem> { scoreById[it.id] ?: 0.0 }.thenByDescending { it.timestamp }
                )
                val result = SearchCandidateSet(
                    items = ranked,
                    fileMatchedIds = bodyResult.fileMatchedIds,
                    snippetsById = bodyResult.snippetsById
                )
                synchronized(searchSessionCache) { searchSessionCache[cacheKey] = result }
                emit(result)
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, SearchCandidateSet(initialCachedItems ?: emptyList()))

    // Filtered Items (computes search query over folder items using ElasticFuzzySearchEngine)
    @OptIn(FlowPreview::class)
    val filteredItems: StateFlow<List<SavedItem>> = combine(
        homeItems,
        _searchQuery.debounce { if (it.isBlank()) 0L else 90L }
    ) { items, query ->
        if (query.isNotBlank()) {
            val metadataMatches = withContext(Dispatchers.Default) {
                com.hanan_bhatti.cobalt.util.ElasticFuzzySearchEngine.search(items, query)
            }
            val allowedIds = items.map { it.id }.toHashSet()
            val fileMatches = repository.searchNoteFiles(query).filter { it.id in allowedIds }
            (metadataMatches + fileMatches).distinctBy { it.id }
        } else {
            items
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), initialHomeItems)

    // ----------------------------------------------------
    // SELECTION MODE STATE & BULK ACTIONS
    // ----------------------------------------------------

    private val _isSelectionMode = MutableStateFlow(false)
    val isSelectionMode: StateFlow<Boolean> = _isSelectionMode.asStateFlow()

    private val _selectedItemIds = MutableStateFlow<Set<String>>(emptySet())
    val selectedItemIds: StateFlow<Set<String>> = _selectedItemIds.asStateFlow()

    fun enterSelectionMode(firstItemId: String) {
        _isSelectionMode.value = true
        _selectedItemIds.value = setOf(firstItemId)
    }

    fun toggleSelection(itemId: String) {
        val current = _selectedItemIds.value
        if (current.contains(itemId)) {
            val updated = current - itemId
            _selectedItemIds.value = updated
            if (updated.isEmpty()) {
                _isSelectionMode.value = false
            }
        } else {
            _selectedItemIds.value = current + itemId
            _isSelectionMode.value = true
        }
    }

    fun clearSelection() {
        _isSelectionMode.value = false
        _selectedItemIds.value = emptySet()
    }

    fun selectAll(itemIds: List<String>) {
        _selectedItemIds.value = itemIds.toSet()
        _isSelectionMode.value = itemIds.isNotEmpty()
    }

    fun deleteSelectedItems() {
        val selectedIds = _selectedItemIds.value
        if (selectedIds.isEmpty()) return
        val items = allItems.value.filter { it.id in selectedIds }
        val generation = undoNavigationGeneration
        viewModelScope.launch {
            val deleted = ArrayList<SavedItem>()
            var failed = 0
            for (item in items) {
                try { if (repository.deleteItem(item)) deleted += item }
                catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
                catch (e: Exception) {
                    Log.e("CobaltVM", "deleteSelectedItems failed for ${item.id}", e)
                    failed++
                }
            }
            clearSelection()
            if (generation == undoNavigationGeneration) triggerUndoToast(deleted)
            if (failed > 0) showToast(context.getString(com.hanan_bhatti.cobalt.R.string.feedback_delete_partial))
        }
    }

    fun updateOrderIndices(orderedItems: List<SavedItem>) {
        viewModelScope.launch {
            try {
                // orderIndex descending, so first item has highest orderIndex
                val size = orderedItems.size.toDouble()
                val itemsToUpdate = orderedItems.mapIndexed { index, item ->
                    item.copy(orderIndex = size - index)
                }
                repository.updateItems(itemsToUpdate)
            } catch (e: Exception) {
                Log.e("CobaltVM", "Failed to update order indices: ${e.message}")
            }
        }
    }

    fun reorderItem(itemToMove: SavedItem, prevItem: SavedItem?, nextItem: SavedItem?) {
        val newOrderIndex = when {
            prevItem != null && nextItem != null -> (prevItem.orderIndex + nextItem.orderIndex) / 2.0
            prevItem != null -> prevItem.orderIndex - 1000.0
            nextItem != null -> nextItem.orderIndex + 1000.0
            else -> itemToMove.orderIndex
        }
        val updatedItem = itemToMove.copy(orderIndex = newOrderIndex)
        viewModelScope.launch {
            try {
                repository.saveItem(updatedItem, null)
            } catch (e: Exception) {
                Log.e("CobaltVM", "Failed to reorder item: ${e.message}")
            }
        }
    }

    fun tagSelectedItems(folderName: String) {
        val selectedIds = _selectedItemIds.value
        if (selectedIds.isEmpty() || folderName.isBlank()) return
        viewModelScope.launch {
            val trimmed = folderName.trim()
            if (!customFolders.value.contains(trimmed)) {
                repository.addCustomFolder(trimmed)
            }
            val itemsToTag = allItems.value.filter { selectedIds.contains(it.id) }
            itemsToTag.forEach { item ->
                if (!item.folders.contains(trimmed)) {
                    val updatedFolders = item.folders + trimmed
                    repository.saveItem(item.copy(folders = updatedFolders))
                }
            }
            clearSelection()
        }
    }

    // ----------------------------------------------------
    // DETAIL VIEW STATE
    // ----------------------------------------------------

    private val _activeDetailItem = MutableStateFlow<SavedItem?>(null)
    val activeDetailItem: StateFlow<SavedItem?> = _activeDetailItem.asStateFlow()

    /** A verified checklist save updates metadata without reopening the note. */
    fun acceptDetailTaskSave(item: com.hanan_bhatti.cobalt.data.model.SavedItem, previousHash: String) {
        val current = _activeDetailItem.value
        if (current?.id == item.id && current.contentHash == previousHash) _activeDetailItem.value = item
    }

    fun showDetailItem(item: com.hanan_bhatti.cobalt.data.model.SavedItem) {
        _activeDetailItem.value = item
        if (com.hanan_bhatti.cobalt.notes.NotePersistence.isNote(item)) {
            viewModelScope.launch {
                val loaded = repository.getItemForOpen(item.id)
                if (_activeDetailItem.value?.id == item.id && _activeDetailItem.value?.contentHash == item.contentHash && loaded != null) _activeDetailItem.value = loaded
            }
            return
        }


        val isMedia = item.type == com.hanan_bhatti.cobalt.data.model.SavedItemType.IMAGE || item.type == com.hanan_bhatti.cobalt.data.model.SavedItemType.VIDEO || item.type == com.hanan_bhatti.cobalt.data.model.SavedItemType.AUDIO
        val hasRemoteContent = !item.content.isNullOrBlank() && (item.content.startsWith("http://") || item.content.startsWith("https://"))
        if (isMedia && hasRemoteContent) {
            viewModelScope.launch(Dispatchers.IO) {
                try {
                    val cachedItem = repository.ensureMediaCached(item)
                    if (cachedItem != null && _activeDetailItem.value?.id == item.id) {
                        _activeDetailItem.value = cachedItem
                    }
                } catch (e: Exception) {
                    Log.e("CobaltVM", "Failed to cache media on open: ${e.message}")
                }
            }
        }
    }

    fun closeDetailItem() {
        _activeDetailItem.value = null
    }

    fun openItemById(itemId: String) {
        viewModelScope.launch {
            try {
                val item = repository.getItemForOpen(itemId)
                if (item != null) {
                    _activeDetailItem.value = item
                }
            } catch (e: Exception) {}
        }
    }

    private val _showMediaSearchBottomSheet = MutableStateFlow(false)
    val showMediaSearchBottomSheet: StateFlow<Boolean> = _showMediaSearchBottomSheet.asStateFlow()

    private val _showQuickNoteRequested = MutableStateFlow(false)
    val showQuickNoteRequested: StateFlow<Boolean> = _showQuickNoteRequested.asStateFlow()

    fun openQuickNote() {
        _showQuickNoteRequested.value = true
    }

    fun consumeQuickNoteRequest() {
        _showQuickNoteRequested.value = false
    }

    private val _mediaSearchResults = MutableStateFlow<List<MediaSearchResultItem>>(emptyList())
    val mediaSearchResults: StateFlow<List<MediaSearchResultItem>> = _mediaSearchResults.asStateFlow()

    private val _isSearchingMedia = MutableStateFlow(false)
    val isSearchingMedia: StateFlow<Boolean> = _isSearchingMedia.asStateFlow()

    fun openMediaSearchSheet() {
        _showMediaSearchBottomSheet.value = true
    }

    fun closeMediaSearchSheet() {
        _showMediaSearchBottomSheet.value = false
    }

    private var mediaSearchJob: kotlinx.coroutines.Job? = null
    @Volatile private var mediaSearchGeneration = 0L
    fun searchMedia(query: String) {
        mediaSearchJob?.cancel()
        val generation = ++mediaSearchGeneration
        if (query.isBlank()) {
            _mediaSearchResults.value = emptyList()
            _isSearchingMedia.value = false
            return
        }
        mediaSearchJob = viewModelScope.launch {
            _isSearchingMedia.value = true
            try {
                if (!isNetworkAvailable()) {
                    postFeedback(context.getString(com.hanan_bhatti.cobalt.R.string.media_search_offline), com.hanan_bhatti.cobalt.util.FeedbackSeverity.WARNING)
                }

                val results = kotlinx.coroutines.withTimeoutOrNull(12_000L) {
                    repository.searchMedia(query.trim()) { message ->
                        if (generation == mediaSearchGeneration) postFeedback(message, com.hanan_bhatti.cobalt.util.FeedbackSeverity.WARNING,
                            actionLabel = context.getString(com.hanan_bhatti.cobalt.R.string.media_search_retry), onAction = { searchMedia(query) })
                    }
                }

                if (results != null) {
                    _mediaSearchResults.value = results
                } else {
                    _mediaSearchResults.value = emptyList()
                    postFeedback(
                        message = context.getString(com.hanan_bhatti.cobalt.R.string.media_search_timeout),
                        severity = com.hanan_bhatti.cobalt.util.FeedbackSeverity.ERROR,
                        actionLabel = context.getString(com.hanan_bhatti.cobalt.R.string.media_search_retry),
                        onAction = { searchMedia(query) }
                    )
                }
            } catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
            catch (e: Exception) {
                Log.e("CobaltVM", "searchMedia failed: ${e.message}")
                _mediaSearchResults.value = emptyList()
                postFeedback(
                    message = context.getString(com.hanan_bhatti.cobalt.R.string.media_search_failed),
                    severity = com.hanan_bhatti.cobalt.util.FeedbackSeverity.ERROR,
                    actionLabel = context.getString(com.hanan_bhatti.cobalt.R.string.media_search_retry),
                    onAction = { searchMedia(query) }
                )
            } finally {
                if (generation == mediaSearchGeneration) _isSearchingMedia.value = false
            }
        }
    }

    fun saveMediaItem(item: MediaSearchResultItem, watchStatus: String = "Plan to Watch", selectedFolders: List<String> = emptyList()) {
        val foldersToUse = if (selectedFolders.isNotEmpty()) selectedFolders else listOf("Media")
        val newItem = item.toSavedMedia(watchStatus, foldersToUse)

        // 1. Instantly close sheet
        closeMediaSearchSheet()

        // 2. Check for duplicate or trash recovery
        viewModelScope.launch {
            try {
                val existing = repository.findExistingMediaItem(item.tmdbId, item.traktId, item.imdbId, item.id, item.mediaType)
                if (existing != null && !existing.isDeleted) {
                    showToast(context.getString(com.hanan_bhatti.cobalt.R.string.feedback_already_saved, item.title))
                    return@launch
                }
                val isTrashRecovery = existing != null && existing.isDeleted
                val saved = repository.saveNewMediaItem(newItem)
                if (isTrashRecovery) {
                    showToast(context.getString(com.hanan_bhatti.cobalt.R.string.feedback_restored_title, item.title))
                } else {
                    showToast(context.getString(com.hanan_bhatti.cobalt.R.string.feedback_saved_title, item.title))
                }
                // Rich catalogue refresh happens when the saved title is opened.
            } catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
            catch (_: Exception) { showToast(context.getString(com.hanan_bhatti.cobalt.R.string.feedback_media_save_failed)) }
        }
    }

    fun enrichMediaItem(item: SavedItem, saveToDb: Boolean = true) {
        if (item.type != SavedItemType.MEDIA) return
        viewModelScope.launch {
            try {
            val enriched = repository.enrichMediaItemDetails(item, saveToDb)
            if (!saveToDb) {
                val current = _activeCaptureItem.value
                if (current?.id == item.id) _activeCaptureItem.value = enriched.copy(title = current.title, content = current.content,
                    timestamp = current.timestamp, folders = current.folders, watchStatus = current.watchStatus,
                    inWatchlist = current.inWatchlist, userRating = current.userRating)
            } else if (_activeDetailItem.value?.id == item.id) {
                _activeDetailItem.value = enriched
            }
            } catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
            catch (_: Exception) { /* Background catalogue refresh keeps saved information without interrupting reading. */ }
        }
    }

    // ----------------------------------------------------
    // CAPTURE STATE
    // ----------------------------------------------------

    private val _activeCaptureItem = MutableStateFlow<SavedItem?>(null)
    val activeCaptureItem: StateFlow<SavedItem?> = _activeCaptureItem.asStateFlow()
    private val captureDrafts = mutableMapOf<SavedItemType, SavedItem>()
    data class CaptureDraftStatus(val resumed: Boolean = false, val pending: Boolean = false, val error: String? = null)
    data class PendingExistingDraft(
        val savedItem: SavedItem,
        val restoredDraft: com.hanan_bhatti.cobalt.notes.CaptureDraftStore.Loaded?,
        val canRestore: Boolean,
        val errorMessageRes: Int? = null
    )
    private val _captureDraftStatus = MutableStateFlow(CaptureDraftStatus())
    val captureDraftStatus = _captureDraftStatus.asStateFlow()
    private val _pendingExistingDraft = MutableStateFlow<PendingExistingDraft?>(null)
    val pendingExistingDraft: StateFlow<PendingExistingDraft?> = _pendingExistingDraft.asStateFlow()
    private var editBaselineItem: SavedItem? = null
    private val warnedMediaDraftIds = java.util.Collections.synchronizedSet(mutableSetOf<String>())
    private val captureDraftStore by lazy {
        com.hanan_bhatti.cobalt.notes.CaptureDraftStore(context).apply {
            onMediaDraftLimitExceeded = { id ->
                if (warnedMediaDraftIds.add(id)) {
                    viewModelScope.launch(Dispatchers.Main.immediate) {
                        showToast(context.getString(com.hanan_bhatti.cobalt.R.string.feedback_draft_media_too_large))
                    }
                }
            }
        }
    }
    private var captureDraftOpenJob: kotlinx.coroutines.Job? = null
    private var captureOpenRevision = 0L
    private var captureStagingId: String? = null
    private val captureDraftWrites by lazy {
        com.hanan_bhatti.cobalt.notes.CaptureDraftWriteQueue<Pair<SavedItem, Boolean>>(
            scope = viewModelScope,
            canWrite = { id, _ -> captureStagingId != id || fileEditorState.value.id == id },
            write = { (item, fileBacked) -> captureDraftStore.write(item, fileBacked) },
            status = { id, pending, failure ->
                if (_activeCaptureItem.value?.id == id) {
                    val hadError = _captureDraftStatus.value.error != null
                    val nextError = if (failure == null) null else context.getString(com.hanan_bhatti.cobalt.R.string.feedback_draft_storage_full)
                    _captureDraftStatus.update { it.copy(pending = pending, error = nextError) }
                    if (nextError != null && !hadError) showToast(nextError)
                }
            }
        )
    }

    private fun queueCaptureDraft(item: SavedItem, fileBacked: Boolean = fileEditorState.value.id == item.id || captureStagingId == item.id) {
        val isEditing = _isEditingItem.value || editOriginalId != null
        if (isEditing && !com.hanan_bhatti.cobalt.notes.CaptureDraftStore.supports(item.type)) return
        if (isEditing && !fileBacked && item == editBaselineItem) return
        captureDraftWrites.enqueue(item.id, item to fileBacked)
    }

    fun flushCaptureDraft(expectedId: String? = null) {
        val current = _activeCaptureItem.value?.takeIf { expectedId == null || it.id == expectedId } ?: return
        val isEditing = _isEditingItem.value || editOriginalId != null
        if (isEditing && !com.hanan_bhatti.cobalt.notes.CaptureDraftStore.supports(current.type)) return
        if (isEditing && fileEditorState.value.id != current.id && captureStagingId != current.id && current == editBaselineItem) return
        queueCaptureDraft(current)
    }

    // Bitmap of captured image (used for freehand drawing & cropping for Gemini OCR)
    private val _capturedBitmap = MutableStateFlow<Bitmap?>(null)
    val capturedBitmap: StateFlow<Bitmap?> = _capturedBitmap.asStateFlow()

    private val _isOcrLoading = MutableStateFlow(false)
    val isOcrLoading: StateFlow<Boolean> = _isOcrLoading.asStateFlow()

    data class SharedCaptureState(val preparing: Boolean = false, val error: String? = null)
    private val _sharedCaptureState = MutableStateFlow(SharedCaptureState())
    val sharedCaptureState = _sharedCaptureState.asStateFlow()

    private val _mediaTransferProgress = MutableStateFlow(com.hanan_bhatti.cobalt.media.MediaTransferProgress())
    val mediaTransferProgress: StateFlow<com.hanan_bhatti.cobalt.media.MediaTransferProgress> = _mediaTransferProgress.asStateFlow()

    private val _mediaTransferError = MutableStateFlow<com.hanan_bhatti.cobalt.media.MediaTransferError?>(null)
    val mediaTransferError: StateFlow<com.hanan_bhatti.cobalt.media.MediaTransferError?> = _mediaTransferError.asStateFlow()

    private val _pendingImageCount = MutableStateFlow(0)
    val pendingImageCount: StateFlow<Int> = _pendingImageCount.asStateFlow()

    private var lastAttemptedVideoUri: Uri? = null

    fun dismissMediaTransferError() {
        _mediaTransferError.value = null
    }

    fun retryLastVideoImport() {
        val uri = lastAttemptedVideoUri ?: return
        _mediaTransferError.value = null
        handleMediaSelected(uri, SavedItemType.VIDEO)
    }

    fun isVideoStoredInCobalt(item: SavedItem): Boolean = repository.isVideoStoredInCobalt(item)

    fun rescueExternalVideo(item: SavedItem) {
        if (_mediaTransferProgress.value.active) return
        _mediaTransferError.value = null
        viewModelScope.launch {
            _mediaTransferProgress.value = com.hanan_bhatti.cobalt.media.MediaTransferProgress(
                active = true,
                label = "Moving video to Cobalt…"
            )
            val result = repository.rescueExternalVideo(item) { progress ->
                _mediaTransferProgress.value = progress
            }
            _mediaTransferProgress.value = com.hanan_bhatti.cobalt.media.MediaTransferProgress()
            result.onSuccess { updated ->
                openItemById(updated.id)
            }.onFailure { err ->
                _mediaTransferError.value = com.hanan_bhatti.cobalt.media.MediaTransferUtils.toUserError(err, isVideo = true)
            }
        }
    }
    private val _lastCaptureSavedId = MutableStateFlow<String?>(null)
    val lastCaptureSavedId = _lastCaptureSavedId.asStateFlow()
    private var sharedPreparationJob: kotlinx.coroutines.Job? = null

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _isMetadataExtracting = MutableStateFlow(false)
    val isMetadataExtracting: StateFlow<Boolean> = _isMetadataExtracting.asStateFlow()

    private val _metadataError = MutableStateFlow<String?>(null)
    val metadataError: StateFlow<String?> = _metadataError.asStateFlow()

    private val _saveProgress = MutableStateFlow<Float?>(null)
    val saveProgress: StateFlow<Float?> = _saveProgress.asStateFlow()

    private val _ocrError = MutableStateFlow<String?>(null)
    val ocrError: StateFlow<String?> = _ocrError.asStateFlow()

    fun clearOcrError() {
        _ocrError.value = null
    }

    private val _availableModels = MutableStateFlow<List<String>>(emptyList())
    val availableModels: StateFlow<List<String>> = _availableModels.asStateFlow()

    private val _availableAudioModels = MutableStateFlow<List<String>>(emptyList())
    val availableAudioModels: StateFlow<List<String>> = _availableAudioModels.asStateFlow()

    private val _userFeedback = MutableStateFlow<com.hanan_bhatti.cobalt.util.UserFeedbackMessage?>(null)
    val userFeedback: StateFlow<com.hanan_bhatti.cobalt.util.UserFeedbackMessage?> = _userFeedback.asStateFlow()

    fun postFeedback(
        message: String,
        severity: com.hanan_bhatti.cobalt.util.FeedbackSeverity = com.hanan_bhatti.cobalt.util.FeedbackSeverity.INFO,
        actionLabel: String? = null,
        onAction: (() -> Unit)? = null
    ) {
        _userFeedback.value = com.hanan_bhatti.cobalt.util.UserFeedbackMessage(
            message = message,
            severity = severity,
            actionLabel = actionLabel,
            onAction = onAction
        )
    }

    fun dismissFeedback() {
        _userFeedback.value = null
    }

    fun showToast(message: String) {
        val severity = when {
            message.contains("failed", ignoreCase = true) || message.contains("error", ignoreCase = true) -> com.hanan_bhatti.cobalt.util.FeedbackSeverity.ERROR
            message.contains("no internet", ignoreCase = true) || message.contains("please sign in", ignoreCase = true) || message.contains("warning", ignoreCase = true) || message.contains("offline", ignoreCase = true) -> com.hanan_bhatti.cobalt.util.FeedbackSeverity.WARNING
            message.contains("success", ignoreCase = true) || message.contains("saved", ignoreCase = true) || message.contains("synced", ignoreCase = true) || message.contains("renamed", ignoreCase = true) -> com.hanan_bhatti.cobalt.util.FeedbackSeverity.SUCCESS
            else -> com.hanan_bhatti.cobalt.util.FeedbackSeverity.INFO
        }
        postFeedback(message, severity)
        try {
            if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
                android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_SHORT).show()
            } else {
                android.os.Handler(android.os.Looper.getMainLooper()).post {
                    try {
                        android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_SHORT).show()
                    } catch (_: Exception) {}
                }
            }
        } catch (_: Exception) {}
    }

    private val _extractedLinksToReview = MutableStateFlow<List<ExtractedLinkReview>>(emptyList())
    val extractedLinksToReview: StateFlow<List<ExtractedLinkReview>> = _extractedLinksToReview.asStateFlow()

    fun fetchAvailableModels(isUserTriggered: Boolean = false) {
        viewModelScope.launch {
            try {
                val store = com.hanan_bhatti.cobalt.data.remote.ai.AiProviderStore(context)
                _availableModels.value = com.hanan_bhatti.cobalt.data.remote.ai.AiGateway(context).discover(store.connection()).map { it.id }
                _availableAudioModels.value = store.cachedModels(store.provider(audio = true)).map { it.id }
            } catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel
            } catch (e: Exception) {
                if (isUserTriggered) {
                    val detail = when (e) {
                        is com.hanan_bhatti.cobalt.data.remote.ai.AiFailure, is com.hanan_bhatti.cobalt.data.remote.ai.AiUrlValidationFailure -> e.message
                        else -> null
                    }
                    showToast(detail ?: context.getString(com.hanan_bhatti.cobalt.R.string.feedback_models_failed))
                }
            }
        }
    }

    // Temporary bytes for the active capture (pending local save)
    private var pendingMediaBytes: ByteArray? = null
    private var pendingMediaDisplayName: String? = null

    // ----------------------------------------------------
    // INITIAL LOADING STATE
    // ----------------------------------------------------

    private val _isInitialLoading = MutableStateFlow(initialCachedItems == null)
    val isInitialLoading: StateFlow<Boolean> = _isInitialLoading.asStateFlow()

    private val prefs = context.getSharedPreferences("cobalt_prefs", android.content.Context.MODE_PRIVATE)

    init {
        if (_isInitialLoading.value) {
            viewModelScope.launch {
                _hasLoadedFromDb.first { it }
                kotlinx.coroutines.yield()
                _isInitialLoading.value = false
            }
        }
    }

    // ----------------------------------------------------
    // SEARCH & FILTER ACTIONS
    // ----------------------------------------------------

    fun setFolderFilter(folder: String) {
        _selectedFolder.value = folder
        settingsRepository.setHomeFilterFolder(folder)
    }

    fun setHomeSortOrder(sort: String) {
        settingsRepository.setHomeSortOrder(sort)
    }

    fun resetHomeFilters() {
        setFolderFilter("All")
        setHomeSortOrder("Newest")
    }

    fun setMediaHubFilterStatus(status: String) {
        settingsRepository.setMediaHubFilterStatus(status)
    }

    fun setMediaHubFilterType(type: String) {
        settingsRepository.setMediaHubFilterType(type)
    }

    fun setMediaHubFilterGenre(genre: String) {
        settingsRepository.setMediaHubFilterGenre(genre)
    }

    fun setMediaHubSortOrder(sort: String) {
        settingsRepository.setMediaHubSortOrder(sort)
    }

    fun resetMediaHubFilters() {
        settingsRepository.setMediaHubFilterStatus("All")
        settingsRepository.setMediaHubFilterType("All Types")
        settingsRepository.setMediaHubFilterGenre("All Genres")
        settingsRepository.setMediaHubSortOrder("Default")
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    // ----------------------------------------------------
    // ----------------------------------------------------

    // ----------------------------------------------------
    // CAPTURE FLOW
    // ----------------------------------------------------

    fun startManualCapture(type: SavedItemType, initialFolders: List<String> = emptyList()) {
        if (!_isEditingItem.value && editOriginalId == null) flushCaptureDraft()
        val opening = ++captureOpenRevision
        captureDraftOpenJob?.cancel()
        fileEditor.close()
        imageRequestRevision++
        _isOcrLoading.value = false
        _capturedBitmap.value = null
        pendingMediaBytes = null
        pendingMediaDisplayName = null
        _extractedLinksToReview.value = emptyList()
        _isMetadataExtracting.value = false
        _metadataError.value = null
        editOriginalId = null
        _pendingExistingDraft.value = null
        editBaselineItem = null
        _isEditingItem.value = false
        captureDrafts.clear()
        val fresh = SavedItem(
            type = type,
            title = "",
            content = "",
            folders = initialFolders
        )
        _captureDraftStatus.value = CaptureDraftStatus()
        _activeCaptureItem.value = null
        captureDraftOpenJob = viewModelScope.launch {
            try {
                captureDraftWrites.awaitIdle()
                val retained = captureDraftWrites.pendingValues.lastOrNull { it.first.type == type }?.takeIf { pending ->
                    withContext(Dispatchers.IO) { com.hanan_bhatti.cobalt.data.local.AppDatabase.getDatabase(context).savedItemDao().getItemById(pending.first.id) == null }
                }
                val loaded = if (retained != null) com.hanan_bhatti.cobalt.notes.CaptureDraftStore.Loaded(retained.first, retained.second) else captureDraftStore.load(type)
                if (opening != captureOpenRevision) return@launch
                val restored = loaded?.item ?: fresh
                if (loaded?.fileBacked == true) fileEditor.open(restored)
                if (opening != captureOpenRevision) return@launch
                _captureDraftStatus.value = CaptureDraftStatus(resumed = false, pending = retained != null,
                    error = if (retained != null) context.getString(com.hanan_bhatti.cobalt.R.string.feedback_draft_storage_full) else null)
                _activeCaptureItem.value = restored
                captureDrafts[type] = restored
                if (loaded != null && (type == SavedItemType.IMAGE || type == SavedItemType.VIDEO)) {
                    val bitmapPath = restored.thumbnailPath?.takeIf { it.startsWith("/") }
                        ?: restored.content.takeIf { it.startsWith("/") }
                    if (bitmapPath != null) {
                        val decoded = withContext(Dispatchers.IO) { decodeSampledBitmap(bitmapPath) }
                        if (opening == captureOpenRevision && decoded != null) _capturedBitmap.value = decoded
                    }
                }
            } catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
            catch (_: Exception) {
                if (opening == captureOpenRevision) {
                    _captureDraftStatus.value = CaptureDraftStatus(error = context.getString(com.hanan_bhatti.cobalt.R.string.feedback_draft_storage_full))
                    _activeCaptureItem.value = fresh
                    captureDrafts[type] = fresh
                }
            }
        }
    }

    fun cancelCapture() = cancelCapture(preserveDraft = true)

    fun cancelCapture(preserveDraft: Boolean, discardPersistedDraft: Boolean = !preserveDraft) {
        if (preserveDraft && (_captureDraftStatus.value.error != null && _captureDraftStatus.value.pending || _noteInputBusy.value || _isSaving.value)) {
            flushCaptureDraft()
            showToast(if (_noteInputBusy.value || _isSaving.value) context.getString(com.hanan_bhatti.cobalt.R.string.feedback_wait_for_save) else context.getString(com.hanan_bhatti.cobalt.R.string.feedback_draft_storage_full))
            return
        }
        val idsToDiscard = if (!preserveDraft && discardPersistedDraft) {
            buildList {
                _activeCaptureItem.value?.id?.let(::add)
                captureDrafts.values.forEach { add(it.id) }
            }.distinct()
        } else emptyList()
        if (preserveDraft) flushCaptureDraft()
        captureOpenRevision++
        captureDraftOpenJob?.cancel()
        imageRequestRevision++
        _isOcrLoading.value = false
        metadataFetchToken++
        metadataFetchJob?.cancel()
        sharedPreparationJob?.cancel()
        _sharedCaptureState.value = SharedCaptureState()
        if (!preserveDraft && discardPersistedDraft) fileEditor.discard() else fileEditor.close()
        noteTextRevision++
        noteTextJob?.cancel()
        captureStagingId = null
        _noteInputBusy.value = false
        saveAfterNoteInput = false

        _activeCaptureItem.value = null
        _capturedBitmap.value = null
        pendingMediaBytes = null
        pendingMediaDisplayName = null
        _extractedLinksToReview.value = emptyList()
        _isMetadataExtracting.value = false
        _metadataError.value = null
        editOriginalId = null
        _pendingExistingDraft.value = null
        editBaselineItem = null
        _isEditingItem.value = false
        captureDrafts.clear()
        _captureDraftStatus.value = CaptureDraftStatus()
        if (idsToDiscard.isNotEmpty()) {
            idsToDiscard.forEach { captureDraftWrites.remove(it) }
            viewModelScope.launch {
                idsToDiscard.forEach { id ->
                    runCatching { captureDraftWrites.discard(id) { captureDraftStore.discard(id) } }
                }
            }
        }
    }

    /**
     * Process content shared from other apps via Share Target (Intent.SEND)
     */
    fun prepareSharedDocument(uri: Uri) {
        sharedPreparationJob?.cancel()
        _sharedCaptureState.value = SharedCaptureState(preparing = true)
        sharedPreparationJob = viewModelScope.launch {
            try {
                editOriginalId = null; _isEditingItem.value = false
                captureDrafts.clear(); pendingMediaBytes = null
                val item = com.hanan_bhatti.cobalt.notes.TextFileImporter(context).prepare(uri) { prepared ->
                    fileEditor.stage(prepared.note, prepared.body)
                    val ref = requireNotNull(fileEditor.state.value.generation)
                    prepared.note.copy(content = "", bodyLoaded = false, bodyLocation = "FILE",
                        byteLength = ref.bytes, preview = ref.preview)
                }
                kotlin.coroutines.coroutineContext.ensureActive()
                _activeCaptureItem.value = item
                captureDrafts[item.type] = item
                queueCaptureDraft(item)
                _sharedCaptureState.value = SharedCaptureState()
            } catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
            catch (error: Exception) {
                _sharedCaptureState.value = SharedCaptureState(error = if (error is com.hanan_bhatti.cobalt.notes.NoteSizeExceededException)
                    context.getString(com.hanan_bhatti.cobalt.R.string.capture_shared_document_large)
                    else context.getString(com.hanan_bhatti.cobalt.R.string.capture_shared_document_unreadable))
            }
        }
    }

    fun handleSharedIntent(mimeType: String?, textContent: String?, mediaUri: Uri?, subject: String? = null) {
        if (mediaUri != null && (com.hanan_bhatti.cobalt.notes.TextFiles.accepts(null, mimeType) || mimeType == "application/octet-stream")) {
            prepareSharedDocument(mediaUri)
            return
        }
        sharedPreparationJob?.cancel()
        _sharedCaptureState.value = SharedCaptureState(preparing = true)
        sharedPreparationJob = viewModelScope.launch {
            try {
                editOriginalId = null; _isEditingItem.value = false
                captureDrafts.clear(); _capturedBitmap.value = null; pendingMediaBytes = null
                _isMetadataExtracting.value = false; _metadataError.value = null
                val item = when {
                    mimeType?.startsWith("text/") == true && textContent != null -> {
                        val url = withContext(Dispatchers.Default) { com.hanan_bhatti.cobalt.util.ClipboardUrlHelper.parseUrl(textContent) }
                        if (url != null) SavedItem(type = SavedItemType.LINK, title = subject?.takeIf { it.isNotBlank() } ?: context.getString(com.hanan_bhatti.cobalt.R.string.capture_shared_link_title), content = url)
                        else {
                            val code = textContent.contains("class ") || textContent.contains("fun ") || textContent.contains("import ")
                            val note = SavedItem(type = if (code) SavedItemType.CODE else SavedItemType.TEXT,
                                title = subject?.takeIf { it.isNotBlank() }.orEmpty(), content = textContent)
                            if (com.hanan_bhatti.cobalt.notes.NoteEditorWindows.requiresWindow(textContent)) {
                                com.hanan_bhatti.cobalt.notes.TextUtf8InputStream(textContent).use { fileEditor.stage(note, it) }
                                val ref = requireNotNull(fileEditor.state.value.generation)
                                note.copy(content = "", bodyLoaded = false, bodyLocation = "FILE", byteLength = ref.bytes, preview = ref.preview)
                            } else note
                        }
                    }
                    mediaUri != null && (mimeType?.startsWith("image/") == true || mimeType?.startsWith("video/") == true || mimeType?.startsWith("audio/") == true) -> {
                        val type = when { mimeType.startsWith("image/") -> SavedItemType.IMAGE; mimeType.startsWith("video/") -> SavedItemType.VIDEO; else -> SavedItemType.AUDIO }
                        prepareSharedMedia(mediaUri, type, subject)
                    }
                    else -> error("Unsupported share")
                }
                kotlin.coroutines.coroutineContext.ensureActive()
                _activeCaptureItem.value = item; captureDrafts[item.type] = item
                queueCaptureDraft(item)
                _sharedCaptureState.value = SharedCaptureState()
                if (item.type == SavedItemType.LINK) fetchLinkPreviewForActiveItem(item.content)
            } catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
            catch (_: Exception) { _sharedCaptureState.value = SharedCaptureState(error = context.getString(com.hanan_bhatti.cobalt.R.string.capture_shared_content_unavailable)) }
        }
    }

    private suspend fun prepareSharedMedia(uri: Uri, type: SavedItemType, subject: String?): SavedItem = withContext(Dispatchers.IO) {
        val name = ItemTitleResolver.queryDisplayName(context, uri)
        val extension = name?.substringAfterLast('.', "")?.lowercase()?.takeIf {
            it in setOf("jpg", "jpeg", "png", "webp", "gif", "heic", "mp4", "webm", "mkv", "mov", "m4a", "mp3", "wav", "ogg", "aac", "flac")
        } ?: when (type) { SavedItemType.IMAGE -> "jpg"; SavedItemType.VIDEO -> "mp4"; else -> "m4a" }
        val file = File(context.cacheDir, "shared_media_${UUID.randomUUID()}.$extension")
        try {
            val cancellation = kotlin.coroutines.coroutineContext
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(file).use { output ->
                    val buffer = ByteArray(com.hanan_bhatti.cobalt.notes.NoteSizePolicy.IO_CHUNK_BYTES)
                    while (true) { cancellation.ensureActive(); val count = input.read(buffer); if (count < 0) break; output.write(buffer, 0, count) }
                    output.fd.sync()
                }
            } ?: error("Shared file is unavailable")
            val bitmap = if (type == SavedItemType.IMAGE) {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.path, bounds)
                check(bounds.outWidth > 0 && bounds.outHeight > 0)
                var sample = 1
                while (bounds.outWidth / sample > 2048 || bounds.outHeight / sample > 2048) sample *= 2
                BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
            } else null
            withContext(Dispatchers.Main.immediate) { pendingMediaDisplayName = name; _capturedBitmap.value = bitmap }
            SavedItem(type = type, title = ItemTitleResolver.resolveItemTitle(subject, name, type, fallbacks = context.loadTitleFallbacks()),
                content = if (type == SavedItemType.AUDIO) "" else file.path, thumbnailPath = file.path, sizeBytes = file.length())
        } catch (error: Throwable) { file.delete(); throw error }
    }

    // ----------------------------------------------------
    // REGION OCR / GEMINI API
    // ----------------------------------------------------

    private fun decodeSampledBitmap(path: String): Bitmap? = runCatching {
        val file = File(path)
        if (!file.isFile) return@runCatching null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
        var sample = 1
        while (bounds.outWidth / sample > 2048 || bounds.outHeight / sample > 2048) sample *= 2
        BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
    }.getOrNull()

    fun startFloatingOcrCapture(bitmap: Bitmap) {
        val opening = ++captureOpenRevision
        captureDraftOpenJob?.cancel()
        editOriginalId = null
        _pendingExistingDraft.value = null
        editBaselineItem = null
        _isEditingItem.value = false
        _captureDraftStatus.value = CaptureDraftStatus()
        imageRequestRevision++
        captureDrafts.clear()
        _capturedBitmap.value = bitmap
        val initial = SavedItem(
            type = SavedItemType.IMAGE,
            title = context.getString(com.hanan_bhatti.cobalt.R.string.capture_title_floating_ocr),
            content = "",
            thumbnailPath = ""
        )
        _activeCaptureItem.value = initial
        captureDrafts[initial.type] = initial
        _extractedLinksToReview.value = emptyList()
        _isOcrLoading.value = false
        _ocrError.value = null
        viewModelScope.launch {
            val staged = withContext(Dispatchers.IO) {
                runCatching {
                    val out = java.io.ByteArrayOutputStream()
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
                    val bytes = out.toByteArray()
                    val path = repository.saveToLocalCache("media_${UUID.randomUUID()}.jpg", bytes)
                    path to bytes
                }.getOrNull()
            }
            if (staged != null && opening == captureOpenRevision && _activeCaptureItem.value?.id == initial.id) {
                pendingMediaBytes = staged.second
                updateActiveCaptureItem { cur ->
                    cur.copy(content = staged.first, thumbnailPath = staged.first, sizeBytes = staged.second.size.toLong())
                }
            }
        }
    }

    fun transcribeAudioMemo(file: java.io.File) {
        val currentItem = _activeCaptureItem.value ?: return
        _isOcrLoading.value = true
        _ocrError.value = null

        viewModelScope.launch {
            try {
                if (!file.exists() || file.length() < 1024) {
                    Log.w("CobaltVM", "transcribeAudioMemo: File too small or missing (${file.length()} bytes)")
                    _ocrError.value = context.getString(com.hanan_bhatti.cobalt.R.string.capture_recording_too_short)
                    _isOcrLoading.value = false
                    return@launch
                }

                val bytes = file.readBytes()
                pendingMediaBytes = bytes
                val localPath = repository.saveToLocalCache("audio_${java.util.UUID.randomUUID()}.mp4", bytes)
                Log.d("CobaltVM", "Audio cached at $localPath (${bytes.size} bytes)")

                // Attach thumbnailPath immediately so the recording can be played/saved regardless of API result
                val fallbacks = context.loadTitleFallbacks()
                val readableMemoTitle = ItemTitleResolver.resolveItemTitle(
                    userTitle = _activeCaptureItem.value?.title?.takeIf { it.isNotBlank() && it != "New Item" },
                    displayName = null,
                    type = SavedItemType.AUDIO,
                    isVoiceMemo = true,
                    timestamp = System.currentTimeMillis(),
                    fallbacks = fallbacks
                )
                _activeCaptureItem.value = _activeCaptureItem.value?.copy(
                    thumbnailPath = localPath,
                    title = readableMemoTitle,
                    sizeBytes = bytes.size.toLong()
                )
                _activeCaptureItem.value?.let {
                    captureDrafts[SavedItemType.AUDIO] = it
                    if (!_isEditingItem.value && editOriginalId == null) queueCaptureDraft(it)
                }

                val base64Data = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
                val apiKey = resolveValidApiKeyOrNull(audio = true)
                if (apiKey == null) {
                    Log.w("CobaltVM", "No provider API key configured for audio transcription.")
                    _ocrError.value = context.getString(com.hanan_bhatti.cobalt.R.string.capture_ai_api_key_required)
                    _isOcrLoading.value = false
                    return@launch
                }

                val audioModel = com.hanan_bhatti.cobalt.data.remote.ai.AiProviderStore(context).connection(audio = true).model
                Log.d("CobaltVM", "Requesting transcription with model: $audioModel")

                val result = repository.extractTextFromAudio(
                    base64Audio = base64Data,
                    apiKey = apiKey,
                    model = audioModel
                )

                if (_activeCaptureItem.value?.id != currentItem.id) return@launch
                if (result != null && !result.startsWith("Error")) {
                    val extractedTitle = extractTitleFromMarkdown(result)
                    val finalMemoTitle = if (!extractedTitle.isNullOrBlank() && !ItemTitleResolver.isInternalPathOrGeneratedName(extractedTitle)) {
                        extractedTitle
                    } else {
                        readableMemoTitle
                    }
                    _activeCaptureItem.value = _activeCaptureItem.value?.copy(
                        content = result,
                        extractedText = result,
                        title = if (currentItem.id in userNamedCaptureIds) _activeCaptureItem.value?.title.orEmpty() else finalMemoTitle,
                        thumbnailPath = localPath
                    )
                    _activeCaptureItem.value?.let {
                    captureDrafts[SavedItemType.AUDIO] = it
                    if (!_isEditingItem.value && editOriginalId == null) queueCaptureDraft(it)
                }
                    Log.d("CobaltVM", "Audio transcription successful: title=${_activeCaptureItem.value?.title}")
                } else {
                    Log.w("CobaltVM", "Audio transcription returned error/no-speech: $result")
                    _ocrError.value = result ?: context.getString(com.hanan_bhatti.cobalt.R.string.capture_transcription_failed)
                }
            } catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel
            } catch (e: Exception) {
                Log.e("CobaltVM", "Audio transcription failed")
                _ocrError.value = (e as? com.hanan_bhatti.cobalt.data.remote.ai.AiFailure)?.message ?: context.getString(com.hanan_bhatti.cobalt.R.string.capture_processing_failed)
            } finally {
                _isOcrLoading.value = false
            }
        }
     }

    fun formatSpeechWithGemini(speechText: String) {
        val currentItem = _activeCaptureItem.value ?: return
        _isOcrLoading.value = true
        _ocrError.value = null

        viewModelScope.launch {
            try {
                val apiKey = resolveValidApiKeyOrNull()
                if (apiKey == null) {
                    _ocrError.value = context.getString(com.hanan_bhatti.cobalt.R.string.capture_ai_api_key_required)
                    _isOcrLoading.value = false
                    return@launch
                }

                val result = repository.formatSpeechText(
                    speechText = speechText,
                    apiKey = apiKey,
                    model = settingsRepository.selectedModel.value
                )

                if (result != null && !result.startsWith("Error")) {
                    val extractedTitle = extractTitleFromMarkdown(result)
                    _activeCaptureItem.value = _activeCaptureItem.value?.copy(
                        content = result,
                        title = extractedTitle ?: _activeCaptureItem.value?.title ?: context.getString(com.hanan_bhatti.cobalt.R.string.capture_title_formatted_voice)
                    )
                    _activeCaptureItem.value?.let { captureDrafts[it.type] = it }
                } else {
                    _ocrError.value = result ?: context.getString(com.hanan_bhatti.cobalt.R.string.capture_format_speech_failed)
                }
            } catch (e: Exception) {
                _ocrError.value = (e as? com.hanan_bhatti.cobalt.data.remote.ai.AiFailure)?.message ?: context.getString(com.hanan_bhatti.cobalt.R.string.capture_processing_failed)
            } finally {
                _isOcrLoading.value = false
            }
        }
    }

    private fun extractTitleFromMarkdown(markdown: String): String? {
        val line = markdown.lines().firstOrNull { it.trim().startsWith("# ") }
        return line?.trim()?.removePrefix("#")?.trim()
    }

    private fun resolveValidApiKeyOrNull(audio: Boolean = false): String? {
        val connection = com.hanan_bhatti.cobalt.data.remote.ai.AiProviderStore(context).connection(audio)
        return connection.key.takeIf { it.isNotBlank() || connection.provider == com.hanan_bhatti.cobalt.data.remote.ai.AiProvider.CUSTOM }
    }

    private var imageRequestRevision = 0L
    private val userNamedCaptureIds = mutableSetOf<String>()

    private fun applyImageExtraction(
        itemId: String,
        originalTitle: String,
        raw: String,
        requestRevision: Long,
        attachmentIndex: Int? = null
    ) {
        if (requestRevision != imageRequestRevision) return
        val current = _activeCaptureItem.value?.takeIf { it.id == itemId } ?: return
        val parsed = com.hanan_bhatti.cobalt.data.remote.ai.ExtractionContract.decode(context, raw)
        if (parsed.text.isBlank() && parsed.urls.isEmpty()) {
            _ocrError.value = context.getString(com.hanan_bhatti.cobalt.R.string.ai_extraction_no_readable_text)
            return
        }
        val fallbackLine = parsed.text.lineSequence().map { it.trim().trimStart('#', '*', '-', ' ') }
            .firstOrNull { it.isNotBlank() && !ItemTitleResolver.isInternalPathOrGeneratedName(it) }
        val suggested = parsed.title.takeIf { it.isNotBlank() && !ItemTitleResolver.isInternalPathOrGeneratedName(it) }
            ?: fallbackLine
        val preserveTitle = itemId in userNamedCaptureIds || current.title != originalTitle || allItems.value.any { it.id == itemId }
        val title = if (preserveTitle || suggested.isNullOrBlank()) current.title else
            ItemTitleResolver.resolveItemTitle(suggested, null, current.type, fallbacks = context.loadTitleFallbacks())
        val extractedCaption = parsed.text.trim()
        val updated = if (attachmentIndex != null && current.type == SavedItemType.IMAGE) {
            val list = current.resolvedImageAttachments().toMutableList()
            if (attachmentIndex in list.indices && extractedCaption.isNotBlank()) {
                val existingCaption = list[attachmentIndex].description.trim()
                val nextCaption = when {
                    existingCaption.isBlank() -> extractedCaption
                    existingCaption == extractedCaption -> existingCaption
                    else -> "$existingCaption\n$extractedCaption"
                }
                list[attachmentIndex] = list[attachmentIndex].copy(description = nextCaption)
            }
            current.copy(title = title, imageAttachments = list)
        } else {
            current.copy(title = title, extractedText = parsed.text)
        }
        _activeCaptureItem.value = updated
        captureDrafts[updated.type] = updated
        if (!_isEditingItem.value && editOriginalId == null) queueCaptureDraft(updated)
        _extractedLinksToReview.value = parsed.urls.map { (url, description) ->
            ExtractedLinkReview(originalUrl = url, url = url, description = description, isSelected = true)
        }
    }

    fun performFullImageOcr(uri: android.net.Uri, context: android.content.Context) {
        val item = _activeCaptureItem.value ?: return
        val revision = ++imageRequestRevision
        _isOcrLoading.value = true
        _ocrError.value = null
        viewModelScope.launch {
            try {
                val loader = coil3.SingletonImageLoader.get(context)
                val request = coil3.request.ImageRequest.Builder(context).data(uri).allowHardware(false).build()
                val result = loader.execute(request)
                val bitmap = (result as? coil3.request.SuccessResult)?.image?.toBitmap()
                if (bitmap == null) throw com.hanan_bhatti.cobalt.data.remote.ai.AiFailure(context.getString(com.hanan_bhatti.cobalt.R.string.capture_image_open_failed))
                val raw = repository.extractTextFromRegion(bitmap, 0, 0, bitmap.width, bitmap.height,
                    apiKey = "", model = "", sensitivity = settingsRepository.ocrSensitivity.value)
                if (raw != null) applyImageExtraction(item.id, item.title, raw, revision)
            } catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel
            } catch (e: Exception) {
                if (revision == imageRequestRevision && _activeCaptureItem.value?.id == item.id)
                    _ocrError.value = (e as? com.hanan_bhatti.cobalt.data.remote.ai.AiFailure)?.message
                        ?: context.getString(com.hanan_bhatti.cobalt.R.string.capture_image_extract_failed)
            } finally { if (revision == imageRequestRevision) _isOcrLoading.value = false }
        }
    }

    fun performRegionOcr(
        x: Int,
        y: Int,
        width: Int,
        height: Int,
        attachmentIndex: Int? = null
    ) {
        val bitmap = _capturedBitmap.value ?: return
        val item = _activeCaptureItem.value ?: return
        val revision = ++imageRequestRevision
        _isOcrLoading.value = true
        _ocrError.value = null
        viewModelScope.launch {
            try {
                val raw = repository.extractTextFromRegion(bitmap, x, y, width, height,
                    apiKey = "", model = "", sensitivity = settingsRepository.ocrSensitivity.value)
                if (raw != null) {
                    applyImageExtraction(
                        itemId = item.id,
                        originalTitle = item.title,
                        raw = raw,
                        requestRevision = revision,
                        attachmentIndex = attachmentIndex
                    )
                }
            } catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel
            } catch (e: Exception) {
                if (revision == imageRequestRevision && _activeCaptureItem.value?.id == item.id)
                    _ocrError.value = (e as? com.hanan_bhatti.cobalt.data.remote.ai.AiFailure)?.message
                        ?: context.getString(com.hanan_bhatti.cobalt.R.string.capture_image_extract_failed)
            } finally { if (revision == imageRequestRevision) _isOcrLoading.value = false }
        }
    }

    fun updateExtractedLink(id: String, updatedUrl: String) {
        _extractedLinksToReview.value = _extractedLinksToReview.value.map {
            if (it.id == id) it.copy(url = updatedUrl) else it
        }
    }

    fun toggleExtractedLinkSelection(id: String, isSelected: Boolean) {
        _extractedLinksToReview.value = _extractedLinksToReview.value.map {
            if (it.id == id) it.copy(isSelected = isSelected) else it
        }
    }

    private var extractedLinkSaveJob: kotlinx.coroutines.Job? = null

    fun confirmAndSaveExtractedLinks(
        selectedFolders: List<String> = emptyList(),
        onComplete: ((savedCount: Int) -> Unit)? = null
    ) {
        if (extractedLinkSaveJob?.isActive == true) return
        val linksToSave = _extractedLinksToReview.value.filter { it.isSelected && it.url.isNotBlank() }
        if (linksToSave.isEmpty()) {
            onComplete?.invoke(0)
            return
        }
        extractedLinkSaveJob = viewModelScope.launch(Dispatchers.IO) {
            var savedCount = 0
            for (reviewItem in linksToSave) {
                kotlin.coroutines.coroutineContext.ensureActive()
                try {
                    val newId = java.util.UUID.randomUUID().toString()
                    val foldersToUse = selectedFolders
                    val initialTitle = if (reviewItem.description.isNotBlank()) reviewItem.description else reviewItem.url

                    val initialItem = com.hanan_bhatti.cobalt.data.model.SavedItem(
                        id = newId,
                        type = com.hanan_bhatti.cobalt.data.model.SavedItemType.LINK,
                        title = initialTitle,
                        content = reviewItem.url,
                        folders = foldersToUse,
                        linkDescription = reviewItem.description
                    )

                    // 1. Save IMMEDIATELY to DB so it appears instantly
                    repository.saveItem(initialItem, null, descriptionIsAi = true)
                    savedCount++
                    _extractedLinksToReview.update { items -> items.filterNot { it.id == reviewItem.id } }
                    withContext(Dispatchers.Main) {
                        com.hanan_bhatti.cobalt.widget.WidgetUpdater.update(context)
                    }

                } catch (cancel: kotlinx.coroutines.CancellationException) {
                    throw cancel
                } catch (_: Exception) {
                    showToast(context.getString(com.hanan_bhatti.cobalt.R.string.feedback_link_save_failed))
                }
            }
            withContext(Dispatchers.Main) {
                onComplete?.invoke(savedCount)
            }
        }
    }

    // ----------------------------------------------------
    // SAVING AND DELETING CO-ORDINATION
    // ----------------------------------------------------

    private var metadataFetchJob: kotlinx.coroutines.Job? = null
    private var metadataFetchToken = 0L

    fun fetchLinkPreviewForActiveItem(url: String) {
        val currentItem = _activeCaptureItem.value ?: return
        if (currentItem.type != SavedItemType.LINK) return
        if (url.isBlank()) return

        metadataFetchJob?.cancel()
        val fetchToken = ++metadataFetchToken
        _isMetadataExtracting.value = true
        _metadataError.value = null

        metadataFetchJob = viewModelScope.launch {
            try {
                val metadata = repository.fetchLinkMetadata(url)
                val updatedItem = _activeCaptureItem.value ?: return@launch
                if (updatedItem.id == currentItem.id && updatedItem.content == url) {
                    val finalDescription = if (updatedItem.linkDescription != currentItem.linkDescription) updatedItem.linkDescription
                        else metadata.description?.takeIf { it.isNotBlank() } ?: updatedItem.linkDescription
                    _activeCaptureItem.value = updatedItem.copy(
                        linkTitle = metadata.title ?: updatedItem.linkTitle,
                        linkDescription = finalDescription,
                        linkImage = metadata.imageUrl ?: updatedItem.linkImage,
                        title = metadata.title?.takeIf { it.isNotBlank() } ?: updatedItem.title
                    )

                    if (metadata.title.isNullOrBlank() && metadata.description.isNullOrBlank() && metadata.imageUrl.isNullOrBlank()) {
                        _metadataError.value = context.getString(com.hanan_bhatti.cobalt.R.string.capture_metadata_unavailable)
                    }
                }
            } catch (cancel: kotlinx.coroutines.CancellationException) {
                throw cancel
            } catch (e: Exception) {
                Log.w("CobaltVM", "Link preview unavailable")
                _metadataError.value = context.getString(com.hanan_bhatti.cobalt.R.string.capture_metadata_failed)
            } finally {
                if (fetchToken == metadataFetchToken) _isMetadataExtracting.value = false
            }
        }
    }

    private var editOriginalId: String? = null
        set(value) {
            field = value
            if (value != null) {
                com.hanan_bhatti.cobalt.web.session.EditorSessionRegistry.acquireMobileLock(value)
            } else {
                com.hanan_bhatti.cobalt.web.session.EditorSessionRegistry.releaseMobileLock()
            }
        }
    private val _isEditingItem = MutableStateFlow(false)
    val isEditingItem: StateFlow<Boolean> = _isEditingItem.asStateFlow()

    private val _lastDeletedItemForUndo = MutableStateFlow<SavedItem?>(null)
    val lastDeletedItemForUndo: StateFlow<SavedItem?> = _lastDeletedItemForUndo.asStateFlow()

    private var undoDeletedItems: List<SavedItem> = emptyList()
    private var undoDismissJob: kotlinx.coroutines.Job? = null
    private var undoNavigationGeneration = 0L
    var undoExpiresAt: Long = 0
        private set
    fun trashEnabled(): Boolean = com.hanan_bhatti.cobalt.notes.TrashManager(getApplication()).enabled()
    fun deletionAction(): String = com.hanan_bhatti.cobalt.notes.TrashPolicy.deletionAction(context, trashEnabled())
    fun deletionMessage(plural: Boolean = false): String = com.hanan_bhatti.cobalt.notes.TrashPolicy.deletionMessage(context, trashEnabled(), plural)
    fun clearUndoToast() {
        undoDismissJob?.cancel(); undoDismissJob = null
        _lastDeletedItemForUndo.value = null
        undoDeletedItems = emptyList()
    }
    fun dismissUndoForNavigation() {
        undoNavigationGeneration++
        clearUndoToast()
    }
    fun triggerUndoToast(item: SavedItem) = triggerUndoToast(listOf(item))
    private fun triggerUndoToast(items: List<SavedItem>) {
        clearUndoToast()
        if (items.isEmpty()) return
        undoDeletedItems = items
        undoExpiresAt = android.os.SystemClock.elapsedRealtime() + com.hanan_bhatti.cobalt.notes.TrashPolicy.UNDO_TOAST_MS
        _lastDeletedItemForUndo.value = items.first()
        undoDismissJob = viewModelScope.launch {
            kotlinx.coroutines.delay(com.hanan_bhatti.cobalt.notes.TrashPolicy.UNDO_TOAST_MS)
            _lastDeletedItemForUndo.value = null
            undoDeletedItems = emptyList()
        }
    }
    fun restoreLastDeletedItems() {
        val items = undoDeletedItems
        clearUndoToast()
        viewModelScope.launch {
            var failed = 0
            for (item in items) {
                try { repository.restoreDeletedItem(item.id) }
                catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
                catch (e: Exception) {
                    Log.e("CobaltVM", "restoreLastDeletedItems failed for ${item.id}", e)
                    failed++
                }
            }
            if (failed > 0) showToast(context.getString(com.hanan_bhatti.cobalt.R.string.feedback_restore_partial))
        }
    }

    fun deleteEditingItem() {
        val targetId = editOriginalId
        val itemToDelete = targetId?.let { id -> allItems.value.find { it.id == id } } ?: _activeCaptureItem.value
        if (itemToDelete != null) {
            deleteSavedItem(itemToDelete)
        }
        cancelCapture(preserveDraft = false)
    }

    fun startEditItem(item: SavedItem) {
        captureOpenRevision++
        captureDraftOpenJob?.cancel()
        metadataFetchToken++
        metadataFetchJob?.cancel()
        sharedPreparationJob?.cancel()
        _sharedCaptureState.value = SharedCaptureState()
        noteTextRevision++
        noteTextJob?.cancel()
        captureStagingId = null
        _noteInputBusy.value = false
        saveAfterNoteInput = false
        imageRequestRevision++
        _isOcrLoading.value = false
        captureDrafts.clear()
        _captureDraftStatus.value = CaptureDraftStatus()
        _pendingExistingDraft.value = null
        editBaselineItem = null
        fileEditor.close()

        val opening = captureOpenRevision
        if (com.hanan_bhatti.cobalt.notes.CaptureDraftStore.supports(item.type) || fileEditor.hasFailedClosing(item.id)) {
            captureDraftOpenJob = viewModelScope.launch {
                captureDraftWrites.awaitIdle()
                if (opening != captureOpenRevision) return@launch
                if (fileEditor.hasFailedClosing(item.id)) {
                    _pendingExistingDraft.value = PendingExistingDraft(
                        savedItem = item,
                        restoredDraft = com.hanan_bhatti.cobalt.notes.CaptureDraftStore.Loaded(
                            item.copy(content = "", bodyLoaded = false),
                            fileBacked = true
                        ),
                        canRestore = true
                    )
                    return@launch
                }
                val baseItem = if (com.hanan_bhatti.cobalt.notes.NotePersistence.isNote(item) && !item.bodyLoaded) {
                    withContext(Dispatchers.IO) { repository.getItemForOpen(item.id) } ?: item
                } else item
                if (opening != captureOpenRevision) return@launch
                val draft = captureDraftStore.checkExistingDraft(baseItem)
                if (opening != captureOpenRevision) return@launch
                if (draft != null) {
                    _pendingExistingDraft.value = PendingExistingDraft(
                        savedItem = baseItem,
                        restoredDraft = draft.loaded,
                        canRestore = draft.canRestore,
                        errorMessageRes = draft.errorRes
                    )
                } else {
                    openSavedItemForEdit(baseItem)
                }
            }
            return
        }

        openSavedItemForEdit(item)
    }

    fun dismissExistingDraftPrompt() {
        _pendingExistingDraft.value = null
    }

    fun confirmRestoreExistingDraft() {
        val pending = _pendingExistingDraft.value ?: return
        val loaded = pending.restoredDraft ?: return
        _pendingExistingDraft.value = null
        captureOpenRevision++
        editOriginalId = pending.savedItem.id
        editBaselineItem = pending.savedItem
        _isEditingItem.value = true
        _capturedBitmap.value = null
        pendingMediaBytes = null
        pendingMediaDisplayName = null
        _extractedLinksToReview.value = emptyList()
        _isMetadataExtracting.value = false
        _metadataError.value = null
        _captureDraftStatus.value = CaptureDraftStatus()
        captureDrafts[loaded.item.type] = loaded.item
        _activeCaptureItem.value = loaded.item
        if (loaded.fileBacked) {
            val opening = captureOpenRevision
            viewModelScope.launch {
                if (opening == captureOpenRevision) fileEditor.open(loaded.item)
            }
        }
    }

    fun confirmDiscardExistingDraftAndOpenSaved() {
        val pending = _pendingExistingDraft.value ?: return
        _pendingExistingDraft.value = null
        val opening = ++captureOpenRevision
        fileEditor.clearFailedClosing(pending.savedItem.id)
        captureDraftWrites.remove(pending.savedItem.id)
        captureDraftOpenJob = viewModelScope.launch {
            runCatching {
                captureDraftWrites.discard(pending.savedItem.id) {
                    captureDraftStore.discard(pending.savedItem.id)
                }
            }
            if (opening == captureOpenRevision) {
                openSavedItemForEdit(pending.savedItem)
            }
        }
    }

    private fun openSavedItemForEdit(item: SavedItem) {
        if (com.hanan_bhatti.cobalt.notes.NotePersistence.isNote(item) && (!item.bodyLoaded || com.hanan_bhatti.cobalt.notes.NoteEditorWindows.requiresWindow(item.content))) {
            val opening = captureOpenRevision
            viewModelScope.launch {
                val loaded = repository.getItemForOpen(item.id)
                if (opening != captureOpenRevision) return@launch
                if (loaded != null && loaded.bodyLoaded && !loaded.bodyMissing && !com.hanan_bhatti.cobalt.notes.NoteEditorWindows.requiresWindow(loaded.content)) openSavedItemForEdit(loaded)
                else if (loaded != null && !loaded.bodyMissing) {
                    _capturedBitmap.value = null; pendingMediaBytes = null; pendingMediaDisplayName = null
                    _extractedLinksToReview.value = emptyList()
                    _isMetadataExtracting.value = false; _metadataError.value = null
                    editOriginalId = loaded.id; _isEditingItem.value = true
                    val normalized = loaded.copy(content = "", bodyLoaded = false)
                    editBaselineItem = normalized
                    _activeCaptureItem.value = normalized
                    fileEditor.open(loaded)
                } else showToast(context.getString(com.hanan_bhatti.cobalt.R.string.feedback_body_unavailable))
            }
            return
        }

        _capturedBitmap.value = null
        pendingMediaBytes = null
        pendingMediaDisplayName = null
        _extractedLinksToReview.value = emptyList()
        _isMetadataExtracting.value = false
        _metadataError.value = null
        editOriginalId = item.id
        _isEditingItem.value = true
        val prepared = when {
            item.type == SavedItemType.TEXT || item.type == SavedItemType.CODE -> item.copy(extractedText = null)
            item.type == SavedItemType.IMAGE -> item.copy(imageAttachments = item.resolvedImageAttachments())
            else -> item
        }
        editBaselineItem = prepared
        _activeCaptureItem.value = prepared

        val initialImagePath = prepared.resolvedImageAttachments().firstOrNull()?.path
            ?: prepared.content.takeIf { it.isNotBlank() }
        if (item.type == SavedItemType.IMAGE && !initialImagePath.isNullOrBlank()) {
            _isOcrLoading.value = true
            viewModelScope.launch {
                try {
                    val loader = coil3.SingletonImageLoader.get(context)
                    val request = coil3.request.ImageRequest.Builder(context)
                        .data(initialImagePath)
                        .allowHardware(false) // software bitmap is required for OCR / region selection
                        .build()
                    val result = loader.execute(request)
                    if (result is coil3.request.SuccessResult) {
                        val bitmap = result.image.toBitmap()
                        _capturedBitmap.value = bitmap
                    }
                } catch (e: Exception) {
                    Log.e("CobaltVM", "Failed to pre-load image bitmap for edit: ${e.message}")
                } finally {
                    _isOcrLoading.value = false
                }
            }
        }
    }

    fun handleImagesSelected(uris: List<Uri>) {
        if (uris.isEmpty()) return
        _mediaTransferError.value = null
        viewModelScope.launch {
            _pendingImageCount.value = (_pendingImageCount.value + uris.size).coerceAtLeast(0)
            try {
                val fallbacks = context.loadTitleFallbacks()
                var firstDisplayName: String? = null
                var previewBitmap: Bitmap? = null
                val added = ArrayList<ImageAttachment>(uris.size)
                val draftDir = File(context.filesDir, "capture_drafts").apply { mkdirs() }

                withContext(Dispatchers.IO) {
                    for (uri in uris) {
                        val displayName = ItemTitleResolver.queryDisplayName(context, uri)
                        if (firstDisplayName == null && !displayName.isNullOrBlank()) {
                            firstDisplayName = displayName
                        }
                        val destFile = File(draftDir, "media_${UUID.randomUUID()}.jpg")
                        com.hanan_bhatti.cobalt.media.MediaTransferUtils.copyUriToFileWithProgress(
                            context = context,
                            uri = uri,
                            destFile = destFile,
                            isVideo = false,
                            onProgress = { _, _, _ -> }
                        )
                        added.add(ImageAttachment(path = destFile.absolutePath, description = ""))
                        if (previewBitmap == null) {
                            previewBitmap = decodeSampledBitmap(destFile.absolutePath)
                        }
                    }
                }

                if (added.isEmpty()) return@launch
                if (firstDisplayName != null) pendingMediaDisplayName = firstDisplayName
                if (previewBitmap != null && _capturedBitmap.value == null) {
                    _capturedBitmap.value = previewBitmap
                }
                pendingMediaBytes = null

                updateActiveCaptureItem { cur ->
                    val combined = cur.resolvedImageAttachments() + added
                    val coverPath = combined.first().path
                    val newTitle = if (cur.title.isBlank() || ItemTitleResolver.isInternalPathOrGeneratedName(cur.title)) {
                        ItemTitleResolver.resolveItemTitle(
                            userTitle = null,
                            displayName = firstDisplayName,
                            type = SavedItemType.IMAGE,
                            fallbacks = fallbacks
                        )
                    } else cur.title
                    cur.copy(
                        type = SavedItemType.IMAGE,
                        content = coverPath,
                        thumbnailPath = coverPath,
                        imageAttachments = combined,
                        title = newTitle
                    ).let { updated -> updated.copy(sizeBytes = updated.calculateSizeBytes()) }
                }
            } catch (cancel: kotlinx.coroutines.CancellationException) {
                throw cancel
            } catch (e: Throwable) {
                Log.e("CobaltVM", "Error in handleImagesSelected: ${e.message}")
                _mediaTransferError.value = com.hanan_bhatti.cobalt.media.MediaTransferUtils.toUserError(e, isVideo = false)
            } finally {
                _pendingImageCount.value = (_pendingImageCount.value - uris.size).coerceAtLeast(0)
            }
        }
    }

    fun handleSharedMultipleImages(uris: List<Uri>, subject: String? = null) {
        val distinctUris = uris.distinct()
        if (distinctUris.isEmpty()) return
        if (distinctUris.size == 1) {
            handleSharedIntent("image/*", null, distinctUris.first(), subject)
            return
        }
        sharedPreparationJob?.cancel()
        _sharedCaptureState.value = SharedCaptureState(preparing = true)
        sharedPreparationJob = viewModelScope.launch {
            try {
                editOriginalId = null; _isEditingItem.value = false
                captureDrafts.clear(); _capturedBitmap.value = null; pendingMediaBytes = null
                _isMetadataExtracting.value = false; _metadataError.value = null
                val fallbacks = context.loadTitleFallbacks()
                var firstDisplayName: String? = null
                var previewBitmap: Bitmap? = null
                val attachments = ArrayList<ImageAttachment>(distinctUris.size)
                var totalBytes = 0L

                withContext(Dispatchers.IO) {
                    val cancellation = kotlin.coroutines.coroutineContext
                    for (uri in distinctUris) {
                        cancellation.ensureActive()
                        val name = ItemTitleResolver.queryDisplayName(context, uri)
                        if (firstDisplayName == null && !name.isNullOrBlank()) firstDisplayName = name
                        val ext = name?.substringAfterLast('.', "")?.lowercase()?.takeIf {
                            it in setOf("jpg", "jpeg", "png", "webp", "gif", "heic")
                        } ?: "jpg"
                        val file = File(context.cacheDir, "shared_media_${UUID.randomUUID()}.$ext")
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            FileOutputStream(file).use { output ->
                                val buffer = ByteArray(com.hanan_bhatti.cobalt.notes.NoteSizePolicy.IO_CHUNK_BYTES)
                                while (true) {
                                    cancellation.ensureActive()
                                    val count = input.read(buffer)
                                    if (count < 0) break
                                    output.write(buffer, 0, count)
                                }
                                output.fd.sync()
                            }
                        } ?: error("Shared image unavailable")
                        totalBytes += file.length()
                        attachments.add(ImageAttachment(path = file.absolutePath, description = ""))
                        if (previewBitmap == null) previewBitmap = decodeSampledBitmap(file.absolutePath)
                    }
                }
                kotlin.coroutines.coroutineContext.ensureActive()
                pendingMediaDisplayName = firstDisplayName
                _capturedBitmap.value = previewBitmap
                val cover = attachments.first().path
                val item = SavedItem(
                    type = SavedItemType.IMAGE,
                    title = ItemTitleResolver.resolveItemTitle(subject, firstDisplayName, SavedItemType.IMAGE, fallbacks = fallbacks),
                    content = cover,
                    thumbnailPath = cover,
                    imageAttachments = attachments,
                    sizeBytes = totalBytes
                )
                _activeCaptureItem.value = item
                captureDrafts[item.type] = item
                queueCaptureDraft(item)
                _sharedCaptureState.value = SharedCaptureState()
            } catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
            catch (_: Exception) {
                _sharedCaptureState.value = SharedCaptureState(error = context.getString(com.hanan_bhatti.cobalt.R.string.capture_shared_content_unavailable))
            }
        }
    }

    fun updateImageAttachmentDescription(index: Int, description: String) {
        updateActiveCaptureItem { cur ->
            if (cur.type != SavedItemType.IMAGE) return@updateActiveCaptureItem cur
            val list = cur.resolvedImageAttachments().toMutableList()
            if (index !in list.indices) return@updateActiveCaptureItem cur
            list[index] = list[index].copy(description = description)
            cur.copy(imageAttachments = list)
        }
    }

    fun setCoverImageAttachment(index: Int) {
        moveImageAttachment(index, 0)
    }

    fun moveImageAttachment(fromIndex: Int, toIndex: Int) {
        if (fromIndex == toIndex) return
        val current = _activeCaptureItem.value ?: return
        if (current.type != SavedItemType.IMAGE) return
        val list = current.resolvedImageAttachments().toMutableList()
        if (fromIndex !in list.indices || toIndex !in list.indices) return
        val moved = list.removeAt(fromIndex)
        list.add(toIndex, moved)
        val coverPath = list.firstOrNull()?.path.orEmpty()
        updateActiveCaptureItem { cur ->
            cur.copy(
                content = coverPath,
                thumbnailPath = coverPath.ifBlank { null },
                imageAttachments = list
            )
        }
        if (coverPath.isNotBlank() && (fromIndex == 0 || toIndex == 0)) {
            loadBitmapForImagePath(coverPath)
        }
    }

    fun removeImageAttachment(index: Int) {
        val current = _activeCaptureItem.value ?: return
        if (current.type != SavedItemType.IMAGE) return
        val list = current.resolvedImageAttachments().toMutableList()
        if (index !in list.indices) return
        list.removeAt(index)
        val nextCover = list.firstOrNull()?.path.orEmpty()
        updateActiveCaptureItem { cur ->
            cur.copy(
                content = nextCover,
                thumbnailPath = nextCover.ifBlank { null },
                imageAttachments = list
            ).let { updated -> updated.copy(sizeBytes = updated.calculateSizeBytes()) }
        }
        if (nextCover.isBlank()) {
            _capturedBitmap.value = null
            pendingMediaBytes = null
        } else {
            loadBitmapForImagePath(nextCover)
        }
    }

    suspend fun applyEditedImageAttachment(index: Int, bitmap: Bitmap): Boolean {
        val current = _activeCaptureItem.value ?: return false
        if (current.type != SavedItemType.IMAGE) return false
        val existingList = current.resolvedImageAttachments()
        if (index !in existingList.indices) return false

        val savedPath = withContext(Dispatchers.IO) {
            runCatching {
                val out = java.io.ByteArrayOutputStream()
                bitmap.compress(Bitmap.CompressFormat.JPEG, 94, out)
                val bytes = out.toByteArray()
                repository.saveToLocalCache("edited_${UUID.randomUUID()}.jpg", bytes)
            }.getOrNull()
        } ?: return false

        pendingMediaBytes = null
        updateActiveCaptureItem { cur ->
            if (cur.type != SavedItemType.IMAGE) return@updateActiveCaptureItem cur
            val list = cur.resolvedImageAttachments().toMutableList()
            if (index !in list.indices) return@updateActiveCaptureItem cur
            list[index] = list[index].copy(path = savedPath)
            val coverPath = list.first().path
            cur.copy(
                content = coverPath,
                thumbnailPath = coverPath.ifBlank { null },
                imageAttachments = list
            ).let { updated -> updated.copy(sizeBytes = updated.calculateSizeBytes()) }
        }
        _capturedBitmap.value = bitmap
        return true
    }

    fun loadBitmapForImagePath(path: String) {
        if (path.isBlank()) {
            _capturedBitmap.value = null
            return
        }
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                if (path.startsWith("/")) decodeSampledBitmap(path)
                else runCatching {
                    val loader = coil3.SingletonImageLoader.get(context)
                    val request = coil3.request.ImageRequest.Builder(context)
                        .data(path)
                        .allowHardware(false)
                        .build()
                    (loader.execute(request) as? coil3.request.SuccessResult)?.image?.toBitmap()
                }.getOrNull()
            }
            if (loaded != null) {
                _capturedBitmap.value = loaded
            }
        }
    }

    fun handleMediaSelected(uri: android.net.Uri, type: SavedItemType) {
        _mediaTransferError.value = null
        viewModelScope.launch {
            if (type == SavedItemType.IMAGE) _pendingImageCount.value += 1
            try {
                val originalDisplayName = ItemTitleResolver.queryDisplayName(context, uri)
                pendingMediaDisplayName = originalDisplayName
                val fallbacks = context.loadTitleFallbacks()

                if (type == SavedItemType.VIDEO) {
                    lastAttemptedVideoUri = uri
                    val draftDir = File(context.filesDir, "capture_drafts").apply { mkdirs() }
                    val cacheFile = File(draftDir, "media_${UUID.randomUUID()}.mp4")
                    _mediaTransferProgress.value = com.hanan_bhatti.cobalt.media.MediaTransferProgress(
                        active = true,
                        label = "Importing video…"
                    )
                    val copiedBytes = withContext(Dispatchers.IO) {
                        com.hanan_bhatti.cobalt.media.MediaTransferUtils.copyUriToFileWithProgress(
                            context = context,
                            uri = uri,
                            destFile = cacheFile,
                            isVideo = true
                        ) { copied, total, speed ->
                            _mediaTransferProgress.value = com.hanan_bhatti.cobalt.media.MediaTransferProgress(
                                active = true,
                                bytesTransferred = copied,
                                totalBytes = total,
                                speedBytesPerSec = speed,
                                label = "Importing video…"
                            )
                        }
                    }

                    // Extract thumbnail frame safely from the local copied file
                    val retriever = MediaMetadataRetriever()
                    val frameBitmap = withContext(Dispatchers.IO) {
                        try {
                            retriever.setDataSource(cacheFile.absolutePath)
                            retriever.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        } catch (e: Exception) {
                            Log.e("CobaltVM", "Could not extract video thumbnail: ${e.message}")
                            null
                        } finally {
                            try { retriever.release() } catch (_: Exception) {}
                        }
                    }
                    _capturedBitmap.value = frameBitmap

                    val thumbPath = if (frameBitmap != null) {
                        withContext(Dispatchers.IO) {
                            try {
                                val thumbFile = File(draftDir, "thumb_${UUID.randomUUID()}.jpg")
                                FileOutputStream(thumbFile).use { fos ->
                                    frameBitmap.compress(Bitmap.CompressFormat.JPEG, 85, fos)
                                    fos.flush()
                                    try { fos.fd.sync() } catch (_: Exception) {}
                                }
                                thumbFile.absolutePath
                            } catch (_: Exception) {
                                cacheFile.absolutePath
                            }
                        }
                    } else {
                        cacheFile.absolutePath
                    }

                    pendingMediaBytes = null
                    updateActiveCaptureItem { cur ->
                        val newTitle = if (cur.title.isBlank() || ItemTitleResolver.isInternalPathOrGeneratedName(cur.title)) {
                            ItemTitleResolver.resolveItemTitle(userTitle = null, displayName = originalDisplayName, type = type, fallbacks = fallbacks)
                        } else cur.title
                        cur.copy(content = cacheFile.absolutePath, thumbnailPath = thumbPath, type = type, title = newTitle, sizeBytes = copiedBytes)
                    }
                    } else {
                        val draftDir = File(context.filesDir, "capture_drafts").apply { mkdirs() }
                        val destFile = File(draftDir, "media_${UUID.randomUUID()}.jpg")
                        withContext(Dispatchers.IO) {
                            com.hanan_bhatti.cobalt.media.MediaTransferUtils.copyUriToFileWithProgress(
                                context = context,
                                uri = uri,
                                destFile = destFile,
                                isVideo = false,
                                onProgress = { _, _, _ -> }
                            )
                        }
                        val bitmap = withContext(Dispatchers.IO) { decodeSampledBitmap(destFile.absolutePath) }
                        _capturedBitmap.value = bitmap
                        pendingMediaBytes = null
                        val localPath = destFile.absolutePath
                        updateActiveCaptureItem { cur ->
                            val newTitle = if (cur.title.isBlank() || ItemTitleResolver.isInternalPathOrGeneratedName(cur.title)) {
                                ItemTitleResolver.resolveItemTitle(userTitle = null, displayName = originalDisplayName, type = type, fallbacks = fallbacks)
                            } else cur.title
                            val existingAttachments = if (type == SavedItemType.IMAGE) cur.resolvedImageAttachments() else emptyList()
                            val nextAttachments = if (type == SavedItemType.IMAGE) {
                                existingAttachments + ImageAttachment(path = localPath, description = "")
                            } else emptyList()
                            val cover = nextAttachments.firstOrNull()?.path ?: localPath
                            cur.copy(
                                content = cover,
                                thumbnailPath = cover,
                                imageAttachments = nextAttachments,
                                type = type,
                                title = newTitle,
                                sizeBytes = if (nextAttachments.size > 1) cur.copy(imageAttachments = nextAttachments, content = cover, thumbnailPath = cover).calculateSizeBytes() else destFile.length()
                            )
                        }
                    }
            } catch (cancel: kotlinx.coroutines.CancellationException) {
                throw cancel
            } catch (e: Throwable) {
                Log.e("CobaltVM", "Error in handleMediaSelected: ${e.message}")
                _mediaTransferError.value = com.hanan_bhatti.cobalt.media.MediaTransferUtils.toUserError(e, isVideo = type == SavedItemType.VIDEO)
            } finally {
                if (type == SavedItemType.VIDEO) {
                    _mediaTransferProgress.value = com.hanan_bhatti.cobalt.media.MediaTransferProgress()
                } else {
                    _pendingImageCount.value = (_pendingImageCount.value - 1).coerceAtLeast(0)
                }
            }
        }
    }

    private val _noteInputBusy = MutableStateFlow(false)
    val noteInputBusy = _noteInputBusy.asStateFlow()
    data class QuickDraftState(
        val ready: Boolean = false, val text: String = "", val busy: Boolean = false, val title: String = "",
        val snapshot: com.hanan_bhatti.cobalt.notes.QuickNoteDraftStore.Snapshot? = null, val error: String? = null, val pending: Boolean = false
    )
    private val _quickDraft = MutableStateFlow(QuickDraftState())
    val quickDraft = _quickDraft.asStateFlow()
    data class MarkdownImportState(val running: Boolean = false, val bytes: Long = 0, val message: String? = null,
        val canSplit: Boolean = false, val partsSaved: Int = 0, val importedItem: SavedItem? = null,
        val visible: Boolean = true, val failed: Boolean = false, val cancelled: Boolean = false,
        val fileName: String? = null, val documentsTotal: Int = 1, val documentsSaved: Int = 0)
    private val _markdownImport = MutableStateFlow(MarkdownImportState(visible = false))
    val markdownImport = _markdownImport.asStateFlow()
    private var markdownImportJob: kotlinx.coroutines.Job? = null
    private var markdownImportSource: Uri? = null
    private var markdownImportSession = UUID.randomUUID().toString()

    fun cancelMarkdownImport() { markdownImportJob?.cancel() }
    fun dismissMarkdownImport() {
        if (!_markdownImport.value.running) _markdownImport.value = _markdownImport.value.copy(visible = false)
    }
    fun retryMarkdownImport() { markdownImportSource?.let(::importMarkdown) }

    fun importMarkdown(uri: Uri) {
        if (markdownImportJob?.isActive == true) return
        markdownImportSource = uri
        markdownImportSession = UUID.randomUUID().toString()
        _markdownImport.value = MarkdownImportState(running = true)
        markdownImportJob = viewModelScope.launch {
            var name: String? = null
            try {
                name = withContext(Dispatchers.IO) {
                    com.hanan_bhatti.cobalt.util.ItemTitleResolver.queryDisplayName(context, uri)?.let {
                        com.hanan_bhatti.cobalt.util.ItemTitleResolver.truncateSafely(com.hanan_bhatti.cobalt.util.ItemTitleResolver.sanitizeDisplayName(it), 160)
                    }
                }
                _markdownImport.value = MarkdownImportState(running = true, fileName = name)
                val saved = withContext(Dispatchers.IO) {
                    com.hanan_bhatti.cobalt.notes.TextFileImporter(context).importFile(uri) { bytes ->
                        _markdownImport.value = MarkdownImportState(running = true, bytes = bytes, fileName = name)
                    }
                }
                _markdownImport.value = MarkdownImportState(bytes = saved.byteLength,
                    canSplit = saved.byteLength > com.hanan_bhatti.cobalt.notes.NoteSizePolicy.SOFT_MAX_BYTES,
                    message = if (saved.byteLength > com.hanan_bhatti.cobalt.notes.NoteSizePolicy.SOFT_MAX_BYTES)
                        context.getString(com.hanan_bhatti.cobalt.R.string.text_import_large_saved)
                        else context.getString(com.hanan_bhatti.cobalt.R.string.text_import_document_saved),
                    importedItem = saved, fileName = name, documentsSaved = 1)
                // Keep the result visible. Navigation occurs only when Open note is tapped.
                com.hanan_bhatti.cobalt.widget.WidgetUpdater.update(context)
            } catch (cancel: kotlinx.coroutines.CancellationException) {
                _markdownImport.value = MarkdownImportState(bytes = _markdownImport.value.bytes,
                    fileName = name, cancelled = true, message = context.getString(com.hanan_bhatti.cobalt.R.string.text_import_source_safe))
                throw cancel
            } catch (error: Exception) {
                val tooLarge = error is com.hanan_bhatti.cobalt.notes.NoteSizeExceededException
                _markdownImport.value = MarkdownImportState(failed = true, canSplit = tooLarge,
                    bytes = _markdownImport.value.bytes, fileName = name,
                    message = if (tooLarge) context.getString(com.hanan_bhatti.cobalt.R.string.text_import_size_limit)
                    else context.getString(com.hanan_bhatti.cobalt.R.string.text_import_read_failed))
            }
        }
    }

    fun importSharedTextFiles(uris: List<Uri>) {
        if (markdownImportJob?.isActive == true) { showToast(context.getString(com.hanan_bhatti.cobalt.R.string.text_import_already_running)); return }
        val documents = uris.distinct()
        if (documents.isEmpty()) return
        if (documents.size == 1) { importMarkdown(documents.single()); return }
        if (documents.size > 100) {
            _markdownImport.value = MarkdownImportState(failed = true,
                message = context.getString(com.hanan_bhatti.cobalt.R.string.text_import_batch_limit))
            return
        }
        markdownImportSource = null
        _markdownImport.value = MarkdownImportState(running = true, documentsTotal = documents.size)
        markdownImportJob = viewModelScope.launch {
            var saved = 0; var failed = 0; var bytesSaved = 0L
            try {
                for ((index, uri) in documents.withIndex()) {
                    try {
                        val item = com.hanan_bhatti.cobalt.notes.TextFileImporter(context).importFile(uri) { bytes ->
                            _markdownImport.value = MarkdownImportState(running = true, bytes = bytesSaved + bytes,
                                documentsTotal = documents.size, documentsSaved = saved,
                                message = context.getString(com.hanan_bhatti.cobalt.R.string.text_import_batch_progress, index + 1, documents.size))
                        }
                        saved++; bytesSaved += item.byteLength
                    } catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
                    catch (_: Exception) { failed++ }
                }
                _markdownImport.value = MarkdownImportState(bytes = bytesSaved, documentsTotal = documents.size,
                    documentsSaved = saved, failed = failed > 0,
                    message = if (failed > 0) {
                        context.getString(com.hanan_bhatti.cobalt.R.string.text_import_batch_partial, saved, documents.size, failed)
                    } else {
                        context.getString(com.hanan_bhatti.cobalt.R.string.text_import_batch_complete, saved, documents.size)
                    })
                com.hanan_bhatti.cobalt.widget.WidgetUpdater.update(context)
            } catch (cancel: kotlinx.coroutines.CancellationException) {
                _markdownImport.value = MarkdownImportState(bytes = bytesSaved, cancelled = true,
                    documentsTotal = documents.size, documentsSaved = saved,
                    message = context.getString(com.hanan_bhatti.cobalt.R.string.text_import_batch_canceled, saved))
                throw cancel
            }
        }
    }

    fun splitMarkdownImport() {
        val uri = markdownImportSource ?: return
        if (markdownImportJob?.isActive == true) return
        val session = markdownImportSession
        _markdownImport.value = MarkdownImportState(running = true)
        markdownImportJob = viewModelScope.launch {
            var partsSaved = 0
            var bytesSaved = 0L
            try {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { raw ->
                        com.hanan_bhatti.cobalt.notes.TextFiles.openUtf8(raw).use { input ->
                        val prepared = com.hanan_bhatti.cobalt.notes.NoteImport.prepare(input, context.getString(com.hanan_bhatti.cobalt.R.string.capture_imported_note_title))
                        prepared.body.use { body ->
                            val parts = com.hanan_bhatti.cobalt.notes.Utf8NoteParts(body)
                            val persistence = com.hanan_bhatti.cobalt.notes.NotePersistence(context)
                            while (true) {
                                kotlin.coroutines.coroutineContext.ensureActive()
                                val part = parts.next() ?: break
                                val index = partsSaved + 1
                                val id = UUID.nameUUIDFromBytes("$session:$index".toByteArray(Charsets.UTF_8)).toString()
                                val saved = part.use { source -> persistence.importMarkdown(prepared.note.copy(id = id,
                                    title = context.getString(com.hanan_bhatti.cobalt.R.string.capture_imported_note_part, prepared.note.title, index)), source) { bytes ->
                                    _markdownImport.value = MarkdownImportState(running = true, bytes = bytesSaved + bytes, partsSaved = partsSaved)
                                } }
                                partsSaved++
                                bytesSaved += saved.byteLength
                            }
                        }
                        }
                    } ?: throw java.io.IOException("Cannot read source document")
                }
                _markdownImport.value = MarkdownImportState(bytes = bytesSaved, partsSaved = partsSaved,
                    message = context.getString(com.hanan_bhatti.cobalt.R.string.text_import_split_saved, partsSaved))
                com.hanan_bhatti.cobalt.widget.WidgetUpdater.update(context)
            } catch (cancel: kotlinx.coroutines.CancellationException) {
                _markdownImport.value = MarkdownImportState(canSplit = true, partsSaved = partsSaved,
                    cancelled = true, message = context.getString(com.hanan_bhatti.cobalt.R.string.text_import_split_canceled, partsSaved))
                throw cancel
            } catch (_: Exception) {
                _markdownImport.value = MarkdownImportState(canSplit = true, partsSaved = partsSaved,
                    failed = true, message = context.getString(com.hanan_bhatti.cobalt.R.string.text_import_split_failed, partsSaved))
            }
        }
    }
    private var quickDraftJob: kotlinx.coroutines.Job? = null
    private var quickTitleJob: kotlinx.coroutines.Job? = null
    private var quickDraftPendingText: String? = null
    private var quickDraftSaving = false
    private var quickDraftRevision = 0L

    fun loadQuickDraft() {
        if (_quickDraft.value.ready && quickDraftPendingText != null && quickDraftJob?.isActive != true) {
            updateQuickDraft(requireNotNull(quickDraftPendingText))
            return
        }
        if (_quickDraft.value.ready || quickDraftJob?.isActive == true) return
        quickDraftJob = viewModelScope.launch {
            try {
                val loaded = withContext(Dispatchers.IO) { com.hanan_bhatti.cobalt.notes.QuickNoteDraftStore(context).load() }
                _quickDraft.value = QuickDraftState(ready = true, text = loaded.text, snapshot = loaded.snapshot, title = loaded.title)
            } catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
            catch (_: Exception) { _quickDraft.value = QuickDraftState(error = context.getString(com.hanan_bhatti.cobalt.R.string.capture_quick_draft_unavailable)) }
        }
    }

    fun updateQuickDraftTitle(title: String) {
        if (!_quickDraft.value.ready || _quickDraft.value.busy || quickDraftSaving) return
        if (title.length > 2048) {
            _quickDraft.update { it.copy(error = context.getString(com.hanan_bhatti.cobalt.R.string.capture_draft_title_limit)) }
            return
        }
        _quickDraft.update { it.copy(title = title, error = null) }
        val previous = quickTitleJob
        previous?.cancel()
        quickTitleJob = viewModelScope.launch {
            try {
                previous?.join()
                withContext(Dispatchers.IO) { com.hanan_bhatti.cobalt.notes.QuickNoteDraftStore(context).writeTitle(title) }
            }
            catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
            catch (_: Exception) { _quickDraft.update { it.copy(error = context.getString(com.hanan_bhatti.cobalt.R.string.capture_draft_title_failed)) } }
        }
    }

    fun updateQuickDraft(text: String) {
        if (!_quickDraft.value.ready || _quickDraft.value.busy || quickDraftSaving) return
        ++quickDraftRevision
        quickDraftPendingText = text
        val large = com.hanan_bhatti.cobalt.notes.NoteEditorWindows.requiresWindow(text)
        _quickDraft.update { it.copy(text = if (large) it.text else text, busy = large, error = null, pending = true) }
        if (quickDraftJob?.isActive == true) return
        quickDraftJob = viewModelScope.launch {
            try {
                while (quickDraftPendingText != null) {
                    val revision = quickDraftRevision
                    val pending = requireNotNull(quickDraftPendingText)
                    val pendingLarge = com.hanan_bhatti.cobalt.notes.NoteEditorWindows.requiresWindow(pending)
                    val snapshot = withContext(Dispatchers.IO) {
                        val drafts = com.hanan_bhatti.cobalt.notes.QuickNoteDraftStore(context)
                        if (pending.isEmpty()) { drafts.clear(); null } else drafts.write(pending)
                    }
                    if (revision != quickDraftRevision) continue
                    quickDraftPendingText = null
                    // Durability never owns newer live input or its selection.
                    _quickDraft.update { it.copy(text = if (pendingLarge) "" else it.text,
                        snapshot = snapshot, pending = false, busy = false) }
                }
            } catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
            catch (_: Exception) {
                _quickDraft.update { it.copy(busy = false, error = context.getString(com.hanan_bhatti.cobalt.R.string.capture_draft_write_failed)) }
            }
        }
    }

    fun discardQuickDraft() {
        if (quickDraftSaving) return
        ++quickDraftRevision
        quickDraftPendingText = null
        val previousJob = quickDraftJob
        val previousTitleJob = quickTitleJob
        previousJob?.cancel()
        previousTitleJob?.cancel()
        quickDraftJob = viewModelScope.launch {
            runCatching { previousJob?.join() }
            runCatching { previousTitleJob?.join() }
            runCatching { withContext(Dispatchers.IO) { com.hanan_bhatti.cobalt.notes.QuickNoteDraftStore(context).discard() } }
            _quickDraft.value = QuickDraftState(ready = true)
        }
    }

    fun saveQuickDraft(folders: List<String>, open: Boolean = false, edit: Boolean = false, onSaved: () -> Unit = {}) {
        if (quickDraftSaving || !_quickDraft.value.ready) return
        quickDraftSaving = true
        val pending = quickDraftPendingText
        val title = _quickDraft.value.title
        val previousJob = quickDraftJob
        val previousTitleJob = quickTitleJob
        previousJob?.cancel()
        previousTitleJob?.cancel()
        _quickDraft.update { it.copy(busy = true, error = null) }
        quickDraftJob = viewModelScope.launch {
            try {
                previousJob?.join()
                previousTitleJob?.join()
                val saved = withContext(Dispatchers.IO) {
                    val drafts = com.hanan_bhatti.cobalt.notes.QuickNoteDraftStore(context)
                    if (pending != null) drafts.write(pending)
                    drafts.writeTitle(title)
                    drafts.promote(folders)
                }
                quickDraftPendingText = null
                _quickDraft.value = QuickDraftState(ready = true)
                onSaved()
                if (edit) startEditItem(saved) else if (open) showDetailItem(saved)
                com.hanan_bhatti.cobalt.widget.WidgetUpdater.update(context)
                showToast(context.getString(com.hanan_bhatti.cobalt.R.string.feedback_note_saved))
            } catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
            catch (_: Exception) {
                _quickDraft.update { it.copy(busy = false, error = context.getString(com.hanan_bhatti.cobalt.R.string.capture_draft_save_failed)) }
            } finally { quickDraftSaving = false }
        }
    }
    data class PendingSection(val hash: String, val start: Long, val end: Long, val replacement: String)
    private val _pendingSections = MutableStateFlow<Map<String, PendingSection>>(emptyMap())
    val pendingSections = _pendingSections.asStateFlow()
    private val generationHistories = mutableMapOf<String, com.hanan_bhatti.cobalt.notes.NoteGenerationHistory>()
    fun noteGenerationHistory(id: String) = generationHistories.getOrPut(id) { com.hanan_bhatti.cobalt.notes.NoteGenerationHistory.forNote(id) }

    fun journalSectionOnBackground(id: String, hash: String, start: Long, end: Long, replacement: String) {
        viewModelScope.launch {
            try { com.hanan_bhatti.cobalt.notes.SectionDraftStore(context).save(id, hash, start, end, replacement) }
            catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
            catch (_: Exception) { showToast(context.getString(com.hanan_bhatti.cobalt.R.string.feedback_edit_journal_failed)) }
        }
    }
    private val windowHistories = object : LinkedHashMap<String, com.hanan_bhatti.cobalt.notes.WindowEditHistory>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, com.hanan_bhatti.cobalt.notes.WindowEditHistory>?) = size > 8
    }
    fun noteWindowHistory(id: String, hash: String?, start: Long): com.hanan_bhatti.cobalt.notes.WindowEditHistory =
        windowHistories.getOrPut("$id:$hash:$start") { com.hanan_bhatti.cobalt.notes.WindowEditHistory() }
    fun retainNoteSection(id: String, section: PendingSection) {
        _pendingSections.update { it + (id to section) }
    }
    fun clearNoteSection(id: String, expected: PendingSection? = null) {
        _pendingSections.update { if (expected == null || it[id] === expected) it - id else it }
    }
    private var noteTextJob: kotlinx.coroutines.Job? = null
    private var noteTextRevision = 0L
    private var saveAfterNoteInput = false
    private var pendingInlinePromotionSource: Pair<String, String>? = null

    fun prepareNoteWindow(
        id: String, start: Int, end: Int, replacement: String,
        caretStart: Int? = null, caretEnd: Int? = caretStart,
        autoFocusKeyboard: Boolean = false
    ) {
        val source = _activeCaptureItem.value?.takeIf { it.id == id } ?: return
        val baseContent = if (source.bodyLoaded) {
            source.content.also { pendingInlinePromotionSource = id to it }
        } else {
            pendingInlinePromotionSource?.takeIf { it.first == id }?.second ?: source.content
        }
        val safeStart = start.coerceIn(0, baseContent.length)
        val safeEnd = end.coerceIn(safeStart, baseContent.length)
        val revision = ++noteTextRevision
        noteTextJob?.cancel()
        val seamlessInlinePromotion = com.hanan_bhatti.cobalt.notes.NotePersistence.isNote(source) && autoFocusKeyboard
        if (!seamlessInlinePromotion) _noteInputBusy.value = true
        if (com.hanan_bhatti.cobalt.notes.NotePersistence.isNote(source)) captureStagingId = id
        noteTextJob = viewModelScope.launch {
            var applied = false
            try {
                val plan = withContext(Dispatchers.Default) {
                    val cancellation = kotlin.coroutines.coroutineContext
                    com.hanan_bhatti.cobalt.notes.NoteTextReplacement(baseContent, safeStart, safeEnd, replacement) { cancellation.ensureActive() }
                }
                if (!com.hanan_bhatti.cobalt.notes.NoteSizePolicy.acceptsEdit(plan.byteLength, source.byteLength)) {
                    throw EditorEditFailure(com.hanan_bhatti.cobalt.R.string.capture_note_paste_limit)
                }
                if (com.hanan_bhatti.cobalt.notes.NotePersistence.isNote(source)) {
                    captureDraftWrites.awaitInFlight(id)
                    val current = _activeCaptureItem.value?.takeIf { it.id == id } ?: source
                    plan.openStream().use { input ->
                        fileEditor.stageContinuous(
                            current, input,
                            caretStart ?: (safeStart + replacement.length),
                            caretEnd ?: (safeStart + replacement.length),
                            autoFocusKeyboard = autoFocusKeyboard
                        )
                    }
                    if (revision == noteTextRevision && _activeCaptureItem.value?.id == id) {
                        pendingInlinePromotionSource = null
                        saveAfterNoteInput = false
                        _activeCaptureItem.value = _activeCaptureItem.value?.copy(content = "", bodyLoaded = false)
                        _activeCaptureItem.value?.let { queueCaptureDraft(it, fileBacked = true) }
                    }
                } else {
                    val text = withContext(Dispatchers.Default) { baseContent.replaceRange(safeStart, safeEnd, replacement) }
                    if (revision == noteTextRevision && _activeCaptureItem.value?.id == id) {
                        pendingInlinePromotionSource = null
                        updateActiveCaptureItem { it.copy(content = text, bodyLoaded = true) }
                        applied = true
                    }
                }
            } catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
            catch (error: Exception) { showToast(error.editorEditMessage(context, com.hanan_bhatti.cobalt.R.string.feedback_paste_failed)) }
            finally {
                if (revision == noteTextRevision) {
                    captureStagingId = null
                    pendingInlinePromotionSource = null
                    _noteInputBusy.value = false
                    val save = saveAfterNoteInput && applied
                    saveAfterNoteInput = false
                    if (save) saveActiveItem()
                }
            }
        }
    }

    fun updateActiveCaptureItem(updater: (SavedItem) -> SavedItem) {
        if (_isSaving.value) return
        val oldItem = _activeCaptureItem.value
        var newItem = oldItem?.let(updater)
        if (oldItem != null && newItem != null && oldItem.title != newItem.title) userNamedCaptureIds.add(oldItem.id)
        if (newItem?.type == SavedItemType.LINK &&
            (newItem.content.length > com.hanan_bhatti.cobalt.notes.NoteSizePolicy.URL_CHARACTERS || newItem.content.indexOf('\n') >= 0)) {
            newItem = newItem.copy(type = SavedItemType.TEXT, bodyLoaded = true)
            showToast(context.getString(com.hanan_bhatti.cobalt.R.string.feedback_paste_opened_note))
        }
        _activeCaptureItem.value = newItem
        if (oldItem != null) {
            captureDrafts[oldItem.type] = oldItem
        }
        if (newItem != null) {
            captureDrafts[newItem.type] = newItem
            queueCaptureDraft(newItem)
        }

        if (oldItem != null && newItem != null && newItem.type == SavedItemType.LINK) {
            if (oldItem.content != newItem.content && newItem.content.isNotBlank()) {
                fetchLinkPreviewForActiveItem(newItem.content)
            }
        }
    }

    fun switchActiveCaptureType(type: SavedItemType) {
        if (_isEditingItem.value || editOriginalId != null || fileEditorState.value.id != null || _noteInputBusy.value) return
        val currentItem = _activeCaptureItem.value ?: return
        if (currentItem.type == type) return

        captureDrafts[currentItem.type] = currentItem
        val next = captureDrafts[type]?.copy(type = type) ?: createCaptureDraft(type)
        _activeCaptureItem.value = next
        if (!com.hanan_bhatti.cobalt.notes.CaptureDraftStore.isEffectivelyEmpty(next)) {
            queueCaptureDraft(next)
        }
    }

    private fun createCaptureDraft(type: SavedItemType): SavedItem {
        return SavedItem(
            type = type,
            title = "",
            content = "",
            folders = emptyList()
        )
    }

    fun saveLocalTextItem(title: String, content: String, type: SavedItemType, selectedFolders: List<String>, onSaved: () -> Unit = {}) {
        if (_isSaving.value) return
        _isSaving.value = true
        viewModelScope.launch {
            try {
                var customLinkSaveMessage: String? = null
                val normalizedContent = if (type == SavedItemType.LINK && content.isNotBlank()) {
                    val evaluation = com.hanan_bhatti.cobalt.links.LinkRulesConfig.evaluate(content, allItems.value)
                    if (evaluation.type == com.hanan_bhatti.cobalt.links.LinkRulesConfig.LinkHierarchyType.CHILD_EXISTS ||
                        evaluation.type == com.hanan_bhatti.cobalt.links.LinkRulesConfig.LinkHierarchyType.PARENT_EXISTS) {
                        customLinkSaveMessage = context.getString(com.hanan_bhatti.cobalt.links.LinkFeedbackMessages.resolveSaveMessage(evaluation))
                    }
                    evaluation.cleanedUrl.cleanUrl
                } else content

                if (type == SavedItemType.LINK) {
                    val evaluation = com.hanan_bhatti.cobalt.links.LinkRulesConfig.evaluate(normalizedContent, allItems.value)
                    val existing = repository.findExistingLink(normalizedContent)
                        ?: evaluation.relatedItem?.takeIf { evaluation.type == com.hanan_bhatti.cobalt.links.LinkRulesConfig.LinkHierarchyType.EXACT_MATCH }
                    if (existing != null) {
                        if (!existing.isDeleted) {
                            val message = context.getString(com.hanan_bhatti.cobalt.links.LinkFeedbackMessages.resolveSaveMessage(evaluation, isTrashRecovery = false))
                            showToast(message)
                            onSaved()
                            return@launch
                        } else {
                            try {
                                repository.restoreDeletedItem(existing.id)
                                val updated = existing.copy(
                                    content = normalizedContent,
                                    folders = if (selectedFolders.isNotEmpty()) (existing.folders + selectedFolders).distinct() else existing.folders,
                                    updatedAt = System.currentTimeMillis()
                                )
                                repository.saveItem(updated)
                                val message = context.getString(com.hanan_bhatti.cobalt.links.LinkFeedbackMessages.resolveSaveMessage(evaluation, isTrashRecovery = true))
                                showToast(message)
                                onSaved()
                                return@launch
                            } catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
                            catch (_: IllegalStateException) {}
                        }
                    }
                }
                val newItem = SavedItem(
                    title = title,
                    content = normalizedContent,
                    type = type,
                    folders = selectedFolders,
                    timestamp = System.currentTimeMillis()
                )
                repository.saveItem(newItem, null)
                onSaved()
                showToast(customLinkSaveMessage ?: context.getString(com.hanan_bhatti.cobalt.R.string.feedback_item_saved))

            } catch (cancel: kotlinx.coroutines.CancellationException) {
                throw cancel
            } catch (_: Exception) {
                showToast(context.getString(com.hanan_bhatti.cobalt.R.string.feedback_draft_safe))
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun saveOcrNote(title: String, folders: List<String>, onSaved: () -> Unit = {}) {
        if (_isSaving.value) return
        val current = _activeCaptureItem.value ?: return
        val content = current.extractedText.orEmpty()
        _isSaving.value = true
        viewModelScope.launch {
            _saveProgress.value = 0f
            try {
                val noteItem = SavedItem(
                    id = current.id,
                    title = title.ifBlank { context.getString(com.hanan_bhatti.cobalt.R.string.capture_title_extracted_note) },
                    content = content,
                    type = SavedItemType.TEXT,
                    folders = folders,
                    bodyLoaded = true
                )
                val persisted = repository.saveItem(noteItem, null) { progress -> _saveProgress.value = progress }
                if (com.hanan_bhatti.cobalt.notes.CaptureDraftStore.supports(noteItem.type)) {
                    captureDraftStore.clear(noteItem.id)
                }
                _saveProgress.value = 1.0f
                _lastCaptureSavedId.value = persisted.id
                cancelCapture(preserveDraft = false, discardPersistedDraft = false)
                editOriginalId = null
                checkProactiveSurvey()
                onSaved()
            } catch (cancel: kotlinx.coroutines.CancellationException) {
                throw cancel
            } catch (_: Exception) {
                showToast(context.getString(com.hanan_bhatti.cobalt.R.string.feedback_draft_safe_retry_open))
            } finally {
                _isSaving.value = false
                _saveProgress.value = null
            }
        }
    }

    fun saveActiveItem(onSaved: (() -> Unit)? = null) {
        if (_isSaving.value) return
        if (_noteInputBusy.value) { saveAfterNoteInput = true; return }

        val item = _activeCaptureItem.value ?: return
        if (fileEditorState.value.id == item.id && fileEditorState.value.busy) return
        _isSaving.value = true
        viewModelScope.launch {
            _saveProgress.value = 0f
            try {
                captureDraftWrites.publish(item.id) {
                    var finalItem = item
                    val fallbacks = context.loadTitleFallbacks()
                    val isAudioMemo = finalItem.type == SavedItemType.AUDIO && (!finalItem.thumbnailPath.isNullOrBlank() || pendingMediaBytes != null)
                    val resolvedTitle = ItemTitleResolver.resolveItemTitle(
                        userTitle = finalItem.title,
                        displayName = pendingMediaDisplayName,
                        type = finalItem.type,
                        isVoiceMemo = isAudioMemo,
                        timestamp = finalItem.timestamp,
                        fallbacks = fallbacks
                    )
                    val safeTitle = if (finalItem.title.isBlank() && (finalItem.type == SavedItemType.TEXT || finalItem.type == SavedItemType.CODE)) {
                        val firstReadableLine = finalItem.content.lineSequence()
                            .map { line ->
                                com.hanan_bhatti.cobalt.notes.CobaltMentionParser
                                    .toReadablePlainText(line.trim().removePrefix("#").trim())
                                    .trim()
                            }
                            .firstOrNull { it.isNotBlank() }
                        if (!firstReadableLine.isNullOrBlank() && !ItemTitleResolver.isInternalPathOrGeneratedName(firstReadableLine)) {
                            ItemTitleResolver.truncateSafely(firstReadableLine, ItemTitleResolver.MAX_TITLE_LENGTH)
                        } else {
                            resolvedTitle
                        }
                    } else {
                        resolvedTitle
                    }
                    finalItem = finalItem.copy(title = safeTitle)
                    var customLinkSaveMessage: String? = null
                    val isEdit = allItems.value.any { it.id == finalItem.id } || editOriginalId != null

                    if (finalItem.type == SavedItemType.LINK && finalItem.content.isNotBlank()) {
                        val evaluation = com.hanan_bhatti.cobalt.links.LinkRulesConfig.evaluate(finalItem.content, allItems.value, finalItem.id)
                        finalItem = finalItem.copy(content = evaluation.cleanedUrl.cleanUrl)
                        if (!isEdit) {
                            if (evaluation.type == com.hanan_bhatti.cobalt.links.LinkRulesConfig.LinkHierarchyType.CHILD_EXISTS ||
                                evaluation.type == com.hanan_bhatti.cobalt.links.LinkRulesConfig.LinkHierarchyType.PARENT_EXISTS) {
                                customLinkSaveMessage = context.getString(com.hanan_bhatti.cobalt.links.LinkFeedbackMessages.resolveSaveMessage(evaluation))
                            }
                            val existing = repository.findExistingLink(finalItem.content)
                                ?: evaluation.relatedItem?.takeIf { evaluation.type == com.hanan_bhatti.cobalt.links.LinkRulesConfig.LinkHierarchyType.EXACT_MATCH }
                            if (existing != null) {
                                if (!existing.isDeleted && existing.id != finalItem.id) {
                                    val message = context.getString(com.hanan_bhatti.cobalt.links.LinkFeedbackMessages.resolveSaveMessage(evaluation, isTrashRecovery = false))
                                    showToast(message)
                                    _activeDetailItem.value = existing
                                    captureDraftStore.clear(item.id)
                                    cancelCapture(preserveDraft = false, discardPersistedDraft = false)
                                    onSaved?.invoke()
                                    return@publish
                                } else if (existing.isDeleted) {
                                    try {
                                        repository.restoreDeletedItem(existing.id)
                                        val updatedFolders = if (finalItem.folders.isNotEmpty()) (existing.folders + finalItem.folders).distinct() else existing.folders
                                        val restored = existing.copy(
                                            folders = updatedFolders,
                                            title = finalItem.title.takeIf { title ->
                                                title.isNotBlank() && title !in setOf(
                                                    context.getString(com.hanan_bhatti.cobalt.R.string.capture_shared_link_title),
                                                    fallbacks.untitledLink,
                                                    "Shared Link", "Untitled Link" // Titles from older capture drafts.
                                                )
                                            } ?: existing.title,
                                            updatedAt = System.currentTimeMillis()
                                        )
                                        val saved = repository.saveItem(restored)
                                        _activeDetailItem.value = saved
                                        captureDraftStore.clear(item.id)
                                        cancelCapture(preserveDraft = false, discardPersistedDraft = false)
                                        val message = context.getString(com.hanan_bhatti.cobalt.links.LinkFeedbackMessages.resolveSaveMessage(evaluation, isTrashRecovery = true))
                                        showToast(message)
                                        onSaved?.invoke()
                                        return@publish
                                    } catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
                                    catch (_: IllegalStateException) { /* Purged or expired undo, proceed with save */ }
                                }
                            }
                        }
                    }

                    val preparedDraft = if (fileEditorState.value.id != finalItem.id && com.hanan_bhatti.cobalt.notes.NotePersistence.isNote(finalItem))
                        captureDraftStore.preparedBody(finalItem) else null
                    val persisted = if (fileEditorState.value.id == finalItem.id) {
                        val saved = fileEditor.save(finalItem)

                        saved
                    } else if (preparedDraft != null) {
                        com.hanan_bhatti.cobalt.notes.NotePersistence(context).commitPrepared(finalItem.copy(content = "", bodyLoaded = false), preparedDraft)
                    } else if (finalItem.type == SavedItemType.MEDIA && (editOriginalId == null || editOriginalId != finalItem.id)) {
                        repository.saveNewMediaItem(finalItem)
                    } else if (finalItem.type == SavedItemType.MEDIA) {
                        repository.saveEditedMediaItem(finalItem)
                    } else repository.saveItem(finalItem, pendingMediaBytes) { progress -> _saveProgress.value = progress }

                    if (editOriginalId != null && editOriginalId != finalItem.id) {
                        val oldItem = allItems.value.find { it.id == editOriginalId }
                        if (oldItem != null) {
                            repository.deleteItem(oldItem)
                        }
                    }

                    if (_activeDetailItem.value?.id == finalItem.id || _activeDetailItem.value?.id == editOriginalId) {
                        _activeDetailItem.value = persisted
                    }

                    _saveProgress.value = 1.0f
                    captureDraftStore.clear(item.id)
                    _lastCaptureSavedId.value = persisted.id
                    cancelCapture(preserveDraft = false, discardPersistedDraft = false)
                    editOriginalId = null
                    showToast(if (isEdit) context.getString(com.hanan_bhatti.cobalt.R.string.feedback_item_updated) else (customLinkSaveMessage ?: context.getString(com.hanan_bhatti.cobalt.R.string.feedback_item_saved)))
                    if (!isEdit) checkProactiveSurvey()
                    onSaved?.invoke()
                }
            } catch (cancel: kotlinx.coroutines.CancellationException) {
                throw cancel
            } catch (e: Exception) {
                _activeCaptureItem.value?.let { queueCaptureDraft(it) }
                showToast(context.getString(com.hanan_bhatti.cobalt.R.string.feedback_draft_safe_retry_open))
            } finally {
                _isSaving.value = false
                _saveProgress.value = null
                pendingMediaDisplayName = null
            }
        }
    }

    fun deleteSavedItem(item: SavedItem) {
        val generation = undoNavigationGeneration
        viewModelScope.launch {
            try {
                if (repository.deleteItem(item) && generation == undoNavigationGeneration) triggerUndoToast(item)
            } catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
            catch (e: Exception) {
                Log.e("CobaltVM", "deleteSavedItem failed for ${item.id}", e)
                showToast(context.getString(com.hanan_bhatti.cobalt.R.string.feedback_trash_failed))
            }
        }
    }

    fun restoreDeletedItem(item: SavedItem) {
        clearUndoToast()
        viewModelScope.launch {
            try { repository.restoreDeletedItem(item.id) }
            catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
            catch (_: Exception) { showToast(context.getString(com.hanan_bhatti.cobalt.R.string.feedback_undo_unavailable)) }
        }
    }

    fun archiveItem(item: SavedItem) {
        viewModelScope.launch {
            val updatedFolders = item.folders.filter { it != "Archive" }
            repository.saveItem(item.copy(isArchived = true, folders = updatedFolders))
            showToast(context.getString(com.hanan_bhatti.cobalt.R.string.feedback_item_archived))
        }
    }

    fun unarchiveItem(item: SavedItem) {
        viewModelScope.launch {
            val updatedFolders = item.folders.filter { it != "Archive" }
            repository.saveItem(item.copy(isArchived = false, folders = updatedFolders))
            showToast(context.getString(com.hanan_bhatti.cobalt.R.string.feedback_item_unarchived))
        }
    }

    fun togglePinItem(item: SavedItem) {
        viewModelScope.launch {
            val nextPinned = !item.isPinned
            repository.setItemPinned(item.id, nextPinned)
            showToast(
                context.getString(
                    if (nextPinned) com.hanan_bhatti.cobalt.R.string.feedback_item_pinned
                    else com.hanan_bhatti.cobalt.R.string.feedback_item_unpinned
                )
            )
        }
    }

    fun setSelectedItemsPinned(pinned: Boolean) {
        val ids = _selectedItemIds.value.toList()
        if (ids.isEmpty()) return
        clearSelection()
        viewModelScope.launch {
            ids.forEach { id -> repository.setItemPinned(id, pinned) }
            showToast(
                context.getString(
                    if (pinned) com.hanan_bhatti.cobalt.R.string.feedback_item_pinned
                    else com.hanan_bhatti.cobalt.R.string.feedback_item_unpinned
                )
            )
        }
    }

    fun isItemCurrentlyLocked(item: SavedItem): Boolean {
        val cats = settingsRepository.lockedCategories.value.mapNotNull { runCatching { SavedItemType.valueOf(it) }.getOrNull() }.toSet()
        return com.hanan_bhatti.cobalt.security.SessionLockManager.isItemProtected(
            item, settingsRepository.lockedFolders.value, cats
        ) && com.hanan_bhatti.cobalt.security.SessionLockManager.currentDek() == null
    }

    fun setupPrimaryPin(pin: String, onDone: () -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            if (com.hanan_bhatti.cobalt.security.SessionLockManager.state.value.isDecoyMode) {
                withContext(Dispatchers.Main) { showToast("Unlock with your primary Cobalt PIN first") }
                return@launch
            }
            val store = com.hanan_bhatti.cobalt.security.PinSlotStore(context)
            val existingDek = com.hanan_bhatti.cobalt.security.SessionLockManager.currentDek()
            if (store.isPrimaryPinSet && existingDek == null) {
                withContext(Dispatchers.Main) { showToast("Unlock your Cobalt PIN first before changing it") }
                return@launch
            }
            val dek = try {
                store.setupPrimaryPin(pin.toCharArray(), existingDek)
            } finally {
                com.hanan_bhatti.cobalt.security.VaultCrypto.zeroize(existingDek)
            }
            com.hanan_bhatti.cobalt.security.SessionLockManager.unlockPrimary(dek)
            com.hanan_bhatti.cobalt.security.SessionLockManager.refreshConfig(context)
            val cats = settingsRepository.lockedCategories.value.mapNotNull { runCatching { SavedItemType.valueOf(it) }.getOrNull() }.toSet()
            repository.reencryptProtectedItems(dek, settingsRepository.lockedFolders.value, cats, settingsRepository.encryptLargeVideos.value)
            com.hanan_bhatti.cobalt.security.VaultCrypto.zeroize(dek)
            WidgetUpdater.update(context)
            withContext(Dispatchers.Main) { onDone() }
        }
    }

    fun setupDecoyPin(pin: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val ok = com.hanan_bhatti.cobalt.security.PinSlotStore(context).setupDecoyPin(pin.toCharArray())
            com.hanan_bhatti.cobalt.security.SessionLockManager.refreshConfig(context)
            withContext(Dispatchers.Main) { onResult(ok) }
        }
    }

    fun removeDecoyPin() {
        com.hanan_bhatti.cobalt.security.PinSlotStore(context).removeDecoyPin()
        com.hanan_bhatti.cobalt.security.SessionLockManager.refreshConfig(context)
    }

    fun removeAllPins(onDone: () -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            if (com.hanan_bhatti.cobalt.security.SessionLockManager.state.value.isDecoyMode) {
                withContext(Dispatchers.Main) { showToast("Unlock with your primary Cobalt PIN first") }
                return@launch
            }
            val store = com.hanan_bhatti.cobalt.security.PinSlotStore(context)
            val dek = com.hanan_bhatti.cobalt.security.SessionLockManager.currentDek()
            if (store.isPrimaryPinSet && dek == null) {
                withContext(Dispatchers.Main) { showToast("Unlock your Cobalt PIN first before removing it") }
                return@launch
            }
            val failedCount = if (dek != null) {
                try {
                    repository.decryptAllForPinRemoval(dek)
                } finally {
                    com.hanan_bhatti.cobalt.security.VaultCrypto.zeroize(dek)
                }
            } else {
                0
            }
            if (failedCount > 0) {
                withContext(Dispatchers.Main) {
                    showToast("Kept Cobalt PIN: $failedCount encrypted item(s) could not be decrypted")
                }
                return@launch
            }
            store.removeAllPins()
            settingsRepository.setFullAppLockEnabled(false)
            com.hanan_bhatti.cobalt.security.SessionLockManager.lockSession()
            com.hanan_bhatti.cobalt.security.SessionLockManager.refreshConfig(context)
            WidgetUpdater.update(context)
            withContext(Dispatchers.Main) { onDone() }
        }
    }

    fun verifyVaultPin(pin: String, onResult: (com.hanan_bhatti.cobalt.security.VaultUnlockResult) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = com.hanan_bhatti.cobalt.security.PinSlotStore(context).verifyPin(pin.toCharArray())
            when (result) {
                is com.hanan_bhatti.cobalt.security.VaultUnlockResult.Primary -> {
                    com.hanan_bhatti.cobalt.security.SessionLockManager.unlockPrimary(result.dek)
                    val dirs = settingsRepository.lockedFolders.value
                    val cats = settingsRepository.lockedCategories.value.mapNotNull { runCatching { SavedItemType.valueOf(it) }.getOrNull() }.toSet()
                    repository.decryptUnprotectedItems(result.dek, dirs, cats)
                    com.hanan_bhatti.cobalt.security.VaultCrypto.zeroize(result.dek)
                }
                is com.hanan_bhatti.cobalt.security.VaultUnlockResult.Decoy -> {
                    com.hanan_bhatti.cobalt.security.SessionLockManager.unlockDecoy(result.decoyDek)
                    com.hanan_bhatti.cobalt.security.VaultCrypto.zeroize(result.decoyDek)
                }
                else -> {}
            }
            withContext(Dispatchers.Main) { onResult(result) }
        }
    }

    fun currentLockoutState(): Pair<Long, Long> =
        com.hanan_bhatti.cobalt.security.PinSlotStore(context).currentLockoutState()

    fun unlockWithBiometricKeystore(onResult: (Boolean) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val store = com.hanan_bhatti.cobalt.security.PinSlotStore(context)
            if (store.remainingLockoutMillis() > 0L) {
                withContext(Dispatchers.Main) { onResult(false) }
                return@launch
            }
            val dek = store.unwrapPrimaryWithKeystore()
            val ok = dek != null
            if (dek != null) {
                store.clearFailuresOnBiometricSuccess()
                com.hanan_bhatti.cobalt.security.SessionLockManager.unlockPrimary(dek)
                val dirs = settingsRepository.lockedFolders.value
                val cats = settingsRepository.lockedCategories.value.mapNotNull { runCatching { SavedItemType.valueOf(it) }.getOrNull() }.toSet()
                repository.decryptUnprotectedItems(dek, dirs, cats)
                com.hanan_bhatti.cobalt.security.VaultCrypto.zeroize(dek)
            }
            withContext(Dispatchers.Main) { onResult(ok) }
        }
    }

    fun lockVaultNow() {
        com.hanan_bhatti.cobalt.security.SessionLockManager.lockSession()
    }

    fun setHiddenRevealed(revealed: Boolean) {
        com.hanan_bhatti.cobalt.security.SessionLockManager.setHiddenRevealed(revealed)
    }

    fun requiresVaultUnlockToLock(): Boolean =
        com.hanan_bhatti.cobalt.security.SessionLockManager.state.value.isPinConfigured &&
            com.hanan_bhatti.cobalt.security.SessionLockManager.currentDek() == null

    fun toggleLockItem(item: SavedItem) {
        if (!com.hanan_bhatti.cobalt.security.SessionLockManager.state.value.isPinConfigured) {
            showToast(context.getString(com.hanan_bhatti.cobalt.R.string.security_set_pin_first))
            return
        }
        val dek = com.hanan_bhatti.cobalt.security.SessionLockManager.currentDek()
        if (dek == null) {
            showToast("Unlock your Cobalt PIN first")
            return
        }
        viewModelScope.launch {
            val nextLocked = !item.isLocked
            val ok = repository.setItemLocked(item, nextLocked, dek, settingsRepository.encryptLargeVideos.value)
            com.hanan_bhatti.cobalt.security.VaultCrypto.zeroize(dek)
            WidgetUpdater.update(context)
            showToast(
                if (!ok) {
                    "Could not decrypt item. Check your Cobalt PIN."
                } else {
                    context.getString(
                        if (nextLocked) com.hanan_bhatti.cobalt.R.string.security_item_locked
                        else com.hanan_bhatti.cobalt.R.string.security_item_unlocked
                    )
                }
            )
        }
    }

    fun setItemsLockedByIds(ids: List<String>, locked: Boolean) {
        if (ids.isEmpty()) return
        if (!com.hanan_bhatti.cobalt.security.SessionLockManager.state.value.isPinConfigured) {
            showToast(context.getString(com.hanan_bhatti.cobalt.R.string.security_set_pin_first))
            return
        }
        val dek = com.hanan_bhatti.cobalt.security.SessionLockManager.currentDek()
        if (dek == null) {
            showToast("Unlock your Cobalt PIN first")
            return
        }
        clearSelection()
        viewModelScope.launch {
            var anyFailed = false
            ids.forEach { id ->
                val target = repository.getItemForOpen(id)
                if (target != null) {
                    val ok = repository.setItemLocked(target, locked, dek, settingsRepository.encryptLargeVideos.value)
                    if (!ok) anyFailed = true
                }
            }
            com.hanan_bhatti.cobalt.security.VaultCrypto.zeroize(dek)
            WidgetUpdater.update(context)
            showToast(
                if (anyFailed) {
                    "Some items could not be decrypted."
                } else {
                    context.getString(
                        if (locked) com.hanan_bhatti.cobalt.R.string.security_item_locked
                        else com.hanan_bhatti.cobalt.R.string.security_item_unlocked
                    )
                }
            )
        }
    }

    fun setFolderItemsHidden(folder: String, hidden: Boolean) {
        viewModelScope.launch {
            repository.setFolderItemsHidden(folder, hidden)
            WidgetUpdater.update(context)
            showToast(
                if (hidden) "All items in $folder hidden"
                else "All items in $folder unhidden"
            )
        }
    }

    fun setCategoryItemsHidden(category: SavedItemType, hidden: Boolean) {
        viewModelScope.launch {
            repository.setCategoryItemsHidden(category, hidden)
            WidgetUpdater.update(context)
            showToast(
                if (hidden) "All ${category.displayName} hidden"
                else "All ${category.displayName} unhidden"
            )
        }
    }

    fun setSelectedItemsLocked(locked: Boolean) {
        setItemsLockedByIds(_selectedItemIds.value.toList(), locked)
    }

    fun toggleHideItem(item: SavedItem) {
        viewModelScope.launch {
            val nextHidden = !item.isHidden
            repository.setItemHidden(item.id, nextHidden)
            WidgetUpdater.update(context)
            showToast(
                context.getString(
                    if (nextHidden) com.hanan_bhatti.cobalt.R.string.security_item_hidden
                    else com.hanan_bhatti.cobalt.R.string.security_item_unhidden
                )
            )
        }
    }

    fun setSelectedItemsHidden(hidden: Boolean) {
        val ids = _selectedItemIds.value.toList()
        if (ids.isEmpty()) return
        clearSelection()
        viewModelScope.launch {
            ids.forEach { id -> repository.setItemHidden(id, hidden) }
            WidgetUpdater.update(context)
            showToast(
                context.getString(
                    if (hidden) com.hanan_bhatti.cobalt.R.string.security_item_hidden
                    else com.hanan_bhatti.cobalt.R.string.security_item_unhidden
                )
            )
        }
    }

    fun createFolder(name: String, colorHex: String? = null, iconName: String? = null, isPinned: Boolean = false) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.addCustomFolder(name.trim(), colorHex, iconName, isPinned)
        }
    }

    fun deleteFolder(name: String) {
        viewModelScope.launch {
            repository.deleteCustomFolder(name)
        }
    }

    fun updateFolder(folder: com.hanan_bhatti.cobalt.data.local.CustomFolderEntity) {
        viewModelScope.launch {
            repository.updateCustomFolder(folder)
        }
    }

    fun renameFolder(oldName: String, newName: String) {
        if (newName.isBlank() || oldName == newName) return
        viewModelScope.launch {
            repository.renameCustomFolder(oldName, newName.trim())
            showToast(context.getString(com.hanan_bhatti.cobalt.R.string.feedback_folder_renamed, newName.trim()))
        }
    }

    fun toggleFolderAssignment(item: SavedItem, folderName: String) {
        viewModelScope.launch {
            val updatedFolders = if (item.folders.contains(folderName)) {
                item.folders.filter { it != folderName }
            } else {
                item.folders + folderName
            }
            repository.saveItem(item.copy(folders = updatedFolders))
        }
    }

    fun updateSavedItem(item: SavedItem) {
        viewModelScope.launch {
            try {
                val saved = repository.saveItem(item, null)
                if (_activeDetailItem.value?.id == item.id) _activeDetailItem.value = saved
            } catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
            catch (_: Exception) { showToast(context.getString(com.hanan_bhatti.cobalt.R.string.feedback_body_save_failed)) }
        }
    }

    fun createAndAssignFolder(item: SavedItem, folderName: String) {
        val trimmed = folderName.trim()
        if (trimmed.isBlank()) return
        viewModelScope.launch {
            if (!customFolders.value.contains(trimmed)) {
                repository.addCustomFolder(trimmed)
            }
            val updatedFolders = if (item.folders.contains(trimmed)) item.folders else item.folders + trimmed
            repository.saveItem(item.copy(folders = updatedFolders))
        }
    }

    // ----------------------------------------------------
    // PRIVATE STORAGE HELPERS
    // ----------------------------------------------------

    private fun readUriBytes(uri: Uri): ByteArray? = try {
        context.contentResolver.openInputStream(uri)?.readBytes()
    } catch (e: Exception) {
        Log.e("CobaltVM", "Failed to read URI bytes: ${e.message}"); null
    }

    private val synonymGroups = listOf(
        setOf("image", "photo", "pic", "picture", "screenshot", "camera", "jpg", "png", "jpeg", "gallery"),
        setOf("link", "web", "url", "website", "http", "www", "href", "bookmark", "internet"),
        setOf("video", "movie", "clip", "recording", "mp4", "mkv", "mov", "film"),
        setOf("audio", "music", "voice", "mic", "sound", "recording", "mp3", "m4a", "wav", "transcript", "podcast"),
        setOf("code", "dev", "program", "kotlin", "java", "script", "json", "xml", "html", "css", "js", "coding", "developer"),
        setOf("text", "note", "memo", "write", "content", "document", "doc", "pdf", "txt")
    )

    private fun levenshteinDistance(s1: String, s2: String): Int {
        if (s1 == s2) return 0
        if (s1.isEmpty()) return s2.length
        if (s2.isEmpty()) return s1.length

        var prev = IntArray(s2.length + 1) { it }
        var curr = IntArray(s2.length + 1)

        for (i in 1..s1.length) {
            curr[0] = i
            for (j in 1..s2.length) {
                val cost = if (s1[i - 1] == s2[j - 1]) 0 else 1
                curr[j] = minOf(
                    prev[j] + 1,
                    curr[j - 1] + 1,
                    prev[j - 1] + cost
                )
            }
            val temp = prev
            prev = curr
            curr = temp
        }
        return prev[s2.length]
    }

    private fun isFuzzyMatch(word1: String, word2: String): Boolean {
        if (word1 == word2) return true
        if (word1.contains(word2) || word2.contains(word1)) return true

        val maxDistance = when {
            word1.length <= 3 -> 0
            word1.length <= 5 -> 1
            else -> 2
        }

        return levenshteinDistance(word1, word2) <= maxDistance
    }

    private fun calculateSearchScore(item: SavedItem, queryTerms: List<String>): Int {
        if (queryTerms.isEmpty()) return 0

        var totalScore = 0

        val titleWords = item.title.lowercase().split(Regex("[^a-zA-Z0-9]")).filter { it.isNotBlank() }
        val contentWords = item.content.lowercase().split(Regex("[^a-zA-Z0-9]")).filter { it.isNotBlank() }
        val extTextWords = item.extractedText?.lowercase()?.split(Regex("[^a-zA-Z0-9]"))?.filter { it.isNotBlank() } ?: emptyList()
        val linkTitleWords = item.linkTitle?.lowercase()?.split(Regex("[^a-zA-Z0-9]"))?.filter { it.isNotBlank() } ?: emptyList()
        val linkDescWords = item.linkDescription?.lowercase()?.split(Regex("[^a-zA-Z0-9]"))?.filter { it.isNotBlank() } ?: emptyList()
        val folderWords = item.folders.flatMap { it.lowercase().split(Regex("[^a-zA-Z0-9]")) }.filter { it.isNotBlank() }
        val itemTypeStr = item.type.displayName.lowercase()

        for (term in queryTerms) {
            var termMatched = false

            val synonyms = synonymGroups.find { term in it } ?: emptySet()
            val allSearchTerms = synonyms + term

            for (st in allSearchTerms) {
                // 1. Title match
                if (item.title.contains(st, ignoreCase = true)) {
                    totalScore += 20
                    termMatched = true
                } else {
                    val fuzzyTitleMatch = titleWords.any { isFuzzyMatch(it, st) }
                    if (fuzzyTitleMatch) {
                        totalScore += 12
                        termMatched = true
                    }
                }

                // 2. Folder match
                if (item.folders.any { it.contains(st, ignoreCase = true) }) {
                    totalScore += 15
                    termMatched = true
                } else {
                    val fuzzyFolderMatch = folderWords.any { isFuzzyMatch(it, st) }
                    if (fuzzyFolderMatch) {
                        totalScore += 10
                        termMatched = true
                    }
                }

                // 3. Item type match
                if (itemTypeStr.contains(st) || isFuzzyMatch(itemTypeStr, st)) {
                    totalScore += 10
                    termMatched = true
                }

                // 4. Link title match
                if (item.linkTitle?.contains(st, ignoreCase = true) == true) {
                    totalScore += 12
                    termMatched = true
                } else {
                    val fuzzyLinkTitleMatch = linkTitleWords.any { isFuzzyMatch(it, st) }
                    if (fuzzyLinkTitleMatch) {
                        totalScore += 8
                        termMatched = true
                    }
                }

                // 5. Main content match
                if (item.content.contains(st, ignoreCase = true)) {
                    totalScore += 8
                    termMatched = true
                } else {
                    val fuzzyContentMatch = contentWords.any { isFuzzyMatch(it, st) }
                    if (fuzzyContentMatch) {
                        totalScore += 5
                        termMatched = true
                    }
                }

                // 6. Link description match
                if (item.linkDescription?.contains(st, ignoreCase = true) == true) {
                    totalScore += 8
                    termMatched = true
                } else {
                    val fuzzyLinkDescMatch = linkDescWords.any { isFuzzyMatch(it, st) }
                    if (fuzzyLinkDescMatch) {
                        totalScore += 4
                        termMatched = true
                    }
                }

                // 7. Extracted text match (OCR, transcription, etc.)
                if (item.extractedText?.contains(st, ignoreCase = true) == true) {
                    totalScore += 6
                    termMatched = true
                } else {
                    val fuzzyExtTextMatch = extTextWords.any { isFuzzyMatch(it, st) }
                    if (fuzzyExtTextMatch) {
                        totalScore += 3
                        termMatched = true
                    }
                }
            }

            if (!termMatched) {
                return 0
            }
        }

        return totalScore
    }

    private val _shareDownloadProgress = MutableStateFlow<Float?>(null)
    val shareDownloadProgress: StateFlow<Float?> = _shareDownloadProgress.asStateFlow()

    fun shareItem(item: com.hanan_bhatti.cobalt.data.model.SavedItem, context: android.content.Context) {
        if (item.type == SavedItemType.IMAGE) {
            val localFiles = item.allImagePaths().filter { it.startsWith("/") }.map { File(it) }.filter { it.exists() }
            if (localFiles.size > 1) {
                shareMultipleImageFiles(localFiles, item, context)
                return
            }
        }
        if (com.hanan_bhatti.cobalt.notes.NotePersistence.isNote(item)) {
            viewModelScope.launch {
                var exportFile: File? = null
                try {
                    val file = withContext(Dispatchers.IO) {
                        val persistence = com.hanan_bhatti.cobalt.notes.NotePersistence(context)
                        val saved = persistence.load(item.id, includeSmallBody = false)
                            ?: throw java.io.IOException("Note is missing")
                        val directory = File(context.cacheDir, "note_exports")
                        check(directory.isDirectory || directory.mkdirs())
                        File(directory, "note_${UUID.randomUUID()}.md").also { destination ->
                            exportFile = destination
                            val cancellation = kotlin.coroutines.coroutineContext
                            destination.outputStream().use { output ->
                                com.hanan_bhatti.cobalt.notes.NoteExport.write(saved, persistence.store, output) { cancellation.ensureActive() }
                            }
                        }
                    }
                    shareLocalFile(file, item, context)
                } catch (cancel: kotlinx.coroutines.CancellationException) {
                    exportFile?.let { file -> withContext(kotlinx.coroutines.NonCancellable + Dispatchers.IO) { file.delete() } }
                    throw cancel
                } catch (_: Exception) {
                    withContext(Dispatchers.IO) { exportFile?.delete() }
                    showToast(context.getString(com.hanan_bhatti.cobalt.R.string.feedback_markdown_share_failed))
                }
            }
            return
        }
        val isMedia = item.type == com.hanan_bhatti.cobalt.data.model.SavedItemType.IMAGE || item.type == com.hanan_bhatti.cobalt.data.model.SavedItemType.VIDEO || item.type == com.hanan_bhatti.cobalt.data.model.SavedItemType.AUDIO
        val localPath = if (item.type == com.hanan_bhatti.cobalt.data.model.SavedItemType.AUDIO) item.thumbnailPath else item.content

        if (isMedia && !localPath.isNullOrBlank() && (localPath.startsWith("http://") || localPath.startsWith("https://"))) {
            // Need to download it first
            viewModelScope.launch(Dispatchers.IO) {
                _shareDownloadProgress.value = 0f
                try {
                    val destDir = repository.getPermanentMediaDir(item.type)
                    val extension = when (item.type) {
                        com.hanan_bhatti.cobalt.data.model.SavedItemType.VIDEO -> "mp4"
                        com.hanan_bhatti.cobalt.data.model.SavedItemType.AUDIO -> "mp4"
                        else -> "jpg"
                    }
                    val cleanTitle = item.title.trim().takeIf { it.isNotBlank() && !it.startsWith("http") && !it.startsWith("/") }
                        ?: item.displayTitle(context)
                    val safeName = cleanTitle.replace(Regex("[^a-zA-Z0-9._ -]"), "_").trim().take(60).ifBlank { "media_${item.id.take(8)}" }
                    val fileName = "${safeName}.$extension"
                    val destFile = java.io.File(destDir, fileName)

                    if (!destFile.exists()) {
                        val request = okhttp3.Request.Builder().url(localPath).build()
                        val client = okhttp3.OkHttpClient()
                        client.newCall(request).execute().use { response ->
                            if (!response.isSuccessful) throw Exception("Failed to download")
                            val body = response.body
                            val totalBytes = body.contentLength()
                            body.byteStream().use { input ->
                                java.io.FileOutputStream(destFile).use { output ->
                                    val buffer = ByteArray(8192)
                                    var bytesCopied = 0L
                                    var read: Int
                                    while (input.read(buffer).also { read = it } >= 0) {
                                        output.write(buffer, 0, read)
                                        bytesCopied += read
                                        if (totalBytes > 0) {
                                            _shareDownloadProgress.value = bytesCopied.toFloat() / totalBytes
                                        }
                                    }
                                }
                            }
                        }
                    }
                    _shareDownloadProgress.value = null

                    // Now share it
                    shareLocalFile(destFile, item, context)
                } catch (e: Exception) {
                    _shareDownloadProgress.value = null
                    showToast(context.getString(com.hanan_bhatti.cobalt.R.string.capture_share_media_unavailable))
                    shareAsText(item, context)
                }
            }
        } else if (isMedia && !localPath.isNullOrBlank()) {
            val file = java.io.File(localPath)
            if (file.exists()) {
                shareLocalFile(file, item, context)
            } else {
                shareAsText(item, context)
            }
        } else {
            shareAsText(item, context)
        }
    }

    private fun shareMultipleImageFiles(
        files: List<java.io.File>,
        item: com.hanan_bhatti.cobalt.data.model.SavedItem,
        context: android.content.Context
    ) {
        viewModelScope.launch {
            try {
                val uris = withContext(Dispatchers.IO) {
                    val directory = File(context.cacheDir, "shares").also { check(it.isDirectory || it.mkdirs()) }
                    val cleanTitle = item.title.trim().takeIf { it.isNotBlank() && !it.startsWith("http") && !it.startsWith("/") }
                        ?: item.displayTitle(context)
                    val safeName = cleanTitle.replace(Regex("[^a-zA-Z0-9._ -]"), "_").trim().take(48).ifBlank { "share_media" }
                    val cancellation = kotlin.coroutines.coroutineContext
                    val exported = ArrayList<Uri>(files.size)
                    files.forEachIndexed { index, file ->
                        val ext = file.extension.take(8).ifEmpty { "jpg" }
                        val target = File(directory, "${safeName}_${index + 1}.$ext")
                        file.inputStream().use { input ->
                            target.outputStream().use { output ->
                                val buffer = ByteArray(com.hanan_bhatti.cobalt.notes.NoteSizePolicy.IO_CHUNK_BYTES)
                                while (true) {
                                    cancellation.ensureActive()
                                    val count = input.read(buffer)
                                    if (count < 0) break
                                    output.write(buffer, 0, count)
                                }
                            }
                        }
                        exported.add(
                            androidx.core.content.FileProvider.getUriForFile(
                                context,
                                "${context.packageName}.fileprovider",
                                target
                            )
                        )
                    }
                    exported
                }
                val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND_MULTIPLE).apply {
                    type = "image/*"
                    putParcelableArrayListExtra(android.content.Intent.EXTRA_STREAM, ArrayList(uris))
                    addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(
                    android.content.Intent.createChooser(
                        shareIntent,
                        context.getString(com.hanan_bhatti.cobalt.R.string.share_media)
                    )
                )
            } catch (cancel: kotlinx.coroutines.CancellationException) {
                throw cancel
            } catch (_: Exception) {
                showToast(context.getString(com.hanan_bhatti.cobalt.R.string.feedback_file_share_failed))
            }
        }
    }

    private fun shareLocalFile(file: java.io.File, item: com.hanan_bhatti.cobalt.data.model.SavedItem, context: android.content.Context) {
        viewModelScope.launch {
        try {
        val exported = withContext(Dispatchers.IO) {
            val directory = File(context.cacheDir, "shares").also { check(it.isDirectory || it.mkdirs()) }
            val cleanTitle = item.title.trim().takeIf { it.isNotBlank() && !it.startsWith("http") && !it.startsWith("/") }
                ?: item.displayTitle(context)
            val safeName = cleanTitle.replace(Regex("[^a-zA-Z0-9._ -]"), "_").trim().take(60).ifBlank { "share_media" }
            val ext = file.extension.take(8).ifEmpty { "bin" }
            val target = File(directory, "${safeName}.${ext}")
            val cancellation = kotlin.coroutines.coroutineContext
            try {
                file.inputStream().use { input -> target.outputStream().use { output ->
                    val buffer = ByteArray(com.hanan_bhatti.cobalt.notes.NoteSizePolicy.IO_CHUNK_BYTES)
                    while (true) {
                        cancellation.ensureActive()
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                    }
                } }
                target
            } catch (error: Throwable) { target.delete(); throw error }
        }
        val uri = androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", exported)
        val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = when (item.type) {
                com.hanan_bhatti.cobalt.data.model.SavedItemType.TEXT, com.hanan_bhatti.cobalt.data.model.SavedItemType.CODE -> "text/markdown"
                com.hanan_bhatti.cobalt.data.model.SavedItemType.VIDEO -> "video/*"
                com.hanan_bhatti.cobalt.data.model.SavedItemType.AUDIO -> "audio/*"
                else -> "image/*"
            }
            putExtra(android.content.Intent.EXTRA_STREAM, uri)
            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(android.content.Intent.createChooser(shareIntent, context.getString(com.hanan_bhatti.cobalt.R.string.share_media)))
        } catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
        catch (_: Exception) { showToast(context.getString(com.hanan_bhatti.cobalt.R.string.feedback_file_share_failed)) }
        }
    }

    private fun shareAsText(item: com.hanan_bhatti.cobalt.data.model.SavedItem, context: android.content.Context) {
        val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "text/plain"
            val shareText = buildString {
                appendLine(context.getString(com.hanan_bhatti.cobalt.R.string.share_text_title, item.displayTitle(context)))
                appendLine(context.getString(com.hanan_bhatti.cobalt.R.string.share_text_type, context.getString(item.type.labelResource)))
                val contentText = when (item.type) {
                    com.hanan_bhatti.cobalt.data.model.SavedItemType.IMAGE -> item.extractedText ?: context.getString(com.hanan_bhatti.cobalt.R.string.share_text_image_media)
                    com.hanan_bhatti.cobalt.data.model.SavedItemType.VIDEO -> item.extractedText ?: context.getString(com.hanan_bhatti.cobalt.R.string.share_text_video_media)
                    com.hanan_bhatti.cobalt.data.model.SavedItemType.AUDIO -> item.extractedText ?: context.getString(com.hanan_bhatti.cobalt.R.string.share_text_audio_memo)
                    else -> item.content
                }
                appendLine(context.getString(com.hanan_bhatti.cobalt.R.string.share_text_content, contentText))
                if (item.type == com.hanan_bhatti.cobalt.data.model.SavedItemType.AUDIO && !item.thumbnailPath.isNullOrBlank() && (item.thumbnailPath.startsWith("http://") || item.thumbnailPath.startsWith("https://"))) {
                    appendLine(context.getString(com.hanan_bhatti.cobalt.R.string.share_text_audio_link, item.thumbnailPath))
                }
                if (item.extractedText != null && (item.type == com.hanan_bhatti.cobalt.data.model.SavedItemType.TEXT || item.type == com.hanan_bhatti.cobalt.data.model.SavedItemType.LINK)) {
                    appendLine(context.getString(com.hanan_bhatti.cobalt.R.string.share_text_extracted, item.extractedText))
                }
            }
            putExtra(android.content.Intent.EXTRA_TEXT, shareText)
        }
        context.startActivity(android.content.Intent.createChooser(shareIntent, context.getString(com.hanan_bhatti.cobalt.R.string.detail_screen_a11y_share_item)))
    }

    suspend fun submitBugReport(
        context: android.content.Context, title: String, description: String, steps: List<String>, attachmentUriStr: String?,
        userEmail: String, userId: String, deviceModel: String, osVersion: String, appVersion: String
    ): Boolean {
        return com.hanan_bhatti.cobalt.util.FeedbackSubmissionManager.submitBugReport(
            context, title, description, steps, attachmentUriStr, userEmail, userId, deviceModel, osVersion, appVersion,
        )
    }

    suspend fun submitFeatureRequest(
        context: android.content.Context, title: String, problemStatement: String, proposedSolution: String, priority: String,
        userConsent: Boolean, userEmail: String, userId: String, deviceModel: String, osVersion: String, appVersion: String
    ): Boolean {
        return com.hanan_bhatti.cobalt.util.FeedbackSubmissionManager.submitFeatureRequest(
            context, title, problemStatement, proposedSolution, priority, userConsent, userEmail, userId, deviceModel, osVersion, appVersion,
        )
    }

    fun startWebCompanion(port: Int = 8080): Boolean {
        val app = getApplication<Application>()
        return com.hanan_bhatti.cobalt.web.WebCompanionManager.start(
            context = app,
            scope = viewModelScope,
            db = com.hanan_bhatti.cobalt.data.local.AppDatabase.getDatabase(app),
            repo = repository,
            port = port
        )
    }

    fun stopWebCompanion() {
        com.hanan_bhatti.cobalt.web.WebCompanionManager.stop(getApplication())
    }

    fun rotateWebCompanionPin(): String {
        return com.hanan_bhatti.cobalt.web.WebCompanionManager.rotatePin(getApplication())
    }

    override fun onCleared() {
        super.onCleared()
        stopWebCompanion()
        com.hanan_bhatti.cobalt.web.session.EditorSessionRegistry.releaseMobileLock()
    }
}

data class ExtractedLinkReview(
    val id: String = java.util.UUID.randomUUID().toString(),
    val originalUrl: String,
    val url: String,
    val description: String,
    val isSelected: Boolean = true
)
