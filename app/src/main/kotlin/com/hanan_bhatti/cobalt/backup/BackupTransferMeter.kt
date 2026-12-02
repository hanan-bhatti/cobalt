package com.hanan_bhatti.cobalt.backup

import android.os.SystemClock

/** Request-body traffic, including verification reads; durable uploaded bytes remain separate. */
internal class BackupTransferMeter(private val publish: (Long, Long, Long, Long, String, Long, String) -> Unit) {
    private data class TrafficSample(val at: Long, var bytes: Long)
    private val samples = java.util.ArrayDeque<TrafficSample>()
    private var startedAt: Long? = null
    private var lastPublished = 0L
    private var lastSample = 0L
    private var recentBytes = 0L
    private var uploaded = 0L
    private var requestSent = 0L
    private var lastTransferAt = 0L
    private var rate = 0L
    private var direction = ""

    fun update(sent: Long, total: Long, activity: String) {
        val now = SystemClock.elapsedRealtime()
        val transferring = activity == "Uploading" || activity == "Downloading"
        if (transferring) {
            if (startedAt == null || sent == 0L && lastTransferAt > 0 &&
                now - lastTransferAt >= BACKUP_RATE_WINDOW_MILLIS) {
                startedAt = now
                samples.clear()
                recentBytes = 0
                rate = 0
                lastSample = now
            }
            if (sent == 0L || activity != direction || sent < requestSent) requestSent = 0
            direction = activity
            val delta = (sent - requestSent).coerceAtLeast(0)
            if (activity == "Uploading") uploaded += delta
            if (delta > 0) {
                lastTransferAt = now
                val bucketAt = now - now % 250L
                val bucket = samples.peekLast()
                if (bucket?.at == bucketAt) bucket.bytes += delta else samples.addLast(TrafficSample(bucketAt, delta))
                recentBytes += delta
            }
            requestSent = sent
        }
        while (samples.peekFirst()?.at?.let { it <= now - BACKUP_RATE_WINDOW_MILLIS } == true) {
            recentBytes -= samples.removeFirst().bytes
        }
        val windowStart = startedAt ?: now
        if (now - lastSample >= BACKUP_RATE_UPDATE_MILLIS ||
            rate == 0L && recentBytes > 0L && now - windowStart >= 250L) {
            // Keep an eight-second traffic average and refresh its value at most
            // once a second. The first measurable traffic can appear promptly.
            val elapsed = (now - windowStart).coerceIn(250L, BACKUP_RATE_WINDOW_MILLIS)
            rate = recentBytes * 1000L / elapsed
            lastSample = now
        }
        if (!transferring || sent == 0L || sent == total || now - lastPublished >= 250L) {
            lastPublished = now
            publish(sent, total, rate, lastTransferAt, activity, uploaded, direction)
        }
    }
}
