package com.hanan_bhatti.cobalt.util

fun getSearchHistory(prefs: android.content.SharedPreferences): List<String> {
    val historyStr = prefs.getString("search_history", "") ?: ""
    return if (historyStr.isBlank()) emptyList() else historyStr.split(",").map { it.trim() }.filter { it.isNotEmpty() }
}

private fun saveSearchHistory(prefs: android.content.SharedPreferences, history: List<String>) {
    prefs.edit().putString("search_history", history.joinToString(",")).apply()
}

fun addQueryToHistory(prefs: android.content.SharedPreferences, query: String) {
    if (query.isBlank()) return
    val trimmed = query.trim()
    val current = getSearchHistory(prefs).toMutableList()
    current.remove(trimmed)
    current.add(0, trimmed)
    val limited = current.take(10) // keep last 10
    saveSearchHistory(prefs, limited)
}

private fun removeQueryFromHistory(prefs: android.content.SharedPreferences, query: String) {
    val current = getSearchHistory(prefs).toMutableList()
    current.remove(query.trim())
    saveSearchHistory(prefs, current)
}

fun clearSearchHistory(prefs: android.content.SharedPreferences) {
    prefs.edit().remove("search_history").apply()
}

