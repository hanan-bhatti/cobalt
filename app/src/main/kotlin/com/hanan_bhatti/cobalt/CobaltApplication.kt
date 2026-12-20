/*
 * Cobalt - A universal capture and personal knowledge archive
 * Copyright (C) 2026 Hanan Bhatti
 */

package com.hanan_bhatti.cobalt

import android.app.Application
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.contentcapture.ContentCaptureManager
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.request.crossfade
import coil3.video.VideoFrameDecoder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first

class CobaltApplication : Application(), SingletonImageLoader.Factory {
    companion object {
        @Volatile
        var isAppInForeground: Boolean = false
            private set
    }

    override fun attachBaseContext(base: android.content.Context) {
        super.attachBaseContext(com.hanan_bhatti.cobalt.util.AppLanguageManager.wrapContext(base))
    }

    @OptIn(ExperimentalComposeUiApi::class)
    override fun onCreate() {
        super.onCreate()
        ContentCaptureManager.isEnabled = false
        val performanceEngine = com.hanan_bhatti.cobalt.core.performance.AdaptivePerformanceEngine.get(this)
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            private var startedActivities = 0
            override fun onActivityStarted(activity: android.app.Activity) {
                startedActivities++
                isAppInForeground = startedActivities > 0
                com.hanan_bhatti.cobalt.backup.BackupService.get(this@CobaltApplication).requestCatchup()
            }
            override fun onActivityStopped(activity: android.app.Activity) {
                startedActivities = maxOf(0, startedActivities - 1)
                isAppInForeground = startedActivities > 0
            }
            override fun onActivityCreated(activity: android.app.Activity, savedInstanceState: android.os.Bundle?) {}
            override fun onActivityResumed(activity: android.app.Activity) {
                activity.window?.let { performanceEngine.attachWindow(it) }
                com.hanan_bhatti.cobalt.media.recommendation.ScreeningReadModel.get(this@CobaltApplication).refreshIfExpired()
                com.hanan_bhatti.cobalt.widget.WidgetInventory.get(this@CobaltApplication).refresh()
            }
            override fun onActivityPaused(activity: android.app.Activity) {
                activity.window?.let { performanceEngine.detachWindow(it) }
            }
            override fun onActivitySaveInstanceState(activity: android.app.Activity, outState: android.os.Bundle) {}
            override fun onActivityDestroyed(activity: android.app.Activity) {}
        })
        if (BuildConfig.DEBUG) {
            android.os.StrictMode.setThreadPolicy(
                android.os.StrictMode.ThreadPolicy.Builder()
                    .detectDiskReads()
                    .detectDiskWrites()
                    .detectNetwork()
                    .penaltyLog()
                    .build()
            )
        }
        // Install local reporting first so the startup guard chains to it.
        com.hanan_bhatti.cobalt.util.LocalCrashReporter.init(this)
        com.hanan_bhatti.cobalt.notes.StartupCrashGuard.install(this)
        com.hanan_bhatti.cobalt.notes.NoteStorageOverview.prewarm(this)
        com.hanan_bhatti.cobalt.media.recommendation.ScreeningReadModel.get(this)
        com.hanan_bhatti.cobalt.widget.WidgetInventory.get(this)
        // Initialize BackupService and schedule Trash cleanup off the main thread to avoid cold-start disk stalls.
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            runCatching { com.hanan_bhatti.cobalt.backup.BackupService.get(this@CobaltApplication).start() }
            runCatching { com.hanan_bhatti.cobalt.notes.TrashCleanupWorker.schedule(this@CobaltApplication) }
        }

        // Pre-warm local items & folders cache off main thread so home & side dock render instantly
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            runCatching {
                val db = com.hanan_bhatti.cobalt.data.local.AppDatabase.getDatabase(this@CobaltApplication)
                if (com.hanan_bhatti.cobalt.data.repository.CobaltRepository.cachedItems == null) {
                    val loadedItems = db.savedItemDao().getAllItems().map { it.toDomainModel() }
                    com.hanan_bhatti.cobalt.data.repository.CobaltRepository.cachedItems = loadedItems
                    com.hanan_bhatti.cobalt.data.repository.CobaltRepository.cachedRecentDockItems = loadedItems
                        .sortedByDescending { it.timestamp }
                        .take(com.hanan_bhatti.cobalt.notes.NoteSizePolicy.DOCK_RECENT_ITEMS)
                }
                if (com.hanan_bhatti.cobalt.data.repository.CobaltRepository.cachedFolderEntities == null) {
                    com.hanan_bhatti.cobalt.data.repository.CobaltRepository.cachedFolderEntities = db.customFolderDao().getAllFolders()
                }
            }
        }

        // Trigger one-time legacy path title cleanup off the main thread (Issue #21)
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            // Give the first read priority over optional widget observation/writes. This never gates the activity.
            kotlinx.coroutines.withTimeoutOrNull(1_000) {
                com.hanan_bhatti.cobalt.media.recommendation.ScreeningReadModel.get(this@CobaltApplication).state.first { it.ready || it.error != null }
            }
            com.hanan_bhatti.cobalt.widget.WidgetUpdater.update(this@CobaltApplication)
            runCatching { com.hanan_bhatti.cobalt.media.recommendation.ScreeningWork.schedule(this@CobaltApplication) }
            // Wake durable link jobs after a crash between the item commit and WorkManager enqueue.
            runCatching { com.hanan_bhatti.cobalt.links.LinkPreviewWorker.schedule(this@CobaltApplication) }
            if (!com.hanan_bhatti.cobalt.notes.StartupCrashGuard.shouldPause(this@CobaltApplication) &&
                !com.hanan_bhatti.cobalt.notes.NoteMigrationManager.shouldPauseBackground(this@CobaltApplication)) runCatching {
                val auth = com.hanan_bhatti.cobalt.data.remote.trakt.TraktAuthManager.getInstance(this@CobaltApplication)
                if (auth.hasValidToken()) {
                    val needsImport = !auth.librarySeeded(auth.syncSessionId()) || auth.getSyncCheckpointStep() != null ||
                        System.currentTimeMillis() - auth.getLastSyncTimestamp() >= 15 * 60_000L
                    val pending = com.hanan_bhatti.cobalt.data.local.AppDatabase.getDatabase(this@CobaltApplication)
                        .traktOutboxDao().pending(auth.syncSessionId(), 1).isNotEmpty()
                    if (needsImport || pending) com.hanan_bhatti.cobalt.util.TraktSyncWorker.enqueueOneTimeSync(this@CobaltApplication, uploadOnly = !needsImport)
                    com.hanan_bhatti.cobalt.util.TraktSyncWorker.schedulePeriodicSync(this@CobaltApplication)
                }
                if (auth.hasValidToken()) com.hanan_bhatti.cobalt.util.TraktSyncWorker.scheduleDeferredRetry(this@CobaltApplication)
            }
            com.hanan_bhatti.cobalt.data.cleanup.LegacyPathTitleCleanup.runCleanup(this@CobaltApplication)
        }
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        com.hanan_bhatti.cobalt.widget.WidgetUpdater.update(com.hanan_bhatti.cobalt.util.AppLanguageManager.wrapContext(this))
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        return ImageLoader.Builder(context)
            .components {
                add(VideoFrameDecoder.Factory())
            }
            .crossfade(true)
            .build()
    }
}
