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
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.data.model.SavedItemType

object AdaptiveReminderNotificationHelper {

    const val CHANNEL_ID = "cobalt_adaptive_reminders"
    const val NOTIFICATION_ID = 2026
    const val EXTRA_REMINDER_ITEM_ID = "EXTRA_REMINDER_ITEM_ID"
    const val EXTRA_FROM_REMINDER = "EXTRA_FROM_REMINDER"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(com.hanan_bhatti.cobalt.R.string.notification_reminders_channel),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(com.hanan_bhatti.cobalt.R.string.notification_reminders_channel_description)
                enableLights(true)
                lightColor = android.graphics.Color.parseColor("#F59E0B")
                enableVibration(true)
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            manager?.createNotificationChannel(channel)
        }
    }

    fun showReminderNotification(
        context: Context,
        item: SavedItem,
        reason: ReminderReason? = null
    ): Boolean {
        ensureChannel(context)

        val notificationManager = NotificationManagerCompat.from(context)
        if (!notificationManager.areNotificationsEnabled()) {
            return false
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_REMINDER_ITEM_ID, item.id)
            putExtra(EXTRA_FROM_REMINDER, true)
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            item.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
        )

        val subtext = item.folders.firstOrNull() ?: when (reason) {
            ReminderReason.Unreviewed -> context.getString(com.hanan_bhatti.cobalt.R.string.notification_reminder_unreviewed)
            ReminderReason.NeverOpened -> context.getString(com.hanan_bhatti.cobalt.R.string.notification_reminder_never_opened)
            is ReminderReason.Inactive -> context.resources.getQuantityString(
                com.hanan_bhatti.cobalt.R.plurals.notification_reminder_inactive, reason.days, reason.days
            )
            is ReminderReason.ActiveFolder -> context.getString(com.hanan_bhatti.cobalt.R.string.notification_reminder_active_folder, reason.name)
            null -> context.getString(com.hanan_bhatti.cobalt.R.string.notification_reminders_source)
        }
        val displayTitle = item.displayTitle(context)
        val rawPreviewBody = item.linkDescription?.takeIf { it.isNotBlank() }
            ?: item.extractedText?.takeIf { it.isNotBlank() }
            ?: if (item.type == SavedItemType.IMAGE || item.type == SavedItemType.VIDEO || item.type == SavedItemType.AUDIO) {
                null
            } else {
                item.content.lines().firstOrNull { it.isNotBlank() }
            }
        val previewBody = ItemTitleResolver.getDisplaySafeDescription(rawPreviewBody.orEmpty(), item.type).takeIf { it.isNotBlank() }
            ?: context.getString(com.hanan_bhatti.cobalt.R.string.notification_reminders_open)

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_custom_reminder)
            .setColor(android.graphics.Color.parseColor("#F59E0B"))
            .setContentTitle(displayTitle)
            .setSubText(subtext)
            .setContentText(previewBody)
            .setStyle(NotificationCompat.BigTextStyle().bigText(previewBody).setSummaryText(subtext))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)

        try {
            notificationManager.notify(NOTIFICATION_ID, builder.build())
            AdaptiveReminderStore(context).recordReminderDispatched(item.id, item.folders)
            return true
        } catch (e: SecurityException) {
            com.hanan_bhatti.cobalt.util.SafeLogger.w("CobaltReminder", "Missing POST_NOTIFICATIONS permission: ${e.message}")
            return false
        } catch (e: Exception) {
            com.hanan_bhatti.cobalt.util.SafeLogger.e("CobaltReminder", "Failed to dispatch reminder notification: ${e.message}")
            return false
        }
    }
}
