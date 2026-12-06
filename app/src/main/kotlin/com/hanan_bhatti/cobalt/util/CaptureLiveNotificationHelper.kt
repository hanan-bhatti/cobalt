package com.hanan_bhatti.cobalt.util

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.hanan_bhatti.cobalt.R

object CaptureLiveNotificationHelper {

    const val CHANNEL_ID = "capture_live_channel"
    const val AUDIO_NOTIFICATION_ID = 4101
    const val SCREEN_RECORD_NOTIFICATION_ID = 4102

    const val ACTION_TOGGLE_PAUSE = "com.hanan_bhatti.cobalt.CAPTURE_TOGGLE_PAUSE"
    const val ACTION_STOP_SAVE = "com.hanan_bhatti.cobalt.CAPTURE_STOP_SAVE"
    const val ACTION_EXPAND_WAVEFORM = "com.hanan_bhatti.cobalt.CAPTURE_EXPAND_WAVEFORM"

    fun isLiveUpdateSupported(): Boolean = Build.VERSION.SDK_INT >= 36

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Capture & Recording",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Live recording status and controls"
                    setShowBadge(false)
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    fun showAudioRecordingNotification(
        context: Context,
        isPaused: Boolean,
        elapsedMs: Long
    ) {
        ensureChannel(context)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val expandIntent = PendingIntent.getBroadcast(
            context,
            101,
            Intent(ACTION_EXPAND_WAVEFORM).setPackage(context.packageName),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val pauseIntent = PendingIntent.getBroadcast(
            context,
            102,
            Intent(ACTION_TOGGLE_PAUSE).setPackage(context.packageName),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getBroadcast(
            context,
            103,
            Intent(ACTION_STOP_SAVE).setPackage(context.packageName),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (isPaused) {
            context.getString(R.string.capture_audio_paused)
        } else {
            context.getString(R.string.capture_audio_recording)
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_custom_voice)
            .setContentTitle(title)
            .setContentText(formatDuration(elapsedMs))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setUsesChronometer(!isPaused)
            .setWhen(System.currentTimeMillis() - elapsedMs)
            .setContentIntent(expandIntent)
            .addAction(
                0,
                context.getString(if (isPaused) R.string.capture_resume else R.string.capture_pause),
                pauseIntent
            )
            .addAction(
                0,
                context.getString(R.string.capture_stop_save),
                stopIntent
            )
            .setCategory(NotificationCompat.CATEGORY_STATUS)

        val notification = builder.build()
        if (isLiveUpdateSupported()) {
            try {
                // Request promoted ongoing status (Live Update) on Android 16/17+
                val method = Notification.Builder::class.java.methods.firstOrNull {
                    it.name == "setRequestPromotedOngoing" && it.parameterTypes.size == 1
                }
                if (method != null) {
                    val nativeBuilder = Notification.Builder.recoverBuilder(context, notification)
                    method.invoke(nativeBuilder, true)
                    nm.notify(AUDIO_NOTIFICATION_ID, nativeBuilder.build())
                    return
                }
            } catch (_: Exception) {
            }
        }
        nm.notify(AUDIO_NOTIFICATION_ID, notification)
    }

    fun showScreenRecordingNotification(
        context: Context,
        elapsedMs: Long
    ) {
        ensureChannel(context)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val stopIntent = PendingIntent.getBroadcast(
            context,
            201,
            Intent(ACTION_STOP_SAVE).setPackage(context.packageName),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_custom_movie)
            .setContentTitle(context.getString(R.string.capture_screen_recording))
            .setContentText(formatDuration(elapsedMs))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setUsesChronometer(true)
            .setWhen(System.currentTimeMillis() - elapsedMs)
            .addAction(0, context.getString(R.string.capture_stop_save), stopIntent)
            .setCategory(NotificationCompat.CATEGORY_STATUS)

        val notification = builder.build()
        if (isLiveUpdateSupported()) {
            try {
                val method = Notification.Builder::class.java.methods.firstOrNull {
                    it.name == "setRequestPromotedOngoing" && it.parameterTypes.size == 1
                }
                if (method != null) {
                    val nativeBuilder = Notification.Builder.recoverBuilder(context, notification)
                    method.invoke(nativeBuilder, true)
                    nm.notify(SCREEN_RECORD_NOTIFICATION_ID, nativeBuilder.build())
                    return
                }
            } catch (_: Exception) {
            }
        }
        nm.notify(SCREEN_RECORD_NOTIFICATION_ID, notification)
    }

    fun dismiss(context: Context, notificationId: Int) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(notificationId)
    }

    fun formatDuration(ms: Long): String {
        val totalSec = (ms / 1000L).coerceAtLeast(0L)
        val mins = totalSec / 60L
        val secs = totalSec % 60L
        return String.format("%02d:%02d", mins, secs)
    }
}
