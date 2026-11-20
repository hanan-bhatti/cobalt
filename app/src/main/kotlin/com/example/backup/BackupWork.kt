package com.example.backup

import android.content.Context
import androidx.work.*
import kotlinx.coroutines.CancellationException
import java.util.concurrent.TimeUnit

@androidx.annotation.Keep
class BackupWorker(context:Context,params:WorkerParameters):CoroutineWorker(context,params) {
    override suspend fun doWork():Result = try {
        setForeground(BackupNotifications.foreground(applicationContext,id))
        if(BackupService.get(applicationContext).background(inputData.getBoolean("full",true)))Result.success() else Result.retry()
    } catch(cancel:CancellationException){throw cancel}catch(_:Exception){Result.retry()}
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
}
