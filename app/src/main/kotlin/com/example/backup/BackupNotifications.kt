package com.example.backup

import android.app.PendingIntent
import android.content.Intent
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.ForegroundInfo
import androidx.work.WorkManager
import com.example.R
import java.util.UUID

object BackupNotifications {
    fun foreground(context:Context,id:UUID):ForegroundInfo {
        val manager=context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(NotificationChannel("backup_transfer","Backup transfers",NotificationManager.IMPORTANCE_LOW))
        val notification=NotificationCompat.Builder(context,"backup_transfer").setSmallIcon(R.drawable.ic_custom_storage)
            .setContentTitle("Saving your backup").setContentText("Selected changes are being copied securely.")
            .setOngoing(true).setOnlyAlertOnce(true).setProgress(0,0,true)
            .addAction(0,"Stop transfer",PendingIntent.getBroadcast(context,0,Intent(context,BackupStopReceiver::class.java),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)).build()
        return if(Build.VERSION.SDK_INT>=29)ForegroundInfo(7421,notification,ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)else ForegroundInfo(7421,notification)
    }
}

class BackupStopReceiver:android.content.BroadcastReceiver() {
    override fun onReceive(context:Context,intent:Intent){BackupService.get(context).cancel()}
}
