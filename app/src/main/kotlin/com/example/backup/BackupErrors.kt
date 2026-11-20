package com.example.backup

import android.database.sqlite.SQLiteFullException
import android.system.ErrnoException
import android.system.OsConstants
import kotlinx.coroutines.CancellationException
import java.io.FilterInputStream
import java.io.InputStream
import java.security.GeneralSecurityException

/** A source failure is isolated to one item. Destination failures must stop publication. */
class BackupSourceException(val code: String, val part: String, cause: Throwable? = null) :
    java.io.IOException(code, cause)

class BackupStorageException(val code: String, message: String, cause: Throwable? = null) :
    java.io.IOException(message, cause)

internal class BackupSourceInputStream(input: InputStream, private val part: String) : FilterInputStream(input) {
    private inline fun <T> readSource(block: () -> T): T = try { block() } catch (cancel: CancellationException) {
        throw cancel
    } catch (failure: Exception) {
        val code = when (part) { "body" -> "body_missing"; "history" -> "history_missing"; "draft" -> "draft_missing"; else -> "attachment_missing" }
        throw BackupSourceException(code, part, failure)
    }
    override fun read(): Int = readSource { `in`.read() }
    override fun read(bytes: ByteArray, offset: Int, length: Int): Int = readSource { `in`.read(bytes, offset, length) }
    override fun close() = readSource { `in`.close() }
}

internal fun isBackupCorruption(failure: Throwable): Boolean = failure is GeneralSecurityException ||
    failure is IllegalArgumentException || failure is com.squareup.moshi.JsonDataException ||
    failure is com.squareup.moshi.JsonEncodingException || failure is java.util.zip.ZipException ||
    failure is BackupStorageException && failure.code == "missing"

internal fun backupFailureMessage(failure: Throwable): String {
    val chain = generateSequence(failure) { it.cause }.take(12).toList()
    if (chain.any { it is SQLiteFullException || it is ErrnoException && it.errno == OsConstants.ENOSPC ||
            it.message?.contains("ENOSPC", ignoreCase = true) == true ||
            it.message?.contains("No space left", ignoreCase = true) == true }) {
        return "Storage is full. Your previous backup is safe. Free space in the save location, then retry."
    }
    return when (failure) {
        is BackupStorageException -> failure.message.orEmpty()
        is GeneralSecurityException -> "The backup could not be unlocked or verified. Check your password or recovery key, or choose an older backup."
        is java.net.SocketTimeoutException -> "The cloud request timed out. Check your connection and retry."
        is java.net.UnknownHostException -> "The cloud server address could not be found. Check the address and your connection."
        is java.net.ConnectException -> "A connection to the cloud server could not be opened. Check your connection and provider."
        is javax.net.ssl.SSLException -> "The cloud server’s secure connection could not be verified. Check the server certificate."
        is java.io.InterruptedIOException -> "The cloud request took too long or was interrupted. Retry the backup."
        is SecurityException -> "Folder access was lost. Choose the save location again, then retry."
        else -> failure.message?.takeIf {
            it.length <= 240 && it !in setOf("Failed requirement.", "Check failed.") &&
                !it.contains(Regex("https?://|content://|file://|/data/|/cache/|/storage/|/sdcard/"))
        } ?: "The backup could not finish. Your previous copy is safe. Check folder access and free space, then retry."
    }
}
