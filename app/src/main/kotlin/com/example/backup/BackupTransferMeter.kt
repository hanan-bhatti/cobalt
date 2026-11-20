package com.example.backup

import android.os.SystemClock

/** Counts request-body bytes written to the connection, separately from verified backup bytes. */
internal class BackupTransferMeter(private val publish: (sent: Long, total: Long, rate: Long, at: Long, network: String, uploaded: Long) -> Unit) {
    private var started = 0L
    private var lastPublished = 0L
    private var lastSample = 0L
    private var sampleBytes = 0L
    private var rate = 0L
    private var uploaded = 0L
    private var requestSent = 0L
    private var lastUploadAt = 0L

    fun update(sent: Long, total: Long, network: String) {
        val now = SystemClock.elapsedRealtime()
        if (sent == 0L && network == "Uploading") {
            if (started == 0L) { started = now; lastSample = now }
            requestSent = 0L
        }
        if (network == "Uploading") {
            val delta = (sent - requestSent).coerceAtLeast(0L)
            uploaded += delta
            if (delta > 0) lastUploadAt = now
            requestSent = sent
        }
        val elapsed = now - lastSample
        if (elapsed >= 250L && network == "Uploading") {
            val current = ((uploaded - sampleBytes).coerceAtLeast(0) * 1000L / elapsed)
            rate = if (rate == 0L) current else (rate + current) / 2
            lastSample = now
            sampleBytes = uploaded
        }
        if (network != "Uploading" || sent == 0L || sent == total || now - lastPublished >= 250L) {
            lastPublished = now
            publish(sent, total, if (started > 0 && now - started >= 250L) rate else 0L, lastUploadAt, network, uploaded)
        }
    }
}
