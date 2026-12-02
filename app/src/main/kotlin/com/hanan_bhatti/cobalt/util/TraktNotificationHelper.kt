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

package com.hanan_bhatti.cobalt.util

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.hanan_bhatti.cobalt.MainActivity
import com.hanan_bhatti.cobalt.R

object TraktNotificationHelper {

    const val CHANNEL_ID = "cobalt_trakt_sync_silent"
    private const val LEGACY_CHANNEL_ID = "cobalt_trakt_sync"
    const val NOTIFICATION_ID = 2028

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

            // Purge the noisy legacy channel if it exists on device
            try {
                manager.deleteNotificationChannel(LEGACY_CHANNEL_ID)
            } catch (_: Exception) {}

            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notification_trakt_channel),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = context.getString(R.string.notification_trakt_channel_description)
                setShowBadge(false)
                enableVibration(false)
                vibrationPattern = null
                setSound(null, null)
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun showProgressNotification(
        context: Context,
        message: String,
        current: Int = 0,
        total: Int = 0,
        indeterminate: Boolean = true
    ) {
        ensureChannel(context)
        val notificationManager = NotificationManagerCompat.from(context)
        if (!notificationManager.areNotificationsEnabled()) return

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_trakt)
            .setColor(android.graphics.Color.parseColor("#ED1C24")) // Trakt brand red
            .setContentTitle(context.getString(R.string.notification_trakt_syncing))
            .setContentText(message)
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setSound(null)
            .setVibrate(null)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)

        if (indeterminate || total <= 0) {
            builder.setProgress(0, 0, true)
        } else {
            builder.setProgress(total, current, false)
        }

        try {
            notificationManager.notify(NOTIFICATION_ID, builder.build())
        } catch (_: SecurityException) {
        } catch (_: Exception) {}
    }

    fun showCompleteNotification(
        context: Context,
        summary: String
    ) {
        ensureChannel(context)
        val notificationManager = NotificationManagerCompat.from(context)
        if (!notificationManager.areNotificationsEnabled()) return

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_trakt)
            .setColor(android.graphics.Color.parseColor("#ED1C24"))
            .setContentTitle(context.getString(R.string.notification_trakt_complete))
            .setContentText(summary)
            .setStyle(NotificationCompat.BigTextStyle().bigText(summary))
            .setOngoing(false)
            .setAutoCancel(true)
            .setSilent(true)
            .setSound(null)
            .setVibrate(null)
            .setTimeoutAfter(8_000L)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)

        try {
            notificationManager.notify(NOTIFICATION_ID, builder.build())
        } catch (_: SecurityException) {
        } catch (_: Exception) {}
    }

    fun showErrorNotification(
        context: Context,
        errorMessage: String
    ) {
        ensureChannel(context)
        val notificationManager = NotificationManagerCompat.from(context)
        if (!notificationManager.areNotificationsEnabled()) return

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_trakt)
            .setColor(android.graphics.Color.parseColor("#EF4444"))
            .setContentTitle(context.getString(R.string.notification_trakt_issue))
            .setContentText(errorMessage)
            .setOngoing(false)
            .setAutoCancel(true)
            .setSilent(true)
            .setSound(null)
            .setVibrate(null)
            .setTimeoutAfter(15_000L)
            .setPriority(NotificationCompat.PRIORITY_LOW)

        try {
            notificationManager.notify(NOTIFICATION_ID, builder.build())
        } catch (_: SecurityException) {
        } catch (_: Exception) {}
    }

    fun cancelNotification(context: Context) {
        try {
            NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
        } catch (_: Exception) {}
    }
}
