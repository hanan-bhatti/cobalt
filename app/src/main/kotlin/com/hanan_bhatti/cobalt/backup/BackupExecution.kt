package com.hanan_bhatti.cobalt.backup

import android.app.Service
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Manual cloud transfers use Android's quota-exempt UIDT path on Android 14+. */
internal object BackupExecution {
    const val JOB_ID = 7423
    fun start(context: Context) {
        val config = BackupService.get(context).settings.state.value
        val state = BackupService.get(context).progress.value
        val connected = context.getSystemService(ConnectivityManager::class.java).activeNetwork != null
        val cloud = if (state.restoreRun) state.cloudTransfer else config.destinations.any { it.enabled && it.kind != "device" }
        val manager = context.getSystemService(ConnectivityManager::class.java)
        val unmetered = manager.getNetworkCapabilities(manager.activeNetwork)?.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_NOT_METERED) == true
        if (Build.VERSION.SDK_INT >= 34 && connected && cloud && (state.restoreRun || !config.wifiOnly || unmetered)) {
            val request = JobInfo.Builder(JOB_ID, ComponentName(context, BackupTransferJobService::class.java))
                .setUserInitiated(true).setRequiredNetworkType(if (!state.restoreRun && config.wifiOnly) JobInfo.NETWORK_TYPE_UNMETERED else JobInfo.NETWORK_TYPE_ANY)
                .setMinimumNetworkChunkBytes(64 * 1024L).build()
            if (context.getSystemService(JobScheduler::class.java).schedule(request) == JobScheduler.RESULT_SUCCESS) return
        }
        ContextCompat.startForegroundService(context, Intent(context, BackupTransferService::class.java))
    }
}

/** Local document transfers also need a foreground lifetime. Stop immediately on Android's timeout. */
class BackupTransferService : Service() {
    companion object { const val RESUME = "com.hanan_bhatti.cobalt.backup.RESUME" }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var transfer: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private fun keepCpuAwake() {
        if (wakeLock?.isHeld == true) return
        // A foreground service preserves process priority, not CPU activity. The managed
        // JobScheduler/WorkManager paths already hold their own wake locks.
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Cobalt:BackupTransfer").apply {
                setReferenceCounted(false)
                acquire(6 * 60 * 60 * 1000L)
            }
    }
    private fun releaseCpu() {
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
    }
    override fun onBind(intent: Intent?): IBinder? = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val coordinator = BackupService.get(this)
        if (intent?.action == RESUME && intent.getStringExtra("session") != coordinator.progress.value.sessionId) {
            stopSelf(startId); return START_NOT_STICKY
        }
        if (transfer?.isActive == true) return START_REDELIVER_INTENT
        if (!coordinator.acceptsManualExecution()) { stopSelf(startId); return START_NOT_STICKY }
        val initial = coordinator.progress.value.copy(running = true, paused = false, completed = false,
            operation = backupOperationName(coordinator.progress.value), userInitiated = true)
        val notification = BackupNotifications.notification(this, initial)
        if (Build.VERSION.SDK_INT >= 29) startForeground(BackupNotifications.SERVICE_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        else startForeground(BackupNotifications.SERVICE_ID, notification)
        if (coordinator.wasStoppedByUser() && intent?.action != RESUME) {
            stopForeground(STOP_FOREGROUND_REMOVE); stopSelf(startId)
            return START_NOT_STICKY
        }
        if (transfer?.isActive != true) {
            keepCpuAwake()
            BackupNotifications.begin(this)
            transfer = scope.launch {
                try { coordinator.transfer(userInitiated = true, notificationId = BackupNotifications.SERVICE_ID) }
                finally {
                    withContext(NonCancellable + Dispatchers.Main) {
                        releaseCpu()
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        BackupNotifications.finished(this@BackupTransferService, coordinator.progress.value)
                        stopSelf(startId)
                    }
                }
            }
        }
        return START_REDELIVER_INTENT
    }
    override fun onTimeout(startId: Int, fgsType: Int) {
        BackupService.get(this).systemPause()
        releaseCpu()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }
    override fun onDestroy() {
        scope.cancel()
        releaseCpu()
        super.onDestroy()
    }
}

@RequiresApi(34)
class BackupTransferJobService : JobService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var transfer: Job? = null
    private var estimates: Job? = null
    private var stopped = false
    override fun onStartJob(params: JobParameters): Boolean {
        val coordinator = BackupService.get(this)
        if (!coordinator.acceptsManualExecution()) return false
        setNotification(params, BackupNotifications.TRANSFER_ID,
            BackupNotifications.notification(this, coordinator.progress.value.copy(running = true, paused = false,
                completed = false, userInitiated = true,
                operation = backupOperationName(coordinator.progress.value))), JOB_END_NOTIFICATION_POLICY_REMOVE)
        BackupNotifications.begin(this)
        stopped = false
        if (coordinator.wasStoppedByUser()) return false
        estimates?.cancel()
        estimates = scope.launch(Dispatchers.Main) {
            coordinator.progress.map { state ->
                if (!state.cloudTransfer || state.totalBytes <= 0) null else {
                    val bytes = state.totalBytes
                    if (state.restoreRun || state.checkRun) bytes to 0L else bytes to bytes
                }
            }.distinctUntilChanged().collect { estimate ->
                if (!stopped && estimate != null) updateEstimatedNetworkBytes(params, estimate.first, estimate.second)
            }
        }
        transfer = scope.launch {
            var retry = false
            try { retry = !coordinator.transfer(userInitiated = true) && coordinator.shouldRetryTransfer() }
            finally {
                estimates?.cancel()
                withContext(NonCancellable + Dispatchers.Main) {
                    if (!stopped) jobFinished(params, retry)
                    BackupNotifications.finished(this@BackupTransferJobService, coordinator.progress.value)
                }
            }
        }
        return true
    }
    override fun onStopJob(params: JobParameters): Boolean {
        stopped = true
        BackupService.get(this).systemPause()
        transfer?.cancel()
        estimates?.cancel()
        val coordinator = BackupService.get(this)
        return !coordinator.wasStoppedByUser() && !coordinator.progress.value.completed
    }
    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
