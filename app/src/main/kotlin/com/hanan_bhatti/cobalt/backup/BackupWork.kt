package com.hanan_bhatti.cobalt.backup

import android.content.Context
import androidx.work.*
import kotlinx.coroutines.CancellationException
import java.util.concurrent.TimeUnit

@androidx.annotation.Keep
class BackupWorker(context:Context,params:WorkerParameters):CoroutineWorker(context,params) {
    override suspend fun doWork():Result { return try {
        val service = BackupService.get(applicationContext)
        if (service.progress.value.running) return Result.retry()
        val recovering = inputData.getBoolean("resume", false)
        val review = inputData.getBoolean("review", false)
        if (review) { if (!service.settings.hasRestoreRequest()) return Result.success() }
        else if (recovering) { if (!service.settings.interruptedTransfer()) return Result.success() }
        else if (!service.settings.state.value.automatic || service.settings.state.value.destinations.none { it.enabled }) return Result.success()
        var reserved = false
        val foreground: suspend () -> Unit = { reserved = true; setForeground(BackupNotifications.foreground(applicationContext,id)) }
        val success = if (review) service.transfer(false, false, false, true, true, onReserved = foreground,
            notificationId = BackupNotifications.WORK_ID) else if (inputData.getBoolean("resume", false)) {
            if (!service.settings.interruptedTransfer()) true else {
                val saved = service.settings.savedProgress()!!
                service.transfer(saved.userInitiated, saved.full, saved.checkRun, saved.restoreRun, saved.restoreReview, onReserved = foreground,
                    notificationId = BackupNotifications.WORK_ID)
            }
        } else service.background(inputData.getBoolean("full",true), onReserved = foreground)
        if (reserved) BackupNotifications.finished(applicationContext, service.progress.value)
        if(success || !service.shouldRetryTransfer())Result.success() else Result.retry()
    } catch(cancel:CancellationException){throw cancel}catch(_:Exception){Result.retry()} }
}
object BackupWork {
    private fun constraints(charging:Boolean=false)=Constraints.Builder().setRequiresBatteryNotLow(!charging).setRequiresCharging(charging).build()
    fun schedule(context:Context,config:BackupConfig) {
        val manager=WorkManager.getInstance(context)
        if(!config.automatic || config.destinations.none {it.enabled}) {
            for(name in listOf("cobalt-backup-periodic","cobalt-backup-charging","cobalt-backup-catchup"))manager.cancelUniqueWork(name)
            return
        }
        val hours=config.intervalHours.coerceIn(1,168).toLong()
        manager.enqueueUniquePeriodicWork("cobalt-backup-periodic",ExistingPeriodicWorkPolicy.UPDATE,
            PeriodicWorkRequestBuilder<BackupWorker>(hours,TimeUnit.HOURS).setConstraints(constraints(config.chargingOnly))
                .setInputData(workDataOf("full" to true)).setBackoffCriteria(BackoffPolicy.EXPONENTIAL,15,TimeUnit.MINUTES).build())
        // A separate charging trigger implements OR without combining two requirements incorrectly.
        manager.enqueueUniquePeriodicWork("cobalt-backup-charging",ExistingPeriodicWorkPolicy.UPDATE,
            PeriodicWorkRequestBuilder<BackupWorker>(hours,TimeUnit.HOURS).setConstraints(constraints(true))
                .setInputData(workDataOf("full" to true)).setBackoffCriteria(BackoffPolicy.EXPONENTIAL,15,TimeUnit.MINUTES).build())
        catchup(context,config)
    }
    fun catchup(context:Context,config:BackupConfig) {
        if(!config.automatic || config.destinations.none {it.enabled})return
        WorkManager.getInstance(context).enqueueUniqueWork("cobalt-backup-catchup",ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<BackupWorker>().setConstraints(constraints()).setInputData(workDataOf("full" to false))
                .setInitialDelay(5,TimeUnit.SECONDS).setBackoffCriteria(BackoffPolicy.EXPONENTIAL,15,TimeUnit.MINUTES).build())
    }
    fun resume(context: Context) {
        val store = BackupSettingsStore(context)
        val saved = store.savedProgress()
        val constraints = Constraints.Builder()
        if (saved?.cloudTransfer == true) constraints.setRequiredNetworkType(
            if (!saved.restoreRun && store.state.value.wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
        WorkManager.getInstance(context).enqueueUniqueWork("cobalt-backup-resume", ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<BackupWorker>().setInputData(workDataOf("resume" to true)).setConstraints(constraints.build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS).build())
    }
    fun review(context: Context) {
        WorkManager.getInstance(context).enqueueUniqueWork("cobalt-restore-review", ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<BackupWorker>().setInputData(workDataOf("review" to true)).build())
    }
}
