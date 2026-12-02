package com.hanan_bhatti.cobalt.util

import android.content.Context
import android.text.format.Formatter
import androidx.core.os.ConfigurationCompat
import com.hanan_bhatti.cobalt.R
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.FormatStyle
import java.util.Locale

internal fun ReleaseFeedError.localizedMessage(context: Context): String = when (this) {
    ReleaseFeedError.MissingCache -> context.getString(R.string.release_missing_cache)
    ReleaseFeedError.RateLimited -> context.getString(R.string.release_rate_limited)
    ReleaseFeedError.Connection -> context.getString(R.string.release_connection_failed)
    ReleaseFeedError.InvalidData -> context.getString(R.string.release_invalid_data)
    ReleaseFeedError.RefreshFailed -> context.getString(R.string.release_refresh_failed)
    ReleaseFeedError.ApkUnavailable -> context.getString(R.string.release_apk_unavailable)
    is ReleaseFeedError.Http -> context.getString(R.string.release_http_failed, status)
}

internal fun formatReleaseDate(context: Context, date: String): String {
    if (date.isBlank()) return date
    if (date.equals("Unreleased", ignoreCase = true)) return context.getString(R.string.release_upcoming)
    val locale = ConfigurationCompat.getLocales(context.resources.configuration)[0] ?: Locale.getDefault()
    return try {
        LocalDate.parse(date).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
    } catch (_: DateTimeParseException) {
        date // Bundled release notes can contain a non-ISO date heading.
    }
}

internal fun formatReleaseSize(context: Context, bytes: Long?): String? =
    bytes?.takeIf { it > 0 }?.let { Formatter.formatFileSize(context, it) }
