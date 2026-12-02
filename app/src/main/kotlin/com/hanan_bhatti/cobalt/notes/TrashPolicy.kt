package com.hanan_bhatti.cobalt.notes

object TrashPolicy {
    const val RETENTION_DAYS = 30
    const val RETENTION_MS = RETENTION_DAYS * 24 * 60 * 60 * 1000L
    const val UNDO_GRACE_MS = 30_000L
    const val UNDO_TOAST_MS = 4_000L
    fun deletionAction(context: android.content.Context, enabled: Boolean): String =
        context.getString(if (enabled) com.hanan_bhatti.cobalt.R.string.trash_move else com.hanan_bhatti.cobalt.R.string.trash_delete)

    internal fun deletionMessageResource(enabled: Boolean, plural: Boolean): Int = when {
        enabled && plural -> com.hanan_bhatti.cobalt.R.string.trash_move_many_body
        enabled -> com.hanan_bhatti.cobalt.R.string.trash_move_one_body
        plural -> com.hanan_bhatti.cobalt.R.string.trash_delete_many_body
        else -> com.hanan_bhatti.cobalt.R.string.trash_delete_one_body
    }

    fun deletionMessage(context: android.content.Context, enabled: Boolean, plural: Boolean = false): String =
        if (enabled) context.getString(deletionMessageResource(enabled, plural), RETENTION_DAYS)
        else context.getString(deletionMessageResource(enabled, plural), UNDO_TOAST_MS / 1000)

    fun expiresAt(now: Long, enabled: Boolean): Long = Math.addExact(now, if (enabled) RETENTION_MS else UNDO_GRACE_MS)
    fun daysRemaining(now: Long, expiresAt: Long): Int =
        ((expiresAt - now).coerceIn(0, RETENTION_MS).let { (it + 86_399_999) / 86_400_000 }).toInt()
}
