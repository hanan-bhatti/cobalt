package com.hanan_bhatti.cobalt.backup

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** Keep changes arriving during a copy in the same coordinated run. */
internal suspend fun backupCatchupBatches(
    full: Boolean,
    requestedVersion: () -> Long,
    pending: () -> Boolean,
    mayContinue: () -> Boolean,
    onCopiedVersion: (Long) -> Unit = {},
    copy: suspend (full: Boolean) -> Boolean
): Boolean {
    var completeCopy = full
    while (true) {
        currentCoroutineContext().ensureActive()
        val version = requestedVersion()
        val successful = copy(completeCopy)
        if (successful) onCopiedVersion(version)
        // Storage failures keep WorkManager's backoff; a paused/cancelled backup
        // must not be restarted by this loop. Only the first batch is a full copy.
        if (!successful || !mayContinue() || (!pending() && requestedVersion() == version)) return successful
        completeCopy = false
    }
}
