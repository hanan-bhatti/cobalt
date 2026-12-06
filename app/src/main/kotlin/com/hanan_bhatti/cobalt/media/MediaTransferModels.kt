package com.hanan_bhatti.cobalt.media

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.IOException
import java.util.Locale

enum class MediaTransferErrorKind {
    LOW_STORAGE,
    SOURCE_UNAVAILABLE,
    PERMISSION_DENIED,
    IO_FAILED
}

data class MediaTransferError(
    val kind: MediaTransferErrorKind,
    val title: String,
    val message: String,
    val retryable: Boolean = true,
    val canOpenStorageSettings: Boolean = false,
    val canPickReplacement: Boolean = false
)

class MediaTransferException(
    val transferError: MediaTransferError,
    cause: Throwable? = null
) : IOException(transferError.message, cause)

data class MediaTransferProgress(
    val active: Boolean = false,
    val bytesTransferred: Long = 0L,
    val totalBytes: Long = -1L,
    val speedBytesPerSec: Double = 0.0,
    val label: String = ""
) {
    val fraction: Float?
        get() = if (totalBytes > 0L) (bytesTransferred.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else null
}

/**
 * Computes smoothed transfer speed using an Exponential Moving Average (EMA)
 * throttled at ~180 ms intervals so UI readouts remain steady.
 */
class TransferSpeedTracker {
    private var lastBytes = 0L
    private var lastTimeMs = System.currentTimeMillis()
    private var smoothedBps = 0.0

    fun update(bytesRead: Long, force: Boolean = false): Double {
        val now = System.currentTimeMillis()
        val dtSec = (now - lastTimeMs) / 1000.0
        if (force || dtSec >= 0.18) {
            if (dtSec > 0.001) {
                val delta = (bytesRead - lastBytes).coerceAtLeast(0L)
                val instant = delta / dtSec
                smoothedBps = if (smoothedBps <= 0.0) instant else (0.3 * instant) + (0.7 * smoothedBps)
            }
            lastBytes = bytesRead
            lastTimeMs = now
        }
        return smoothedBps
    }
}

object MediaTransferUtils {
    private const val STORAGE_HEADROOM_BYTES = 32L * 1024L * 1024L

    fun queryUriSize(context: Context, uri: Uri): Long {
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (idx >= 0 && !cursor.isNull(idx)) {
                        val size = cursor.getLong(idx)
                        if (size > 0L) return size
                    }
                }
            }
        }
        runCatching {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                if (afd.length > 0L) return afd.length
            }
        }
        return -1L
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 0L) return ""
        val kb = 1024.0
        val mb = kb * 1024.0
        val gb = mb * 1024.0
        return when {
            bytes >= gb -> String.format(Locale.US, "%.2f GB", bytes / gb)
            bytes >= mb -> String.format(Locale.US, "%.1f MB", bytes / mb)
            bytes >= kb -> String.format(Locale.US, "%.0f KB", bytes / kb)
            else -> "$bytes B"
        }
    }

    fun formatSpeed(bytesPerSec: Double): String {
        if (bytesPerSec <= 1.0) return "0.0 MB/s"
        val mb = 1024.0 * 1024.0
        val kb = 1024.0
        return when {
            bytesPerSec >= mb -> String.format(Locale.US, "%.1f MB/s", bytesPerSec / mb)
            bytesPerSec >= kb -> String.format(Locale.US, "%.0f KB/s", bytesPerSec / kb)
            else -> String.format(Locale.US, "%.0f B/s", bytesPerSec)
        }
    }

    fun checkFreeSpace(destDir: File, requiredBytes: Long) {
        if (requiredBytes <= 0L) return
        val available = destDir.usableSpace
        if (available > 0L && available < requiredBytes + STORAGE_HEADROOM_BYTES) {
            throw MediaTransferException(
                MediaTransferError(
                    kind = MediaTransferErrorKind.LOW_STORAGE,
                    title = "Not enough storage space",
                    message = "This file needs ${formatBytes(requiredBytes)}, but only ${formatBytes(available)} is free. Free up space and try again.",
                    retryable = true,
                    canOpenStorageSettings = true,
                    canPickReplacement = false
                )
            )
        }
    }

    fun toUserError(throwable: Throwable, isVideo: Boolean = true): MediaTransferError {
        if (throwable is MediaTransferException) return throwable.transferError
        val noun = if (isVideo) "video" else "file"
        return when {
            throwable is SecurityException -> MediaTransferError(
                kind = MediaTransferErrorKind.PERMISSION_DENIED,
                title = "Access expired",
                message = "Your phone no longer grants access to the original $noun. Pick it again to save a copy in Cobalt.",
                retryable = false,
                canPickReplacement = true
            )
            throwable is FileNotFoundException ||
                throwable.message?.contains("ENOENT", ignoreCase = true) == true -> MediaTransferError(
                kind = MediaTransferErrorKind.SOURCE_UNAVAILABLE,
                title = "Original $noun not found",
                message = "The original $noun was moved or deleted from your device before Cobalt could copy it.",
                retryable = false,
                canPickReplacement = true
            )
            throwable.message?.contains("ENOSPC", ignoreCase = true) == true ||
                throwable.message?.contains("No space", ignoreCase = true) == true -> MediaTransferError(
                kind = MediaTransferErrorKind.LOW_STORAGE,
                title = "Device storage full",
                message = "There isn't enough free space on your device to save this $noun. Free up space and try again.",
                retryable = true,
                canOpenStorageSettings = true
            )
            else -> MediaTransferError(
                kind = MediaTransferErrorKind.IO_FAILED,
                title = "Couldn't copy $noun",
                message = "Something interrupted saving this $noun into Cobalt. Check free storage and try again.",
                retryable = true,
                canPickReplacement = true
            )
        }
    }

    fun copyUriToFileWithProgress(
        context: Context,
        uri: Uri,
        destFile: File,
        isVideo: Boolean = true,
        onProgress: (bytesCopied: Long, totalBytes: Long, speedBps: Double) -> Unit
    ): Long {
        val parent = destFile.parentFile ?: context.filesDir
        if (!parent.exists()) parent.mkdirs()
        val totalBytes = queryUriSize(context, uri)
        checkFreeSpace(parent, totalBytes)

        val tempFile = File(parent, "${destFile.name}.tmp")
        val tracker = TransferSpeedTracker()
        var copied = 0L
        try {
            val stream = context.contentResolver.openInputStream(uri)
                ?: context.contentResolver.openAssetFileDescriptor(uri, "r")?.createInputStream()
                ?: throw FileNotFoundException("Original file unavailable")

            stream.use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var lastEmitMs = 0L
                    while (true) {
                        if (Thread.currentThread().isInterrupted) {
                            throw InterruptedException("Cancelled")
                        }
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        copied += read
                        val now = System.currentTimeMillis()
                        val speed = tracker.update(copied)
                        if (now - lastEmitMs >= 120L) {
                            lastEmitMs = now
                            onProgress(copied, totalBytes, speed)
                        }
                    }
                    output.flush()
                    runCatching { output.fd.sync() }
                }
            }
            onProgress(copied, if (totalBytes > 0L) totalBytes else copied, tracker.update(copied, force = true))
            if (copied <= 0L) {
                throw FileNotFoundException("Original file is empty or unavailable")
            }
            if (destFile.exists()) destFile.delete()
            if (!tempFile.renameTo(destFile)) {
                throw IOException("Could not finalize saved file")
            }
            return copied
        } catch (t: Throwable) {
            runCatching { tempFile.delete() }
            if (t is MediaTransferException) throw t
            throw MediaTransferException(toUserError(t, isVideo = isVideo), t)
        }
    }
}
