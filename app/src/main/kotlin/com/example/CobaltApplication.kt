/*
 * Cobalt - A universal capture and personal knowledge archive
 * Copyright (C) 2026 Hanan Bhatti
 */

package com.example

import android.app.Application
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
        super.attachBaseContext(com.example.util.AppLanguageManager.wrapContext(base))
    }

    override fun onCreate() {
        super.onCreate()
        val performanceEngine = com.example.core.performance.AdaptivePerformanceEngine.get(this)
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            private var startedActivities = 0
            override fun onActivityStarted(activity: android.app.Activity) {
                startedActivities++
                isAppInForeground = startedActivities > 0
                com.example.backup.BackupService.get(this@CobaltApplication).requestCatchup()
            }
            override fun onActivityStopped(activity: android.app.Activity) {
                startedActivities = maxOf(0, startedActivities - 1)
                isAppInForeground = startedActivities > 0
            }
            override fun onActivityCreated(activity: android.app.Activity, savedInstanceState: android.os.Bundle?) {}
            override fun onActivityResumed(activity: android.app.Activity) {
                activity.window?.let { performanceEngine.attachWindow(it) }
                com.example.media.recommendation.ScreeningReadModel.get(this@CobaltApplication).refreshIfExpired()
                com.example.widget.WidgetInventory.get(this@CobaltApplication).refresh()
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
        com.example.util.LocalCrashReporter.init(this)
        com.example.notes.StartupCrashGuard.install(this)
        com.example.backup.BackupService.get(this).start()
        com.example.notes.NoteStorageOverview.prewarm(this)
        com.example.media.recommendation.ScreeningReadModel.get(this)
        com.example.widget.WidgetInventory.get(this)
        // Defer expiry if WorkManager is temporarily unavailable; opening Trash also retries.
        runCatching { com.example.notes.TrashCleanupWorker.schedule(this) }

        // Pre-warm local items & folders cache off main thread so home & side dock render instantly
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            runCatching {
                val db = com.example.data.local.AppDatabase.getDatabase(this@CobaltApplication)
                if (com.example.data.repository.CobaltRepository.cachedItems == null) {
                    val loadedItems = db.savedItemDao().getAllItems().map { it.toDomainModel() }
                    com.example.data.repository.CobaltRepository.cachedItems = loadedItems
                    com.example.data.repository.CobaltRepository.cachedRecentDockItems = loadedItems
                        .sortedByDescending { it.timestamp }
                        .take(com.example.notes.NoteSizePolicy.DOCK_RECENT_ITEMS)
                }
                if (com.example.data.repository.CobaltRepository.cachedFolderEntities == null) {
                    com.example.data.repository.CobaltRepository.cachedFolderEntities = db.customFolderDao().getAllFolders()
                }
            }
        }

        // Trigger one-time legacy path title cleanup off the main thread (Issue #21)
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            // Give the first read priority over optional widget observation/writes. This never gates the activity.
            kotlinx.coroutines.withTimeoutOrNull(1_000) {
                com.example.media.recommendation.ScreeningReadModel.get(this@CobaltApplication).state.first { it.ready || it.error != null }
            }
            com.example.widget.WidgetUpdater.update(this@CobaltApplication)
            runCatching { com.example.media.recommendation.ScreeningWork.schedule(this@CobaltApplication) }
            // Wake durable link jobs after a crash between the item commit and WorkManager enqueue.
            runCatching { com.example.links.LinkPreviewWorker.schedule(this@CobaltApplication) }
            if (!com.example.notes.StartupCrashGuard.shouldPause(this@CobaltApplication) &&
                !com.example.notes.NoteMigrationManager.shouldPauseBackground(this@CobaltApplication)) runCatching {
                val auth = com.example.data.remote.trakt.TraktAuthManager.getInstance(this@CobaltApplication)
                if (auth.hasValidToken()) {
                    val needsImport = !auth.librarySeeded(auth.syncSessionId()) || auth.getSyncCheckpointStep() != null ||
                        System.currentTimeMillis() - auth.getLastSyncTimestamp() >= 15 * 60_000L
                    val pending = com.example.data.local.AppDatabase.getDatabase(this@CobaltApplication)
                        .traktOutboxDao().pending(auth.syncSessionId(), 1).isNotEmpty()
                    if (needsImport || pending) com.example.util.TraktSyncWorker.enqueueOneTimeSync(this@CobaltApplication, uploadOnly = !needsImport)
                    com.example.util.TraktSyncWorker.schedulePeriodicSync(this@CobaltApplication)
                }
                if (auth.hasValidToken()) com.example.util.TraktSyncWorker.scheduleDeferredRetry(this@CobaltApplication)
            }
            com.example.data.cleanup.LegacyPathTitleCleanup.runCleanup(this@CobaltApplication)
        }
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        com.example.widget.WidgetUpdater.update(com.example.util.AppLanguageManager.wrapContext(this))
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
