package com.hanan_bhatti.cobalt.ui.screens

import com.hanan_bhatti.cobalt.data.model.SavedItem
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

internal data class HomeDayHeader(val key: String, val label: String)

internal sealed interface HomeGridEntry {
    val key: String

    data class Header(val header: HomeDayHeader, val isFirst: Boolean) : HomeGridEntry {
        override val key get() = header.key
    }

    data class Card(val item: SavedItem, val itemIndex: Int) : HomeGridEntry {
        override val key get() = item.id
        val contentType = "${item.type.name}_${!item.thumbnailPath.isNullOrBlank()}_${item.isUnavailable}"
    }
}

internal fun buildHomeGridEntries(
    feed: List<SavedItem>,
    headers: Map<Int, HomeDayHeader>
): List<HomeGridEntry> = buildList(feed.size + headers.size) {
    feed.forEachIndexed { index, item ->
        headers[index]?.let { add(HomeGridEntry.Header(it, isFirst = index == 0)) }
        add(HomeGridEntry.Card(item, itemIndex = index))
    }
}

internal fun buildHomeDayHeaders(
    feed: List<SavedItem>,
    nowMillis: Long = System.currentTimeMillis(),
    locale: Locale = Locale.getDefault(),
    timeZone: TimeZone = TimeZone.getDefault()
): Map<Int, HomeDayHeader> {
    if (feed.isEmpty()) return emptyMap()

    val calendar = Calendar.getInstance(timeZone, locale)
    calendar.timeInMillis = nowMillis
    val currentYear = calendar.get(Calendar.YEAR)
    val todayStart = calendar.startOfDayMillis()
    val shortFormat by lazy(LazyThreadSafetyMode.NONE) {
        SimpleDateFormat("MMM d", locale).apply { this.timeZone = timeZone }
    }
    val longFormat by lazy(LazyThreadSafetyMode.NONE) {
        SimpleDateFormat("MMM d, yyyy", locale).apply { this.timeZone = timeZone }
    }

    return buildMap {
        var previousDay: Int? = null
        feed.forEachIndexed { index, item ->
            calendar.timeInMillis = item.timestamp
            val year = calendar.get(Calendar.YEAR)
            val day = year * 1000 + calendar.get(Calendar.DAY_OF_YEAR)
            if (day != previousDay) {
                val diffDays = ((todayStart - calendar.startOfDayMillis()) / 86_400_000L).toInt()
                val label = when {
                    diffDays == 0 -> "TODAY"
                    diffDays == 1 -> "YESTERDAY"
                    diffDays in 2..6 -> "$diffDays DAYS AGO"
                    else -> (if (year == currentYear) shortFormat else longFormat)
                        .format(Date(item.timestamp)).uppercase(locale)
                }
                put(index, HomeDayHeader("grid_day_${day}_$index", label))
                previousDay = day
            }
        }
    }
}

private fun Calendar.startOfDayMillis(): Long {
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
    return timeInMillis
}

