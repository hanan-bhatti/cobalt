package com.hanan_bhatti.cobalt.backup

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.work.ForegroundInfo
import com.hanan_bhatti.cobalt.MainActivity
import com.hanan_bhatti.cobalt.R
import java.util.UUID

/** The screen and both Android execution paths use the same measured progress. */
object BackupNotifications {
    const val TRANSFER_ID = 7421
    const val RESULT_ID = 7422
    const val SERVICE_ID = 7424
    const val WORK_ID = 7425
    const val CHANNEL = "backup_transfer"
    private const val DISMISS = "com.hanan_bhatti.cobalt.backup.DISMISS"
    private const val STOP = "com.hanan_bhatti.cobalt.backup.STOP"
    private fun manager(context: Context) = context.getSystemService(NotificationManager::class.java)
    private fun content(context: Context) = PendingIntent.getActivity(context, TRANSFER_ID,
        Intent(context, MainActivity::class.java).putExtra("NAVIGATE_TO", "backup_restore")
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    fun notification(context: Context, progress: BackupProgress): Notification {
        if (Build.VERSION.SDK_INT >= 26) manager(context).createNotificationChannel(NotificationChannel(CHANNEL, context.getString(R.string.notification_backup_channel), NotificationManager.IMPORTANCE_LOW))
        val baseTitle = when {
            progress.paused && progress.restoreReview -> context.getString(R.string.notification_backup_opening_paused)
            progress.paused && progress.restoreRun -> context.getString(R.string.notification_backup_restore_paused)
            progress.completed && progress.restoreRun -> if (progress.restoreReview) context.getString(R.string.notification_backup_unlocked) else context.getString(R.string.notification_backup_restore_complete)
            progress.paused -> if (progress.checkRun) context.getString(R.string.notification_backup_check_paused) else context.getString(R.string.notification_backup_paused)
            progress.completed && progress.upToDate -> context.getString(R.string.notification_backup_up_to_date)
            progress.completed -> if (progress.checkRun) context.getString(R.string.notification_backup_check_complete) else context.getString(R.string.notification_backup_complete)
            else -> backupOperationLabel(context, progress.operation)
        }
        val title = if (progress.running && progress.destination.isNotBlank()) context.getString(R.string.notification_backup_destination, baseTitle, backupDestinationLabel(context, progress.destination)) else baseTitle
        val summary = when {
            progress.completed && progress.upToDate -> context.getString(R.string.backup_progress_up_to_date)
            progress.completed && progress.message.isNotBlank() -> progress.message
            progress.paused -> context.getString(R.string.notification_backup_resume_ready)
            progress.running && progress.totalBytes > 0 -> {
                val processedStr = android.text.format.Formatter.formatFileSize(context, progress.processedBytes)
                val totalStr = android.text.format.Formatter.formatFileSize(context, progress.totalBytes)
                val stageEta = backupStageEstimate(progress, SystemClock.elapsedRealtime())
                if (stageEta != null) {
                    context.getString(R.string.notification_backup_progress_eta, processedStr, totalStr, backupDuration(context, stageEta))
                } else {
                    context.getString(R.string.notification_backup_progress, processedStr, totalStr)
                }
            }
            progress.running -> backupProgressSummary(context, progress)
            else -> progress.message.ifBlank { backupProgressSummary(context, progress) }
        }
        val icon = when {
            progress.completed -> R.drawable.ic_backup_verified
            progress.restoreRun -> R.drawable.ic_backup_restore
            progress.cloudTransfer -> R.drawable.ic_backup_device
            else -> R.drawable.ic_backup_device
        }
        val builder = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(icon).setContentTitle(title).setContentText(summary)
            .setContentIntent(content(context)).setOnlyAlertOnce(true).setOngoing(progress.running)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS).setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setShowWhen(false).setAutoCancel(!progress.running)
            .setDeleteIntent(PendingIntent.getBroadcast(context, progress.sessionId.hashCode(),
                Intent(context, BackupStopReceiver::class.java).setAction(DISMISS).putExtra("session", progress.sessionId),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
        val known = progress.total > 0 || progress.totalBytes > 0 || progress.resumeFloor > 0 || progress.completed
        val percent = (backupFraction(progress) * 100).toInt()
        if (progress.running || progress.paused) {
            builder.setProgress(100, percent, !known)
            if (Build.VERSION.SDK_INT >= 36) builder.setStyle(NotificationCompat.ProgressStyle()
                .setProgressSegments(listOf(NotificationCompat.ProgressStyle.Segment(100)))
                .setProgress(percent).setProgressIndeterminate(!known))
        }
        if (progress.running) {
            val rate = backupRate(progress, SystemClock.elapsedRealtime())
            val detail = buildList {
                val isGenericPhase = progress.phase.isBlank() || progress.phase == "Copying items" ||
                    progress.phase == "Backing up items" || progress.phase == "Preparing backup" ||
                    progress.phase == "Preparing restore"
                val phaseLabel = backupPhaseLabel(context, progress.phase)
                if (!isGenericPhase && phaseLabel != summary) add(phaseLabel)
                if (progress.cloudTransfer) add(context.getString(R.string.notification_backup_speed, android.text.format.Formatter.formatFileSize(context, rate)))
            }.joinToString(" · ")
            if (detail.isNotBlank()) builder.setSubText(detail)
            builder.addAction(0, context.getString(R.string.notification_backup_pause), PendingIntent.getBroadcast(context, progress.sessionId.hashCode(),
                Intent(context, BackupStopReceiver::class.java).setAction(STOP).putExtra("session", progress.sessionId),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            val dismissed = BackupService.get(context).settings.liveUpdateDismissed(progress.sessionId)
            // A resumed user request is still the same activity. Scheduled maintenance is ordinary.
            builder.setRequestPromotedOngoing(progress.userInitiated && !dismissed)
            val shortText = when {
                progress.completed -> context.getString(R.string.common_done)
                progress.paused -> context.getString(R.string.notification_backup_short_paused)
                known -> context.getString(R.string.notification_backup_percent, percent)
                progress.restoreRun -> context.getString(R.string.notification_backup_short_restore)
                else -> context.getString(R.string.notification_backup_short_backup)
            }
            builder.setShortCriticalText(shortText)
        } else if (progress.paused) {
            val shortText = context.getString(R.string.notification_backup_short_paused)
            builder.setShortCriticalText(shortText)
            val intent = Intent(context, BackupTransferService::class.java).setAction(BackupTransferService.RESUME)
                .putExtra("session", progress.sessionId)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            builder.addAction(0, context.getString(R.string.notification_backup_resume), if (Build.VERSION.SDK_INT >= 26)
                PendingIntent.getForegroundService(context, progress.sessionId.hashCode(), intent, flags) else
                PendingIntent.getService(context, progress.sessionId.hashCode(), intent, flags))
        }
        return builder.build()
    }
    fun foreground(context: Context, id: UUID): ForegroundInfo {
        val current = BackupService.get(context).progress.value
        val initial = if (current.running) current else BackupProgress(running = true, sessionId = id.toString(), notificationId = WORK_ID)
        val notification = notification(context, initial)
        return if (Build.VERSION.SDK_INT >= 29) ForegroundInfo(initial.notificationId, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        else ForegroundInfo(initial.notificationId, notification)
    }
    fun update(context: Context, progress: BackupProgress) {
        if (!progress.transferRun) return
        if (!progress.running && BackupService.get(context).settings.liveUpdateDismissed(progress.sessionId)) return
        manager(context).notify(if (progress.running) progress.notificationId else RESULT_ID, notification(context, progress))
    }
    fun begin(context: Context) { manager(context).cancel(RESULT_ID) }
    fun finished(context: Context, progress: BackupProgress) {
        if (progress.transferRun && !progress.running && !BackupService.get(context).settings.liveUpdateDismissed(progress.sessionId))
            manager(context).notify(RESULT_ID, notification(context, progress))
    }
}

class BackupStopReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == "com.hanan_bhatti.cobalt.backup.DISMISS") {
            intent.getStringExtra("session")?.let { BackupSettingsStore(context).dismissLiveUpdate(it) }
        } else {
            val coordinator = BackupService.get(context)
            if (intent.getStringExtra("session") == coordinator.progress.value.sessionId) coordinator.cancel()
        }
    }
}
