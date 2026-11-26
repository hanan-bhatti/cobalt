package com.example.backup

import android.content.Context
import android.database.sqlite.SQLiteFullException
import com.example.R
import android.system.ErrnoException
import android.system.OsConstants
import kotlinx.coroutines.CancellationException
import java.io.FilterInputStream
import java.io.InputStream
import java.security.GeneralSecurityException

/** A source failure is isolated to one item. Destination failures must stop publication. */
class BackupSourceException(val code: String, val part: String, cause: Throwable? = null) :
    java.io.IOException(code, cause)

internal class BackupFormatException(@androidx.annotation.StringRes val messageResource: Int) :
    IllegalArgumentException()

internal class BackupStateException(@androidx.annotation.StringRes val messageResource: Int) :
    IllegalStateException()

class BackupStorageException private constructor(
    val code: String,
    message: String,
    cause: Throwable?,
    @androidx.annotation.StringRes private val messageResource: Int?,
    private val httpStatus: Int?,
    private val httpMethod: String?
) : java.io.IOException(message, cause) {
    constructor(code: String, message: String, cause: Throwable? = null) :
        this(code, message, cause, null, null, null)

    internal constructor(
        code: String,
        @androidx.annotation.StringRes messageResource: Int,
        httpStatus: Int? = null,
        httpMethod: String? = null
    ) : this(code, code, null, messageResource, httpStatus, httpMethod)

    internal val isCloudFailure: Boolean get() = httpStatus != null

    internal fun displayMessage(context: Context): String {
        val text = messageResource?.let { context.getString(it) } ?: message.orEmpty()
        return if (httpStatus != null) {
            context.getString(R.string.backup_storage_http_details, text, httpStatus, httpMethod.orEmpty())
        } else text
    }
}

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

internal fun isBackupStorageFull(failure: Throwable): Boolean =
    generateSequence(failure) { it.cause }.take(12).any { it is SQLiteFullException || it is ErrnoException && it.errno == OsConstants.ENOSPC ||
            it.message?.contains("ENOSPC", ignoreCase = true) == true ||
            it.message?.contains("No space left", ignoreCase = true) == true }

internal fun backupFailureMessage(context: Context, failure: Throwable, restoring: Boolean = false): String {
    if (isBackupStorageFull(failure)) return if (restoring) context.getString(R.string.backup_error_device_full) else context.getString(R.string.backup_error_destination_full)
    return when (failure) {
        is BackupStorageException -> failure.displayMessage(context)
        is BackupFormatException -> context.getString(failure.messageResource)
        is BackupStateException -> context.getString(failure.messageResource)
        is GeneralSecurityException -> context.getString(R.string.backup_error_verify_backup)
        is java.net.SocketTimeoutException -> context.getString(R.string.backup_error_timeout)
        is java.net.UnknownHostException -> context.getString(R.string.backup_error_unknown_host)
        is java.net.ConnectException -> context.getString(R.string.backup_error_connection)
        is javax.net.ssl.SSLException -> context.getString(R.string.backup_error_certificate)
        is java.io.InterruptedIOException -> if (restoring) context.getString(R.string.backup_error_restore_interrupted) else context.getString(R.string.backup_error_interrupted)
        is SecurityException -> context.getString(R.string.backup_error_access)
        else -> failure.message?.takeIf {
            it.length <= 240 && it !in setOf("Failed requirement.", "Check failed.") &&
                !it.contains(Regex("https?://|content://|file://|/data/|/cache/|/storage/|/sdcard/"))
        } ?: if (restoring) context.getString(R.string.backup_error_restore_fallback) else context.getString(R.string.backup_error_fallback)
    }
}

/** After header authentication, an integrity error cannot be fixed by retyping the password. */
internal fun restoreFailureMessage(context: Context, failure: Throwable): String = when {
    isBackupStorageFull(failure) -> context.getString(R.string.backup_error_device_full)
    failure is SecurityException || failure is BackupStorageException && failure.code == "access" &&
        !failure.isCloudFailure -> context.getString(R.string.backup_error_restore_access)
    failure is BackupStorageException && failure.code == "missing" -> context.getString(R.string.backup_error_restore_missing)
    failure is GeneralSecurityException || failure is java.util.zip.ZipException -> context.getString(R.string.backup_error_restore_verify)
    else -> backupFailureMessage(context, failure, restoring = true)
}

internal fun backupCanRetry(failure: Throwable): Boolean = generateSequence(failure) { it.cause }.take(12).any {
    it is BackupStorageException && it.code == "retry" || it is java.net.SocketTimeoutException ||
        it is java.net.UnknownHostException || it is java.net.SocketException ||
        it is java.io.InterruptedIOException && it !is javax.net.ssl.SSLException
}
