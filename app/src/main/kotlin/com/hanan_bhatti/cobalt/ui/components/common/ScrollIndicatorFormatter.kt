package com.hanan_bhatti.cobalt.ui.components.common

import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.data.model.calculateSizeBytes
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Formats adaptive horizontal scrollbar pill labels based on the active sort order
 * on Home and Media Hub screens.
 */
object ScrollIndicatorFormatter {

    fun labelForHome(
        items: List<SavedItem>,
        sortOrder: String,
        fraction: Float
    ): String? {
        val item = itemAtFraction(items, fraction) ?: return null
        return when (sortOrder) {
            "Title A-Z" -> formatInitial(item.title.ifBlank { item.content })
            "Size" -> formatSize(if (item.sizeBytes > 0L) item.sizeBytes else item.calculateSizeBytes())
            else -> formatDate(item.timestamp) // "Newest", "Oldest", or default
        }
    }

    fun labelForMediaHub(
        items: List<SavedItem>,
        sortOrder: String,
        fraction: Float
    ): String? {
        val item = itemAtFraction(items, fraction) ?: return null
        return when (sortOrder) {
            "Rating" -> formatRating(item.rating)
            "Year" -> formatYear(item.releaseYear)
            "Title A-Z" -> formatInitial(item.title)
            else -> formatDate(item.timestamp) // "Newest", "Default"
        }
    }

    private fun itemAtFraction(items: List<SavedItem>, fraction: Float): SavedItem? {
        if (items.isEmpty()) return null
        val clamped = if (fraction.isFinite()) fraction.coerceIn(0f, 1f) else 0f
        val index = (clamped * (items.size - 1)).roundToInt().coerceIn(0, items.lastIndex)
        return items[index]
    }

    private val monthDayFormat = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue() = SimpleDateFormat("MMM d", Locale.getDefault())
    }
    private val fullDateFormat = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue() = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
    }
    private val calendarLocal = object : ThreadLocal<Calendar>() {
        override fun initialValue() = Calendar.getInstance()
    }
    private val dateLocal = object : ThreadLocal<Date>() {
        override fun initialValue() = Date()
    }

    internal fun formatDate(timestamp: Long): String {
        val cal = calendarLocal.get()!!
        val nowMs = System.currentTimeMillis()
        cal.timeInMillis = nowMs
        val nowYear = cal.get(Calendar.YEAR)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val todayStart = cal.timeInMillis

        cal.timeInMillis = timestamp
        val targetYear = cal.get(Calendar.YEAR)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val targetStart = cal.timeInMillis

        val diffDays = ((todayStart - targetStart) / (24L * 60L * 60L * 1000L)).toInt()
        return when {
            diffDays == 0 -> "Today"
            diffDays == 1 -> "Yesterday"
            nowYear == targetYear -> {
                val date = dateLocal.get()!!.apply { time = timestamp }
                monthDayFormat.get()!!.format(date)
            }
            else -> {
                val date = dateLocal.get()!!.apply { time = timestamp }
                fullDateFormat.get()!!.format(date)
            }
        }
    }

    internal fun formatInitial(text: String): String {
        val first = text.trim().firstOrNull()?.uppercaseChar() ?: return "#"
        return if (first.isLetter()) first.toString() else "#"
    }

    internal fun formatSize(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        if (bytes < 1024L) return "< 1 KB"
        val kb = bytes / 1024L
        if (kb < 1024L) return "$kb KB"
        val mb = bytes / (1024.0 * 1024.0)
        if (mb < 1024.0) return "${formatOneDecimal(mb)} MB"
        val gb = bytes / (1024.0 * 1024.0 * 1024.0)
        return "${formatOneDecimal(gb)} GB"
    }

    internal fun formatRating(rating: Double?): String {
        if (rating == null || rating <= 0.0) return "Unrated"
        if (rating < 1.0) return "★ < 1"
        return "★ ${formatOneDecimal(rating)}"
    }

    internal fun formatYear(releaseYear: String?): String {
        val year = releaseYear?.trim()?.take(4)
        return if (!year.isNullOrEmpty() && year.all { it.isDigit() }) year else "—"
    }

    private fun formatOneDecimal(value: Double): String {
        val tenths = (value * 10.0).roundToInt()
        return if (tenths % 10 == 0) {
            (tenths / 10).toString()
        } else {
            String.format(Locale.getDefault(), "%.1f", tenths / 10.0)
        }
    }
}
