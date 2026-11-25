package com.example.backup

/** Item/data progress reserves the final part for verification and publication. */
internal fun backupFraction(progress: BackupProgress): Float {
    if (progress.completed) return 1f
    // Count each finished item as one unit of metadata work as well as its payload.
    // A metadata-only item must advance the bar even when another item owns most bytes.
    val itemUnit = if (progress.totalBytes > 0)
        (progress.totalBytes.toDouble() / progress.total.coerceAtLeast(1) * 0.05).coerceIn(1.0, 65536.0) else 1.0
    val planned = progress.totalBytes.toDouble() + progress.total * itemUnit
    val finished = progress.processedBytes.toDouble() + progress.processed * itemUnit
    val copying = if (planned > 0) (finished / planned).coerceIn(0.0, 1.0) else 0.0
    val stage = if (progress.phase == "Save location complete") 0.0 else if (progress.restoreRun && !progress.restoreReview) {
        when (progress.phase) {
            "Restoring items" -> 0.6 + 0.39 * (if (progress.total > 0) progress.processed.toDouble() / progress.total else 0.0)
            "Restoring preferences", "Finishing restore" -> 0.99
            else -> 0.6 * (if (progress.totalBytes > 0) progress.processedBytes.toDouble() / progress.totalBytes else copying)
        }
    } else if (progress.checkRun) {
        if (progress.total > 0) 0.99 * progress.processed / progress.total else 0.0
    } else when (progress.phase) {
        "Verifying saved files" -> 0.85 + 0.13 * (if (progress.phaseTotal > 0) progress.phaseProcessed.toDouble() / progress.phaseTotal else 0.0)
        "Publishing backup index", "Calculating saved size", "Cleaning up older backup files", "Already up to date" -> 0.99
        else -> copying * 0.85
    }.coerceIn(0.0, 0.99)
    val fraction = ((progress.completedDestinations + stage) / progress.totalDestinations.coerceAtLeast(1)).toFloat()
    return maxOf(fraction, progress.resumeFloor).coerceIn(0f, 0.99f)
}

internal const val BACKUP_RATE_WINDOW_MILLIS = 8_000L
internal const val BACKUP_RATE_UPDATE_MILLIS = 1_000L

/** Recent traffic average, including upload and verification downloads; expires after an idle window. */
internal fun backupRate(progress: BackupProgress, tick: Long, currentTime: Long = tick): Long {
    // A presentation ticker can precede a fresh transfer callback. Read the current
    // monotonic clock at rendering too; a negative sample age must not flash zero.
    val now = maxOf(tick, currentTime)
    return if (progress.running && progress.transferUpdatedAt > 0 && now - progress.transferUpdatedAt in 0 until BACKUP_RATE_WINDOW_MILLIS)
        progress.uploadBytesPerSecond.coerceAtLeast(0) else 0
}

internal enum class BackupNotice { Neutral, Warning, Error, Success }
internal fun backupNotice(progress: BackupProgress): BackupNotice = when {
    progress.warning -> BackupNotice.Warning
    progress.error -> BackupNotice.Error
    progress.completed && !progress.restoreReview -> BackupNotice.Success
    progress.paused -> BackupNotice.Warning
    else -> BackupNotice.Neutral
}

internal fun backupStageEstimate(progress: BackupProgress, now: Long): Long? {
    if (!progress.running || progress.phaseStartedAt <= 0) return null
    val copying = progress.phase == "Copying items" || progress.restoreRun && progress.phase == "Checking selected files"
    if (copying && progress.totalBytes > 0) {
        val measured = progress.processedBytes - progress.phaseStartBytes
        val elapsed = (now - progress.phaseStartedAt).coerceAtLeast(0)
        return if (measured >= 1024 * 1024 && elapsed >= 2000 && progress.totalBytes > progress.processedBytes)
            (elapsed.toDouble() * (progress.totalBytes - progress.processedBytes) / measured / 1000).toLong().coerceAtLeast(1) else null
    }
    val done = if (copying) progress.processed else progress.phaseProcessed
    val total = if (copying) progress.total else progress.phaseTotal
    val measured = if (copying) done - progress.phaseStartProcessed else done
    val elapsed = (now - progress.phaseStartedAt).coerceAtLeast(0)
    return if (measured >= 3 && elapsed >= 2000 && total > done)
        (elapsed * (total - done) / measured / 1000).coerceAtLeast(1) else null
}

internal fun backupProgressSummary(context: android.content.Context, progress: BackupProgress): String = when {
    progress.paused && progress.total > 0 -> context.getString(
        if (progress.checkRun) com.example.R.string.backup_files_paused else com.example.R.string.backup_items_paused,
        progress.processed, progress.total
    )
    progress.paused -> context.getString(com.example.R.string.notification_backup_resume_ready)
    progress.phase == "Already up to date" -> context.getString(com.example.R.string.backup_no_files_copied)
    progress.phase == "Stopping backup" -> context.getString(com.example.R.string.backup_saving_progress)
    progress.total > 0 -> context.getString(
        if (progress.checkRun || progress.restoreRun && progress.phase != "Restoring items")
            com.example.R.string.backup_files_progress else com.example.R.string.backup_items_progress,
        progress.processed, progress.total
    )
    else -> progress.phase.ifBlank { context.getString(com.example.R.string.backup_preparing) }
}

/** Operation values are also used by transfer logic. Resolve their labels at display time. */
internal fun backupOperationLabel(context: android.content.Context, operation: String): String {
    val label = when (operation) {
        "Opening backup" -> com.example.R.string.backup_operation_opening
        "Restoring backup" -> com.example.R.string.backup_operation_restoring
        "Checking backup" -> com.example.R.string.backup_operation_checking
        "Copying recent changes" -> com.example.R.string.backup_operation_copying_changes
        "", "Backing up" -> com.example.R.string.notification_backup_running
        else -> return operation
    }
    return context.getString(label)
}

internal fun backupOperationName(progress: BackupProgress): String = when {
    progress.restoreRun && progress.restoreReview -> "Opening backup"
    progress.restoreRun -> "Restoring backup"
    progress.checkRun -> "Checking backup"
    else -> "Backing up"
}

internal fun backupDuration(context: android.content.Context, seconds: Long): String = when {
    seconds < 60 -> context.getString(com.example.R.string.backup_eta_seconds, seconds)
    seconds < 3600 -> context.getString(com.example.R.string.backup_eta_minutes, (seconds + 59) / 60)
    else -> context.getString(com.example.R.string.backup_eta_hours_minutes, seconds / 3600, (seconds % 3600) / 60)
}

/** Elapsed time is measured, so it must not use the estimate's upward rounding. */
internal fun backupElapsedDuration(seconds: Long): String = when {
    seconds < 60 -> "${seconds.coerceAtLeast(0)}s"
    seconds < 3600 -> "${seconds / 60}m ${seconds % 60}s"
    else -> "${seconds / 3600}h ${seconds % 3600 / 60}m ${seconds % 60}s"
}
